package com.jvn.hub;

import java.util.ArrayList;
import java.util.List;

/** Local changes and unfinished Git operations found in the engine checkout before or after an update. */
record UpdatePreflight(
    List<GitStatusEntry> allChanges,
    List<GitStatusEntry> buildOutputChanges,
    List<GitStatusEntry> otherChanges,
    List<String> interruptedGitOperations,
    String statusError) {

  static UpdatePreflight unavailable(String error) {
    return new UpdatePreflight(List.of(), List.of(), List.of(), List.of(), error == null ? "" : error);
  }

  static UpdatePreflight empty() {
    return new UpdatePreflight(List.of(), List.of(), List.of(), List.of(), "");
  }

  static UpdatePreflight from(List<GitStatusEntry> entries) {
    return from(entries, List.of());
  }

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

  boolean statusUnavailable() {
    return statusError != null && !statusError.isBlank();
  }

  boolean isEmpty() {
    return !statusUnavailable() && !hasChanges() && !hasInterruptedGitOperation();
  }

  boolean hasChanges() {
    return !allChanges.isEmpty();
  }

  boolean hasInterruptedGitOperation() {
    return interruptedGitOperations != null && !interruptedGitOperations.isEmpty();
  }

  boolean onlyBuildOutput() {
    return hasChanges() && !buildOutputChanges.isEmpty() && otherChanges.isEmpty();
  }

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
