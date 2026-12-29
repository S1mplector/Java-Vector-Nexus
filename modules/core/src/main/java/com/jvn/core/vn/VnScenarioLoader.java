package com.jvn.core.vn;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

import com.jvn.core.assets.AssetCatalog;
import com.jvn.core.assets.AssetType;
import com.jvn.core.localization.Localization;
import com.jvn.core.localization.LocalizedScriptLoader;
import com.jvn.core.vn.script.VnScriptParser;

/**
 * Loads the stories of a game from its script files. If a script is translated, the version for the current
 * language is used, and otherwise the original one.
 *
 * <p>Scripts are named by their path in the scripts folder, such as {@code story/prologue.vns}. A script can
 * include others, which are found in the same way. {@link com.jvn.core.project.ProjectScripts} finds scripts
 * for the editor and project checks and must give the same files.
 *
 * <p>Loading reads files, so large stories shouldn't be loaded while a frame is drawn.
 */
public class VnScenarioLoader {
  private static final String DEFAULT_SCRIPTS_BASE = "game/scripts/";

  private final AssetCatalog assets;
  private final VnScriptParser parser;
  private final String scriptsBase;

  /** Creates a loader for the running game's assets and the usual scripts folder. */
  public VnScenarioLoader() {
    this(new AssetCatalog(), new VnScriptParser(), DEFAULT_SCRIPTS_BASE);
  }

  /**
   * Creates a loader.
   *
   * @param assets where scripts are read from; {@code null} for the running game's assets
   * @param parser parser to use; {@code null} for a new one
   * @param scriptsBase folder of the scripts; blank for the default
   */
  public VnScenarioLoader(AssetCatalog assets, VnScriptParser parser, String scriptsBase) {
    this.assets = assets == null ? new AssetCatalog() : assets;
    this.parser = parser == null ? new VnScriptParser() : parser;
    String base = scriptsBase == null || scriptsBase.isBlank() ? DEFAULT_SCRIPTS_BASE : scriptsBase;
    this.scriptsBase = base.endsWith("/") ? base : base + "/";
  }

  /**
   * Loads a script and what it includes, in the current language if there is a translation.
   *
   * @param scriptName path of the script in the scripts folder
   * @return the story, ready to be played
   * @throws IOException if a script is missing, can't be read or has errors. For a missing script, the message
   *     lists the paths that were tried.
   */
  public VnScenario load(String scriptName) throws IOException {
    String normalized = scriptName == null ? "" : scriptName.trim();
    OpenResult opened = openWithDiagnostics(normalized);
    try (InputStream in = opened.stream) {
      if (in == null) {
        throw scriptNotFound(normalized, opened);
      }
      return parser.parse(in, normalized, includePath -> {
        OpenResult inc = openWithDiagnostics(includePath);
        if (inc.stream == null) {
          throw scriptNotFound("Included script not found: " + includePath, inc);
        }
        return inc.stream;
      });
    }
  }

  /**
   * Opens a script, in the current language if there is a translation.
   *
   * @return the stream, which the caller must close, or {@code null} if the script can't be opened
   */
  public InputStream open(String scriptName) {
    return openWithDiagnostics(scriptName).stream;
  }

  /**
   * Opens the first of the possible files for a script that can be opened. If there is none, the first
   * exception is kept, because it says more than that the script wasn't found.
   *
   * @param scriptName path of the script
   * @return the open stream, or the reason why there is none
   */
  private OpenResult openWithDiagnostics(String scriptName) {
    Exception firstFailure = null;
    String firstFailingCandidate = null;
    List<String> tried = new ArrayList<>();
    for (String candidate : localizedScriptCandidates(scriptName)) {
      tried.add(candidate);
      try {
        InputStream in = assets.open(AssetType.SCRIPT, candidate);
        if (in != null) return new OpenResult(in, null, null, tried);
      } catch (Exception ex) {
        if (firstFailure == null) {
          firstFailure = ex;
          firstFailingCandidate = candidate;
        }
      }
    }
    return new OpenResult(null, firstFailure, firstFailingCandidate, tried);
  }

