package com.jvn.core.vn.save;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.LinkOption;
import java.text.Normalizer;
import com.jvn.core.io.AtomicFiles;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import com.jvn.core.text.TextValues;
import com.jvn.core.vn.CharacterPosition;
import com.jvn.core.vn.DefaultVnInterop;
import com.jvn.core.vn.VnNodeType;
import com.jvn.core.vn.VnMusic;
import com.jvn.core.vn.VnNode;
import com.jvn.core.vn.VnParticleCommand;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnSettings;
import com.jvn.core.vn.VnState;
import com.jvn.core.vn.VnStoragePaths;
import com.jvn.core.vn.VnTimelinePose;

/**
 * Writes, reads, lists and removes the save files in one folder, and copies the state of a story into saves and
 * back.
 *
 * <p>A save is a JSON file named after its slot, with an optional picture of the same name ending in
 * {@code .png}. Saves of old engines are {@code .sav} files with serialized Java objects. They are listed too,
 * and turned into JSON when they are loaded.
 *
 * <p>Files are replaced only once the new contents are complete. A file that can't be read or that was made by
 * a newer engine is never overwritten by {@link #save(VnSaveData, String)}. Autosaves use three slots in turn,
 * see {@link #autosave(VnState)}.
 *
 * <p>Slot changes are serialized across managers in this JVM. There is no cross-process lock.
 */
public class VnSaveManager {
  private static final Logger log = LoggerFactory.getLogger(VnSaveManager.class);
  private static final Object SLOT_LOCK = new Object();
  private static final String SAVE_EXTENSION = ".json";
  private static final String LEGACY_EXTENSION = ".sav";
  private static final String AUTOSAVE_PREFIX = "_autosave_";
  private static final int AUTOSAVE_SLOT_COUNT = 3;
  /** Key of the remaining milliseconds among the values of a particle effect. */
  private static final String PARTICLES_REMAINING = "remaining";

  private final Path saveDirectory;

  /**
   * Uses a folder for the saves and creates it if necessary. If that fails, the error is only logged, and
   * saving will fail later.
   */
  public VnSaveManager(String saveDir) {
    this.saveDirectory = Paths.get(saveDir);
    try {
      Files.createDirectories(saveDirectory);
    } catch (IOException e) {
      log.error("Failed to create save directory: {}", e.getMessage());
    }
  }

  /** Uses the folder that {@link VnStoragePaths#saves} names for the running game. */
  public VnSaveManager() {
    this(VnStoragePaths.saves().toString());
  }

  /** Returns the path of the folder with the saves. */
  public String getSaveDirectory() {
    return saveDirectory.toString();
  }

  /** Returns whether the folder belongs to one game only, so that all saves in it are from that game. */
  public boolean isGameScoped() {
    return VnStoragePaths.isGameSaveDirectory(saveDirectory);
  }

  /**
   * Returns the file name used for a save, without its extension. Letters, digits, dots, hyphens and
   * underscores are kept and everything else becomes an underscore. Blank text gives {@code unnamed}.
   */
  public String sanitizeSaveName(String name) {
    return sanitizeFileName(name);
  }

  /** Returns how many slots autosaves use in turn. */
  public int getAutosaveSlotCount() {
    return AUTOSAVE_SLOT_COUNT;
  }

  /**
   * Returns the name of an autosave slot.
   *
   * @param slotIndex index from 0; values out of range give the nearest slot
   */
  public String getAutosaveSlotName(int slotIndex) {
    int idx = Math.max(0, Math.min(slotIndex, AUTOSAVE_SLOT_COUNT - 1));
    return AUTOSAVE_PREFIX + idx;
  }

  /**
   * Save the current VN state to a named slot.
   */
  public void save(VnState state, String saveName) throws IOException {
    save(snapshot(state, saveName), saveName);
  }

