package com.jvn.core.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.jvn.core.vn.save.VnSaveManager;
import com.jvn.core.vn.script.VnScriptParser;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class VnSaveCustomPositionTest {
  @TempDir
  Path saves;

  @ParameterizedTest
  @ValueSource(strings = {"window", "at 0.33,0.8", "left"})
  void aHiddenCharacterReturnsToItsPositionAfterALoad(String position) throws Exception {
    VnScenario scenario = parse("""
        @scenario hidden_position
        @character alice "Alice"
        @position window 0.62 0.9
        [show alice %s neutral]
        [hide alice]
        Narrator: Alice has left.
        [character alice expression happy]
        Alice: I am back.
        [end]
        """.formatted(position));
    VnScene unbroken = start(scenario);
    unbroken.update(2000);
    advance(unbroken);

    VnScene before = start(scenario);
    before.update(2000);
    VnScene loaded = reload(scenario, before);
    advance(loaded);

    assertSamePlace(unbroken, loaded);
  }

  private static void assertSamePlace(VnScene expected, VnScene actual) {
    CharacterPosition want = expected.getState().getCharacterPosition("alice");
    CharacterPosition got = actual.getState().getCharacterPosition("alice");
    assertNotNull(want);
    assertNotNull(got);
    assertEquals(want.toString(), got.toString());
  }

  private VnScene reload(VnScenario scenario, VnScene scene) throws Exception {
    VnSaveManager manager = new VnSaveManager(saves.toString());
    manager.save(scene.getState(), "slot");
    VnScene loaded = new VnScene(scenario);
    loaded.setInterop(new DefaultVnInterop());
    manager.applyToState(manager.load("slot"), loaded.getState());
    return loaded;
  }

  private static VnScene start(VnScenario scenario) {
    VnScene scene = new VnScene(scenario);
    scene.setInterop(new DefaultVnInterop());
    scene.onEnter();
    return scene;
  }

  private static void advance(VnScene scene) {
    int node = scene.getState().getCurrentNodeIndex();
    for (int i = 0; i < 5 && scene.getState().getCurrentNodeIndex() == node; i++) scene.advance();
  }

  private static VnScenario parse(String script) throws Exception {
    return new VnScriptParser().parse(new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)));
  }
}
