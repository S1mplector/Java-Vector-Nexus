package com.jvn.core.vn.ui;

import com.jvn.core.math.Scalars;
import com.jvn.core.text.TextValues;

/**
 * Typed style settings for VN dialogue and choice UI.
 *
 * <p>Geometry remains in {@link VnUiLayoutSpec}; this record handles visual
 * skin properties (assets, colors, and border/text offsets).
 */
public record VnUiStyleSpec(
    // --- Textbox ---
    String textBoxAssetPath,
    String textBoxNarrationAssetPath,
    String textBoxColor,
    Double textBoxOpacity,
    String textBoxBoundsPoints,
    // --- Name box ---
    String nameBoxAssetPath,
    String nameBoxColor,
    String nameTextColor,
    String nameTextFontFamily,
    Integer nameTextFontSize,
    String nameTextFontWeight,
    Double nameTextXAlign,
    String nameBoxBoundsPoints,
    Double nameBoxOpacity,
    // --- Dialogue text ---
    String dialogueTextColor,
    String dialogueTextFontFamily,
    Integer dialogueTextFontSize,
    String dialogueTextFontWeight,
    Double dialogueTextXAlign,
    String dialogueTextBoundsPoints,
    // --- Choice button assets ---
    String choiceButtonAssetPath,
    String choiceButtonHoverAssetPath,
    String choiceButtonSelectedAssetPath,
    String choiceButtonDisabledAssetPath,
    String choiceButtonBoundsPoints,
    // --- Choice colors ---
    String choiceBackgroundColor,
    String choiceHoverColor,
    String choiceSelectedColor,
    String choiceDisabledColor,
    String choiceTextColor,
    String choiceHoverTextColor,
    String choiceSelectedTextColor,
    String choiceDisabledTextColor,
    String choiceBorderColor,
    String choiceHoverBorderColor,
    String choiceSelectedBorderColor,
    String choiceDisabledBorderColor,
    // --- Choice geometry ---
    double choiceCornerRadius,
    double choiceBorderWidth,
    double choiceTextBaselineOffset,
    Double choiceTextXAlign,
    // --- Choice font ---
    String choiceFontFamily,
    Integer choiceFontSize,
    String choiceFontWeight,
    // --- Character framing ---
    Double characterHeightFactor,
    Double characterBaselineY,
    // --- NVL panel ---
    String nvlPanelAssetPath,
    String nvlPanelColor,
    Double nvlPanelOpacity,
    String nvlSpeakerTextColor,
    String nvlTextColor,
    // --- Bubble dialogue ---
    String bubbleAssetPath,
    String bubbleColor,
    Double bubbleOpacity,
    String bubbleBorderColor,
    String bubbleSpeakerTextColor,
    String bubbleTextColor,
    double bubbleCornerRadius,
    double bubbleBorderWidth
) {
  public VnUiStyleSpec(
      String textBoxAssetPath,
      String textBoxColor,
      Double textBoxOpacity,
      String textBoxBoundsPoints,
      String nameBoxAssetPath,
      String nameBoxColor,
      String nameTextColor,
      String nameTextFontFamily,
      Integer nameTextFontSize,
      String nameTextFontWeight,
      Double nameTextXAlign,
      String nameBoxBoundsPoints,
      Double nameBoxOpacity,
      String dialogueTextColor,
      String dialogueTextFontFamily,
      Integer dialogueTextFontSize,
      String dialogueTextFontWeight,
      Double dialogueTextXAlign,
      String dialogueTextBoundsPoints,
      String choiceButtonAssetPath,
      String choiceButtonHoverAssetPath,
      String choiceButtonSelectedAssetPath,
      String choiceButtonDisabledAssetPath,
      String choiceButtonBoundsPoints,
      String choiceBackgroundColor,
      String choiceHoverColor,
      String choiceSelectedColor,
      String choiceDisabledColor,
      String choiceTextColor,
      String choiceHoverTextColor,
      String choiceSelectedTextColor,
      String choiceDisabledTextColor,
      String choiceBorderColor,
      String choiceHoverBorderColor,
      String choiceSelectedBorderColor,
      String choiceDisabledBorderColor,
      double choiceCornerRadius,
      double choiceBorderWidth,
      double choiceTextBaselineOffset,
      Double choiceTextXAlign,
      String choiceFontFamily,
      Integer choiceFontSize,
      String choiceFontWeight,
      Double characterHeightFactor,
      Double characterBaselineY
  ) {
    this(
        textBoxAssetPath, null, textBoxColor, textBoxOpacity, textBoxBoundsPoints,
        nameBoxAssetPath, nameBoxColor, nameTextColor, nameTextFontFamily,
        nameTextFontSize, nameTextFontWeight, nameTextXAlign, nameBoxBoundsPoints,
        nameBoxOpacity, dialogueTextColor, dialogueTextFontFamily, dialogueTextFontSize,
        dialogueTextFontWeight, dialogueTextXAlign, dialogueTextBoundsPoints,
        choiceButtonAssetPath, choiceButtonHoverAssetPath, choiceButtonSelectedAssetPath,
        choiceButtonDisabledAssetPath, choiceButtonBoundsPoints, choiceBackgroundColor,
        choiceHoverColor, choiceSelectedColor, choiceDisabledColor, choiceTextColor,
        choiceHoverTextColor, choiceSelectedTextColor, choiceDisabledTextColor,
        choiceBorderColor, choiceHoverBorderColor, choiceSelectedBorderColor,
        choiceDisabledBorderColor, choiceCornerRadius, choiceBorderWidth,
        choiceTextBaselineOffset, choiceTextXAlign, choiceFontFamily, choiceFontSize,
        choiceFontWeight, characterHeightFactor, characterBaselineY
    );
  }

  public VnUiStyleSpec(
      String textBoxAssetPath,
      String textBoxNarrationAssetPath,
      String textBoxColor,
      Double textBoxOpacity,
      String textBoxBoundsPoints,
      String nameBoxAssetPath,
      String nameBoxColor,
      String nameTextColor,
      String nameTextFontFamily,
      Integer nameTextFontSize,
      String nameTextFontWeight,
      Double nameTextXAlign,
      String nameBoxBoundsPoints,
      Double nameBoxOpacity,
      String dialogueTextColor,
      String dialogueTextFontFamily,
      Integer dialogueTextFontSize,
      String dialogueTextFontWeight,
      Double dialogueTextXAlign,
      String dialogueTextBoundsPoints,
      String choiceButtonAssetPath,
      String choiceButtonHoverAssetPath,
      String choiceButtonSelectedAssetPath,
      String choiceButtonDisabledAssetPath,
      String choiceButtonBoundsPoints,
      String choiceBackgroundColor,
      String choiceHoverColor,
      String choiceSelectedColor,
      String choiceDisabledColor,
      String choiceTextColor,
      String choiceHoverTextColor,
      String choiceSelectedTextColor,
      String choiceDisabledTextColor,
      String choiceBorderColor,
      String choiceHoverBorderColor,
      String choiceSelectedBorderColor,
      String choiceDisabledBorderColor,
      double choiceCornerRadius,
      double choiceBorderWidth,
      double choiceTextBaselineOffset,
      Double choiceTextXAlign,
      String choiceFontFamily,
      Integer choiceFontSize,
      String choiceFontWeight,
      Double characterHeightFactor,
      Double characterBaselineY
  ) {
    this(
        textBoxAssetPath, textBoxNarrationAssetPath, textBoxColor, textBoxOpacity, textBoxBoundsPoints,
        nameBoxAssetPath, nameBoxColor, nameTextColor, nameTextFontFamily,
        nameTextFontSize, nameTextFontWeight, nameTextXAlign, nameBoxBoundsPoints,
        nameBoxOpacity, dialogueTextColor, dialogueTextFontFamily, dialogueTextFontSize,
        dialogueTextFontWeight, dialogueTextXAlign, dialogueTextBoundsPoints,
        choiceButtonAssetPath, choiceButtonHoverAssetPath, choiceButtonSelectedAssetPath,
        choiceButtonDisabledAssetPath, choiceButtonBoundsPoints, choiceBackgroundColor,
        choiceHoverColor, choiceSelectedColor, choiceDisabledColor, choiceTextColor,
        choiceHoverTextColor, choiceSelectedTextColor, choiceDisabledTextColor,
        choiceBorderColor, choiceHoverBorderColor, choiceSelectedBorderColor,
        choiceDisabledBorderColor, choiceCornerRadius, choiceBorderWidth,
        choiceTextBaselineOffset, choiceTextXAlign, choiceFontFamily, choiceFontSize,
        choiceFontWeight, characterHeightFactor, characterBaselineY,
        null, "#08111acc", 0.84, "#F7D89A", "#E8EDF6",
        null, "#152238ee", 0.96, "#A9BCD9", "#FFD78A", "#F1F5FF", 20.0, 2.0
    );
  }

  public VnUiStyleSpec(
      String textBoxAssetPath,
      String textBoxColor,
      Double textBoxOpacity,
      String textBoxBoundsPoints,
      String nameBoxAssetPath,
      String nameBoxColor,
      String nameTextColor,
      String nameTextFontFamily,
      Integer nameTextFontSize,
      String nameTextFontWeight,
      Double nameTextXAlign,
      String nameBoxBoundsPoints,
      Double nameBoxOpacity,
      String dialogueTextColor,
      String dialogueTextFontFamily,
      Integer dialogueTextFontSize,
      String dialogueTextFontWeight,
      Double dialogueTextXAlign,
      String dialogueTextBoundsPoints,
      String choiceButtonAssetPath,
      String choiceButtonHoverAssetPath,
      String choiceButtonSelectedAssetPath,
      String choiceButtonDisabledAssetPath,
      String choiceButtonBoundsPoints,
      String choiceBackgroundColor,
      String choiceHoverColor,
      String choiceSelectedColor,
      String choiceDisabledColor,
      String choiceTextColor,
      String choiceHoverTextColor,
      String choiceSelectedTextColor,
      String choiceDisabledTextColor,
      String choiceBorderColor,
      String choiceHoverBorderColor,
      String choiceSelectedBorderColor,
      String choiceDisabledBorderColor,
      double choiceCornerRadius,
      double choiceBorderWidth,
      double choiceTextBaselineOffset,
      Double choiceTextXAlign,
      String choiceFontFamily,
      Integer choiceFontSize,
      String choiceFontWeight,
      Double characterHeightFactor,
      Double characterBaselineY,
      String nvlPanelAssetPath,
      String nvlPanelColor,
      Double nvlPanelOpacity,
      String nvlSpeakerTextColor,
      String nvlTextColor,
      String bubbleAssetPath,
      String bubbleColor,
      Double bubbleOpacity,
      String bubbleBorderColor,
      String bubbleSpeakerTextColor,
      String bubbleTextColor,
      double bubbleCornerRadius,
      double bubbleBorderWidth
  ) {
    this(
        textBoxAssetPath, null, textBoxColor, textBoxOpacity, textBoxBoundsPoints,
        nameBoxAssetPath, nameBoxColor, nameTextColor, nameTextFontFamily,
        nameTextFontSize, nameTextFontWeight, nameTextXAlign, nameBoxBoundsPoints,
        nameBoxOpacity, dialogueTextColor, dialogueTextFontFamily, dialogueTextFontSize,
        dialogueTextFontWeight, dialogueTextXAlign, dialogueTextBoundsPoints,
        choiceButtonAssetPath, choiceButtonHoverAssetPath, choiceButtonSelectedAssetPath,
        choiceButtonDisabledAssetPath, choiceButtonBoundsPoints, choiceBackgroundColor,
        choiceHoverColor, choiceSelectedColor, choiceDisabledColor, choiceTextColor,
        choiceHoverTextColor, choiceSelectedTextColor, choiceDisabledTextColor,
        choiceBorderColor, choiceHoverBorderColor, choiceSelectedBorderColor,
        choiceDisabledBorderColor, choiceCornerRadius, choiceBorderWidth,
        choiceTextBaselineOffset, choiceTextXAlign, choiceFontFamily, choiceFontSize,
        choiceFontWeight, characterHeightFactor, characterBaselineY,
        nvlPanelAssetPath, nvlPanelColor, nvlPanelOpacity, nvlSpeakerTextColor, nvlTextColor,
        bubbleAssetPath, bubbleColor, bubbleOpacity, bubbleBorderColor, bubbleSpeakerTextColor,
        bubbleTextColor, bubbleCornerRadius, bubbleBorderWidth
    );
  }

  /**
   * Trims the texts and limits the numbers to their ranges. Blank texts and font sizes that aren't positive
   * become {@code null}, which means the engine's default.
   */
  public VnUiStyleSpec {
    textBoxAssetPath = TextValues.trimToNull(textBoxAssetPath);
    textBoxNarrationAssetPath = TextValues.trimToNull(textBoxNarrationAssetPath);
    textBoxColor = TextValues.trimToNull(textBoxColor);
    if (textBoxOpacity != null) textBoxOpacity = Scalars.clamp(textBoxOpacity, 0.0, 1.0);
    textBoxBoundsPoints = TextValues.trimToNull(textBoxBoundsPoints);
    nameBoxAssetPath = TextValues.trimToNull(nameBoxAssetPath);
    nameBoxColor = TextValues.trimToNull(nameBoxColor);
    nameTextColor = TextValues.trimToNull(nameTextColor);
    nameTextFontFamily = TextValues.trimToNull(nameTextFontFamily);
    if (nameTextFontSize != null && nameTextFontSize <= 0) nameTextFontSize = null;
    nameTextFontWeight = TextValues.trimToNull(nameTextFontWeight);
    if (nameTextXAlign != null) nameTextXAlign = Scalars.clamp(nameTextXAlign, 0.0, 1.0);
    nameBoxBoundsPoints = TextValues.trimToNull(nameBoxBoundsPoints);
    if (nameBoxOpacity != null) nameBoxOpacity = Scalars.clamp(nameBoxOpacity, 0.0, 1.0);
    dialogueTextColor = TextValues.trimToNull(dialogueTextColor);
    dialogueTextFontFamily = TextValues.trimToNull(dialogueTextFontFamily);
    if (dialogueTextFontSize != null && dialogueTextFontSize <= 0) dialogueTextFontSize = null;
    dialogueTextFontWeight = TextValues.trimToNull(dialogueTextFontWeight);
    if (dialogueTextXAlign != null) dialogueTextXAlign = Scalars.clamp(dialogueTextXAlign, 0.0, 1.0);
    dialogueTextBoundsPoints = TextValues.trimToNull(dialogueTextBoundsPoints);

    choiceButtonAssetPath = TextValues.trimToNull(choiceButtonAssetPath);
    choiceButtonHoverAssetPath = TextValues.trimToNull(choiceButtonHoverAssetPath);
    choiceButtonSelectedAssetPath = TextValues.trimToNull(choiceButtonSelectedAssetPath);
    choiceButtonDisabledAssetPath = TextValues.trimToNull(choiceButtonDisabledAssetPath);
    choiceButtonBoundsPoints = TextValues.trimToNull(choiceButtonBoundsPoints);

    choiceBackgroundColor = TextValues.trimToNull(choiceBackgroundColor);
    choiceHoverColor = TextValues.trimToNull(choiceHoverColor);
    choiceSelectedColor = TextValues.trimToNull(choiceSelectedColor);
    choiceDisabledColor = TextValues.trimToNull(choiceDisabledColor);

    choiceTextColor = TextValues.trimToNull(choiceTextColor);
    choiceHoverTextColor = TextValues.trimToNull(choiceHoverTextColor);
    choiceSelectedTextColor = TextValues.trimToNull(choiceSelectedTextColor);
    choiceDisabledTextColor = TextValues.trimToNull(choiceDisabledTextColor);

    choiceBorderColor = TextValues.trimToNull(choiceBorderColor);
    choiceHoverBorderColor = TextValues.trimToNull(choiceHoverBorderColor);
    choiceSelectedBorderColor = TextValues.trimToNull(choiceSelectedBorderColor);
    choiceDisabledBorderColor = TextValues.trimToNull(choiceDisabledBorderColor);

    choiceCornerRadius = Scalars.clamp(sane(choiceCornerRadius, 10.0), 0.0, 96.0);
    choiceBorderWidth = Scalars.clamp(sane(choiceBorderWidth, 2.0), 0.0, 12.0);
    choiceTextBaselineOffset = Scalars.clamp(sane(choiceTextBaselineOffset, 5.0), -120.0, 120.0);
    if (choiceTextXAlign != null) choiceTextXAlign = Scalars.clamp(choiceTextXAlign, 0.0, 1.0);
    choiceFontFamily = TextValues.trimToNull(choiceFontFamily);
    if (choiceFontSize != null && choiceFontSize <= 0) choiceFontSize = null;
    choiceFontWeight = TextValues.trimToNull(choiceFontWeight);
    if (characterHeightFactor != null) {
      characterHeightFactor = Scalars.clamp(characterHeightFactor, 0.1, 3.0);
    }
    if (characterBaselineY != null) {
      characterBaselineY = Scalars.clamp(characterBaselineY, -0.5, 2.0);
    }
    nvlPanelAssetPath = TextValues.trimToNull(nvlPanelAssetPath);
    nvlPanelColor = TextValues.trimToNull(nvlPanelColor);
    if (nvlPanelOpacity != null) nvlPanelOpacity = Scalars.clamp(nvlPanelOpacity, 0.0, 1.0);
    nvlSpeakerTextColor = TextValues.trimToNull(nvlSpeakerTextColor);
    nvlTextColor = TextValues.trimToNull(nvlTextColor);
    bubbleAssetPath = TextValues.trimToNull(bubbleAssetPath);
    bubbleColor = TextValues.trimToNull(bubbleColor);
    if (bubbleOpacity != null) bubbleOpacity = Scalars.clamp(bubbleOpacity, 0.0, 1.0);
    bubbleBorderColor = TextValues.trimToNull(bubbleBorderColor);
    bubbleSpeakerTextColor = TextValues.trimToNull(bubbleSpeakerTextColor);
    bubbleTextColor = TextValues.trimToNull(bubbleTextColor);
    bubbleCornerRadius = Scalars.clamp(sane(bubbleCornerRadius, 20.0), 0.0, 96.0);
    bubbleBorderWidth = Scalars.clamp(sane(bubbleBorderWidth, 2.0), 0.0, 12.0);
  }

  /** Returns the style used by games that don't set their own. */
  public static VnUiStyleSpec defaults() {
    return new VnUiStyleSpec(
        null, null, "#0C1220E0", 0.88, null,                 // textbox: dark navy, high opacity
        null, "#14203890", "#FFD78A", "SansSerif", 18, null, null, // name box: dark tint, warm gold text
        null, null,                                           // name box: no font weight override, no opacity
        "#E8EDF6", "SansSerif", 22, null, null, null,        // dialogue: near-white, clean, no font weight override
        null, null, null, null, null,                         // choice button assets + bounds
        "#1A2640D8", "#243358E8", null, "#121826A0",        // choice bg: dark blue tones; selected follows hover
        "#D4DCF0", "#F0F4FF", null, "#6878A0",              // choice text: light
        "#3A5080A0", "#5888CCA0", null, "#28345060",        // choice borders: blue accents
        8.0, 1.5, 4.0, null,                                 // corner radius, border, baseline
        "SansSerif", 20, null,                               // choice font + weight
        0.85, 1.0,                                           // character framing
        null, "#08111acc", 0.84, "#F7D89A", "#E8EDF6",
        null, "#152238ee", 0.96, "#A9BCD9", "#FFD78A", "#F1F5FF", 20.0, 2.0
    );
  }

  private static double sane(double value, double fallback) {
    if (Double.isNaN(value) || Double.isInfinite(value)) return fallback;
    return value;
  }
}
