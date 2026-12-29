package com.nstut.machinometry.checks;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

public final class PanelTest implements FabricGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void sixFaces(GameTestHelper test) {
        PanelSuite.sixFaces(test);
    }
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void idle(GameTestHelper test) {
        PanelSuite.idle(test);
    }
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void offset(GameTestHelper test) {
        PanelSuite.offset(test);
    }
}
