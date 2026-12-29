package com.jvn.editor.ui;

import java.util.ArrayList;
import java.util.List;

import com.jvn.core.math.Scalars;
import com.jvn.core.vn.stage.VnStagePreset;

/**
 * Geometry of outlines drawn in the Scene Lighting Studio: smoothing freehand strokes, checking outlines, areas
 * and centers.
 *
 * <p>An outline is a list of points, each an array with x and y. Except for {@link #presetPoints} and the
 * checks, the methods work in any unit; the studio smooths strokes in pixels, because distances then mean the
 * same in both directions, and converts them to fractions of the scene afterwards. The points passed in are
 * never changed. A few methods return the list they were given if there is nothing to do.
 *
 * <p>A closed outline may be given with or without its first point repeated at the end; methods whose result is
 * an outline leave the repeated point out, except {@link #toClosedRing}.
 */
final class ScenePolygons {
  private ScenePolygons() {}

  /**
   * Returns whether an outline, in fractions of the scene, is large enough to be meant and not an accidental
   * click: at least 0.01 wide and high, with an area of at least 0.0002.
   */
  static boolean isValidScenePolygon(List<double[]> polygon) {
    if (polygon == null || polygon.size() < 3) return false;
    double minX = Double.MAX_VALUE;
    double minY = Double.MAX_VALUE;
    double maxX = -Double.MAX_VALUE;
    double maxY = -Double.MAX_VALUE;
    for (double[] pt : polygon) {
      minX = Math.min(minX, pt[0]);
      minY = Math.min(minY, pt[1]);
      maxX = Math.max(maxX, pt[0]);
      maxY = Math.max(maxY, pt[1]);
    }
    double area = polygonAreaAbs(polygon);
    return (maxX - minX) >= 0.01 && (maxY - minY) >= 0.01 && area >= 0.0002;
  }

  /**
   * Turns a freehand stroke into a smooth outline with few points.
   *
   * <p>The stroke is closed, its points are spread evenly, the corners are rounded with a curve, and then the
   * points that hardly matter are left out. If too many remain, more and more detail is given up, and as a last
   * resort evenly chosen points are kept.
   *
   * @param rawStroke points in the order in which they were drawn
   * @param closeDistancePx if the end is this close to the start, it is moved there. Otherwise a straight line
   *     closes the outline.
   * @param resampleStepPx distance of the points before the corners are rounded, at least 0.75. A larger value
   *     removes more of the hand's shaking.
   * @param splineStepPx distance of the points on the rounded curve, at least 0.6
   * @param simplifyEpsilonPx how far the result may differ from the curve, at least 0.2
   * @param maxVertices largest number of points; less than 3 counts as 3
   * @return the outline, or an empty list if the stroke is too short
   */
  static List<double[]> smoothFreehandStroke(List<double[]> rawStroke,
                                             double closeDistancePx,
                                             double resampleStepPx,
                                             double splineStepPx,
                                             double simplifyEpsilonPx,
                                             int maxVertices) {
    if (rawStroke == null || rawStroke.size() < 3) return List.of();
    List<double[]> deduped = dedupeSequentialPoints(rawStroke, 0.75);
    if (deduped.size() < 3) return List.of();

    List<double[]> ring = toClosedRing(deduped, closeDistancePx);
    if (ring.size() < 3) return List.of();

    List<double[]> resampled = resampleClosedRing(ring, Math.max(0.75, resampleStepPx));
    if (resampled.size() < 3) return List.of();

    List<double[]> spline = catmullRomClosed(resampled, Math.max(0.6, splineStepPx));
    if (spline.size() < 3) return List.of();

    double epsilon = Math.max(0.2, simplifyEpsilonPx);
    List<double[]> simplified = simplifyClosedRingRdp(spline, epsilon);
    while (simplified.size() > Math.max(3, maxVertices) && epsilon < 20.0) {
      epsilon *= 1.25;
      simplified = simplifyClosedRingRdp(spline, epsilon);
    }
    if (simplified.size() > Math.max(3, maxVertices)) {
      simplified = downsampleRing(simplified, Math.max(3, maxVertices));
    }
    return simplified;
  }

  /**
   * Copies the points, leaving out those closer than {@code minDistance} to the one kept before. {@code null}
   * points are left out too.
   */
  static List<double[]> dedupeSequentialPoints(List<double[]> points, double minDistance) {
    if (points == null || points.isEmpty()) return List.of();
    double minDistSq = minDistance * minDistance;
    List<double[]> out = new ArrayList<>();
    for (double[] src : points) {
      if (src == null || src.length < 2) continue;
      double[] p = new double[]{src[0], src[1]};
      if (out.isEmpty()) {
        out.add(p);
        continue;
      }
      double[] last = out.get(out.size() - 1);
      double dx = p[0] - last[0];
      double dy = p[1] - last[1];
      if ((dx * dx + dy * dy) >= minDistSq) {
        out.add(p);
      }
    }
    return out;
  }

