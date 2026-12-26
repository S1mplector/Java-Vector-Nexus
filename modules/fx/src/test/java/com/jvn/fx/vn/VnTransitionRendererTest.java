package com.jvn.fx.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.vn.VnBackground;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnState;
import com.jvn.core.vn.VnTransition;
import com.jvn.core.vn.VnTransition.TransitionType;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.Map;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(FxToolkitExtension.class)
class VnTransitionRendererTest {
  private static final int W = 160;
  private static final int H = 90;
  @TempDir Path project;

  @Test
  void irisInOpensOnTheNewScene() throws Exception {
    PixelReader frame = frame(TransitionType.IRIS_IN, "b");
    assertEquals(Color.BLUE, frame.getColor(W / 2, H / 2));
    assertEquals(Color.BLACK, frame.getColor(1, 1));
  }

  @Test
  void irisOutClosesOnTheOldScene() throws Exception {
    PixelReader frame = frame(TransitionType.IRIS_OUT, "b");
    assertEquals(Color.RED, frame.getColor(W / 2, H / 2));
    assertEquals(Color.BLACK, frame.getColor(1, 1));
  }

  @Test
  void slidesAndWipesShowBothScenesWithoutABlackPanel() throws Exception {
    PixelReader left = frame(TransitionType.SLIDE_LEFT, "b");
    assertEquals(Color.RED, left.getColor(1, 1));
    assertEquals(Color.BLUE, left.getColor(W - 2, 1));
    PixelReader right = frame(TransitionType.SLIDE_RIGHT, "b");
    assertEquals(Color.BLUE, right.getColor(1, 1));
    assertEquals(Color.RED, right.getColor(W - 2, 1));
    PixelReader wipe = frame(TransitionType.WIPE, "b");
    assertEquals(Color.BLUE, wipe.getColor(1, 1));
    assertEquals(Color.RED, wipe.getColor(W - 2, 1));
  }

  @Test
  void wipeStartsOnTheOldScene() throws Exception {
    for (float progress : new float[] {0f, 0.001f, 0.01f}) {
      PixelReader frame = FxToolkit.runFx(() -> {
        Map<String, Image> images = Map.of("old", solid(Color.RED), "new", solid(Color.BLUE));
        Canvas canvas = new Canvas(W, H);
        new VnTransitionRenderer(canvas.getGraphicsContext2D(), images::get).renderWipe(
            new VnBackground("a", "old"), new VnBackground("b", "new"), progress, W, H, "SansSerif");
        return canvas.snapshot(null, null).getPixelReader();
      });
      assertEquals(Color.RED, frame.getColor(W / 2, H / 2), "at " + progress);
    }
  }

  @Test
  void wipeWithoutABackgroundChangeKeepsTheBlackPanel() throws Exception {
    PixelReader frame = frame(TransitionType.WIPE, "a");
    assertEquals(Color.BLACK, frame.getColor(1, 1));
    assertEquals(Color.RED, frame.getColor(W - 2, 1));
  }

  @Test
  void maskRevealsWhiteAreasFirstAndBlackAreasLast() throws Exception {
    PixelReader half = maskFrame("mask", 0.5f);
    assertEquals(Color.BLUE, half.getColor(5, 45));
    assertEquals(Color.RED, half.getColor(W - 5, 45));

    PixelReader start = maskFrame("mask", 0f);
    assertEquals(Color.RED, start.getColor(5, 45));
    PixelReader end = maskFrame("mask", 1f);
    assertEquals(Color.BLUE, end.getColor(W - 5, 45));
  }

  @Test
  void missingMaskFallsBackToACrossfade() throws Exception {
    Color middle = maskFrame("missing", 0.5f).getColor(5, 45);
    assertTrue(middle.getBlue() > 0.3 && middle.getBlue() < 0.7, middle.toString());
  }

