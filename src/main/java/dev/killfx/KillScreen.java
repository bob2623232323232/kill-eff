package dev.killfx;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.component.ResolvableProfile;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Kill FX menu: a card grid with category filters, a detail panel for the picked effect and a settings page.
 * Everything is drawn by hand; clickable areas ("zones") are registered while drawing and hit-tested on click.
 */
public class KillScreen extends Screen {
    private static final int TEXT = 0xFFF4F1FF;
    private static final int MUTED = 0xFF8E88A8;
    /** Hard coded credit. AUTHOR must be the exact Minecraft username for the head to load. */
    private static final String AUTHOR = "sixbell";
    private static final ResolvableProfile AUTHOR_PROFILE = ResolvableProfile.createUnresolved(AUTHOR);
    private static final String[] TABS = {"Effects", "Settings"};

    private static final int[] VOL = {0, 25, 50, 75, 100};
    private static final int[] SCALE = {60, 70, 80, 90, 100};
    private static final int[] SPEED = {50, 75, 100, 150, 200};
    private static final int[] STREAK = {5, 8, 12, 20};

    private record Zone(int x, int y, int w, int h, Runnable run) {}

    /** One settings row: a switch when names is null, otherwise a segmented picker. A null get marks a heading. */
    private record Row(String label, String[] names, IntSupplier get, IntConsumer set) {}

    private final Screen parent;
    private final FX fx = new FX();
    private final Map<String, Float> eased = new HashMap<>();
    private List<Zone> zones = new ArrayList<>();
    private List<Zone> live = new ArrayList<>();

    int tab = 0, cat = 0;
    /** Where each page wants to be scrolled to, and where it is right now (pixels). */
    float scrollGoal = 0, scroll = 0;
    private float setGoal = 0, setScroll = 0;
    private int scrollMax = 0, setMax = 0;

    private float scale = 1f, time = 0, dt = 0.016f, openT = 0;
    private long lastNanos = System.nanoTime();
    private boolean binding = false;
    private int mx, my, clipT = -10000, clipB = 10000;
    private int px, py, pw, ph;

