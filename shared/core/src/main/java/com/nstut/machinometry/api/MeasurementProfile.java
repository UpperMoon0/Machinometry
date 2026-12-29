package com.nstut.machinometry.api;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import com.nstut.machinometry.core.InstrumentKind;

/** Immutable declarations supplied by the owning adapter during registration.
 * A clamp may observe a whole network. Never infer scope from its shape. */
public final class MeasurementProfile {
    private static final Map<String, MeasurementProfile> TYPES = new ConcurrentHashMap<>();
    private static final MeasurementProfile DEFAULT =
            new MeasurementProfile("panel", "machine", "level", "none", 0, false);
    static {
        for (InstrumentKind kind : InstrumentKind.values()) {
            TYPES.put("machinometry:" + kind.id(), kind.isFlowMeter()
                ? new MeasurementProfile("inline", "boundary", "rate", "forward", 0, false, "digital", true)
                : DEFAULT);
        }
    }

    private final String mount, scope, type, direction;
    private final int window;
    private final boolean estimated, selectableWindow;
    private final String displayStyle;

    public MeasurementProfile(String mount, String scope, String type, String direction, int window, boolean estimated) {
        this(mount, scope, type, direction, window, estimated, "needle", false);
    }

    public MeasurementProfile(String mount, String scope, String type, String direction, int window,
                              boolean estimated, String displayStyle, boolean selectableWindow) {
        if (displayStyle.isEmpty() || window < 0 || mount.isEmpty() || scope.isEmpty() || type.isEmpty() || direction.isEmpty())
            throw new IllegalArgumentException("Incomplete measurement profile");
        this.mount = mount;
        this.scope = scope;
        this.type = type;
        this.direction = direction;
        this.window = window;
        this.estimated = estimated;
        this.displayStyle = displayStyle;
        this.selectableWindow = selectableWindow;
    }

    public void register(Instrument instrument) {
        TYPES.put(instrument.id(), this);
    }

    /** Catalogue checks use this to distinguish a declared profile from the compatibility fallback. */
    public static boolean registered(String id) { return TYPES.containsKey(id); }

    public static MeasurementProfile forId(String id) { return TYPES.getOrDefault(id, DEFAULT); }
    public String type() { return type; }
    public String scope() { return scope; }
    public String mount() { return mount; }
    public String direction() { return direction; }
    public int windowTicks() { return window; }
    public boolean estimated() { return estimated; }

    public String displayStyle() { return displayStyle; }
    public boolean selectableWindow() { return selectableWindow; }

    void describe(Map<String, Object> out) {
        out.put("displayStyle", displayStyle);
        out.put("selectableWindow", selectableWindow);
        out.put("mount", mount);
        out.put("scope", scope);
        out.put("measurement", type);
        out.put("direction", direction);
        out.put("estimated", estimated);
        if (window > 0) out.put("windowTicks", window);
    }
}
