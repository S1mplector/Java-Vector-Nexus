package com.jvn.editor.ui;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.util.List;
import javafx.scene.Group;
import javafx.scene.shape.CubicCurve;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(FxToolkitExtension.class)
class StoryPreviewTrailFxTest {
  @Test void overlayIsIndependentOfSelectionAndResetsOnRollback() throws Exception {
    FxToolkit.runFx(() -> {
      var start = new StoryTimelineView.Arc();
      start.name = "Start";
      start.script = "a.vns";
      var end = new StoryTimelineView.Arc();
      end.name = "End";
      end.script = "b.vns";
      end.x = 400;
      var step = new StoryTimelineView.Link();
      step.fromArc = start.name;
      step.toArc = end.name;
      var arcs = List.of(start, end);
      var links = List.of(step);
      var graph = new StoryGraphPane();
      graph.setModel(arcs, links);
      graph.selectArc(start.name);
      var source = card(graph, start);
      var destination = card(graph, end);
      var edge = graph.getChildren().stream().filter(child -> child.getProperties().get("link") == step)
          .map(Group.class::cast).flatMap(group -> group.getChildren().stream())
          .filter(CubicCurve.class::isInstance).map(CubicCurve.class::cast).findFirst().orElseThrow();
      var selected = source.rect.getStroke();
      var original = destination.rect.getStroke();
      var originalEdge = edge.getStroke();

      graph.showPreview(StoryPreviewTrail.resolve(arcs, links, List.of("a.vns", "b.vns")));
      assertNotEquals(selected, source.rect.getStroke());
      assertEquals(source.rect.getStroke(), edge.getStroke());
      var current = destination.rect.getStroke();
      assertNotEquals(original, current);
      assertNotEquals(source.rect.getStroke(), current);
      graph.showPreview(StoryPreviewTrail.resolve(arcs, links, List.of("a.vns")));
      assertEquals(current, source.rect.getStroke());
      assertEquals(original, destination.rect.getStroke());
      assertEquals(originalEdge, edge.getStroke());
      graph.showPreview(StoryPreviewTrail.EMPTY);
      assertEquals(selected, source.rect.getStroke());
      return null;
    });
  }

  private static StoryGraphPane.NodeView card(StoryGraphPane graph, StoryTimelineView.Arc arc) {
    return graph.getChildren().stream().filter(StoryGraphPane.NodeView.class::isInstance)
        .map(StoryGraphPane.NodeView.class::cast).filter(view -> view.arc == arc).findFirst().orElseThrow();
  }
}
