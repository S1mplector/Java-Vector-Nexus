package com.jvn.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.jvn.core.animation.TimelineDrivenEntity;
import com.jvn.core.config.ApplicationConfig;
import com.jvn.core.engine.Engine;
import com.jvn.core.vn.CharacterPosition;
import com.jvn.core.vn.VnExternalCommand;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.VnState;
import com.jvn.scripting.jes.JesLoader;
import com.jvn.scripting.jes.runtime.JesScene2D;

class RuntimeTimelineEventInteropTest {

  @Test
  void scriptCallEventCueInvokesJesSceneHandler() throws Exception {
    Engine engine = new Engine(ApplicationConfig.builder().build());
    RuntimeVnInterop interop = new RuntimeVnInterop(engine);
    JesScene2D jes = JesLoader.load("""
        scene "Beat" {
          entity "s" { component Sprite2D { x: 0 y: 0 w: 1 h: 1 image: "a.png" } }
        }
        """);
    List<Map<String, Object>> calls = new ArrayList<>();
    jes.registerCall("spawnParticles", calls::add);
    engine.scenes().push(jes);

    VnScene owner = new VnScene(new VnScenarioBuilder("owner").end().build());
    interop.getBase().handle(new VnExternalCommand("jes_timeline_inline", """
        timeline {
          event "script_call" {
            handler: spawnParticles
            count: 12
            burst: true
          }
        }
        """), owner);

    owner.getState().updateTimelineRunners(1);

    assertEquals(1, calls.size());
    assertEquals(12, calls.get(0).get("count"));
    assertEquals(Boolean.TRUE, calls.get(0).get("burst"));
  }

  @Test
  void scriptCallEventCueCanRunVnsInteropCommand() {
    Engine engine = new Engine(ApplicationConfig.builder().build());
    RuntimeVnInterop interop = new RuntimeVnInterop(engine);
    VnScene vn = new VnScene(new VnScenarioBuilder("owner").end().build());
    vn.setInterop(interop);
    engine.scenes().push(vn);

    interop.getBase().handle(new VnExternalCommand("jes_timeline_inline", """
        timeline {
          event "script_call" {
            provider: var
            command: set affection 5
          }
        }
        """), vn);

    vn.getState().updateTimelineRunners(1);

    assertEquals(5, vn.getState().getVariables().get("affection"));
  }

  @Test
  void scriptCallEventCueCanInferVnsProviderFromCommand() {
    Engine engine = new Engine(ApplicationConfig.builder().build());
    RuntimeVnInterop interop = new RuntimeVnInterop(engine);
    VnScene vn = new VnScene(new VnScenarioBuilder("owner").end().build());
    engine.scenes().push(vn);

    interop.getBase().handle(new VnExternalCommand("jes_timeline_inline", """
        timeline {
          event "script_call" {
            command: var set courage 7
          }
        }
        """), vn);

    vn.getState().updateTimelineRunners(1);

    assertEquals(7, vn.getState().getVariables().get("courage"));
  }

  @Test
  void scriptCallEventCueCanDriveVnStageState() {
    Engine engine = new Engine(ApplicationConfig.builder().build());
    RuntimeVnInterop interop = new RuntimeVnInterop(engine);
    VnScene vn = new VnScene(new VnScenarioBuilder("owner").end().build());
    engine.scenes().push(vn);

    interop.getBase().handle(new VnExternalCommand("jes_timeline_inline", """
        timeline {
          event "script_call" {
            provider: vn
            command: show hero right smile
          }
        }
        """), vn);

    vn.getState().updateTimelineRunners(1);

    var slot = vn.getState().getVisibleCharacters().get(CharacterPosition.RIGHT);
    assertEquals("hero", slot.getCharacterId());
    assertEquals("smile", slot.getExpression());
  }

  @Test
  void inlineTimelineLayerTargetsCreateRendererProxies() {
    Engine engine = new Engine(ApplicationConfig.builder().build());
    RuntimeVnInterop interop = new RuntimeVnInterop(engine);
    VnScene vn = new VnScene(new VnScenarioBuilder("owner").end().build());
    vn.setInterop(interop);
    engine.scenes().push(vn);
    vn.getState().showCharacter(CharacterPosition.CENTER, "john", "neutral");

    interop.getBase().handle(new VnExternalCommand("jes_timeline_inline", """
        timeline {
          move "john_neutral_body_default" {
            x: -724.8
            y: 1080
            dur: 1500
            easing: ease_in_expo
          }
        }
        """), vn);

    vn.getState().updateTimelineRunners(1500);

    var proxy = interop.getTimelineAccessor().getProxy("john_neutral_body_default");
    assertNotNull(proxy);
    assertEquals(-724.8, proxy.getX(), 0.001);
    assertEquals(1080.0, proxy.getY(), 0.001);
    TimelineDrivenEntity driven = assertInstanceOf(TimelineDrivenEntity.class, proxy);
    assertTrue(driven.hasTimelineX());
    assertTrue(driven.hasTimelineY());
  }

