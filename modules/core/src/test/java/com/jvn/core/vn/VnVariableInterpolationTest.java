package com.jvn.core.vn;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VnVariableInterpolationTest {
  @Test
  void interpolatesKnownVariablesAndBlanksMissing() {
    String resolved = VnVariableInterpolator.interpolate(
      "Welcome ${player}! Score=${score}, Rank=${rank}",
      Map.of("player", "Ari", "score", 42)
    );

    assertEquals("Welcome Ari! Score=42, Rank=", resolved);
  }

  @Test
  void interpolationIsSinglePass() {
    String resolved = VnVariableInterpolator.interpolate(
      "${outer}",
      Map.of("outer", "${inner}", "inner", "done")
    );

    assertEquals("${inner}", resolved);
  }

  @Test
  void vnSceneUsesResolvedTextForHistoryAndHud() {
    VnScenario scenario = new VnScenarioBuilder("interp_story")
      .dialogue("Narrator", "Welcome back, ${playerName}!")
      .end()
      .build();
    VnScene scene = new VnScene(scenario);
    scene.getState().setVariable("playerName", "Ilgaz");

    scene.onEnter();

    VnHistory.HistoryEntry entry = scene.getState().getHistory().getEntries().get(0);
    assertEquals("Narrator", entry.getSpeaker());
    assertEquals("Welcome back, Ilgaz!", entry.getText());

    scene.getState().setVariable("score", 9001);
    scene.getState().showHudMessage("Score: ${score} / ${missing}", 1500);
    assertEquals("Score: 9001 / ", scene.getState().getHudMessage());
  }

  @Test
  void definesLeaveRuntimeVariablesAlone() throws Exception {
    String script = """
        @define TOWN Arden
        @label start
        narrator: ${player} reached ${TOWN}.
        [end]
        """;
    VnScenario scenario = new com.jvn.core.vn.script.VnScriptParser()
        .parse(new java.io.ByteArrayInputStream(script.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    assertEquals("${player} reached Arden.", scenario.getNodes().stream()
        .filter(node -> node.getDialogue() != null).findFirst().orElseThrow().getDialogue().getText());
  }

  @Test
  void everyPluralAndSelectBlockInALineIsFormatted() {
    java.util.Map<String, Object> vars = java.util.Map.of("cats", 1, "dogs", 3, "who", "her", "name", "Ada");
    assertEquals("1 cat and 3 dogs!", VnTextFormatter.format(
        "{cats, plural, one{# cat} other{# cats}} and {dogs, plural, one{# dog} other{# dogs}}!", vars));
    assertEquals("She has 3 dogs", VnTextFormatter.format(
        "{who, select, her{She} other{They}} has {dogs, number} dogs", vars));
    assertEquals("broken {cats, plural, one{#", VnTextFormatter.format("broken {cats, plural, one{#", vars));
  }
}
