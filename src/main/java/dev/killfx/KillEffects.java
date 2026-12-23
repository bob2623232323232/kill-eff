package dev.killfx;

import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.item.component.FireworkExplosion;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.function.IntConsumer;

/** Kill effects. Each one is its own timed animation. */
public final class KillEffects {
    /** Shape of the little sketch in the menu. */
    public enum Sketch { BURST, RING, RISE, BOLT, SPIRAL, IMPLODE, FOUNTAIN }

    private interface Script { void play(Ctx c); }

    public record Def(String name, String blurb, int c1, int c2, Sketch sketch, Script script) {}

    private static final Def[] DEFS = {
            new Def("Nuke", "Blinding flash, shockwave and a mushroom cloud.", 0xFFFF7A1A, 0xFFFFD23F, Sketch.BURST, KillEffects::nuke),
            new Def("Thunder", "Lightning hammers the body.", 0xFF7DD3FC, 0xFFFFFFFF, Sketch.BOLT, KillEffects::thunder),
            new Def("Black Hole", "Everything gets sucked in, then blows out.", 0xFF9B5CFF, 0xFF312E81, Sketch.IMPLODE, KillEffects::blackHole),
            new Def("Fireworks", "A three-part firework finale.", 0xFFFF3DDC, 0xFF3DF2FF, Sketch.BURST, KillEffects::fireworks),
            new Def("Soul Ascend", "The soul spirals up and pops.", 0xFF22D3EE, 0xFFE0F2FE, Sketch.RISE, KillEffects::soul),
            new Def("Fire Tornado", "A spinning column of fire.", 0xFFF2762B, 0xFFEF4444, Sketch.SPIRAL, KillEffects::tornado),
            new Def("Ice Shatter", "Freezes them, then breaks apart.", 0xFF8FD3FF, 0xFFFFFFFF, Sketch.IMPLODE, KillEffects::ice),
            new Def("Sonic Boom", "Warden charge and beams.", 0xFF29E0C8, 0xFF0F766E, Sketch.RING, KillEffects::sonic),
            new Def("Blood Burst", "A heavy red splash.", 0xFFDC2626, 0xFF7F1D1D, Sketch.FOUNTAIN, KillEffects::blood),
            new Def("Angel", "Golden wings and a halo.", 0xFFFFC83D, 0xFFFFE9A6, Sketch.RISE, KillEffects::angel),
            new Def("Sakura", "A swirl of blossoms.", 0xFFFF8FB8, 0xFFFFD1E0, Sketch.SPIRAL, KillEffects::sakura),
            new Def("Jackpot", "Gold rains out of them.", 0xFFFFC83D, 0xFF4ADE80, Sketch.FOUNTAIN, KillEffects::jackpot),
            new Def("Meteor", "A burning rock drops on them.", 0xFFFF5A1F, 0xFFFFD23F, Sketch.BOLT, KillEffects::meteor),
            new Def("UFO", "Beamed up and gone.", 0xFF58FF8A, 0xFF9CA3AF, Sketch.RISE, KillEffects::ufo),
            new Def("Skull", "A giant skull rises over them.", 0xFFF1F5F9, 0xFFEF4444, Sketch.BURST, KillEffects::skull),
            new Def("Heartbreak", "A big heart that snaps in two.", 0xFFFF3D6E, 0xFFFF9BB5, Sketch.BURST, KillEffects::heartbreak),
            new Def("Tombstone", "A grave pops up where they fell.", 0xFF9CA3AF, 0xFF22D3EE, Sketch.RISE, KillEffects::tombstone),
            new Def("Rainbow", "A rainbow arches over the body.", 0xFFFF4D4D, 0xFF4DA6FF, Sketch.RING, KillEffects::rainbow),
            new Def("Rocket", "Launched into the sky, then boom.", 0xFFFF9A2E, 0xFF3DF2FF, Sketch.RISE, KillEffects::rocket),
            new Def("Disintegrate", "They crumble to ash and blow away.", 0xFF9CA3AF, 0xFFFF7A1A, Sketch.BURST, KillEffects::disintegrate)
    };

    public static final int COUNT = DEFS.length;
    public static final int RANDOM_IDX = COUNT;
    public static final int TOTAL = COUNT + 1;

