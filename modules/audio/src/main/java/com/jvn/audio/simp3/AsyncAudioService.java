package com.jvn.audio.simp3;

import com.jvn.core.audio.*;
import java.io.File;
import java.util.Objects;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.LoggerFactory;

/**
 * Runs the commands of an audio service on their own thread, so that slow file access and decoding don't make
 * the game stutter.
 *
 * <p>Commands are queued, return at once and run in the order they were given. Up to 256 can wait; if there are
 * more, the new one is dropped with a warning. An exception of the backend appears only in the log.
 *
 * <p>Volumes and the playback state are answered without waiting for the backend: volumes come from copies kept
 * here, and the state from the last {@link AudioSnapshot}, which can be slightly out of date. {@code JvnApp}
 * puts this around {@link Simp3AudioService}.
 */
public final class AsyncAudioService implements AudioFacade {
  private final AudioFacade backend;
  private final ThreadPoolExecutor commands = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
      new ArrayBlockingQueue<>(256), task -> { Thread t = new Thread(task, "jvn-audio-commands"); t.setDaemon(true); return t; });
  private final AtomicBoolean snapshotPending = new AtomicBoolean();
  /** State of the backend after the last command or refresh. */
  private volatile AudioSnapshot latest;
  /**
   * When {@link #latest} was last updated by a command, as {@link System#nanoTime()}. After 250 milliseconds,
   * the state is read again when it is asked for.
   */
  private volatile long snapshotTime;
  private boolean closed;
  private volatile float master = 1, bgm = 1, sfx = 1, voice = 1;
  private volatile boolean muted;

  /**
   * Wraps a backend, which must not be used directly from then on.
   *
   * @param backend the service that plays the audio
   */
  public AsyncAudioService(AudioFacade backend) {
    this.backend = Objects.requireNonNull(backend);
    latest = backend.snapshot();
    master = backend.getMasterVolume(); bgm = backend.getBgmVolume();
    sfx = backend.getSfxVolume(); voice = backend.getVoiceVolume(); muted = backend.isMuted();
  }
  /**
   * Queues a command for the audio thread.
   *
   * @return whether the command will run; {@code false} if the service is closed or the queue is full
   */
  private synchronized boolean submit(Runnable command) {
    if (closed) return false;
    try {
      commands.execute(() -> {
        try { command.run(); latest = backend.snapshot(); snapshotTime = System.nanoTime(); }
        catch (RuntimeException error) { LoggerFactory.getLogger(getClass()).warn("Audio command failed", error); }
      });
      return true;
    } catch (RejectedExecutionException full) {
      LoggerFactory.getLogger(getClass()).warn("Audio command queue is full; command discarded");
      return false;
    }
  }
  @Override public void setProjectRoot(File root) { submit(() -> backend.setProjectRoot(root)); }
  @Override public void playBgm(String path, boolean loop) { submit(() -> backend.playBgm(path, loop)); }
  @Override public void ensureBgmPlaying(String path, boolean loop) { submit(() -> backend.ensureBgmPlaying(path, loop)); }
  @Override public void playBgm(String path, boolean loop, float volume) { submit(() -> backend.playBgm(path, loop, volume)); }
  @Override public void ensureBgmPlaying(String path, boolean loop, float volume) { submit(() -> backend.ensureBgmPlaying(path, loop, volume)); }
  @Override public void ensureBgmPlaying(String path, boolean loop, float volume, long fadeInMs) {
    submit(() -> backend.ensureBgmPlaying(path, loop, volume, fadeInMs));
  }
  @Override public void crossfadeBgm(String path, long ms, boolean loop, float volume) { submit(() -> backend.crossfadeBgm(path, ms, loop, volume)); }
  @Override public void playSfx(String path, float volume) { submit(() -> backend.playSfx(path, volume)); }
  @Override public void playVoice(String path, float volume) { submit(() -> backend.playVoice(path, volume)); }
  @Override public void stopBgm() { submit(backend::stopBgm); }
  @Override public void playSfx(String path) { submit(() -> backend.playSfx(path)); }
  @Override public void playVoice(String path) { submit(() -> backend.playVoice(path)); }
  @Override public void stopSfx() { submit(backend::stopSfx); }
  @Override public void stopVoice() { submit(backend::stopVoice); }
  @Override public void stopAllAudio() { submit(backend::stopAllAudio); }
  @Override public void pauseBgm() { submit(backend::pauseBgm); }
  @Override public void resumeBgm() { submit(backend::resumeBgm); }
  @Override public void pauseAllAudio() { submit(backend::pauseAllAudio); }
  @Override public void resumeAllAudio() { submit(backend::resumeAllAudio); }
  @Override public void seekBgmSeconds(double seconds) { submit(() -> backend.seekBgmSeconds(seconds)); }
  @Override public void crossfadeBgm(String path, long ms, boolean loop) { submit(() -> backend.crossfadeBgm(path, ms, loop)); }
  @Override public void fadeOutBgm(long ms) { submit(() -> backend.fadeOutBgm(ms)); }
  @Override public void setMasterVolume(float value) { master = gain(value); submit(() -> backend.setMasterVolume(gain(value))); }
  @Override public void setBgmVolume(float value) { bgm = gain(value); submit(() -> backend.setBgmVolume(gain(value))); }
  @Override public void setSfxVolume(float value) { sfx = gain(value); submit(() -> backend.setSfxVolume(gain(value))); }
  @Override public void setVoiceVolume(float value) { voice = gain(value); submit(() -> backend.setVoiceVolume(gain(value))); }
  @Override public void setMuted(boolean value) { muted = value; submit(() -> backend.setMuted(value)); }
  @Override public float getMasterVolume() { return master; }
  @Override public float getBgmVolume() { return bgm; }
  @Override public float getSfxVolume() { return sfx; }
  @Override public float getVoiceVolume() { return voice; }
  @Override public boolean isMuted() { return muted; }
  @Override public String backendId() { return backend.backendId(); }
  @Override public AudioCapabilities capabilities() { return backend.capabilities(); }
  @Override public void addListener(AudioListener listener) { backend.addListener(listener); }
  @Override public void removeListener(AudioListener listener) { backend.removeListener(listener); }
  @Override public float[] getBgmSpectrumMagnitudes() { return backend.getBgmSpectrumMagnitudes(); }
  @Override public long getBgmSpectrumUpdatedAtNanos() { return backend.getBgmSpectrumUpdatedAtNanos(); }
  @Override public boolean supportsBgmSpectrum() { return backend.supportsBgmSpectrum(); }
  @Override public AudioSnapshot snapshot() {
    if (System.nanoTime() - snapshotTime > 250_000_000L && snapshotPending.compareAndSet(false, true)) {
      if (!submit(() -> { try { latest = backend.snapshot(); } finally { snapshotPending.set(false); } })) {
        snapshotTime = System.nanoTime(); // Try again after the usual interval, not in the next frame.
        snapshotPending.set(false);
      }
    }
    return latest;
  }
  @Override public synchronized void close() {
    if (closed) return;
    closed = true;
    commands.getQueue().clear();
    commands.execute(() -> { try { backend.close(); } catch (Exception error) { LoggerFactory.getLogger(getClass()).warn("Audio cleanup failed", error); } });
    commands.shutdown();
  }
  /** Limits a volume to 0 through 1. A value that isn't a finite number becomes 0. */
  private static float gain(float value) { return Float.isFinite(value) ? Math.max(0, Math.min(1, value)) : 0; }
}