  /**
   * Creates the exception for a script that can't be opened, with the first cause and all paths that were
   * tried.
   *
   * @param prefix start of the message, usually the name of the script; blank for a general text
   * @param opened result of the attempt; may be {@code null}
   */
  private static IOException scriptNotFound(String prefix, OpenResult opened) {
    StringBuilder msg = new StringBuilder();
    if (prefix != null && !prefix.isBlank()) {
      msg.append(prefix);
    } else {
      msg.append("Script not found");
    }
    if (opened != null && opened.firstFailure != null) {
      msg.append(" (failed to open '")
         .append(opened.firstFailingCandidate)
         .append("': ")
         .append(opened.firstFailure.getClass().getSimpleName());
      String causeMsg = opened.firstFailure.getMessage();
      if (causeMsg != null && !causeMsg.isBlank()) msg.append(": ").append(causeMsg);
      msg.append(')');
    }
    if (opened != null && !opened.triedCandidates.isEmpty()) {
      msg.append(". Tried: ").append(opened.triedCandidates);
    }
    IOException io = new IOException(msg.toString());
    if (opened != null && opened.firstFailure != null) io.initCause(opened.firstFailure);
    return io;
  }

  /**
   * What came of the attempt to open a script. The stream is {@code null} if it failed. The failure and the
   * path it belongs to are {@code null} if it worked, or if there was no exception.
   */
  private static final class OpenResult {
    final InputStream stream;
    final Exception firstFailure;
    final String firstFailingCandidate;
    final List<String> triedCandidates;
    OpenResult(InputStream stream, Exception firstFailure, String firstFailingCandidate, List<String> triedCandidates) {
      this.stream = stream;
      this.firstFailure = firstFailure;
      this.firstFailingCandidate = firstFailingCandidate;
      this.triedCandidates = triedCandidates == null ? List.of() : List.copyOf(triedCandidates);
    }
  }

  /**
   * Returns the paths where a script may be found, in the order in which they are tried. Those for the current
   * language come first. Each path in the scripts folder is followed by the same path without that folder, and
   * the given name itself comes last.
   *
   * <p>The old name {@code demo.vns} stands for the game's first script. For it, the paths of the script that
   * {@link VnEntryScriptResolver} finds without a project folder are added, and then those of
   * {@code story/prologue.vns}.
   *
   * @param scriptName name or path of the script; case doesn't matter for {@code demo.vns}
   * @return the paths without duplicates; empty for a blank name
   */
  public List<String> localizedScriptCandidates(String scriptName) {
    LinkedHashSet<String> candidates = new LinkedHashSet<>();
    if (scriptName == null || scriptName.isBlank()) return List.of();

    String normalized = scriptName.trim();
    String locale = Localization.locale();
    LocalizedScriptLoader loader = new LocalizedScriptLoader(
        Thread.currentThread().getContextClassLoader(),
        scriptsBase
    );

    for (String path : loader.getCandidatePaths(normalized, locale)) {
      if (path == null || path.isBlank()) continue;
      candidates.add(path);
      if (path.startsWith(scriptsBase)) {
        candidates.add(path.substring(scriptsBase.length()));
      }
    }

    // Backward compatibility: deprecated runtime demo script key now maps to resolved entry script.
    if ("demo.vns".equalsIgnoreCase(normalized)) {
      String mappedEntry = VnEntryScriptResolver.resolveEntryScript(null, null);
      if (mappedEntry == null || mappedEntry.isBlank()) {
        mappedEntry = "story/prologue.vns";
      }
      for (String path : loader.getCandidatePaths(mappedEntry, locale)) {
        if (path == null || path.isBlank()) continue;
        candidates.add(path);
        if (path.startsWith(scriptsBase)) {
          candidates.add(path.substring(scriptsBase.length()));
        }
      }
      candidates.add(mappedEntry);
      if (!"story/prologue.vns".equalsIgnoreCase(mappedEntry)) {
        for (String path : loader.getCandidatePaths("story/prologue.vns", locale)) {
          if (path == null || path.isBlank()) continue;
          candidates.add(path);
          if (path.startsWith(scriptsBase)) {
            candidates.add(path.substring(scriptsBase.length()));
          }
        }
        candidates.add("story/prologue.vns");
        candidates.add("prologue.vns");
      }
    }

    // Direct fallback in case the provided key already matches the asset catalog key.
    candidates.add(normalized);

    return new ArrayList<>(candidates);
  }
}
