package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.vn.stage.VnStagePreset;
import com.jvn.core.vn.stage.VnStagePreset.LightBlend;
import com.jvn.core.vn.stage.VnStagePreset.LightFalloff;
import java.io.StringReader;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;

class LightingSetupFormatTest {
  @Test
  void exportedLightReadsBackWithTheSameValues() throws Exception {
    StringBuilder out = new StringBuilder();
    LightingSetupFormat.appendLights(out, List.of(sampleLight()));

    assertSampleLight(LightingSetupFormat.readLights(parse(out)).getFirst());
    assertTrue(out.toString().contains("light.0.intensity=0.650\n"), out.toString());
  }

  @Test
  void stateFileLightReadsBackWithTheSameValues() {
    Properties state = new Properties();
    LightingSetupFormat.writeSceneLightsToPrefix(state, "rig.", List.of(sampleLight()));

    assertEquals("1", state.getProperty("rig.count"));
    assertEquals("65.0000", state.getProperty("rig.0.intensity"));
    assertSampleLight(LightingSetupFormat.loadLightFromPrefix(state, "rig.0.", 0));
  }

  @Test
  void zoneReadsBackFromBothFormats() throws Exception {
    TintZone zone = new TintZone("Cheek", 0.1, 0.2, 0.3, 0.4);
    zone.strength = 80;
    zone.contrast = -25;
    zone.blendMode = "Soft Light";
    zone.surfaceClass = SubjectSurfaceClass.SKIN;
    zone.overlayVisible = false;
    zone.polygon = List.of(new double[]{0.1, 0.2}, new double[]{0.4, 0.2}, new double[]{0.25, 0.6});
    StringBuilder out = new StringBuilder();
    LightingSetupFormat.appendZones(out, List.of(zone));
    Properties state = new Properties();
    LightingSetupFormat.writeZonesToPrefix(state, "z.", List.of(zone));

    for (TintZone read : List.of(LightingSetupFormat.readZones(parse(out)).getFirst(),
        LightingSetupFormat.loadZoneFromPrefix(state, "z.0.", 0))) {
      assertEquals("Cheek", read.name);
      assertEquals(0.3, read.boundsW, 1e-9);
      assertEquals(80, read.strength, 1e-9);
      assertEquals(-25, read.contrast, 1e-9);
      assertEquals("Soft Light", read.blendMode);
      assertEquals(SubjectSurfaceClass.SKIN, read.surfaceClass);
      assertFalse(read.overlayVisible);
      assertArrayEquals(new double[]{0.25, 0.6}, read.polygon.get(2), 1e-9);
    }
  }

  @Test
  void occluderReadsBackFromAnExportedFile() throws Exception {
    SceneOccluder box = new SceneOccluder("Table");
    SceneOccluder.setOccluderBounds(box, VnStagePreset.OccluderShape.ELLIPSE, new VnStagePreset.Bounds(0.2, 0.3, 0.4, 0.1));
    box.opacity = 60;
    box.enabled = false;
    StringBuilder out = new StringBuilder();
    LightingSetupFormat.appendOccluders(out, List.of(box));

    SceneOccluder read = SceneOccluder.fromPreset(LightingSetupFormat.readOccluders(parse(out)).getFirst());
    assertEquals("Table", read.name);
    assertEquals(60, read.opacity, 1e-9);
    assertFalse(read.enabled);
    assertEquals(VnStagePreset.OccluderShape.ELLIPSE, read.shape);
    assertEquals(0.4, read.bounds.width(), 1e-9);
  }

  @Test
  void writingReplacesEntriesOfAnEarlierLongerList() {
    Properties state = new Properties();
    state.setProperty("other", "kept");
    LightingSetupFormat.writeSceneLightsToPrefix(state, "rig.", List.of(sampleLight(), sampleLight()));
    LightingSetupFormat.writeSceneLightsToPrefix(state, "rig.", List.of(sampleLight()));

    assertNull(state.getProperty("rig.1.name"));
    assertEquals("kept", state.getProperty("other"));
  }

  @Test
  void countsThatTheFileCannotHoldAreRejected() {
    Properties file = new Properties();
    file.setProperty("lights", "5000");
    assertThrows(IllegalArgumentException.class, () -> LightingSetupFormat.readLights(file));
    file.setProperty("lights", "-1");
    assertThrows(IllegalArgumentException.class, () -> LightingSetupFormat.readLights(file));
  }

  @Test
  void numbersKeepADecimalPointInEveryLocale() {
    Locale before = Locale.getDefault();
    try {
      Locale.setDefault(Locale.GERMANY);
      StringBuilder out = new StringBuilder();
      LightingSetupFormat.appendLights(out, List.of(sampleLight()));
      assertTrue(out.toString().contains("light.0.position=0.250,0.750\n"), out.toString());
    } finally {
      Locale.setDefault(before);
    }
  }

  private static SceneLight sampleLight() {
    SceneLight light = new SceneLight("Lamp \\ left", 0.25, 0.75);
    light.sourceX = 0.6;
    light.color = Color.web("#336699");
    light.intensity = 65;
    light.shape = SceneLightShape.CONE;
    light.layer = SceneLightLayer.FOREGROUND;
    light.blend = LightBlend.SCREEN;
    light.falloff = LightFalloff.SMOOTH;
    light.beamAngle = 40;
    light.locked = true;
    light.group = "key";
    return light;
  }

  private static void assertSampleLight(SceneLight light) {
    assertEquals("Lamp \\ left", light.name);
    assertEquals(0.25, light.sceneX, 1e-9);
    assertEquals(0.6, light.sourceX, 1e-9);
    assertEquals(Color.web("#336699"), light.color);
    assertEquals(65, light.intensity, 1e-9);
    assertEquals(SceneLightShape.CONE, light.shape);
    assertEquals(SceneLightLayer.FOREGROUND, light.layer);
    assertEquals(LightBlend.SCREEN, light.blend);
    assertEquals(LightFalloff.SMOOTH, light.falloff);
    assertEquals(40, light.beamAngle, 1e-9);
    assertTrue(light.locked);
    assertEquals("key", light.group);
  }

  private static Properties parse(CharSequence text) throws Exception {
    Properties props = new Properties();
    props.load(new StringReader(text.toString()));
    return props;
  }
}
