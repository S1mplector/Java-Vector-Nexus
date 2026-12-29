package com.jvn.fx.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.core.vn.CharacterPosition;
import com.jvn.core.vn.DefaultVnInterop;
import com.jvn.core.vn.VnCharacter;
import com.jvn.core.vn.VnCharacterSceneAccessor;
import com.jvn.core.vn.VnExternalCommand;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.VnState;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import javafx.scene.canvas.Canvas;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

/** Draws characters with timeline effects where Puppeteer's preview has nothing to compare with. */
@ExtendWith(FxToolkitExtension.class)
class VnTimelineEffectsFxTest {
  private static final int WIDTH = 160;
  private static final int HEIGHT = 90;
  private static final int RED = 0xff0000;
  private static final int BLUE = 0x0000ff;
  private static final String DIM = "brightness \"%s\" {\nvalue: 0.5\ndur: 0\n}\n";
  private static final String DEPTH = "depth \"%s\" {\nz: %d\ndur: 0\n}\n";

  @TempDir Path root;
  private VnScene story;
  private VnCharacterSceneAccessor accessor;

  @BeforeEach
  void startStory() throws Exception {
    picture("red.png", 0xffff0000);
    picture("blue.png", 0xff0000ff);
    VnScenario scenario = new VnScenarioBuilder("effects")
        .addCharacter(VnCharacter.builder("hero").displayName("Hero")
            .addLayer("body", "red.png").addLayer("face", "blue.png").addLayer("smile", "blue.png")
            .addExpression("neutral", "red.png|blue.png", List.of("body", "face"))
            .addExpression("happy", "red.png|blue.png", List.of("body", "smile")).build())
        .build();
    story = new VnScene(scenario);
    accessor = new VnCharacterSceneAccessor();
    story.getState().showCharacter(CharacterPosition.CENTER, "hero", "neutral", 3, null);
  }

  @Test
  void effectOfTheWholeCharacterReachesTheFinishedSpriteAndSeparateLayers() throws Exception {
    play(DIM.formatted("hero"));
    assertColor(0x000080, draw());
    play("rotate \"hero_face\" {\ndeg: 0\ndur: 0\n}\n");
    assertColor(0x000080, draw());
  }

  /** The game gives characters other timeline entities than the editor, so only the state knows about them. */
  @Test
  void effectOfTheWholeCharacterDoesNotNeedATimelineEntity() throws Exception {
    play(DIM.formatted("hero"));
    accessor.clear();
    assertColor(0x000080, draw());
  }

  @Test
  void effectsOfALayerAndItsCharacterAddUp() throws Exception {
    play(DIM.formatted("hero") + DIM.formatted("hero_face"));
    assertColor(0x000040, draw());
  }

  @Test
  void depthOfALayerStaysWhenTheCharacterGetsAnotherLayerOrder() throws Exception {
    assertColor(BLUE, draw());
    play(DEPTH.formatted("hero_body", 4));
    assertColor(RED, draw());
    story.getState().showCharacter(CharacterPosition.CENTER, "hero", "neutral", 40, null);
    assertColor(RED, draw());
  }

  @Test
  void layersKeepTheirDepthDuringAnExpressionFade() throws Exception {
    play(DEPTH.formatted("hero_body", 4));
    VnState state = story.getState();
    state.setCharacterExpression("hero", "happy", 1000);
    for (int i = 0; i < 5; i++) {
      assertColor(RED, draw());
      state.updateCharacterAnimations(250);
    }
  }

  private void play(String actions) {
    var interop = new DefaultVnInterop();
    interop.setSceneAccessor(accessor);
    interop.handle(new VnExternalCommand("jes_timeline_inline", "timeline {\n" + actions + "}\n"), story);
    story.getState().updateTimelineRunners(1);
    // The timeline's warning would cover the character on this small canvas.
    story.getState().showHudMessage(null, 0);
  }

  private static void assertColor(int expected, int actual) {
    for (int shift = 0; shift <= 16; shift += 8) {
      assertEquals(expected >> shift & 0xff, actual >> shift & 0xff, 3.0,
          "Expected #%06x but was #%06x".formatted(expected, actual & 0xffffff));
    }
  }

  /** Draws the story and returns the color in the middle of the character. */
  private int draw() throws Exception {
    return FxToolkit.runFx(() -> {
      Canvas canvas = new Canvas(WIDTH, HEIGHT);
      VnRenderer renderer = new VnRenderer(canvas.getGraphicsContext2D());
      renderer.setProjectRoot(root.toFile());
      renderer.setTimelineAccessor(accessor);
      renderer.renderFrozen(story.getState(), story.getScenario(), WIDTH, HEIGHT);
      int color = canvas.snapshot(null, null).getPixelReader().getArgb(80, 60);
      renderer.dispose();
      return color;
    });
  }

  private void picture(String name, int argb) throws Exception {
    BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
    for (int y = 30; y < HEIGHT; y++) {
      for (int x = 60; x < 100; x++) image.setRGB(x, y, argb);
    }
    ImageIO.write(image, "png", root.resolve(name).toFile());
  }
}
