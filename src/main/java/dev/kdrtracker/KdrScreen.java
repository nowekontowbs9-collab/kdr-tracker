package dev.kdrtracker;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

/** Main window: Start War / End War buttons + tabs (Leaderboard, History, Best KDR). Open with /kdr gui. */
public final class KdrScreen extends Screen {
    private static int tab = 0; // 0 = leaderboard, 1 = history, 2 = best kdr
    private static final int PANEL_W = 320, PANEL_H = 210;

    public KdrScreen() { super(Component.literal("Clan KDR Tracker")); }

    @Override
    protected void init() {
        int left = this.width / 2 - PANEL_W / 2;
        int top = this.height / 2 - PANEL_H / 2;

        addRenderableWidget(Button.builder(Component.literal("Start War"), b -> Tracker.start(minecraft))
                .bounds(left, top, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("End War"), b -> Tracker.stop())
                .bounds(left + 106, top, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose())
                .bounds(left + PANEL_W - 60, top, 60, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Leaderboard"), b -> tab = 0)
                .bounds(left, top + 24, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("History"), b -> tab = 1)
                .bounds(left + 106, top + 24, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Best KDR"), b -> tab = 2)
                .bounds(left + 212, top + 24, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int left = this.width / 2 - PANEL_W / 2;
        int top = this.height / 2 - PANEL_H / 2;
        g.fill(left - 6, top - 6, left + PANEL_W + 6, top + PANEL_H + 6, 0xC0000000);
        super.render(g, mouseX, mouseY, partialTick); // buttons

        int x = left + 4, y = top + 52;
        String status = (Tracker.active ? "§aWAR ACTIVE" : "§cWAR NOT ACTIVE")
                + " §7| clan: §f" + (Tracker.myGuild == null ? "?" : Tracker.myGuild);
        g.drawString(this.font, status, x, y, 0xFFFFFFFF, true);
        y += 14;

        List<Tracker.Stat> rows = Tracker.myRows();
        switch (tab) {
            case 0 -> {
                if (rows.isEmpty()) g.drawString(this.font, "§7No kills from your clan yet.", x, y, 0xFFFFFFFF, true);
                for (int i = 0; i < Math.min(12, rows.size()); i++) {
                    g.drawString(this.font, Hud.leaderboardLine(i + 1, rows.get(i)), x, y, 0xFFFFFFFF, true);
                    y += 11;
                }
            }
            case 1 -> {
                List<Tracker.Event> hist = Tracker.myHistory();
                if (hist.isEmpty()) g.drawString(this.font, "§7No kills/deaths yet.", x, y, 0xFFFFFFFF, true);
                for (int i = 0; i < Math.min(12, hist.size()); i++) {
                    Tracker.Event e = hist.get(i);
                    boolean mineKill = Tracker.isMine(e.killer.toLowerCase(Locale.ROOT));
                    long sec = e.time / 1000;
                    String line = String.format(Locale.ROOT, "§7%02d:%02d %s %s §7killed %s %s",
                            sec / 60, sec % 60,
                            mineKill ? "§a[KILL]" : "§c[DEATH]",
                            (mineKill ? "§a" : "§f") + e.killer,
                            mineKill ? "§f" : "§c", e.victim);
                    g.drawString(this.font, line, x, y, 0xFFFFFFFF, true);
                    y += 11;
                }
            }
            default -> {
                Tracker.Stat best = Tracker.bestKdr();
                if (best == null) {
                    g.drawString(this.font, "§7Nobody has " + Tracker.BEST_KDR_MIN_KILLS + "+ kills yet.", x, y, 0xFFFFFFFF, true);
                } else {
                    g.drawString(this.font, "§bBest KDR in your clan:", x, y, 0xFFFFFFFF, true);
                    g.drawString(this.font, String.format(Locale.ROOT, "§f%s  §a%d§7/§c%d  §7- §e%.2f kdr",
                            best.name, best.kills, best.deaths, best.kdr()), x, y + 14, 0xFFFFFFFF, true);
                    g.drawString(this.font, "§8(min. " + Tracker.BEST_KDR_MIN_KILLS + " kills to qualify)", x, y + 28, 0xFFFFFFFF, true);
                }
            }
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
