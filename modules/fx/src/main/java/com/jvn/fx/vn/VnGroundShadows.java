package com.jvn.fx.vn;

import com.jvn.core.vn.stage.VnStagePreset;
import com.jvn.core.vn.stage.VnStagePreset.Light;
import com.jvn.core.vn.stage.VnStagePreset.Occluder;
import com.jvn.core.vn.stage.VnStagePreset.Point;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;

/**
 * Perspective projection of painted silhouettes from a point light onto the floor.
 *
 * <p>A background is a flat picture, so the depth of its floor has to be derived. The author sets the height of
 * the horizon and the point on the floor below the light. A point on the floor that is closer to the horizon is
 * then further away. With this, the outline of an object can be raised from the floor, and lines from the light
 * through its corners show where the shadow falls.
 *
 * <p>Points are fractions of the stage size, unless a method says otherwise. The methods only calculate and
 * don't need JavaFX, so they can run on any thread.
 */
public final class VnGroundShadows {
  private VnGroundShadows() {}

  /**
   * Projects a silhouette onto the floor, including the author's manual adjustment of the shadow.
   *
   * @param light light with a {@linkplain VnStagePreset.Light#groundProjection() floor}
   * @param sprite object that casts the shadow
   * @return the outline of the shadow as fractions of the stage size; empty if there is none, for example
   *     because the object touches the floor above the horizon
   */
  public static List<Point> project(Light light, Occluder sprite) { return project(light, sprite, 0); }

  /**
   * Projects a silhouette that stands a little in front of or behind its place, and applies the manual
   * adjustment around the center of the shadow.
   *
   * @param depthOffset distance to move the feet down on the stage; negative for up
   */
  private static List<Point> project(Light light, Occluder sprite, double depthOffset) {
    List<Point> points = projectRaw(light, sprite, depthOffset);
    var framing = sprite.shadowFraming();
    if (framing == null || points.isEmpty()) return points;
    double centerX = (points.stream().mapToDouble(Point::x).min().orElse(0)
        + points.stream().mapToDouble(Point::x).max().orElse(0)) / 2;
    double centerY = (points.stream().mapToDouble(Point::y).min().orElse(0)
        + points.stream().mapToDouble(Point::y).max().orElse(0)) / 2;
    double aspect = 16.0 / 9.0;
    double sin = Math.sin(Math.toRadians(framing.angle()));
    double cos = Math.cos(Math.toRadians(framing.angle()));
    return points.stream().map(point -> {
      double x = (point.x() - centerX) * aspect * framing.scaleX();
      double y = (point.y() - centerY) * framing.scaleY();
      return new Point(centerX + framing.offsetX() + (x * cos - y * sin) / aspect,
          centerY + framing.offsetY() + x * sin + y * cos);
    }).toList();
  }

  /**
   * Projects a silhouette without the manual adjustment. The height of a point is limited to just below the
   * light, because a higher one would have an endless shadow.
   */
  private static List<Point> projectRaw(Light light, Occluder sprite, double depthOffset) {
    var plane = light.groundProjection();
    if (plane == null || sprite.polygon().size() < 3 || sprite.heightScale() <= 0) return List.of();
    double contact = sprite.contactY() >= 0 ? sprite.contactY()
        : sprite.polygon().stream().mapToDouble(Point::y).max().orElse(plane.horizon());
    if (contact <= plane.horizon() + 0.001) return List.of();
    if (sprite.roundFootprint()) return projectRound(light, sprite, contact);
    double lightDepth = 1 / (plane.groundY() - plane.horizon());
    double lightX = (plane.groundX() - 0.5) * lightDepth;
    double lightHeight = Math.max(0.02, 1 - (light.sourceY() - plane.horizon()) * lightDepth);
    List<Point> result = new ArrayList<>(sprite.polygon().size());
    for (int i = 0; i < sprite.polygon().size(); i++) {
      Point vertex = sprite.polygon().get(i);
      double feet = sprite.floorContacts().isEmpty() ? contact : sprite.floorContacts().get(i);
      double spriteDepth = 1 / Math.max(0.01, feet + depthOffset - plane.horizon());
      double worldX = (vertex.x() - 0.5) * spriteDepth;
      double worldHeight = Math.clamp((feet - vertex.y()) * spriteDepth * sprite.heightScale(), 0, lightHeight * 0.92);
      double factor = lightHeight / (lightHeight - worldHeight);
      double x = lightX + (worldX - lightX) * factor;
      double depth = Math.max(0.10, lightDepth + (spriteDepth - lightDepth) * factor);
      result.add(new Point(0.5 + x / depth, plane.horizon() + 1 / depth));
    }
    return sprite.floorContacts().isEmpty() ? result : convexHull(result);
  }

