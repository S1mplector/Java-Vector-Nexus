package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.*;
import com.jvn.core.vn.Choice;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnScene;
import java.util.List;
import org.junit.jupiter.api.Test;

class VnsVariableEditTest {
  private static VnScene paused() {
    var gate = Choice.builder().text("Enter").condition("score >= 5").build();
    var scene = new VnScene(new VnScenarioBuilder("test")
        .sourceLine(2).choice(gate).sourceLine(3).dialogue("A", "Welcome").build());
    scene.getState().setVariable("score", 3);
    scene.setBreakpointPredicate(line -> line == 2);
    scene.onEnter();
    return scene;
  }

  @Test void editAffectsRealConditionsWithoutAdvancing() {
    var scene = paused();
    var state = scene.getState();
    var gate = state.getCurrentNode().getChoices().get(0);
    assertFalse(state.isChoiceAvailable(gate));
    var edit = VnsVariableEdit.capture(scene).get("score");
    assertFalse(edit.apply(scene, "3"));
    assertTrue(edit.apply(scene, " 5 "));
    assertTrue(scene.isPausedAtBreakpoint());
    assertTrue(state.isChoiceAvailable(gate));
    scene.resumeBreakpoint(false);
    scene.selectChoice(0);
    assertEquals(3, state.getCurrentNode().getSourceLine());
  }

  @Test void invalidNumbersAndStaleEditsDoNotOverwriteState() {
    var scene = paused();
    var edit = VnsVariableEdit.capture(scene).get("score");
    assertThrows(IllegalArgumentException.class, () -> edit.apply(scene, "2.5"));
    assertThrows(IllegalArgumentException.class, () -> edit.apply(scene, "2147483648"));
    assertEquals(3, scene.getState().getVariable("score"));
    scene.getState().setVariable("score", 8);
    assertThrows(IllegalStateException.class, () -> edit.apply(scene, "4"));
    var fresh = VnsVariableEdit.capture(scene).get("score");
    scene.resumeBreakpoint(false);
    assertTrue(VnsVariableEdit.capture(scene).isEmpty());
    assertThrows(IllegalStateException.class, () -> fresh.apply(scene, "4"));
    assertEquals(8, scene.getState().getVariable("score"));
  }

  @Test void scalarTypesAndWhitespaceArePreserved() {
    var scene = paused();
    var state = scene.getState();
    state.setVariable("flag", false);
    state.setVariable("name", "A");
    state.setVariable("weight", 1.0);
    state.setVariable("alpha", 0.5f);
    state.setVariable("time", 1L);
    var edits = VnsVariableEdit.capture(scene);
    assertThrows(IllegalArgumentException.class, () -> edits.get("flag").parse("yes"));
    assertEquals(true, edits.get("flag").parse("TRUE"));
    assertEquals("  B\n ", edits.get("name").parse("  B\n "));
    assertEquals("", edits.get("name").parse(""));
    assertThrows(IllegalArgumentException.class, () -> edits.get("weight").parse("NaN"));
    assertThrows(IllegalArgumentException.class, () -> edits.get("alpha").parse("1e100"));
    assertInstanceOf(Float.class, edits.get("alpha").parse("0.25"));
    assertInstanceOf(Double.class, edits.get("weight").parse("1"));
    assertInstanceOf(Long.class, edits.get("time").parse("4294967296"));
  }

  @Test void persistentMirrorsEngineSettingsAndComplexValuesStayReadOnly() {
    var scene = paused();
    var state = scene.getState();
    state.setVariable("persistent.seen", true);
    state.setVariable("ui.dialogueMode", "bubble");
    state.setVariable("stage.activePreset", "night");
    state.setVariable("items", List.of("key"));
    assertEquals(List.of("score"), List.copyOf(VnsVariableEdit.capture(scene).keySet()));
  }
}