    private static final Def RANDOM = new Def("Random", "A different effect every kill.", 0xFFE5E7EB, 0xFF9B5CFF, Sketch.BURST, c -> {});

    private static final Random R = new Random();
    private static final double[] MUL = {0.5, 1.0, 1.7};
    private static final double TAU = Math.PI * 2;

    private record Task(long at, ClientLevel level, Runnable run) {}

    private static final List<Task> TASKS = new ArrayList<>();
    private static long clock = 0;

    private KillEffects() {}

    public static Def def(int idx) {
        return idx == RANDOM_IDX ? RANDOM : DEFS[Math.max(0, Math.min(COUNT - 1, idx))];
    }

    public static void playSelected(ClientLevel l, double x, double y, double z, double h) {
        int idx = Config.effect == RANDOM_IDX ? R.nextInt(COUNT) : Config.effect;
        def(idx).script().play(new Ctx(l, x, y, z, h));
    }

    /** Runs the delayed frames of effects. */
    public static void tick(Minecraft mc) {
        clock++;
        if (TASKS.isEmpty()) return;
        List<Task> due = new ArrayList<>();
        for (Iterator<Task> it = TASKS.iterator(); it.hasNext(); ) {
            Task t = it.next();
            if (t.level != mc.level) it.remove();
            else if (clock >= t.at) { it.remove(); due.add(t); }
        }
        for (Task t : due) t.run.run();
    }

    /** The sound constants are Holders in 1.21.11; this accepts either form. */
    public static SoundEvent sound(Object o) {
        return o instanceof Holder<?> h ? (SoundEvent) h.value() : (SoundEvent) o;
    }

    private static DustParticleOptions dust(int rgb, float size) {
        return new DustParticleOptions(rgb & 0xFFFFFF, size);
    }

    /** Where and how one effect plays. */
    private static final class Ctx {
        final ClientLevel l;
        final double x, y, z, h, cy;

        Ctx(ClientLevel l, double x, double y, double z, double h) {
            this.l = l; this.x = x; this.y = y; this.z = z; this.h = h; this.cy = y + h * 0.5;
        }

        void at(int ticks, Runnable r) {
            if (ticks <= 0) r.run();
            else TASKS.add(new Task(clock + Math.max(1, Math.round(ticks * 100f / Config.speed)), l, r));
        }

        /** Calls frame(0..frames-1), one per tick. */
        void anim(int start, int frames, IntConsumer frame) {
            for (int i = 0; i < frames; i++) {
                final int f = i;
                at(start + i, () -> frame.accept(f));
            }
        }

        int n(int base) {
            double m = MUL[Math.max(0, Math.min(2, Config.intensity))];
            if (Config.lowPerf) m *= 0.5;
            return Math.max(1, (int) Math.round(base * m));
        }

        void p(ParticleOptions t, double px, double py, double pz, double vx, double vy, double vz) {
            double s = Config.speed / 100.0;
            l.addParticle(t, px, py, pz, vx * s, vy * s, vz * s);
        }

        void still(ParticleOptions t, double px, double py, double pz) {
            l.addParticle(t, px, py, pz, 0, 0, 0);
        }

        void sphere(ParticleOptions t, double py, int count, double speed) {
            for (int i = 0, k = n(count); i < k; i++) {
                double a = R.nextGaussian(), b = R.nextGaussian(), c = R.nextGaussian();
                double len = Math.sqrt(a * a + b * b + c * c);
                if (len < 1e-4) continue;
                double s = speed * (0.6 + R.nextDouble() * 0.4) / len;
                p(t, x, py, z, a * s, b * s, c * s);
            }
        }

        /** Ring flying outward. */
        void wave(ParticleOptions t, double py, int count, double speed) {
            for (int i = 0, k = n(count); i < k; i++) {
                double a = TAU * i / k;
                p(t, x, py, z, Math.cos(a) * speed, 0.01, Math.sin(a) * speed);
            }
        }

        /** Ring that stays where it is drawn. */
        void circle(ParticleOptions t, double py, double radius, int count) {
            for (int i = 0, k = n(count); i < k; i++) {
                double a = TAU * i / k;
                still(t, x + Math.cos(a) * radius, py, z + Math.sin(a) * radius);
            }
        }

