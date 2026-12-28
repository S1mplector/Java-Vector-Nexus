package com.jvn.core.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.vn.save.VnSaveManager;
import com.jvn.core.vn.script.VnScriptParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Checks that rain, snow and other particles match the line shown after loading or rolling back. */
class VnSavedParticlesTest {
  private static final String RAIN = """
      Narrator: Dry.
      [particles rain intensity=0.24 opacity=0.52 speed=0.3 wind=-12 size=1.5 layer=40 texture=drop.png]
      Narrator: Wet.
      Narrator: Still wet.
      """;

  @TempDir Path saves;

  @Test
  @DisplayName("Rain continues after loading a save made in the rain")
  void rainContinuesAfterALoad() throws Exception {
    VnScene scene = start(RAIN);
    scene.advance();
    VnParticleCommand rain = scene.getState().getActiveParticleCommand();
    assertTrue(scene.quickSave());

    VnScene loaded = start(RAIN);
    assertTrue(loaded.quickLoad());

    VnParticleCommand restored = loaded.getState().getActiveParticleCommand();
    assertNotNull(restored, "The rain stopped");
    assertEquals(VnParticleCommand.Preset.RAIN, restored.getPreset());
    assertEquals(rain.getIntensity(), restored.getIntensity());
    assertEquals(rain.getOpacityScale(), restored.getOpacityScale());
    assertEquals(rain.getSpeedScale(), restored.getSpeedScale());
    assertEquals(rain.getWindX(), restored.getWindX());
    assertEquals(rain.getSizeScale(), restored.getSizeScale());
    assertEquals(rain.getLayer(), restored.getLayer());
    assertEquals(rain.getTexturePath(), restored.getTexturePath());
    assertEquals(rain.getTintArgb(), restored.getTintArgb());
  }

  @Test
  @DisplayName("Rain stops when loading a save from before it")
  void rainStopsWhenLoadingASaveFromBeforeIt() throws Exception {
    VnScene scene = start(RAIN);
    assertTrue(scene.quickSave());
    scene.advance();
    assertNotNull(scene.getState().getActiveParticleCommand());

    assertTrue(scene.quickLoad());

    assertNull(scene.getState().getActiveParticleCommand(), "It still rains");
  }

  @Test
  @DisplayName("Rolling back and forward stops and starts the rain")
  void rollbackAndRollforwardMatchTheLine() throws Exception {
    VnScene scene = start(RAIN);
    scene.advance();
    assertTrue(scene.rollback());
    assertNull(scene.getState().getActiveParticleCommand(), "It still rains");

    assertTrue(scene.rollforward());
    assertNotNull(scene.getState().getActiveParticleCommand(), "The rain did not come back");
  }

  @Test
  @DisplayName("An effect with a duration only lasts for the rest of it after a load")
  void timedEffectKeepsItsRemainingTime() throws Exception {
    String timed = "[particles dust duration=3000]\nNarrator: Dusty.";
    VnScene scene = start(timed);
    scene.update(1000);
    assertTrue(scene.quickSave());

    VnScene loaded = start(timed);
    assertTrue(loaded.quickLoad());

    assertEquals(2000, loaded.getState().getActiveParticleRemainingMs());
    loaded.update(2000);
    assertNull(loaded.getState().getActiveParticleCommand());
  }

  @Test
  @DisplayName("Saves from before particles were saved, or with damaged values, still load")
  void olderAndDamagedSavesStillLoad() throws Exception {
    VnScene scene = start(RAIN);
    scene.advance();
    assertTrue(scene.quickSave());
    Path file = saves.resolve("_quicksave.json");
    String json = Files.readString(file);

    Files.writeString(file, json.replace("\"intensity\": \"0.24\"", "\"intensity\": \"broken\""));
    assertTrue(scene.quickLoad());
    assertNotNull(scene.getState().getActiveParticleCommand());

    Files.writeString(file, json.replaceFirst("(\"schemaVersion\"\\s*:\\s*)\\d+", "$19")
        .replaceFirst("(?s)  \"particles\": \\{.*?\\},\\R?", ""));
    assertTrue(scene.quickLoad());
    assertNull(scene.getState().getActiveParticleCommand());
  }

  private VnScene start(String commands) throws Exception {
    VnScene scene = new VnScene(new VnScriptParser().parseFromString(
        "@scenario saved_particles\n@label start\n" + commands + "\n[end]\n"));
    scene.setInterop(new DefaultVnInterop());
    scene.setQuickSaveManager(new VnQuickSaveManager(new VnSaveManager(saves.toString())));
    scene.onEnter();
    return scene;
  }
}
