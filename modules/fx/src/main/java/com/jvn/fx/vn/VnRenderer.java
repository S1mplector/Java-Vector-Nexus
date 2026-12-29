package com.jvn.fx.vn;

import static com.jvn.fx.vn.VnStateVariables.readDoubleVariable;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ServiceLoader;


import com.jvn.core.accessibility.AccessibilityThemeLoader;
import com.jvn.core.accessibility.NoopTextToSpeechService;
import com.jvn.core.accessibility.TextToSpeechService;
import com.jvn.core.assets.AssetCatalog;
import com.jvn.core.assets.FilesystemAssetManager;
import com.jvn.core.audio.AudioFacade;
import com.jvn.core.localization.Localization;
import com.jvn.core.math.Scalars;
import com.jvn.core.scene2d.Entity2D;
import com.jvn.core.vn.Choice;
import com.jvn.core.vn.DialogueLine;
import com.jvn.core.vn.DialoguePresentationMode;
import com.jvn.core.vn.VnBackground;
import com.jvn.core.vn.VnCharacterSceneAccessor;
import com.jvn.core.vn.VnNode;
import com.jvn.core.vn.VnNodeType;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnSettings;
import com.jvn.core.vn.VnState;
import com.jvn.core.vn.VnTransition;
import com.jvn.core.vn.VnVariableInterpolator;
import com.jvn.core.vn.stage.VnStagePreset;
import com.jvn.core.vn.text.TextParser;
import com.jvn.core.vn.ui.VnOverlayButtonSpec;
import com.jvn.core.vn.ui.VnUiActionButtonSpec;
import com.jvn.core.vn.ui.VnUiLayoutLoader;
import com.jvn.core.vn.ui.VnUiLayoutSpec;
import com.jvn.core.vn.ui.VnUiStyleSpec;
import com.jvn.fx.RenderThreadGuard;
import com.jvn.fx.menu.MenuTheme;
import com.jvn.fx.ui.FxTextMetrics;

import com.jvn.fx.ui.RenderedBoundsListener;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/**
 * Draws a visual novel onto a JavaFX canvas. This is the entry point of the package: the game player and the
 * editor's preview each own one and call {@link #render(VnState, VnScenario, double, double, double, double)}
 * for every frame.
 *
 * <p>The class itself only coordinates. It prepares the values that all parts of a frame share, such as the
 * active stage preset and the character framing, and then hands each part to the class that is responsible for
 * it: {@link VnCharacterRenderer}, {@link VnDialogueRenderer}, {@link VnChoiceRenderer},
 * {@link VnTransitionRenderer}, {@link VnOverlayRenderer}, {@link VnStageLighting}, {@link VnParticleLayer},
 * {@link VnAudioVisualizer} and {@link VnErrorScreen}.
 *
 * <p>A frame is drawn from back to front:
 * <ol>
 * <li>the background, or the transition between two backgrounds</li>
 * <li>characters, music visualizer and particles, sorted by their depth</li>
 * <li>the foreground lights of the stage</li>
 * <li>dialogue or choices with their decorations</li>
 * <li>overlay screens, the skip and auto-play indicators and the short message at the top</li>
 * <li>the screen flash</li>
 * </ol>
 *
 * <p>The renderer reads the {@link VnState} but does not advance the story. It keeps caches of images, layouts
 * and measurements between frames, so reuse one renderer instead of creating it per frame, and call
 * {@link #dispose()} at the end. It is not thread-safe; drawing is only allowed on the JavaFX application
 * thread.
 */
public class VnRenderer {
  /**
   * Sets who is told where dialogue boxes, choices and buttons are drawn. The editor uses this to put handles
   * on the painted elements. The listener is called during every frame, once for each element that is drawn.
   *
   * @param listener receiver of the bounds, or {@code null} for nobody
   */
  public void setRenderedBoundsListener(RenderedBoundsListener listener) {
    dialogue.setRenderedBoundsListener(listener);
    choiceMenu.setRenderedBoundsListener(listener);
  }


  private final GraphicsContext gc;
  private AssetCatalog projectAssets = new AssetCatalog();
  private MenuTheme interfaceTheme = MenuTheme.defaults();

  private final FxTextMetrics textMetrics = new FxTextMetrics();
  private final VnStyledText styledText;

  private VnState currentState;
  /** Milliseconds that text and character effects have been running, advanced only by {@link #updateAnimation}. */
  private long animationTime = 0;
  private AudioFacade audioFacade;
  private VnUiLayoutSpec uiLayout;
  private VnUiStyleSpec uiStyle = VnUiStyleSpec.defaults();
  private AccessibilityThemeLoader accessibilityTheme = AccessibilityThemeLoader.load("none");
  /** Normalized name of the theme in use, compared on each frame with the one in the player's settings. */
  private String appliedAccessibilityThemeName = "none";
  private VnCharacterSceneAccessor timelineAccessor;
  private double characterHeightFactor = VnUiAppearance.DEFAULT_CHARACTER_HEIGHT_FACTOR;
  private double characterBaselineY = VnUiAppearance.DEFAULT_CHARACTER_BASELINE_Y;

  private final TextToSpeechService tts = ServiceLoader.load(TextToSpeechService.class)
      .findFirst().orElseGet(NoopTextToSpeechService::new);
  /** Identifies the line that was last read aloud, so that a line is spoken once and not on every frame. */
  private String lastTtsNodeId = null;
  private boolean textToSpeechEnabled;
  private double appliedUiFontScale = 1.0;

