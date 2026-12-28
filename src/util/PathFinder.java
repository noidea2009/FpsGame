package util;

import map.WorldMap;

import java.util.Comparator;
import java.util.Deque;
import java.util.PriorityQueue;

/**
 * Budgeted path planner shared by all enemies. A clear straight line is used
 * directly; otherwise weighted A* runs over the tile grid with 8-way movement
 * and no corner cutting. Search buffers are reused between requests.
 */
public class PathFinder {

    /** Maximum path requests served in one frame. */
    private static final int REQUESTS_PER_FRAME = 2;

    /** Heuristic multiplier; values above 1 trade path quality for speed. */
    private static final double HEURISTIC_WEIGHT = 1.5;

    private static final double DIAGONAL_COST = Math.sqrt(2.0);

    private final WorldMap map;
    private final PriorityQueue<Node> open =
            new PriorityQueue<>(Comparator.comparingDouble(Node::priority));

    private double[] cost = new double[0];
    private int[] parent = new int[0];
    /** Search id that last reached each cell; avoids clearing the arrays. */
    private int[] reachedBy = new int[0];
    /** Search id that last expanded each cell. */
    private int[] closedBy = new int[0];
    private int searchId;
    private int requestsLeft = REQUESTS_PER_FRAME;

    /** Open set entry: a cell index and its estimated total cost. */
    private record Node(int cell, double priority) {
    }

    /**
     * Constructs a planner.
     *
     * @param map world map to plan on
     */
    public PathFinder(WorldMap map) {
        this.map = map;
    }

    /**
     * Restores the request budget. Call once per frame.
     */
    public void beginFrame() {
        requestsLeft = REQUESTS_PER_FRAME;
    }

    /**
     * Plans a path if the frame budget allows.
     *
     * @param start  current position of the body
     * @param goal   destination
     * @param radius collision radius, in tiles; must be below 0.5
     * @param path   receives the waypoints; left empty if the goal is unreachable
     * @return false if the budget is spent and the path was not touched, true otherwise
     */
    public boolean requestPath(Vector2D start, Vector2D goal, double radius, Deque<Vector2D> path) {
        if (requestsLeft <= 0) {
            return false;
        }
        requestsLeft--;
        path.clear();
        if (isClear(start, goal, radius)) {
            path.add(goal);
        } else if (!map.isWall(goal.getX(), goal.getY())) {
            search(start, goal, radius, path);
        }
        return true;
    }

    /**
     * Checks whether a body can walk straight between two points by casting a
     * ray from each corner of its collision square.
     *
     * @param from   start position
     * @param to     end position
     * @param radius collision radius, in tiles
     * @return true if no ray meets a wall before covering the full distance
     */
    private boolean isClear(Vector2D from, Vector2D to, double radius) {
        Vector2D offset = to.subtract(from);
        double length = offset.length();
        if (length == 0) {
            return true;
        }
        Vector2D direction = offset.scale(1.0 / length);
        for (int corner = 0; corner < 4; corner++) {
            double x = from.getX() + ((corner & 1) == 0 ? -radius : radius);
            double y = from.getY() + ((corner & 2) == 0 ? -radius : radius);
            if (GridRaycaster.cast(map, x, y, direction.getX(), direction.getY()).getDistance() <= length) {
                return false;
            }
        }
        return true;
    }

    /**
     * Runs weighted A* and writes the waypoints on success.
     *I wrote a A* search implementation of a color stack toy before so I can do this
     * @param start  current position of the body
     * @param goal   destination in an open tile
     * @param radius collision radius, in tiles
     * @param path   empty deque receiving the waypoints
     */
    private void search(Vector2D start, Vector2D goal, double radius, Deque<Vector2D> path) {
        int width = map.getWidth();
        int cells = width * map.getHeight();
        if (cost.length != cells) {
            cost = new double[cells];
            parent = new int[cells];
            reachedBy = new int[cells];
            closedBy = new int[cells];
        }
        int startCell = cellOf(start);
        int goalCell = cellOf(goal);

        searchId++;
        open.clear();
        cost[startCell] = 0.0;
        reachedBy[startCell] = searchId;
        open.add(new Node(startCell, 0.0));

        while (!open.isEmpty()) {
            int cell = open.poll().cell();
            if (cell == goalCell) {
                buildPath(start, goal, radius, startCell, goalCell, path);
                return;
            }
            if (closedBy[cell] == searchId) {
                continue;
            }
            closedBy[cell] = searchId;
            expand(cell, goalCell);
        }
    }

    /**
     * Adds or improves the neighbors of a cell in the open set.
     *
     * @param cell     cell being expanded
     * @param goalCell destination cell
     */
    private void expand(int cell, int goalCell) {
        int width = map.getWidth();
        int x = cell % width;
        int y = cell / width;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                boolean diagonal = dx != 0 && dy != 0;
                if ((dx == 0 && dy == 0) || map.isWallAtGrid(x + dx, y + dy)
                        || (diagonal && (map.isWallAtGrid(x + dx, y) || map.isWallAtGrid(x, y + dy)))) {
                    continue;
                }
                int next = cell + dy * width + dx;
                double nextCost = cost[cell] + (diagonal ? DIAGONAL_COST : 1.0);
                if (closedBy[next] == searchId || (reachedBy[next] == searchId && nextCost >= cost[next])) {
                    continue;
                }
                cost[next] = nextCost;
                parent[next] = cell;
                reachedBy[next] = searchId;
                open.add(new Node(next, nextCost + HEURISTIC_WEIGHT * octile(next, goalCell)));
            }
        }
    }

    /**
     * Walks the parent links back from the goal. The start tile center is
     * included only when the next waypoint cannot be reached directly.
     *
     * @param start     current position of the body
     * @param goal      destination
     * @param radius    collision radius, in tiles
     * @param startCell cell containing the start
     * @param goalCell  cell containing the goal
     * @param path      empty deque receiving the waypoints
     */
    private void buildPath(Vector2D start, Vector2D goal, double radius,
                           int startCell, int goalCell, Deque<Vector2D> path) {
        path.addFirst(goal);
        for (int cell = goalCell; cell != startCell; cell = parent[cell]) {
            path.addFirst(centerOf(cell));
        }
        if (!isClear(start, path.peekFirst(), radius)) {
            path.addFirst(centerOf(startCell));
        }
    }

    /**
     * Converts a position to a cell index.
     *
     * @param position in-bounds world position
     * @return row-major cell index
     */
    private int cellOf(Vector2D position) {
        return (int) position.getY() * map.getWidth() + (int) position.getX();
    }

    /**
     * Returns the center of a cell.
     *
     * @param cell row-major cell index
     * @return world position of the center
     */
    private Vector2D centerOf(int cell) {
        return new Vector2D(cell % map.getWidth() + 0.5, cell / map.getWidth() + 0.5);
    }

    /**
     * Computes the 8-way grid distance between two cells.
     *
     * @param a first cell index
     * @param b second cell index
     * @return distance, in tiles
     */
    private double octile(int a, int b) {
        int dx = Math.abs(a % map.getWidth() - b % map.getWidth());
        int dy = Math.abs(a / map.getWidth() - b / map.getWidth());
        return Math.max(dx, dy) + (DIAGONAL_COST - 1.0) * Math.min(dx, dy);
    }
}