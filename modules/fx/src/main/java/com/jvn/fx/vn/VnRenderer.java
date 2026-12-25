package com.jvn.fx.vn;

import static com.jvn.fx.vn.VnStateVariables.readDoubleVariable;

import java.io.File;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.jvn.core.accessibility.AccessibilityThemeLoader;
import com.jvn.core.accessibility.NoopTextToSpeechService;
import com.jvn.core.accessibility.TextToSpeechService;
import com.jvn.core.assets.AssetCatalog;
import com.jvn.core.assets.FilesystemAssetManager;
import com.jvn.core.assets.AssetType;
import com.jvn.core.assets.BoundedImageCache;
import com.jvn.core.animation.TimelineDrivenEntity;
import com.jvn.core.audio.AudioFacade;
import com.jvn.core.config.VnConfig;
import com.jvn.core.localization.Localization;
import com.jvn.core.math.Scalars;
import com.jvn.core.scene2d.Entity2D;
import com.jvn.core.scene2d.RenderDiagnostics;
import com.jvn.core.scene2d.Sprite2D;
import com.jvn.fx.scene2d.MissingAssetPlaceholder;
import com.jvn.core.vn.CharacterPosition;
import com.jvn.core.vn.Choice;
import com.jvn.core.vn.DialogueLine;
import com.jvn.core.vn.DialoguePresentationMode;
import com.jvn.core.vn.EyeFocusResolver;
import com.jvn.core.vn.LayeredCharacterResolver;
import com.jvn.core.vn.VnBackground;
import com.jvn.core.vn.VnCharacter;
import com.jvn.core.vn.VnCharacterSceneAccessor;
import com.jvn.core.vn.VnEyeFocusProfile;
import com.jvn.core.vn.VnEyeFocusProfileStore;
import com.jvn.core.vn.VnNode;
import com.jvn.core.vn.VnNodeType;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnSettings;
import com.jvn.core.vn.VnState;
import com.jvn.core.vn.VnTransition;
import com.jvn.core.vn.VnVariableInterpolator;
import com.jvn.core.vn.stage.VnStagePreset;
import com.jvn.core.vn.ui.VnOverlayButtonSpec;
import com.jvn.core.vn.ui.VnUiActionButtonSpec;
import com.jvn.core.vn.ui.VnUiLayoutLoader;
import com.jvn.core.vn.ui.VnUiLayoutSpec;
import com.jvn.core.vn.ui.VnUiStyleSpec;
import com.jvn.fx.RenderThreadGuard;
import com.jvn.fx.FxImageMemory;
import com.jvn.fx.menu.MenuTheme;
import com.jvn.fx.ui.FxTextMetrics;

import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import com.jvn.fx.ui.RenderedBoundsListener;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/**
 * Renders visual novel elements using JavaFX Canvas
 */
public class VnRenderer {
  public void setRenderedBoundsListener(RenderedBoundsListener listener) {
    dialogue.setRenderedBoundsListener(listener);
    choiceMenu.setRenderedBoundsListener(listener);
  }

  private static final Logger log = LoggerFactory.getLogger(VnRenderer.class);
  private static final long MIB = 1024L * 1024L;
  static final long SOURCE_IMAGE_CACHE_BUDGET_BYTES = 96L * MIB;
  static final long COMPOSITE_SPRITE_CACHE_BUDGET_BYTES = 96L * MIB;
  static final long BACKGROUND_IMAGE_CACHE_BUDGET_BYTES = 48L * MIB;
  static final long STAGE_BACKGROUND_CACHE_BUDGET_BYTES = 48L * MIB;
  static final long STAGE_CHARACTER_CACHE_BUDGET_BYTES = 64L * MIB;

  private final GraphicsContext gc;
  private AssetCatalog projectAssets = new AssetCatalog();
  private MenuTheme interfaceTheme = MenuTheme.defaults();
  private final BoundedImageCache<Image> imageCache = new BoundedImageCache<>(
      VnConfig.defaults().getImageCacheMaxEntries(), SOURCE_IMAGE_CACHE_BUDGET_BYTES, FxImageMemory::estimatedBytes);
  // Layer sources are transient working data while a composite is assembled. Keeping completed
  // sprites in the same cache lets full-canvas layers evict the composite that they just built,
  // forcing expensive Canvas snapshots again on every frame in projects with several characters.
  private final BoundedImageCache<Image> compositeSpriteCache = new BoundedImageCache<>(
      64, COMPOSITE_SPRITE_CACHE_BUDGET_BYTES, FxImageMemory::estimatedBytes);
  // Backgrounds must remain resident while expression changes churn through full-canvas sprite
  // layers. Reloading them asynchronously leaves the cleared canvas black for a frame.
  private final BoundedImageCache<Image> backgroundImageCache = new BoundedImageCache<>(
      16, BACKGROUND_IMAGE_CACHE_BUDGET_BYTES, FxImageMemory::estimatedBytes);
  private final BoundedImageCache<Image> stageBackgroundCache = new BoundedImageCache<>(
      16, STAGE_BACKGROUND_CACHE_BUDGET_BYTES, FxImageMemory::estimatedBytes);
  private final BoundedImageCache<Image> stageCharacterCache = new BoundedImageCache<>(
      64, STAGE_CHARACTER_CACHE_BUDGET_BYTES, FxImageMemory::estimatedBytes);
  private final VnStageRenderJobs stageRenderJobs = new VnStageRenderJobs();
  private final BoundedImageCache<VnStageLightingSupport.PixelData> stageSourcePixels = new BoundedImageCache<>(
      24, 32L * MIB, data -> (long) data.width() * data.height() * 4);
  private VnStagePreset lightingStage;
  private double lightingWidth;
  private double lightingHeight;
  private int lightingDrawSlot;

