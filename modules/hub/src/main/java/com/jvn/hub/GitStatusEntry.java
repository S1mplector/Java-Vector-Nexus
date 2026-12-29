package com.jvn.hub;

import java.util.ArrayList;
import java.util.List;

/**
 * A changed file in the engine checkout, with its two-letter Git status code.
 *
 * <p>{@link EngineCheckout} reads a list of these before and after an engine update, and
 * {@link UpdatePreflight} sorts them into build output and changes that could be the user's work.
 *
 * @param code the two letters of {@code git status --porcelain=v1}, such as {@code ??} for an untracked file;
 *     the first stands for the staging area and the second for the working folder
 * @param path path of the file relative to the checkout, as Git prints it
 */
record GitStatusEntry(String code, String path) {
  /** Returns true if Git doesn't track the file. */
  boolean untracked() {
    return "??".equals(code);
  }

  /** Returns true for a change to a tracked file, not for untracked and ignored ones. */
  boolean trackedChange() {
    return !untracked() && !"!!".equals(code);
  }

  /** Reads the output of {@code git status --porcelain=v1}. A renamed file is listed under its new path. */
  static List<GitStatusEntry> parse(String output) {
    if (output == null || output.isBlank()) return List.of();
    List<GitStatusEntry> entries = new ArrayList<>();
    for (String line : output.split("\\R")) {
      if (line.length() < 4) continue;
      String code = line.substring(0, 2);
      String path = line.substring(3).trim();
      int renameArrow = path.indexOf(" -> ");
      if (renameArrow >= 0) {
        path = path.substring(renameArrow + 4).trim();
      }
      if (!path.isBlank()) entries.add(new GitStatusEntry(code, path));
    }
    return entries;
  }
}
