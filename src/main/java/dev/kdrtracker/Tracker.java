package dev.kdrtracker;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** All tracking logic: kill-feed parsing, guild lookups, stats. */
public final class Tracker {

    public static final class Stat {
        public String name;
        public int kills, deaths;
        public double kdr() { return deaths == 0 ? kills : (double) kills / deaths; }
    }

    public static final class Event {
        public long time;          // ms since war start
        public String killer, victim;
    }

    static final class GuildEntry { String guild = ""; long time; } // guild "" = no guild / unknown
    static final class Save {
        String myGuild;
        Map<String, GuildEntry> guilds = new HashMap<>();
        Set<String> manual = new HashSet<>();
    }

    // "Calyxe was defeated by ⚔ Murther (2.77❤)"  (icons / prefixes are skipped by \W*)
    private static final Pattern KILL =
            Pattern.compile("^\\W*(\\w{3,16}) was defeated by \\W*(\\w{3,16})\\b");

    private static final long CACHE_TTL_MS = 12L * 60 * 60 * 1000;
    private static final long LOOKUP_INTERVAL_MS = 1500;
    private static final long LOOKUP_TIMEOUT_MS = 2500;

    public static boolean active = false;
    public static boolean hudVisible = true;
    public static String myGuild;

    public static final int BEST_KDR_MIN_KILLS = 5;
    public static boolean openGuiNextTick = false;
    private static long warStart;
    private static final List<Event> EVENTS = new ArrayList<>();
    private static final Map<String, Stat> STATS = new HashMap<>();
    private static final Map<String, GuildEntry> GUILDS = new HashMap<>();
    private static final Set<String> MANUAL = new HashSet<>();
    private static final Deque<String> QUEUE = new ArrayDeque<>();
    private static final Set<String> QUEUED = new HashSet<>();
    private static String current;
    private static long sentAt, nextAt;
    private static int attempts;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private Tracker() {}

    // ---------- control ----------

    public static void start(Minecraft mc) {
        reset();
        active = true;
        warStart = System.currentTimeMillis();
        if (myGuild == null) enqueue(mc.getUser().getName(), true);
    }

    public static void stop() { active = false; save(); }

    public static void reset() {
        STATS.clear();
        EVENTS.clear();
        QUEUE.clear();
        QUEUED.clear();
        current = null;
    }

    public static void addManual(String n) { MANUAL.add(n.toLowerCase(Locale.ROOT)); save(); }
    public static void removeManual(String n) { MANUAL.remove(n.toLowerCase(Locale.ROOT)); save(); }

    // ---------- kill feed ----------

    public static void onMessage(String text) {
        if (!active) return;
        Matcher m = KILL.matcher(text);
        if (!m.find()) return;
        String victim = m.group(1), killer = m.group(2);
        stat(killer).kills++;
        stat(victim).deaths++;
        Event ev = new Event();
        ev.time = System.currentTimeMillis() - warStart;
        ev.killer = killer;
        ev.victim = victim;
        EVENTS.add(ev);
        if (needsLookup(killer)) enqueue(killer, false);
        if (needsLookup(victim)) enqueue(victim, false);
    }

    private static Stat stat(String name) {
        Stat s = STATS.computeIfAbsent(name.toLowerCase(Locale.ROOT), k -> new Stat());
        s.name = name;
        return s;
    }

    // ---------- guild lookup (/guild who <nick> opens a "Guild <name>" GUI) ----------

    private static boolean needsLookup(String name) {
        String k = name.toLowerCase(Locale.ROOT);
        if (MANUAL.contains(k) || QUEUED.contains(k) || (current != null && current.equalsIgnoreCase(name))) return false;
        GuildEntry e = GUILDS.get(k);
        return e == null || System.currentTimeMillis() - e.time > CACHE_TTL_MS;
    }

    private static void enqueue(String name, boolean front) {
        if (!QUEUED.add(name.toLowerCase(Locale.ROOT))) return;
        if (front) QUEUE.addFirst(name); else QUEUE.addLast(name);
    }

