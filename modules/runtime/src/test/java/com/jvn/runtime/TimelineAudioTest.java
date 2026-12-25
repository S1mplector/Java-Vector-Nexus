package com.jvn.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.jvn.core.config.ApplicationConfig;
import com.jvn.core.engine.Engine;
import com.jvn.core.vn.VnExternalCommand;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.VnSettings;
import com.jvn.scripting.jes.JesLoader;
import com.jvn.scripting.jes.runtime.JesScene2D;

class TimelineAudioTest {
  private final Engine engine = new Engine(ApplicationConfig.builder().build());
  private final RecordingAudio audio = new RecordingAudio();
  private final VnScene story = new VnScene(new VnScenarioBuilder("story").end().build());

  @Test
  void cuesInAStoryKeepThePlayersVolume() {
    story.setAudioFacade(audio);
    engine.scenes().push(story);
    story.getState().getSettings().setBgmVolume(0.2f);
    audio.setBgmVolume(0.2f);
    audio.setSfxVolume(0.3f);
    audio.setVoiceVolume(0.4f);

    new RuntimeVnInterop(engine).getBase().handle(new VnExternalCommand("jes_timeline_inline", """
        timeline {
          playAudio "theme.ogg" { channel: music volume: 0.9 loop: true }
          playAudio "bang.ogg" { channel: sound volume: 1.0 }
          playAudio "hello.ogg" { channel: voice volume: 0.5 }
        }
        """), story);
    story.getState().updateTimelineRunners(1);

    assertEquals(List.of("bgm theme.ogg loop", "sfx bang.ogg", "voice hello.ogg"), audio.events);
    assertEquals(0.2f, audio.getBgmVolume());
    assertEquals(0.3f, audio.getSfxVolume());
    assertEquals(0.4f, audio.getVoiceVolume());
  }

  @Test
  void jesTimelinesPlayAndStopAudio() throws Exception {
    story.setAudioFacade(audio);
    engine.scenes().push(story);
    JesScene2D jes = JesLoader.load("""
        scene "Beat" {
          timeline {
            playAudio "theme.ogg" { bgm: true loop: true volume: 0.5 }
            playAudio "next.ogg" { channel: "music" fadeinms: 250 }
            playAudio "bang.ogg"
            stopAudio "bang.ogg"
            stopAudio "next.ogg"
            stopAudio "never-played.ogg"
            stopAudio "any" { channel: "voice" }
          }
        }
        """);
    new JesVnBridge(engine).attach(jes);
    engine.scenes().push(jes);

    for (int i = 0; i < 20; i++) jes.update(16);

    assertEquals(List.of("bgm theme.ogg loop", "crossfade next.ogg 250", "sfx bang.ogg",
        "stop sfx", "stop bgm", "stop voice"), audio.events);
  }

  @Test
  void aSceneWithNoStoryBelowUsesTheGamesAudioAndSettings() throws Exception {
    VnSettings settings = new VnSettings();
    settings.setTextSpeed(66);
    JesScene2D jes = JesLoader.load("scene \"Beat\" { timeline { playAudio \"bang.ogg\" } }");
    new JesVnBridge(engine, audio, settings).attach(jes);
    engine.scenes().push(jes);
    jes.update(16);
    assertEquals(List.of("sfx bang.ogg"), audio.events);

    jes.invokeCall("startVns", Map.of("script", "bridge/segment.vns"));

    VnScene segment = (VnScene) engine.scenes().peek();
    assertSame(audio, segment.getAudioFacade());
    assertEquals(66, segment.getState().getSettings().getTextSpeed());
  }

  @Test
  void aStoryStartedFromJesGetsTheAudioAndSettingsOfTheStoryBelow() {
    story.setAudioFacade(audio);
    story.getState().getSettings().setTextSpeed(77);
    engine.scenes().push(story);
    JesScene2D jes = new JesScene2D();
    new JesVnBridge(engine).attach(jes);
    engine.scenes().push(jes);

    jes.invokeCall("startVns", Map.of("script", "bridge/segment.vns"));

    VnScene segment = (VnScene) engine.scenes().peek();
    assertSame(audio, segment.getAudioFacade());
    assertEquals(77, segment.getState().getSettings().getTextSpeed());
  }
}
