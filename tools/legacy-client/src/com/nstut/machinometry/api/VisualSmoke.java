package com.nstut.machinometry.api;

import java.io.IOException;
import net.minecraft.util.math.BlockPos;

/** Client observation drives the integrated server so slow software renderers never miss the empty state. */
public final class VisualSmoke {
    private static final String MODE = System.getenv("MACHINOMETRY_VISUAL");
    public static final boolean ENABLED = "openui".equals(MODE) || "vanilla".equals(MODE);

    public enum Stage { PLACE, EMPTY, FILL, FILLED }
    public static volatile Stage stage = Stage.PLACE;
    public static volatile BlockPos display;

    private int elapsed, stable;
    private boolean moving, clicked;
    private float last = Float.NaN;

    public interface Capture {
        void save(String name) throws IOException;
    }

    public boolean inspect(Object entity, Object screen, String fallback, Capture capture, Runnable click) {
        if (++elapsed > 500) throw new AssertionError("Timed out inspecting the gauge at stage " + stage);
        try {
            if (clicked) {
                if (screen == null) return false;
                String expected = "openui".equals(MODE) ? "RedstoneScreen" : fallback;
                if (!expected.equals(screen.getClass().getSimpleName()))
                    throw new AssertionError("Expected " + expected + ", got " + screen);
                if (++stable != 15) return false;
                capture.save("settings");
                System.out.println("MACHINOMETRY_VISUAL_PASS " + expected);
                return true;
            }
            if (!(entity instanceof ProbeBlockEntity)) return false;
            float value = ((ProbeBlockEntity) entity).needle(0.5f);
            if (last != value) {
                System.out.println("MACHINOMETRY_VISUAL_NEEDLE " + stage + " tick=" + elapsed + " fraction=" + value);
                last = value;
            }
            if (stage == Stage.EMPTY && value == 0 && ++stable >= 24) {
                capture.save("empty");
                stable = 0;
                stage = Stage.FILL;
            } else if (stage == Stage.FILLED && value > 0 && value < 0.665f) {
                moving = true;
            } else if (stage == Stage.FILLED && Math.abs(value - 2f / 3) < 0.001f && ++stable >= 20) {
                if (!moving) throw new AssertionError("No intermediate needle position");
                capture.save("filled");
                click.run();
                clicked = true;
                stable = 0;
            }
            return false;
        } catch (IOException ex) {
            throw new AssertionError("Could not capture gauge", ex);
        }
    }
}
