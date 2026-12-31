package player;

import java.util.Map;
import java.util.Objects;

/**
 * Immutable piece of equipment.
 *
 * @param name       display name
 * @param slot       slot the piece occupies
 * @param attackMode attack mode granted; only read for the main hand
 * @param bonuses    bonus per modified stat
 */
public record Equipment(String name, EquipmentSlot slot, AttackMode attackMode,
                        Map<StatType, Double> bonuses) {

    /** Validates the slot and mode and copies the bonuses. */
    public Equipment {
        Objects.requireNonNull(slot, "slot");
        Objects.requireNonNull(attackMode, "attackMode");
        bonuses = Map.copyOf(bonuses);
    }

    /**
     * Constructs a piece that keeps the default ranged attack.
     *
     * @param name    display name
     * @param slot    slot the piece occupies
     * @param bonuses bonus per modified stat
     */
    public Equipment(String name, EquipmentSlot slot, Map<StatType, Double> bonuses) {
        this(name, slot, AttackMode.RANGED, bonuses);
    }
}
