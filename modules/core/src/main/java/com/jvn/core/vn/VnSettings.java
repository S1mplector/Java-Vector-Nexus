package com.jvn.core.vn;

/**
 * Configuration settings for visual novel playback
 */
public class VnSettings {
  private int textSpeed = 30; // ms per character; 0 means instant text
  private float bgmVolume = 0.7f;
  private float sfxVolume = 0.8f;
  private float voiceVolume = 1.0f;
  private long autoPlayDelay = 2000; // ms to wait before auto-advancing
  private boolean skipUnreadText = false;
  private boolean skipAfterChoices = false;
  private boolean clickRevealBeforeAdvance = true;
  private long physicsFixedStepMs = 0; // 0 = variable
  private int physicsMaxSubSteps = 4;
  private double physicsDefaultFriction = 0.2;
  private String inputProfilePath = System.getProperty("user.home") + "/.jvn/input-bindings.properties";
  private String inputProfileSerialized = ""; // serialized ActionBindingProfile (optional)
  private int displayWidth = 1920;
  private int displayHeight = 1080;
  private boolean autoFitResolution = false;
  /** Accessibility theme preset: "none", "highcontrast", or "opendyslexic". */
  private String accessibilityTheme = "none";
  private boolean textToSpeechEnabled = false;
  private double uiFontScale = 1.0;

  public int getTextSpeed() { return textSpeed; }
  /** Sets the time per character in milliseconds, 0 through 200. 0 shows text at once. */
  public void setTextSpeed(int speed) { this.textSpeed = Math.max(0, Math.min(speed, 200)); }

  public float getBgmVolume() { return bgmVolume; }
  /** Sets the music volume, 0 through 1. Values that aren't finite are ignored. */
  public void setBgmVolume(float volume) { if (Float.isFinite(volume)) this.bgmVolume = Math.max(0f, Math.min(volume, 1f)); }

  public float getSfxVolume() { return sfxVolume; }
  /** Sets the sound effect volume, 0 through 1. Values that aren't finite are ignored. */
  public void setSfxVolume(float volume) { if (Float.isFinite(volume)) this.sfxVolume = Math.max(0f, Math.min(volume, 1f)); }

  public float getVoiceVolume() { return voiceVolume; }
  /** Sets the voice volume, 0 through 1. Values that aren't finite are ignored. */
  public void setVoiceVolume(float volume) { if (Float.isFinite(volume)) this.voiceVolume = Math.max(0f, Math.min(volume, 1f)); }

  public long getAutoPlayDelay() { return autoPlayDelay; }
  /** Sets how long auto-play waits after a line in milliseconds, at least 500. */
  public void setAutoPlayDelay(long delay) { this.autoPlayDelay = Math.max(500, delay); }

  public boolean isSkipUnreadText() { return skipUnreadText; }
  public void setSkipUnreadText(boolean skip) { this.skipUnreadText = skip; }

  public boolean isSkipAfterChoices() { return skipAfterChoices; }
  public void setSkipAfterChoices(boolean skip) { this.skipAfterChoices = skip; }

  public boolean isClickRevealBeforeAdvance() { return clickRevealBeforeAdvance; }
  public void setClickRevealBeforeAdvance(boolean enabled) { this.clickRevealBeforeAdvance = enabled; }

  public long getPhysicsFixedStepMs() { return physicsFixedStepMs; }
  /** Sets the length of a physics step in milliseconds. 0 or less uses the frame time. */
  public void setPhysicsFixedStepMs(long ms) { this.physicsFixedStepMs = Math.max(0, ms); }

  public int getPhysicsMaxSubSteps() { return physicsMaxSubSteps; }
  /** Sets how many physics steps one frame can take, at least 1. */
  public void setPhysicsMaxSubSteps(int steps) { this.physicsMaxSubSteps = Math.max(1, steps); }

  public double getPhysicsDefaultFriction() { return physicsDefaultFriction; }
  /** Sets the friction for bodies that have none of their own, 0 through 1. */
  public void setPhysicsDefaultFriction(double friction) {
    if (Double.isNaN(friction) || Double.isInfinite(friction)) friction = 0;
    this.physicsDefaultFriction = Math.max(0.0, Math.min(1.0, friction));
  }

  public String getInputProfilePath() { return inputProfilePath; }
  /** Sets the file with the player's key bindings. Blank paths are ignored. */
  public void setInputProfilePath(String path) {
    if (path != null && !path.isBlank()) this.inputProfilePath = path;
  }

  public String getInputProfileSerialized() { return inputProfileSerialized; }
  /** Sets the player's key bindings as text. {@code null} means none. */
  public void setInputProfileSerialized(String serialized) {
    this.inputProfileSerialized = serialized == null ? "" : serialized;
  }

  public int getDisplayWidth() { return displayWidth; }
  /** Sets the window width in pixels, 320 through 7680. */
  public void setDisplayWidth(int width) { this.displayWidth = Math.max(320, Math.min(width, 7680)); }

  public int getDisplayHeight() { return displayHeight; }
  /** Sets the window height in pixels, 180 through 4320. */
  public void setDisplayHeight(int height) { this.displayHeight = Math.max(180, Math.min(height, 4320)); }

  public boolean isAutoFitResolution() { return autoFitResolution; }
  public void setAutoFitResolution(boolean autoFit) { this.autoFitResolution = autoFit; }

  public String getAccessibilityTheme() { return accessibilityTheme; }
  /** Sets the accessibility theme by name. Blank means {@code none}. */
  public void setAccessibilityTheme(String theme) {
    this.accessibilityTheme = (theme == null || theme.isBlank()) ? "none" : theme.trim().toLowerCase(java.util.Locale.ROOT);
  }

  public boolean isTextToSpeechEnabled() { return textToSpeechEnabled; }
  public void setTextToSpeechEnabled(boolean enabled) { this.textToSpeechEnabled = enabled; }

  public double getUiFontScale() { return uiFontScale; }
  /** Sets the factor for text sizes, 0.75 through 2. A value that isn't finite means 1. */
  public void setUiFontScale(double scale) {
    if (!Double.isFinite(scale)) scale = 1.0;
    this.uiFontScale = Math.max(0.75, Math.min(2.0, scale));
  }

  /** Takes over all settings from another object. {@code null} is ignored. */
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
