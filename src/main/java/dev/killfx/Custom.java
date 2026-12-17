package dev.killfx;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;

/** A user-made effect: up to two particle types, a shape, amount, speed and a sound. Saved in config/killfx.json. */
public final class Custom {
    public static final int MAX = 8;

    public static final String[] PNAMES = {"None", "Flame", "Soul Fire", "Smoke", "Explosion", "Firework", "End Rod", "Totem", "Portal",
            "Crit", "Magic Hit", "Lava", "Cloud", "Spark", "Soul", "Heart", "Angry", "Happy", "Snowflake", "Glow", "Poof"};
    public static final int[] PCOL = {0xFF888888, 0xFFFF9A2E, 0xFF2DD4BF, 0xFF9CA3AF, 0xFFFF7A1A, 0xFFF472B6, 0xFFE0F2FE, 0xFF4ADE80, 0xFFA855F7,
            0xFFFDE68A, 0xFF67E8F9, 0xFFEF4444, 0xFFE5E7EB, 0xFFFDE047, 0xFF22D3EE, 0xFFFB7185, 0xFFDC2626, 0xFF86EFAC, 0xFFBAE6FD, 0xFFFACC15, 0xFFD1D5DB};
    public static final ParticleOptions[] PARTS = {null, ParticleTypes.FLAME, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.SMOKE,
            ParticleTypes.EXPLOSION, ParticleTypes.FIREWORK, ParticleTypes.END_ROD, ParticleTypes.TOTEM_OF_UNDYING, ParticleTypes.PORTAL,
            ParticleTypes.CRIT, ParticleTypes.ENCHANTED_HIT, ParticleTypes.LAVA, ParticleTypes.CLOUD, ParticleTypes.ELECTRIC_SPARK,
            ParticleTypes.SOUL, ParticleTypes.HEART, ParticleTypes.ANGRY_VILLAGER, ParticleTypes.HAPPY_VILLAGER, ParticleTypes.SNOWFLAKE,
            ParticleTypes.GLOW, ParticleTypes.POOF};

    public static final String[] SHAPES = {"Burst", "Ring", "Rise", "Bolt", "Spiral", "Implode", "Fountain", "Column", "Point", "Dome", "Star", "Helix", "Crown"};
    public static final String[] AMOUNTS = {"Few", "Some", "Lots", "Tons"};
    public static final int[] AMOUNT_N = {12, 30, 60, 120};
    public static final String[] SPEEDS = {"Slow", "Normal", "Fast"};
    public static final double[] SPEED_V = {0.15, 0.35, 0.6};
    public static final String[] PITCHES = {"Low", "Normal", "High"};
    public static final float[] PITCH_V = {0.7f, 1.0f, 1.4f};

    public static final String[] SNAMES = {"None", "Boom", "Firework", "Thunder", "Totem", "Teleport", "Glass", "Sonic Boom",
            "Level Up", "XP Orb", "Anvil", "Dragon Growl", "Wither Break", "Bell"};
    public static final Object[] SOUNDS = {null, SoundEvents.GENERIC_EXPLODE, SoundEvents.FIREWORK_ROCKET_BLAST, SoundEvents.LIGHTNING_BOLT_THUNDER,
            SoundEvents.TOTEM_USE, SoundEvents.ENDERMAN_TELEPORT, SoundEvents.GLASS_BREAK, SoundEvents.WARDEN_SONIC_BOOM,
            SoundEvents.PLAYER_LEVELUP, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundEvents.ANVIL_LAND, SoundEvents.ENDER_DRAGON_GROWL,
            SoundEvents.WITHER_BREAK_BLOCK, SoundEvents.BELL_BLOCK};

    public int a = 1, b = 0, c = 0, waves = 1, shape = 0, amount = 1, speed = 1, sound = 1, pitch = 1;

    public String name() {
        return PNAMES[a] + (b > 0 ? " + " + PNAMES[b] : "") + (c > 0 ? " + " + PNAMES[c] : "") + " " + SHAPES[shape];
    }
}
