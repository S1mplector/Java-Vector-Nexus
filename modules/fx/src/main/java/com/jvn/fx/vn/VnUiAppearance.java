package com.jvn.fx.vn;

import static com.jvn.fx.vn.VnBoundsPolygons.parseBoundsPoints;
import static com.jvn.fx.vn.VnColors.parseColor;
import static com.jvn.fx.vn.VnStyledText.fontWeightOf;

import java.io.File;
import java.util.List;
import java.util.function.Function;

import com.jvn.core.accessibility.AccessibilityThemeLoader;
import com.jvn.core.math.Scalars;
import com.jvn.core.text.TextValues;
import com.jvn.core.ui.BoundsPointCodec;
import com.jvn.core.vn.ui.VnUiStyleSpec;
import com.jvn.fx.menu.MenuTheme;
import com.jvn.fx.ui.ProjectFontResolver;

import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/**
 * Fonts, colours and images for dialogue and choices, worked out from the project's UI style, the menu theme and
 * the player's accessibility settings. Create a new one when any of those change.
 */
final class VnUiAppearance {
  static final String DEFAULT_FONT_FAMILY = "SansSerif";
  static final int DEFAULT_NAME_FONT_SIZE = 18;
  static final int DEFAULT_DIALOGUE_FONT_SIZE = 22;
  static final int DEFAULT_CHOICE_FONT_SIZE = 20;
  static final Color TEXTBOX_COLOR = Color.rgb(12, 18, 32, 0.88);
  static final Color NAME_BOX_COLOR = Color.rgb(20, 32, 56, 0.56);
  static final Color TEXT_COLOR = Color.web("#E8EDF6");
  static final Color CHOICE_BG_COLOR = Color.web("#1A2640D8");
  static final Color CHOICE_HOVER_COLOR = Color.web("#243358E8");
  static final Color CHOICE_DISABLED_COLOR = Color.web("#121826A0");
  static final Color TEXT_COLOR_DISABLED = Color.web("#6878A0");
  static final Color CHOICE_DISABLED_BORDER_COLOR = Color.web("#28345060");
  static final double DEFAULT_CHARACTER_HEIGHT_FACTOR = 0.85;
  static final double DEFAULT_CHARACTER_BASELINE_Y = 1.0;

  private final File projectRoot;
  /** The menu theme's font, used when a story asks for the built-in dialogue style. */
  final String interfaceFontFamily;
  final boolean glass;
  Font nameFont;
  Font dialogueFont;
  Font choiceFont;
  Image choiceButtonImage;
  Image choiceButtonHoverImage;
  Image choiceButtonSelectedImage;
  Image choiceButtonDisabledImage;
  Image textBoxImage;
  Image narrationTextBoxImage;
  Image nameBoxImage;
  Image nvlPanelImage;
  Image bubbleImage;
  Image continueIndicatorImage;
  Color textBoxFillColor;
  Color nameBoxFillColor;
  Color nameTextFillColor;
  Color dialogueTextFillColor;
  Color nvlPanelFillColor;
  Color nvlSpeakerTextFillColor;
  Color nvlTextFillColor;
  Color bubbleFillColor;
  Color bubbleBorderFillColor;
  Color bubbleSpeakerTextFillColor;
  Color bubbleTextFillColor;
  double textBoxAssetOverlayOpacity;
  double nameBoxRenderOpacity;
  double nvlPanelOpacity;
  double bubbleOpacity;
  Color choiceBgColor;
  Color choiceHoverColor;
  Color choiceSelectedColor;
  Color choiceDisabledColor;
  Color choiceTextColor;
  Color choiceHoverTextColor;
  Color choiceSelectedTextColor;
  Color choiceDisabledTextColor;
  Color choiceBorderColor;
  Color choiceHoverBorderColor;
  Color choiceSelectedBorderColor;
  Color choiceDisabledBorderColor;
  double choiceCornerRadius;
  double choiceBorderWidth;
  double choiceTextBaselineOffset;
  double bubbleCornerRadius;
  double bubbleBorderWidth;
  double nameTextXAlign;
  double dialogueTextXAlign;
  double choiceTextXAlign;
  List<BoundsPointCodec.Point> textBoxBoundsPolygon;
  List<BoundsPointCodec.Point> nameBoxBoundsPolygon;
  List<BoundsPointCodec.Point> dialogueTextBoundsPolygon;
  List<BoundsPointCodec.Point> choiceButtonBoundsPolygon;
  double characterHeightFactor;
  double characterBaselineY;

