package com.jvn.runtime;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.jvn.core.audio.AudioFacade;

/** Plays the {@code playAudio} and {@code stopAudio} actions of a JES scene's timeline. */
final class JesTimelineAudio implements BiConsumer<String, Map<String, Object>> {
  private static final Logger log = LoggerFactory.getLogger(JesTimelineAudio.class);
  private final AudioFacade audio;
  private final Map<String, String> channelByTrack = new HashMap<>();

  JesTimelineAudio(AudioFacade audio) {
    this.audio = audio;
  }

  @Override
  public void accept(String action, Map<String, Object> props) {
    if ("playAudio".equals(action)) play(props);
    else if ("stopAudio".equals(action)) stop(props);
  }

  private void play(Map<String, Object> props) {
    String track = text(props, "path", text(props, "id", ""));
    if (track.isBlank()) return;
    boolean music = Boolean.parseBoolean(text(props, "bgm", "false"));
    boolean loop = Boolean.parseBoolean(text(props, "loop", "false"));
    float volume = (float) number(props, "volume", 1);
    String channel = channel(text(props, "channel", music ? "music" : "sound"));
    channelByTrack.put(text(props, "id", track), channel);
    switch (channel) {
      case "music" -> {
        long fadeInMs = Math.round(number(props, "fadeinms", 0));
        if (fadeInMs > 0) audio.crossfadeBgm(track, fadeInMs, loop, volume);
        else audio.playBgm(track, loop, volume);
      }
      case "voice" -> audio.playVoice(track, volume);
      default -> audio.playSfx(track, volume);
    }
  }

  /** Stops the named channel, or else the channel that the track was played on. */
  private void stop(Map<String, Object> props) {
    String track = text(props, "id", "");
    String channel = text(props, "channel", "");
    if (channel.isBlank()) {
      channel = channelByTrack.get(track);
      if (channel == null && track.equals(audio.snapshot().bgmTrackId())) channel = "music";
      if (channel == null) {
        log.debug("stopAudio: '{}' has not been played by this scene", track);
        return;
      }
    }
    switch (channel(channel)) {
      case "music" -> audio.stopBgm();
      case "voice" -> audio.stopVoice();
      case "all" -> audio.stopAllAudio();
      default -> audio.stopSfx();
    }
  }

  private static String channel(String raw) {
    String name = raw.trim().toLowerCase(Locale.ROOT);
    return switch (name) {
      case "bgm" -> "music";
      case "sfx" -> "sound";
      default -> name;
    };
  }

  private static String text(Map<String, Object> props, String key, String fallback) {
    Object value = props.get(key);
    return value == null ? fallback : value.toString();
  }

  private static double number(Map<String, Object> props, String key, double fallback) {
    return props.get(key) instanceof Number value ? value.doubleValue() : fallback;
  }
}
