package com.jvn.fx.vn;

import com.jvn.core.text.TextCharacters;
import com.jvn.core.vn.VnErrorOverlay;
import com.jvn.fx.ui.FxTextMetrics;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/**
 * Draws the full-screen error page with its Continue, Reload and Copy buttons.
 *
 * <p>The page adapts to small windows. The title, the message and the buttons are always there. The source
 * line, the likely cause and the stack trace are only shown if there is room, in this order. Copying the
 * details includes all of them. Its fonts and colors are fixed, because the project's own style may be what is
 * broken.
 */
final class VnErrorScreen {
  private static final String FONT_FAMILY = "SansSerif";
  private static final Color BG_COLOR = Color.rgb(28, 30, 34, 0.97);
  private static final Color TEXT_COLOR = Color.web("#F2F2F2");
  private static final Color DIM_TEXT_COLOR = Color.web("#C8CDD4");
  private static final Color BOX_COLOR = Color.rgb(18, 20, 24, 0.88);
  private static final Color ACCENT_COLOR = Color.rgb(230, 62, 72);
  private static final Color PANEL_BORDER_COLOR = Color.rgb(86, 92, 102);
  private static final Color BUTTON_COLOR = Color.rgb(56, 60, 68);
  private static final Color BUTTON_HOVER_COLOR = Color.rgb(76, 82, 92);
  private static final Color BUTTON_TEXT_COLOR = Color.web("#F0F3F7");
  private static final Color PRIMARY_BUTTON_COLOR = Color.web("#236b9a");
  private static final Color PRIMARY_BUTTON_HOVER_COLOR = Color.web("#2e84b9");

  private final GraphicsContext gc;
  private final FxTextMetrics textMetrics;

  /**
   * Creates an error page.
   *
   * @param gc context to draw on
   * @param textMetrics measures the texts
   */
  VnErrorScreen(GraphicsContext gc, FxTextMetrics textMetrics) {
    this.gc = gc;
    this.textMetrics = textMetrics;
  }

