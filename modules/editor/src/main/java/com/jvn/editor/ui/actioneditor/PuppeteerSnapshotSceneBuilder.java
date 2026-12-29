package com.jvn.editor.ui.actioneditor;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.jvn.core.scene2d.Entity2D;
import com.jvn.core.scene2d.Panel2D;
import com.jvn.core.scene2d.Sprite2D;
import com.jvn.core.vn.ui.VnUiLayoutLoader;
import com.jvn.core.vn.ui.VnUiStyleSpec;
import com.jvn.editor.ui.ProjectViewportSpec;
import com.jvn.editor.ui.PuppeteerLauncherPanel;
import com.jvn.editor.ui.PuppeteerStagePlate;
import com.jvn.scripting.jes.runtime.JesScene2D;

/**
 * Builds the scene that Puppeteer opens for a story position: backgrounds, characters and their layers.
 *
 * <p>The scene should look like the game at that line of the script. Sizes and places therefore come from the
 * project's UI style, or from the runtime's defaults if it doesn't set them. Each layer of a character becomes
 * a sprite of its own, so that a timeline can move it. When a timeline is opened too, entities that it moves
 * but the story doesn't show are added as well, hidden or with a framed placeholder where that is needed.
 *
 * <p>The result is a {@link com.jvn.scripting.jes.runtime.JesScene2D} for the preview. Timelines that ran
 * earlier in the story aren't considered here; that is done by {@link PuppeteerSnapshotReplay}.
 */
public final class PuppeteerSnapshotSceneBuilder {

  // VNS z-order applies to scene entities, while backgrounds are always painted first.
  // Reserve values below the complete Integer range accepted by VNS `z=` so negative-z
  // props remain visible above the background in Puppeteer just as they are in preview.
  private static final double PUPPETEER_PREVIOUS_BACKGROUND_Z = (double) Integer.MIN_VALUE - 0.5;
  private static final double PUPPETEER_CURRENT_BACKGROUND_Z = (double) Integer.MIN_VALUE - 0.25;

  private final File projectRoot;
  private final ImageDimensions imageDimensions;

  /**
   * Creates a builder for a project, which can be null. {@code imageDimensions} should be kept between builders, so
   * that images aren't measured again.
   */
  public PuppeteerSnapshotSceneBuilder(File projectRoot, ImageDimensions imageDimensions) {
    this.projectRoot = projectRoot;
    this.imageDimensions = imageDimensions;
  }

  /** Builds the scene for a timeline that holds scene coordinates. */
  public JesScene2D resolvePuppeteerLaunchScene(
      AnimationProject imported,
      PuppeteerLauncherPanel.SceneSnapshot snapshot
  ) {
    return resolvePuppeteerLaunchScene(imported, snapshot, false);
  }

  /** Builds the scene, adds what the timeline needs, and fits the timeline to it. This changes {@code imported}. */
  public JesScene2D resolvePuppeteerLaunchScene(
      AnimationProject imported,
      PuppeteerLauncherPanel.SceneSnapshot snapshot,
      boolean importedTimelineUsesVnOffsets
  ) {
    JesScene2D scene = resolvePuppeteerBaseLaunchScene(imported, snapshot);
    attachImportedTimelineToLaunchScene(scene, imported, snapshot, importedTimelineUsesVnOffsets, null);
    return scene;
  }

  /** Builds only the scene of the story position. It is empty if nothing is shown there. */
  public JesScene2D resolvePuppeteerBaseLaunchScene(
      AnimationProject imported,
      PuppeteerLauncherPanel.SceneSnapshot snapshot
  ) {
    boolean snapshotHasScene = snapshot != null && (snapshot.backgroundId != null || !snapshot.characters.isEmpty());
    JesScene2D scene;
    if (snapshotHasScene) {
      scene = buildSceneFromSnapshot(snapshot);
    } else {
      scene = new JesScene2D();
    }
    return scene;
  }

  /**
   * Adds the entities that the timeline moves, and fits its keyframes to the scene. {@code vnOffsetBaselines} can be
   * null.
   */
  public void attachImportedTimelineToLaunchScene(
      JesScene2D scene,
      AnimationProject imported,
      PuppeteerLauncherPanel.SceneSnapshot snapshot,
      boolean importedTimelineUsesVnOffsets,
      Map<String, Map<PropertyType, Double>> vnOffsetBaselines
  ) {
    if (scene != null && imported != null) {
      ensureSceneEntitiesForProject(scene, imported, snapshot);
      PuppeteerTimelineBaselines.rebaseImportedPuppeteerProject(scene, imported, importedTimelineUsesVnOffsets, vnOffsetBaselines);
    }
  }

