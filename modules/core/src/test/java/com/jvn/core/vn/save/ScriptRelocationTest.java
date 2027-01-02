package com.jvn.core.vn.save;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.vn.VnNodeType;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.script.VnScriptParser;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Compares scripts directly, for what would be tedious to check through save files. */
class ScriptRelocationTest {
  @Test void equalScriptsKeepEvenInvalidIndexes() throws Exception {
    ScriptOutline script = outline(List.of("One.", "Two."));
    ScriptRelocation relocation = ScriptRelocation.between(script, outline(List.of("One.", "Two.")));
    assertTrue(relocation.isNone());
    assertEquals(99, relocation.place(99));
    assertEquals(7, relocation.placeReturn(7));
  }

  @Test void indexesThatNeverExistedStayAsTheyAre() throws Exception {
    ScriptRelocation relocation = ScriptRelocation.between(outline(List.of("One.")), outline(List.of("Zero.", "One.")));
    assertEquals(-1, relocation.place(-1));
    assertEquals(50, relocation.place(50));
    assertEquals(Set.of(1), relocation.findAll(Set.of(-1, 0, 50)));
  }

  @Test void emptyScriptsAreHandled() throws Exception {
    ScriptOutline empty = ScriptOutline.of(VnScenario.builder("empty").build());
    ScriptOutline story = outline(List.of("One.", "Two."));
    assertEquals(0, ScriptRelocation.between(story, empty).place(1));
    assertEquals(story.size(), ScriptRelocation.between(empty, story).place(0));
  }

  @Test void everyUnchangedLineIsFoundAfterRandomEdits() throws Exception {
    Random random = new Random(42);
    for (int round = 0; round < 200; round++) {
      List<String> before = new ArrayList<>();
      for (int i = 0; i < 60; i++) before.add("Line " + i + ".");
      List<String> after = new ArrayList<>(before);
      for (int edit = 0; edit < 15; edit++) {
        int at = random.nextInt(after.size());
        if (random.nextBoolean()) after.remove(at);
        else after.add(at, "New " + round + "-" + edit + ".");
      }
      ScriptRelocation relocation = ScriptRelocation.between(outline(before), outline(after));
      for (int i = 0; i < before.size(); i++) {
        int expected = after.indexOf(before.get(i));
        if (expected >= 0) assertEquals(expected, relocation.place(i), "round " + round + ", line " + i);
      }
    }
  }

  @Test void longScriptsAreComparedQuickly() throws Exception {
    List<String> before = new ArrayList<>();
    // Half of the lines are repeated everywhere, which is the hard case.
    for (int i = 0; i < 20_000; i++) before.add(i % 2 == 0 ? "Line " + i + "." : "...");
    List<String> after = new ArrayList<>(before);
    for (int i = 19_000; i > 0; i -= 50) after.add(i, "Added " + i + ".");
    ScriptOutline old = outline(before);
    ScriptOutline current = outline(after);
    ScriptRelocation relocation =
        assertTimeout(Duration.ofSeconds(5), () -> ScriptRelocation.between(old, current));
    for (int i = 0; i < before.size(); i += 2) assertEquals(after.indexOf(before.get(i)), relocation.place(i));
  }

  @Test void repetitiveScriptsDontTakeForever() throws Exception {
    List<String> before = new ArrayList<>();
    List<String> after = new ArrayList<>();
    for (int i = 0; i < 20_000; i++) {
      before.add(i % 3 == 0 ? "..." : "Hm.");
      after.add(i % 5 == 0 ? "..." : "Hm.");
    }
    after.remove(0);
    ScriptOutline old = outline(before);
    ScriptOutline current = outline(after);
    ScriptRelocation relocation =
        assertTimeout(Duration.ofSeconds(5), () -> ScriptRelocation.between(old, current));
    for (int i = 0; i <= old.size(); i++) assertTrue(relocation.place(i) <= current.size());
  }

  @Test void presentationDetailsDontMakeALineNew() throws Exception {
    String story = "@scenario s\n@character a \"Aria\"\n[show a left happy]\na: Hello.\n[wait 100]\n[end]\n";
    String changed = story.replace("Aria", "Aria Vale").replace("left happy", "right sad").replace("100", "900");
    assertEquals(ScriptOutline.of(parse(story)), ScriptOutline.of(parse(changed)));
  }

  @Test void outlineSurvivesEncoding() throws Exception {
    ScriptOutline script = outline(List.of("One.", "Zwei – schön."));
    assertEquals(script, ScriptOutline.decode(script.encode()));
    assertNull(ScriptOutline.decode(null));
    assertNull(ScriptOutline.decode(" "));
  }

  /**
   * If this fails, existing saves no longer recognize the steps of their own script. Only accept a new value together
   * with a new schema version, and read older outlines the old way.
   */
  @Test void formatInSaveFilesStaysTheSame() throws Exception {
    String story = """
        @scenario s
        @character a "Aria"
        @background room "room.png"
        [background room]
        [show a left happy]
        a: Hello.
        [set seen true]
        > Stay -> end
        > Go -> end
        @label end
        [end]
        """;
    assertEquals("Fa1p0CWyo8AGuHlqbwfC0ggzs2h4AAAA", ScriptOutline.of(parse(story)).encode());
  }

  @Test void allStepTypesFitIntoAnOutline() {
    assertTrue(VnNodeType.values().length <= 32);
  }

  private static ScriptOutline outline(List<String> lines) throws IOException {
    StringBuilder script = new StringBuilder("@scenario s\n");
    for (String line : lines) script.append("A: ").append(line).append('\n');
    return ScriptOutline.of(parse(script.toString()));
  }

  private static VnScenario parse(String script) throws IOException {
    return new VnScriptParser().parseFromString(script);
  }
}
