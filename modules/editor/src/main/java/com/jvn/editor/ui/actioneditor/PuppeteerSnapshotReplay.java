package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.jvn.core.scene2d.Entity2D;
import com.jvn.core.scene2d.Label2D;
import com.jvn.core.scene2d.Panel2D;
import com.jvn.core.scene2d.Sprite2D;
import com.jvn.editor.ui.PuppeteerLauncherPanel;
import com.jvn.scripting.jes.runtime.JesScene2D;

/**
 * Applies the timelines that ran before a story position to its scene, so that Puppeteer starts where the story
 * is.
 *
 * <p>The scene from {@link PuppeteerSnapshotSceneBuilder} shows the characters where the script placed them. If
 * a timeline has moved them since, the position in the story looks different. This class loads each of those
 * timelines in order and sets the entities to the values of its last frame. Nothing is animated, and the values
 * in between don't matter.
 *
 * <p>Layers need extra care. A timeline can move a whole character through its own name, through a group or
 * through all of its layers, so the result is spread to the layers that are visible at the position. Camera
 * tracks are left out.
 */
public final class PuppeteerSnapshotReplay {

  private final PuppeteerSnapshotSceneBuilder scenes;
  private final PuppeteerTimelineImports imports;

  /** Creates a replay that adds missing entities with {@code scenes} and reads timelines with {@code imports}. */
  public PuppeteerSnapshotReplay(PuppeteerSnapshotSceneBuilder scenes, PuppeteerTimelineImports imports) {
    this.scenes = scenes;
    this.imports = imports;
  }

  /**
   * Moves the scene to where all timelines up to the position leave it. {@code selectedTimelineName} is the timeline
   * the user chose, or null. {@code vnOffsetBaselines} holds the values that story offsets are added to.
   */
  public void applySnapshotTimelineEndStateToScene(
      JesScene2D scene,
      PuppeteerLauncherPanel.SceneSnapshot snapshot,
      String selectedTimelineName,
      Map<String, Map<PropertyType, Double>> vnOffsetBaselines
  ) {
    if (scene == null || snapshot == null || !snapshot.hasTimelineContext()) return;
    Map<String, Map<PropertyType, Double>> snapshotBaselines = snapshotTimelineBaselines(
        scene, snapshot, vnOffsetBaselines);
    if (selectedTimelineName == null && snapshot.hasInlineTimelineHistory()) {
      boolean applied = false;
      var groupReplay = new PuppeteerGroupReplay();
      for (PuppeteerLauncherPanel.InlineTimelineContext context : snapshot.inlineTimelineHistory) {
        AnimationProject stateTimeline = imports.importInlineTimelineFromSnapshot(snapshot, context, false);
        if (stateTimeline == null) continue;
        groupReplay.record(stateTimeline);
        applySnapshotStateTimelineToScene(scene, snapshot, stateTimeline, true, snapshotBaselines);
        applied = true;
      }
      if (applied) {
        groupReplay.apply(scene, snapshot, snapshotBaselines);
        return;
      }
    }
    AnimationProject stateTimeline = imports.importTimelineFromSnapshot(snapshot, false);
    if (stateTimeline == null) return;
    boolean usesVnOffsets = selectedTimelineName == null
        && stateTimeline.getSceneEntitySnapshotsView().isEmpty()
        && snapshot.hasTimelineContext();
    applySnapshotStateTimelineToScene(scene, snapshot, stateTimeline, usesVnOffsets, snapshotBaselines);
  }

