package dev.killfx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;

import java.util.HashSet;
import java.util.Set;

/** Counts a kill only when the server says the killing damage was yours (melee or your own projectile). */
public final class KillTracker {
    /** Ids already counted, so one death is one kill. */
    private static final Set<Integer> COUNTED = new HashSet<>();
    private static long now = 0;
    private static long lastKill = -1_000_000;
    private static int streak = 0;
    private static Object lastLevel;

    private KillTracker() {}

    public static int streak() {
        return now - lastKill > Config.streakSecs * 20L ? 0 : streak;
    }

    private static boolean wanted(LivingEntity e) {
        if (e instanceof ArmorStand) return false;
        boolean player = e instanceof Player;
        return switch (Config.targets) {
            case 0 -> player;
            case 1 -> !player;
            default -> true;
        };
    }

    /** True for your hits and your arrows/tridents. False for TNT, creepers, fall, fire, lava and other players. */
    private static boolean mine(Minecraft mc, DamageSource src) {
        if (src == null || src.getEntity() != mc.player) return false;
        Entity direct = src.getDirectEntity();
        return direct == mc.player || direct instanceof Projectile;
    }

    private static Screen reopen;
    private static long playAt, reopenAt;

    /** Closes the panel, plays the selected effect, then brings the panel back a moment later. */
    public static void previewAndReopen(Minecraft mc, Screen panel) {
        if (mc.level == null || mc.player == null) { preview(mc); return; }
        reopen = panel;
        playAt = now + 6;
        reopenAt = now + 70;
        mc.setScreen(null);
    }

    public static void tick(Minecraft mc) {
        now++;
        KillEffects.tick(mc);
        if (reopen != null) {
            if (mc.level == null || mc.screen != null) reopen = null;
            else {
                if (playAt > 0 && now >= playAt) { playAt = 0; preview(mc); }
                if (now >= reopenAt) { Screen s = reopen; reopen = null; mc.setScreen(s); }
            }
        }
        if (mc.level != lastLevel) {
            COUNTED.clear();
            lastLevel = mc.level;
        }
        if (mc.level == null || mc.player == null) return;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity e) || e == mc.player) continue;
            if (!e.isDeadOrDying()) {
                COUNTED.remove(e.getId());
            } else if (COUNTED.add(e.getId()) && wanted(e) && mine(mc, e.getLastDamageSource())) {
                kill(mc, e);
            }
        }
    }

    private static void kill(Minecraft mc, LivingEntity e) {
        Config.kills++;
        streak = now - lastKill > Config.streakSecs * 20L ? 1 : streak + 1;
        lastKill = now;
        if (streak > Config.bestStreak) Config.bestStreak = streak;

        KillEffects.playSelected(mc.level, e.getX(), e.getY(), e.getZ(), e.getBbHeight());
        KillHud.show(e.getName().getString(), streak);
    }

    /** Plays the selected effect a few blocks in front of you. Does not count as a kill. */
    public static void preview(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            KillHud.show("Preview", 1);
            return;
        }
        double yaw = Math.toRadians(mc.player.getYRot()), pitch = Math.toRadians(mc.player.getXRot());
        double lx = -Math.sin(yaw) * Math.cos(pitch), ly = -Math.sin(pitch), lz = Math.cos(yaw) * Math.cos(pitch);
        double ex = mc.player.getX(), ey = mc.player.getEyeY(), ez = mc.player.getZ();
        KillEffects.playSelected(mc.level, ex + lx * 4, ey - 1.2 + ly * 4, ez + lz * 4, 1.8);
        KillHud.show("Preview", 1);
    }
}
