package com.jvn.core.vn;

import com.jvn.core.vn.save.VnSaveData;
import com.jvn.core.vn.save.VnSaveManager;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Saves and loads the quick save and the autosaves of a story. It turns the exceptions of {@link VnSaveManager}
 * into simple results for buttons and shortcuts. See {@link #getLastFailure} for a player-facing explanation.
 *
 * <p>There is one quick save, which each new one replaces. Autosaves use several slots in turn, which
 * {@link VnSaveManager#autosave} manages.
 */
public class VnQuickSaveManager {
  private static final Logger log = LoggerFactory.getLogger(VnQuickSaveManager.class);
  private final VnSaveManager saveManager;
  private String lastFailure;

  /** The most recent failed operation, cleared by the next save or load attempt. */
  public String getLastFailure() { return lastFailure; }

  private String quickFailure(Exception failure, String fallback) {
    if (failure instanceof VnSaveManager.NewerSaveException) return "Quick save needs a newer version of JVN.";
    if (failure instanceof java.io.InvalidClassException || failure.getCause() instanceof ClassNotFoundException) {
      return "Quick save needs compatible game data.";
    }
    if (saveManager.canRecover(QUICK_SAVE_NAME)) {
      return saveManager.isGameScoped() ? "Quick save damaged. Open Load to restore its backup."
          : "Quick save damaged. A backup is available.";
    }
    return fallback;
  }

  /** Name of the save that serves as quick save. */
  private static final String QUICK_SAVE_NAME = "_quicksave";
  
  /** Creates a manager that uses the given saves. */
  public VnQuickSaveManager(VnSaveManager saveManager) {
    this.saveManager = saveManager;
  }
  
  /** Creates a manager for the saves of the current game. */
  public VnQuickSaveManager() {
    this(new VnSaveManager());
  }
  
  /**
   * Saves the story to the quick save slot, replacing the previous quick save.
   *
   * @return whether that worked; a failure is logged
   */
  public boolean quickSave(VnState state) {
    lastFailure = null;
    try {
      saveManager.save(state, QUICK_SAVE_NAME);
      return true;
    } catch (IOException e) {
      lastFailure = quickFailure(e, "Quick save failed. Try another slot.");
      log.error("Quick save failed: {}", e.getMessage());
      return false;
    }
  }
  
  /**
   * Reads the quick save without applying it.
   *
   * @return the save, or {@code null} if there is none or it can't be read
   */
  public VnSaveData quickLoad() {
    lastFailure = null;
    try {
      return saveManager.load(QUICK_SAVE_NAME);
    } catch (IOException | ClassNotFoundException e) {
      lastFailure = quickFailure(e, e instanceof java.io.FileNotFoundException
          ? "No quick save." : "Could not read the quick save.");
      log.error("Quick load failed: {}", e.getMessage());
      return null;
    }
  }
  
  /** Returns whether there is a quick save. It isn't checked whether it can be loaded. */
  public boolean hasQuickSave() {
    return saveManager.listSaves().contains(QUICK_SAVE_NAME);
  }

  /**
   * Saves the story to the next autosave slot.
   *
   * @return whether that worked; a failure is logged
   */
  public boolean autoSave(VnState state) {
    lastFailure = null;
    try {
      saveManager.autosave(state);
      return true;
    } catch (IOException e) {
      lastFailure = "Autosave failed. Save manually in a new slot.";
      log.error("Autosave failed: {}", e.getMessage());
      return false;
    }
  }

  /**
   * Reads the newest autosave without applying it.
   *
   * @return the save, or {@code null} if there is none or it can't be read
   */
  public VnSaveData loadLatestAutoSave() {
    lastFailure = null;
    try {
      return saveManager.loadLatestAutoSave();
    } catch (IOException | ClassNotFoundException e) {
      lastFailure = "No readable autosave found.";
      log.error("Autosave load failed: {}", e.getMessage());
      return null;
    }
  }

  /** Returns whether there is at least one autosave. */
  public boolean hasAutoSave() {
    return !saveManager.listAutoSaves().isEmpty();
  }
  
  /**
   * Reads the quick save and applies it to the running story. The state stays as it is if that isn't possible.
   *
   * <p>This only changes the state. Call {@link VnScene#onStateLoaded} afterwards, so that nothing from before
   * keeps running.
   *
   * @param state state of the running story
   * @param scenario the running story; the save must belong to it
   * @return whether the save was applied; {@code false} if there is none, it can't be read or it belongs to
   *     another story
   */
  public boolean applyQuickLoad(VnState state, VnScenario scenario) {
    VnSaveData saveData = quickLoad();
    if (saveData == null) return false;
    
    // Verify scenario matches
    if (!isForScenario(saveData, state, scenario)) {
      lastFailure = "Quick save belongs to another story.";
      log.warn("Quick save is for different scenario");
      return false;
    }
    
    saveManager.applyToState(saveData, state);
    return true;
  }

  /**
   * Reads the newest autosave and applies it to the running story, with the same rules as
   * {@link #applyQuickLoad}.
   *
   * @param state state of the running story
   * @param scenario the running story; the save must belong to it
   * @return whether the save was applied
   */
  public boolean applyLatestAutoSave(VnState state, VnScenario scenario) {
    VnSaveData saveData = loadLatestAutoSave();
    if (saveData == null) return false;

    // Verify scenario matches.
    if (!isForScenario(saveData, state, scenario)) {
      lastFailure = "Autosave belongs to another story.";
      log.warn("Autosave is for different scenario");
      return false;
    }

    saveManager.applyToState(saveData, state);
    return true;
  }

  /**
   * Returns whether a save belongs to a story. Scripts without an {@code @scenario} line all have the same id,
   * so those are told apart by the name of the script.
   */
  private static boolean isForScenario(VnSaveData saveData, VnState state, VnScenario scenario) {
    if (scenario == null || saveData.getScenarioId() == null) return false;
    if (!saveData.getScenarioId().equals(scenario.getId())) return false;
    if (!VnScenario.UNTITLED_ID.equals(scenario.getId())) return true;
    String savedScript = VnEntryScriptResolver.normalizeScriptKey(saveData.getScriptName());
    String currentScript = VnEntryScriptResolver.normalizeScriptKey(state.getSourceScriptName());
    // Anonymous in-memory scenarios can still round-trip. A named script cannot
    // safely apply a node index from a save whose source is unknown.
    return java.util.Objects.equals(savedScript, currentScript);
  }

  /** Returns the folder of the saves. */
  public String getSaveDirectory() {
    return saveManager.getSaveDirectory();
  }

  /** Returns the name under which {@link VnSaveManager} keeps the quick save. */
  public String getQuickSaveSlotName() {
    return QUICK_SAVE_NAME;
  }
}
