package com.jvn.fx.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.core.vn.CharacterPosition;
import com.jvn.core.vn.VnCharacter;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnState;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.PixelFormat;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

/** A character whose pictures have the shape of the screen, with a mouth partly covered by a hat. */
@ExtendWith(FxToolkitExtension.class)
class VnLayeredFadeTest {
  private static final int WIDTH = 160;
  private static final int HEIGHT = 90;
  private static final int HAT = 0xffffff00;

  @TempDir Path root;

  @BeforeEach
  void writePictures() throws Exception {
    picture("body.png", 0xff228822, 60, 30, 100, 90);
    picture("mouth_a.png", 0xffcc0000, 70, 40, 90, 50);
    picture("mouth_b.png", 0xff0000cc, 70, 40, 90, 50);
    picture("hat.png", HAT, 60, 20, 100, 46);
  }

  @Test
  void characterKeepsItsSizeDuringTheFade() throws Exception {
    assertEquals(outline(draw(false, 0)), outline(draw(true, 500)));
  }

  @Test
  void coveredLayersStayCoveredDuringTheFade() throws Exception {
    int[] halfway = draw(true, 500);
    assertEquals(HAT, halfway[43 * WIDTH + 80]);
  }

  /** The left, top, right and bottom of what is drawn, ignoring faint smoothed edges. */
  private static List<Integer> outline(int[] pixels) {
    int left = WIDTH;
    int top = HEIGHT;
    int right = -1;
    int bottom = -1;
    for (int i = 0; i < pixels.length; i++) {
      if ((pixels[i] >> 8 & 0xff) < 64) continue;
      left = Math.min(left, i % WIDTH);
      top = Math.min(top, i / WIDTH);
      right = Math.max(right, i % WIDTH);
      bottom = Math.max(bottom, i / WIDTH);
    }
    return List.of(left, top, right, bottom);
  }

  private int[] draw(boolean fading, long elapsedMs) throws Exception {
    VnScenario scenario = new VnScenarioBuilder("fade")
        .addCharacter(VnCharacter.builder("hero").displayName("Hero")
            .addExpression("neutral", "body.png|mouth_a.png|hat.png", List.of("body", "mouth_a", "hat"))
            .addExpression("happy", "body.png|mouth_b.png|hat.png", List.of("body", "mouth_b", "hat"))
            .build())
        .build();
    VnState state = new VnState();
    state.setScenario(scenario);
    state.showCharacter(CharacterPosition.CENTER, "hero", "neutral");
    if (fading) {
      state.setCharacterExpression("hero", "happy", 1000);
      state.updateCharacterAnimations(elapsedMs);
    }
    int[] pixels = new int[WIDTH * HEIGHT];
    FxToolkit.runFx(() -> {
      Canvas canvas = new Canvas(WIDTH, HEIGHT);
      VnRenderer renderer = new VnRenderer(canvas.getGraphicsContext2D());
      renderer.setProjectRoot(root.toFile());
      renderer.renderFrozen(state, scenario, WIDTH, HEIGHT);
      canvas.snapshot(null, null).getPixelReader()
          .getPixels(0, 0, WIDTH, HEIGHT, PixelFormat.getIntArgbInstance(), pixels, 0, WIDTH);
      renderer.dispose();
    });
    return pixels;
  }

  private void picture(String name, int argb, int left, int top, int right, int bottom) throws Exception {
    BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
    for (int y = top; y < bottom; y++) {
      for (int x = left; x < right; x++) image.setRGB(x, y, argb);
    }
    ImageIO.write(image, "png", root.resolve(name).toFile());
  }
}
