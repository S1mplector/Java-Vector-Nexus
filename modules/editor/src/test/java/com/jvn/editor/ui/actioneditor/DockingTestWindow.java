package com.jvn.editor.ui.actioneditor;

import com.sun.javafx.tk.TKClipboard;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.DataFormat;
import javafx.scene.input.DragEvent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;

/**
 * A Puppeteer window of a project for tests of its panels and toolbars. It is never shown, but its content has a
 * size of 1600 by 1000, so that positions of toolbars are real. Tests use it like a user does: through the menu
 * bar, the buttons and headers on the panels, drag and drop, and the file with the saved layout.
 *
 * <p>Use it on the JavaFX thread, and close it. Closing doesn't save the layout.
 */
final class DockingTestWindow implements AutoCloseable {
    /** Text at the start of what a dragged panel puts on the dragboard, followed by the id of its slot. */
    static final String SLOT_DRAG = "jvn-puppeteer-dock-slot:";
    /** Text at the start of what a dragged toolbar puts on the dragboard, followed by its id. */
    static final String TOOLBAR_DRAG = "jvn-puppeteer-toolbar:";

    /** What is saved when only the code and the docked expressions are hidden, as in a new project. */
    private static final Set<String> DEFAULTS = Set.of(
        "dock.dynamicSlots=",
        "dock.hiddenItems=expression-preview,code",
        "dock.slot.code=-",
        "dock.slot.entities=entities",
        "dock.slot.expression-preview=-",
        "dock.slot.keyframes-panel=keyframes-panel",
        "dock.slot.preview=preview",
        "dock.slot.timeline-panel=timeline-panel",
        "dock.toolbarOrder=",
        "edgeBar.edge=RIGHT",
        "edgeBar.enabled=false",
        "edgeBar.height=420.0000",
        "edgeBar.items=",
        "edgeBar.offset=0.5000",
        "edgeBar.width=286.0000",
        "floatingDocker.snapLinks=");

    final PuppeteerWindow window = new PuppeteerWindow();
    private final Path prefsFile;

    /** Opens a window for a project folder, which restores the layout that is saved there. */
    DockingTestWindow(Path root) {
        prefsFile = root.resolve("config/puppeteer/workspace.properties");
        var content = window.getScene().getRoot();
        window.getScene().setRoot(new Pane());
        window.setScene(new Scene(content, 1600, 1000));
        window.setProjectRoot(root.toFile());
        layout();
    }