  /** Adds an entity for each track that has none in the scene. Camera tracks need none. */
  public void ensureSceneEntitiesForProject(
      JesScene2D scene,
      AnimationProject imported,
      PuppeteerLauncherPanel.SceneSnapshot snapshot
  ) {
    if (scene == null || imported == null) return;
    List<EntityTrack> missingTracks = new ArrayList<>();
    for (EntityTrack track : imported.getTracks()) {
      if (track == null) continue;
      String entityName = track.getEntityName();
      if (entityName == null || entityName.isBlank()) continue;
      if (scene.find(entityName) != null) continue;
      if (PuppeteerTimelineBaselines.isCameraTrack(track)) continue;
      missingTracks.add(track);
    }

    for (int i = 0; i < missingTracks.size(); i++) {
      addMissingSceneEntity(scene, imported, missingTracks.get(i), snapshot, i, missingTracks.size());
    }
  }

  /**
   * Adds the image that a track moves, or a framed placeholder if no image is known. Layers of an expression that isn't
   * shown at the position are added hidden.
   */
  private void addMissingSceneEntity(
      JesScene2D scene,
      AnimationProject imported,
      EntityTrack track,
      PuppeteerLauncherPanel.SceneSnapshot snapshot,
      int missingIndex,
      int missingCount
  ) {
    if (scene == null || track == null) return;
    String entityName = track.getEntityName();
    if (entityName == null || entityName.isBlank()) return;

    ProjectViewportSpec.Dimensions viewport = ProjectViewportSpec.resolve(projectRoot);
    double sceneW = Math.max(1.0, viewport.width());
    double sceneH = Math.max(1.0, viewport.height());
    double characterHeight = sceneH * 0.85;
    double fallbackWidth = sceneW * 0.16;
    double fallbackHeight = sceneH * 0.62;

    PuppeteerLauncherPanel.CharacterEntry snapshotEntry = null;
    if (snapshot != null) {
      String snapshotCharacterId = PuppeteerSnapshotEntities.resolveSnapshotTrackCharacter(entityName, snapshot);
      for (PuppeteerLauncherPanel.CharacterEntry entry : snapshot.characters) {
        if (entry != null
            && (entityName.equals(entry.characterId)
                || (snapshotCharacterId != null && snapshotCharacterId.equals(entry.characterId)))) {
          snapshotEntry = entry;
          break;
        }
      }
    }

    Entity2D snapshotAnchorEntity = PuppeteerSnapshotEntities.firstSnapshotEntity(scene, snapshot, snapshotEntry);
    if (snapshotEntry != null) {
      characterHeight *= snapshotEntry.scale;
    }
    boolean expressionLayerOutsideSnapshot = snapshotEntry != null
        && !PuppeteerSnapshotEntities.isVisibleSnapshotTarget(snapshot, snapshotEntry, entityName);
    String expression = snapshotEntry != null ? snapshotEntry.expression : "neutral";
    String position = snapshotEntry != null ? snapshotEntry.position : fallbackTrackPosition(missingIndex, missingCount);
    String spritePathSpec = "";
    if (snapshot != null && snapshot.hasCharacterPathMapping(entityName, expression)) {
      spritePathSpec = resolveProjectPathSpec(snapshot.resolveCharacterPath(entityName, expression));
    } else if (snapshot != null && snapshot.hasCharacterPathMapping(entityName, "neutral")) {
      spritePathSpec = resolveProjectPathSpec(snapshot.resolveCharacterPath(entityName, "neutral"));
    }

    AnimationProject.SceneEntitySnapshot metadata = imported != null
        ? imported.getSceneEntitySnapshot(entityName)
        : null;
    if (spritePathSpec.isBlank() && metadata != null && !metadata.imagePath().isBlank()) {
      spritePathSpec = resolveProjectPathSpec(metadata.imagePath());
    }

    boolean hasTrackX = track.hasKeyframes(PropertyType.X);
    boolean hasTrackY = track.hasKeyframes(PropertyType.Y);
    double fallbackLeftX = positionToLeftX(position, sceneW, fallbackWidth);
    double fallbackCenterX = fallbackLeftX + (fallbackWidth * 0.5);
    double fallbackBottomY = sceneH;
    double x = metadata != null
        ? metadata.x()
        : (snapshotAnchorEntity != null
            ? snapshotAnchorEntity.getX()
            : (snapshotEntry != null ? fallbackCenterX : (hasTrackX ? track.getValueAt(PropertyType.X, 0.0) : fallbackCenterX)));
    double y = metadata != null
        ? metadata.y()
        : (snapshotAnchorEntity != null
            ? snapshotAnchorEntity.getY()
            : (snapshotEntry != null ? fallbackBottomY : (hasTrackY ? track.getValueAt(PropertyType.Y, 0.0) : fallbackBottomY)));
    double originX = metadata != null
        ? metadata.originX()
        : (snapshotAnchorEntity != null ? snapshotAnchorEntity.getOriginX() : 0.5);
    double originY = metadata != null
        ? metadata.originY()
        : (snapshotAnchorEntity != null ? snapshotAnchorEntity.getOriginY() : 1.0);

    if (!spritePathSpec.isBlank()) {
      double[] spriteSize = metadata != null && metadata.width() > 1.0 && metadata.height() > 1.0
          ? new double[] { metadata.width(), metadata.height() }
          : estimateSpriteSize(firstLayerPath(spritePathSpec), characterHeight);
      double charW = spriteSize[0];
      double charH = spriteSize[1];
      if (!hasTrackX && metadata == null) {
        x = positionToLeftX(position, sceneW, charW) + (charW * 0.5);
      }
      if (!hasTrackY && metadata == null) {
        y = sceneH;
      }
      Sprite2D sprite = new Sprite2D(spritePathSpec, charW, charH);
      sprite.setOrigin(originX, originY);
      sprite.setPosition(x, y);
      sprite.setZ(metadata != null ? metadata.z() : track.getLayerOrder());
      sprite.setVisible(!expressionLayerOutsideSnapshot && (metadata == null || metadata.visible()));
      if (metadata != null) sprite.setAlpha(metadata.alpha());
      scene.add(sprite);
      scene.registerEntity(entityName, sprite);
      return;
    }

    Panel2D placeholder = new Panel2D(
        metadata != null ? metadata.width() : fallbackWidth,
        metadata != null ? metadata.height() : fallbackHeight);
    placeholder.setOrigin(originX, originY);
    placeholder.setFill(0.23, 0.30, 0.40, 0.22);
    placeholder.setStroke(0.56, 0.76, 1.0, 0.88, 3.0);
    placeholder.setPosition(x, y);
    placeholder.setZ(metadata != null ? metadata.z() : track.getLayerOrder());
    placeholder.setVisible(!expressionLayerOutsideSnapshot && (metadata == null || metadata.visible()));
    scene.add(placeholder);
    scene.registerEntity(entityName, placeholder);
  }

