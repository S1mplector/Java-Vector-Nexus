package com.jvn.editor.ui;

import java.util.List;

import com.jvn.editor.vcs.GitVcsService;

/** Turns the result of a Git check into text for the user. */
final class PreflightSummaryFormatter {

  private PreflightSummaryFormatter() {}

  /** Returns one line each for the branch, remote, sync state, changes and connection. */
  static List<String> format(GitVcsService.PreflightResult result) {
    return List.of(
        "Branch: " + result.branch(),
        "Remote: " + (result.hasRemote() ? result.remoteUrl() : "not configured"),
        "Sync: " + syncText(result),
        "Changes: " + changesText(result),
        "Connection: " + connectionText(result));
  }

  /** Returns how many commits the branch is ahead of and behind the remote one. */
  private static String syncText(GitVcsService.PreflightResult result) {
    if (result.ahead() == 0 && result.behind() == 0) return "up to date";
    if (result.ahead() > 0 && result.behind() > 0) {
      return result.ahead() + " ahead, " + result.behind() + " behind";
    }
    if (result.ahead() > 0) return result.ahead() + " ahead";
    return result.behind() + " behind";
  }

  /** Returns the number of changed files. */
  private static String changesText(GitVcsService.PreflightResult result) {
    if (result.changedFileCount() == 0) return "none";
    return result.changedFileCount() + (result.changedFileCount() == 1 ? " file" : " files");
  }

  /** Returns the state of the connection. A missing sign-in is reported before an unreachable remote. */
  private static String connectionText(GitVcsService.PreflightResult result) {
    if (!result.hasRemote()) return "no remote configured";
    if (!result.credentialsOk()) return "sign-in required";
    if (result.remoteReachable()) return "OK";
    return "could not reach remote";
  }
}