  /**
   * Returns the smallest convex outline around points. Objects with several contacts to the floor get such a
   * shadow, because their projected corners can be in any order.
   */
  private static List<Point> convexHull(List<Point> points) {
    List<Point> ordered = points.stream().sorted(java.util.Comparator.comparingDouble(Point::x).thenComparingDouble(Point::y)).toList();
    if (ordered.size() < 3) return ordered;
    List<Point> lower = halfHull(ordered);
    List<Point> upper = halfHull(ordered.reversed());
    lower.removeLast();
    upper.removeLast();
    lower.addAll(upper);
    return lower;
  }

  /**
   * Returns one half of a convex outline.
   *
   * @param order points sorted along the horizontal axis, in either direction
   */
  private static List<Point> halfHull(List<Point> order) {
    List<Point> result = new ArrayList<>();
    for (Point point : order) {
      while (result.size() >= 2) {
        Point a = result.get(result.size() - 2);
        Point b = result.getLast();
        double cross = (b.x() - a.x()) * (point.y() - a.y()) - (b.y() - a.y()) * (point.x() - a.x());
        if (cross > 0) break;
        result.removeLast();
      }
      result.add(point);
    }
    return result;
  }

  /**
   * Projects an object with a round base as if it were a sphere, because its outline would otherwise be treated
   * like a flat board.
   *
   * @param contact height at which it touches the floor
   * @return the shadow as an outline with 40 corners; empty if the light isn't above the object
   */
  private static List<Point> projectRound(Light light, Occluder caster, double contact) {
    var plane = light.groundProjection();
    double aspect = 16.0 / 9.0;
    double minX = 1, minY = 1, maxX = 0, maxY = 0;
    for (Point point : caster.polygon()) {
      minX = Math.min(minX, point.x());
      minY = Math.min(minY, point.y());
      maxX = Math.max(maxX, point.x());
      maxY = Math.max(maxY, point.y());
    }
    double depth = 1 / (contact - plane.horizon());
    double radius = Math.min((maxX - minX) * aspect, maxY - minY) * 0.5 * depth * caster.heightScale();
    if (radius <= 0) return List.of();
    Vec lightWorld = new Vec((plane.groundX() - 0.5) * aspect / (plane.groundY() - plane.horizon()),
        1 - (light.sourceY() - plane.horizon()) / (plane.groundY() - plane.horizon()),
        1 / (plane.groundY() - plane.horizon()));
    Vec center = new Vec(((minX + maxX) * 0.5 - 0.5) * aspect * depth,
        Math.max(radius, (contact - (minY + maxY) * 0.5) * depth * caster.heightScale()), depth);
    Vec delta = center.subtract(lightWorld);
    double distance = delta.length();
    if (distance <= radius || lightWorld.y <= center.y + radius) return List.of();
    Vec axis = delta.scale(1 / distance);
    Vec u = axis.cross(Math.abs(axis.y) < 0.99 ? new Vec(0, 1, 0) : new Vec(1, 0, 0));
    u = u.scale(1 / u.length());
    Vec v = axis.cross(u);
    Vec tangentCenter = center.subtract(axis.scale(radius * radius / distance));
    double tangentRadius = radius * Math.sqrt(1 - radius * radius / (distance * distance));
    List<Point> projection = new ArrayList<>(40);
    for (int i = 0; i < 40; i++) {
      double t = i * Math.PI * 2 / 40;
      Vec tangent = tangentCenter.add(u.scale(Math.cos(t) * tangentRadius)).add(v.scale(Math.sin(t) * tangentRadius));
      double factor = lightWorld.y / (lightWorld.y - tangent.y);
      Vec floor = lightWorld.add(tangent.subtract(lightWorld).scale(factor));
      double visibleDepth = Math.max(0.1, floor.z);
      projection.add(new Point(0.5 + floor.x / (visibleDepth * aspect), plane.horizon() + 1 / visibleDepth));
    }
    return projection;
  }

