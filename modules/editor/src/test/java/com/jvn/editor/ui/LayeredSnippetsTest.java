package com.jvn.editor.ui;

import java.io.File;
import java.util.List;

import com.jvn.editor.ui.LayeredSnippets.LayerSelection;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LayeredSnippetsTest {
  private static LayerSelection layer(String group, String label, String layerId) {
    String path = "characters/hero/" + group + "_" + label + ".png";
    return new LayerSelection(group, new LayerOption(label, group, path, new File(path), 0, layerId));
  }

  @Test
  void declaresEachLayerAndRefersToDeclaredOnesById() {
    var snippet = LayeredSnippets.buildCharpresetSnippet("hero", "happy", "fallback.png",
        List.of(layer("body", "base", "torso"), layer("eyes", "open", "")));
    assertEquals("""
        @charlayer hero torso characters/hero/body_base.png
        @charlayer hero eyes_open characters/hero/eyes_open.png
        """, snippet.declarations());
    assertEquals("@charpreset hero happy $torso | $eyes=open", snippet.presetLine());
    assertEquals("[show hero center $torso+$eyes=open]",
        LayeredSnippets.buildInlineCompositeShowSnippet("hero", snippet, "happy"));
  }

  @Test
  void repeatedLayersGetTheirOwnIds() {
    var snippet = LayeredSnippets.buildCharpresetSnippet("hero", "happy", "fallback.png",
        List.of(layer("body", "base", "torso"), layer("body", "base", "torso")));
    assertEquals(List.of("torso", "torso_2"), snippet.layerRefs());
  }

  @Test
  void usesTheFallbackImageWhenNothingIsSelected() {
    var snippet = LayeredSnippets.buildCharpresetSnippet("hero", "happy", "fallback.png", List.of());
    assertEquals("@charlayer hero base fallback.png\n", snippet.declarations());
    assertEquals("@charpreset hero happy $base", snippet.presetLine());
  }
}
