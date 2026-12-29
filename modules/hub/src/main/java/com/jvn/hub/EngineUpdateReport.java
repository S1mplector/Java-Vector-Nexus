package com.jvn.hub;

import java.util.Locale;
import java.util.concurrent.TimeUnit;

/** What an engine update did, and the text that tells the user about it. */
final class EngineUpdateReport {
  private EngineUpdateReport() {}

  /** Returns true if the checks after an update show that nothing is missing or unfinished. */
  static boolean updateProperlyIntegrated(
      int revisionExit,
      int behindExit,
      int behindCount,
      boolean statusUnavailable,
      boolean interruptedOperation,
      String afterRevision
  ) {
    return revisionExit == 0
        && behindExit == 0
        && behindCount == 0
        && !statusUnavailable
        && !interruptedOperation
        && afterRevision != null
        && !afterRevision.isBlank()
        && !"unknown".equalsIgnoreCase(afterRevision.trim());
  }

  /**
   * Returns whether the open Hub may be older than the checkout and must restart. This isn't the same as whether the
   * update downloaded something, because the checkout can also be updated outside of the Hub while it is open.
   *
   * @param startRevision commit that was checked out when the Hub started, or {@code "unknown"}
   * @param currentRevision commit that is checked out now, or {@code "unknown"}
   */
  static boolean restartNeeded(String startRevision, String currentRevision) {
    return "unknown".equals(startRevision) || !startRevision.equals(currentRevision);
  }

  /** Returns the full report of an update, with Git's output at the end. */
  static String formatUpdateIntegrationDetails(UpdateIntegrationResult result) {
    UpdatePreflight postflight = result.postflight();
    String revisionStatus = result.beforeRevision().equals(result.afterRevision())
        ? "already current"
        : result.beforeRevision() + " -> " + result.afterRevision();
    String versionStatus = result.beforeVersion().equals(result.afterVersion())
        ? result.afterVersion() + " (unchanged)"
        : result.beforeVersion() + " -> " + result.afterVersion();
    String worktreeStatus = postflight.statusUnavailable()
        ? "unavailable: " + postflight.statusError()
        : postflight.hasChanges()
            ? postflight.allChanges().size() + " local change(s) present/preserved"
            : "clean";
    String integration = result.integrated() ? "verified" : "not verified";
    String behind = result.behindCount() < 0 ? "unavailable" : Integer.toString(result.behindCount());
    return "Integration status: " + integration
        + "\nBranch: " + result.branch()
        + "\nRevision: " + revisionStatus
        + "\nEngine version: " + versionStatus
        + "\nCommits pending from " + EngineCheckout.ENGINE_UPDATE_REMOTE_REF + ": " + behind
        + "\nInterrupted Git operation: " + (postflight.hasInterruptedGitOperation() ? "detected" : "none")
        + "\nWorktree after integration: " + worktreeStatus
        + "\nElapsed: " + Math.max(0, result.elapsedMillis()) + " ms"
        + "\n\nGit output:\n" + HubText.compactForDialog(result.gitOutput());
  }

  /** Returns one sentence about the state after Safe Mode ended an unfinished update. */
  static String recoverySummary(UpdateRecoveryResult result) {
    UpdatePreflight preflight = result != null ? result.preflight() : UpdatePreflight.empty();
    if (preflight.isEmpty()) {
      return "Safe Mode aborted any unfinished Git operation. Retry Update Engine when ready.";
    }
    if (preflight.statusUnavailable()) {
      return "Safe Mode aborted the unfinished Git operation, but Git status could not be checked.";
    }
    if (preflight.hasInterruptedGitOperation()) {
      return "Git still reports an interrupted operation after recovery.";
    }
    if (preflight.hasChanges()) {
      return "Git is no longer mid-update. Local changes are still present; Safe Mode will use autostash when retrying.";
    }
    return "Git is no longer mid-update and the checkout is clean. Retry Update Engine when ready.";
  }

