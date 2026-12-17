package dev.killfx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import static net.minecraft.core.particles.ParticleTypes.*;

/** Kill effects: 25 motion patterns, each dressed in the current theme's particles, sounds and names. */
public final class KillEffects {
    public static final int COUNT = 25;
    public static final int RANDOM_IDX = COUNT;
    public static final int CUSTOM_BASE = COUNT + 1;

    /** slot = which of the theme's three particles. */
    record Layer(int slot, int shape, int count, double speed, int delay) {}

    record Set_(ParticleOptions[] parts, Object[] sounds, String[] names) {
        Set_(ParticleOptions[] parts, Object[] sounds, String names) { this(parts, sounds, names.split("\\|")); }
    }

    public record Def(String name, String blurb, int c1, int c2, Layer[] layers) {}

    static final int BURST = 0, RING = 1, RISE = 2, BOLT = 3, SPIRAL = 4, IMPLODE = 5, FOUNTAIN = 6, COLUMN = 7, POINT = 8,
            DOME = 9, STAR = 10, HELIX = 11, CROWN = 12;

    static final Layer[][] PATTERNS = {
            {new Layer(0, BURST, 50, .45, 0), new Layer(2, BURST, 16, .2, 0)},
            {new Layer(0, RING, 48, .4, 0), new Layer(1, RING, 32, .25, 3)},
            {new Layer(0, RISE, 34, .1, 0), new Layer(1, RISE, 18, .06, 4)},
            {new Layer(2, BOLT, 30, .5, 0), new Layer(0, BURST, 36, .4, 5)},
            {new Layer(0, SPIRAL, 60, .4, 0), new Layer(1, SPIRAL, 30, .2, 5)},
            {new Layer(0, IMPLODE, 60, .5, 0), new Layer(1, BURST, 30, .45, 10)},
            {new Layer(0, FOUNTAIN, 50, .4, 0), new Layer(1, FOUNTAIN, 24, .28, 4)},
            {new Layer(0, COLUMN, 40, .3, 0), new Layer(2, COLUMN, 20, .15, 3), new Layer(1, RING, 24, .3, 6)},
            {new Layer(1, POINT, 25, 0.0, 0), new Layer(0, BURST, 24, .2, 6)},
            {new Layer(0, DOME, 70, .35, 0), new Layer(1, RING, 30, .35, 0)},
            {new Layer(0, STAR, 60, .5, 0), new Layer(2, STAR, 30, .3, 4)},
            {new Layer(0, HELIX, 56, .4, 0), new Layer(1, HELIX, 40, .2, 6)},
            {new Layer(1, CROWN, 32, .4, 0), new Layer(0, CROWN, 32, .8, 6), new Layer(2, BURST, 12, .2, 10)},
            {new Layer(0, IMPLODE, 40, .4, 0), new Layer(2, IMPLODE, 30, .6, 4), new Layer(1, POINT, 20, 0.0, 9)},
            {new Layer(0, RING, 50, .7, 0), new Layer(2, RING, 30, .5, 4), new Layer(1, RING, 30, .3, 8)},
            {new Layer(0, RISE, 20, .15, 0), new Layer(1, SPIRAL, 40, .3, 4), new Layer(2, CROWN, 24, .5, 12)},
            {new Layer(2, BOLT, 40, .7, 0), new Layer(0, DOME, 40, .4, 8), new Layer(1, RING, 32, .5, 8)},
            {new Layer(0, FOUNTAIN, 40, .5, 0), new Layer(0, BURST, 60, .6, 8), new Layer(2, BURST, 20, .3, 8)},
            {new Layer(0, HELIX, 40, .3, 0), new Layer(1, RING, 30, .4, 3), new Layer(0, HELIX, 40, .3, 7), new Layer(2, RING, 30, .5, 10)},
            {new Layer(0, BURST, 30, .6, 0), new Layer(1, BURST, 30, .5, 4), new Layer(2, RISE, 16, .08, 8)},
            {new Layer(0, BURST, 30, .3, 0), new Layer(1, BURST, 30, .4, 8), new Layer(0, BURST, 30, .5, 16)},
            {new Layer(0, COLUMN, 30, .2, 0), new Layer(0, IMPLODE, 40, .4, 5), new Layer(1, DOME, 50, .4, 14)},
            {new Layer(1, STAR, 40, .45, 0), new Layer(0, RING, 40, .45, 5), new Layer(2, COLUMN, 30, .4, 10)},
            {new Layer(0, IMPLODE, 50, .5, 0), new Layer(2, BOLT, 30, .8, 8), new Layer(1, BURST, 50, .6, 11), new Layer(0, RING, 40, .6, 14)},
            {new Layer(0, RISE, 24, .12, 0), new Layer(0, SPIRAL, 40, .4, 4), new Layer(1, DOME, 60, .45, 12), new Layer(0, BURST, 60, .6, 16), new Layer(2, RING, 40, .7, 16)}
    };