  VnUiAppearance(VnUiStyleSpec resolved, MenuTheme menuTheme, AccessibilityThemeLoader accessibilityTheme,
                 double fontScale, File projectRoot, Function<String, Image> loadImage) {
    this.projectRoot = projectRoot;
    this.interfaceFontFamily = menuTheme.interfaceFontFamily(DEFAULT_FONT_FAMILY);
    boolean themed = accessibilityTheme != null && accessibilityTheme.isActive();
    this.glass = menuTheme.usesAeroGlass() && !themed;
    textBoxImage = loadImage.apply(resolved.textBoxAssetPath());
    narrationTextBoxImage = loadImage.apply(resolved.textBoxNarrationAssetPath());
    nameBoxImage = loadImage.apply(resolved.nameBoxAssetPath());
    nvlPanelImage = loadImage.apply(resolved.nvlPanelAssetPath());
    bubbleImage = loadImage.apply(resolved.bubbleAssetPath());
    continueIndicatorImage = loadImage.apply("assets/ui/dialogue/ctc_marker.png");
    textBoxFillColor = parseColor(resolved.textBoxColor(), TEXTBOX_COLOR);
    nameBoxFillColor = parseColor(resolved.nameBoxColor(), NAME_BOX_COLOR);
    nameTextFillColor = parseColor(resolved.nameTextColor(), Color.web("#FFD78A"));
    dialogueTextFillColor = parseColor(resolved.dialogueTextColor(), TEXT_COLOR);
    nvlPanelFillColor = parseColor(resolved.nvlPanelColor(), Color.web("#08111acc"));
    nvlSpeakerTextFillColor = parseColor(resolved.nvlSpeakerTextColor(), Color.web("#F7D89A"));
    nvlTextFillColor = parseColor(resolved.nvlTextColor(), dialogueTextFillColor);
    bubbleFillColor = parseColor(resolved.bubbleColor(), Color.web("#152238ee"));
    bubbleBorderFillColor = parseColor(resolved.bubbleBorderColor(), Color.web("#A9BCD9"));
    bubbleSpeakerTextFillColor = parseColor(resolved.bubbleSpeakerTextColor(), Color.web("#FFD78A"));
    bubbleTextFillColor = parseColor(resolved.bubbleTextColor(), dialogueTextFillColor);
    textBoxAssetOverlayOpacity = Scalars.clampFinite(
        resolved.textBoxOpacity() == null ? 0.88 : resolved.textBoxOpacity(),
        0.0,
        1.0
    );
    nvlPanelOpacity = Scalars.clampFinite(
        resolved.nvlPanelOpacity() == null ? 0.84 : resolved.nvlPanelOpacity(),
        0.0,
        1.0
    );
    bubbleOpacity = Scalars.clampFinite(
        resolved.bubbleOpacity() == null ? 0.96 : resolved.bubbleOpacity(),
        0.0,
        1.0
    );
    textBoxBoundsPolygon = parseBoundsPoints(resolved.textBoxBoundsPoints());
    nameBoxBoundsPolygon = parseBoundsPoints(resolved.nameBoxBoundsPoints());
    dialogueTextBoundsPolygon = parseBoundsPoints(resolved.dialogueTextBoundsPoints());
    choiceButtonImage = loadImage.apply(resolved.choiceButtonAssetPath());
    choiceButtonHoverImage = loadImage.apply(TextValues.firstNonBlank(
        resolved.choiceButtonHoverAssetPath(),
        resolved.choiceButtonSelectedAssetPath()));
    choiceButtonSelectedImage = loadImage.apply(TextValues.firstNonBlank(
        resolved.choiceButtonSelectedAssetPath(),
        resolved.choiceButtonHoverAssetPath()));
    choiceButtonDisabledImage = loadImage.apply(resolved.choiceButtonDisabledAssetPath());
    choiceButtonBoundsPolygon = parseBoundsPoints(resolved.choiceButtonBoundsPoints());

    choiceBgColor = parseColor(resolved.choiceBackgroundColor(), CHOICE_BG_COLOR);
    choiceHoverColor = parseColor(
        TextValues.firstNonBlank(resolved.choiceHoverColor(), resolved.choiceSelectedColor()),
        CHOICE_HOVER_COLOR
    );
    choiceSelectedColor = parseColor(resolved.choiceSelectedColor(), choiceHoverColor);
    choiceDisabledColor = parseColor(resolved.choiceDisabledColor(), CHOICE_DISABLED_COLOR);

    choiceTextColor = parseColor(resolved.choiceTextColor(), TEXT_COLOR);
    choiceHoverTextColor = parseColor(
        TextValues.firstNonBlank(resolved.choiceHoverTextColor(), resolved.choiceSelectedTextColor()),
        choiceTextColor
    );
    choiceSelectedTextColor = parseColor(resolved.choiceSelectedTextColor(), choiceHoverTextColor);
    choiceDisabledTextColor = parseColor(resolved.choiceDisabledTextColor(), TEXT_COLOR_DISABLED);

    choiceBorderColor = parseColor(resolved.choiceBorderColor(), TEXT_COLOR);
    choiceHoverBorderColor = parseColor(
        TextValues.firstNonBlank(resolved.choiceHoverBorderColor(), resolved.choiceSelectedBorderColor()),
        choiceBorderColor
    );
    choiceSelectedBorderColor = parseColor(resolved.choiceSelectedBorderColor(), choiceHoverBorderColor);
    choiceDisabledBorderColor = parseColor(resolved.choiceDisabledBorderColor(), CHOICE_DISABLED_BORDER_COLOR);

    choiceBorderWidth = Scalars.clampFinite(resolved.choiceBorderWidth(), 0.0, 12.0);
    choiceCornerRadius = Scalars.clampFinite(resolved.choiceCornerRadius(), 0.0, 96.0);
    choiceTextBaselineOffset = Scalars.clampFinite(resolved.choiceTextBaselineOffset(), -120.0, 120.0);
    bubbleCornerRadius = Scalars.clampFinite(resolved.bubbleCornerRadius(), 0.0, 96.0);
    bubbleBorderWidth = Scalars.clampFinite(resolved.bubbleBorderWidth(), 0.0, 12.0);
    nameTextXAlign = Scalars.clampFinite(resolved.nameTextXAlign() == null ? 0.0 : resolved.nameTextXAlign(), 0.0, 1.0);
    dialogueTextXAlign = Scalars.clampFinite(resolved.dialogueTextXAlign() == null ? 0.0 : resolved.dialogueTextXAlign(), 0.0, 1.0);
    choiceTextXAlign = Scalars.clampFinite(resolved.choiceTextXAlign() == null ? 0.0 : resolved.choiceTextXAlign(), 0.0, 1.0);

    // Apply font settings from style spec (font weight from spec, with sensible defaults)
    String nameFontFamily = menuTheme.interfaceFontFamily(TextValues.firstNonBlank(resolved.nameTextFontFamily(), DEFAULT_FONT_FAMILY));
    int nameFontSize = resolved.nameTextFontSize() != null ? resolved.nameTextFontSize() : DEFAULT_NAME_FONT_SIZE;
    FontWeight nameFontWeight = parseFontWeight(resolved.nameTextFontWeight(), FontWeight.BOLD);
    this.nameFont = ProjectFontResolver.resolve(projectRoot, nameFontFamily, nameFontWeight, nameFontSize, DEFAULT_FONT_FAMILY);

    String dialogueFontFamily = menuTheme.interfaceFontFamily(TextValues.firstNonBlank(resolved.dialogueTextFontFamily(), DEFAULT_FONT_FAMILY));
    int dialogueFontSize = resolved.dialogueTextFontSize() != null ? resolved.dialogueTextFontSize() : DEFAULT_DIALOGUE_FONT_SIZE;
    FontWeight dialogueFontWeight = parseFontWeight(resolved.dialogueTextFontWeight(), FontWeight.NORMAL);
    this.dialogueFont = ProjectFontResolver.resolve(projectRoot, dialogueFontFamily, dialogueFontWeight, dialogueFontSize, DEFAULT_FONT_FAMILY);

    String choiceFontFamily = menuTheme.interfaceFontFamily(TextValues.firstNonBlank(resolved.choiceFontFamily(), DEFAULT_FONT_FAMILY));
    int choiceFontSize = resolved.choiceFontSize() != null ? resolved.choiceFontSize() : DEFAULT_CHOICE_FONT_SIZE;
    FontWeight choiceFontWeightVal = parseFontWeight(resolved.choiceFontWeight(), FontWeight.NORMAL);
    this.choiceFont = ProjectFontResolver.resolve(projectRoot, choiceFontFamily, choiceFontWeightVal, choiceFontSize, DEFAULT_FONT_FAMILY);

    // Name box opacity
    this.nameBoxRenderOpacity = Scalars.clampFinite(
        resolved.nameBoxOpacity() == null ? 1.0 : resolved.nameBoxOpacity(),
        0.0, 1.0
    );

    // Character framing: lets projects opt into waist-up portraits.
    this.characterHeightFactor = Scalars.clampFinite(
        resolved.characterHeightFactor() == null ? DEFAULT_CHARACTER_HEIGHT_FACTOR : resolved.characterHeightFactor(),
        0.1, 3.0
    );
    this.characterBaselineY = Scalars.clampFinite(
        resolved.characterBaselineY() == null ? DEFAULT_CHARACTER_BASELINE_Y : resolved.characterBaselineY(),
        -0.5, 2.0
    );

    // Apply accessibility theme overrides on top of the resolved style.
    if (themed) {
      applyAccessibilityThemeOverrides(accessibilityTheme);
    }
    applyFontScale(fontScale);
  }

