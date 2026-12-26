package com.jvn.runtime;

import java.util.ArrayList;
import java.util.List;

import com.jvn.core.audio.AudioFacade;

/** Writes down what the game asked the audio backend to do. */
class RecordingAudio implements AudioFacade {
  final List<String> events = new ArrayList<>();
  private float bgm = 0.7f;
  private float sfx = 0.8f;
  private float voice = 1f;

  @Override public void playBgm(String track, boolean loop) { events.add("bgm " + track + (loop ? " loop" : "")); }
  @Override public void crossfadeBgm(String track, long ms, boolean loop) { events.add("crossfade " + track + " " + ms); }
  @Override public void stopBgm() { events.add("stop bgm"); }
  @Override public void playSfx(String track) { events.add("sfx " + track); }
  @Override public void stopSfx() { events.add("stop sfx"); }
  @Override public void playVoice(String track) { events.add("voice " + track); }
  @Override public void stopVoice() { events.add("stop voice"); }
  @Override public void setBgmVolume(float volume) { bgm = volume; }
  @Override public void setSfxVolume(float volume) { sfx = volume; }
  @Override public void setVoiceVolume(float volume) { voice = volume; }
  @Override public float getBgmVolume() { return bgm; }
  @Override public float getSfxVolume() { return sfx; }
  @Override public float getVoiceVolume() { return voice; }
}
