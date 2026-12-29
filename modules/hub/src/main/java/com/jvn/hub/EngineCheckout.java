package com.jvn.hub;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The Git checkout that the Hub runs from: inspecting, cleaning and recovering it around an engine update.
 *
 * <p>Nothing here shows a dialog. The methods wait for Git, so call them away from the event thread.
 */
final class EngineCheckout {
  /** Git remote from which the engine is updated. */
  static final String ENGINE_UPDATE_REMOTE = "origin";
  /** Branch that the Hub follows. */
  static final String ENGINE_UPDATE_BRANCH = "stable";
  /** Name of the local copy of the remote branch, for comparing it with the checkout. */
  static final String ENGINE_UPDATE_REMOTE_REF = ENGINE_UPDATE_REMOTE + "/" + ENGINE_UPDATE_BRANCH;
  /** Tells Git to fetch only the update branch and to store it under {@link #ENGINE_UPDATE_REMOTE_REF}. */
  static final String ENGINE_UPDATE_FETCH_REFSPEC =
      "refs/heads/" + ENGINE_UPDATE_BRANCH + ":refs/remotes/" + ENGINE_UPDATE_REMOTE_REF;

  private final Path projectRoot;

  /** Creates an object for the checkout in {@code projectRoot}. */
  EngineCheckout(Path projectRoot) {
    this.projectRoot = projectRoot;
  }

  /**
   * Returns the current branch's last name part, or a short commit ID, read from the files of the nearest Git folder up
   * to eight levels above. Doesn't run Git.
   */
  static String resolveBranch(Path projectRoot) {
    Path dir = projectRoot == null ? null : projectRoot.toAbsolutePath().normalize();
    for (int i = 0; i < 8 && dir != null; i++, dir = dir.getParent()) {
      Optional<Path> gitDirOpt = resolveGitDir(dir.resolve(".git"));
      if (gitDirOpt.isEmpty()) continue;
      Path gitDir = gitDirOpt.get();
      Path head = gitDir.resolve("HEAD");
      if (!Files.isRegularFile(head)) continue;
      try {
        String value = Files.readString(head).trim();
        if (value.startsWith("ref:")) {
          String ref = value.substring(4).trim();
          int slash = ref.lastIndexOf('/');
          return slash >= 0 ? ref.substring(slash + 1) : ref;
        }
        return value.length() > 7 ? value.substring(0, 7).toLowerCase(Locale.ROOT) : value;
      } catch (IOException ignored) {
        return "No branch";
      }
    }
    return "No branch";
  }

  /** Returns the Git folder that {@code .git} is or, in a worktree, points to. */
  static Optional<Path> resolveGitDir(Path gitPath) {
    try {
      if (gitPath == null) return Optional.empty();
      if (Files.isDirectory(gitPath)) return Optional.of(gitPath);
      if (Files.isRegularFile(gitPath)) {
        String text = Files.readString(gitPath).trim();
        if (text.startsWith("gitdir:")) {
          Path target = Paths.get(text.substring("gitdir:".length()).trim());
          Path parent = gitPath.getParent();
          if (parent == null) return Optional.empty();
          return Optional.of(target.isAbsolute()
              ? target.normalize()
              : parent.resolve(target).normalize());
        }
      }
    } catch (IOException ignored) {
      return Optional.empty();
    }
    return Optional.empty();
  }

  /** Lists local changes and unfinished Git operations. A failure is part of the result. */
  UpdatePreflight inspectUpdatePreflight() {
    CommandResult status = runGit(
        List.of("git", "-c", "core.quotePath=false", "status", "--porcelain=v1", "--untracked-files=all"),
        10);
    if (status.exitCode() != 0) {
      return UpdatePreflight.unavailable(status.output().strip().isBlank()
          ? "git status failed with exit " + status.exitCode()
          : status.output().strip());
    }
    return UpdatePreflight.from(GitStatusEntry.parse(status.output()), inspectInterruptedGitOperations());
  }

  /**
   * Discards changes to build output only: restores tracked files and deletes untracked ones. Stops at the first
   * failure.
   */
  CommandResult cleanBuildOutputChanges(UpdatePreflight preflight) {
    List<String> tracked = preflight.buildOutputChanges().stream()
        .filter(GitStatusEntry::trackedChange)
        .map(GitStatusEntry::path)
        .distinct()
        .toList();
    if (!tracked.isEmpty()) {
      List<String> restore = new ArrayList<>(List.of("git", "restore", "--staged", "--worktree", "--"));
      restore.addAll(tracked);
      CommandResult result = runGit(restore, 60);
      if (result.exitCode() != 0) return result;
    }

    List<String> untracked = preflight.buildOutputChanges().stream()
        .filter(GitStatusEntry::untracked)
        .map(GitStatusEntry::path)
        .distinct()
        .toList();
    if (!untracked.isEmpty()) {
      List<String> clean = new ArrayList<>(List.of("git", "clean", "-fd", "--"));
      clean.addAll(untracked);
      CommandResult result = runGit(clean, 60);
      if (result.exitCode() != 0) return result;
    }

    return new CommandResult(0, "cleaned build output");
  }