  private void applyFontScale(double scale) {
    if (Math.abs(scale - 1.0) < 0.0001) return;
    nameFont = Font.font(nameFont.getFamily(), fontWeightOf(nameFont, FontWeight.BOLD),
        nameFont.getSize() * scale);
    dialogueFont = Font.font(dialogueFont.getFamily(), fontWeightOf(dialogueFont, FontWeight.NORMAL),
        dialogueFont.getSize() * scale);
    choiceFont = Font.font(choiceFont.getFamily(), fontWeightOf(choiceFont, FontWeight.NORMAL),
        choiceFont.getSize() * scale);
  }

  private void applyAccessibilityThemeOverrides(AccessibilityThemeLoader theme) {
    // Colours
    dialogueTextFillColor  = parseColor(theme.dialogueTextColor(null),  dialogueTextFillColor);
    textBoxFillColor       = parseColor(theme.dialogueTextboxColor(null), textBoxFillColor);
    textBoxAssetOverlayOpacity = theme.dialogueTextboxOpacity(textBoxAssetOverlayOpacity);
    nameBoxFillColor       = parseColor(theme.nameBoxColor(null),        nameBoxFillColor);
    nameBoxRenderOpacity   = theme.nameBoxOpacity(nameBoxRenderOpacity);
    nameTextFillColor      = parseColor(theme.nameTextColor(null),       nameTextFillColor);
    choiceBgColor          = parseColor(theme.choiceBackgroundColor(null), choiceBgColor);
    choiceTextColor        = parseColor(theme.choiceTextColor(null),     choiceTextColor);
    choiceHoverColor       = parseColor(theme.choiceHoverColor(null),    choiceHoverColor);
    choiceHoverTextColor   = parseColor(theme.choiceHoverTextColor(null), choiceHoverTextColor);
    choiceSelectedColor    = parseColor(theme.choiceSelectedColor(null), choiceSelectedColor);
    choiceSelectedTextColor = parseColor(theme.choiceSelectedTextColor(null), choiceSelectedTextColor);
    choiceBorderColor      = parseColor(theme.choiceBorderColor(null),   choiceBorderColor);
    choiceHoverBorderColor = parseColor(theme.choiceHoverBorderColor(null), choiceHoverBorderColor);
    choiceSelectedBorderColor = parseColor(theme.choiceSelectedBorderColor(null), choiceSelectedBorderColor);
    choiceBorderWidth      = theme.choiceBorderWidth(choiceBorderWidth);
    choiceCornerRadius     = theme.choiceCornerRadius(choiceCornerRadius);
    nvlPanelFillColor      = parseColor(theme.nvlPanelColor(null),       nvlPanelFillColor);
    nvlPanelOpacity        = theme.nvlPanelOpacity(nvlPanelOpacity);
    nvlTextFillColor       = parseColor(theme.nvlTextColor(null),        nvlTextFillColor);
    nvlSpeakerTextFillColor = parseColor(theme.nvlSpeakerTextColor(null), nvlSpeakerTextFillColor);
    bubbleFillColor        = parseColor(theme.bubbleColor(null),         bubbleFillColor);
    bubbleOpacity          = theme.bubbleOpacity(bubbleOpacity);
    bubbleTextFillColor    = parseColor(theme.bubbleTextColor(null),     bubbleTextFillColor);
    bubbleSpeakerTextFillColor = parseColor(theme.bubbleSpeakerTextColor(null), bubbleSpeakerTextFillColor);
    bubbleBorderFillColor  = parseColor(theme.bubbleBorderColor(null),   bubbleBorderFillColor);
    bubbleBorderWidth      = theme.bubbleBorderWidth(bubbleBorderWidth);

    // Fonts — override family/weight if theme specifies them
    String themeNameFamily = theme.nameTextFontFamily(null);
    if (themeNameFamily != null) {
      FontWeight w = parseFontWeight(theme.nameTextFontWeight(null), FontWeight.BOLD);
      int sz = (int) nameFont.getSize();
      this.nameFont = ProjectFontResolver.resolve(projectRoot, themeNameFamily, w, sz, DEFAULT_FONT_FAMILY);
    }
    String themeDialogueFamily = theme.dialogueTextFontFamily(null);
    if (themeDialogueFamily != null) {
      FontWeight w = parseFontWeight(theme.dialogueTextFontWeight(null), FontWeight.NORMAL);
      int sz = (int) dialogueFont.getSize();
      this.dialogueFont = ProjectFontResolver.resolve(projectRoot, themeDialogueFamily, w, sz, DEFAULT_FONT_FAMILY);
    }
    String themeChoiceFamily = theme.choiceFontFamily(null);
    if (themeChoiceFamily != null) {
      FontWeight w = parseFontWeight(theme.choiceFontWeight(null), FontWeight.NORMAL);
      int sz = (int) choiceFont.getSize();
      this.choiceFont = ProjectFontResolver.resolve(projectRoot, themeChoiceFamily, w, sz, DEFAULT_FONT_FAMILY);
    }
  }

  private static FontWeight parseFontWeight(String raw, FontWeight def) {
    if (raw == null || raw.isBlank()) return def;
    try {
      return FontWeight.valueOf(raw.trim().toUpperCase());
    } catch (Exception ignored) {
            // reason: non-critical operation; exception swallowed to prevent crash propagation
      return def;
    }
  }
}
