package com.jvn.core.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** What timelines that target a whole character leave in the state while they run and afterwards. */
class TimelineCharacterStateTest {
  private final VnScene scene = new VnScene(new VnScenarioBuilder("timeline_character")
      .addCharacterWithExpressions("john", "John", "body.png").label("start").end().build());
  private final VnState state = scene.getState();
  private final DefaultVnInterop interop = new DefaultVnInterop();

  @BeforeEach
  void showCharacter() {
    interop.setSceneAccessor(new VnCharacterSceneAccessor());
    state.showCharacter(CharacterPosition.CENTER, "john", "neutral");
  }

  @Test
  void scaleAndRotationFollowTheTimeline() {
    play("scale \"john\" { sx: 2 sy: 3 dur: 100 }");
    assertEquals(1.0, state.getTimelineTransform("john").getScaleX(), 1e-6);
    state.updateTimelineRunners(50);
    assertEquals(1.5, state.getTimelineTransform("john").getScaleX(), 1e-6);
    assertEquals(2.0, state.getTimelineTransform("john").getScaleY(), 1e-6);
    state.updateTimelineRunners(50);
    assertEquals(2.0, state.getTimelineTransform("john").getScaleX(), 1e-6);

    play("rotate \"john\" { deg: 40 dur: 100 }");
    state.updateTimelineRunners(25);
    assertEquals(10.0, state.getTimelineTransform("john").getRotationDeg(), 1e-6);
    assertEquals(2.0, state.getTimelineTransform("john").getScaleX(), 1e-6);
  }

  @Test
  void fadedCharacterStaysFadedUntilItIsShownAgain() {
    play("fade \"john\" { alpha: 0 dur: 100 }");
    assertEquals(1.0, state.getTimelineOpacity("john"), 1e-6);
    state.updateTimelineRunners(25);
    assertEquals(0.75, state.getTimelineOpacity("john"), 1e-6);
    state.updateTimelineRunners(100);
    assertEquals(0.0, state.getTimelineOpacity("john"), 1e-6);

    state.setCharacterExpression("john", "neutral", 0);
    assertEquals(0.0, state.getTimelineOpacity("john"), 1e-6);
    state.showCharacterAnimated(CharacterPosition.CENTER, "john", "neutral");
    assertEquals(1.0, state.getTimelineOpacity("john"), 1e-6);
  }

  @Test
  void hiddenCharacterIsVisibleAfterHideAndShow() {
    play("visible \"john\" { value: false }");
    state.updateTimelineRunners(1);
    assertEquals(0.0, state.getTimelineOpacity("john"), 1e-6);

    state.hideCharacter(CharacterPosition.CENTER);
    state.showCharacter(CharacterPosition.LEFT, "john", "neutral");
    assertEquals(1.0, state.getTimelineOpacity("john"), 1e-6);
  }

  @Test
  void delayedHideWaitsForItsTime() {
    play("wait 100\nvisible \"john\" { value: false }");
    state.updateTimelineRunners(50);
    assertEquals(1.0, state.getTimelineOpacity("john"), 1e-6);
    state.updateTimelineRunners(50);
    assertEquals(0.0, state.getTimelineOpacity("john"), 1e-6);
  }

  @Test
  void fadingOneLayerDoesNotFadeTheCharacter() {
    play("fade \"john_body\" { alpha: 0 dur: 100 }");
    state.updateTimelineRunners(100);
    assertEquals(1.0, state.getTimelineOpacity("john"), 1e-6);
  }

  private void play(String action) {
    interop.handle(new VnExternalCommand("jes_timeline_inline", "timeline {\n" + action.replace("{ ", "{\n")
        .replace(" }", "\n}").replaceAll(" (?=\\w+: )", "\n") + "\n}\n"), scene);
  }
}
