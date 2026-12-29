package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.vn.stage.VnStagePreset;
import com.jvn.core.vn.stage.VnStagePreset.LightBlend;
import com.jvn.core.vn.stage.VnStagePresetLoader;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import com.jvn.fx.vn.GameStageLighting;
import com.jvn.fx.vn.VnStageMaterial;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.function.Consumer;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Lights a character once with the Scene Lighting Studio and once with the game, which reads the studio's saved
 * settings, and compares the pictures. Differences are in steps of a color channel, 0 through 255, and count less
 * where the character is transparent.
 */
@ExtendWith(FxToolkitExtension.class)
@SuppressWarnings("NullAway")
class StageLightingComparisonFxTest {
  private static final int WIDTH = 120;
  private static final int HEIGHT = 200;
  private static final int STAGE_WIDTH = 400;
  private static final int STAGE_HEIGHT = 300;
  private static final int LEFT = 140;
  private static final int TOP = 60;
  private static final String CHARACTER = "hero.png";

  @Test
  void gradeOfTheWholeCharacter() throws Exception {
    assertSame("grade", 0, rig -> rig.grade = new LightingRaster.SubjectGrade(Color.web("#4060ff"), 40, -30, 25));
    assertSame("strong grade", 0, rig -> rig.grade = new LightingRaster.SubjectGrade(Color.web("#4060ff"), 10, 80, 90));
  }

  @Test
  void lightsOfEveryShapeAndBlendMode() throws Exception {
    for (SceneLightShape shape : SceneLightShape.values()) {
      assertSame("shape " + shape, 6, rig -> {
        SceneLight light = rig.light(SceneLightLayer.CHARACTER, 0);
        light.shape = shape;
        if (shape == SceneLightShape.POLYGON) {
          light.polygon = List.of(new double[] {0.4, 0.3}, new double[] {0.6, 0.3}, new double[] {0.5, 0.7});
        }
      });
    }
    for (LightBlend blend : LightBlend.values()) {
      assertSame("blend " + blend, 6, rig -> rig.light(SceneLightLayer.CHARACTER, 0).blend = blend);
    }
    assertSame("two lights", 6, rig -> {
      rig.light(SceneLightLayer.CHARACTER, 0).blend = LightBlend.SCREEN;
      rig.light(SceneLightLayer.CHARACTER, 0).blend = LightBlend.MULTIPLY;
    });
    assertSame("normal map", 6, rig -> {
      rig.normalMap = true;
      rig.light(SceneLightLayer.CHARACTER, 0);
    });
  }

  /** The studio makes the rim up to a third brighter, which only shows in a few pixels at the edge. */
  @Test
  void rimOfLightsBehindAndInFrontOfTheCharacter() throws Exception {
    for (SceneLightLayer layer : List.of(SceneLightLayer.BACKGROUND, SceneLightLayer.FOREGROUND)) {
      assertSame(layer + " default", 4, rig -> rig.light(layer, SceneLight.DEFAULT_LIGHT_SILHOUETTE));
      assertSame(layer + " full", 14, rig -> rig.light(layer, 100));
    }
  }

  /** The game measures shadows at points of a grid, so their edges are slightly softer. */
  @Test
  void shadows() throws Exception {
    assertSame("shadow", 20, rig -> {
      SceneLight light = rig.light(SceneLightLayer.CHARACTER, 0);
      light.sourceX = 0.1;
      SceneOccluder caster = new SceneOccluder("Post");
      caster.polygon = new ArrayList<>(List.of(new double[] {0.3, 0.3}, new double[] {0.36, 0.3},
          new double[] {0.36, 0.5}, new double[] {0.3, 0.5}));
      rig.casters.add(caster);
    });
  }

  /** Known difference: the colors of local grades are saved, but the game doesn't read them. */
  @Test
  void gameStillIgnoresTheColorOfZones() throws Exception {
    Difference zone = compare(rig -> rig.zone().strength = 50);
    assertEquals(0, zone.gameChange(), "The game now draws the zone's color. Expect the same pictures here.");
    assertTrue(zone.largest() > 50, zone::toString);
  }

  /** Known difference: a zone's surface and response change the light in the game, but not in the studio. */
  @Test
  void studioStillIgnoresTheSurfaceOfZones() throws Exception {
    for (SubjectSurfaceClass surface : List.of(SubjectSurfaceClass.METAL, SubjectSurfaceClass.FABRIC)) {
      assertDifferent("surface " + surface, rig -> {
        rig.zone().surfaceClass = surface;
        rig.light(SceneLightLayer.CHARACTER, 0).blend = LightBlend.SCREEN;
      });
    }
    assertDifferent("response", rig -> {
      rig.zone().responseScale = 200;
      rig.light(SceneLightLayer.CHARACTER, 0).blend = LightBlend.SCREEN;
    });
  }

  /** Known difference: in the game a light on the character also has a rim. */
  @Test
  void studioStillIgnoresTheRimOfLightsOnTheCharacter() throws Exception {
    FxToolkit.runFx(() -> {
      Rig without = new Rig();
      without.light(SceneLightLayer.CHARACTER, 0);
      Rig with = new Rig();
      with.light(SceneLightLayer.CHARACTER, 100);
      assertEquals(0, largestDifference(studio(without), studio(with)));
      assertTrue(largestDifference(game(without), game(with)) > 3);
      return null;
    });
  }

  private static void assertSame(String description, double tolerance, Consumer<Rig> setup) throws Exception {
    Difference difference = compare(setup);
    assertTrue(difference.gameChange() > 0, description + " has no effect, so nothing was compared");
    assertTrue(difference.largest() <= tolerance, () -> description + ": " + difference);
  }

