package com.jvn.fx.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.vn.VnCharacter;
import com.jvn.core.vn.VnState;
import java.util.List;
import org.junit.jupiter.api.Test;

class VnEyeFocusTest {
  private static final VnCharacter HERO = VnCharacter.builder("hero")
      .addLayer("body", "body.png")
      .addLayer("eyes_4", "eyes_4.png").addLayer("eyes_5", "eyes_5.png").addLayer("eyes_6", "eyes_6.png")
      .addExpression("neutral", "body.png|eyes_5.png", List.of("body", "eyes_5"))
      .build();

  /** The hero stands at x 100 to 200, so its eyes are at x 150. */
  private static VnEyeFocus.Draw lookAt(String target, Double x, Double y) {
    VnState state = new VnState();
    state.setEyeFocusRequest(new VnState.EyeFocusRequest("hero", "neutral", target, x, y, 0, 1.0, 0.1));
    var layers = new VnCharacterLayers().spriteLayers(HERO, "neutral", "hero", List.of("body.png", "eyes_5.png"));
    return new VnEyeFocus().resolve(state, HERO, "neutral", "hero", layers, new VnSpriteBox(100, 0, 100, 100),
        id -> id.equals("friend") ? new double[] {600, 26} : null);
  }

  @Test
  void eyesTurnTowardsAPointOrAnotherCharacter() {
    assertEquals("eyes_4.png", lookAt(null, -400.0, 26.0).selectedPath());
    assertEquals("eyes_5.png", lookAt(null, 150.0, 26.0).selectedPath());

    VnEyeFocus.Draw friend = lookAt("friend", null, null);
    assertEquals("eyes_6.png", friend.selectedPath());
    assertEquals("eyes_5", friend.replacementSlotLayerId());
    assertTrue(friend.isMappedLayer("eyes_5"));
    assertFalse(friend.isMappedLayer("body"));
  }

  @Test
  void eyesAreLeftAloneWhenTheTargetIsNotOnScreen() {
    assertFalse(lookAt("stranger", null, null).active());
  }
}
