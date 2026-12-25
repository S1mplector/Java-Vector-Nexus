package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PuppeteerUnreadableStoreTest {
  @TempDir Path project;

  @Test
  void closingAfterAnUnreadableRigFileKeepsACopy() throws Exception {
    Path folder = Files.createDirectories(project.resolve("config/puppeteer"));
    AnimationProject animation = new AnimationProject();
    Path file = folder.resolve(PuppeteerRigStore.FILENAME);
    Files.writeString(file, "rig.version=999\n");
    PuppeteerRigStore.load(project.toFile(), animation);
    PuppeteerRigStore.save(project.toFile(), animation);
    assertEquals("rig.version=999\n",
        Files.readString(file.resolveSibling(file.getFileName() + ".corrupt")));
  }
}
