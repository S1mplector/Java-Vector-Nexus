package com.jvn.scripting.jes.runtime;

import com.jvn.core.graphics.Camera2D;
import com.jvn.core.scene2d.Sprite2D;
import com.jvn.scripting.jes.JesParser;
import com.jvn.scripting.jes.JesTokenizer;
import com.jvn.scripting.jes.ast.JesAst;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class JesTimelineRuntimeTest {
  private JesAst.SceneDecl sceneFrom(String src) {
    List<com.jvn.scripting.jes.JesToken> toks = new JesTokenizer(src).tokenize();
    JesAst.Program prog = new JesParser(toks).parseProgram();
    return prog.scenes.get(0);
  }

  @Test
  public void waitForCallThenMove() throws Exception {
    String src = """
      scene "Demo" {
        entity "s" { component Sprite2D { x: 0 y: 0 w: 10 h: 10 image: "a.png" } }
        timeline { waitForCall "go" move "s" { x: 10 y: 0 dur: 100 } }
      }
      """;
    JesScene2D js = com.jvn.scripting.jes.JesLoader.load(src);
    Sprite2D s = (Sprite2D) js.find("s");
    js.update(16);
    assertEquals(0.0, s.getX(), 1e-6); // still waiting
    js.invokeCall("go", Map.of());
    js.update(50);
    js.update(60); // finish move
    assertEquals(10.0, s.getX(), 1e-3);
  }

  @Test
  public void parallelRunsChildrenAndAudioAction() throws Exception {
    String src = """
      scene "Demo" {
        entity "a" { component Sprite2D { x: 0 y: 0 w: 1 h: 1 image: "a.png" } }
        timeline {
          parallel {
            move "a" { x: 5 dur: 50 }
            playAudio "bgm"
          }
        }
      }
      """;
    JesScene2D js = com.jvn.scripting.jes.JesLoader.load(src);
    Sprite2D a = (Sprite2D) js.find("a");
    List<String> actions = new ArrayList<>();
    js.setActionHandler((name, props) -> actions.add(name));
    js.update(60);
    assertEquals(5.0, a.getX(), 1e-3);
    assertTrue(actions.contains("playAudio"));
  }

  @Test
  public void cameraFollowOffsets() throws Exception {
    String src = """
      scene "Demo" {
        entity "hero" { component Sprite2D { x: 3 y: 4 w: 1 h: 1 image: "a.png" } }
        timeline { cameraFollow "hero" { lerp: 1 offsetX: 2 offsetY: -1 } }
      }
      """;
    JesScene2D js = com.jvn.scripting.jes.JesLoader.load(src);
    Camera2D cam = new Camera2D();
    js.setCamera(cam);
    js.update(16);
    assertEquals(5.0, cam.getX(), 1e-6); // 3 + 2
    assertEquals(3.0, cam.getY(), 1e-6); // 4 - 1
  }

  @Test
  public void eventTimelineActionInvokesNamedCall() throws Exception {
    String src = """
      scene "Demo" {
        timeline {
          event "script_call" {
            handler: spawnParticles
            count: 12
            burst: true
          }
        }
      }
      """;
    JesScene2D js = com.jvn.scripting.jes.JesLoader.load(src);
    List<Map<String,Object>> calls = new ArrayList<>();
    js.registerCall("spawnParticles", calls::add);

    js.update(16);

    assertEquals(1, calls.size());
    assertEquals(12.0, calls.get(0).get("count"));
    assertEquals(Boolean.TRUE, calls.get(0).get("burst"));
  }

  @Test
  public void genericEventTimelineActionInvokesMatchingCall() throws Exception {
    String src = """
      scene "Demo" {
        timeline {
          event "doorOpened" { id: "north" }
        }
      }
      """;
    JesScene2D js = com.jvn.scripting.jes.JesLoader.load(src);
    List<Map<String,Object>> calls = new ArrayList<>();
    js.registerCall("doorOpened", calls::add);

    js.update(16);

    assertEquals(1, calls.size());
    assertEquals("north", calls.get(0).get("id"));
  }

  @Test
  public void parallelEventTimelineActionRunsAsAsyncChild() throws Exception {
    String src = """
      scene "Demo" {
        entity "a" { component Sprite2D { x: 0 y: 0 w: 1 h: 1 image: "a.png" } }
        timeline {
          parallel {
            move "a" { x: 5 dur: 50 }
            event "script_call" { handler: beat index: 1 }
          }
        }
      }
      """;
    JesScene2D js = com.jvn.scripting.jes.JesLoader.load(src);
    List<Map<String,Object>> calls = new ArrayList<>();
    js.registerCall("beat", calls::add);

    js.update(60);

    assertEquals(1, calls.size());
    assertEquals(1.0, calls.get(0).get("index"));
  }

  @Test
  public void puppeteerDepthAndPropertyActionsApplyAtRuntime() throws Exception {
    String src = """
      scene "Demo" {
        entity "a" { component Sprite2D { x: 0 y: 0 w: 1 h: 1 image: "a.png" } }
        timeline {
          depth "a" { z: 7 duration: 50 }
          property "a" { key: "effect.blur" value: 6 duration: 50 }
          brightness "a" { value: 0.5 duration: 50 }
        }
      }
      """;
    JesScene2D js = com.jvn.scripting.jes.JesLoader.load(src);
    Sprite2D a = (Sprite2D) js.find("a");

    js.update(60);
    assertEquals(7.0, a.getZ(), 1e-3);
    js.update(60);
    assertEquals(6.0, a.readCustomProperty("effect.blur"), 1e-3);
    js.update(60);
    assertEquals(0.5, a.getBrightness(), 1e-3);
  }

  @Test
  public void endlessLoopOfInstantActionsRunsOncePerUpdate() throws Exception {
    JesScene2D js = com.jvn.scripting.jes.JesLoader.load("""
      scene "Demo" {
        timeline { loop { call "tick" {} } }
      }
      """);
    int[] ticks = {0};
    js.registerCall("tick", props -> ticks[0]++);

    assertTimeoutPreemptively(java.time.Duration.ofSeconds(5), () -> {
      for (int i = 0; i < 3; i++) js.update(16);
    });
    assertEquals(3, ticks[0]);
  }

  @Test
  public void endlessLoopWithAWaitShorterThanAnUpdateReturns() throws Exception {
    JesScene2D js = com.jvn.scripting.jes.JesLoader.load("""
      scene "Demo" {
        timeline { loop { call "tick" {} wait 5 } }
      }
      """);
    int[] ticks = {0};
    js.registerCall("tick", props -> ticks[0]++);

    assertTimeoutPreemptively(java.time.Duration.ofSeconds(5), () -> {
      for (int i = 0; i < 3; i++) js.update(16);
    });
    // At 0, 5, 10 ... 45 of the 48 ms.
    assertEquals(10, ticks[0]);
  }

  @Test
  public void timelineCallsRunBuiltInsAndHandlers() throws Exception {
    JesScene2D js = com.jvn.scripting.jes.JesLoader.load("""
      scene "Demo" {
        entity "a" { component Sprite2D { x: 0 y: 0 w: 1 h: 1 image: "a.png" } }
        entity "b" { component Sprite2D { x: 0 y: 0 w: 1 h: 1 image: "a.png" } }
        timeline {
          call "removeEntity" { target: "a" }
          parallel { call "removeEntity" { target: "b" } }
          call "custom" { count: 2 }
        }
      }
      """);
    List<String> actions = new ArrayList<>();
    js.setActionHandler((name, props) -> actions.add(name));
    for (int i = 0; i < 5; i++) js.update(16);
    assertNull(js.find("a"));
    assertNull(js.find("b"));
    assertTrue(actions.contains("custom"));
  }

  @Test
  public void loopUntilRepeatsUntilTheEvent() throws Exception {
    JesScene2D js = com.jvn.scripting.jes.JesLoader.load("""
      scene "Demo" {
        entity "s" { component Sprite2D { x: 0 y: 0 w: 1 h: 1 image: "a.png" } }
        timeline {
          loop until "ready" { call "tick" wait 100 }
          move "s" { x: 10 y: 0 dur: 10 }
        }
      }
      """);
    List<String> actions = new ArrayList<>();
    js.setActionHandler((name, props) -> actions.add(name));
    for (int i = 0; i < 20; i++) js.update(50);
    int ticks = java.util.Collections.frequency(actions, "tick");
    assertTrue(ticks > 3, "ticks: " + ticks);
    assertEquals(0.0, js.find("s").getX(), 1e-6);

    js.invokeCall("ready", Map.of());
    for (int i = 0; i < 6; i++) js.update(50);
    assertEquals(10.0, js.find("s").getX(), 1e-3);
  }

  @Test
  public void instantLoopUntilRunsOncePerUpdate() throws Exception {
    JesScene2D js = com.jvn.scripting.jes.JesLoader.load("""
      scene "Demo" { timeline { loop until "ready" { call "tick" } } }
      """);
    List<String> actions = new ArrayList<>();
    js.setActionHandler((name, props) -> actions.add(name));
    for (int i = 0; i < 3; i++) js.update(16);
    assertEquals(List.of("tick", "tick", "tick"), actions);
  }

  @Test
  public void leftClicksReachButtonsAndSlidersUntilTheyAreRemoved() throws Exception {
    JesScene2D js = com.jvn.scripting.jes.JesLoader.load("""
      scene "Demo" {
        entity "ok" { component Button2D { x: 0 y: 0 w: 50 h: 20 call: "pressed" } }
        entity "volume" { component Slider2D { x: 0 y: 40 w: 100 h: 20 call: "slid" } }
      }
      """);
    com.jvn.core.input.Input input = new com.jvn.core.input.Input();
    js.setInput(input);
    List<String> actions = new ArrayList<>();
    js.setActionHandler((name, props) -> actions.add(name));

    click(js, input, 10, 10);
    click(js, input, 80, 50);
    assertEquals(List.of("pressed", "slid"), actions);

    js.removeEntity("ok");
    js.removeEntity("volume");
    click(js, input, 10, 10);
    click(js, input, 20, 50);
    assertEquals(List.of("pressed", "slid"), actions);
  }

  private static void click(JesScene2D scene, com.jvn.core.input.Input input, double x, double y) {
    input.setMousePosition(x, y);
    input.mouseDown(1);
    scene.update(16);
    input.endFrame();
    input.mouseUp(1);
    scene.update(16);
    input.endFrame();
  }

  @Test
  public void cameraFollowKeepsStillInsideItsDeadZone() throws Exception {
    JesScene2D js = com.jvn.scripting.jes.JesLoader.load("""
      scene "Demo" {
        entity "hero" { component Sprite2D { x: 0 y: 0 w: 1 h: 1 image: "a.png" } }
        timeline { cameraFollow "hero" { lerp: 1 deadZoneW: 100 deadZoneH: 60 } }
      }
      """);
    Camera2D cam = new Camera2D();
    js.setCamera(cam);
    js.update(16);
    js.find("hero").setPosition(20, 10);
    js.update(16);
    assertEquals(0.0, cam.getX(), 1e-6);
    assertEquals(0.0, cam.getY(), 1e-6);
  }

  @Test
  public void walkToTileKeepsTheCoordinateThatIsLeftOut() throws Exception {
    JesScene2D js = com.jvn.scripting.jes.JesLoader.load("""
      scene "Demo" {
        entity "s" { component Sprite2D { x: 32 y: 48 w: 10 h: 10 image: "a.png" } }
        timeline { walkToTile "s" { tx: 5 } wait 20 walkToTile "s" { ty: 1 } }
      }
      """);
    js.setGridSize(16, 16);
    js.update(16);
    assertEquals(80.0, js.find("s").getX(), 1e-6);
    assertEquals(48.0, js.find("s").getY(), 1e-6);
    js.update(16);
    assertEquals(80.0, js.find("s").getX(), 1e-6);
    assertEquals(16.0, js.find("s").getY(), 1e-6);
  }

  @Test
  public void aLoopInsideALoopRunsEachTime() throws Exception {
    assertEquals(List.of("a", "b", "b", "a", "b", "b", "end"), callsOf("""
      loop 2 { call "a" loop 2 { wait 10 call "b" } } call "end"
      """, 20));
  }

  @Test
  public void aLoopInsideParallelRunsBesideTheMainTimeline() throws Exception {
    assertEquals(List.of("next", "a", "a", "a"), callsOf("""
      parallel { loop 3 { wait 40 call "a" } } call "next"
      """, 20));
  }

  @Test
  public void parallelInsideALoopStartsItsActionsOnEveryPass() throws Exception {
    assertEquals(List.of("a", "a", "end"), callsOf("""
      loop 2 { parallel { call "a" } wait 40 } call "end"
      """, 20));
  }

  @Test
  public void parallelInsideParallelStartsItsActions() throws Exception {
    assertEquals(List.of("a", "b"), callsOf("""
      parallel { parallel { call "a" } wait 10 } wait 40 call "b"
      """, 20));
  }

  @Test
  public void jumpRepeatsFromItsLabel() throws Exception {
    List<String> calls = callsOf("""
      call "start" label "again" call "tick" wait 10 jump "again" call "never"
      """, 40);
    assertEquals("start", calls.get(0));
    assertEquals(1, java.util.Collections.frequency(calls, "start"));
    assertTrue(java.util.Collections.frequency(calls, "tick") > 3, "calls: " + calls);
    assertFalse(calls.contains("never"));
  }

  @Test
  public void jumpSkipsForwardToALaterLabel() throws Exception {
    assertEquals(List.of("a", "end"), callsOf("""
      call "a" jump "done" call "skipped" label "done" call "end"
      """, 20));
  }

  private static List<String> callsOf(String timeline, int updates) throws Exception {
    JesScene2D js = com.jvn.scripting.jes.JesLoader.load("scene \"Demo\" { timeline {" + timeline + "} }");
    List<String> calls = new ArrayList<>();
    js.setActionHandler((name, props) -> calls.add(name));
    for (int i = 0; i < updates; i++) js.update(16);
    return calls;
  }

  @Test
  public void aCallInParallelCanReplaceTheTimeline() throws Exception {
    JesScene2D js = com.jvn.scripting.jes.JesLoader.load("""
      scene "Demo" { timeline { parallel { call "restart" call "old" } } }
      """);
    List<String> calls = new ArrayList<>();
    js.setActionHandler((name, props) -> calls.add(name));
    js.registerCall("restart", props -> js.setTimeline(
        sceneFrom("scene \"S\" { timeline { call \"new\" } }").timeline));
    js.update(16);
    js.update(16);
    assertEquals(List.of("new"), calls);
  }

  @Test
  public void parallelMovesOfEachAxisDoNotDisturbEachOther() throws Exception {
    JesScene2D js = com.jvn.scripting.jes.JesLoader.load("""
      scene "Demo" {
        entity "s" { component Sprite2D { x: 0 y: 0 w: 10 h: 10 image: "a.png" } }
        timeline { parallel {
          move "s" { x: 100 dur: 100 }
          move "s" { y: 100 dur: 200 }
          scale "s" { sx: 3 dur: 100 }
          scale "s" { sy: 3 dur: 200 }
        } }
      }
      """);
    js.update(50);
    assertEquals(50.0, js.find("s").getX(), 1e-6);
    assertEquals(25.0, js.find("s").getY(), 1e-6);
    assertEquals(2.0, js.find("s").getScaleX(), 1e-6);
    assertEquals(1.5, js.find("s").getScaleY(), 1e-6);
    js.update(50);
    js.update(50);
    assertEquals(100.0, js.find("s").getX(), 1e-6);
    assertEquals(75.0, js.find("s").getY(), 1e-6);
  }

  @Test
  void replacingATimelineStopsOldCallsAndStartsAtTheFirstNewStep() throws Exception {
    for (String action : List.of(
        "call \"restart\"",
        "loop 2 { loop 1 { call \"restart\" call \"stale\" } }",
        "parallel { loop 2 { call \"restart\" call \"stale\" } }")) {
      JesScene2D scene = com.jvn.scripting.jes.JesLoader.load("scene \"Demo\" { timeline { " + action + " } }");
      List<String> calls = new ArrayList<>();
      scene.setActionHandler((name, props) -> calls.add(name));
      scene.registerCall("restart", props -> scene.setTimeline(
          sceneFrom("scene \"Next\" { timeline { call \"first\" call \"second\" } }").timeline));
      for (int i = 0; i < 4; i++) scene.update(16);
      assertEquals(List.of("first", "second"), calls, action);
    }
  }

  @Test
  void renamingDoesNotRewriteAnotherScenesTimeline() throws Exception {
    String source = """
        scene "Demo" {
          entity "hero" { component Panel2D { x: 0 y: 0 w: 10 h: 10 } }
          timeline { parallel { move "hero" { x: 20 dur: 0 } } }
        }
        """;
    JesScene2D first = com.jvn.scripting.jes.JesLoader.load(source);
    JesScene2D second = com.jvn.scripting.jes.JesLoader.load(source);
    second.setTimeline(first.exportTimeline());
    assertTrue(second.rename("hero", "knight"));
    first.update(16);
    second.update(16);
    assertEquals(20, first.find("hero").getX(), 1e-9);
    assertEquals(20, second.find("knight").getX(), 1e-9);
  }
}
