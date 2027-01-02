package com.jvn.core.vn.save;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.vn.Choice;
import com.jvn.core.vn.VnNode;
import com.jvn.core.vn.VnNodeType;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.VnState;
import com.jvn.core.vn.script.VnScriptParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Loads saves into a script that was changed after saving, as happens when a player updates a released game. Each test
 * writes a real save file with one script and applies it to another.
 */
class SavePatchedScriptTest {
  private static final String STORY = """
      @scenario story
      @character a "Aria"
      @background room "room.png"
      @label start
      [background room]
      a: One.
      a: Two.
      a: Three.
      a: Four.
      @label later
      a: Five.
      a: Six.
      [end]
      """;

  @TempDir Path saves;

  @Test void linesAddedEarlierDontMoveThePlayer() throws Exception {
    assertEquals("Four.", lineAfterPatch(STORY, "Four.",
        STORY.replace("a: One.\n", "a: One.\na: New A.\na: New B.\n")));
  }

  @Test void linesRemovedEarlierDontMoveThePlayer() throws Exception {
    assertEquals("Four.", lineAfterPatch(STORY, "Four.", STORY.replace("a: One.\na: Two.\n", "")));
  }

  @Test void commandsAddedEarlierDontMoveThePlayer() throws Exception {
    assertEquals("Six.", lineAfterPatch(STORY, "Six.",
        STORY.replace("a: Two.\n", "[wait 200]\na: Two.\n[set seen true]\n")));
  }

  @Test void correctedLineIsFoundByItsPlace() throws Exception {
    assertEquals("Three!", lineAfterPatch(STORY, "Three.", STORY.replace("Three.", "Three!")));
    assertEquals("Three!", lineAfterPatch(STORY, "Three.",
        STORY.replace("Three.", "Three!").replace("a: One.\n", "a: Zero.\na: One.\n")));
  }

  @Test void removedLineContinuesWithTheNextOne() throws Exception {
    assertEquals("Four.", lineAfterPatch(STORY, "Three.", STORY.replace("a: Three.\n", "")));
  }

  @Test void rewrittenPassageStartsAtItsBeginning() throws Exception {
    assertEquals("Other A.", lineAfterPatch(STORY, "Four.",
        STORY.replace("a: Three.\na: Four.\n", "a: Other A.\na: Other B.\na: Other C.\n")));
  }

  @Test void movedSectionIsFollowed() throws Exception {
    String moved = STORY.replace("@label later\na: Five.\na: Six.\n", "")
        .replace("@label start\n", "@label later\na: Five.\na: Six.\n@label start\n");
    assertEquals("Six.", lineAfterPatch(STORY, "Six.", moved));
  }

  @Test void repeatedLinesAreToldApartByTheirNeighbors() throws Exception {
    String story = "@scenario s\nA: First.\nA: ...\nA: Second.\nA: ...\nA: Third.\n[end]\n";
    VnScenario before = parse(story);
    VnScenario after = parse(story.replace("A: First.\n", "A: Zero.\nA: ...\nA: First.\n"));
    int secondDots = indexOf(before, "Second.") + 1;
    VnState loaded = patch(stateAt(before, secondDots), after);
    assertEquals(indexOf(after, "Second.") + 1, loaded.getCurrentNodeIndex());
  }

  @Test void translatedScriptKeepsPositionAndReadText() throws Exception {
    VnScenario english = parse(STORY);
    VnState state = stateAt(english, indexOf(english, "Four."));
    for (int i = 0; i <= state.getCurrentNodeIndex(); i++) state.markNodeAsRead(i);
    VnState loaded = patch(state, parse(STORY.replace("One.", "Eins.").replace("Two.", "Zwei.")
        .replace("Three.", "Drei.").replace("Four.", "Vier.").replace("Five.", "Fünf.").replace("Six.", "Sechs.")));
    assertEquals("Vier.", line(loaded));
    assertEquals(state.getReadNodes(), loaded.getReadNodes());
  }

  @Test void onlyTextThePlayerSawCountsAsRead() throws Exception {
    VnScenario before = parse(STORY);
    VnState state = stateAt(before, indexOf(before, "Three."));
    for (int i = 0; i <= state.getCurrentNodeIndex(); i++) state.markNodeAsRead(i);
    VnScenario after = parse(STORY.replace("a: One.\n", "a: One.\na: New A.\na: New B.\n"));
    VnState loaded = patch(state, after);
    for (String seen : List.of("One.", "Two.", "Three.")) assertTrue(loaded.isNodeRead(indexOf(after, seen)), seen);
    for (String added : List.of("New A.", "New B.", "Four.")) {
      assertFalse(loaded.isNodeRead(indexOf(after, added)), added);
    }
  }

  @Test void callReturnsToTheSamePlace() throws Exception {
    String story = """
        @scenario calls
        A: Before.
        [call aside]
        A: After.
        [end]
        @label aside
        A: Inside.
        [return]
        """;
    VnScene scene = new VnScene(parse(story));
    scene.onEnter();
    scene.getState().advance();
    scene.onEnter();
    assertEquals("Inside.", line(scene.getState()));

    VnState loaded = patch(scene.getState(),
        parse(story.replace("A: Before.\n", "A: Zero.\nA: Before.\n").replace("A: After.\n", "A: Added.\nA: After.\n")));
    assertEquals("Inside.", line(loaded));
    loaded.setCurrentNodeIndex(loaded.popCallStack());
    assertEquals("Added.", line(loaded));
  }