        void cloud(ParticleOptions t, double py, int count, double spread, double vy) {
            for (int i = 0, k = n(count); i < k; i++) {
                p(t, x + R.nextGaussian() * spread, py + R.nextGaussian() * spread * 0.5, z + R.nextGaussian() * spread,
                        R.nextGaussian() * 0.01, vy, R.nextGaussian() * 0.01);
            }
        }

        void flash(int rgb) {
            if (Config.flash) still(ColorParticleOption.create(ParticleTypes.FLASH, 0xFF000000 | rgb), x, cy, z);
        }

        void snd(Object ev, float vol, float pitch) {
            if (!Config.sound || Config.volume <= 0) return;
            l.playLocalSound(x, cy, z, sound(ev), SoundSource.PLAYERS, vol * Config.volume / 100f, pitch, false);
        }

        /** A visual-only lightning bolt that exists on this client. */
        void bolt(double ox, double oz) {
            LightningBolt b = EntityType.LIGHTNING_BOLT.create(l, EntitySpawnReason.TRIGGERED);
            if (b == null) return;
            b.setVisualOnly(true);
            b.snapTo(x + ox, y, z + oz);
            l.addEntity(b);
        }

        /** Draws pixel art standing up and facing the viewer. Each non-space letter is one dot. */
        void art(String[] rows, double baseY, double pixel, java.util.function.IntFunction<ParticleOptions> colour, double shift) {
            double yaw = Math.toRadians(Minecraft.getInstance().player.getYRot());
            double rx = Math.cos(yaw), rz = Math.sin(yaw);
            for (int row = 0; row < rows.length; row++) {
                for (int col = 0; col < rows[row].length(); col++) {
                    char ch = rows[row].charAt(col);
                    if (ch == ' ') continue;
                    double off = (col - (rows[row].length() - 1) / 2.0) * pixel;
                    off += Math.signum(off) * shift;
                    still(colour.apply(ch), x + rx * off, baseY + (rows.length - 1 - row) * pixel, z + rz * off);
                }
            }
        }

        void firework(double ox, double oy, double oz, FireworkExplosion.Shape shape, int c1, int c2) {
            l.createFireworks(x + ox, y + oy, z + oz, 0, 0, 0,
                    List.of(new FireworkExplosion(shape, IntList.of(c1, c2), IntList.of(0xFFFFFF), true, true)));
        }
    }

    private static void nuke(Ctx c) {
        c.flash(0xFFE9A6);
        c.still(ParticleTypes.EXPLOSION_EMITTER, c.x, c.cy, c.z);
        c.snd(SoundEvents.GENERIC_EXPLODE, 1.4f, 0.6f);
        c.sphere(ParticleTypes.FLAME, c.cy, 90, 0.7);
        c.anim(1, 8, f -> c.circle(dust(f < 4 ? 0xFFD23F : 0xFF7A1A, 2.5f), c.y + 0.15, 0.8 + f * 0.8, 36 + f * 6));
        c.anim(3, 16, f -> c.cloud(ParticleTypes.CAMPFIRE_COSY_SMOKE, c.y + 0.3 + f * 0.25, 4, 0.18, 0.05));
        c.anim(12, 8, f -> {
            double r = 0.5 + f * 0.3;
            c.circle(dust(0xFF5A1F, 3f), c.y + 4.2 + f * 0.08, r, 22);
            c.cloud(ParticleTypes.LARGE_SMOKE, c.y + 4.4, 10, r * 0.5, 0.03);
            c.cloud(ParticleTypes.FLAME, c.y + 4.1, 5, r * 0.4, 0.01);
        });
        c.at(12, () -> c.snd(SoundEvents.GENERIC_EXPLODE, 0.9f, 0.5f));
    }

