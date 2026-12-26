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

/** Applies the timelines that ran before a story position to its scene, so that Puppeteer starts where the story is. */
public final class PuppeteerSnapshotReplay {

  private final PuppeteerSnapshotSceneBuilder scenes;
  private final PuppeteerTimelineImports imports;

  public PuppeteerSnapshotReplay(PuppeteerSnapshotSceneBuilder scenes, PuppeteerTimelineImports imports) {
    this.scenes = scenes;
    this.imports = imports;
  }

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
    double[] size = PuppeteerWindow.entityVisualSize(entity);
    entity.setPosition(
        entity.getX() + ((originX - entity.getOriginX()) * size[0]),
        entity.getY() + ((originY - entity.getOriginY()) * size[1]));
    entity.setOrigin(originX, originY);
  }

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
      double[] size = PuppeteerWindow.entityVisualSize(entity);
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
        if (state.shouldApplyX() || state.shouldApplyY()) {
          entity.setPosition(
              state.shouldApplyX() ? state.x : entity.getX(),
              state.shouldApplyY() ? state.y : entity.getY());
        }
        if (state.shouldApplyPivotX() || state.shouldApplyPivotY()) {
          entity.setOrigin(
              state.shouldApplyPivotX() ? state.pivotX : entity.getOriginX(),
              state.shouldApplyPivotY() ? state.pivotY : entity.getOriginY());
        }
        if (state.shouldApplyRotation()) {
          entity.setRotationDeg(state.rotation);
        }
        if (state.shouldApplyScaleX() || state.shouldApplyScaleY()) {
          entity.setScale(
              state.shouldApplyScaleX() ? state.scaleX : entity.getScaleX(),
              state.shouldApplyScaleY() ? state.scaleY : entity.getScaleY());
        }
      }
    }
  }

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

  private static double mirrorFactor(double mirrorX) {
    if (!Double.isFinite(mirrorX)) return 1.0;
    double clamped = Math.max(0.0, Math.min(1.0, mirrorX));
    return Math.cos(clamped * Math.PI);
  }

  private static final class SnapshotCharacterTimelineState {
    private double x;
    private double y;
    private double scaleX = 1.0;
    private double scaleY = 1.0;
    private double rotation;
    private double pivotX = 0.5;
    private double pivotY = 1.0;
    private int xCount;
    private int yCount;
    private int scaleXCount;
    private int scaleYCount;
    private int rotationCount;
    private int pivotXCount;
    private int pivotYCount;
    private boolean xConsistent = true;
    private boolean yConsistent = true;
    private boolean scaleXConsistent = true;
    private boolean scaleYConsistent = true;
    private boolean rotationConsistent = true;
    private boolean pivotXConsistent = true;
    private boolean pivotYConsistent = true;
    private boolean characterX;
    private boolean characterY;
    private boolean characterScaleX;
    private boolean characterScaleY;
    private boolean characterRotation;
    private boolean characterPivotX;
    private boolean characterPivotY;

    private void accept(EntityTrack track, double timeMs, boolean characterTrack) {
      if (track == null) return;
      acceptX(track.hasKeyframes(PropertyType.X), track.hasKeyframes(PropertyType.X)
          ? track.getValueAt(PropertyType.X, timeMs)
          : 0.0, characterTrack);
      acceptY(track.hasKeyframes(PropertyType.Y), track.hasKeyframes(PropertyType.Y)
          ? track.getValueAt(PropertyType.Y, timeMs)
          : 0.0, characterTrack);

      boolean hasScaleX = track.hasKeyframes(PropertyType.SCALE_X) || track.hasKeyframes(PropertyType.MIRROR_X);
      double nextScaleX = track.hasKeyframes(PropertyType.SCALE_X)
          ? track.getValueAt(PropertyType.SCALE_X, timeMs)
          : 1.0;
      if (track.hasKeyframes(PropertyType.MIRROR_X)) {
        nextScaleX *= mirrorFactor(track.getValueAt(PropertyType.MIRROR_X, timeMs));
      }
      acceptScaleX(hasScaleX, nextScaleX, characterTrack);
      acceptScaleY(track.hasKeyframes(PropertyType.SCALE_Y), track.hasKeyframes(PropertyType.SCALE_Y)
          ? track.getValueAt(PropertyType.SCALE_Y, timeMs)
          : 1.0, characterTrack);
      acceptRotation(track.hasKeyframes(PropertyType.ROTATION), track.hasKeyframes(PropertyType.ROTATION)
          ? track.getValueAt(PropertyType.ROTATION, timeMs)
          : 0.0, characterTrack);
      acceptPivotX(track.hasKeyframes(PropertyType.PIVOT_X), track.hasKeyframes(PropertyType.PIVOT_X)
          ? track.getValueAt(PropertyType.PIVOT_X, timeMs)
          : 0.5, characterTrack);
      acceptPivotY(track.hasKeyframes(PropertyType.PIVOT_Y), track.hasKeyframes(PropertyType.PIVOT_Y)
          ? track.getValueAt(PropertyType.PIVOT_Y, timeMs)
          : 1.0, characterTrack);
    }

    private void acceptX(boolean hasValue, double value, boolean characterTrack) {
      if (!hasValue || !Double.isFinite(value)) return;
      if (xCount > 0 && Math.abs(value - x) > 0.01) xConsistent = false;
      x = value;
      xCount++;
      characterX |= characterTrack;
    }

    private void acceptY(boolean hasValue, double value, boolean characterTrack) {
      if (!hasValue || !Double.isFinite(value)) return;
      if (yCount > 0 && Math.abs(value - y) > 0.01) yConsistent = false;
      y = value;
      yCount++;
      characterY |= characterTrack;
    }

    private void acceptScaleX(boolean hasValue, double value, boolean characterTrack) {
      if (!hasValue || !Double.isFinite(value)) return;
      if (scaleXCount > 0 && Math.abs(value - scaleX) > 0.0001) scaleXConsistent = false;
      scaleX = value;
      scaleXCount++;
      characterScaleX |= characterTrack;
    }

    private void acceptScaleY(boolean hasValue, double value, boolean characterTrack) {
      if (!hasValue || !Double.isFinite(value)) return;
      if (scaleYCount > 0 && Math.abs(value - scaleY) > 0.0001) scaleYConsistent = false;
      scaleY = value;
      scaleYCount++;
      characterScaleY |= characterTrack;
    }

    private void acceptRotation(boolean hasValue, double value, boolean characterTrack) {
      if (!hasValue || !Double.isFinite(value)) return;
      if (rotationCount > 0 && Math.abs(value - rotation) > 0.0001) rotationConsistent = false;
      rotation = value;
      rotationCount++;
      characterRotation |= characterTrack;
    }

    private void acceptPivotX(boolean hasValue, double value, boolean characterTrack) {
      if (!hasValue || !Double.isFinite(value)) return;
      if (pivotXCount > 0 && Math.abs(value - pivotX) > 0.0001) pivotXConsistent = false;
      pivotX = value;
      pivotXCount++;
      characterPivotX |= characterTrack;
    }

    private void acceptPivotY(boolean hasValue, double value, boolean characterTrack) {
      if (!hasValue || !Double.isFinite(value)) return;
      if (pivotYCount > 0 && Math.abs(value - pivotY) > 0.0001) pivotYConsistent = false;
      pivotY = value;
      pivotYCount++;
      characterPivotY |= characterTrack;
    }

    private boolean shouldApplyX() {
      return characterX || (xCount > 1 && xConsistent);
    }

    private boolean shouldApplyY() {
      return characterY || (yCount > 1 && yConsistent);
    }

    private boolean shouldApplyScaleX() {
      return characterScaleX || (scaleXCount > 1 && scaleXConsistent);
    }

    private boolean shouldApplyScaleY() {
      return characterScaleY || (scaleYCount > 1 && scaleYConsistent);
    }

    private boolean shouldApplyRotation() {
      return characterRotation || (rotationCount > 1 && rotationConsistent);
    }

    private boolean shouldApplyPivotX() {
      return characterPivotX || (pivotXCount > 1 && pivotXConsistent);
    }

    private boolean shouldApplyPivotY() {
      return characterPivotY || (pivotYCount > 1 && pivotYConsistent);
    }
  }

  private record SnapshotLayerGroupTarget(
      PuppeteerLauncherPanel.CharacterLayerGroupEntry group,
      List<Entity2D> members
  ) {
  }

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