  /** Builds the backgrounds and characters of the position, sized and placed like in the game. */
  public JesScene2D buildSceneFromSnapshot(PuppeteerLauncherPanel.SceneSnapshot snapshot) {
    JesScene2D scene = new JesScene2D();
    ProjectViewportSpec.Dimensions viewport = ProjectViewportSpec.resolve(projectRoot);
    double sceneW = Math.max(1.0, viewport.width());
    double sceneH = Math.max(1.0, viewport.height());
    PuppeteerCharacterFraming framing = resolvePuppeteerCharacterFraming();
    double characterHeight = sceneH * framing.heightFactor();
    // The VN runtime clears its stage to opaque black, including before the first background.
    var stageClear = new Panel2D(sceneW, sceneH);
    stageClear.setFill(0, 0, 0, 1);
    stageClear.setZ((double) Integer.MIN_VALUE - 1.0);
    scene.add(stageClear);

    if (snapshot.previousBackgroundId != null) {
      String prevBgPath = resolveProjectPathSpec(snapshot.resolvePreviousBackgroundPath());
      Sprite2D prevBg = new Sprite2D(prevBgPath, sceneW, sceneH);
      prevBg.setOrigin(0.0, 0.0);
      prevBg.setPosition(0.0, 0.0);
      prevBg.setZ(PUPPETEER_PREVIOUS_BACKGROUND_Z);
      scene.add(prevBg);
      scene.registerEntity("bg_prev", prevBg);
    }

    var stage = snapshot.loadStagePreset(projectRoot);
    String override = stage == null ? "" : stage.getBackgroundTag();
    if (snapshot.backgroundId != null || !override.isBlank()) {
      String bgPath = resolveProjectPathSpec(override.isBlank() ? snapshot.resolveBackgroundPath() : override);
      var bg = stage != null && stage.hasBackgroundLighting()
          ? new PuppeteerStagePlate(bgPath, sceneW, sceneH, stage)
          : new Sprite2D(bgPath, sceneW, sceneH);
      bg.setOrigin(0.0, 0.0);
      bg.setPosition(0.0, 0.0);
      bg.setZ(PUPPETEER_CURRENT_BACKGROUND_Z);
      scene.add(bg);
      if (snapshot.backgroundId != null) scene.registerEntity("bg_" + snapshot.backgroundId, bg);
      scene.registerEntity("bg_current", bg);
    }

    List<PuppeteerLauncherPanel.CharacterEntry> drawOrder = new ArrayList<>(snapshot.characters);
    drawOrder.sort(Comparator.comparingInt(character ->
        PuppeteerLauncherPanel.snapshotPosition(character).getOrdinal()));
    for (PuppeteerLauncherPanel.CharacterEntry ch : drawOrder) {
      List<PuppeteerLauncherPanel.CharacterLayerEntry> layers = snapshot.resolveCharacterLayers(ch.characterId, ch.expression);
      if (!layers.isEmpty()) {
        addLayeredSnapshotCharacter(
            scene, snapshot, ch, layers, sceneW, sceneH,
            characterHeight * ch.scale, framing.baselineY());
        continue;
      }
      String spritePathSpec = resolveProjectPathSpec(snapshot.resolveCharacterPath(ch.characterId, ch.expression));
      SnapshotSpriteLayout spriteLayout = estimateSnapshotSpriteLayout(
          firstLayerPath(spritePathSpec), characterHeight * ch.scale,
          sceneW, sceneH, framing.baselineY(), ch.scale);
      double[] spriteSize = spriteLayout.size();
      double charW = spriteSize[0];
      double charH = spriteSize[1];
      double leftX = snapshotPositionToLeftX(ch, sceneW, charW);
      double bottomY = snapshotPositionBottomY(ch, sceneH, spriteLayout.baselineY());
      Sprite2D sprite = new Sprite2D(spritePathSpec, charW, charH);
      // Character-friendly pivot for puppeteering: bottom-center (feet/contact point).
      sprite.setOrigin(0.5, 1.0);
      // Keep visual placement equivalent to prior top-left anchoring.
      sprite.setPosition(leftX + (charW * 0.5), bottomY);
      if (ch.layerOrder != null) sprite.setZ(ch.layerOrder);
      scene.add(sprite);
      scene.registerEntity(ch.characterId, sprite);
    }

    return scene;
  }

