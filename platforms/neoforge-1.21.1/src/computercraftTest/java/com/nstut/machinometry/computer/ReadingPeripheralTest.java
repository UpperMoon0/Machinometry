package com.nstut.machinometry.computer;

import dan200.computercraft.api.lua.LuaFunction;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReadingPeripheralTest {
    @Test void onlyReadMethodsAreExportedAndBothRunOnTheServerThread() {
        var methods = new HashSet<String>();
        for (var method : ReadingPeripheral.class.getMethods()) {
            var annotation = method.getAnnotation(LuaFunction.class);
            if (annotation == null) continue;
            assertTrue(annotation.mainThread());
            assertTrue(Modifier.isFinal(method.getModifiers()));
            assertEquals(0, method.getParameterCount());
            assertEquals(0, annotation.value().length);
            assertTrue(methods.add(method.getName()));
        }
        assertEquals(Set.of("getReading", "isAvailable"), methods);
    }
}
