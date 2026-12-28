package com.nstut.machinometry.ponder;

/** Run with the registry paths discovered in the distribution JARs. */
public final class AssemblyCheck {
    public static void main(String[] ids) {
        for (String key : ids) {
            String[] item = key.split(":");
            for (boolean modern : new boolean[] { false, true }) {
                Assembly plan = Assembly.layout(item[0], item[1], block ->
                        !block.equals(modern ? "refinedstorage:crafter" : "refinedstorage:autocrafter"));
                if (plan == null || plan.size > 11 || plan.height > 11)
                    throw new AssertionError("No suitable plate for " + key);
                if (Assembly.layout(item[0], item[1], block -> false) != null)
                    throw new AssertionError("No dependency available for " + key);
                boolean support = false;
                for (Assembly.Part p : plan.parts) {
                    int x = plan.x + p.x, y = plan.y + p.y, z = plan.z + p.z;
                    if (x < 0 || x >= plan.size || y < 1 || z < 0 || z >= plan.size ||
                            p.z < 0 && !(plan.inline && p.z == -2 && p.x == 0 && p.y == 0))
                        throw new AssertionError("Unrevealed or overlapping block " + key + " " + p.block);
                    if (p.block.contains("terracotta") || p.block.contains("stained_glass"))
                        throw new AssertionError("Placeholder in " + key);
                    if (p.x == 0 && p.y == 0 && p.z == 0) support = true;
                }
                if (!support) throw new AssertionError("Unattached instrument " + key);
                if (plan.cutaway && plan.parts.size() < 40)
                    throw new AssertionError("Incomplete structure " + key);
                if (Workshop.endpoint(item[1]) != null && plan.parts.size() != 5)
                    throw new AssertionError("Incomplete transmission line " + key);
            }
        }
    }
}
