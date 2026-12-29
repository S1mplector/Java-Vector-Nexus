package com.jvn.core.scene2d;

import java.text.Bidi;
import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Breaks text in one or several styles into lines and positions them, measured with the fonts of a
 * {@link Blitter2D}. It is the implementation behind {@link Blitter2D#layoutText}.
 *
 * <p>The text is first cut into tokens that must stay together, then the tokens are put into lines, and finally
 * each line is aligned. Indexes always refer to the whole text of the request.
 */
final class TextLayoutEngine {
  private TextLayoutEngine() {}

  /**
   * Lays out a text. If it has more lines than allowed, the rest is cut off and the last visible line ends with
   * the ellipsis.
   *
   * <p>In a line that is read from right to left, the order of the tokens is reversed; the characters within a
   * token are left to the renderer.
   */
  static TextLayout2D layout(Blitter2D blitter, TextLayoutRequest request) {
    List<Token> tokens = tokenize(blitter, request);
    List<List<Token>> rawLines = wrap(tokens, request);
    boolean truncated = rawLines.size() > request.maxLines();
    if (truncated) {
      rawLines = new ArrayList<>(rawLines.subList(0, request.maxLines()));
      ellipsize(blitter, rawLines.get(rawLines.size() - 1), request);
    }

    List<TextLayoutLine> lines = new ArrayList<>();
    double y = 0.0;
    double layoutWidth = 0.0;
    for (List<Token> rawLine : rawLines) {
      LineMetrics metrics = metrics(rawLine);
      double lineHeight = Math.max(1.0, metrics.height * request.lineHeightMultiplier());
      double baseline = y + metrics.ascent;
      boolean rtl = isRtl(rawLine, request.direction());
      List<Token> visual = new ArrayList<>(rawLine);
      if (rtl) Collections.reverse(visual);
      double availableWidth = Double.isFinite(request.maxWidth()) ? request.maxWidth() : metrics.width;
      double offset = switch (request.alignment()) {
        case CENTER -> Math.max(0.0, (availableWidth - metrics.width) * 0.5);
        case RIGHT -> Math.max(0.0, availableWidth - metrics.width);
        default -> 0.0;
      };
      List<TextLayoutRun> runs = buildRuns(blitter, visual, offset);
      int start = rawLine.isEmpty() ? 0 : rawLine.get(0).start;
      int end = rawLine.isEmpty() ? start : rawLine.get(rawLine.size() - 1).end;
      lines.add(new TextLayoutLine(
          runs, metrics.width, baseline, metrics.ascent, metrics.descent,
          lineHeight, rtl, start, end));
      y += lineHeight;
      layoutWidth = Math.max(layoutWidth, metrics.width);
    }
    int textLength = request.spans().stream().mapToInt(span -> span.text().length()).sum();
    return new TextLayout2D(lines, layoutWidth, y, truncated, textLength);
  }

  /**
   * Cuts the text at the places where a line may be broken according to the rules of its language. A line break
   * in the text becomes a token of its own.
   */
  private static List<Token> tokenize(Blitter2D blitter, TextLayoutRequest request) {
    List<Token> result = new ArrayList<>();
    int globalIndex = 0;
    for (TextSpan2D span : request.spans()) {
      TextStyle2D style = span.style().resolved(blitter);
      String[] paragraphs = span.text().split("\\n", -1);
      for (int p = 0; p < paragraphs.length; p++) {
        String paragraph = paragraphs[p];
        if (!paragraph.isEmpty()) {
          BreakIterator breaks = request.wrapMode() == TextWrapMode.CHARACTER
              ? BreakIterator.getCharacterInstance(request.locale())
              : BreakIterator.getLineInstance(request.locale());
          breaks.setText(paragraph);
          int start = breaks.first();
          for (int end = breaks.next(); end != BreakIterator.DONE; start = end, end = breaks.next()) {
            String text = paragraph.substring(start, end);
            addTextToken(result, text, style, globalIndex + start, blitter, request);
          }
        }
        globalIndex += paragraph.length();
        if (p < paragraphs.length - 1) {
          result.add(new Token("\n", style, globalIndex, globalIndex + 1, 0, 0, 0, 0, true));
          globalIndex++;
        }
      }
    }
    return result;
  }

  /**
   * Measures a piece of text with the first font of its style.
   *
   * @param start index of its first character
   * @param end index after its last character
   */
  private static Token token(
      Blitter2D blitter, String text, TextStyle2D style, int start, int end
  ) {
    TextFontMetrics2D metrics = blitter.measureTextMetrics(
        text, style.fontFamilies().get(0), style.size(), style.bold());
    return new Token(text, style, start, end, metrics.width(), metrics.ascent(),
        metrics.descent(), metrics.leading(), false);
  }

  /**
   * Adds a token. If it is wider than a whole line and wrapping is on, it is added character by character
   * instead, so that long words can be broken.
   */
  private static void addWithCharacterFallback(
      List<Token> result,
      Token measured,
      Blitter2D blitter,
      TextLayoutRequest request
  ) {
    if (request.wrapMode() == TextWrapMode.NONE
        || !Double.isFinite(request.maxWidth())
        || measured.width <= request.maxWidth()) {
      result.add(measured);
      return;
    }
    BreakIterator characters = BreakIterator.getCharacterInstance(request.locale());
    characters.setText(measured.text);
    int start = characters.first();
    for (int end = characters.next(); end != BreakIterator.DONE;
         start = end, end = characters.next()) {
      result.add(token(
          blitter,
          measured.text.substring(start, end),
          measured.style,
          measured.start + start,
          measured.start + end));
    }
  }

  /**
   * Adds a piece of text, with the spaces at its end as a separate token. Those can then be dropped at the end
   * of a line.
   *
   * @param startIndex index of its first character in the whole text
   */
  private static void addTextToken(
      List<Token> result,
      String text,
      TextStyle2D style,
      int startIndex,
      Blitter2D blitter,
      TextLayoutRequest request
  ) {
    int contentEnd = text.length();
    while (contentEnd > 0 && Character.isWhitespace(text.charAt(contentEnd - 1))) contentEnd--;
    if (contentEnd > 0 && contentEnd < text.length()) {
      addWithCharacterFallback(
          result,
          token(blitter, text.substring(0, contentEnd), style, startIndex, startIndex + contentEnd),
          blitter,
          request);
      result.add(token(
          blitter,
          text.substring(contentEnd),
          style,
          startIndex + contentEnd,
          startIndex + text.length()));
      return;
    }
    addWithCharacterFallback(
        result,
        token(blitter, text, style, startIndex, startIndex + text.length()),
        blitter,
        request);
  }

  /**
   * Distributes the tokens over lines. A new line starts at a line break and before a token that no longer
   * fits. Spaces at the start and at the end of a wrapped line are dropped.
   *
   * @return the lines, at least one
   */
  private static List<List<Token>> wrap(List<Token> tokens, TextLayoutRequest request) {
    List<List<Token>> lines = new ArrayList<>();
    List<Token> line = new ArrayList<>();
    double width = 0.0;
    for (Token token : tokens) {
      if (token.newline) {
        lines.add(line);
        line = new ArrayList<>();
        width = 0.0;
        continue;
      }
      boolean wraps = request.wrapMode() != TextWrapMode.NONE
          && Double.isFinite(request.maxWidth())
          && !line.isEmpty()
          && width + token.width > request.maxWidth();
      if (wraps) {
        lines.add(trimTrailingWhitespace(line));
        line = new ArrayList<>();
        width = 0.0;
      }
      if (line.isEmpty() && token.text.isBlank()) continue;
      line.add(token);
      width += token.width;
    }
    if (!line.isEmpty() || lines.isEmpty()) lines.add(trimTrailingWhitespace(line));
    return lines;
  }

  /** Returns a copy of a line without the spaces at its end. */
  private static List<Token> trimTrailingWhitespace(List<Token> line) {
    int end = line.size();
    while (end > 0 && line.get(end - 1).text.isBlank()) end--;
    return new ArrayList<>(line.subList(0, end));
  }

  /**
   * Puts the ellipsis at the end of a line, in the style of its last token, and removes tokens from the end
   * until it fits. Does nothing if the ellipsis or the line is empty.
   */
  private static void ellipsize(
      Blitter2D blitter, List<Token> line, TextLayoutRequest request
  ) {
    if (request.ellipsis().isEmpty() || line.isEmpty()) return;
    TextStyle2D style = line.get(line.size() - 1).style;
    int index = line.get(line.size() - 1).end;
    Token ellipsis = token(blitter, request.ellipsis(), style, index, index);
    double width = line.stream().mapToDouble(token -> token.width).sum();
    while (!line.isEmpty() && Double.isFinite(request.maxWidth())
        && width + ellipsis.width > request.maxWidth()) {
      width -= line.remove(line.size() - 1).width;
    }
    line.add(ellipsis);
  }

  /** Returns the width of a line and the largest height values of its tokens. An empty line has a height of 1. */
  private static LineMetrics metrics(List<Token> tokens) {
    double width = 0, ascent = 0, descent = 0, leading = 0;
    for (Token token : tokens) {
      width += token.width;
      ascent = Math.max(ascent, token.ascent);
      descent = Math.max(descent, token.descent);
      leading = Math.max(leading, token.leading);
    }
    if (tokens.isEmpty()) ascent = 1.0;
    return new LineMetrics(width, ascent, descent, ascent + descent + leading);
  }

  /** Returns whether a line is read from right to left. If the direction isn't given, its text decides. */
  private static boolean isRtl(List<Token> tokens, TextDirection direction) {
    if (direction == TextDirection.RIGHT_TO_LEFT) return true;
    if (direction == TextDirection.LEFT_TO_RIGHT) return false;
    StringBuilder text = new StringBuilder();
    for (Token token : tokens) text.append(token.text);
    return !text.isEmpty() && !new Bidi(text.toString(), Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT)
        .baseIsLeftToRight();
  }

  /**
   * Positions the tokens of a line one after the other and measures where a caret can stand in each.
   *
   * @param initialX where the line starts, according to its alignment
   */
  private static List<TextLayoutRun> buildRuns(
      Blitter2D blitter, List<Token> tokens, double initialX
  ) {
    List<TextLayoutRun> runs = new ArrayList<>();
    double x = initialX;
    for (Token token : tokens) {
      BreakIterator chars = BreakIterator.getCharacterInstance();
      chars.setText(token.text);
      List<Integer> indices = new ArrayList<>();
      List<Double> offsets = new ArrayList<>();
      indices.add(token.start);
      offsets.add(0.0);
      int localStart = chars.first();
      for (int localEnd = chars.next(); localEnd != BreakIterator.DONE;
           localStart = localEnd, localEnd = chars.next()) {
        String prefix = token.text.substring(0, localEnd);
        double offset = blitter.measureTextMetrics(
            prefix, token.style.fontFamilies().get(0), token.style.size(), token.style.bold()).width();
        indices.add(token.start + localEnd);
        offsets.add(offset);
      }
      runs.add(new TextLayoutRun(
          token.text, token.style, token.start, token.end, x, token.width,
          indices.stream().mapToInt(Integer::intValue).toArray(),
          offsets.stream().mapToDouble(Double::doubleValue).toArray()));
      x += token.width;
    }
    return runs;
  }

  /**
   * A piece of text that isn't broken any further, with its size.
   *
   * @param start index of its first character in the whole text
   * @param end index after its last character
   * @param newline whether it stands for a line break
   */
  private record Token(
      String text, TextStyle2D style, int start, int end, double width,
      double ascent, double descent, double leading, boolean newline
  ) {}

  /**
   * The size of a line.
   *
   * @param height ascent, descent and extra space together
   */
  private record LineMetrics(double width, double ascent, double descent, double height) {}
}
