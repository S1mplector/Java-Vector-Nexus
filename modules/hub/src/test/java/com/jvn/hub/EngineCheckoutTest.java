package com.jvn.hub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Runs the update checks and cleanup on a real, temporary Git repository. */
class EngineCheckoutTest {
  @TempDir Path root;
  private EngineCheckout checkout;

  @BeforeEach
  void createRepository() throws Exception {
    git("init", "-q", "-b", "stable");
    git("config", "user.name", "Test");
    git("config", "user.email", "test@example.invalid");
    git("config", "commit.gpgsign", "false");
    git("config", "core.autocrlf", "false");
    commit("engine.txt", "one\n");
    checkout = new EngineCheckout(root);
  }

  @Test
  void unchangedCheckoutIsEmpty() {
    assertTrue(checkout.inspectUpdatePreflight().isEmpty());
    assertEquals("stable", EngineCheckout.resolveBranch(root));
  }

  @Test
  void headRevisionChangesWithEachCommit() throws Exception {
    String before = checkout.headRevision();
    assertEquals(before, checkout.headRevision());
    commit("engine.txt", "two\n");
    assertTrue(EngineUpdateReport.restartNeeded(before, checkout.headRevision()));
  }

  @Test
  void cleaningBuildOutputKeepsOtherLocalFiles() throws Exception {
    write("module/build/classes/A.class", "generated");
    assertTrue(checkout.inspectUpdatePreflight().onlyBuildOutput());
    write("engine.txt", "my edit\n");
    write("notes.txt", "mine\n");

    UpdatePreflight preflight = checkout.inspectUpdatePreflight();
    assertFalse(preflight.onlyBuildOutput());
    assertEquals(2, preflight.otherChanges().size());
    assertEquals(0, checkout.cleanBuildOutputChanges(preflight).exitCode());

    assertFalse(Files.exists(root.resolve("module/build/classes/A.class")));
    assertEquals("my edit\n", Files.readString(root.resolve("engine.txt")));
    assertTrue(Files.exists(root.resolve("notes.txt")));
  }

  @Test
  void cleaningEverythingRestoresTheCommittedState() throws Exception {
    write("engine.txt", "my edit\n");
    write("notes.txt", "mine\n");
    assertEquals(0, checkout.cleanAllLocalChanges().exitCode());
    assertEquals("one\n", Files.readString(root.resolve("engine.txt")));
    assertTrue(checkout.inspectUpdatePreflight().isEmpty());
  }

  @Test
  void interruptedRebaseIsFoundAndAborted() throws Exception {
    git("checkout", "-q", "-b", "mine");
    commit("engine.txt", "mine\n");
    git("checkout", "-q", "stable");
    commit("engine.txt", "theirs\n");
    git("checkout", "-q", "mine");
    assertFalse(run("rebase", "stable").exitCode() == 0, "the rebase must stop at a conflict");

    assertEquals(List.of("rebase in progress"), checkout.inspectUpdatePreflight().interruptedGitOperations());
    assertEquals(0, checkout.abortInterruptedGitOperations().exitCode());
    assertTrue(checkout.inspectUpdatePreflight().isEmpty());
    assertEquals("mine\n", Files.readString(root.resolve("engine.txt")));
  }

  @Test
  void failedStatusIsReportedInsteadOfLookingClean() {
    UpdatePreflight preflight = new EngineCheckout(root.resolve("missing")).inspectUpdatePreflight();
    assertTrue(preflight.statusUnavailable());
    assertFalse(preflight.isEmpty());
  }

  @Test
  void statusLinesAreReadWithRenames() {
    List<GitStatusEntry> entries = GitStatusEntry.parse(" M a.txt\nR  old.txt -> new.txt\n?? build/x\n");
    assertEquals(List.of("a.txt", "new.txt", "build/x"), entries.stream().map(GitStatusEntry::path).toList());
    assertTrue(entries.get(2).untracked());
    assertTrue(entries.get(1).trackedChange());
  }

  private void commit(String file, String text) throws Exception {
    write(file, text);
    git("add", file);
    git("commit", "-q", "-m", "change " + file);
  }

  private void write(String file, String text) throws Exception {
    Path path = root.resolve(file);
    Files.createDirectories(path.getParent());
    Files.writeString(path, text);
  }

  private void git(String... args) {
    CommandResult result = run(args);
    assertEquals(0, result.exitCode(), result.output());
  }

  private CommandResult run(String... args) {
    List<String> command = new ArrayList<>(List.of("git"));
    command.addAll(List.of(args));
    return HubCommands.runLocalCommand(root, command, 30);
  }
}