  /**
   * Connects the renderer with the entities that running timelines move. Backgrounds, characters, their layers
   * and their groups are looked up in it by name while they are drawn.
   *
   * @param accessor source of the timeline entities, or {@code null} if no timeline changes the picture
   */
  public void setTimelineAccessor(VnCharacterSceneAccessor accessor) {
    this.timelineAccessor = accessor;
    characters.setTimelineAccessor(accessor);
  }
  /**
   * Sets the audio whose spectrum the music visualizer shows during the story. Without one, the bars sink to
   * zero.
   *
   * @param facade audio of the game, or {@code null} for none
   */
  public void setAudioFacade(AudioFacade facade) { this.audioFacade = facade; }

  private static final String VAR_CHARACTER_HEIGHT_FACTOR = "ui.characterHeightFactor";
  private static final String VAR_CHARACTER_BASELINE_Y = "ui.characterBaselineY";

  /** Whether the frame being drawn is a still picture, see {@link #renderFrozen}. */
  private boolean freezeTransientEffects;
  private final VnImages images = new VnImages();
  private final VnStageLighting lighting;
  private final VnCharacterRenderer characters;
  private final VnParticleLayer particles;
  private final VnAudioVisualizer audioVisualizer;
  private final VnTransitionRenderer transitions;
  private final VnOverlayRenderer overlays;
  private final VnErrorScreen errorScreen;
  private final VnDialogueRenderer dialogue;
  private final VnChoiceRenderer choiceMenu;
  private VnUiAppearance appearance;
  
  // Reused each frame to reduce GC pressure.
  /** Everything that is sorted by depth in the current frame. Reused to avoid garbage on each frame. */
  private final List<LayeredSceneDraw> reusableLayeredDraws = new ArrayList<>();
  private final com.jvn.core.diagnostics.DrawCallStats drawCallStats = new com.jvn.core.diagnostics.DrawCallStats();

  /**
   * Creates a renderer and loads theme, layout and style of the running game. Call {@link #setProjectRoot}
   * afterwards to show a project from a folder, and {@link #dispose()} when the renderer is no longer needed.
   *
   * @param gc context of the canvas that all frames are drawn on
   */
  public VnRenderer(GraphicsContext gc) {
    this.gc = gc;
    this.lighting = new VnStageLighting(gc, drawCallStats, images);
    this.characters = new VnCharacterRenderer(gc, drawCallStats, images, lighting);
    this.particles = new VnParticleLayer(gc, drawCallStats);
    this.audioVisualizer = new VnAudioVisualizer(gc, drawCallStats);
    this.styledText = new VnStyledText(gc, textMetrics);
    this.transitions = new VnTransitionRenderer(gc, images::loadBackground);
    this.overlays = new VnOverlayRenderer(gc, textMetrics, images::load, this::resolveRuntimeText);
    this.errorScreen = new VnErrorScreen(gc, textMetrics);
    this.dialogue = new VnDialogueRenderer(gc, textMetrics, styledText, images::load, this::resolveRuntimeText);
    this.choiceMenu = new VnChoiceRenderer(gc, textMetrics, styledText, this::resolveRuntimeText);
    reloadUiLayout();
  }

  // Optional base directory used to resolve asset paths from filesystem (editor preview)
  private File projectRoot;
  /**
   * Sets the folder from which images, fonts, theme and layout are loaded. The editor uses this to preview a
   * project that isn't the running game.
   *
   * <p>If the folder changes, all caches are dropped and the layout is loaded again, which also replaces a
   * layout, style or buttons that were set by hand. Setting the same folder again does nothing.
   *
   * @param root project folder, or {@code null} for the assets of the running game
   */
  public void setProjectRoot(File root) {
    if (java.util.Objects.equals(this.projectRoot, root)) return;
    this.projectRoot = root;
    projectAssets = root == null ? new AssetCatalog() : new AssetCatalog(new FilesystemAssetManager(root.toPath()));
    overlays.setAssets(projectAssets);
    images.setProjectRoot(root);
    characters.setProjectRoot(root);
    particles.setProjectRoot(root);
    clearImages();
    // Two projects can contain different versions of a font with the same name.
    textMetrics.clear();
    styledText.clearCache();
    reloadUiLayout();
  }

  /**
   * Returns where dialogue, name box, choices, NVL panel and speech bubbles are placed.
   *
   * @return the layout in use, never {@code null}
   */
  public VnUiLayoutSpec getUiLayout() {
    return uiLayout;
  }

  /**
   * Removes all particles at once and forgets the running effect. Call this after a jump in the story, such as
   * loading a save, so that particles of the old scene don't drift through the new one. An effect that is still
   * active in the state starts again with the next frame.
   */
  public void resetParticleState() {
    particles.reset();
  }

  /**
   * Replaces the positions of dialogue and choices. The editor uses this to show unsaved changes. The next
   * {@link #reloadUiLayout()} brings the project's own layout back.
   *
   * @param layout new layout, or {@code null} for the defaults
   */
  public void setUiLayout(VnUiLayoutSpec layout) {
    this.uiLayout = layout == null ? VnUiLayoutSpec.defaults() : layout;
    applyUiStyle(uiStyle);
  }

  /**
   * Returns the look of dialogue and choices as the project defines it. The accessibility theme and the
   * player's font size are applied later and are not part of it.
   *
   * @return the style in use, never {@code null}
   */
  public VnUiStyleSpec getUiStyle() {
    return uiStyle;
  }

  /**
   * Replaces the look of dialogue and choices. Fonts, colors and images are worked out again right away. The
   * next {@link #reloadUiLayout()} brings the project's own style back.
   *
   * @param style new style, or {@code null} for the defaults
   */
  public void setUiStyle(VnUiStyleSpec style) {
    this.uiStyle = style == null ? VnUiStyleSpec.defaults() : style;
    applyUiStyle(this.uiStyle);
  }

