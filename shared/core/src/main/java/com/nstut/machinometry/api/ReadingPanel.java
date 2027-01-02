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
        default String chart() { return ""; }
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
    public interface Fill { void rect(int left, int top, int right, int bottom, int color); }

    /** One renderer across OpenUI versions. Coordinates are relative to the chart widget. */
    public static final class Chart {
        private String encoded = "";
        private String[] data = {""};

        public Chart update(String next) {
            if (!encoded.equals(next)) {
                encoded = next;
                data = next.split("[|]", 5);
                if (data.length != 5 || !data[0].matches("[A-s]{1,60}")) data = new String[]{""};
            }
            return this;
        }

        public String value(int i) {
            if (i == 0) return data[0].length() + "/60";
            if (data.length == 1) return i == 4 ? "" : "—";
            return data[i];
        }

        public void draw(Fill fill, int w, int h, boolean light) {
            if (w < 12 || h < 12) return;
            int grid = light ? 0xFFD2D9E5 : 0xFF313744;
            int ink = light ? 0xFF1464AE : 0xFF62E6C4;
            int shade = light ? 0xFFC6DCF3 : 0xFF204342;
            fill.rect(0, 0, w, h, light ? 0xFFF3F6FA : 0xFF171B22);
            for (int i = 1; i < 4; i++) fill.rect(0, h*i/4, w, h*i/4+1, grid);
            for (int i = 1; i < 8; i++) fill.rect(w*i/8, 0, w*i/8+1, h, grid);
            String points = data[0];
            if (points.isEmpty()) return;
            int lastX = 0, lastY = 0;
            for (int i = 0; i < points.length(); i++) {
                int x = points.length() == 1 ? w-5 : 4 + i*(w-9)/(points.length()-1);
                int y = h-5 - (points.charAt(i)-'A')*(h-10)/50;
                if (i > 0) {
                    int prev = lastY;
                    for (int col = lastX+1; col <= x; col++) {
                        int row = lastY + (y-lastY)*(col-lastX)/(x-lastX);
                        fill.rect(col, row+1, col+1, h-1, shade);
                        fill.rect(col, Math.min(prev,row)-1, col+1, Math.max(prev,row)+1, ink);
                        prev = row;
                    }
                }
                lastX = x;
                lastY = y;
            }
            fill.rect(lastX-2, lastY-2, lastX+3, lastY+3, ink);
        }
    }

    private ReadingPanel() {}
}
