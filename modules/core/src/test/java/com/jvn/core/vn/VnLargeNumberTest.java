package com.jvn.core.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.jvn.core.vn.save.VnSaveManager;

class VnLargeNumberTest {
  private final VnScene scene = new VnScene(new VnScenarioBuilder("numbers").dialogue("N", "Line").end().build());
  private final DefaultVnInterop interop = new DefaultVnInterop();

  @ParameterizedTest
  @CsvSource({
      "inc gold 1, 2147483648",
      "inc gold 3000000000, 5147483647",
      "dec gold 5000000000, -2852516353",
      "mul gold 2, 4294967294",
      "div gold 0.5, 4294967294"
  })
  void arithmeticBeyondIntRangeDoesNotWrap(String command, long expected) {
    run("set gold 2147483647");
    run(command);

    assertEquals((Object) expected, gold());
  }

  @Test
  void ordinaryWholeNumbersStayIntegers() {
    run("set gold 10");
    run("inc gold 5");

    assertEquals(Integer.valueOf(15), gold());
  }

  @Test
  void valuesTooLargeForExactWholeNumbersStayDecimal() {
    run("set gold 1000000000000");
    run("mul gold 1000000000000");

    assertEquals(1e24, gold());
  }

  @Test
  void largeLiteralsAreNumbersInConditions() {
    run("set gold 3000000000");

    assertEquals(3_000_000_000L, gold());
    assertTrue(VnConditionEvaluator.evaluate("gold > 5", scene.getState().getVariables()));
  }

  @Test
  void aNumberTooLargeForADecimalDoesNotBreakTheSave(@TempDir Path saves) throws Exception {
    VnSaveManager manager = new VnSaveManager(saves.toString());
    run("set gold 1.0e308");
    run("mul gold 10");
    run("set name Ann");

    manager.save(scene.getState(), "overflow");

    assertEquals("Ann", manager.load("overflow").getVariables().get("name"));
    assertEquals(Double.POSITIVE_INFINITY, manager.load("overflow").getVariables().get("gold"));
    manager.save(scene.getState(), "overflow");
  }

  @Test
  void largeNumbersSurviveASave(@TempDir Path saves) throws Exception {
    VnSaveManager manager = new VnSaveManager(saves.toString());
    run("set gold 3000000000");
    scene.getState().setVariable("huge", 1e24);

    manager.save(scene.getState(), "large");

    assertEquals(3_000_000_000L, manager.load("large").getVariables().get("gold"));
    assertEquals(1e24, manager.load("large").getVariables().get("huge"));
  }

  @Test
  void wholeNumbersStillReadAsWholeAfterLoadingASave(@TempDir Path saves) throws Exception {
    VnSaveManager manager = new VnSaveManager(saves.toString());
    run("set gold 15");
    scene.getState().setVariable("ratio", 1.5);
    manager.save(scene.getState(), "whole");

    manager.applyToState(manager.load("whole"), scene.getState());

    assertEquals("15 gold, 1.5",
        VnTextFormatter.format("${gold} gold, ${ratio}", scene.getState().getVariables()));
  }

  @Test
  void persistentNumbersDoNotWrapAndSurviveReload(@TempDir Path directory) {
    Path file = directory.resolve("persistent.json");
    VnPersistentStore store = new VnPersistentStore(file);
    store.add("gold", 3_000_000_000d);
    assertEquals(3_000_000_000L, store.get("gold"));

    VnPersistentStore reloaded = new VnPersistentStore(file);
    reloaded.load();

    assertEquals(3_000_000_000L, reloaded.get("gold"));
  }

  private void run(String payload) {
    interop.handle(new VnExternalCommand("var", payload), scene);
  }

  private Object gold() {
    return scene.getState().getVariables().get("gold");
  }

  @Test
  void overflowingFloatDoesNotMakeTheSlotUnreadable(@TempDir Path saves) throws Exception {
    VnSaveManager manager = new VnSaveManager(saves.toString());
    scene.getState().setVariable("speed", Float.NEGATIVE_INFINITY);
    manager.save(scene.getState(), "float");
    assertEquals(Double.NEGATIVE_INFINITY, manager.load("float").getVariables().get("speed"));
  }
}