    private static void thunder(Ctx c) {
        c.anim(0, 8, f -> c.circle(ParticleTypes.ELECTRIC_SPARK, c.y + 0.1, 2.4 - f * 0.3, 24));
        c.at(8, () -> {
            c.bolt(0, 0);
            c.flash(0xBFE9FF);
            c.sphere(ParticleTypes.ELECTRIC_SPARK, c.cy, 110, 1.1);
            c.wave(ParticleTypes.CLOUD, c.y + 0.1, 40, 0.35);
            c.snd(SoundEvents.TRIDENT_THUNDER, 1.2f, 1.0f);
        });
        c.at(16, () -> c.bolt(1.8, 1.0));
        c.at(21, () -> c.bolt(-1.5, -1.4));
        c.anim(10, 14, f -> c.cloud(ParticleTypes.ELECTRIC_SPARK, c.cy, 8, 0.5, 0.02));
    }

    private static void blackHole(Ctx c) {
        c.snd(SoundEvents.WARDEN_SONIC_CHARGE, 1.0f, 0.7f);
        c.anim(0, 24, f -> {
            double t = f / 24.0, r = 3.2 * (1 - t) + 0.2;
            for (int arm = 0, arms = c.n(5); arm < arms; arm++) {
                double a = TAU * arm / arms + f * 0.45;
                c.still(dust(0x9B5CFF, 1.6f), c.x + Math.cos(a) * r, c.cy + Math.sin(a * 2) * 0.3 * (1 - t), c.z + Math.sin(a) * r);
                c.p(ParticleTypes.REVERSE_PORTAL, c.x + Math.cos(a + 0.6) * r, c.cy, c.z + Math.sin(a + 0.6) * r,
                        -Math.cos(a) * 0.1, 0, -Math.sin(a) * 0.1);
            }
            c.cloud(dust(0x0B0614, 3.5f), c.cy, 6, 0.12, 0);
        });
        c.at(25, () -> {
            c.flash(0x9B5CFF);
            c.sphere(ParticleTypes.END_ROD, c.cy, 90, 0.6);
            c.wave(ParticleTypes.PORTAL, c.cy, 60, 1.2);
            c.still(ParticleTypes.EXPLOSION, c.x, c.cy, c.z);
            c.snd(SoundEvents.WARDEN_SONIC_BOOM, 1.0f, 1.3f);
        });
    }

    private static void fireworks(Ctx c) {
        c.firework(0, c.h * 0.5, 0, FireworkExplosion.Shape.LARGE_BALL, 0xFF3DDC, 0x3DF2FF);
        c.at(8, () -> c.firework(1.2, c.h + 1.5, 0.6, FireworkExplosion.Shape.STAR, 0xFFD23F, 0xFF7A1A));
        c.at(14, () -> c.firework(-1.2, c.h + 2.0, -0.6, FireworkExplosion.Shape.BURST, 0x58D26F, 0x9B5CFF));
        c.anim(0, 14, f -> c.cloud(ParticleTypes.FIREWORK, c.y + f * 0.2, 4, 0.1, 0.02));
    }

    private static void soul(Ctx c) {
        c.snd(SoundEvents.SCULK_SHRIEKER_SHRIEK, 0.5f, 1.8f);
        c.wave(ParticleTypes.SOUL_FIRE_FLAME, c.y + 0.1, 36, 0.18);
        c.anim(0, 28, f -> {
            double py = c.y + 0.3 + f * 0.15, a = f * 0.5;
            for (int s = 0; s < 3; s++) {
                double b = a + TAU * s / 3;
                c.p(ParticleTypes.SOUL_FIRE_FLAME, c.x + Math.cos(b) * 0.6, py, c.z + Math.sin(b) * 0.6, 0, 0.02, 0);
            }
            c.cloud(ParticleTypes.SOUL, py, 2, 0.1, 0.04);
        });
        c.at(29, () -> {
            c.sphere(ParticleTypes.END_ROD, c.y + 4.6, 50, 0.25);
            c.snd(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 1.2f);
        });
    }

    private static void tornado(Ctx c) {
        c.snd(SoundEvents.FIRECHARGE_USE, 1.0f, 0.7f);
        c.anim(0, 30, f -> {
            for (int i = 0, k = c.n(14); i < k; i++) {
                double t = i / (double) k, r = 0.25 + t * 1.5, a = f * 0.55 + t * TAU * 2;
                c.p(i % 4 == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.FLAME,
                        c.x + Math.cos(a) * r, c.y + t * 4, c.z + Math.sin(a) * r,
                        -Math.sin(a) * 0.12, 0.04, Math.cos(a) * 0.12);
            }
            if (f % 6 == 0) c.cloud(ParticleTypes.LAVA, c.y + 0.3, 6, 0.4, 0);
        });
        c.at(15, () -> c.snd(SoundEvents.FIRECHARGE_USE, 0.9f, 0.5f));
    }