  /** Completes the given starting values with those of the scene, its characters and their groups. */
  private Map<String, Map<PropertyType, Double>> snapshotTimelineBaselines(
      JesScene2D scene,
      PuppeteerLauncherPanel.SceneSnapshot snapshot,
      Map<String, Map<PropertyType, Double>> provided
  ) {
    Map<String, Map<PropertyType, Double>> baselines = new LinkedHashMap<>();
    if (provided != null) baselines.putAll(provided);
    if (scene == null || snapshot == null) return baselines;
    for (String name : scene.names()) {
      Entity2D entity = scene.find(name);
      if (entity != null) baselines.putIfAbsent(name, PuppeteerTimelineBaselines.captureEntityProperties(entity));
    }
    for (PuppeteerLauncherPanel.CharacterEntry character : snapshot.characters) {
      if (character == null) continue;
      Entity2D anchor = PuppeteerSnapshotEntities.firstSnapshotEntity(scene, snapshot, character);
      if (anchor != null && character.characterId != null && !character.characterId.isBlank()) {
        baselines.putIfAbsent(character.characterId, PuppeteerTimelineBaselines.captureEntityProperties(anchor));
        String safeCharacter = PuppeteerSnapshotEntities.selectorSafeName(character.characterId);
        if (!safeCharacter.isBlank()) {
          baselines.putIfAbsent(safeCharacter, PuppeteerTimelineBaselines.captureEntityProperties(anchor));
        }
      }
      for (PuppeteerLauncherPanel.CharacterLayerGroupEntry group :
          snapshot.resolveCharacterLayerGroups(character.characterId, character.expression)) {
        if (group == null) continue;
        for (String alias : PuppeteerLauncherPanel.equivalentSnapshotLayerGroupEntityNames(
            snapshot, character, group.groupId)) {
          Entity2D groupAnchor = scene.find(alias);
          if (groupAnchor != null && alias != null && !alias.isBlank()) {
            baselines.putIfAbsent(alias, PuppeteerTimelineBaselines.captureEntityProperties(groupAnchor));
          }
        }
      }
    }
    return baselines;
  }

  /** Like {@link #applySnapshotTimelineEndStateToScene}, but stops before the timeline that is opened for editing. */
  public void applySnapshotTimelineHistoryBeforeLoadedTimeline(
      JesScene2D scene,
      PuppeteerLauncherPanel.SceneSnapshot snapshot,
      Map<String, Map<PropertyType, Double>> vnOffsetBaselines
  ) {
    if (scene == null || snapshot == null || !snapshot.hasInlineTimelineHistory()) return;
    Map<String, Map<PropertyType, Double>> snapshotBaselines = snapshotTimelineBaselines(
        scene, snapshot, vnOffsetBaselines);
    PuppeteerLauncherPanel.InlineTimelineContext loadedTimeline = snapshot.hasInlineTimeline()
        ? snapshot.inlineTimelineHistory.get(snapshot.inlineTimelineHistory.size() - 1)
        : null;
    var groupReplay = new PuppeteerGroupReplay();
    for (PuppeteerLauncherPanel.InlineTimelineContext context : snapshot.inlineTimelineHistory) {
      if (context == null) continue;
      if (loadedTimeline != null
          && context.startLine() == loadedTimeline.startLine()
          && context.endLine() == loadedTimeline.endLine()) {
        break;
      }
      AnimationProject stateTimeline = imports.importInlineTimelineFromSnapshot(snapshot, context, false);
      if (stateTimeline == null) continue;
      groupReplay.record(stateTimeline);
      applySnapshotStateTimelineToScene(scene, snapshot, stateTimeline, true, snapshotBaselines);
    }
    groupReplay.apply(scene, snapshot, snapshotBaselines);
  }

  /** Applies the last frame of one timeline, then hides entities that were only added for it. */
  private void applySnapshotStateTimelineToScene(
      JesScene2D scene,
      PuppeteerLauncherPanel.SceneSnapshot snapshot,
      AnimationProject stateTimeline,
      boolean usesVnOffsets,
      Map<String, Map<PropertyType, Double>> vnOffsetBaselines
  ) {
    if (scene == null || snapshot == null || stateTimeline == null) return;
    Set<String> snapshotEntities = PuppeteerSnapshotEntities.currentSnapshotEntityNames(snapshot);
    if (scene.find("bg_current") != null) {
      snapshotEntities.add("bg_current");
      if (snapshot.backgroundId != null) snapshotEntities.add("bg_" + snapshot.backgroundId);
    }
    if (scene.find("bg_prev") != null) snapshotEntities.add("bg_prev");
    scenes.ensureSceneEntitiesForProject(scene, stateTimeline, snapshot);
    PuppeteerTimelineBaselines.rebaseImportedPuppeteerProject(
        scene,
        stateTimeline,
        usesVnOffsets && stateTimeline.getSceneEntitySnapshotsView().isEmpty(),
        vnOffsetBaselines);
    applyTimelineFrameToScene(scene, stateTimeline, stateTimeline.getTotalDurationMs(), snapshot);
    hideReplayOnlyEntities(scene, stateTimeline, snapshotEntities);
  }

