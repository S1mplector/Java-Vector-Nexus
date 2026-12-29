package com.jvn.core.vn.script;

import com.jvn.core.vn.VnMusic;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.VnState;

import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Facade API for inline Java code inside VNS scripts.
 * Provides convenient static methods accessible from [java] blocks,
 * analogous to Ren'Py's {@code renpy.*} namespace.
 *
 * <p>Usage inside a VNS {@code [java]} block:
 * <pre>
 * [java]
 * Vn.setVar("hp", Vn.intVar("hp") - 10);
 * Vn.show("alice", "happy", "center");
 * Vn.playBgm("battle_theme");
 * [/java]
 * </pre>
 *
 * <p>The current scene is bound via a thread-local before execution
 * and cleared afterwards.
 */
public final class Vn {

  private static final Logger log = LoggerFactory.getLogger(Vn.class);

  /** The story that the calling thread acts on. Set only while story code runs. */
  private static final ThreadLocal<VnScene> CURRENT_SCENE = new ThreadLocal<>();

  private Vn() {}

  // --- Lifecycle (called by the compiler/interop, not by user code) ---

  /**
   * Sets the story that the methods of this class act on, for the calling thread only. Call {@link #unbind}
   * afterwards.
   */
  public static void bind(VnScene scene) {
    CURRENT_SCENE.set(scene);
  }

  /** Ends the effect of {@link #bind} on the calling thread. */
  public static void unbind() {
    CURRENT_SCENE.remove();
  }

  /**
   * Returns the bound story.
   *
   * @throws IllegalStateException if no story is bound to this thread
   */
  private static VnScene scene() {
    VnScene s = CURRENT_SCENE.get();
    if (s == null) throw new IllegalStateException("Vn: no active scene (are you inside a [java] block?)");
    return s;
  }

  /** Returns the state of the bound story. */
  private static VnState state() {
    return scene().getState();
  }

  // --- Variables ---

  /** Sets a story variable. */
  public static void setVar(String key, Object value) {
    state().setVariable(key, value);
  }

  /** Returns a story variable, or {@code null} if it isn't set. */
  public static Object getVar(String key) {
    return state().getVariable(key);
  }

  /** Returns a story variable, or the default if it isn't set. */
  public static Object getVar(String key, Object defaultValue) {
    Object v = state().getVariable(key);
    return v != null ? v : defaultValue;
  }

  /**
   * Returns a variable as a whole number, dropping decimals, or 0 if it isn't set.
   *
   * @throws NumberFormatException if it holds something else
   */
  public static int intVar(String key) {
    Object v = state().getVariable(key);
    if (v instanceof Number n) return n.intValue();
    if (v == null) return 0;
    return Integer.parseInt(v.toString());
  }

  /** Returns a variable as a whole number, or the default if it isn't set or holds something else. */
  public static int intVar(String key, int defaultValue) {
    Object v = state().getVariable(key);
    if (v instanceof Number n) return n.intValue();
    if (v == null) return defaultValue;
    try { return Integer.parseInt(v.toString()); } catch (NumberFormatException e) { return defaultValue; }
  }

  /**
   * Returns a variable as a number, or 0 if it isn't set.
   *
   * @throws NumberFormatException if it holds something else
   */
  public static double doubleVar(String key) {
    Object v = state().getVariable(key);
    if (v instanceof Number n) return n.doubleValue();
    if (v == null) return 0.0;
    return Double.parseDouble(v.toString());
  }

  /** Returns a variable as a number, or the default if it isn't set or holds something else. */
  public static double doubleVar(String key, double defaultValue) {
    Object v = state().getVariable(key);
    if (v instanceof Number n) return n.doubleValue();
    if (v == null) return defaultValue;
    try { return Double.parseDouble(v.toString()); } catch (NumberFormatException e) { return defaultValue; }
  }

  /** Returns a variable as text, or an empty text if it isn't set. */
  public static String strVar(String key) {
    Object v = state().getVariable(key);
    return v != null ? v.toString() : "";
  }