  /**
   * Loads an accessibility theme and lays its colors, fonts and opacities over the style.
   *
   * <p>This is only a preset: rendering a story takes the theme from the player's settings in the
   * {@link VnState} and replaces the one set here if they differ.
   *
   * @param themeName name of the theme in any case; {@code null} or blank means {@code none}
   */
  public void setAccessibilityTheme(String themeName) {
    this.appliedAccessibilityThemeName = normalizeAccessibilityThemeName(themeName);
    this.accessibilityTheme = AccessibilityThemeLoader.load(appliedAccessibilityThemeName);
    applyUiStyle(this.uiStyle);
  }

  /**
   * Returns the buttons that are drawn at the text box, such as those for saving or skipping.
   *
   * @return the buttons from bottom to top; the list can't be changed
   */
  public List<VnUiActionButtonSpec> getTextBoxButtons() {
    return dialogue.getButtons();
  }

  /**
   * Replaces the buttons at the text box. The next {@link #reloadUiLayout()} brings the project's own buttons
   * back.
   *
   * @param buttons the buttons from bottom to top, or {@code null} for none
   */
  public void setTextBoxButtons(List<VnUiActionButtonSpec> buttons) {
    dialogue.setButtons(buttons);
  }

  /**
   * Loads menu theme, layout, style and text box buttons from the project again, or from the running game if no
   * project folder is set. Anything set through {@link #setUiLayout}, {@link #setUiStyle} or
   * {@link #setTextBoxButtons} is replaced. Images that are already in the cache are not read again; use
   * {@link #clearCache()} for that.
   */
  public void reloadUiLayout() {
    interfaceTheme = MenuTheme.fromAssets(projectAssets, null);
    VnUiLayoutLoader.LoadResult result = projectRoot != null
        ? VnUiLayoutLoader.loadFromProjectRootWithDiagnostics(projectRoot)
        : VnUiLayoutLoader.loadFromAssetsWithDiagnostics();
    this.uiLayout = result.layout();
    this.uiStyle = result.style();
    dialogue.setButtons(result.textBoxButtons());
    applyUiStyle(this.uiStyle);
  }

  /**
   * Returns how much the last frame drew, for the performance display.
   *
   * @return the live counters; they are reset at the start of the next frame, so copy the values to keep them
   */
  public com.jvn.core.diagnostics.DrawCallStats getDrawCallStats() {
    return drawCallStats;
  }

  /**
   * Draws one frame without a mouse, so that no button or choice is highlighted. Otherwise the same as
   * {@link #render(VnState, VnScenario, double, double, double, double)}.
   *
   * @param state current state of the story
   * @param scenario script that defines the characters, backgrounds and stages of the state
   * @param width width of the canvas in pixels
   * @param height height of the canvas in pixels
   * @throws IllegalStateException if called on another thread than that of JavaFX while
   *     {@link RenderThreadGuard} is active
   */
  public void render(VnState state, VnScenario scenario, double width, double height) {
    renderFrame(state, scenario, width, height, Double.NaN, Double.NaN);
  }

