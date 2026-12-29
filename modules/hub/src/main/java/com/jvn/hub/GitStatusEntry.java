package com.jvn.hub;

import java.util.ArrayList;
import java.util.List;

/** A changed file in the engine checkout, with its two-letter Git status code. */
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
