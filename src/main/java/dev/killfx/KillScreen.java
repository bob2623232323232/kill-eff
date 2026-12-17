package dev.killfx;

import net.minecraft.ChatFormatting;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Kill FX panel. Same look as the Sixbell Studios panel: glowing rounded border, animated theme backdrop, icon rail.
 * Everything is drawn by hand; clickable areas ("zones") are registered while drawing and hit-tested on click.
 */
public class KillScreen extends Screen {
    private static final int TEXT = 0xFFF5E8DD;
    /** Hard coded credit. AUTHOR must be the exact Minecraft username for the head to load. */
    private static final String AUTHOR = "sixbell";
    private static final ResolvableProfile AUTHOR_PROFILE = ResolvableProfile.createUnresolved(AUTHOR);
    private static final String[] TABS = {"Effects", "Custom", "Settings", "Themes"};

    private record Zone(int x, int y, int w, int h, Runnable run) {}

    private record Opt(String label, String[] names, IntSupplier get, IntConsumer set) {}

    private static final int[] VOL = {0, 25, 50, 75, 100};
    private static final int[] SCALE = {50, 60, 70, 80, 90, 100};
    private static final int[] SPEED = {50, 75, 100, 150, 200};
    private static final int[] HEAD = {8, 10, 12, 16, 20};
    private static final int[] NAME = {60, 75, 100};
    private static final int[] STREAK = {5, 8, 12, 20};

    private final Screen parent;
    private final FX fx = new FX();
    private final Map<String, Float> eased = new HashMap<>();
    private List<Zone> zones = new ArrayList<>();
    private List<Zone> live = new ArrayList<>();

    private int tab = 0, setRow = 0;
    private float scale = 1f;
    private boolean binding = false;
    private int vw, vh, clipT = -10000, clipB = 10000, prevX, prevW;
    private float time = 0, dt = 0.016f, openT = 0, themeScroll = 0;
    /** First visible row of the effects grid (2 rows are shown at a time). */
    private int effRow = 0;
    private long lastNanos = System.nanoTime();
    private int cAccent, cAccent2, cBg, cCard, cLine;
    private boolean colorsInit = false;
    private int mx, my;
    private String status = "";
    private String tip = null;
    private int tipX, tipY;

    // layout
    private int px, py, pw, ph, cx, cw, top, bottom;