  /** Returns a variable as text, or the default if it isn't set. */
  public static String strVar(String key, String defaultValue) {
    Object v = state().getVariable(key);
    return v != null ? v.toString() : defaultValue;
  }

  /**
   * Returns a variable as a boolean. Besides {@code true}, the texts and numbers that read {@code true},
   * {@code 1}, {@code yes} or {@code on} count as true.
   */
  public static boolean boolVar(String key) {
    Object v = state().getVariable(key);
    if (v instanceof Boolean b) return b;
    if (v == null) return false;
    String s = v.toString().toLowerCase(Locale.ROOT);
    return "true".equals(s) || "1".equals(s) || "yes".equals(s) || "on".equals(s);
  }

  /** Returns whether a variable is set to something other than {@code null}. */
  public static boolean hasVar(String key) {
    return state().getVariable(key) != null;
  }

  /** Returns all story variables. Changes to the map change the story. */
  public static Map<String, Object> vars() {
    return state().getVariables();
  }

  // --- Persistent Store ---

  /** Sets a value that is shared by all saves of the game. */
  public static void setPersistent(String key, Object value) {
    state().setPersistentValue(key, value);
  }

  /** Returns a value shared by all saves of the game, or {@code null} if it isn't set. */
  public static Object getPersistent(String key) {
    return state().getPersistentValue(key);
  }

  // --- Character Display ---

  /**
   * Shows a character.
   *
   * @param position name of a predefined position, such as {@code left}; other names mean the center
   */
  public static void show(String characterId, String expression, String position) {
    com.jvn.core.vn.CharacterPosition pos = com.jvn.core.vn.CharacterPosition.predefined(position);
    if (pos == null) pos = com.jvn.core.vn.CharacterPosition.CENTER;
    state().showCharacter(pos, characterId, expression);
  }

  /** Shows a character in the center. */
  public static void show(String characterId, String expression) {
    show(characterId, expression, "center");
  }

  /** Shows a character in the center with the {@code neutral} expression. */
  public static void show(String characterId) {
    show(characterId, "neutral", "center");
  }

  /**
   * Removes a character from the stage at once, without a transition.
   *
   * @param characterId id of the character, not {@code null}
   */
  public static void hide(String characterId) {
    var visible = state().getVisibleCharacters();
    var toRemove = new java.util.ArrayList<com.jvn.core.vn.CharacterPosition>();
    for (var entry : visible.entrySet()) {
      if (entry.getValue() != null && characterId.equals(entry.getValue().getCharacterId())) {
        toRemove.add(entry.getKey());
      }
    }
    for (var pos : toRemove) {
      visible.remove(pos);
    }
  }

  // --- Audio ---

  /** Plays music in a loop. */
  public static void playBgm(String trackId) {
    playBgm(trackId, true);
  }

  /** Plays music in place of the current track. It is remembered in saves. */
  public static void playBgm(String trackId, boolean loop) {
    scene().playMusic(new VnMusic(trackId, loop, 1f), 0);
  }

  /** Stops the music. Saves made from now on remember the silence. */
  public static void stopBgm() {
    scene().stopMusic();
  }

  /** Plays a sound effect. Does nothing if the game has no audio. */
  public static void playSfx(String trackId) {
    if (scene().getAudioFacade() != null) {
      scene().getAudioFacade().playSfx(trackId);
    }
  }

  /** Plays a voice line. Does nothing if the game has no audio. */
  public static void playVoice(String trackId) {
    if (scene().getAudioFacade() != null) {
      scene().getAudioFacade().playVoice(trackId);
    }
  }

  /** Stops the voice line. Does nothing if the game has no audio. */
  public static void stopVoice() {
    if (scene().getAudioFacade() != null) {
      scene().getAudioFacade().stopVoice();
    }
  }

  // --- Scene Control ---

  /** Changes the background at once, without a transition. */
  public static void setBackground(String backgroundId) {
    state().setCurrentBackgroundId(backgroundId);
  }

