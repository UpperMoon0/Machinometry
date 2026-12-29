package com.nstut.machinometry.fabric;

import com.nstut.machinometry.api.ComputerReadings;
import com.nstut.machinometry.core.InstrumentKind;
import dan200.computercraft.api.lua.LuaFunction;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ComputerPeripheralTest {
    @Test
    void luaAccessIsReadOnlyOnServerThread() {
        int functions = 0;
        for (var method : ComputerPeripheral.class.getMethods()) {
            var lua = method.getAnnotation(LuaFunction.class);
            if (lua == null) continue;
            functions++;
            assertTrue(lua.mainThread());
            assertEquals(0, method.getParameterCount());
        }
        assertEquals(2, functions);
    }

    @Test
    void pollsLiveInstrumentAndRecognizesReplacement() {
        boolean[] connected = {false};
        ComputerReadings.Source source = () -> ComputerReadings.storage(InstrumentKind.ENERGY_GAUGE,
                "E", connected[0], 0L, Long.MAX_VALUE, 0);
        var meter = new ComputerPeripheral(source);
        assertEquals("machinometry", meter.getType());
        assertTrue(meter.equals(new ComputerPeripheral(source)));
        assertFalse(meter.equals(new ComputerPeripheral(() -> Map.of("available", false))));
        assertFalse(meter.isAvailable());
        assertFalse(meter.getReading().containsKey("value"));
        connected[0] = true;
        assertTrue(meter.isAvailable());
        assertEquals("0", meter.getReading().get("valueExact"));
        assertEquals(Long.toString(Long.MAX_VALUE), meter.getReading().get("capacityExact"));
    }
}
