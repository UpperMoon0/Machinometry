package com.nstut.machinometry.api;

import com.nstut.machinometry.core.RedstoneControl;
import com.nstut.machinometry.core.RedstonePanel;
import java.math.BigDecimal;
import java.util.HashMap;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProbeModesTest {
    @Test void chartUsesCountUnitsWithoutChangingSymbols() {
        ReadingPanel.Chart graph = new ReadingPanel.Chart().update("AsZ|0|3|2|items|1|sample");
        assertEquals("1 item", graph.preview(false));
        assertEquals("1 item", graph.exact(2));
        assertEquals("2 items", graph.exact(3));
        assertEquals("1 CPU", ReadingPanel.format(BigDecimal.ONE, "CPUs"));
        assertEquals("1 s", ReadingPanel.format(BigDecimal.ONE, "s"));
    }

    @Test void fullPrecisionSurvivesCompactChartLabels() {
        History h = new History(60);
        h.add(Reading.of(2004718592000L, 4000000000000L), 0, 10);
        ReadingPanel.Chart graph = new ReadingPanel.Chart().update(h.chart("machinometry:energy_gauge", "J"));
        assertEquals("2.0047 TJ", graph.value(2));
        assertEquals("2004718592000 J", graph.exact(2));
        assertEquals("1 MJ", ReadingPanel.format(new BigDecimal("999999"), "J"));
        assertEquals("-1.2 kFE/t", ReadingPanel.format(new BigDecimal("-1200"), "FE/t"));
        graph.update("AAA|1|4|2|items|2|sample");
        assertEquals("4 / 3 items", graph.exact(2));
        assertEquals("2 items", graph.preview(false));
        assertEquals("sample", graph.preview(true));
    }

    @Test void chartUsesChronologicalSamplesAndResetsWhenCapacityChanges() {
        History h = new History(3);
        ReadingPanel.Chart graph = new ReadingPanel.Chart();
        assertEquals("—", graph.update(h.chart("", "mB")).value(1));
        h.add(Reading.of(8, 10), 0, 5);
        h.add(Reading.of(8, 10), 5, 5);
        assertTrue(h.chart("", "mB").startsWith("ZZ|"));
        h.add(Reading.of(2, 10), 10, 5);
        h.add(Reading.of(5, 10), 15, 5);
        assertTrue(h.chart("", "mB").startsWith("sAZ|2|15|8|mB|5|"));
        graph.update(h.chart("", "mB"));
        assertEquals("5", graph.value(2));
        graph.draw((x, y, right, bottom, color) -> {
            assertTrue(x >= 0 && y >= 0 && right <= 280 && bottom <= 48);
            assertTrue(right > x && bottom > y);
        }, 280, 48, true);
        h.add(Reading.of(3, 15), 20, 5);
        assertTrue(h.chart("", "mB").startsWith("Z|"));
        h.add(Reading.unavailable(), 25, 5);
        assertEquals("", h.chart("", "mB"));
    }

    @Test void displayedStatisticsFollowTheDiagnosticWindow() {
        History history = new History(3);
        history.add(Reading.of(9, 10), 0, 5);
        history.add(Reading.of(7, 10), 5, 5);
        assertEquals("2 / 3   8 [7…9] mB", history.statistics("mB"));
        history.add(Reading.of(4, 20), 10, 5);
        assertEquals("1 / 3   4 [4…4] mB", history.statistics("mB"));
        history.add(Reading.of(3, 20), 20, 5);
        assertEquals("1 / 3   3 [3…3] mB", history.statistics("mB"));
        history.add(Reading.of(1, 20), 25, 5);
        assertEquals("2 / 3   2 [1…3] mB", history.statistics("mB"));
        history.add(Reading.unavailable(), 30, 5);
        assertEquals("—", history.statistics("mB"));
    }

    @Test void clipboardSwitchesCompatibleReadingAndPreservesOtherAlarms() {
        String stock = "machinometry_test:stock", rate = "machinometry_test:rate";
        ProbeModes.define("machinometry_test", "stock", "rate", "absent");
        History.Metric.IDLE.register("machinometry_test", "rate");
        ProbeModes<String> catalog = new ProbeModes<>();
        catalog.register(stock, stock);
        catalog.register(rate, rate);
        class Panel implements ReadingPanel.Source {
            final RedstoneControl control = RedstoneControl.probe();
            final ProbeModes.Selection selected = new ProbeModes.Selection();
            boolean pin, linked;
            public String readingId() { return selected.id().isEmpty() ? stock : selected.id(); }
            public String[] choices() { return catalog.choices(readingId()); }
            public boolean pinned() { return pin; }
            public boolean locked() { return linked; }
            public void selectReading(String id, boolean value) {
                selected.select(catalog, readingId(), id, control);
                pin = value;
            }
            public String inspection() { return ""; }
            public String statistics() { return ""; }
            String paste(String data) { return ReadingPanel.paste(this, control, readingId(), data, "east"); }
        }
        Panel from = new Panel(), to = new Panel();
        ReadingPanel.Draft draft = new ReadingPanel.Draft(ReadingPanel.describe(from));
        assertEquals(2, draft.count());
        assertFalse(ReadingPanel.apply(from, draft.code(stock, true)));
        assertFalse(ReadingPanel.apply(from, ReadingPanel.LIMIT));
        assertTrue(ReadingPanel.apply(from, draft.code(rate, true)));
        from.control.configure(">=80% h=5 north");
        String data = ReadingPanel.copy(from, from.control, rate, "north", true);
        assertTrue(RedstoneControl.relativeMode(data));
        assertFalse(RedstoneControl.relativeMode(RedstoneControl.withRelativeMode(data, false)));
        to.control.configure(">=13% south");
        String before = to.control.save();
        to.linked = true;
        assertEquals("linkedMode", to.paste(data));
        to.linked = false;
        assertEquals("wrong", to.paste(data.replace(rate, "machinometry_test:absent")));
        assertEquals("invalid", to.paste(data.replace("|diagnostic", "|broken|diagnostic")));
        assertEquals(before, to.control.save());
        assertEquals(stock, to.readingId());
        assertEquals("pasted", to.paste(data));
        assertEquals(rate, to.readingId());
        assertTrue(to.pinned());
        assertEquals(from.control.save().replace("north", "east"), to.control.save());
        assertTrue(ReadingPanel.apply(to, draft.code(stock, false)));
        assertEquals(before, to.control.save());
        assertFalse(to.pinned());
        assertEquals("pasted", to.paste(RedstoneControl.withRelativeMode(data, false)));
        assertEquals(from.control.save(), to.control.save());
        assertEquals("pasted", to.paste(from.control.copyRule(rate)));
        assertTrue(to.pinned());
    }

    @Test void sameHousingPreservesRulesAndRejectsForeignReaders() {
        ProbeModes.define("test_modes", "stock", "absent", "traffic");
        ProbeModes<String> catalog = new ProbeModes<>();
        catalog.register("test_modes:stock", "items");
        catalog.register("test_modes:traffic", "items/s");
        catalog.register("other:traffic", "unrelated");
        assertFalse(ProbeModes.secondary("test_modes:stock"));
        assertTrue(ProbeModes.secondary("test_modes:traffic"));
        assertEquals("items", catalog.resolve("test_modes:stock", "other:traffic", "items"));

        RedstoneControl control = RedstoneControl.probe();
        control.configure(">=80% h=5 north,east");
        String stock = control.save();
        String clipboard = control.copyRule("test_modes:stock", "north", false);
        RedstonePanel openMenu = new RedstonePanel(control);
        ProbeModes.Selection selection = new ProbeModes.Selection();
        assertTrue(selection.advance(catalog, "test_modes:stock", control));
        assertFalse(openMenu.current());
        assertEquals("wrong", control.pasteRule(selection.id(), clipboard, "north"));
        assertEquals("items/s", catalog.resolve("test_modes:stock", selection.id(), "items"));
        assertEquals(0, new RedstonePanel(control).alarmState());
        control.configure("<128 pulse=4");
        String traffic = control.save();
        assertNotEquals(stock, traffic);
        HashMap<String, String> tag = new HashMap<>();
        selection.save(tag::put);
        ProbeModes.Selection reload = new ProbeModes.Selection();
        reload.load(key -> tag.getOrDefault(key, ""));
        assertEquals(selection.id(), reload.id());
        assertTrue(reload.advance(catalog, reload.id(), control));
        assertEquals(stock, control.save());
        assertTrue(reload.advance(catalog, reload.id(), control));
        assertEquals(traffic, control.save());

        // Missing readers may never silently reuse a rate threshold on a stock reading.
        assertTrue(reload.recover(new ProbeModes<>(), "test_modes:stock", control));
        assertEquals(stock, control.save());
        assertEquals("test_modes:stock", reload.id());
        reload.load(key -> key.equals("ProbeMode") ? "other:traffic" : "");
        assertTrue(reload.recover(catalog, "test_modes:stock", control));
        assertEquals(0, new RedstonePanel(control).alarmState());
    }

    @Test void unavailableThirdModeRetainsBothSurvivingAlarmRules() {
        ProbeModes.define("downgrade", "a", "b");
        ProbeModes<String> catalog = new ProbeModes<>();
        catalog.register("downgrade:a", "a");
        catalog.register("downgrade:b", "b");
        RedstoneControl control = RedstoneControl.probe();
        HashMap<String, String> tag = new HashMap<>();
        tag.put("ProbeMode", "downgrade:removed");
        tag.put("ProbeFamily", "downgrade:a");
        control.configure(">=80%");
        tag.put("ProbeRule/downgrade:a", control.save());
        control.configure("<30%");
        tag.put("ProbeRule/downgrade:b", control.save());
        ProbeModes.Selection state = new ProbeModes.Selection();
        state.load(k -> tag.getOrDefault(k, ""));
        assertTrue(state.recover(catalog, "downgrade:a", control));
        assertEquals(tag.get("ProbeRule/downgrade:a"), control.save());
        HashMap<String, String> restored = new HashMap<>();
        state.save(restored::put);
        state.load(k -> restored.getOrDefault(k, ""));
        assertTrue(state.advance(catalog, state.id(), control));
        assertEquals(tag.get("ProbeRule/downgrade:b"), control.save());
    }

    @Test void stockSamplesDoNotCrossFilterOrPartChanges() {
        History h = new History(60);
        Object monitor = new Object();
        for (int i = 0; i < 2; i++) {
            h.track(monitor, java.util.List.of("iron", false));
            h.add(Reading.of(100), i * 10L, 10);
        }
        assertEquals(2, h.size());
        h.track(monitor, java.util.List.of("gold", false));
        h.add(Reading.of(10), 20, 10);
        assertEquals(1, h.size());
        assertNull(h.trend());
        h.track(monitor, java.util.List.of("gold", true));
        assertEquals(0, h.size());
        h.add(Reading.of(5), 30, 10);
        h.track(new Object(), java.util.List.of("gold", true));
        assertEquals(0, h.size());
    }

    @Test void tankPreviewRespectsLevelAndDoesNotSample() {
        class Part {}
        TankAdapters.register(String.class, Part.class, (w, part) -> false,
                (w, part) -> { throw new AssertionError("sampled during preview"); });
        assertTrue(TankAdapters.supports(42, new Part(), () -> true));
        assertFalse(TankAdapters.supports("world", new Part(), () -> true));
    }

    @Test void forecastUsesMeasuredTicksAndRejectsFlatOrMissingCapacity() {
        History h = new History(4);
        h.add(Reading.of(40, 100), 0, 10);
        h.add(Reading.of(30, 100), 10, 10);
        assertNull(h.diagnostic("machinometry:energy_gauge", "FE").value);
        h.add(Reading.of(20, 100), 20, 10);
        assertEquals(1, h.diagnostic("machinometry:energy_gauge", "FE").value.intValueExact());
        assertEquals(60, h.diagnostic("machinometry:inventory_gauge", "items").value.intValueExact());
        assertNull(h.diagnostic("machinometry:tank_gauge", "mB").value);
        h.add(Reading.of(40, 100), 30, 10);
        assertNull(h.diagnostic("machinometry:energy_gauge", "FE").value);
        h.add(Reading.of(60, 100), 40, 10);
        assertEquals(2, h.diagnostic("machinometry:tank_gauge", "mB").value.intValueExact());
        h.add(Reading.of(80), 50, 10);
        assertNull(h.diagnostic("machinometry:tank_gauge", "mB"));
        h.add(Reading.of(100), 60, 10);
        assertNull(h.diagnostic("machinometry:inventory_gauge", "items").value);
    }

    @Test void zeroDurationsAndPinnedTextResetAfterAnUnavailableSample() {
        History.Metric.IDLE.register("test_modes", "flow");
        Instrument dial = new Instrument("test_modes:flow", "mB/t", BigDecimal.TEN);
        History h = new History(5);
        History.Face face = new History.Face();
        assertNull(face.configure(">=10", dial));
        face.configure("diagnostic", dial);
        h.add(Reading.of(10), 0, 5);
        h.add(Reading.of(0), 5, 5);
        h.add(Reading.of(0), 10, 5);
        assertTrue(face.refresh(h, dial, 10));
        assertEquals("idle 5", face.text);
        assertEquals("5", ComputerReadings.probe(dial, Reading.of(0), h, 50).get("diagnosticValueExact"));
        h.add(Reading.unavailable(), 15, 5);
        assertTrue(face.refresh(h, dial, 15));
        assertEquals("", face.text);
        face.configure("live", dial);
        assertFalse(face.pinned);
    }

    @Test void sameMonitorOnDifferentNetworkStartsANewSeries() {
        History h = new History(60);
        Object monitor = new Object(), first = new Object(), second = new Object();
        for (int i = 0; i < 4; i++) {
            h.trackNetwork(i < 2 ? first : second);
            h.track(monitor, "iron");
            h.add(Reading.of(i < 2 ? 100 : 10), i * 10L, 10);
            assertEquals(i % 2 + 1, h.size());
            if (i % 2 == 0) assertNull(h.trend());
        }
        h.trackNetwork(second);
        h.track(monitor, "gold");
        assertEquals(0, h.size());
    }

    @Test void invalidAdapterResultsCannotOverflowOrFallThroughToOrdinaryStorage() {
        class Part { Reading value; }
        TankAdapters.register(String.class, Part.class, (world, part) -> part.value);
        Part part = new Part();
        assertNull(TankAdapters.read("world", new Object()));
        part.value = Reading.of(2, 4);
        assertSame(part.value, TankAdapters.read("world", part));
        for (Reading invalid : new Reading[] { Reading.of(1.5, 2), Reading.of(10, 2),
                Reading.of(1, new BigDecimal("1E30")), Reading.unavailable() }) {
            part.value = invalid;
            assertFalse(TankAdapters.read("world", part).available());
        }
    }
}
