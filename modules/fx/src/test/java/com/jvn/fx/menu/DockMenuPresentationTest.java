package com.jvn.fx.menu;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DockMenuPresentationTest {
  @Test void dockButtonsFitSmallAndLargeViewportsWithoutOverlapping() {
    for (double width : new double[]{480,960,1920}) for(int count:new int[]{1,4,5,8}) {
      double right=0;
      for(int i=0;i<count;i++) {
        var b=DockMenuPresentation.bounds(i,count,width,width*9/16);
        assertTrue(b.x()>=right);assertTrue(b.x()+b.width()<=width);
        assertTrue(b.contains(b.x()+b.width()/2,b.y()+b.height()/2));right=b.x()+b.width();
      }
    }
  }

  @Test void aeroIconsRenderAtDockResolutionWithTransparentCorners() throws Exception {
    for (String id : java.util.List.of("new_game", "continue", "settings", "quit")) {
      String icon = MenuTheme.tutorialAeroIcon(id);
      try (var svg = getClass().getResourceAsStream("/" + icon)) {
        assertNotNull(svg, icon);
        var image = com.jvn.branding.SvgRasterizer.render(svg, 144);
        assertEquals(0, image.getRGB(0, 0) >>> 24);
        if (id.equals("settings")) {
          // The painted gear has a hole in the middle and an opaque rim on either side.
          assertEquals(0, image.getRGB(72, 72) >>> 24);
          for (int start : new int[]{0, 72}) {
            assertTrue(java.util.stream.IntStream.range(start, start + 72)
                .anyMatch(x -> (image.getRGB(x, 72) >>> 24) == 255));
          }
        } else {
          assertEquals(255, image.getRGB(72, 72) >>> 24);
        }
      }
    }
  }

  @Test void dockRespondsToPointerAndKeyboardAndCollapsesAfterPointerLeaves() {
    var item = new GlassDockBar.DockItem("Test", null, null, true);
    var dock = new GlassDockBar(java.util.Collections.nCopies(4, item), java.awt.Color.BLUE);
    long second = 1_000_000_000L;
    var compact = dock.bounds(0);
    dock.advance(second, new java.awt.Point(dock.width / 2, 48), -1, false);
    var open = dock.bounds(0);
    assertTrue(open.getWidth() > compact.getWidth());
    dock.advance(2 * second, new java.awt.Point(-100, -100), -1, false);
    assertEquals(compact, dock.bounds(0));
    dock.advance(3 * second, null, 0, false);
    assertEquals(open, dock.bounds(0));
  }
}
