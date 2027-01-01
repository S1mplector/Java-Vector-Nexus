package com.jvn.fx.audio;

import javafx.scene.media.AudioSpectrumListener;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.util.Duration;

/** Native player operations used by the mixer. Keep transport tests independent of installed codecs and devices. */
interface FxAudioPlayer {
  void play();
  void pause();
  void dispose();
  void seek(double seconds);
  double position();
  double duration();
  void setVolume(double volume);
  void setLooping();
  void setOnPlaying(Runnable action);
  void setOnEndOfMedia(Runnable action);
  void setOnFailure(Runnable action);
  Throwable getError();
  void listen(AudioSpectrumListener listener);

  static FxAudioPlayer open(String url) {
    MediaPlayer player = new MediaPlayer(new Media(url));
    return new FxAudioPlayer() {
      @Override public void play() { player.play(); }
      @Override public void pause() { player.pause(); }
      @Override public void seek(double seconds) { player.seek(Duration.seconds(seconds)); }
      @Override public double position() { return player.getCurrentTime().toSeconds(); }
      @Override public double duration() { return player.getTotalDuration().toSeconds(); }
      @Override public void setVolume(double volume) { player.setVolume(volume); }
      @Override public void setLooping() { player.setCycleCount(MediaPlayer.INDEFINITE); }
      @Override public void setOnPlaying(Runnable action) { player.setOnPlaying(action); }
      @Override public void setOnEndOfMedia(Runnable action) { player.setOnEndOfMedia(action); }
      @Override public void setOnFailure(Runnable action) {
        player.setOnError(action);
        player.setOnHalted(action);
      }
      @Override public Throwable getError() { return player.getError(); }
      @Override public void listen(AudioSpectrumListener listener) {
        player.setAudioSpectrumNumBands(64);
        player.setAudioSpectrumInterval(0.033);
        player.setAudioSpectrumThreshold(-60);
        player.setAudioSpectrumListener(listener);
      }

      @Override public void dispose() {
        try {
          player.setOnPlaying(null);
          player.setOnEndOfMedia(null);
          setOnFailure(null);
          player.setAudioSpectrumListener(null);
          player.stop();
        } finally {
          player.dispose();
        }
      }
    };
  }
}
