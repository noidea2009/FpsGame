package entity;

/**
 * Attribute of anything the player can use with the interact key: pickups now,
 * doors or switches later. Whether the target is in reach and in view is decided
 * by the caller; this contract only covers what the object itself allows.
 */
public interface Interactable {

    /**
     * Reports whether the actor may interact right now. An object can refuse,
     * for example a locked door or an already used switch.
     *
     * @param actor entity attempting the interaction
     * @return true if {@link #interact(Entity)} may be called
     */
    boolean canInteract(Entity actor);

    /**
     * Performs the interaction. Callers check {@link #canInteract(Entity)} first.
     *
     * @param actor entity performing the interaction
     */
    void interact(Entity actor);
}
