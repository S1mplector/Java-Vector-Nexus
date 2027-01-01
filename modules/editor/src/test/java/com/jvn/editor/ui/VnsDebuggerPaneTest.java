package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.*;
import com.jvn.core.vn.VnErrorOverlay;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnScene;
import org.junit.jupiter.api.Test;

class VnsDebuggerPaneTest {
  @Test void errorsTakePrecedenceOverTheCurrentLine() {
    var scene = new VnScene(new VnScenarioBuilder("test").sourceLine(5).dialogue("A", "Hi").build());
    scene.onEnter();
    scene.getState().setVariable("score", 42);
    assertTrue(VnsDebuggerState.describe(scene.getState()).contains("score=42"));
    assertEquals(5, VnsDebuggerState.targetLine(scene, null));
    assertEquals(17, VnsDebuggerState.targetLine(scene, VnErrorOverlay.runtimeError("main.vns", 17, "Oops", null)));
    assertEquals(-1, VnsDebuggerState.targetLine(null, null));
  }
}