  /** Adds one sprite for each layer, all of the same size and position, and registers the names of layers and groups. */
  private void addLayeredSnapshotCharacter(
      JesScene2D scene,
      PuppeteerLauncherPanel.SceneSnapshot snapshot,
      PuppeteerLauncherPanel.CharacterEntry ch,
      List<PuppeteerLauncherPanel.CharacterLayerEntry> layers,
      double sceneW,
      double sceneH,
      double characterHeight,
      double characterBaselineY
  ) {
    if (scene == null || ch == null || layers == null || layers.isEmpty()) return;
    double charW = 1.0;
    double charH = 1.0;
    double baselineY = characterBaselineY;
    List<String> resolvedPaths = new ArrayList<>();
    for (PuppeteerLauncherPanel.CharacterLayerEntry layer : layers) {
      if (layer == null || layer.path == null || layer.path.isBlank()) continue;
      String resolvedPath = resolveProjectPath(layer.path);
      resolvedPaths.add(resolvedPath);
      SnapshotSpriteLayout layout = estimateSnapshotSpriteLayout(
          resolvedPath, characterHeight, sceneW, sceneH, characterBaselineY, ch.scale);
      double[] size = layout.size();
      charW = Math.max(charW, size[0]);
      charH = Math.max(charH, size[1]);
      if (layout.canvasAligned()) baselineY = 1.0;
    }
    if (resolvedPaths.isEmpty()) return;
    double leftX = snapshotPositionToLeftX(ch, sceneW, charW);
    double bottomY = snapshotPositionBottomY(ch, sceneH, baselineY);
    double baseZ = ch.layerOrder == null ? 0.0 : ch.layerOrder;
    int layerIndex = 0;
    Map<String, Entity2D> visibleEntitiesByLayerId = new LinkedHashMap<>();
    for (PuppeteerLauncherPanel.CharacterLayerEntry layer : layers) {
      if (layer == null || layer.path == null || layer.path.isBlank()) continue;
      String resolvedPath = resolveProjectPath(layer.path);
      String entityName = PuppeteerLauncherPanel.snapshotStableLayerEntityName(ch.characterId, layer.layerId);
      while (scene.find(entityName) != null) {
        entityName = entityName + "_" + (layerIndex + 2);
      }
      Sprite2D sprite = new Sprite2D(resolvedPath, charW, charH);
      sprite.setOrigin(0.5, 1.0);
      sprite.setPosition(leftX + (charW * 0.5), bottomY);
      // Stable scene order preserves the whole character at its declared Z.
      sprite.setZ(baseZ);
      scene.add(sprite);
      scene.registerEntity(entityName, sprite);
      for (String alias : PuppeteerLauncherPanel.equivalentSnapshotLayerEntityNames(snapshot, ch, layer.layerId)) {
        if (alias == null || alias.isBlank() || alias.equals(entityName)) continue;
        scene.registerEntityAlias(alias, sprite);
      }
      visibleEntitiesByLayerId.putIfAbsent(layer.layerId, sprite);
      layerIndex++;
    }
    for (PuppeteerLauncherPanel.CharacterLayerGroupEntry group :
        snapshot.resolveCharacterLayerGroups(ch.characterId, ch.expression)) {
      if (group == null) continue;
      Entity2D anchor = null;
      for (String layerId : group.layerIds) {
        anchor = visibleEntitiesByLayerId.get(layerId);
        if (anchor != null) break;
      }
      if (anchor == null) {
        var groups = snapshot.resolveCharacterLayerGroups(ch.characterId, ch.expression);
        for (var layer : layers) {
          if (PuppeteerLauncherPanel.snapshotLayerGroupChain(layer.layerId, groups).contains(group)) {
            anchor = visibleEntitiesByLayerId.get(layer.layerId);
            if (anchor != null) break;
          }
        }
      }
      if (anchor == null) continue;
      for (String alias : PuppeteerLauncherPanel.equivalentSnapshotLayerGroupEntityNames(
          snapshot, ch, group.groupId)) {
        if (alias != null && !alias.isBlank()) scene.registerEntityAlias(alias, anchor);
      }
    }
  }

