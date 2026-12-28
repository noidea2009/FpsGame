package player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Carried equipment and the summed bonus per stat. Totals are stored in an array
 * indexed by {@link StatType#ordinal()}, giving constant-time reads without boxing.
 */
public final class PlayerStats {

    /** Maximum number of equipment pieces carried at once. */
    public static final int MAX_SLOTS = 4;

    private final List<Equipment> equipment = new ArrayList<>(MAX_SLOTS);
    private final double[] totals = new double[StatType.values().length];

    /**
     * Reports whether another piece can be carried.
     *
     * @return true if a slot is empty
     */
    public boolean hasFreeSlot() {
        return equipment.size() < MAX_SLOTS;
    }

    /**
     * Adds a piece and its bonuses.
     *
     * @param piece equipment to add
     * @throws IllegalStateException if every slot is full
     */
    void add(Equipment piece) {
        if (!hasFreeSlot()) {
            throw new IllegalStateException("No free equipment slot.");
        }
        equipment.add(piece);
        piece.bonuses().forEach((stat, amount) -> totals[stat.ordinal()] += amount);
    }

    /**
     * Returns the summed bonus of a stat.
     *
     * @param stat stat to read
     * @return total bonus, zero without matching equipment
     */
    public double bonus(StatType stat) {
        return totals[stat.ordinal()];
    }

    /**
     * Applies a fractional bonus to a base value.
     *
     * @param stat stat to apply
     * @param base unmodified value
     * @return base multiplied by one plus the bonus
     */
    public double scaled(StatType stat, double base) {
        return base * (1.0 + bonus(stat));
    }

    /**
     * Returns the carried equipment.
     *
     * @return read-only view of the equipment
     */
    public List<Equipment> getEquipment() {
        return Collections.unmodifiableList(equipment);
    }
}
