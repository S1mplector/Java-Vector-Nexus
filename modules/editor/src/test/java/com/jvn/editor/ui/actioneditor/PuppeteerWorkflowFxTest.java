package com.jvn.editor.ui.actioneditor;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.nio.file.Files;
import java.nio.file.Path;
import javafx.event.Event;
import javafx.scene.control.Menu;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(FxToolkitExtension.class)
class PuppeteerWorkflowFxTest {
    @Test void workflowAvailabilityFollowsSourceAndStagedPreview() throws Exception {
        FxToolkit.runFx(() -> {
            var window = new PuppeteerWindow();
            try {
                Menu menu = window.buildWorkflowMenu();
                menu.getOnShowing().handle(new Event(Menu.ON_SHOWING));
                assertTrue(menu.getItems().get(0).isDisable());
                assertTrue(menu.getItems().get(6).isDisable());
                assertTrue(menu.getItems().get(7).isDisable());
                boolean[] opened = {false};
                window.setOnOpenTimelineFile(() -> opened[0] = true);
                window.setOnUpdateSource(code -> {});
                boolean[] revealed = {false};
                window.setOnRevealSource(() -> revealed[0] = true);
                menu.getOnShowing().handle(new Event(Menu.ON_SHOWING));
                assertFalse(menu.getItems().get(0).isDisable());
                assertFalse(menu.getItems().get(6).isDisable());
                assertFalse(menu.getItems().get(7).isDisable());
                menu.getItems().get(7).fire();
                assertTrue(revealed[0]);
                menu.getItems().get(0).fire();
                assertTrue(opened[0]);
                window.previewStaged = true;
                menu.getOnShowing().handle(new Event(Menu.ON_SHOWING));
                assertTrue(menu.getItems().get(4).isDisable());
                assertTrue(menu.getItems().get(5).isDisable());
                assertTrue(menu.getItems().get(6).isDisable());
                window.previewStaged = false;
            } finally { window.close(); }
            return null;
        });
    }

    @Test void savingATimelineAgainKeepsABackupOfTheOldFile(@TempDir Path root) throws Exception {
        Path saved = root.resolve("scripts/timelines/intro.jes");
        Path backup = root.resolve("scripts/timelines/.backups/intro.jes.bak");
        FxToolkit.runFx(() -> {
            var window = new PuppeteerWindow();
            try {
                window.setProjectRoot(root.toFile());
                var save = PuppeteerWindow.class.getDeclaredMethod("saveTimelineFile", String.class, String.class);
                save.setAccessible(true);
                assertEquals(true, save.invoke(window, "intro", "first"));
                assertFalse(Files.exists(backup));
                assertEquals(true, save.invoke(window, "intro", "second"));
            } finally { PuppeteerWindows.closeWithoutSaving(window); }
            return null;
        });
        assertEquals("second", Files.readString(saved));
        assertEquals("first", Files.readString(backup));
    }
}