  /**
   * Draws the page and finds the button under the mouse.
   *
   * @param error error to show; for {@code null} nothing is drawn
   * @param width width of the canvas in pixels
   * @param height height of the canvas in pixels
   * @param mouseX horizontal position of the mouse
   * @param mouseY vertical position of the mouse
   * @return the hovered button (0=Continue, 1=Reload, 2=Copy Details), or -1
   */
  int render(VnErrorOverlay error, double width, double height, double mouseX, double mouseY) {
    if (error == null) return -1;

    // Preserve the existing full-screen safety surface, but organize it like a
    // recoverable runtime interruption rather than a raw traceback dump.
    gc.setFill(BG_COLOR);
    gc.fillRect(0, 0, width, height);
    gc.setFill(new LinearGradient(0, 0, 0, 6, false, CycleMethod.NO_CYCLE,
        new Stop(0, ACCENT_COLOR), new Stop(1, Color.TRANSPARENT)));
    gc.fillRect(0, 0, width, 6);

    double outerPadding = Math.max(16, Math.min(42, width * 0.045));
    double contentW = Math.min(1080, Math.max(240, width - outerPadding * 2));
    double contentX = (width - contentW) * 0.5;
    double y = Math.max(20, Math.min(36, height * 0.045));

    // Clear error marker and title.
    double markerSize = Math.min(38, Math.max(30, height * 0.055));
    gc.setFill(Color.rgb(88, 30, 36, 0.96));
    gc.fillOval(contentX, y, markerSize, markerSize);
    gc.setStroke(Color.rgb(244, 100, 108, 0.92));
    gc.setLineWidth(1.5);
    gc.strokeOval(contentX + 0.75, y + 0.75, markerSize - 1.5, markerSize - 1.5);
    Font markerFont = Font.font(FONT_FAMILY, FontWeight.BOLD, markerSize * 0.66);
    gc.setFont(markerFont);
    gc.setFill(Color.web("#FFE4E6"));
    gc.fillText("!", contentX + markerSize * 0.40, y + markerSize * 0.73);

    Font titleFont = Font.font(FONT_FAMILY, FontWeight.BOLD,
        Math.min(30, Math.max(21, height * 0.040)));
    gc.setFont(titleFont);
    gc.setFill(TEXT_COLOR);
    String title = error.getTitle() == null || error.getTitle().isBlank()
        ? "Runtime Error"
        : error.getTitle();
    gc.fillText(title, contentX + markerSize + 14, y + titleFont.getSize());

    Font subtitleFont = Font.font(FONT_FAMILY, FontWeight.NORMAL,
        Math.min(15, Math.max(12, height * 0.020)));
    String subtitle = switch (error.getType()) {
      case PARSE_ERROR, DSL_PARSE_ERROR, COMPILATION_ERROR ->
          "The script could not be loaded. Fix the source, then reload to try again.";
      default ->
          "Playback paused safely. You can reload, copy the details, or continue past this error.";
    };
    gc.setFont(subtitleFont);
    gc.setFill(DIM_TEXT_COLOR);
    gc.fillText(subtitle, contentX + markerSize + 14,
        y + titleFont.getSize() + subtitleFont.getSize() + 5);
    y += Math.max(markerSize, titleFont.getSize() + subtitleFont.getSize() + 7) + 14;

    // Compact source/type metadata keeps the cause in view on smaller windows.
    Font infoFont = Font.font(FONT_FAMILY, FontWeight.BOLD,
        Math.min(14, Math.max(11, height * 0.018)));
    String source = error.getSourceName() == null || error.getSourceName().isBlank()
        ? "Unknown source"
        : error.getSourceName();
    String location = error.getLineNumber() > 0 ? source + ":" + error.getLineNumber() : source;
    String type = error.getType().name().replace('_', ' ');
    String timeStr = new java.text.SimpleDateFormat("HH:mm:ss").format(new java.util.Date(error.getTimestamp()));
    String metadata = location + "   •   " + type + "   •   " + timeStr;
    gc.setFont(infoFont);
    gc.setFill(DIM_TEXT_COLOR);
    gc.fillText(metadata, contentX, y + infoFont.getSize());
    y += infoFont.getSize() + 12;

    double buttonH = Math.min(44, Math.max(38, height * 0.065));
    double buttonY = Math.max(8, height - outerPadding - buttonH);
    double bodyBottom = buttonY - 16;
    double bodyAvailable = Math.max(72, bodyBottom - y);

    Font sectionFont = Font.font(FONT_FAMILY, FontWeight.BOLD,
        Math.min(15, Math.max(12, height * 0.019)));
    Font msgFont = Font.font("Monospaced", FontWeight.NORMAL,
        Math.min(15, Math.max(12, height * 0.019)));

    // The human-readable cause is always first and always visible.
    String message = error.getMessage() != null ? error.getMessage() : "(unknown error)";
    gc.setFont(sectionFont);
    gc.setFill(TEXT_COLOR);
    gc.fillText("What happened", contentX, y + sectionFont.getSize());
    y += sectionFont.getSize() + 7;
    double messageRoom = Math.max(34, bodyBottom - y);
    double msgBoxH = Math.min(92, Math.max(54, Math.min(bodyAvailable * 0.25, messageRoom)));
    gc.setFill(BOX_COLOR);
    gc.fillRoundRect(contentX, y, contentW, msgBoxH, 8, 8);
    gc.setStroke(PANEL_BORDER_COLOR);
    gc.setLineWidth(1);
    gc.strokeRoundRect(contentX, y, contentW, msgBoxH, 8, 8);

    gc.setFont(msgFont);
    gc.setFill(TEXT_COLOR);
    drawWrappedText(message, contentX + 14, y + 22, contentW - 28, msgBoxH - 10, msgFont);
    y += msgBoxH + 12;

    String rawLine = error.getRawLine();
    boolean showRawLine = rawLine != null && !rawLine.isBlank() && y + 72 <= bodyBottom;
    if (showRawLine) {
      gc.setFont(sectionFont);
      gc.setFill(TEXT_COLOR);
      gc.fillText("Source line", contentX, y + sectionFont.getSize());
      y += sectionFont.getSize() + 7;
      double lineBoxH = Math.min(66, bodyBottom - y);
      gc.setFill(BOX_COLOR);
      gc.fillRoundRect(contentX, y, contentW, lineBoxH, 8, 8);
      gc.setStroke(PANEL_BORDER_COLOR);
      gc.setLineWidth(1);
      gc.strokeRoundRect(contentX, y, contentW, lineBoxH, 8, 8);
      Font lineFont = Font.font("Monospaced", FontWeight.BOLD,
          Math.min(14, Math.max(11, height * 0.018)));
      gc.setFont(lineFont);
      gc.setFill(TEXT_COLOR);
      drawWrappedText(rawLine, contentX + 14, y + 20, contentW - 28, lineBoxH - 10, lineFont);
      y += lineBoxH + 12;
    }

    String likelyCause = error.getLikelyCause();
    boolean showLikelyCause = likelyCause != null && !likelyCause.isBlank()
        && y + 90 <= bodyBottom;
    if (showLikelyCause) {
      gc.setFont(sectionFont);
      gc.setFill(TEXT_COLOR);
      gc.fillText("Likely cause", contentX, y + sectionFont.getSize());
      y += sectionFont.getSize() + 7;

      double likelyBoxH = Math.min(88, Math.max(62, (bodyBottom - y) * 0.34));
      gc.setFill(BOX_COLOR);
      gc.fillRoundRect(contentX, y, contentW, likelyBoxH, 8, 8);
      gc.setStroke(PANEL_BORDER_COLOR);
      gc.setLineWidth(1);
      gc.strokeRoundRect(contentX, y, contentW, likelyBoxH, 8, 8);

      gc.setFont(msgFont);
      gc.setFill(TEXT_COLOR);
      drawWrappedText(likelyCause, contentX + 14, y + 22, contentW - 28, likelyBoxH - 10, msgFont);
      y += likelyBoxH + 12;
    }

    // Technical details use only the remaining room; Copy Details always
    // includes them even when the viewport is too small to show them.
    String trace = error.getStackTrace();
    if (trace != null && !trace.isBlank() && y + 72 <= bodyBottom) {
      gc.setFont(sectionFont);
      gc.setFill(DIM_TEXT_COLOR);
      gc.fillText("Technical details", contentX, y + sectionFont.getSize());
      y += sectionFont.getSize() + 7;
      double traceBoxH = Math.max(54, bodyBottom - y);
      gc.setFill(BOX_COLOR);
      gc.fillRoundRect(contentX, y, contentW, traceBoxH, 8, 8);
      gc.setStroke(PANEL_BORDER_COLOR);
      gc.setLineWidth(1);
      gc.strokeRoundRect(contentX, y, contentW, traceBoxH, 8, 8);
      Font traceFont = Font.font("Monospaced", FontWeight.NORMAL,
          Math.min(13, Math.max(10, height * 0.016)));
      gc.setFont(traceFont);
      gc.setFill(DIM_TEXT_COLOR);
      drawWrappedText(trace, contentX + 14, y + 18, contentW - 28, traceBoxH - 12, traceFont);
    }

    double buttonGap = Math.max(8, Math.min(14, contentW * 0.018));
    double buttonW = Math.min(164, (contentW - buttonGap * 2) / 3.0);
    double buttonsWidth = buttonW * 3 + buttonGap * 2;
    double buttonsStartX = contentX + Math.max(0, contentW - buttonsWidth);
    int hoveredButton = -1;

    if (contentW - buttonsWidth >= 250) {
      gc.setFont(Font.font(FONT_FAMILY, FontWeight.NORMAL,
          Math.min(12, Math.max(10, height * 0.016))));
      gc.setFill(DIM_TEXT_COLOR);
      gc.fillText("Enter / R  Reload    Esc  Continue    C  Copy",
          contentX, buttonY + buttonH / 2 + 5);
    }

    String[] labels = {"Continue", "Reload Script", "Copy Details"};
    for (int i = 0; i < labels.length; i++) {
      double bx = buttonsStartX + i * (buttonW + buttonGap);
      boolean hovered = mouseX >= bx && mouseX <= bx + buttonW
          && mouseY >= buttonY && mouseY <= buttonY + buttonH;
      if (hovered) hoveredButton = i;

      boolean primary = i == 1;
      gc.setFill(primary
          ? (hovered ? PRIMARY_BUTTON_HOVER_COLOR : PRIMARY_BUTTON_COLOR)
          : (hovered ? BUTTON_HOVER_COLOR : BUTTON_COLOR));
      gc.fillRoundRect(bx, buttonY, buttonW, buttonH, 6, 6);
      gc.setStroke(primary ? Color.web("#7cc8f4") : PANEL_BORDER_COLOR);
      gc.setLineWidth(1);
      gc.strokeRoundRect(bx, buttonY, buttonW, buttonH, 6, 6);

      gc.setFont(Font.font(FONT_FAMILY, FontWeight.BOLD,
          Math.min(14, Math.max(11, buttonW / 11.0))));
      gc.setFill(BUTTON_TEXT_COLOR);
      double textW = textMetrics.width(labels[i], gc.getFont());
      gc.fillText(labels[i], bx + (buttonW - textW) / 2, buttonY + buttonH / 2 + 6);
    }

    return hoveredButton;
  }