  /** A point or direction in the space of the stage: to the right, up from the floor and away from the viewer. */
  private record Vec(double x, double y, double z) {
    Vec add(Vec other) { return new Vec(x + other.x, y + other.y, z + other.z); }
    Vec subtract(Vec other) { return new Vec(x - other.x, y - other.y, z - other.z); }
    Vec scale(double factor) { return new Vec(x * factor, y * factor, z * factor); }
    double length() { return Math.sqrt(x * x + y * y + z * z); }
    Vec cross(Vec other) { return new Vec(y * other.z - z * other.y, z * other.x - x * other.z, x * other.y - y * other.x); }
  }

  /**
   * Returns how dark the floor shadows of all lights are at each pixel. Overlapping shadows don't add up; the
   * darkest counts. The objects themselves are left out, because they stand in front of their shadows.
   *
   * @param preset stage with lights and objects
   * @param width width of the result in pixels
   * @param height height of the result in pixels
   * @return a darkness from 0 to 255 (as unsigned byte) for each pixel, in rows from the top. {@code null} if
   *     there are no such shadows or the thread was interrupted.
   */
  public static byte[] mask(VnStagePreset preset, int width, int height) {
    return mask(preset, width, height, null);
  }

  /**
   * Returns the darkness of the floor shadows, like {@link #mask(VnStagePreset, int, int)}, for one light or
   * all.
   *
   * @param selected light to use, or {@code null} for all active ones
   */
  static byte[] mask(VnStagePreset stage, int width, int height, Light selected) {
    List<Light> lights = stage.getLights().stream().filter(light -> (selected == null || light == selected) && stage.isActive(light)
        && light.castsShadows() && light.groundProjection() != null).toList();
    if (lights.isEmpty() || stage.getOccluders().isEmpty()) return null;
    byte[] coverage = new byte[width * height];
    byte[] layer = null;
    for (Light light : lights) {
      for (Occluder caster : stage.getOccluders()) {
        if (Thread.currentThread().isInterrupted()) return null;
        if (!caster.enabled() || caster.opacity() <= 0) continue;
        List<Point> projection = project(light, caster);
        if (projection.size() < 3) continue;
        int opacity = (int) Math.round(caster.opacity() * light.groundProjection().strength() * 255);
        if (opacity <= 0) continue;
        int blur = Math.min(12, (int) Math.round(caster.softness() * Math.min(width, height) * 0.018));
        boolean soften = light.shadowQuality().samples() > 1 && blur > 0;
        byte[] destination = coverage;
        ShadowBounds bounds = null;
        if (soften || caster.shadowFade() > 0) {
          if (layer == null) layer = new byte[coverage.length];
          destination = layer;
          bounds = new ShadowBounds(width, height);
        }
        Span paint = shadowPainter(destination, width, opacity, bounds);
        spans(projection, width, height, paint);
        if (caster.footprintDepth() > 0 && !caster.roundFootprint() && caster.floorContacts().isEmpty()) {
          double depth = caster.footprintDepth() * 0.5;
          List<Point> near = project(light, caster, depth);
          List<Point> far = project(light, caster, -depth);
          spans(near, width, height, paint);
          spans(far, width, height, paint);
          for (int i = 0, j = near.size() - 1; i < near.size(); j = i++) {
            spans(List.of(near.get(j), near.get(i), far.get(i), far.get(j)), width, height, paint);
          }
        }
        if (bounds != null && bounds.left < bounds.right) {
          double anchorX = caster.polygon().stream().mapToDouble(Point::x).average().orElse(0.5) * width;
          double anchorY = (caster.contactY() >= 0 ? caster.contactY()
              : caster.polygon().stream().mapToDouble(Point::y).max().orElse(1)) * height;
          double reach = projection.stream().mapToDouble(point -> Math.hypot(point.x() * width - anchorX,
              point.y() * height - anchorY)).max().orElse(1);
          blendSoft(coverage, destination, width, height, bounds, soften ? blur : 0,
              anchorX, anchorY, reach, caster.shadowFade());
          for (int y = bounds.top; y < bounds.bottom; y++) {
            Arrays.fill(destination, y * width + bounds.left, y * width + bounds.right, (byte) 0);
          }
        }
      }
    }
    Span erase = (offset, left, right) -> Arrays.fill(coverage, offset + left, offset + right, (byte) 0);
    for (Occluder caster : stage.getOccluders()) spans(caster.polygon(), width, height, erase);
    return coverage;
  }