  /** Returns the id of the current background, or {@code null} if there is none. */
  public static String getBackground() {
    return state().getCurrentBackgroundId();
  }

  /**
   * Sets the position of the story to a label. The step there runs once the scene processes it. Does nothing if
   * there is no such label.
   */
  public static void jump(String label) {
    state().jumpToLabel(label);
  }

  /** Shows a message over the story for 2 seconds. */
  public static void hud(String message) {
    state().showHudMessage(message, 2000);
  }

  /** Shows a message over the story. Variables in it are replaced with their values. */
  public static void hud(String message, int durationMs) {
    state().showHudMessage(message, durationMs);
  }

  // --- Screen Effects ---

  /**
   * Shakes the screen, weaker towards the end.
   *
   * @param intensity largest movement in pixels
   * @param durationMs duration in milliseconds
   */
  public static void screenShake(float intensity, long durationMs) {
    state().triggerScreenShake(intensity, durationMs);
  }

  /**
   * Covers the screen with a color that fades away. The color channels range from 0 through 1.
   *
   * @param strength opacity at the start, 0 through 1
   * @param durationMs duration in milliseconds
   */
  public static void flash(float r, float g, float b, float strength, long durationMs) {
    state().triggerFlash(r, g, b, strength, durationMs);
  }

  /**
   * Flashes the screen white.
   *
   * @param durationMs duration in milliseconds
   */
  public static void flash(long durationMs) {
    state().triggerFlash(1f, 1f, 1f, 1f, durationMs);
  }

  // --- Character Queries ---

  /** Returns whether a character is on stage. */
  public static boolean isVisible(String characterId) {
    return state().getCharacterPosition(characterId) != null;
  }

  /** Returns the expression a character shows, or {@code null} if it isn't on stage. */
  public static String getExpression(String characterId) {
    return state().getCharacterExpression(characterId);
  }

  /** Returns where a character stands, or {@code null} if it isn't on stage. */
  public static com.jvn.core.vn.CharacterPosition getPosition(String characterId) {
    return state().getCharacterPosition(characterId);
  }

  /** Removes all characters from the stage at once. */
  public static void clearCharacters() {
    state().clearAllCharacters();
  }

  // --- UI Visibility ---

  /** Hides the dialogue box and the other parts of the user interface. */
  public static void hideUi() {
    state().setUiHidden(true);
  }

  /** Shows the user interface again. */
  public static void showUi() {
    state().setUiHidden(false);
  }

  /** Hides the user interface if it is shown, and shows it if it is hidden. */
  public static void toggleUi() {
    state().toggleUiHidden();
  }

  /** Returns whether the user interface is hidden. */
  public static boolean isUiHidden() {
    return state().isUiHidden();
  }

  // --- Scene State ---

  /** Returns whether the story has reached its end. */
  public static boolean isComplete() {
    return state().isScenarioComplete();
  }

  /** Returns the index of the current step in the story. */
  public static int nodeIndex() {
    return state().getCurrentNodeIndex();
  }

  /**
   * Blocks the calling thread. The game stands still meanwhile, because story code runs on the game's own
   * thread; use the VNS {@code [wait]} command for a pause in the story.
   */
  public static void wait(int durationMs) throws InterruptedException {
    Thread.sleep(Math.max(0, durationMs));
  }

  // --- Utility ---

  /**
   * Returns the scene of the running story, for what this class doesn't offer.
   *
   * @throws IllegalStateException if called outside of story code
   */
  public static VnScene currentScene() {
    return scene();
  }

  /**
   * Returns the state of the running story, for what this class doesn't offer.
   *
   * @throws IllegalStateException if called outside of story code
   */
  public static VnState currentState() {
    return state();
  }

  /** Writes a debug message to the log. */
  public static void log(String message) {
    log.debug("[VNS Java] {}", message);
  }

  /**
   * Writes a debug message to the log.
   *
   * @param format message with {@code {}} in place of each argument
   */
  public static void log(String format, Object... args) {
    log.debug("[VNS Java] " + format, args);
  }
}
