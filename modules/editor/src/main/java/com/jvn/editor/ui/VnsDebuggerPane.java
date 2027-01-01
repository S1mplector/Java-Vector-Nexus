package com.jvn.editor.ui;

import com.jvn.core.vn.VnErrorOverlay;
import com.jvn.core.vn.VnNodeType;
import com.jvn.core.vn.VnScene;
import java.util.Objects;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

/** A debugger per VNS tab. The preview owns the only update clock. */
final class VnsDebuggerPane extends TitledPane {
  private final VnPreviewView preview;
  private final Supplier<String> script;
  private final VnsCodeEditor editor;
  private final TreeSet<Integer> lines;
  private final Hyperlink location = new Hyperlink();
  private final Label stops = new Label();
  private final TextArea inspector = new TextArea();
  private final Button back = new Button("Back");
  private final Button step = new Button("Step");
  private final Button resume = new Button("Continue");
  private long nextRefresh;

  VnsDebuggerPane(VnPreviewView preview, Supplier<String> script, VnsCodeEditor editor,
                  BiConsumer<String, Integer> navigate, Runnable restart) {
    this.preview = preview;
    this.script = script;
    this.editor = editor;
    lines = editor.breakpoints();
    editor.setBreakpointAction(this::toggle);
    preview.setEditorLines(editor.lineMap(), script);
    setText("VNS debugger");
    setExpanded(false);
    setAnimated(false);
    Button toggle = new Button("Toggle breakpoint");
    toggle.setOnAction(event -> toggle(editor.getCurrentLine() + 1));
    Button clear = new Button("Clear all");
    clear.setOnAction(event -> { lines.clear(); editor.refreshMarkers(); refresh(); });
    Button start = new Button("Restart preview");
    start.setOnAction(event -> { restart.run(); refresh(); });
    location.setOnAction(event -> {
      int line = targetLine(preview.debugScene(), preview.resolveVisibleError());
      if (line > 0) navigate.accept(VnsDebuggerState.source(preview.debugScene(), preview.resolveVisibleError()), line);
    });
    back.setOnAction(event -> {
      var scene = preview.debugScene();
      if (scene != null && scene.rollback()) {
        scene.getState().setAutoPlayMode(false);
        preview.clearActiveError();
      }
      refresh();
    });
    step.setOnAction(event -> {
      var scene = preview.debugScene();
      if (scene != null) {
        if (scene.isPausedAtBreakpoint()) scene.resumeBreakpoint(true);
        else if (atDialogue(scene)) scene.stepDialogue();
      }
      refresh();
    });
    resume.setOnAction(event -> { resumeExecution(); refresh(); });
    inspector.setEditable(false);
    inspector.setPrefRowCount(5);
    inspector.setWrapText(true);
    inspector.setStyle("-fx-font-family: monospace;");
    stops.setWrapText(true);
    var actions = new FlowPane(6, 4, toggle, clear, start, back, step, resume, location);
    setContent(new VBox(4, actions, stops, inspector));
    expandedProperty().addListener((obs, old, open) -> {
      if (open) refresh();
      else resumeExecution();
    });
    preview.configureDebugger(name -> isExpanded() && Objects.equals(name, script.get()),
        line -> !lines.isEmpty() && lines.contains(editor.lineMap().editorLine(line)), this::pulse);
  }

  void toggle(int line) {
    if (line <= 0) return;
    setExpanded(true);
    if (!lines.remove(line)) lines.add(line);
    editor.refreshMarkers();
    refresh();
  }

  private void resumeExecution() {
    var scene = preview.debugScene();
    if (scene != null) scene.resumeBreakpoint(false);
  }

  private void pulse() {
    if (!isExpanded()) return;
    long now = System.nanoTime();
    if (now < nextRefresh) return;
    nextRefresh = now + 200_000_000L;
    refresh();
  }

  private static boolean atDialogue(VnScene scene) {
    var node = scene.getState().getCurrentNode();
    return node != null && node.getType() == VnNodeType.DIALOGUE;
  }

  private int targetLine(VnScene scene, VnErrorOverlay error) {
    int line = VnsDebuggerState.targetLine(scene, error);
    if (error != null && (scene == null || scene.getActiveError() != error)) return line;
    if (!Objects.equals(VnsDebuggerState.source(scene, error), script.get())) return line;
    return editor.lineMap().editorLine(line);
  }

  private void refresh() {
    VnScene scene = preview.debugScene();
    VnErrorOverlay error = preview.resolveVisibleError();
    boolean paused = scene != null && scene.isPausedAtBreakpoint();
    int line = targetLine(scene, error);
    String source = VnsDebuggerState.source(scene, error);
    location.setText((paused ? "Paused · " : "") + (source == null ? "" : source)
        + (line > 0 ? " · Line " + line : ""));
    location.setDisable(line <= 0);
    back.setDisable(scene == null || !scene.canRollback());
    step.setDisable(scene == null || (!paused && !atDialogue(scene)));
    resume.setDisable(!paused);
    String hint = lines.isEmpty() ? "Click a line number or press F9 to set a breakpoint."
        : "Breakpoints on lines " + lines + " · F9 to toggle";
    stops.setText(editor.lineMap().modified() ? "Preview uses older code. Reload or restart to apply edits.  " + hint : hint);
    String text = (error == null ? "" : error.getMessage() + "\n")
        + (scene == null ? "Start a preview to inspect the story." : VnsDebuggerState.describe(scene.getState()));
    if (!text.equals(inspector.getText())) {
      double scroll = inspector.getScrollTop();
      inspector.setText(text);
      inspector.setScrollTop(scroll);
    }
  }
}