  /**
   * Copies the points and repeats the first one at the end.
   *
   * @param closeDistance if the last point is this close to the first one, it is replaced instead of adding
   *     another
   * @return the closed outline, or an empty list for fewer than three different points
   */
  static List<double[]> toClosedRing(List<double[]> points, double closeDistance) {
    List<double[]> ring = dedupeSequentialPoints(points, 0.0001);
    if (ring.size() < 3) return List.of();
    double[] first = ring.get(0);
    double[] last = ring.get(ring.size() - 1);
    double dx = first[0] - last[0];
    double dy = first[1] - last[1];
    double closeDistSq = closeDistance * closeDistance;
    if ((dx * dx + dy * dy) <= closeDistSq) {
      ring.set(ring.size() - 1, new double[]{first[0], first[1]});
    } else {
      ring.add(new double[]{first[0], first[1]});
    }
    return ring;
  }

  /** Copies the points without a repeated last one. Returns an empty list if fewer than three are left. */
  static List<double[]> normalizeRing(List<double[]> closedPoints) {
    if (closedPoints == null || closedPoints.isEmpty()) return List.of();
    List<double[]> out = new ArrayList<>();
    for (double[] p : closedPoints) {
      if (p == null || p.length < 2) continue;
      out.add(new double[]{p[0], p[1]});
    }
    if (out.size() < 3) return List.of();
    if (out.size() > 1) {
      double[] first = out.get(0);
      double[] last = out.get(out.size() - 1);
      if (distanceSq(first, last) < 1e-6) out.remove(out.size() - 1);
    }
    if (out.size() < 3) return List.of();
    return out;
  }

  /**
   * Places points at equal distances along the outline, starting at its first point. The corners themselves are
   * usually not among them.
   *
   * @param step wanted distance, which is adjusted so that a whole number of steps fits. With 0 or less, the
   *     points stay where they are.
   * @return at least three points, or an empty list if there is no usable outline
   */
  static List<double[]> resampleClosedRing(List<double[]> closedPoints, double step) {
    List<double[]> ring = normalizeRing(closedPoints);
    int n = ring.size();
    if (n < 3) return List.of();
    if (step <= 0.0) return ring;

    double[] cumulative = new double[n + 1];
    cumulative[0] = 0.0;
    for (int i = 0; i < n; i++) {
      double[] a = ring.get(i);
      double[] b = ring.get((i + 1) % n);
      cumulative[i + 1] = cumulative[i] + Math.sqrt(distanceSq(a, b));
    }
    double totalLength = cumulative[n];
    if (totalLength <= 1e-6) return ring;

    int samples = Math.max(3, (int) Math.round(totalLength / step));
    List<double[]> out = new ArrayList<>(samples);
    int seg = 0;
    for (int i = 0; i < samples; i++) {
      double target = (i * totalLength) / samples;
      while (seg < n - 1 && target > cumulative[seg + 1]) seg++;
      double segStart = cumulative[seg];
      double segEnd = cumulative[seg + 1];
      double segLen = Math.max(segEnd - segStart, 1e-6);
      double t = Scalars.clampPreferMin((target - segStart) / segLen, 0.0, 1.0);
      double[] a = ring.get(seg);
      double[] b = ring.get((seg + 1) % n);
      out.add(new double[]{
          a[0] + (b[0] - a[0]) * t,
          a[1] + (b[1] - a[1]) * t
      });
    }
    return out;
  }

  /**
   * Rounds the corners with a curve that passes through all points.
   *
   * @param targetStep wanted distance of the points on the curve. There are at most 16 for each side of the
   *     outline, so long sides get wider steps.
   * @return the curve, or an empty list if there is no usable outline
   */
  static List<double[]> catmullRomClosed(List<double[]> closedPoints, double targetStep) {
    List<double[]> ring = normalizeRing(closedPoints);
    int n = ring.size();
    if (n < 3) return List.of();

    List<double[]> out = new ArrayList<>();
    for (int i = 0; i < n; i++) {
      double[] p0 = ring.get((i - 1 + n) % n);
      double[] p1 = ring.get(i);
      double[] p2 = ring.get((i + 1) % n);
      double[] p3 = ring.get((i + 2) % n);
      double segmentLength = Math.sqrt(distanceSq(p1, p2));
      int subdivisions = Math.max(1, Math.min(16, (int) Math.ceil(segmentLength / Math.max(0.4, targetStep))));
      for (int s = 0; s < subdivisions; s++) {
        double t = s / (double) subdivisions;
        out.add(catmullRomPoint(p0, p1, p2, p3, t));
      }
    }
    return dedupeSequentialPoints(out, 0.35);
  }

