package com.jvn.hub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.BorderLayout;
import java.awt.Component;
import javax.swing.JLabel;
import org.junit.jupiter.api.Test;

/** The boxes with values below the performance graph. */
class HubMetricChipTest {
  @Test
  void longValueNeverCoversTheName() {
    JLabel value = new JLabel("Running: Run Editor (Developer Mode)");
    HubMetricChip chip = new HubMetricChip("Hub task", value);
    chip.setSize(HubUiScale.ui(130), HubUiScale.ui(24));
    chip.doLayout();

    Component name = ((BorderLayout) chip.getLayout()).getLayoutComponent(BorderLayout.WEST);
    assertEquals(name.getPreferredSize().width, name.getWidth());
    assertTrue(value.getX() >= name.getX() + name.getWidth(), "value starts at " + value.getX());
    assertTrue(value.getX() + value.getWidth() <= chip.getWidth());
  }

  @Test
  void taskNameLeavesOutTheMode() {
    assertEquals("Run Editor", HubMetricChip.taskName("Running: Run Editor (Developer Mode)"));
    assertEquals("Run Tests", HubMetricChip.taskName("Running: Run Tests (Developer + Safe Mode)"));
    assertEquals("Build (all)", HubMetricChip.taskName("Running: Build (all)"));
  }
}
