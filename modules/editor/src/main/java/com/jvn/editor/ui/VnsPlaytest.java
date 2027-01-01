package com.jvn.editor.ui;

import com.jvn.core.vn.Choice;
import com.jvn.core.vn.VnNodeType;
import com.jvn.core.vn.VnScene;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Per-preview controls. Only the regular preview clock may advance the story. */
final class VnsPlaytest {
  private static final int MAX_STEPS = 20_000;
  private static final int MAX_CHOICES = 1_024;
  private static final int MAX_TRAIL = 512;
  private enum Mode { IDLE, RECORD, REPLAY, SEEK }

  // Use story identity rather than option position. Reordering options or inserting
  // dialogue is fine. A removed, ambiguous or disabled choice must stop playback.
  private record Decision(String script, String label, String text, String target) {
    static Decision of(VnScene scene, Choice choice) {
      var state = scene.getState();
      return new Decision(state.getSourceScriptName(),
          scene.getScenario().findLabelAtOrBefore(state.getCurrentNodeIndex()),
          choice.getText(), choice.getTargetLabel());
    }
  }

  private final List<Decision> tape = new ArrayList<>();
  private final List<String> trail = new ArrayList<>();
  private Mode mode = Mode.IDLE;
  private VnScene origin;
  private int targetIndex;
  private int position;
  private int steps;
  private boolean selecting;
  private String message = "";
  private boolean changed;
  private Consumer<List<String>> listener;

  void setTrailListener(Consumer<List<String>> listener) {
    this.listener = listener;
    changed = true;
  }

  void publishTrail() {
    if (changed && listener != null) {
      changed = false;
      listener.accept(List.copyOf(trail));
    }
  }

  void reset() {
    if (busy()) stop("Stopped after preview changed.");
    origin = null;
    trail.clear();
    changed = true;
  }

  void attach(VnScene scene) {
    Map<Integer, String> labels = new HashMap<>();
    scene.getScenario().getLabels().forEach((name, index) ->
        labels.merge(index, name, (a, b) -> a.compareTo(b) < 0 ? a : b));
    scene.setHistoryObserver(() -> {
      reset();
      visit(scene, scene.getScenario().findLabelAtOrBefore(scene.getState().getCurrentNodeIndex()));
    });
    scene.setChoiceObserver(choice -> accepted(scene, choice));
    scene.setNodeBreakpoint(index -> {
      if (labels.containsKey(index) || index == 0 || trail.isEmpty()) visit(scene, labels.get(index));
      if (!automatic()) return false;
      if (++steps > MAX_STEPS) {
        stop("Stopped at the playtest step limit.");
        return true;
      }
      if (mode == Mode.SEEK && origin == scene && index == targetIndex) {
        stop("Reached cursor.");
        return true;
      }
      return false;
    });
  }

  private void visit(VnScene scene, String label) {
    String script = scene.getState().getSourceScriptName();
    if (script == null || script.isBlank()) return;
    String entry = label == null ? script : script + "#" + label;
    if (!trail.isEmpty() && entry.equals(trail.getLast())) return;
    if (trail.size() == MAX_TRAIL) trail.removeFirst();
    trail.add(entry);
    changed = true;
  }

  void record() {
    tape.clear();
    mode = Mode.RECORD;
  }

  void replay() {
    if (tape.isEmpty()) return;
    mode = Mode.REPLAY;
    steps = position = 0;
  }

  void seek(VnScene scene, int index) {
    origin = scene;
    targetIndex = index;
    mode = Mode.SEEK;
    steps = 0;
  }

  void stop(String reason) {
    message = reason;
    mode = Mode.IDLE;
    origin = null;
  }

  boolean hasRecording() { return !tape.isEmpty(); }
  boolean busy() { return mode != Mode.IDLE; }
  boolean automatic() { return mode == Mode.REPLAY || mode == Mode.SEEK; }

  String status() {
    return switch (mode) {
      case RECORD -> "Recording · " + tape.size() + " choices";
      case REPLAY -> "Replaying · " + position + " of " + tape.size();
      case SEEK -> "Running to cursor · choose a route when prompted";
      case IDLE -> message;
    };
  }

  private void accepted(VnScene scene, Choice choice) {
    if (mode == Mode.RECORD) {
      tape.add(Decision.of(scene, choice));
      if (tape.size() >= MAX_CHOICES) stop("Recording full.");
    } else if (mode == Mode.REPLAY) {
      if (!selecting) stop("Replay interrupted by manual input.");
      else if (++position == tape.size()) stop("Replayed " + position + (position == 1 ? " choice." : " choices."));
    }
  }

  /** At most one player input per frame. Waits, conditions and transitions stay in the real VM. */
  void tick(VnScene scene) {
    if (!automatic() || scene == null || scene.isPausedAtBreakpoint()) return;
    if (scene.getActiveError() != null) {
      stop("Playtest stopped on a script error.");
      return;
    }
    var state = scene.getState();
    var node = state.getCurrentNode();
    if (node == null || node.getType() == VnNodeType.END) {
      stop(mode == Mode.SEEK ? "Route ended before the cursor." : "Route ended before choice " + (position + 1));
    } else if (node.getType() == VnNodeType.DIALOGUE) {
      scene.advance();
    } else if (mode == Mode.REPLAY && node.getType() == VnNodeType.CHOICE) {
      Decision expected = tape.get(position);
      int match = -1;
      for (int i = 0; i < node.getChoices().size(); i++) {
        Choice option = node.getChoices().get(i);
        if (!expected.equals(Decision.of(scene, option))) continue;
        if (match >= 0) {
          stop("Ambiguous choice · " + expected.text());
          return;
        }
        match = i;
      }
      if (match < 0 || !state.isChoiceAvailable(node.getChoices().get(match))) {
        stop("Missing or unavailable choice · " + expected.text());
        return;
      }
      selecting = true;
      try {
        scene.selectChoice(match);
      } finally {
        selecting = false;
      }
    }
  }
}
