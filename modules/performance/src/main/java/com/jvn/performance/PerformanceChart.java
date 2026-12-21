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
  public enum Metric {
    CPU("CPU", 0xffbd74), HEAP("Heap", 0x6bcdf6), FPS("FPS", 0x8ce381), TASK("Task", 0x8ce381);
    public final String label;
    public final Color color;
    Metric(String label, int rgb) {
      this.label = label;
      color = new Color(rgb);
    }
  }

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
        case CPU -> Math.round(cpu * 100) + "%";
        case HEAP -> Math.round(heapMiB) + " MiB";
        case FPS -> String.format(Locale.ROOT, "%.1f", fps);
        case TASK -> fps > 0 ? "Active" : "Idle";
      };
    }
  }

  private static final Color GC = new Color(0xe4a1ff);
  private static final Color TEXT = new Color(0xadbed0);
  private static final Color INK = new Color(0x10161c);
  private static final BasicStroke TRACE = new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
  private static final BasicStroke GLOW = new BasicStroke(4, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
  private final ArrayDeque<Sample> samples = new ArrayDeque<>();
  private final Metric[] metrics;
  private Range range = Range.MINUTE;
  private Metric solo;

  public PerformanceChart(boolean hub) {
    metrics = new Metric[]{Metric.HEAP, hub ? Metric.TASK : Metric.FPS, Metric.CPU};
  }

  public void clear() { samples.clear(); }
  public Range range() { return range; }
  public void setRange(Range value) { range = value; }
  public boolean visible(Metric metric) { return solo == null || solo == metric; }
  public void isolate(Metric metric) { solo = solo == metric ? null : metric; }
  public static long now() { return System.nanoTime() / 1_000_000L; }

  public void add(Sample sample) {
    if (!samples.isEmpty() && sample.time < samples.getLast().time) throw new IllegalArgumentException("Time reversed");
    samples.addLast(sample);
    while (samples.getFirst().time < sample.time - Range.LONG.millis) samples.removeFirst();
  }

  private long start() { return samples.getLast().time - range.millis; }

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

  public Sample peak(Metric metric) {
    Sample best = null;
    for (Sample sample : samples) {
      if (sample.time >= start() && sample.value(metric) >= 0
          && (best == null || sample.value(metric) > best.value(metric))) best = sample;
    }
    return best;
  }

  public String summary() {
    var text = new StringBuilder(range + "   ·   Peaks");
    for (Metric metric : metrics) {
      if (!visible(metric) || metric == Metric.TASK) continue;
      Sample peak = peak(metric);
      if (peak != null) text.append("    ").append(metric.label).append(" ").append(peak.describe(metric));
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

  private static int left(int width) { return width >= 230 ? 34 : 8; }

  private Sample cursor(int width, double mouse) {
    return nearest((mouse - left(width)) / (width - 8 - left(width)));
  }

  public String tooltip(int width, double mouse, boolean expanded) {
    Sample target = cursor(width, mouse);
    if (target == null) return range + (expanded ? "  ·  No sample here" : "  ·  Click to expand and change range");
    StringBuilder text = new StringBuilder(Math.round((samples.getLast().time - target.time) / 1000.0) + " s ago");
    for (Metric metric : metrics) {
      if (visible(metric)) text.append("   ").append(metric.label).append(" ").append(target.describe(metric));
    }
    if (target.gc > 0) text.append("   GC +").append(target.gc);
    if (!expanded) text.append("   ·   Click to expand");
    return text.toString();
  }

  private static double y(Sample s, Metric metric, double fallbackHeap, int top, int bottom) {
    double ratio = switch (metric) {
      case CPU, TASK -> s.value(metric);
      case HEAP -> s.heapMiB / (s.maxMiB > 0 ? s.maxMiB : fallbackHeap);
      case FPS -> s.fps / s.target;
    };
    return bottom - Math.clamp(ratio, 0, 1) * (bottom - top);
  }

  public void paint(Graphics2D g, int width, int height, double mouse) {
    if (width < 54 || height < 22) return;
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    g.setPaint(new LinearGradientPaint(0, 0, 0, height, new float[]{0, .12f, 1},
        new Color[]{new Color(0x101419), new Color(0x19222a), new Color(0x12181f)}));
    g.fillRect(0, 0, width, height);
    boolean large = height >= 140;
    int left = left(width), right = width - 8, top = large ? 15 : 8, bottom = height - (large ? 24 : 8);
    g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, large ? 11 : 9));
    g.setStroke(new BasicStroke(1));
    for (int i = 0; i <= 6; i++) {
      int x = left + (right - left) * i / 6;
      g.setColor(new Color(206, 223, 255, 23));
      g.drawLine(x, top, x, bottom);
      if (large && (width > 460 || i % 2 == 0)) {
        g.setColor(TEXT);
        String label = i == 6 ? "Latest" : "−" + (6 - i) * range.millis / 6000 + "s";
        g.drawString(label, x - g.getFontMetrics().stringWidth(label) / (i == 6 ? 1 : 2), bottom + 17);
      }
    }
    for (int i = 0; i <= 4; i++) {
      int row = top + (bottom - top) * i / 4;
      g.setColor(new Color(206, 223, 255, i % 2 == 0 ? 50 : 23));
      g.drawLine(left, row, right, row);
      if (left > 8 && (large || i % 2 == 0)) {
        String label = (100 - i * 25) + "%";
        g.setColor(TEXT);
        g.drawString(label, left - 4 - g.getFontMetrics().stringWidth(label), row + 3);
      }
    }
    if (samples.isEmpty()) return;
    long start = start();
    double scale = (double) (right - left) / range.millis;
    Sample selected = cursor(width, mouse);
    if (selected != null) {
      int x = left + (int) Math.round((selected.time - start) * scale);
      g.setColor(TEXT);
      g.drawLine(x, top, x, bottom);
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
      if (!visible(metric)) continue;
      var path = new Path2D.Double();
      var area = new Path2D.Double();
      Sample previous = null;
      for (Sample s : samples) {
        if (s.time < start || !(s.value(metric) >= 0)) { previous = null; continue; }
        double x = left + (s.time - start) * scale;
        double y = y(s, metric, fallbackHeap, top, bottom);
        if (previous == null || s.time - previous.time > 2500) {
          path.moveTo(x, y);
        } else {
          double px = left + (previous.time - start) * scale;
          double py = y(previous, metric, fallbackHeap, top, bottom);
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
        g.setPaint(new java.awt.GradientPaint(0, top, new Color(107, 205, 246, 48),
            0, bottom, new Color(107, 205, 246, 4)));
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
        double y = y(peak, metric, fallbackHeap, top, bottom);
        g.setColor(INK);
        g.fill(new Ellipse2D.Double(x - 3, y - 3, 6, 6));
        g.setColor(metric.color);
        g.draw(new Ellipse2D.Double(x - 3, y - 3, 6, 6));
      }
      Sample tip = selected == null ? samples.getLast() : selected;
      if (!(tip.value(metric) >= 0)) continue;
      double x = left + (tip.time - start) * scale;
      double y = y(tip, metric, fallbackHeap, top, bottom);
      g.setColor(INK);
      g.fill(new Ellipse2D.Double(x - 3.5, y - 3.5, 7, 7));
      g.setColor(metric.color);
      g.fill(new Ellipse2D.Double(x - 2.5, y - 2.5, 5, 5));
      g.setColor(Color.WHITE);
      g.fill(new Ellipse2D.Double(x - 1, y - 1, 2, 2));
    }
  }
}
