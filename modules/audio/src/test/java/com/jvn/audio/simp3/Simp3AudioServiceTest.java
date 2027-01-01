package com.jvn.audio.simp3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.musicplayer.core.audio.AudioEngine;
import com.musicplayer.data.models.Song;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.media.AudioSpectrumListener;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class Simp3AudioServiceTest {
  private static final long LONG_FADE = 60_000;

  private boolean delayPlayback;
  private final List<SilentEngine> engines = new CopyOnWriteArrayList<>();
  private final Simp3AudioService audio = new Simp3AudioService(() -> {
    SilentEngine engine = new SilentEngine();
    engine.ready = !delayPlayback;
    engines.add(engine);
    return engine;
  });

  @BeforeEach
  void createTracks(@TempDir Path project) throws Exception {
    for (String name : List.of("one.mp3", "two.mp3", "three.mp3")) Files.writeString(project.resolve(name), "x");
    audio.setProjectRoot(project.toFile());
  }

  @AfterEach
  void close() {
    audio.close();
  }

  @Test
  void crossfadeWaitsForPlaybackAndHonorsTheMixWhileLoading() throws Exception {
    audio.setBgmVolume(0.5f);
    audio.playBgm("one.mp3", true);
    delayPlayback = true;
    audio.crossfadeBgm("two.mp3", 100, true, 0.6f);
    var incoming = engine("two.mp3");
    Thread.sleep(160);
    assertEquals(0.5, engine("one.mp3").volume, 1e-6);
    assertEquals(0, incoming.volume);
    audio.setBgmVolume(0.25f);
    assertEquals(0, incoming.volume);
    incoming.ready = true;
    await(() -> playing().equals(List.of("two.mp3")));
    assertEquals(0.15, incoming.volume, 1e-6);
  }

  @Test
  void musicCanFadeInFromSilenceWithoutRestarting() throws Exception {
    delayPlayback = true;
    audio.setBgmVolume(1f);
    audio.ensureBgmPlaying("one.mp3", true, 0.4f, 150);
    var incoming = engine("one.mp3");
    assertEquals(0, incoming.volume);
    audio.ensureBgmPlaying("one.mp3", true, 0.4f, 150);
    assertEquals(List.of("one.mp3"), playing());
    incoming.ready = true;
    await(() -> incoming.volume >= 0.4);
    assertEquals(0.4, incoming.volume, 1e-6);
  }

  @Test
  void startingTheStoryDuringTheTitleFadeKeepsTheReachedLevel() throws Exception {
    audio.setBgmVolume(1f);
    audio.crossfadeBgm("one.mp3", 1600, true);
    var piano = engine("one.mp3");
    await(() -> piano.volume > 0.015);
    delayPlayback = true;
    synchronized (audio) {
      double reached = piano.volume;
      audio.crossfadeBgm("two.mp3", 150, true);
      assertEquals(reached, piano.volume, 1e-6);
      assertEquals(0, engine("two.mp3").volume);
    }
    engine("two.mp3").ready = true;
    await(() -> playing().equals(List.of("two.mp3")));
  }

  @Test
  void aTrackStartedDuringACrossfadeIsTheOnlyOnePlaying() {
    audio.playBgm("one.mp3", true);
    audio.crossfadeBgm("two.mp3", LONG_FADE, true);

    audio.playBgm("three.mp3", true);

    assertEquals(List.of("three.mp3"), playing());
  }

  @Test
  void aSecondCrossfadeEndsWithOnlyItsOwnTrack() throws Exception {
    audio.playBgm("one.mp3", true);
    audio.crossfadeBgm("two.mp3", LONG_FADE, true);

    audio.crossfadeBgm("three.mp3", 50, true);

    await(() -> playing().equals(List.of("three.mp3")));
  }

  @Test
  void aMissingTrackLeavesARunningCrossfadeAlone() throws Exception {
    audio.playBgm("one.mp3", true);
    audio.crossfadeBgm("two.mp3", 200, true);

    audio.crossfadeBgm("missing.mp3", 200, true);

    await(() -> playing().equals(List.of("two.mp3")));
  }

  @Test
  void fadingOutDuringACrossfadeEndsInSilence() throws Exception {
    audio.playBgm("one.mp3", true);
    audio.crossfadeBgm("two.mp3", LONG_FADE, true);

    audio.fadeOutBgm(50);

    assertEquals(1, playing().size());
    await(() -> playing().isEmpty());
  }

  @Test
  void aTrackThatEndsDuringACrossfadeRepeatsItself() {
    audio.playBgm("one.mp3", true);
    audio.crossfadeBgm("two.mp3", LONG_FADE, true);

    engine("one.mp3").end();

    assertEquals(List.of("one.mp3", "two.mp3"), playing());
  }

  @Test
  void soundsStartedTogetherAllPlay() {
    // A real engine reports that it is playing only some time after play().
    audio.playSfx("one.mp3");
    audio.playSfx("two.mp3");

    assertEquals(List.of("one.mp3", "two.mp3"), playing());
  }

  @Test
  void aNewSoundKeepsPausedOnes() {
    audio.playSfx("one.mp3");
    audio.pauseAllAudio();
    audio.playSfx("two.mp3");
    audio.resumeAllAudio();

    assertTrue(playing().containsAll(List.of("one.mp3", "two.mp3")), playing().toString());
  }

  @Test
  void aTracksOwnVolumeIsMultipliedByThePlayersVolume() {
    audio.setBgmVolume(0.5f);
    audio.setSfxVolume(0.5f);
    audio.playBgm("one.mp3", true, 0.4f);
    audio.playSfx("two.mp3", 0.4f);
    audio.playSfx("three.mp3");

    assertEquals(0.2, engine("one.mp3").volume, 1e-6);
    assertEquals(0.2, engine("two.mp3").volume, 1e-6);
    assertEquals(0.5, engine("three.mp3").volume, 1e-6);
    assertEquals(0.5f, audio.getBgmVolume());

    audio.setBgmVolume(1f);
    audio.setSfxVolume(1f);
    engine("one.mp3").end();

    assertEquals(0.4, engine("one.mp3").volume, 1e-6);
    assertEquals(0.4, engine("two.mp3").volume, 1e-6);

    audio.playBgm("three.mp3", true);
    assertEquals(1.0, engines.get(0).volume, 1e-6);
  }

  @Test
  void musicStartedAfterAnInterruptedFadeHasFullVolume() throws Exception {
    audio.setBgmVolume(1f);
    audio.playBgm("one.mp3", true);
    audio.fadeOutBgm(200);
    await(() -> engine("one.mp3").volume < 0.9);

    audio.playBgm("two.mp3", true);

    assertEquals(List.of("two.mp3"), playing());
    assertEquals(1.0, engine("two.mp3").volume, 1e-6);
  }

  /** Loading a save asks for its music this way, and must not mistake a finished track for a playing one. */
  @Test
  void aTrackThatFinishedCanBeStartedAgain() {
    audio.playBgm("one.mp3", false);
    engine("one.mp3").end();

    audio.ensureBgmPlaying("one.mp3", false);

    assertEquals(List.of("one.mp3"), playing());
  }

  private SilentEngine engine(String track) {
    return engines.stream().filter(e -> e.started && track.equals(e.track)).findFirst().orElseThrow();
  }

  private List<String> playing() {
    return engines.stream().filter(e -> e.started).map(e -> e.track).toList();
  }

  private void await(BooleanSupplier condition) throws InterruptedException {
    for (int i = 0; i < 300 && !condition.getAsBoolean(); i++) Thread.sleep(10);
    assertTrue(condition.getAsBoolean(), () -> "still playing " + playing());
  }

  private static final class SilentEngine implements AudioEngine {
    volatile String track;
    volatile boolean started;
    volatile boolean ready;
    volatile double volume;
    private Runnable onEnded;

    void end() {
      started = false;
      if (onEnded != null) onEnded.run();
    }

    @Override public boolean loadSong(Song song) { track = song.getTitle(); started = false; return true; }
    @Override public void play() { started = track != null; }
    @Override public void pause() { started = false; }
    @Override public void stop() { started = false; }
    @Override public void seek(double seconds) {}
    @Override public void setVolume(double value) { volume = value; }
    @Override public double getVolume() { return volume; }
    @Override public double getCurrentTime() { return 0; }
    @Override public double getTotalTime() { return 0; }
    @Override public boolean isPlaying() { return started && ready; }
    @Override public void dispose() { started = false; }
    @Override public BooleanProperty playingProperty() { return new SimpleBooleanProperty(); }
    @Override public DoubleProperty currentTimeProperty() { return new SimpleDoubleProperty(); }
    @Override public DoubleProperty totalTimeProperty() { return new SimpleDoubleProperty(); }
    @Override public DoubleProperty volumeProperty() { return new SimpleDoubleProperty(); }
    @Override public ObjectProperty<Song> currentSongProperty() { return new SimpleObjectProperty<>(); }
    @Override public void setOnSongEnded(Runnable callback) { onEnded = callback; }
    @Override public void setOnError(Runnable callback) {}
    @Override public void setAudioSpectrumListener(AudioSpectrumListener listener) {}
    @Override public AudioSpectrumListener getAudioSpectrumListener() { return null; }
  }
}