    private static void ice(Ctx c) {
        c.snd(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 0.6f);
        c.anim(0, 14, f -> {
            double py = c.y + (c.h + 0.3) * f / 13.0;
            c.circle(dust(0xBFEFFF, 1.5f), py, 0.7, 20);
            c.cloud(ParticleTypes.SNOWFLAKE, py, 4, 0.35, -0.01);
        });
        c.at(18, () -> {
            c.flash(0xDFF6FF);
            c.sphere(ParticleTypes.ITEM_SNOWBALL, c.cy, 90, 0.5);
            c.sphere(ParticleTypes.SNOWFLAKE, c.cy, 60, 0.35);
            c.sphere(ParticleTypes.END_ROD, c.cy, 25, 0.45);
            c.snd(SoundEvents.GLASS_BREAK, 1.4f, 0.8f);
        });
    }

    private static void sonic(Ctx c) {
        c.snd(SoundEvents.WARDEN_SONIC_CHARGE, 1.0f, 1.4f);
        c.anim(0, 12, f -> c.circle(dust(0x29E0C8, 1.5f), c.cy, 2.6 - f * 0.2, 28));
        c.at(13, () -> {
            c.flash(0x29E0C8);
            c.snd(SoundEvents.WARDEN_SONIC_BOOM, 1.2f, 1.0f);
            c.sphere(ParticleTypes.SCULK_CHARGE_POP, c.cy, 50, 0.3);
        });
        c.anim(13, 5, f -> {
            double r = 0.8 + f * 1.2;
            for (int d = 0; d < 4; d++) {
                double a = TAU * d / 4;
                c.still(ParticleTypes.SONIC_BOOM, c.x + Math.cos(a) * r, c.cy, c.z + Math.sin(a) * r);
            }
            c.wave(ParticleTypes.SCULK_SOUL, c.y + 0.1, 16, 0.15 + f * 0.04);
        });
    }

    private static void blood(Ctx c) {
        c.snd(SoundEvents.PLAYER_SPLASH, 0.9f, 0.6f);
        c.anim(0, 10, f -> {
            for (int i = 0, k = c.n(45); i < k; i++) {
                double a = R.nextDouble() * TAU, r = R.nextDouble() * (0.3 + f * 0.18);
                double py = c.cy + Math.sin(f / 9.0 * Math.PI) * 1.2 - f * 0.09 + R.nextGaussian() * 0.25;
                c.still(dust(R.nextBoolean() ? 0xFF1A1A : 0xC40C0C, 2.5f + R.nextFloat()),
                        c.x + Math.cos(a) * r, py, c.z + Math.sin(a) * r);
            }
        });
        c.anim(9, 10, f -> c.circle(dust(0xE01010, 3.5f), c.y + 0.1, 0.4 + f * 0.2, 20 + f * 2));
    }

    private static void angel(Ctx c) {
        c.snd(SoundEvents.BELL_BLOCK, 1.0f, 1.3f);
        c.anim(0, 24, f -> {
            double lift = f * 0.06, flap = 0.8 + 0.2 * Math.sin(f * 0.5);
            // wings face whoever is watching
            double yaw = Math.toRadians(Minecraft.getInstance().player.getYRot());
            double rx = Math.cos(yaw), rz = Math.sin(yaw);
            if (f % 2 == 0) for (int i = 1, k = c.n(16); i <= k; i++) {
                double t = i / (double) k, out = t * 2.0 * flap;
                double top = Math.sin(t * Math.PI * 0.8) * 1.1;
                for (int side = -1; side <= 1; side += 2) {
                    c.still(dust(0xFFFFFF, 2.2f), c.x + rx * out * side, c.cy + lift + top, c.z + rz * out * side);
                    c.still(dust(0xFFE9A6, 2f), c.x + rx * out * side, c.cy + lift + top - 0.45 * (1 - t * 0.5), c.z + rz * out * side);
                }
            }
            c.circle(dust(0xFFC83D, 2f), c.y + c.h + 0.5 + lift, 0.55, 18);
            if (f % 3 == 0) for (int side = -1; side <= 1; side += 2)
                c.still(ParticleTypes.END_ROD, c.x + rx * 2.0 * flap * side, c.cy + lift + 0.7, c.z + rz * 2.0 * flap * side);
        });
        c.at(25, () -> {
            c.sphere(ParticleTypes.END_ROD, c.cy + 1.5, 45, 0.2);
            c.snd(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 1.6f);
        });
    }

