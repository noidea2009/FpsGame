package player;

import entity.EntityManager;
import entity.Interactable;
import entity.LivingEntity;
import entity.MeleeStrike;
import entity.Projectile;
import input.InputHandler;
import map.WorldMap;
import util.CollisionDetector;
import util.Vector2D;

import java.awt.Color;
import java.awt.event.KeyEvent;
import java.util.concurrent.ThreadLocalRandom;

import inventory.Inventory;
import inventory.ItemStack;
/**
 * Base class for playable characters: position, facing, movement, equipment,
 * and attacking. Subclasses supply the projectile and weapon color. All
 * positions and distances are in tiles.
 */
public abstract class Player extends LivingEntity {

    /**
     * Unmodified values of one attack mode.
     *
     * @param damage          health points removed per hit
     * @param cooldownSeconds minimum time between attacks, in seconds
     */
    protected record AttackProfile(int damage, double cooldownSeconds) {
    }
    /** Inventory slot count at the start of the game. */
    private static final int INVENTORY_SLOTS = 8;
    /** Largest slot count reachable with bags. */
    private static final int MAX_INVENTORY_SLOTS = 40;

    private final Inventory inventory = new Inventory(INVENTORY_SLOTS, MAX_INVENTORY_SLOTS);

    private static final double MOUSE_ROTATION_SENSITIVITY = 0.005;
    private static final int DEFAULT_MAX_HEALTH = 100;
    private static final double INTERACTION_RANGE = 1.5;
    private static final double CRIT_MULTIPLIER = 2.0;
    /** Duration of the melee swing animation, in seconds. */
    private static final double SWING_SECONDS = 0.2;

    private final PlayerStats stats = new PlayerStats();
    private final AttackProfile ranged;
    private final AttackProfile melee;
    private final double baseMoveSpeed;
    private final double rotationSpeed;

    private AttackMode attackMode = AttackMode.RANGED;
    private double directionAngle;
    private double cooldownRemaining;
    private double swingRemaining;

    /**
     * Constructs a player.
     *
     * @param startX        starting x coordinate, in tiles
     * @param startY        starting y coordinate, in tiles
     * @param startAngle    initial facing direction, in radians
     * @param moveSpeed     unmodified movement speed, in tiles per second
     * @param rotationSpeed rotational speed, in radians per second
     * @param ranged        unmodified ranged attack values
     * @param melee         unmodified melee attack values
     */
    protected Player(double startX, double startY, double startAngle,
                     double moveSpeed, double rotationSpeed,
                     AttackProfile ranged, AttackProfile melee) {
        super(startX, startY, CollisionDetector.DEFAULT_PLAYER_RADIUS, DEFAULT_MAX_HEALTH);
        this.directionAngle = startAngle;
        this.baseMoveSpeed = moveSpeed;
        this.rotationSpeed = rotationSpeed;
        this.ranged = ranged;
        this.melee = melee;
    }

    /**
     * Creates the character's ranged projectile.
     *
     * @param damage final damage of this attack
     * @return a projectile owned by this player
     */
    protected abstract Projectile createProjectile(int damage);

    /**
     * Returns the color of the character's melee weapon.
     *
     * @return weapon color
     */
    public abstract Color getMeleeColor();

    /**
     * Applies movement and rotation, then advances the attack timers.
     *
     * @param map   world map used for collision checks
     * @param input current key and mouse state
     * @param dt    elapsed time, in seconds
     */
    public void update(WorldMap map, InputHandler input, double dt) {
        applyKeyboardMovement(map, input, dt);
        applyRotation(input, dt);
        cooldownRemaining = Math.max(0.0, cooldownRemaining - dt);
        swingRemaining = Math.max(0.0, swingRemaining - dt);
    }

    /**
     * Attacks in the facing direction using the active mode, if the cooldown allows.
     *
     * @param manager manager receiving the projectile or strike
     * @return true if an attack was made
     */
    public boolean attack(EntityManager manager) {
        if (cooldownRemaining > 0.0) {
            return false;
        }
        boolean isMelee = attackMode == AttackMode.MELEE;
        AttackProfile profile = isMelee ? melee : ranged;
        cooldownRemaining = profile.cooldownSeconds() / (1.0 + stats.bonus(StatType.ATTACK_SPEED));
        int damage = rollDamage(profile.damage());

        if (isMelee) {
            swingRemaining = SWING_SECONDS;
            manager.addEntity(new MeleeStrike(this, directionAngle, damage));
        } else {
            manager.addEntity(createProjectile(damage));
        }
        return true;
    }

    /**
     * Applies the damage bonus and rolls for a critical hit.
     *
     * @param base unmodified damage
     * @return final damage, at least 1
     */
    private int rollDamage(int base) {
        double damage = stats.scaled(StatType.DAMAGE, base);
        if (ThreadLocalRandom.current().nextDouble() < stats.bonus(StatType.CRIT_CHANCE)) {
            damage *= CRIT_MULTIPLIER;
        }
        return Math.max(1, (int) Math.round(damage));
    }

