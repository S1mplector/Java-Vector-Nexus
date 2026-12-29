package com.jvn.fx.vn;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.jvn.core.diagnostics.WarnOnce;
import com.jvn.core.math.Scalars;
import com.jvn.core.text.TextCharacters;
import com.jvn.core.vn.text.TextEffect;
import com.jvn.core.vn.text.TextParser;
import com.jvn.core.vn.text.TextSpan;
import com.jvn.fx.ui.FxTextMetrics;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/**
 * Wraps, measures and draws dialogue text with inline styles and animated effects.
 *
 * <p>Text goes through three steps: {@link #parse} splits it into parts of one style, {@link #layout} breaks it
 * into lines, and {@link #drawLines} draws these. The results of the first two steps are cached, because the
 * same line is drawn on many frames.
 *
 * <p>Lines are always broken for the complete text, even while it is still being typed. A word therefore
 * appears on its final line from its first letter on, instead of jumping to the next line when it gets too
 * long.
 */
final class VnStyledText {
  /** Color of parts whose own color can't be read. */
  private static final Color FALLBACK_COLOR = Color.web("#E8EDF6");

  private final GraphicsContext gc;
  private final FxTextMetrics textMetrics;

  /**
   * One character as the player sees it, with its style.
   *
   * @param text the character. An emoji or an accented letter can take several {@code char}s.
   * @param font font to draw it with
   * @param color color to draw it with
   * @param effect style or movement of the character
   * @param glyphIndex position of its first {@code char} in the text without tags, as in
   *     {@link TextParser#plainLength}
   * @param width width in pixels
   * @param syntheticItalic whether it must be slanted, because the font has no italic face
   */
  record StyledGlyph(
      String text,
      Font font,
      Color color,
      TextEffect effect,
      int glyphIndex,
      double width,
      boolean syntheticItalic
  ) {
    /** Returns whether this ends the line. A Windows line break counts as one character. */
    boolean isLineBreak() {
      return text.equals("\n") || text.equals("\r\n");
    }

    /** Returns whether the line can be broken here. */
    boolean isSpace() {
      return text.length() == 1 && Character.isWhitespace(text.charAt(0));
    }
  }

  /**
   * The characters of a line, from left to right, and their total width in pixels. The space or line break at
   * which the line ends is not included.
   */
  record StyledLine(List<StyledGlyph> glyphs, double width) {}

  private final Map<String, List<TextSpan>> parsedTextCache = new LinkedHashMap<>(32, .75f, true);
  /** Everything that decides where lines break and how they look. */
  private record StyledLayoutKey(List<TextSpan> spans, double width, Font font, Color color) {}
  private final Map<StyledLayoutKey, List<StyledLine>> styledLayoutCache = new LinkedHashMap<>(32, .75f, true);

  /**
   * Creates a renderer for styled text.
   *
   * @param gc context to draw on
   * @param textMetrics measures the characters; shared with other renderers
   */
  VnStyledText(GraphicsContext gc, FxTextMetrics textMetrics) {
    this.gc = gc;
    this.textMetrics = textMetrics;
  }

  /** Drops the kept results, so that changed fonts are used. */
  void clearCache() {
    parsedTextCache.clear();
    styledLayoutCache.clear();
  }

  /**
   * Splits a text with tags into parts of one style. Recent results are kept, except for very long texts.
   *
   * @param text text with tags
   * @return the parts in order; the list can't be changed
   */
  List<TextSpan> parse(String text) {
    List<TextSpan> cached = parsedTextCache.get(text);
    if (cached != null) return cached;
    List<TextSpan> parsed = List.copyOf(TextParser.parse(text));
    // Very long author text is deliberately not retained.
    if (text != null && text.length() <= 16_384) {
      if (parsedTextCache.size() >= 64) parsedTextCache.remove(parsedTextCache.keySet().iterator().next());
      parsedTextCache.put(text, parsed);
    }
    return parsed;
  }

