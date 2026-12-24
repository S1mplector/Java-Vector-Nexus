package com.jvn.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.core.config.ApplicationConfig;
import com.jvn.core.engine.Engine;
import com.jvn.core.vn.VnExternalCommand;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnScene;
import com.jvn.scripting.jes.runtime.JesScene2D;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RuntimeVnInteropNumberTest {

  @Test
  void jesCallKeepsWholeNumbersBeyondIntRange() {
    Map<String, Object> props = callJes("score=3000000000 debt=-3000000000");

    assertEquals(3_000_000_000L, props.get("score"));
    assertEquals(-3_000_000_000L, props.get("debt"));
  }

  @Test
  void jesCallKeepsOtherValueTypes() {
    Map<String, Object> props =
        callJes("max=2147483647 ratio=1.5 on=true name=hero huge=99999999999999999999");

    assertEquals(Integer.MAX_VALUE, props.get("max"));
    assertEquals(1.5, props.get("ratio"));
    assertEquals(true, props.get("on"));
    assertEquals("hero", props.get("name"));
    assertEquals("99999999999999999999", props.get("huge"));
  }

  private static Map<String, Object> callJes(String arguments) {
    Engine engine = new Engine(ApplicationConfig.builder().build());
    JesScene2D jes = new JesScene2D();
    Map<String, Object> received = new HashMap<>();
    jes.registerCall("record", received::putAll);
    engine.scenes().push(jes);
    VnScene vn = new VnScene(new VnScenarioBuilder("numbers").build());

    new RuntimeVnInterop(engine).handle(new VnExternalCommand("jes", "call record " + arguments), vn);
    return received;
  }
}
