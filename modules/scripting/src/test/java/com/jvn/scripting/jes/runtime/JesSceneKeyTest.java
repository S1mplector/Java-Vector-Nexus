package com.jvn.scripting.jes.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.core.input.Input;
import com.jvn.core.input.InputCode;
import com.jvn.scripting.jes.JesLoader;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class JesSceneKeyTest {
  @Test void escapeAndEnterFromJavaFxBothReturn() throws Exception {
    for (String key : List.of("Esc", "Enter")) {
      JesScene2D scene = JesLoader.load("""
          scene "Keys" {
            on key "ENTER" do return
            on key "ESCAPE" do return
          }
          """);
      var input = new Input();
      var returns = new ArrayList<Object>();
      scene.setInput(input);
      scene.registerCall("return", returns::add);
      input.keyDown(InputCode.key(key));
      scene.update(16);
      assertEquals(1, returns.size(), key);
    }
  }
}
