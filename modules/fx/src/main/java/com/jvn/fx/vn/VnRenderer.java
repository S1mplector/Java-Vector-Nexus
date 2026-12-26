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
 * Renders visual novel elements using JavaFX Canvas
 */
public class VnRenderer {
  /**
   * Sets who is told where dialogue and choices are drawn, or {@code null} for nobody. The editor uses this.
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
  private long animationTime = 0;
  private AudioFacade audioFacade;
  private VnUiLayoutSpec uiLayout;
  private VnUiStyleSpec uiStyle = VnUiStyleSpec.defaults();
  private AccessibilityThemeLoader accessibilityTheme = AccessibilityThemeLoader.load("none");
  private String appliedAccessibilityThemeName = "none";
  private VnCharacterSceneAccessor timelineAccessor;
  private double characterHeightFactor = VnUiAppearance.DEFAULT_CHARACTER_HEIGHT_FACTOR;
  private double characterBaselineY = VnUiAppearance.DEFAULT_CHARACTER_BASELINE_Y;

  private final TextToSpeechService tts = ServiceLoader.load(TextToSpeechService.class)
      .findFirst().orElseGet(NoopTextToSpeechService::new);
  private String lastTtsNodeId = null;
  private boolean textToSpeechEnabled;
  private double appliedUiFontScale = 1.0;

  /** Sets where the changes that timelines make to characters are read from, or {@code null} for none. */
  public void setTimelineAccessor(VnCharacterSceneAccessor accessor) {
    this.timelineAccessor = accessor;
    characters.setTimelineAccessor(accessor);
  }
  /** Sets the audio whose spectrum the music visualizer shows. */
  public void setAudioFacade(AudioFacade facade) { this.audioFacade = facade; }

  private static final String VAR_CHARACTER_HEIGHT_FACTOR = "ui.characterHeightFactor";
  private static final String VAR_CHARACTER_BASELINE_Y = "ui.characterBaselineY";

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
  private final List<LayeredSceneDraw> reusableLayeredDraws = new ArrayList<>();
  private final com.jvn.core.diagnostics.DrawCallStats drawCallStats = new com.jvn.core.diagnostics.DrawCallStats();

  /**
   * Creates a renderer and loads the running game's layout. Call {@link #dispose()} when it is no longer
   * needed.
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
   * Sets the folder from which images, fonts and the layout are loaded, or {@code null} for the game's
   * assets. If it changes, everything is loaded again.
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

  /** Returns the positions of dialogue and choices. */
  public VnUiLayoutSpec getUiLayout() {
    return uiLayout;
  }

  /** Removes all particles, for example after a jump in the story. */
  public void resetParticleState() {
    particles.reset();
  }

  /** Sets the positions of dialogue and choices. {@code null} means the defaults. */
  public void setUiLayout(VnUiLayoutSpec layout) {
    this.uiLayout = layout == null ? VnUiLayoutSpec.defaults() : layout;
    applyUiStyle(uiStyle);
  }

  /** Returns the look of dialogue and choices, before the accessibility theme is applied. */
  public VnUiStyleSpec getUiStyle() {
    return uiStyle;
  }

  /** Sets the look of dialogue and choices. {@code null} means the defaults. */
  public void setUiStyle(VnUiStyleSpec style) {
    this.uiStyle = style == null ? VnUiStyleSpec.defaults() : style;
    applyUiStyle(this.uiStyle);
  }

  /** Sets the accessibility theme by name. Its values take precedence over the style. */
  public void setAccessibilityTheme(String themeName) {
    this.appliedAccessibilityThemeName = normalizeAccessibilityThemeName(themeName);
    this.accessibilityTheme = AccessibilityThemeLoader.load(appliedAccessibilityThemeName);
    applyUiStyle(this.uiStyle);
  }

  /** Returns the buttons at the text box. The list can't be changed. */
  public List<VnUiActionButtonSpec> getTextBoxButtons() {
    return dialogue.getButtons();
  }

  /** Sets the buttons at the text box. {@code null} means none. */
  public void setTextBoxButtons(List<VnUiActionButtonSpec> buttons) {
    dialogue.setButtons(buttons);
  }

  /** Loads theme, layout, style and text box buttons again, replacing those that were set. */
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

  /** Returns how much the last frame drew. The object is reused by the next frame. */
  public com.jvn.core.diagnostics.DrawCallStats getDrawCallStats() {
    return drawCallStats;
  }

