package com.nstut.machinometry.core;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One server-side controller per instrument. No world or loader dependencies. */
public final class RedstoneControl {
    private static final BigDecimal FIFTEEN = BigDecimal.valueOf(15);
    private static final Pattern CONDITION = Pattern.compile("(>=|<=|>|<|=|!=)?(-?[0-9]+(?:\\.[0-9]+)?)(%?)");
    private static final Pattern NUMBER = Pattern.compile("[0-9]+(?:\\.[0-9]+)?");
    private static final String HELP = "Name paper in an anvil, e.g. >=80% h=5 north,east | <128 pulse=4 | latch | reset | off";

    private static final String[] FACES = {"north", "east", "south", "west", "up", "down"};
    private static final int ALL = (1 << FACES.length) - 1;

    private static int faceBit(String face) {
        for (int i = 0; i < FACES.length; i++)
            if (FACES[i].equals(face)) return 1 << i;
        return 0;
    }

    /** Bits from low to high are north, east, south, west, up and down. */
    public static int sideMask(String side) {
        if ("all".equals(side)) return ALL;
        if ("none".equals(side)) return 0;
        if (side == null || side.length() > "north,east,south,west,up,down".length()) throw new IllegalArgumentException();
        int mask = 0;
        for (String face : side.split(",", -1)) {
            int bit = faceBit(face);
            if (bit == 0 || (mask & bit) != 0) throw new IllegalArgumentException();
            mask |= bit;
        }
        return mask;
    }

    public static String sideName(int mask) {
        if (mask < 0 || mask > ALL) throw new IllegalArgumentException();
        if (mask == ALL) return "all";
        if (mask == 0) return "none";
        StringBuilder name = new StringBuilder();
        for (int i = 0; i < FACES.length; i++) {
            if ((mask & (1 << i)) == 0) continue;
            if (name.length() > 0) name.append(',');
            name.append(FACES[i]);
        }
        return name.toString();
    }

    static final class Settings {
        String op = ">=", side = "all", mode = "level", missing = "low";
        BigDecimal threshold = BigDecimal.valueOf(100), band = BigDecimal.ZERO, scale;
        boolean enabled, relative = true;
        int duration = 4;
        int window = 1;
        boolean explicitWindow; // UI transport only

        Settings(boolean enabled) { this.enabled = enabled; }

        Settings(Settings old) {
            op = old.op;
            side = old.side;
            mode = old.mode;
            missing = old.missing;
            threshold = old.threshold;
            band = old.band;
            scale = old.scale;
            enabled = old.enabled;
            relative = old.relative;
            duration = old.duration;
            window = old.window;
        }

        boolean sameActiveRule(Settings other) {
            return enabled == other.enabled && relative == other.relative && window == other.window
                    && (!mode.equals("pulse") || duration == other.duration)
                    && op.equals(other.op) && mode.equals(other.mode) && missing.equals(other.missing)
                    && threshold.compareTo(other.threshold) == 0 && band.compareTo(other.band) == 0
                    && (scale == null ? other.scale == null : other.scale != null && scale.compareTo(other.scale) == 0);
        }

        String description() {
            String condition = enabled ? op + threshold.toPlainString() + (relative ? "%" : "") : "off";
            return condition + " h=" + band.toPlainString() + " " + side + " "
                    + (mode.equals("pulse") ? "pulse=" + duration : mode) + " missing=" + missing
                    + (window == 1 ? "" : window == 20 ? " window=1s" : " window=10s")
                    + (scale == null ? "" : " scale=" + scale.toPlainString());
        }