  /**
   * Draws a complete frame in the order described for this class.
   *
   * <p>Everything except the screen flash moves together while the screen shakes. While a transition draws both
   * backgrounds itself, the normal background is left out. A stage preset with its own background takes
   * precedence over both.
   *
   * @param mouseX horizontal position of the mouse, or NaN if nothing should be highlighted
   * @param mouseY vertical position of the mouse, or NaN
   */
  private void renderFrame(VnState state, VnScenario scenario, double width, double height, double mouseX, double mouseY) {
    RenderThreadGuard.requireFxThread("VnRenderer.render");
    drawCallStats.reset();
    this.currentState = state;
    syncAccessibilitySettings(state);
    applyRuntimeCharacterFramingOverrides(state);
    VnStagePreset activeStage = resolveActiveStagePreset(state, scenario);
    lighting.beginFrame(activeStage, width, height, freezeTransientEffects);
    // Clear screen
    gc.setFill(Color.BLACK);
    gc.fillRect(0, 0, width, height);

    double shakeMagnitude = state.getScreenShakeMagnitude();
    boolean shaking = shakeMagnitude > 0.01;
    if (shaking) {
      double t = System.currentTimeMillis() * 0.02;
      double shakeX = Math.sin(t * 2.3) * shakeMagnitude;
      double shakeY = Math.cos(t * 1.7) * shakeMagnitude;
      gc.save();
      gc.translate(shakeX, shakeY);
    }

    boolean handledTransitionBackground = activeStage != null && activeStage.getBackgroundTag() != null && !activeStage.getBackgroundTag().isBlank();
    var transition = handledTransitionBackground ? null : state.getActiveTransition();
    if (transition == null || transition.getType() != VnTransition.TransitionType.MASK) transitions.clearCache();
    if (transition != null) {
      switch (transition.getType()) {
        case CROSSFADE -> {
          String prevId = state.getPreviousBackgroundIdDuringTransition();
          String curId = state.getCurrentBackgroundId();
          if (prevId != null && curId != null) {
            transitions.renderCrossfade(scenario.getBackground(prevId), scenario.getBackground(curId), state.getTransitionProgress(), width, height);
            handledTransitionBackground = true;
          }
        }
        case SLIDE_LEFT -> {
          transitions.renderSlide(
            scenario.getBackground(state.getPreviousBackgroundIdDuringTransition()),
            scenario.getBackground(state.getCurrentBackgroundId()),
            state.getTransitionProgress(),
            width, height, true, appearance.nameFont.getFamily()
          );
          handledTransitionBackground = true;
        }
        case SLIDE_RIGHT -> {
          transitions.renderSlide(
            scenario.getBackground(state.getPreviousBackgroundIdDuringTransition()),
            scenario.getBackground(state.getCurrentBackgroundId()),
            state.getTransitionProgress(),
            width, height, false, appearance.nameFont.getFamily()
          );
          handledTransitionBackground = true;
        }
        case WIPE -> {
          transitions.renderWipe(
            scenario.getBackground(state.getPreviousBackgroundIdDuringTransition()),
            scenario.getBackground(state.getCurrentBackgroundId()),
            state.getTransitionProgress(),
            width, height, appearance.nameFont.getFamily()
          );
          handledTransitionBackground = true;
        }
        case IRIS_OUT -> {
          // The circle closes on the scene being left; without a background change that is the current one.
          VnBackground previous = scenario.getBackground(state.getPreviousBackgroundIdDuringTransition());
          if (previous != null && previous != scenario.getBackground(state.getCurrentBackgroundId())) {
            transitions.drawBackgroundAt(previous, 0, 0, width, height, appearance.nameFont.getFamily());
            handledTransitionBackground = true;
          }
        }
        case MASK -> {
          transitions.renderMask(
            scenario.getBackground(state.getPreviousBackgroundIdDuringTransition()),
            scenario.getBackground(state.getCurrentBackgroundId()),
            transition.getMaskAssetPath(),
            state.getTransitionProgress(),
            width, height, appearance.nameFont.getFamily()
          );
          handledTransitionBackground = true;
        }
        default -> {
        }
      }
    }
    if (!handledTransitionBackground) {
      VnBackground prevBg = state.getPreviousBackgroundId() != null ? scenario.getBackground(state.getPreviousBackgroundId()) : null;
      if (prevBg != null) {
        renderBackground(prevBg, null, width, height, "bg_prev");
      }
      VnBackground bg = state.getCurrentBackgroundId() != null ? scenario.getBackground(state.getCurrentBackgroundId()) : null;
      if (bg != null || activeStage != null) {
        renderBackground(bg, activeStage, width, height, "bg_current");
      }
    } else if (activeStage != null) {
      renderBackground(null, activeStage, width, height, "bg_current");
    }

    // Apply transition effect if active
    if (state.getActiveTransition() != null && !movesBetweenBackgrounds(transition, state, scenario)) {
      transitions.renderOverlay(state, width, height);
    }

    VnAudioVisualizer.Settings visualizerSettings = VnAudioVisualizer.Settings.from(currentState);
    characters.beginFrame(new VnCharacterRenderer.Frame(
        state, scenario, width, height, characterHeightFactor, characterBaselineY, animationTime));
    try {
      renderLayeredScene(characters.ordered(), state, width, height, visualizerSettings);
    } finally {
      characters.endFrame();
    }
    lighting.renderOverlays(activeStage, width, height, VnStagePreset.LightLayer.FOREGROUND);

    // Render current node content. Dialogue visibility is animated so Ren'Py-
    // style window show/hide dissolves do not pop between scene statements.
    VnNode currentNode = state.getCurrentNode();
    DialogueLine displayedDialogue = displayedDialogue(state);
    dialogue.beginFrame(state, displayedDialogue, freezeTransientEffects, animationTime,
        characterHeightFactor, characterBaselineY);
    if (currentNode != null && !state.isUiHidden()) {
      if (currentNode.getType() == VnNodeType.DIALOGUE && currentNode.getDialogue() != null) {
        String scenarioId = scenario == null ? "" : String.valueOf(scenario.getId());
        String nodeKey = scenarioId + ":" + state.getCurrentNodeIndex() + ":" + currentNode.getSourceLine();
        if (!nodeKey.equals(lastTtsNodeId) && textToSpeechEnabled && tts.isAvailable()) {
          lastTtsNodeId = nodeKey;
          tts.speak(spokenText(currentNode.getDialogue()), Locale.getDefault());
        }
      }
      boolean showingDialogue = displayedDialogue != null && currentNode.getType() != VnNodeType.CHOICE
          && currentNode.getType() != VnNodeType.END;
      overlays.renderDialogueFacet(state, width, height, showingDialogue, overlayFonts());
      switch (currentNode.getType()) {
        case DIALOGUE:
          dialogue.render(displayedDialogue, state, scenario, width, height,
              dialogue.hoveredButtonIndex(state, width, height, mouseX, mouseY));
          break;
        case CHOICE:
          if (state.getDialoguePresentationMode() == DialoguePresentationMode.NVL) {
            dialogue.renderNvlHistory(state, width, height);
          }
          choiceMenu.render(currentNode.getChoices(), state, width, height,
              getHoveredChoiceIndex(currentNode.getChoices(), width, height, mouseX, mouseY));
          break;
        case BACKGROUND:
        case TRANSITION:
        case SHOW:
        case HIDE:
        case MOVE:
        case WAIT:
        case AUDIO:
        case PARTICLE:
        case JUMP:
        case CALL:
        case RETURN:
        case EXTERNAL:
          break;
        case END:
          renderEnd(width, height);
          break;
      }
      if (currentNode.getType() != VnNodeType.DIALOGUE
          && currentNode.getType() != VnNodeType.CHOICE
          && currentNode.getType() != VnNodeType.END) {
        // A completed line stays on screen while an intervening scene action,
        // including a blocking timeline or wait, is playing.
        dialogue.render(displayedDialogue, state, scenario, width, height,
              dialogue.hoveredButtonIndex(state, width, height, mouseX, mouseY));
      }
    }
    if ((displayedDialogue == null || state.isUiHidden())
        && dialogue.fadingLine() != null) {
      dialogue.render(dialogue.fadingLine(), state, scenario, width, height, -1);
    }

    overlays.renderScreens(state, width, height,
        getHoveredOverlayButton(state, width, height, mouseX, mouseY), overlayFonts());

    // Render mode indicators (always visible)
    renderModeIndicators(state, width, height);

    // HUD message (toast)
    long now = System.currentTimeMillis();
    if (state.getHudMessage() != null && now < state.getHudMessageExpireAt()) {
      Font hudFont = Font.font(appearance.nameFont.getFamily(), FontWeight.BOLD, 16);
      gc.setFont(hudFont);
      String msg = state.getHudMessage();
      double lineHeight = Math.max(hudFont.getSize() * 1.25, computeTextHeight(hudFont) + 3.0);
      HudToastLayout.Layout toast = HudToastLayout.compute(
          msg,
          width,
          lineHeight,
          line -> computeTextWidth(line, hudFont));
      gc.setFill(Color.rgb(0, 0, 0, 0.6));
      double boxW = toast.width();
      double boxH = toast.height();
      double bx = (width - boxW) / 2;
      double by = Scalars.clampFinite(height * 0.1, 16.0, Math.max(16.0, height - boxH - 16.0));
      gc.fillRoundRect(bx, by, boxW, boxH, 10, 10);
      gc.setFill(Color.WHITE);
      double baseline = by + HudToastLayout.VERTICAL_PADDING + computeTextAscent(hudFont);
      for (String line : toast.lines()) {
        gc.fillText(line, bx + HudToastLayout.HORIZONTAL_PADDING, baseline);
        baseline += lineHeight;
      }
    }

    if (shaking) {
      gc.restore();
    }

    transitions.renderFlash(state, width, height);
  }

