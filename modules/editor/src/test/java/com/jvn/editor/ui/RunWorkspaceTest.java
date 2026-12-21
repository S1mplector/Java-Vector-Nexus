package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.*;

import com.jvn.core.diagnostics.RunTelemetry;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.nio.file.Files;
import java.util.List;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TabPane;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(FxToolkitExtension.class)
class RunWorkspaceTest {
  @Test void liveSessionUpdatesTheSidebarAndSupportsReloadThroughExit() throws Exception {
    FxToolkit.runFx(() -> {
      var view = new RunConsoleView("JVN Runtime");
      try {
        var scene = new Scene(view, 980, 620);
        EditorTheme.apply(scene);
        view.applyCss();
        view.layout();
        var tabs = (TabPane) view.getCenter();
        assertEquals(List.of("Output", "Render inspector"),
            tabs.getTabs().stream().map(tab -> tab.getText()).toList());
        var session = view.prepareInspector(":runtime:run");
        var live = new StoryRuntimePane();
        live.observe(view, "lesson.vns @start");
        var panel = new Scene(live, 320, 400);
        live.applyCss();
        live.layout();
        var capture = live.lookupAll(".button").stream().filter(Button.class::isInstance)
            .map(Button.class::cast).filter(b -> "Capture assets".equals(b.getText())).findFirst().orElseThrow();
        assertTrue(capture.isDisabled());
        var state = (Label) view.lookup(".run-console-state");
        var reload = view.lookupAll(".button").stream().filter(Button.class::isInstance)
            .map(Button.class::cast).filter(button -> "Hot reload".equals(button.getText()))
            .findFirst().orElseThrow();
        assertTrue(reload.isDisabled());
        view.appendLine(new RunTelemetry("VnScene", 60, 1.2, 16777216L, 960, 540,
            1, 2, 0, 4, List.of()).encode());
        assertEquals(-1, view.gameSample().get().collectionCount());
        view.appendLine(new RunTelemetry("VnScene", 60, 1.2, 16777216L, 960, 540,
            1, 2, 0, 4, List.of(), 33554432L, 13).encode());
        assertEquals(13, view.gameSample().get().collectionCount());
        assertEquals("Running", state.getText());
        assertFalse(reload.isDisabled());
        assertFalse(capture.isDisabled());
        capture.fire();
        assertEquals("Render inspector", tabs.getSelectionModel().getSelectedItem().getText());
        assertTrue(Files.exists(session.resolve(RunTelemetry.INVENTORY_REQUEST)));
        reload.fire();
        assertTrue(Files.exists(session.resolve(RunTelemetry.RELOAD)));
        view.onProcessExit(0);
        assertEquals("Finished", state.getText());
        assertTrue(reload.isDisabled());
        assertTrue(capture.isDisabled());
        assertFalse(Files.exists(session));
      } finally {
        view.dispose();
      }
      return null;
    });
  }
}
