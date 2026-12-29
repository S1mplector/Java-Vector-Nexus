package com.jvn.core.accessibility;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * The colors, fonts and sizes with which an accessibility theme overrides the look of dialogue, choices, the
 * NVL panel and speech bubbles. The story renderer in {@code fx} loads a theme and asks it for each value, with
 * its normal value as the fallback.
 *
 * <p>Themes are properties files in the engine's resources, {@code /com/jvn/core/ui/themes/<name>.properties}.
 * The built-in ones are {@code highcontrast} and {@code opendyslexic}. The theme {@code none} overrides
 * nothing.
 *
 * <p>An instance never changes after it was loaded.
 */
public final class AccessibilityThemeLoader {

  private static final Logger log = LoggerFactory.getLogger(AccessibilityThemeLoader.class);
  private static final String THEME_RESOURCE_BASE =
      "/com/jvn/core/ui/themes/";

  private final Properties props;
  private final String themeName;

  /**
   * Creates a theme from values that have been read.
   *
   * @param themeName name to report, {@code "none"} for a theme without values
   * @param props the values by key
   */
  private AccessibilityThemeLoader(String themeName, Properties props) {
    this.themeName = themeName;
    this.props = props;
  }

  /**
   * Load a theme by name. Returns a no-op instance for {@code "none"} or
   * unknown names.
   */
  public static AccessibilityThemeLoader load(String themeName) {
    if (themeName == null || themeName.isBlank() || "none".equalsIgnoreCase(themeName)) {
      return new AccessibilityThemeLoader("none", new Properties());
    }
    String resource = THEME_RESOURCE_BASE + themeName.toLowerCase(java.util.Locale.ROOT) + ".properties";
    try (InputStream in = AccessibilityThemeLoader.class.getResourceAsStream(resource)) {
      if (in == null) {
        log.warn("AccessibilityThemeLoader: theme resource not found: {}", resource);
        return new AccessibilityThemeLoader("none", new Properties());
      }
      Properties p = new Properties();
      p.load(in);
      log.debug("AccessibilityThemeLoader: loaded theme '{}'", themeName);
      return new AccessibilityThemeLoader(themeName, p);
    } catch (IOException e) {
      log.warn("AccessibilityThemeLoader: failed to load theme '{}': {}", themeName, e.getMessage());
      return new AccessibilityThemeLoader("none", new Properties());
    }
  }

  /** {@code true} if any overrides are active (i.e. theme is not {@code "none"}). */
  public boolean isActive() {
    return !props.isEmpty();
  }

  /** Returns the name of the theme. */
  public String getThemeName() { return themeName; }

  // ── Dialogue ────────────────────────────────────────────────────────────────

  /** Returns the color of dialogue text, or the fallback if the theme doesn't set it. */
  public String dialogueTextColor(String fallback)     { return get("dialogue.text.color", fallback); }
  /** Returns the color of the dialogue box, or the fallback if the theme doesn't set it. */
  public String dialogueTextboxColor(String fallback)  { return get("dialogue.textbox.color", fallback); }
  /** Returns the opacity of the dialogue box, or the fallback if the theme doesn't set it. */
  public Double dialogueTextboxOpacity(Double fallback){ return getDouble("dialogue.textbox.opacity", fallback); }
  /** Returns the font family of dialogue text, or the fallback if the theme doesn't set it. */
  public String dialogueTextFontFamily(String fallback){ return get("dialogue.text.font.family", fallback); }
  /** Returns the font weight of dialogue text, or the fallback if the theme doesn't set it. */
  public String dialogueTextFontWeight(String fallback){ return get("dialogue.text.font.weight", fallback); }

  // ── Name box ────────────────────────────────────────────────────────────────

  /** Returns the color of the box with the speaker's name, or the fallback if the theme doesn't set it. */
  public String nameBoxColor(String fallback)          { return get("name.box.color", fallback); }
  /** Returns the opacity of the box with the speaker's name, or the fallback if the theme doesn't set it. */
  public Double nameBoxOpacity(Double fallback)        { return getDouble("name.box.opacity", fallback); }
  /** Returns the color of the speaker's name, or the fallback if the theme doesn't set it. */
  public String nameTextColor(String fallback)         { return get("name.text.color", fallback); }
  /** Returns the font family of the speaker's name, or the fallback if the theme doesn't set it. */
  public String nameTextFontFamily(String fallback)    { return get("name.text.font.family", fallback); }
  /** Returns the font weight of the speaker's name, or the fallback if the theme doesn't set it. */
  public String nameTextFontWeight(String fallback)    { return get("name.text.font.weight", fallback); }

  // ── Choices ─────────────────────────────────────────────────────────────────