  /**
   * Returns whether a slide or wipe goes from one background to a different one. Such a transition is complete
   * by itself. If only one background is involved, a black panel is drawn over the scene instead, see
   * {@link VnTransitionRenderer#renderOverlay}.
   *
   * @param transition the running transition, or {@code null}
   */
  private static boolean movesBetweenBackgrounds(VnTransition transition, VnState state, VnScenario scenario) {
    if (transition == null) return false;
    return switch (transition.getType()) {
      case SLIDE_LEFT, SLIDE_RIGHT, WIPE -> {
        VnBackground previous = scenario.getBackground(state.getPreviousBackgroundIdDuringTransition());
        VnBackground current = scenario.getBackground(state.getCurrentBackgroundId());
        yield previous != null && current != null && previous != current;
      }
      default -> false;
    };
  }

  /**
   * Builds what text-to-speech reads for a line: the speaker's name, if there is one, followed by the text.
   * Both are translated, have their variables filled in and lose their style tags.
   *
   * @param line line to read
   * @return the text to speak, without markup
   */
  String spokenText(DialogueLine line) {
    String text = TextParser.stripTags(resolveRuntimeText(line.getText()));
    String speaker = TextParser.stripTags(resolveRuntimeText(line.getSpeakerName()));
    return speaker.isBlank() ? text : speaker + ". " + text;
  }

  /**
   * Chooses the line that is shown in the text box. While the story is at a dialogue node this is the node's
   * own line. During any other action, such as a movement or a wait, it is the last line, which stays readable
   * until the next one.
   *
   * @param state current state, or {@code null}
   * @return the line to draw, or {@code null} if no line has been shown or it has been cleared
   */
  static DialogueLine displayedDialogue(VnState state) {
    if (state == null) return null;
    VnNode currentNode = state.getCurrentNode();
    return currentNode != null && currentNode.getType() == VnNodeType.DIALOGUE
        ? currentNode.getDialogue()
        : state.getRetainedDialogue();
  }

  /**
   * Draws one frame of the story and highlights the button or choice under the mouse.
   *
   * <p>The player's accessibility theme, font size and text-to-speech setting are taken from the state on each
   * call. A new line is read aloud here if the player has turned that on.
   *
   * @param state current state of the story
   * @param scenario script that defines the characters, backgrounds and stages of the state
   * @param width width of the canvas in pixels
   * @param height height of the canvas in pixels
   * @param mouseX horizontal position of the mouse in canvas pixels, or NaN for no mouse
   * @param mouseY vertical position of the mouse in canvas pixels, or NaN for no mouse
   * @throws IllegalStateException if called on another thread than that of JavaFX while
   *     {@link RenderThreadGuard} is active
   */
  public void render(VnState state, VnScenario scenario, double width, double height, double mouseX, double mouseY) {
    renderFrame(state, scenario, width, height, mouseX, mouseY);
  }

  /**
   * Draws the story as a still picture, for example behind a menu. Particles and the fade of the dialogue box
   * hold their current state, and stage lighting is finished before this returns instead of appearing a few
   * frames later.
   *
   * @param state current state of the story
   * @param scenario script that defines the characters, backgrounds and stages of the state
   * @param width width of the canvas in pixels
   * @param height height of the canvas in pixels
   */
  public void renderFrozen(VnState state, VnScenario scenario, double width, double height) {
    boolean previous = freezeTransientEffects;
    freezeTransientEffects = true;
    try {
      render(state, scenario, width, height);
    } finally {
      freezeTransientEffects = previous;
    }
  }

  /**
   * Draws a background with its stage lighting and with the movement that a timeline gives it. If the picture
   * can't be found, a gray area with a note is drawn, so that the mistake is visible. Nothing is drawn if there
   * is no path or a timeline has hidden the background.
   *
   * @param background background of the story, or {@code null} if only the stage provides one
   * @param stage active stage, or {@code null} for none
   * @param timelineEntityId name by which timelines address this background. It is not used for a stage's own
   *     background, which timelines can't move.
   */
  private void renderBackground(VnBackground background, VnStagePreset stage, double width, double height, String timelineEntityId) {
    String backgroundPath = resolveBackgroundPath(background, stage);
    if (backgroundPath == null || backgroundPath.isBlank()) return;
    drawCallStats.incrementOther();
    Image img = images.loadBackground(backgroundPath);
    com.jvn.core.scene2d.Entity2D proxy = timelineAccessor != null
        && background != null
        && (stage == null || stage.getBackgroundTag() == null || stage.getBackgroundTag().isBlank())
        ? timelineAccessor.getProxy(timelineEntityId != null ? timelineEntityId : background.getId())
        : null;
    if (img != null) {
      if (proxy != null && !proxy.isVisible()) return;
      Image plate = stage != null && stage.hasBackgroundLighting()
          ? lighting.background(backgroundPath, img, stage, width, height) : img;
      drawBackgroundImage(plate, proxy, width, height);
    } else {
      // Placeholder background
      gc.setFill(Color.DARKSLATEGRAY);
      gc.fillRect(0, 0, width, height);
      gc.setFill(Color.WHITE);
      gc.setFont(Font.font(appearance.nameFont.getFamily(), FontWeight.BOLD, 24));
      gc.fillText("No Background Image", 20, 40);
    }
  }

