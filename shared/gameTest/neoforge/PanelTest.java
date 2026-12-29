package com.nstut.machinometry.checks;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("machinometry")
@PrefixGameTestTemplate(false)
public final class PanelTest {
    @GameTest(template = "empty")
    public static void sixFaces(GameTestHelper test) {
        PanelSuite.sixFaces(test);
    }
    @GameTest(template = "empty")
    public static void idle(GameTestHelper test) {
        PanelSuite.idle(test);
    }
    @GameTest(template = "empty")
    public static void offset(GameTestHelper test) {
        PanelSuite.offset(test);
    }
}
