package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

/** The scan that continues from line to line has to agree with reading the script from the top each time. */
class VisibleCharacterScanTest {
  private static final String SCRIPT = """
      @character a "A" scale=1.2
      @position spot 0.3 0.8
      @displaypreset duo
      a = left
      b = spot
      @label start
      [show a spot happy]
      A: Hello
      [showpreset duo]
      timeline {
        move "a" { x: 5 dur: 100 }
      }
      [show b far_right neutral slot=second z=3]
      @position spot 0.6 0.2
      A: The spot has moved
      [move a spot]
      @character a "A" scale=2
      [hide b]
      # comment
      @external character c show right sad
      @displaypreset duo
      c = center

      A: Bye
      @label end
      [hide a]
      """;

  @Test
  void agreesWithAFreshReadAtEveryLine() {
    var scan = new PuppeteerLauncherPanel.VisibleCharacterScan(SCRIPT);
    for (int line = 0; line < lineCount(); line++) assertSameAsFresh(scan, line);
  }

  @Test
  void agreesWithAFreshReadWhenSkippingLinesOrGoingBack() {
    int count = lineCount();
    for (int first = 0; first < count; first++) {
      for (int second = 0; second < count; second++) {
        var scan = new PuppeteerLauncherPanel.VisibleCharacterScan(SCRIPT);
        assertSameAsFresh(scan, first);
        assertSameAsFresh(scan, second);
      }
    }
  }

  @Test
  void ignoresAMoveToAnUnknownPosition() {
    String script = """
        @external character b show left happy
        @external character b move somewhere
        """;

    var characters = PuppeteerLauncherPanel.resolveSnapshot(script, 1).characters;

    assertEquals(1, characters.size());
    assertEquals("left", characters.get(0).position);
    assertEquals("happy", characters.get(0).expression);
  }

  private static int lineCount() {
    return SCRIPT.split("\n", -1).length;
  }

  private static void assertSameAsFresh(PuppeteerLauncherPanel.VisibleCharacterScan scan, int line) {
    assertEquals(
        describe(PuppeteerLauncherPanel.resolveSnapshot(SCRIPT, line).characters),
        describe(scan.charactersAt(line)),
        "Characters at line " + line);
  }

  private static List<String> describe(List<PuppeteerLauncherPanel.CharacterEntry> characters) {
    return characters.stream()
        .map(c -> String.join(",", c.characterId, c.position, c.expression, c.displaySlot,
            String.valueOf(c.atLine), String.valueOf(c.scale), String.valueOf(c.positionX),
            String.valueOf(c.positionY), String.valueOf(c.customPosition), String.valueOf(c.layerOrder)))
        .toList();
  }
}