  /**
   * Draws the story without mouse effects. Must be called on the JavaFX thread.
   *
   * @param width width in pixels
   * @param height height in pixels
   */
  public void render(VnState state, VnScenario scenario, double width, double height) {
    renderFrame(state, scenario, width, height, Double.NaN, Double.NaN);
  }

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

    List<VnCharacterRenderer.Entry> orderedCharacters = characters.ordered(state);
    VnAudioVisualizer.Settings visualizerSettings = VnAudioVisualizer.Settings.from(currentState);
    characters.beginFrame(new VnCharacterRenderer.Frame(
        state, scenario, width, height, characterHeightFactor, characterBaselineY, animationTime));
    try {
      renderLayeredScene(orderedCharacters, state, width, height, visualizerSettings);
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

  /** Slides and wipes between two backgrounds are complete without the black panel used for one background. */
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

  /** What text-to-speech reads for a line. */
  String spokenText(DialogueLine line) {
    String text = TextParser.stripTags(resolveRuntimeText(line.getText()));
    String speaker = TextParser.stripTags(resolveRuntimeText(line.getSpeakerName()));
    return speaker.isBlank() ? text : speaker + ". " + text;
  }

  /** Chooses the dialogue line rendered over the current non-dialogue action. */
  static DialogueLine displayedDialogue(VnState state) {
    if (state == null) return null;
    VnNode currentNode = state.getCurrentNode();
    return currentNode != null && currentNode.getType() == VnNodeType.DIALOGUE
        ? currentNode.getDialogue()
        : state.getRetainedDialogue();
  }

  /**
   * Draws the story and highlights the button or choice under the mouse. Must be called on the JavaFX thread.
   *
   * @param width width in pixels
   * @param height height in pixels
   * @param mouseX horizontal position of the mouse in the same coordinates, or NaN for no mouse
   * @param mouseY vertical position of the mouse, or NaN
   */
  public void render(VnState state, VnScenario scenario, double width, double height, double mouseX, double mouseY) {
    renderFrame(state, scenario, width, height, mouseX, mouseY);
  }

  /** Draws the story without moving time-based effects on, as a background for menus. */
  public void renderFrozen(VnState state, VnScenario scenario, double width, double height) {
    boolean previous = freezeTransientEffects;
    freezeTransientEffects = true;
    try {
      render(state, scenario, width, height);
    } finally {
      freezeTransientEffects = previous;
    }
  }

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

  private String resolveBackgroundPath(VnBackground background, VnStagePreset stage) {
    if (stage != null && stage.getBackgroundTag() != null && !stage.getBackgroundTag().isBlank()) {
      return stage.getBackgroundTag();
    }
    return background == null ? null : background.getImagePath();
  }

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
      draws.add(new LayeredSceneDraw(entry.layerOrder(), i, () -> characters.render(entry)));
    }

    draws.add(new LayeredSceneDraw(visualizerSettings.zIndex(), 10_000, () ->
        audioVisualizer.render(audioFacade, width, height,
            dialogue.computeTextBoxGeometry(width, height).y(), visualizerSettings)));

    if (particles.prepare(state, width, height, freezeTransientEffects)) {
      draws.add(new LayeredSceneDraw(particles.layer(), 20_000, () -> particles.render(width, height)));
    }

    draws.sort(java.util.Comparator
        .comparingInt((LayeredSceneDraw item) -> item.z)
        .thenComparingInt(item -> item.order));