    private static void sakura(Ctx c) {
        c.snd(SoundEvents.CHERRY_LEAVES_BREAK, 1.4f, 1.0f);
        c.anim(0, 24, f -> {
            double a = f * 0.45, r = 0.4 + f * 0.08;
            for (int s = 0; s < 6; s++) {
                double b = a + TAU * s / 6;
                double px = c.x + Math.cos(b) * r, pz = c.z + Math.sin(b) * r, py = c.y + 0.2 + f * 0.1;
                c.still(dust(0xFF8FB8, 3f), px, py, pz);
                c.still(dust(0xFFD1E0, 2f), px, py + 0.25, pz);
                c.p(ParticleTypes.CHERRY_LEAVES, px, py + 0.4, pz, 0, 0, 0);
            }
        });
        c.at(24, () -> {
            c.cloud(ParticleTypes.CHERRY_LEAVES, c.y + 3, 70, 1.0, 0);
            c.cloud(ParticleTypes.HEART, c.y + 2.4, 18, 0.8, 0.02);
            c.sphere(dust(0xFF8FB8, 3f), c.y + 2.6, 80, 1.5);
            c.sphere(ParticleTypes.END_ROD, c.y + 2.6, 30, 0.18);
            c.snd(SoundEvents.PLAYER_LEVELUP, 0.6f, 1.6f);
        });
    }

    private static void jackpot(Ctx c) {
        c.snd(SoundEvents.TOTEM_USE, 0.7f, 1.2f);
        c.anim(0, 14, f -> {
            for (int i = 0, k = c.n(10); i < k; i++) {
                double a = R.nextDouble() * TAU, s = 0.05 + R.nextDouble() * 0.2;
                c.p(ParticleTypes.TOTEM_OF_UNDYING, c.x, c.cy, c.z, Math.cos(a) * s, 0.4 + R.nextDouble() * 0.3, Math.sin(a) * s);
            }
            c.cloud(dust(0xFFD21F, 3f), c.y + 2.8 - f * 0.15, 18, 0.9, 0);
            c.sphere(ParticleTypes.WAX_ON, c.cy, 14, 1.4);
            c.cloud(ParticleTypes.END_ROD, c.y + 1.5 + f * 0.12, 2, 0.6, 0.03);
            if (f % 3 == 0) c.snd(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7f, 0.8f + f * 0.07f);
        });
    }

    private static void meteor(Ctx c) {
        c.snd(SoundEvents.FIRECHARGE_USE, 1.0f, 0.5f);
        c.anim(0, 16, f -> {
            double t = 1 - f / 15.0, px = c.x + t * 4, py = c.cy + t * 6;
            for (int i = 0, k = c.n(14); i < k; i++)
                c.still(dust(i % 2 == 0 ? 0x5A2A12 : 0xFF5A1F, 3.5f),
                        px + R.nextGaussian() * 0.18, py + R.nextGaussian() * 0.18, c.z + R.nextGaussian() * 0.18);
            for (int i = 0, k = c.n(8); i < k; i++)
                c.p(ParticleTypes.FLAME, px + R.nextGaussian() * 0.2, py + R.nextGaussian() * 0.2, c.z + R.nextGaussian() * 0.2, 0.06, 0.09, 0);
            c.circle(dust(0xFF2A00, 1.5f), c.y + 0.1, 1.4, 14);
        });
        c.at(16, () -> {
            c.flash(0xFFB15A);
            c.still(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 0.3, c.z);
            c.sphere(ParticleTypes.LAVA, c.y + 0.4, 50, 0.4);
            c.wave(ParticleTypes.FLAME, c.y + 0.15, 70, 0.55);
            c.wave(ParticleTypes.CAMPFIRE_COSY_SMOKE, c.y + 0.2, 24, 0.14);
            c.snd(SoundEvents.GENERIC_EXPLODE, 1.4f, 0.7f);
        });
    }

