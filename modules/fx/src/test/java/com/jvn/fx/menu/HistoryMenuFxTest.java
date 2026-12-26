package com.jvn.fx.menu;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import com.jvn.core.menu.HistoryMenuScene;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnScene;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.PixelFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(FxToolkitExtension.class)
class HistoryMenuFxTest {
  @Test
  void historyShowsTextWithoutItsFormattingTags() throws Exception {
    assertArrayEquals(history("Stop! Now."), history("{b}Stop{/b}!{w=0.5} {color=#FF0000}Now.{/color}"));
  }

  private static int[] history(String text) throws Exception {
    return FxToolkit.runFx(() -> {
      VnScene story = new VnScene(new VnScenarioBuilder("history").dialogue("Ada", text).build());
      story.getState().getHistory().addEntry("Ada", text);
      Canvas canvas = new Canvas(640, 360);
      new MenuRenderer(canvas.getGraphicsContext2D()).renderHistoryMenu(new HistoryMenuScene(null, story), 640, 360);
      int[] pixels = new int[640 * 360];
      canvas.snapshot(null, null).getPixelReader()
          .getPixels(0, 0, 640, 360, PixelFormat.getIntArgbInstance(), pixels, 0, 640);
      return pixels;
    });
  }
}
