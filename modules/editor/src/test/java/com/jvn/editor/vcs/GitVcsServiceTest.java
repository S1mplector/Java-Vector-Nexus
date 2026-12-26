package com.jvn.editor.vcs;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.storage.file.WindowCacheStats;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class GitVcsServiceTest {

  private final GitVcsService vcs = new GitVcsService();

  @TempDir
  Path tempDir;

  private File repoRoot;

  @BeforeEach
  void setUp() {
    assumeTrue(vcs.isGitAvailable(), "git must be on PATH to run these tests");
    repoRoot = tempDir.toFile();
  }

  @Test
  void preflightReportsBranchAndNoRemoteWhenRepositoryHasNoRemoteConfigured() throws Exception {
    initRepoWithCommit();

    GitVcsService.PreflightResult result = vcs.preflight(repoRoot);

    assertFalse(result.hasRemote());
    assertEquals(0, result.ahead());
    assertEquals(0, result.behind());
  }

  @Test
  void preflightReportsRemoteUrlWhenRemoteIsConfigured() throws Exception {
    initRepoWithCommit();
    File bareRemote = tempDir.resolve("remote.git").toFile();
    run("git", "init", "--bare", bareRemote.getAbsolutePath());
    vcs.addRemote(repoRoot, "origin", bareRemote.getAbsolutePath());

    GitVcsService.PreflightResult result = vcs.preflight(repoRoot);

    assertTrue(result.hasRemote());
    assertEquals(bareRemote.getAbsolutePath(), result.remoteUrl());
  }

  @Test
  void removeRemoteClearsAPreviouslyConfiguredRemote() throws Exception {
    initRepoWithCommit();
    File bareRemote = tempDir.resolve("remote.git").toFile();
    run("git", "init", "--bare", bareRemote.getAbsolutePath());
    vcs.addRemote(repoRoot, "origin", bareRemote.getAbsolutePath());
    assertTrue(vcs.hasRemote(repoRoot));

    vcs.removeRemote(repoRoot, "origin");

    assertFalse(vcs.hasRemote(repoRoot));
  }

  @Test
  void preflightMarksRemoteUnreachableWhenNoRemoteConfigured() throws Exception {
    initRepoWithCommit();

    GitVcsService.PreflightResult result = vcs.preflight(repoRoot);

    assertFalse(result.remoteReachable());
    assertEquals("No remote configured.", result.remoteCheckError());
  }

  @Test
  void preflightMarksRemoteUnreachableWhenRemotePathDoesNotExist() throws Exception {
    initRepoWithCommit();
    File missingRemote = tempDir.resolve("does-not-exist-remote").toFile();
    vcs.addRemote(repoRoot, "origin", missingRemote.getAbsolutePath());

    GitVcsService.PreflightResult result = vcs.preflight(repoRoot);

    assertFalse(result.remoteReachable());
    assertTrue(result.remoteCheckError() != null && !result.remoteCheckError().isBlank());
  }

  @Test
  void preflightDoesNotFlagCredentialIssueWhenRemotePathIsMerelyMissing() throws Exception {
    initRepoWithCommit();
    File missingRemote = tempDir.resolve("does-not-exist-remote").toFile();
    vcs.addRemote(repoRoot, "origin", missingRemote.getAbsolutePath());

    GitVcsService.PreflightResult result = vcs.preflight(repoRoot);

    assertTrue(result.credentialsOk());
    assertEquals(null, result.credentialIssue());
  }

  @Test
  void preflightDoesNotMistakeNumbersInTheRemotePathForACredentialIssue() throws Exception {
    initRepoWithCommit();
    vcs.addRemote(repoRoot, "origin", tempDir.resolve("junit-814030/403/game-403").toString());

    GitVcsService.PreflightResult result = vcs.preflight(repoRoot);

    assertFalse(result.remoteReachable());
    assertTrue(result.credentialsOk(), result.credentialIssue());
  }

  @Test
  void classifiesForbiddenStatusCodesAsCredentialIssues() {
    for (String message : java.util.List.of(
        "The requested URL returned error: 403",
        "https://example.com/repo.git: 403 Forbidden",
        "HTTP/1.1 403 Forbidden",
        "Request failed (403).")) {
      assertTrue(GitVcsService.isCredentialFailure(message), message);
    }
  }

  @Test
  void preflightMarksRemoteReachableWhenRemoteIsAValidBareRepository() throws Exception {
    initRepoWithCommit();
    File bareRemote = tempDir.resolve("remote.git").toFile();
    run("git", "init", "--bare", bareRemote.getAbsolutePath());
    vcs.addRemote(repoRoot, "origin", bareRemote.getAbsolutePath());

    GitVcsService.PreflightResult result = vcs.preflight(repoRoot);

    assertTrue(result.remoteReachable());
    assertEquals(null, result.remoteCheckError());
  }

  @Test
  void classifiesAuthenticationFailedMessageAsCredentialIssue() {
    assertTrue(GitVcsService.isCredentialFailure("fatal: Authentication failed for 'https://example.com/repo.git'"));
  }

  @Test
  void classifiesPermissionDeniedMessageAsCredentialIssue() {
    assertTrue(GitVcsService.isCredentialFailure("remote: Permission to user/repo.git denied to other-user."));
  }

  @Test
  void classifiesCouldNotReadUsernameMessageAsCredentialIssue() {
    assertTrue(GitVcsService.isCredentialFailure("fatal: could not read Username for 'https://example.com': terminal prompts disabled"));
  }

  @Test
  void doesNotClassifyGenericNetworkFailureAsCredentialIssue() {
    assertFalse(GitVcsService.isCredentialFailure("fatal: unable to access 'https://example.com/repo.git': Could not resolve host"));
  }

  @Test
  void authCooldownIsActiveImmediatelyAfterAKnownCredentialFailure() {
    long lastFailureMs = 1_000L;
    long now = 1_500L;
    long cooldownMs = 120_000L;

    assertTrue(GitVcsService.isAuthCooldownActive(lastFailureMs, now, cooldownMs));
  }

  @Test
  void authCooldownExpiresAfterTheCooldownWindowElapses() {
    long lastFailureMs = 1_000L;
    long now = 1_000L + 120_000L;
    long cooldownMs = 120_000L;

    assertFalse(GitVcsService.isAuthCooldownActive(lastFailureMs, now, cooldownMs));
  }

  @Test
  void authCooldownIsNotActiveWhenNoFailureHasBeenRecorded() {
    assertFalse(GitVcsService.isAuthCooldownActive(-1L, System.currentTimeMillis(), 120_000L));
  }

  @Test
  void preflightReportsChangedFileCount() throws Exception {
    initRepoWithCommit();
    Files.writeString(repoRoot.toPath().resolve("untracked.txt"), "new", StandardCharsets.UTF_8);

    GitVcsService.PreflightResult result = vcs.preflight(repoRoot);

    assertEquals(1, result.changedFileCount());
  }

  private void initRepoWithCommit() throws Exception {
    vcs.bootstrapRepository(repoRoot, false, null);
    run("git", "config", "user.email", "test@example.com");
    run("git", "config", "user.name", "Test User");
    Files.writeString(repoRoot.toPath().resolve("file.txt"), "hello", StandardCharsets.UTF_8);
    vcs.commitAll(repoRoot, "initial commit");
  }

  private void run(String... command) throws Exception {
    ProcessBuilder pb = new ProcessBuilder(command);
    pb.directory(repoRoot);
    pb.redirectErrorStream(true);
    Process p = pb.start();
    p.getInputStream().readAllBytes();
    p.waitFor();
  }

  @Test
  void pullConflictSaysWhereUncommittedChangesWent(@TempDir Path remote) throws Exception {
    initRepoWithCommit();
    Path local = repoRoot.toPath();
    Files.writeString(local.resolve("other.txt"), "committed", StandardCharsets.UTF_8);
    vcs.commitAll(repoRoot, "add other file");
    run("git", "init", "--bare", "-b", "main", remote.toString());
    vcs.addRemote(repoRoot, "origin", remote.toString());
    vcs.pushSafe(repoRoot);

    // Someone else's change to the same line, pushed and then taken back locally.
    Files.writeString(local.resolve("file.txt"), "theirs", StandardCharsets.UTF_8);
    vcs.commitAll(repoRoot, "theirs");
    vcs.pushSafe(repoRoot);
    run("git", "reset", "--hard", "HEAD~1");
    Files.writeString(local.resolve("file.txt"), "mine", StandardCharsets.UTF_8);
    vcs.commitAll(repoRoot, "mine");
    Files.writeString(local.resolve("other.txt"), "uncommitted", StandardCharsets.UTF_8);

    GitVcsService.GitVcsException failure =
        assertThrows(GitVcsService.GitVcsException.class, () -> vcs.pullRebase(repoRoot));

    assertTrue(failure.hasMergeConflict());
    assertEquals(java.util.List.of("file.txt"), failure.getConflictedFiles());
    assertTrue(failure.getMessage().contains("stash list"), failure.getMessage());
    assertEquals(1, vcs.stashList(repoRoot).size());
  }

  @ParameterizedTest
  @ValueSource(strings = {"push", "force push", "fetch", "pull", "force pull", "preflight"})
  void usingAFolderAsRemoteLeavesNoneOfItsFilesOpen(String operation, @TempDir Path remote) throws Exception {
    initRepoWithCommit();
    run("git", "init", "--bare", "-b", "main", remote.toString());
    vcs.addRemote(repoRoot, "origin", remote.toString());
    vcs.pushSafe(repoRoot);

    // JGit only sometimes leaves a pack file open. This does it every time.
    Repository leftOpen = Git.open(remote.toFile()).getRepository();
    leftOpen.open(leftOpen.resolve("refs/heads/main"));
    assertTrue(WindowCacheStats.getStats().getOpenFileCount() > 0);

    switch (operation) {
      case "push" -> vcs.pushSafe(repoRoot);
      case "force push" -> vcs.forcePush(repoRoot, null);
      case "fetch" -> vcs.fetch(repoRoot);
      case "pull" -> vcs.pullRebase(repoRoot);
      case "force pull" -> vcs.forcePull(repoRoot, null);
      default -> vcs.preflight(repoRoot);
    }

    assertEquals(0, WindowCacheStats.getStats().getOpenFileCount());
  }
}