  @Test
  void inlineTimelineLayerTargetsPreserveUnkeyedAxes() {
    Engine engine = new Engine(ApplicationConfig.builder().build());
    RuntimeVnInterop interop = new RuntimeVnInterop(engine);
    VnScene vn = new VnScene(new VnScenarioBuilder("owner").end().build());
    vn.setInterop(interop);
    engine.scenes().push(vn);
    vn.getState().showCharacter(CharacterPosition.CENTER, "john", "neutral");

    interop.getBase().handle(new VnExternalCommand("jes_timeline_inline", """
        timeline {
          move "john_neutral_body_default" {
            x: -1684.8
            dur: 1500
            easing: ease_in_expo
          }
        }
        """), vn);

    vn.getState().updateTimelineRunners(1500);

    var proxy = interop.getTimelineAccessor().getProxy("john_neutral_body_default");
    assertNotNull(proxy);
    assertEquals(-1684.8, proxy.getX(), 0.001);
    assertEquals(0.0, proxy.getY(), 0.001);
    TimelineDrivenEntity driven = assertInstanceOf(TimelineDrivenEntity.class, proxy);
    assertTrue(driven.hasTimelineX());
    assertFalse(driven.hasTimelineY());
  }

  @Test
  void legacyInlineLayerMirrorDefaultsToCharacterFootPivot() {
    Engine engine = new Engine(ApplicationConfig.builder().build());
    RuntimeVnInterop interop = new RuntimeVnInterop(engine);
    VnScene vn = new VnScene(new VnScenarioBuilder("owner").end().build());
    vn.setInterop(interop);
    engine.scenes().push(vn);
    vn.getState().showCharacter(CharacterPosition.CENTER, "john", "neutral");

    interop.getBase().handle(new VnExternalCommand("jes_timeline_inline", """
        timeline {
          parallel {
            move "john_neutral_body_default" {
              x: 13.621935
              y: 0
              dur: 100
            }
            scale "john_neutral_body_default" {
              sx: -1
              dur: 100
            }
          }
        }
        """), vn);

    vn.getState().updateTimelineRunners(100);

    var proxy = interop.getTimelineAccessor().getProxy("john_neutral_body_default");
    assertNotNull(proxy);
    assertEquals(13.621935, proxy.getX(), 0.000001);
    assertEquals(-1.0, proxy.getScaleX(), 0.000001);
    assertEquals(0.5, proxy.getOriginX(), 0.000001);
    assertEquals(1.0, proxy.getOriginY(), 0.000001);
  }

  @Test
  void expressionEventUpdatesDetachedTimelineCharacterWithoutReplacingVisibleSlot() {
    Engine engine = new Engine(ApplicationConfig.builder().build());
    RuntimeVnInterop interop = new RuntimeVnInterop(engine);
    VnScene vn = new VnScene(new VnScenarioBuilder("owner").end().build());
    vn.setInterop(interop);
    engine.scenes().push(vn);
    vn.getState().showCharacter(CharacterPosition.CENTER, "john", "neutral");
    vn.getState().recordTimelineDisplacement("john", 542.0, 0.0, true, false);
    vn.getState().showCharacter(CharacterPosition.CENTER, "lily", "neutral");

    interop.getBase().handle(new VnExternalCommand("jes_timeline_inline", """
        timeline {
          event "expression" {
            target: john
            value: talking
          }
        }
        """), vn);

    vn.getState().updateTimelineRunners(1);

    VnState.CharacterSlot lily = vn.getState().getVisibleCharacters().get(CharacterPosition.CENTER);
    assertNotNull(lily);
    assertEquals("lily", lily.getCharacterId());
    VnState.DetachedCharacterSlot john = vn.getState().getDetachedCharacter("john");
    assertNotNull(john);
    assertEquals("talking", john.getSlot().getExpression());
  }

  @Test
  void hideEventCueRemovesOnlyItsTargetFromTheStory() {
    VnScene vn = storyScene();
    vn.getState().showCharacter(CharacterPosition.LEFT, "john", "neutral");
    vn.getState().showCharacter(CharacterPosition.RIGHT, "lily", "neutral");

    runTimeline(vn, """
        event "hide" { target: john }
        """);
    vn.getState().updateCharacterAnimations(60_000);

    assertEquals(java.util.Set.of(CharacterPosition.RIGHT), vn.getState().getVisibleCharacters().keySet());
  }

  @Test
  void sceneEventCueChangesTheStoryBackground() {
    VnScene vn = storyScene();
    vn.getState().setCurrentBackgroundId("old");

    runTimeline(vn, """
        event "scene" { id: park }
        """);
    assertEquals("park", vn.getState().getCurrentBackgroundId());

    // A story looks a background up by name, so a cue with only a path changes nothing.
    runTimeline(vn, """
        event "scene" { path: "images/cafe.png" }
        """);
    assertEquals("park", vn.getState().getCurrentBackgroundId());
  }