    public static void tick(Minecraft mc) {
        if (openGuiNextTick && mc.player != null) {
            openGuiNextTick = false;
            mc.setScreenAndShow(new KdrScreen());
        }
        if (mc.player == null || !active) return;
        long now = System.currentTimeMillis();
        if (current != null) {
            if (now - sentAt > LOOKUP_TIMEOUT_MS) {
                if (++attempts >= 2) { record(current, ""); current = null; nextAt = now + LOOKUP_INTERVAL_MS; }
                else send(mc, current);
            }
            return;
        }
        if (now < nextAt) return;
        String n = QUEUE.pollFirst();
        if (n == null) return;
        QUEUED.remove(n.toLowerCase(Locale.ROOT));
        current = n;
        attempts = 0;
        send(mc, n);
    }

    private static void send(Minecraft mc, String name) {
        sentAt = System.currentTimeMillis();
        mc.player.connection.sendCommand("guild who " + name);
    }

    /** Called when any container screen opens. */
    public static void onScreenTitle(Minecraft mc, String title) {
        if (current == null) return;
        String t = title.trim();
        if (!t.regionMatches(true, 0, "Guild ", 0, 6)) return;
        String guild = t.substring(6).trim();
        record(current, guild);
        if (current.equalsIgnoreCase(mc.getUser().getName())) myGuild = guild;
        current = null;
        nextAt = System.currentTimeMillis() + LOOKUP_INTERVAL_MS;
        mc.execute(() -> { if (mc.player != null) mc.player.closeContainer(); });
    }

    private static void record(String name, String guild) {
        GuildEntry e = new GuildEntry();
        e.guild = guild;
        e.time = System.currentTimeMillis();
        GUILDS.put(name.toLowerCase(Locale.ROOT), e);
    }

    // ---------- queries for the HUD ----------

    public static boolean isMine(String key) {
        if (MANUAL.contains(key)) return true;
        GuildEntry e = GUILDS.get(key);
        return myGuild != null && e != null && e.guild.equalsIgnoreCase(myGuild);
    }

    public static List<Stat> myRows() {
        List<Stat> out = new ArrayList<>();
        for (Map.Entry<String, Stat> en : STATS.entrySet())
            if (isMine(en.getKey())) out.add(en.getValue());
        out.sort((a, b) -> Integer.compare(b.kills, a.kills));
        return out;
    }

    /** Kill/death events involving at least one member of my clan, newest first. */
    public static List<Event> myHistory() {
        List<Event> out = new ArrayList<>();
        for (int i = EVENTS.size() - 1; i >= 0; i--) {
            Event e = EVENTS.get(i);
            if (isMine(e.killer.toLowerCase(Locale.ROOT)) || isMine(e.victim.toLowerCase(Locale.ROOT))) out.add(e);
        }
        return out;
    }

    /** Best KDR in my clan among players with at least BEST_KDR_MIN_KILLS kills. */
    public static Stat bestKdr() {
        Stat best = null;
        for (Stat s : myRows())
            if (s.kills >= BEST_KDR_MIN_KILLS && (best == null || s.kdr() > best.kdr())) best = s;
        return best;
    }

    public static int pendingLookups() { return QUEUE.size() + (current != null ? 1 : 0); }
    public static int playersSeen() { return STATS.size(); }

    // ---------- persistence ----------

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("kdr-tracker.json"); }

    public static void save() {
        try {
            Save s = new Save();
            s.myGuild = myGuild; s.guilds = GUILDS; s.manual = MANUAL;
            Files.writeString(file(), GSON.toJson(s));
        } catch (Exception ignored) {}
    }

    public static void load() {
        try {
            if (!Files.exists(file())) return;
            Save s = GSON.fromJson(Files.readString(file()), Save.class);
            if (s == null) return;
            myGuild = s.myGuild;
            if (s.guilds != null) GUILDS.putAll(s.guilds);
            if (s.manual != null) MANUAL.addAll(s.manual);
        } catch (Exception ignored) {}
    }
}