  /** Spreads entities without a known position over the stage. */
  private String fallbackTrackPosition(int index, int total) {
    if (total <= 1) return "center";
    return switch (Math.max(0, index) % 5) {
      case 0 -> "left";
      case 1 -> "center";
      case 2 -> "right";
      case 3 -> "far_left";
      default -> "far_right";
    };
  }

  /** Returns the left edge of a sprite at a named position. Unknown names mean the center. */
  private double positionToLeftX(String position, double sceneW, double spriteW) {
    if (position == null) return (sceneW - spriteW) * 0.5;
    return switch (position) {
      case "far_left"  -> sceneW * 0.05;
      case "left"      -> sceneW * 0.20;
      case "center"    -> (sceneW - spriteW) * 0.5;
      case "right"     -> sceneW * 0.80 - spriteW;
      case "far_right" -> sceneW * 0.95 - spriteW;
      default          -> (sceneW - spriteW) * 0.5;
    };
  }

  /** Returns the left edge of a character, at its custom position if it has one. */
  private double snapshotPositionToLeftX(
      PuppeteerLauncherPanel.CharacterEntry character, double sceneW, double spriteW) {
    if (character != null && character.customPosition && Double.isFinite(character.positionX)) {
      return (sceneW * character.positionX) - (spriteW * 0.5);
    }
    return positionToLeftX(character == null ? null : character.position, sceneW, spriteW);
  }

  /** Returns the lower edge of a character, at its custom position if it has one. */
  private double snapshotPositionBottomY(
      PuppeteerLauncherPanel.CharacterEntry character, double sceneH, double baselineY) {
    if (character != null && character.customPosition
        && Double.isFinite(character.positionY) && character.positionY >= 0.0) {
      return sceneH * character.positionY;
    }
    return sceneH * baselineY;
  }

