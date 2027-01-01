package com.jvn.core.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.vn.script.VnScriptParser;
import org.junit.jupiter.api.Test;

class VnRouteExplorerTest {
  @Test
  void followsParsedMenuBodiesAndGeneratedConditionalJumps() throws Exception {
    VnScenario story = new VnScriptParser().parseFromString("""
        @scenario key
        @character narrator "Narrator"
        [set keys 0]
        [menu]
        > Take the key
          [inc keys 1]
        > Leave it
          narrator: I walk past.
        [/menu]
        [if keys > 0]
          [jump unlocked]
        [endif]
        @label locked
        [end]
        @label unlocked
        [end]
        """);
    String report = VnRouteExplorer.report(story);
    assertTrue(report.contains("Routes tested: 2"), report);
    assertTrue(report.contains("Explicit endings reached: 2/2"), report);
    assertTrue(report.contains("Choices [2] → End at <string>:14"), report);
    assertTrue(report.contains("Choices [1] → End at <string>:16"), report);
  }

  @Test
  void followsOnlyAvailableChoicesAndShowsMissedEndingsWithLocations() {
    VnScenario story = new VnScenarioBuilder("gate")
        .dialogue("A", "Go?").waitMs(60000)
        .external("var", "set score 2").external("eval", "score = score + 1")
        .choice(Choice.builder().text("No").enabled(false).targetLabel("hidden").build(),
            Choice.builder().text("Low").condition("score < 3").targetLabel("hidden").build(),
            Choice.builder().text("High").condition("score == 3").targetLabel("win").build(),
            Choice.builder().text("Skip").targetLabel("exit").build())
        .label("win").sourceLine(10).end()
        .label("exit").sourceLine(12).end()
        .label("hidden").sourceLocation("acts/secret.vns", 14).end().build();

    String report = VnRouteExplorer.report(story);
    assertTrue(report.contains("Routes tested: 2"), report);
    assertTrue(report.contains("Explicit endings reached: 2/3"), report);
    assertTrue(report.contains("Choices [3] → End at line 10 (win)"), report);
    assertTrue(report.contains("Choices [4] → End at line 12 (exit)"), report);
    assertTrue(report.contains("Unvisited ending at acts/secret.vns:14 (hidden)"), report);
    assertEquals(report, VnRouteExplorer.report(story));
  }

  @Test
  void isolatesAlternativesAndChecksNestedChoices() {
    VnScenario story = new VnScenarioBuilder("isolated")
        .choiceWithTargets(new String[][] {{"Take", "take"}, {"Leave", "check"}})
        .label("take").external("persistent", "flag found")
        .label("check").external("cond", "if persistent.found goto reward")
        .choice("Wait", "Run").end()
        .label("reward").end().build();
    String report = VnRouteExplorer.report(story);
    assertTrue(report.contains("Routes tested: 3"), report);
    assertTrue(report.contains("Choices [2, 1] → End"), report);
    assertTrue(report.contains("Choices [2, 2] → End"), report);
    assertTrue(report.contains("Explicit endings reached: 2/2"), report);
  }

  @Test
  void reportsBrokenBranchesWithoutAbandoningTheirSiblings() {
    String report = VnRouteExplorer.report(new VnScenarioBuilder("broken")
        .sourceLine(4).choiceWithTargets(new String[][] {{"Missing", "missing"}, {"Bad", "bad"}, {"OK", "ok"}})
        .sourceLine(6).label("bad").choice(Choice.builder().condition("false").build())
        .sourceLine(8).label("ok").end().build());
    assertTrue(report.contains("Choices [1] → Label 'missing' not found at line 4"), report);
    assertTrue(report.contains("Choices [2] → No available choice at line 6"), report);
    assertTrue(report.contains("Choices [3] → End at line 8"), report);
  }

  @Test
  void detectsImmediateCyclesAndStillVisitsAnExit() {
    String report = VnRouteExplorer.report(new VnScenarioBuilder("loop")
        .choiceWithTargets(new String[][] {{"Repeat", "loop"}, {"Exit", "done"}})
        .label("loop").jump("loop").label("done").end().build());
    assertTrue(report.contains("Possible loop (same state)"), report);
    assertTrue(report.contains("Explicit endings reached: 1/1"), report);
  }

  @Test
  void respectsChangingVariablesAndReturnAddresses() {
    String report = VnRouteExplorer.report(new VnScenarioBuilder("loop")
        .call("loop").call("loop").end()
        .label("loop").external("var", "inc count 1")
        .external("cond", "if count < 4 goto loop").returnFromCall().build());
    assertFalse(report.contains("Possible loop"), report);
    assertTrue(report.contains("Explicit endings reached: 1/1"), report);
  }

  @Test
  void boundsChangingLoopsRecursiveCallsAndChoiceExplosion() {
    String changing = VnRouteExplorer.report(new VnScenarioBuilder("inc")
        .label("again").external("var", "inc count").jump("again").build());
    assertTrue(changing.contains("Step limit"), changing);
    String recursive = VnRouteExplorer.report(new VnScenarioBuilder("recursive")
        .label("again").call("again").build());
    assertTrue(recursive.contains("Possible recursion"), recursive);
    String many = VnRouteExplorer.report(new VnScenarioBuilder("many")
        .choice(new String[200]).end().build());
    assertTrue(many.contains("Routes tested: 128"), many);
    assertTrue(many.contains("Partial coverage"), many);
  }

  @Test
  void stopsBeforeCustomCodeSavesAndExternalSceneChanges() {
    for (String provider : new String[] {"java", "save", "jes", "screen", "custom"}) {
      String report = VnRouteExplorer.report(new VnScenarioBuilder("external")
          .sourceLine(12).external(provider, "anything").end().build());
      assertTrue(report.contains("Stopped before external command '" + provider + "' at line 12"), report);
      assertTrue(report.contains("Explicit endings reached: 0/1"), report);
    }
  }
}