  /** Discards every local change and deletes all untracked files that aren't ignored. This can't be undone. */
  CommandResult cleanAllLocalChanges() {
    CommandResult abort = abortInterruptedGitOperations();
    if (abort.exitCode() != 0) return abort;
    CommandResult reset = runGit(List.of("git", "reset", "--hard", "HEAD"), 60);
    if (reset.exitCode() != 0) return reset;
    CommandResult clean = runGit(List.of("git", "clean", "-fd"), 60);
    if (clean.exitCode() != 0) return clean;
    return new CommandResult(0, abort.output() + reset.output() + clean.output());
  }

  /** Aborts an unfinished rebase, merge, cherry-pick or revert. Stops at the first failure. */
  CommandResult abortInterruptedGitOperations() {
    StringBuilder output = new StringBuilder();
    if (gitPathExists("rebase-merge") || gitPathExists("rebase-apply")) {
      CommandResult result = runGit(List.of("git", "rebase", "--abort"), 30);
      output.append(result.output());
      if (result.exitCode() != 0) {
        return new CommandResult(result.exitCode(), "git rebase --abort failed:\n" + result.output());
      }
    }
    if (gitPathExists("MERGE_HEAD")) {
      CommandResult result = runGit(List.of("git", "merge", "--abort"), 30);
      output.append(result.output());
      if (result.exitCode() != 0) {
        return new CommandResult(result.exitCode(), "git merge --abort failed:\n" + result.output());
      }
    }
    if (gitPathExists("CHERRY_PICK_HEAD")) {
      CommandResult result = runGit(List.of("git", "cherry-pick", "--abort"), 30);
      output.append(result.output());
      if (result.exitCode() != 0) {
        return new CommandResult(result.exitCode(), "git cherry-pick --abort failed:\n" + result.output());
      }
    }
    if (gitPathExists("REVERT_HEAD")) {
      CommandResult result = runGit(List.of("git", "revert", "--abort"), 30);
      output.append(result.output());
      if (result.exitCode() != 0) {
        return new CommandResult(result.exitCode(), "git revert --abort failed:\n" + result.output());
      }
    }
    return new CommandResult(0, output.toString());
  }

  /** Runs a command in the checkout and waits for at most {@code timeoutSeconds}. The command includes {@code git}. */
  CommandResult runGit(List<String> command, long timeoutSeconds) {
    return HubCommands.runLocalCommand(projectRoot, command, timeoutSeconds);
  }

  /** Returns a description of each unfinished Git operation. */
  List<String> inspectInterruptedGitOperations() {
    List<String> operations = new ArrayList<>();
    if (gitPathExists("rebase-merge") || gitPathExists("rebase-apply")) {
      operations.add("rebase in progress");
    }
    if (gitPathExists("MERGE_HEAD")) {
      operations.add("merge in progress");
    }
    if (gitPathExists("CHERRY_PICK_HEAD")) {
      operations.add("cherry-pick in progress");
    }
    if (gitPathExists("REVERT_HEAD")) {
      operations.add("revert in progress");
    }
    return List.copyOf(operations);
  }

  /** Returns true if a file such as {@code MERGE_HEAD} is in the Git folder. This also works in a worktree. */
  boolean gitPathExists(String gitPath) {
    if (gitPath == null || gitPath.isBlank()) return false;
    CommandResult result = runGit(List.of("git", "rev-parse", "--git-path", gitPath), 5);
    if (result.exitCode() != 0 || result.output().isBlank()) return false;
    String firstLine = result.output().split("\\R", 2)[0].trim();
    if (firstLine.isBlank()) return false;
    Path path = Paths.get(firstLine);
    if (!path.isAbsolute()) path = projectRoot.resolve(path);
    return Files.exists(path);
  }

  /** Returns how many fetched commits are missing here, or -1 if that is unknown. Doesn't contact the remote. */
  int readIncomingCommitCount() {
    if (!HubCommands.commandExists("git") || !Files.isDirectory(projectRoot.resolve(".git"))) return -1;
    CommandResult result = runGit(List.of("git", "rev-list", "--count", "HEAD.." + ENGINE_UPDATE_REMOTE_REF), 8);
    if (result.exitCode() != 0) return -1;
    try {
      return Math.max(0, Integer.parseInt(result.output().strip()));
    } catch (NumberFormatException ignored) {
// reason: malformed numeric text input; caller uses fallback value
      return -1;
    }
  }

  /** Returns the full id of the commit that is checked out, or {@code "unknown"}. */
  String headRevision() {
    return readGitValue(List.of("git", "rev-parse", "HEAD"), "unknown");
  }

  /** Returns the output of a Git command, or the fallback if it fails or prints nothing. */
  String readGitValue(List<String> command, String fallback) {
    if (!HubCommands.commandExists("git") || !Files.isDirectory(projectRoot.resolve(".git"))) return fallback;
    CommandResult result = runGit(command, 5);
    if (result.exitCode() != 0) return fallback;
    String value = result.output().strip();
    return value.isBlank() ? fallback : value;
  }
}