  @Test void choicesAndScreensAreFound() throws Exception {
    String story = """
        @scenario screens
        [screen show status title=Status text=Open]
        A: Pick.
        > Left -> left
        > Right -> right
        @label left
        [end]
        @label right
        [end]
        """;
    VnScenario before = parse(story);
    VnScene scene = new VnScene(before);
    scene.setInterop(new com.jvn.core.vn.DefaultVnInterop());
    scene.onEnter();
    VnState state = scene.getState();
    assertTrue(state.hasOverlayScreens());
    state.setCurrentNodeIndex(indexOf(before, VnNodeType.CHOICE));

    VnState loaded = patch(state, parse(story.replace("[screen", "A: Zero.\n[screen").replace("> Right", "> The right")));
    List<Choice> choices = loaded.getCurrentNode().getChoices();
    assertEquals("The right", choices.get(1).getText());
    assertTrue(loaded.hasOverlayScreens());
  }

  @Test void inlineJavaDoesNotDependOnItsLineNumber() throws Exception {
    String story = "@scenario s\n@label a\n[java]\nint x = 1;\n[/java]\nA: One.\n[end]\n";
    VnScenario before = parse(story);
    VnScenario after = parse(story.replace("@label a\n", "@label a\nA: Zero.\n"));
    VnState loaded = patch(stateAt(before, indexOf(before, VnNodeType.EXTERNAL)), after);
    assertEquals(VnNodeType.EXTERNAL, loaded.getCurrentNode().getType());
  }

  @Test void saveAtTheVeryEndStaysThere() throws Exception {
    VnScenario before = parse(STORY);
    VnScenario after = parse(STORY.replace("a: One.\n", "a: Zero.\na: One.\n"));
    VnState loaded = patch(stateAt(before, before.getNodes().size()), after);
    assertEquals(after.getNodes().size(), loaded.getCurrentNodeIndex());
  }

  @Test void savesWithoutAnOutlineKeepTheirIndex() throws Exception {
    VnScenario before = parse(STORY);
    VnSaveManager manager = new VnSaveManager(saves.toString());
    manager.save(stateAt(before, 3), "slot");
    Path file = saves.resolve("slot.json");
    String json = Files.readString(file);
    String old = json.replaceFirst("\"schemaVersion\": \\d+", "\"schemaVersion\": 12")
        .replaceFirst("\\s*\"scriptOutline\": \"[^\"]*\",", "");
    Files.writeString(file, old);

    VnSaveData data = manager.load("slot");
    assertNull(data.getScriptOutline());
    assertEquals(VnSaveData.CURRENT_SCHEMA_VERSION, data.getSchemaVersion());
    VnState loaded = new VnScene(parse(STORY.replace("a: One.\n", "a: Zero.\na: One.\n"))).getState();
    manager.applyToState(data, loaded);
    assertEquals(3, loaded.getCurrentNodeIndex());
  }

  @Test void damagedOutlineKeepsTheIndex() throws Exception {
    VnScenario scenario = parse(STORY);
    VnSaveManager manager = new VnSaveManager(saves.toString());
    manager.save(stateAt(scenario, 3), "slot");
    for (String damaged : List.of("", "AAA", "not base64!")) {
      VnSaveData data = manager.load("slot");
      data.setScriptOutline(damaged);
      VnState loaded = new VnScene(scenario).getState();
      manager.applyToState(data, loaded);
      assertEquals(3, loaded.getCurrentNodeIndex(), damaged);
    }
  }

  @Test void applyingASaveTwiceGivesTheSamePlace() throws Exception {
    VnScenario before = parse(STORY);
    VnSaveManager manager = new VnSaveManager(saves.toString());
    manager.save(stateAt(before, indexOf(before, "Four.")), "slot");
    VnSaveData data = manager.load("slot");
    VnState loaded = new VnScene(parse(STORY.replace("a: One.\n", "a: Zero.\na: One.\n"))).getState();
    manager.applyToState(data, loaded);
    manager.applyToState(data, loaded);
    assertEquals("Four.", line(loaded));
  }

  private String lineAfterPatch(String before, String at, String after) throws Exception {
    VnScenario scenario = parse(before);
    return line(patch(stateAt(scenario, indexOf(scenario, at)), parse(after)));
  }

  /** Saves the state to a file and loads it into another version of its script. */
  private VnState patch(VnState state, VnScenario after) throws Exception {
    VnSaveManager manager = new VnSaveManager(saves.toString());
    manager.save(state, "slot");
    VnState loaded = new VnScene(after).getState();
    manager.applyToState(manager.load("slot"), loaded);
    return loaded;
  }

  private static VnState stateAt(VnScenario scenario, int index) {
    VnState state = new VnScene(scenario).getState();
    state.setCurrentNodeIndex(index);
    return state;
  }

  private static VnScenario parse(String script) throws IOException {
    return new VnScriptParser().parseFromString(script);
  }

  private static String line(VnState state) {
    VnNode node = state.getCurrentNode();
    return node == null || node.getDialogue() == null ? String.valueOf(node == null ? null : node.getType())
        : node.getDialogue().getText();
  }

  private static int indexOf(VnScenario scenario, String text) {
    List<VnNode> nodes = scenario.getNodes();
    for (int i = 0; i < nodes.size(); i++) {
      if (nodes.get(i).getDialogue() != null && nodes.get(i).getDialogue().getText().equals(text)) return i;
    }
    throw new AssertionError("No line " + text);
  }

  private static int indexOf(VnScenario scenario, VnNodeType type) {
    List<VnNode> nodes = scenario.getNodes();
    for (int i = 0; i < nodes.size(); i++) if (nodes.get(i).getType() == type) return i;
    throw new AssertionError("No " + type);
  }
}
