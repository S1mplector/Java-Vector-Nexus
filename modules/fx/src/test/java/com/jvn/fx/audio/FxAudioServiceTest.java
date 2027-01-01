package com.jvn.fx.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.audio.AudioEvent;
import com.jvn.core.audio.AudioPlaybackStatus;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import javafx.scene.media.AudioSpectrumListener;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Exercise native player ownership without an audio device, a JavaFX display or a timing dependency. */
class FxAudioServiceTest {
  @TempDir Path root;
  private final List<Player> players = new ArrayList<>();
  private final List<AudioEvent.Type> events = new ArrayList<>();
  private String track;

  @BeforeEach
  void createTrack() throws Exception {
    track = Files.createFile(root.resolve("track.wav")).toString();
  }

  private Player open(String url) {
    Player player = new Player();
    players.add(player);
    return player;
  }

  @Test
  void closeCancelsPendingAndLateCommands() {
    ArrayDeque<Runnable> queue = new ArrayDeque<>();
    FxAudioService audio = new FxAudioService(queue::add, this::open);
    audio.addListener(event -> events.add(event.type()));
    audio.playBgm(track, true);
    audio.playSfx(track);
    audio.close();
    audio.close();
    audio.playVoice(track);
    while (!queue.isEmpty()) queue.remove().run();

    assertTrue(players.isEmpty());
    assertEquals(AudioPlaybackStatus.CLOSED, audio.snapshot().bgmStatus());
    assertEquals(List.of(AudioEvent.Type.STOPPED, AudioEvent.Type.CLOSED), events);
    audio.playBgm(track, false);
    assertTrue(queue.isEmpty());
  }

  @Test
  void closeFromLoadingListenerCannotResurrectTheTrack() {
    FxAudioService audio = new FxAudioService(Runnable::run, this::open);
    audio.addListener(event -> {
      if (event.type() == AudioEvent.Type.LOADING) audio.close();
    });
    audio.playBgm(track, true);
    assertTrue(players.isEmpty());
    assertEquals(AudioPlaybackStatus.CLOSED, audio.snapshot().bgmStatus());
  }

  @Test
  void failedAndCompletedClipsReleaseImmediatelyAndOnlyOnce() {
    FxAudioService audio = new FxAudioService(Runnable::run, this::open);
    audio.addListener(event -> events.add(event.type()));
    audio.playSfx(track);
    audio.playVoice(track);
    players.get(0).failed.run();
    players.get(0).ended.run();
    players.get(1).ended.run();
    players.get(1).failed.run();

    assertEquals(0, audio.snapshot().activeSfxCount());
    assertEquals(0, audio.snapshot().activeVoiceCount());
    assertEquals(List.of(AudioEvent.Type.STARTED, AudioEvent.Type.STARTED,
        AudioEvent.Type.ERROR, AudioEvent.Type.COMPLETED), events);
    audio.close();
    assertTrue(players.stream().allMatch(player -> player.disposals == 1));
  }

  @Test
  void replacedTrackCannotOverwriteTheNewSpectrumOrEndItsReplacement() {
    FxAudioService audio = new FxAudioService(Runnable::run, this::open);
    audio.playBgm(track, false);
    Player previous = players.getFirst();
    audio.playBgm(track, true);
    Player current = players.getLast();
    assertTrue(current.looping);
    assertNull(current.ended);
    current.publish(-10);
    previous.publish(-40);
    previous.ended.run();
    previous.failed.run();

    assertEquals(-10f, audio.getBgmSpectrumMagnitudes()[0]);
    assertEquals(AudioPlaybackStatus.PLAYING, audio.snapshot().bgmStatus());
    assertEquals(1, previous.disposals);
    assertEquals(0, current.disposals);
    current.failed.run();
    assertEquals(1, current.disposals);
    assertNull(audio.getBgmSpectrumMagnitudes());
    assertEquals(AudioPlaybackStatus.ERROR, audio.snapshot().bgmStatus());
  }