        void parse(String text) {
            for (String token : text.trim().toLowerCase(Locale.ROOT).split("\\s+")) {
                switch (token) {
                    case "off": enabled = false; break;
                    case "level": case "pulse": case "latch": mode = token; break;
                    case "missing=low": case "missing=high": case "missing=hold":
                        missing = token.substring(8); break;
                    case "window=tick": window = 1; break;
                    case "window=1s": window = 20; break;
                    case "window=10s": window = 200; break;
                    case "scale=auto": scale = null; break;
                    default:
                        if (token.startsWith("h=")) {
                            band = number(token.substring(2));
                        } else if (token.startsWith("scale=")) {
                            scale = number(token.substring(6));
                            if (scale.signum() <= 0) throw new IllegalArgumentException();
                        } else if (token.startsWith("pulse=")) {
                            duration = Integer.parseInt(token.substring(6));
                            if (duration < 1 || duration > 1200) throw new IllegalArgumentException();
                            mode = "pulse";
                        } else {
                            Matcher m = CONDITION.matcher(token);
                            if (!m.matches()) {
                                side = sideName(sideMask(token));
                                break;
                            }
                            if (m.group(2).length() > 32) throw new IllegalArgumentException();
                            boolean percent = !m.group(3).isEmpty();
                            if (relative != percent) band = BigDecimal.ZERO;
                            relative = percent;
                            enabled = true;
                            threshold = new BigDecimal(m.group(2));
                            op = m.group(1) == null ? ">=" : m.group(1);
                        }
                }
            }
            if (relative && (threshold.signum() < 0 || threshold.compareTo(BigDecimal.valueOf(100)) > 0
                    || band.compareTo(BigDecimal.valueOf(100)) > 0)) throw new IllegalArgumentException();
        }

        private static BigDecimal number(String s) {
            if (s.length() > 32 || !NUMBER.matcher(s).matches()) throw new IllegalArgumentException();
            return new BigDecimal(s);
        }
    }

    private Settings settings;
    private final boolean defaultEnabled;
    private boolean asserted, powered, latched, dirty;
    private int signal;
    private int outputMask = ALL;
    private long pulseUntil;
    private boolean pendingReset;
    private BigDecimal flowScale, secondScale, previousValue, previousScale;
    private boolean previousAvailable;
    private boolean longSample;
    private long lastAmount, lastCapacity;

    private RedstoneControl(boolean enabled) {
        settings = new Settings(enabled);
        defaultEnabled = enabled;
    }

    public static RedstoneControl probe() { return new RedstoneControl(true); }
    public static RedstoneControl gauge() { return new RedstoneControl(false); }
    public static RedstoneControl flow(String kind, boolean fabric) {
        RedstoneControl control = gauge();
        control.flowKind(kind, fabric);
        return control;
    }

    public void flowKind(String kind, boolean fabric) {
        flowScale = BigDecimal.valueOf(kind.startsWith("ITEM") ? 64 : fabric && kind.startsWith("FLUID") ? 81000 : 1000);
        secondScale = flowScale.multiply(BigDecimal.valueOf(20));
    }

    Settings snapshot() { return new Settings(settings); }

    public int signal() { return signal; }
    public boolean powered() { return powered; }
    public int power(String side) {
        return powered && (outputMask & faceBit(side)) != 0 ? 15 : 0;
    }

    /** Compatibility value for the original ten-step shortcut. */
    public int percent() {
        return settings.enabled && settings.relative ? settings.threshold.intValue() : 0;
    }

    public void cycle() {
        int next = (percent() / 10 + 1) * 10;
        settings.enabled = next <= 100;
        settings.relative = true;
        settings.threshold = BigDecimal.valueOf(Math.min(next, 100));
        settings.op = ">=";
        settings.band = BigDecimal.ZERO;
        changed();
    }

    void apply(Settings next) {
        // Moving an output or editing a dormant pulse duration preserves the live edge.
        if (settings.sameActiveRule(next)) {
            if (settings.side.equals(next.side)) {
                settings = next;
                return;
            }
            outputMask = sideMask(next.side);
            settings = next;
            dirty = true;
        } else replaceSettings(next);
    }

    private void replaceSettings(Settings next) {
        outputMask = sideMask(next.side);
        settings = next;
        changed();
    }

