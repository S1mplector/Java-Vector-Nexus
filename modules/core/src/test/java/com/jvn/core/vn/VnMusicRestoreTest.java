package com.jvn.core.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.jvn.core.audio.AudioFacade;
import com.jvn.core.config.ApplicationConfig;
import com.jvn.core.engine.Engine;
import com.jvn.core.menu.LoadMenuScene;
import com.jvn.core.vn.save.VnSaveManager;

class VnMusicRestoreTest {
  @TempDir Path saves;
  private final RecordingAudio audio = new RecordingAudio();

  @Test
  void loadingBringsBackTheMusicOfTheSave() {
    VnScene scene = scene(new VnScenarioBuilder("music")
        .playBgm("calm.ogg", true).dialogue("N", "One").playBgm("battle.ogg", false).dialogue("N", "Two").end().build());
    assertTrue(scene.quickSave());
    next(scene);
    assertEquals("battle.ogg", audio.playing);

    assertTrue(scene.quickLoad());

    assertEquals("calm.ogg", audio.playing);
    assertTrue(audio.looping);
  }

  @Test
  void loadingASaveWithoutMusicStopsTheMusic() {
    VnScene scene = scene(new VnScenarioBuilder("music")
        .playBgm("calm.ogg", true).stopBgm().dialogue("N", "One").playBgm("battle.ogg", true).dialogue("N", "Two").end().build());
    assertTrue(scene.quickSave());
    next(scene);

    assertTrue(scene.quickLoad());

    assertNull(audio.playing);
  }

  @Test
  void aFadeFromBeforeTheLoadDoesNotStopTheLoadedMusic() {
    VnScene scene = scene(new VnScenarioBuilder("music")
        .playBgm("calm.ogg", true).dialogue("N", "One").fadeOutBgm(500).dialogue("N", "Two").end().build());
    assertTrue(scene.quickSave());
    next(scene);
    scene.update(100);

    assertTrue(scene.quickLoad());
    for (int i = 0; i < 20; i++) scene.update(100);

    assertEquals("calm.ogg", audio.playing);
  }

  @Test
  void anOlderSaveLeavesTheMusicAlone() throws Exception {
    VnScene scene = scene(new VnScenarioBuilder("music").playBgm("calm.ogg", true).dialogue("N", "One").end().build());
    assertTrue(scene.quickSave());
    Path file = saves.resolve("_quicksave.json");
    Files.writeString(file, Files.readString(file)
        .replaceFirst("(\"schemaVersion\"\\s*:\\s*)\\d+", "$17")
        .replaceAll("(?m)^\\s*\"music\\w+\".*\\R", ""));
    audio.playing = "other.ogg";

    assertTrue(scene.quickLoad());

    assertEquals("other.ogg", audio.playing);
    assertNull(scene.getState().getMusic());
  }

  @Test
  void aTracksOwnVolumeIsSaved() throws Exception {
    VnScene scene = scene(new VnScenarioBuilder("music").dialogue("N", "One").end().build());
    scene.playMusic(new VnMusic("calm.ogg", true, 0.25f), 0);
    assertTrue(scene.quickSave());
    scene.stopMusic();

    assertTrue(scene.quickLoad());

    assertEquals(new VnMusic("calm.ogg", true, 0.25f), scene.getState().getMusic());
    assertEquals(0.25f, audio.volume);
  }

  @Test
  void theLoadMenuBringsBackTheMusic() throws Exception {
    VnState saved = new VnState();
    saved.setScenario(new VnScenarioBuilder("music").dialogue("N", "One").end().build());
    saved.setSourceScriptName("missing.vns");
    saved.setMusic(new VnMusic("calm.ogg", true, 1f));
    VnSaveManager manager = new VnSaveManager(saves.toString());
    manager.save(saved, "slot");
    Engine engine = new Engine(ApplicationConfig.builder().build());
    LoadMenuScene menu = new LoadMenuScene(engine, manager, "missing.vns", new VnSettings(), audio);

    menu.loadSelected();

    assertEquals("calm.ogg", audio.playing);
  }

  private static void next(VnScene scene) {
    scene.advance();
    scene.advance();
  }

  private VnScene scene(VnScenario scenario) {
    VnScene scene = new VnScene(scenario);
    scene.setAudioFacade(audio);
    scene.setQuickSaveManager(new VnQuickSaveManager(new VnSaveManager(saves.toString())));
    scene.onEnter();
    return scene;
  }

  private static final class RecordingAudio implements AudioFacade {
    private String playing;
    private boolean looping;
    private float volume;
    private final List<String> sounds = new ArrayList<>();

    @Override public void playBgm(String trackId, boolean loop) { playing = trackId; looping = loop; }
    @Override public void playBgm(String trackId, boolean loop, float ownVolume) {
      playBgm(trackId, loop);
      volume = ownVolume;
    }
    @Override public void stopBgm() { playing = null; }
    @Override public void playSfx(String sfxId) { sounds.add(sfxId); }
  }
}
