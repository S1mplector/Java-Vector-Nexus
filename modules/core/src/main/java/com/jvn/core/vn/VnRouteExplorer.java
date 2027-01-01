package com.jvn.core.vn;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Replays alternate choice prefixes from the scenario's entry in fresh, memory-only scenes.
 * The normal interpreter handles jumps, calls, expressions and choice conditions. No plugins,
 * saves or custom game code are loaded. A missed ending is a coverage gap, not proof of a bug.
 */
public final class VnRouteExplorer {
  private static final int MAX_ROUTES = 128;
  private static final int MAX_STEPS = 4096;
  private static final int MAX_TOTAL = 32768;
  private static final int MAX_CHOICES = 64;
  private static final int MAX_MISSED = 32;

  // Opt in only to built-ins that operate on this scene. Never execute game code, open
  // another script, run a timeline or touch the player's saves.
  private static final Set<String> ALLOWED = Set.of("var", "eval", "cond", "persistent", "hud",
      "stage", "eye_focus", "audio", "history", "char", "ui", "mode", "settings");

  private final VnScenario scenario;
  private final ArrayDeque<List<Integer>> pending = new ArrayDeque<>();
  private final Set<Integer> endings = new HashSet<>();
  private int routes;
  private int steps;
  private boolean truncated;

  private VnRouteExplorer(VnScenario scenario) {
    this.scenario = scenario;
  }

  /** Run off the UI thread. The caller should leave the scenario unchanged while this runs. */
  public static String report(VnScenario scenario) {
    if (scenario == null || scenario.getNodes().isEmpty()) return "No scenario to explore.";
    return new VnRouteExplorer(scenario).explore();
  }

  private String explore() {
    StringBuilder details = new StringBuilder();
    pending.add(List.of());
    while (!pending.isEmpty() && steps < MAX_TOTAL && !Thread.currentThread().isInterrupted()) {
      routes++;
      List<Integer> prefix = pending.removeFirst();
      List<Integer> taken = new ArrayList<>();
      String result = play(prefix, taken);
      details.append(taken.isEmpty() ? "Start" : "Choices " + taken).append(" → ").append(result).append('\n');
    }
    int missed = 0;
    for (int index = 0; index < scenario.getNodes().size(); index++) {
      VnNode node = scenario.getNode(index);
      if (node != null && node.getType() == VnNodeType.END && !endings.contains(index)) {
        if (++missed <= MAX_MISSED) details.append("Unvisited ending").append(at(index)).append('\n');
      }
    }
    if (missed > MAX_MISSED) details.append("More unvisited endings: ").append(missed - MAX_MISSED).append('\n');
    return "Routes tested: " + routes + "   Explicit endings reached: " + endings.size() + "/" + (endings.size() + missed)
        + "\nFresh start per route. Choice numbers include disabled options. External game code stops a route."
        + "\nUnvisited endings may require other starting values or more testing.\n"
        + (truncated || !pending.isEmpty() ? "Partial coverage. Exploration stopped at a limit or was interrupted.\n" : "")
        + "\n" + details;
  }

  /** Include the return stack so repeated calls from different sites are not mistaken for cycles. */
  private record Position(int index, List<Integer> stack, Map<String, Object> variables, Map<String, Object> persistent) {
    Position(VnState state) {
      this(state.getCurrentNodeIndex(), state.getCallStackSnapshot(), new HashMap<>(state.getVariables()),
          state.getPersistentStore().snapshot());
    }
  }

  private String play(List<Integer> prefix, List<Integer> taken) {
    VnState state = new VnState(new VnPersistentStore(null));
    VnScene scene = new VnScene(scenario, state, null);
    scene.setInterop(new DefaultVnInterop());
    // Stop before every command, even a generated node or an immediate self-jump.
    scene.setNodeBreakpoint(index -> true);
    scene.onEnter();
    Set<Position> seen = new HashSet<>();
    int previous = -1;
    for (int count = 0; count < MAX_STEPS && steps < MAX_TOTAL; count++) {
      steps++;
      if (Thread.currentThread().isInterrupted()) return limit("Interrupted");
      int index = state.getCurrentNodeIndex();
      VnNode node = state.getCurrentNode();
      if (node == null) return "Fell through the end of the script";
      VnNodeType type = node.getType();
      if (type == VnNodeType.END) {
        endings.add(index);
        return "End" + at(index);
      }
      if (state.getCallStackDepth() > 64) return limit("Possible recursion" + at(index));
      if (state.getVariables().size() > 512 || state.getVariables().values().stream()
          .anyMatch(v -> v instanceof String s && s.length() > 16384)) {
        return limit("Variable size limit" + at(index));
      }
      if ((index <= previous || type == VnNodeType.CHOICE) && !seen.add(new Position(state))) {
        return "Possible loop (same state)" + at(index);
      }
      previous = index;
      if (type == VnNodeType.EXTERNAL) {
        VnExternalCommand command = node.getExternalCommand();
        String provider = command == null ? "" : command.getProvider().toLowerCase(Locale.ROOT);
        if (!ALLOWED.contains(provider)) {
          return "Stopped before external command '" + provider + "'" + at(index);
        }
      }
      scene.resumeBreakpoint(true);
      if (type == VnNodeType.CHOICE) {
        if (taken.size() >= MAX_CHOICES) return limit("Choice limit" + at(index));
        int pick = taken.size() < prefix.size() ? prefix.get(taken.size()) : branch(state, node, taken);
        if (pick < 0) return "No available choice" + at(index);
        taken.add(pick);
        scene.selectChoice(pick - 1);
      } else if (!scene.isPausedAtBreakpoint() && state.getCurrentNodeIndex() == index && !scene.hasActiveError()) {
        // Dialogue and blocking waits/transitions can be advanced without a clock or renderer.
        scene.advance();
      }
      if (scene.hasActiveError()) return scene.getActiveError().getMessage() + at(index);
    }
    return limit("Step limit (possible loop)" + at(state.getCurrentNodeIndex()));
  }

  /** Take the first enabled choice now and queue one replay for each sibling. */
  private int branch(VnState state, VnNode node, List<Integer> taken) {
    int first = -1;
    for (int i = 0; i < node.getChoices().size(); i++) {
      if (!state.isChoiceAvailable(node.getChoices().get(i))) continue;
      if (first == -1) {
        first = i + 1;
      } else if (routes + pending.size() < MAX_ROUTES) {
        List<Integer> alternate = new ArrayList<>(taken);
        alternate.add(i + 1);
        pending.addLast(alternate);
      } else {
        truncated = true;
        break;
      }
    }
    return first;
  }

  private String limit(String message) {
    truncated = true;
    return message;
  }

  private String at(int index) {
    VnNode node = scenario.getNode(index);
    String label = scenario.findLabelAtOrBefore(index);
    String where = node != null && node.getSourceLine() > 0
        ? (node.getSourceName() == null ? "line " : node.getSourceName() + ":") + node.getSourceLine()
        : "node " + index;
    return " at " + where + (label == null ? "" : " (" + label + ")");
  }
}