  /**
   * Returns a point on a centripetal Catmull-Rom curve. This variant doesn't form loops where points are close
   * together.
   *
   * @param p0 point before the section, which only affects its direction
   * @param p1 start of the section
   * @param p2 end of the section
   * @param p3 point after the section, which only affects its direction
   * @param t position between {@code p1} and {@code p2}, 0 through 1
   */
  static double[] catmullRomPoint(double[] p0, double[] p1, double[] p2, double[] p3, double t) {
    final double alpha = 0.5;
    double t0 = 0.0;
    double t1 = t0 + Math.pow(Math.sqrt(distanceSq(p0, p1)), alpha);
    double t2 = t1 + Math.pow(Math.sqrt(distanceSq(p1, p2)), alpha);
    double t3 = t2 + Math.pow(Math.sqrt(distanceSq(p2, p3)), alpha);
    if (Math.abs(t1 - t0) < 1e-6) t1 = t0 + 1e-6;
    if (Math.abs(t2 - t1) < 1e-6) t2 = t1 + 1e-6;
    if (Math.abs(t3 - t2) < 1e-6) t3 = t2 + 1e-6;

    double tt = t1 + (t2 - t1) * Scalars.clampPreferMin(t, 0.0, 1.0);
    double[] a1 = lerp(p0, p1, (tt - t0) / (t1 - t0));
    double[] a2 = lerp(p1, p2, (tt - t1) / (t2 - t1));
    double[] a3 = lerp(p2, p3, (tt - t2) / (t3 - t2));
    double[] b1 = lerp(a1, a2, (tt - t0) / (t2 - t0));
    double[] b2 = lerp(a2, a3, (tt - t1) / (t3 - t1));
    return lerp(b1, b2, (tt - t1) / (t2 - t1));
  }

  /** Returns the point between a and b. {@code t} is limited to 0 to 1. */
  static double[] lerp(double[] a, double[] b, double t) {
    double clamped = Scalars.clampPreferMin(t, 0.0, 1.0);
    return new double[]{
        a[0] + (b[0] - a[0]) * clamped,
        a[1] + (b[1] - a[1]) * clamped
    };
  }

  /**
   * Leaves out points that change a closed outline by less than {@code epsilon}. The result starts at the point
   * farthest from the center, so the order of the points is kept but not where they begin.
   *
   * @return the simplified outline, or all points if fewer than three would be left or {@code epsilon} isn't
   *     positive
   */
  static List<double[]> simplifyClosedRingRdp(List<double[]> closedPoints, double epsilon) {
    List<double[]> ring = normalizeRing(closedPoints);
    if (ring.size() < 4 || epsilon <= 0.0) return ring;

    int start = farthestFromCentroidIndex(ring);
    List<double[]> rotated = rotateRing(ring, start);
    List<double[]> open = new ArrayList<>(rotated);
    open.add(new double[]{rotated.get(0)[0], rotated.get(0)[1]});

    List<double[]> simplifiedOpen = simplifyPolylineRdp(open, epsilon);
    if (!simplifiedOpen.isEmpty()) simplifiedOpen.remove(simplifiedOpen.size() - 1);
    if (simplifiedOpen.size() < 3) return ring;
    return simplifiedOpen;
  }

  /** Returns the index of the point farthest from the center, which simplifying must keep. */
  static int farthestFromCentroidIndex(List<double[]> points) {
    double cx = 0.0;
    double cy = 0.0;
    for (double[] p : points) {
      cx += p[0];
      cy += p[1];
    }
    cx /= points.size();
    cy /= points.size();
    int bestIndex = 0;
    double bestDistSq = -1.0;
    for (int i = 0; i < points.size(); i++) {
      double[] p = points.get(i);
      double dx = p[0] - cx;
      double dy = p[1] - cy;
      double d = dx * dx + dy * dy;
      if (d > bestDistSq) {
        bestDistSq = d;
        bestIndex = i;
      }
    }
    return bestIndex;
  }

  /** Copies the outline so that it starts at another point. */
  static List<double[]> rotateRing(List<double[]> points, int startIndex) {
    int n = points.size();
    List<double[]> out = new ArrayList<>(n);
    for (int i = 0; i < n; i++) {
      double[] p = points.get((startIndex + i) % n);
      out.add(new double[]{p[0], p[1]});
    }
    return out;
  }