    private static void ufo(Ctx c) {
        c.snd(SoundEvents.BEACON_ACTIVATE, 1.0f, 1.6f);
        c.anim(0, 34, f -> {
            double sy = c.y + 4.3;
            if (f % 2 == 0) {
                c.circle(dust(0xB8C2D6, 2.2f), sy, 1.7, 30);
                c.circle(dust(0x8A94A8, 2.2f), sy + 0.3, 1.0, 18);
                c.circle(dust(0x7DF9E6, 2f), sy + 0.7, 0.45, 10);
                for (int i = 0; i < 6; i++) {
                    double a = TAU * i / 6 + f * 0.25;
                    c.still(ParticleTypes.END_ROD, c.x + Math.cos(a) * 1.7, sy - 0.1, c.z + Math.sin(a) * 1.7);
                }
                for (int k = 0; k < 6; k++) c.circle(dust(0x58FF8A, 1.2f), c.y + 0.1 + k * 0.7, 1.1 - k * 0.1, 12);
            }
            double py = c.y + 0.2 + f * 0.11;
            c.cloud(dust(0xEFFFF4, 2f), py, 8, 0.2, 0);
        });
        c.at(35, () -> {
            c.flash(0x58FF8A);
            c.sphere(ParticleTypes.END_ROD, c.y + 4.3, 70, 0.5);
            c.snd(SoundEvents.ENDERMAN_TELEPORT, 1.2f, 1.4f);
        });
    }

    private static final String[] SKULL = {
            "   #######   ",
            " ########### ",
            "#############",
            "#############",
            "##ooo###ooo##",
            "##ooo###ooo##",
            "#############",
            " ##### ##### ",
            "  #########  ",
            "  # # # # #  ",
            "  # # # # #  "};

    private static void skull(Ctx c) {
        c.snd(SoundEvents.WITHER_BREAK_BLOCK, 0.8f, 0.6f);
        c.anim(0, 30, f -> {
            if (f % 3 != 0) return;
            c.art(SKULL, c.y + 0.6 + Math.min(f, 18) * 0.08, 0.2,
                    ch -> ch == 'o' ? dust(0xFF1A1A, 2f) : dust(0xF1F5F9, 1.6f), 0);
        });
        c.at(32, () -> {
            c.sphere(ParticleTypes.SOUL, c.y + 3, 50, 0.25);
            c.sphere(ParticleTypes.LARGE_SMOKE, c.y + 3, 40, 0.15);
            c.snd(SoundEvents.ENDER_DRAGON_GROWL, 0.6f, 1.4f);
        });
    }

    private static final String[] HEART_ART = {
            "  ###   ###  ",
            " ##### ##### ",
            "#############",
            "#############",
            "#############",
            " ########### ",
            "  #########  ",
            "   #######   ",
            "    #####    ",
            "     ###     ",
            "      #      "};

    private static void heartbreak(Ctx c) {
        c.snd(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 1.4f);
        c.anim(0, 34, f -> {
            if (f % 3 != 0) return;
            double shift = f < 18 ? 0 : (f - 18) * 0.07;
            c.art(HEART_ART, c.y + 1.0 - (f < 24 ? 0 : (f - 24) * 0.06), 0.2, ch -> dust(0xFF2458, 1.8f), shift);
        });
        c.at(18, () -> {
            c.snd(SoundEvents.GLASS_BREAK, 1.2f, 0.7f);
            c.cloud(ParticleTypes.HEART, c.y + 2.6, 14, 0.5, 0.03);
        });
    }

    private static final String[] GRAVE = {
            "   #####   ",
            " ######### ",
            "###########",
            "#### o ####",
            "## ooooo ##",
            "#### o ####",
            "#### o ####",
            "###########",
            "###########"};