  /**
   * Wraps and draws a text as far as it is revealed, in one call. See {@link #layout} and {@link #drawLines}.
   *
   * @param spans the text from {@link #parse}
   * @param revealedChars how many {@code char}s without tags are shown
   * @param startX left edge of the area for the text
   * @param startY baseline of the first line
   * @param maxWidth width of the area for the text
   * @param xAlign 0 for left, 0.5 for centered and 1 for right
   * @param baseFont font of parts without a style
   * @param defaultTextColor color of parts without a color
   * @param animationTime time in milliseconds for moving effects
   */
  void draw(
      List<TextSpan> spans,
      int revealedChars,
      double startX,
      double startY,
      double maxWidth,
      double xAlign,
      Font baseFont,
      Color defaultTextColor,
      long animationTime
  ) {
    List<StyledLine> lines = layout(spans, revealedChars, maxWidth, baseFont, defaultTextColor);
    drawLines(lines, startX, startY, maxWidth, xAlign, baseFont, defaultTextColor, animationTime);
  }

  /**
   * Splits a text into lines, as far as it is revealed. Words are already on their final line while they
   * appear.
   *
   * @param spans the text from {@link #parse}
   * @param revealedChars how many {@code char}s without tags are shown. A character of several {@code char}s
   *     appears whole with its first one.
   * @param maxWidth width in pixels at which a line is broken. A longer word is broken where it no longer fits.
   * @param baseFont font of parts without a style
   * @param defaultTextColor color of parts without a color
   * @return the visible lines from top to bottom; empty if nothing is revealed yet
   */
  List<StyledLine> layout(
      List<TextSpan> spans,
      int revealedChars,
      double maxWidth,
      Font baseFont,
      Color defaultTextColor
  ) {
    StyledLayoutKey key = new StyledLayoutKey(spans, maxWidth, baseFont, defaultTextColor);
    List<StyledLine> lines = styledLayoutCache.get(key);
    int length = spans.stream().mapToInt(TextSpan::length).sum();
    if (lines == null) {
      lines = wrapStyledText(spans, maxWidth, baseFont, defaultTextColor);
      if (length <= 16_384) {
        if (styledLayoutCache.size() >= 96) styledLayoutCache.remove(styledLayoutCache.keySet().iterator().next());
        styledLayoutCache.put(key, lines);
      }
    }
    if (revealedChars >= length) return lines;

    // Use the final line breaks from the first typewriter tick, including across style changes.
    List<StyledLine> visible = new ArrayList<>();
    for (StyledLine line : lines) {
      List<StyledGlyph> glyphs = line.glyphs();
      if (glyphs.isEmpty() || glyphs.get(glyphs.size() - 1).glyphIndex() < revealedChars) {
        visible.add(line);
        continue;
      }
      int count = 0;
      double width = 0;
      while (count < glyphs.size() && glyphs.get(count).glyphIndex() < revealedChars) {
        width += glyphs.get(count++).width();
      }
      if (count > 0) visible.add(new StyledLine(glyphs.subList(0, count), width));
      break;
    }
    return visible;
  }

  /**
   * Breaks a complete text into lines. A line is broken at its last space, which is left out, or within a word
   * that is longer than the line.
   */
  private List<StyledLine> wrapStyledText(List<TextSpan> spans, double maxWidth, Font baseFont, Color defaultTextColor) {
    List<StyledGlyph> glyphs = new ArrayList<>();
    int spanStart = 0;
    for (TextSpan span : spans) {
      Color color = span.hasColor() ? parseColorHex(span.getColorHex()) : defaultTextColor;
      Font font = baseFont;
      boolean syntheticItalic = false;
      if (span.getEffect() == TextEffect.BOLD) {
        font = Font.font(baseFont.getFamily(), FontWeight.BOLD, baseFont.getSize());
      } else if (span.getEffect() == TextEffect.ITALIC) {
        var italic = ItalicFontSupport.resolve(baseFont, fontWeightOf(baseFont, FontWeight.NORMAL));
        font = italic.font();
        syntheticItalic = italic.synthetic();
      }
      String text = span.getText();
      int[] boundaries = TextCharacters.boundaries(text);
      for (int i = 1; i < boundaries.length; i++) {
        String character = text.substring(boundaries[i - 1], boundaries[i]);
        glyphs.add(new StyledGlyph(character, font, color, span.getEffect(), spanStart + boundaries[i - 1],
            textMetrics.width(character, font), syntheticItalic));
      }
      spanStart += text.length();
    }

    List<StyledLine> lines = new ArrayList<>();
    int start = 0;
    while (start < glyphs.size()) {
      int end = start;
      int lastSpace = -1;
      double width = 0;
      double widthBeforeSpace = 0;
      while (end < glyphs.size()) {
        StyledGlyph glyph = glyphs.get(end);
        if (glyph.isLineBreak()) break;
        if (glyph.isSpace() && end > start) {
          lastSpace = end;
          widthBeforeSpace = width;
        }
        if (end > start && width + glyph.width() > maxWidth) break;
        width += glyph.width();
        end++;
      }
      int next = end;
      if (end < glyphs.size() && glyphs.get(end).isLineBreak()) {
        next++;
      } else if (end < glyphs.size() && lastSpace > start) {
        end = lastSpace;
        width = widthBeforeSpace;
        next = lastSpace + 1;
      }
      lines.add(new StyledLine(List.copyOf(glyphs.subList(start, end)), width));
      start = next;
    }
    return List.copyOf(lines);
  }

