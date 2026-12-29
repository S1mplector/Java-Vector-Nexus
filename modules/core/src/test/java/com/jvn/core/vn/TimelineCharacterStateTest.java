package com.jvn.core.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.vn.rollback.VnRollbackEntry;
import com.jvn.core.vn.save.VnSaveManager;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What timelines that target a whole character leave in the state while they run and afterwards. */
class TimelineCharacterStateTest {
  private final VnScene scene = new VnScene(new VnScenarioBuilder("timeline_character")
      .addCharacterWithExpressions("john", "John", "body.png").label("start").end().build());
  private final VnState state = scene.getState();
  private final DefaultVnInterop interop = new DefaultVnInterop();
  private final VnCharacterSceneAccessor accessor = new VnCharacterSceneAccessor();

  @BeforeEach
  void showCharacter() {
    interop.setSceneAccessor(accessor);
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

  @Test
  void recordedEndPositionWaitsUntilTheMovementIsOver() {
    play("move \"john\" { x: 200 dur: 100 }");
    assertFalse(state.getSettledTimelineDisplacement("john").hasX());
    assertEquals(0.0, accessor.getProxy("john").getX(), 1e-6);
    state.updateTimelineRunners(100);
    assertEquals(200.0, state.getSettledTimelineDisplacement("john").getX(), 1e-6);
  }

  @Test
  void rollbackRestoresTheFinalPoseAndStopsLaterTimelines() {
    play("scale \"john\" { sx: 2 sy: 2 dur: 100 }");
    state.updateTimelineRunners(50);
    VnRollbackEntry entry = VnRollbackEntry.capture(state, null, null);
    assertEquals(1.5, state.getTimelineTransform("john").getScaleX(), 1e-6);

    state.updateTimelineRunners(50);
    play("fade \"john\" { alpha: 0 dur: 100 }");
    state.updateTimelineRunners(50);
    entry.applyTo(state);

    assertEquals(2.0, state.getTimelineTransform("john").getScaleX(), 1e-6);
    assertEquals(1.0, state.getTimelineOpacity("john"), 1e-6);
    assertFalse(state.hasActiveTimelines());
  }

  @Test
  void savesKeepWhatTimelinesDidToTheCharacter(@TempDir Path folder) throws Exception {
    play("move \"john\" { x: 200 dur: 100 }\nrotate \"john\" { deg: 30 dur: 100 }\nfade \"john\" { alpha: 0.25 dur: 100 }");
    state.updateTimelineRunners(10);
    VnSaveManager saves = new VnSaveManager(folder.toString());
    saves.save(state, "slot");

    VnState loaded = new VnScene(scene.getScenario()).getState();
    saves.applyToState(saves.load("slot"), loaded);

    assertEquals(state.getFinalTimelinePoses(), loaded.getFinalTimelinePoses());
    assertEquals(200.0, loaded.getSettledTimelineDisplacement("john").getX(), 1e-6);
    assertEquals(30.0, loaded.getTimelineTransform("john").getRotationDeg(), 1e-6);
    assertEquals(0.25, loaded.getTimelineOpacity("john"), 1e-6);
  }

  @Test
  void loadingStopsTimelinesAndForgetsTheirPositions() {
    play("move \"john\" { x: 200 dur: 100 }");
    scene.setInterop(interop);
    state.updateTimelineRunners(50);
    scene.onStateLoaded();
    assertFalse(state.hasActiveTimelines());
    assertFalse(accessor.hasProxies());
  }

  @Test
  void damagedOrMissingPoseValuesAreIgnored() {
    assertEquals(new VnTimelinePose(null, 5.0, null, null, null, null, null, 1.0, true),
        VnTimelinePose.fromStrings(new String[] {"oops", "5", "", null, "NaN"}));
    assertEquals(new VnTimelinePose(null, null, null, null, null, null, null, 1.0, true),
        VnTimelinePose.fromStrings(null));
  }

  @Test
  void effectsFollowTheTimelineUntilTheCharacterIsShownAgain() {
    play("property \"john\" { key: \"effect.blur\" value: 10 dur: 100 }\nbrightness \"john\" { value: 2 dur: 100 }");
    state.updateTimelineRunners(50);
    assertEquals(5.0, state.getTimelineEffects("john").entity().getBlurRadius(), 1e-6);
    state.updateTimelineRunners(100);
    assertEquals(10.0, state.getTimelineEffects("john").entity().getBlurRadius(), 1e-6);
    assertEquals(2.0, state.getTimelineEffects("john").entity().getBrightness(), 1e-6);

    state.setCharacterExpression("john", "neutral", 0);
    assertFalse(state.getTimelineEffects("john").isEmpty());
    state.showCharacterAnimated(CharacterPosition.CENTER, "john", "neutral");
    assertTrue(state.getTimelineEffects("john").isEmpty());
  }

  @Test
  void effectThatIsBackToItsUsualValueIsForgotten() {
    play("property \"john\" { key: \"effect.blur\" value: 10 dur: 0 }");
    state.updateTimelineRunners(1);
    play("property \"john\" { key: \"effect.blur\" value: 0 dur: 100 }");
    state.updateTimelineRunners(100);
    assertTrue(state.getTimelineEffects("john").isEmpty());
  }

  @Test
  void effectOfOneLayerDoesNotReachTheCharacter() {
    play("property \"john_body\" { key: \"effect.blur\" value: 10 dur: 0 }");
    state.updateTimelineRunners(1);
    assertTrue(state.getTimelineEffects("john").isEmpty());
    assertEquals(10.0, accessor.getProxy("john_body").getBlurRadius(), 1e-6);
  }

  @Test
  void depthIsKeptAsDistanceFromTheLayerOrder() {
    state.showCharacter(CharacterPosition.CENTER, "john", "neutral", 3, null);
    play("depth \"john\" { z: 5 dur: 0 }\ndepth \"john_body\" { z: 1 dur: 0 }");
    state.updateTimelineRunners(1);
    var body = (VnCharacterSceneAccessor.TimelineProxyEntity) accessor.getProxy("john_body");
    assertEquals(2.0, state.getTimelineEffects("john").depthOffset(), 1e-6);
    assertEquals(-2.0, body.getDepthOffset(), 1e-6);
    assertTrue(accessor.hasLayerDepths());

    state.showCharacter(CharacterPosition.LEFT, "john", "neutral", 8, null);
    assertEquals(-2.0, body.getDepthOffset(), 1e-6);
  }

  @Test
  void savesAndRollbackKeepEffects(@TempDir Path folder) throws Exception {
    play("property \"john\" { key: \"color.m01\" value: 0.5 dur: 100 }\ndepth \"john\" { z: 40 dur: 100 }");
    state.updateTimelineRunners(10);
    VnSaveManager saves = new VnSaveManager(folder.toString());
    saves.save(state, "slot");
    VnRollbackEntry entry = VnRollbackEntry.capture(state, null, null);
    assertEquals(0.05, state.getTimelineEffects("john").entity().getColorMatrixValue(1), 1e-6);

    VnState loaded = new VnScene(scene.getScenario()).getState();
    saves.applyToState(saves.load("slot"), loaded);
    entry.applyTo(state);
    for (VnState restored : new VnState[] {loaded, state}) {
      VnTimelineEffects effects = restored.getTimelineEffects("john");
      assertEquals(0.5, effects.entity().getColorMatrixValue(1), 1e-6);
      assertEquals(40.0 - restored.getCharacterLayerOrder("john"), effects.depthOffset(), 1e-6);
    }
  }

  @Test
  void posesOfOlderSavesAndDamagedEffectsAreRead() {
    assertTrue(VnTimelinePose.fromStrings(new String[] {"", "", "", "", "", "", "", "1.0", "true"}).effects().isEmpty());
    VnTimelineEffects read = VnTimelineEffects.fromText("effect.blur=4;effect.brightness=oops;color.m99=1;=;depth=2");
    assertEquals("depth=2.0;effect.blur=4.0", read.toText());
  }

  private void play(String action) {
    interop.handle(new VnExternalCommand("jes_timeline_inline", "timeline {\n" + action.replace("{ ", "{\n")
        .replace(" }", "\n}").replaceAll(" (?=\\w+: )", "\n") + "\n}\n"), scene);
  }
}
