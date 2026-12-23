package fr.cykalos.cykclasses.skill.impl;

/** Geometry in blocks, yaw in the horizontal plane, time in game ticks. */
public final class AssassinMath {
    private AssassinMath() {}

    public static int ticks(double seconds) { return (int) Math.round(seconds * 20); }

    public static boolean entered(double previousSquared, double currentSquared, double facingCosine) {
        return previousSquared > 9 && currentSquared <= 9 && facingCosine >= 0.5 - 1e-9;
    }

    public static boolean shade(int light) { return light >= 0 && light <= 7; }

    /** A lunge is a straight line, not a free mark that can be carried around corners. */
    public static boolean onPath(double along, double lateral, double rise) {
        return along >= 0 && along <= 8 && Math.abs(lateral) <= 0.75 && Math.abs(rise) <= 1.5;
    }

    public static double distanceSquared(double x, double y, double z, double dx, double dy, double dz) {
        double length2 = dx * dx + dy * dy + dz * dz;
        double t = length2 == 0 ? 0 : Math.max(0, Math.min(1, (x * dx + y * dy + z * dz) / length2));
        x -= dx * t;
        y -= dy * t;
        z -= dz * t;
        return x * x + y * y + z * z;
    }
}
