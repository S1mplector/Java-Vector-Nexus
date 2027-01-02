package com.jvn.hub;

import com.jvn.artwork.CommandIcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import javax.swing.JMenuItem;
import javax.swing.ToolTipManager;
import org.junit.jupiter.api.Test;

class JvnHubAeroHelpIconTest {
  @Test
  void contextHelpIndicatorFollowsGlobalTooltipVisibility() {
    boolean previous = ToolTipManager.sharedInstance().isEnabled();
    JMenuItem item = new JMenuItem("Render Pipeline");
    item.setToolTipText("Configure rendering.");
    try {
      HubMenus.configureToolTipManager(true);
      assertTrue(HubMenus.hasContextHelp(item));
      HubMenus.configureToolTipManager(false);
      org.junit.jupiter.api.Assertions.assertFalse(HubMenus.hasContextHelp(item));
    } finally {
      HubMenus.configureToolTipManager(previous);
    }
  }

  @Test
  void helpUsesTheBundledWatercolorAtNativeResolution() throws IOException {
    BufferedImage painting = ImageIO.read(CommandIcon.class.getResource("watercolor/help.png"));
    int size = painting.getWidth();
    CommandIcon icon = CommandIcon.of(CommandIcon.Kind.HELP, size);
    BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
    Graphics2D graphics = image.createGraphics();
    try {
      icon.paintIcon(null, graphics, 0, 0);
    } finally {
      graphics.dispose();
    }

    int visible = 0;
    for (int y = 0; y < size; y++) {
      for (int x = 0; x < size; x++) {
        int expected = painting.getRGB(x, y);
        int actual = image.getRGB(x, y);
        assertEquals(expected >>> 24, actual >>> 24);
        if ((expected >>> 24) == 255) assertEquals(expected, actual);
        if ((actual >>> 24) > 36) visible++;
      }
    }
    assertTrue(visible > size * size / 10, "The help mark should be visible");
    assertTrue(visible < size * size * 9 / 10, "The paper should remain transparent");
  }
}
