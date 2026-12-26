package com.jvn.core.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.jvn.core.vn.script.VnScriptParser;
import com.jvn.core.vn.text.TextEffect;
import com.jvn.core.vn.text.TextParser;

/** In Turkish, the lower case of I is a dotless i, which no keyword contains. */
class TurkishLocaleTest {
  private final Locale before = Locale.getDefault();

  @BeforeEach
  void useTurkish() {
    Locale.setDefault(Locale.forLanguageTag("tr-TR"));
  }

  @AfterEach
  void restoreLocale() {
    Locale.setDefault(before);
  }

  @Test
  void scriptCommandsKeepTheirMeaning() throws Exception {
    VnScenario scenario = new VnScriptParser().parse(new ByteArrayInputStream("""
        @scenario turkish
        [WAIT 250]
        Narrator: Hello
        [END]
        """.getBytes(StandardCharsets.UTF_8)));

    assertEquals(VnNodeType.WAIT, scenario.getNode(0).getType());
  }

  @Test
  void runtimeCommandsKeepTheirMeaning() {
    VnScene scene = new VnScene(new VnScenarioBuilder("turkish").end().build());
    DefaultVnInterop interop = new DefaultVnInterop();

    interop.handle(new VnExternalCommand("UI", "HIDE"), scene);
    assertTrue(scene.getState().isUiHidden());
    interop.handle(new VnExternalCommand("mode", "SKIP on"), scene);
    assertTrue(scene.getState().isSkipMode());
    interop.handle(new VnExternalCommand("mode", "SKIP OFF"), scene);
    assertFalse(scene.getState().isSkipMode());
  }

  @Test
  void textTagsKeepTheirMeaning() {
    assertEquals(TextEffect.ITALIC, TextParser.parse("{I}x{/I}").get(0).getEffect());
    assertEquals(1, TextParser.controlTags("a{WAIT}b").size());
  }
}