    public KillScreen(Screen parent) {
        super(Component.literal("Kill FX"));
        this.parent = parent;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---------------- small helpers ----------------
    private static int mix(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255, br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
        return 0xFF000000 | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    private static int alpha(int rgb, float a) {
        return ((int) (Math.max(0, Math.min(1, a)) * 255) << 24) | (rgb & 0xFFFFFF);
    }

    private static void round(GuiGraphics g, int x, int y, int w, int h, int c) {
        KillHud.round(g, x, y, w, h, c);
    }

    /** Filled box with a 1px border. */
    private static void box(GuiGraphics g, int x, int y, int w, int h, int fill, int border) {
        round(g, x, y, w, h, border);
        round(g, x + 1, y + 1, w - 2, h - 2, fill);
    }

    /** Moves smoothly toward the target; the same speed at any frame rate. */
    private float ease(String key, float target, float speed) {
        float v = eased.getOrDefault(key, target);
        v += (target - v) * (1f - (float) Math.exp(-dt * speed));
        eased.put(key, v);
        return v;
    }

    private void text(GuiGraphics g, String s, int x, int y, int c) {
        g.drawString(this.font, s, x, y, c, false);
    }

    private void center(GuiGraphics g, String s, int x, int w, int y, int c) {
        text(g, s, x + (w - this.font.width(s)) / 2, y, c);
    }

    private String fit(String s, int maxPx) {
        if (this.font.width(s) <= maxPx) return s;
        while (s.length() > 1 && this.font.width(s + "..") > maxPx) s = s.substring(0, s.length() - 1);
        return s + "..";
    }

    private void big(GuiGraphics g, String s, int x, int y, float size, int c) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(size, size);
        g.drawString(this.font, Component.literal(s).withStyle(ChatFormatting.BOLD), 0, 0, c, false);
        g.pose().popMatrix();
    }

    /** Registers a clickable area for the next click and tells whether the mouse is over it right now. */
    private boolean zone(int x, int y, int w, int h, Runnable r) {
        int y0 = Math.max(y, clipT), y1 = Math.min(y + h, clipB);
        if (y1 <= y0) return false;
        zones.add(new Zone(x, y0, w, y1 - y0, r));
        return mx >= x && mx < x + w && my >= y0 && my < y1;
    }

    private void button(GuiGraphics g, String key, String label, int x, int y, int w, int h, boolean primary, Runnable r) {
        float hh = ease(key, zone(x, y, w, h, r) ? 1 : 0, 16);
        int lift = Math.round(hh);
        if (primary) {
            box(g, x, y - lift, w, h, mix(Theme.ACCENT, 0xFFFFFFFF, 0.18f * hh), mix(Theme.ACCENT, 0xFFFFFFFF, 0.35f * hh));
        } else {
            box(g, x, y - lift, w, h, mix(Theme.CARD, Theme.ACCENT, 0.22f * hh), mix(Theme.LINE, Theme.ACCENT, hh));
        }
        center(g, label, x, w, y - lift + (h - 8) / 2, TEXT);
    }

    /** Segmented picker with a highlight that slides to the chosen part. */
    private void segments(GuiGraphics g, String key, int x, int y, int w, int h, String[] names, int sel, IntConsumer on) {
        box(g, x, y, w, h, mix(Theme.BG, Theme.CARD, 0.5f), Theme.LINE);
        float part = (w - 2) / (float) names.length;
        float at = ease(key, sel, 18);
        round(g, x + 1 + Math.round(at * part), y + 1, Math.round(part), h - 2, mix(Theme.CARD, Theme.ACCENT, 0.75f));
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            int sx = x + 1 + Math.round(i * part), sw = Math.round(part);
            boolean hv = zone(sx, y, sw, h, () -> on.accept(idx));
            center(g, fit(names[i], sw - 2), sx, sw, y + (h - 8) / 2, i == sel ? TEXT : hv ? mix(MUTED, TEXT, 0.6f) : MUTED);
        }
    }

    private void toggleSwitch(GuiGraphics g, String key, int x, int y, boolean on, Runnable r) {
        boolean hv = zone(x, y, 28, 14, r);
        float t = ease(key, on ? 1 : 0, 18);
        box(g, x, y, 28, 14, mix(mix(Theme.BG, Theme.CARD, 0.5f), Theme.ACCENT, t), mix(Theme.LINE, Theme.ACCENT, Math.max(t, hv ? 0.6f : 0)));
        round(g, x + 2 + Math.round(t * 14), y + 2, 10, 10, mix(MUTED, 0xFFFFFFFF, t));
    }

