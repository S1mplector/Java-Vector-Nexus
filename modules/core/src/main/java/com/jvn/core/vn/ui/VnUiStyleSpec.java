package com.jvn.core.vn.ui;

import com.jvn.core.math.Scalars;
import com.jvn.core.text.TextValues;

/**
 * How the parts of the story's interface look: images, colors, fonts and borders. {@link VnUiLayoutSpec} holds
 * where they are.
 *
 * <p>Apart from the few plain numbers, every value may be {@code null}, which leaves it to the engine's default
 * or, for a state such as hover, to a related value. Colors are hexadecimal texts such as {@code #0C1220E0}
 * with the opacity last; they aren't checked here. Horizontal alignments range from 0 for left through 1 for
 * right. Outlines are written as {@code x,y;x,y} in fractions of the part they belong to.
 *
 * @param textBoxAssetPath image of the text box
 * @param textBoxNarrationAssetPath image of the text box for lines without a speaker; without it,
 *     {@code textBoxAssetPath} is used
 * @param textBoxColor color of the text box
 * @param textBoxOpacity opacity of the text box, 0 through 1
 * @param textBoxBoundsPoints outline to which the image of the text box is cut
 * @param nameBoxAssetPath image of the box with the speaker's name
 * @param nameBoxColor color of the name box
 * @param nameTextColor color of the name
 * @param nameTextFontFamily font of the name
 * @param nameTextFontSize font size of the name
 * @param nameTextFontWeight font weight of the name, such as {@code BOLD}
 * @param nameTextXAlign horizontal alignment of the name
 * @param nameBoxBoundsPoints outline to which the name box is cut
 * @param nameBoxOpacity opacity of the name box, 0 through 1
 * @param dialogueTextColor color of the dialogue
 * @param dialogueTextFontFamily font of the dialogue
 * @param dialogueTextFontSize font size of the dialogue
 * @param dialogueTextFontWeight font weight of the dialogue
 * @param dialogueTextXAlign horizontal alignment of the dialogue
 * @param dialogueTextBoundsPoints outline to which the area of the dialogue text is cut
 * @param choiceButtonAssetPath image of a choice
 * @param choiceButtonHoverAssetPath image of a choice under the mouse
 * @param choiceButtonSelectedAssetPath image of the selected choice
 * @param choiceButtonDisabledAssetPath image of a choice that isn't available
 * @param choiceButtonBoundsPoints outline to which a choice is cut and within which it can be clicked
 * @param choiceBackgroundColor color of a choice
 * @param choiceHoverColor color of a choice under the mouse
 * @param choiceSelectedColor color of the selected choice; without it, the one for hover is used
 * @param choiceDisabledColor color of a choice that isn't available
 * @param choiceTextColor text color of a choice
 * @param choiceHoverTextColor text color of a choice under the mouse
 * @param choiceSelectedTextColor text color of the selected choice; without it, the one for hover is used
 * @param choiceDisabledTextColor text color of a choice that isn't available
 * @param choiceBorderColor border color of a choice
 * @param choiceHoverBorderColor border color of a choice under the mouse
 * @param choiceSelectedBorderColor border color of the selected choice
 * @param choiceDisabledBorderColor border color of a choice that isn't available
 * @param choiceCornerRadius corner radius of a choice in pixels, 0 through 96
 * @param choiceBorderWidth border width of a choice in pixels, 0 through 12
 * @param choiceTextBaselineOffset distance of a choice's baseline below its middle in pixels, used without a
 *     vertical alignment in the layout
 * @param choiceTextXAlign horizontal alignment of a choice's text
 * @param choiceFontFamily font of the choices
 * @param choiceFontSize font size of the choices
 * @param choiceFontWeight font weight of the choices
 * @param characterHeightFactor height of a character as a fraction of the scene's height, 0.1 through 3
 * @param characterBaselineY where the feet of a character are as a fraction of the scene's height, -0.5 through
 *     2
 * @param nvlPanelAssetPath image of the NVL page
 * @param nvlPanelColor color of the NVL page
 * @param nvlPanelOpacity opacity of the NVL page, 0 through 1
 * @param nvlSpeakerTextColor color of the speakers' names on the NVL page
 * @param nvlTextColor color of the dialogue on the NVL page
 * @param bubbleAssetPath image of a speech bubble
 * @param bubbleColor color of a speech bubble
 * @param bubbleOpacity opacity of a speech bubble, 0 through 1
 * @param bubbleBorderColor border color of a speech bubble
 * @param bubbleSpeakerTextColor color of the speaker's name in a speech bubble
 * @param bubbleTextColor color of the dialogue in a speech bubble
 * @param bubbleCornerRadius corner radius of a speech bubble in pixels, 0 through 96
 * @param bubbleBorderWidth border width of a speech bubble in pixels, 0 through 12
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
  /**
   * Creates a style without a separate image for narration. The NVL page and speech bubbles have the engine's
   * colors.
   */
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

  /** Creates a style whose NVL page and speech bubbles have the engine's colors. */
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

  /** Creates a style without a separate image for narration. */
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

  /** Returns the value, or the fallback if it is infinite or not a number. */
  private static double sane(double value, double fallback) {
    if (Double.isNaN(value) || Double.isInfinite(value)) return fallback;
    return value;
  }
}
