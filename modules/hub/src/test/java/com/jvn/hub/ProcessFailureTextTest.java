package com.jvn.hub;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProcessFailureTextTest {
  @Test
  void knownFailuresAreExplained() {
    assertEquals("JavaFX could not open a desktop display for this session.",
        ProcessFailureText.summarizeProcessFailure("Unable to open DISPLAY", List.of(), ""));
  }

  @Test
  void lastActionableLineIsChosenOverGradleNoise() {
    assertEquals("Could not find module x", ProcessFailureText.summarizeProcessFailure("",
        List.of("error: first", "Could not find module x", "BUILD FAILED in 2s", "> Task :a:b FAILED"), "BUILD FAILED"));
    assertEquals("", ProcessFailureText.summarizeProcessFailure("", List.of("hello"), "BUILD FAILED in 1s"));
  }

  @Test
  void onlyTheLastLinesAreRemembered() {
    List<String> lines = new ArrayList<>();
    for (int i = 0; i < 100; i++) ProcessFailureText.rememberProcessOutput(lines, " line " + i + " ");
    assertEquals(ProcessFailureText.PROCESS_OUTPUT_TAIL_LINES, lines.size());
    assertEquals("line 99", lines.getLast());
  }

  @Test
  void quotedGradleArgumentsStayTogether() {
    assertEquals(List.of("-Pname=a b", "--info", "c d"),
        HubCommands.splitExtraGradleArgs("-Pname=\"a b\" --info 'c d'"));
  }
}
