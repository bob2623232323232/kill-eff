package dev.killfx;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** On-screen kill popup and screen flash. */
public final class KillHud {
    private static final long LIFE_MS = 2600;
    private static String name = "";
    private static int streak = 1;
    private static long start = 0;
    private static int flashColor = Theme.ACCENT;

    private KillHud() {}

    public static void show(String n, int s) {
        name = n;
        streak = s;
        start = System.currentTimeMillis();
        flashColor = KillEffects.def(Config.effect).c1();
    }

    private static String title(int s) {
        return switch (s) {
            case 1 -> "ELIMINATED";
            case 2 -> "DOUBLE KILL";
            case 3 -> "TRIPLE KILL";
            case 4 -> "QUAD KILL";
            case 5 -> "PENTA KILL";
            default -> "RAMPAGE";
        };
    }

    private static int a(int rgb, float alpha) {
        return ((int) (Math.max(0, Math.min(1, alpha)) * 255) << 24) | (rgb & 0xFFFFFF);
    }

    public static void render(GuiGraphics g) {
        if (start == 0 || !Config.popup && !Config.flash) return;
        long el = System.currentTimeMillis() - start;
        if (el > LIFE_MS) return;
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        float t = el / 1000f;

        if (Config.flash && t < 0.35f) {
            g.fill(0, 0, sw, sh, a(flashColor, 0.28f * (1f - t / 0.35f)));
        }
        if (!Config.popup) return;

        float scale = Config.uiScale / 100f;
        g.pose().pushMatrix();
        g.pose().scale(scale, scale);
        sw = Math.round(sw / scale);
        sh = Math.round(sh / scale);

        float in = Math.min(1f, t / 0.18f);
        float out = Math.min(1f, (LIFE_MS - el) / 500f);
        float alpha = Math.max(0f, Math.min(in, out));
        float slide = (1f - (1f - (1f - in) * (1f - in))) * 14f; // eases down into place

        String top = title(streak);
        String sub = name + (streak > 1 ? "  x" + streak : "");
        int w = Math.max(font.width(top), font.width(sub)) + 46;
        int h = 36;
        int x = (sw - w) / 2;
        int y = (int) (sh * 0.16f - slide);

        // glow, border, body (same look as the Kill FX panel)
        for (int i = 4; i >= 1; i--) round(g, x - i, y - i, w + 2 * i, h + 2 * i, a(Theme.ACCENT, alpha * 0.10f / i * 2));
        round(g, x, y, w, h, a(Theme.ACCENT, alpha * 0.9f));
        round(g, x + 1, y + 1, w - 2, h - 2, a(Theme.BG, alpha * 0.94f));
        g.fill(x + 6, y + 6, x + 8, y + h - 6, a(Theme.ACCENT2, alpha));

        Component bold = Component.literal(top).withStyle(ChatFormatting.BOLD);
        g.drawString(font, bold, x + (w - font.width(top)) / 2 + 4, y + 8, a(Theme.ACCENT2, alpha), false);
        g.drawString(font, sub, x + (w - font.width(sub)) / 2 + 4, y + 21, a(0xF5E8DD, alpha), false);

        // sweep line along the top edge
        int seg = 50, sx = x + (int) ((t * 90) % (w + seg)) - seg;
        for (int i = 0; i < seg; i += 2) {
            int xx = sx + i;
            if (xx > x + 2 && xx < x + w - 2) g.fill(xx, y + 1, xx + 2, y + 2, a(Theme.ACCENT2, alpha * (i / (float) seg)));
        }
        g.pose().popMatrix();
    }

    static void round(GuiGraphics g, int x, int y, int w, int h, int c) {
        g.fill(x + 2, y, x + w - 2, y + h, c);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, c);
        g.fill(x, y + 2, x + w, y + h - 2, c);
    }
}