  @Test
  void pauseAndResumeAllPreserveMixAndReportTransportState() {
    FxAudioService audio = new FxAudioService(Runnable::run, this::open);
    audio.playBgm(track, true, 0.5f);
    audio.setMasterVolume(0.5f);
    audio.pauseAllAudio();
    assertEquals(AudioPlaybackStatus.PAUSED, audio.snapshot().bgmStatus());
    audio.setMuted(true);
    audio.resumeAllAudio();
    assertEquals(AudioPlaybackStatus.PLAYING, audio.snapshot().bgmStatus());
    assertEquals(0.0, players.getFirst().volume);
    audio.setMuted(false);
    assertEquals(0.175, players.getFirst().volume, 0.00001);
    audio.close();
  }

  @Test
  void oneShotMusicEndsWithoutHoldingItsPlayerOrSpectrum() {
    FxAudioService audio = new FxAudioService(Runnable::run, this::open);
    audio.playBgm(track, false);
    Player player = players.getFirst();
    player.publish(-12);
    player.ended.run();
    assertNull(audio.getBgmSpectrumMagnitudes());
    assertEquals(0L, audio.getBgmSpectrumUpdatedAtNanos());
    assertEquals(AudioPlaybackStatus.STOPPED, audio.snapshot().bgmStatus());
    audio.close();
    assertEquals(1, player.disposals);
  }

  @Test
  void exceptionsDuringSetupOrPlayDoNotLeaveClipsBehind() {
    FxAudioService audio = new FxAudioService(Runnable::run, url -> {
      Player player = open(url);
      player.failSetup = players.size() == 1;
      player.failStart = players.size() == 2;
      return player;
    });
    audio.playSfx(track);
    audio.playVoice(track);
    assertEquals(0, audio.snapshot().activeSfxCount());
    assertEquals(0, audio.snapshot().activeVoiceCount());
    assertTrue(players.stream().allMatch(player -> player.disposals == 1));
    assertFalse(audio.snapshot().lastError().isBlank());
  }

  @Test
  void burstsStayBoundedAndMissingFilesDoNotEvictPlayingClips() {
    FxAudioService audio = new FxAudioService(Runnable::run, this::open);
    for (int i = 0; i < 500; i++) {
      audio.playVoice(track);
      audio.playSfx(track);
    }
    audio.playVoice("unavailable-voice-64b98.wav");
    audio.playSfx("unavailable-effect-64b98.wav");
    assertEquals(8, audio.snapshot().activeVoiceCount());
    assertEquals(32, audio.snapshot().activeSfxCount());
    assertEquals(960, players.stream().filter(player -> player.disposals == 1).count());
    audio.close();
    assertTrue(players.stream().allMatch(player -> player.disposals == 1));
  }

  /** Keep the callbacks even after disposal to simulate callbacks already queued by the media thread. */
  private static final class Player implements FxAudioPlayer {
    private Runnable ended;
    private Runnable failed;
    private AudioSpectrumListener spectrum;
    private int disposals;
    private double volume;
    private boolean looping;
    private boolean failSetup;
    private boolean failStart;

    void publish(float value) { spectrum.spectrumDataUpdate(0, 0, new float[] {value}, null); }
    @Override public void play() { if (failStart) throw new IllegalStateException("start failed"); }
    @Override public void pause() {}
    @Override public void dispose() { disposals++; }
    @Override public void seek(double seconds) {}
    @Override public double position() { return 0; }
    @Override public double duration() { return 1; }
    @Override public void setVolume(double volume) {
      if (failSetup) throw new IllegalStateException("setup failed");
      this.volume = volume;
    }
    @Override public void setLooping() { looping = true; }
    @Override public void setOnPlaying(Runnable action) {}
    @Override public void setOnEndOfMedia(Runnable action) { ended = action; }
    @Override public void setOnFailure(Runnable action) { failed = action; }
    @Override public Throwable getError() { return new IllegalStateException("media error"); }
    @Override public void listen(AudioSpectrumListener listener) { spectrum = listener; }
  }
}
