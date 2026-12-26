package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import javafx.event.EventType;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

/** Floating toolbars that stick to each other when they are dragged by their headers. */
@ExtendWith(FxToolkitExtension.class)
class PuppeteerFloatingDockerFxTest {
    private static final String LINKS = PuppeteerWorkspacePrefs.KEY_FLOATING_DOCKER_SNAP_LINKS;

    @TempDir Path root;

    @Test
    void draggedToolbarSnapsMovesWithItsNeighborAndLetsGoWhenHidden() throws Exception {
        Path prefs = root.resolve("config/puppeteer/workspace.properties");
        Files.createDirectories(prefs.getParent());
        Files.writeString(prefs, """
            floatingDocker.toolbar-transport=300,100
            floatingDocker.toolbar-history=700,500
            """);
        FxToolkit.runFx(() -> {
            var window = new PuppeteerWindow();
            try {
                open(window);
                Region transport = docker(window, "Transport");
                Region history = docker(window, "History");
                assertEquals(700, history.getLayoutX());
                double below = 100 + transport.getHeight();

                press(history);
                drag(history, 300 - 700, below + 9 - 500);
                assertEquals(300, history.getLayoutX(), 1e-6);
                assertEquals(below, history.getLayoutY(), 1e-6);
                release(history);
                assertEquals("toolbar-history~toolbar-transport", saved(prefs, LINKS));

                press(transport);
                drag(transport, 40, 30);
                release(transport);
                assertEquals(340, transport.getLayoutX(), 1e-6);
                assertEquals(340, history.getLayoutX(), 1e-6);
                assertEquals(below + 30, history.getLayoutY(), 1e-6);

                ((Button) history.lookup(".puppeteer-dock-slot-close")).fire();
                assertEquals("", saved(prefs, LINKS));
            } finally {
                window.close();
            }
            return null;
        });
    }

    @Test
    void savedLinksAreRestoredWithoutUnknownToolbars() throws Exception {
        Path prefs = root.resolve("config/puppeteer/workspace.properties");
        Files.createDirectories(prefs.getParent());
        Files.writeString(prefs, """
            floatingDocker.toolbar-transport=100,100
            floatingDocker.toolbar-history=700,500
            floatingDocker.snapLinks=toolbar-transport~toolbar-history, toolbar-history~gone,broken
            """);
        FxToolkit.runFx(() -> {
            var window = new PuppeteerWindow();
            try {
                open(window);
                Region transport = docker(window, "Transport");
                press(transport);
                drag(transport, 50, 60);
                release(transport);
                Region history = docker(window, "History");
                assertEquals(750, history.getLayoutX(), 1e-6);
                assertEquals(560, history.getLayoutY(), 1e-6);
                assertEquals("toolbar-history~toolbar-transport", saved(prefs, LINKS));
            } finally {
                window.close();
            }
            return null;
        });
    }

    /** Gives the unshown window's content a size, so that toolbar positions are not all treated as off screen. */
    private void open(PuppeteerWindow window) {
        Parent content = window.getScene().getRoot();
        window.getScene().setRoot(new Pane());
        new Scene(content, 1600, 1000);
        window.setProjectRoot(root.toFile());
        content.applyCss();
        content.layout();
    }

    private static Region docker(PuppeteerWindow window, String title) {
        Node overlay = window.overlayDialog;
        return overlay.getScene().getRoot().lookupAll(".puppeteer-floating-docker").stream()
            .map(Region.class::cast)
            .filter(docker -> docker.lookupAll(".puppeteer-floating-docker-title").stream()
                .anyMatch(label -> title.equals(((javafx.scene.control.Label) label).getText())))
            .findFirst().orElseThrow();
    }

    private static void press(Region docker) {
        header(docker).getOnMousePressed().handle(mouse(MouseEvent.MOUSE_PRESSED, 800, 500));
    }

    private static void drag(Region docker, double dx, double dy) {
        header(docker).getOnMouseDragged().handle(mouse(MouseEvent.MOUSE_DRAGGED, 800 + dx, 500 + dy));
    }

    private static void release(Region docker) {
        header(docker).getOnMouseReleased().handle(mouse(MouseEvent.MOUSE_RELEASED, 800, 500));
    }

    private static Node header(Region docker) {
        return docker.lookup(".puppeteer-floating-docker-header");
    }

    private static MouseEvent mouse(EventType<MouseEvent> type, double x, double y) {
        return new MouseEvent(type, x, y, x, y, MouseButton.PRIMARY, 1,
            false, false, false, false, true, false, false, false, false, false, null);
    }

    private static String saved(Path prefs, String key) throws Exception {
        var properties = new Properties();
        try (var in = Files.newInputStream(prefs)) {
            properties.load(in);
        }
        return properties.getProperty(key);
    }
}
