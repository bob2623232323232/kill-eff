package dev.killfx;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;

/** Only compiled into the recording run: plays every effect on a dummy, one after another. */
final class Demo {
    private static final int START = 300, TOUR = 260, EACH = 44;
    private static KillScreen menu;
    private static int t = 0;
    private static ArmorStand dummy;
    private static double x, y, z;

    static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.getSingleplayerServer() == null || mc.screen != null && mc.screen != menu) return;
        t++;
        if (t == 40) {
            x = Math.floor(mc.player.getX()) + 0.5;
            y = 160;
            z = Math.floor(mc.player.getZ()) + 0.5;
            int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
            var server = mc.getSingleplayerServer();
            server.execute(() -> {
                for (String cmd : new String[]{
                        "gamemode creative @a",
                        "fill " + (bx - 14) + " 159 " + (bz - 4) + " " + (bx + 14) + " 159 " + (bz + 20) + " minecraft:smooth_stone",
                        "tp @a " + x + " 160 " + z + " 0 -6",
                        "gamerule advance_time false",
                        "time set 12000",
                        "weather clear",
                        "kill @e[type=!player]"})
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), cmd);
            });
        }
        if (t == 200) KillFxClient.LOG.info("KILLFX-DEMO start");
        if (t < START) return;
        // first a tour of the menu
        int m = t - START;
        if (m < TOUR) {
            if (m == 0) { menu = new KillScreen(null); Config.effect = 0; mc.setScreen(menu); }
            if (m == 40) Config.effect = 26;
            if (m == 65) menu.scrollGoal = 130;
            if (m == 95) { Config.effect = 29; menu.scrollGoal = 400; }
            if (m == 125) { menu.cat = 2; menu.scrollGoal = 0; menu.scroll = 0; Config.effect = 22; }
            if (m == 160) { menu.cat = 4; Config.effect = 25; }
            if (m == 195) menu.tab = 1;
            if (m == TOUR - 2) mc.setScreen(null);
            return;
        }
        int i = (m - TOUR) / EACH, step = (m - TOUR) % EACH;
        if (i >= KillEffects.COUNT) {
            if (i == KillEffects.COUNT && step == 0) KillFxClient.LOG.info("KILLFX-DEMO done");
            return;
        }
        if (step == 0) {
            mc.gui.getChat().clearMessages(false);
            dummy = EntityType.ARMOR_STAND.create(mc.level, EntitySpawnReason.TRIGGERED);
            if (dummy != null) {
                dummy.snapTo(x, 160, z + 7, 180, 0);
                mc.level.addEntity(dummy);
            }
        }
        if (step == 10) {
            if (dummy != null) mc.level.removeEntity(dummy.getId(), Entity.RemovalReason.DISCARDED);
            Config.effect = i;
            KillEffects.playSelected(mc.level, x, 160, z + 7, 1.8);
            KillHud.show(KillEffects.def(i).name(), 1);
        }
    }
}