  // Independently transformed layers are a live render working set, not ordinary reusable source
  // data. Keep exactly the layers used by consecutive frames resident so two large layered
  // characters cannot evict and synchronously reload one another through imageCache every frame.
  private final FrameRetainedCache<Image> timelineLayerWorkingSet = new FrameRetainedCache<>();
  // Character definitions and target spellings are immutable. Do not rebuild their alias/group
  // topology every animation frame; proxies and their transforms are still resolved live.
  private record LayerMetadataKey(VnCharacter character, String expression, String characterId) {}
  private static final class LayerMetadata {
    final Map<String, List<String>> targetNames = new HashMap<>();
    final Map<List<String>, List<SpriteLayer>> expressions = new HashMap<>();
  }
  private final Map<LayerMetadataKey, LayerMetadata> layerMetadataCache =
      new LinkedHashMap<>(16, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<LayerMetadataKey, LayerMetadata> eldest) {
          return size() > 16;
        }
      };

  private LayerMetadata layerMetadata(VnCharacter character, String expression, String characterId) {
    return layerMetadataCache.computeIfAbsent(new LayerMetadataKey(character, expression, characterId),
        ignored -> new LayerMetadata());
  }

  private final FxTextMetrics textMetrics = new FxTextMetrics();
  private final VnStyledText styledText;

  private VnState currentState;
  private long animationTime = 0;
  private final com.jvn.fx.image.FxImageEffectCache imageEffects = new com.jvn.fx.image.FxImageEffectCache();
  private com.jvn.core.assets.CharacterImageEffect characterEffect = com.jvn.core.assets.CharacterImageEffect.NONE;
  private AudioFacade audioFacade;
  private VnUiLayoutSpec uiLayout;
  private VnUiStyleSpec uiStyle = VnUiStyleSpec.defaults();
  private AccessibilityThemeLoader accessibilityTheme = AccessibilityThemeLoader.load("none");
  private String appliedAccessibilityThemeName = "none";
  private VnCharacterSceneAccessor timelineAccessor;
  private Map<String, VnEyeFocusProfile> eyeFocusProfiles;
  private double characterHeightFactor = VnUiAppearance.DEFAULT_CHARACTER_HEIGHT_FACTOR;
  private double characterBaselineY = VnUiAppearance.DEFAULT_CHARACTER_BASELINE_Y;

  private final TextToSpeechService tts = ServiceLoader.load(TextToSpeechService.class)
      .findFirst().orElseGet(NoopTextToSpeechService::new);
  private String lastTtsNodeId = null;
  private boolean textToSpeechEnabled;
  private double appliedUiFontScale = 1.0;

  public void setTimelineAccessor(VnCharacterSceneAccessor accessor) { this.timelineAccessor = accessor; }
  public void setAudioFacade(AudioFacade facade) { this.audioFacade = facade; }

  private static final int MAX_CACHED_LAYER_PATH_SPECS = 256;
  // Position is bucketed to this grid (in scene pixels) when building the stage-lighting
  // cache key, so idle-bob/breathing jitter of a few pixels reuses the last lit bitmap
  // instead of forcing a full per-pixel relight every frame. Lighting falloff is smooth
  // over distances far larger than this, so the visual difference is imperceptible; any
  // movement crossing a bucket boundary still relights correctly.
  private static final double LIGHTING_CACHE_POSITION_GRID_PX = 4.0;
  private static final String VAR_CHARACTER_HEIGHT_FACTOR = "ui.characterHeightFactor";
  private static final String VAR_CHARACTER_BASELINE_Y = "ui.characterBaselineY";

  private boolean freezeTransientEffects;
  private final VnParticleLayer particles;
  private final VnAudioVisualizer audioVisualizer;
  private final VnTransitionRenderer transitions;
  private final VnOverlayRenderer overlays;
  private final VnErrorScreen errorScreen;
  private final VnDialogueRenderer dialogue;
  private final VnChoiceRenderer choiceMenu;
  private VnUiAppearance appearance;
  
  // Reusable per-frame lists to reduce GC pressure (cleared + re-populated each frame)
  private final List<CharacterRenderEntry> reusableCharacterEntries = new ArrayList<>();
  private final List<LayeredSceneDraw> reusableLayeredDraws = new ArrayList<>();
  private final com.jvn.core.diagnostics.DrawCallStats drawCallStats = new com.jvn.core.diagnostics.DrawCallStats();
  // Expression path specifications are immutable for a rendered scenario. Caching their
  // layer lists avoids splitting and allocating once per character on every frame.
  private final Map<String, List<String>> layerPathCache = new HashMap<>();

  public VnRenderer(GraphicsContext gc) {
    this.gc = gc;
    this.particles = new VnParticleLayer(gc, drawCallStats);
    this.audioVisualizer = new VnAudioVisualizer(gc, drawCallStats);
    this.styledText = new VnStyledText(gc, textMetrics);
    this.transitions = new VnTransitionRenderer(gc, this::loadBackgroundImage);
    this.overlays = new VnOverlayRenderer(gc, textMetrics, this::loadImage, this::resolveRuntimeText);
    this.errorScreen = new VnErrorScreen(gc, textMetrics);
    this.dialogue = new VnDialogueRenderer(gc, textMetrics, styledText, this::loadImage, this::resolveRuntimeText);
    this.choiceMenu = new VnChoiceRenderer(gc, textMetrics, styledText, this::resolveRuntimeText);
    reloadUiLayout();
  }

  // Optional base directory used to resolve asset paths from filesystem (editor preview)
  private File projectRoot;
  public void setProjectRoot(File root) {
    if (java.util.Objects.equals(this.projectRoot, root)) return;
    this.projectRoot = root;
    projectAssets = root == null ? new AssetCatalog() : new AssetCatalog(new FilesystemAssetManager(root.toPath()));
    overlays.setAssets(projectAssets);
    this.eyeFocusProfiles = null;
    imageCache.clear();
    imageEffects.clear();
    effectFrameIds.clear();
    compositeSpriteCache.clear();
    timelineLayerWorkingSet.clear();
    layerMetadataCache.clear();
    backgroundImageCache.clear();
    particles.setProjectRoot(root);
    stageBackgroundCache.clear();
    stageCharacterCache.clear();
    stageSourcePixels.clear();
    stageRenderJobs.clear();
    characterRigStage = null;
    characterRig = null;
    stageOverlays.clear();
    layerPathCache.clear();
    reloadUiLayout();
  }

  public VnUiLayoutSpec getUiLayout() {
    return uiLayout;
  }

  public void resetParticleState() {
    particles.reset();
  }

  public void setUiLayout(VnUiLayoutSpec layout) {
    this.uiLayout = layout == null ? VnUiLayoutSpec.defaults() : layout;
    applyUiStyle(uiStyle);
  }

  public VnUiStyleSpec getUiStyle() {
    return uiStyle;
  }

  public void setUiStyle(VnUiStyleSpec style) {
    this.uiStyle = style == null ? VnUiStyleSpec.defaults() : style;
    applyUiStyle(this.uiStyle);
  }

  public void setAccessibilityTheme(String themeName) {
    this.appliedAccessibilityThemeName = normalizeAccessibilityThemeName(themeName);
    this.accessibilityTheme = AccessibilityThemeLoader.load(appliedAccessibilityThemeName);
    applyUiStyle(this.uiStyle);
  }

  public List<VnUiActionButtonSpec> getTextBoxButtons() {
    return dialogue.getButtons();
  }

  public void setTextBoxButtons(List<VnUiActionButtonSpec> buttons) {
    dialogue.setButtons(buttons);
  }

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
   * Render the complete VN scene
   */
  public com.jvn.core.diagnostics.DrawCallStats getDrawCallStats() {
    return drawCallStats;
  }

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
    if (activeStage != lightingStage || lightingWidth != width || lightingHeight != height) {
      stageRenderJobs.clear();
      lightingStage = activeStage;
      lightingWidth = width;
      lightingHeight = height;
    }
    stageRenderJobs.collect();
    lightingDrawSlot = 0;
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

    List<CharacterRenderEntry> orderedCharacters = orderedCharacterEntries(state);
    VnAudioVisualizer.Settings visualizerSettings = VnAudioVisualizer.Settings.from(currentState);
    timelineLayerWorkingSet.beginFrame();
    try {
      renderLayeredScene(orderedCharacters, state, scenario, activeStage, width, height, visualizerSettings);
    } finally {
      timelineLayerWorkingSet.endFrame();
    }
    renderStageLightOverlays(activeStage, width, height, VnStagePreset.LightLayer.FOREGROUND);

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
          String spokenText = resolveRuntimeText(currentNode.getDialogue().getText());
          String speaker = resolveRuntimeText(currentNode.getDialogue().getSpeakerName());
          if (speaker != null && !speaker.isBlank()) {
            spokenText = speaker + ". " + spokenText;
          }
          tts.speak(spokenText, Locale.getDefault());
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
              state.getFocusedChoiceIndex() >= 0 ? state.getFocusedChoiceIndex() :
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

  /** Chooses the dialogue line rendered over the current non-dialogue action. */
  static DialogueLine displayedDialogue(VnState state) {
    if (state == null) return null;
    VnNode currentNode = state.getCurrentNode();
    return currentNode != null && currentNode.getType() == VnNodeType.DIALOGUE
        ? currentNode.getDialogue()
        : state.getRetainedDialogue();
  }

  /**
   * Render with mouse hover support for choices
   */
  public void render(VnState state, VnScenario scenario, double width, double height, double mouseX, double mouseY) {
    renderFrame(state, scenario, width, height, mouseX, mouseY);
  }

  public void renderFrozen(VnState state, VnScenario scenario, double width, double height) {
    boolean previous = freezeTransientEffects;
    freezeTransientEffects = true;
    try {
      render(state, scenario, width, height);
    } finally {
      freezeTransientEffects = previous;
    }
  }

  private int positionOrdinal(CharacterPosition position) {
    if (position == null) return 0;
    return position.getOrdinal();
  }

  private void renderBackground(VnBackground background, VnStagePreset stage, double width, double height, String timelineEntityId) {
    String backgroundPath = resolveBackgroundPath(background, stage);
    if (backgroundPath == null || backgroundPath.isBlank()) return;
    drawCallStats.incrementOther();
    Image img = loadBackgroundImage(backgroundPath);
    com.jvn.core.scene2d.Entity2D proxy = timelineAccessor != null
        && background != null
        && (stage == null || stage.getBackgroundTag() == null || stage.getBackgroundTag().isBlank())
        ? timelineAccessor.getProxy(timelineEntityId != null ? timelineEntityId : background.getId())
        : null;
    if (img != null) {
      if (proxy != null && !proxy.isVisible()) return;
      Image plate = stage != null && stage.hasBackgroundLighting()
          ? stageBackgroundImage(backgroundPath, img, stage, width, height) : img;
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

  private Image stageBackgroundImage(String backgroundPath, Image img, VnStagePreset stage, double width, double height) {
    String slot = "background|" + backgroundPath;
    String key = slot + "|stage:" + stage.getCacheToken() + "|size:" + Math.round(width) + "x" + Math.round(height);
    Image lit = stageBackgroundCache.get(key);
    if (lit == null && freezeTransientEffects) {
      var raster = VnStageLightingSupport.shadeBackground(stagePixels(img), stage, width, height);
      if (raster != null) {
        lit = raster.image();
        stageBackgroundCache.put(key, lit);
      }
    } else if (lit == null && stageRenderJobs.canSubmit(slot)) {
      var source = stagePixels(img);
      if (source != null) {
        stageRenderJobs.submit(slot, key, img, stageBackgroundCache,
            () -> VnStageLightingSupport.shadeBackground(source, stage, width, height));
      }
    }
    return lit != null ? lit : img;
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

  private List<CharacterRenderEntry> orderedCharacterEntries(VnState state) {
    Map<CharacterPosition, VnState.CharacterSlot> characters = state.getVisibleCharacters();

    reusableCharacterEntries.clear();
    for (Map.Entry<CharacterPosition, VnState.CharacterSlot> entry : characters.entrySet()) {
      reusableCharacterEntries.add(new CharacterRenderEntry(
          entry.getKey(),
          entry.getValue(),
          state.getCharacterVisual(entry.getKey()),
          positionOrdinal(entry.getKey())));
    }
    int detachedOrder = 1_000;
    for (VnState.DetachedCharacterSlot detached : state.getDetachedCharacters().values()) {
      if (detached == null || detached.getSlot() == null) continue;
      CharacterPosition basePosition = detached.getBasePosition();
      reusableCharacterEntries.add(new CharacterRenderEntry(
          basePosition,
          detached.getSlot(),
          detached.getVisual(),
          positionOrdinal(basePosition) + detachedOrder++));
    }
    reusableCharacterEntries.sort(
        java.util.Comparator
            .comparingInt((CharacterRenderEntry e) ->
                e.slot() != null ? e.slot().getLayerOrder() : 0)
            .thenComparingInt(CharacterRenderEntry::order)
    );
    return reusableCharacterEntries;
  }

  private void renderLayeredScene(
      List<CharacterRenderEntry> orderedCharacters,
      VnState state,
      VnScenario scenario,
      VnStagePreset stage,
      double width,
      double height,
      VnAudioVisualizer.Settings visualizerSettings) {

    reusableLayeredDraws.clear();
    List<LayeredSceneDraw> draws = reusableLayeredDraws;
    if (orderedCharacters != null) {
      for (int i = 0; i < orderedCharacters.size(); i++) {
        CharacterRenderEntry entry = orderedCharacters.get(i);
        VnState.CharacterSlot slot = entry.slot();
        int z = slot != null ? slot.getLayerOrder() : 0;
        draws.add(new LayeredSceneDraw(z, i, () -> renderCharacterEntry(entry, state, scenario, stage, width, height)));
      }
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

  private record SpriteLayer(
      String path,
      String layerId,
      List<String> targetNames,
      List<GroupLayerTarget> groupTargets,
      Image image
  ) {
    String targetName() {
      return targetNames == null || targetNames.isEmpty() ? null : targetNames.get(0);
    }
  }

  private record GroupLayerTarget(
      VnCharacter.LayerGroup group,
      List<String> targetNames
  ) {
  }

  private record LayerTransformTarget(
      Entity2D proxy,
      VnCharacter.LayerGroup group,
      boolean exact
  ) {
  }

  private record CharacterRenderEntry(
      CharacterPosition position,
      VnState.CharacterSlot slot,
      VnState.CharacterVisual visual,
      int order
  ) {
  }

  record LayerDrawPlanEntry(String layerId, String path, double alpha) {}

  /**
   * Builds a per-layer draw plan for an expression transition: unchanged layers draw once at
   * full alpha (no flicker), changed pairs crossfade, added layers fade in, removed layers fade out.
   */
  static List<LayerDrawPlanEntry> buildLayerCrossfadePlan(
      LayeredCharacterResolver.ExpressionLayerDiff diff,
      List<String> toLayerOrder,
      Map<String, String> fromLayerPathsById,
      Map<String, String> toLayerPathsById,
      double baseAlpha,
      double progress) {
    List<LayerDrawPlanEntry> plan = new ArrayList<>();
    for (String layerId : diff.unchangedLayerIds()) {
      String path = toLayerPathsById.get(layerId);
      if (path != null) plan.add(new LayerDrawPlanEntry(layerId, path, baseAlpha));
    }
    for (LayeredCharacterResolver.LayerChange change : diff.changedPairs()) {
      String fromPath = fromLayerPathsById.get(change.fromLayerId());
      if (fromPath != null) plan.add(new LayerDrawPlanEntry(change.fromLayerId(), fromPath, baseAlpha * (1.0 - progress)));
      String toPath = toLayerPathsById.get(change.toLayerId());
      if (toPath != null) plan.add(new LayerDrawPlanEntry(change.toLayerId(), toPath, baseAlpha * progress));
    }
    for (String layerId : diff.addedLayerIds()) {
      String path = toLayerPathsById.get(layerId);
      if (path != null) plan.add(new LayerDrawPlanEntry(layerId, path, baseAlpha * progress));
    }
    for (String layerId : diff.removedLayerIds()) {
      String path = fromLayerPathsById.get(layerId);
      if (path != null) plan.add(new LayerDrawPlanEntry(layerId, path, baseAlpha * (1.0 - progress)));
    }
    return plan;
  }

  private record EyeFocusDraw(
      boolean active,
      String selectedLayerId,
      String selectedPath,
      String selectedTargetName,
      String replacementSlotLayerId,
      double nudgeX,
      double nudgeY,
      Set<String> mappedLayerIds
  ) {
    static EyeFocusDraw inactive() {
      return new EyeFocusDraw(false, "", "", "", "", 0.0, 0.0, Set.of());
    }

    boolean isMappedLayer(String layerId) {
      return layerId != null && mappedLayerIds.contains(layerId);
    }
  }

  private void renderCharacterEntry(
      CharacterRenderEntry entry,
      VnState state,
      VnScenario scenario,
      VnStagePreset stage,
      double width,
      double height) {
    if (entry == null) return;
    try {
      characterEffect = state == null || entry.slot() == null ? com.jvn.core.assets.CharacterImageEffect.NONE
          : com.jvn.core.assets.CharacterImageEffect.from(state.getVariables(), entry.slot().getCharacterId());
    } catch (IllegalArgumentException invalid) {
      characterEffect = com.jvn.core.assets.CharacterImageEffect.NONE;
    }
    try { renderCharacterEntryWithEffect(entry, state, scenario, stage, width, height); }
    finally { characterEffect = com.jvn.core.assets.CharacterImageEffect.NONE; }
  }

  private void renderCharacterEntryWithEffect(CharacterRenderEntry entry, VnState state,
      VnScenario scenario, VnStagePreset stage, double width, double height) {
    CharacterPosition position = entry.position();
    VnState.CharacterSlot slot = entry.slot();
    if (slot == null) return;
    VnState.CharacterVisual visual = entry.visual();
    double alpha = visual != null ? visual.getAlpha() : 1.0;
    double offsetX = visual != null ? visual.getOffsetX() : 0.0;
    double offsetY = visual != null ? visual.getOffsetY() : 0.0;

    VnCharacter character = scenario.getCharacter(slot.getCharacterId());
    if (character != null) {
      String expression = slot.getExpression();
      String imagePath = character.getExpressionPath(expression);
      VnState.ExpressionTransition transition = state != null ? state.getExpressionTransition(slot) : null;
      if (transition != null && transition.appliesTo(expression)) {
        LayeredCharacterResolver.ExpressionLayerDiff layerDiff = transition.getLayerDiff();
        if (layerDiff != null) {
          renderLayeredExpressionCrossfade(layerDiff, transition, character, position,
              width, height, offsetX, offsetY, slot.getCharacterId(), state, scenario, stage, alpha);
          return;
        }
        String fromPath = character.getExpressionPath(transition.getFromExpression());
        String toPath = character.getExpressionPath(transition.getToExpression());
        if (fromPath != null && toPath != null) {
          preloadSpriteSource(fromPath);
          preloadSpriteSource(toPath);
          double progress = transition.getProgress();
          renderCharacterSpriteWithAlpha(
              fromPath, transition.getFromExpression(), character, position,
              width, height, offsetX, offsetY, slot.getCharacterId(), state, scenario, stage,
              alpha * (1.0 - progress));
          renderCharacterSpriteWithAlpha(
              toPath, transition.getToExpression(), character, position,
              width, height, offsetX, offsetY, slot.getCharacterId(), state, scenario, stage,
              alpha * progress);
          return;
        }
      }
      if (imagePath != null) {
        renderCharacterSpriteWithAlpha(imagePath, expression, character, position,
            width, height, offsetX, offsetY, slot.getCharacterId(), state, scenario, stage, alpha);
      }
    }
  }

  private void preloadSpriteSource(String imagePath) {
    if (imagePath == null || imagePath.isBlank()) return;
    List<String> layerPaths = layerPathsFor(imagePath);
    loadSpriteSourceImage(imagePath, layerPaths);
  }

  private void renderCharacterSpriteWithAlpha(
      String imagePath,
      String expression,
      VnCharacter character,
      CharacterPosition position,
      double width,
      double height,
      double offsetX,
      double offsetY,
      String characterId,
      VnState state,
      VnScenario scenario,
      VnStagePreset stage,
      double alpha) {
    if (imagePath == null || alpha <= 0.001) return;
    gc.save();
    if (alpha < 0.999) gc.setGlobalAlpha(alpha);
    applyGroupTransforms(characterId, state);
    renderCharacterSprite(imagePath, expression, character, position, width, height, offsetX, offsetY,
        characterId, state, scenario, stage);
    gc.restore();
  }

  private void renderLayeredExpressionCrossfade(
      LayeredCharacterResolver.ExpressionLayerDiff layerDiff,
      VnState.ExpressionTransition transition,
      VnCharacter character,
      CharacterPosition position,
      double width,
      double height,
      double offsetX,
      double offsetY,
      String characterId,
      VnState state,
      VnScenario scenario,
      VnStagePreset stage,
      double alpha) {
    String fromExpression = transition.getFromExpression();
    String toExpression = transition.getToExpression();
    Map<String, String> fromLayerPathsById = layerPathsById(character, fromExpression);
    Map<String, String> toLayerPathsById = layerPathsById(character, toExpression);
    List<String> toLayerOrder = character.getExpressionLayerIds(toExpression);

    String toImagePath = character.getExpressionPath(toExpression);
    List<String> toImageLayerPaths = layerPathsFor(toImagePath);
    Image reference = loadSpriteSourceImage(toImagePath, toImageLayerPaths);
    double spriteHeight = height * characterHeightFactor * characterScale(character);
    double spriteWidth = reference != null ? reference.getWidth() * (spriteHeight / reference.getHeight()) : spriteHeight * 0.5;
    double x = position.computeScreenX(width, spriteWidth) + offsetX;
    double y = position.computeScreenY(height, spriteHeight, characterBaselineY) + offsetY;

    List<LayerDrawPlanEntry> plan = buildLayerCrossfadePlan(
        layerDiff, toLayerOrder, fromLayerPathsById, toLayerPathsById, alpha, transition.getProgress());

    gc.save();
    applyGroupTransforms(characterId, state);
    for (LayerDrawPlanEntry planEntry : plan) {
      if (planEntry.alpha() <= 0.001) continue;
      Image layerImage = loadTimelineSpriteLayerImage(planEntry.path());
      if (layerImage == null) {
        String context = characterId + ":" + fromExpression + "->" + toExpression + ":" + planEntry.layerId();
        MissingAssetPlaceholder.report(gc, planEntry.path(), context, x, y, spriteWidth, spriteHeight);
        continue;
      }
      gc.save();
      if (planEntry.alpha() < 0.999) gc.setGlobalAlpha(planEntry.alpha());
      drawCharacterImage(layerImage, planEntry.path(), x, y, spriteWidth, spriteHeight, width, height, stage);
      gc.restore();
    }
    gc.restore();
  }

  /**
   * Warns once per missing character layer path so a blank/silhouette sprite is traceable
   * back to the offending character/expression/layer instead of failing silently.
   */
  static void reportMissingCharacterLayers(VnCharacter character, String characterId, String expression, String imagePath) {
    if (character == null) return;
    List<String> layerIds = character.getExpressionLayerIds(expression);
    if (layerIds.isEmpty()) {
      RenderDiagnostics.missingAsset(imagePath, characterId + ":" + expression);
      return;
    }
    List<String> layerPaths = parseLayerPaths(character.getExpressionPath(expression));
    for (int i = 0; i < layerIds.size(); i++) {
      String layerId = layerIds.get(i);
      String path = i < layerPaths.size() ? layerPaths.get(i) : character.getLayerPath(layerId);
      RenderDiagnostics.missingAsset(path == null ? imagePath : path, characterId + ":" + expression + ":" + layerId);
    }
  }

  private Map<String, String> layerPathsById(VnCharacter character, String expression) {
    List<String> layerIds = character.getExpressionLayerIds(expression);
    List<String> layerPaths = layerPathsFor(character.getExpressionPath(expression));
    Map<String, String> byId = new LinkedHashMap<>();
    for (int i = 0; i < layerIds.size(); i++) {
      String layerId = layerIds.get(i);
      String path = i < layerPaths.size() ? layerPaths.get(i) : character.getLayerPath(layerId);
      if (path != null) byId.put(layerId, path);
    }
    return byId;
  }

  private void applyGroupTransforms(String targetId, VnState state) {
    if (state == null || timelineAccessor == null) return;
    String parentId = state.getDynamicGroups().get(targetId);
    if (parentId == null) return;
    
    applyGroupTransforms(parentId, state);
    
    Entity2D proxy = timelineAccessor.getProxy(parentId);
    if (proxy != null) {
      double px = proxy.getX();
      double py = proxy.getY();
      gc.translate(px, py);
      if (proxy.getRotationDeg() != 0.0) gc.rotate(proxy.getRotationDeg());
      if (proxy.getScaleX() != 1.0 || proxy.getScaleY() != 1.0) gc.scale(proxy.getScaleX(), proxy.getScaleY());
    }
  }

  private void renderCharacterSprite(String imagePath, String expression, VnCharacter character, CharacterPosition position, double width, double height, double offsetX, double offsetY, String characterId, VnState state, VnScenario scenario, VnStagePreset stage) {
    List<String> layerPaths = layerPathsFor(imagePath);
    Image reference = loadSpriteSourceImage(imagePath, layerPaths);
    if (reference == null) {
      reportMissingCharacterLayers(character, characterId, expression, imagePath);
    }
    SpriteLayout spriteLayout = resolveSpriteLayout(
        reference == null ? 0.0 : reference.getWidth(),
        reference == null ? 0.0 : reference.getHeight(),
        width,
        height,
        characterHeightFactor,
        characterBaselineY,
        characterScale(character));
    double spriteHeight = spriteLayout.height();
    double spriteWidth = spriteLayout.width();
    double defaultX = position.computeScreenX(width, spriteWidth) + offsetX;
    double defaultY = position.computeScreenY(height, spriteHeight, spriteLayout.baselineY()) + offsetY;

    if (timelineAccessor != null && characterId != null) {
      Entity2D proxy = timelineAccessor.getProxy(characterId);
      if (proxy != null && hasTimelinePosition(proxy)) {
        double px = timelineDrawX(proxy, defaultX);
        double py = timelineDrawY(proxy, defaultY);
        boolean hasEyeFocus = state != null && state.getEyeFocusRequest(characterId) != null && layerPaths.size() > 1;
        if (hasEyeFocus && reference != null && renderTimelineDrivenLayers(
            character, expression, characterId, layerPaths, px, py, spriteWidth, spriteHeight, width, height, state, scenario, stage)) {
          return;
        }
        if (reference != null) {
          drawCharacterImage(reference, imagePath, px, py, spriteWidth, spriteHeight, width, height, stage);
        } else {
          gc.setFill(Color.rgb(200, 200, 200, 0.4));
          gc.fillRoundRect(px, py, spriteWidth, spriteHeight, 20, 20);
        }
        return;
      }
      if (reference != null && renderTimelineDrivenLayers(
          character, expression, characterId, layerPaths, defaultX, defaultY, spriteWidth, spriteHeight, width, height, state, scenario, stage)) {
        return;
      }
    } else if (reference != null && renderTimelineDrivenLayers(
        character, expression, characterId, layerPaths, defaultX, defaultY, spriteWidth, spriteHeight, width, height, state, scenario, stage)) {
      return;
    }
    double resolvedX = timelineDisplacementFallbackX(defaultX, state, characterId, offsetX);
    double resolvedY = timelineDisplacementFallbackY(defaultY, state, characterId, offsetY);
    if (reference == null) {
      // Draw placeholder silhouette box
      gc.setFill(Color.rgb(200, 200, 200, 0.4));
      gc.fillRoundRect(resolvedX, resolvedY, spriteWidth, spriteHeight, 20, 20);
      gc.setStroke(Color.WHITE);
      gc.setLineWidth(2);
      gc.strokeRoundRect(resolvedX, resolvedY, spriteWidth, spriteHeight, 20, 20);
      return;
    }

    drawCharacterImageWithTimelineTransform(reference, imagePath, resolvedX, resolvedY, spriteWidth, spriteHeight, width, height, stage, state, characterId);
  }

  private void drawCharacterImageWithTimelineTransform(
      Image image,
      String imagePath,
      double x,
      double y,
      double width,
      double height,
      double canvasWidth,
      double canvasHeight,
      VnStagePreset stage,
      VnState state,
      String characterId) {
    VnState.TimelineTransform transform = state == null ? null : state.getTimelineTransform(characterId);
    if (transform == null || !hasRenderableTimelineTransform(transform)) {
      drawCharacterImage(image, imagePath, x, y, width, height, canvasWidth, canvasHeight, stage);
      return;
    }

    double originX = transform.hasPivotX() ? transform.getPivotX() : 0.5;
    double originY = transform.hasPivotY() ? transform.getPivotY() : 1.0;
    double scaleX = transform.hasScaleX() ? transform.getScaleX() : 1.0;
    double scaleY = transform.hasScaleY() ? transform.getScaleY() : 1.0;
    double rotation = transform.hasRotation() ? transform.getRotationDeg() : 0.0;
    double pivotX = x + originX * width;
    double pivotY = y + originY * height;

    gc.save();
    gc.translate(pivotX, pivotY);
    if (Math.abs(rotation) > 1e-6) gc.rotate(rotation);
    if (Math.abs(scaleX - 1.0) > 1e-6 || Math.abs(scaleY - 1.0) > 1e-6) gc.scale(scaleX, scaleY);
    gc.translate(-pivotX, -pivotY);
    drawCharacterImage(image, imagePath, x, y, width, height, canvasWidth, canvasHeight, stage);
    gc.restore();
  }

  private boolean hasRenderableTimelineTransform(VnState.TimelineTransform transform) {
    if (transform == null) return false;
    return (transform.hasScaleX() && Math.abs(transform.getScaleX() - 1.0) > 1e-6)
        || (transform.hasScaleY() && Math.abs(transform.getScaleY() - 1.0) > 1e-6)
        || (transform.hasRotation() && Math.abs(transform.getRotationDeg()) > 1e-6);
  }

  private double timelineDisplacementFallbackX(double defaultX, VnState state, String characterId, double visualOffsetX) {
    VnState.TimelineDisplacement displacement = state == null ? null : state.getTimelineDisplacement(characterId);
    if (displacement == null || !displacement.hasX() || Math.abs(visualOffsetX) > 1e-6) return defaultX;
    return defaultX + displacement.getX();
  }

  private double timelineDisplacementFallbackY(double defaultY, VnState state, String characterId, double visualOffsetY) {
    VnState.TimelineDisplacement displacement = state == null ? null : state.getTimelineDisplacement(characterId);
    if (displacement == null || !displacement.hasY() || Math.abs(visualOffsetY) > 1e-6) return defaultY;
    return defaultY + displacement.getY();
  }

  private boolean renderTimelineDrivenLayers(
      VnCharacter character,
      String expression,
      String characterId,
      List<String> layerPaths,
      double defaultX,
      double defaultY,
      double spriteWidth,
      double spriteHeight,
      double canvasWidth,
      double canvasHeight,
      VnState state,
      VnScenario scenario,
      VnStagePreset stage
  ) {
    if (layerPaths == null || layerPaths.size() <= 1) return false;
    List<SpriteLayer> layers = spriteLayers(character, expression, characterId, layerPaths);
    Map<String, Entity2D> inferredReplacementProxies = inferredReplacementProxies(
        character, characterId, expression, layers);
    EyeFocusDraw eyeFocus = resolveEyeFocusDraw(
        state, scenario, character, expression, characterId, layers,
        defaultX, defaultY, spriteWidth, spriteHeight, canvasWidth, canvasHeight);
    boolean hasLayerProxy = false;
    if (timelineAccessor != null) {
      for (SpriteLayer layer : layers) {
        if (layer != null && hasAnyLayerTransformProxy(layer, inferredReplacementProxies)) {
          hasLayerProxy = true;
          break;
        }
      }
    }
    if (!hasLayerProxy && !eyeFocus.active()) return false;

    for (SpriteLayer layer : layers) {
      if (layer == null) continue;
      Image layerImage = isLoadedImage(layer.image())
          ? layer.image()
          : loadTimelineSpriteLayerImage(layer.path());
      if (!isLoadedImage(layerImage)) {
        MissingAssetPlaceholder.report(gc, layer.path(), "layer:" + layer.layerId(), defaultX, defaultY, spriteWidth, spriteHeight);
        continue;
      }
      SpriteLayer drawLayer = new SpriteLayer(
          layer.path(), layer.layerId(), layer.targetNames(), layer.groupTargets(), layerImage);
      double nudgeX = 0.0;
      double nudgeY = 0.0;
      if (eyeFocus.active() && eyeFocus.isMappedLayer(layer.layerId())) {
        boolean selectedLayerPresent = expressionContainsLayer(layers, eyeFocus.selectedLayerId());
        boolean drawSelected = layer.layerId().equals(eyeFocus.selectedLayerId())
            || (!selectedLayerPresent && layer.layerId().equals(eyeFocus.replacementSlotLayerId()));
        if (!drawSelected) continue;
        Image selectedImage = loadTimelineSpriteLayerImage(eyeFocus.selectedPath());
        if (!isLoadedImage(selectedImage)) {
          MissingAssetPlaceholder.report(gc, eyeFocus.selectedPath(), "layer:" + eyeFocus.selectedLayerId(), defaultX, defaultY, spriteWidth, spriteHeight);
          continue;
        }
        drawLayer = new SpriteLayer(
            eyeFocus.selectedPath(),
            eyeFocus.selectedLayerId(),
            timelineDeclaredLayerTargetNames(character, characterId, expression, eyeFocus.selectedLayerId()),
            layer.groupTargets(),
            selectedImage);
        nudgeX = eyeFocus.nudgeX();
        nudgeY = eyeFocus.nudgeY();
      }
      List<LayerTransformTarget> transforms = resolveLayerTransforms(
          drawLayer, inferredReplacementProxies);
      if (transforms.stream().anyMatch(target -> target.exact() && target.proxy() != null && !target.proxy().isVisible())) {
        continue;
      }
      drawTimelineLayer(drawLayer, transforms, defaultX + nudgeX, defaultY + nudgeY,
          spriteWidth, spriteHeight, canvasWidth, canvasHeight, stage);
    }
    return true;
  }

  private EyeFocusDraw resolveEyeFocusDraw(
      VnState state,
      VnScenario scenario,
      VnCharacter character,
      String expression,
      String characterId,
      List<SpriteLayer> layers,
      double defaultX,
      double defaultY,
      double spriteWidth,
      double spriteHeight,
      double canvasWidth,
      double canvasHeight
  ) {
    if (state == null || scenario == null || character == null || characterId == null || layers == null || layers.isEmpty()) {
      return EyeFocusDraw.inactive();
    }
    VnState.EyeFocusRequest request = state.getEyeFocusRequest(characterId);
    if (request == null) return EyeFocusDraw.inactive();

    VnEyeFocusProfile profile = resolveEyeFocusProfile(character, expression, request.expression());
    if (profile == null || profile.layerIds().isEmpty()) return EyeFocusDraw.inactive();

    double targetX;
    double targetY;
    if (request.hasPointTarget()) {
      targetX = request.targetX();
      targetY = request.targetY();
    } else if (request.hasCharacterTarget()) {
      double[] point = characterFocusPoint(state, scenario, request.targetCharacterId(), canvasWidth, canvasHeight);
      if (point == null) return EyeFocusDraw.inactive();
      targetX = point[0];
      targetY = point[1];
    } else {
      return EyeFocusDraw.inactive();
    }

    double sourceX = defaultX + spriteWidth * profile.sourceX();
    double sourceY = defaultY + spriteHeight * profile.sourceY();
    double dx = (targetX - sourceX) / Math.max(1.0, spriteWidth);
    double dy = (targetY - sourceY) / Math.max(1.0, spriteHeight);
    EyeFocusResolver.Result resolved = EyeFocusResolver.resolve(
        0.0,
        0.0,
        dx,
        dy,
        request.deadZone(),
        profile.maxNudgePx(),
        request.strength());

    String selectedLayerId = profile.layerIdFor(resolved.keypadIndex());
    if (selectedLayerId == null || selectedLayerId.isBlank()) {
      selectedLayerId = profile.layerIdFor(5);
    }
    if (selectedLayerId == null || selectedLayerId.isBlank()) return EyeFocusDraw.inactive();

    String selectedPath = character.getLayerPath(selectedLayerId);
    if (selectedPath == null || selectedPath.isBlank()) {
      for (SpriteLayer layer : layers) {
        if (layer != null && selectedLayerId.equals(layer.layerId())) {
          selectedPath = layer.path();
          break;
        }
      }
    }
    if (selectedPath == null || selectedPath.isBlank()) return EyeFocusDraw.inactive();

    Set<String> mapped = new LinkedHashSet<>();
    for (String layerId : profile.layerIds().values()) {
      if (layerId != null && !layerId.isBlank()) mapped.add(layerId);
    }
    String replacementSlot = replacementSlotLayerId(profile, layers, mapped, selectedLayerId);
    if (replacementSlot.isBlank()) return EyeFocusDraw.inactive();
    String selectedTargetName = timelineLayerTargetName(characterId, expression, selectedLayerId);
    return new EyeFocusDraw(
        true,
        selectedLayerId,
        selectedPath,
        selectedTargetName,
        replacementSlot,
        resolved.nudgeX(),
        resolved.nudgeY(),
        Set.copyOf(mapped));
  }

  private VnEyeFocusProfile resolveEyeFocusProfile(VnCharacter character, String expression, String requestedExpression) {
    if (character == null) return null;
    Map<String, VnEyeFocusProfile> profiles = eyeFocusProfiles();
    String currentExpression = expression == null || expression.isBlank() ? "neutral" : expression;
    VnEyeFocusProfile profile = profiles.get(VnEyeFocusProfile.key(character.getId(), currentExpression));
    if (profile != null) return profile;
    if (requestedExpression != null && !requestedExpression.isBlank()) {
      profile = profiles.get(VnEyeFocusProfile.key(character.getId(), requestedExpression));
      if (profile != null) return profile;
    }
    profile = profiles.get(VnEyeFocusProfile.key(character.getId(), "neutral"));
    if (profile != null) return profile;
    return VnEyeFocusProfile.autoDetect(character, currentExpression).orElse(null);
  }

  private Map<String, VnEyeFocusProfile> eyeFocusProfiles() {
    if (eyeFocusProfiles != null) return eyeFocusProfiles;
    if (projectRoot != null) {
      eyeFocusProfiles = VnEyeFocusProfileStore.byKey(VnEyeFocusProfileStore.load(projectRoot));
    } else {
      eyeFocusProfiles = VnEyeFocusProfileStore.loadFromAssets(new AssetCatalog());
    }
    return eyeFocusProfiles;
  }

  private String replacementSlotLayerId(
      VnEyeFocusProfile profile,
      List<SpriteLayer> layers,
      Set<String> mapped,
      String selectedLayerId
  ) {
    for (SpriteLayer layer : layers) {
      if (layer != null && selectedLayerId.equals(layer.layerId())) {
        return selectedLayerId;
      }
    }
    String neutral = profile.layerIdFor(5);
    if (neutral != null && !neutral.isBlank()) {
      for (SpriteLayer layer : layers) {
        if (layer != null && neutral.equals(layer.layerId())) {
          return neutral;
        }
      }
    }
    for (SpriteLayer layer : layers) {
      if (layer != null && mapped.contains(layer.layerId())) {
        return layer.layerId();
      }
    }
    return "";
  }

  private boolean expressionContainsLayer(List<SpriteLayer> layers, String layerId) {
    if (layers == null || layerId == null || layerId.isBlank()) return false;
    for (SpriteLayer layer : layers) {
      if (layer != null && layerId.equals(layer.layerId())) return true;
    }
    return false;
  }

  private double[] characterFocusPoint(VnState state, VnScenario scenario, String characterId, double canvasWidth, double canvasHeight) {
    if (state == null || scenario == null || characterId == null || characterId.isBlank()) return null;
    CharacterPosition position = state.getCharacterPosition(characterId);
    VnState.CharacterSlot slot = position == null ? null : state.getVisibleCharacters().get(position);
    VnState.CharacterVisual visual = position == null ? null : state.getCharacterVisual(position);
    VnState.DetachedCharacterSlot detached = null;
    if (slot == null) {
      detached = state.getDetachedCharacter(characterId);
      if (detached == null) return null;
      position = detached.getBasePosition();
      slot = detached.getSlot();
      visual = detached.getVisual();
    }
    if (slot == null) return null;
    VnCharacter character = scenario.getCharacter(slot.getCharacterId());
    if (character == null) return null;
    String imagePath = character.getExpressionPath(slot.getExpression());
    List<String> layerPaths = layerPathsFor(imagePath);
    Image reference = loadSpriteSourceImage(imagePath, layerPaths);
    SpriteLayout spriteLayout = resolveSpriteLayout(
        reference == null ? 0.0 : reference.getWidth(),
        reference == null ? 0.0 : reference.getHeight(),
        canvasWidth,
        canvasHeight,
        characterHeightFactor,
        characterBaselineY,
        characterScale(character));
    double spriteHeight = spriteLayout.height();
    double spriteWidth = spriteLayout.width();
    double offsetX = visual != null ? visual.getOffsetX() : 0.0;
    double offsetY = visual != null ? visual.getOffsetY() : 0.0;
    VnState.TimelineDisplacement displacement = state.getTimelineDisplacement(characterId);
    if (displacement != null) {
      if (displacement.hasX() && Math.abs(offsetX) < 1e-6) offsetX += displacement.getX();
      if (displacement.hasY() && Math.abs(offsetY) < 1e-6) offsetY += displacement.getY();
    }
    double x = position.computeScreenX(canvasWidth, spriteWidth) + offsetX;
    double y = position.computeScreenY(canvasHeight, spriteHeight, spriteLayout.baselineY()) + offsetY;
    return new double[] {x + spriteWidth * 0.5, y + spriteHeight * 0.26};
  }

  static SpriteLayout resolveSpriteLayout(
      double imageWidth,
      double imageHeight,
      double viewportWidth,
      double viewportHeight,
      double characterHeightFactor,
      double characterBaselineY,
      double characterScale
  ) {
    double safeViewportHeight = Math.max(1.0, viewportHeight);
    double safeScale = Double.isFinite(characterScale) && characterScale > 0.0 ? characterScale : 1.0;
    boolean canvasAligned = isCanvasAlignedSprite(imageWidth, imageHeight, viewportWidth, safeViewportHeight);
    double spriteHeight = safeViewportHeight
        * (canvasAligned ? 1.0 : characterHeightFactor)
        * safeScale;
    double spriteWidth = imageWidth > 0.0 && imageHeight > 0.0
        ? imageWidth * (spriteHeight / imageHeight)
        : spriteHeight * 0.5;
    double baselineY = canvasAligned ? 1.0 : characterBaselineY;
    return new SpriteLayout(spriteWidth, spriteHeight, baselineY, canvasAligned);
  }

  private static boolean isCanvasAlignedSprite(
      double imageWidth,
      double imageHeight,
      double viewportWidth,
      double viewportHeight
  ) {
    if (imageWidth <= 0.0 || imageHeight <= 0.0 || viewportWidth <= 0.0 || viewportHeight <= 0.0) {
      return false;
    }
    double imageAspect = imageWidth / imageHeight;
    double viewportAspect = viewportWidth / viewportHeight;
    return Math.abs(imageAspect - viewportAspect) <= Math.max(1e-6, viewportAspect * 0.001);
  }

  record SpriteLayout(double width, double height, double baselineY, boolean canvasAligned) {}

  private void drawTimelineLayer(
      SpriteLayer layer,
      List<LayerTransformTarget> transforms,
      double x,
      double y,
      double width,
      double height,
      double canvasWidth,
      double canvasHeight,
      VnStagePreset stage
  ) {
    gc.save();
    double alpha = 1.0;
    if (transforms != null) {
      for (LayerTransformTarget target : transforms) {
        if (target != null && target.proxy() instanceof Sprite2D sprite) {
          alpha *= sprite.getAlpha();
        }
      }
    }
    if (alpha < 0.999) gc.setGlobalAlpha(Math.max(0.0, Math.min(1.0, alpha)));
    if (transforms != null) {
      for (LayerTransformTarget target : transforms) {
        applyLayerTransformTarget(target, x, y, width, height);
      }
    }
    drawCharacterImage(layer.image(), layer.path(), x, y, width, height, canvasWidth, canvasHeight, stage);
    gc.restore();
  }

  private void applyLayerTransformTarget(LayerTransformTarget target,
                                         double baseX,
                                         double baseY,
                                         double width,
                                         double height) {
    if (target == null || target.proxy() == null) return;
    Entity2D proxy = target.proxy();
    double dx = timelineTransformOffsetX(proxy, baseX);
    double dy = timelineTransformOffsetY(proxy, baseY);
    if (Math.abs(dx) > 1e-6 || Math.abs(dy) > 1e-6) {
      gc.translate(dx, dy);
    }

    double originX = transformOriginX(target);
    double originY = transformOriginY(target);
    double pivotX = baseX + originX * width;
    double pivotY = baseY + originY * height;
    gc.translate(pivotX, pivotY);
    if (proxy.getRotationDeg() != 0.0) gc.rotate(proxy.getRotationDeg());
    if (proxy.getScaleX() != 1.0 || proxy.getScaleY() != 1.0) gc.scale(proxy.getScaleX(), proxy.getScaleY());
    gc.translate(-pivotX, -pivotY);
  }

  private double transformOriginX(LayerTransformTarget target) {
    Entity2D proxy = target == null ? null : target.proxy();
    if (proxy == null) return 0.5;
    VnCharacter.LayerGroup group = target.group();
    if (group != null && group.hasPivot() && !hasAuthoredProxyOriginX(proxy)) {
      return group.pivotX();
    }
    return proxy.getOriginX();
  }

  private double transformOriginY(LayerTransformTarget target) {
    Entity2D proxy = target == null ? null : target.proxy();
    if (proxy == null) return 1.0;
    VnCharacter.LayerGroup group = target.group();
    if (group != null && group.hasPivot() && !hasAuthoredProxyOriginY(proxy)) {
      return group.pivotY();
    }
    return proxy.getOriginY();
  }

  private boolean hasAuthoredProxyOriginX(Entity2D proxy) {
    return proxy instanceof VnCharacterSceneAccessor.TimelineProxyEntity timelineProxy
        && timelineProxy.hasTimelineOriginX();
  }

  private boolean hasAuthoredProxyOriginY(Entity2D proxy) {
    return proxy instanceof VnCharacterSceneAccessor.TimelineProxyEntity timelineProxy
        && timelineProxy.hasTimelineOriginY();
  }

  private double timelineTransformOffsetX(Entity2D proxy, double defaultX) {
    if (proxy == null) return 0.0;
    if (proxy instanceof TimelineDrivenEntity driven) {
      return driven.hasTimelineX() ? proxy.getX() : 0.0;
    }
    return hasTimelinePosition(proxy) ? proxy.getX() - defaultX : 0.0;
  }

  private double timelineTransformOffsetY(Entity2D proxy, double defaultY) {
    if (proxy == null) return 0.0;
    if (proxy instanceof TimelineDrivenEntity driven) {
      return driven.hasTimelineY() ? proxy.getY() : 0.0;
    }
    return hasTimelinePosition(proxy) ? proxy.getY() - defaultY : 0.0;
  }

  private boolean hasAnyLayerTransformProxy(
      SpriteLayer layer,
      Map<String, Entity2D> inferredReplacementProxies
  ) {
    if (timelineAccessor == null || layer == null) return false;
    if (firstProxy(layer.targetNames()) != null) return true;
    if (layer.groupTargets() != null) {
      for (GroupLayerTarget groupTarget : layer.groupTargets()) {
        if (groupTarget != null && firstProxy(groupTarget.targetNames()) != null) return true;
      }
    }
    return inferredReplacementProxies != null && inferredReplacementProxies.containsKey(layer.layerId());
  }

  private List<LayerTransformTarget> resolveLayerTransforms(
      SpriteLayer layer,
      Map<String, Entity2D> inferredReplacementProxies
  ) {
    if (timelineAccessor == null || layer == null) return List.of();
    List<LayerTransformTarget> transforms = new ArrayList<>();
    if (layer.groupTargets() != null) {
      for (GroupLayerTarget groupTarget : layer.groupTargets()) {
        if (groupTarget == null) continue;
        Entity2D proxy = firstProxy(groupTarget.targetNames());
        if (proxy != null) transforms.add(new LayerTransformTarget(proxy, groupTarget.group(), true));
      }
    }

    Entity2D exact = firstProxy(layer.targetNames());
    if (exact != null) {
      transforms.add(new LayerTransformTarget(exact, null, true));
      return List.copyOf(transforms);
    }

    Entity2D inferred = inferredReplacementProxies == null ? null : inferredReplacementProxies.get(layer.layerId());
    if (inferred != null) {
      transforms.add(new LayerTransformTarget(inferred, null, false));
      return List.copyOf(transforms);
    }

    return List.copyOf(transforms);
  }

  private Map<String, Entity2D> inferredReplacementProxies(
      VnCharacter character,
      String characterId,
      String expression,
      List<SpriteLayer> expressionLayers
  ) {
    if (timelineAccessor == null || character == null || expressionLayers == null || expressionLayers.isEmpty()) {
      return Map.of();
    }
    Set<String> activeLayerIds = new LinkedHashSet<>();
    for (SpriteLayer layer : expressionLayers) {
      if (layer != null && layer.layerId() != null && !layer.layerId().isBlank()) {
        activeLayerIds.add(layer.layerId());
      }
    }
    Map<String, Entity2D> animatedLayers = new LinkedHashMap<>();
    for (String declaredLayerId : character.getLayerIds()) {
      if (declaredLayerId == null || declaredLayerId.isBlank() || activeLayerIds.contains(declaredLayerId)) continue;
      Entity2D proxy = firstProxy(timelineDeclaredLayerTargetNames(
          character, characterId, expression, declaredLayerId));
      if (proxy != null) animatedLayers.put(declaredLayerId, proxy);
    }
    if (animatedLayers.isEmpty()) return Map.of();

    Map<String, Entity2D> inferred = new LinkedHashMap<>();
    for (SpriteLayer layer : expressionLayers) {
      if (layer == null || layer.layerId() == null || layer.layerId().isBlank()
          || firstProxy(layer.targetNames()) != null) {
        continue;
      }
      String inferredLayerId = LayeredCharacterResolver.inferReplacementLayerId(
          layer.layerId(), animatedLayers.keySet());
      if (inferredLayerId != null) {
        Entity2D proxy = animatedLayers.get(inferredLayerId);
        if (proxy != null) inferred.put(layer.layerId(), proxy);
      }
    }
    return inferred.isEmpty() ? Map.of() : Map.copyOf(inferred);
  }

  private List<String> timelineDeclaredLayerTargetNames(
      VnCharacter character,
      String characterId,
      String expression,
      String layerId
  ) {
    return layerMetadata(character, expression, characterId).targetNames.computeIfAbsent(layerId,
        ignored -> com.jvn.core.vn.LayerTargetNaming.declaredLayerTargetNames(character, characterId, expression, layerId));
  }

  private Entity2D firstProxy(List<String> targetNames) {
    if (timelineAccessor == null || targetNames == null || targetNames.isEmpty()) return null;
    for (String targetName : targetNames) {
      if (targetName == null || targetName.isBlank()) continue;
      Entity2D proxy = timelineAccessor.getProxy(targetName);
      if (proxy != null) return proxy;
    }
    return null;
  }

  private boolean hasTimelinePosition(Entity2D proxy) {
    if (proxy instanceof TimelineDrivenEntity driven) {
      return driven.hasTimelineX() || driven.hasTimelineY();
    }
    return proxy != null && (Math.abs(proxy.getX()) > 1e-6 || Math.abs(proxy.getY()) > 1e-6);
  }

  private double timelineDrawX(Entity2D proxy, double defaultX) {
    if (proxy instanceof TimelineDrivenEntity driven) {
      return driven.hasTimelineX() ? defaultX + proxy.getX() : defaultX;
    }
    return hasTimelinePosition(proxy) ? proxy.getX() : defaultX;
  }

  private double timelineDrawY(Entity2D proxy, double defaultY) {
    if (proxy instanceof TimelineDrivenEntity driven) {
      return driven.hasTimelineY() ? defaultY + proxy.getY() : defaultY;
    }
    return hasTimelinePosition(proxy) ? proxy.getY() : defaultY;
  }

  private List<SpriteLayer> spriteLayers(VnCharacter character, String expression, String characterId, List<String> layerPaths) {
    LayerMetadata metadata = layerMetadata(character, expression, characterId);
    List<SpriteLayer> cached = metadata.expressions.get(layerPaths);
    if (cached != null) return cached;
    List<SpriteLayer> layers = new ArrayList<>();
    List<String> layerIds = character != null ? character.getExpressionLayerIds(expression) : List.of();
    for (int i = 0; i < layerPaths.size(); i++) {
      String path = layerPaths.get(i);
      String layerId = i < layerIds.size() ? layerIds.get(i) : "";
      if (layerId == null || layerId.isBlank()) layerId = fallbackLayerId(path, i);
      List<String> targetNames = timelineDeclaredLayerTargetNames(character, characterId, expression, layerId);
      List<GroupLayerTarget> groupTargets = timelineGroupTargets(character, characterId, expression, layerId);
      // Layer rasters are only needed when an active timeline or eye-focus request requires
      // independent drawing. Loading them here made every static composite reload all of its
      // full-canvas sources on every frame, even though the composite itself was cached.
      layers.add(new SpriteLayer(path, layerId, targetNames, groupTargets, null));
    }
    List<SpriteLayer> result = List.copyOf(layers);
    metadata.expressions.put(List.copyOf(layerPaths), result);
    return result;
  }

  private String timelineLayerTargetName(String characterId, String expression, String layerId) {
    List<String> names = timelineLayerTargetNames(characterId, expression, layerId);
    return names.isEmpty() ? null : names.get(0);
  }

  private List<String> timelineLayerTargetNames(String characterId, String expression, String layerId) {
    return com.jvn.core.vn.LayerTargetNaming.layerTargetNames(characterId, expression, layerId);
  }

  private List<GroupLayerTarget> timelineGroupTargets(
      VnCharacter character,
      String characterId,
      String expression,
      String layerId
  ) {
    if (character == null || layerId == null || layerId.isBlank()) return List.of();
    List<VnCharacter.LayerGroup> chain = character.getLayerGroupChainForLayer(layerId);
    if (chain.isEmpty()) return List.of();
    List<GroupLayerTarget> targets = new ArrayList<>();
    for (VnCharacter.LayerGroup group : chain) {
      if (group == null || group.id().isBlank()) continue;
      List<String> names = timelineGroupTargetNames(characterId, expression, group.id());
      if (!names.isEmpty()) targets.add(new GroupLayerTarget(group, names));
    }
    return List.copyOf(targets);
  }

  static List<String> timelineGroupTargetNames(String characterId, String expression, String groupId) {
    return com.jvn.core.vn.LayerTargetNaming.groupTargetNames(characterId, expression, groupId);
  }

  private String fallbackLayerId(String path, int index) {
    if (path == null || path.isBlank()) return "layer" + (index + 1);
    String normalized = path.replace('\\', '/');
    int slash = normalized.lastIndexOf('/');
    String name = slash >= 0 ? normalized.substring(slash + 1) : normalized;
    int dot = name.lastIndexOf('.');
    if (dot > 0) name = name.substring(0, dot);
    String safe = selectorSafeName(name);
    return safe.isBlank() ? "layer" + (index + 1) : safe;
  }

  private List<String> layerPathsFor(String imagePathSpec) {
    if (imagePathSpec == null) return List.of();
    List<String> cached = layerPathCache.get(imagePathSpec);
    if (cached != null) return cached;
    if (layerPathCache.size() >= MAX_CACHED_LAYER_PATH_SPECS) layerPathCache.clear();
    List<String> parsed = parseLayerPaths(imagePathSpec);
    layerPathCache.put(imagePathSpec, parsed);
    return parsed;
  }

  private String selectorSafeName(String raw) {
    return com.jvn.core.vn.LayerTargetNaming.selectorSafeName(raw);
  }

  public static List<String> parseLayerPaths(String imagePathSpec) {
    if (imagePathSpec == null || imagePathSpec.isBlank()) return List.of();
    if (imagePathSpec.indexOf('|') < 0) return List.of(imagePathSpec.trim());

    List<String> layers = new ArrayList<>();
    int start = 0;
    for (int separator; (separator = imagePathSpec.indexOf('|', start)) >= 0; start = separator + 1) {
      String path = imagePathSpec.substring(start, separator).trim();
      if (!path.isEmpty()) layers.add(path);
    }
    String path = imagePathSpec.substring(start).trim();
    if (!path.isEmpty()) layers.add(path);
    return layers.isEmpty() ? List.of(imagePathSpec.trim()) : List.copyOf(layers);
  }

  private Image firstAvailableImage(List<String> layerPaths) {
    if (layerPaths == null) return null;
    for (String path : layerPaths) {
      Image img = loadSpriteLayerImage(path);
      if (isLoadedImage(img)) return img;
    }
    return null;
  }

  private Image loadSpriteSourceImage(String imagePathSpec, List<String> layerPaths) {
    if (imagePathSpec == null || imagePathSpec.isBlank()) return firstAvailableImage(layerPaths);
    if (layerPaths == null || layerPaths.size() <= 1) return firstAvailableImage(layerPaths);
    String cacheKey = "__composite_sprite__:" + imagePathSpec;
    Image cached = compositeSpriteCache.get(cacheKey);
    if (isLoadedImage(cached) && cached.getWidth() > 1.0 && cached.getHeight() > 1.0) return cached;
    List<Image> layers = new ArrayList<>();
    int width = 1;
    int height = 1;
    for (String path : layerPaths) {
      Image layer = loadSpriteLayerImage(path);
      if (!isLoadedImage(layer)) continue;
      layers.add(layer);
      width = Math.max(width, (int) Math.round(layer.getWidth()));
      height = Math.max(height, (int) Math.round(layer.getHeight()));
    }
    if (layers.isEmpty()) return null;
    Canvas canvas = new Canvas(width, height);
    GraphicsContext spriteGc = canvas.getGraphicsContext2D();
    for (Image layer : layers) {
      spriteGc.drawImage(layer, 0, 0);
    }
    SnapshotParameters snapshotParameters = new SnapshotParameters();
    snapshotParameters.setFill(Color.TRANSPARENT);
    WritableImage out = new WritableImage(width, height);
    canvas.snapshot(snapshotParameters, out);
    compositeSpriteCache.put(cacheKey, out);
    return out;
  }

  private Image loadSpriteLayerImage(String path) {
    if (path == null || path.isBlank()) return null;
    Image cached = imageCache.get(path);
    if (isLoadedImage(cached)) return cached;
    Image loaded = loadImageBlocking(path);
    if (isLoadedImage(loaded)) {
      imageCache.put(path, loaded);
      return loaded;
    }
    return null;
  }

  private Image loadTimelineSpriteLayerImage(String path) {
    return timelineLayerWorkingSet.getOrLoad(path, this::loadSpriteLayerImage);
  }

  private boolean isLoadedImage(Image image) {
    return image != null && !image.isError() && image.getWidth() > 0.0 && image.getHeight() > 0.0;
  }

  private final java.util.Map<Image, Long> effectFrameIds = new java.util.WeakHashMap<>();
  private long nextEffectFrameId;
  private VnStagePreset characterRigStage;
  private double characterRigWidth;
  private double characterRigHeight;
  private VnStageLightingSupport.CharacterRig characterRig;

  private VnStageLightingSupport.CharacterRig characterRig(VnStagePreset stage, double width, double height) {
    if (characterRigStage != stage || characterRigWidth != width || characterRigHeight != height) {
      characterRigStage = stage;
      characterRigWidth = width;
      characterRigHeight = height;
      characterRig = new VnStageLightingSupport.CharacterRig(stage, width, height);
    }
    return characterRig;
  }
  private long effectFrameId(Image image) { return effectFrameIds.computeIfAbsent(image, ignored -> ++nextEffectFrameId); }

  private VnStageLightingSupport.PixelData stagePixels(Image image) {
    if (image == null) return null;
    return stageSourcePixels.computeIfAbsent(Long.toString(effectFrameId(image)), ignored -> VnStageLightingSupport.PixelData.capture(image));
  }

  private void drawCharacterImage(Image source,
                                  String spriteTag,
                                  double x,
                                  double y,
                                  double drawWidth,
                                  double drawHeight,
                                  double canvasWidth,
                                  double canvasHeight,
                                  VnStagePreset stage) {
    if (source == null) return;
    Image rendered = imageEffects.frame(source, characterEffect.id(), characterEffect.parameters(), animationTime);
    drawCallStats.incrementCharacterLayer();
    if (stage == null || !stage.hasCharacterLighting()) {
      gc.drawImage(rendered, x, y, drawWidth, drawHeight);
      return;
    }
    String renderedTag = spriteTag + "|effect:" + effectFrameId(rendered);
    String slot = "sprite|" + renderedTag + "|draw:" + lightingDrawSlot++;
    String key = stageCharacterCacheKey(renderedTag, stage.getCacheToken(), x, y, drawWidth, drawHeight, canvasWidth, canvasHeight);
    Image lit = stageCharacterCache.get(key);
    if (lit == null && (freezeTransientEffects || stageRenderJobs.canSubmit(slot))) {
      String normalPath = stage.getSubjectMaterial().normalMap();
      Image normalImage = normalPath.isBlank() || !stage.matchesSubject(spriteTag) ? null : loadSpriteLayerImage(normalPath);
      var pixels = stagePixels(rendered);
      var normals = stagePixels(normalImage);
      var rig = characterRig(stage, canvasWidth, canvasHeight);
      java.util.function.Supplier<VnStageLightingSupport.Raster> shade = () -> VnStageLightingSupport.shadeCharacter(
          pixels, spriteTag, x, y, drawWidth, drawHeight, canvasWidth, canvasHeight, stage, normals, rig);
      if (pixels != null) {
        if (freezeTransientEffects) {
          var raster = shade.get();
          lit = raster == null ? rendered : raster.image();
          stageCharacterCache.put(key, lit);
        } else {
          stageRenderJobs.submit(slot, key, rendered, stageCharacterCache, shade);
        }
        drawCallStats.incrementStageLightingRecomposite();
      }
    }
    if (lit == null) lit = stageRenderJobs.previous(slot, stageCharacterCache);
    gc.drawImage(lit == null ? rendered : lit, x, y, drawWidth, drawHeight);
  }

  /**
   * Builds the stage-lighting cache key for a character layer. Position is snapped to
   * {@link #LIGHTING_CACHE_POSITION_GRID_PX} so idle-bob/breathing jitter reuses the last
   * lit bitmap instead of forcing a relight every frame; the draw itself still uses the
   * exact float position passed separately to {@code gc.drawImage}. Everything else that
   * can change rendered output (sprite identity, stage/lighting config, drawn size, canvas
   * size) stays exact so a real change always invalidates the cache.
   */
  static String stageCharacterCacheKey(
      String spriteTag,
      String stageCacheToken,
      double x,
      double y,
      double drawWidth,
      double drawHeight,
      double canvasWidth,
      double canvasHeight) {
    long gx = Math.round(x / LIGHTING_CACHE_POSITION_GRID_PX);
    long gy = Math.round(y / LIGHTING_CACHE_POSITION_GRID_PX);
    return spriteTag
        + "|stage:" + stageCacheToken
        + "|pos:" + gx + "," + gy
        + "|size:" + Math.round(drawWidth) + "x" + Math.round(drawHeight)
        + "|canvas:" + Math.round(canvasWidth) + "x" + Math.round(canvasHeight);
  }

  private VnStagePreset resolveActiveStagePreset(VnState state, VnScenario scenario) {
    if (state == null || scenario == null) return null;
    String stageId = state.getActiveStagePresetId();
    if (stageId == null || stageId.isBlank()) return null;
    return scenario.getStagePreset(stageId);
  }

  private VnStagePreset overlayStage;
  private double overlayWidth;
  private double overlayHeight;
  private final Map<VnStagePreset.LightLayer, VnStageLightOverlay> stageOverlays =
      new java.util.EnumMap<>(VnStagePreset.LightLayer.class);

  private void renderStageLightOverlays(VnStagePreset stage, double width, double height, VnStagePreset.LightLayer layer) {
    if (stage != overlayStage || width != overlayWidth || height != overlayHeight) {
      stageOverlays.clear();
      overlayStage = stage;
      overlayWidth = width;
      overlayHeight = height;
    }
    if (stage == null || stage.getLights().isEmpty()) return;
    stageOverlays.computeIfAbsent(layer, key -> VnStageLightOverlay.prepare(stage, key, width, height)).draw(gc);
  }

  /** Draw the spectrum bars as a quiet layer over the title artwork. */
  public void renderTitleAudioVisualizer(AudioFacade audio, double width, double height, double opacity) {
    audioVisualizer.renderTitle(audio, width, height, opacity);
  }

  private void applyUiStyle(VnUiStyleSpec style) {
    appearance = new VnUiAppearance(style == null ? VnUiStyleSpec.defaults() : style,
        interfaceTheme, accessibilityTheme, appliedUiFontScale, projectRoot, this::loadImage);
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

  static double characterScale(VnCharacter character) {
    if (character == null) return 1.0;
    return Math.max(0.1, Math.min(3.0, character.getScale()));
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

  public void updateAnimation(long deltaMs) {
    animationTime += deltaMs;
  }

  public int getHoveredChoiceIndex(List<Choice> choices, double width, double height, double mouseX, double mouseY) {
    return choiceMenu.hoveredIndex(choices, width, height, mouseX, mouseY);
  }

  public VnUiActionButtonSpec getHoveredTextBoxButton(VnState state, double width, double height, double mouseX, double mouseY) {
    return dialogue.hoveredButton(state, width, height, mouseX, mouseY);
  }

  private VnOverlayRenderer.FontFamilies overlayFonts() {
    return new VnOverlayRenderer.FontFamilies(appearance.nameFont.getFamily(), appearance.dialogueFont.getFamily(), appearance.choiceFont.getFamily());
  }

  public VnOverlayButtonSpec getHoveredOverlayButton(VnState state, double width, double height, double mouseX, double mouseY) {
    return overlays.hoveredButton(state, width, height, mouseX, mouseY);
  }

  private Image loadImage(String path) {
    if (path == null) return null;

    return imageCache.computeIfAbsent(path, p -> loadResolvedImage(p, true));
  }

  private Image loadBackgroundImage(String path) {
    if (path == null) return null;
    return backgroundImageCache.computeIfAbsent(path, p -> loadResolvedImage(p, true));
  }

  private Image loadImageBlocking(String path) {
    if (path == null) return null;
    return loadResolvedImage(path, false);
  }

  private Image loadResolvedImage(String path, boolean backgroundLoading) {
    try {
      URL url = resolveImageUrl(path);
      if (url != null) {
        return new Image(url.toExternalForm(), 0, 0, false, false, backgroundLoading);
      }
    } catch (Exception e) {
      log.warn("Failed to load image: {}", path);
    }
    return null;
  }

  private URL resolveImageUrl(String path) throws Exception {
    if (path == null || path.isBlank()) return null;

    // Prefer configured asset manager (runtime/editor project overlay support).
    var assetUrl = new AssetCatalog().url(AssetType.IMAGE, path);
    if (assetUrl != null) return assetUrl;

    // Try to load from classpath.
    var url = getClass().getClassLoader().getResource(path);
    if (url != null) return url;

    // Fallback: filesystem (absolute or relative to project root).
    File file = new File(path);
    if (file.exists()) return file.toURI().toURL();

    if (projectRoot != null) {
      // If path starts with the project directory name, strip it.
      String normalized = path.replace('\\', '/');
      String rootName = projectRoot.getName();
      if (normalized.startsWith(rootName + "/")) {
        normalized = normalized.substring(rootName.length() + 1);
      }
      File projectFile = new File(projectRoot, normalized);
      if (projectFile.exists()) return projectFile.toURI().toURL();
    }

    return null;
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

  public List<com.jvn.core.diagnostics.RunTelemetry.Cache> inspectImageCaches() {
    return List.of(imageCache.inspect("Sprite and UI images"), backgroundImageCache.inspect("Background images"),
        compositeSpriteCache.inspect("Sprite composites"), stageBackgroundCache.inspect("Lit backgrounds"),
        stageCharacterCache.inspect("Lit characters"), stageSourcePixels.inspect("Lighting source pixels"));
  }

  /** Copy keys on the render thread before the inspector walks the project on a worker. */
  public Map<String, List<String>> residentImageKeys() {
    var keys = new LinkedHashMap<String, List<String>>();
    keys.put("Sprite / UI", imageCache.residentKeys());
    keys.put("Background", backgroundImageCache.residentKeys());
    keys.put("Composite", compositeSpriteCache.residentKeys());
    keys.put("Lit background", stageBackgroundCache.residentKeys());
    keys.put("Lit character", stageCharacterCache.residentKeys());
    keys.put("Source pixels", stageSourcePixels.residentKeys());
    return keys;
  }

  public void clearCache() {
    imageCache.clear();
    imageEffects.clear();
    effectFrameIds.clear();
    compositeSpriteCache.clear();
    timelineLayerWorkingSet.clear();
    layerMetadataCache.clear();
    backgroundImageCache.clear();
    stageBackgroundCache.clear();
    stageCharacterCache.clear();
    stageSourcePixels.clear();
    stageRenderJobs.clear();
    characterRigStage = null;
    characterRig = null;
    stageOverlays.clear();
    layerPathCache.clear();
    particles.clearCache();
    textMetrics.clear();
    styledText.clearCache();
    transitions.clearCache();
  }

  private boolean disposed = false;

  public void dispose() {
    imageEffects.close();
    stageRenderJobs.close();
    if (disposed) return;
    disposed = true;
    imageCache.clear();
    imageEffects.clear();
    effectFrameIds.clear();
    compositeSpriteCache.clear();
    timelineLayerWorkingSet.clear();
    layerMetadataCache.clear();
    backgroundImageCache.clear();
    stageBackgroundCache.clear();
    stageCharacterCache.clear();
    stageSourcePixels.clear();
    stageRenderJobs.clear();
    characterRigStage = null;
    characterRig = null;
    stageOverlays.clear();
    layerPathCache.clear();
    particles.clearCache();
    textMetrics.clear();
    styledText.clearCache();
    transitions.clearCache();
    timelineAccessor = null;
    currentState = null;
    projectRoot = null;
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
