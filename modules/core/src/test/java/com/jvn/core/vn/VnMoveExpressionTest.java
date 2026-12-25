package com.jvn.core.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.core.vn.script.VnScriptParser;
import org.junit.jupiter.api.Test;

class VnMoveExpressionTest {
  /** The character has no "neutral" picture, so falling back to it would hide the character. */
  private static VnScene scene(String commands) throws Exception {
    return new VnScene(new VnScriptParser().parseFromString("""
        @character ginger "Ginger"
        @charimg ginger happy happy.png
        @charimg ginger sad sad.png
        @label start
        %s
        @label later
        ginger: Done.
        [end]
        """.formatted(commands)));
  }

  private static String expressionAfter(String commands) throws Exception {
    VnScene scene = scene(commands);
    scene.onEnter();
    for (int i = 0; i < 100; i++) scene.update(50);
    return scene.getState().getVisibleCharacters().values().iterator().next().getExpression();
  }

  @Test
  void moveWithoutAnExpressionKeepsTheCurrentOne() throws Exception {
    for (String global : new String[] {"", "[char ginger global on]\n"}) {
      assertEquals("happy", expressionAfter(global + "[show ginger left happy]\n[move ginger right 100]"));
      assertEquals("happy", expressionAfter(
          global + "[show ginger left happy]\n[move ginger right 100]\n[wait 200]\n[move ginger left linear 100]"));
      assertEquals("sad", expressionAfter(global + "[show ginger left happy]\n[move ginger right sad 100]"));
    }
  }

  @Test
  void movingADisplaySlotKeepsItsExpression() throws Exception {
    assertEquals("happy", expressionAfter("[show ginger left happy slot=face]\n[move slot=face right 100]"));
  }

  @Test
  void startingLaterInTheScriptGivesTheSameExpression() throws Exception {
    VnScene scene = scene("[show ginger left happy]\n[move ginger right 100]");
    scene.preflightState(scene.getScenario().getLabelIndex("later"));
    assertEquals("happy", scene.getState().getVisibleCharacters().values().iterator().next().getExpression());
  }
}
