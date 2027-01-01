package com.jvn.editor.ui;

import javafx.geometry.Insets;
import javafx.scene.AccessibleRole;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

/** The four tools share a dock. Keep their views alive so switching tools retains edits and scroll position. */
public final class PuppeteerInspector extends BorderPane {
    private final ToggleGroup group = new ToggleGroup();
    private final GridPane tabs = new GridPane();
    private final StackPane pages = new StackPane();
    private final ToggleButton anchors;
    private int columns;

    public PuppeteerInspector(Region entities, Region selection, Region scene, Region anchorEditor) {
        getStyleClass().add("puppeteer-inspector");
        getStylesheets().add(PuppeteerInspector.class.getResource("/com/jvn/editor/puppeteer-inspector.css").toExternalForm());
        setMinSize(0, 0);
        tabs.setAccessibleRole(AccessibleRole.TAB_PANE);
        tabs.setAccessibleText("Scene Inspector");
        tabs.getStyleClass().add("inspector-tabs");
        tabs.setHgap(2);
        tabs.setVgap(2);
        tabs.setPadding(new Insets(4));
        setTop(tabs);
        setCenter(pages);
        var first = addTab("Entities", "Browse, filter and group scene objects", entities);
        addTab("Selection", "Inspect the active track and edit keyframes", selection);
        addTab("Scene", "Review project and preview settings", scene);
        anchors = addTab("Anchors", "Place pivot points on the selected object", anchorEditor);
        first.setSelected(true);
        arrangeTabs(4);
        widthProperty().addListener((obs, old, width) -> {
            double available = width.doubleValue() - tabs.getPadding().getLeft() - tabs.getPadding().getRight();
            double cell = tabs.getChildren().stream().mapToDouble(n -> Math.ceil(n.prefWidth(-1))).max().orElse(0);
            int count = available >= 4 * cell + 3 * tabs.getHgap() ? 4 : available >= 2 * cell + tabs.getHgap() ? 2 : 1;
            arrangeTabs(count);
        });
        tabs.addEventFilter(KeyEvent.KEY_PRESSED, this::navigate);
        addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.TAB && event.isControlDown() && !event.isAltDown()) {
                selectTab(currentIndex() + (event.isShiftDown() ? -1 : 1));
                event.consume();
            }
        });
    }

    private ToggleButton addTab(String title, String hint, Region page) {
        String name = title.toLowerCase(java.util.Locale.ROOT);
        var tab = new ToggleButton(title);
        MaterialProjectIconPack.icon("puppeteer-" + name, 17).ifPresent(icon -> {
            icon.setMouseTransparent(true);
            tab.setGraphic(icon);
        });
        tab.setId("inspector-" + name);
        tab.getStyleClass().add("inspector-tab");
        tab.setAccessibleRole(AccessibleRole.TAB_ITEM);
        tab.setAccessibleText(title);
        tab.setTooltip(new Tooltip(hint));
        tab.setToggleGroup(group);
        tab.setMinWidth(0);
        tab.setMaxWidth(Double.MAX_VALUE);
        tab.setGraphicTextGap(4);
        tab.focusTraversableProperty().bind(tab.selectedProperty());
        tab.setOnAction(event -> tab.setSelected(true));
        tabs.getChildren().add(tab);
        page.setMinSize(0, 0);
        page.visibleProperty().bind(tab.selectedProperty());
        page.managedProperty().bind(tab.selectedProperty());
        pages.getChildren().add(page);
        return tab;
    }

    private void arrangeTabs(int count) {
        if (columns == count) return;
        columns = count;
        tabs.getColumnConstraints().clear();
        for (int i = 0; i < columns; i++) {
            var column = new ColumnConstraints();
            column.setPercentWidth(100.0 / columns);
            tabs.getColumnConstraints().add(column);
        }
        for (int i = 0; i < tabs.getChildren().size(); i++) {
            GridPane.setConstraints(tabs.getChildren().get(i), i % columns, i / columns);
        }
    }

    private void navigate(KeyEvent event) {
        if (event.isAltDown() || event.isControlDown() || event.isMetaDown() || event.isShiftDown()) return;
        int index = currentIndex();
        int last = group.getToggles().size() - 1;
        int next = switch (event.getCode()) {
            case LEFT -> index - 1;
            case RIGHT -> index + 1;
            case UP -> index - (columns == 4 ? 1 : columns);
            case DOWN -> index + (columns == 4 ? 1 : columns);
            case HOME -> 0;
            case END -> last;
            default -> Integer.MIN_VALUE;
        };
        if (next == Integer.MIN_VALUE) return;
        selectTab(next);
        event.consume();
    }

    private int currentIndex() {
        return group.getToggles().indexOf(group.getSelectedToggle());
    }

    private void selectTab(int index) {
        var items = group.getToggles();
        var tab = (ToggleButton) items.get(Math.floorMod(index, items.size()));
        tab.setSelected(true);
        tab.requestFocus();
    }

    public void showSelection() { selectTab(1); }

    /** A point picked in the preview needs a name in the Anchors tool. */
    public void showAnchors() {
        anchors.setSelected(true);
    }
}
