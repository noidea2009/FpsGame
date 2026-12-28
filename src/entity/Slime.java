package entity;

import util.CollisionDetector;
import util.GridRaycaster;
import util.Vector2D;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Enemy driven by a four-state machine. WANDER walks to random nearby points.
 * CHASE follows a path to the position the player held when the path was planned.
 * ATTACK stands still and strikes on a cooldown, keeping the current path.
 * SEARCH visits the last seen position and nearby points before wandering again.
 * A new path is requested only when the current one is finished, except that the
 * wander path is dropped when the slime is first alerted.
 */
public class Slime extends Enemy {

    private static final int VISION_INTERVAL_FRAMES = 10;
    private static final double VISION_RANGE = 8.0;
    /** Cosine of half the 120 degree field of view. */
    private static final double VISION_MIN_DOT = 0.5;
    private static final int ATTACK_DAMAGE = 10;
    private static final double ATTACK_COOLDOWN_SECONDS = 1.0;
    private static final double PATH_DELAY_SECONDS = 0.5;
    private static final double WANDER_RADIUS = 3.0;
    private static final double SEARCH_RADIUS = 3.0;
    private static final int SEARCH_POINT_COUNT = 3;
    private static final int RANDOM_POINT_ATTEMPTS = 8;

    private enum State { WANDER, CHASE, ATTACK, SEARCH }

    /** Number of slimes created, used to stagger vision checks. */
    private static int createdCount;

    private final Deque<Vector2D> path = new ArrayDeque<>();
    private final Deque<Vector2D> searchGoals = new ArrayDeque<>();

    private State state = State.WANDER;
    private Vector2D facing = Vector2D.fromAngle(ThreadLocalRandom.current().nextDouble(2 * Math.PI));
    private Vector2D lastSeen = Vector2D.ZERO;
    private int framesUntilLook = createdCount++ % VISION_INTERVAL_FRAMES;
    private boolean playerVisible;
    /** True once the current chase has requested a path. */
    private boolean chasePlanned;
    private int previousHealth;
    private double attackCooldown;
    private double pathDelay;

    /**
     * Constructs a slime at full health.
     *
     * @param x           starting world-space x coordinate, in tiles
     * @param y           starting world-space y coordinate, in tiles
     * @param maxHealth   maximum and starting health; must be positive
     * @param moveSpeed   movement speed, in tiles per second
     * @param attackRange distance at which the slime attacks, in tiles
     */
    public Slime(double x, double y, int maxHealth, double moveSpeed, double attackRange) {
        super(x, y, maxHealth, moveSpeed, attackRange);
        previousHealth = maxHealth;
    }

    /**
     * Runs perception, state selection, and the behavior of the current state.
     *
     * @param dt      elapsed time since the previous frame, in seconds
     * @param manager manager owning this slime
     */
    @Override
    public void update(double dt, EntityManager manager) {
        attackCooldown = Math.max(0.0, attackCooldown - dt);
        pathDelay = Math.max(0.0, pathDelay - dt);
        Entity player = manager.getPlayer();

        look(player, manager);
        reactToDamage(player);
        chooseState(player);

        if (state == State.ATTACK) {
            attack(player, manager);
            return;
        }
        if (path.isEmpty()) {
            planPath(player, manager);
        }
        followPath(dt, manager);
    }

    /**
     * Refreshes visibility once every {@value #VISION_INTERVAL_FRAMES} frames.
     *
     * @param player  player entity
     * @param manager manager providing the map
     */
    private void look(Entity player, EntityManager manager) {
        if (framesUntilLook-- > 0) {
            return;
        }
        framesUntilLook = VISION_INTERVAL_FRAMES - 1;
        playerVisible = canSee(player, manager);
        if (playerVisible) {
            lastSeen = positionOf(player);
        }
    }

    /**
     * Tests distance, then field of view, then line of sight.
     *
     * @param player  player entity
     * @param manager manager providing the map
     * @return true if the player is visible
     */
    private boolean canSee(Entity player, EntityManager manager) {
        if (distanceSquaredTo(player) > VISION_RANGE * VISION_RANGE) {
            return false;
        }
        Vector2D offset = positionOf(player).subtract(positionOf(this));
        Vector2D direction = offset.normalizeOrZero();
        if (direction == Vector2D.ZERO) {
            return true;
        }
        if (facing.dot(direction) < VISION_MIN_DOT) {
            return false;
        }
        return GridRaycaster.cast(manager.getMap(), getX(), getY(), direction.getX(), direction.getY())
                .getDistance() > offset.length();
    }

    /**
     * Starts a chase toward the attacker when damaged by an unseen player.
     *
     * @param player player entity, the source of all damage to enemies
     */
    private void reactToDamage(Entity player) {
        if (getHealth() < previousHealth && !playerVisible) {
            lastSeen = positionOf(player);
            if (state == State.WANDER) {
                path.clear();
            }
            state = State.CHASE;
            chasePlanned = false;
            face(lastSeen);
        }
        previousHealth = getHealth();
    }

