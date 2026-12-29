package com.jvn.core.vn;

/**
 * What a player can set in the settings menu: how text appears, volumes, skipping, the window, accessibility
 * and key bindings. New objects have the defaults.
 *
 * <p>Setters limit their values to what the game can use, so a changed or damaged settings file can't break it.
 * Changes are only kept for the next start if {@link VnSettingsStore} saves them. When a setting is added,
 * {@link #copyFrom} and the store need it too.
 */
public class VnSettings {
  /** Milliseconds per character; 0 shows text at once. */
  private int textSpeed = 30; // ms per character; 0 means instant text
  private float bgmVolume = 0.7f;
  private float sfxVolume = 0.8f;
  private float voiceVolume = 1.0f;
  /** Milliseconds that auto-play waits after a line. */
  private long autoPlayDelay = 2000; // ms to wait before auto-advancing
  private boolean skipUnreadText = false;
  private boolean skipAfterChoices = false;
  private boolean clickRevealBeforeAdvance = true;
  /** Length of a physics step in milliseconds; 0 uses the frame time. */
  private long physicsFixedStepMs = 0; // 0 = variable
  private int physicsMaxSubSteps = 4;
  private double physicsDefaultFriction = 0.2;
  /** File with the player's key bindings, by default in the {@code .jvn} folder of the user's home. */
  private String inputProfilePath = System.getProperty("user.home") + "/.jvn/input-bindings.properties";
  /** Key bindings as text, in the format of {@code ActionBindingProfile}; empty if the player has set none. */
  private String inputProfileSerialized = ""; // serialized ActionBindingProfile (optional)
  private int displayWidth = 1920;
  private int displayHeight = 1080;
  private boolean autoFitResolution = false;
  /** Name of the accessibility theme: {@code none}, {@code highcontrast} or {@code opendyslexic}. */
  private String accessibilityTheme = "none";
  private boolean textToSpeechEnabled = false;
  private double uiFontScale = 1.0;

  /**
   * Returns the time per character in milliseconds, 0 through 200. 0 shows text at once, so a higher value is
   * slower.
   */
  public int getTextSpeed() { return textSpeed; }
  /** Sets the time per character in milliseconds, limited to 0 through 200. 0 shows text at once. */
  public void setTextSpeed(int speed) { this.textSpeed = Math.max(0, Math.min(speed, 200)); }

  /** Returns the music volume, 0 through 1. */
  public float getBgmVolume() { return bgmVolume; }
  /** Sets the music volume, 0 through 1. Values that aren't finite are ignored. */
  public void setBgmVolume(float volume) { if (Float.isFinite(volume)) this.bgmVolume = Math.max(0f, Math.min(volume, 1f)); }

  /** Returns the sound effect volume, 0 through 1. */
  public float getSfxVolume() { return sfxVolume; }
  /** Sets the sound effect volume, 0 through 1. Values that aren't finite are ignored. */
  public void setSfxVolume(float volume) { if (Float.isFinite(volume)) this.sfxVolume = Math.max(0f, Math.min(volume, 1f)); }

  /** Returns the voice volume, 0 through 1. */
  public float getVoiceVolume() { return voiceVolume; }
  /** Sets the voice volume, 0 through 1. Values that aren't finite are ignored. */
  public void setVoiceVolume(float volume) { if (Float.isFinite(volume)) this.voiceVolume = Math.max(0f, Math.min(volume, 1f)); }

  /** Returns how many milliseconds auto-play waits after a line that is fully shown. */
  public long getAutoPlayDelay() { return autoPlayDelay; }
  /** Sets how long auto-play waits after a line in milliseconds, at least 500. */
  public void setAutoPlayDelay(long delay) { this.autoPlayDelay = Math.max(500, delay); }

  /**
   * Returns whether skipping also passes over lines that the player hasn't read yet. By default, it only passes
   * over known ones.
   */
  public boolean isSkipUnreadText() { return skipUnreadText; }
  public void setSkipUnreadText(boolean skip) { this.skipUnreadText = skip; }

  /** Returns whether skipping goes on after a choice. By default, it ends at the choice. */
  public boolean isSkipAfterChoices() { return skipAfterChoices; }
  public void setSkipAfterChoices(boolean skip) { this.skipAfterChoices = skip; }

  /**
   * Returns whether the first click on a line that is still appearing only shows the rest of it, and the next
   * one goes on. Otherwise the first click goes on.
   */
  public boolean isClickRevealBeforeAdvance() { return clickRevealBeforeAdvance; }
  public void setClickRevealBeforeAdvance(boolean enabled) { this.clickRevealBeforeAdvance = enabled; }

  /** Returns the length of a physics step in milliseconds, or 0 to use the frame time. */
  public long getPhysicsFixedStepMs() { return physicsFixedStepMs; }
  /** Sets the length of a physics step in milliseconds. 0 or less uses the frame time. */
  public void setPhysicsFixedStepMs(long ms) { this.physicsFixedStepMs = Math.max(0, ms); }

