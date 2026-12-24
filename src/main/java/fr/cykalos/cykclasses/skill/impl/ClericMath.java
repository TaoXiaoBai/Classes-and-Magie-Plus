package fr.cykalos.cykclasses.skill.impl;

public final class ClericMath {
    private ClericMath() {}

    public static double remaining(double budget, double before, double after) {
        return Math.max(0, budget - Math.max(0, after - before));
    }

    public static double relay(double original, double before, double after) {
        return remaining(original * 1.5, before, after);
    }

    public static double deficit(double health, double max) {
        return max > 0 ? Math.max(0, 1 - health / max) : 0;
    }

    /** Entity health is stored as float, the attribute cap as double. Only gate target selection. */
    public static boolean injured(double health, double max) {
        return health < max - 0.01;
    }

    public static double pull(double distance) { return Math.min(2, Math.max(0, distance)); }

    public static int ticks(double seconds) { return Math.max(1, (int) (seconds * 20)); }

    public static boolean damageTick(long elapsed, int duration) {
        return elapsed > 0 && elapsed <= duration && elapsed % 20 == 1;
    }
}