  /** Sets every entity to its value at a time. Camera tracks are skipped. */
  private void applyTimelineFrameToScene(
      JesScene2D scene,
      AnimationProject project,
      double timeMs,
      PuppeteerLauncherPanel.SceneSnapshot snapshot
  ) {
    if (scene == null || project == null) return;
    double t = Math.max(0.0, timeMs);
    Map<String, SnapshotCharacterTimelineState> characterStates = snapshot == null
        ? Map.of()
        : new LinkedHashMap<>();
    for (EntityTrack track : project.getTracks()) {
      if (track == null || PuppeteerTimelineBaselines.isCameraTrack(track)) continue;
      SnapshotLayerGroupTarget groupTarget = resolveSnapshotLayerGroupTarget(
          scene, snapshot, track.getEntityName());
      if (groupTarget != null) {
        for (Entity2D member : groupTarget.members()) {
          applySnapshotGroupPivot(member, groupTarget.group(), track);
          applyTimelineTrackFrame(member, track, t);
        }
        // A declared but inactive overlapping group is still a resolved group target. Do not
        // fall through and reinterpret it as a whole-character alias.
        continue;
      }
      String characterId = PuppeteerSnapshotEntities.resolveSnapshotTrackCharacter(track.getEntityName(), snapshot);
      if (characterId != null && !characterId.isBlank()) {
        characterStates
            .computeIfAbsent(characterId, ignored -> new SnapshotCharacterTimelineState())
            .accept(track, t, track.getEntityName() != null && track.getEntityName().trim().equals(characterId));
      }
      Entity2D entity = scene.find(track.getEntityName());
      if (entity == null) continue;

      applyTimelineTrackFrame(entity, track, t);
    }
    applySnapshotCharacterTimelineStates(scene, snapshot, characterStates);
  }

  /** Returns the layer group that a track moves, with its members in the scene, or null if it isn't a group. */
  private SnapshotLayerGroupTarget resolveSnapshotLayerGroupTarget(
      JesScene2D scene,
      PuppeteerLauncherPanel.SceneSnapshot snapshot,
      String entityName
  ) {
    if (scene == null || snapshot == null || entityName == null || entityName.isBlank()) return null;
    String target = entityName.trim();
    for (PuppeteerLauncherPanel.CharacterEntry character : snapshot.characters) {
      if (character == null) continue;
      List<PuppeteerLauncherPanel.CharacterLayerEntry> visibleLayers =
          snapshot.resolveCharacterLayers(character.characterId, character.expression);
      List<PuppeteerLauncherPanel.CharacterLayerGroupEntry> visibleGroups =
          snapshot.resolveCharacterLayerGroups(character.characterId, character.expression);
      for (PuppeteerLauncherPanel.CharacterLayerGroupEntry group : visibleGroups) {
        if (group == null || !PuppeteerLauncherPanel.equivalentSnapshotLayerGroupEntityNames(
            snapshot, character, group.groupId).contains(target)) {
          continue;
        }
        List<Entity2D> members = new ArrayList<>();
        for (PuppeteerLauncherPanel.CharacterLayerEntry layer : visibleLayers) {
          if (layer == null || !PuppeteerLauncherPanel.snapshotLayerGroupChain(layer.layerId, visibleGroups).contains(group)) {
            continue;
          }
          for (String occurrence : PuppeteerLauncherPanel.snapshotLayerOccurrenceNames(snapshot, character, layer.layerId)) {
            Entity2D member = scene.find(occurrence);
            if (member != null && !members.contains(member)) members.add(member);
          }
        }
        return new SnapshotLayerGroupTarget(group, List.copyOf(members));
      }
    }
    return null;
  }