    /** Same order as Theme.ALL. */
    private static final Set_[] SETS = {
            new Set_(new ParticleOptions[]{PORTAL, REVERSE_PORTAL, END_ROD},
                    new Object[]{SoundEvents.ENDERMAN_TELEPORT, SoundEvents.WARDEN_SONIC_BOOM, SoundEvents.AMETHYST_BLOCK_CHIME},
                    "Void Burst|Event Horizon|Rising Abyss|Starfall|Orbit|Singularity|Dark Geyser|Rift Pillar|Null Point|Night Dome|Dark Star|Twin Orbit|Hollow Crown|Collapse|Shockwave|Ascension|Meteor Rift|Supernova|Black Hole|Warp Jump|Echo Rings|Gravity Well|Star Gate|Oblivion|Big Bang"),
            new Set_(new ParticleOptions[]{FLAME, LAVA, LARGE_SMOKE},
                    new Object[]{SoundEvents.GENERIC_EXPLODE, SoundEvents.FIRECHARGE_USE, SoundEvents.FIREWORK_ROCKET_BLAST},
                    "Fire Burst|Flame Ring|Rising Heat|Fire Strike|Fire Twister|Backdraft|Lava Fountain|Flame Pillar|Hot Spot|Magma Dome|Blazing Star|Phoenix Helix|Fire Crown|Implosion Blaze|Heat Wave|Phoenix Rise|Meteor|Eruption|Cinder Storm|Napalm|Triple Flare|Furnace|Sun Seal|Hellfire|Inferno"),
            new Set_(new ParticleOptions[]{SNOWFLAKE, END_ROD, ITEM_SNOWBALL},
                    new Object[]{SoundEvents.GLASS_BREAK, SoundEvents.AMETHYST_BLOCK_CHIME, SoundEvents.ANVIL_LAND},
                    "Ice Burst|Frost Ring|Rising Chill|Hail Strike|Snow Twister|Deep Freeze|Snow Fountain|Ice Pillar|Cold Snap|Igloo|Snow Star|Frozen Helix|Ice Crown|Flash Freeze|Cold Wave|Spirit of Winter|Icicle Drop|Avalanche|Blizzard|Shatter|Triple Frost|Glacier|Snow Seal|Absolute Zero|Ice Age"),
            new Set_(new ParticleOptions[]{BUBBLE_POP, NAUTILUS, GLOW},
                    new Object[]{SoundEvents.PLAYER_SPLASH, SoundEvents.CONDUIT_ACTIVATE, SoundEvents.EXPERIENCE_ORB_PICKUP},
                    "Bubble Burst|Ripple|Bubble Rise|Deep Strike|Whirlpool|Undertow|Geyser|Water Spout|Pearl|Bubble Dome|Starfish|Kelp Helix|Coral Crown|Pressure Crush|Tidal Wave|Sea Spirit|Anchor Drop|Depth Charge|Maelstrom|Splashdown|Triple Tide|Abyssal Pull|Trident Seal|Leviathan|Tsunami"),
            new Set_(new ParticleOptions[]{ELECTRIC_SPARK, CLOUD, CRIT},
                    new Object[]{SoundEvents.LIGHTNING_BOLT_THUNDER, SoundEvents.TRIDENT_THUNDER, SoundEvents.GENERIC_EXPLODE},
                    "Spark Burst|Static Ring|Updraft|Lightning|Cyclone|Charge Up|Spark Fountain|Storm Pillar|Zap|Thunder Dome|Volt Star|Tesla Helix|Storm Crown|Magnet Pull|Thunder Clap|Ball Lightning|Sky Strike|Overload|Tornado|Short Circuit|Triple Bolt|Eye of the Storm|Thunder Seal|Tempest|Wrath of Sky"),
            new Set_(new ParticleOptions[]{CHERRY_LEAVES, HEART, END_ROD},
                    new Object[]{SoundEvents.CHERRY_LEAVES_BREAK, SoundEvents.AMETHYST_BLOCK_CHIME, SoundEvents.PLAYER_LEVELUP},
                    "Petal Burst|Blossom Ring|Rising Bloom|Petal Fall|Petal Twirl|Gather|Flower Fountain|Blossom Tree|Sweetheart|Bloom Dome|Five Petals|Love Helix|Flower Crown|Embrace|Spring Breeze|Spirit Bloom|Petal Rain|Full Bloom|Petal Storm|Heartbreak|Triple Blossom|Hanami|Sakura Seal|Eternal Spring|Grand Festival"),
            new Set_(new ParticleOptions[]{HAPPY_VILLAGER, COMPOSTER, SPORE_BLOSSOM_AIR},
                    new Object[]{SoundEvents.BONE_MEAL_USE, SoundEvents.PLAYER_LEVELUP, SoundEvents.BELL_BLOCK},
                    "Leaf Burst|Fairy Ring|Sprout|Branch Strike|Vine Twist|Root Grab|Seed Fountain|Great Oak|Seedling|Canopy|Clover|Vine Helix|Laurel|Overgrowth|Rustle|Forest Spirit|Acorn Drop|Wild Bloom|Leaf Storm|Compost|Triple Growth|Ancient Roots|Druid Seal|Gaia|World Tree"),
            new Set_(new ParticleOptions[]{WAX_OFF, WITCH, FIREWORK},
                    new Object[]{SoundEvents.FIREWORK_ROCKET_BLAST, SoundEvents.BEACON_ACTIVATE, SoundEvents.EXPERIENCE_ORB_PICKUP},
                    "Neon Burst|Laser Ring|Upload|Data Drop|Glitch Twist|Download|Pixel Fountain|Light Beam|Ping|Holo Dome|Arcade Star|DNA Code|Neon Halo|Zip File|Bass Drop|Respawn|Laser Strike|Game Over|Synthwave|Glitch Out|Triple Combo|Mainframe|Cyber Seal|System Crash|High Score"),
            new Set_(new ParticleOptions[]{WAX_ON, TOTEM_OF_UNDYING, ENCHANT},
                    new Object[]{SoundEvents.TOTEM_USE, SoundEvents.BELL_BLOCK, SoundEvents.PLAYER_LEVELUP},
                    "Gold Burst|Royal Ring|Tribute|Judgement|Golden Twirl|Tax Collector|Coin Fountain|Gold Pillar|Jewel|Palace Dome|Royal Star|Dynasty Helix|Coronation|Treasury|Royal Decree|Knighting|Heaven's Gift|Jackpot|Gold Rush|Crown Break|Triple Honor|Throne|Royal Seal|Emperor's Fall|Grand Victory"),
            new Set_(new ParticleOptions[]{SCULK_SOUL, SCULK_CHARGE_POP, SOUL_FIRE_FLAME},
                    new Object[]{SoundEvents.WARDEN_SONIC_BOOM, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundEvents.WARDEN_SONIC_CHARGE},
                    "Sculk Burst|Sculk Pulse|Soul Release|Soul Strike|Soul Spiral|Soul Drain|Soul Fountain|Catalyst|Heartbeat|Deep Dome|Sensor Star|Vein Helix|Shrieker Crown|Devour|Warden Roar|Lost Spirit|Echo Drop|Sculk Bloom|Soul Storm|Sonic Shatter|Triple Pulse|Ancient City|Warden Seal|Deep Dark|Sonic Boom"),
            new Set_(new ParticleOptions[]{SCULK_SOUL, SCULK_CHARGE_POP, SOUL},
                    new Object[]{SoundEvents.WARDEN_SONIC_BOOM, SoundEvents.WARDEN_SONIC_CHARGE, SoundEvents.SCULK_SHRIEKER_SHRIEK},
                    "Warden Burst|Warden Pulse|Warden Rise|Sonic Strike|Tendril Twist|Heart Drain|Sculk Geyser|Warden Pillar|Vibration|Warden Dome|Sensor Flash|Rib Helix|Antler Crown|Swallowed|Warden Roar|Warden Spirit|Ground Slam|Emergence|Warden Rage|Ribcage Break|Triple Heartbeat|Warden's Grip|Shrieker Seal|The Darkness|Sonic Beam")
    };