    /**
     * Adds equipment and updates maximum health.
     *
     * @param piece equipment to carry
     * @throws IllegalStateException if every slot is full
     */
    public void equip(Equipment piece) {
        stats.add(piece);
        setMaxHealth((int) Math.round(stats.scaled(StatType.MAX_HEALTH, DEFAULT_MAX_HEALTH)));
    }

    /**
     * Uses the nearest visible interactable within reach.
     *
     * @param manager manager providing entity and wall queries
     * @return the object used, or null if nothing was usable
     */
    public Interactable interact(EntityManager manager) {
        Interactable target = manager.firstAlongRay(
                Interactable.class, getX(), getY(),
                Math.cos(directionAngle), Math.sin(directionAngle), INTERACTION_RANGE);
        if (target == null || !target.canInteract(this)) {
            return null;
        }
        target.interact(this);
        return target;
    }

    /**
     * Returns the movement speed including equipment.
     *
     * @return speed, in tiles per second
     */
    private double moveSpeed() {
        return stats.scaled(StatType.MOVE_SPEED, baseMoveSpeed);
    }

    /**
     * Moves once along the combined, normalized direction of the held keys.
     *
     * @param map   world map used for collision checks
     * @param input current key state
     * @param dt    elapsed time, in seconds
     */
    private void applyKeyboardMovement(WorldMap map, InputHandler input, double dt) {
        int forwardAxis = axisValue(input.isKeyDown(KeyEvent.VK_W), input.isKeyDown(KeyEvent.VK_S));
        int strafeAxis = axisValue(input.isKeyDown(KeyEvent.VK_D), input.isKeyDown(KeyEvent.VK_A));
        if (forwardAxis == 0 && strafeAxis == 0) {
            return;
        }
        Vector2D displacement = Vector2D.fromAngle(directionAngle).scale(forwardAxis)
                .add(Vector2D.fromAngle(directionAngle + Math.PI / 2).scale(strafeAxis))
                .normalize()
                .scale(moveSpeed() * dt);
        moveWithCollision(displacement.getX(), displacement.getY(), map);
    }

    /**
     * Applies keyboard and mouse rotation.
     *
     * @param input current key and mouse state
     * @param dt    elapsed time, in seconds
     */
    private void applyRotation(InputHandler input, double dt) {
        int turn = axisValue(input.isKeyDown(KeyEvent.VK_RIGHT), input.isKeyDown(KeyEvent.VK_LEFT));
        rotate(turn * rotationSpeed * dt + input.getMouseDeltaX() * MOUSE_ROTATION_SENSITIVITY);
    }

    /**
     * Converts two opposing key states into an axis value.
     *
     * @param positive true if the positive key is held
     * @param negative true if the negative key is held
     * @return 1, -1, or 0
     */
    private static int axisValue(boolean positive, boolean negative) {
        return (positive ? 1 : 0) - (negative ? 1 : 0);
    }

    /**
     * Turns the facing direction and normalizes it to [0, 2π).
     *
     * @param deltaAngle change in radians; positive is clockwise
     */
    public void rotate(double deltaAngle) {
        double twoPi = 2 * Math.PI;
        directionAngle = (((directionAngle + deltaAngle) % twoPi) + twoPi) % twoPi;
    }

    /**
     * Returns the facing direction.
     *
     * @return angle in radians
     */
    public double getDirectionAngle() {
        return directionAngle;
    }

    /**
     * Returns equipment and bonuses.
     *
     * @return player stats
     */
    public PlayerStats getStats() {
        return stats;
    }

    /**
     * Returns the active attack mode.
     *
     * @return attack mode
     */
    public AttackMode getAttackMode() {
        return attackMode;
    }

    /**
     * Replaces the active attack mode.
     *
     * @param mode new attack mode
     */
    public void setAttackMode(AttackMode mode) {
        attackMode = mode;
    }

    /**
     * Returns how far the melee swing animation has advanced.
     *
     * @return value in [0, 1), or -1 when no swing is active
     */
    public double getSwingProgress() {
        return swingRemaining > 0.0 ? 1.0 - swingRemaining / SWING_SECONDS : -1.0;
    }
    /**
     * Returns the carried items.
     *
     * @return player inventory
     */
    public Inventory getInventory() {
        return inventory;
    }

    /**
     * Uses one unit of the item in a slot, if it would have an effect.
     *
     * @param slot inventory slot index
     * @return true if the item was used
     */
    public boolean useItem(int slot) {
        ItemStack stack = inventory.get(slot);
        if (stack == null || !stack.item().canApply(this)) {
            return false;
        }
        inventory.removeOne(slot);
        stack.item().applyTo(this);
        return true;
    }
}

