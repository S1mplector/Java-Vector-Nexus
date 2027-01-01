package com.jvn.editor.ui;

import com.jvn.core.vn.VnNode;
import com.jvn.core.vn.VnNodeType;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnScene;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Relocate a preview by script and command, including the return points of nested VNS calls. */
record VnsReloadPosition(int index, List<Integer> returns) {
  static VnsReloadPosition locate(VnScene previous, VnScenario next, String script, VnsLineMap lines) {
    if (previous == null) return new VnsReloadPosition(0, List.of());
    var state = previous.getState();
    var old = previous.getScenario();
    int current = state.getCurrentNodeIndex();
    int target = match(old, current, next, script, lines);
    if (target < 0) {
      String label = old.findLabelAtOrBefore(current);
      Integer anchor = label == null ? null : next.getLabelIndex(label);
      return new VnsReloadPosition(anchor == null ? 0 : anchor, List.of());
    }
    var stack = new ArrayList<Integer>();
    for (int resume : state.getCallStackSnapshot()) {
      // Store the new address after the call so newly inserted commands there also run.
      int call = match(old, resume - 1, next, script, lines);
      if (call < 0 || next.getNode(call).getType() != VnNodeType.CALL) {
        return new VnsReloadPosition(target, List.of());
      }
      stack.add(call + 1);
    }
    return new VnsReloadPosition(target, List.copyOf(stack));
  }

  private static int match(VnScenario old, int index, VnScenario next, String script, VnsLineMap lines) {
    VnNode node = old.getNode(index);
    if (node == null || node.getSourceLine() < 1) return -1;
    String source = node.getSourceName();
    int line = node.getSourceLine();
    if (source == null || Objects.equals(script, source)) line = lines.editorLine(line);
    if (line < 1) return -1;
    int ordinal = 0;
    for (int i = index - 1; i >= 0; i--) {
      var earlier = old.getNode(i);
      if (earlier.getSourceLine() != node.getSourceLine()
          || !Objects.equals(source, earlier.getSourceName())) break;
      if (earlier.getType() == node.getType()) ordinal++;
    }
    for (int i = 0; i < next.getNodes().size(); i++) {
      VnNode candidate = next.getNode(i);
      if (candidate.getSourceLine() != line || !Objects.equals(candidate.getSourceName(), source)
          || candidate.getType() != node.getType()) continue;
      if (ordinal-- == 0) return i;
    }
    return -1;
  }
}
