package com.jvn.audio.simp3;

import com.jvn.core.assets.AudioAssetResolver;
import com.jvn.core.audio.AudioCapabilities;
import com.jvn.core.audio.AudioChannel;
import com.jvn.core.audio.AudioFacade;
import com.jvn.core.audio.AudioListener;
import com.jvn.core.audio.AudioMix;
import com.jvn.core.audio.AudioSnapshot;
import com.jvn.core.audio.AudioStateTracker;
import com.musicplayer.core.audio.AudioEngine;
import com.musicplayer.core.audio.HybridAudioEngine;
import com.musicplayer.data.models.Song;
import javafx.scene.media.AudioSpectrumListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Plays music, sounds and voices with the SiMP3 player that is included in this module.
 *
 * <p>Music uses one engine, and a second one during a crossfade to another track. Each sound and voice gets an
 * engine of its own, up to {@value #MAX_SFX_ENGINES} sounds and {@value #MAX_VOICE_ENGINES} voices; the oldest
 * one is stopped to make room. The engines need real files, so audio inside a jar is first copied to a
 * temporary file, which is reused and deleted when the service closes.
 *
 * <p>Opening a file can take a while and blocks the caller. The game therefore wraps this service in an
 * {@link AsyncAudioService}; the editor's story preview uses it directly. Problems with a track are reported to
 * listeners and the log instead of being thrown.
 */
public class Simp3AudioService implements AudioFacade {
  private static final Logger log = LoggerFactory.getLogger(Simp3AudioService.class);
  /** Most sounds that play at once. */
  private static final int MAX_SFX_ENGINES = 32;
  /** Most voices that play at once. */
  private static final int MAX_VOICE_ENGINES = 8;

  /** Engine of the current music. {@code null} after closing. */
  private AudioEngine bgmEngine;
  /** Engine of the track that a crossfade is moving to, or {@code null}. */
  private AudioEngine crossEngine;
  private final AudioStateTracker state = new AudioStateTracker("simp3-hybrid", AudioCapabilities.full(true));
  private ScheduledFuture<?> crossfadeTask;
  private BgmTrack bgmTrack = null;
  private BgmTrack crossTrack = null;
  private final Map<String, File> extractedAudioCache = new HashMap<>();
  private volatile float[] latestBgmSpectrum;
  private volatile long latestBgmSpectrumUpdatedAtNanos;
  /** Keeps a copy of the latest frequencies of the music, for displays that move with it. */
  private final AudioSpectrumListener bgmSpectrumListener = (timestamp, duration, magnitudes, phases) -> {
    if (magnitudes == null || magnitudes.length == 0) return;
    float[] copy = new float[magnitudes.length];
    System.arraycopy(magnitudes, 0, copy, 0, magnitudes.length);
    latestBgmSpectrum = copy;
    latestBgmSpectrumUpdatedAtNanos = System.nanoTime();
  };
  private File projectRoot;
  /** Whether {@link #close()} was called. Nothing can be played afterwards. */
  private volatile boolean closed;
  /** How far the running fade is, from 0 to 1. */
  private double crossfadeProgress;
  /** How loud the current track was when it started fading, from 0 to 1. Below 1 after an interrupted fade. */
  private double fadeStartLevel = 1.0;

  private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
    Thread t = new Thread(r, "simp3-audio-fader");
    t.setDaemon(true);
    return t;
  });

  private final List<AudioEngine> sfxEngines = new ArrayList<>();
  private final List<AudioEngine> voiceEngines = new ArrayList<>();
  /** The volume each sound was started with, on top of the player's settings. */
  private final Map<AudioEngine, Double> clipVolumes = new IdentityHashMap<>();

  private final Supplier<AudioEngine> engines;

  /** Creates a service that plays through {@link HybridAudioEngine}. It is ready at once. */
  public Simp3AudioService() {
    this(HybridAudioEngine::new);
  }

  /** Lets tests play through engines that make no sound. */
  Simp3AudioService(Supplier<AudioEngine> engines) {
    this.engines = engines;
    this.bgmEngine = newEngine();
    attachBgmSpectrumListener(this.bgmEngine);
    this.bgmEngine.setVolume(state.mix().effective(AudioChannel.BGM));
  }

  @Override
  public synchronized void setProjectRoot(File root) {
    this.projectRoot = root;
  }

  @Override
  public void playBgm(String trackId, boolean loop) {
    playBgm(trackId, loop, 1f);
  }

  @Override
  public synchronized void playBgm(String trackId, boolean loop, float volume) {
    try {
      ensureOpen();
      state.loading(trackId, loop);
      File audioFile = resolveToFile(trackId);
      if (audioFile == null || !audioFile.exists()) {
        log.warn("BGM file not found for trackId={}", trackId);
        state.error(AudioChannel.BGM, trackId, "Audio asset not found");
        return;
      }
      settleFadeLocked();
      AudioEngine engine = ensureBgmEngine();
      BgmTrack track = new BgmTrack(trackId, audioFile.getAbsolutePath(), loop, AudioMix.clamp(volume));
      if (!engine.loadSong(toSong(track))) {
        log.warn("Failed to load BGM trackId={} file={}", trackId, audioFile.getAbsolutePath());
        state.error(AudioChannel.BGM, trackId, "Backend could not load audio asset");
        return;
      }

      this.bgmTrack = track;
      this.fadeStartLevel = 1.0;
      engine.setOnSongEnded(createLoopCallback(engine, track));
      applyBgmVolumes();
      engine.play();
      state.started(AudioChannel.BGM, trackId);
    } catch (Exception e) {
      log.error("Error playing BGM {}", trackId, e);
      state.error(AudioChannel.BGM, trackId, e.getMessage());
    }
  }

  @Override
  public synchronized void stopBgm() {
    try {
      settleFadeLocked();
      fadeStartLevel = 1.0;
      safeStop(bgmEngine);
      bgmEngine = newEngine();
      attachBgmSpectrumListener(bgmEngine);
      bgmEngine.setVolume(state.mix().effective(AudioChannel.BGM));
      bgmTrack = null;
      latestBgmSpectrum = null;
      latestBgmSpectrumUpdatedAtNanos = 0L;
      state.stopped(AudioChannel.BGM, "");
    } catch (Exception e) {
      log.debug("stopBgm error", e);
    }
  }

  @Override
  public void playSfx(String sfxId) {
    playSfx(sfxId, 1f);
  }

  @Override
  public synchronized void playSfx(String sfxId, float volume) {
    playClip(sfxId, AudioMix.clamp(volume), sfxEngines, AudioChannel.SFX, MAX_SFX_ENGINES);
  }

  @Override
  public void playVoice(String voiceId) {
    playVoice(voiceId, 1f);
  }

  @Override
  public synchronized void playVoice(String voiceId, float volume) {
    playClip(voiceId, AudioMix.clamp(volume), voiceEngines, AudioChannel.VOICE, MAX_VOICE_ENGINES);
  }

  @Override
  public synchronized void stopSfx() {
    stopEngines(sfxEngines);
  }

  @Override
  public synchronized void stopVoice() {
    stopEngines(voiceEngines);
  }

  @Override
  public synchronized void stopAllAudio() {
    stopSfx();
    stopVoice();
    stopBgm();
  }

  @Override
  public synchronized void setBgmVolume(float volume) {
    state.mix().setBgmVolume(volume);
    state.mixChanged(AudioChannel.BGM);
    applyBgmVolumes();
  }

  @Override
  public synchronized void setSfxVolume(float volume) {
    state.mix().setSfxVolume(volume);
    state.mixChanged(AudioChannel.SFX);
    applyVolume(sfxEngines, state.mix().effective(AudioChannel.SFX));
  }

  @Override
  public synchronized void setVoiceVolume(float volume) {
    state.mix().setVoiceVolume(volume);
    state.mixChanged(AudioChannel.VOICE);
    applyVolume(voiceEngines, state.mix().effective(AudioChannel.VOICE));
  }

  @Override
  public synchronized void setMasterVolume(float volume) {
    state.mix().setMasterVolume(volume);
    state.mixChanged(AudioChannel.MASTER);
    applyAllVolumes();
  }

  @Override
  public synchronized void setMuted(boolean muted) {
    state.mix().setMuted(muted);
    state.mixChanged(AudioChannel.MASTER);
    applyAllVolumes();
  }

  @Override public float getMasterVolume() { return state.mix().masterVolume(); }
  @Override public float getBgmVolume() { return state.mix().bgmVolume(); }
  @Override public float getSfxVolume() { return state.mix().sfxVolume(); }
  @Override public float getVoiceVolume() { return state.mix().voiceVolume(); }
  @Override public boolean isMuted() { return state.mix().muted(); }

  @Override
  public synchronized void pauseBgm() {
    // Only one track can be resumed, so a crossfade ends here.
    if (crossEngine != null) {
      settleFadeLocked();
      fadeStartLevel = 1.0;
      applyBgmVolumes();
    }
    if (bgmEngine != null) bgmEngine.pause();
    state.paused();
  }

  @Override
  public synchronized void resumeBgm() {
    if (bgmEngine != null) {
      applyBgmVolumes();
      bgmEngine.play();
      state.resumed();
    }
  }

  @Override
  public synchronized void pauseAllAudio() {
    pauseBgm();
    for (AudioEngine engine : new ArrayList<>(sfxEngines)) {
      try {
        engine.pause();
      } catch (Exception ignored) {
        // reason: audio backend operation is non-critical; failure is recoverable
        log.trace("pauseAllAudio: sfx engine pause failed: {}", ignored.toString());
      }
    }
    for (AudioEngine engine : new ArrayList<>(voiceEngines)) {
      try {
        engine.pause();
      } catch (Exception ignored) {
        // reason: audio backend operation is non-critical; failure is recoverable
        log.trace("pauseAllAudio: voice engine pause failed: {}", ignored.toString());
      }
    }
  }

  @Override
  public synchronized void resumeAllAudio() {
    resumeBgm();
    for (AudioEngine engine : new ArrayList<>(sfxEngines)) {
      try {
        engine.play();
      } catch (Exception ignored) {
        // reason: audio backend operation is non-critical; failure is recoverable
        log.trace("resumeAllAudio: sfx engine play failed: {}", ignored.toString());
      }
    }
    for (AudioEngine engine : new ArrayList<>(voiceEngines)) {
      try {
        engine.play();
      } catch (Exception ignored) {
        // reason: audio backend operation is non-critical; failure is recoverable
        log.trace("resumeAllAudio: voice engine play failed: {}", ignored.toString());
      }
    }
  }

  @Override
  public synchronized void seekBgmSeconds(double seconds) {
    if (bgmEngine != null) bgmEngine.seek(Math.max(0.0, seconds));
  }

  @Override
  public void crossfadeBgm(String trackId, long ms, boolean loop) {
    crossfadeBgm(trackId, ms, loop, 1f);
  }

  @Override
  public synchronized void crossfadeBgm(String trackId, long ms, boolean loop, float volume) {
    try {
      ensureOpen();
      state.loading(trackId, loop);
      File audioFile = resolveToFile(trackId);
      if (audioFile == null || !audioFile.exists()) {
        log.warn("Crossfade target BGM file not found for trackId={}", trackId);
        state.error(AudioChannel.BGM, trackId, "Audio asset not found");
        return;
      }

      AudioEngine next = newEngine();
      attachBgmSpectrumListener(next);
      BgmTrack nextTrack = new BgmTrack(trackId, audioFile.getAbsolutePath(), loop, AudioMix.clamp(volume));
      if (!next.loadSong(toSong(nextTrack))) {
        log.warn("Crossfade failed to load target trackId={} file={}", trackId, audioFile.getAbsolutePath());
        state.error(AudioChannel.BGM, trackId, "Backend could not load audio asset");
        safeStop(next);
        return;
      }

      settleFadeLocked();
      this.crossEngine = next;
      this.crossTrack = nextTrack;
      next.setOnSongEnded(createLoopCallback(next, nextTrack));
      if (ms <= 0) {
        finishCrossfadeLocked();
        next.play();
        return;
      }
      applyBgmVolumes();
      next.play();

      startFadeLocked(ms, trackId, this::finishCrossfadeLocked);
    } catch (Exception e) {
      log.warn("crossfadeBgm error for trackId={}", trackId, e);
      state.error(AudioChannel.BGM, trackId, e.getMessage());
    }
  }

  @Override
  public synchronized void fadeOutBgm(long ms) {
    if (bgmEngine == null || ms <= 0L) {
      stopBgm();
      return;
    }
    settleFadeLocked();
    startFadeLocked(ms, bgmTrack == null ? "" : bgmTrack.id, this::stopBgm);
  }

  /** Moves {@link #crossfadeProgress} from 0 to 1, then runs {@code onFinished}. Everything runs under this lock. */
  private void startFadeLocked(long durationMs, String trackId, Runnable onFinished) {
    final long requested = System.nanoTime();
    class FadeTick implements Runnable {
      ScheduledFuture<?> task;
      private long start = crossEngine == null ? requested : 0L;

      @Override public void run() {
        synchronized (Simp3AudioService.this) {
          if (task != crossfadeTask) return; // replaced while this tick was waiting
          try {
            long now = System.nanoTime();
            if (start == 0L) {
              // play() may just queue decoding. Keep the old track steady until the new one starts.
              if (!crossEngine.isPlaying()) {
                if (now - requested >= TimeUnit.SECONDS.toNanos(10)) {
                  cancelFadeTaskLocked();
                  safeStop(crossEngine);
                  crossEngine = null;
                  crossTrack = null;
                  state.error(AudioChannel.BGM, trackId, "Playback did not start");
                }
                return;
              }
              start = now;
            }
            crossfadeProgress = Math.min(1.0, (now - start) / 1_000_000.0 / durationMs);
            applyBgmVolumes();
            if (crossfadeProgress >= 1.0) onFinished.run();
          } catch (RuntimeException error) {
            log.warn("Music fade failed for trackId={}", trackId, error);
            state.error(AudioChannel.BGM, trackId, error.getMessage());
            settleFadeLocked();
          }
        }
      }
    }
    FadeTick tick = new FadeTick();
    tick.task = scheduler.scheduleAtFixedRate(tick, 0, 10, TimeUnit.MILLISECONDS);
    crossfadeTask = tick.task;
  }

  /** Makes the new track the current one after a crossfade and stops the old one. */
  private void finishCrossfadeLocked() {
    cancelFadeTaskLocked();
    safeStop(bgmEngine);
    bgmEngine = crossEngine;
    bgmTrack = crossTrack;
    crossEngine = null;
    crossTrack = null;
    fadeStartLevel = 1.0;
    applyBgmVolumes();
    state.started(AudioChannel.BGM, bgmTrack.id);
  }

  /**
   * Ends a running fade so that only {@link #bgmEngine} is left. Of the two tracks of a crossfade, the louder one
   * stays, at the volume it had reached.
   */
  private void settleFadeLocked() {
    if (crossfadeTask == null) return;
    double incoming = AudioMix.fadeGain(crossfadeProgress);
    double outgoing = fadeStartLevel * AudioMix.fadeGain(1.0 - crossfadeProgress);
    cancelFadeTaskLocked();
    if (crossEngine != null && (bgmTrack == null || incoming * crossTrack.volume >= outgoing * bgmTrack.volume)) {
      safeStop(bgmEngine);
      bgmEngine = crossEngine;
      bgmTrack = crossTrack;
      fadeStartLevel = incoming;
    } else {
      safeStop(crossEngine);
      fadeStartLevel = outgoing;
    }
    crossEngine = null;
    crossTrack = null;
  }

  /** Returns the engine for music and creates it if there is none. */
  private AudioEngine ensureBgmEngine() {
    if (bgmEngine == null) {
      bgmEngine = newEngine();
      attachBgmSpectrumListener(bgmEngine);
      bgmEngine.setVolume(state.mix().effective(AudioChannel.BGM));
    }
    return bgmEngine;
  }

  /** Creates an engine that isn't playing. Release it with {@link #safeStop}. */
  private AudioEngine newEngine() {
    return engines.get();
  }

  /**
   * Plays a sound or voice from the start. It is removed by itself at its end. If the file is missing or can't
   * be played, listeners get an error and nothing else happens.
   *
   * @param clipVolume volume of this clip from 0 to 1, on top of the player's settings
   * @param engines clips of the same kind that are playing; the new one is added
   * @param limit how many of them may play at once
   */
  private void playClip(String trackId, double clipVolume, List<AudioEngine> engines, AudioChannel channel, int limit) {
    String channelName = channel.name().toLowerCase(Locale.ROOT);
    try {
      ensureOpen();
      File audioFile = resolveToFile(trackId);
      if (audioFile == null || !audioFile.exists()) {
        log.warn("{} file not found for trackId={}", channelName, trackId);
        state.error(channel, trackId, "Audio asset not found");
        return;
      }

      AudioEngine engine = newEngine();
      Song song = toSong(new BgmTrack(trackId, audioFile.getAbsolutePath(), false, clipVolume));
      if (!engine.loadSong(song)) {
        log.warn("Failed to load {} trackId={} file={}", channelName, trackId, audioFile.getAbsolutePath());
        state.error(channel, trackId, "Backend could not load audio asset");
        safeStop(engine);
        return;
      }

      // Sounds remove themselves when they end or fail. isPlaying() can't tell: it is false for one that is
      // still starting or is paused.
      while (engines.size() >= limit) {
        safeStop(engines.remove(0));
      }
      clipVolumes.put(engine, clipVolume);
      engine.setVolume(state.mix().effective(channel) * clipVolume);
      engine.setOnSongEnded(() -> {
        removeClip(engine, engines);
        state.completed(channel, trackId);
      });
      engine.setOnError(() -> {
        removeClip(engine, engines);
        state.error(channel, trackId, "Playback failed");
      });
      engines.add(engine);
      engine.play();
      state.started(channel, trackId);
    } catch (Exception e) {
      log.debug("play{} error for trackId={}", channelName, trackId, e);
      state.error(channel, trackId, e.getMessage());
    }
  }

  /** Stops a clip that ended or failed and forgets it. */
  private void removeClip(AudioEngine engine, List<AudioEngine> engines) {
    safeStop(engine);
    synchronized (this) {
      engines.remove(engine);
      clipVolumes.remove(engine);
    }
  }

  /** Lets an engine report its frequencies to this service. If the engine can't do that, music still plays. */
  private void attachBgmSpectrumListener(AudioEngine engine) {
    if (engine == null) return;
    try {
      engine.setAudioSpectrumListener(bgmSpectrumListener);
    } catch (Exception ignored) {
      // reason: audio backend operation is non-critical; failure is recoverable
      log.trace("attachBgmSpectrumListener: setAudioSpectrumListener failed: {}", ignored.toString());
    }
  }

  /**
   * Describes a track in the form that the engines expect. The fields for a music library, such as the artist,
   * stay empty.
   */
  private Song toSong(BgmTrack track) {
    return new Song(
        0L,
        track.id,
        null,
        null,
        null,
        0L,
        track.absolutePath,
        0,
        0
    );
  }

  /**
   * Creates what runs when a music track ends. A looping track is loaded and started again, and any other is
   * reported as completed unless a crossfade is running. Nothing happens if the track was stopped or replaced
   * meanwhile.
   */
  private Runnable createLoopCallback(AudioEngine engine, BgmTrack track) {
    return () -> {
      synchronized (this) {
        if (track != bgmTrack && track != crossTrack) return; // stopped or replaced meanwhile
        if (!track.loop) {
          if (track == bgmTrack && crossEngine == null) state.completed(AudioChannel.BGM, track.id);
          return;
        }
      }
      try {
        if (engine.loadSong(toSong(track))) {
          synchronized (this) {
            applyBgmVolumes();
          }
          engine.play();
        } else {
          log.warn("Loop reload failed for trackId={} file={}", track.id, track.absolutePath);
        }
      } catch (Exception e) {
        log.warn("Loop reload threw for trackId={} file={}", track.id, track.absolutePath, e);
      }
    };
  }

  /**
   * Stops moving the volumes and sets the progress back to 0. The engines keep the volume they have until
   * {@link #applyBgmVolumes()} is called.
   */
  private void cancelFadeTaskLocked() {
    if (crossfadeTask != null) {
      crossfadeTask.cancel(false);
      crossfadeTask = null;
    }
    crossfadeProgress = 0.0;
  }

  /** Stops all clips of a list and empties it. */
  private void stopEngines(List<AudioEngine> engines) {
    for (AudioEngine engine : new ArrayList<>(engines)) {
      safeStop(engine);
      clipVolumes.remove(engine);
    }
    engines.clear();
  }

  /**
   * Sets the volume of all clips of a list. Each clip's own volume is multiplied with it. A clip whose engine
   * fails is stopped and removed.
   */
  private void applyVolume(List<AudioEngine> engines, double volume) {
    for (AudioEngine engine : new ArrayList<>(engines)) {
      try {
        engine.setVolume(volume * clipVolumes.getOrDefault(engine, 1.0));
      } catch (Exception e) {
        safeStop(engine);
        engines.remove(engine);
        clipVolumes.remove(engine);
      }
    }
  }

  /**
   * Stops an engine and releases it. Errors are ignored, because it isn't needed anymore either way.
   * {@code null} is ignored.
   */
  private void safeStop(AudioEngine engine) {
    if (engine == null) return;
    try {
      engine.stop();
    } catch (Exception ignored) {
            // reason: non-critical operation; exception swallowed to prevent crash propagation
    }
    try {
      engine.dispose();
    } catch (Exception ignored) {
            // reason: non-critical operation; exception swallowed to prevent crash propagation
    }
  }

  /**
   * Finds the file of a track: first in the project, then on the classpath. A track inside a jar is copied to a
   * temporary file, once for each track.
   *
   * @return the file, or {@code null} if it doesn't exist or can't be copied
   */
  private File resolveToFile(String id) {
    if (id == null || id.isBlank()) return null;
    try {
      File resolved = AudioAssetResolver.resolveFile(projectRoot, id);
      if (resolved != null) return resolved;

      ClassLoader loader = Thread.currentThread().getContextClassLoader();
      URL url = AudioAssetResolver.resolveClasspathUrl(loader, id);
      if (url != null && "file".equalsIgnoreCase(url.getProtocol())) {
        try {
          return new File(url.toURI());
        } catch (Exception ignored) {
          // reason: audio backend operation is non-critical; failure is recoverable
          log.trace("resolveToFile: URL-to-URI conversion failed for id={}: {}", id, ignored.toString());
        }
      }

      synchronized (extractedAudioCache) {
        File cached = url == null ? null : extractedAudioCache.get(url.toExternalForm());
        if (cached != null && cached.exists()) return cached;

        if (url == null) {
          log.warn("Audio resource not found for id={}", id);
          return null;
        }

        String path = url.getPath() == null ? id : url.getPath();
        String ext = ".audio";
        int dot = path.lastIndexOf('.');
        if (dot >= 0 && dot < path.length() - 1) {
          ext = path.substring(dot);
        }
        File extracted = Files.createTempFile("jvn_audio_", ext).toFile();
        extracted.deleteOnExit();
        try (InputStream in = url.openStream();
             FileOutputStream out = new FileOutputStream(extracted, false)) {
          in.transferTo(out);
        }
        extractedAudioCache.put(url.toExternalForm(), extracted);
        return extracted;
      }
    } catch (Exception e) {
      log.warn("resolveToFile error for id={}", id, e);
      return null;
    }
  }

  /**
   * Sets the volume of the music from the player's settings, the volume of the track and the progress of a
   * fade. In a crossfade, the old track gets quieter while the new one gets louder.
   */
  private void applyBgmVolumes() {
    double volume = state.mix().effective(AudioChannel.BGM);
    if (bgmEngine != null) {
      double trackVolume = bgmTrack == null ? 1.0 : bgmTrack.volume;
      bgmEngine.setVolume(volume * trackVolume * fadeStartLevel * AudioMix.fadeGain(1.0 - crossfadeProgress));
    }
    if (crossEngine != null) crossEngine.setVolume(volume * crossTrack.volume * AudioMix.fadeGain(crossfadeProgress));
  }

  /** Applies the player's volume settings to everything that is playing. */
  private void applyAllVolumes() {
    applyBgmVolumes();
    applyVolume(sfxEngines, state.mix().effective(AudioChannel.SFX));
    applyVolume(voiceEngines, state.mix().effective(AudioChannel.VOICE));
  }

  /** Throws an {@link IllegalStateException} if the service was closed. */
  private void ensureOpen() {
    if (closed) throw new IllegalStateException("Audio backend is closed");
  }

  /**
   * A music track that was started.
   *
   * @param id the name given by the script, used in messages and the playback state
   * @param absolutePath file that is played
   * @param volume volume of the track from 0 to 1, on top of the player's settings
   */
  private record BgmTrack(String id, String absolutePath, boolean loop, double volume) {}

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

  @Override public String backendId() { return state.backendId(); }
  @Override public AudioCapabilities capabilities() { return state.capabilities(); }

  @Override
  public synchronized AudioSnapshot snapshot() {
    double position = 0.0;
    double duration = 0.0;
    try {
      if (bgmEngine != null) {
        position = bgmEngine.getCurrentTime();
        duration = bgmEngine.getTotalTime();
      }
    } catch (RuntimeException ignored) {
      // Snapshot collection is best-effort during backend transitions.
    }
    return state.snapshot(position, duration, sfxEngines.size(), voiceEngines.size());
  }

  @Override public void addListener(AudioListener listener) { state.addListener(listener); }
  @Override public void removeListener(AudioListener listener) { state.removeListener(listener); }

  @Override
  public synchronized void close() {
    if (closed) return;
    closed = true;
    cancelFadeTaskLocked();
    stopEngines(sfxEngines);
    stopEngines(voiceEngines);
    safeStop(crossEngine);
    safeStop(bgmEngine);
    crossEngine = null;
    crossTrack = null;
    bgmEngine = null;
    bgmTrack = null;
    scheduler.shutdownNow();
    synchronized (extractedAudioCache) {
      for (File file : extractedAudioCache.values()) {
        try {
          Files.deleteIfExists(file.toPath());
        } catch (Exception ignored) {
          // Temporary resource cleanup is best-effort during shutdown.
        }
      }
      extractedAudioCache.clear();
    }
    state.closed();
  }
}