    for (LayeredSceneDraw draw : draws) {
      draw.action.run();
    }
  }

  private static final class LayeredSceneDraw {
    final int z;
    final int order;
    final Runnable action;

    LayeredSceneDraw(int z, int order, Runnable action) {
      this.z = z;
      this.order = order;
      this.action = action;
    }
  }

  /** Splits the image of an expression into the paths of its layers, the lowest first. */
  public static List<String> parseLayerPaths(String imagePathSpec) {
    return VnSpriteImages.parseLayerPaths(imagePathSpec);
  }

  private VnStagePreset resolveActiveStagePreset(VnState state, VnScenario scenario) {
    if (state == null || scenario == null) return null;
    String stageId = state.getActiveStagePresetId();
    if (stageId == null || stageId.isBlank()) return null;
    return scenario.getStagePreset(stageId);
  }

  /** Draw the spectrum bars as a quiet layer over the title artwork. */
  public void renderTitleAudioVisualizer(AudioFacade audio, double width, double height, double opacity) {
    audioVisualizer.renderTitle(audio, width, height, opacity);
  }

  private void applyUiStyle(VnUiStyleSpec style) {
    appearance = new VnUiAppearance(style == null ? VnUiStyleSpec.defaults() : style,
        interfaceTheme, accessibilityTheme, appliedUiFontScale, projectRoot, images::load);
    characterHeightFactor = appearance.characterHeightFactor;
    characterBaselineY = appearance.characterBaselineY;
    dialogue.setStyle(uiLayout, appearance);
    choiceMenu.setStyle(uiLayout, appearance);
  }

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

  private static String normalizeAccessibilityThemeName(String themeName) {
    return themeName == null || themeName.isBlank()
        ? "none"
        : themeName.trim().toLowerCase(Locale.ROOT);
  }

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

  private void renderEnd(double width, double height) {
    gc.setFill(VnUiAppearance.TEXT_COLOR);
    gc.setFont(Font.font(appearance.nameFont.getFamily(), FontWeight.BOLD, 32));
    String text = "End";
    gc.fillText(text, width / 2 - 30, height / 2);
  }

  private double computeTextWidth(String text, Font font) {
    return textMetrics.width(text, font);
  }

  private double computeTextAscent(Font font) {
    return textMetrics.ascent(font);
  }

  private double computeTextHeight(Font font) {
    return textMetrics.height(font);
  }

  private String resolveRuntimeText(String text) {
    if (text == null) return "";
    String translated = Localization.translateText(text);
    if (currentState == null) return translated;
    return VnVariableInterpolator.interpolate(translated, currentState.getVariables());
  }

  /**
   * Moves the time for text and particle animations on.
   *
   * @param deltaMs time passed in milliseconds
   */
  public void updateAnimation(long deltaMs) {
    animationTime += deltaMs;
  }

  /** Returns the index of the choice at a point, or -1 if there is none. */
  public int getHoveredChoiceIndex(List<Choice> choices, double width, double height, double mouseX, double mouseY) {
    return choiceMenu.hoveredIndex(choices, width, height, mouseX, mouseY);
  }

  /** Returns the text box button at a point, or {@code null} if there is none. */
  public VnUiActionButtonSpec getHoveredTextBoxButton(VnState state, double width, double height, double mouseX, double mouseY) {
    return dialogue.hoveredButton(state, width, height, mouseX, mouseY);
  }

  private VnOverlayRenderer.FontFamilies overlayFonts() {
    return new VnOverlayRenderer.FontFamilies(appearance.nameFont.getFamily(), appearance.dialogueFont.getFamily(), appearance.choiceFont.getFamily());
  }

  /** Returns the overlay screen button at a point, or {@code null} if there is none. */
  public VnOverlayButtonSpec getHoveredOverlayButton(VnState state, double width, double height, double mouseX, double mouseY) {
    return overlays.hoveredButton(state, width, height, mouseX, mouseY);
  }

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

  /** Returns the fill levels of the image caches, for diagnostics. */
  public List<com.jvn.core.diagnostics.RunTelemetry.Cache> inspectImageCaches() {
    return List.of(images.imageCache.inspect("Sprite and UI images"), images.backgroundImageCache.inspect("Background images"),
        characters.sprites.compositeSpriteCache.inspect("Sprite composites"), lighting.stageBackgroundCache.inspect("Lit backgrounds"),
        lighting.stageCharacterCache.inspect("Lit characters"), lighting.stageSourcePixels.inspect("Lighting source pixels"));
  }

  /** Copy keys on the render thread before the inspector walks the project on a worker. */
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

  private void clearImages() {
    images.clear();
    characters.clear();
    lighting.clear();
  }

  /** Drops all loaded images and measurements, so that changed files are read again. */
  public void clearCache() {
    clearImages();
    particles.clearCache();
    textMetrics.clear();
    styledText.clearCache();
    transitions.clearCache();
  }

  private boolean disposed = false;

  /** Releases all images and background work. The renderer can't be used afterwards. */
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
   * Renders a full-screen error overlay, similar to Ren'Py's traceback screen.
   * Covers everything and shows error details with action buttons.
   *
   * @param error   the error data to display
   * @param width   canvas width
   * @param height  canvas height
   * @param mouseX  mouse x for button hover
   * @param mouseY  mouse y for button hover
   * @return index of hovered button (0=Continue, 1=Reload, 2=Copy Details) or -1
   */
  public int renderErrorOverlay(com.jvn.core.vn.VnErrorOverlay error,
                                 double width, double height,
                                 double mouseX, double mouseY) {
    return errorScreen.render(error, width, height, mouseX, mouseY);
  }
}