    /** Saves the current layout under a name, like Save Current Workspace after the name was entered. */
    void saveWorkspace(String name) {
        try {
            var save = PuppeteerWindow.class.getDeclaredMethod("saveCurrentWorkspacePreset", String.class);
            save.setAccessible(true);
            save.invoke(window, name);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** Applies styles and sizes, which a shown window does before each frame. */
    void layout() {
        window.getScene().getRoot().applyCss();
        window.getScene().getRoot().layout();
    }

    /** Opens the menus with these names, each inside the previous one, and returns the last. */
    Menu menu(String... path) {
        MenuBar bar = (MenuBar) window.getScene().getRoot().lookup(".menu-bar");
        List<? extends MenuItem> items = bar.getMenus();
        Menu menu = null;
        for (String name : path) {
            menu = (Menu) named(items, name);
            if (menu.getOnShowing() != null) menu.getOnShowing().handle(new Event(Menu.ON_SHOWING));
            items = menu.getItems();
        }
        return menu;
    }

    /** Returns the entry with the last name in the menus with the other names. */
    MenuItem item(String... path) {
        Menu menu = menu(Arrays.copyOf(path, path.length - 1));
        return named(menu.getItems(), path[path.length - 1]);
    }

    /** Chooses an entry below Layout &gt; Dockers, like a click does, so a check mark changes first. */
    void dockers(String... path) {
        String[] full = new String[path.length + 2];
        full[0] = "Layout";
        full[1] = "Dockers";
        System.arraycopy(path, 0, full, 2, path.length);
        click(item(full));
    }

    /** Chooses a menu entry, unless it is disabled. */
    static void click(MenuItem item) {
        if (item.isDisable()) throw new AssertionError("Disabled: " + item.getText());
        if (item instanceof CheckMenuItem check) check.setSelected(!check.isSelected());
        item.fire();
    }

    private static MenuItem named(List<? extends MenuItem> items, String name) {
        return items.stream().filter(item -> name.equals(item.getText())).findFirst()
            .orElseThrow(() -> new AssertionError(name + " is not in " + texts(items)));
    }

    /** Returns the texts of menu entries: {@code ---} for a separator, and parentheses around disabled ones. */
    static List<String> texts(List<? extends MenuItem> items) {
        return items.stream().map(item -> item instanceof SeparatorMenuItem ? "---"
            : item.isDisable() ? "(" + item.getText() + ")" : item.getText()).toList();
    }

    /** Returns the container that shows a panel with this title at the front, if there is one. */
    Optional<Region> slot(String title) {
        return titled(".puppeteer-dock-slot", ".puppeteer-dock-slot-title", title);
    }

    /** Returns a toolbar with this title that floats or is in the edge bar, if there is one. */
    Optional<Region> floating(String title) {
        return titled(".puppeteer-floating-docker", ".puppeteer-floating-docker-title", title);
    }

    private Optional<Region> titled(String selector, String titleSelector, String title) {
        return window.getScene().getRoot().lookupAll(selector).stream().map(Region.class::cast)
            .filter(region -> title.equals(((Label) region.lookup(titleSelector)).getText())).findFirst();
    }

    /** Returns the titles of the tabs of a container, or nothing if it has no visible tabs. */
    static List<String> tabs(Region slot) {
        return slot.lookupAll(".puppeteer-dock-slot-tab").stream().map(ToggleButton.class::cast)
            .map(tab -> tab.isSelected() ? "[" + tab.getText() + "]" : tab.getText()).toList();
    }

    /** Returns whether a toolbar is in the edge bar and not on the layer of floating toolbars. */
    static boolean inEdgeBar(Region floating) {
        return floating.getStyleClass().contains("puppeteer-edge-bar-mounted-docker");
    }

    /** Drags a floating toolbar by its header and lets it go at a position in the window. */
    static void drag(Region floating, double fromX, double fromY, double toX, double toY) {
        Node header = floating.lookup(".puppeteer-floating-docker-header");
        header.getOnMousePressed().handle(mouse(MouseEvent.MOUSE_PRESSED, fromX, fromY));
        header.getOnMouseDragged().handle(mouse(MouseEvent.MOUSE_DRAGGED, toX, toY));
        header.getOnMouseReleased().handle(mouse(MouseEvent.MOUSE_RELEASED, toX, toY));
    }

    static MouseEvent mouse(EventType<MouseEvent> type, double x, double y) {
        return new MouseEvent(type, x, y, x, y, MouseButton.PRIMARY, 1,
            false, false, false, false, true, false, false, false, false, false, null);
    }

    /** Drops text on a node and returns whether something accepted it. */
    static boolean drop(Node target, String text, double x, double y) {
        return send(target, DragEvent.DRAG_DROPPED, text, x, y).isDropCompleted();
    }

    /** Moves dragged text over a node and returns whether the node would take it. */
    static boolean accepts(Node target, String text) {
        return send(target, DragEvent.DRAG_OVER, text, 0, 0).isAccepted();
    }

    private static DragEvent send(Node target, EventType<DragEvent> type, String text, double x, double y) {
        var event = new DragEvent(target, target, type, dragboard(text), x, y, x, y, TransferMode.MOVE,
            null, target, new PickResult(target, x, y));
        Event.fireEvent(target, event);
        return event;
    }

    /** A dragboard with text, which JavaFX otherwise only creates during a real drag. */
    private static Dragboard dragboard(String text) {
        var peer = (TKClipboard) Proxy.newProxyInstance(TKClipboard.class.getClassLoader(),
            new Class<?>[] {TKClipboard.class}, (proxy, method, args) -> switch (method.getName()) {
                case "getContentTypes" -> Set.of(DataFormat.PLAIN_TEXT);
                case "hasContent" -> args[0] == DataFormat.PLAIN_TEXT;
                case "getContent" -> args[0] == DataFormat.PLAIN_TEXT ? text : null;
                case "getTransferModes" -> Set.of(TransferMode.MOVE);
                default -> method.getReturnType() == boolean.class ? false : null;
            });
        try {
            var constructor = Dragboard.class.getDeclaredConstructor(TKClipboard.class);
            constructor.setAccessible(true);
            return constructor.newInstance(peer);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** Returns the saved places of panels and toolbars, one {@code key=value} per line in alphabetical order. */
    String saved() {
        return savedValues().entrySet().stream()
            .filter(entry -> entry.getKey().matches("(dock|floatingDocker|edgeBar)\\..*"))
            .map(entry -> entry.getKey() + "=" + entry.getValue() + "\n").collect(Collectors.joining());
    }

    /** Returns the lines of {@link #saved()} that differ from a window whose panels were never moved. */
    String changes() {
        return saved().lines().filter(line -> !DEFAULTS.contains(line)).map(line -> line + "\n")
            .collect(Collectors.joining());
    }

    /** Returns one saved value, or {@code null} if it is missing. */
    String saved(String key) {
        return savedValues().get(key);
    }

    private Map<String, String> savedValues() {
        var properties = new Properties();
        if (Files.exists(prefsFile)) {
            try (var in = Files.newInputStream(prefsFile)) {
                properties.load(in);
            } catch (IOException e) {
                throw new AssertionError(e);
            }
        }
        Map<String, String> values = new TreeMap<>();
        properties.stringPropertyNames().forEach(key -> values.put(key, properties.getProperty(key)));
        return values;
    }

    @Override public void close() {
        PuppeteerWindows.closeWithoutSaving(window);
    }
}