    private void changed() {
        dirty = true;
        if (latched || pulseUntil != 0) powered = false;
        asserted = latched = false;
        pulseUntil = 0;
    }

    public String describe() {
        return settings.description() + (latched ? " [latched]" : "");
    }

    /** Apply the complete edit or leave the old settings and state intact. */
    public String configure(String name) {
        if (name == null || name.trim().isEmpty()) return describe() + " | " + HELP;
        if (name.length() > 128) return HELP;
        String text = name.trim();
        if ("reset".equalsIgnoreCase(text)) {
            boolean forcedHigh = "high".equals(settings.missing) && (!previousAvailable
                    || (settings.relative && previousScale.signum() <= 0));
            if (powered && (latched || pulseUntil != 0) && !forcedHigh) {
                pendingReset = true;
                powered = false;
            }
            latched = false;
            pulseUntil = 0;
            dirty = true;
        } else if ("default".equalsIgnoreCase(text)) {
            replaceSettings(new Settings(defaultEnabled));
        } else {
            Settings next = new Settings(settings);
            try {
                next.parse(text);
                if (flowScale == null && text.toLowerCase(Locale.ROOT).contains("window="))
                    throw new IllegalArgumentException();
            } catch (IllegalArgumentException invalid) {
                return "Invalid setting. " + HELP;
            }
            apply(next);
        }
        return describe();
    }

    public int window() { return settings.window; }
    public boolean isFlow() { return flowScale != null; }

    public boolean flowSample(RateTracker tracker, long time) {
        int ticks = window();
        if (ticks == 1) return sample(tracker.lastTick(), flowScale.longValueExact(), tracker.ready(1), time);
        boolean ready = tracker.ready(ticks);
        return sample(ready ? tracker.reading(ticks) : BigDecimal.ZERO,
                secondScale, ready, time);
    }

    public boolean flowSample(long value, long time) {
        return sample(value, flowScale.longValueExact(), true, time);
    }

    public boolean sample(long value, long scale, boolean available, long time) {
        if (!dirty && longSample && value == lastAmount && scale == lastCapacity && available == previousAvailable)
            return tick(time);
        boolean changed = sample(BigDecimal.valueOf(value), BigDecimal.valueOf(scale), available, time);
        longSample = true;
        lastAmount = value;
        lastCapacity = scale;
        return changed;
    }

    /** Comparator uses magnitude. Native comparisons retain sign, percent uses magnitude. */
    public boolean sample(BigDecimal value, BigDecimal capacity, boolean available, long time) {
        longSample = false;
        BigDecimal scale = settings.scale == null ? capacity : settings.scale;
        if (!dirty && previousAvailable == available && value.equals(previousValue) && scale.equals(previousScale))
            return tick(time);
        previousAvailable = available;
        previousScale = scale;
        previousValue = value;
        boolean notify = dirty;
        pendingReset = false;
        dirty = false;
        int old = signal;
        boolean wasPowered = powered;
        boolean before = asserted;
        if (!available || (scale.signum() <= 0 && settings.relative)) {
            if (!"hold".equals(settings.missing)) {
                asserted = false;
                pulseUntil = 0;
                powered = settings.enabled && "high".equals(settings.missing);
                signal = powered ? 15 : 0;
            } else if (!settings.enabled) powered = false;
            boolean expired = tick(time);
            return notify || before != asserted || old != signal || wasPowered != powered || expired;
        }
        BigDecimal magnitude = value.abs();
        signal = scale.signum() <= 0 || magnitude.signum() == 0 ? 0 :
                magnitude.compareTo(scale) >= 0 ? 15 :
                magnitude.multiply(FIFTEEN).divide(scale, 0, RoundingMode.DOWN).intValueExact();
        asserted = settings.enabled && matches(value, scale);
        boolean rising = !before && asserted;
        if ("pulse".equals(settings.mode)) {
            if (rising) pulseUntil = time + settings.duration;
            powered = time < pulseUntil;
        } else if ("latch".equals(settings.mode)) {
            if (rising) latched = true;
            powered = latched;
        } else powered = asserted;
        return notify || old != signal || wasPowered != powered || before != asserted;
    }