    /** 9x9 pixel icon, drawn with cells of the given size. */
    private void icon(GuiGraphics g, KillEffects.Def d, int x, int y, int cell, float bright) {
        String[] rows = d.icon();
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < rows[r].length(); c++) {
                char ch = rows[r].charAt(c);
                if (ch != '#' && ch != 'o') continue;
                int colour = mix(Theme.CARD, ch == '#' ? d.c1() : d.c2(), bright);
                g.fill(x + c * cell, y + r * cell, x + (c + 1) * cell, y + (r + 1) * cell, colour);
            }
        }
    }

    // ---------------- render ----------------
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        scale = Config.uiScale / 100f;
        mx = (int) (mouseX / scale);
        my = (int) (mouseY / scale);
        int vw = (int) (this.width / scale), vh = (int) (this.height / scale);
        long now = System.nanoTime();
        dt = Math.min(0.05f, (now - lastNanos) / 1e9f);
        lastNanos = now;
        time += dt;
        openT = Config.anim ? Math.min(1f, openT + dt * 4f) : 1f;

        live = zones;
        zones = new ArrayList<>();

        pw = Math.min(600, vw - 12);
        ph = Math.min(346, vh - 12);
        px = (vw - pw) / 2;
        py = (vh - ph) / 2;

        super.render(g, mouseX, mouseY, partial);
        float ease = 1f - (1f - openT) * (1f - openT) * (1f - openT);
        g.pose().pushMatrix();
        g.pose().scale(scale, scale);
        // grows in from the middle when opened
        float zoom = 0.92f + 0.08f * ease;
        g.pose().translate(vw / 2f * (1 - zoom), vh / 2f * (1 - zoom));
        g.pose().scale(zoom, zoom);

        float pulse = 0.5f + 0.5f * (float) Math.sin(time * 1.6f);
        for (int i = Config.lowPerf ? 0 : 6; i >= 1; i--) {
            round(g, px - i, py - i, pw + 2 * i, ph + 2 * i, alpha(Theme.ACCENT, (0.08f + 0.06f * pulse) / i));
        }
        box(g, px, py, pw, ph, alpha(Theme.BG, 0.97f), mix(Theme.ACCENT, Theme.BG, 0.55f));
        if (Config.anim && !Config.lowPerf) {
            g.enableScissor(px + 1, py + 1, px + pw - 1, py + ph - 1);
            fx.draw(g, dt, px, py, pw, ph);
            g.disableScissor();
        }

        drawHeader(g);
        if (tab == 0) drawEffects(g);
        else drawSettings(g);

        g.pose().popMatrix();
    }

    private void drawHeader(GuiGraphics g) {
        big(g, "KILL FX", px + 12, py + 9, 1.5f, TEXT);
        var skin = Minecraft.getInstance().playerSkinRenderCache().getOrDefault(AUTHOR_PROFILE).playerSkin();
        PlayerFaceRenderer.draw(g, skin, px + 12, py + 23, 9);
        text(g, "by " + AUTHOR, px + 24, py + 24, Theme.ACCENT2);

        // tabs with a sliding underline
        int tx = px + 92;
        float under = ease("tabline", tab, 16);
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            boolean hv = zone(tx + i * 70, py + 8, 66, 24, () -> tab = idx);
            center(g, TABS[i], tx + i * 70, 66, py + 16, tab == i ? TEXT : hv ? mix(MUTED, TEXT, 0.6f) : MUTED);
        }
        round(g, tx + Math.round(under * 70) + 10, py + 29, 46, 3, Theme.ACCENT);

        int closeX = px + pw - 28;
        button(g, "close", "x", closeX, py + 11, 18, 18, false, this::onClose);

        if (Config.counter && pw > 440) {
            String st = Config.kills + " kills  |  best " + Config.bestStreak;
            int w = this.font.width(st) + 14;
            box(g, closeX - w - 6, py + 11, w, 18, mix(Theme.BG, Theme.CARD, 0.6f), Theme.LINE);
            text(g, st, closeX - w + 1, py + 16, MUTED);
        }
        g.fill(px + 10, py + 37, px + pw - 10, py + 38, Theme.LINE);
    }

    private List<Integer> shown() {
        List<Integer> list = new ArrayList<>();
        for (int i = 0; i < KillEffects.COUNT; i++) {
            if (cat == 0 || KillEffects.def(i).cat() == cat) list.add(i);
        }
        if (cat == 0) list.add(KillEffects.RANDOM_IDX);
        return list;
    }

    private void drawEffects(GuiGraphics g) {
        int side = Math.min(168, pw / 3);
        int gx = px + 10, gw = pw - side - 26, top = py + 66, bottom = py + ph - 10;

        // category filters
        int fx0 = gx;
        for (int i = 0; i < KillEffects.CATS.length; i++) {
            final int idx = i;
            int w = Math.min(this.font.width(KillEffects.CATS[i]) + 16, gw / KillEffects.CATS.length - 2);
            boolean hv = zone(fx0, py + 43, w, 17, () -> { if (cat != idx) { cat = idx; scrollGoal = scroll = 0; eased.keySet().removeIf(k -> k.startsWith("in")); } });
            float t = ease("cat" + i, cat == i ? 1 : 0, 16);
            float h = ease("cath" + i, hv ? 1 : 0, 16);
            box(g, fx0, py + 43, w, 17, mix(mix(Theme.BG, Theme.CARD, 0.6f), Theme.ACCENT, 0.8f * t + 0.18f * h), mix(Theme.LINE, Theme.ACCENT, Math.max(t, h)));
            center(g, KillEffects.CATS[i], fx0, w, py + 48, mix(MUTED, TEXT, Math.max(t, h)));
            fx0 += w + 4;
        }

        List<Integer> list = shown();
        int gap = 6, cols = Math.max(3, gw / 76);
        int cw = (gw - 6 - (cols - 1) * gap) / cols, ch = 54;
        int rows = (list.size() + cols - 1) / cols;
        scrollMax = Math.max(0, rows * (ch + gap) - gap + 4 - (bottom - top));
        scrollGoal = Math.max(0, Math.min(scrollMax, scrollGoal));
        scroll += (scrollGoal - scroll) * (1f - (float) Math.exp(-dt * 14));

        g.enableScissor(gx - 2, top, gx + gw, bottom);
        clipT = top;
        clipB = bottom;
        for (int n = 0; n < list.size(); n++) {
            final int idx = list.get(n);
            KillEffects.Def d = KillEffects.def(idx);
            // cards slide up one after another when the list appears
            if (!eased.containsKey("in" + idx)) eased.put("in" + idx, Config.anim ? 0f : 1f);
            float in = ease("in" + idx, 1, Math.max(5f, 16f - n * 0.45f));
            int x = gx + (n % cols) * (cw + gap);
            int y = top + 2 + (n / cols) * (ch + gap) - Math.round(scroll) + Math.round((1 - in) * 14);
            if (y + ch < top || y > bottom) continue;
            boolean sel = Config.effect == idx;
            boolean hv = zone(x, y, cw, ch, () -> { Config.effect = idx; Config.save(); });
            float s = ease("card" + idx, sel ? 1 : 0, 14);
            float h = ease("cardh" + idx, hv ? 1 : 0, 16);
            y -= Math.round(h * 2);
            box(g, x, y, cw, ch, mix(mix(Theme.BG, Theme.CARD, 0.85f), d.c1(), 0.07f + 0.13f * s + 0.06f * h),
                    mix(mix(Theme.LINE, d.c1(), h * 0.7f), d.c1(), s));
            icon(g, d, x + (cw - 27) / 2, y + 8, 3, 0.75f + 0.25f * Math.max(s, h));
            center(g, fit(d.name(), cw - 6), x, cw, y + ch - 12, mix(MUTED, TEXT, Math.max(0.45f, Math.max(s, h))));
        }
        g.disableScissor();
        clipT = -10000;
        clipB = 10000;

        if (scrollMax > 0) {
            int track = bottom - top, bar = Math.max(16, track * track / (track + scrollMax));
            int by = top + Math.round((track - bar) * (scroll / scrollMax));
            round(g, gx + gw - 3, top, 3, track, alpha(Theme.LINE, 0.7f));
            round(g, gx + gw - 3, by, 3, bar, Theme.ACCENT);
        }

        drawDetail(g, px + pw - side - 10, py + 43, side, ph - 53);
    }

    /** Big animated icon, description and the quick controls for the picked effect. */
    private void drawDetail(GuiGraphics g, int x, int y, int w, int h) {
        KillEffects.Def d = KillEffects.def(Config.effect);
        box(g, x, y, w, h, mix(Theme.BG, Theme.CARD, 0.7f), Theme.LINE);

        boolean compact = h < 270;
        int stage = compact ? 70 : 100;
        int cx = x + w / 2, cy = y + stage / 2 + 4;
        g.enableScissor(x + 2, y + 2, x + w - 2, y + stage + 6);
        for (int i = 0; i < (Config.lowPerf ? 0 : 28); i++) {
            float life = (time * 0.55f + i * 0.618f) % 1f;
            float angle = i * 2.39996f + time * 0.25f;
            float radius = 14 + life * (stage * 0.62f);
            int sx = cx + Math.round((float) Math.cos(angle) * radius);
            int sy = cy + Math.round((float) Math.sin(angle) * radius * 0.7f);
            g.fill(sx, sy, sx + 2, sy + 2, alpha(i % 2 == 0 ? d.c1() : d.c2(), 1 - life));
        }
        int cell = compact ? 4 : 6;
        int bob = Math.round((float) Math.sin(time * 2.2f) * 2);
        String popKey = "pop" + Config.effect;
        if (!eased.containsKey(popKey)) eased.put(popKey, 0f);
        float pop = ease(popKey, 1, 10);
        icon(g, d, cx - cell * 9 / 2, cy - cell * 9 / 2 + bob, cell, pop);
        g.disableScissor();

        int ty = y + stage + 10;
        String name = d.name();
        float size = this.font.width(name) * 1.4f <= w - 12 ? 1.3f : 1f;
        big(g, name, x + (w - Math.round(this.font.width(name) * size * 1.08f)) / 2, ty, size, TEXT);
        ty += 16;
        int lines = 0;
        for (var line : this.font.split(Component.literal(d.blurb()), w - 16)) {
            if (lines++ == 2) break;
            g.drawString(this.font, line, x + (w - this.font.width(line)) / 2, ty, MUTED, false);
            ty += 10;
        }

        int by = y + h - (compact ? 68 : 92);
        if (!compact) {
            segments(g, "d-size", x + 8, by, w - 16, 16, new String[]{"Low", "Med", "High"}, Config.intensity,
                    v -> { Config.intensity = v; Config.save(); });
            by += 24;
        }
        text(g, "Sound", x + 10, by + 3, MUTED);
        toggleSwitch(g, "d-sound", x + w - 38, by, Config.sound, () -> { Config.sound = !Config.sound; Config.save(); });
        button(g, "preview", "PREVIEW", x + 8, y + h - 46, w - 16, 20, true,
                () -> KillTracker.previewAndReopen(Minecraft.getInstance(), this));
        button(g, "random", "Surprise me", x + 8, y + h - 22, w - 16, 16, false, () -> {
            Config.effect = (int) (Math.random() * KillEffects.COUNT);
            Config.save();
        });
    }

    // ---------------- settings ----------------
    private static Row heading(String label) {
        return new Row(label, null, null, null);
    }

    private static Row toggle(String label, BooleanSupplier get, Consumer<Boolean> set) {
        return new Row(label, null, () -> get.getAsBoolean() ? 1 : 0, v -> set.accept(v == 1));
    }

    private static int closest(int[] vals, int v) {
        int best = 0;
        for (int i = 0; i < vals.length; i++) if (Math.abs(vals[i] - v) < Math.abs(vals[best] - v)) best = i;
        return best;
    }

    private static List<Row> rows() {
        List<Row> r = new ArrayList<>();
        r.add(heading("EFFECTS"));
        r.add(new Row("Speed", new String[]{"50%", "75%", "100%", "150%", "200%"}, () -> closest(SPEED, Config.speed), v -> Config.speed = SPEED[v]));
        r.add(new Row("Amount", new String[]{"Low", "Medium", "High"}, () -> Config.intensity, v -> Config.intensity = v));
        r.add(toggle("Sound", () -> Config.sound, v -> Config.sound = v));
        r.add(new Row("Volume", new String[]{"0", "25", "50", "75", "100"}, () -> closest(VOL, Config.volume), v -> Config.volume = VOL[v]));
        r.add(toggle("Screen flash", () -> Config.flash, v -> Config.flash = v));
        r.add(toggle("Performance mode", () -> Config.lowPerf, v -> Config.lowPerf = v));
        r.add(heading("KILLS"));
        r.add(new Row("Count", new String[]{"Players", "Mobs", "Both"}, () -> Config.targets, v -> Config.targets = v));
        r.add(new Row("Streak resets", new String[]{"5s", "8s", "12s", "20s"}, () -> closest(STREAK, Config.streakSecs), v -> Config.streakSecs = STREAK[v]));
        r.add(toggle("Kill popup", () -> Config.popup, v -> Config.popup = v));
        r.add(toggle("Show kill count", () -> Config.counter, v -> Config.counter = v));
        r.add(heading("MENU"));
        r.add(new Row("Size", new String[]{"60%", "70%", "80%", "90%", "100%"}, () -> closest(SCALE, Config.uiScale), v -> Config.uiScale = SCALE[v]));
        r.add(toggle("Animations", () -> Config.anim, v -> Config.anim = v));
        return r;
    }

    private void drawSettings(GuiGraphics g) {
        int x = px + 30, w = pw - 60, top = py + 44, bottom = py + ph - 8;
        List<Row> list = rows();
        int total = 0;
        for (Row r : list) total += r.get() == null && r.names() == null ? 18 : 24;
        total += 58; // key binding and reset
        setMax = Math.max(0, total - (bottom - top));
        setGoal = Math.max(0, Math.min(setMax, setGoal));
        setScroll += (setGoal - setScroll) * (1f - (float) Math.exp(-dt * 14));

        g.enableScissor(px + 4, top, px + pw - 4, bottom);
        clipT = top;
        clipB = bottom;
        int y = top + 2 - Math.round(setScroll);
        for (Row r : list) {
            if (r.get() == null) {
                text(g, r.label(), x, y + 7, Theme.ACCENT2);
                g.fill(x + this.font.width(r.label()) + 6, y + 10, x + w, y + 11, Theme.LINE);
                y += 18;
                continue;
            }
            round(g, x, y + 1, w, 22, alpha(Theme.CARD, 0.85f));
            text(g, r.label(), x + 9, y + 8, TEXT);
            if (r.names() == null) {
                toggleSwitch(g, "s-" + r.label(), x + w - 37, y + 5, r.get().getAsInt() == 1,
                        () -> { r.set().accept(1 - r.get().getAsInt()); Config.save(); });
            } else {
                int sw = Math.min(220, w * 3 / 5);
                segments(g, "s-" + r.label(), x + w - sw - 7, y + 4, sw, 16, r.names(), r.get().getAsInt(),
                        v -> { r.set().accept(v); Config.save(); });
            }
            y += 24;
        }

        round(g, x, y + 5, w, 22, alpha(Theme.CARD, 0.85f));
        text(g, "Open menu key", x + 9, y + 12, TEXT);
        String key = binding ? "Press a key..." : InputConstants.Type.KEYSYM.getOrCreate(Config.openKey).getDisplayName().getString();
        button(g, "bind", key, x + w - 107, y + 8, 100, 16, false, () -> binding = true);
        button(g, "reset", "Reset kill stats", x, y + 33, 110, 18, false,
                () -> { Config.kills = 0; Config.bestStreak = 0; Config.save(); });
        g.disableScissor();
        clipT = -10000;
        clipB = 10000;
    }

    // ---------------- input ----------------
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            double x = event.x() / scale, y = event.y() / scale;
            for (int i = live.size() - 1; i >= 0; i--) {
                Zone z = live.get(i);
                if (x >= z.x() && x < z.x() + z.w() && y >= z.y() && y < z.y() + z.h()) {
                    Minecraft.getInstance().getSoundManager().play(
                            SimpleSoundInstance.forUI(KillEffects.sound(SoundEvents.UI_BUTTON_CLICK), 1.0F, 1.0F));
                    z.run().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (tab == 0) scrollGoal = Math.max(0, Math.min(scrollMax, scrollGoal - (float) scrollY * 34));
        else setGoal = Math.max(0, Math.min(setMax, setGoal - (float) scrollY * 34));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (binding) {
            if (event.key() != 256 && event.key() >= 32) { Config.openKey = event.key(); Config.save(); }
            binding = false;
            KillFxClient.wasDown = true;
            return true;
        }
        if (event.key() == Config.openKey) { KillFxClient.wasDown = true; onClose(); return true; }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        Config.save();
        Minecraft.getInstance().setScreen(parent);
    }
}
