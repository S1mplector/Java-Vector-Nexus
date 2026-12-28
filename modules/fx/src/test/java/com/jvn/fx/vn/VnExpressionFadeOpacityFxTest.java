package com.jvn.fx.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.core.vn.CharacterPosition;
import com.jvn.core.vn.VnCharacter;
import com.jvn.core.vn.VnCharacterSceneAccessor;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnState;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import javafx.scene.canvas.Canvas;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

/** Measures how much shows through a character while its expression changes between two equally white pictures. */
@ExtendWith(FxToolkitExtension.class)
class VnExpressionFadeOpacityFxTest {
  private static final int WIDTH = 160;
  private static final int HEIGHT = 90;
  private static final long FADE_MS = 1000;

  @TempDir Path root;

  @BeforeEach
  void writePictures() throws Exception {
    picture("white_a.png", 0xffffffff);
    picture("white_b.png", 0xffffffff);
    picture("red.png", 0xffff0000);
  }

  @Test
  @DisplayName("Bug 6: the background doesn't show through a character during a fade")
  void backgroundDoesNotShowThroughACharacter() throws Exception {
    assertStaysTheSame("single", 1.0);
  }

  @Test
  @DisplayName("Bug 6: the body doesn't show through face layers during a fade")
  void bodyDoesNotShowThroughFaceLayers() throws Exception {
    assertStaysTheSame("layered", 1.0);
  }

  @Test
  @DisplayName("A half-transparent character stays exactly half transparent during a fade")
  void halfTransparentCharacterStaysHalfTransparent() throws Exception {
    assertStaysTheSame("single", 0.5);
  }

  private void assertStaysTheSame(String characterId, double opacity) throws Exception {
    int expected = pixel(characterId, opacity, -1);
    for (long elapsedMs = 0; elapsedMs <= FADE_MS; elapsedMs += 50) {
      int actual = pixel(characterId, opacity, elapsedMs);
      for (int shift = 0; shift <= 16; shift += 8) {
        assertEquals(expected >> shift & 0xff, actual >> shift & 0xff, 3.0,
            "Color #%06x became #%06x after %d of %d ms".formatted(
                expected & 0xffffff, actual & 0xffffff, elapsedMs, FADE_MS));
      }
    }
  }

  /** Draws the character and returns the color in its middle. A negative time means no expression change. */
  private int pixel(String characterId, double opacity, long elapsedMs) throws Exception {
    VnScenario scenario = new VnScenarioBuilder("fade")
        .addCharacter(VnCharacter.builder("single").displayName("Single")
            .addExpression("neutral", "white_a.png").addExpression("happy", "white_b.png").build())
        .addCharacter(VnCharacter.builder("layered").displayName("Layered")
            .addLayer("face_a", "white_a.png").addLayer("face_b", "white_b.png")
            .addExpression("neutral", "red.png|white_a.png", List.of("body", "face_a"))
            .addExpression("happy", "red.png|white_b.png", List.of("body", "face_b")).build())
        .build();
    VnState state = new VnState();
    state.setScenario(scenario);
    state.showCharacter(CharacterPosition.CENTER, characterId, "neutral");
    state.recordTimelineAlpha(characterId, opacity);
    if (elapsedMs >= 0) {
      state.setCharacterExpression(characterId, "happy", FADE_MS);
      state.updateCharacterAnimations(elapsedMs);
    }
    int[] color = new int[1];
    FxToolkit.runFx(() -> {
      Canvas canvas = new Canvas(WIDTH, HEIGHT);
      VnRenderer renderer = new VnRenderer(canvas.getGraphicsContext2D());
      renderer.setProjectRoot(root.toFile());
      renderer.setTimelineAccessor(new VnCharacterSceneAccessor());
      renderer.renderFrozen(state, scenario, WIDTH, HEIGHT);
      color[0] = canvas.snapshot(null, null).getPixelReader().getArgb(80, 60);
      renderer.dispose();
    });
    return color[0];
  }

  private void picture(String name, int argb) throws Exception {
    BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
    for (int y = 30; y < HEIGHT; y++) {
      for (int x = 60; x < 100; x++) image.setRGB(x, y, argb);
    }
    ImageIO.write(image, "png", root.resolve(name).toFile());
  }
}