  /** Moves the entity's pivot to that of its group without moving its picture, unless the track animates the pivot. */
  private void applySnapshotGroupPivot(
      Entity2D entity,
      PuppeteerLauncherPanel.CharacterLayerGroupEntry group,
      EntityTrack track
  ) {
    if (entity == null || group == null || !group.hasPivot || track == null) return;
    if (track.hasKeyframes(PropertyType.PIVOT_X) || track.hasKeyframes(PropertyType.PIVOT_Y)) return;
    double originX = group.pivotX;
    double originY = group.pivotY;
    if (Math.abs(originX - entity.getOriginX()) <= 1e-9
        && Math.abs(originY - entity.getOriginY()) <= 1e-9) {
      return;
    }
    double[] size = PuppeteerEntityValues.entityVisualSize(entity);
    entity.setPosition(
        entity.getX() + ((originX - entity.getOriginX()) * size[0]),
        entity.getY() + ((originY - entity.getOriginY()) * size[1]));
    entity.setOrigin(originX, originY);
  }

  /** Sets the entity to the track's values at a time. Properties without keyframes stay as they are. */
  private void applyTimelineTrackFrame(Entity2D entity, EntityTrack track, double timeMs) {
    if (entity == null || track == null) return;
    boolean hasX = track.hasKeyframes(PropertyType.X);
    boolean hasY = track.hasKeyframes(PropertyType.Y);
    boolean hasPivotX = track.hasKeyframes(PropertyType.PIVOT_X);
    boolean hasPivotY = track.hasKeyframes(PropertyType.PIVOT_Y);
    double x = hasX ? track.getValueAt(PropertyType.X, timeMs) : entity.getX();
    double y = hasY ? track.getValueAt(PropertyType.Y, timeMs) : entity.getY();
    if (track.hasKeyframes(PropertyType.Z)) {
      entity.setZ(track.getValueAt(PropertyType.Z, timeMs));
    }
    double ox = hasPivotX
        ? track.getValueAt(PropertyType.PIVOT_X, timeMs)
        : entity.getOriginX();
    double oy = hasPivotY
        ? track.getValueAt(PropertyType.PIVOT_Y, timeMs)
        : entity.getOriginY();
    if (hasPivotX || hasPivotY) {
      double[] size = PuppeteerEntityValues.entityVisualSize(entity);
      if (!hasX) x += (ox - entity.getOriginX()) * size[0];
      if (!hasY) y += (oy - entity.getOriginY()) * size[1];
    }
    if (hasX || hasY || hasPivotX || hasPivotY) {
      entity.setPosition(x, y);
    }
    if (hasPivotX || hasPivotY) {
      entity.setOrigin(ox, oy);
    }
    if (track.hasKeyframes(PropertyType.ROTATION)) {
      entity.setRotationDeg(track.getValueAt(PropertyType.ROTATION, timeMs));
    }
    double sx = track.hasKeyframes(PropertyType.SCALE_X)
        ? track.getValueAt(PropertyType.SCALE_X, timeMs)
        : entity.getScaleX();
    if (track.hasKeyframes(PropertyType.MIRROR_X)) {
      sx *= mirrorFactor(track.getValueAt(PropertyType.MIRROR_X, timeMs));
    }
    double sy = track.hasKeyframes(PropertyType.SCALE_Y)
        ? track.getValueAt(PropertyType.SCALE_Y, timeMs)
        : entity.getScaleY();
    if (track.hasKeyframes(PropertyType.SCALE_X)
        || track.hasKeyframes(PropertyType.SCALE_Y)
        || track.hasKeyframes(PropertyType.MIRROR_X)) {
      entity.setScale(sx, sy);
    }
    if (track.hasKeyframes(PropertyType.VISIBILITY)) {
      entity.setVisible(track.getValueAt(PropertyType.VISIBILITY, timeMs) >= 0.5);
    }
    if (track.hasKeyframes(PropertyType.ALPHA)) {
      applyEntityAlpha(entity, track.getValueAt(PropertyType.ALPHA, timeMs));
    }
    applyTimelineFrameEffects(entity, track, timeMs);
  }

