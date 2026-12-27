package com.nstut.machinometry.api;

/** Camera coordinates relative to the center of a mounted dial, in blocks. */
final class DialDetail {
    static final int VIEW = 32;
    static final int LEGEND = 9;
    static final int SOLID = 12;

    private DialDetail() {}

    static boolean visible(double x, double y, double z, int nx, int ny, int nz) {
        // The casing hides all moving surfaces from the back, including vertical mounts.
        return x * nx + y * ny + z * nz > 0 && x * x + y * y + z * z < VIEW * VIEW;
    }
}
