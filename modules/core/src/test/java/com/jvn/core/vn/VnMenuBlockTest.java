package com.jvn.core.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.jvn.core.vn.script.MultipleParseErrorsException;
import com.jvn.core.vn.script.VnParseException;
import com.jvn.core.vn.script.VnScriptParser;

/** The [menu] ... [/menu] block, which holds choices together with the lines each one runs. */
class VnMenuBlockTest {

  private static final String MENU = """
      @scenario menu
      @label start
      [menu]
      narrator: Where to?
      # a comment
      > Rest
      narrator: You sleep.
      > Explore -> forest
      narrator: You pack.
      > Leave -> forest
      > Wait
      [/menu]
      narrator: Morning.
      [end]
      @label forest
      narrator: Trees.
      [end]
      """;

  @Test
  void eachChoiceRunsItsOwnLinesThenGoesToItsTargetOrOn() throws Exception {
    assertEquals(List.of("Where to?", "<choice>", "You sleep.", "Morning."), play(MENU, 0));
    assertEquals(List.of("Where to?", "<choice>", "You pack.", "Trees."), play(MENU, 1));
    assertEquals(List.of("Where to?", "<choice>", "Trees."), play(MENU, 2));
    assertEquals(List.of("Where to?", "<choice>", "Morning."), play(MENU, 3));
  }

  @Test
  void menusCanBeNestedAndHoldOtherBlocks() throws Exception {
    String script = """
        @define PLACE inn
        [menu]
        > Go to the ${PLACE}
        [if rich]
        narrator: A suite.
        [else]
        narrator: A bench.
        [endif]
        [menu]
        > Eat
        narrator: Soup.
        > Drink
        narrator: Tea.
        [/menu]
        narrator: Full.
        > Run code
        [java]
        // the next line is Java, not a choice
        > 0
        [/java]
        [/menu]
        narrator: Done.
        [end]
        """;

    assertEquals(List.of("<choice>", "A bench.", "<choice>", "Tea.", "Full.", "Done."), play(script, 0, 1));
    VnScenario scenario = new VnScriptParser().parseFromString(script);
    List<Choice> choices = choiceNode(scenario).getChoices();
    assertEquals(2, choices.size());
    assertEquals("Go to the inn", choices.get(0).getText());
  }

  @Test
  void choiceConditionsAreKept() throws Exception {
    VnScenario scenario = new VnScriptParser().parseFromString("""
        [menu]
        > Buy [if coins >= 5]
        narrator: Sold.
        > Leave
        [/menu]
        """);

    assertEquals("coins >= 5", choiceNode(scenario).getChoices().get(0).getCondition());
  }

  @Test
  void includedFilesCanHoldMenus() throws Exception {
    String included = "[menu]\n> Yes\nnarrator: Good.\n[/menu]\n";
    VnScenario scenario = new VnScriptParser().parse(stream("@include \"part.vns\"\nnarrator: After.\n"),
        "main.vns", path -> stream(included));

    assertEquals(1, choiceNode(scenario).getChoices().size());
    assertTrue(texts(scenario).containsAll(List.of("Good.", "After.")));
  }

  @Test
  void errorsInsideAMenuNameTheScriptsOwnLine() {
    List<VnParseException> errors = errorsOf("""
        [menu]
        > First
        [nonsense]
        > -> nowhere
        > Last -> missing
        [/menu]
        """);

    assertEquals(List.of(3, 4, 5), errors.stream().map(VnParseException::getLineNumber).sorted().toList());
    assertTrue(errors.stream().allMatch(error -> "<string>".equals(error.getSourceName())));
  }

  @Test
  void malformedMenusAreRejected() {
    assertError("[menu]\n> Yes\nnarrator: lost\n", 1, "Unclosed [menu] block");
    assertError("[menu]\n> Yes\n[menu]\n> No\n[/menu]\n", 1, "Unclosed [menu] block");
    assertError("narrator: hi\n[/menu]\n", 2, "[/menu] without matching [menu]");
    assertError("[menu]\nnarrator: hi\n[/menu]\n", 1, "has no choices");
    assertError("[menu]\n>\n[/menu]\n", 2, "Choice text is empty");
    assertError("[menu]\n> Yes\n[if rich]\n> No\n[/menu]\n", 3, "must be closed before the next choice");
  }

  private static void assertError(String script, int line, String message) {
    List<VnParseException> errors = errorsOf(script);
    assertEquals(1, errors.size(), errors.toString());
    assertEquals(line, errors.get(0).getLineNumber());
    assertTrue(errors.get(0).getDetailMessage().contains(message), errors.get(0).getDetailMessage());
  }

  private static List<VnParseException> errorsOf(String script) {
    return assertThrows(MultipleParseErrorsException.class, () -> new VnScriptParser().parseFromString(script)).getErrors();
  }

  /** The lines a player sees when picking the given choices in order. */
  private static List<String> play(String script, int... picks) throws Exception {
    VnScene scene = new VnScene(new VnScriptParser().parseFromString(script));
    scene.setInterop(new DefaultVnInterop());
    scene.onEnter();
    List<String> seen = new ArrayList<>();
    int picked = 0;
    for (int step = 0; step < 50; step++) {
      VnNode node = scene.getState().getCurrentNode();
      if (node == null || node.getType() == VnNodeType.END) return seen;
      if (node.getType() == VnNodeType.CHOICE) {
        seen.add("<choice>");
        scene.selectChoice(picks[picked++]);
      } else {
        if (node.getDialogue() != null) seen.add(node.getDialogue().getText());
        int before = scene.getState().getCurrentNodeIndex();
        for (int i = 0; i < 5 && scene.getState().getCurrentNodeIndex() == before; i++) scene.advance();
      }
    }
    throw new AssertionError("The story did not end: " + seen);
  }

  private static VnNode choiceNode(VnScenario scenario) {
    return scenario.getNodes().stream().filter(node -> node.getType() == VnNodeType.CHOICE).findFirst().orElseThrow();
  }

  private static List<String> texts(VnScenario scenario) {
    return scenario.getNodes().stream().filter(node -> node.getDialogue() != null)
        .map(node -> node.getDialogue().getText()).toList();
  }

  private static ByteArrayInputStream stream(String text) {
    return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
  }
}