  /**
   * Returns the picture to use as background: the stage's own one if it has any, otherwise that of the story.
   *
   * @return path of the picture, or {@code null} if neither exists
   */
  private String resolveBackgroundPath(VnBackground background, VnStagePreset stage) {
    if (stage != null && stage.getBackgroundTag() != null && !stage.getBackgroundTag().isBlank()) {
      return stage.getBackgroundTag();
    }
    return background == null ? null : background.getImagePath();
  }

  /**
   * Stretches a background over the canvas and applies the movement, rotation and scale of its timeline entity.
   * Rotation and scale are around the top left corner of the canvas.
   *
   * @param proxy timeline entity of the background, or {@code null} for none
   */
  private void drawBackgroundImage(Image img, com.jvn.core.scene2d.Entity2D proxy, double width, double height) {
    if (proxy != null && !proxy.isVisible()) return;
    double x = proxy != null ? proxy.getX() : 0.0;
    double y = proxy != null ? proxy.getY() : 0.0;
    double rotation = proxy != null ? proxy.getRotationDeg() : 0.0;
    double scaleX = proxy != null ? proxy.getScaleX() : 1.0;
    double scaleY = proxy != null ? proxy.getScaleY() : 1.0;
    boolean transformed = Math.abs(x) > 1e-6
        || Math.abs(y) > 1e-6
        || Math.abs(rotation) > 1e-6
        || Math.abs(scaleX - 1.0) > 1e-6
        || Math.abs(scaleY - 1.0) > 1e-6;

    if (!transformed) {
      gc.drawImage(img, 0, 0, width, height);
      return;
    }

    gc.save();
    gc.translate(x, y);
    if (Math.abs(rotation) > 1e-6) gc.rotate(rotation);
    if (Math.abs(scaleX - 1.0) > 1e-6 || Math.abs(scaleY - 1.0) > 1e-6) gc.scale(scaleX, scaleY);
    gc.drawImage(img, 0, 0, width, height);
    gc.restore();
  }

  /**
   * Draws everything that is sorted by depth: characters, music visualizer and particles. Lower depths are
   * drawn first. At the same depth, characters are behind the visualizer and particles are in front of both.
   *
   * @param orderedCharacters the frame's characters from back to front
   * @param visualizerSettings settings of the visualizer, whose depth decides whether it is behind the
   *     characters
   */
  private void renderLayeredScene(
      List<VnCharacterRenderer.Entry> orderedCharacters,
      VnState state,
      double width,
      double height,
      VnAudioVisualizer.Settings visualizerSettings) {

    reusableLayeredDraws.clear();
    List<LayeredSceneDraw> draws = reusableLayeredDraws;
    for (int i = 0; i < orderedCharacters.size(); i++) {
      VnCharacterRenderer.Entry entry = orderedCharacters.get(i);
      draws.add(new LayeredSceneDraw(entry.depth(), i, () -> characters.render(entry)));
    }

    draws.add(new LayeredSceneDraw(visualizerSettings.zIndex(), 10_000, () ->
        audioVisualizer.render(audioFacade, width, height,
            dialogue.computeTextBoxGeometry(width, height).y(), visualizerSettings)));

    if (particles.prepare(state, width, height, freezeTransientEffects)) {
      draws.add(new LayeredSceneDraw(particles.layer(), 20_000, () -> particles.render(width, height)));
    }

    draws.sort(java.util.Comparator
        .comparingDouble((LayeredSceneDraw item) -> item.z)
        .thenComparingInt(item -> item.order));

    for (LayeredSceneDraw draw : draws) {
      draw.action.run();
    }
  }

  /**
   * One part of the scene that takes part in sorting by depth. {@code order} decides between parts of the same
   * depth.
   */
  private static final class LayeredSceneDraw {
    final double z;
    final int order;
    final Runnable action;

    LayeredSceneDraw(double z, int order, Runnable action) {
      this.z = z;
      this.order = order;
      this.action = action;
    }
  }

  /**
   * Splits the picture of an expression into its layers. An expression can combine several files, whose paths
   * are separated by {@code |}.
   *
   * @param imagePathSpec one path or several separated by {@code |}; may be {@code null}
   * @return the trimmed paths from the lowest to the highest layer; empty if there is no path. The list can't
   *     be changed.
   */
  public static List<String> parseLayerPaths(String imagePathSpec) {
    return VnSpriteImages.parseLayerPaths(imagePathSpec);
  }

  /**
   * Finds the stage preset that the story has activated.
   *
   * @return the preset, or {@code null} if none is active or the scenario doesn't define it
   */
  private VnStagePreset resolveActiveStagePreset(VnState state, VnScenario scenario) {
    if (state == null || scenario == null) return null;
    String stageId = state.getActiveStagePresetId();
    if (stageId == null || stageId.isBlank()) return null;
    return scenario.getStagePreset(stageId);
  }

  /**
   * Draws the music spectrum as a quiet layer over the artwork of the title screen. It has a look of its own,
   * which the story's variables don't change, and shows the bass in the middle.
   *
   * @param audio audio whose music is shown, or {@code null} to let the bars sink
   * @param width width of the canvas in pixels
   * @param height height of the canvas in pixels
   * @param opacity opacity from 0 through 1; at 0 nothing is drawn or animated
   */
  public void renderTitleAudioVisualizer(AudioFacade audio, double width, double height, double opacity) {
    audioVisualizer.renderTitle(audio, width, height, opacity);
  }

