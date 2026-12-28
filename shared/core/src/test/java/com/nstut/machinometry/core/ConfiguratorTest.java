package com.nstut.machinometry.core;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ConfiguratorTest {
    private static final String TYPE = "machinometry:item_flow_meter";
    @Test void labelSupportsNumberedNamespacesAndRejectsMalformedTypes() {
        assertEquals("machinometry_ae2.network_status", RedstoneControl.copiedType("machinometry_ae2:network_status|off"));
        assertEquals("", RedstoneControl.copiedType("invalid"));
        assertEquals("", RedstoneControl.copiedType("minecraft:stone|off"));
    }

    @Test void oneCopyMultiplePastesNeverIncludesLiveOutput() {
        RedstoneControl source = RedstoneControl.flow("ITEM", false);
        source.configure(">=25% h=3 north,up latch scale=64 missing=high");
        source.flowSample(50,1);
        assertTrue(source.powered());
        String clipboard = source.copyRule(TYPE);
        for (int i=0; i<3; i++) {
            RedstoneControl other = RedstoneControl.flow("ITEM",false);
            assertEquals("pasted",other.pasteRule(TYPE,clipboard));
            assertEquals(clipboard, other.copyRule(TYPE));
            assertFalse(other.powered());
            other.flowSample(0,1);
            assertFalse(other.powered());
            other.flowSample(16,2);
            assertEquals(15,other.power("up"));
            assertEquals(0,other.power("down"));
        }
    }

    @Test void rejectCrossTypeAndCorruptStackAtomically() {
        RedstoneControl control = RedstoneControl.flow("ITEM",false);
        control.configure(">=8 pulse=9 north,east");
        control.flowSample(10,1);
        String saved = control.save();
        assertEquals("empty",control.pasteRule(TYPE,""));
        assertEquals("wrong",control.pasteRule(TYPE,control.copyRule("other:item_flow_meter")));
        assertEquals("invalid",control.pasteRule(TYPE,TYPE+"|"+saved));
        assertEquals("invalid",control.pasteRule(TYPE,TYPE+"|>=9 scale=-1"));
        assertEquals("pasted",control.pasteRule(TYPE,control.copyRule(TYPE)));
        assertEquals(saved,control.save());
        assertTrue(control.powered());
    }

    @Test void disabledDraftRetainsThresholdAndInterval() {
        RedstoneControl src = RedstoneControl.flow("ITEM",false);
        src.configure(">=7 h=2 window=10s pulse=8 off");
        RedstoneControl dst = RedstoneControl.flow("ITEM",false);
        assertEquals("pasted",dst.pasteRule(TYPE,src.copyRule(TYPE)));
        assertEquals(src.save(),dst.save());
        assertEquals(200,dst.window());
    }
}
