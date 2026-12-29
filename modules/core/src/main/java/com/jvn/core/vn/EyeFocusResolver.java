package com.jvn.core.vn;

import com.jvn.core.math.Scalars;

/**
 * Finds the eye picture for a direction of gaze. A character can have up to nine pictures of its eyes, numbered
 * like the keys of a keypad:
 * <pre>
 * 7 8 9
 * 4 5 6
 * 1 2 3
 * </pre>
 *
 * <p>5 looks straight ahead, 8 up and 2 down. As on the screen, vertical values grow downwards. In addition to
 * the picture, the result says how far to move the eyes, so that characters with few or no eye pictures can
 * still look at something.
 *
 * <p>The game and Puppeteer both use this class, so that they show the same gaze. {@link VnEyeFocusProfile}
 * tells which layer belongs to which number.
 */
public final class EyeFocusResolver {
  /** Length of a component of the direction, from 0 to 1, from which the gaze counts as going to that side. */
  private static final double AXIS_THRESHOLD = 0.35;

  private EyeFocusResolver() {}

  /**
   * The pose to show.
   *
   * @param keypadIndex pose from 1 through 9, as on a keypad
   * @param normalizedX horizontal part of the direction from -1 (left) through 1 (right). Together with the
   *     vertical part it has length 1, or both are 0 when the eyes look straight ahead.
   * @param normalizedY vertical part of the direction from -1 (up) through 1 (down)
   * @param nudgeX distance in pixels to move the eyes horizontally
   * @param nudgeY distance in pixels to move the eyes vertically
   */
  public record Result(
      int keypadIndex,
      double normalizedX,
      double normalizedY,
      double nudgeX,
      double nudgeY
  ) {
    /** Returns whether the eyes look straight ahead. */
    public boolean neutral() {
      return keypadIndex == 5;
    }
  }

  /**
   * Finds the pose for eyes at one point that look at another.
   *
   * <p>All coordinates must use the same units, and the dead zone is a distance in these units. Pass fractions
   * of the character's size, such as {@code dx / spriteWidth}, to make the dead zone mean the same for
   * characters of every size.
   *
   * <p>Coordinates that aren't finite count as no distance on that axis. For the other numbers, defaults are
   * used.
   *
   * @param sourceX horizontal position of the eyes
   * @param sourceY vertical position of the eyes
   * @param targetX horizontal position of what they look at
   * @param targetY vertical position of what they look at
   * @param deadZone distance up to which the eyes look straight ahead, limited to 0 through 1; 0.12 if not
   *     finite
   * @param maxNudgePx distance in pixels to move the eyes at strength 1; negative means 0, and 3 is used if not
   *     finite
   * @param strength factor for that distance, limited to 0 through 2; 1 if not finite
   * @return the pose, never {@code null}. The movement always has the full distance; it doesn't grow with the
   *     distance of the target.
   */
  public static Result resolve(
      double sourceX,
      double sourceY,
      double targetX,
      double targetY,
      double deadZone,
      double maxNudgePx,
      double strength
  ) {
    double dx = finite(targetX - sourceX, 0.0);
    double dy = finite(targetY - sourceY, 0.0);
    double distance = Math.hypot(dx, dy);
    double safeDeadZone = Scalars.clamp(finite(deadZone, 0.12), 0.0, 1.0);
    if (distance <= safeDeadZone || distance <= 1e-9) {
      return new Result(5, 0.0, 0.0, 0.0, 0.0);
    }

    double nx = dx / distance;
    double ny = dy / distance;
    int col = axis(nx);
    int row = axis(ny);
    int index = switch (row) {
      case -1 -> switch (col) {
        case -1 -> 7;
        case 1 -> 9;
        default -> 8;
      };
      case 1 -> switch (col) {
        case -1 -> 1;
        case 1 -> 3;
        default -> 2;
      };
      default -> switch (col) {
        case -1 -> 4;
        case 1 -> 6;
        default -> 5;
      };
    };

    double nudgeScale = Math.max(0.0, finite(maxNudgePx, 3.0))
        * Scalars.clamp(finite(strength, 1.0), 0.0, 2.0);
    return new Result(index, nx, ny, nx * nudgeScale, ny * nudgeScale);
  }

  /** Returns to which side a component of the direction points: -1, 0 or 1. */
  private static int axis(double value) {
    if (value <= -AXIS_THRESHOLD) return -1;
    if (value >= AXIS_THRESHOLD) return 1;
    return 0;
  }

  /** Returns the value, or the fallback if it is NaN or infinite. */
  private static double finite(double value, double fallback) {
    return Double.isFinite(value) ? value : fallback;
  }
}