    private static final Random R = new Random();
    private static final double[] MUL = {0.5, 1.0, 1.7};

    private static final class Task {
        final long at; final ClientLevel level; final Runnable run;
        Task(long at, ClientLevel level, Runnable run) { this.at = at; this.level = level; this.run = run; }
    }

    private static final List<Task> TASKS = new ArrayList<>();
    private static long clock = 0;

    private KillEffects() {}

    /** Runs delayed parts of effects (second firework burst, lightning flash...). */
    public static void tick(Minecraft mc) {
        clock++;
        if (TASKS.isEmpty()) return;
        Iterator<Task> it = TASKS.iterator();
        List<Task> due = new ArrayList<>();
        while (it.hasNext()) {
            Task t = it.next();
            if (t.level != mc.level) it.remove();
            else if (clock >= t.at) { it.remove(); due.add(t); }
        }
        for (Task t : due) t.run.run();
    }

    private static void later(ClientLevel l, int ticks, Runnable r) {
        TASKS.add(new Task(clock + Math.max(1, Math.round(ticks * 100f / Config.speed)), l, r));
    }

    // ---------- helpers ----------
    private static int n(int base, double m) { return Math.max(1, (int) Math.round(base * m)); }

    private static void p(ClientLevel l, ParticleOptions t, double x, double y, double z, double vx, double vy, double vz) {
        double s = Config.speed / 100.0;
        l.addParticle(t, x, y, z, vx * s, vy * s, vz * s);
    }

