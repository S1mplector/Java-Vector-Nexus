package com.jvn.core.vn;

import java.util.HashMap;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/**
 * Where a character was when it started to slide to another position, and what timelines had done to it there.
 * {@link VnState} keeps one for each character that is sliding and lets its effect fade while the slide goes
 * on.
 *
 * <p>The start is kept as positions instead of pixels, because only the renderer knows the size of the screen.
 * If a new slide begins before the previous one has ended, the character starts from somewhere between two
 * positions. The start is then a mixture of several positions with weights, so the character doesn't jump.
 *
 * <p>Instances don't change.
 */
final class VnCharacterSlide {
  /**
   * What timelines had done to the character.
   *
   * @param x horizontal movement from the character's position
   * @param y vertical movement from the character's position
   * @param scaleX horizontal scale; 1 is the usual size
   * @param scaleY vertical scale; 1 is the usual size
   * @param rotationDeg rotation in degrees
   * @param pivotX horizontal center of rotation as a fraction of the character's width
   * @param pivotY vertical center of rotation as a fraction of the character's height
   */
  record Pose(double x, double y, double scaleX, double scaleY, double rotationDeg, double pivotX, double pivotY) {
    /** A character that no timeline has changed, with the center of rotation at its feet. */
    static final Pose NONE = new Pose(0.0, 0.0, 1.0, 1.0, 0.0, 0.5, 1.0);

    /**
     * Returns the part of this pose that is left. Movement and rotation shrink to 0 and scales go to 1, while
     * the center of rotation stays.
     *
     * @param part 1 for all of it through 0 for nothing
     */
    Pose remaining(double part) {
      return new Pose(x * part, y * part, 1.0 + (scaleX - 1.0) * part, 1.0 + (scaleY - 1.0) * part,
          rotationDeg * part, pivotX, pivotY);
    }

    /**
     * Combines this pose with another one. Movements and rotations are added and scales are multiplied. The
     * center of rotation can't be combined, so this pose's is used if it turns or scales the character, and the
     * other one's if not.
     */
    Pose plus(Pose other) {
      boolean turnsOrScales = scaleX != 1.0 || scaleY != 1.0 || rotationDeg != 0.0;
      return new Pose(x + other.x, y + other.y, scaleX * other.scaleX, scaleY * other.scaleY,
          rotationDeg + other.rotationDeg,
          turnsOrScales ? pivotX : other.pivotX, turnsOrScales ? pivotY : other.pivotY);
    }
  }

  /** How much each position counts. Together they are 1. */
  private final Map<CharacterPosition, Double> origins;
  private final Pose pose;

  /**
   * Creates the start of a slide.
   *
   * @param origins weight of each position; together they are 1
   * @param pose what timelines had done to the character
   */
  private VnCharacterSlide(Map<CharacterPosition, Double> origins, Pose pose) {
    this.origins = origins;
    this.pose = pose;
  }

  /**
   * Returns the start of a slide from a single position.
   *
   * @param origin position where the character stood
   * @param pose what timelines had done to it there
   */
  static VnCharacterSlide from(CharacterPosition origin, Pose pose) {
    return new VnCharacterSlide(Map.of(origin.getBasePosition(), 1.0), pose);
  }

  /**
   * Returns the start of a new slide that begins while part of this one is still left.
   *
   * @param origin position that this slide was going to
   * @param part how much of this slide is left, from 1 at its beginning to 0 at its end
   * @param newPose what timelines have done to the character now
   * @return the new start, in which this slide's origins count as much as is left of it
   */
  VnCharacterSlide interruptedAt(CharacterPosition origin, double part, Pose newPose) {
    Map<CharacterPosition, Double> mixed = new HashMap<>();
    origins.forEach((position, weight) -> mixed.put(position, weight * part));
    mixed.merge(origin.getBasePosition(), 1.0 - part, Double::sum);
    return new VnCharacterSlide(mixed, newPose.plus(pose.remaining(part)));
  }

  /**
   * Returns how far the start is from a position.
   *
   * @param target position that the slide goes to
   * @param coordinate measures the horizontal or vertical place of a position, usually in pixels
   * @return the distance in the units of {@code coordinate}; positive if the start has the greater value
   */
  double distanceFrom(CharacterPosition target, ToDoubleFunction<CharacterPosition> coordinate) {
    double end = coordinate.applyAsDouble(target);
    double distance = 0.0;
    for (Map.Entry<CharacterPosition, Double> origin : origins.entrySet()) {
      distance += origin.getValue() * (coordinate.applyAsDouble(origin.getKey()) - end);
    }
    return distance;
  }

  Pose pose() {
    return pose;
  }
}
