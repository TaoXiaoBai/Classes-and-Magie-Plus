package fr.cykalos.cykclasses.skill.impl;

/** Per-cast wave ledger. Spend before spawning; blocked and missed slots are lost. */
public final class ArcherMath {
    private ArcherMath() {}
    public static final int HOLD_AT = 29, HOLD_END = HOLD_AT + 60;
    public static int ticks(double seconds) { return Math.max(1, (int) (seconds * 20)); }
    public static double pull(double distance) { return Math.min(2, Math.max(0, distance)); }
    public static double arrowBase(double damage) { return damage / 2.5; }
    public static double spread(double area, double unit) { return (2 * unit - 1) * area; }
    public static int trapEnd(double seconds) { return 6 + 5 * (int) (seconds * 4); }
    public static double offset(int slot) { return slot - 2.5; }
    public static int row(int wave) { return wave % 2 == 0 ? -1 : 1; }

    public static final class Waves {
        private final boolean hold;
        private boolean shifted;
        private int next, due = 5;
        public Waves(boolean hold) { this.hold = hold; }
        public boolean shift() {
            if (hold || shifted || next == 5) return false;
            shifted = true;
            return true;
        }
        public boolean release(int age) {
            if (!hold || next != 3 || age < HOLD_AT || age >= HOLD_END || due != HOLD_AT) return false;
            due = age + 1;
            return true;
        }
        public int take(int age) {
            if (next >= 5 || age < due || (hold && next == 3 && due == HOLD_AT)) return -1;
            due = age + 8;
            return next++;
        }
        public int remaining() { return (5 - next) * 6; }
    }
}
