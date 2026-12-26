package com.jvn.core.vn.rollback;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.vn.VnState;
import org.junit.jupiter.api.Test;

class VnRollbackStackTest {
  @Test
  void aNewLineAfterARollbackDropsTheRollForwardHistory() {
    VnRollbackStack stack = new VnRollbackStack(5);
    stack.push(line(0));
    stack.push(line(1));
    assertEquals(0, stack.rollback(line(1)).getNodeIndex());
    assertTrue(stack.canRollforward());

    stack.push(line(2));

    assertFalse(stack.canRollforward());
    assertNull(stack.rollforward());
  }

  @Test
  void aFullHistoryDropsItsOldestLine() {
    VnRollbackStack stack = new VnRollbackStack(3);
    for (int i = 0; i < 5; i++) stack.push(line(i));

    assertEquals(3, stack.size());
    assertEquals(4, stack.peek().getNodeIndex());
    assertEquals(3, stack.rollback(line(4)).getNodeIndex());
    assertEquals(2, stack.rollback(line(3)).getNodeIndex());
    assertNull(stack.rollback(line(2)));
  }

  private static VnRollbackEntry line(int nodeIndex) {
    VnState state = new VnState();
    state.setCurrentNodeIndex(nodeIndex);
    return VnRollbackEntry.capture(state, "Narrator", "Line " + nodeIndex);
  }
}
