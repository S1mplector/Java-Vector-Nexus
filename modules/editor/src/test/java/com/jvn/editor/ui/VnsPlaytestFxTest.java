package com.jvn.editor.ui;

import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(FxToolkitExtension.class)
class VnsPlaytestFxTest {
  @Test void launchArmsBeforeFirstNodeAndParseFailureDoesNotArmTheNextLaunch() throws Exception {
    FxToolkit.runFx(() -> {
      var preview = new VnPreviewView();
      var route = new ArrayList<List<String>>();
      try {
        var story = new VnScenarioBuilder("preview")
            .label("door").sourceLine(5).choiceWithTargets(new String[][] {{"Open", "inside"}, {"Leave", "outside"}})
            .label("inside").sourceLine(8).dialogue("A", "Home").end()
            .label("outside").sourceLine(12).dialogue("A", "Road").end().build();
        preview.setSourceScriptName("door.vns");
        preview.setPreviewTrailListener(route::add);
        var play = preview.playtest();
        Runnable restart = () -> preview.runScenario(story, null);
        preview.startPlaytest(restart, scene -> play.seek(scene, 0));
        assertTrue(preview.debugScene().isPausedAtBreakpoint());
        preview.startPlaytest(restart, scene -> play.record());
        preview.debugScene().selectChoice(1);
        play.publishTrail();
        assertEquals(List.of("door.vns#door", "door.vns#outside"), route.getLast());
        play.stop("Recorded");
        preview.startPlaytest(restart, scene -> play.replay());
        play.tick(preview.debugScene());
        assertEquals(story.getLabelIndex("outside").intValue(), preview.debugScene().getState().getCurrentNodeIndex());
        preview.startPlaytest(() -> {}, scene -> play.record());
        restart.run();
        assertFalse(play.busy());
        assertTrue(play.hasRecording());
      } finally {
        preview.dispose();
      }
      return null;
    });
  }
}
