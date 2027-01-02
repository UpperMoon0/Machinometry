package com.nstut.machinometry.api;

import com.nstut.machinometry.core.RedstoneControl;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** Add-ons define their own mode order. Only registered readers in the same family are eligible. */
public final class ProbeModes<T> {
    private static final Map<String, String[]> FAMILIES = new ConcurrentHashMap<>();
    private final Map<String, T> readers = new ConcurrentHashMap<>();

    public static synchronized void define(String namespace, String... paths) {
        if (paths.length < 2) throw new IllegalArgumentException("Missing modes");
        String[] ids = new String[paths.length];
        for (int i = 0; i < paths.length; i++) {
            ids[i] = namespace + ":" + paths[i];
            if (FAMILIES.containsKey(ids[i])) throw new IllegalArgumentException(ids[i]);
            for (int j = 0; j < i; j++) if (ids[i].equals(ids[j])) throw new IllegalArgumentException(ids[i]);
        }
        for (String id : ids) FAMILIES.put(id, ids);
    }

    public void register(String id, T reader) { readers.put(id, reader); }

    public String[] choices(String current) {
        String[] family = FAMILIES.get(current);
        if (family == null) return new String[]{current};
        return java.util.Arrays.stream(family).filter(readers::containsKey).toArray(String[]::new);
    }

    public static String primary(String id) {
        String[] family = FAMILIES.get(id);
        return family == null ? id : family[0];
    }

    public static boolean secondary(String id) {
        String[] family = FAMILIES.get(id);
        return family != null && !family[0].equals(id);
    }

    public T resolve(String housing, String selected, T fallback) {
        if (selected.isEmpty() || selected.equals(housing)) return fallback;
        String[] family = FAMILIES.get(housing);
        if (family == null || family != FAMILIES.get(selected)) return fallback;
        return readers.getOrDefault(selected, fallback);
    }

    /** Per-placement state. The active rule is stored by the existing control serializer. */
    public static final class Selection {
        private String selected = "";
        private Map<String, String> rules;

        public String id() { return selected; }

        public <T> boolean advance(ProbeModes<T> catalog, String current, RedstoneControl control) {
            String[] family = FAMILIES.get(current);
            if (family == null) return false;
            int index = 0;
            while (!family[index].equals(current)) index++;
            for (int offset = 1; offset < family.length; offset++) {
                String next = family[(index + offset) % family.length];
                if (!catalog.readers.containsKey(next)) continue;
                return select(catalog, current, next, control);
            }
            return false;
        }

        public <T> boolean select(ProbeModes<T> catalog, String current, String next, RedstoneControl control) {
            if (next.equals(current) || catalog.resolve(current, next, null) == null) return false;
            if (rules == null) rules = new HashMap<>();
            rules.put(current, control.save());
            selected = next;
            control.load(rules.remove(next), 0);
            return true;
        }

        /** Resolve after attachment, when even legacy tiles can safely identify their block. */
        public <T> boolean recover(ProbeModes<T> catalog, String housing, RedstoneControl control) {
            if (selected.isEmpty() || catalog.resolve(housing, selected, null) != null || selected.equals(housing))
                return false;
            control.load(rules == null ? null : rules.remove(housing), 0);
            selected = housing;
            if (rules != null) rules.keySet().removeIf(id -> FAMILIES.get(id) != FAMILIES.get(housing));
            return true;
        }

        public void save(BiConsumer<String, String> put) {
            if (!selected.isEmpty()) {
                put.accept("ProbeMode", selected);
                put.accept("ProbeFamily", primary(selected));
            }
            if (rules != null) rules.forEach((id, rule) -> put.accept("ProbeRule/" + id, rule));
        }

        public void load(Function<String, String> get) {
            selected = get.apply("ProbeMode");
            rules = null;
            String[] family = FAMILIES.get(selected);
            if (family == null && !selected.isEmpty()) family = FAMILIES.get(get.apply("ProbeFamily"));
            if (family == null) return;
            for (String id : family) {
                String rule = get.apply("ProbeRule/" + id);
                if (!rule.isEmpty() && rule.length() <= 192 && !id.equals(selected)) {
                    if (rules == null) rules = new HashMap<>();
                    rules.put(id, rule);
                }
            }
        }
    }
}
