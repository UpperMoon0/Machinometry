package com.nstut.machinometry.api;

/** Camera coordinates relative to the center of a mounted dial, in blocks. */
final class DialDetail {
    static final int VIEW = 32;
    static final int LEGEND = 9;
    static final int SOLID = 12;

    private DialDetail() {}

    // Cache only translated instrument names, never live readings or world objects.
    // Divide on the nearest word boundary. A single long word is scaled to fit.
    private static final java.util.Map<String, String[]> plates = new java.util.HashMap<>();

    // Idle lettering follows the viewer on floor and ceiling mounts. The
    // calibrated scale and live needle always stay in the block's frame.
    static float plateRotation(float yaw, int normalY) {
        return Math.round(yaw / 90f) * 90f * normalY;
    }

    static String[] nameplate(String name) {
        return plates.computeIfAbsent(name, text -> {
            int split = -1;
            for (int i = 1; i < text.length() - 1; i++) {
                if (text.charAt(i) == ' ' && (split < 0 ||
                        Math.abs(2*i - text.length()) < Math.abs(2*split - text.length()))) split = i;
            }
            return split < 0 ? new String[]{text} : new String[]{text.substring(0, split), text.substring(split + 1)};
        });
    }

    static boolean visible(double x, double y, double z, int nx, int ny, int nz) {
        // The casing hides all moving surfaces from the back, including vertical mounts.
        return x * nx + y * ny + z * nz > 0 && x * x + y * y + z * z < VIEW * VIEW;
    }
}
