package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.jvn.core.scene2d.Entity2D;
import com.jvn.editor.ui.PuppeteerLauncherPanel;
import com.jvn.scripting.jes.runtime.JesScene2D;

/**
 * Which scene entities belong to the characters of a story position.
 *
 * <p>In a story a character is one thing with an ID, but in Puppeteer's scene it can be one sprite or many, one
 * for each layer. A timeline can name the character, a layer or a group of layers. This class translates
 * between the two: it lists the entity names of a character and finds the character that a track's name belongs
 * to. {@link PuppeteerSnapshotSceneBuilder} and {@link PuppeteerSnapshotReplay} both rely on it, so that they
 * agree on the names.
 *
 * <p>It only works with names and looks up entities; it never changes a scene.
 */
final class PuppeteerSnapshotEntities {

  private PuppeteerSnapshotEntities() {}

  /** Returns the names of all entities that the visible characters use. The set can be changed by the caller. */
  static Set<String> currentSnapshotEntityNames(PuppeteerLauncherPanel.SceneSnapshot snapshot) {
    Set<String> names = new LinkedHashSet<>();
    if (snapshot == null) return names;
    for (PuppeteerLauncherPanel.CharacterEntry character : snapshot.characters) {
      names.addAll(currentSnapshotEntityNames(snapshot, character));
    }
    return names;
  }

  /** Returns the names a character's visible layers and groups can have, or its ID if it has no layers. */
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

  /** Returns the first of the character's entities that is in the scene, or null. */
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

  /**
   * Returns the ID of the character that a track moves, by its own name or by its layers' prefix, or null. Longer names
   * are tried first, so that one character's name can start with another's.
   */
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

  /** Returns false only if the name is known not to belong to the character's visible expression. */
  static boolean isVisibleSnapshotTarget(
      PuppeteerLauncherPanel.SceneSnapshot snapshot,
      PuppeteerLauncherPanel.CharacterEntry snapshotEntry,
      String entityName
  ) {
    if (snapshot == null || snapshotEntry == null || entityName == null || entityName.isBlank()) return true;
    if (entityName.equals(snapshotEntry.characterId)) return true;
    return currentSnapshotEntityNames(snapshot, snapshotEntry).contains(entityName);
  }

  /** Returns the name in the form used for entity names in a scene. */
  static String selectorSafeName(String raw) {
    return PuppeteerLauncherPanel.selectorSafeName(raw);
  }
}