  /** Applies movement that concerns a whole character to all of its visible layers. */
  private void applySnapshotCharacterTimelineStates(
      JesScene2D scene,
      PuppeteerLauncherPanel.SceneSnapshot snapshot,
      Map<String, SnapshotCharacterTimelineState> characterStates
  ) {
    if (scene == null || snapshot == null || characterStates == null || characterStates.isEmpty()) return;
    for (PuppeteerLauncherPanel.CharacterEntry character : snapshot.characters) {
      if (character == null || character.characterId == null || character.characterId.isBlank()) continue;
      SnapshotCharacterTimelineState state = characterStates.get(character.characterId);
      if (state == null) continue;
      for (String entityName : PuppeteerSnapshotEntities.currentSnapshotEntityNames(snapshot, character)) {
        Entity2D entity = scene.find(entityName);
        if (entity == null) continue;
        if (state.x.applies() || state.y.applies()) {
          entity.setPosition(
              state.x.orElse(entity.getX()),
              state.y.orElse(entity.getY()));
        }
        if (state.pivotX.applies() || state.pivotY.applies()) {
          entity.setOrigin(
              state.pivotX.orElse(entity.getOriginX()),
              state.pivotY.orElse(entity.getOriginY()));
        }
        if (state.rotation.applies()) {
          entity.setRotationDeg(state.rotation.value);
        }
        if (state.scaleX.applies() || state.scaleY.applies()) {
          entity.setScale(
              state.scaleX.orElse(entity.getScaleX()),
              state.scaleY.orElse(entity.getScaleY()));
        }
      }
    }
  }

  /** Hides the timeline's entities that aren't part of the story position. */
  private void hideReplayOnlyEntities(
      JesScene2D scene,
      AnimationProject stateTimeline,
      Set<String> snapshotEntities
  ) {
    if (scene == null || stateTimeline == null || snapshotEntities == null) return;
    for (EntityTrack track : stateTimeline.getTracks()) {
      if (track == null || PuppeteerTimelineBaselines.isCameraTrack(track)) continue;
      String entityName = track.getEntityName();
      if (entityName == null || entityName.isBlank() || snapshotEntities.contains(entityName)) continue;
      Entity2D entity = scene.find(entityName);
      if (entity != null) entity.setVisible(false);
    }
  }

  /** Returns the horizontal scale of a mirror value: 1 for 0, -1 for 1, and a turn in between. */
  private static double mirrorFactor(double mirrorX) {
    if (!Double.isFinite(mirrorX)) return 1.0;
    double clamped = Math.max(0.0, Math.min(1.0, mirrorX));
    return Math.cos(clamped * Math.PI);
  }

  /** What the tracks of one character and its layers say about the character as a whole. */
  private static final class SnapshotCharacterTimelineState {
    private final AgreedValue x = new AgreedValue(0.01);
    private final AgreedValue y = new AgreedValue(0.01);
    private final AgreedValue scaleX = new AgreedValue(0.0001);
    private final AgreedValue scaleY = new AgreedValue(0.0001);
    private final AgreedValue rotation = new AgreedValue(0.0001);
    private final AgreedValue pivotX = new AgreedValue(0.0001);
    private final AgreedValue pivotY = new AgreedValue(0.0001);

    /** Adds a track's values at a time. {@code characterTrack} is true if the track targets the character itself. */
    private void accept(EntityTrack track, double timeMs, boolean characterTrack) {
      if (track == null) return;
      x.accept(track, PropertyType.X, timeMs, characterTrack);
      y.accept(track, PropertyType.Y, timeMs, characterTrack);
      if (track.hasKeyframes(PropertyType.MIRROR_X)) {
        double scale = track.hasKeyframes(PropertyType.SCALE_X) ? track.getValueAt(PropertyType.SCALE_X, timeMs) : 1.0;
        scaleX.accept(scale * mirrorFactor(track.getValueAt(PropertyType.MIRROR_X, timeMs)), characterTrack);
      } else {
        scaleX.accept(track, PropertyType.SCALE_X, timeMs, characterTrack);
      }
      scaleY.accept(track, PropertyType.SCALE_Y, timeMs, characterTrack);
      rotation.accept(track, PropertyType.ROTATION, timeMs, characterTrack);
      pivotX.accept(track, PropertyType.PIVOT_X, timeMs, characterTrack);
      pivotY.accept(track, PropertyType.PIVOT_Y, timeMs, characterTrack);
    }
  }