    private boolean matches(BigDecimal value, BigDecimal scale) {
        BigDecimal delta = settings.relative
                ? value.abs().movePointRight(2).subtract(settings.threshold.multiply(scale))
                : value.subtract(settings.threshold);
        BigDecimal band = settings.relative ? settings.band.multiply(scale) : settings.band;
        if (!asserted) band = BigDecimal.ZERO;
        switch (settings.op) {
            case ">=": return delta.compareTo(band.negate()) >= 0;
            case ">": return delta.compareTo(band.negate()) > 0;
            case "<=": return delta.compareTo(band) <= 0;
            case "<": return delta.compareTo(band) < 0;
            case "=": return delta.abs().compareTo(band) <= 0;
            default: return delta.signum() != 0 && (asserted ||
                    delta.abs().compareTo(settings.relative ? settings.band.multiply(scale) : settings.band) > 0);
        }
    }

    public boolean tick(long time) {
        boolean notify = pendingReset;
        pendingReset = false;
        if (pulseUntil == 0 || time < pulseUntil) return notify;
        pulseUntil = 0;
        boolean old = powered;
        powered = false;
        return old || notify;
    }

    public Map<String, Object> annotate(Map<String, Object> out) {
        out.put("signal", signal);
        out.put("alarm", powered);
        out.put("redstone", settings.description());
        // A user-defined comparator range can differ from a gauge's physical capacity.
        if (previousScale != null && previousScale.signum() > 0 && previousAvailable && !dirty) {
            out.put("outputScaleExact", previousScale.toPlainString());
            double range = previousScale.doubleValue();
            if (Double.isFinite(range)) out.put("outputScale", range);
        }
        out.put("latched", latched);
        return out;
    }

    public interface Target {
        RedstoneControl control();
    }

    // Each row names the world directions of the north-facing model's
    // N,E,S,W,U,D faces after the blockstate rotation. Floor and ceiling
    // mounts pitch around east, with no player-dependent roll.
    private static final int[][] MOUNT = {
        {0,1,2,3,4,5}, // north
        {1,2,3,0,4,5}, // east
        {2,3,0,1,4,5}, // south
        {3,0,1,2,4,5}, // west
        {4,1,5,3,2,0}, // up
        {5,1,4,3,0,2}  // down
    };

    private static int[] mount(String facing) {
        int bit = faceBit(facing);
        if (bit == 0) throw new IllegalArgumentException("Invalid instrument facing");
        return MOUNT[Integer.numberOfTrailingZeros(bit)];
    }

    static int rotateMask(int mask, String source, String destination) {
        if ((mask & ~ALL) != 0) throw new IllegalArgumentException();
        int[] from = mount(source), to = mount(destination);
        int rotated = 0;
        for (int i = 0; i < FACES.length; i++) {
            if ((mask & (1 << from[i])) != 0) rotated |= 1 << to[i];
        }
        return rotated;
    }

    // A clipboard is id|mode:sourceFacing|rule. The middle field is absent on
    // existing items. Never infer their source facing from the destination.
    private static final String ABSOLUTE = "absolute";
    private static final String RELATIVE = "relative";
    private static final Pattern CLIPBOARD = Pattern.compile(
            "([^|]{1,128})\\|(?:(relative|absolute):(north|east|south|west|up|down)\\|)?([^|]{1,192})");

    public static String copiedType(String rule) {
        if (rule == null) return "";
        int end = rule.indexOf('|');
        if (end <= 0 || end > 128) return "";
        String key = rule.substring(0, end);
        return key.matches("machinometry[a-z0-9_]*:[a-z0-9_]+") ? key.replace(':', '.') : "";
    }

    private static Matcher clipboard(String payload) {
        return CLIPBOARD.matcher(payload.replaceFirst("\\|(?:live|diagnostic)$", ""));
    }