  private VnSaveData snapshot(VnState state, String saveName) {
    if (state == null) throw new IllegalArgumentException("state cannot be null");
    if (state.getScenario() == null) throw new IllegalStateException("VnState has no scenario");

    VnSaveData saveData = new VnSaveData();
    saveData.setSaveName(saveName);
    saveData.setSchemaVersion(VnSaveData.CURRENT_SCHEMA_VERSION);
    saveData.setScenarioId(state.getScenario().getId());
    saveData.setScriptName(state.getSourceScriptName());
    // The target background was applied when the transition began. Don't replay the transition on load.
    boolean transitioning = state.getCurrentNode() != null && state.getCurrentNode().getType() == VnNodeType.TRANSITION
        && state.getActiveTransition() != null;
    saveData.setCurrentNodeIndex(state.getCurrentNodeIndex() + (transitioning ? 1 : 0));
    saveData.setScriptOutline(ScriptOutline.of(state.getScenario()).encode());
    saveData.setCurrentBackgroundId(state.getCurrentBackgroundId());
    VnMusic music = state.getMusic();
    if (music != null) {
      saveData.setMusicTrack(music.trackId());
      saveData.setMusicLoop(music.loop());
      saveData.setMusicVolume(music.volume());
    }
    saveData.setVariables(new java.util.HashMap<>(state.getVariables()));
    saveData.setReadNodes(state.getReadNodes());
    saveData.setCallStack(state.getCallStackSnapshot());
    saveData.setGlobalPositionCharacters(state.getGlobalPositionCharactersSnapshot());
    java.util.Map<String, String> definedPositions = new java.util.HashMap<>();
    for (var entry : state.getCharacterDefinedPositionsSnapshot().entrySet()) {
      if (entry.getKey() == null || entry.getValue() == null) continue;
      definedPositions.put(entry.getKey(), entry.getValue().getName());
    }
    saveData.setCharacterDefinedPositions(definedPositions);

    java.util.Map<String, String[]> vis = new java.util.HashMap<>();
    for (var entry : state.getStayingCharacters().entrySet()) {
      vis.put(entry.getKey().getName(), describeCharacter(entry.getValue(), entry.getKey()));
    }
    saveData.setVisibleCharacters(vis);

    java.util.Map<String, String[]> detachedCharacters = new java.util.HashMap<>();
    state.getStayingDetachedCharacters().forEach((id, detached) ->
        detachedCharacters.put(id, describeCharacter(detached.getSlot(), detached.getBasePosition())));
    saveData.setDetachedCharacters(detachedCharacters);

    java.util.Map<String, String[]> poses = new java.util.HashMap<>();
    state.getFinalTimelinePoses().forEach((id, pose) -> poses.put(id, pose.toStrings()));
    saveData.setTimelinePoses(poses);

    VnParticleCommand particles = state.getActiveParticleCommand();
    if (particles != null) {
      java.util.Map<String, String> values = particles.toValues();
      values.put(PARTICLES_REMAINING, Long.toString(state.getActiveParticleRemainingMs()));
      saveData.setParticles(values);
    }

    saveData.setDynamicGroups(new java.util.HashMap<>(state.getDynamicGroups()));
    for (var screen : state.getOverlayScreens()) {
      int source = state.getOverlaySourceNode(screen.getId());
      if (source >= 0) {
        saveData.getOverlayScreens().add(new VnSaveData.OverlayRef(screen.getId(), source, screen.getTimerRemainingMs()));
      }
    }

    saveData.setSkipMode(state.isSkipMode());
    saveData.setAutoPlayMode(state.isAutoPlayMode());
    saveData.setAutoPlayTimer(state.getAutoPlayTimer());
    saveData.setUiHidden(state.isUiHidden());

    VnSettings s = state.getSettings();
    VnSaveData.SettingsData sd = new VnSaveData.SettingsData();
    sd.setTextSpeed(s.getTextSpeed());
    sd.setBgmVolume(s.getBgmVolume());
    sd.setSfxVolume(s.getSfxVolume());
    sd.setVoiceVolume(s.getVoiceVolume());
    sd.setAutoPlayDelay(s.getAutoPlayDelay());
    sd.setSkipUnreadText(s.isSkipUnreadText());
    sd.setSkipAfterChoices(s.isSkipAfterChoices());
    sd.setClickRevealBeforeAdvance(s.isClickRevealBeforeAdvance());
    sd.setPhysicsFixedStepMs(s.getPhysicsFixedStepMs());
    sd.setPhysicsMaxSubSteps(s.getPhysicsMaxSubSteps());
    sd.setPhysicsDefaultFriction(s.getPhysicsDefaultFriction());
    sd.setInputProfilePath(s.getInputProfilePath());
    sd.setInputProfileSerialized(s.getInputProfileSerialized());
    sd.setDisplayWidth(s.getDisplayWidth());
    sd.setDisplayHeight(s.getDisplayHeight());
    sd.setAutoFitResolution(s.isAutoFitResolution());
    sd.setAccessibilityTheme(s.getAccessibilityTheme());
    sd.setTextToSpeechEnabled(s.isTextToSpeechEnabled());
    sd.setUiFontScale(s.getUiFontScale());
    saveData.setSettings(sd);

    // Optional RPG state passthrough.
    saveData.setRpgState(state.getRpgState());

    return saveData;
  }

  /**
   * Writes prepared data to a slot. The data is changed: it gets the name of the slot, the current time and the
   * current schema.
   *
   * @param saveName name of the slot, turned into a file name by {@link #sanitizeSaveName}
   * @throws NewerSaveException if the data or the save in the slot comes from a newer engine
   * @throws IOException if the slot holds a file that can't be read, the data holds a type that couldn't be
   *     loaded again, or writing fails; the slot keeps its contents
   */
  public void save(VnSaveData saveData, String saveName) throws IOException {
    writeSlot(saveData, saveName, false);
  }

