package com.jvn.fx.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.vn.stage.VnStagePreset;
import com.jvn.core.vn.stage.VnStagePresetLoader;
import java.io.StringReader;
import java.util.Arrays;
import java.util.Properties;
import org.junit.jupiter.api.Test;

/** Tests the pixels of characters on a lit stage. */
class VnStageLightingSupportTest {
  private static final int SIZE = 20;
  private static final int GRAY = 0xFF808080;

  @Test
  void toneMappingLiftsColorWithoutHardClipping() {
    double litDark = VnStageLightingSupport.applySceneLightChannel(0.22, 0.94, 0.72, 0.22, false);
    double litBright = VnStageLightingSupport.applySceneLightChannel(0.78, 0.94, 0.72, 0.78, false);
    double rim = VnStageLightingSupport.applySceneLightChannel(0.36, 0.94, 0.86, 0.36, true);

    assertTrue(litDark > 0.22, "Direct light should raise dark subject values");
    assertTrue(litBright > 0.78, "Direct light should still lift already bright values");
    assertTrue(litBright < 1.0, "Tone mapping should avoid hard clipping");
    assertTrue(rim > litDark, "Rim mode should produce a stronger lift than ordinary direct light");
  }

  @Test
  void savedZoneColorsTintTheirAreaOfTheStagesCharacter() throws Exception {
    String zone = """
        character=hero.png
        zones=1
        zone.0.bounds=0,0,0.5,1
        zone.0.color=#0000FF
        zone.0.strength=1
        zone.0.feather=0
        """;
    int[] pixels = shade(zone, "hero.png").pixels();
    assertEquals(0xFF0000FF, pixels[10 * SIZE + 2]);
    assertEquals(GRAY, pixels[10 * SIZE + 17]);
    assertNull(shade(zone, "villain.png"));
  }

  @Test
  void zonesWithoutColorKeepThePicture() throws Exception {
    assertNull(shade("zones=1\nzone.0.bounds=0,0,1,1\nzone.0.surface=metal\nzone.0.responseScale=2\n", "hero.png"));
  }

  @Test
  void zonesAreBlendedInOrder() throws Exception {
    int[] pixels = shade("""
        zones=2
        zone.0.bounds=0,0,1,1
        zone.0.color=#FF0000
        zone.0.strength=1
        zone.1.bounds=0,0,1,1
        zone.1.color=#00FF00
        zone.1.strength=1
        zone.1.blend=Add
        """, "hero.png").pixels();
    assertEquals(0xFFFFFF00, pixels[10 * SIZE + 10]);
  }

  /** Lights a gray square. Returns {@code null} if the stage doesn't change it. */
  private static VnStageLightingSupport.Raster shade(String savedStage, String character) throws Exception {
    var saved = new Properties();
    saved.load(new StringReader(savedStage));
    VnStagePreset stage = VnStagePresetLoader.load("stage", "stage.stagepreset", saved);
    int[] pixels = new int[SIZE * SIZE];
    Arrays.fill(pixels, GRAY);
    return VnStageLightingSupport.shadeCharacter(new VnStageLightingSupport.PixelData(SIZE, SIZE, pixels), character,
        0, 0, SIZE, SIZE, SIZE, SIZE, stage, null, new VnStageLightingSupport.CharacterRig(stage, SIZE, SIZE));
  }
}
