package com.jvn.performance;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.util.ArrayDeque;
import java.util.Locale;

/** UI-thread history and common artwork for the Swing Hub and JavaFX monitors. */
public final class PerformanceChart {
  /** What a line of the chart shows. {@code TASK} takes the place of {@code FPS} in the Hub. */
  public enum Metric {
    CPU("CPU", 0xffbd74), HEAP("Heap", 0x6bcdf6), FPS("FPS", 0x8ce381), TASK("Task", 0x8ce381);
    public final String label;
    public final Color color;
    Metric(String label, int rgb) {
      this.label = label;
      color = new Color(rgb);
    }
  }

  /** How much time the chart shows. */
  public enum Range {
    SHORT(30, "30 s"), MINUTE(60, "1 min"), LONG(300, "5 min");
    final long millis;
    private final String label;
    Range(int seconds, String label) {
      millis = seconds * 1000L;
      this.label = label;
    }
    @Override public String toString() { return label; }
  }

  /** Negative inputs mean unavailable, never a measured zero. */
  public record Sample(long time, double cpu, double heapMiB, double maxMiB, double fps, double target, long gc) {
    public Sample {
      if (!Double.isFinite(cpu)) cpu = -1;
      if (!Double.isFinite(heapMiB)) heapMiB = -1;
      if (!Double.isFinite(fps)) fps = -1;
      if (!(target > 0)) target = 60;
    }

    double value(Metric metric) {
      return switch (metric) {
        case CPU -> cpu;
        case HEAP -> heapMiB;
        case FPS, TASK -> fps;
      };
    }

    String describe(Metric metric) {
      double value = value(metric);
      if (!(value >= 0)) return "—";
      return switch (metric) {
        case CPU -> cpu > 0 && cpu < .01 ? String.format(Locale.ROOT, "%.2f%%", cpu * 100)
            : Math.round(cpu * 100) + "%";
        case HEAP -> Math.round(heapMiB) + " MiB";
        case FPS -> String.format(Locale.ROOT, "%.1f", fps);
        case TASK -> fps > 0 ? "Active" : "Idle";
      };
    }
  }

