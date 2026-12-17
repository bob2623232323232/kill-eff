package dev.killfx;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Saved settings (config/killfx.json). */
public class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("killfx.json");

    // effect: 0-24 = theme effect, 25 = Random, 26+ = custom. layout: 0 new, 1 classic.
    // tabPos: 0 left, 1 right, 2 top. previewSide: 0 left, 1 right, 2 off. openKey: GLFW key code (74 = J).
    public static int effect = 0;
    public static int intensity = 1;
    public static int volume = 75;
    public static int targets = 0;
    public static int streakSecs = 8;
    public static int uiScale = 100;
    public static int layout = 0;
    public static int tabPos = 0;
    public static int previewSide = 1;
    public static int speed = 100;
    public static int headSize = 12;
    public static int nameScale = 100;
    public static int openKey = 74;
    public static boolean sound = true;
    public static boolean popup = true;
    public static boolean flash = true;
    public static boolean counter = true;
    public static boolean anim = true;
    public static boolean lowPerf = false;
    public static String theme = "void";
    /** Which custom effect "My Theme" is built from. */
    public static int themeBase = 0;
    public static int kills = 0;
    public static int bestStreak = 0;
    /** User-made effects. Effect index KillEffects.CUSTOM_BASE + n selects customs.get(n). */
    public static final List<Custom> customs = new ArrayList<>();

    private static int i(JsonObject o, String k, int def, int lo, int hi) {
        return o.has(k) ? Math.max(lo, Math.min(hi, o.get(k).getAsInt())) : def;
    }

    private static boolean b(JsonObject o, String k, boolean def) {
        return o.has(k) ? o.get(k).getAsBoolean() : def;
    }

    private static String theme_(JsonObject o) {
        return o.has("theme") ? o.get("theme").getAsString() : "";
    }

    public static void load() {
        try {
            if (!Files.exists(FILE)) return;
            JsonObject o = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            customs.clear();
            if (o.has("customs")) {
                for (var e : o.getAsJsonArray("customs")) {
                    if (customs.size() >= Custom.MAX) break;
                    JsonObject c = e.getAsJsonObject();
                    Custom u = new Custom();
                    u.a = i(c, "a", 1, 1, Custom.PNAMES.length - 1);
                    u.b = i(c, "b", 0, 0, Custom.PNAMES.length - 1);
                    u.c = i(c, "c", 0, 0, Custom.PNAMES.length - 1);
                    u.waves = i(c, "waves", 1, 1, 3);
                    u.shape = i(c, "shape", 0, 0, Custom.SHAPES.length - 1);
                    u.amount = i(c, "amount", 1, 0, Custom.AMOUNTS.length - 1);
                    u.speed = i(c, "speed", 1, 0, Custom.SPEEDS.length - 1);
                    u.sound = i(c, "sound", 1, 0, Custom.SNAMES.length - 1);
                    u.pitch = i(c, "pitch", 1, 0, Custom.PITCHES.length - 1);
                    customs.add(u);
                }
            }
            // Effects were replaced in version 3, so older selections reset.
            boolean old = !o.has("fxv") || o.get("fxv").getAsInt() < 3;
            effect = i(o, "effect", effect, 0, 999);
            intensity = i(o, "intensity", intensity, 0, 2);
            volume = i(o, "volume", volume, 0, 100);
            targets = i(o, "targets", targets, 0, 2);
            streakSecs = i(o, "streakSecs", streakSecs, 1, 60);
            uiScale = i(o, "uiScale", uiScale, 50, 100);
            layout = i(o, "layout", layout, 0, 1);
            tabPos = i(o, "tabPos", tabPos, 0, 2);
            previewSide = i(o, "previewSide", previewSide, 0, 2);
            speed = i(o, "speed", speed, 50, 200);
            headSize = i(o, "headSize", headSize, 8, 20);
            nameScale = i(o, "nameScale", nameScale, 60, 100);
            openKey = i(o, "openKey", openKey, 32, 348);
            sound = b(o, "sound", sound);
            popup = b(o, "popup", popup);
            flash = b(o, "flash", flash);
            counter = b(o, "counter", counter);
            anim = b(o, "anim", anim);
            lowPerf = b(o, "lowPerf", lowPerf);
            themeBase = i(o, "themeBase", themeBase, 0, Custom.MAX - 1);
            if (customs.isEmpty() && theme_(o).equals("custom")) o.addProperty("theme", "void");
            if (old) effect = 0;
            if (o.has("theme")) theme = o.get("theme").getAsString();
            kills = i(o, "kills", kills, 0, Integer.MAX_VALUE);
            bestStreak = i(o, "bestStreak", bestStreak, 0, Integer.MAX_VALUE);
        } catch (Exception e) {
            KillFxClient.LOG.warn("Could not read config", e);
        }
    }

    public static void save() {
        try {
            JsonObject o = new JsonObject();
            o.addProperty("fxv", 3);
            o.addProperty("themeBase", themeBase);
            o.addProperty("effect", effect);
            o.addProperty("intensity", intensity);
            o.addProperty("volume", volume);
            o.addProperty("targets", targets);
            o.addProperty("streakSecs", streakSecs);
            o.addProperty("uiScale", uiScale);
            o.addProperty("layout", layout);
            o.addProperty("tabPos", tabPos);
            o.addProperty("previewSide", previewSide);
            o.addProperty("speed", speed);
            o.addProperty("headSize", headSize);
            o.addProperty("nameScale", nameScale);
            o.addProperty("openKey", openKey);
            o.addProperty("sound", sound);
            o.addProperty("popup", popup);
            o.addProperty("flash", flash);
            o.addProperty("counter", counter);
            o.addProperty("anim", anim);
            o.addProperty("lowPerf", lowPerf);
            o.addProperty("theme", theme);
            o.addProperty("kills", kills);
            o.addProperty("bestStreak", bestStreak);
            JsonArray arr = new JsonArray();
            for (Custom u : customs) {
                JsonObject c = new JsonObject();
                c.addProperty("a", u.a); c.addProperty("b", u.b); c.addProperty("c", u.c); c.addProperty("waves", u.waves); c.addProperty("shape", u.shape); c.addProperty("amount", u.amount);
                c.addProperty("speed", u.speed); c.addProperty("sound", u.sound); c.addProperty("pitch", u.pitch);
                arr.add(c);
            }
            o.add("customs", arr);
            Files.writeString(FILE, GSON.toJson(o));
        } catch (Exception e) {
            KillFxClient.LOG.warn("Could not save config", e);
        }
    }
}
