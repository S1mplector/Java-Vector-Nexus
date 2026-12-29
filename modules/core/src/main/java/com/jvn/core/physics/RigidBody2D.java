package com.jvn.core.physics;

import com.jvn.core.math.Circle;
import com.jvn.core.math.Rect;

/**
 * A body in a {@link PhysicsWorld2D}, with the shape of an upright rectangle or a circle. It doesn't rotate.
 * <pre>{@code
 * RigidBody2D player = RigidBody2D.box(100, 200, 32, 48);
 * RigidBody2D ball   = RigidBody2D.circle(400, 300, 16);
 * }</pre>
 *
 * <p>A <b>static</b> body doesn't move. A <b>sensor</b> reports overlaps, but nothing bounces off it.
 *
 * <p>The setters replace infinite and undefined numbers. The shape objects from {@link #getAabb()} and
 * {@link #getCircle()} can be changed directly; bad values there are repaired before the next step of the
 * simulation.
 *
 * @see PhysicsWorld2D
 * @see Collision2D
 */
public class RigidBody2D {

  /** Collision shape type. */
  public enum ShapeType { CIRCLE, AABB }

  // ──────────────────────────────────────────────────────────────────────────
  //  Shape data
  // ──────────────────────────────────────────────────────────────────────────

  /** The active collision shape type. */
  private ShapeType shapeType = ShapeType.AABB;

  /** AABB shape data (used when {@code shapeType == AABB}). */
  private final Rect aabb = new Rect();

  /** Circle shape data (used when {@code shapeType == CIRCLE}). */
  private final Circle circle = new Circle();

  // ──────────────────────────────────────────────────────────────────────────
  //  Physical properties
  // ──────────────────────────────────────────────────────────────────────────

  /** Horizontal velocity (pixels / second). */
  private double vx;

  /** Vertical velocity (pixels / second). */
  private double vy;

  /** Mass of the body (kg). Must be &gt; 0. */
  private double mass = 1.0;

  /** If {@code true}, the body is immovable and unaffected by forces. */
  private boolean isStatic = false;

  /** Coefficient of restitution (bounciness) [0, 1]. */
  private double restitution = 0.2;

  /** If {@code true}, overlaps are detected but no collision response is applied. */
  private boolean sensor = false;

  /** Per-second linear damping factor (velocity decay). 0 = no damping. */
  private double linearDamping = 0.0;

  /** Simple kinetic friction coefficient [0, 1]. */
  private double friction = 0.2;

  // ──────────────────────────────────────────────────────────────────────────
  //  Factory methods
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Creates a body with the shape of a rectangle.
   *
   * @param x left edge
   * @param y top edge
   * @param w width; a negative one counts as positive
   * @param h height; a negative one counts as positive
   * @return a new body that isn't static and stands still
   */
  public static RigidBody2D box(double x, double y, double w, double h) {
    RigidBody2D b = new RigidBody2D();
    b.shapeType = ShapeType.AABB;
    b.aabb.x = finiteOrZero(x);
    b.aabb.y = finiteOrZero(y);
    b.aabb.w = finiteMagnitude(w);
    b.aabb.h = finiteMagnitude(h);
    return b;
  }

