package dev.killfx;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Saved settings (config/killfx.json). */
public class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("killfx.json");

    // effect: index into KillEffects, KillEffects.RANDOM_IDX = Random. layout: 0 new, 1 classic.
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
    public static int kills = 0;
    public static int bestStreak = 0;
    private static int i(JsonObject o, String k, int def, int lo, int hi) {
        return o.has(k) ? Math.max(lo, Math.min(hi, o.get(k).getAsInt())) : def;
    }

    private static boolean b(JsonObject o, String k, boolean def) {
        return o.has(k) ? o.get(k).getAsBoolean() : def;
    }

    public static void load() {
        try {
            if (!Files.exists(FILE)) return;
            JsonObject o = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            // Effects were replaced in version 4, so older selections reset.
            boolean old = !o.has("fxv") || o.get("fxv").getAsInt() < 4;
            effect = i(o, "effect", effect, 0, KillEffects.RANDOM_IDX);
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
            if (old) effect = 0;
            // "Random" sat at 12 before more effects were added.
            else if (o.get("fxv").getAsInt() == 4 && effect == 12) effect = KillEffects.RANDOM_IDX;
            kills = i(o, "kills", kills, 0, Integer.MAX_VALUE);
            bestStreak = i(o, "bestStreak", bestStreak, 0, Integer.MAX_VALUE);
        } catch (Exception e) {
            KillFxClient.LOG.warn("Could not read config", e);
        }
    }

    public static void save() {
        try {
            JsonObject o = new JsonObject();
            o.addProperty("fxv", 5);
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
            o.addProperty("kills", kills);
            o.addProperty("bestStreak", bestStreak);
            Files.writeString(FILE, GSON.toJson(o));
        } catch (Exception e) {
            KillFxClient.LOG.warn("Could not save config", e);
        }
    }
}
