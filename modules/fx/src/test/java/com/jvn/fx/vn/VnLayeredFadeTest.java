package com.jvn.fx.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.animation.Easing;
import com.jvn.core.animation.TimelineData;
import com.jvn.core.animation.TimelineRunner;
import com.jvn.core.scene2d.Entity2D;
import com.jvn.core.scene2d.Sprite2D;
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
import java.util.function.BiConsumer;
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
  private static final int RED = 0xffcc0000;
  private static final int EYES = 0xff00ffff;

  @TempDir Path root;

  @BeforeEach
  void writePictures() throws Exception {
    picture("body.png", 0xff228822, 60, 30, 100, 90);
    picture("mouth_a.png", RED, 70, 40, 90, 50);
    picture("mouth_b.png", 0xff0000cc, 70, 40, 90, 50);
    picture("eyes_4.png", EYES, 62, 54, 72, 60);
    picture("eyes_5.png", EYES, 75, 54, 85, 60);
    picture("eyes_6.png", EYES, 88, 54, 98, 60);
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

  @Test
  void characterMovedByATimelineStaysThereDuringTheFade() throws Exception {
    List<BiConsumer<VnState, VnCharacterSceneAccessor>> timelines = List.of(
        (state, scene) -> state.recordTimelineDisplacement("hero", 25, 5, true, true),
        (state, scene) -> ((Entity2D) scene.findEntity("hero")).setPosition(-20, 0),
        (state, scene) -> state.recordTimelineTransform(
            "hero", 0, 0, false, false, 0.5, 0.5, true, true, 0, false, 0.5, 1, true, true));
    List<Integer> normal = outline(draw(false, 0));
    for (var timeline : timelines) {
      List<Integer> moved = outline(draw(false, 0, timeline));
      assertNotEquals(normal, moved);
      assertEquals(moved, outline(draw(true, 500, timeline)));
    }
  }

  @Test
  void layersMovedOrHiddenByATimelineStayThatWayDuringTheFade() throws Exception {
    int belowTheHat = 75 * WIDTH + 80;
    int bodyGreen = draw(true, 500)[belowTheHat] >> 8 & 0xff;
    int[] moved = draw(true, 500, (state, scene) -> ((Entity2D) scene.findEntity("hero_mouth_a")).setPosition(0, 30));
    assertTrue((moved[belowTheHat] >> 8 & 0xff) < bodyGreen / 2);

    int[] hidden = draw(true, 500, (state, scene) -> ((Entity2D) scene.findEntity("hero_hat")).setVisible(false));
    assertNotEquals(HAT, hidden[43 * WIDTH + 80]);
  }

  @Test
  void singleLayerMovementAddsToTheMovementOfTheWholeCharacter() throws Exception {
    // The mouth is moved out from under the hat, and the character 25 pixels to the right.
    int movedMouth = 75 * WIDTH + 80 + 25;
    for (boolean running : new boolean[] {false, true}) {
      BiConsumer<VnState, VnCharacterSceneAccessor> timeline = (state, scene) -> {
        ((Entity2D) scene.findEntity("hero_mouth_a")).setPosition(0, 30);
        if (running) {
          ((Entity2D) scene.findEntity("hero")).setPosition(25, 0);
        } else {
          state.recordTimelineDisplacement("hero", 25, 0, true, false);
        }
      };
      assertEquals(RED, draw(false, 0, timeline)[movedMouth]);
      assertEquals(outline(draw(false, 0, timeline)), outline(draw(true, 500, timeline)));
    }
  }

  @Test
  void layerMovementIsNotCountedTwiceWithoutDeclaredLayers() throws Exception {
    // This is what the game records when a timeline moves a layer of such a character.
    int[] pixels = draw(false, 0, (state, scene) -> {
      ((Entity2D) scene.findEntity("plain_mouth_a")).setPosition(0, 30);
      state.recordTimelineDisplacement("plain", 0, 30, false, true);
      state.showCharacter(CharacterPosition.CENTER, "plain", "neutral");
    });
    assertEquals(RED, pixels[75 * WIDTH + 80]);
    assertEquals(HAT, pixels[30 * WIDTH + 80]);
  }

  @Test
  void runningTimelineTransformsAndFadesTheWholeCharacter() throws Exception {
    // A running timeline moves the character through its proxy and records the rest in the state.
    BiConsumer<VnState, VnCharacterSceneAccessor> move =
        (state, scene) -> ((Entity2D) scene.findEntity("hero")).setPosition(20, 0);
    BiConsumer<VnState, VnCharacterSceneAccessor> shrink = move.andThen((state, scene) -> state.recordTimelineTransform(
        "hero", 0, 0, false, false, 0.5, 0.5, true, true, 0, false, 0.5, 1, false, false));
    List<Integer> moved = outline(draw(false, 0, move));
    List<Integer> shrunk = outline(draw(false, 0, shrink));
    assertEquals((moved.get(2) - moved.get(0)) / 2.0, shrunk.get(2) - shrunk.get(0), 1.5);
    assertEquals(shrunk, outline(draw(true, 500, shrink)));

    int hat = 30 * WIDTH + 80;
    for (boolean fading : new boolean[] {false, true}) {
      int[] faded = draw(fading, 500, (state, scene) -> state.recordTimelineAlpha("hero", 0.5));
      assertNotEquals(HAT, faded[hat]);
      assertNotEquals(faded[0], faded[hat]);
      int[] hidden = draw(fading, 500, (state, scene) -> state.recordTimelineVisibility("hero", false));
      assertEquals(hidden[0], hidden[hat]);
    }
  }

  @Test
  void layerTransparencyAddsToTheTransparencyOfTheWholeCharacter() throws Exception {
    int hat = 30 * WIDTH + 80;
    BiConsumer<VnState, VnCharacterSceneAccessor> layer =
        (state, scene) -> ((Sprite2D) scene.findEntity("hero_hat")).setAlpha(0.8);
    int alone = draw(false, 0, layer)[hat] >> 16 & 0xff;
    int both = draw(false, 0, layer.andThen((state, scene) -> state.recordTimelineAlpha("hero", 0.25)))[hat] >> 16 & 0xff;
    assertTrue(both < alone / 2, both + " should be much fainter than " + alone);
  }

  @Test
  void characterDoesNotJumpToTheEndWhenAMovementStarts() throws Exception {
    TimelineData timeline = new TimelineData("move", 1000);
    TimelineData.Track track = new TimelineData.Track("hero");
    track.addKeyframe(TimelineData.Property.X, new TimelineData.Keyframe(0, 0, Easing.Type.LINEAR));
    track.addKeyframe(TimelineData.Property.X, new TimelineData.Keyframe(1000, 25, Easing.Type.LINEAR));
    timeline.addTrack(track);
    BiConsumer<VnState, VnCharacterSceneAccessor> start =
        (state, scene) -> state.recordTimelineDisplacement("hero", 25, 0, true, false);
    assertNotEquals(outline(draw(false, 0)), outline(draw(false, 0, start)));
    assertEquals(outline(draw(false, 0)), outline(draw(false, 0, start.andThen(
        (state, scene) -> state.addTimelineRunner(new TimelineRunner(timeline, scene))))));
  }

  @Test
  void slideStartsWhereTheCharacterIsAndEndsAtItsNewPosition() throws Exception {
    CharacterPosition left = CharacterPosition.at(0.35, 1.0);
    CharacterPosition right = CharacterPosition.at(0.7, 0.9);
    CharacterPosition middle = CharacterPosition.at(0.5, 0.95);
    for (String id : List.of("hero", "plain")) {
      BiConsumer<VnState, VnCharacterSceneAccessor> atLeft = (state, scene) -> {
        state.clearAllCharacters();
        state.setCharacterGlobalPositionEnabled(id, true);
        state.showCharacter(left, id, "neutral");
      };
      BiConsumer<VnState, VnCharacterSceneAccessor> posed = atLeft.andThen((state, scene) -> {
        state.recordTimelineDisplacement(id, 10, -6, true, true);
        state.recordTimelineTransform(id, 0, 0, false, false, 0.5, 0.5, true, true, 20, true, 0.5, 1, true, true);
      });
      BiConsumer<VnState, VnCharacterSceneAccessor> atRight = (state, scene) -> {
        state.clearAllCharacters();
        state.showCharacter(right, id, "neutral");
      };
      for (var before : List.of(atLeft, posed)) {
        var slide = before.andThen((state, scene) -> state.showCharacterAnimated(right, id, "neutral"));
        assertEquals(outline(draw(false, 0, before)), outline(draw(false, 0, slide)));
        assertEquals(outline(draw(false, 0, atRight)),
            outline(draw(false, 0, slide.andThen((state, scene) -> state.updateCharacterAnimations(320)))));

        var halfway = slide.andThen((state, scene) -> state.updateCharacterAnimations(100));
        assertNotEquals(outline(draw(false, 0, slide)), outline(draw(false, 0, halfway)));
        assertEquals(outline(draw(false, 0, halfway)), outline(draw(false, 0, halfway.andThen(
            (state, scene) -> state.showCharacterAnimated(middle, id, "neutral")))));
        assertEquals(outline(draw(false, 0, halfway)), outline(draw(false, 0, halfway.andThen(
            (state, scene) -> state.hideCharacterAnimated(id)))));
      }
    }
  }

  @Test
  void eyesKeepLookingDuringTheFade() throws Exception {
    BiConsumer<VnState, VnCharacterSceneAccessor> look = (state, scene) -> state.setEyeFocusRequest(
        new VnState.EyeFocusRequest("hero", "neutral", null, 0.0, 23.0, 0, 1.0, 0.05));
    int leftEye = 57 * WIDTH + 66;
    int middleEye = 57 * WIDTH + 80;
    for (int[] pixels : List.of(draw(false, 0, look), draw(true, 0, look), draw(true, 500, look))) {
      assertEquals(EYES, pixels[leftEye]);
      assertNotEquals(EYES, pixels[middleEye]);
    }
    assertEquals(EYES, draw(true, 500)[middleEye]);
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
    return draw(fading, elapsedMs, (state, scene) -> { });
  }

  private int[] draw(boolean fading, long elapsedMs, BiConsumer<VnState, VnCharacterSceneAccessor> timeline)
      throws Exception {
    VnScenario scenario = new VnScenarioBuilder("fade")
        .addCharacter(VnCharacter.builder("hero").displayName("Hero")
            .addLayer("mouth_a", "mouth_a.png").addLayer("mouth_b", "mouth_b.png")
            .addLayer("eyes_4", "eyes_4.png").addLayer("eyes_5", "eyes_5.png").addLayer("eyes_6", "eyes_6.png")
            .addExpression("neutral", "body.png|mouth_a.png|eyes_5.png|hat.png",
                List.of("body", "mouth_a", "eyes_5", "hat"))
            .addExpression("happy", "body.png|mouth_b.png|eyes_5.png|hat.png",
                List.of("body", "mouth_b", "eyes_5", "hat"))
            .build())
        .addCharacter(VnCharacter.builder("plain").displayName("Plain")
            .addExpression("neutral", "body.png|mouth_a.png|hat.png")
            .build())
        .build();
    VnState state = new VnState();
    state.setScenario(scenario);
    state.showCharacter(CharacterPosition.CENTER, "hero", "neutral");
    VnCharacterSceneAccessor scene = new VnCharacterSceneAccessor();
    timeline.accept(state, scene);
    if (fading) {
      state.setCharacterExpression("hero", "happy", 1000);
      state.updateCharacterAnimations(elapsedMs);
    }
    int[] pixels = new int[WIDTH * HEIGHT];
    FxToolkit.runFx(() -> {
      Canvas canvas = new Canvas(WIDTH, HEIGHT);
      VnRenderer renderer = new VnRenderer(canvas.getGraphicsContext2D());
      renderer.setProjectRoot(root.toFile());
      renderer.setTimelineAccessor(scene);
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