  /** Reads the character height and baseline from the project's UI style, or returns the runtime's defaults. */
  private PuppeteerCharacterFraming resolvePuppeteerCharacterFraming() {
    double heightFactor = 0.85;
    double baselineY = 1.0;
    if (projectRoot == null || !projectRoot.isDirectory()) {
      return new PuppeteerCharacterFraming(heightFactor, baselineY);
    }
    try {
      VnUiStyleSpec style = VnUiLayoutLoader.loadFromProjectRootWithDiagnostics(projectRoot).style();
      if (style != null) {
        if (style.characterHeightFactor() != null) {
          heightFactor = Math.max(0.1, Math.min(3.0, style.characterHeightFactor()));
        }
        if (style.characterBaselineY() != null) {
          baselineY = Math.max(-0.5, Math.min(2.0, style.characterBaselineY()));
        }
      }
    } catch (Exception ignored) {
      // Snapshot construction retains runtime defaults if a project's optional UI layout is bad.
    }
    return new PuppeteerCharacterFraming(heightFactor, baselineY);
  }

  /**
   * Returns a sprite's size and baseline. Images with the viewport's shape fill it, others get {@code targetHeight}.
   * Unreadable images are taken to be half as wide as high.
   */
  private SnapshotSpriteLayout estimateSnapshotSpriteLayout(
      String spritePath,
      double targetHeight,
      double viewportWidth,
      double viewportHeight,
      double baselineY,
      double characterScale
  ) {
    double height = Math.max(1.0, targetHeight);
    double width = height * 0.5;
    boolean canvasAligned = false;
    if (spritePath != null && !spritePath.isBlank()) {
      try {
        var image = imageDimensions.read(spritePath);
        if (image.getWidth() > 0.0 && image.getHeight() > 0.0) {
          double imageAspect = image.getWidth() / image.getHeight();
          double viewportAspect = viewportWidth / Math.max(1.0, viewportHeight);
          canvasAligned = Math.abs(imageAspect - viewportAspect)
              <= Math.max(1e-6, viewportAspect * 0.001);
          height = canvasAligned ? Math.max(1.0, viewportHeight) * characterScale : height;
          width = image.getWidth() * (height / image.getHeight());
        }
      } catch (Exception ignored) {
        // Keep the deterministic fallback size for missing or unreadable source art.
      }
    }
    return new SnapshotSpriteLayout(
        new double[] { width, height }, canvasAligned ? 1.0 : baselineY, canvasAligned);
  }

  /** Returns width and height for the target height. Unreadable images are taken to be half as wide as high. */
  private double[] estimateSpriteSize(String spritePath, double targetHeight) {
    double height = Math.max(1.0, targetHeight);
    double width = height * 0.5;
    if (spritePath == null || spritePath.isBlank()) return new double[] { width, height };
    try {
      var image = imageDimensions.read(spritePath);
      if (image.getWidth() > 0.0 && image.getHeight() > 0.0) {
        width = image.getWidth() * (height / image.getHeight());
      }
    } catch (Exception ignored) {
            // reason: non-critical operation; exception swallowed to prevent crash propagation
    }
    return new double[] { width, height };
  }

  /** Character height and baseline as fractions of the viewport's height. */
  private record PuppeteerCharacterFraming(double heightFactor, double baselineY) {
  }

  /** A sprite's width and height, its baseline, and whether it fills the viewport like a full canvas. */
  private record SnapshotSpriteLayout(double[] size, double baselineY, boolean canvasAligned) {
  }

  /** Returns the first path of a list separated by {@code |}. */
  private static String firstLayerPath(String pathSpec) {
    if (pathSpec == null) return "";
    int idx = pathSpec.indexOf('|');
    String raw = idx >= 0 ? pathSpec.substring(0, idx) : pathSpec;
    return raw == null ? "" : raw.trim();
  }

  /** Returns the absolute path of a file in the project, or the given path if there is no such file. */
  private String resolveProjectPath(String relativePath) {
    if (relativePath == null) return "";
    if (projectRoot != null) {
      File f = new File(projectRoot, relativePath);
      if (f.exists()) return f.getAbsolutePath();
    }
    return relativePath;
  }

  /** Resolves each path of a list separated by {@code |}. */
  private String resolveProjectPathSpec(String pathSpec) {
    if (pathSpec == null || pathSpec.isBlank()) return "";
    if (pathSpec.indexOf('|') < 0) return resolveProjectPath(pathSpec.trim());
    StringBuilder out = new StringBuilder();
    for (String token : pathSpec.split("\\|")) {
      String part = token == null ? "" : token.trim();
      if (part.isEmpty()) continue;
      if (!out.isEmpty()) out.append(" | ");
      out.append(resolveProjectPath(part));
    }
    return out.toString();
  }
}