  private static final Color GC = new Color(0xe4a1ff);
  private static final Color TEXT = new Color(0xc5c5c5);
  private static final Color INK = new Color(0x161616);
  private static final BasicStroke TRACE = new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
  private static final BasicStroke GLOW = new BasicStroke(4, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
  private final ArrayDeque<Sample> samples = new ArrayDeque<>();
  private final Metric[] metrics;
  private final boolean hub;
  private Range range = Range.MINUTE;
  private Metric solo;

  private final boolean timing;

  /**
   * Creates an empty chart.
   *
   * @param hub whether it shows the activity of tasks, as in the Hub, instead of the frame rate
   */
  public PerformanceChart(boolean hub) {
    this(hub, false);
  }

  /** A single series in milliseconds, with its own scale and the same history controls. */
  public static PerformanceChart frameTimes() { return new PerformanceChart(false, true); }

  /**
   * Adds a frame time to a chart from {@link #frameTimes()}.
   *
   * @param time time of the measurement, from {@link #now()}
   * @throws IllegalStateException if this is another kind of chart
   */
  public void addFrameTime(long time, double milliseconds) {
    if (!timing) throw new IllegalStateException("Use a frame time chart");
    add(new Sample(time, -1, -1, -1, milliseconds, 100, -1));
  }

  private PerformanceChart(boolean hub, boolean timing) {
    this.timing = timing;
    this.hub = hub;
    metrics = timing ? new Metric[]{Metric.FPS} : new Metric[]{Metric.HEAP, hub ? Metric.TASK : Metric.FPS, Metric.CPU};
  }

  /** Removes all samples. */
  public void clear() { samples.clear(); }
  /** Returns how much time is shown. */
  public Range range() { return range; }
  /** Sets how much time is shown. Samples of up to five minutes are kept in any case. */
  public void setRange(Range value) { range = value; }
  /** Returns whether a line isn't hidden by {@link #isolate}. */
  public boolean visible(Metric metric) { return solo == null || solo == metric; }
  /** Shows only one line or, if it is already the only one, all of them. */
  public void isolate(Metric metric) { solo = solo == metric ? null : metric; }
  /** Returns the time for new samples in milliseconds. It isn't the time of day. */
  public static long now() { return System.nanoTime() / 1_000_000L; }

  /**
   * Adds a sample and removes those older than five minutes.
   *
   * @throws IllegalArgumentException if the sample is older than the last one
   */
  public void add(Sample sample) {
    if (!samples.isEmpty() && sample.time < samples.getLast().time) throw new IllegalArgumentException("Time reversed");
    samples.addLast(sample);
    while (samples.getFirst().time < sample.time - Range.LONG.millis) samples.removeFirst();
  }

  private long start() { return samples.getLast().time - range.millis; }

  /**
   * Returns the sample closest to a position, or {@code null} if there is none nearby.
   *
   * @param fraction position in the range that is shown, 0 for its start through 1 for the latest sample
   */
  public Sample nearest(double fraction) {
    if (samples.isEmpty() || fraction < 0 || fraction > 1) return null;
    double time = start() + fraction * range.millis;
    Sample best = null;
    double distance = Math.max(1000, range.millis / 100.0);
    for (Sample sample : samples) {
      if (sample.time < start()) continue;
      double delta = Math.abs(sample.time - time);
      if (delta <= distance) {
        distance = delta;
        best = sample;
      }
    }
    return best;
  }

  /** Returns the sample with the highest value in the range that is shown, or {@code null} if there is none. */
  public Sample peak(Metric metric) {
    Sample best = null;
    for (Sample sample : samples) {
      if (sample.time >= start() && sample.value(metric) >= 0
          && (best == null || sample.value(metric) > best.value(metric))) best = sample;
    }
    return best;
  }

  /** Returns a line with the range, the highest values and the number of garbage collections. */
  public String summary() {
    var text = new StringBuilder(range + "   ·   Peaks");
    for (Metric metric : metrics) {
      if (!visible(metric) || metric == Metric.TASK) continue;
      Sample peak = peak(metric);
      if (peak != null) text.append("    ").append(timing ? "Worst frame (ms)" : metric.label).append(" ").append(peak.describe(metric));
    }
    if (solo == Metric.TASK) text = new StringBuilder(range + "   ·   Task activity");
    long count = 0;
    boolean available = false;
    for (Sample sample : samples) {
      if (sample.time >= start() && sample.gc >= 0) {
        count += sample.gc;
        available = true;
      }
    }
    return text.append("    GC ").append(available ? Long.toString(count) : "—").toString();
  }

  private int left(int width) { return width >= 230 ? (hub ? 42 : 34) : 8; }

  private Sample cursor(int width, double mouse) {
    return nearest((mouse - left(width)) / (width - 8 - left(width)));
  }

  /**
   * Returns the text for the mouse position.
   *
   * @param width width of the chart
   * @param mouse horizontal position of the mouse
   * @param expanded whether this is the large chart; the small one adds a hint that it can be clicked
   */
  public String tooltip(int width, double mouse, boolean expanded) {
    Sample target = cursor(width, mouse);
    if (target == null) return range + (expanded ? "  ·  No sample here" : "  ·  Click to expand and change range");
    StringBuilder text = new StringBuilder(Math.round((samples.getLast().time - target.time) / 1000.0) + " s ago");
    for (Metric metric : metrics) {
      if (visible(metric)) text.append("   ").append(timing ? "Worst frame (ms)" : metric.label).append(" ").append(target.describe(metric));
    }
    if (target.gc > 0) text.append("   GC +").append(target.gc);
    if (!expanded) text.append("   ·   Click to expand");
    return text.toString();
  }

  private static double ratio(Sample s, Metric metric, double fallbackHeap) {
    return switch (metric) {
      case CPU, TASK -> s.value(metric);
      case HEAP -> s.heapMiB / (s.maxMiB > 0 ? s.maxMiB : fallbackHeap);
      case FPS -> s.fps / s.target;
    };
  }

  // Keep the game monitor anchored to its FPS target. Hub usage often stays below 1%.
  private int ceilingPercent() {
    if (timing) {
      var peak = peak(Metric.FPS);
      return peak == null ? 40 : Math.max(20, (int) Math.ceil(peak.fps / 20) * 20);
    }
    if (!hub || solo == Metric.TASK || samples.isEmpty()) return 100;
    double peak = 0;
    for (Sample s : samples) {
      if (s.time < start()) continue;
      if (visible(Metric.CPU)) peak = Math.max(peak, s.cpu);
      if (visible(Metric.HEAP) && s.heapMiB >= 0) {
        if (!(s.maxMiB > 0)) return 100;
        peak = Math.max(peak, s.heapMiB / s.maxMiB);
      }
    }
    for (int step : new int[]{1, 2, 4, 8, 20, 40, 60, 80}) {
      if (peak * 110 <= step) return step;
    }
    return 100;
  }

  private static double y(Sample s, Metric metric, double fallbackHeap, int ceiling, int top, int bottom) {
    return bottom - Math.clamp(ratio(s, metric, fallbackHeap) * 100 / ceiling, 0, 1) * (bottom - top);
  }

  private void paintActivity(Graphics2D g, int left, int right, int row, double scale) {
    g.setColor(new Color(0x0d0d0d));
    g.fillRoundRect(left, row, right - left + 1, 6, 4, 4);
    var active = new java.awt.GradientPaint(0, row + 1, new Color(0xc9ffab), 0, row + 5, new Color(0x389640));
    Sample previous = null;
    for (Sample s : samples) {
      if (s.time < start()) continue;
      int x = left + (int) Math.round((s.time - start()) * scale);
      if (previous != null && previous.fps >= 0 && s.time - previous.time <= 2500) {
        int from = left + (int) Math.round((previous.time - start()) * scale);
        g.setPaint(previous.fps > 0 ? active : new Color(0x484848));
        g.fillRect(from, row + 1, Math.max(1, x - from), 4);
      }
      if (s.fps >= 0) {
        g.setPaint(s.fps > 0 ? active : new Color(0x484848));
        g.fillRect(x, row + 1, 1, 4);
      }
      previous = s;
    }
  }

  /**
   * Draws the chart. Nothing is drawn below 54 by 22 pixels.
   *
   * @param mouse horizontal position of the mouse, or a negative number if it isn't over the chart
   */
  public void paint(Graphics2D g, int width, int height, double mouse) {
    if (width < 54 || height < 22) return;
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    g.setPaint(new LinearGradientPaint(0, 0, 0, height, new float[]{0, .09f, .52f, 1},
        new Color[]{new Color(0x101010), new Color(0x303030), new Color(0x212121), new Color(0x141414)}));
    g.fillRect(0, 0, width, height);
    g.setColor(new Color(0x585858));
    g.drawRect(0, 0, width - 1, height - 1);
    boolean large = height >= 140;
    boolean ribbon = hub && solo == null && height >= 40;
    int ceiling = ceilingPercent();
    int left = left(width), right = width - 8, top = large ? 15 : 8, bottom = height - (large ? 24 : 8);
    int axisBottom = bottom;
    if (ribbon) bottom -= 10;
    g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, large ? 11 : 9));
    if (width > 320 && bottom - top > 25) {
      g.setColor(new Color(255, 255, 255, 10));
      for (int i = 1; i < 30; i++) {
        if (i % 5 == 0) continue;
        int x = left + (right - left) * i / 30;
        g.drawLine(x, top, x, bottom);
      }
    }
    g.setStroke(new BasicStroke(1));
    for (int i = 0; i <= 6; i++) {
      int x = left + (right - left) * i / 6;
      g.setColor(new Color(225, 225, 225, 23));
      g.drawLine(x, top, x, bottom);
      if (large && width >= 230 && (width > 460 || i % 2 == 0)) {
        g.setColor(TEXT);
        String label = i == 6 ? "Latest" : "−" + (6 - i) * range.millis / 6000 + "s";
        g.drawString(label, x - g.getFontMetrics().stringWidth(label) / (i == 6 ? 1 : 2), axisBottom + 17);
      }
    }
    for (int i = 0; i <= 4; i++) {
      if (solo == Metric.TASK && i != 0 && i != 4) continue;
      int row = top + (bottom - top) * i / 4;
      g.setColor(new Color(225, 225, 225, i % 2 == 0 ? 50 : 23));
      g.drawLine(left, row, right, row);
      if (left > 8 && (large || i == 0 || i == 4 || (i == 2 && bottom - top >= 22))) {
        double percent = ceiling * (4 - i) / 4.0;
        String label = (percent == (int) percent ? Integer.toString((int) percent) : Double.toString(percent)) + (timing ? "ms" : "%");
        if (solo == Metric.TASK) label = i == 0 ? "On" : "Off";
        g.setColor(TEXT);
        g.drawString(label, left - 4 - g.getFontMetrics().stringWidth(label), row + 3);
      }
    }
    if (samples.isEmpty()) return;
    long start = start();
    double scale = (double) (right - left) / range.millis;
    if (ribbon) paintActivity(g, left, right, bottom + 5, scale);
    Sample selected = cursor(width, mouse);
    if (selected != null) {
      int x = left + (int) Math.round((selected.time - start) * scale);
      g.setColor(TEXT);
      g.drawLine(x, top, x, axisBottom);
    }
    double fallbackHeap = 1;
    for (Sample s : samples) {
      if (s.time < start) continue;
      fallbackHeap = Math.max(fallbackHeap, s.heapMiB);
      if (s.gc > 0) {
        int x = left + (int) Math.round((s.time - start) * scale);
        g.setColor(new Color(228, 161, 255, 68));
        g.drawLine(x, top, x, bottom);
        g.setColor(GC);
        g.fillPolygon(new int[]{x - 3, x + 3, x}, new int[]{top - 6, top - 6, top}, 3);
      }
    }
    for (Metric metric : metrics) {
      if (!visible(metric) || (hub && solo == null && metric == Metric.TASK)) continue;
      var path = new Path2D.Double();
      var area = new Path2D.Double();
      Sample previous = null;
      for (Sample s : samples) {
        if (s.time < start || !(s.value(metric) >= 0)) { previous = null; continue; }
        double x = left + (s.time - start) * scale;
        double y = y(s, metric, fallbackHeap, ceiling, top, bottom);
        if (previous == null || s.time - previous.time > 2500) {
          path.moveTo(x, y);
        } else {
          double px = left + (previous.time - start) * scale;
          double py = y(previous, metric, fallbackHeap, ceiling, top, bottom);
          if (metric == Metric.TASK) path.lineTo(x, py);
          path.lineTo(x, y);
          if (metric == Metric.HEAP) {
            area.moveTo(px, bottom);
            area.lineTo(px, py);
            area.lineTo(x, y);
            area.lineTo(x, bottom);
          }
        }
        previous = s;
      }
      if (metric == Metric.HEAP) {
        g.setPaint(new java.awt.GradientPaint(0, top, new Color(235, 235, 235, 62),
            0, bottom, new Color(180, 180, 180, 8)));
        g.fill(area);
      }
      g.setColor(new Color((metric.color.getRGB() & 0xffffff) | 0x24000000, true));
      g.setStroke(GLOW);
      g.draw(path);
      g.setStroke(TRACE);
      g.setColor(metric.color);
      g.draw(path);
      Sample peak = peak(metric);
      if (peak != null && metric != Metric.TASK) {
        double x = left + (peak.time - start) * scale;
        double y = y(peak, metric, fallbackHeap, ceiling, top, bottom);
        g.setColor(INK);
        g.fill(new Ellipse2D.Double(x - 3, y - 3, 6, 6));
        g.setColor(metric.color);
        g.draw(new Ellipse2D.Double(x - 3, y - 3, 6, 6));
      }
      Sample tip = selected == null ? samples.getLast() : selected;
      if (!(tip.value(metric) >= 0)) continue;
      double x = left + (tip.time - start) * scale;
      double y = y(tip, metric, fallbackHeap, ceiling, top, bottom);
      g.setColor(INK);
      g.fill(new Ellipse2D.Double(x - 3.5, y - 3.5, 7, 7));
      g.setColor(metric.color);
      g.fill(new Ellipse2D.Double(x - 2.5, y - 2.5, 5, 5));
      g.setColor(Color.WHITE);
      g.fill(new Ellipse2D.Double(x - 1, y - 1, 2, 2));
    }
  }
}
