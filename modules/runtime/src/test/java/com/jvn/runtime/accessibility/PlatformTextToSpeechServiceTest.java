package com.jvn.runtime.accessibility;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PlatformTextToSpeechServiceTest {
  @ParameterizedTest
  @ValueSource(strings = {
      "It's here",
      "It\u2019s here",
      "\u2018Quoted\u2019 \u201atext\u201b",
      "\u2019); Write-Output injected; (\u2019",
      "$(Get-Date) `n \"double\"",
      "\u7b2c\u4e00\u7ae0"
  })
  void windowsSpeechKeepsDialogueOutOfTheScript(String text) {
    ProcessBuilder command = PlatformTextToSpeechService.windowsCommand(text);

    String encoded = command.command().getLast();
    String script = new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_16LE);
    assertEquals(PlatformTextToSpeechService.WINDOWS_SCRIPT, script);
    assertEquals(text, command.environment().get(PlatformTextToSpeechService.WINDOWS_TEXT_VARIABLE));
  }
}