    /** Particles flying out in every direction. */
    private static void sphere(ClientLevel l, ParticleOptions t, double x, double y, double z, int count, double speed) {
        for (int i = 0; i < count; i++) {
            double a = R.nextGaussian(), b = R.nextGaussian(), c = R.nextGaussian();
            double len = Math.sqrt(a * a + b * b + c * c);
            if (len < 1e-4) continue;
            double s = speed * (0.4 + R.nextDouble() * 0.6) / len;
            p(l, t, x, y, z, a * s, b * s, c * s);
        }
    }

    /** Flat ring of particles flying outward. */
    private static void ring(ClientLevel l, ParticleOptions t, double x, double y, double z, int count, double speed) {
        for (int i = 0; i < count; i++) {
            double a = Math.PI * 2 * i / count;
            p(l, t, x, y, z, Math.cos(a) * speed, 0.02, Math.sin(a) * speed);
        }
    }

    /** Particles spawned around the spot that drift upwards. */
    private static void rise(ClientLevel l, ParticleOptions t, double x, double y, double z, int count, double radius, double height, double vy) {
        for (int i = 0; i < count; i++) {
            p(l, t, x + (R.nextDouble() - 0.5) * 2 * radius, y + R.nextDouble() * height, z + (R.nextDouble() - 0.5) * 2 * radius,
                    (R.nextDouble() - 0.5) * 0.02, vy * (0.6 + R.nextDouble() * 0.8), (R.nextDouble() - 0.5) * 0.02);
        }
    }

    /** The sound constants are Holders in 1.21.11; this accepts either form. */
    private static SoundEvent unwrap(Object o) {
        return o instanceof Holder<?> h ? (SoundEvent) h.value() : (SoundEvent) o;
    }

    public static SoundEvent sound(Object o) { return unwrap(o); }

    private static void snd(ClientLevel l, double x, double y, double z, Object ev, float vol, float pitch) {
        if (!Config.sound || Config.volume <= 0) return;
        l.playLocalSound(x, y, z, unwrap(ev), SoundSource.PLAYERS, vol * Config.volume / 100f, pitch, false);
    }

    private static boolean mine() {
        return Config.theme.equals("custom") && Theme.unlocked();
    }

    /** "My Theme": the base custom effect's particles, thrown in the 25 movements. */
    private static Set_ set() {
        if (!mine()) return SETS[Math.min(Theme.indexOf(Config.theme), SETS.length - 1)];
        Custom u = Theme.base();
        ParticleOptions a = Custom.PARTS[u.a];
        ParticleOptions b = u.b > 0 ? Custom.PARTS[u.b] : a;
        ParticleOptions c = u.c > 0 ? Custom.PARTS[u.c] : b;
        Object snd = u.sound > 0 ? Custom.SOUNDS[u.sound] : null;
        String[] names = SETS[0].names().clone();
        for (int i = 0; i < names.length; i++) names[i] = "My " + names[i];
        return new Set_(new ParticleOptions[]{a, b, c}, new Object[]{snd, snd, snd}, names);
    }

