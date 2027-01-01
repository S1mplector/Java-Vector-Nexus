package com.jvn.editor.ui.actioneditor;

import static com.jvn.editor.ui.actioneditor.DockingTestWindow.click;
import static com.jvn.editor.ui.actioneditor.DockingTestWindow.texts;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import com.jvn.scripting.jes.runtime.JesScene2D;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Properties;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

/** The layouts under Layout &gt; Workspace Presets: those that come with Puppeteer and those a user saves. */
@ExtendWith(FxToolkitExtension.class)
class PuppeteerWorkspacePresetsFxTest {
    @TempDir Path root;

    @Test void balancedToolsFloatEveryToolbar() throws Exception {
        withWindow(w -> {
            assertEquals(List.of("Balanced Floating Tools", "Animation Controls", "Clean Preview", "Register & Export",
                "---", "Save Current Workspace...", "Saved Workspaces", "Delete Saved Workspace"),
                texts(w.menu("Layout", "Workspace Presets").getItems()));
            w.dockers("Floating Dockers", "Help", "Float");
            w.dockers("Floating Dockers", "Help", "Kill / Hide");
            choose(w, "Balanced Floating Tools");
            assertEquals("""
                floatingDocker.toolbar-audio=170.0,170.0
                floatingDocker.toolbar-diagnostics=430.0,170.0
                floatingDocker.toolbar-duration=410.0,14.0
                floatingDocker.toolbar-export=880.0,14.0
                floatingDocker.toolbar-help=560.0,170.0
                floatingDocker.toolbar-history=260.0,14.0
                floatingDocker.toolbar-keyframes=360.0,92.0
                floatingDocker.toolbar-orbit=14.0,170.0
                floatingDocker.toolbar-presets=14.0,92.0
                floatingDocker.toolbar-preview=800.0,92.0
                floatingDocker.toolbar-property=180.0,92.0
                floatingDocker.toolbar-register=620.0,14.0
                floatingDocker.toolbar-snap=660.0,92.0
                floatingDocker.toolbar-transport=14.0,14.0
                """, w.changes());
        });
    }

    @Test void animationControlsHideTheOtherFloatingToolbars() throws Exception {
        withWindow(w -> {
            choose(w, "Animation Controls");
            String placed = """
                floatingDocker.toolbar-duration=260.0,14.0
                floatingDocker.toolbar-keyframes=220.0,92.0
                floatingDocker.toolbar-orbit=14.0,170.0
                floatingDocker.toolbar-preview=700.0,92.0
                floatingDocker.toolbar-property=14.0,92.0
                floatingDocker.toolbar-snap=560.0,92.0
                floatingDocker.toolbar-transport=14.0,14.0
                """;
            assertEquals(placed, w.changes());
            choose(w, "Balanced Floating Tools");
            choose(w, "Animation Controls");
            assertEquals("expression-preview,code,toolbar-history,toolbar-presets,toolbar-audio,toolbar-register,"
                + "toolbar-export,toolbar-diagnostics,toolbar-help", w.saved("dock.hiddenItems"));
            assertTrue(w.saved().contains(placed.lines().findFirst().orElseThrow()));
        });
    }

    @Test void cleanPreviewKeepsFourToolbars() throws Exception {
        withWindow(w -> {
            choose(w, "Balanced Floating Tools");
            choose(w, "Clean Preview");
            assertEquals("expression-preview,code,toolbar-history,toolbar-duration,toolbar-presets,toolbar-property,"
                + "toolbar-keyframes,toolbar-audio,toolbar-register,toolbar-export,toolbar-diagnostics,toolbar-help",
                w.saved("dock.hiddenItems"));
            assertEquals("14.0,14.0", w.saved("floatingDocker.toolbar-transport"));
            assertEquals("260.0,14.0", w.saved("floatingDocker.toolbar-preview"));
            assertEquals("620.0,14.0", w.saved("floatingDocker.toolbar-snap"));
            assertEquals("14.0,92.0", w.saved("floatingDocker.toolbar-orbit"));
        });
    }

    @Test void registerAndExportKeepsFiveToolbars() throws Exception {
        withWindow(w -> {
            choose(w, "Balanced Floating Tools");
            choose(w, "Register & Export");
            assertEquals("expression-preview,code,toolbar-history,toolbar-duration,toolbar-presets,toolbar-property,"
                + "toolbar-keyframes,toolbar-snap,toolbar-preview,toolbar-orbit,toolbar-audio",
                w.saved("dock.hiddenItems"));
            assertEquals("14.0,14.0", w.saved("floatingDocker.toolbar-register"));
            assertEquals("310.0,14.0", w.saved("floatingDocker.toolbar-export"));
            assertEquals("470.0,14.0", w.saved("floatingDocker.toolbar-diagnostics"));
            assertEquals("610.0,14.0", w.saved("floatingDocker.toolbar-help"));
            assertEquals("14.0,92.0", w.saved("floatingDocker.toolbar-transport"));
        });
    }