  private PixelReader maskFrame(String mask, float progress) throws Exception {
    return FxToolkit.runFx(() -> {
      Map<String, Image> images = Map.of("old", solid(Color.RED), "new", solid(Color.BLUE), "mask", leftWhite());
      Canvas canvas = new Canvas(W, H);
      canvas.getGraphicsContext2D().fillRect(0, 0, W, H);
      new VnTransitionRenderer(canvas.getGraphicsContext2D(), images::get).renderMask(
          new VnBackground("a", "old"), new VnBackground("b", "new"), mask, progress, W, H, "SansSerif");
      return canvas.snapshot(null, null).getPixelReader();
    });
  }

  /** Renders a whole frame early in a change from red to the target background. */
  private PixelReader frame(TransitionType type, String target) throws Exception {
    writeImage("red.png", 0xffff0000);
    writeImage("blue.png", 0xff0000ff);
    VnScenario scenario = new VnScenarioBuilder("iris")
        .addBackground("a", "red.png")
        .addBackground("b", "blue.png")
        .build();
    VnState state = new VnState();
    state.setScenario(scenario);
    Canvas canvas = FxToolkit.runFx(() -> new Canvas(W, H));
    VnRenderer renderer = FxToolkit.runFx(() -> {
      VnRenderer result = new VnRenderer(canvas.getGraphicsContext2D());
      result.setProjectRoot(project.toFile());
      return result;
    });
    waitForBackground(renderer, canvas, state, scenario, "b", Color.BLUE);
    waitForBackground(renderer, canvas, state, scenario, "a", Color.RED);
    state.setActiveTransition(VnTransition.builder(type).durationMs(1000).build());
    state.setCurrentBackgroundId(target);
    while (state.getTransitionProgress() < 0.2f) Thread.sleep(10);
    state.pauseVisualClock();
    return FxToolkit.runFx(() -> {
      renderer.render(state, scenario, W, H);
      return canvas.snapshot(null, null).getPixelReader();
    });
  }

  private static void waitForBackground(VnRenderer renderer, Canvas canvas, VnState state, VnScenario scenario,
                                        String id, Color expected) throws Exception {
    state.setCurrentBackgroundId(id);
    for (int attempt = 0; attempt < 200; attempt++) {
      boolean loaded = FxToolkit.runFx(() -> {
        renderer.render(state, scenario, W, H);
        return expected.equals(canvas.snapshot(null, null).getPixelReader().getColor(W / 2, H / 2));
      });
      if (loaded) return;
      Thread.sleep(10);
    }
    throw new AssertionError("Background did not load: " + id);
  }

  private void writeImage(String name, int argb) throws Exception {
    BufferedImage image = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
    for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) image.setRGB(x, y, argb);
    ImageIO.write(image, "png", project.resolve(name).toFile());
  }

  private static Image solid(Color color) {
    WritableImage image = new WritableImage(W, H);
    for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) image.getPixelWriter().setColor(x, y, color);
    return image;
  }

  private static Image leftWhite() {
    WritableImage image = new WritableImage(4, 1);
    for (int x = 0; x < 4; x++) image.getPixelWriter().setColor(x, 0, x < 2 ? Color.WHITE : Color.BLACK);
    return image;
  }

  @Test
  void crossfadeKeepsWhatBothBackgroundsShow() throws Exception {
    Color middle = FxToolkit.runFx(() -> {
      Map<String, Image> images = Map.of("old", solid(Color.WHITE), "new", solid(Color.WHITE));
      Canvas canvas = new Canvas(W, H);
      canvas.getGraphicsContext2D().fillRect(0, 0, W, H);
      new VnTransitionRenderer(canvas.getGraphicsContext2D(), images::get).renderCrossfade(
          new VnBackground("a", "old"), new VnBackground("b", "new"), 0.5f, W, H);
      return canvas.snapshot(null, null).getPixelReader().getColor(W / 2, H / 2);
    });
    assertEquals(1.0, middle.getBrightness(), 0.02);
  }
}