    /**
     * Applies the transitions driven by visibility and attack range.
     *
     * @param player player entity
     */
    private void chooseState(Entity player) {
        if (playerVisible) {
            if (state == State.WANDER) {
                path.clear();
                chasePlanned = false;
            }
            boolean inRange = distanceSquaredTo(player) <= getAttackRange() * getAttackRange();
            state = inRange ? State.ATTACK : State.CHASE;
        } else if (state == State.ATTACK) {
            state = State.CHASE;
        }
    }

    /**
     * Faces the player and spawns a melee strike when the cooldown allows.
     *
     * @param player  player entity
     * @param manager manager receiving the strike
     */
    private void attack(Entity player, EntityManager manager) {
        face(positionOf(player));
        if (attackCooldown <= 0.0) {
            manager.addEntity(new MeleeStrike(this, Math.atan2(facing.getY(), facing.getX()), ATTACK_DAMAGE));
            attackCooldown = ATTACK_COOLDOWN_SECONDS;
        }
    }

    /**
     * Chooses the next destination after the current path is finished.
     *
     * @param player  player entity
     * @param manager manager providing the planner and map
     */
    private void planPath(Entity player, EntityManager manager) {
        switch (state) {
            case CHASE -> {
                if (playerVisible || !chasePlanned) {
                    if (requestPath(playerVisible ? positionOf(player) : lastSeen, manager)) {
                        chasePlanned = true;
                    }
                } else {
                    startSearch(manager);
                }
            }
            case SEARCH -> {
                Vector2D goal = searchGoals.peek();
                if (goal == null) {
                    state = State.WANDER;
                } else if (requestPath(goal, manager)) {
                    searchGoals.poll();
                }
            }
            case WANDER -> {
                if (pathDelay <= 0.0) {
                    Vector2D goal = randomPointNear(positionOf(this), WANDER_RADIUS, manager);
                    if (goal != null) {
                        requestPath(goal, manager);
                    }
                }
            }
            default -> {
            }
        }
    }

    /**
     * Requests a path, respecting both the per-slime delay and the frame budget.
     *
     * @param goal    destination
     * @param manager manager providing the planner
     * @return true if the request was served
     */
    private boolean requestPath(Vector2D goal, EntityManager manager) {
        if (pathDelay > 0.0
                || !manager.getPathFinder().requestPath(positionOf(this), goal, getRadius(), path)) {
            return false;
        }
        pathDelay = PATH_DELAY_SECONDS;
        return true;
    }

    /**
     * Enters SEARCH with the last seen position followed by random nearby points.
     *
     * @param manager manager providing the map
     */
    private void startSearch(EntityManager manager) {
        state = State.SEARCH;
        searchGoals.clear();
        searchGoals.add(lastSeen);
        for (int i = 0; i < SEARCH_POINT_COUNT; i++) {
            Vector2D point = randomPointNear(lastSeen, SEARCH_RADIUS, manager);
            if (point != null) {
                searchGoals.add(point);
            }
        }
    }

    /**
     * Picks a random point, free of walls, near a center.
     *
     * @param center  center of the area
     * @param radius  maximum distance from the center, in tiles; above 1
     * @param manager manager providing the map
     * @return a walkable point, or null if every attempt hit a wall
     */
    private Vector2D randomPointNear(Vector2D center, double radius, EntityManager manager) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < RANDOM_POINT_ATTEMPTS; i++) {
            Vector2D point = center.add(Vector2D.fromAngle(random.nextDouble(2 * Math.PI))
                    .scale(random.nextDouble(1.0, radius)));
            if (CollisionDetector.canMoveTo(point.getX(), point.getY(), getRadius(), manager.getMap())) {
                return point;
            }
        }
        return null;
    }

    /**
     * Moves toward the next waypoint. A fully blocked move discards the path.
     *
     * @param dt      elapsed time since the previous frame, in seconds
     * @param manager manager providing the map
     */
    private void followPath(double dt, EntityManager manager) {
        Vector2D waypoint = path.peek();
        if (waypoint == null) {
            return;
        }
        face(waypoint);
        Vector2D move = waypoint.subtract(positionOf(this));
        double step = getMoveSpeed() * dt;
        if (move.length() <= step) {
            path.poll();
        } else {
            move = move.normalize().scale(step);
        }
        double oldX = getX();
        double oldY = getY();
        moveWithCollision(move.getX(), move.getY(), manager.getMap());
        if (move.lengthSquared() > 0 && getX() == oldX && getY() == oldY) {
            path.clear();
        }
    }

    /**
     * Turns toward a position; unchanged if the slime is already on it.
     *
     * @param target position to face
     */
    private void face(Vector2D target) {
        Vector2D direction = target.subtract(positionOf(this)).normalizeOrZero();
        if (direction != Vector2D.ZERO) {
            facing = direction;
        }
    }

    /**
     * Returns an entity's position as a vector.
     *
     * @param entity entity to read
     * @return position of the entity
     */
    private static Vector2D positionOf(Entity entity) {
        return new Vector2D(entity.getX(), entity.getY());
    }
}