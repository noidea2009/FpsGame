package player;

import java.util.Arrays;

/**
 * Summed equipment bonus per stat, stored in an array indexed by
 * {@link StatType#ordinal()} for constant-time reads without boxing.
 */
public final class PlayerStats {

    /** Smallest total multiplier a stat can be reduced to. */
    private static final double MIN_MULTIPLIER = 0.1;

    private final double[] totals = new double[StatType.values().length];
    /** Summed buff per stat; unaffected by equipment changes. */
    private final double[] buffs = new double[StatType.values().length];
    /**
     * Adds to the buff total of a stat. A negative amount removes a buff.
     *
     * @param stat   modified stat
     * @param amount change in the bonus
     */
    void addBuff(StatType stat, double amount) {
        buffs[stat.ordinal()] += amount;
    }

    /** Resets every bonus to zero. */
    void clear() {
        Arrays.fill(totals, 0.0);
    }

    /**
     * Adds the bonuses of a piece.
     *
     * @param piece equipment to count
     */
    void add(Equipment piece) {
        piece.bonuses().forEach((stat, amount) -> totals[stat.ordinal()] += amount);
    }

    /**
     * Returns the summed bonus of a stat.
     *
     * @param stat stat to read
     * @return total bonus, zero without matching equipment
     */
    public double bonus(StatType stat) {
        return totals[stat.ordinal()] + buffs[stat.ordinal()];
    }

    /**
     * Applies a fractional bonus to a base value.
     *
     * @param stat stat to apply
     * @param base unmodified value
     * @return base multiplied by one plus the bonus
     */
    public double scaled(StatType stat, double base) {
        return base * Math.max(MIN_MULTIPLIER, 1.0 + bonus(stat));
    }
}
