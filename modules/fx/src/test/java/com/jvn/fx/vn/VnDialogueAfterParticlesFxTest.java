package com.jvn.fx.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.script.VnScriptParser;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(FxToolkitExtension.class)
class VnDialogueAfterParticlesFxTest {
  private static int brightPixels(String particles) throws Exception {
    VnScenario scenario = new VnScriptParser().parseFromString("""
        @label start
        %s
        narrator: A line of text that the player must be able to read.
        [end]
        """.formatted(particles));
    return FxToolkit.runFx(() -> {
      VnScene scene = new VnScene(scenario);
      scene.getState().setVariable("ui.dialogueFadeMs", 0);
      scene.onEnter();
      for (int i = 0; i < 200; i++) scene.update(50);
      Canvas canvas = new Canvas(640, 360);
      GraphicsContext gc = canvas.getGraphicsContext2D();
      VnRenderer renderer = new VnRenderer(gc);
      int bright = 0;
      for (int frame = 0; frame < 4; frame++) {
        gc.setFill(Color.BLACK);
        gc.fillRect(0, 0, 640, 360);
        // A text area on whole pixels never needs the mask that used to come out faint.
        renderer.render(scene.getState(), scenario, 639.4, 359.4);
        var pixels = canvas.snapshot(null, null).getPixelReader();
        bright = 0;
        for (int x = 0; x < 600; x++) {
          for (int y = 260; y < 340; y++) if (pixels.getColor(x, y).getBrightness() > 0.8) bright++;
        }
      }
      return bright;
    });
  }

  @Test
  void dialogueStaysReadableWhileParticlesAreShown() throws Exception {
    int without = brightPixels("");
    assertTrue(without > 100, "the test must see the text at all, found " + without);
    assertEquals(without, brightPixels("[particles dust intensity=0.8 opacity=0.2 speed=0.5 prewarm=3000]"), without * 0.2);
  }
}