  /**
   * Draws lines from {@link #layout}. Afterwards the canvas has the base font and the default text color.
   *
   * <p>Neighboring characters of the same style are drawn together, which is faster and keeps their kerning.
   * Only moving and slanted characters are drawn one by one.
   *
   * @param lines lines to draw
   * @param startX left edge of the area for the text
   * @param startY baseline of the first line
   * @param maxWidth width of the area for the text
   * @param xAlign 0 for left, 0.5 for centered and 1 for right within {@code maxWidth}
   * @param baseFont font that decides the distance between lines
   * @param defaultTextColor color that is set at the end
   * @param animationTime time in milliseconds for moving effects
   */
  void drawLines(
      List<StyledLine> lines,
      double startX,
      double startY,
      double maxWidth,
      double xAlign,
      Font baseFont,
      Color defaultTextColor,
      long animationTime
  ) {
    double lineHeight = lineHeight(baseFont);
    for (int lineIndex = 0; lineIndex < lines.size(); lineIndex++) {
      StyledLine line = lines.get(lineIndex);
      double x = resolveAlignedTextX(startX, maxWidth, line.width(), xAlign);
      double y = startY + lineIndex * lineHeight;

      for (int glyphOffset = 0; glyphOffset < line.glyphs().size(); glyphOffset++) {
        StyledGlyph glyph = line.glyphs().get(glyphOffset);
        // Static text is painted in style runs. Animated effects keep per-glyph positions.
        if (!animatedTextEffect(glyph.effect()) && !glyph.syntheticItalic()) {
          StringBuilder run = new StringBuilder(glyph.text());
          double runWidth = glyph.width();
          while (glyphOffset + 1 < line.glyphs().size()) {
            StyledGlyph next = line.glyphs().get(glyphOffset + 1);
            if (animatedTextEffect(next.effect()) || next.syntheticItalic()
                || !next.font().equals(glyph.font()) || !next.color().equals(glyph.color())) break;
            run.append(next.text()); runWidth += next.width(); glyphOffset++;
          }
          gc.setFill(glyph.color()); gc.setFont(glyph.font());
          gc.fillText(run.toString(), x, y);
          x += runWidth;
          continue;
        }
        gc.setFill(glyph.color());
        gc.setFont(glyph.font());

        double offsetX = 0.0;
        double offsetY = 0.0;
        double effectPhase = (animationTime * 0.01) + glyph.glyphIndex() * 0.3;
        switch (glyph.effect()) {
          case SHAKE -> {
            offsetX = (Math.random() - 0.5) * 3;
            offsetY = (Math.random() - 0.5) * 3;
          }
          case WAVE -> offsetY = Math.sin(effectPhase) * 3;
          case BOUNCE -> offsetY = Math.abs(Math.sin(effectPhase * 2)) * -4;
          case RAINBOW -> gc.setFill(Color.hsb((effectPhase * 50) % 360, 0.8, 1.0));
          default -> {}
        }

        double drawX = x + offsetX;
        double drawY = y + offsetY;
        if (glyph.syntheticItalic()) {
          gc.save();
          gc.transform(
              1.0,
              0.0,
              ItalicFontSupport.SYNTHETIC_SHEAR,
              1.0,
              -ItalicFontSupport.SYNTHETIC_SHEAR * drawY,
              0.0
          );
          gc.fillText(glyph.text(), drawX, drawY);
          gc.restore();
        } else {
          gc.fillText(glyph.text(), drawX, drawY);
        }
        x += glyph.width();
      }
    }

    gc.setFont(baseFont);
    gc.setFill(defaultTextColor);
  }

  /** Returns whether an effect moves or recolors each character by itself. */
  private static boolean animatedTextEffect(TextEffect effect) {
    return effect == TextEffect.SHAKE || effect == TextEffect.WAVE
        || effect == TextEffect.BOUNCE || effect == TextEffect.RAINBOW;
  }

