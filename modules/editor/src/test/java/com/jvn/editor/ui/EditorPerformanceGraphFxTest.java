package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.nio.file.Path;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.transform.Scale;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(FxToolkitExtension.class)
class EditorPerformanceGraphFxTest {
  @Test
  void cursorSkipsEmptyHistoryAndTracksTheRingBuffer() throws Exception {
    FxToolkit.runFx(() -> {
      var graph = new EditorPerformanceGraph();
      graph.resize(320, 70);
      graph.layout();
      assertEquals(-1, graph.sampleAt(311.5));
      graph.pushSample(0.1, 0.5, 1);
      assertEquals(0, graph.sampleAt(311.5));
      assertEquals(-1, graph.sampleAt(150));
      for (int i = 0; i < 240; i++) graph.pushSample(0.1, 0.5, 1);
      assertEquals(1, graph.sampleAt(34.5));
      assertEquals(239, graph.sampleAt(311.5 - 277.0 / 239));
      assertEquals(0, graph.sampleAt(311.5));
      assertEquals(-1, graph.sampleAt(12));
      graph.resize(160, 70);
      graph.layout();
      assertEquals(1, graph.sampleAt(7.5));
      assertEquals(0, graph.sampleAt(151.5));
      return null;
    });
  }

  @Test
  void rendersHistoryAtToolbarWidth() throws Exception {
    FxToolkit.runFx(() -> {
      var graph = new EditorPerformanceGraph();
      var scene = new Scene(graph, 320, 70);
      scene.getStylesheets().add(getClass().getResource("/com/jvn/editor/editor.css").toExternalForm());
      graph.applyCss();
      graph.layout();
      for (int i = 0; i < 240; i++) {
        double spike = Math.pow(Math.max(0, Math.sin(i * 0.14)), 16);
        graph.pushSample(0.19 + 0.06 * Math.sin(i * 0.8) + 0.42 * spike,
            0.4 + (i % 68) * 0.004, 0.97 - 0.19 * spike);
      }
      var parameters = new SnapshotParameters();
      parameters.setTransform(new Scale(2, 2));
      var image = graph.snapshot(parameters, null);
      assertEquals(640, image.getWidth());
      assertEquals(140, image.getHeight());
      assertTrue(image.getPixelReader().getColor(320, 70).isOpaque());
      String output = System.getenv("JVN_GRAPH_PREVIEW");
      if (output != null) ImageIO.write(SwingFXUtils.fromFXImage(image, null), "png", Path.of(output).toFile());
      return null;
    });
  }
}
