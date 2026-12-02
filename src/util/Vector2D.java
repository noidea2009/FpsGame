package util;

/**
 * Immutable 2D vector used for gameplay math (movement, AI steering, ray
 * directions). Every operation returns a new vector, so it is intended for
 * per-entity or per-frame calculations rather than per-pixel rendering loops.
 *
 * Operations: length, lengthSquared, distance, distanceSquared, normalize,
 * normalizeOrZero, rotate, dot, scale, add, subtract, fromAngle.
 */
public class Vector2D {

    /** Shared zero vector. */
    public static final Vector2D ZERO = new Vector2D(0.0, 0.0);

    private final double x, y;

    /**
     * Constructs a vector from its components.
     *
     * @param x x component
     * @param y y component
     */
    public Vector2D(double x, double y) {
        this.x = x;
        this.y = y;
    }

    /**
     * Returns the x component of the vector.
     *
     * @return x component
     */
    public double getX() {
        return x;
    }

    /**
     * Returns the y component of the vector.
     *
     * @return y component
     */
    public double getY() {
        return y;
    }

    /**
     * Calculates the Euclidean length (magnitude) of the vector.
     * Formula: sqrt(x^2 + y^2)
     *
     * @return the magnitude of the vector
     */
    public double length() {
        return Math.sqrt(x * x + y * y);
    }

    /**
     * Calculates the squared length of the vector. Avoids the square root, so it
     * suits range comparisons such as "closer than 1 tile" (compare against the
     * squared threshold).
     * Formula: x^2 + y^2
     *
     * @return the squared magnitude of the vector
     */
    public double lengthSquared() {
        return x * x + y * y;
    }

    /**
     * Calculates the Euclidean distance from this vector to another.
     * Formula: sqrt((dx)^2 + (dy)^2)
     *
     * @param other the other point to measure to
     * @return the distance between the two points
     */
    public double distance(Vector2D other) {
        return Math.sqrt(distanceSquared(other));
    }

    /**
     * Calculates the squared distance from this vector to another, without a square root.
     * Formula: (dx)^2 + (dy)^2
     *
     * @param other the other point to measure to
     * @return the squared distance between the two points
     */
    public double distanceSquared(Vector2D other) {
        double dx = this.x - other.x;
        double dy = this.y - other.y;
        return dx * dx + dy * dy;
    }

    /**
     * Returns a new vector in the same direction with magnitude 1.
     *
     * @return a new normalized vector
     * @throws ArithmeticException if vector is zero-length
     */
    public Vector2D normalize() {
        double len = length();
        if (len == 0) throw new ArithmeticException("Cannot normalize zero vectors");
        return new Vector2D(x / len, y / len);
    }

    /**
     * Returns a new vector in the same direction with magnitude 1, or the zero
     * vector when this vector has zero length. Suited to steering code where a
     * zero-length direction (for example, an enemy standing exactly on its
     * target) is a normal case rather than an error.
     *
     * @return a normalized vector, or {@link #ZERO} if this vector is zero-length
     */
    public Vector2D normalizeOrZero() {
        double len = length();
        if (len == 0) return ZERO;
        return new Vector2D(x / len, y / len);
    }

    /**
     * Returns a new vector rotated by the given angle (in radians).
     *
     * Uses rotation matrix:
     * x' = x*cos(θ) - y*sin(θ)
     * y' = x*sin(θ) + y*cos(θ)
     *
     * Useful for rotating player direction or calculating rays within field of view.
     *
     * @param angleRadians the rotation angle in radians (positive = counter-clockwise)
     * @return a new rotated vector
     */
    public Vector2D rotate(double angleRadians) {
        double cos = Math.cos(angleRadians);
        double sin = Math.sin(angleRadians);
        //let α = original angle and θ = angleRadians
        //x' = r*cos(α)*cos(θ) - r*sin(α)*sin(θ)
        //   = (r*cos(α))*cos(θ) - (r*sin(α))*sin(θ)
        //   = x*cos(θ) - y*sin(θ)  ← double newX = this.x * cos - this.y * sin;
        //
        //y' = r*sin(α)*cos(θ) + r*cos(α)*sin(θ)
        //   = (r*sin(α))*cos(θ) + (r*cos(α))*sin(θ)
        //   = y*cos(θ) + x*sin(θ)
        //   = x*sin(θ) + y*cos(θ)  ← double newY = this.x * sin + this.y * cos;
        double newX = this.x * cos - this.y * sin;
        double newY = this.x * sin + this.y * cos;

        // returns the rotated Vector
        return new Vector2D(newX, newY);
    }

    /**
     * Builds a unit vector pointing in the direction of the given angle.
     * Formula: (cos(angleRadians), sin(angleRadians))
     *
     * Intended for converting a facing angle into a direction vector.
     *
     * @param angleRadians direction angle, in radians
     * @return a new unit vector pointing along the given angle
     */
    public static Vector2D fromAngle(double angleRadians) {
        return new Vector2D(Math.cos(angleRadians), Math.sin(angleRadians));
    }

    /**
     * Calculates the dot product between this vector and another.
     * Formula: x1*x2 + y1*y2
     *
     * Used for projecting one vector onto another, such as an enemy's offset
     * onto the player's facing direction for field-of-view tests.
     *
     * @param other the vector to compute the dot product with
     * @return the scalar dot product of the two vectors
     */
    public double dot(Vector2D other) {
        return this.x * other.x + this.y * other.y;
    }

    /**
     * Returns a new vector scaled by the given factor.
     * Formula: (x*factor, y*factor)
     *
     * Useful for extending a unit direction vector by a distance or speed.
     *
     * @param factor the scalar multiplier
     * @return a new scaled vector
     */
    public Vector2D scale(double factor) {
        return new Vector2D(x * factor, y * factor);
    }

    /**
     * Returns a new vector representing the sum of this vector and another.
     * Formula: (x1+x2, y1+y2)
     *
     * @param other the vector to add
     * @return a new vector representing the component-wise sum
     */
    public Vector2D add(Vector2D other) {
        return new Vector2D(x + other.x, y + other.y);
    }

    /**
     * Returns a new vector representing this vector minus another, which is the
     * offset that points from {@code other} to this vector.
     * Formula: (x1-x2, y1-y2)
     *
     * @param other the vector to subtract
     * @return a new vector representing the component-wise difference
     */
    public Vector2D subtract(Vector2D other) {
        return new Vector2D(x - other.x, y - other.y);
    }
}