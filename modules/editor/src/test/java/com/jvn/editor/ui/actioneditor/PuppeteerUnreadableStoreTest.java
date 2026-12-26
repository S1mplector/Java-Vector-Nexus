package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.core.vn.VnEyeFocusProfileStore;
import java.nio.charset.StandardCharsets;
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

  @Test
  void closingAfterAnUnreadableEyeFocusFileKeepsACopy() throws Exception {
    Path file = Files.createDirectories(project.resolve("config/puppeteer")).resolve("eye-focus.properties");
    String saved = "profile.count=1\nprofile.0.character=lily\nprofile.0.sourceAnchor=\\user\n";
    Files.writeString(file, saved);
    VnEyeFocusProfileStore.save(project.toFile(), VnEyeFocusProfileStore.load(project.toFile()));
    assertEquals(saved, Files.readString(file.resolveSibling(file.getFileName() + ".corrupt")));
  }

  @Test
  void savingAPresetAfterAnUnreadablePresetFileKeepsACopy() throws Exception {
    Path file = project.resolve(PuppeteerEasingPresetStore.CONFIG_PATH);
    Files.createDirectories(file.getParent());
    byte[] saved = "preset.001.name=Caf\u00e9\npreset.001.spec=linear\n".getBytes(StandardCharsets.ISO_8859_1);
    Files.write(file, saved);
    PuppeteerEasingPresetStore.save(project.toFile(), PuppeteerEasingPresetStore.load(project.toFile()));
    assertArrayEquals(saved, Files.readAllBytes(file.resolveSibling(file.getFileName() + ".corrupt")));
  }

  @Test
  void closingDoesNotDeleteARigThatBecameUnreadableAfterOpening() throws Exception {
    AnimationProject animation = new AnimationProject();
    PuppeteerRigStore.load(project.toFile(), animation);
    Path folder = Files.createDirectories(project.resolve("config/puppeteer"));
    Path file = folder.resolve(PuppeteerRigStore.FILENAME);
    String newerRig = "rig.version=999\ntrack.count=1\ntrack.0.name=lily\n";
    Files.writeString(file, newerRig);
    PuppeteerRigStore.save(project.toFile(), animation);
    assertEquals(newerRig, Files.readString(file));
  }
}
