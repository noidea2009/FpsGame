package player;

import entity.EntityManager;
import entity.Interactable;
import entity.LivingEntity;
import entity.MeleeStrike;
import entity.Projectile;
import input.InputHandler;
import inventory.Inventory;
import inventory.ItemStack;
import map.WorldMap;
import util.CollisionDetector;
import util.Vector2D;

import java.awt.Color;
import java.awt.event.KeyEvent;
import java.util.concurrent.ThreadLocalRandom;
import entity.ArchedProjectile;
import entity.MoonlightArc;
import player.EquipmentSlot;
import weapon.ChargeableWeapon;
/**
 * Base class for playable characters: position, facing, movement, inventory,
 * equipment, and attacking. Subclasses supply the projectile and weapon color.
 * All positions and distances are in tiles.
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
    private static final double MOUSE_ROTATION_SENSITIVITY = 0.005;
    private static final int DEFAULT_MAX_HEALTH = 100;
    private static final double INTERACTION_RANGE = 1.5;
    private static final double CRIT_MULTIPLIER = 2.0;
    private static final double MAX_DAMAGE_REDUCTION = 0.75;
    /** Duration of the melee swing animation, in seconds. */
    private static final double SWING_SECONDS = 0.2;

    private final Inventory inventory = new Inventory(INVENTORY_SLOTS, MAX_INVENTORY_SLOTS);
    private final PlayerStats stats = new PlayerStats();
    private final EquipmentManager equipment = new EquipmentManager(inventory, stats, this::applyMaxHealth);
    private final AttackProfile ranged;
    private final AttackProfile melee;
    private final double baseMoveSpeed;
    private final double rotationSpeed;

    private double directionAngle;
    private double cooldownRemaining;
    private double swingRemaining;


    private boolean charging;
    private double chargeSeconds;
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
        boolean isMelee = getAttackMode() == AttackMode.MELEE;
        AttackProfile profile = isMelee ? melee : ranged;
        startCooldown(profile);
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
     * Returns the projectile speed including bonuses.
     *
     * @return speed, in tiles per second
     */
    protected abstract double getProjectileSpeed();

    /**
     * Returns the projectile pierce count including bonuses.
     *
     * @return targets passed through
     */
    protected abstract int getProjectilePierces();

    /**
     * Returns the projectile bounce count including bonuses.
     *
     * @return wall bounces allowed
     */
    protected abstract int getProjectileBounces();

    /**
     * Applies or removes a buff and updates dependent values.
     *
     * @param stat   modified stat
     * @param amount change in the bonus; negative to remove
     */
    public void addBuff(StatType stat, double amount) {
        stats.addBuff(stat, amount);
        applyMaxHealth();
    }

    /**
     * Returns the final values used by combat and movement.
     *
     * @return current stat sheet
     */
    public StatSheet getStatSheet() {
        return new StatSheet(toDamage(rawDamage()), 1.0 / attackCooldown(),
                Math.max(0.0, Math.min(1.0, stats.bonus(StatType.CRIT_CHANCE))),
                damageReduction(), moveSpeed(), getProjectileSpeed(),
                getProjectilePierces(), getProjectileBounces());
    }

    /**
     * Returns the base values of the active attack mode.
     *
     * @return melee or ranged profile
     */
    private AttackProfile activeProfile() {
        return getAttackMode() == AttackMode.MELEE ? melee : ranged;
    }

    /**
     * Computes (base + weapon) * attack multiplier.
     *
     * @return unrounded damage without a critical hit
     */
    private double rawDamage() {
        return stats.scaled(StatType.DAMAGE,
                activeProfile().damage() + stats.bonus(StatType.FLAT_DAMAGE));
    }

    /**
     * Rounds a damage value, with a minimum of 1.
     *
     * @param damage unrounded damage
     * @return whole damage
     */
    private static int toDamage(double damage) {
        return Math.max(1, (int) Math.round(damage));
    }

    /**
     * Adds weapon damage to base damage, applies the damage multiplier,
     * then rolls for a critical hit. Enemy defense is not applied.
     *
     * @param base unmodified player damage
     * @return final damage, at least 1
     */
    private int rollDamage(int base) {
        double damage = stats.scaled(StatType.DAMAGE, base + stats.bonus(StatType.FLAT_DAMAGE));
        if (ThreadLocalRandom.current().nextDouble() < stats.bonus(StatType.CRIT_CHANCE)) {
            damage *= CRIT_MULTIPLIER;
        }
        return Math.max(1, (int) Math.round(damage));
    }

    /**
     * Returns the time between attacks of the active mode.
     *
     * @return cooldown, in seconds
     */
    private double attackCooldown() {
        return activeProfile().cooldownSeconds() / stats.scaled(StatType.ATTACK_SPEED, 1.0);
    }

    /**
     * Returns the capped damage reduction.
     *
     * @return fraction of incoming damage removed
     */
    private double damageReduction() {
        return Math.min(MAX_DAMAGE_REDUCTION, stats.bonus(StatType.DAMAGE_REDUCTION));
    }

    /** {@inheritDoc} */
    @Override
    protected int reduceDamage(int amount) {
        return toDamage(amount * (1.0 - damageReduction()));
    }

    /**
     * Returns the movement speed including bonuses.
     *
     * @return speed, in tiles per second
     */
    private double moveSpeed() {
        return stats.scaled(StatType.MOVE_SPEED, baseMoveSpeed);
    }


    /** Updates maximum health from the current bonuses. */
    private void applyMaxHealth() {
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
     * Returns the summed equipment bonuses.
     *
     * @return player stats
     */
    public PlayerStats getStats() {
        return stats;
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
     * Returns the equipped items.
     *
     * @return equipment manager
     */
    public EquipmentManager getEquipment() {
        return equipment;
    }

    /**
     * Reports whether the character is able to use a piece of equipment.
     *
     * @param piece equipment to test
     * @return true if the piece can be equipped
     */
    public boolean canEquip(Equipment piece) {
        return true;
    }


    /**
     * Returns the active attack mode, decided by the main hand item.
     *
     * @return attack mode
     */
    public AttackMode getAttackMode() {
        return equipment.attackMode();
    }

    public void setAttackMode(AttackMode mode) {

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
     * Processes the attack button. Melee weapons charge while the button is held
     * and attack on release; ranged weapons attack while the button is held.
     *
     * @param held    true while the attack button is down
     * @param dt      elapsed time, in seconds
     * @param manager manager receiving attacks
     */
    public void handleAttack(boolean held, double dt, EntityManager manager) {
        if (getAttackMode() != AttackMode.MELEE) {
            cancelCharge();
            if (held) {
                attack(manager);
            }
        } else if (held) {
            if (charging || cooldownRemaining <= 0.0) {
                charging = true;
                chargeSeconds += dt;
            }
        } else if (charging) {
            releaseCharge(manager);
            cancelCharge();
        }
    }

    /** Discards any charge in progress without attacking. */
    public void cancelCharge() {
        charging = false;
        chargeSeconds = 0.0;
    }

    /**
     * Performs the highest charge stage reached.
     *
     * @param manager manager receiving attacks
     */
    private void releaseCharge(EntityManager manager) {
        ChargeableWeapon weapon = equippedChargeableWeapon();
        if (weapon != null && chargeSeconds >= weapon.chargeSeconds()) {
            if (cooldownRemaining <= 0.0) {
                startCooldown(melee);
                int damage = rollDamage(weapon.chargedBaseDamage());
                swingRemaining = SWING_SECONDS;
                manager.addEntity(new MoonlightArc(getX(), getY(), directionAngle, damage, this));
            }
        } else {
            attack(manager);
        }
    }

    /**
     * Returns the currently equipped chargeable main-hand weapon, if present.
     *
     * @return equipped chargeable weapon, or null for ordinary weapons
     */
    private ChargeableWeapon equippedChargeableWeapon() {
        var equipped = equipment.get(EquipmentSlot.MAIN_HAND);
        if (equipped == null || equipped.equipment().weapon() == null) {
            return null;
        }
        return equipped.equipment().weapon() instanceof ChargeableWeapon chargeable ? chargeable : null;
    }

    /**
     * Starts the attack cooldown, shortened by attack speed.
     *
     * @param profile attack whose cooldown applies
     */
    private void startCooldown(AttackProfile profile) {
        cooldownRemaining = profile.cooldownSeconds() / stats.scaled(StatType.ATTACK_SPEED, 1.0);
    }
}