  /**
   * Draws a text within an area and breaks its lines at spaces or, for long paths and names, within a word. If
   * the text doesn't fit, the last line shows dots.
   *
   * @param y baseline of the first line
   * @param maxHeight height of the area, measured from that baseline
   */
  private void drawWrappedText(String text, double x, double y,
                               double maxWidth, double maxHeight, Font font) {
    if (text == null || text.isEmpty()) return;
    gc.setFont(font);
    double lineH = font.getSize() * 1.3;
    double currentY = y;
    String[] lines = text.split("\n");
    for (String line : lines) {
      if (line.isEmpty()) {
        currentY += lineH;
        continue;
      }
      String remaining = line;
      while (!remaining.isEmpty()) {
        if (currentY + lineH > y + maxHeight) {
          gc.fillText("…", x, Math.min(currentY, y + maxHeight));
          return;
        }
        int end = fittingTextEnd(remaining, maxWidth, font);
        if (end < remaining.length()) {
          int whitespace = lastWhitespaceBefore(remaining, end);
          if (whitespace >= Math.max(1, end / 3)) end = whitespace;
        }
        end = Math.max(1, end);
        String visualLine = remaining.substring(0, end).stripTrailing();
        gc.fillText(visualLine, x, currentY);
        currentY += lineH;
        remaining = remaining.substring(end).stripLeading();
      }
    }
  }

  /**
   * Finds how much of a text fits on a line.
   *
   * @return number of {@code char}s, at least enough for one whole character; 0 for an empty text
   */
  private int fittingTextEnd(String text, double maxWidth, Font font) {
    if (text == null || text.isEmpty()) return 0;
    if (textMetrics.width(text, font) <= maxWidth) return text.length();
    int low = 1;
    int high = text.length();
    while (low < high) {
      int mid = (low + high + 1) >>> 1;
      if (textMetrics.width(text.substring(0, mid), font) <= maxWidth) {
        low = mid;
      } else {
        high = mid - 1;
      }
    }
    return TextCharacters.wholeEnd(text, low);
  }

  /**
   * Returns the position of the last space before {@code end}, or -1 if there is none after the first
   * character.
   */
  private static int lastWhitespaceBefore(String text, int end) {
    int safeEnd = Math.min(text == null ? 0 : text.length(), Math.max(0, end));
    for (int i = safeEnd - 1; i > 0; i--) {
      if (Character.isWhitespace(text.charAt(i))) return i;
    }
    return -1;
  }
}
