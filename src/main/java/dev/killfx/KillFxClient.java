package dev.killfx;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Kill FX. The menu has its own key (default J), set inside the menu and not in Minecraft's Controls. */
public class KillFxClient implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("killfx");
    /** Set by the menu so the key press that closed it does not reopen it. */
    static boolean wasDown;

    @Override
    @SuppressWarnings("deprecation")
    public void onInitializeClient() {
        Config.load();

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            boolean down = InputConstants.isKeyDown(mc.getWindow(), Config.openKey);
            if (down && !wasDown && mc.screen == null) mc.setScreen(new KillScreen(null));
            wasDown = down;
            KillTracker.tick(mc);
        });

        HudRenderCallback.EVENT.register((g, tick) -> KillHud.render(g));

        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> Config.save());
    }
}