  private void writeSlot(VnSaveData data, String saveName, boolean autosave) throws IOException {
    if (data == null) throw new IllegalArgumentException("saveData cannot be null");
    checkVersion(data);
    String slot = sanitizeFileName(saveName);
    data.setSaveName(slot);
    data.setSaveTimestamp(System.currentTimeMillis());
    VnSaveMigration.migrateInPlace(data, slot);
    byte[] next = validatedBytes(data);
    Path current = saveDirectory.resolve(slot + SAVE_EXTENSION);
    synchronized (SLOT_LOCK) {
      if (regularSlotFile(current)) {
        // The bytes we validate are exactly the bytes that become the previous generation.
        String previous = Files.readString(current, StandardCharsets.UTF_8);
        try {
          VnSaveSerializer.readSlot(previous);
        } catch (VnSaveSerializer.MalformedJsonException damaged) {
          if (!autosave) throw damaged;
          archiveDamage(current);
          AtomicFiles.write(current, next);
          return;
        }
        Path backup = backupPath(slot);
        if (regularSlotFile(backup)) {
          // A newer engine or an unavailable game extension may own this copy.
          try {
            VnSaveSerializer.readFromFile(backup);
          } catch (VnSaveSerializer.MalformedJsonException damagedBackup) {
            archiveDamage(backup);
          }
        }
        AtomicFiles.write(backup, previous.getBytes(StandardCharsets.UTF_8));
      } else if (regularSlotFile(saveDirectory.resolve(slot + LEGACY_EXTENSION))) {
        throw new IOException("Load the legacy save before replacing it, or choose another slot.");
      } else if (regularSlotFile(backupPath(slot))) {
        throw new IOException("This slot has a backup but no current save. Choose another slot.");
      }
      AtomicFiles.write(current, next);
    }
  }

