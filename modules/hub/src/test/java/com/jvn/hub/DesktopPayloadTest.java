package com.jvn.hub;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DesktopPayloadTest {
  @Test void releaseChecksCompareNumericVersionsAndIgnoreOtherProducts() {
    String feed = "/releases/tag/engine-v0.9.9< /releases/tag/engine-v0.10.2< "
        + "/releases/tag/game-v5.0.0< /releases/tag/engine-v1.0.0-rc1<";
    assertEquals("0.10.2", DesktopReleases.select(feed, "0.10.1"));
    assertNull(DesktopReleases.select(feed, "1.0.0"));
  }

  @Test void corruptOrMissingFilesFailReadiness(@TempDir Path root) throws Exception {
    Path desktop = Files.createDirectories(root.resolve(".jvn-desktop"));
    StringBuilder index = new StringBuilder();
    for (String name : java.util.List.of("editor.args", "runtime.args", "dependency.jar")) {
      Files.writeString(desktop.resolve(name), name);
      byte[] hash = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(desktop.resolve(name)));
      index.append(HexFormat.of().formatHex(hash)).append("  ").append(name).append('\n');
    }
    Files.writeString(desktop.resolve("sha256.txt"), index);
    assertTrue(PackagedHubLauncher.desktopReady(root));
    Files.writeString(desktop.resolve("dependency.jar"), "corrupt");
    assertFalse(PackagedHubLauncher.desktopReady(root));
    Files.delete(desktop.resolve("dependency.jar"));
    assertFalse(PackagedHubLauncher.desktopReady(root));
  }
}