  /**
   * Works out fonts, colors and images from a style, the menu theme and the accessibility settings, and passes
   * them to dialogue and choices. Must be called after any of these change.
   *
   * @param style style to apply, or {@code null} for the defaults
   */
  private void applyUiStyle(VnUiStyleSpec style) {
    appearance = new VnUiAppearance(style == null ? VnUiStyleSpec.defaults() : style,
        interfaceTheme, accessibilityTheme, appliedUiFontScale, projectRoot, images::load);
    characterHeightFactor = appearance.characterHeightFactor;
    characterBaselineY = appearance.characterBaselineY;
    dialogue.setStyle(uiLayout, appearance);
    choiceMenu.setStyle(uiLayout, appearance);
  }

  /**
   * Takes accessibility theme, font size and text-to-speech from the player's settings. The appearance is only
   * worked out again if theme or font size have changed. Turning text-to-speech off also stops the line that is
   * being read.
   */
  private void syncAccessibilitySettings(VnState state) {
    VnSettings settings = state == null ? null : state.getSettings();
    String requestedTheme = normalizeAccessibilityThemeName(
        settings == null ? "none" : settings.getAccessibilityTheme());
    double requestedScale = settings == null ? 1.0 : settings.getUiFontScale();
    boolean requestedTts = settings != null && settings.isTextToSpeechEnabled();

    boolean themeChanged = !appliedAccessibilityThemeName.equals(requestedTheme);
    boolean scaleChanged = Math.abs(appliedUiFontScale - requestedScale) > 0.0001;
    if (themeChanged || scaleChanged) {
      accessibilityTheme = AccessibilityThemeLoader.load(requestedTheme);
      appliedAccessibilityThemeName = requestedTheme;
      appliedUiFontScale = requestedScale;
      applyUiStyle(uiStyle);
    }
    if (textToSpeechEnabled && !requestedTts) {
      tts.stop();
      lastTtsNodeId = null;
    }
    textToSpeechEnabled = requestedTts;
  }

  /**
   * Brings a theme name into the form that is compared and loaded: trimmed, in lower case and {@code none} if
   * blank.
   */
  private static String normalizeAccessibilityThemeName(String themeName) {
    return themeName == null || themeName.isBlank()
        ? "none"
        : themeName.trim().toLowerCase(Locale.ROOT);
  }

  /**
   * Sets how large characters are and where their feet are in this frame. A story can override the style with
   * the variables {@code ui.characterHeightFactor} (0.1 through 3) and {@code ui.characterBaselineY} (-0.5
   * through 2). Values outside of these ranges are limited.
   */
  private void applyRuntimeCharacterFramingOverrides(VnState state) {
    if (state == null) {
      characterHeightFactor = appearance.characterHeightFactor;
      characterBaselineY = appearance.characterBaselineY;
      return;
    }
    Double heightOverride = readDoubleVariable(state, VAR_CHARACTER_HEIGHT_FACTOR);
    Double baselineOverride = readDoubleVariable(state, VAR_CHARACTER_BASELINE_Y);
    characterHeightFactor = Scalars.clampFinite(
        heightOverride == null ? appearance.characterHeightFactor : heightOverride,
        0.1,
        3.0
    );
    characterBaselineY = Scalars.clampFinite(
        baselineOverride == null ? appearance.characterBaselineY : baselineOverride,
        -0.5,
        2.0
    );
  }

  /** Draws the word that marks the end of the script. */
  private void renderEnd(double width, double height) {
    gc.setFill(VnUiAppearance.TEXT_COLOR);
    gc.setFont(Font.font(appearance.nameFont.getFamily(), FontWeight.BOLD, 32));
    String text = "End";
    gc.fillText(text, width / 2 - 30, height / 2);
  }

  /** Returns the width of a text in pixels, from the shared cache of measurements. */
  private double computeTextWidth(String text, Font font) {
    return textMetrics.width(text, font);
  }

  /** Returns how far a font reaches above the baseline, in pixels. */
  private double computeTextAscent(Font font) {
    return textMetrics.ascent(font);
  }

  /** Returns the height of a line of a font, in pixels. */
  private double computeTextHeight(Font font) {
    return textMetrics.height(font);
  }

  /**
   * Prepares a text for display: translates it into the player's language and then replaces variables with
   * their values in the current state.
   *
   * @param text text from the script, or {@code null}
   * @return the text to show, still with its style tags; empty for {@code null}
   */
  private String resolveRuntimeText(String text) {
    if (text == null) return "";
    String translated = Localization.translateText(text);
    if (currentState == null) return translated;
    return VnVariableInterpolator.interpolate(translated, currentState.getVariables());
  }

  /**
   * Advances the clock of moving text and animated character effects. Call this once per frame. Particles,
   * fades and the screen shake follow the system's time and are not affected.
   *
   * @param deltaMs time since the last call in milliseconds
   */
  public void updateAnimation(long deltaMs) {
    animationTime += deltaMs;
  }

  /**
   * Finds the choice at a point. The size must be the one that the story is drawn with, because the positions
   * are worked out from it.
   *
   * @param choices choices of the current node; may be {@code null}
   * @param width width of the canvas in pixels
   * @param height height of the canvas in pixels
   * @param mouseX horizontal position in canvas pixels
   * @param mouseY vertical position in canvas pixels
   * @return index of the choice, or -1 if there is none. Choices that aren't available are found as well.
   */
  public int getHoveredChoiceIndex(List<Choice> choices, double width, double height, double mouseX, double mouseY) {
    return choiceMenu.hoveredIndex(choices, width, height, mouseX, mouseY);
  }

