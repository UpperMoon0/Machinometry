package com.nstut.machinometry.api;

import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;

/** A controller can own the entire tank even when the mounted part exposes no fluid port. */
public final class TankAdapters {
    private TankAdapters() {}
    private static final CopyOnWriteArrayList<TankAdapter> ADAPTERS = new CopyOnWriteArrayList<>();

    public static <L, T> void register(Class<L> level, Class<T> part, BiFunction<L, T, Reading> sample) {
        register(level, part, (world, target) -> true, sample);
    }

    public static <L, T> void register(Class<L> level, Class<T> part, BiPredicate<L, T> accepts,
                                       BiFunction<L, T, Reading> sample) {
        ADAPTERS.add(new TankAdapter(level, part,
                (world, target) -> accepts.test(level.cast(world), part.cast(target)),
                (world, target) -> sample.apply(level.cast(world), part.cast(target))));
    }

    /** Structural preview only. A matching adapter may veto the ordinary port. */
    public static boolean supports(Object level, Object target, java.util.function.BooleanSupplier ordinary) {
        for (TankAdapter a : ADAPTERS)
            if (a.level.isInstance(level) && a.part.isInstance(target)) return a.accepts.test(level, target);
        return ordinary.getAsBoolean();
    }

    /** Null means ordinary capability lookup. Unavailable explicitly vetoes fallback. */
    public static Reading read(Object level, Object target) {
        for (TankAdapter a : ADAPTERS)
            if (a.level.isInstance(level) && a.part.isInstance(target)) {
                Reading value = a.sample.apply(level, target);
                if (value == null || !value.available()) return Reading.unavailable();
                try {
                    long amount = value.value().longValueExact();
                    long capacity = value.capacity().longValueExact();
                    return amount < 0 || capacity <= 0 || amount > capacity ? Reading.unavailable() : value;
                } catch (ArithmeticException invalid) {
                    return Reading.unavailable();
                }
            }
        return null;
    }

    private static final class TankAdapter {
        final Class<?> level, part;
        final BiPredicate<Object, Object> accepts;
        final BiFunction<Object, Object, Reading> sample;
        TankAdapter(Class<?> level, Class<?> part, BiPredicate<Object, Object> accepts, BiFunction<Object, Object, Reading> sample) {
            this.level = level;
            this.part = part;
            this.accepts = accepts;
            this.sample = sample;
        }
    }
}
