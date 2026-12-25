package com.jvn.core.vn;

import java.util.HashMap;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/**
 * Where a character was when it started to slide to another position, and what timelines had done to it there.
 * The start is kept as positions instead of pixels, because only the renderer knows the size of the screen.
 * There can be several of them, when a slide starts before the previous one has ended.
 */
final class VnCharacterSlide {
  /** What timelines had done to the character. The pivot is a fraction of the character's size. */
  record Pose(double x, double y, double scaleX, double scaleY, double rotationDeg, double pivotX, double pivotY) {
    static final Pose NONE = new Pose(0.0, 0.0, 1.0, 1.0, 0.0, 0.5, 1.0);

    /** The part of this pose that is left, from 1 for all of it to 0 for nothing. */
    Pose remaining(double part) {
      return new Pose(x * part, y * part, 1.0 + (scaleX - 1.0) * part, 1.0 + (scaleY - 1.0) * part,
          rotationDeg * part, pivotX, pivotY);
    }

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

  private VnCharacterSlide(Map<CharacterPosition, Double> origins, Pose pose) {
    this.origins = origins;
    this.pose = pose;
  }

  static VnCharacterSlide from(CharacterPosition origin, Pose pose) {
    return new VnCharacterSlide(Map.of(origin.getBasePosition(), 1.0), pose);
  }

  /** The start of a new slide that begins at {@code origin} while part of this one is still left. */
  VnCharacterSlide interruptedAt(CharacterPosition origin, double part, Pose newPose) {
    Map<CharacterPosition, Double> mixed = new HashMap<>();
    origins.forEach((position, weight) -> mixed.put(position, weight * part));
    mixed.merge(origin.getBasePosition(), 1.0 - part, Double::sum);
    return new VnCharacterSlide(mixed, newPose.plus(pose.remaining(part)));
  }

  /** How far the start is from {@code target}, measured by {@code coordinate}. */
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