  /**
   * Returns the height that a text needs when it is drawn, in pixels.
   *
   * @param revealedChars how much of the text counts; pass its full length to reserve space for all of it
   * @return the height of all lines, at least that of one line
   */
  double measureHeight(List<TextSpan> spans, int revealedChars, double maxWidth, Font baseFont, Color textColor) {
    List<StyledLine> lines = layout(spans, revealedChars, maxWidth, baseFont, textColor);
    double lineHeight = lineHeight(baseFont);
    return Math.max(lineHeight, lines.size() * lineHeight);
  }

  /** Returns the distance between two baselines for a font, at least 22 pixels. */
  static double lineHeight(Font baseFont) {
    return Math.max(22.0, baseFont.getSize() * 1.15);
  }

  /**
   * Returns where a line starts so that it is aligned within its area. A line that is too long starts at the
   * left edge.
   *
   * @param contentX left edge of the area
   * @param contentWidth width of the area
   * @param textWidth width of the line
   * @param xAlign 0 for left, 0.5 for centered and 1 for right; other values are limited
   */
  static double resolveAlignedTextX(double contentX, double contentWidth, double textWidth, double xAlign) {
    double clampedAlign = Scalars.clampFinite(xAlign, 0.0, 1.0);
    double available = Math.max(0.0, contentWidth - textWidth);
    return contentX + available * clampedAlign;
  }

  /**
   * Returns the baseline of a single line that is aligned vertically within a box.
   *
   * @param boxY top edge of the box
   * @param boxHeight height of the box
   * @param topPadding space kept free at the top; negative values count as 0
   * @param bottomPadding space kept free at the bottom; negative values count as 0
   * @param font font of the line
   * @param yAlign 0 for top, 0.5 for the middle and 1 for bottom; other values are limited
   */
  double resolvePaddedTextBaselineY(
      double boxY,
      double boxHeight,
      double topPadding,
      double bottomPadding,
      Font font,
      double yAlign
  ) {
    double contentTop = boxY + Math.max(0.0, topPadding);
    double contentHeight = Math.max(1.0, boxHeight - Math.max(0.0, topPadding) - Math.max(0.0, bottomPadding));
    double textHeight = textMetrics.height(font);
    double ascent = textMetrics.ascent(font);
    double clampedAlign = Scalars.clampFinite(yAlign, 0.0, 1.0);
    double extra = Math.max(0.0, contentHeight - textHeight);
    return contentTop + ascent + extra * clampedAlign;
  }

  /**
   * Finds out the weight of a font from the name of its style, because JavaFX offers no other way.
   *
   * @param font font to check, or {@code null}
   * @param fallback result if the name says nothing about the weight
   */
  static FontWeight fontWeightOf(Font font, FontWeight fallback) {
    if (font == null || font.getStyle() == null) return fallback;
    String style = font.getStyle().toLowerCase(Locale.ROOT);
    if (style.contains("black")) return FontWeight.BLACK;
    if (style.contains("extra bold") || style.contains("ultra bold")) return FontWeight.EXTRA_BOLD;
    if (style.contains("semi bold") || style.contains("demi bold")) return FontWeight.SEMI_BOLD;
    if (style.contains("bold")) return FontWeight.BOLD;
    if (style.contains("medium")) return FontWeight.MEDIUM;
    if (style.contains("light")) return FontWeight.LIGHT;
    if (style.contains("thin")) return FontWeight.THIN;
    return fallback;
  }

  /**
   * Reads a color with six digits, with or without {@code #}. Anything else gives a default color and a
   * warning.
   */
  private static Color parseColorHex(String hex) {
    if (hex == null || hex.isEmpty()) return FALLBACK_COLOR;
    try {
      String h = hex.startsWith("#") ? hex.substring(1) : hex;
      if (h.length() == 6) {
        int r = Integer.parseInt(h.substring(0, 2), 16);
        int g = Integer.parseInt(h.substring(2, 4), 16);
        int b = Integer.parseInt(h.substring(4, 6), 16);
        return Color.rgb(r, g, b);
      }
    } catch (NumberFormatException ignored) {
      // reason: reported below, together with colours of the wrong length
    }
    WarnOnce.invalid("A text colour", hex, "the default colour");
    return FALLBACK_COLOR;
  }
}