  /**
   * Finds out which object is visible at each pixel, so that it can have its own brightness and isn't lit like
   * the floor.
   *
   * @param includeUngraded whether to include objects without a brightness change of their own
   * @return for each pixel, the position of the object in the stage's list plus 1, or 0 for none. {@code null}
   *     if there is no object to include.
   */
  static int[] materialMap(VnStagePreset stage, int width, int height, boolean includeUngraded) {
    if (stage.getOccluders().isEmpty()) return null;
    if (!includeUngraded && stage.getOccluders().stream().noneMatch(caster -> caster.surfaceTone() != null)) return null;
    int[] map = new int[width * height];
    for (int i = 0; i < stage.getOccluders().size(); i++) {
      Occluder caster = stage.getOccluders().get(i);
      if (!includeUngraded && caster.surfaceTone() == null) continue;
      int index = i + 1;
      spans(caster.polygon(), width, height, (offset, left, right) -> Arrays.fill(map, offset + left, offset + right, index));
    }
    return map;
  }

  /**
   * The light that a lamp throws on the floor.
   *
   * @param x horizontal position of the lamp on the floor
   * @param depth distance of the lamp from the viewer
   * @param height height of the lamp above the floor
   * @param horizon height of the horizon as a fraction of the stage height
   * @param amount strength directly below the lamp
   * @param exposure brightness factor for the whole floor
   */
  record FloorLight(double x, double depth, double height, double horizon, double amount, double exposure) {
    /**
     * Converts a light with a floor projection to positions on the floor.
     *
     * @param aspect width of the stage divided by its height
     */
    static FloorLight from(Light light, double aspect) {
      var plane = light.groundProjection();
      double depth = 1 / (plane.groundY() - plane.horizon());
      double height = Math.max(0.02, 1 - (light.sourceY() - plane.horizon()) * depth);
      return new FloorLight((plane.groundX() - 0.5) * depth * aspect, depth, height,
          plane.horizon(), plane.floorLight(), Math.pow(2, plane.floorExposure()));
    }

    /**
     * Returns how strongly the lamp lights a point on the floor. The light gets weaker with distance and with a
     * flatter angle, as in reality.
     *
     * @param u horizontal position on the stage as a fraction of its width
     * @param depth distance of the point from the viewer
     * @param aspect width of the stage divided by its height
     */
    double illumination(double u, double depth, double aspect) {
      double dx = (u - 0.5) * depth * aspect - x;
      double dz = depth - this.depth;
      double relative = (dx * dx + dz * dz) / (height * height) + 1;
      return amount / (relative * Math.sqrt(relative));
    }
  }

  /**
   * Bounds of the spans actually written, with exclusive right and bottom edges. They keep softening a shadow
   * from having to go through the whole picture.
   */
  private static final class ShadowBounds {
    int left, right, top, bottom;

    /** Creates empty bounds. */
    ShadowBounds(int width, int height) {
      left = width;
      top = height;
    }
  }

  /**
   * Returns what fills a shadow with one opacity.
   *
   * @param opacity darkness from 1 through 255
   * @param bounds receives the area that was filled. If it is {@code null}, darker pixels in the image are
   *     kept.
   */
  private static Span shadowPainter(byte[] image, int width, int opacity, ShadowBounds bounds) {
    if (bounds != null) {
      return (offset, left, right) -> {
        int y = offset / width;
        bounds.left = Math.min(bounds.left, left);
        bounds.right = Math.max(bounds.right, right);
        bounds.top = Math.min(bounds.top, y);
        bounds.bottom = Math.max(bounds.bottom, y + 1);
        Arrays.fill(image, offset + left, offset + right, (byte) opacity);
      };
    }
    return (offset, left, right) -> {
      for (int x = left; x < right; x++) {
        int index = offset + x;
        if ((image[index] & 255) < opacity) image[index] = (byte) opacity;
      }
    };
  }

