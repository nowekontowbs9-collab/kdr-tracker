package dev.kdrtracker;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Overlay. NOTE: if 26.3 renamed GuiGraphics / drawString / fill, only this file and KdrScreen need adjusting. */
public final class Hud {
    private static final int TOP_ROWS = 5;

    private Hud() {}

    public static String leaderboardLine(int rank, Tracker.Stat s) {
        return String.format(Locale.ROOT, "§etop%d §f%s §a%d§7/§c%d §7- §e%.2f kdr", rank, s.name, s.kills, s.deaths, s.kdr());
    }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        if (!Tracker.active || !Tracker.hudVisible) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui) return;
        Font font = mc.font;

        List<Tracker.Stat> rows = Tracker.myRows();
        int k = 0, d = 0;
        for (Tracker.Stat s : rows) { k += s.kills; d += s.deaths; }
        double total = d == 0 ? k : (double) k / d;

        List<String> lines = new ArrayList<>();
        lines.add("§aClan War §7(" + (Tracker.myGuild == null ? "?" : Tracker.myGuild) + ")");
        lines.add(String.format(Locale.ROOT, "§fTotal: §a%dK §c%dD §e%.2f kdr", k, d, total));
        Tracker.Stat best = Tracker.bestKdr();
        lines.add(best == null ? "§bBest KDR: §7-"
                : String.format(Locale.ROOT, "§bBest KDR: §f%s §e%.2f §7(%d/%d)", best.name, best.kdr(), best.kills, best.deaths));
        lines.add("§7--- Top kills ---");
        for (int i = 0; i < Math.min(TOP_ROWS, rows.size()); i++) lines.add(leaderboardLine(i + 1, rows.get(i)));
        if (Tracker.pendingLookups() > 0) lines.add("§8Resolving clans: " + Tracker.pendingLookups() + " left");

        int w = 0;
        for (String l : lines) w = Math.max(w, font.width(l));
        int x = 6, y = 40, h = lines.size() * 10;
        g.fill(x - 3, y - 3, x + w + 3, y + h + 1, 0x90000000);
        int yy = y;
        for (String l : lines) { g.drawString(font, l, x, yy, 0xFFFFFFFF, true); yy += 10; }
    }
}
