package com.jvn.branding;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EngineBrandingTest {
  @Test void settingsLoadProjectArtAndRecoverFromUnusableFiles(@TempDir Path project) throws Exception {
    String previous = System.getProperty("jvn.assets.root");
    System.setProperty("jvn.assets.root", project.toString());
    try {
      Path file = project.resolve("assets/branding/jvn.svg");
      Files.createDirectories(file.getParent());
      assertSame(EngineBranding.logo(), EngineBranding.settingsLogo());
      String svg = """
          <svg xmlns="http://www.w3.org/2000/svg" width="200" height="60">
            <text x="10" y="50" font-size="48" fill="white" opacity="0.75">JVN</text>
          </svg>
          """;
      Files.writeString(file, svg);
      assertNotSame(EngineBranding.logo(), EngineBranding.settingsLogo());
      Files.writeString(file, svg.replace("0.75", "0.1"));
      assertSame(EngineBranding.logo(), EngineBranding.settingsLogo());
      Files.writeString(file, "<broken/>");
      assertSame(EngineBranding.logo(), EngineBranding.settingsLogo());
    } finally {
      if (previous == null) System.clearProperty("jvn.assets.root");
      else System.setProperty("jvn.assets.root", previous);
    }
  }

  @Test void rendersOfficialSvgAndUsesActualBuildVersion() {
    assertEquals(System.getProperty("jvn.test.engineVersion"), EngineBranding.version());
    assertEquals("Made with JVN (" + EngineBranding.version() + ")", EngineBranding.accessibleCredit());
    assertTrue(new String(EngineBranding.svg(), java.nio.charset.StandardCharsets.UTF_8).contains("<svg"));
    var image = EngineBranding.logo();
    assertEquals(760, image.getWidth());
    long visible = 0;
    for (int y=0;y<image.getHeight();y++) for(int x=0;x<image.getWidth();x++)
      if ((image.getRGB(x,y) >>> 24) > 64) visible++;
    assertTrue(visible > 10000, "SVG must render actual visible logo pixels");
  }
}
