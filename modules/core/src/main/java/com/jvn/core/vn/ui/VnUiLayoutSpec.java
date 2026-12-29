package com.jvn.core.vn.ui;

import com.jvn.core.math.Scalars;

/**
 * Where the parts of the story's interface are and how large they are: the text box with the speaker's name,
 * the choices, the page of the NVL mode and speech bubbles. {@link VnUiStyleSpec} holds how they look.
 *
 * <p>Each value is either a fraction of the viewport or an absolute number of pixels, as noted below. Offsets
 * of the name box are relative to the upper-left corner of the text box. Alignments range from 0 for the top
 * through 1 for the bottom; -1 means that the text is placed with its baseline offset instead.
 *
 * @param textBoxX left edge of the text box as a fraction
 * @param textBoxY top edge of the text box as a fraction
 * @param textBoxWidth width of the text box as a fraction, at least 0.05
 * @param textBoxHeight height of the text box as a fraction, at least 0.05
 * @param textBoxPadding inner margin of the text box in pixels
 * @param nameBoxXOffset horizontal distance of the name box from the text box in pixels
 * @param nameBoxYOffset vertical distance of the name box from the text box in pixels; negative values are
 *     above its top edge
 * @param nameBoxWidth width of the name box in pixels, or the least width if it follows the name
 * @param nameBoxHeight height of the name box in pixels
 * @param nameTextXOffset margin on the left and right of the name in pixels
 * @param nameTextBaselineOffset distance of the name's baseline from the top of the name box in pixels, used
 *     without a vertical alignment
 * @param nameTextTopPadding margin above the name in pixels, used with a vertical alignment
 * @param nameTextBottomPadding margin below the name in pixels, used with a vertical alignment
 * @param nameTextYAlign vertical alignment of the name, or -1 to use the baseline offset
 * @param dialogueTextHorizontalPadding margin on the left of the dialogue in pixels
 * @param dialogueTextTopPadding margin above the dialogue in pixels
 * @param dialogueTextRightPadding margin on the right of the dialogue in pixels
 * @param dialogueTextBottomPadding margin below the dialogue in pixels
 * @param choiceXCenter horizontal center of the choices as a fraction
 * @param choiceYStart vertical position of the choices as a fraction, or -1 to center them
 * @param choiceWidthFactor width of a choice as a fraction, 0.1 through 1
 * @param choiceHeight height of a choice in pixels
 * @param choiceGap distance between two choices in pixels
 * @param choiceTextXPadding margin on the left and right of a choice's text in pixels
 * @param choiceTextTopPadding margin above a choice's text in pixels, used with a vertical alignment
 * @param choiceTextBottomPadding margin below a choice's text in pixels, used with a vertical alignment
 * @param choiceTextYAlign vertical alignment of a choice's text, or -1 to use the baseline offset of the style
 * @param nameBoxAutoWidth whether the name box grows with a long name
 * @param nvlX left edge of the NVL page as a fraction
 * @param nvlY top edge of the NVL page as a fraction
 * @param nvlWidth width of the NVL page as a fraction, at least 0.1
 * @param nvlHeight height of the NVL page as a fraction, at least 0.1
 * @param nvlPadding inner margin of the NVL page in pixels
 * @param nvlSpeakerWidth width of the column with the speakers' names in pixels, at least 40
 * @param nvlEntryGap distance between two lines of dialogue on the NVL page in pixels
 * @param nvlMaxEntries most lines of dialogue on the NVL page
 * @param bubbleWidthFactor largest width of a speech bubble as a fraction, 0.1 through 0.8
 * @param bubbleMinHeight least height of a speech bubble in pixels
 * @param bubbleTextPadding inner margin of a speech bubble in pixels
 * @param bubbleYOffset distance between a speech bubble and its speaker in pixels
 * @param bubbleTailSize size of a speech bubble's tail in pixels, 4 through 64
 * @param choiceYAnchor which part of the choices is at {@code choiceYStart}: 0 for their top edge, 0.5 for the
 *     middle, 1 for the bottom edge
 */
