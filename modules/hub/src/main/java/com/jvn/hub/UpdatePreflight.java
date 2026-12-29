package com.jvn.hub;

import java.util.ArrayList;
import java.util.List;

/**
 * Local changes and unfinished Git operations found in the engine checkout before or after an update.
 *
 * <p>{@link EngineCheckout} creates it, and {@link JvnHub} decides with it whether an update can start at once,
 * can start after deleting build output, or needs the user. Changes to build output such as {@code build}
 * folders are kept apart, because they can be deleted without losing work. {@link #summary()} gives the text
 * for a dialog.
 *
 * <p>If the checkout couldn't be inspected, the lists are empty. Ask {@link #statusUnavailable()} before taking
 * empty lists for a clean checkout.
 */
record UpdatePreflight(
    List<GitStatusEntry> allChanges,
    List<GitStatusEntry> buildOutputChanges,
    List<GitStatusEntry> otherChanges,
    List<String> interruptedGitOperations,
    String statusError) {

  /** Creates the result for a checkout that couldn't be inspected. */
  static UpdatePreflight unavailable(String error) {
    return new UpdatePreflight(List.of(), List.of(), List.of(), List.of(), error == null ? "" : error);
  }

  /** Creates the result for a clean checkout. */
  static UpdatePreflight empty() {
    return new UpdatePreflight(List.of(), List.of(), List.of(), List.of(), "");
  }

  /** Sorts changes into build output and others. */
  static UpdatePreflight from(List<GitStatusEntry> entries) {
    return from(entries, List.of());
  }

  /** Sorts changes into build output and others, and adds the unfinished Git operations. */
  static UpdatePreflight from(List<GitStatusEntry> entries, List<String> interruptedGitOperations) {
    List<GitStatusEntry> build = new ArrayList<>();
    List<GitStatusEntry> other = new ArrayList<>();
    for (GitStatusEntry entry : entries) {
      if (isBuildOutputPath(entry.path())) {
        build.add(entry);
      } else {
        other.add(entry);
      }
    }
    return new UpdatePreflight(
        List.copyOf(entries),
        List.copyOf(build),
        List.copyOf(other),
        interruptedGitOperations == null ? List.of() : List.copyOf(interruptedGitOperations),
        "");
  }

  /** Returns true if the checkout couldn't be inspected. */
  boolean statusUnavailable() {
    return statusError != null && !statusError.isBlank();
  }

  /** Returns true if the checkout was inspected and nothing stands in the way of an update. */
  boolean isEmpty() {
    return !statusUnavailable() && !hasChanges() && !hasInterruptedGitOperation();
  }

  /** Returns true if there are local changes of any kind. */
  boolean hasChanges() {
    return !allChanges.isEmpty();
  }

  /** Returns true if a Git operation is unfinished. */
  boolean hasInterruptedGitOperation() {
    return interruptedGitOperations != null && !interruptedGitOperations.isEmpty();
  }

  /** Returns true if there are changes and all of them are build output, which can be discarded. */
  boolean onlyBuildOutput() {
    return hasChanges() && !buildOutputChanges.isEmpty() && otherChanges.isEmpty();
  }

  /** Lists unfinished operations and changes for a dialog. */
  String summary() {
    StringBuilder out = new StringBuilder();
    if (hasInterruptedGitOperation()) {
      out.append("Interrupted Git state:\n");
      for (String operation : interruptedGitOperations) {
        out.append("- ").append(operation).append('\n');
      }
    }
    if (onlyBuildOutput()) {
      if (out.length() > 0) out.append('\n');
      out.append("Build output:\n").append(summarizeEntries(buildOutputChanges));
      return out.toString();
    }
    if (!otherChanges.isEmpty()) {
      if (out.length() > 0) out.append('\n');
      out.append("Other local changes:\n").append(summarizeEntries(otherChanges));
    }
    if (!buildOutputChanges.isEmpty()) {
      if (out.length() > 0) out.append("\n\n");
      out.append("Build output:\n").append(summarizeEntries(buildOutputChanges));
    }
    return out.length() == 0 ? "No changed files." : out.toString();
  }

  /** Returns true if any part of the path is a folder for build output, such as {@code build} or {@code .gradle}. */
  static boolean isBuildOutputPath(String rawPath) {
    if (rawPath == null || rawPath.isBlank()) return false;
    String path = rawPath.replace('\\', '/');
    return path.equals("build")
        || path.startsWith("build/")
        || path.contains("/build/")
        || path.endsWith("/build")
        || path.equals("bin")
        || path.startsWith("bin/")
        || path.contains("/bin/")
        || path.endsWith("/bin")
        || path.equals("out")
        || path.startsWith("out/")
        || path.contains("/out/")
        || path.endsWith("/out")
        || path.equals(".gradle")
        || path.startsWith(".gradle/")
        || path.contains("/.gradle/")
        || path.equals(".jvn-gradle-user-home")
        || path.startsWith(".jvn-gradle-user-home/");
  }

  /** Lists at most 12 changes, one on each line, and the number of others. */
  static String summarizeEntries(List<GitStatusEntry> entries) {
    if (entries == null || entries.isEmpty()) return "No changed files.";
    StringBuilder out = new StringBuilder();
    int limit = Math.min(entries.size(), 12);
    for (int i = 0; i < limit; i++) {
      GitStatusEntry entry = entries.get(i);
      out.append(entry.code().trim().isBlank() ? "changed" : entry.code().trim())
          .append("  ")
          .append(entry.path())
          .append('\n');
    }
    if (entries.size() > limit) {
      out.append("... and ").append(entries.size() - limit).append(" more.\n");
    }
    return out.toString().trim();
  }
}