  /** Returns how many physics steps one frame can take. This keeps a slow frame from causing more and more work. */
  public int getPhysicsMaxSubSteps() { return physicsMaxSubSteps; }
  /** Sets how many physics steps one frame can take, at least 1. */
  public void setPhysicsMaxSubSteps(int steps) { this.physicsMaxSubSteps = Math.max(1, steps); }

  /** Returns the friction for bodies that have none of their own, 0 through 1. */
  public double getPhysicsDefaultFriction() { return physicsDefaultFriction; }
  /**
   * Sets the friction for bodies that have none of their own, limited to 0 through 1. A value that isn't finite
   * means 0.
   */
  public void setPhysicsDefaultFriction(double friction) {
    if (Double.isNaN(friction) || Double.isInfinite(friction)) friction = 0;
    this.physicsDefaultFriction = Math.max(0.0, Math.min(1.0, friction));
  }

  /** Returns the file with the player's key bindings. */
  public String getInputProfilePath() { return inputProfilePath; }
  /** Sets the file with the player's key bindings. Blank paths are ignored. */
  public void setInputProfilePath(String path) {
    if (path != null && !path.isBlank()) this.inputProfilePath = path;
  }

  /** Returns the player's key bindings as text; empty if the player has set none. */
  public String getInputProfileSerialized() { return inputProfileSerialized; }
  /** Sets the player's key bindings as text. {@code null} means none. */
  public void setInputProfileSerialized(String serialized) {
    this.inputProfileSerialized = serialized == null ? "" : serialized;
  }

  /** Returns the window width in pixels. */
  public int getDisplayWidth() { return displayWidth; }
  /** Sets the window width in pixels, 320 through 7680. */
  public void setDisplayWidth(int width) { this.displayWidth = Math.max(320, Math.min(width, 7680)); }

  /** Returns the window height in pixels. */
  public int getDisplayHeight() { return displayHeight; }
  /** Sets the window height in pixels, 180 through 4320. */
  public void setDisplayHeight(int height) { this.displayHeight = Math.max(180, Math.min(height, 4320)); }

  public boolean isAutoFitResolution() { return autoFitResolution; }
  public void setAutoFitResolution(boolean autoFit) { this.autoFitResolution = autoFit; }

  /** Returns the name of the accessibility theme in lower case, {@code none} by default. */
  public String getAccessibilityTheme() { return accessibilityTheme; }
  /**
   * Sets the accessibility theme by its name, such as {@code highcontrast}. Blank means {@code none}. The name
   * isn't checked.
   */
  public void setAccessibilityTheme(String theme) {
    this.accessibilityTheme = (theme == null || theme.isBlank()) ? "none" : theme.trim().toLowerCase(java.util.Locale.ROOT);
  }

  /** Returns whether lines are read aloud. */
  public boolean isTextToSpeechEnabled() { return textToSpeechEnabled; }
  public void setTextToSpeechEnabled(boolean enabled) { this.textToSpeechEnabled = enabled; }

  /** Returns the factor for text sizes, 0.75 through 2. */
  public double getUiFontScale() { return uiFontScale; }
  /** Sets the factor for text sizes, 0.75 through 2. A value that isn't finite means 1. */
  public void setUiFontScale(double scale) {
    if (!Double.isFinite(scale)) scale = 1.0;
    this.uiFontScale = Math.max(0.75, Math.min(2.0, scale));
  }

  /** Takes over all settings from another object, which stays independent. {@code null} is ignored. */
  public void copyFrom(VnSettings source) {
    if (source == null || source == this) return;
    setTextSpeed(source.getTextSpeed());
    setBgmVolume(source.getBgmVolume());
    setSfxVolume(source.getSfxVolume());
    setVoiceVolume(source.getVoiceVolume());
    setAutoPlayDelay(source.getAutoPlayDelay());
    setSkipUnreadText(source.isSkipUnreadText());
    setSkipAfterChoices(source.isSkipAfterChoices());
    setClickRevealBeforeAdvance(source.isClickRevealBeforeAdvance());
    setPhysicsFixedStepMs(source.getPhysicsFixedStepMs());
    setPhysicsMaxSubSteps(source.getPhysicsMaxSubSteps());
    setPhysicsDefaultFriction(source.getPhysicsDefaultFriction());
    setInputProfilePath(source.getInputProfilePath());
    setInputProfileSerialized(source.getInputProfileSerialized());
    setDisplayWidth(source.getDisplayWidth());
    setDisplayHeight(source.getDisplayHeight());
    setAutoFitResolution(source.isAutoFitResolution());
    setAccessibilityTheme(source.getAccessibilityTheme());
    setTextToSpeechEnabled(source.isTextToSpeechEnabled());
    setUiFontScale(source.getUiFontScale());
  }

  /** Returns an independent copy. */
  public VnSettings copy() {
    VnSettings copy = new VnSettings();
    copy.copyFrom(this);
    return copy;
  }
}