    /** Warden charge-up, then boom beams going out four ways. */
    private static void sonicBeam(ClientLevel l, double x, double y, double z) {
        snd(l, x, y, z, SoundEvents.WARDEN_SONIC_CHARGE, 0.8f, 1.6f);
        for (int step = 0; step < 3; step++) {
            double r = step * 1.6;
            later(l, 5 + step * 2, () -> {
                p(l, SONIC_BOOM, x + r, y, z, 0, 0, 0);
                p(l, SONIC_BOOM, x - r, y, z, 0, 0, 0);
                p(l, SONIC_BOOM, x, y, z + r, 0, 0, 0);
                p(l, SONIC_BOOM, x, y, z - r, 0, 0, 0);
            });
        }
    }

    private static Layer[] customLayers(Custom u) {
        java.util.List<Layer> out = new ArrayList<>();
        int[] ids = {u.a, u.b, u.c};
        for (int w = 0; w < u.waves; w++)
            for (int k = 0; k < 3; k++)
                if (ids[k] > 0) out.add(new Layer(ids[k], u.shape, Custom.AMOUNT_N[u.amount], Custom.SPEED_V[u.speed], w * 7));
        return out.toArray(new Layer[0]);
    }

    /** Name, colours and layers for a config index in the current theme. */
    public static Def def(int idx) {
        Theme t = Theme.byId(Config.theme);
        if (idx >= CUSTOM_BASE && idx - CUSTOM_BASE < Config.customs.size()) {
            Custom u = Config.customs.get(idx - CUSTOM_BASE);
            return new Def(u.name(), "Your custom effect.", Custom.PCOL[u.a], Custom.PCOL[u.b > 0 ? u.b : u.a], customLayers(u));
        }
        if (idx == RANDOM_IDX) return new Def("Random", "A different effect every kill.", 0xFFE5E7EB, t.accent(), PATTERNS[0]);
        int i = Math.max(0, Math.min(COUNT - 1, idx));
        String name = set().names()[i];
        return new Def(name, t.name() + " effect " + (i + 1) + " of " + COUNT + ".", t.accent(), t.accent2(), PATTERNS[i]);
    }

    public static void playSelected(ClientLevel l, double x, double y, double z, double h) {
        int idx = Config.effect;
        if (idx == RANDOM_IDX) {
            idx = R.nextInt(COUNT + Config.customs.size());
            if (idx >= COUNT) idx++;
        }
        play(idx, l, x, y, z, h);
    }

    private static void play(int idx, ClientLevel l, double x, double y, double z, double h) {
        double m = MUL[Math.max(0, Math.min(2, Config.intensity))];
        double cy = y + h * 0.5;
        boolean custom = idx >= CUSTOM_BASE && idx - CUSTOM_BASE < Config.customs.size();
        Set_ set = set();
        for (Layer ly : def(idx).layers()) {
            ParticleOptions t = custom ? Custom.PARTS[ly.slot()] : set.parts()[ly.slot()];
            if (ly.delay() <= 0) layer(l, t, ly, x, y, z, h, m);
            else later(l, ly.delay(), () -> layer(l, t, ly, x, y, z, h, m));
        }
        if (custom) {
            Custom u = Config.customs.get(idx - CUSTOM_BASE);
            if (u.sound > 0) snd(l, x, cy, z, Custom.SOUNDS[u.sound], 1.0f, Custom.PITCH_V[u.pitch]);
        } else {
            int i = Math.max(0, Math.min(COUNT - 1, idx));
            if (set.sounds()[i % 3] != null)
                snd(l, x, cy, z, set.sounds()[i % 3], 0.9f, mine() ? Custom.PITCH_V[Theme.base().pitch] : 0.8f + (i % 5) * 0.12f);
            if (i == COUNT - 1 && (Config.theme.equals("warden") || Config.theme.equals("sculk"))) sonicBeam(l, x, cy, z);
        }
    }