  /** One property's last value, and whether it moves the whole character or only some of its layers. */
  private static final class AgreedValue {
    private final double tolerance;
    private double value;
    private int count;
    private boolean consistent = true;
    private boolean fromCharacter;

    /** Values further apart than {@code tolerance} count as different. */
    private AgreedValue(double tolerance) {
      this.tolerance = tolerance;
    }

    /** Adds the track's value at a time, if it animates the property. */
    private void accept(EntityTrack track, PropertyType property, double timeMs, boolean characterTrack) {
      if (track.hasKeyframes(property)) accept(track.getValueAt(property, timeMs), characterTrack);
    }

    /** Adds a value. One that isn't finite is ignored. */
    private void accept(double next, boolean characterTrack) {
      if (!Double.isFinite(next)) return;
      if (count > 0 && Math.abs(next - value) > tolerance) consistent = false;
      value = next;
      count++;
      fromCharacter |= characterTrack;
    }

    /** Returns true if the character's own track set the value, or if several layer tracks agree on it. */
    private boolean applies() {
      return fromCharacter || (count > 1 && consistent);
    }

    /** Returns the value if it applies to the whole character, otherwise {@code current}. */
    private double orElse(double current) {
      return applies() ? value : current;
    }
  }

  /** A layer group with its members in the scene. */
  private record SnapshotLayerGroupTarget(
      PuppeteerLauncherPanel.CharacterLayerGroupEntry group,
      List<Entity2D> members
  ) {
  }

  /** Sets the matrix, blur and brightness that the track animates. */
  private void applyTimelineFrameEffects(Entity2D entity, EntityTrack track, double timeMs) {
    if (entity == null || track == null) return;
    if (track.hasKeyframes(PropertyType.MATRIX_MXX)
        || track.hasKeyframes(PropertyType.MATRIX_MXY)
        || track.hasKeyframes(PropertyType.MATRIX_MYX)
        || track.hasKeyframes(PropertyType.MATRIX_MYY)
        || track.hasKeyframes(PropertyType.MATRIX_TX)
        || track.hasKeyframes(PropertyType.MATRIX_TY)) {
      entity.setSupplementalTransform(
          track.hasKeyframes(PropertyType.MATRIX_MXX) ? track.getValueAt(PropertyType.MATRIX_MXX, timeMs) : entity.getMatrixMxx(),
          track.hasKeyframes(PropertyType.MATRIX_MXY) ? track.getValueAt(PropertyType.MATRIX_MXY, timeMs) : entity.getMatrixMxy(),
          track.hasKeyframes(PropertyType.MATRIX_MYX) ? track.getValueAt(PropertyType.MATRIX_MYX, timeMs) : entity.getMatrixMyx(),
          track.hasKeyframes(PropertyType.MATRIX_MYY) ? track.getValueAt(PropertyType.MATRIX_MYY, timeMs) : entity.getMatrixMyy(),
          track.hasKeyframes(PropertyType.MATRIX_TX) ? track.getValueAt(PropertyType.MATRIX_TX, timeMs) : entity.getMatrixTx(),
          track.hasKeyframes(PropertyType.MATRIX_TY) ? track.getValueAt(PropertyType.MATRIX_TY, timeMs) : entity.getMatrixTy());
    }
    if (track.hasKeyframes(PropertyType.BLUR)) {
      entity.setBlurRadius(track.getValueAt(PropertyType.BLUR, timeMs));
    }
    if (track.hasKeyframes(PropertyType.BRIGHTNESS)) {
      entity.setBrightness(track.getValueAt(PropertyType.BRIGHTNESS, timeMs));
    }
  }

  /** Sets the opacity of a sprite, panel or label, limited to 0 to 1. Other entities have none. */
  private void applyEntityAlpha(Entity2D entity, double alpha) {
    double clamped = Math.max(0.0, Math.min(1.0, alpha));
    if (entity instanceof Sprite2D sprite) {
      sprite.setAlpha(clamped);
    } else if (entity instanceof Panel2D panel) {
      panel.setFill(panel.getFillR(), panel.getFillG(), panel.getFillB(), clamped);
    } else if (entity instanceof Label2D label) {
      label.setColor(label.getColorR(), label.getColorG(), label.getColorB(), clamped);
    }
  }
}