  /**
   * Simplifies an open line with the Ramer-Douglas-Peucker method: only points farther than {@code epsilon}
   * from the simplified line are kept. Both ends are always kept.
   */
  static List<double[]> simplifyPolylineRdp(List<double[]> points, double epsilon) {
    int n = points.size();
    if (n <= 2) return points;
    boolean[] keep = new boolean[n];
    keep[0] = true;
    keep[n - 1] = true;
    rdpMark(points, 0, n - 1, epsilon * epsilon, keep);
    List<double[]> out = new ArrayList<>();
    for (int i = 0; i < n; i++) {
      if (keep[i]) {
        double[] p = points.get(i);
        out.add(new double[]{p[0], p[1]});
      }
    }
    return out;
  }

  /**
   * Marks the points strictly between two kept ones that must be kept as well. The point farthest from the
   * straight line is kept if it is too far away, and both halves are then checked in the same way.
   *
   * @param points the whole line
   * @param start index of the first kept point
   * @param end index of the second kept point
   * @param epsilonSq square of the allowed distance
   * @param keep receives {@code true} for each point to keep
   */
  static void rdpMark(List<double[]> points, int start, int end, double epsilonSq, boolean[] keep) {
    if (end <= start + 1) return;
    double[] a = points.get(start);
    double[] b = points.get(end);
    int farthest = -1;
    double maxDistSq = -1.0;
    for (int i = start + 1; i < end; i++) {
      double d = pointToSegmentDistSq(points.get(i), a, b);
      if (d > maxDistSq) {
        maxDistSq = d;
        farthest = i;
      }
    }
    if (farthest >= 0 && maxDistSq > epsilonSq) {
      keep[farthest] = true;
      rdpMark(points, start, farthest, epsilonSq, keep);
      rdpMark(points, farthest, end, epsilonSq, keep);
    }
  }

  /** Returns the squared distance from a point to the segment between a and b. */
  static double pointToSegmentDistSq(double[] p, double[] a, double[] b) {
    double dx = b[0] - a[0];
    double dy = b[1] - a[1];
    double lenSq = dx * dx + dy * dy;
    if (lenSq < 1e-12) {
      double px = p[0] - a[0];
      double py = p[1] - a[1];
      return px * px + py * py;
    }
    double t = Scalars.clampPreferMin(((p[0] - a[0]) * dx + (p[1] - a[1]) * dy) / lenSq, 0.0, 1.0);
    double cx = a[0] + t * dx;
    double cy = a[1] + t * dy;
    double px = p[0] - cx;
    double py = p[1] - cy;
    return px * px + py * py;
  }

  /**
   * Returns {@code maxVertices} evenly chosen points, or the same list if it isn't longer than that. Details
   * between the chosen points are lost.
   */
  static List<double[]> downsampleRing(List<double[]> points, int maxVertices) {
    if (points.size() <= maxVertices) return points;
    List<double[]> out = new ArrayList<>(maxVertices);
    double step = points.size() / (double) maxVertices;
    for (int i = 0; i < maxVertices; i++) {
      int idx = Math.min(points.size() - 1, (int) Math.floor(i * step));
      double[] p = points.get(idx);
      out.add(new double[]{p[0], p[1]});
    }
    return out;
  }

  /** Returns the enclosed area, or 0 for fewer than three points. */
  static double polygonAreaAbs(List<double[]> polygon) {
    if (polygon == null || polygon.size() < 3) return 0.0;
    double area = 0.0;
    int n = polygon.size();
    for (int i = 0; i < n; i++) {
      double[] a = polygon.get(i);
      double[] b = polygon.get((i + 1) % n);
      area += a[0] * b[1] - b[0] * a[1];
    }
    return Math.abs(area) * 0.5;
  }

  /** Returns the squared distance between two points. */
  static double distanceSq(double[] a, double[] b) {
    double dx = a[0] - b[0];
    double dy = a[1] - b[1];
    return dx * dx + dy * dy;
  }

  /**
   * Returns the average of the corners, converted from fractions to canvas pixels. This isn't the center of the
   * area if corners are close together on one side. Without corners, the result is the upper left corner.
   */
  static double[] polygonCentroid(List<double[]> polygon, double canvasWidth, double canvasHeight) {
    if (polygon == null || polygon.isEmpty()) return new double[]{0.0, 0.0};
    double cx = 0.0;
    double cy = 0.0;
    for (double[] point : polygon) {
      cx += point[0] * canvasWidth;
      cy += point[1] * canvasHeight;
    }
    return new double[]{cx / polygon.size(), cy / polygon.size()};
  }

  /** Converts points to the game's type. Null gives an empty list. */
  static List<VnStagePreset.Point> presetPoints(List<double[]> points) {
    return points == null ? List.of() : points.stream().map(point -> new VnStagePreset.Point(point[0], point[1])).toList();
  }
}