  /** Returns false only for an absent path. Never replace a directory or follow a link to another file. */
  private static boolean regularSlotFile(Path path) throws IOException {
    if (Files.notExists(path, LinkOption.NOFOLLOW_LINKS)) return false;
    if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) return true;
    throw new IOException("Cannot safely access " + path.getFileName());
  }

  private Path backupPath(String slot) {
    return saveDirectory.resolve(slot + SAVE_EXTENSION + ".bak");
  }

  /** True only for malformed JSON with a readable previous generation. Causes no writes or migrations. */
  public boolean canRecover(String saveName) {
    synchronized (SLOT_LOCK) {
      try {
        recoveryBytes(sanitizeFileName(saveName));
        return true;
      } catch (IOException | RuntimeException unavailable) {
        return false;
      }
    }
  }

  /** Recheck both files. Unknown versions and incompatible game objects are never treated as corruption. */
  private byte[] recoveryBytes(String slot) throws IOException {
    Path current = saveDirectory.resolve(slot + SAVE_EXTENSION);
    if (!regularSlotFile(current)) throw new FileNotFoundException("Missing save " + slot);
    try {
      VnSaveSerializer.readFromFile(current);
    } catch (VnSaveSerializer.MalformedJsonException damaged) {
      Path backup = backupPath(slot);
      if (!regularSlotFile(backup)) throw new FileNotFoundException("Missing backup for " + slot);
      String json = Files.readString(backup, StandardCharsets.UTF_8);
      VnSaveSerializer.readSlot(json);
      return json.getBytes(StandardCharsets.UTF_8);
    }
    throw new IOException("The current save is readable. Recovery cancelled.");
  }

  /**
   * On explicit request, restore the previous JSON generation over a malformed save.
   * Retains the damaged bytes and the backup. The caller must load the slot separately.
   */
  public void recoverSave(String saveName) throws IOException {
    String slot = sanitizeFileName(saveName);
    synchronized (SLOT_LOCK) {
      byte[] bytes = recoveryBytes(slot);
      Path current = saveDirectory.resolve(slot + SAVE_EXTENSION);
      archiveDamage(current);
      AtomicFiles.write(current, bytes);
      // The picture belongs to the damaged generation.
      deleteThumbnail(slot);
    }
  }

  /**
   * Saves to the first empty or damaged slot without a backup, or else the oldest replaceable slot. A damaged file is first copied, so that its contents aren't lost. Slots that a
   * newer engine wrote or that can't be read are left alone.
   *
   * @return the name of the slot that was written
   * @throws IOException if no slot can be replaced or writing fails
   */
  public String autosave(VnState state) throws IOException {
    synchronized (SLOT_LOCK) {
      int slot = chooseAutosaveSlot();
      autosave(state, slot);
      return getAutosaveSlotName(slot);
    }
  }

  /**
   * Saves to a certain autosave slot. A damaged file in it is first copied, so that its contents aren't lost.
   *
   * @param slotIndex index from 0; values out of range give the nearest slot
   */
  public void autosave(VnState state, int slotIndex) throws IOException {
    String name = getAutosaveSlotName(slotIndex);
    writeSlot(snapshot(state, name), name, true);
  }

  /**
   * Reads a save and brings it up to the current schema.
   *
   * <p>Data from an older engine is written back in the current format. The original JSON file is kept with the
   * ending {@code .pre-migration} unless there already is one, and an old {@code .sav} file is deleted once the
   * JSON file exists. If writing back fails, this is only logged, because the data can be used anyway.
   *
   * @param saveName name of the slot
   * @throws FileNotFoundException if the slot is empty
   * @throws NewerSaveException if a newer engine made the save
   * @throws IOException if the file is damaged, holds a type that isn't allowed or can't be read
   */
  public VnSaveData load(String saveName) throws IOException, ClassNotFoundException {
    synchronized (SLOT_LOCK) {
      return loadSlot(sanitizeFileName(saveName));
    }
  }

  private VnSaveData loadSlot(String slot) throws IOException, ClassNotFoundException {
    Path jsonFile = saveDirectory.resolve(slot + SAVE_EXTENSION);
    Path legacyFile = saveDirectory.resolve(slot + LEGACY_EXTENSION);

    VnSaveData data;

    boolean legacy = !regularSlotFile(jsonFile);
    if (!legacy) {
      data = VnSaveSerializer.readFromFile(jsonFile);
    } else if (regularSlotFile(legacyFile)) {
      // Fall back to legacy Java serialization
      try (InputStream input = new BufferedInputStream(new FileInputStream(legacyFile.toFile()))) {
        Object obj = VnSaveTypes.read(input);
        if (!(obj instanceof VnSaveData parsed)) {
          throw new IOException("Unsupported save payload in " + slot);
        }
        data = parsed;
      }
    } else {
      throw new FileNotFoundException("Save file not found: " + slot);
    }

    checkVersion(data);
    boolean migrated = VnSaveMigration.migrateInPlace(data, slot);
    if (legacy || migrated) {
      try {
        if (!legacy) {
          Path backup = jsonFile.resolveSibling(jsonFile.getFileName() + ".pre-migration");
          if (!Files.exists(backup)) Files.copy(jsonFile, backup);
        }
        AtomicFiles.write(jsonFile, validatedBytes(data));
        if (legacy) Files.deleteIfExists(legacyFile);
      } catch (IOException e) {
        log.warn("Migrated save could not be written back: {}", e.getMessage());
      }
    }

    return data;
  }

  /** When the file of a save last changed, in milliseconds, or 0 when that is unknown. Works for damaged saves too. */
  public long lastModified(String saveName) {
    String slot = sanitizeFileName(saveName);
    File file = saveDirectory.resolve(slot + SAVE_EXTENSION).toFile();
    return file.exists() ? file.lastModified() : saveDirectory.resolve(slot + LEGACY_EXTENSION).toFile().lastModified();
  }

  /**
   * Loads the autosave with the latest time. Autosaves that can't be read are skipped.
   *
   * @throws FileNotFoundException if there is no autosave that can be read
   */
  public VnSaveData loadLatestAutoSave() throws IOException, ClassNotFoundException {
    List<String> autos = listAutoSaves();
    String best = null;
    long bestTs = Long.MIN_VALUE;
    for (String name : autos) {
      try {
        VnSaveData d = load(name);
        long ts = d != null ? d.getSaveTimestamp() : Long.MIN_VALUE;
        if (ts > bestTs) {
          bestTs = ts;
          best = name;
        }
      } catch (Exception ignored) {
        // reason: slot metadata unreadable; skip to next candidate
      }
    }
    if (best == null) {
      throw new FileNotFoundException("No autosave slots found");
    }
    return load(best);
  }

  /**
   * Returns the names of all slots in alphabetical order, autosaves and old {@code .sav} files included. Files
   * aren't opened, so damaged saves are listed too.
   */
  public List<String> listSaves() {
    List<String> saves = new ArrayList<>();
    java.util.Set<String> seen = new java.util.HashSet<>();
    File dir = saveDirectory.toFile();
    if (dir.exists() && dir.isDirectory()) {
      // List JSON saves
      File[] jsonFiles = dir.listFiles(file -> file.isFile() && file.getName().endsWith(SAVE_EXTENSION));
      if (jsonFiles != null) {
        for (File file : jsonFiles) {
          String name = file.getName();
          String slot = name.substring(0, name.length() - SAVE_EXTENSION.length());
          saves.add(slot);
          seen.add(slot);
        }
      }
      // Also list legacy .sav files not yet migrated
      File[] legacyFiles = dir.listFiles(file -> file.isFile() && file.getName().endsWith(LEGACY_EXTENSION));
      if (legacyFiles != null) {
        for (File file : legacyFiles) {
          String name = file.getName();
          String slot = name.substring(0, name.length() - LEGACY_EXTENSION.length());
          if (!seen.contains(slot)) {
            saves.add(slot);
          }
        }
      }
    }
    saves.sort(String::compareTo);
    return saves;
  }

  /** Returns the names of the autosave slots that are in use. */
  public List<String> listAutoSaves() {
    List<String> autos = new ArrayList<>();
    for (String name : listSaves()) {
      if (name.startsWith(AUTOSAVE_PREFIX)) {
        autos.add(name);
      }
    }
    return autos;
  }

  /**
   * Deletes a save together with its rolling backup and picture. Migration and damage archives stay intact.
   * Failing to delete the picture is ignored.
   *
   * @return whether a save was deleted; {@code false} also if deleting failed
   */
  public boolean deleteSave(String saveName) {
    String slot = sanitizeFileName(saveName);
    synchronized (SLOT_LOCK) {
      Path json = saveDirectory.resolve(slot + SAVE_EXTENSION);
      Path legacy = saveDirectory.resolve(slot + LEGACY_EXTENSION);
      try {
        boolean hasJson = regularSlotFile(json);
        boolean hasLegacy = regularSlotFile(legacy);
        if (!hasJson && !hasLegacy) return false;
        if (hasJson && regularSlotFile(backupPath(slot))) Files.delete(backupPath(slot));
        if (hasLegacy) Files.delete(legacy);
        if (hasJson) Files.delete(json);
        deleteThumbnail(slot);
        return true;
      } catch (IOException e) {
        log.warn("Could not delete save {}", slot, e);
        return false;
      }
    }
  }

  private void deleteThumbnail(String slot) {
    Path thumbnail = saveDirectory.resolve(slot + ".png");
    try {
      if (Files.isRegularFile(thumbnail, LinkOption.NOFOLLOW_LINKS)) Files.deleteIfExists(thumbnail);
    } catch (IOException e) {
      log.warn("Could not remove the thumbnail for {}", slot, e);
    }
  }

  /**
   * Renames a save together with its backup and picture. A save that already uses the new name is left untouched, even if
   * it is in the other file format. Failing to rename the picture is ignored.
   *
   * @return {@code false} if the save is missing, the new name is taken or renaming fails
   */
  public boolean renameSave(String oldName, String newName) {
    String oldSlot = sanitizeFileName(oldName);
    String newSlot = sanitizeFileName(newName);
    synchronized (SLOT_LOCK) {
      return renameSlot(oldSlot, newSlot);
    }
  }

  private boolean renameSlot(String oldSlot, String newSlot) {
    boolean legacy = !Files.exists(saveDirectory.resolve(oldSlot + SAVE_EXTENSION));
    Path oldFile = saveDirectory.resolve(oldSlot + (legacy ? LEGACY_EXTENSION : SAVE_EXTENSION));
    Path newFile = saveDirectory.resolve(newSlot + (legacy ? LEGACY_EXTENSION : SAVE_EXTENSION));
    try {
      if (!regularSlotFile(oldFile)) return false;
      if (oldFile.equals(newFile)) return true;
      Path otherFormat = saveDirectory.resolve(newSlot + (legacy ? SAVE_EXTENSION : LEGACY_EXTENSION));
      if (regularSlotFile(newFile) || regularSlotFile(otherFormat) || regularSlotFile(backupPath(newSlot))) return false;
      Path backup = backupPath(oldSlot);
      boolean moveBackup = !legacy && regularSlotFile(backup);
      if (moveBackup) Files.move(backup, backupPath(newSlot));
      try {
        Files.move(oldFile, newFile);
      } catch (IOException failure) {
        if (moveBackup) Files.move(backupPath(newSlot), backup);
        throw failure;
      }
      // Try to rename sidecar thumbnail if present.
      try {
        Path oldPng = saveDirectory.resolve(oldSlot + ".png");
        Path newPng = saveDirectory.resolve(newSlot + ".png");
        if (regularSlotFile(oldPng)) {
          Files.move(oldPng, newPng);
        }
      } catch (Exception ignored) {
        // reason: sidecar thumbnail rename is best-effort; the save slot itself was renamed
      }
      return true;
    } catch (IOException e) {
      return false;
    }
  }

  /**
   * Puts a story into the state of a save.
   *
   * <p>If the script has changed since the game was saved, the story continues at the same step of the new script, and
   * read text, open calls and screens are moved along with it. {@link ScriptRelocation} describes what happens if the step
   * was edited or removed. Saves from before schema 13 don't hold what is needed for this; their indexes are used as they
   * are.
   *
   * <p>The data is brought up to the current schema but is otherwise left alone, so it can be applied again. Afterwards,
   * call {@code VnScene.onStateLoaded} on a scene that was already running.
   *
   * @param saveData the save; {@code null} does nothing
   * @param state state of the story, whose scenario must already be set; {@code null} does nothing
   */
  public void applyToState(VnSaveData saveData, VnState state) {
    if (saveData == null || state == null) return;

    VnSaveMigration.migrateInPlace(saveData, saveData.getSaveName());

    ScriptRelocation relocation = relocationFor(saveData, state.getScenario());
    state.setCurrentNodeIndex(relocation.place(saveData.getCurrentNodeIndex()));
    state.restoreRetainedDialogue();
    state.setCurrentBackgroundId(saveData.getCurrentBackgroundId());
    state.setMusic(saveData.getMusicTrack() == null ? null
        : new VnMusic(saveData.getMusicTrack(), saveData.isMusicLoop(), (float) saveData.getMusicVolume()));
    state.setVariables(saveData.getVariables());
    state.setReadNodes(relocation.findAll(saveData.getReadNodes()));
    state.setCallStack(saveData.getCallStack().stream().map(relocation::placeReturn).toList());

    java.util.Map<String, CharacterPosition> definedPositions = new java.util.HashMap<>();
    for (var entry : saveData.getCharacterDefinedPositions().entrySet()) {
      String characterId = entry.getKey();
      String positionName = entry.getValue();
      if (characterId == null || characterId.isBlank() || positionName == null || positionName.isBlank()) continue;
      CharacterPosition cp = findPositionByName(positionName, state.getScenario());
      if (cp != null) definedPositions.put(characterId, cp);
    }

    state.clearAllCharacters();
    restoreCharacters(saveData.getVisibleCharacters(), state::showCharacter);
    restoreCharacters(saveData.getDetachedCharacters(), state::restoreDetachedCharacter);
    java.util.Map<String, VnTimelinePose> poses = new java.util.HashMap<>();
    saveData.getTimelinePoses().forEach((id, values) -> poses.put(id, VnTimelinePose.fromStrings(values)));
    state.applyTimelinePoses(poses);
    java.util.Map<String, String> particles = saveData.getParticles();
    state.restoreParticleEffect(VnParticleCommand.fromValues(particles),
        (long) TextValues.parseFiniteDouble(particles.get(PARTICLES_REMAINING), 0));
    state.setGlobalPositionState(saveData.getGlobalPositionCharacters(), definedPositions);

    state.restoreStageEffects(saveData.getDynamicGroups());
    for (var screen : saveData.getOverlayScreens()) {
      DefaultVnInterop.restoreScreen(state, screen.id(), relocation.place(screen.node()), screen.remainingMs());
    }
    state.setSkipMode(saveData.isSkipMode());
    state.setAutoPlayMode(saveData.isAutoPlayMode());
    state.setAutoPlayTimer(saveData.getAutoPlayTimer());
    state.setUiHidden(saveData.isUiHidden());

    if (saveData.getSettings() != null) {
      var sd = saveData.getSettings();
      VnSettings s = state.getSettings();
      s.setTextSpeed(sd.getTextSpeed());
      s.setBgmVolume(sd.getBgmVolume());
      s.setSfxVolume(sd.getSfxVolume());
      s.setVoiceVolume(sd.getVoiceVolume());
      s.setAutoPlayDelay(sd.getAutoPlayDelay());
      s.setSkipUnreadText(sd.isSkipUnreadText());
      s.setSkipAfterChoices(sd.isSkipAfterChoices());
      s.setClickRevealBeforeAdvance(sd.isClickRevealBeforeAdvance());
      s.setPhysicsFixedStepMs(sd.getPhysicsFixedStepMs());
      s.setPhysicsMaxSubSteps(sd.getPhysicsMaxSubSteps());
      s.setPhysicsDefaultFriction(sd.getPhysicsDefaultFriction());
      if (sd.getInputProfilePath() != null) s.setInputProfilePath(sd.getInputProfilePath());
      if (sd.getInputProfileSerialized() != null) s.setInputProfileSerialized(sd.getInputProfileSerialized());
      s.setDisplayWidth(sd.getDisplayWidth());
      s.setDisplayHeight(sd.getDisplayHeight());
      s.setAutoFitResolution(sd.isAutoFitResolution());
      s.setAccessibilityTheme(sd.getAccessibilityTheme());
      s.setTextToSpeechEnabled(sd.isTextToSpeechEnabled());
      s.setUiFontScale(sd.getUiFontScale());
    }
    state.setRpgState(saveData.getRpgState());
    // The loaded branch starts its own history when the scene processes the saved node.
    state.getRollbackStack().clear();
    state.getHistory().clear();
    state.clearHistoryScroll();
    state.setHistoryOverlayShown(false);
  }

  /** Returns how step indexes of a save are translated for the given script, which may be {@code null}. */
  private static ScriptRelocation relocationFor(VnSaveData saveData, VnScenario scenario) {
    if (scenario == null) return ScriptRelocation.NONE;
    ScriptRelocation relocation =
        ScriptRelocation.between(ScriptOutline.decode(saveData.getScriptOutline()), ScriptOutline.of(scenario));
    if (!relocation.isNone()) {
      int saved = saveData.getCurrentNodeIndex();
      log.info("Script changed since save {} was made; step {} is now step {}",
          saveData.getSaveName(), saved, relocation.place(saved));
    }
    return relocation;
  }

  /**
   * Returns the index of the first empty or damaged slot without a backup, or the oldest replaceable slot.
   *
   * @throws IOException if all slots hold files that can't be read or come from a newer engine
   */
  private int chooseAutosaveSlot() throws IOException {
    int candidate = -1;
    long oldest = Long.MAX_VALUE;
    IOException unavailable = null;
    for (int i = 0; i < AUTOSAVE_SLOT_COUNT; i++) {
      Path path = saveDirectory.resolve(getAutosaveSlotName(i) + SAVE_EXTENSION);
      try {
        String slot = getAutosaveSlotName(i);
        if (!regularSlotFile(path)) {
          if (regularSlotFile(saveDirectory.resolve(slot + LEGACY_EXTENSION)) || regularSlotFile(backupPath(slot))) continue;
          return i;
        }
        VnSaveData data = VnSaveSerializer.readFromFile(path);
        checkVersion(data);
        if (regularSlotFile(backupPath(slot))) {
          try {
            VnSaveSerializer.readFromFile(backupPath(slot));
          } catch (VnSaveSerializer.MalformedJsonException damagedBackup) {
            // The current save is intact. The damaged backup will be archived before rotation.
          }
        }
        if (candidate < 0 || data.getSaveTimestamp() < oldest) {
          oldest = data.getSaveTimestamp();
          candidate = i;
        }
      } catch (VnSaveSerializer.MalformedJsonException e) {
        // Leave a damaged slot with a backup visible for explicit recovery.
        if (Files.notExists(backupPath(getAutosaveSlotName(i)), LinkOption.NOFOLLOW_LINKS)) return i;
      } catch (IOException e) {
        unavailable = e;
      } catch (RuntimeException e) {
        unavailable = new IOException("Cannot safely interpret " + path.getFileName(), e);
      }
    }
    if (candidate < 0) {
      throw new IOException("No autosave slot can be replaced safely.", unavailable);
    }
    return candidate;
  }

  /** Keep damaged contents under a unique name. A failed replacement leaves the original in place. */
  private static void archiveDamage(Path path) throws IOException {
    for (int copy = 1; ; copy++) {
      String suffix = copy == 1 ? ".corrupt" : ".corrupt-" + copy;
      Path archive = path.resolveSibling(path.getFileName() + suffix);
      try {
        Files.copy(path, archive);
        log.warn("Saved damaged file {} as {}", path.getFileName(), archive.getFileName());
        return;
      } catch (FileAlreadyExistsException taken) {
        // Keep earlier copies.
      }
    }
  }

  /** The save is intact, but was made by a newer version of the engine. */
  public static final class NewerSaveException extends IOException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the error.
     *
     * @param message explanation for the player
     */
    NewerSaveException(String message) {
      super(message);
    }
  }

  /**
   * Rejects data that this engine might misunderstand.
   *
   * @throws NewerSaveException if the schema is newer than {@link VnSaveData#CURRENT_SCHEMA_VERSION}
   */
  static void checkVersion(VnSaveData data) throws NewerSaveException {
    if (data.getSchemaVersion() > VnSaveData.CURRENT_SCHEMA_VERSION) {
      throw new NewerSaveException("This save needs a newer version of JVN (schema "
          + data.getSchemaVersion() + "). The slot was left unchanged.");
    }
  }

  /**
   * Finishes and validates the next generation before touching the previous ones.
   *
   * @throws IOException if writing fails, or if the data holds a type that couldn't be loaded again; it is then
   *     not written
   */
  private static byte[] validatedBytes(VnSaveData saveData) throws IOException {
    String json = VnSaveSerializer.toJson(saveData);
    // Refuse a save that could not be loaded again because of an unregistered game type.
    VnSaveSerializer.readSlot(json);
    return json.getBytes(StandardCharsets.UTF_8);
  }

  /** Puts a character from a save back on stage. */
  @FunctionalInterface
  private interface CharacterRestorer {
    /**
     * Shows a character.
     *
     * @param layerOrder drawing order, or {@code null} for the default
     * @param displaySlot display slot, or {@code null} for the usual one
     */
    void restore(CharacterPosition position, String characterId, String expression, Integer layerOrder, String displaySlot);
  }

  /** Returns the values saved for a character. {@link #restoreCharacters} reads them. */
  private static String[] describeCharacter(VnState.CharacterSlot slot, CharacterPosition position) {
    CharacterPosition basePosition = position.getBasePosition();
    return new String[] {
        slot.getCharacterId(),
        slot.getExpression(),
        Integer.toString(slot.getLayerOrder()),
        slot.getDisplaySlot(),
        basePosition.getName(),
        Double.toString(basePosition.getXFraction()),
        Double.toString(basePosition.getYFraction()),
        Boolean.toString(basePosition.isCustom())
    };
  }

  /**
   * Reads saved characters and passes on each one whose id and position are usable. Others are left out without
   * an error. A missing expression becomes {@code neutral}, and an unusable layer {@code null}.
   *
   * @param characters values as made by {@link #describeCharacter}; older saves have fewer of them
   */
  private void restoreCharacters(java.util.Map<String, String[]> characters, CharacterRestorer restorer) {
    for (var entry : characters.entrySet()) {
      String[] data = entry.getValue();
      try {
        CharacterPosition position = restoreCharacterPosition(entry.getKey(), data);
        if (position == null) continue;
        String charId = data.length > 0 ? data[0] : null;
        String expr = data.length > 1 ? data[1] : "neutral";
        Integer layer = null;
        if (data.length > 2) {
          try {
            layer = Integer.parseInt(data[2]);
          } catch (NumberFormatException ignored) {
            // reason: malformed numeric text input; caller uses fallback value
          }
        }
        String displaySlot = data.length > 3 ? data[3] : null;
        if (charId != null) restorer.restore(position, charId, expr, layer, displaySlot);
      } catch (IllegalArgumentException ignored) {
        // reason: invalid argument from untrusted input; caller handles absent result
      }
    }
  }

  /**
   * Finds the position of a saved character. It uses the saved base position if there is one and the key
   * otherwise. In this order it tries a predefined position of that name, the saved coordinates, and the
   * coordinates that are part of the names of unnamed positions.
   *
   * @param savedKey name of the position in the save
   * @param data values of the character; may be {@code null} or shorter than usual
   * @return the position, or {@code null} if nothing is usable
   */
  private CharacterPosition restoreCharacterPosition(String savedKey, String[] data) {
    String baseName = data != null && data.length > 4 && data[4] != null && !data[4].isBlank()
        ? data[4]
        : savedKey;
    CharacterPosition predefined = CharacterPosition.predefined(baseName);
    if (predefined != null) return predefined;

    Double x = data != null && data.length > 5 ? parseDoubleOrNull(data[5]) : null;
    Double y = data != null && data.length > 6 ? parseDoubleOrNull(data[6]) : null;
    if (x != null) {
      return CharacterPosition.named(baseName == null || baseName.isBlank() ? "custom" : baseName, x, y == null ? -1.0 : y);
    }

    ParsedInlinePosition inline = parseInlinePositionName(baseName);
    if (inline != null) return CharacterPosition.at(inline.x(), inline.y());
    inline = parseInlinePositionName(savedKey);
    if (inline != null) return CharacterPosition.at(inline.x(), inline.y());
    return null;
  }

  /** Finds a position that a save stores only by name, or returns null if the story no longer uses it. */
  private CharacterPosition findPositionByName(String name, VnScenario scenario) {
    CharacterPosition predefined = CharacterPosition.predefined(name);
    if (predefined != null) return predefined;
    ParsedInlinePosition inline = parseInlinePositionName(name);
    if (inline != null) return CharacterPosition.at(inline.x(), inline.y());
    if (scenario == null) return null;
    for (VnNode node : scenario.getNodes()) {
      CharacterPosition position = node.getShowPosition();
      if (position != null && position.getName().equals(name)) return position;
    }
    return null;
  }

  /** Reads a number, or returns {@code null} if the text is missing or isn't one. */
  private Double parseDoubleOrNull(String raw) {
    if (raw == null || raw.isBlank()) return null;
    try {
      return Double.parseDouble(raw.trim());
    } catch (NumberFormatException ignored) {
      // reason: malformed save data should skip this optional coordinate
      return null;
    }
  }

  /**
   * Reads the coordinates from a position name such as {@code _at_0.3_0.9}, which positions without a name of
   * their own have. Returns {@code null} for other names.
   */
  private ParsedInlinePosition parseInlinePositionName(String name) {
    if (name == null || !name.startsWith("_at_")) return null;
    String body = name.substring("_at_".length());
    int sep = body.lastIndexOf('_');
    if (sep <= 0 || sep >= body.length() - 1) return null;
    Double x = parseDoubleOrNull(body.substring(0, sep));
    Double y = parseDoubleOrNull(body.substring(sep + 1));
    if (x == null || y == null) return null;
    return new ParsedInlinePosition(x, y);
  }

  /**
   * Implements {@link #sanitizeSaveName}. Letters of all scripts are kept, so that different names stay
   * different.
   */
  private String sanitizeFileName(String name) {
    if (name == null || name.isBlank()) return "unnamed";
    // Keep letters and digits from every script so distinct names stay distinct.
    return Normalizer.normalize(name, Normalizer.Form.NFC)
        .replaceAll("[^\\p{L}\\p{M}\\p{N}._-]", "_");
  }

  /**
   * A position on the stage.
   *
   * @param x horizontal position as a fraction of the stage width
   * @param y vertical position as a fraction of the stage height, or -1 for the usual baseline
   */
  private record ParsedInlinePosition(double x, double y) {}
}