  /**
   * Creates a body with the shape of a circle.
   *
   * @param x horizontal center
   * @param y vertical center
   * @param r radius; a negative one counts as positive
   * @return a new body that isn't static and stands still
   */
  public static RigidBody2D circle(double x, double y, double r) {
    RigidBody2D b = new RigidBody2D();
    b.shapeType = ShapeType.CIRCLE;
    b.circle.x = finiteOrZero(x);
    b.circle.y = finiteOrZero(y);
    b.circle.r = finiteMagnitude(r);
    return b;
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  Shape accessors
  // ──────────────────────────────────────────────────────────────────────────

  /** @return the collision shape type */
  public ShapeType getShapeType() { return shapeType; }

  /** Returns the live rectangle. It is used only if the body is a rectangle. */
  public Rect getAabb() { return aabb; }

  /** Returns the live circle. It is used only if the body is a circle. */
  public Circle getCircle() { return circle; }

  // ──────────────────────────────────────────────────────────────────────────
  //  Position / velocity
  // ──────────────────────────────────────────────────────────────────────────

  /** @return the X position (left edge for AABB, centre for circle) */
  public double getX() { return shapeType == ShapeType.AABB ? aabb.x : circle.x; }

  /** @return the Y position (top edge for AABB, centre for circle) */
  public double getY() { return shapeType == ShapeType.AABB ? aabb.y : circle.y; }

  /**
   * Moves the body: the top left corner of a rectangle, or the center of a circle. Does nothing if either value
   * isn't finite.
   */
  public void setPosition(double x, double y) {
    if (!Double.isFinite(x) || !Double.isFinite(y)) return;
    if (shapeType == ShapeType.AABB) {
      aabb.x = x;
      aabb.y = y;
    } else {
      circle.x = x;
      circle.y = y;
    }
  }

  /** @return the horizontal velocity */
  public double getVx() { return vx; }

  /** @return the vertical velocity */
  public double getVy() { return vy; }

  /** Sets the velocity in pixels per second. A value that isn't finite counts as 0. */
  public void setVelocity(double vx, double vy) {
    this.vx = finiteOrZero(vx);
    this.vy = finiteOrZero(vy);
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  Physical property accessors
  // ──────────────────────────────────────────────────────────────────────────

  /** @return the body mass */
  public double getMass() { return mass; }

  /** Sets the mass. Values that aren't finite and above 0 give 1. */
  public void setMass(double mass) {
    this.mass = Double.isFinite(mass) && mass > 0 ? mass : 1.0;
  }

  /** @return {@code true} if the body is immovable */
  public boolean isStatic() { return isStatic; }

  /** Mark the body as static (immovable) or dynamic. */
  public void setStatic(boolean aStatic) { isStatic = aStatic; }

  /** @return the restitution (bounciness) coefficient [0, 1] */
  public double getRestitution() { return restitution; }

  /** Sets how much speed is kept in a collision, limited to 0 through 1. A value that isn't finite gives 0. */
  public void setRestitution(double restitution) {
    this.restitution = Double.isFinite(restitution)
        ? Math.max(0, Math.min(1, restitution))
        : 0.0;
  }

  /** @return {@code true} if this body is a sensor (overlap-only) */
  public boolean isSensor() { return sensor; }

  /** Set sensor mode. */
  public void setSensor(boolean sensor) { this.sensor = sensor; }

  /** @return the linear damping factor */
  public double getLinearDamping() { return linearDamping; }

  /** Set the linear damping. Negative / NaN / infinite values reset to 0. */
  public void setLinearDamping(double damping) {
    if (Double.isNaN(damping) || Double.isInfinite(damping) || damping < 0) damping = 0;
    this.linearDamping = damping;
  }

  /** @return the friction coefficient [0, 1] */
  public double getFriction() { return friction; }

  /** Set the friction, clamped to [0, 1]. NaN / infinite values reset to 0. */
  public void setFriction(double friction) {
    if (Double.isNaN(friction) || Double.isInfinite(friction)) friction = 0;
    if (friction < 0) friction = 0;
    if (friction > 1) friction = 1;
    this.friction = friction;
  }

  /**
   * Repair mutable shape fields before simulation. Shape objects are exposed
   * for compatibility, so callers can otherwise inject NaN or negative extents
   * without going through the guarded setters.
   */
  void sanitizeState() {
    vx = finiteOrZero(vx);
    vy = finiteOrZero(vy);
    mass = Double.isFinite(mass) && mass > 0 ? mass : 1.0;
    if (shapeType == ShapeType.CIRCLE) {
      circle.x = finiteOrZero(circle.x);
      circle.y = finiteOrZero(circle.y);
      circle.r = finiteMagnitude(circle.r);
    } else {
      aabb.x = finiteOrZero(aabb.x);
      aabb.y = finiteOrZero(aabb.y);
      aabb.w = finiteMagnitude(aabb.w);
      aabb.h = finiteMagnitude(aabb.h);
    }
  }

  /** Returns the value, or 0 if it is infinite or not a number. */
  private static double finiteOrZero(double value) {
    return Double.isFinite(value) ? value : 0.0;
  }

  /** Returns the value without its sign, or 0 if it is infinite or not a number. Used for sizes. */
  private static double finiteMagnitude(double value) {
    return Double.isFinite(value) ? Math.abs(value) : 0.0;
  }
}