    private static void layer(ClientLevel l, ParticleOptions t, Layer ly, double x, double y, double z, double h, double m) {
        double cy = y + h * 0.5, sp = ly.speed();
        int cnt = n(ly.count(), Config.lowPerf ? m * 0.5 : m);
        switch (ly.shape()) {
            case RING -> ring(l, t, x, cy, z, cnt, sp);
            case RISE -> rise(l, t, x, y, z, cnt, 0.4, h, sp);
            case BOLT -> {
                for (int i = 0; i < cnt; i++)
                    p(l, t, x + (R.nextDouble() - 0.5) * 0.4, cy + R.nextDouble() * 12, z + (R.nextDouble() - 0.5) * 0.4, 0, -sp, 0);
            }
            case SPIRAL -> {
                for (int i = 0; i < cnt; i++) {
                    double f = i / (double) cnt, ang = f * Math.PI * 6;
                    p(l, t, x + Math.cos(ang) * 0.6, y + f * (h + 0.6), z + Math.sin(ang) * 0.6,
                            -Math.sin(ang) * sp * 0.3, sp * 0.12, Math.cos(ang) * sp * 0.3);
                }
            }
            case IMPLODE -> implode(l, t, x, cy, z, cnt, 2.2, sp);
            case FOUNTAIN -> {
                for (int i = 0; i < cnt; i++) {
                    double a = R.nextDouble() * Math.PI * 2, s = R.nextDouble() * sp * 0.5;
                    p(l, t, x, y + 0.3, z, Math.cos(a) * s, sp * (0.8 + R.nextDouble() * 0.6), Math.sin(a) * s);
                }
            }
            case COLUMN -> {
                for (int i = 0; i < cnt; i++)
                    p(l, t, x + (R.nextDouble() - 0.5) * 0.3, y + R.nextDouble() * 1.5, z + (R.nextDouble() - 0.5) * 0.3, 0, sp * (0.6 + R.nextDouble() * 0.8), 0);
            }
            case POINT -> {
                for (int i = 0; i < cnt; i++)
                    p(l, t, x + (R.nextDouble() - 0.5) * 0.5, cy + (R.nextDouble() - 0.5) * 0.5, z + (R.nextDouble() - 0.5) * 0.5, 0, 0, 0);
            }
            case DOME -> {
                for (int i = 0; i < cnt; i++) {
                    double a = R.nextDouble() * Math.PI * 2, b = R.nextDouble() * Math.PI / 2;
                    p(l, t, x, y + 0.1, z, Math.cos(a) * Math.cos(b) * sp, Math.sin(b) * sp, Math.sin(a) * Math.cos(b) * sp);
                }
            }
            case STAR -> {
                for (int i = 0; i < cnt; i++) {
                    double a = Math.PI * 2 * (i % 5) / 5, s = sp * (0.2 + 0.8 * (i / 5) / Math.max(1.0, cnt / 5));
                    p(l, t, x, cy, z, Math.cos(a) * s, 0.01, Math.sin(a) * s);
                }
            }
            case HELIX -> {
                for (int i = 0; i < cnt; i++) {
                    double f = i / (double) cnt, a = f * Math.PI * 4 + (i % 2) * Math.PI;
                    p(l, t, x + Math.cos(a) * 0.7, y + f * (h + 1), z + Math.sin(a) * 0.7, 0, sp * 0.1, 0);
                }
            }
            case CROWN -> {
                for (int i = 0; i < cnt; i++) {
                    double a = Math.PI * 2 * i / cnt;
                    p(l, t, x + Math.cos(a) * 0.55, y + h + 0.2 + (i % 4 == 0 ? 0.3 : 0), z + Math.sin(a) * 0.55, 0, sp * 0.08, 0);
                }
            }
            default -> sphere(l, t, x, cy, z, cnt, sp);
        }
    }

    /** Particles that start on a shell around the spot and fly inward. */
    private static void implode(ClientLevel l, ParticleOptions t, double x, double y, double z, int count, double radius, double speed) {
        for (int i = 0; i < count; i++) {
            double a = R.nextGaussian(), b = R.nextGaussian(), c = R.nextGaussian();
            double len = Math.sqrt(a * a + b * b + c * c);
            if (len < 1e-4) continue;
            a /= len; b /= len; c /= len;
            double r = radius * (0.6 + R.nextDouble() * 0.4);
            p(l, t, x + a * r, y + b * r, z + c * r, -a * speed * 0.35, -b * speed * 0.35, -c * speed * 0.35);
        }
    }
}