public record VnUiLayoutSpec(
    double textBoxX,
    double textBoxY,
    double textBoxWidth,
    double textBoxHeight,
    double textBoxPadding,
    double nameBoxXOffset,
    double nameBoxYOffset,
    double nameBoxWidth,
    double nameBoxHeight,
    double nameTextXOffset,
    double nameTextBaselineOffset,
    double nameTextTopPadding,
    double nameTextBottomPadding,
    double nameTextYAlign,
    double dialogueTextHorizontalPadding,
    double dialogueTextTopPadding,
    double dialogueTextRightPadding,
    double dialogueTextBottomPadding,
    double choiceXCenter,
    double choiceYStart,
    double choiceWidthFactor,
    double choiceHeight,
    double choiceGap,
    double choiceTextXPadding,
    double choiceTextTopPadding,
    double choiceTextBottomPadding,
    double choiceTextYAlign,
    boolean nameBoxAutoWidth,
    double nvlX,
    double nvlY,
    double nvlWidth,
    double nvlHeight,
    double nvlPadding,
    double nvlSpeakerWidth,
    double nvlEntryGap,
    int nvlMaxEntries,
    double bubbleWidthFactor,
    double bubbleMinHeight,
    double bubbleTextPadding,
    double bubbleYOffset,
    double bubbleTailSize,
    double choiceYAnchor
) {
  /**
   * Creates a layout for the text box and the choices. Names and choices are placed with their baseline
   * offsets, and everything else has its default.
   */
  public VnUiLayoutSpec(
      double textBoxX, double textBoxY, double textBoxWidth, double textBoxHeight,
      double textBoxPadding,
      double nameBoxXOffset, double nameBoxYOffset, double nameBoxWidth, double nameBoxHeight,
      double nameTextXOffset, double nameTextBaselineOffset,
      double dialogueTextHorizontalPadding, double dialogueTextTopPadding,
      double dialogueTextRightPadding, double dialogueTextBottomPadding,
      double choiceXCenter, double choiceYStart, double choiceWidthFactor,
      double choiceHeight, double choiceGap, double choiceTextXPadding
  ) {
    this(textBoxX, textBoxY, textBoxWidth, textBoxHeight, textBoxPadding,
        nameBoxXOffset, nameBoxYOffset, nameBoxWidth, nameBoxHeight,
        nameTextXOffset, nameTextBaselineOffset,
        0.0, 0.0, -1.0,
        dialogueTextHorizontalPadding, dialogueTextTopPadding,
        dialogueTextRightPadding, dialogueTextBottomPadding,
        choiceXCenter, choiceYStart, choiceWidthFactor,
        choiceHeight, choiceGap, choiceTextXPadding,
        0.0, 0.0, -1.0);
  }

  /**
   * Creates a layout for the text box and the choices with vertical alignments. The NVL page and speech bubbles
   * have their defaults.
   */
  public VnUiLayoutSpec(
      double textBoxX, double textBoxY, double textBoxWidth, double textBoxHeight,
      double textBoxPadding,
      double nameBoxXOffset, double nameBoxYOffset, double nameBoxWidth, double nameBoxHeight,
      double nameTextXOffset, double nameTextBaselineOffset,
      double nameTextTopPadding, double nameTextBottomPadding, double nameTextYAlign,
      double dialogueTextHorizontalPadding, double dialogueTextTopPadding,
      double dialogueTextRightPadding, double dialogueTextBottomPadding,
      double choiceXCenter, double choiceYStart, double choiceWidthFactor,
      double choiceHeight, double choiceGap, double choiceTextXPadding,
      double choiceTextTopPadding, double choiceTextBottomPadding, double choiceTextYAlign
  ) {
    this(textBoxX, textBoxY, textBoxWidth, textBoxHeight, textBoxPadding,
        nameBoxXOffset, nameBoxYOffset, nameBoxWidth, nameBoxHeight,
        nameTextXOffset, nameTextBaselineOffset,
        nameTextTopPadding, nameTextBottomPadding, nameTextYAlign,
        dialogueTextHorizontalPadding, dialogueTextTopPadding,
        dialogueTextRightPadding, dialogueTextBottomPadding,
        choiceXCenter, choiceYStart, choiceWidthFactor,
        choiceHeight, choiceGap, choiceTextXPadding,
        choiceTextTopPadding, choiceTextBottomPadding, choiceTextYAlign, false,
        0.08, 0.10, 0.84, 0.72, 24.0, 160.0, 18.0, 6,
        0.28, 92.0, 18.0, 26.0, 18.0,
        0.0);
  }

  /** Creates a layout without vertical alignments. The choices start at their top edge. */
  public VnUiLayoutSpec(
      double textBoxX, double textBoxY, double textBoxWidth, double textBoxHeight,
      double textBoxPadding,
      double nameBoxXOffset, double nameBoxYOffset, double nameBoxWidth, double nameBoxHeight,
      double nameTextXOffset, double nameTextBaselineOffset,
      double dialogueTextHorizontalPadding, double dialogueTextTopPadding,
      double dialogueTextRightPadding, double dialogueTextBottomPadding,
      double choiceXCenter, double choiceYStart, double choiceWidthFactor,
      double choiceHeight, double choiceGap, double choiceTextXPadding,
      boolean nameBoxAutoWidth,
      double nvlX, double nvlY, double nvlWidth, double nvlHeight,
      double nvlPadding, double nvlSpeakerWidth, double nvlEntryGap, int nvlMaxEntries,
      double bubbleWidthFactor, double bubbleMinHeight, double bubbleTextPadding,
      double bubbleYOffset, double bubbleTailSize
  ) {
    this(textBoxX, textBoxY, textBoxWidth, textBoxHeight, textBoxPadding,
        nameBoxXOffset, nameBoxYOffset, nameBoxWidth, nameBoxHeight,
        nameTextXOffset, nameTextBaselineOffset,
        0.0, 0.0, -1.0,
        dialogueTextHorizontalPadding, dialogueTextTopPadding,
        dialogueTextRightPadding, dialogueTextBottomPadding,
        choiceXCenter, choiceYStart, choiceWidthFactor,
        choiceHeight, choiceGap, choiceTextXPadding,
        0.0, 0.0, -1.0,
        nameBoxAutoWidth,
        nvlX, nvlY, nvlWidth, nvlHeight,
        nvlPadding, nvlSpeakerWidth, nvlEntryGap, nvlMaxEntries,
        bubbleWidthFactor, bubbleMinHeight, bubbleTextPadding, bubbleYOffset, bubbleTailSize,
        0.0);
  }

  /** Creates a layout without vertical alignments. */
  public VnUiLayoutSpec(
      double textBoxX, double textBoxY, double textBoxWidth, double textBoxHeight,
      double textBoxPadding,
      double nameBoxXOffset, double nameBoxYOffset, double nameBoxWidth, double nameBoxHeight,
      double nameTextXOffset, double nameTextBaselineOffset,
      double dialogueTextHorizontalPadding, double dialogueTextTopPadding,
      double dialogueTextRightPadding, double dialogueTextBottomPadding,
      double choiceXCenter, double choiceYStart, double choiceWidthFactor,
      double choiceHeight, double choiceGap, double choiceTextXPadding,
      boolean nameBoxAutoWidth,
      double nvlX, double nvlY, double nvlWidth, double nvlHeight,
      double nvlPadding, double nvlSpeakerWidth, double nvlEntryGap, int nvlMaxEntries,
      double bubbleWidthFactor, double bubbleMinHeight, double bubbleTextPadding,
      double bubbleYOffset, double bubbleTailSize, double choiceYAnchor
  ) {
    this(textBoxX, textBoxY, textBoxWidth, textBoxHeight, textBoxPadding,
        nameBoxXOffset, nameBoxYOffset, nameBoxWidth, nameBoxHeight,
        nameTextXOffset, nameTextBaselineOffset,
        0.0, 0.0, -1.0,
        dialogueTextHorizontalPadding, dialogueTextTopPadding,
        dialogueTextRightPadding, dialogueTextBottomPadding,
        choiceXCenter, choiceYStart, choiceWidthFactor,
        choiceHeight, choiceGap, choiceTextXPadding,
        0.0, 0.0, -1.0,
        nameBoxAutoWidth,
        nvlX, nvlY, nvlWidth, nvlHeight,
        nvlPadding, nvlSpeakerWidth, nvlEntryGap, nvlMaxEntries,
        bubbleWidthFactor, bubbleMinHeight, bubbleTextPadding, bubbleYOffset, bubbleTailSize,
        choiceYAnchor);
  }

  /** Creates a layout without vertical alignments. The NVL page and speech bubbles have their defaults. */
  public VnUiLayoutSpec(
      double textBoxX, double textBoxY, double textBoxWidth, double textBoxHeight,
      double textBoxPadding,
      double nameBoxXOffset, double nameBoxYOffset, double nameBoxWidth, double nameBoxHeight,
      double nameTextXOffset, double nameTextBaselineOffset,
      double dialogueTextHorizontalPadding, double dialogueTextTopPadding,
      double dialogueTextRightPadding, double dialogueTextBottomPadding,
      double choiceXCenter, double choiceYStart, double choiceWidthFactor,
      double choiceHeight, double choiceGap, double choiceTextXPadding,
      boolean nameBoxAutoWidth
  ) {
    this(textBoxX, textBoxY, textBoxWidth, textBoxHeight, textBoxPadding,
        nameBoxXOffset, nameBoxYOffset, nameBoxWidth, nameBoxHeight,
        nameTextXOffset, nameTextBaselineOffset,
        0.0, 0.0, -1.0,
        dialogueTextHorizontalPadding, dialogueTextTopPadding,
        dialogueTextRightPadding, dialogueTextBottomPadding,
        choiceXCenter, choiceYStart, choiceWidthFactor,
        choiceHeight, choiceGap, choiceTextXPadding,
        0.0, 0.0, -1.0,
        nameBoxAutoWidth);
  }

  /** Creates a layout with vertical alignments. The NVL page and speech bubbles have their defaults. */
  public VnUiLayoutSpec(
      double textBoxX, double textBoxY, double textBoxWidth, double textBoxHeight,
      double textBoxPadding,
      double nameBoxXOffset, double nameBoxYOffset, double nameBoxWidth, double nameBoxHeight,
      double nameTextXOffset, double nameTextBaselineOffset,
      double nameTextTopPadding, double nameTextBottomPadding, double nameTextYAlign,
      double dialogueTextHorizontalPadding, double dialogueTextTopPadding,
      double dialogueTextRightPadding, double dialogueTextBottomPadding,
      double choiceXCenter, double choiceYStart, double choiceWidthFactor,
      double choiceHeight, double choiceGap, double choiceTextXPadding,
      double choiceTextTopPadding, double choiceTextBottomPadding, double choiceTextYAlign,
      boolean nameBoxAutoWidth
  ) {
    this(textBoxX, textBoxY, textBoxWidth, textBoxHeight, textBoxPadding,
        nameBoxXOffset, nameBoxYOffset, nameBoxWidth, nameBoxHeight,
        nameTextXOffset, nameTextBaselineOffset,
        nameTextTopPadding, nameTextBottomPadding, nameTextYAlign,
        dialogueTextHorizontalPadding, dialogueTextTopPadding,
        dialogueTextRightPadding, dialogueTextBottomPadding,
        choiceXCenter, choiceYStart, choiceWidthFactor,
        choiceHeight, choiceGap, choiceTextXPadding,
        choiceTextTopPadding, choiceTextBottomPadding, choiceTextYAlign, nameBoxAutoWidth,
        0.08, 0.10, 0.84, 0.72, 24.0, 160.0, 18.0, 6,
        0.28, 92.0, 18.0, 26.0, 18.0,
        0.0);
  }

  /** Creates a layout whose choices start at their top edge. */
  public VnUiLayoutSpec(
      double textBoxX, double textBoxY, double textBoxWidth, double textBoxHeight,
      double textBoxPadding,
      double nameBoxXOffset, double nameBoxYOffset, double nameBoxWidth, double nameBoxHeight,
      double nameTextXOffset, double nameTextBaselineOffset,
      double nameTextTopPadding, double nameTextBottomPadding, double nameTextYAlign,
      double dialogueTextHorizontalPadding, double dialogueTextTopPadding,
      double dialogueTextRightPadding, double dialogueTextBottomPadding,
      double choiceXCenter, double choiceYStart, double choiceWidthFactor,
      double choiceHeight, double choiceGap, double choiceTextXPadding,
      double choiceTextTopPadding, double choiceTextBottomPadding, double choiceTextYAlign,
      boolean nameBoxAutoWidth,
      double nvlX, double nvlY, double nvlWidth, double nvlHeight,
      double nvlPadding, double nvlSpeakerWidth, double nvlEntryGap, int nvlMaxEntries,
      double bubbleWidthFactor, double bubbleMinHeight, double bubbleTextPadding,
      double bubbleYOffset, double bubbleTailSize
  ) {
    this(textBoxX, textBoxY, textBoxWidth, textBoxHeight, textBoxPadding,
        nameBoxXOffset, nameBoxYOffset, nameBoxWidth, nameBoxHeight,
        nameTextXOffset, nameTextBaselineOffset,
        nameTextTopPadding, nameTextBottomPadding, nameTextYAlign,
        dialogueTextHorizontalPadding, dialogueTextTopPadding,
        dialogueTextRightPadding, dialogueTextBottomPadding,
        choiceXCenter, choiceYStart, choiceWidthFactor,
        choiceHeight, choiceGap, choiceTextXPadding,
        choiceTextTopPadding, choiceTextBottomPadding, choiceTextYAlign, nameBoxAutoWidth,
        nvlX, nvlY, nvlWidth, nvlHeight,
        nvlPadding, nvlSpeakerWidth, nvlEntryGap, nvlMaxEntries,
        bubbleWidthFactor, bubbleMinHeight, bubbleTextPadding, bubbleYOffset, bubbleTailSize,
        0.0);
  }

  /**
   * Replaces values that aren't finite with defaults and limits the others to their ranges, so that the text
   * box stays on the screen.
   */
  public VnUiLayoutSpec {
    textBoxX = Scalars.clamp(sane(textBoxX, 0.0), 0.0, 1.0);
    textBoxY = Scalars.clamp(sane(textBoxY, 0.75), 0.0, 1.0);
    textBoxWidth = Scalars.clamp(sane(textBoxWidth, 1.0), 0.05, 1.0);
    textBoxHeight = Scalars.clamp(sane(textBoxHeight, 0.25), 0.05, 1.0);
    if (textBoxX + textBoxWidth > 1.0) textBoxWidth = Math.max(0.05, 1.0 - textBoxX);
    if (textBoxY + textBoxHeight > 1.0) textBoxHeight = Math.max(0.05, 1.0 - textBoxY);

    textBoxPadding = max(sane(textBoxPadding, 20.0), 0.0);
    nameBoxXOffset = sane(nameBoxXOffset, 20.0);
    nameBoxYOffset = sane(nameBoxYOffset, -40.0);
    nameBoxWidth = max(sane(nameBoxWidth, 200.0), 20.0);
    nameBoxHeight = max(sane(nameBoxHeight, 40.0), 12.0);
    nameTextXOffset = sane(nameTextXOffset, 10.0);
    nameTextBaselineOffset = sane(nameTextBaselineOffset, 25.0);
    nameTextTopPadding = max(sane(nameTextTopPadding, 0.0), 0.0);
    nameTextBottomPadding = max(sane(nameTextBottomPadding, 0.0), 0.0);
    nameTextYAlign = sane(nameTextYAlign, -1.0);
    if (nameTextYAlign >= 0.0) nameTextYAlign = Scalars.clamp(nameTextYAlign, 0.0, 1.0);
    else nameTextYAlign = -1.0;
    dialogueTextHorizontalPadding = max(sane(dialogueTextHorizontalPadding, 20.0), 0.0);
    dialogueTextTopPadding = sane(dialogueTextTopPadding, 40.0);
    dialogueTextRightPadding = max(sane(dialogueTextRightPadding, dialogueTextHorizontalPadding), 0.0);
    dialogueTextBottomPadding = max(sane(dialogueTextBottomPadding, 10.0), 0.0);

    choiceXCenter = Scalars.clamp(sane(choiceXCenter, 0.5), 0.0, 1.0);
    choiceYStart = sane(choiceYStart, -1.0);
    if (choiceYStart >= 0.0) choiceYStart = Scalars.clamp(choiceYStart, 0.0, 1.0);
    else choiceYStart = -1.0; // negative means "auto-center"
    choiceWidthFactor = Scalars.clamp(sane(choiceWidthFactor, 0.6), 0.1, 1.0);
    choiceHeight = max(sane(choiceHeight, 50.0), 14.0);
    choiceGap = max(sane(choiceGap, 10.0), 0.0);
    choiceTextXPadding = max(sane(choiceTextXPadding, 20.0), 0.0);
    choiceTextTopPadding = max(sane(choiceTextTopPadding, 0.0), 0.0);
    choiceTextBottomPadding = max(sane(choiceTextBottomPadding, 0.0), 0.0);
    choiceTextYAlign = sane(choiceTextYAlign, -1.0);
    if (choiceTextYAlign >= 0.0) choiceTextYAlign = Scalars.clamp(choiceTextYAlign, 0.0, 1.0);
    else choiceTextYAlign = -1.0;
    nvlX = Scalars.clamp(sane(nvlX, 0.08), 0.0, 1.0);
    nvlY = Scalars.clamp(sane(nvlY, 0.10), 0.0, 1.0);
    nvlWidth = Scalars.clamp(sane(nvlWidth, 0.84), 0.1, 1.0);
    nvlHeight = Scalars.clamp(sane(nvlHeight, 0.72), 0.1, 1.0);
    if (nvlX + nvlWidth > 1.0) nvlWidth = Math.max(0.1, 1.0 - nvlX);
    if (nvlY + nvlHeight > 1.0) nvlHeight = Math.max(0.1, 1.0 - nvlY);
    nvlPadding = max(sane(nvlPadding, 24.0), 0.0);
    nvlSpeakerWidth = max(sane(nvlSpeakerWidth, 160.0), 40.0);
    nvlEntryGap = max(sane(nvlEntryGap, 18.0), 0.0);
    if (nvlMaxEntries <= 0) nvlMaxEntries = 6;
    bubbleWidthFactor = Scalars.clamp(sane(bubbleWidthFactor, 0.28), 0.1, 0.8);
    bubbleMinHeight = max(sane(bubbleMinHeight, 92.0), 32.0);
    bubbleTextPadding = max(sane(bubbleTextPadding, 18.0), 4.0);
    bubbleYOffset = sane(bubbleYOffset, 26.0);
    bubbleTailSize = Scalars.clamp(sane(bubbleTailSize, 18.0), 4.0, 64.0);
    choiceYAnchor = Scalars.clamp(sane(choiceYAnchor, 0.0), 0.0, 1.0);
  }

  /** Returns the layout used by games that don't set their own. */
  public static VnUiLayoutSpec defaults() {
    return new VnUiLayoutSpec(
        0.0,
        0.75,
        1.0,
        0.25,
        20.0,
        20.0,
        -40.0,
        200.0,
        40.0,
        10.0,
        25.0,
        0.0,
        0.0,
        -1.0,
        20.0,
        40.0,
        20.0,
        10.0,
        0.5,
        -1.0,
        0.6,
        50.0,
        10.0,
        20.0,
        0.0,
        0.0,
        -1.0,
        false,
        0.08,
        0.10,
        0.84,
        0.72,
        24.0,
        160.0,
        18.0,
        6,
        0.28,
        92.0,
        18.0,
        26.0,
        18.0,
        0.0
    );
  }

  /** Returns the value, or the default if it is infinite or not a number. */
  private static double sane(double v, double def) {
    if (Double.isNaN(v) || Double.isInfinite(v)) return def;
    return v;
  }

  /** Returns the value, but at least the minimum. */
  private static double max(double v, double min) {
    return v < min ? min : v;
  }
}
