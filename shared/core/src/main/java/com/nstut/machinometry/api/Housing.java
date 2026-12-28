package com.nstut.machinometry.api;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** Solid geometry only. Units are sixteenths of a block in the authored north pose. */
public final class Housing {
    private static final Map<String, String> MODELS = new ConcurrentHashMap<>();
    private static final String[] FACES = {"NORTH", "SOUTH", "WEST", "EAST", "UP", "DOWN"};

    private Housing() {}

    /** Register before constructing the corresponding block. Each six base-17 digits
     * encodes one cuboid in from-X,Y,Z then to-X,Y,Z order, including endpoint 16. */
    public static void register(Instrument instrument, String boxes) {
        if (boxes.isEmpty() || boxes.length() % 6 != 0) throw new IllegalArgumentException(instrument.id());
        String previous = MODELS.putIfAbsent(instrument.id(), boxes);
        if (previous != null && !previous.equals(boxes)) throw new IllegalArgumentException(instrument.id());
    }

    /** Bake native platform shapes once per instrument, never from a client resource pack. */
    public static final class Cache<T> {
        private final Function<int[][], T> bake;
        private final Map<String, Map<String, T>> shapes = new ConcurrentHashMap<>();

        public Cache(Function<int[][], T> bake) { this.bake = bake; }

        public T get(String id, String face) {
            Map<String, T> cached = shapes.get(id);
            if (cached == null) cached = shapes.computeIfAbsent(id, this::build);
            return cached.get(face);
        }

        private Map<String, T> build(String id) {
            String data = MODELS.get(id);
            if (data == null) data = HousingModels.boxes(id);
            if (data.isEmpty()) data = "112ffg"; // Original panel for third-party probes without a declared model.
            Map<String, T> result = new HashMap<>();
            for (String face : FACES) result.put(face, bake.apply(rotate(data, face)));
            return result;
        }
    }

    static int[][] rotate(String boxes, String face) {
        int[][] result = new int[boxes.length() / 6][];
        for (int i = 0; i < result.length; i++) {
            int[] c = new int[6];
            for (int j = 0; j < c.length; j++) c[j] = Character.digit(boxes.charAt(i * 6 + j), 17);
            for (int j = 0; j < 3; j++) {
                if (c[j] < 0 || c[j] >= c[j + 3]) throw new IllegalArgumentException(boxes);
            }
            switch (face) {
                case "NORTH": result[i] = c; break;
                case "SOUTH": result[i] = new int[]{16-c[3], c[1], 16-c[5], 16-c[0], c[4], 16-c[2]}; break;
                case "EAST": result[i] = new int[]{16-c[5], c[1], c[0], 16-c[2], c[4], c[3]}; break;
                case "WEST": result[i] = new int[]{c[2], c[1], 16-c[3], c[5], c[4], 16-c[0]}; break;
                case "UP": result[i] = new int[]{c[0], 16-c[5], c[1], c[3], 16-c[2], c[4]}; break;
                case "DOWN": result[i] = new int[]{c[0], c[2], 16-c[4], c[3], c[5], 16-c[1]}; break;
                default: throw new IllegalArgumentException(face);
            }
        }
        return result;
    }
}
