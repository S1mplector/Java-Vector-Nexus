package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.vn.stage.VnStagePreset;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import com.jvn.fx.vn.VnStageMaterial;
import java.util.List;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(FxToolkitExtension.class)
class LightingRasterFxTest {
  private static final int SIZE = 40;
  private static final int GRAY = 0xFF808080;
  private static final LightingRaster.SubjectGrade NO_GRADE = new LightingRaster.SubjectGrade(Color.WHITE, 0, 0, 0);

  @Test
  void neutralSettingsKeepThePixels() throws Exception {
    Image out = render(NO_GRADE, List.of(), List.of());
    assertEquals(GRAY, argb(out, 20, 20));
    assertEquals(0, argb(out, 0, 0) >>> 24);
  }

  @Test
  void fullStrengthGradeReplacesTheColorButNotTransparency() throws Exception {
    Image out = render(new LightingRaster.SubjectGrade(Color.web("#ff0000"), 100, 0, 0), List.of(), List.of());
    assertEquals(0xFFFF0000, argb(out, 20, 20));
    assertEquals(0, argb(out, 0, 0) >>> 24);
  }

  @Test
  void zoneTintsOnlyItsOwnArea() throws Exception {
    TintZone left = new TintZone("Left", 0, 0, 0.5, 1);
    left.color = Color.web("#0000ff");
    left.strength = 100;
    left.feather = 0;
    Image out = render(NO_GRADE, List.of(left), List.of());
    assertEquals(0xFF0000FF, argb(out, 10, 20));
    assertEquals(GRAY, argb(out, 30, 20));
  }

  @Test
  void lightBrightensPixelsNearItAndMutedLightDoesNothing() throws Exception {
    SceneLight light = new SceneLight("Lamp", 0.5, 0.5);
    light.color = Color.WHITE;
    light.intensity = 100;
    assertTrue((argb(render(NO_GRADE, List.of(), List.of(light)), 20, 20) & 0xFF) > 0x80);
    light.muted = true;
    assertEquals(GRAY, argb(render(NO_GRADE, List.of(), List.of(light)), 20, 20));
  }

  @Test
  void cacheKeyChangesWithEveryInput() throws Exception {
    FxToolkit.runFx(() -> {
      Image source = new WritableImage(SIZE, SIZE);
      SceneLight light = new SceneLight("Lamp", 0.5, 0.5);
      TintZone zone = new TintZone("Zone", 0, 0, 1, 1);
      String key = key(source, NO_GRADE, zone, light);
      assertEquals(key, key(source, NO_GRADE, zone, light));
      assertNotEquals(key, key(source, new LightingRaster.SubjectGrade(Color.WHITE, 1, 0, 0), zone, light));
      zone.feather++;
      String afterZone = key(source, NO_GRADE, zone, light);
      assertNotEquals(key, afterZone);
      light.sceneX = 0.4;
      assertNotEquals(afterZone, key(source, NO_GRADE, zone, light));
      return null;
    });
  }

  private static String key(Image source, LightingRaster.SubjectGrade grade, TintZone zone, SceneLight light) {
    return LightingRaster.tintKey("tag", source, context(), LightingRaster.buildFullResolutionTintRasterSpec(source),
        grade, List.of(zone), List.of(light));
  }

  private static LightingRaster.CharacterRenderContext context() {
    return new LightingRaster.CharacterRenderContext(SIZE, SIZE, 0, 0, SIZE, SIZE);
  }

  private static Image render(LightingRaster.SubjectGrade grade, List<TintZone> zones, List<SceneLight> lights) throws Exception {
    return FxToolkit.runFx(() -> {
      WritableImage source = new WritableImage(SIZE, SIZE);
      for (int y = 1; y < SIZE; y++) {
        for (int x = 1; x < SIZE; x++) source.getPixelWriter().setArgb(x, y, GRAY);
      }
      VnStagePreset rig = new VnStagePreset("", "", "", "",
          new VnStagePreset.BackgroundGrade("#FFFFFF", 0, 0, 0, "#000000", 0, "Normal", "Overlay", 0),
          lights.stream().map(SceneLight::toPreset).toList(), List.of(), List.of());
      VnStageMaterial material = new VnStageMaterial(null, new VnStagePreset.SubjectMaterial("", 0, 0, 32, List.of()));
      return LightingRaster.render(source, context(), LightingRaster.buildFullResolutionTintRasterSpec(source),
          grade, zones, lights, rig, material);
    });
  }

  private static int argb(Image image, int x, int y) {
    return image.getPixelReader().getArgb(x, y);
  }
}
