package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.List;

/** Smooth curves through the positions of an entity, used to draw its motion path in the preview. */
public class SplinePath {

    /** A position in scene units. */
    public static class Point {
        public final double x, y;
        /** Creates a point. */
        public Point(double x, double y) { this.x = x; this.y = y; }
    }

    /**
     * Returns points along a Catmull-Rom curve that passes through every control point. The first and last
     * point are used twice, because the curve needs a neighbor on both sides. With fewer than two control
     * points, the result is a copy of them, and it is empty for {@code null}.
     *
     * @param segmentsPerSpan number of curve pieces between two control points; with 0 or less, the result is
     *     only the last point
     */
    public static List<Point> catmullRom(List<Point> controlPoints, int segmentsPerSpan) {
        if (controlPoints == null || controlPoints.size() < 2) {
            return controlPoints != null ? new ArrayList<>(controlPoints) : new ArrayList<>();
        }

        List<Point> result = new ArrayList<>();
        int n = controlPoints.size();

        for (int i = 0; i < n - 1; i++) {
            Point p0 = controlPoints.get(Math.max(0, i - 1));
            Point p1 = controlPoints.get(i);
            Point p2 = controlPoints.get(Math.min(n - 1, i + 1));
            Point p3 = controlPoints.get(Math.min(n - 1, i + 2));

            for (int s = 0; s < segmentsPerSpan; s++) {
                double t = (double) s / segmentsPerSpan;
                double t2 = t * t;
                double t3 = t2 * t;

                double x = 0.5 * ((2 * p1.x)
                    + (-p0.x + p2.x) * t
                    + (2 * p0.x - 5 * p1.x + 4 * p2.x - p3.x) * t2
                    + (-p0.x + 3 * p1.x - 3 * p2.x + p3.x) * t3);

                double y = 0.5 * ((2 * p1.y)
                    + (-p0.y + p2.y) * t
                    + (2 * p0.y - 5 * p1.y + 4 * p2.y - p3.y) * t2
                    + (-p0.y + 3 * p1.y - 3 * p2.y + p3.y) * t3);

                result.add(new Point(x, y));
            }
        }

        result.add(controlPoints.get(n - 1));
        return result;
    }

    /**
     * Returns the point of the curve at a position from 0 (start) to 1 (end). Each span between control points
     * takes an equal part of that range, whatever its length.
     */
    public static Point interpolate(List<Point> controlPoints, double t) {
        if (controlPoints == null || controlPoints.isEmpty()) return new Point(0, 0);
        if (controlPoints.size() == 1) return controlPoints.get(0);
        if (t <= 0) return controlPoints.get(0);
        if (t >= 1) return controlPoints.get(controlPoints.size() - 1);

        int n = controlPoints.size() - 1;
        double scaled = t * n;
        int i = Math.min((int) scaled, n - 1);
        double local = scaled - i;

        Point p0 = controlPoints.get(Math.max(0, i - 1));
        Point p1 = controlPoints.get(i);
        Point p2 = controlPoints.get(Math.min(n, i + 1));
        Point p3 = controlPoints.get(Math.min(n, i + 2));

        double local2 = local * local;
        double local3 = local2 * local;

        double x = 0.5 * ((2 * p1.x)
            + (-p0.x + p2.x) * local
            + (2 * p0.x - 5 * p1.x + 4 * p2.x - p3.x) * local2
            + (-p0.x + 3 * p1.x - 3 * p2.x + p3.x) * local3);

        double y = 0.5 * ((2 * p1.y)
            + (-p0.y + p2.y) * local
            + (2 * p0.y - 5 * p1.y + 4 * p2.y - p3.y) * local2
            + (-p0.y + 3 * p1.y - 3 * p2.y + p3.y) * local3);

        return new Point(x, y);
    }

    /**
     * Returns the entity's position at each time that has an X or Y keyframe.
     *
     * @param totalDurationMs currently unused
     */
    public static List<Point> buildControlPoints(EntityTrack track, double totalDurationMs) {
        return sampleMotion(track, 0.0, 0.0, 1).keys();
    }

    record Motion(List<Point> keys, List<Point> samples) {}

    /** Sample the same two easing functions as playback, without rounding off corners. */
    static Motion sampleMotion(EntityTrack track, double baseX, double baseY, int segments) {
        var times = new java.util.TreeSet<Double>();
        for (Keyframe key : track.getKeyframes(PropertyType.X)) times.add(key.getTimeMs());
        for (Keyframe key : track.getKeyframes(PropertyType.Y)) times.add(key.getTimeMs());
        var keys = new ArrayList<Point>();
        var samples = new ArrayList<Point>();
        double previous = 0;
        for (double time : times) {
            if (!keys.isEmpty()) {
                for (int i = 1; i < segments; i++) {
                    double t = previous + (time - previous) * i / segments;
                    samples.add(positionAt(track, t, baseX, baseY));
                }
            }
            Point point = positionAt(track, time, baseX, baseY);
            keys.add(point);
            samples.add(point);
            previous = time;
        }
        return new Motion(keys, samples);
    }

    private static Point positionAt(EntityTrack track, double time, double baseX, double baseY) {
        return new Point(
            track.hasKeyframes(PropertyType.X) ? track.getValueAt(PropertyType.X, time) : baseX,
            track.hasKeyframes(PropertyType.Y) ? track.getValueAt(PropertyType.Y, time) : baseY);
    }
}