  private static void assertDifferent(String description, Consumer<Rig> setup) throws Exception {
    Difference difference = compare(setup);
    assertTrue(difference.largest() > 25,
        () -> description + " now looks the same. Move it to the tests that expect this. " + difference);
  }

  private static Difference compare(Consumer<Rig> setup) throws Exception {
    return FxToolkit.runFx(() -> {
      Rig rig = new Rig();
      setup.accept(rig);
      Image game = game(rig);
      return new Difference(largestDifference(game, studio(rig)), largestDifference(game, character()));
    });
  }

  /** Saves the rig like the studio, then loads and draws it like the game. */
  private static Image game(Rig rig) {
    return GameStageLighting.character(character(), CHARACTER, LEFT, TOP, WIDTH, HEIGHT, STAGE_WIDTH, STAGE_HEIGHT,
        savedStage(rig), rig.normalMap ? normalMap() : null);
  }

  private static Image studio(Rig rig) {
    Image character = character();
    var stage = new VnStagePreset("", "", "", "", null, rig.lights.stream().map(SceneLight::toPreset).toList(),
        rig.casters.stream().map(SceneOccluder::toPreset).toList(), List.of());
    return LightingRaster.render(character,
        new LightingRaster.CharacterRenderContext(STAGE_WIDTH, STAGE_HEIGHT, LEFT, TOP, WIDTH, HEIGHT),
        LightingRaster.buildFullResolutionTintRasterSpec(character), rig.grade, rig.zones, rig.lights, stage,
        new VnStageMaterial(rig.normalMap ? normalMap() : null, savedStage(rig).getSubjectMaterial()));
  }

  private static VnStagePreset savedStage(Rig rig) {
    StringBuilder text = new StringBuilder("character=" + CHARACTER + "\n");
    text.append("color=").append(LightingValues.colorToHex(rig.grade.color())).append('\n');
    text.append("strength=").append(LightingValues.formatNormalized(rig.grade.strength() / 100)).append('\n');
    text.append("saturation=").append(LightingValues.formatNormalized(rig.grade.saturation() / 100)).append('\n');
    text.append("contrast=").append(LightingValues.formatNormalized(rig.grade.contrast() / 100)).append('\n');
    LightingSetupFormat.appendLights(text, rig.lights);
    LightingSetupFormat.appendZones(text, rig.zones);
    LightingSetupFormat.appendOccluders(text, rig.casters);
    Properties saved = new Properties();
    try {
      saved.load(new StringReader(text.toString()));
    } catch (java.io.IOException ex) {
      throw new java.io.UncheckedIOException(ex);
    }
    return VnStagePresetLoader.load("test", "test.stagepreset", saved);
  }

  private static double largestDifference(Image first, Image second) {
    double largest = 0;
    for (int y = 0; y < HEIGHT; y++) {
      for (int x = 0; x < WIDTH; x++) {
        int a = first.getPixelReader().getArgb(x, y);
        int b = second.getPixelReader().getArgb(x, y);
        assertEquals(a >>> 24, b >>> 24, "opacity");
        for (int shift = 0; shift <= 16; shift += 8) {
          int steps = Math.abs((a >> shift & 255) - (b >> shift & 255));
          largest = Math.max(largest, steps * (a >>> 24) / 255.0);
        }
      }
    }
    return largest;
  }

  /** An ellipse with a soft edge and different colors, so that no blend mode reaches only one brightness. */
  private static Image character() {
    WritableImage image = new WritableImage(WIDTH, HEIGHT);
    for (int y = 0; y < HEIGHT; y++) {
      for (int x = 0; x < WIDTH; x++) {
        double opacity = Math.clamp((1 - Math.hypot((x - 60) / 55.0, (y - 100) / 95.0)) * 40, 0, 1);
        if (opacity > 0) {
          image.getPixelWriter().setColor(x, y, Color.color(0.2 + x / 240.0, 0.25 + y / 500.0, 0.4, opacity));
        }
      }
    }
    return image;
  }

  private static Image normalMap() {
    WritableImage image = new WritableImage(WIDTH, HEIGHT);
    for (int y = 0; y < HEIGHT; y++) {
      for (int x = 0; x < WIDTH; x++) {
        image.getPixelWriter().setColor(x, y, Color.color(x / (WIDTH - 1.0), y / (HEIGHT - 1.0), 0.9));
      }
    }
    return image;
  }

  /**
   * How two pictures differ.
   *
   * @param largest largest difference between the game and the studio
   * @param gameChange largest change that the settings make to the character in the game
   */
  private record Difference(double largest, double gameChange) {}

  /** The settings of the studio. */
  private static final class Rig {
    final List<SceneLight> lights = new ArrayList<>();
    final List<TintZone> zones = new ArrayList<>();
    final List<SceneOccluder> casters = new ArrayList<>();
    LightingRaster.SubjectGrade grade = new LightingRaster.SubjectGrade(Color.WHITE, 0, 0, 0);
    boolean normalMap;

    /** Adds a bright light. {@code rim} is the value of its silhouette slider. */
    SceneLight light(SceneLightLayer layer, double rim) {
      SceneLight light = new SceneLight("Lamp", 0.5, 0.4);
      light.layer = layer;
      light.silhouette = rim;
      light.intensity = 80;
      light.radius = 0.6;
      light.color = Color.web("#ffb060");
      lights.add(light);
      return light;
    }

    /** Adds a zone over the upper body that doesn't change the color yet. */
    TintZone zone() {
      TintZone zone = new TintZone("Coat", 0.2, 0.2, 0.6, 0.4);
      zone.strength = 0;
      zones.add(zone);
      return zone;
    }
  }
}
