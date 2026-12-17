package com.jvn.hub;

import static org.junit.jupiter.api.Assertions.*;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

class HubProcessHistoryTest {
  @Test void preservesDistinctEventsFromOneBatchAndIgnoresStackFrames() throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      var history = new HubProcessHistory();
      history.reset("Preparing Run Editor");
      for (String line : new String[] {"> Task :core:compileJava UP-TO-DATE",
          "[jvn-progress] Waiting for your decision in the license window", "... 46 more",
          "[jvn-progress] Waiting for your decision in the license window"}) {
        String event = HubProcessHistory.milestone(line);
        if (!event.isEmpty()) history.append(event);
      }
      var model = history.getModel();
      assertEquals(3, model.getSize());
      assertEquals("core – Compile Java (up to date)", model.getElementAt(1));
      assertEquals("Waiting for your decision in the license window", model.getElementAt(2));
      history.reset("Preparing Build All");
      assertEquals(1, model.getSize());
    });
  }
}
