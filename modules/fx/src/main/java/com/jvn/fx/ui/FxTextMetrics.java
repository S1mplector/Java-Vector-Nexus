package com.jvn.fx.ui;

import java.util.LinkedHashMap;
import java.util.Map;

import javafx.scene.text.Font;
import javafx.scene.text.Text;

/**
 * Measures text and fonts and remembers the results. For use on the JavaFX thread only.
 *
 * <p>Results are kept by a font's name and size, because {@code Font.font} returns a new object on each call and
 * renderers call it on every frame. Call {@link #clear()} when a font file is replaced by another version of the
 * same font.
 */
public final class FxTextMetrics {
  /** Number of fonts that are remembered. */
  private static final int MAX_FONTS = 64;
  /** Number of widths that are remembered for each font. */
  private static final int MAX_WIDTH_CACHE_ENTRIES_PER_FONT = 256;
  private final Text probe = new Text();
  private final Map<Font, Map<String, Double>> widthCache = leastRecentlyUsed(MAX_FONTS);
  private final Map<Font, FontMetrics> fontMetricsCache = leastRecentlyUsed(MAX_FONTS);

  /** Returns the width of a text in pixels, or 0 if the text is empty or an argument is {@code null}. */
  public double width(String text, Font font) {
    if (text == null || text.isEmpty() || font == null) return 0.0;
    Map<String, Double> widths = widthCache.computeIfAbsent(font, ignored -> createWidthCache());
    Double cached = widths.get(text);
    if (cached != null) {
      return cached;
    }
    probe.setText(text);
    probe.setFont(font);
    double measured = probe.getLayoutBounds().getWidth();
    widths.put(text, measured);
    return measured;
  }

  /** Returns a font's height above the baseline in pixels. */
  public double ascent(Font font) {
    return resolveFontMetrics(font).ascent();
  }

  /** Returns a font's line height in pixels. */
  public double height(Font font) {
    return resolveFontMetrics(font).height();
  }

  /** Drops all remembered measurements. */
  public void clear() {
    widthCache.clear();
    fontMetricsCache.clear();
  }

  /** Returns for how many fonts widths are remembered. */
  int rememberedFonts() {
    return widthCache.size();
  }

  /**
   * Measures a font with the letters "Hg", which reach far up and down, and remembers the result. If JavaFX
   * gives no usable numbers, they are estimated from the font size. A {@code null} font gives 1 for both.
   */
  private FontMetrics resolveFontMetrics(Font font) {
    if (font == null) {
      return new FontMetrics(1.0, 1.0);
    }
    FontMetrics cached = fontMetricsCache.get(font);
    if (cached != null) {
      return cached;
    }
    probe.setText("Hg");
    probe.setFont(font);
    double ascent = -probe.getLayoutBounds().getMinY();
    if (ascent <= 0.0) {
      ascent = Math.max(1.0, font.getSize() * 0.8);
    }
    double height = probe.getLayoutBounds().getHeight();
    if (height <= 0.0) {
      height = Math.max(1.0, font.getSize());
    }
    FontMetrics metrics = new FontMetrics(ascent, height);
    fontMetricsCache.put(font, metrics);
    return metrics;
  }

  /** Creates the memory for the widths of one font. When it is full, the width that was added first is dropped. */
  private static Map<String, Double> createWidthCache() {
    return new LinkedHashMap<>() {
      @Override
      protected boolean removeEldestEntry(Map.Entry<String, Double> eldest) {
        return size() > MAX_WIDTH_CACHE_ENTRIES_PER_FONT;
      }
    };
  }

  /** Creates a map by font that drops the font used least recently when it is full. */
  private static <V> Map<Font, V> leastRecentlyUsed(int maxEntries) {
    return new LinkedHashMap<>(16, 0.75f, true) {
      @Override
      protected boolean removeEldestEntry(Map.Entry<Font, V> eldest) {
        return size() > maxEntries;
      }
    };
  }

  /**
   * Measurements of a font in pixels.
   *
   * @param ascent height above the baseline
   * @param height height of a line
   */
  private record FontMetrics(double ascent, double height) {
  }
}
