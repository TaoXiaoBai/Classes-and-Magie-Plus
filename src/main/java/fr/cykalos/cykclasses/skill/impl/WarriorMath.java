package fr.cykalos.cykclasses.skill.impl;

/** Server-independent limits. Remaining rage uses the existing wall-clock deadline. */
public final class WarriorMath {
    private WarriorMath() {}
    public static int siege(long ms) { return 5 + (int) Math.clamp(ms / 2000L, 0L, 4L); }
    public static int ticks(long ms) { return (int) Math.clamp(Math.ceilDiv(ms, 50L), 0L, Integer.MAX_VALUE); }
    public static double chase(double distance) { return Math.clamp(distance - .75, 0, 5); }
    public static double share(double lost, double hp, double missing) {
        return Math.max(0, Math.min(Math.min(5, lost * .30), Math.min(hp - 1, missing)));
    }
    public static boolean crossed(double after, double lost, double max) {
        return after > 0 && after < max / 2 && after + lost + 1e-5 >= max / 2;
    }
    public static double shield(double available, double current, double cap, boolean solo) {
        return Math.max(0, Math.min(solo ? 4 : 6, Math.min(available, cap - current)));
    }
    // Segment intersects the open line between the two players, on the same floor.
    public static boolean crosses(double before, double after, double alongBefore, double alongAfter,
                                  double yBefore, double yAfter, double length, double rise) {
        if (!(before * after < 0 || before != 0 && after == 0)) return false;
        double fraction = before / (before - after);
        double along = alongBefore + fraction * (alongAfter - alongBefore);
        return along > 0 && along < length
                && Math.abs(yBefore + fraction * (yAfter - yBefore) - rise * along / length) <= 1;
    }
}