  /**
   * Receives one horizontal run of pixels. {@code offset} is the index of the row's first pixel, and
   * {@code right} isn't included.
   */
  @FunctionalInterface
  private interface Span { void fill(int offset, int left, int right); }

  /** Finds the pixels inside an outline, row by row. A pixel counts if its center is inside. */
  private static void spans(List<Point> polygon, int width, int height, Span span) {
    if (polygon.size() < 3) return;
    double minY = 1;
    double maxY = 0;
    for (Point p : polygon) { minY = Math.min(minY, p.y()); maxY = Math.max(maxY, p.y()); }
    int start = Math.max(0, (int) Math.floor(minY * height));
    int end = Math.min(height, (int) Math.ceil(maxY * height));
    double[] intersections = new double[polygon.size()];
    for (int y = start; y < end; y++) {
      double py = (y + 0.5) / height;
      int n = 0;
      for (int i = 0, j = polygon.size() - 1; i < polygon.size(); j = i++) {
        Point a = polygon.get(j);
        Point b = polygon.get(i);
        if ((a.y() > py) != (b.y() > py)) {
          intersections[n++] = a.x() + (b.x() - a.x()) * (py - a.y()) / (b.y() - a.y());
        }
      }
      Arrays.sort(intersections, 0, n);
      for (int i = 0; i + 1 < n; i += 2) {
        int left = Math.max(0, (int) Math.ceil(intersections[i] * width - 0.5));
        int right = Math.min(width, (int) Math.ceil(intersections[i + 1] * width - 0.5));
        if (left < right) span.fill(y * width, left, right);
      }
    }
  }

  /**
   * Softens a shadow, lets it fade with distance and adds it to the result, where the darkest value counts.
   *
   * @param output receives the result
   * @param layer the shadow with hard edges
   * @param bounds area of the shadow
   * @param radius width of the soft edge in pixels, or 0 for none
   * @param anchorX horizontal position of the object in pixels, from which the distance counts
   * @param anchorY vertical position of the object in pixels
   * @param reach greatest distance of the shadow in pixels
   * @param fade how much the shadow has faded at that distance, 0 through 1
   */
  private static void blendSoft(byte[] output, byte[] layer, int width, int height, ShadowBounds bounds, int radius,
      double anchorX, double anchorY, double reach, double fade) {
    int left = Math.max(0, bounds.left - radius);
    int right = Math.min(width, bounds.right + radius);
    int top = Math.max(0, bounds.top - radius);
    int bottom = Math.min(height, bounds.bottom + radius);
    int[] vertical = new int[right - left];
    int window = radius * 2 + 1;
    for (int y = top; y <= top + radius && y < bottom; y++) {
      for (int x = left; x < right; x++) vertical[x - left] += layer[y * width + x] & 255;
    }
    for (int y = top; y < bottom; y++) {
      int sum = 0;
      for (int x = left; x <= left + radius && x < right; x++) sum += vertical[x - left];
      for (int x = left; x < right; x++) {
        int index = y * width + x;
        int value = sum / (window * window);
        if (fade > 0 && value > 0) {
          double progress = Math.clamp((Math.hypot(x - anchorX, y - anchorY) / Math.max(1, reach) - 0.37) / 0.63, 0, 1);
          value = (int) Math.round(value * (1 - fade * progress * progress * (3 - 2 * progress)));
        }
        if ((output[index] & 255) < value) output[index] = (byte) value;
        if (x - radius >= left) sum -= vertical[x - radius - left];
        if (x + radius + 1 < right) sum += vertical[x + radius + 1 - left];
      }
      int drop = y - radius;
      int add = y + radius + 1;
      if (drop >= top) for (int x = left; x < right; x++) vertical[x - left] -= layer[drop * width + x] & 255;
      if (add < bottom) for (int x = left; x < right; x++) vertical[x - left] += layer[add * width + x] & 255;
    }
  }
}
