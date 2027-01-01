package com.jvn.fx.audio;

import com.jvn.core.assets.AudioAssetResolver;
import com.jvn.core.audio.AudioCapabilities;
import com.jvn.core.audio.AudioChannel;
import com.jvn.core.audio.AudioFacade;
import com.jvn.core.audio.AudioListener;
import com.jvn.core.audio.AudioMix;
import com.jvn.core.audio.AudioSnapshot;
import com.jvn.core.audio.AudioStateTracker;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.Transition;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.scene.media.AudioSpectrumListener;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.net.URL;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Plays audio with JavaFX media. Music tracks can fade into one another, and several sounds and voices can play
 * at once.
 *
 * <p>One player holds the current track and, during a crossfade, a second one the incoming track. Sounds and
 * voices each get a player of their own, up to {@link #MAX_SFX_PLAYERS} and {@link #MAX_VOICE_PLAYERS}; beyond
 * that the oldest one is stopped. What a player gets to hear is the product of the track's own volume, the
 * volume of its channel and the master volume, which are kept by {@link AudioStateTracker}.
 *
 * <p>The methods can be called from any thread. The work itself moves to the JavaFX thread, so a call from
 * elsewhere returns before anything is heard, and problems are reported to listeners and the log instead of the
 * caller. Methods with names ending in {@code Fx} are only called there.
 */
public class FxAudioService implements AudioFacade {
  /** Number of sounds that can play at once. */
  private static final int MAX_SFX_PLAYERS = 32;
  /** Number of voices that can play at once. */
  private static final int MAX_VOICE_PLAYERS = 8;
  private static final Logger log = LoggerFactory.getLogger(FxAudioService.class);

  /** The current track, or {@code null} while there is no music. */
  private MediaPlayer bgmPlayer;
  /** The incoming track during a crossfade, otherwise {@code null}. */
  private MediaPlayer crossfadePlayer;
  /** Drives a crossfade, or {@code null} if there is none. */
  private Transition bgmCrossfade;
  /** Drives a fade to silence, or {@code null} if there is none. */
  private Timeline bgmFadeTimeline;
  /** How far the crossfade is, from 0 to 1. */
  private double bgmCrossfadeProgress;
  /** The volume of the current track and of the one fading in, on top of the player's settings. */
  private double bgmTrackVolume = 1.0;
  private double crossfadeTrackVolume = 1.0;
  private final List<MediaPlayer> sfxPlayers = new ArrayList<>();
  private final List<MediaPlayer> voicePlayers = new ArrayList<>();
  /** The volume each sound or voice was started with, on top of the player's settings. */
  private final Map<MediaPlayer, Double> clipVolumes = new IdentityHashMap<>();
  private final AudioStateTracker state = new AudioStateTracker("javafx", AudioCapabilities.full(true));
  private volatile boolean closed;
  private File projectRoot;
  /**
   * The latest loudness of each frequency band, or {@code null} without music. A new array is stored each time,
   * so another thread can read it.
   */
  private volatile float[] latestBgmSpectrum;
  private volatile long latestBgmSpectrumUpdatedAtNanos;
  /** Keeps a copy of each spectrum that JavaFX reports, because JavaFX uses its own array again. */
  private final AudioSpectrumListener bgmSpectrumListener = (timestamp, duration, magnitudes, phases) -> {
    if (magnitudes == null || magnitudes.length == 0) return;
    float[] copy = new float[magnitudes.length];
    System.arraycopy(magnitudes, 0, copy, 0, magnitudes.length);
    latestBgmSpectrum = copy;
    latestBgmSpectrumUpdatedAtNanos = System.nanoTime();
  };

  @Override
  public void setProjectRoot(File root) {
    this.projectRoot = root;
  }

  /** Creates the service. Nothing plays yet. */
  public FxAudioService() {
  }

  @Override
  public void playBgm(String trackId, boolean loop) {
    playBgm(trackId, loop, 1f);
  }

  @Override
  public void playBgm(String trackId, boolean loop, float volume) {
    runOnFxThread(() -> playBgmFx(trackId, loop, AudioMix.clamp(volume)));
  }

  @Override
  public void ensureBgmPlaying(String trackId, boolean loop, float volume, long fadeInMs) {
    runOnFxThread(() -> AudioFacade.super.ensureBgmPlaying(trackId, loop, volume, fadeInMs));
  }

  @Override
  public void ensureBgmPlaying(String trackId, boolean loop) {
    runOnFxThread(() -> AudioFacade.super.ensureBgmPlaying(trackId, loop));
  }

  @Override
  public void stopBgm() {
    runOnFxThread(this::stopBgmFx);
  }

  @Override
  public void stopAllAudio() {
    runOnFxThread(() -> {
      stopBgmFx();
      stopPlayersFx(sfxPlayers);
      stopPlayersFx(voicePlayers);
    });
  }

  @Override
  public void playSfx(String sfxId) {
    playSfx(sfxId, 1f);
  }

  @Override
  public void playSfx(String sfxId, float volume) {
    runOnFxThread(() -> playClipFx(sfxId, AudioMix.clamp(volume), sfxPlayers, AudioChannel.SFX));
  }

  @Override
  public void playVoice(String voiceId) {
    playVoice(voiceId, 1f);
  }

  @Override
  public void playVoice(String voiceId, float volume) {
    runOnFxThread(() -> playClipFx(voiceId, AudioMix.clamp(volume), voicePlayers, AudioChannel.VOICE));
  }

  @Override
  public void stopSfx() {
    runOnFxThread(() -> stopPlayersFx(sfxPlayers));
  }

  @Override
  public void stopVoice() {
    runOnFxThread(() -> stopPlayersFx(voicePlayers));
  }

  @Override
  public void setBgmVolume(float volume) {
    state.mix().setBgmVolume(volume);
    state.mixChanged(AudioChannel.BGM);
    runOnFxThread(this::applyBgmVolumesFx);
  }

  @Override
  public void setSfxVolume(float volume) {
    state.mix().setSfxVolume(volume);
    state.mixChanged(AudioChannel.SFX);
    runOnFxThread(() -> applyVolumeFx(sfxPlayers, state.mix().effective(AudioChannel.SFX)));
  }

  @Override
  public void setVoiceVolume(float volume) {
    state.mix().setVoiceVolume(volume);
    state.mixChanged(AudioChannel.VOICE);
    runOnFxThread(() -> applyVolumeFx(voicePlayers, state.mix().effective(AudioChannel.VOICE)));
  }

  @Override
  public void setMasterVolume(float volume) {
    state.mix().setMasterVolume(volume);
    state.mixChanged(AudioChannel.MASTER);
    runOnFxThread(this::applyAllVolumesFx);
  }

  @Override
  public void setMuted(boolean muted) {
    state.mix().setMuted(muted);
    state.mixChanged(AudioChannel.MASTER);
    runOnFxThread(this::applyAllVolumesFx);
  }

  @Override public float getMasterVolume() { return state.mix().masterVolume(); }
  @Override public float getBgmVolume() { return state.mix().bgmVolume(); }
  @Override public float getSfxVolume() { return state.mix().sfxVolume(); }
  @Override public float getVoiceVolume() { return state.mix().voiceVolume(); }
  @Override public boolean isMuted() { return state.mix().muted(); }

  @Override
  public void pauseBgm() {
    runOnFxThread(() -> {
      try {
        if (bgmCrossfade != null) bgmCrossfade.pause();
        if (crossfadePlayer != null) crossfadePlayer.pause();
        if (bgmPlayer != null) bgmPlayer.pause();
        state.paused();
      } catch (Exception e) {
        log.debug("pauseBgm error", e);
      }
    });
  }

  @Override
  public void resumeBgm() {
    runOnFxThread(() -> {
      try {
        if (bgmPlayer != null || crossfadePlayer != null) {
          applyBgmVolumesFx();
          if (bgmPlayer != null) bgmPlayer.play();
          if (crossfadePlayer != null) crossfadePlayer.play();
          state.resumed();
        }
      } catch (Exception e) {
        log.debug("resumeBgm error", e);
      }
    });
  }

  @Override
  public void pauseAllAudio() {
    runOnFxThread(() -> {
      try {
        if (bgmCrossfade != null) bgmCrossfade.pause();
        if (crossfadePlayer != null) crossfadePlayer.pause();
        if (bgmPlayer != null) bgmPlayer.pause();
      } catch (Exception e) {
        log.debug("pauseAllAudio bgm error", e);
      }
      pausePlayersFx(sfxPlayers);
      pausePlayersFx(voicePlayers);
    });
  }

  @Override
  public void resumeAllAudio() {
    runOnFxThread(() -> {
      try {
        if (bgmPlayer != null || crossfadePlayer != null) {
          applyBgmVolumesFx();
          if (bgmPlayer != null) bgmPlayer.play();
          if (crossfadePlayer != null) crossfadePlayer.play();
        }
      } catch (Exception e) {
        log.debug("resumeAllAudio bgm error", e);
      }
      playPlayersFx(sfxPlayers);
      playPlayersFx(voicePlayers);
    });
  }

  @Override
  public void seekBgmSeconds(double seconds) {
    if (seconds < 0) return;
    runOnFxThread(() -> {
      try {
        if (bgmPlayer != null) bgmPlayer.seek(Duration.seconds(seconds));
      } catch (Exception e) {
        log.debug("seekBgmSeconds error", e);
      }
    });
  }

  @Override
  public void crossfadeBgm(String trackId, long ms, boolean loop) {
    crossfadeBgm(trackId, ms, loop, 1f);
  }

  @Override
  public void crossfadeBgm(String trackId, long ms, boolean loop, float volume) {
    runOnFxThread(() -> crossfadeBgmFx(trackId, ms, loop, AudioMix.clamp(volume)));
  }

  @Override
  public void fadeOutBgm(long ms) {
    runOnFxThread(() -> fadeOutBgmFx(ms));
  }

  /**
   * Plays a track in place of the current one. If it can't be loaded, the current track goes on.
   *
   * @param volume volume of this track from 0 to 1, on top of the player's settings
   */
  private void playBgmFx(String trackId, boolean loop, double volume) {
    cancelCrossfadeFx();
    cancelFadeOutFx();
    state.loading(trackId, loop);
    MediaPlayer next = createPlayer(trackId, loop, state.mix().effective(AudioChannel.BGM) * volume, true, AudioChannel.BGM);
    if (next == null) {
      applyBgmVolumesFx(); // a crossfade stopped halfway left the current track quieter
      return;
    }

    stopPlayer(bgmPlayer);
    bgmPlayer = next;
    bgmTrackVolume = volume;
    resetSpectrumData();
    next.play();
    state.started(AudioChannel.BGM, trackId);
  }

  /** Ends the music at once, including a running fade or crossfade. */
  private void stopBgmFx() {
    cancelCrossfadeFx();
    cancelFadeOutFx();
    stopPlayer(bgmPlayer);
    bgmPlayer = null;
    resetSpectrumData();
    state.stopped(AudioChannel.BGM, "");
  }

  /**
   * Plays a sound or voice once. If too many are playing, the oldest is stopped first.
   *
   * @param clipVolume volume of this sound from 0 to 1, on top of the player's settings
   * @param players the list for this kind of sound, to which the new player is added
   * @param channel whether this is a sound or a voice
   */
  private void playClipFx(String trackId, double clipVolume, List<MediaPlayer> players, AudioChannel channel) {
    cleanupStoppedPlayers(players);
    int limit = channel == AudioChannel.VOICE ? MAX_VOICE_PLAYERS : MAX_SFX_PLAYERS;
    while (players.size() >= limit) {
      stopPlayer(players.remove(0));
    }
    MediaPlayer player = createPlayer(trackId, false, state.mix().effective(channel) * clipVolume, false, channel);
    if (player == null) return;

    player.setOnEndOfMedia(() -> {
      stopPlayer(player);
      players.remove(player);
      state.completed(channel, trackId);
    });
    players.add(player);
    clipVolumes.put(player, clipVolume);
    player.play();
    state.started(channel, trackId);
  }

  /** Fades in from the current music or from silence once the new player is actually running. */
  private void crossfadeBgmFx(String trackId, long ms, boolean loop, double volume) {
    if (ms <= 0L) {
      playBgmFx(trackId, loop, volume);
      return;
    }
    state.loading(trackId, loop);
    MediaPlayer next = createPlayer(trackId, loop, 0.0, true, AudioChannel.BGM);
    if (next == null) return;

    settleCrossfadeFx();
    cancelFadeOutFx();
    crossfadePlayer = next;
    crossfadeTrackVolume = volume;
    bgmCrossfadeProgress = 0.0;
    bgmCrossfade = new Transition() {
      {
        setCycleDuration(Duration.millis(ms));
        setInterpolator(Interpolator.LINEAR);
      }
      @Override protected void interpolate(double progress) {
        if (crossfadePlayer != next) return;
        bgmCrossfadeProgress = progress;
        applyBgmVolumesFx();
      }
    };
    bgmCrossfade.setOnFinished(event -> {
      if (crossfadePlayer != next) return;
      stopPlayer(bgmPlayer);
      bgmPlayer = next;
      bgmTrackVolume = crossfadeTrackVolume;
      crossfadePlayer = null;
      bgmCrossfade = null;
      applyBgmVolumesFx();
      state.started(AudioChannel.BGM, trackId);
    });
    next.setOnPlaying(() -> {
      if (next == crossfadePlayer) bgmCrossfade.play();
    });
    next.play();
  }

  /**
   * Creates a player that is ready to start.
   *
   * @param spectrum whether to measure frequencies, which is only done for music
   * @return {@code null} if the file is missing or JavaFX can't open it; this is logged and reported to
   *     listeners
   */
  private MediaPlayer createPlayer(String trackId, boolean loop, double volume, boolean spectrum, AudioChannel channel) {
    String channelName = channel.name().toLowerCase(Locale.ROOT);
    String urlStr = resolveMediaUrl(trackId);
    if (urlStr == null) {
      log.warn("{} media not found for trackId={}", channelName, trackId);
      state.error(channel, trackId, "Audio asset not found");
      return null;
    }

    try {
      MediaPlayer player = new MediaPlayer(new Media(urlStr));
      if (loop) player.setCycleCount(MediaPlayer.INDEFINITE);
      player.setVolume(volume);
      player.setOnError(() -> {
        log.warn("{} playback error for trackId={}: {}", channelName, trackId, player.getError());
        if (player == crossfadePlayer) {
          cancelCrossfadeFx();
          applyBgmVolumesFx();
        }
        state.error(channel, trackId, String.valueOf(player.getError()));
      });
      if (spectrum) configureSpectrumListener(player);
      return player;
    } catch (Exception e) {
      log.warn("Failed to create {} player for trackId={}", channelName, trackId, e);
      state.error(channel, trackId, e.getMessage());
      return null;
    }
  }

  /**
   * Lowers the music to silence and then stops it. It stops at once if the duration is zero or less.
   */
  private void fadeOutBgmFx(long ms) {
    settleCrossfadeFx();
    cancelFadeOutFx();
    if (bgmPlayer == null || ms <= 0L) {
      stopBgmFx();
      return;
    }
    final MediaPlayer player = bgmPlayer;
    final long start = System.nanoTime();
    final long duration = Math.max(1L, ms);
    final double initial = player.getVolume();
    Timeline timeline = new Timeline(new KeyFrame(Duration.millis(16), event -> {
      double progress = Math.min(1.0, (System.nanoTime() - start) / 1_000_000.0 / duration);
      safeSetVolume(player, initial * AudioMix.fadeGain(1.0 - progress));
      if (progress >= 1.0 && bgmFadeTimeline != null) stopBgmFx();
    }));
    timeline.setCycleCount(Timeline.INDEFINITE);
    bgmFadeTimeline = timeline;
    timeline.play();
  }

  /**
   * Ends a fade to silence without stopping the music. The volume stays where it was; callers set it again or
   * stop the track.
   */
  private void cancelFadeOutFx() {
    if (bgmFadeTimeline != null) {
      bgmFadeTimeline.stop();
      bgmFadeTimeline = null;
    }
  }

  /** A second fade continues from the gain already reached, even during the initial fade from silence. */
  private void settleCrossfadeFx() {
    if (crossfadePlayer == null) return;
    double incoming = crossfadeTrackVolume * AudioMix.fadeGain(bgmCrossfadeProgress);
    double outgoing = bgmTrackVolume * AudioMix.fadeGain(1.0 - bgmCrossfadeProgress);
    if (bgmPlayer == null || incoming >= outgoing) {
      stopPlayer(bgmPlayer);
      bgmPlayer = crossfadePlayer;
      bgmTrackVolume = incoming;
      crossfadePlayer = null;
    } else {
      bgmTrackVolume = outgoing;
    }
    cancelCrossfadeFx();
  }

  /**
   * Ends a crossfade by dropping the incoming track. The volume of the current track stays where it was until
   * it is set again.
   */
  private void cancelCrossfadeFx() {
    if (bgmCrossfade != null) {
      bgmCrossfade.stop();
      bgmCrossfade = null;
    }
    if (crossfadePlayer != null) {
      stopPlayer(crossfadePlayer);
      crossfadePlayer = null;
    }
    bgmCrossfadeProgress = 0.0;
  }

  /** Stops and releases all players of a list and empties it. */
  private void stopPlayersFx(List<MediaPlayer> players) {
    for (MediaPlayer player : new ArrayList<>(players)) {
      stopPlayer(player);
    }
    players.clear();
  }

  /** Pauses all players of a list. A failure of one doesn't keep the others from being paused. */
  private void pausePlayersFx(List<MediaPlayer> players) {
    for (MediaPlayer player : new ArrayList<>(players)) {
      try {
        player.pause();
      } catch (Exception e) {
        log.debug("pausePlayers error", e);
      }
    }
  }

  /** Continues all players of a list. A failure of one doesn't affect the others. */
  private void playPlayersFx(List<MediaPlayer> players) {
    for (MediaPlayer player : new ArrayList<>(players)) {
      try {
        player.play();
      } catch (Exception e) {
        log.debug("playPlayers error", e);
      }
    }
  }

  /** Removes players that have stopped without reaching the end, for example after an error. */
  private void cleanupStoppedPlayers(List<MediaPlayer> players) {
    Iterator<MediaPlayer> it = players.iterator();
    while (it.hasNext()) {
      MediaPlayer player = it.next();
      MediaPlayer.Status status;
      try {
        status = player.getStatus();
      } catch (Exception e) {
        stopPlayer(player);
        it.remove();
        continue;
      }
      if (status == MediaPlayer.Status.STOPPED
          || status == MediaPlayer.Status.DISPOSED
          || status == MediaPlayer.Status.HALTED) {
        stopPlayer(player);
        it.remove();
      }
    }
  }

  /** Applies the volume settings to the music, including both tracks of a crossfade. */
  private void applyBgmVolumesFx() {
    double target = state.mix().effective(AudioChannel.BGM);
    if (crossfadePlayer != null && bgmCrossfade != null) {
      safeSetVolume(bgmPlayer, target * bgmTrackVolume * AudioMix.fadeGain(1.0 - bgmCrossfadeProgress));
      safeSetVolume(crossfadePlayer, target * crossfadeTrackVolume * AudioMix.fadeGain(bgmCrossfadeProgress));
      return;
    }
    safeSetVolume(bgmPlayer, target * bgmTrackVolume);
  }

  /** Applies the volume settings to everything that is playing. */
  private void applyAllVolumesFx() {
    applyBgmVolumesFx();
    applyVolumeFx(sfxPlayers, state.mix().effective(AudioChannel.SFX));
    applyVolumeFx(voicePlayers, state.mix().effective(AudioChannel.VOICE));
  }

  /** Applies the volume of a channel to its players, each multiplied by the volume it was started with. */
  private void applyVolumeFx(List<MediaPlayer> players, double volume) {
    for (MediaPlayer player : new ArrayList<>(players)) {
      safeSetVolume(player, volume * clipVolumes.getOrDefault(player, 1.0));
    }
  }

  /**
   * Stops a player and releases it. {@code null} is ignored, and errors are only logged, because the player
   * isn't used again anyway.
   */
  private void stopPlayer(MediaPlayer player) {
    if (player == null) return;
    clipVolumes.remove(player);
    try {
      player.stop();
    } catch (Exception e) {
      log.debug("stopPlayer error", e);
    }
    try {
      player.dispose();
    } catch (Exception e) {
      log.debug("disposePlayer error", e);
    }
  }

  /** Sets a player's volume. {@code null} is ignored, and an error is only logged. */
  private void safeSetVolume(MediaPlayer player, double volume) {
    if (player == null) return;
    try {
      player.setVolume(volume);
    } catch (Exception e) {
      log.debug("setVolume error", e);
    }
  }

  /**
   * Finds an audio file in the project or, if it isn't there, in the program's own resources.
   *
   * @return a URL for JavaFX, or {@code null} if there is no such file
   */
  private String resolveMediaUrl(String id) {
    try {
      File file = AudioAssetResolver.resolveFile(projectRoot, id);
      if (file != null) return file.toURI().toString();

      ClassLoader loader = Thread.currentThread().getContextClassLoader();
      if (loader == null) loader = getClass().getClassLoader();
      URL url = AudioAssetResolver.resolveClasspathUrl(loader, id);
      return url == null ? null : url.toExternalForm();
    } catch (Exception e) {
      log.warn("resolveMediaUrl error for id={}", id, e);
      return null;
    }
  }

  /** Forgets the last spectrum, so that a display of it doesn't stand still after the music ended. */
  private void resetSpectrumData() {
    latestBgmSpectrum = null;
    latestBgmSpectrumUpdatedAtNanos = 0L;
  }

  /**
   * Runs the action now if this is the JavaFX thread and otherwise later on it. If JavaFX isn't running, the
   * action runs on the calling thread.
   */
  private void runOnFxThread(Runnable action) {
    if (action == null) return;
    try {
      if (Platform.isFxApplicationThread()) {
        action.run();
      } else {
        Platform.runLater(action);
      }
    } catch (IllegalStateException ignored) {
            // reason: JavaFX state race on shutdown; not actionable at call site
      action.run();
    }
  }

  @Override public String backendId() { return state.backendId(); }
  @Override public AudioCapabilities capabilities() { return state.capabilities(); }

  @Override
  public AudioSnapshot snapshot() {
    double position = 0.0;
    double duration = 0.0;
    try {
      if (bgmPlayer != null) {
        position = bgmPlayer.getCurrentTime().toSeconds();
        duration = bgmPlayer.getTotalDuration().toSeconds();
      }
    } catch (Exception ignored) {
      // Snapshot collection is best-effort during asynchronous disposal.
    }
    return state.snapshot(position, duration, sfxPlayers.size(), voicePlayers.size());
  }

  @Override public void addListener(AudioListener listener) { state.addListener(listener); }
  @Override public void removeListener(AudioListener listener) { state.removeListener(listener); }

  @Override
  public void close() {
    if (closed) return;
    closed = true;
    runOnFxThread(() -> {
      stopBgmFx();
      stopPlayersFx(sfxPlayers);
      stopPlayersFx(voicePlayers);
      state.closed();
    });
  }

  @Override
  public float[] getBgmSpectrumMagnitudes() {
    float[] data = latestBgmSpectrum;
    if (data == null || data.length == 0) return null;
    return data.clone();
  }

  @Override
  public boolean supportsBgmSpectrum() {
    return true;
  }

  @Override
  public long getBgmSpectrumUpdatedAtNanos() {
    return latestBgmSpectrumUpdatedAtNanos;
  }

  /**
   * Makes a player report 64 frequency bands about 30 times per second. Sounds below 60 decibels under full
   * volume count as silence.
   */
  private void configureSpectrumListener(MediaPlayer player) {
    if (player == null) return;
    try {
      player.setAudioSpectrumNumBands(64);
      player.setAudioSpectrumInterval(0.033);
      player.setAudioSpectrumThreshold(-60);
      player.setAudioSpectrumListener(bgmSpectrumListener);
    } catch (Exception e) {
      log.debug("configureSpectrumListener error", e);
    }
  }
}
