package player;

import java.util.Map;

/**
 * Immutable piece of equipment.
 *
 * @param name    display name
 * @param bonuses bonus per modified stat
 */
public record Equipment(String name, Map<StatType, Double> bonuses) {

    /** Copies the bonuses so later changes to the source map have no effect. */
    public Equipment {
        bonuses = Map.copyOf(bonuses);
    }
}