  /** Explains a failed update by what Git printed or left unfinished. {@code preflight} can be null. */
  static String friendlyUpdateFailureSummary(String output, UpdatePreflight preflight) {
    if (preflight != null && preflight.hasInterruptedGitOperation()) {
      return "Git stopped during an update and left an unfinished operation in the checkout.";
    }
    String text = output == null ? "" : output.toLowerCase(Locale.ROOT);
    if (text.contains("conflict") || text.contains("resolve all conflicts")) {
      return "Git hit a content conflict while applying the engine update.";
    }
    if (text.contains("would be overwritten")) {
      return "Local files would be overwritten by the engine update.";
    }
    if (text.contains("no tracking information") || text.contains("no upstream")) {
      return "This checkout does not have an upstream branch configured.";
    }
    if (text.contains("could not resolve host") || text.contains("failed to connect")
        || text.contains("network is unreachable") || text.contains("timed out")) {
      return "Git could not reach the remote repository. This is likely a network problem.";
    }
    if (text.contains("permission denied") || text.contains("authentication failed")
        || text.contains("could not read from remote repository")) {
      return "Git could not authenticate with the remote repository.";
    }
    if (text.contains("index.lock") || text.contains("another git process")) {
      return "Another Git process or a stale Git lock is blocking the update.";
    }
    if (text.contains("not a git repository")) {
      return "The Hub is not running from a valid Git checkout.";
    }
    return "Git returned a failure while updating the engine checkout.";
  }

  /**
   * The state before an update.
   *
   * @param beforeRevision commit that was checked out
   * @param branch branch that was checked out
   * @param beforeVersion engine version in the files of that commit
   * @param startedNanos start of the update, from {@link System#nanoTime()}
   */
  record UpdateAttempt(
      String beforeRevision,
      String branch,
      String beforeVersion,
      long startedNanos) {}

  /**
   * The state before and after an update.
   *
   * @param integrated whether the checkout now contains the update
   * @param restartNeeded whether the checkout has another commit than when the Hub started, so that only a
   *     restart would use the new code
   * @param beforeRevision commit before the update
   * @param afterRevision commit after the update, or {@code unknown}
   * @param branch branch that was updated
   * @param beforeVersion engine version before the update
   * @param afterVersion engine version after the update
   * @param behindCount number of commits that are still missing, or -1 if it is unknown
   * @param postflight check of the checkout after the update
   * @param elapsedMillis duration of the update in milliseconds
   * @param gitOutput what Git printed
   */
  record UpdateIntegrationResult(
      boolean integrated,
      boolean restartNeeded,
      String beforeRevision,
      String afterRevision,
      String branch,
      String beforeVersion,
      String afterVersion,
      int behindCount,
      UpdatePreflight postflight,
      long elapsedMillis,
      String gitOutput) {

    /** Creates the result of an update that couldn't be checked, with {@code failure} as the reason. */
    static UpdateIntegrationResult failed(UpdateAttempt attempt, String gitOutput, String failure) {
      return new UpdateIntegrationResult(
          false,
          false,
          attempt.beforeRevision(),
          "unknown",
          attempt.branch(),
          attempt.beforeVersion(),
          attempt.beforeVersion(),
          -1,
          UpdatePreflight.unavailable(HubText.firstNonBlank(failure, "Integration verification failed.")),
          TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - attempt.startedNanos()),
          gitOutput);
    }
  }

  /**
   * The result of ending an unfinished update.
   *
   * @param ok whether Git could end the update
   * @param abortResult result of the Git command that ended the update
   * @param preflight new check of the checkout, or an empty one if {@code ok} is false
   * @param sourceOutput what the failed update printed
   */
  record UpdateRecoveryResult(
      boolean ok,
      CommandResult abortResult,
      UpdatePreflight preflight,
      String sourceOutput) {}
}
