package dev.killfx;

import java.util.Random;
import net.minecraft.client.gui.GuiGraphics;

/** Drifting stars behind the menu. Coordinates are relative to the panel. */
public class FX {
    private static final int STARS = 70;
    private final float[] x = new float[STARS], y = new float[STARS], phase = new float[STARS];
    private float time;

    public FX() {
        Random r = new Random();
        for (int i = 0; i < STARS; i++) {
            x[i] = r.nextFloat();
            y[i] = r.nextFloat();
            phase[i] = r.nextFloat() * 6.28f;
        }
    }

    public void draw(GuiGraphics g, float dt, int ox, int oy, int w, int h) {
        time += dt;
        for (int i = 0; i < STARS; i++) {
            float fx = (x[i] * w - time * 3f) % w;
            if (fx < 0) fx += w;
            int sx = ox + (int) fx, sy = oy + (int) (y[i] * h);
            int alpha = (int) (110 + 90 * Math.sin(time * 2f + phase[i]));
            g.fill(sx, sy, sx + 1, sy + 1, (alpha << 24) | ((i % 2 == 0 ? Theme.ACCENT : Theme.ACCENT2) & 0xFFFFFF));
        }
    }
}
