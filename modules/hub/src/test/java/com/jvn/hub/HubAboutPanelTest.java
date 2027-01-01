package com.jvn.hub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.hub.HubAboutPanel.Build;
import com.jvn.hub.HubAboutPanel.Revision;
import java.awt.Container;
import java.awt.Dimension;
import java.util.Arrays;
import java.util.stream.Stream;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import org.junit.jupiter.api.Test;

class HubAboutPanelTest {
  @Test
  void reportsOnlyKnownRevisionAndUpdateInformation() {
    assertEquals("", new Revision("", "", -1).description());
    assertEquals("Update status unavailable", new Revision("", "", -1).updateStatus());
    assertEquals("a123456", new Revision("HEAD", "a123456", 0).description());
    assertEquals("Up to date with origin/stable", new Revision("stable", "a123456", 0).updateStatus());
    assertEquals("1 new commit on origin/stable", new Revision("stable", "a123456", 1).updateStatus());
    assertEquals("2 new commits on origin/stable", new Revision("stable", "a123456", 2).updateStatus());
  }

  @Test
  void versionAndUpdateStatusFitWhenGitFinishesAfterLayout() throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      double original = HubUiScale.activeUiScale;
      try {
        for (double scale : new double[] {0.75, 1.0, 1.85}) {
          HubUiScale.activeUiScale = scale;
          var panel = new HubAboutPanel(new Build("v0.11.0", "Running from source", "/engine", false, false, ""));
          Dimension compact = panel.getPreferredSize();
          panel.setSize(compact);
          layout(panel);
          assertFalse(button(panel, "Copy info").isEnabled());
          panel.setRevision(new Revision("stable", "a1234567", 0));
          layout(panel);
          assertTrue(button(panel, "Copy info").isEnabled());
          assertEquals(compact, panel.getPreferredSize());
          for (String text : new String[] {"v0.11.0", "a1234567", "Up to date"}) {
            JLabel line = children(panel, JLabel.class)
                .filter(l -> l.getText() != null && l.getText().contains(text)).findFirst().orElseThrow();
            int width = line.getFontMetrics(line.getFont()).stringWidth(line.getText());
            if (line.getIcon() != null) width += line.getIcon().getIconWidth() + line.getIconTextGap();
            assertTrue(width <= line.getWidth(), line.getText());
          }
        }
      } finally {
        HubUiScale.activeUiScale = original;
      }
    });
  }

  @Test
  void localDetailsWrapAndStayOutOfTheSupportSummary() throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      String path = "/home/" + "x".repeat(200) + "/engine";
      var panel = new HubAboutPanel(new Build("v1.2.3", "Packaged build", path, true, true, "-Pkey=private"));
      panel.setRevision(new Revision("", "", -1));
      Dimension compact = panel.getPreferredSize();
      var scroll = children(panel, JScrollPane.class).findFirst().orElseThrow();
      assertFalse(scroll.isVisible());
      button(panel, "Show details").doClick(0);
      assertTrue(scroll.isVisible());
      panel.setSize(panel.getPreferredSize());
      assertEquals(compact.width, panel.getWidth());
      assertTrue(panel.getHeight() > compact.height);
      layout(panel);
      layout(panel);

      var details = (JTextPane) scroll.getViewport().getView();
      assertFalse(details.isEditable());
      String local = details.getText();
      assertTrue(local.contains(path));
      assertTrue(local.contains("-Pkey=private"));
      try {
        int start = local.indexOf(path);
        assertTrue(details.modelToView2D(start + path.length() - 1).getY() > details.modelToView2D(start).getY());
      } catch (BadLocationException e) {
        throw new AssertionError(e);
      }
      String summary = panel.summary();
      assertTrue(summary.contains("v1.2.3"));
      assertTrue(summary.contains("Packaged build"));
      assertTrue(summary.contains("Safe Mode on"));
      assertFalse(summary.contains(path));
      assertFalse(summary.contains(System.getProperty("java.home")));
      assertFalse(summary.contains("private"));

      button(panel, "Hide details").doClick(0);
      assertFalse(scroll.isVisible());
      assertEquals(compact, panel.getPreferredSize());
    });
  }

  private static JButton button(Container root, String text) {
    return children(root, JButton.class).filter(b -> text.equals(b.getText())).findFirst().orElseThrow();
  }

  private static <T> Stream<T> children(Container root, Class<T> type) {
    return Arrays.stream(root.getComponents()).flatMap(c -> {
      if (type.isInstance(c)) return Stream.of(type.cast(c));
      return c instanceof Container child ? children(child, type) : Stream.empty();
    });
  }

  private static void layout(Container root) {
    root.doLayout();
    for (var c : root.getComponents()) if (c instanceof Container child) layout(child);
  }
}
