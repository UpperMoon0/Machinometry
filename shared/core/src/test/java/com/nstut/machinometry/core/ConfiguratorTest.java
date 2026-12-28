package com.nstut.machinometry.core;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ConfiguratorTest {
    private static final String TYPE = "machinometry:item_flow_meter";
    private static final String[] FACES = {"north","east","south","west","up","down"};

    @Test void emptyToolCanChooseEitherModeWithoutInventingARule() {
        assertTrue(RedstoneControl.relativeMode(""));
        String empty = RedstoneControl.withRelativeMode("", false);
        assertFalse(RedstoneControl.relativeMode(empty));
        assertFalse(RedstoneControl.legacyCopy(empty));
        assertEquals("", RedstoneControl.copiedType(empty));
        assertEquals("empty", RedstoneControl.probe().pasteRule(TYPE, empty, "up"));
        assertEquals("", RedstoneControl.withRelativeMode(empty, true));
    }

    @Test void oldClipboardKeepsWorldDirectionsUntilRecopied() {
        String old = TYPE + "|>=7 h=2 north,up latch missing=high";
        assertTrue(RedstoneControl.legacyCopy(old));
        assertFalse(RedstoneControl.relativeMode(old));
        assertEquals(old, RedstoneControl.withRelativeMode(old, true));
        RedstoneControl control = RedstoneControl.flow("ITEM", false);
        for (String facing : FACES) {
            assertEquals("pasted", control.pasteRule(TYPE, old, facing));
            assertEquals(old, control.copyRule(TYPE));
        }
    }

    @Test void switchingModesPreservesTheOriginalAndOnlyRotatesOutputs() {
        RedstoneControl source = RedstoneControl.flow("ITEM",false);
        source.configure(">=7 h=2 north,up pulse=8 window=10s scale=100 missing=high off");
        String absolute = source.copyRule(TYPE, "north", false);
        assertFalse(RedstoneControl.legacyCopy(absolute));
        assertFalse(RedstoneControl.relativeMode(absolute));
        String relative = RedstoneControl.withRelativeMode(absolute, true);
        assertTrue(RedstoneControl.relativeMode(relative));
        assertEquals("machinometry.item_flow_meter", RedstoneControl.copiedType(relative));
        assertEquals(source.copyRule(TYPE, "north", true), relative);
        assertEquals(absolute, RedstoneControl.withRelativeMode(relative, false));
        RedstoneControl dst = RedstoneControl.flow("ITEM", false);
        assertEquals("pasted", dst.pasteRule(TYPE, absolute, "east"));
        assertEquals(source.save(), dst.save());
        assertEquals("pasted", dst.pasteRule(TYPE, relative, "east"));
        assertEquals(source.save().replace("north,up", "east,up"), dst.save());
        assertEquals("pasted", dst.pasteRule(TYPE, relative, "up"));
        assertEquals(source.save().replace("north,up", "south,up"), dst.save());
        assertEquals("pasted", dst.pasteRule(TYPE, relative, "down"));
        assertEquals(source.save().replace("north,up", "north,down"), dst.save());
        assertEquals("pasted", dst.pasteRule(TYPE, absolute, "down"));
        assertEquals(source.save(), dst.save());
    }

    @Test void allMountPairsAndMasksAreReversibleAndFollowTheModelAxes() {
        // East is the pitch axis for both vertical mountings. On a wall yaw
        // moves the front and east together while the upper edge stays up.
        String[] east = {"east","south","west","north","east","east"};
        String[] top = {"up","up","up","up","south","north"};
        for (int i=0; i<FACES.length; i++) {
            assertEquals(east[i], RedstoneControl.sideName(RedstoneControl.rotateMask(2,"north",FACES[i])));
            assertEquals(top[i], RedstoneControl.sideName(RedstoneControl.rotateMask(16,"north",FACES[i])));
            for (int j=0; j<FACES.length; j++) {
                String from = FACES[i], to = FACES[j];
                assertEquals(1 << j, RedstoneControl.rotateMask(1 << i, from, to));
                for (int mask=0; mask<64; mask++) {
                    int rotated = RedstoneControl.rotateMask(mask, from, to);
                    assertEquals(Integer.bitCount(mask), Integer.bitCount(rotated));
                    assertEquals(mask, RedstoneControl.rotateMask(rotated, to, from));
                    int canonical = RedstoneControl.rotateMask(mask, from, "north");
                    assertEquals(rotated, RedstoneControl.rotateMask(canonical, "north", to));
                    RedstoneControl src = RedstoneControl.probe(), dst = RedstoneControl.probe();
                    src.configure(">=1 " + RedstoneControl.sideName(mask));
                    String clip = src.copyRule(TYPE, from, true);
                    assertEquals("pasted", dst.pasteRule(TYPE, clip, to));
                    dst.sample(2, 100, true, 1);
                    for (int face=0; face<FACES.length; face++)
                        assertEquals((rotated & (1 << face)) != 0 ? 15 : 0, dst.power(FACES[face]));
                }
            }
        }
    }

    @Test void rotatingOnlyTheWiresDoesNotResetALiveLatchOrExtendAPulse() {
        for (String mode : new String[]{"latch","pulse=5"}) {
            RedstoneControl control = RedstoneControl.flow("ITEM",false);
            control.configure(">=1 north " + mode);
            control.flowSample(1, 10);
            control.flowSample(0, 11);
            assertEquals(15, control.power("north"));
            String clip = control.copyRule(TYPE, "north", true);
            assertEquals("pasted", control.pasteRule(TYPE, clip, "east"));
            assertEquals(0, control.power("north"));
            assertEquals(15, control.power("east"));
            assertEquals("pasted", control.pasteRule(TYPE, clip, "east"));
            control.flowSample(0, 14);
            assertEquals(15, control.power("east"));
            control.flowSample(0, 15);
            assertEquals(mode.equals("latch") ? 15 : 0, control.power("east"));
        }
    }

    @Test void malformedOrientationCannotMutateDestination() {
        RedstoneControl src = RedstoneControl.probe(), dst = RedstoneControl.probe();
        src.configure(">=1 north");
        String before = dst.save(), clip = src.copyRule(TYPE, "north", true);
        for (String invalid : new String[]{clip.replace(":north|",":sideways|"),
                clip.replace("relative:", "unknown:"), clip + "|01", clip + " ",
                clip.replace("north level", "up,up level")}) {
            assertEquals("invalid", dst.pasteRule(TYPE, invalid, "south"));
            assertEquals(before, dst.save());
        }
        assertEquals("invalid", dst.pasteRule(TYPE, clip, "north,east"));
        assertEquals("invalid", dst.pasteRule(TYPE, clip));
        assertEquals("wrong", dst.pasteRule("machinometry:energy_gauge", clip, "up"));
        assertEquals(before, dst.save());
    }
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
