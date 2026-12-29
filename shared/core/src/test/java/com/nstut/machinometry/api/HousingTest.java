package com.nstut.machinometry.api;

import com.nstut.machinometry.core.InstrumentKind;
import java.math.BigDecimal;
import java.util.BitSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HousingTest {
    private static final String[] FACES = {"NORTH", "EAST", "SOUTH", "WEST", "UP", "DOWN"};

    @Test void northModelFollowsBlockstateRotationsEvenForVerticalAsymmetry() {
        int[][] expected = {{1,2,3,4,5,6}, {10,2,1,13,5,4}, {12,2,10,15,5,13},
                {3,2,12,6,5,15}, {1,10,2,4,13,5}, {1,3,11,4,6,14}};
        for (int i = 0; i < FACES.length; i++)
            assertArrayEquals(expected[i], Housing.rotate("123456", FACES[i])[0]);
    }

    @Test void allBaseHousingsKeepVolumeAndRecessesInEveryPose() {
        var cache = new Housing.Cache<int[][]>(boxes -> boxes);
        for (InstrumentKind kind : InstrumentKind.values()) {
            String id = kind.registryId();
            assertFalse(HousingModels.boxes(id).isEmpty());
            int volume = -1;
            for (String face : FACES) {
                int[][] boxes = cache.get(id, face);
                assertSame(boxes, cache.get(id, face));
                assertTrue(boxes.length > 1);
                var solid = new BitSet(4096);
                for (int[] box : boxes) {
                    for (int n : box) assertTrue(n >= 0 && n <= 16);
                    for (int x = box[0]; x < box[3]; x++)
                        for (int y = box[1]; y < box[4]; y++)
                            for (int z = box[2]; z < box[5]; z++) {
                                int voxel = x + 16 * y + 256 * z;
                                assertFalse(solid.get(voxel));
                                solid.set(voxel);
                            }
                }
                if (volume < 0) volume = solid.cardinality();
                assertEquals(volume, solid.cardinality());
            }
            int[][] north = cache.get(id, "NORTH");
            assertTrue(java.util.Arrays.stream(north).anyMatch(b -> b[5] == 16));
            assertEquals(kind.isFlowMeter(), java.util.Arrays.stream(north).anyMatch(b -> b[2] == 0));
        }
    }

    @Test void optionalAdaptersRegisterWithoutReplacingAnExistingShape() {
        Instrument meter = new Instrument("test:clamp", "RPM", BigDecimal.ONE);
        Housing.register(meter, "222eee");
        Housing.register(meter, "222eee");
        assertThrows(IllegalArgumentException.class, () -> Housing.register(meter, "000ggg"));
        assertArrayEquals(new int[]{2,2,2,14,14,14},
                new Housing.Cache<int[][]>(boxes -> boxes).get(meter.id(), "UP")[0]);
    }
}
