package com.jvn.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.vn.VnExternalCommand;
import com.jvn.core.vn.VnInteropResult;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnScene;
import org.junit.jupiter.api.Test;

/** The {@code [goto label]} command in the running game. */
class RuntimeVnInteropGotoTest {
  /** The command must not stay on its step after a failed jump, or it would run again and again. */
  @Test
  void continuesAfterAMissingLabel() {
    VnScene scene = new VnScene(new VnScenarioBuilder("goto").dialogue("A", "One").label("there").dialogue("A", "Two")
        .end().build());
    RuntimeVnInterop interop = new RuntimeVnInterop(null);

    VnInteropResult missing = interop.handle(new VnExternalCommand("vns", "goto nowhere"), scene);
    assertTrue(missing.shouldAdvance());
    assertEquals("Label 'nowhere' not found", scene.getActiveError().getMessage());

    VnInteropResult found = interop.handle(new VnExternalCommand("vns", "goto there"), scene);
    assertFalse(found.shouldAdvance());
    assertEquals(1, scene.getState().getCurrentNodeIndex());
  }
}