    public static boolean legacyCopy(String payload) {
        if (payload == null) return false;
        Matcher clip = clipboard(payload);
        return clip.matches() && clip.group(2) == null;
    }

    /** An unused tool defaults to relative. Old clips paste in world directions. */
    public static boolean relativeMode(String payload) {
        if (payload == null || payload.isEmpty()) return true;
        Matcher clip = clipboard(payload);
        return clip.matches() && RELATIVE.equals(clip.group(2));
    }

    /** Change the tool preference without rewriting the stored world-side mask. */
    public static String withRelativeMode(String payload, boolean relative) {
        if (payload == null || payload.isEmpty() || ABSOLUTE.equals(payload))
            return relative ? "" : ABSOLUTE;
        Matcher clip = clipboard(payload);
        if (!clip.matches() || clip.group(2) == null) return payload;
        return payload.substring(0, clip.start(2)) + (relative ? RELATIVE : ABSOLUTE)
                + payload.substring(clip.end(2));
    }

    /** Portable rules never include the live latch, pulse or measured state. */
    public String copyRule(String id) {
        return id + "|" + rule();
    }

    public String copyRule(String id, String sourceFacing, boolean relative) {
        mount(sourceFacing);
        return id + "|" + (relative ? RELATIVE : ABSOLUTE) + ":" + sourceFacing + "|" + rule();
    }

    public String pasteRule(String id, String payload) {
        return pasteRule(id, payload, null);
    }

    /** Validate the original before rotating, then compare the final world rule. */
    public String pasteRule(String id, String payload, String targetFacing) {
        if (payload == null || payload.isEmpty() || ABSOLUTE.equals(payload)) return "empty";
        if (!payload.startsWith(id + "|")) return "wrong";
        Matcher clip = CLIPBOARD.matcher(payload);
        if (!clip.matches()) return "invalid";
        String text = clip.group(4);
        Settings next = new Settings(defaultEnabled);
        try {
            next.parse(text);
            if (!text.equals(rule(next)) || (!isFlow() && next.window != 1)) return "invalid";
            if (RELATIVE.equals(clip.group(2)))
                next.side = sideName(rotateMask(sideMask(next.side), clip.group(3), targetFacing));
        } catch (IllegalArgumentException invalid) {
            return "invalid";
        }
        if (!rule().equals(rule(next))) apply(next);
        return "pasted";
    }

    private String rule() { return rule(settings); }

    private static String rule(Settings settings) {
        String text = settings.description();
        if (!"pulse".equals(settings.mode) && settings.duration != 4)
            text = "pulse=" + settings.duration + " " + text;
        if (!settings.enabled) {
            text = settings.op + settings.threshold.toPlainString() + (settings.relative ? "%" : "") + " " + text;
        }
        return text;
    }

    public String save() {
        return rule() + "|" + (latched ? "1" : "0") + (asserted ? "1" : "0");
    }

    private int generation;
    int generation() { return generation; }

    public void load(String saved, int legacyThreshold) {
        generation++;
        Settings next = new Settings(defaultEnabled);
        pendingReset = false;
        signal = 0;
        powered = false;
        if (saved != null && !saved.isEmpty() && saved.length() <= 192) {
            String[] parts = saved.split("\\|", -1);
            if (parts.length == 2 && parts[1].matches("[01]{2}")) {
                try {
                    next.parse(parts[0]);
                    replaceSettings(next);
                    latched = next.enabled && next.mode.equals("latch") && parts[1].charAt(0) == '1';
                    asserted = next.enabled && parts[1].charAt(1) == '1';
                    return;
                } catch (IllegalArgumentException invalid) {
                    next = new Settings(defaultEnabled);
                }
            }
        }
        next.enabled = legacyThreshold > 0;
        next.threshold = BigDecimal.valueOf(next.enabled ? Math.min(legacyThreshold, 100) : 100);
        replaceSettings(next);
    }
}
