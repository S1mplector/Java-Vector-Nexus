package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.jvn.core.scene2d.Entity2D;
import com.jvn.editor.ui.PuppeteerLauncherPanel;
import com.jvn.scripting.jes.runtime.JesScene2D;

/** Which scene entities belong to the characters of a story position. */
final class PuppeteerSnapshotEntities {

  private PuppeteerSnapshotEntities() {}

  static Set<String> currentSnapshotEntityNames(PuppeteerLauncherPanel.SceneSnapshot snapshot) {
    Set<String> names = new LinkedHashSet<>();
    if (snapshot == null) return names;
    for (PuppeteerLauncherPanel.CharacterEntry character : snapshot.characters) {
      names.addAll(currentSnapshotEntityNames(snapshot, character));
    }
    return names;
  }

  static List<String> currentSnapshotEntityNames(
      PuppeteerLauncherPanel.SceneSnapshot snapshot,
      PuppeteerLauncherPanel.CharacterEntry character
  ) {
    if (snapshot == null || character == null) return List.of();
    List<PuppeteerLauncherPanel.CharacterLayerEntry> layers =
        snapshot.resolveCharacterLayers(character.characterId, character.expression);
    if (layers.isEmpty()) return List.of(character.characterId);
    LinkedHashSet<String> names = new LinkedHashSet<>();
    for (PuppeteerLauncherPanel.CharacterLayerEntry layer : layers) {
      if (layer == null || layer.path == null || layer.path.isBlank()) continue;
      names.addAll(PuppeteerLauncherPanel.equivalentSnapshotLayerEntityNames(snapshot, character, layer.layerId));
      names.addAll(PuppeteerLauncherPanel.snapshotLayerOccurrenceNames(snapshot, character, layer.layerId));
    }
    for (PuppeteerLauncherPanel.CharacterLayerGroupEntry group :
        snapshot.resolveCharacterLayerGroups(character.characterId, character.expression)) {
      if (group == null || group.groupId == null || group.groupId.isBlank()) continue;
      names.addAll(PuppeteerLauncherPanel.equivalentSnapshotLayerGroupEntityNames(snapshot, character, group.groupId));
    }
    return new ArrayList<>(names);
  }

  static Entity2D firstSnapshotEntity(
      JesScene2D scene,
      PuppeteerLauncherPanel.SceneSnapshot snapshot,
      PuppeteerLauncherPanel.CharacterEntry snapshotEntry
  ) {
    if (scene == null || snapshot == null || snapshotEntry == null) return null;
    for (String entityName : currentSnapshotEntityNames(snapshot, snapshotEntry)) {
      Entity2D entity = scene.find(entityName);
      if (entity != null) return entity;
    }
    return null;
  }

  static String resolveSnapshotTrackCharacter(
      String entityName,
      PuppeteerLauncherPanel.SceneSnapshot snapshot
  ) {
    if (entityName == null || entityName.isBlank() || snapshot == null || snapshot.characters.isEmpty()) {
      return null;
    }
    String target = entityName.trim();
    List<PuppeteerLauncherPanel.CharacterEntry> characters = new ArrayList<>(snapshot.characters);
    characters.sort((a, b) -> Integer.compare(
        selectorSafeName(b == null ? "" : b.characterId).length(),
        selectorSafeName(a == null ? "" : a.characterId).length()));
    for (PuppeteerLauncherPanel.CharacterEntry character : characters) {
      if (character == null || character.characterId == null || character.characterId.isBlank()) continue;
      String characterId = character.characterId.trim();
      String safeCharacter = selectorSafeName(characterId);
      if (target.equals(characterId) || target.equals(safeCharacter)) return characterId;
      if (!safeCharacter.isBlank() && target.startsWith(safeCharacter + "_")) return characterId;
    }
    return null;
  }

  static boolean isVisibleSnapshotTarget(
      PuppeteerLauncherPanel.SceneSnapshot snapshot,
      PuppeteerLauncherPanel.CharacterEntry snapshotEntry,
      String entityName
  ) {
    if (snapshot == null || snapshotEntry == null || entityName == null || entityName.isBlank()) return true;
    if (entityName.equals(snapshotEntry.characterId)) return true;
    return currentSnapshotEntityNames(snapshot, snapshotEntry).contains(entityName);
  }

  static String selectorSafeName(String raw) {
    return PuppeteerLauncherPanel.selectorSafeName(raw);
  }
}
