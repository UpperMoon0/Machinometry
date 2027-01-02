package com.nstut.machinometry.api;

import com.nstut.machinometry.core.RedstoneControl;

/** Shared by the menu and the configurator. All choices are resolved against the server's readers. */
public final class ReadingPanel {
    public interface Source {
        String readingId();
        default String[] choices() { return new String[]{readingId()}; }
        default boolean locked() { return false; }
        boolean pinned();
        void selectReading(String id, boolean diagnostic);
        String inspection();
        String statistics();
    }

    public static Source of(Object target, RedstoneControl control) {
        return target instanceof Source && !control.isFlow() ? (Source) target : null;
    }

    private static boolean allowed(Source source, String id, boolean diagnostic) {
        if (diagnostic && !History.supports(id)) return false;
        if (source.locked() && !source.readingId().equals(id)) return false;
        for (String choice : source.choices()) if (choice.equals(id)) return true;
        return false;
    }

    public static String copy(Object target, RedstoneControl control, String id, String facing, boolean relative) {
        Source source = of(target, control);
        String rule = control.copyRule(id, facing, relative);
        return source == null ? rule : rule + (source.pinned() ? "|diagnostic" : "|live");
    }

    public static String paste(Object target, RedstoneControl control, String id, String data, String facing) {
        boolean diagnostic = data != null && data.endsWith("|diagnostic");
        if (!diagnostic && (data == null || !data.endsWith("|live"))) return control.pasteRule(id, data, facing);
        Source source = of(target, control);
        String selected = RedstoneControl.copiedType(data).replace('.', ':');
        if (source != null && source.locked() && !source.readingId().equals(selected)
                && ProbeModes.primary(source.readingId()).equals(ProbeModes.primary(selected))) return "linkedMode";
        if (source == null || !allowed(source, selected, diagnostic)) return "wrong";
        String rule = data.substring(0, data.lastIndexOf('|'));
        // Validate the entire rule, including side rotation, before switching away from the old alarm.
        String result = RedstoneControl.probe().pasteRule(selected, rule, facing);
        if (!"pasted".equals(result)) return result;
        source.selectReading(selected, diagnostic);
        return control.pasteRule(selected, rule, facing);
    }

    public static final int FIRST = 80, LIMIT = 100;
    public static String describe(Source source) {
        StringBuilder text = new StringBuilder(source.pinned() ? "1" : "0");
        text.append(source.locked() ? '1' : '0').append(',').append(source.readingId());
        for (String id : source.choices()) text.append(',').append(History.supports(id) ? '1' : '0').append(id);
        return text.toString();
    }

    /** Vanilla chest fallback for installations without the optional screen library. */
    public static boolean press(Source source, int slot) {
        if (source == null || slot != 21 && slot != 22) return false;
        Draft draft = new Draft(describe(source));
        if (slot == 22) return apply(source, draft.code(draft.active, !draft.pinned));
        for (int i = 0; i < draft.count(); i++) {
            if (!draft.active.equals(draft.id(i)) || draft.count() == 1) continue;
            String next = draft.id((i + 1) % draft.count());
            return apply(source, draft.code(next, draft.pinned && draft.supports(next)));
        }
        return false;
    }

    public static boolean apply(Source source, int code) {
        if (source == null || code < FIRST || code >= LIMIT) return false;
        int index = (code - FIRST) / 2;
        String[] choices = source.choices();
        boolean pin = (code & 1) != 0;
        if (index >= choices.length || !allowed(source, choices[index], pin)) return false;
        source.selectReading(choices[index], pin);
        return true;
    }

    /** A menu snapshot. History belongs to the saved reading until the new selection is applied. */
    public static final class Draft {
        public final boolean locked;
        public final String active;
        public final boolean pinned;
        private final String[] fields;
        public Draft(String text) {
            fields = text.split(",");
            if (fields.length < 3 || fields.length > 12) throw new IllegalArgumentException("Reading count");
            pinned = fields[0].startsWith("1");
            locked = fields[0].endsWith("1");
            active = fields[1];
        }
        public int count() { return fields.length - 2; }
        public String id(int index) { return fields[index + 2].substring(1); }
        public boolean supports(String id) {
            for (int i = 0; i < count(); i++) if (id(i).equals(id)) return fields[i + 2].startsWith("1");
            return false;
        }
        public int code(String id, boolean diagnostic) {
            if (locked && !active.equals(id) || diagnostic && !supports(id)) return -1;
            for (int i = 0; i < count(); i++) if (id(i).equals(id)) return FIRST + 2 * i + (diagnostic ? 1 : 0);
            return -1;
        }
    }
    private ReadingPanel() {}
}
