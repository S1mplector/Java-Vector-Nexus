package com.jvn.core.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VnSettingsStoreInvalidValueTest {
  @TempDir Path dir;

  @Test
  void anInvalidValueKeepsItsDefaultAndTheOthersLoad() throws Exception {
    Path file = Files.writeString(dir.resolve("settings"), "text_speed=fast\nbgm_volume=0.25\n");
    VnSettings settings = new VnSettingsStore(file.toString()).load();
    assertEquals(new VnSettings().getTextSpeed(), settings.getTextSpeed());
    assertEquals(0.25f, settings.getBgmVolume());
  }
}
