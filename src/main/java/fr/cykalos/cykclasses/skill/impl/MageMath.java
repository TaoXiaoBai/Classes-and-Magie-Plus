package fr.cykalos.cykclasses.skill.impl;

public final class MageMath {
    private MageMath() {}

    public static int sealTicks(long remaining) {
        return (int) Math.clamp(remaining, 0L, 60L);
    }

    // Coordinates in the vertical curtain's local frame, centered horizontally.
    public static boolean crosses(double x, double y, double z, double x2, double y2, double z2) {
        if (Math.abs(z2 - z) < 1e-8) return false;
        double t = -z / (z2 - z);
        double h = y + t * (y2 - y);
        return t >= 0 && t <= 1 && h >= 0 && h <= 3 && Math.abs(x + t * (x2 - x)) <= 2.5;
    }

    public static double trailDamage(boolean first, long continuous, boolean paid) {
        return first ? 7 : continuous >= 40 && !paid ? 3 : 0;
    }

    public static double fraction(double length, double remaining) {
        return length > 0 ? Math.clamp(remaining / length, 0, 1) : 0;
    }
}