  @Test
  void hideAndSceneEventCuesDriveJesSprites() throws Exception {
    Engine engine = new Engine(ApplicationConfig.builder().build());
    RuntimeVnInterop interop = new RuntimeVnInterop(engine);
    JesScene2D jes = JesLoader.load("""
        scene "Beat" {
          entity "bg_room" { component Sprite2D { x: 0 y: 0 w: 1 h: 1 image: "room.png" } }
          entity "john" { component Sprite2D { x: 0 y: 0 w: 1 h: 1 image: "john.png" } }
        }
        """);
    engine.scenes().push(jes);
    VnScene owner = new VnScene(new VnScenarioBuilder("owner").end().build());

    interop.getBase().handle(new VnExternalCommand("jes_timeline_inline", """
        timeline {
          event "hide" { target: john }
          event "scene" { path: "park.png" }
        }
        """), owner);
    owner.getState().updateTimelineRunners(1);

    assertFalse(jes.find("john").isVisible());
    assertTrue(jes.find("bg_room").isVisible());
    var background = assertInstanceOf(com.jvn.core.scene2d.Sprite2D.class, jes.find("bg_room"));
    assertTrue(background.getImagePath().endsWith("park.png"), background.getImagePath());
  }

  private static VnScene storyScene() {
    Engine engine = new Engine(ApplicationConfig.builder().build());
    VnScene vn = new VnScene(new VnScenarioBuilder("owner").end().build());
    vn.setInterop(new RuntimeVnInterop(engine));
    engine.scenes().push(vn);
    return vn;
  }

  private static void runTimeline(VnScene vn, String actions) {
    vn.getInterop().handle(new VnExternalCommand("jes_timeline_inline", "timeline {\n" + actions + "}\n"), vn);
    vn.getState().updateTimelineRunners(1);
  }

  @Test
  void inlineLayerMirrorRecordsCharacterTransformForExpressionFallback() {
    Engine engine = new Engine(ApplicationConfig.builder().build());
    RuntimeVnInterop interop = new RuntimeVnInterop(engine);
    VnScene vn = new VnScene(new VnScenarioBuilder("owner").end().build());
    vn.setInterop(interop);
    engine.scenes().push(vn);
    vn.getState().showCharacter(CharacterPosition.CENTER, "john", "neutral");

    interop.getBase().handle(new VnExternalCommand("jes_timeline_inline", """
        timeline {
          parallel {
            scale "john_neutral_body_default" {
              sx: -1
              dur: 100
            }
            scale "john_neutral_mouth_default" {
              sx: -1
              dur: 100
            }
          }
        }
        """), vn);

    vn.getState().updateTimelineRunners(100);

    var transform = vn.getState().getTimelineTransform("john");
    assertNotNull(transform);
    assertTrue(transform.hasScaleX());
    assertEquals(-1.0, transform.getScaleX(), 0.000001);

    vn.getState().showCharacterAnimated(CharacterPosition.CENTER, "john", "talking");

    transform = vn.getState().getTimelineTransform("john");
    assertNotNull(transform);
    assertEquals(-1.0, transform.getScaleX(), 0.000001);
  }

  @Test
  void inlineTimelineCharacterTargetStillDrivesVnVisualOffset() {
    Engine engine = new Engine(ApplicationConfig.builder().build());
    RuntimeVnInterop interop = new RuntimeVnInterop(engine);
    VnScene vn = new VnScene(new VnScenarioBuilder("owner").end().build());
    vn.setInterop(interop);
    engine.scenes().push(vn);
    vn.getState().showCharacter(CharacterPosition.CENTER, "john", "neutral");

    interop.getBase().handle(new VnExternalCommand("jes_timeline_inline", """
        timeline {
          move "john" {
            x: -120
            y: 35
            dur: 100
          }
        }
        """), vn);

    vn.getState().updateTimelineRunners(100);

    var visual = vn.getState().getCharacterVisual(CharacterPosition.CENTER);
    assertNotNull(visual);
    assertEquals(-120.0, visual.getOffsetX(), 0.001);
    assertEquals(35.0, visual.getOffsetY(), 0.001);
  }

  @Test
  void characterStillFadesInWhenATimelineMovesItRightAfterItIsShown() {
    Engine engine = new Engine(ApplicationConfig.builder().build());
    RuntimeVnInterop interop = new RuntimeVnInterop(engine);
    VnScene vn = new VnScene(new VnScenarioBuilder("owner").end().build());
    vn.setInterop(interop);
    engine.scenes().push(vn);
    var state = vn.getState();
    state.showCharacterAnimated(CharacterPosition.LEFT, "john", "neutral");
    interop.getBase().handle(new VnExternalCommand("jes_timeline_inline", """
        timeline {
          move "john" {
            x: 100
            dur: 400
          }
        }
        """), vn);

    var visual = state.getCharacterVisual(CharacterPosition.LEFT);
    assertEquals(0.0, visual.getOffsetX(), 0.001);
    for (int i = 0; i < 20; i++) {
      state.updateCharacterAnimations(20);
      state.updateTimelineRunners(20);
    }
    assertEquals(1.0, visual.getAlpha(), 0.001);
    assertEquals(100.0, visual.getOffsetX(), 0.001);
  }
}
