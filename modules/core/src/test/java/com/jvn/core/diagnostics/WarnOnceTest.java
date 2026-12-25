package com.jvn.core.diagnostics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.jvn.core.vn.DefaultVnInterop;
import com.jvn.core.vn.VnExternalCommand;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnScene;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class WarnOnceTest {
  private final ListAppender<ILoggingEvent> log = new ListAppender<>();
  private final Logger logger = (Logger) LoggerFactory.getLogger(WarnOnce.class);

  @BeforeEach
  void listen() {
    WarnOnce.reset();
    log.start();
    logger.addAppender(log);
  }

  @AfterEach
  void stopListening() {
    logger.detachAppender(log);
    WarnOnce.reset();
  }

  @Test
  void warnsOnceAboutTheSameMistake() {
    for (int frame = 0; frame < 3; frame++) assertEquals(0.5, WarnOnce.number("abc", 0.5, "The size"));
    assertEquals(List.of("The size cannot be 'abc'; using 0.5 instead"), messages());
    WarnOnce.number("abd", 0.5, "The size");
    assertEquals(2, messages().size());
  }

  @Test
  void validAndMissingNumbersGiveNoWarning() {
    assertEquals(2.5, WarnOnce.number(" 2.5 ", 1, "x"));
    assertEquals(1, WarnOnce.number(null, 1, "x"));
    assertEquals(7, WarnOnce.wholeNumber(" ", 7, "x"));
    assertEquals(List.of(), messages());
  }

  @Test
  void aValueThatKeepsChangingCannotFillTheLog() {
    for (int i = 0; i < 2000; i++) WarnOnce.invalid("x", "bad" + i, 0);
    assertTrue(messages().size() <= 500);
  }

  @Test
  void scriptsKeepTheirResultsAndMistakesAreReported() {
    VnScene scene = new VnScene(new VnScenarioBuilder("demo").end().build());
    var variables = scene.getState().getVariables();
    for (String command : List.of("set n 10", "inc n", "dec n 3", "mul n 6", "div n 4")) run(scene, "var", command);
    assertEquals(12, variables.get("n"));
    run(scene, "var", "inc missing 2");
    assertEquals(2, variables.get("missing"));
    run(scene, "settings", "volume bgm 0.25");
    run(scene, "settings", "textspeed 33");
    assertEquals(List.of(), messages());

    run(scene, "var", "inc n lots");
    assertEquals(13, variables.get("n"));
    run(scene, "var", "div n 0");
    assertEquals(13, variables.get("n"));
    run(scene, "settings", "volume bgm loud");
    assertEquals(0.25f, scene.getState().getSettings().getBgmVolume());
    run(scene, "settings", "textspeed fast");
    assertEquals(33, scene.getState().getSettings().getTextSpeed());
    run(scene, "cond", "if n >>> 3 goto end");
    assertEquals(5, messages().size(), () -> messages().toString());
  }

  private static void run(VnScene scene, String provider, String payload) {
    new DefaultVnInterop().handle(new VnExternalCommand(provider, payload), scene);
  }

  private List<String> messages() {
    return log.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
  }
}
