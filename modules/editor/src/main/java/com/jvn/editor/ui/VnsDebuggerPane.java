package com.jvn.editor.ui;

import com.jvn.core.vn.VnErrorOverlay;
import com.jvn.core.vn.VnNodeType;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.VnState;
import java.util.Objects;
import java.util.TreeSet;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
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
  private final TreeSet<Integer> lines = new TreeSet<>();
  private final Hyperlink location = new Hyperlink();
  private final Label stops = new Label();
  private final TextArea inspector = new TextArea();
  private final Button back = new Button("Back");
  private final Button step = new Button("Step");
  private final Button resume = new Button("Continue");
  private long nextRefresh;

  VnsDebuggerPane(VnPreviewView preview, Supplier<String> script, IntSupplier caret,
                  IntConsumer navigate, Runnable restart) {
    this.preview = preview;
    this.script = script;
    setText("VNS debugger");
    setExpanded(false);
    setAnimated(false);
    Button toggle = new Button("Toggle breakpoint");
    toggle.setOnAction(event -> toggle(caret.getAsInt()));
    Button clear = new Button("Clear all");
    clear.setOnAction(event -> { lines.clear(); refresh(); });
    Button start = new Button("Restart preview");
    start.setOnAction(event -> { restart.run(); refresh(); });
    location.setOnAction(event -> {
      int line = targetLine(preview.debugScene(), preview.resolveVisibleError());
      if (line > 0) navigate.accept(line);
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
        else if (atDialogue(scene)) scene.advance();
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
    preview.configureDebugger(name -> Objects.equals(name, script.get()) && isExpanded(),
        lines::contains, this::pulse);
  }

  void toggle(int line) {
    if (line <= 0) return;
    setExpanded(true);
    if (!lines.remove(line)) lines.add(line);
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

  static int targetLine(VnScene scene, VnErrorOverlay error) {
    if (error != null && error.getLineNumber() > 0) return error.getLineNumber();
    var node = scene == null ? null : scene.getState().getCurrentNode();
    return node == null ? -1 : node.getSourceLine();
  }

  private void refresh() {
    VnScene scene = preview.debugScene();
    VnErrorOverlay error = preview.resolveVisibleError();
    boolean paused = scene != null && scene.isPausedAtBreakpoint();
    int line = targetLine(scene, error);
    String source = error != null && error.getSourceName() != null ? error.getSourceName()
        : scene == null ? null : scene.getState().getSourceScriptName();
    location.setText((paused ? "Paused · " : "") + (source == null ? "" : source)
        + (line > 0 ? " · Line " + line : ""));
    location.setDisable(line <= 0 || (source != null && !Objects.equals(source, script.get())));
    back.setDisable(scene == null || !scene.canRollback());
    step.setDisable(scene == null || (!paused && !atDialogue(scene)));
    resume.setDisable(!paused);
    stops.setText(lines.isEmpty() ? "F9 toggles a breakpoint at the caret. Restart to catch earlier lines."
        : "Breakpoints on lines " + lines + " · F9 to toggle");
    String text = (error == null ? "" : error.getMessage() + "\n")
        + (scene == null ? "Start a preview to inspect the story." : describe(scene.getState()));
    if (!text.equals(inspector.getText())) {
      double scroll = inspector.getScrollTop();
      inspector.setText(text);
      inspector.setScrollTop(scroll);
    }
  }

  static String describe(VnState state) {
    var node = state.getCurrentNode();
    var out = new StringBuilder("Node ").append(state.getCurrentNodeIndex())
        .append(" · ").append(node == null ? "End" : node.getType())
        .append(" · Background ").append(state.getCurrentBackgroundId())
        .append("\nVariables ").append(state.getVariables());
    state.getVisibleCharacters().forEach((position, slot) -> character(out, position, slot));
    state.getDetachedCharacters().forEach((id, detached) -> character(out, id, detached.getSlot()));
    if (!state.getDynamicGroups().isEmpty()) out.append("\nGroups ").append(state.getDynamicGroups());
    for (var screen : state.getOverlayScreens()) out.append("\nOverlay ").append(screen.getId());
    var particles = state.getActiveParticleCommand();
    if (particles != null) out.append("\nParticles ").append(particles.getPreset());
    if (state.getActiveTransition() != null) out.append("\nTransition in progress");
    if (state.getFlashAlpha() > 0) out.append("\nFlash");
    if (state.getScreenShakeMagnitude() > 0) out.append("\nScreen shake");
    return out.toString();
  }

  private static void character(StringBuilder out, Object position, VnState.CharacterSlot slot) {
    out.append("\n").append(position).append(" · ").append(slot.getCharacterId())
        .append(" · ").append(slot.getExpression()).append(" · Layer ").append(slot.getLayerOrder());
  }
}