    private static void tombstone(Ctx c) {
        c.snd(SoundEvents.BELL_BLOCK, 1.2f, 0.6f);
        c.sphere(ParticleTypes.POOF, c.y + 0.3, 30, 0.2);
        c.anim(0, 34, f -> {
            if (f % 3 != 0) return;
            c.art(GRAVE, c.y + 0.15, 0.2 * Math.min(1, 0.3 + f / 12.0),
                    ch -> ch == 'o' ? dust(0x1F2430, 2f) : dust(0xA8B0BE, 1.8f), 0);
        });
        c.anim(8, 26, f -> {
            double a = f * 0.4;
            c.p(ParticleTypes.SOUL, c.x + Math.cos(a) * 1.3, c.y + 0.2, c.z + Math.sin(a) * 1.3, 0, 0.08, 0);
            c.cloud(ParticleTypes.SOUL_FIRE_FLAME, c.y + 0.15, 2, 0.6, 0.01);
        });
    }

    private static final int[] RAINBOW = {0xFF3030, 0xFF9A1F, 0xFFE81F, 0x37E05A, 0x2FA8FF, 0x9B5CFF};

    private static void rainbow(Ctx c) {
        c.snd(SoundEvents.PLAYER_LEVELUP, 0.9f, 1.3f);
        c.anim(0, 34, f -> {
            double yaw = Math.toRadians(Minecraft.getInstance().player.getYRot());
            double rx = Math.cos(yaw), rz = Math.sin(yaw);
            double reach = Math.PI * Math.min(1, f / 14.0);
            if (f % 2 == 0) for (int band = 0; band < RAINBOW.length; band++) {
                double r = 2.8 - band * 0.22;
                for (int i = 0, k = c.n(28); i <= k; i++) {
                    double a = Math.PI - reach * i / k;
                    c.still(dust(RAINBOW[band], 1.8f), c.x + rx * Math.cos(a) * r, c.y + 0.2 + Math.sin(a) * r, c.z + rz * Math.cos(a) * r);
                }
            }
            if (f % 4 == 0) c.cloud(ParticleTypes.END_ROD, c.y + 3.2, 3, 0.9, 0.01);
        });
    }

    private static void rocket(Ctx c) {
        c.snd(SoundEvents.FIREWORK_ROCKET_BLAST, 1.0f, 0.6f);
        c.anim(0, 18, f -> {
            double py = c.y + 0.2 + f * f * 0.017;
            c.cloud(dust(0xF1F5F9, 2.5f), py + 0.4, 8, 0.15, 0);
            for (int i = 0, k = c.n(10); i < k; i++)
                c.p(ParticleTypes.FLAME, c.x + R.nextGaussian() * 0.12, py, c.z + R.nextGaussian() * 0.12, R.nextGaussian() * 0.03, -0.18, R.nextGaussian() * 0.03);
            c.cloud(ParticleTypes.CAMPFIRE_COSY_SMOKE, py - 0.5, 2, 0.15, -0.02);
        });
        c.at(19, () -> {
            c.flash(0x3DF2FF);
            c.firework(0, 5.5, 0, FireworkExplosion.Shape.LARGE_BALL, 0xFF9A2E, 0x3DF2FF);
        });
    }

    private static void disintegrate(Ctx c) {
        c.snd(SoundEvents.SCULK_SHRIEKER_SHRIEK, 0.5f, 0.6f);
        c.anim(0, 30, f -> {
            double cut = c.y + c.h * (1 - f / 29.0);
            // what is left of the body, then the piece turning to ash at the top edge
            if (f % 2 == 0) for (double py = c.y + 0.1; py < cut; py += 0.18)
                c.cloud(dust(0x6B7280, 2f), py, 3, 0.15, 0);
            c.circle(dust(0xFF7A1A, 2f), cut, 0.4, 14);
            for (int i = 0, k = c.n(14); i < k; i++)
                c.p(i % 3 == 0 ? ParticleTypes.FLAME : ParticleTypes.POOF, c.x + R.nextGaussian() * 0.25, cut, c.z + R.nextGaussian() * 0.25,
                        0.08 + R.nextDouble() * 0.12, 0.02 + R.nextDouble() * 0.08, R.nextGaussian() * 0.03);
        });
    }
}