  /**
   * Finds the text box button at a point. Buttons only react while a line is shown in the normal text box, not
   * in NVL mode or in a speech bubble.
   *
   * @param state current state of the story
   * @param width width of the canvas in pixels
   * @param height height of the canvas in pixels
   * @param mouseX horizontal position in canvas pixels
   * @param mouseY vertical position in canvas pixels
   * @return the topmost enabled button, or {@code null} if there is none
   */
  public VnUiActionButtonSpec getHoveredTextBoxButton(VnState state, double width, double height, double mouseX, double mouseY) {
    return dialogue.hoveredButton(state, width, height, mouseX, mouseY);
  }

  /** Returns the font families of the current appearance in the form that overlay screens need. */
  private VnOverlayRenderer.FontFamilies overlayFonts() {
    return new VnOverlayRenderer.FontFamilies(appearance.nameFont.getFamily(), appearance.dialogueFont.getFamily(), appearance.choiceFont.getFamily());
  }

  /**
   * Finds the button of an overlay screen at a point. A modal screen hides the buttons of all screens below it.
   *
   * @param state current state of the story
   * @param width width of the canvas in pixels
   * @param height height of the canvas in pixels
   * @param mouseX horizontal position in canvas pixels
   * @param mouseY vertical position in canvas pixels
   * @return the topmost enabled button, or {@code null} if there is none
   */
  public VnOverlayButtonSpec getHoveredOverlayButton(VnState state, double width, double height, double mouseX, double mouseY) {
    return overlays.hoveredButton(state, width, height, mouseX, mouseY);
  }

  /**
   * Writes in the top right corner whether the story is skipping or playing by itself, and whether the player
   * has hidden the interface. The indicators are also drawn while the interface is hidden.
   */
  private void renderModeIndicators(VnState state, double width, double height) {
    gc.setFont(Font.font(appearance.nameFont.getFamily(), FontWeight.BOLD, 14));
    gc.setFill(Color.rgb(255, 255, 255, 0.9));
    
    double y = 25;
    
    // Skip mode indicator
    if (state.isSkipMode()) {
      gc.fillText(Localization.t("hud.skip"), width - 100, y);
      y += 20;
    }
    
    // Auto-play mode indicator
    if (state.isAutoPlayMode()) {
      gc.fillText(Localization.t("hud.auto"), width - 100, y);
      y += 20;
    }
    
    // UI hidden indicator
    if (state.isUiHidden()) {
      gc.fillText(Localization.t("hud.ui_off"), width - 110, y);
    }
  }

  /**
   * Returns how full the image caches are, for the performance and diagnostics displays.
   *
   * @return one entry per cache with its name, in the order in which the displays list them
   */
  public List<com.jvn.core.diagnostics.RunTelemetry.Cache> inspectImageCaches() {
    return List.of(images.imageCache.inspect("Sprite and UI images"), images.backgroundImageCache.inspect("Background images"),
        characters.sprites.compositeSpriteCache.inspect("Sprite composites"), lighting.stageBackgroundCache.inspect("Lit backgrounds"),
        lighting.stageCharacterCache.inspect("Lit characters"), lighting.stageSourcePixels.inspect("Lighting source pixels"));
  }

  /**
   * Lists the images that are in memory, by cache. Call this on the render thread; the result is a copy that a
   * background thread can then compare with the project's files.
   *
   * @return the keys of each cache, by the name of the cache
   */
  public Map<String, List<String>> residentImageKeys() {
    var keys = new LinkedHashMap<String, List<String>>();
    keys.put("Sprite / UI", images.imageCache.residentKeys());
    keys.put("Background", images.backgroundImageCache.residentKeys());
    keys.put("Composite", characters.sprites.compositeSpriteCache.residentKeys());
    keys.put("Lit background", lighting.stageBackgroundCache.residentKeys());
    keys.put("Lit character", lighting.stageCharacterCache.residentKeys());
    keys.put("Source pixels", lighting.stageSourcePixels.residentKeys());
    return keys;
  }

  /** Drops the pictures of backgrounds, characters and stage lighting, but not measurements of text. */
  private void clearImages() {
    images.clear();
    characters.clear();
    lighting.clear();
  }

  /**
   * Drops all loaded images, prepared pictures and text measurements, so that changed files are read again. The
   * next frames take longer, because everything they need is loaded anew. Layout and style stay as they are.
   */
  public void clearCache() {
    clearImages();
    particles.clearCache();
    textMetrics.clear();
    styledText.clearCache();
    transitions.clearCache();
  }

  private boolean disposed = false;

  /**
   * Stops background work and releases all images. The renderer must not be used afterwards. Further calls do
   * nothing.
   */
  public void dispose() {
    characters.close();
    lighting.close();
    if (disposed) return;
    disposed = true;
    clearCache();
    setTimelineAccessor(null);
    currentState = null;
    projectRoot = null;
    images.setProjectRoot(null);
    characters.setProjectRoot(null);
  }

  /**
   * Draws a full-screen page about an error in the story, similar to the traceback screen of Ren'Py. It covers
   * everything that was drawn before and shows the cause, the line in the script and what the player can do.
   *
   * @param error error to show; for {@code null} nothing is drawn
   * @param width width of the canvas in pixels
   * @param height height of the canvas in pixels
   * @param mouseX horizontal position of the mouse, to highlight a button
   * @param mouseY vertical position of the mouse, to highlight a button
   * @return button under the mouse: 0 for Continue, 1 for Reload, 2 for Copy Details, or -1 for none
   */
  public int renderErrorOverlay(com.jvn.core.vn.VnErrorOverlay error,
                                 double width, double height,
                                 double mouseX, double mouseY) {
    return errorScreen.render(error, width, height, mouseX, mouseY);
  }
}