  /** Returns the background color of choices, or the fallback if the theme doesn't set it. */
  public String choiceBackgroundColor(String fallback) { return get("choice.background.color", fallback); }
  /** Returns the text color of choices, or the fallback if the theme doesn't set it. */
  public String choiceTextColor(String fallback)       { return get("choice.text.color", fallback); }
  /**
   * Returns the background color of the choice under the mouse, or the fallback if the theme doesn't set it.
   */
  public String choiceHoverColor(String fallback)      { return get("choice.hover.color", fallback); }
  /** Returns the text color of the choice under the mouse, or the fallback if the theme doesn't set it. */
  public String choiceHoverTextColor(String fallback)  { return get("choice.hover.text.color", fallback); }
  /** Returns the background color of the selected choice, or the fallback if the theme doesn't set it. */
  public String choiceSelectedColor(String fallback)   { return get("choice.selected.color", fallback); }
  /** Returns the text color of the selected choice, or the fallback if the theme doesn't set it. */
  public String choiceSelectedTextColor(String fallback){ return get("choice.selected.text.color", fallback); }
  /** Returns the border color of choices, or the fallback if the theme doesn't set it. */
  public String choiceBorderColor(String fallback)     { return get("choice.border.color", fallback); }
  /** Returns the border color of the choice under the mouse, or the fallback if the theme doesn't set it. */
  public String choiceHoverBorderColor(String fallback){ return get("choice.hover.border.color", fallback); }
  /** Returns the border color of the selected choice, or the fallback if the theme doesn't set it. */
  public String choiceSelectedBorderColor(String fallback){ return get("choice.selected.border.color", fallback); }
  /** Returns the border width of choices, or the fallback if the theme doesn't set it. */
  public Double choiceBorderWidth(Double fallback)     { return getDouble("choice.border.width", fallback); }
  /** Returns the corner radius of choices, or the fallback if the theme doesn't set it. */
  public Double choiceCornerRadius(Double fallback)    { return getDouble("choice.corner.radius", fallback); }
  /** Returns the font family of choices, or the fallback if the theme doesn't set it. */
  public String choiceFontFamily(String fallback)      { return get("choice.font.family", fallback); }
  /** Returns the font weight of choices, or the fallback if the theme doesn't set it. */
  public String choiceFontWeight(String fallback)      { return get("choice.font.weight", fallback); }

  // ── NVL ─────────────────────────────────────────────────────────────────────

  /** Returns the color of the NVL panel, or the fallback if the theme doesn't set it. */
  public String nvlPanelColor(String fallback)         { return get("nvl.panel.color", fallback); }
  /** Returns the opacity of the NVL panel, or the fallback if the theme doesn't set it. */
  public Double nvlPanelOpacity(Double fallback)       { return getDouble("nvl.panel.opacity", fallback); }
  /** Returns the text color on the NVL panel, or the fallback if the theme doesn't set it. */
  public String nvlTextColor(String fallback)          { return get("nvl.text.color", fallback); }
  /** Returns the color of speaker names on the NVL panel, or the fallback if the theme doesn't set it. */
  public String nvlSpeakerTextColor(String fallback)   { return get("nvl.speaker.text.color", fallback); }

  // ── Bubble ──────────────────────────────────────────────────────────────────

  /** Returns the color of speech bubbles, or the fallback if the theme doesn't set it. */
  public String bubbleColor(String fallback)           { return get("bubble.color", fallback); }
  /** Returns the opacity of speech bubbles, or the fallback if the theme doesn't set it. */
  public Double bubbleOpacity(Double fallback)         { return getDouble("bubble.opacity", fallback); }
  /** Returns the text color in speech bubbles, or the fallback if the theme doesn't set it. */
  public String bubbleTextColor(String fallback)       { return get("bubble.text.color", fallback); }
  /** Returns the color of speaker names in speech bubbles, or the fallback if the theme doesn't set it. */
  public String bubbleSpeakerTextColor(String fallback){ return get("bubble.speaker.text.color", fallback); }
  /** Returns the border color of speech bubbles, or the fallback if the theme doesn't set it. */
  public String bubbleBorderColor(String fallback)     { return get("bubble.border.color", fallback); }
  /** Returns the border width of speech bubbles, or the fallback if the theme doesn't set it. */
  public Double bubbleBorderWidth(Double fallback)     { return getDouble("bubble.border.width", fallback); }

  // ── Helpers ─────────────────────────────────────────────────────────────────

  /** Returns a text of the theme without surrounding spaces, or the fallback if it is missing or blank. */
  private String get(String key, String fallback) {
    String v = props.getProperty(key);
    return (v != null && !v.isBlank()) ? v.trim() : fallback;
  }

  /**
   * Returns a number of the theme. A missing, blank or malformed number gives the fallback, which may be
   * {@code null}.
   */
  private Double getDouble(String key, Double fallback) {
    String v = props.getProperty(key);
    if (v == null || v.isBlank()) return fallback;
    try {
      return Double.parseDouble(v.trim());
    } catch (NumberFormatException e) {
      log.trace("AccessibilityThemeLoader: bad double for '{}': {}", key, v);
      return fallback;
    }
  }
}