    public KillScreen(Screen parent) {
        super(Component.literal("Kill FX"));
        this.parent = parent;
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
        g.fill(x + 2, y, x + w - 2, y + h, c);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, c);
        g.fill(x, y + 2, x + w, y + h - 2, c);
    }

    private static void disc(GuiGraphics g, int x, int y, int r, int c) {
        for (int dy = -r; dy <= r; dy++) {
            int dx = (int) Math.sqrt(r * r - dy * dy);
            g.fill(x - dx, y + dy, x + dx + 1, y + dy + 1, c);
        }
    }

    private float ease(String key, float target, float speed) {
        float v = eased.getOrDefault(key, target);
        v += (target - v) * Math.min(1f, dt * speed);
        if (eased.size() > 600) eased.clear();
        eased.put(key, v);
        return v;
    }

    private void text(GuiGraphics g, String s, int x, int y, int c) {
        g.drawString(this.font, s, x, y, c, false);
    }

    private void bold(GuiGraphics g, String s, int x, int y, int c) {
        g.drawString(this.font, Component.literal(s).withStyle(ChatFormatting.BOLD), x, y, c, false);
    }

    private void center(GuiGraphics g, String s, int x, int w, int y, int c) {
        text(g, s, x + (w - this.font.width(s)) / 2, y, c);
    }

    private String fit(String s, int maxPx) {
        if (this.font.width(s) <= maxPx) return s;
        while (s.length() > 1 && this.font.width(s + "..") > maxPx) s = s.substring(0, s.length() - 1);
        return s + "..";
    }

    private int muted() { return mix(TEXT, cBg, 0.5f); }

    /** Registers a clickable area for the next click and tells whether the mouse is over it right now. */
    private boolean zone(int x, int y, int w, int h, Runnable r) {
        int y0 = Math.max(y, clipT), y1 = Math.min(y + h, clipB);
        if (y1 <= y0) return false;
        zones.add(new Zone(x, y0, w, y1 - y0, r));
        return mx >= x && mx < x + w && my >= y0 && my < y1;
    }

    /** Segmented control. */
    private void chips(GuiGraphics g, int x, int y, int w, int h, String[] names, int sel, IntConsumer on) {
        int gap = 2;
        int cwid = (w - gap * (names.length - 1)) / names.length;
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            int cxp = x + i * (cwid + gap);
            boolean hv = zone(cxp, y, cwid, h, () -> on.accept(idx));
            boolean s = i == sel;
            float hs = ease("chip" + x + "," + y + "," + i, s ? 1 : 0, 14);
            float hh = ease("chiph" + x + "," + y + "," + i, hv ? 1 : 0, 16);
            round(g, cxp, y, cwid, h, mix(mix(cLine, cCard, 0.5f), cAccent, 0.9f * hs + 0.25f * hh));
            if (hs < 0.95f) round(g, cxp + 1, y + 1, cwid - 2, h - 2, mix(mix(cCard, cBg, 0.25f), mix(cAccent, cBg, 0.55f), hs));
            center(g, fit(names[i], cwid - 2), cxp, cwid, y + (h - 8) / 2, mix(TEXT, cBg, hs));
        }
    }

    private void icon(GuiGraphics g, int i, int x, int y, int c) {
        switch (i) {
            case 0 -> {
                disc(g, x + 7, y + 7, 3, c);
                g.fill(x + 6, y, x + 8, y + 3, c);
                g.fill(x + 6, y + 11, x + 8, y + 14, c);
                g.fill(x, y + 6, x + 3, y + 8, c);
                g.fill(x + 11, y + 6, x + 14, y + 8, c);
                g.fill(x + 2, y + 2, x + 4, y + 4, c);
                g.fill(x + 10, y + 2, x + 12, y + 4, c);
                g.fill(x + 2, y + 10, x + 4, y + 12, c);
                g.fill(x + 10, y + 10, x + 12, y + 12, c);
            }
            case 1 -> {
                g.fill(x + 6, y + 1, x + 8, y + 13, c);
                g.fill(x + 1, y + 6, x + 13, y + 8, c);
            }
            case 2 -> {
                int[] kx = {8, 3, 9};
                for (int r = 0; r < 3; r++) {
                    g.fill(x, y + 2 + r * 5, x + 14, y + 3 + r * 5, c);
                    g.fill(x + kx[r], y + r * 5, x + kx[r] + 3, y + 5 + r * 5, c);
                }
            }
            default -> {
                disc(g, x + 4, y + 4, 3, c);
                disc(g, x + 10, y + 4, 3, c);
                disc(g, x + 4, y + 10, 3, c);
                disc(g, x + 10, y + 10, 3, c);
            }
        }
    }

    // ---------------- settings data ----------------
    private static int closest(int[] vals, int v) {
        int best = 0;
        for (int i = 0; i < vals.length; i++) if (Math.abs(vals[i] - v) < Math.abs(vals[best] - v)) best = i;
        return best;
    }

    private static String[] secs(int[] v) {
        String[] s = new String[v.length];
        for (int i = 0; i < v.length; i++) s[i] = v[i] + "s";
        return s;
    }

    private static String[] pct(int[] v) {
        String[] s = new String[v.length];
        for (int i = 0; i < v.length; i++) s[i] = v[i] + "%";
        return s;
    }

    private static Opt toggle(String label, java.util.function.BooleanSupplier get, java.util.function.Consumer<Boolean> set) {
        return new Opt(label, new String[]{"On", "Off"}, () -> get.getAsBoolean() ? 0 : 1, v -> set.accept(v == 0));
    }

    private static List<Opt> opts() {
        List<Opt> o = new ArrayList<>();
        o.add(new Opt("Menu size", pct(SCALE), () -> closest(SCALE, Config.uiScale), v -> Config.uiScale = SCALE[v]));
        o.add(new Opt("Layout", new String[]{"New", "Classic"}, () -> Config.layout, v -> Config.layout = v));
        o.add(new Opt("Tabs position (new)", new String[]{"Left", "Right", "Top"}, () -> Config.tabPos, v -> Config.tabPos = v));
        o.add(new Opt("Preview side (new)", new String[]{"Left", "Right", "Off"}, () -> Config.previewSide, v -> Config.previewSide = v));
        o.add(new Opt("Effect speed", pct(SPEED), () -> closest(SPEED, Config.speed), v -> Config.speed = SPEED[v]));
        o.add(new Opt("Effect size", new String[]{"Low", "Medium", "High"}, () -> Config.intensity, v -> Config.intensity = v));
        o.add(toggle("Sound", () -> Config.sound, v -> Config.sound = v));
        o.add(new Opt("Volume", new String[]{"Off", "25%", "50%", "75%", "100%"}, () -> closest(VOL, Config.volume), v -> Config.volume = VOL[v]));
        o.add(toggle("Kill popup card", () -> Config.popup, v -> Config.popup = v));
        o.add(toggle("Screen flash", () -> Config.flash, v -> Config.flash = v));
        o.add(toggle("Kill counter on top", () -> Config.counter, v -> Config.counter = v));
        o.add(new Opt("Counts kills on", new String[]{"Players", "Mobs", "Everything"}, () -> Config.targets, v -> Config.targets = v));
        o.add(new Opt("Streak resets after", secs(STREAK), () -> closest(STREAK, Config.streakSecs), v -> Config.streakSecs = STREAK[v]));
        o.add(toggle("Panel animation", () -> Config.anim, v -> Config.anim = v));
        o.add(toggle("Performance mode", () -> Config.lowPerf, v -> Config.lowPerf = v));
        o.add(new Opt("Creator head size", new String[]{"XS", "S", "M", "L", "XL"}, () -> closest(HEAD, Config.headSize), v -> Config.headSize = HEAD[v]));
        o.add(new Opt("Creator name size", new String[]{"Small", "Medium", "Normal"}, () -> closest(NAME, Config.nameScale), v -> Config.nameScale = NAME[v]));
        return o;
    }

    // ---------------- render ----------------
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        scale = Config.uiScale / 100f;
        mx = (int) (mouseX / scale);
        my = (int) (mouseY / scale);
        vw = (int) (this.width / scale);
        vh = (int) (this.height / scale);
        long now = System.nanoTime();
        dt = Math.min(0.05f, (now - lastNanos) / 1e9f);
        lastNanos = now;
        time += dt;
        openT = Math.min(1f, openT + dt * 3f);

        Theme th = Theme.byId(Config.theme);
        if (!colorsInit) { cAccent = th.accent(); cAccent2 = th.accent2(); cBg = th.bg(); cCard = th.card(); cLine = th.line(); colorsInit = true; }
        float k = Math.min(1f, dt * 6f);
        cAccent = mix(cAccent, th.accent(), k);
        cAccent2 = mix(cAccent2, th.accent2(), k);
        cBg = mix(cBg, th.bg(), k);
        cCard = mix(cCard, th.card(), k);
        cLine = mix(cLine, th.line(), k);

        live = zones;
        zones = new ArrayList<>();
        tip = null;

        boolean classic = Config.layout == 1;
        pw = Math.min(classic || Config.previewSide == 2 ? 560 : 640, vw - 16);
        ph = Math.min(390, vh - 16);
        px = (vw - pw) / 2;
        py = (vh - ph) / 2;
        int tabs = classic ? 0 : Config.tabPos;
        cx = px + (tabs == 0 ? 52 : 8);
        cw = pw - (tabs == 2 ? 16 : 60);
        top = py + (tabs == 2 ? 68 : 40);
        bottom = py + ph - 38;
        prevW = !classic && Config.previewSide != 2 && cw > 320 ? Math.min(140, cw / 3) : 0;
        if (prevW > 0) {
            cw -= prevW + 8;
            if (Config.previewSide == 0) { prevX = cx; cx += prevW + 8; }
            else prevX = cx + cw + 8;
        }

        super.render(g, mouseX, mouseY, partial);
        g.pose().pushMatrix();
        g.pose().scale(scale, scale);

        // glow + border + body
        float pulse = 0.5f + 0.5f * (float) Math.sin(time * 1.6f);
        for (int i = Config.lowPerf ? 0 : 5; i >= 1; i--) round(g, px - i, py - i, pw + 2 * i, ph + 2 * i, alpha(cAccent, (0.10f + 0.10f * pulse) / i));
        round(g, px, py, pw, ph, mix(cAccent, cBg, 0.45f));
        round(g, px + 1, py + 1, pw - 2, ph - 2, alpha(cBg, 0.97f));

        g.enableScissor(px + 1, py + 1, px + pw - 1, py + ph - 1);
        if (Config.anim && !Config.lowPerf) {
            fx.update(dt, th, pw, ph, 1);
            fx.draw(g, this.font, th, px, py, pw, ph);
        }
        int seg = 90, sx = px + (int) ((time * 70) % (pw + seg)) - seg;
        for (int i = 0; i < seg; i += 2) {
            int xx = sx + i;
            if (xx > px && xx < px + pw) g.fill(xx, py + 1, xx + 2, py + 2, alpha(cAccent2, (i / (float) seg) * 0.9f));
        }
        g.disableScissor();

        drawNav(g);
        drawHeader(g);

        if (prevW > 0) drawPreview(g);

        g.enableScissor(cx - 2, top - 2, cx + cw + 2, bottom + 2);
        clipT = top - 2;
        clipB = bottom + 2;
        switch (tab) {
            case 0 -> drawEffects(g);
            case 1 -> drawCustom(g);
            case 2 -> drawSettings(g);
            default -> drawThemes(g);
        }
        g.disableScissor();
        clipT = -10000;
        clipB = 10000;

        drawBottom(g);

        if (tip != null) {
            int w = this.font.width(tip) + 10;
            round(g, tipX, tipY, w, 16, cLine);
            round(g, tipX + 1, tipY + 1, w - 2, 14, cCard);
            text(g, tip, tipX + 5, tipY + 4, TEXT);
        }

        float o = 1f - openT;
        if (o > 0.01f) round(g, px, py, pw, ph, alpha(0x000000, o * o));
        g.pose().popMatrix();
    }

    private void drawNav(GuiGraphics g) {
        int pos = Config.layout == 1 ? 0 : Config.tabPos;
        if (pos == 2) round(g, px + 6, py + 34, pw - 12, 28, mix(cCard, cBg, 0.3f));
        else round(g, pos == 0 ? px + 6 : px + pw - 44, py + 34, 38, ph - 40, mix(cCard, cBg, 0.3f));

        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            int w = 34, h = pos == 2 ? 24 : 30;
            int x = pos == 0 ? px + 8 : pos == 1 ? px + pw - 42 : px + 8 + i * 38;
            int y = pos == 2 ? py + 36 : py + 40 + i * 34;
            boolean hv = zone(x, y, w, h, () -> { tab = idx; themeScroll = 0; setRow = 0; effRow = 0; });
            float sel = ease("tabsel" + i, tab == i ? 1 : 0, 14);
            float hh = ease("tabhov" + i, hv ? 1 : 0, 16);
            if (sel > 0.02f || hh > 0.02f) round(g, x, y, w, h, alpha(cAccent, Math.max(0.95f * sel, 0.14f * hh)));
            icon(g, i, x + 10, y + (h - 14) / 2, mix(TEXT, cBg, sel));
            if (hv) { tip = TABS[i]; tipX = pos == 0 ? x + 40 : pos == 1 ? x - this.font.width(TABS[i]) - 16 : x; tipY = pos == 2 ? y + h + 2 : y + 7; }
        }
    }

    private void drawHeader(GuiGraphics g) {
        // creator credit, always top left
        int hs = Config.headSize;
        var skin = Minecraft.getInstance().playerSkinRenderCache().getOrDefault(AUTHOR_PROFILE).playerSkin();
        PlayerFaceRenderer.draw(g, skin, px + 8, py + 7 + (20 - hs) / 2, hs);
        float ns = Config.nameScale / 100f;
        String credit = "Made by " + AUTHOR;
        g.pose().pushMatrix();
        g.pose().translate(px + 12 + hs, py + 17 - 4 * ns);
        g.pose().scale(ns, ns);
        text(g, credit, 0, 0, cAccent2);
        g.pose().popMatrix();
        int titleX = px + 22 + hs + Math.round(this.font.width(credit) * ns);
        bold(g, TABS[tab], titleX, py + 13, TEXT);

        int closeX = px + pw - 26;
        boolean hv = zone(closeX, py + 10, 16, 16, this::onClose);
        float hh = ease("closehov", hv ? 1 : 0, 16);
        round(g, closeX, py + 10, 16, 16, mix(cLine, cAccent, hh));
        round(g, closeX + 1, py + 11, 14, 14, mix(mix(cCard, cBg, 0.2f), cAccent, hh * 0.5f));
        center(g, "x", closeX, 16, py + 14, TEXT);

        if (!Config.counter) return;
        String st = "Kills " + Config.kills + "   Best streak " + Config.bestStreak;
        int w = this.font.width(st) + 16;
        int x = closeX - 8 - w;
        if (x < titleX + this.font.width(TABS[tab]) + 12) return;
        round(g, x, py + 8, w, 20, cLine);
        round(g, x + 1, py + 9, w - 2, 18, mix(cCard, cBg, 0.2f));
        text(g, st, x + 8, py + 14, TEXT);
    }

    /** Side panel: a looping 2D sketch of the selected effect. */
    private void drawPreview(GuiGraphics g) {
        KillEffects.Def d = KillEffects.def(Config.effect);
        int h = bottom - top;
        round(g, prevX, top, prevW, h, cLine);
        round(g, prevX + 1, top + 1, prevW - 2, h - 2, mix(cCard, cBg, 0.45f));
        center(g, fit(d.name(), prevW - 8), prevX, prevW, top + 6, cAccent2);
        center(g, "Preview", prevX, prevW, bottom - 12, muted());

        float mid = prevX + prevW / 2f, feet = top + h * 0.72f, body = feet - 16;
        g.fill((int) mid - 4, (int) feet - 32, (int) mid + 4, (int) feet - 24, alpha(cLine, 0.9f));
        g.fill((int) mid - 6, (int) feet - 23, (int) mid + 6, (int) feet, alpha(cLine, 0.9f));

        g.enableScissor(prevX + 2, top + 18, prevX + prevW - 2, bottom - 16);
        float tick = (time * 20f * Config.speed / 100f) % 40f;
        float r = prevW * 0.4f;
        for (int n = 0; n < d.layers().length; n++) {
            KillEffects.Layer ly = d.layers()[n];
            float age = (tick - ly.delay()) / 18f;
            if (age < 0 || age > 1) continue;
            int color = alpha(n % 2 == 0 ? d.c1() : d.c2(), 1 - age * age);
            int count = Math.min(24, ly.count());
            for (int i = 0; i < count; i++) {
                float f = i / (float) count;
                float a = f * 6.2832f, seed = (i * 0.618f + n * 0.37f) % 1f;
                float reach = r * age * (0.5f + 0.5f * seed);
                float x = mid, y = body;
                switch (ly.shape()) {
                    case KillEffects.RING -> { x += (float) Math.cos(a) * r * age; y += (float) Math.sin(a) * r * age * 0.35f; }
                    case KillEffects.RISE, KillEffects.COLUMN -> { x += (seed - 0.5f) * 24; y = feet - f * 30 - age * 40; }
                    case KillEffects.BOLT -> { x += (seed - 0.5f) * 8; y = top + 20 + (body - top - 20) * Math.min(1, age + f * 0.5f); }
                    case KillEffects.SPIRAL, KillEffects.HELIX -> { float s = a * 3 + age * 5; x += (float) Math.cos(s) * 18; y = feet - f * 52 - age * 10; }
                    case KillEffects.IMPLODE -> { x += (float) Math.cos(a) * r * (1 - age); y += (float) Math.sin(a) * r * (1 - age); }
                    case KillEffects.FOUNTAIN -> { x += (seed - 0.5f) * r * 1.6f * age; y = feet - 100 * age + 80 * age * age - f * 6; }
                    case KillEffects.DOME -> { x += (float) Math.cos(f * 3.1416f) * r * age; y = feet - (float) Math.sin(f * 3.1416f) * r * age; }
                    case KillEffects.STAR -> { float s = (i % 5) * 1.2566f; float q = r * age * (0.3f + f * 0.7f); x += (float) Math.cos(s) * q; y += (float) Math.sin(s) * q; }
                    case KillEffects.CROWN -> { x += (float) Math.cos(a) * 14; y = feet - 38 + (float) Math.sin(a) * 4 - (i % 4 == 0 ? 6 : 0) - age * 8; }
                    case KillEffects.POINT -> { x += (seed - 0.5f) * 14; y += ((f * 7) % 1f - 0.5f) * 14; }
                    default -> { x += (float) Math.cos(a + seed) * reach; y += (float) Math.sin(a + seed) * reach; }
                }
                g.fill((int) x, (int) y, (int) x + 2, (int) y + 2, color);
            }
        }
        g.disableScissor();
    }

    private void drawBottom(GuiGraphics g) {
        int y = py + ph - 30;
        boolean hv = zone(cx, y, 130, 22, () -> {
            // closes the panel so you can see the effect, then it reopens by itself
            KillTracker.previewAndReopen(Minecraft.getInstance(), this);
            status = "Played " + KillEffects.def(Config.effect).name();
        });
        float hh = ease("prevhov", hv ? 1 : 0, 16);
        round(g, cx, y, 130, 22, mix(cAccent, 0xFFFFFFFF, 0.25f * hh));
        round(g, cx + 1, y + 1, 128, 20, mix(mix(cBg, cAccent, 0.6f), cAccent, hh * 0.5f));
        center(g, "Preview effect", cx, 130, y + 7, 0xFFFFFFFF);

        int rw = 84;
        int rx = cx + cw - rw;
        boolean rv = zone(rx, y, rw, 22, () -> { Config.kills = 0; Config.bestStreak = 0; Config.save(); status = "Stats reset"; });
        float rh = ease("rsthov", rv ? 1 : 0, 16);
        round(g, rx, y, rw, 22, mix(cLine, cAccent, rh * 0.7f));
        round(g, rx + 1, y + 1, rw - 2, 20, mix(mix(cCard, cBg, 0.3f), cAccent, rh * 0.15f));
        center(g, "Reset stats", rx, rw, y + 7, TEXT);

        String s = status;
        text(g, fit(s, rx - (cx + 140) - 8), cx + 140, y + 7, muted());
    }

    // ---------------- tabs ----------------
    private static final int EFF_GAP = 6, INFO_H = 72;

    private int effCols() { return cw >= 380 ? 5 : 4; }

    private int effRows() { return (KillEffects.CUSTOM_BASE + effCols() - 1) / effCols(); }

    /** Card height: as tall as fits while still showing every row at once (34 to 62). */
    private int effCardH() {
        int rows = effRows();
        int h = (bottom - top - INFO_H - 4 - (rows - 1) * EFF_GAP) / rows;
        return Math.max(34, Math.min(62, h));
    }

    /** Rows shown at once. All of them when they fit; otherwise the grid scrolls. */
    private int effVis() {
        int fit = (bottom - top - INFO_H - 4 + EFF_GAP) / (effCardH() + EFF_GAP);
        return Math.max(2, Math.min(effRows(), fit));
    }

    private int effRowMax() {
        return Math.max(0, effRows() - effVis());
    }

    private void drawEffects(GuiGraphics g) {
        int cols = effCols(), gap = 6;
        int cwid = (cw - 6 - (cols - 1) * gap) / cols;
        int chh = effCardH();
        boolean small = chh < 52;
        effRow = Math.max(0, Math.min(effRowMax(), effRow));
        int first = effRow * cols, last = Math.min(KillEffects.CUSTOM_BASE, first + effVis() * cols);
        for (int i = first; i < last; i++) {
            final int idx = i;
            KillEffects.Def d = KillEffects.def(i);
            int x = cx + ((i - first) % cols) * (cwid + gap);
            int y = top + ((i - first) / cols) * (chh + gap);
            boolean sel = Config.effect == i;
            boolean hv = zone(x, y, cwid, chh, () -> { Config.effect = idx; Config.save(); status = "Selected " + d.name(); });
            float hs = ease("fx" + i, sel ? 1 : 0, 12);
            float hh = ease("fxh" + i, hv ? 1 : 0, 16);
            round(g, x, y, cwid, chh, mix(cLine, cAccent, 0.9f * hs + 0.35f * hh));
            round(g, x + 1, y + 1, cwid - 2, chh - 2, mix(mix(cCard, cBg, 0.15f), cAccent, 0.12f * hs));

            // little animated preview
            int mxc = x + cwid / 2, myc = y + (small ? 13 : 25);
            disc(g, mxc, myc, small ? 4 : 6, alpha(d.c1(), 0.28f));
            disc(g, mxc, myc, small ? 3 : 4, alpha(d.c1(), 0.9f));
            disc(g, mxc, myc, small ? 1 : 2, d.c2());
            for (int p = 0; p < (Config.lowPerf ? 0 : 6); p++) {
                double ang = time * 1.1 + p * Math.PI / 3;
                double rad = (small ? 0.62 : 1.0) * (9 + 7 * (0.5 + 0.5 * Math.sin(time * 2.2 + p * 0.9)));
                int dx = (int) Math.round(Math.cos(ang) * rad), dy = (int) Math.round(Math.sin(ang) * rad);
                g.fill(mxc + dx, myc + dy, mxc + dx + 2, myc + dy + 2, p % 2 == 0 ? d.c1() : d.c2());
            }
            if (hv && this.font.width(d.name()) > cwid - 6) { tip = d.name(); tipX = x; tipY = y - 14; }
            center(g, fit(d.name(), cwid - 6), x, cwid, y + chh - (small ? 12 : 15), mix(TEXT, cAccent2, hs));
        }

        // scrollbar for the effects grid
        int maxRow = effRowMax();
        if (maxRow > 0) {
            int trackH = effVis() * (chh + gap) - gap;
            int barH = Math.max(14, trackH * effVis() / (maxRow + effVis()));
            int by = top + Math.round((trackH - barH) * (effRow / (float) maxRow));
            g.fill(cx + cw - 3, top, cx + cw - 1, top + trackH, alpha(cLine, 0.6f));
            g.fill(cx + cw - 3, by, cx + cw - 1, by + barH, cAccent);
        }

        // selected effect info
        int iy = top + effVis() * (chh + gap) + 2;
        int ih = bottom - iy;
        KillEffects.Def d = KillEffects.def(Config.effect);
        round(g, cx, iy, cw, ih, cLine);
        round(g, cx + 1, iy + 1, cw - 2, ih - 2, mix(cCard, cBg, 0.2f));
        g.fill(cx + 5, iy + 6, cx + 7, iy + 26, d.c1());
        bold(g, d.name(), cx + 12, iy + 6, cAccent2);
        text(g, fit(d.blurb(), cw - 24), cx + 12, iy + 18, muted());
        int rowY = iy + ih - 22;
        text(g, "Size", cx + 12, rowY + 6, muted());
        chips(g, cx + 44, rowY, 132, 18, new String[]{"Low", "Medium", "High"}, Config.intensity, v -> { Config.intensity = v; Config.save(); });
        text(g, "Sound", cx + 196, rowY + 6, muted());
        chips(g, cx + 232, rowY, 70, 18, new String[]{"On", "Off"}, Config.sound ? 0 : 1, v -> { Config.sound = v == 0; Config.save(); });
    }


    // ---------------- custom effects ----------------
    private int editIdx = 0;

    private void stepper(GuiGraphics g, int x, int by, int w, String value, Runnable prev, Runnable next) {
        for (int side = 0; side < 2; side++) {
            int bx = side == 0 ? x : x + w - 20;
            boolean hv = zone(bx, by, 20, 20, side == 0 ? prev : next);
            float hh = ease("st" + x + "," + by + "," + side, hv ? 1 : 0, 16);
            round(g, bx, by, 20, 20, mix(cLine, cAccent, 0.9f * hh));
            round(g, bx + 1, by + 1, 18, 18, mix(mix(cCard, cBg, 0.25f), cAccent, 0.3f * hh));
            center(g, side == 0 ? "<" : ">", bx, 20, by + 6, TEXT);
        }
        round(g, x + 22, by, w - 44, 20, cLine);
        round(g, x + 23, by + 1, w - 46, 18, mix(cCard, cBg, 0.2f));
        center(g, fit(value, w - 50), x + 22, w - 44, by + 6, cAccent2);
    }

    private static int wrap(int v, int lo, int hi) {
        return v > hi ? lo : v < lo ? hi : v;
    }

    private void drawCustom(GuiGraphics g) {
        List<Custom> list = Config.customs;
        if (editIdx >= list.size()) editIdx = list.size() - 1;
        if (editIdx < 0) editIdx = 0;

        text(g, "My effects", cx, top + 3, TEXT);
        // + New / Delete
        int nw = 52, dw = 52;
        int dx = cx + cw - dw, nx = dx - 6 - nw;
        boolean canNew = list.size() < Custom.MAX;
        boolean hn = zone(nx, top, nw, 16, () -> {
            if (list.size() >= Custom.MAX) return;
            list.add(new Custom());
            editIdx = list.size() - 1;
            Config.effect = KillEffects.CUSTOM_BASE + editIdx;
            Config.save();
            status = "Made a new custom effect";
        });
        boolean hd = zone(dx, top, dw, 16, () -> {
            if (list.isEmpty()) return;
            list.remove(editIdx);
            if (Config.themeBase > editIdx) Config.themeBase--;
            if (list.isEmpty() && Config.theme.equals("custom")) Config.theme = "void";
            if (Config.effect >= KillEffects.CUSTOM_BASE) Config.effect = list.isEmpty() ? 0 : KillEffects.CUSTOM_BASE + Math.min(editIdx, list.size() - 1);
            Config.save();
            status = "Deleted";
        });
        round(g, nx, top, nw, 16, mix(cLine, cAccent, hn && canNew ? 0.9f : 0.3f));
        round(g, nx + 1, top + 1, nw - 2, 14, mix(mix(cCard, cBg, 0.25f), cAccent, hn && canNew ? 0.4f : 0.1f));
        center(g, "+ New", nx, nw, top + 4, canNew ? TEXT : muted());
        round(g, dx, top, dw, 16, mix(cLine, 0xFFE0564F, hd && !list.isEmpty() ? 0.9f : 0.3f));
        round(g, dx + 1, top + 1, dw - 2, 14, mix(mix(cCard, cBg, 0.25f), 0xFFE0564F, hd && !list.isEmpty() ? 0.3f : 0.05f));
        center(g, "Delete", dx, dw, top + 4, list.isEmpty() ? muted() : TEXT);

        if (list.isEmpty()) {
            text(g, "No custom effects yet.", cx, top + 30, muted());
            text(g, "Press + New to make one: pick particles, a shape, an amount and a sound.", cx, top + 44, muted());
            return;
        }

        String[] nums = new String[list.size()];
        for (int i = 0; i < nums.length; i++) nums[i] = String.valueOf(i + 1);
        int chipsW = Math.min(cw, 34 * nums.length);
        int sel = Config.effect >= KillEffects.CUSTOM_BASE ? Config.effect - KillEffects.CUSTOM_BASE : -1;
        chips(g, cx, top + 20, chipsW, 18, nums, editIdx, v -> {
            editIdx = v;
            Config.effect = KillEffects.CUSTOM_BASE + v;
            Config.save();
        });
        Custom u = list.get(editIdx);
        boolean active = sel == editIdx;
        bold(g, u.name(), cx, top + 44, cAccent2);
        text(g, active ? "(selected for kills)" : "(press its number to use it)", cx + this.font.width(u.name()) + 14, top + 44, muted());

        int colw = (cw - 10) / 2;
        int x0 = cx, x1 = cx + colw + 10, y0 = top + 56, rowH = Math.max(26, Math.min(36, (bottom - y0) / 5));
        int np = Custom.PNAMES.length - 1;
        picker(g, x0, y0, colw, "Particle A", Custom.PNAMES, u.a, 1, v -> u.a = v);
        picker(g, x1, y0, colw, "Particle B", Custom.PNAMES, u.b, 0, v -> u.b = v);
        picker(g, x0, y0 + rowH, colw, "Particle C", Custom.PNAMES, u.c, 0, v -> u.c = v);
        picker(g, x1, y0 + rowH, colw, "Shape", Custom.SHAPES, u.shape, 0, v -> u.shape = v);
        picker(g, x0, y0 + rowH * 2, colw, "Amount", Custom.AMOUNTS, u.amount, 0, v -> u.amount = v);
        picker(g, x1, y0 + rowH * 2, colw, "Speed", Custom.SPEEDS, u.speed, 0, v -> u.speed = v);
        picker(g, x0, y0 + rowH * 3, colw, "Waves", new String[]{"0", "1", "2", "3"}, u.waves, 1, v -> u.waves = v);
        picker(g, x1, y0 + rowH * 3, colw, "Sound", Custom.SNAMES, u.sound, 0, v -> u.sound = v);
        picker(g, x0, y0 + rowH * 4, colw, "Sound pitch", Custom.PITCHES, u.pitch, 0, v -> u.pitch = v);
    }

    /** One-line "label < value >" row. */
    private void picker(GuiGraphics g, int x, int y, int w, String label, String[] names, int value, int min, IntConsumer set) {
        int lw = Math.min(64, w / 3);
        text(g, fit(label, lw - 2), x, y + 6, TEXT);
        stepper(g, x + lw, y, w - lw, names[value],
                () -> { set.accept(wrap(value - 1, min, names.length - 1)); Config.save(); },
                () -> { set.accept(wrap(value + 1, min, names.length - 1)); Config.save(); });
    }

    private int setRows() { return (opts().size() + 2) / 2; }

    private int setMax() { return Math.max(0, setRows() - (bottom - top) / 36); }

    private void drawSettings(GuiGraphics g) {
        List<Opt> list = opts();
        setRow = Math.max(0, Math.min(setMax(), setRow));
        int colw = (cw - 16) / 2;
        for (int i = 0; i <= list.size(); i++) {
            int x = cx + (i % 2) * (colw + 10);
            int y = top + (i / 2 - setRow) * 36 + 2;
            if (y < top || y > bottom - 20) continue;
            if (i == list.size()) {
                text(g, "Open menu key", x, y, TEXT);
                String key = binding ? "Press a key (Esc cancels)"
                        : InputConstants.Type.KEYSYM.getOrCreate(Config.openKey).getDisplayName().getString();
                chips(g, x, y + 12, colw, 20, new String[]{key}, binding ? 0 : -1, v -> binding = true);
                continue;
            }
            Opt o = list.get(i);
            text(g, fit(o.label(), colw), x, y, TEXT);
            chips(g, x, y + 12, colw, 20, o.names(), o.get().getAsInt(), v -> { o.set().accept(v); Config.save(); });
        }
        if (setMax() > 0) {
            int trackH = bottom - top, barH = Math.max(14, trackH * (setRows() - setMax()) / setRows());
            int by = top + (trackH - barH) * setRow / setMax();
            g.fill(cx + cw - 3, top, cx + cw - 1, bottom, alpha(cLine, 0.6f));
            g.fill(cx + cw - 3, by, cx + cw - 1, by + barH, cAccent);
        }
    }

    private static final int TH_H = 40, TH_GAP = 6, TH_COLS = 2;

    private int thW() { return (cw - 6 - TH_GAP * (TH_COLS - 1)) / TH_COLS; }

    private int thMax() {
        int rows = (Theme.ALL.size() + TH_COLS - 1) / TH_COLS;
        return Math.max(0, rows * (TH_H + TH_GAP) - (bottom - top));
    }

    private void drawThemes(GuiGraphics g) {
        themeScroll = Math.max(0, Math.min(thMax(), themeScroll));
        int tw = thW();
        for (int i = 0; i < Theme.ALL.size(); i++) {
            Theme t = Theme.ALL.get(i);
            if (t.id().equals("custom")) t = Theme.custom();
            final Theme pick = t;
            int x = cx + (i % TH_COLS) * (tw + TH_GAP);
            int y = top + (i / TH_COLS) * (TH_H + TH_GAP) - Math.round(themeScroll);
            if (y + TH_H < top || y > bottom) continue;
            boolean sel = t.id().equalsIgnoreCase(Config.theme);
            int zy = Math.max(y, top), zh = Math.min(y + TH_H, bottom) - zy;
            boolean hv = zone(x, zy, tw, zh, () -> {
                if (pick.id().equals("custom")) {
                    if (!Theme.unlocked()) { status = "Make a custom effect first"; return; }
                    // built from the selected custom effect, or the one open in the Custom tab
                    Config.themeBase = Config.effect >= KillEffects.CUSTOM_BASE ? Config.effect - KillEffects.CUSTOM_BASE : editIdx;
                    Config.effect = 0;
                }
                Config.theme = pick.id();
                Config.save();
                status = "Theme: " + pick.name();
            });
            float hs = ease("th" + i, sel ? 1 : 0, 12);
            float hh = ease("thh" + i, hv ? 1 : 0, 16);
            round(g, x, y, tw, TH_H, mix(t.line(), t.accent(), 0.95f * hs + 0.4f * hh));
            round(g, x + 1, y + 1, tw - 2, TH_H - 2, t.card());
            disc(g, x + 12, y + 13, 5, t.accent());
            disc(g, x + 12, y + 13, 2, t.accent2());
            g.fill(x + 22, y + 9, x + 24, y + 17, t.line());
            text(g, fit(t.name(), tw - 32), x + 28, y + 9, TEXT);
            text(g, fit(t.sub(), tw - 10), x + 6, y + 24, mix(TEXT, t.card(), 0.55f));
        }
        int max = thMax();
        if (max > 0) {
            int trackH = bottom - top;
            int barH = Math.max(14, trackH * trackH / (trackH + max));
            int by = top + Math.round((trackH - barH) * (themeScroll / max));
            g.fill(cx + cw - 3, top, cx + cw - 1, bottom, alpha(cLine, 0.6f));
            g.fill(cx + cw - 3, by, cx + cw - 1, by + barH, cAccent);
        }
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
        if (tab == 0) {
            effRow = Math.max(0, Math.min(effRowMax(), effRow - (int) Math.signum(scrollY)));
            return true;
        }
        if (tab == 2) {
            setRow = Math.max(0, Math.min(setMax(), setRow - (int) Math.signum(scrollY)));
            return true;
        }
        if (tab == 3) {
            themeScroll = Math.max(0, Math.min(thMax(), themeScroll - (float) Math.signum(scrollY) * 24f));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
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
