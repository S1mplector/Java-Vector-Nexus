package com.jvn.core.project;

import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.jvn.core.vn.Choice;
import com.jvn.core.vn.VnExternalCommand;
import com.jvn.core.vn.VnNode;
import com.jvn.core.vn.VnScenario;

/** Follows parsed VNS control flow without running the game, evaluating conditions or invoking extensions. */
final class VnsFlowCheck {
  private static final Pattern LABEL = Pattern.compile("(?i)^@?label\\s+(\\S+)$");
  private static final Pattern CONDITIONAL = Pattern.compile("(?i)\\bgoto\\s+(\\S+)$");
  private static final Pattern GOTO_SOURCE = Pattern.compile("(?i)^\\[(?:call\\s+vns\\s+)?goto\\s+(\\S+?)\\s*]$");
  private static final Pattern LOCAL_GOTO = Pattern.compile("(?i)^goto\\s+([A-Za-z_][A-Za-z0-9_.-]*)$");

  private record Step(int index, boolean subroutine) {}

  private final VnScenario scenario;
  private final ArrayDeque<Step> pending = new ArrayDeque<>();
  private final BitSet main = new BitSet();
  private final BitSet called = new BitSet();

  private VnsFlowCheck(VnScenario scenario) {
    this.scenario = scenario;
  }

  interface Findings {
    void report(int line, String label, boolean missing);
  }

  /** Only user-written declarations should get a hint. Menus and conditionals also generate labels. */
  static void inspect(VnScenario scenario, List<String> lines, Findings findings) {
    var check = new VnsFlowCheck(scenario);
    check.visit(0, false);
    while (!check.pending.isEmpty()) check.follow(check.pending.removeFirst());
    for (int i = 0; i < lines.size(); i++) {
      Matcher label = LABEL.matcher(lines.get(i).trim());
      if (!label.matches()) continue;
      Integer index = scenario.getLabelIndex(label.group(1));
      if (index != null && index < scenario.getNodes().size()
          && !check.main.get(index) && !check.called.get(index)) {
        findings.report(i + 1, label.group(1), false);
      }
    }
    // Unlike [jump], [goto] uses the runtime interop provider and bypasses parser label validation.
    for (VnNode node : scenario.getNodes()) {
      String label = localGoto(node.getExternalCommand());
      // Nodes carry a line but no source path. Avoid assigning a goto from an include to this file.
      int line = node.getSourceLine();
      if (label == null || scenario.getLabelIndex(label) != null || line < 1 || line > lines.size()) continue;
      var declaration = GOTO_SOURCE.matcher(lines.get(line - 1).trim());
      if (declaration.matches() && declaration.group(1).equals(label)) findings.report(line, label, true);
    }
  }

  private void visit(Integer index, boolean subroutine) {
    if (index == null || index < 0 || index >= scenario.getNodes().size()) return;
    BitSet reached = subroutine ? called : main;
    if (reached.get(index)) return;
    reached.set(index);
    pending.addLast(new Step(index, subroutine));
  }

  private void follow(Step step) {
    VnNode node = scenario.getNode(step.index());
    int next = step.index() + 1;
    boolean sub = step.subroutine();
    switch (node.getType()) {
      case END -> { }
      case JUMP -> visit(scenario.getLabelIndex(node.getJumpLabel()), sub);
      case CALL -> {
        // A call may return. Follow its continuation once irrespective of recursion depth.
        visit(scenario.getLabelIndex(node.getJumpLabel()), true);
        visit(next, sub);
      }
      case RETURN -> {
        if (!sub) visit(next, false); // Empty stack in VnScene.
      }
      case CHOICE -> {
        for (Choice choice : node.getChoices()) {
          String label = choice.getTargetLabel();
          visit(label == null ? Integer.valueOf(next) : scenario.getLabelIndex(label), sub);
        }
      }
      case EXTERNAL -> {
        VnExternalCommand command = node.getExternalCommand();
        String label = localGoto(command);
        if (label != null && scenario.getLabelIndex(label) != null) {
          visit(scenario.getLabelIndex(label), sub);
          return;
        }
        if (command != null && "cond".equalsIgnoreCase(command.getProvider())) {
          Matcher target = CONDITIONAL.matcher(command.getPayload().trim());
          if (target.find()) visit(scenario.getLabelIndex(target.group(1)), sub);
        }
        visit(next, sub);
      }
      default -> visit(next, sub);
    }
  }

  private static String localGoto(VnExternalCommand command) {
    if (command == null || !"vns".equalsIgnoreCase(command.getProvider())) return null;
    Matcher target = LOCAL_GOTO.matcher(command.getPayload().trim());
    return target.matches() ? target.group(1) : null;
  }
}