    @Test void aSavedWorkspaceCanBeAppliedInAnotherWindowAndDeleted() throws Exception {
        String[] saved = {""};
        withWindow(w -> {
            assertEquals(List.of("(No Saved Workspaces)"), names(w, "Saved Workspaces"));
            w.dockers("Main Dockers", "Code", "Move To", "New Bottom Container");
            w.dockers("Floating Dockers", "Transport", "Float");
            w.dockers("Floating Dockers", "Snap", "Send to Edge Bar");
            w.window.setUiScale(1.25);
            w.window.animationPreview.setViewPanAndZoom(30, 40, 2);
            w.saveWorkspace("  My Layout! ");
            w.saveWorkspace("Other");
            saved[0] = w.changes();
            assertEquals("my-layout,other", w.saved("workspacePreset.order"));
            assertEquals("My Layout!", w.saved("workspacePreset.my-layout.name"));
            Properties payload = payload(w.saved("workspacePreset.my-layout.payload"));
            assertEquals("code", payload.getProperty("dock.slot.custom-dock-1"));
            assertEquals("1.2500", payload.getProperty("ui.scale"));
            assertEquals("toolbar-snap", payload.getProperty("edgeBar.items"));
            assertFalse(payload.containsKey("viewport.panX"));
            assertFalse(payload.containsKey("viewport.zoom"));
            assertFalse(payload.containsKey("timeline.playhead"));
            assertFalse(payload.containsKey("recent.timelines"));

            w.dockers("Main Dockers", "Code", "Kill / Hide");
            w.dockers("Main Dockers", "Preview", "Kill / Hide");
            w.dockers("Floating Dockers", "Transport", "Kill / Hide");
            w.dockers("Floating Dockers", "Snap", "Show From Edge Bar");
            w.window.setUiScale(1.0);
        });
        withWindow(w -> {
            assertEquals(List.of("My Layout!", "Other"), names(w, "Saved Workspaces"));
            assertTrue(w.slot("Code").isEmpty());
            click(w.item("Layout", "Workspace Presets", "Saved Workspaces", "My Layout!"));
            assertTrue(w.slot("Code").isPresent());
            assertTrue(w.slot("Preview").isPresent());
            assertEquals(1.25, w.window.getUiScale());
            assertTrue(DockingTestWindow.inEdgeBar(w.floating("Snap").orElseThrow()));
            w.dockers("Floating Dockers", "Edge Bar", "Side", "Right");
            assertEquals(saved[0], w.changes().replaceAll("dock.toolbarOrder=.*\n", ""));

            assertEquals(List.of("Delete My Layout!", "Delete Other"), names(w, "Delete Saved Workspace"));
            click(w.item("Layout", "Workspace Presets", "Delete Saved Workspace", "Delete My Layout!"));
            assertEquals(List.of("Other"), names(w, "Saved Workspaces"));
            assertNull(w.saved("workspacePreset.my-layout.payload"));
            assertNull(w.saved("workspacePreset.my-layout.name"));
            assertEquals("other", w.saved("workspacePreset.order"));
        });
    }

    @Test void aSavedWorkspaceTakesToolbarsOutOfTheEdgeBar() throws Exception {
        withWindow(w -> {
            w.dockers("Floating Dockers", "Snap", "Float");
            w.saveWorkspace("Floating");
            w.dockers("Floating Dockers", "Snap", "Send to Edge Bar");
            click(w.item("Layout", "Workspace Presets", "Saved Workspaces", "Floating"));
            var snap = w.floating("Snap").orElseThrow();
            assertFalse(DockingTestWindow.inEdgeBar(snap));
            assertTrue(snap.isVisible());
            assertEquals(18, snap.getLayoutX());
        });
    }

    @Test void aSavedWorkspaceEndsTheFocusOnThePreview() throws Exception {
        withWindow(w -> {
            w.window.setScene(new JesScene2D());
            w.saveWorkspace("Normal");
            w.window.togglePreviewFocusMode();
            click(w.item("Layout", "Workspace Presets", "Saved Workspaces", "Normal"));
            assertFalse(w.window.isPreviewFullscreenActive());
            assertSame(w.slot("Timeline").orElseThrow().lookup(".puppeteer-dock-slot-body"),
                w.window.timelinePanel.getParent());
        });
    }

    @Test void aDamagedWorkspaceChangesNothing() throws Exception {
        var prefs = PuppeteerWorkspacePrefs.load(root.toFile());
        prefs.setString("workspacePreset.order", "bad,gone,bad");
        prefs.setString("workspacePreset.bad.payload", "not base64!");
        assertTrue(prefs.save());
        withWindow(w -> {
            // Without a name the id is shown, and an entry without a layout is left out.
            assertEquals(List.of("bad"), names(w, "Saved Workspaces"));
            w.dockers("Floating Dockers", "Transport", "Float");
            String before = w.saved();
            click(w.item("Layout", "Workspace Presets", "Saved Workspaces", "bad"));
            assertEquals(before, w.saved());
            assertTrue(w.floating("Transport").orElseThrow().isVisible());
        });
    }

    private static void choose(DockingTestWindow w, String preset) {
        click(w.item("Layout", "Workspace Presets", preset));
    }

    private static List<String> names(DockingTestWindow w, String menu) {
        return texts(w.menu("Layout", "Workspace Presets", menu).getItems());
    }

    private static Properties payload(String text) {
        var properties = new Properties();
        try {
            properties.load(new ByteArrayInputStream(Base64.getDecoder().decode(text)));
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        return properties;
    }

    private void withWindow(Consumer<DockingTestWindow> test) throws Exception {
        FxToolkit.runFx(() -> {
            try (var w = new DockingTestWindow(root)) {
                test.accept(w);
            }
        });
    }
}
