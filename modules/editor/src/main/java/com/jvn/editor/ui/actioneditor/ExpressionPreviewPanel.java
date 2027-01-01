package com.jvn.editor.ui.actioneditor;

import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.scene.image.Image;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Lists the expressions of the selected character so that one can be tried on the stage. The user can search
 * the list, preview an expression by selecting it, and then either turn it into a keyframe or clear the
 * preview.
 *
 * <p>The panel shows thumbnails and reports what the user does; {@link PuppeteerWindow} draws the expression
 * and creates the keyframe. A preview is temporary and never changes the animation by itself.
 * {@link #setCharacterContext} has to be called whenever another character is selected. See
 * docs/superpowers/specs/2026-08-19-puppeteer-expression-preview-design.md for the design.
 */
public final class ExpressionPreviewPanel extends VBox {

    private final Label headerLabel = new Label("No character selected");
    private final TextField filterField = new TextField();
    private final ListView<String> listView = new ListView<>();
    private final Button applyButton = new Button("Key expression");
    private final Button clearButton = new Button("Clear");

    private List<String> allExpressionNames = List.of();
    /**
     * The expression that the character has at the current time without a preview; {@code null} or blank for
     * "neutral".
     */
    private String currentExpressionName;
    /** The expression being tried, or {@code null} if there is no preview. */
    private String previewingExpressionName;
    private String activeCharacterId;

    private Consumer<String> onExpressionChosen;
    private Runnable onApply;
    private Runnable onClear;

    /** Creates an empty panel for no character. */
    private java.util.function.BiFunction<String, String, List<String>> thumbnailPaths;

    void setThumbnailPaths(java.util.function.BiFunction<String, String, List<String>> paths) {
        thumbnailPaths = paths;
    }

    private final java.util.Map<String, ReadOnlyObjectWrapper<Image>> images = new java.util.LinkedHashMap<>();
    private final java.util.Set<CompletableFuture<Image>> pending = new java.util.HashSet<>();

    private ReadOnlyObjectWrapper<Image> thumbnail(String path) {
        var result = new ReadOnlyObjectWrapper<Image>();
        var read = CompletableFuture.supplyAsync(() -> {
            // Keep file access off the FX thread and release the file before publishing the image.
            try (var stream = Files.newInputStream(Path.of(path))) {
                return new Image(stream, 160, 256, true, true);
            } catch (IOException | IllegalArgumentException | SecurityException missing) {
                return null;
            }
        });
        pending.add(read);
        read.whenCompleteAsync((image, error) -> {
            pending.remove(read);
            if (images.get(path) == result && image != null && !image.isError()) result.set(image);
        }, Platform::runLater);
        return result;
    }

    /** Stop requesting thumbnails and return a signal for callers retiring the project directory. */
    CompletableFuture<Void> releaseThumbnails() {
        thumbnailPaths = null;
        images.clear();
        return CompletableFuture.allOf(pending.toArray(CompletableFuture<?>[]::new));
    }

    public ExpressionPreviewPanel() {
        super(6);
        setPadding(new Insets(8));
        headerLabel.getStyleClass().add("expression-preview-header");
        filterField.setPromptText("Filter expressions…");
        filterField.textProperty().addListener((obs, oldV, newV) -> refreshList());
        listView.setId("puppeteer-expressions");
        listView.setPrefHeight(166);
        listView.setFixedCellSize(52);
        listView.setCellFactory(list -> new javafx.scene.control.ListCell<>() {
            @Override protected void updateItem(String name, boolean empty) {
                super.updateItem(name, empty);
                setGraphic(null);
                setText(empty ? null : name);
                if (empty || name == null || thumbnailPaths == null) return;
                var stack = new javafx.scene.layout.StackPane();
                stack.setPrefSize(48, 46);
                for (String path : thumbnailPaths.apply(activeCharacterId, name)) {
                    if (path == null || path.isBlank()) continue;
                    var thumbnail = images.computeIfAbsent(path, ExpressionPreviewPanel.this::thumbnail);
                    var view = new javafx.scene.image.ImageView();
                    view.imageProperty().bind(thumbnail);
                    view.setFitWidth(48);
                    view.setFitHeight(46);
                    view.setPreserveRatio(true);
                    // In tall sprites the face occupies only a few pixels at list size.
                    view.viewportProperty().bind(javafx.beans.binding.Bindings.createObjectBinding(() -> {
                        Image image = thumbnail.get();
                        if (image == null) return null;
                        double width = image.getWidth(), height = image.getHeight();
                        if (width <= 0 || height <= width * 1.4) return null;
                        return new javafx.geometry.Rectangle2D(0, 0, width, width);
                    }, thumbnail));
                    stack.getChildren().add(view);
                }
                if (!stack.getChildren().isEmpty()) setGraphic(stack);
            }
        });
        applyButton.setId("puppeteer-key-expression");
        applyButton.setGraphic(com.jvn.editor.ui.PuppeteerAeroIcon.artwork("pose", 15));
        applyButton.getStyleClass().add("puppeteer-command");
        clearButton.getStyleClass().add("puppeteer-command");
        VBox.setVgrow(listView, Priority.ALWAYS);
        listView.getSelectionModel().selectedItemProperty().addListener((obs, oldV, newV) -> {
            if (newV == null) return;
            if (newV.equals(previewingExpressionName)) {
                fireClear();
                return;
            }
            previewingExpressionName = newV;
            updateHeaderAndButtons();
            if (onExpressionChosen != null) onExpressionChosen.accept(newV);
        });

        applyButton.setDisable(true);
        applyButton.setOnAction(e -> { if (onApply != null) onApply.run(); });
        clearButton.setDisable(true);
        clearButton.setOnAction(e -> fireClear());

        HBox buttons = new HBox(6, applyButton, clearButton);
        getChildren().addAll(headerLabel, filterField, listView, buttons);
    }

    /** Ends the preview: clears the selection in the list and calls the callback, even if nothing was previewed. */
    private void fireClear() {
        previewingExpressionName = null;
        listView.getSelectionModel().clearSelection();
        updateHeaderAndButtons();
        if (onClear != null) onClear.run();
    }

    /**
     * Shows the expressions of a character. The search and a preview are reset without calling the callbacks.
     *
     * @param characterId id of the character; blank or {@code null} for none
     * @param expressionNames names of its expressions; {@code null} for none
     * @param currentExpressionName expression that it has now; blank or {@code null} is shown as "neutral"
     */
    public void setCharacterContext(String characterId, List<String> expressionNames, String currentExpressionName) {
        if (!java.util.Objects.equals(activeCharacterId, characterId)) images.clear();
        this.activeCharacterId = characterId;
        this.allExpressionNames = expressionNames == null ? List.of() : List.copyOf(expressionNames);
        this.currentExpressionName = currentExpressionName;
        this.previewingExpressionName = null;
        filterField.clear();
        listView.getSelectionModel().clearSelection();
        refreshList();
        updateHeaderAndButtons();
    }

    /**
     * Updates the heading and the buttons for a preview that was started or ended elsewhere. Ending a preview clears
     * the selection without firing the preview callbacks.
     *
     * @param expressionName expression being tried, or {@code null} for none
     */
    public void setPreviewingState(String expressionName) {
        this.previewingExpressionName = expressionName;
        if (expressionName == null) listView.getSelectionModel().clearSelection();
        updateHeaderAndButtons();
    }

    /** Fills the list with the expressions that match the search. */
    private void refreshList() {
        List<String> filtered = filterExpressionNames(allExpressionNames, filterField.getText());
        ObservableList<String> items = FXCollections.observableArrayList(filtered);
        listView.setItems(items);
    }

    /** Updates the heading and enables the buttons only while an expression is being tried. */
    private void updateHeaderAndButtons() {
        boolean previewing = previewingExpressionName != null && !previewingExpressionName.isBlank();
        if (activeCharacterId == null || activeCharacterId.isBlank()) {
            headerLabel.setText("No character selected");
        } else if (previewing) {
            headerLabel.setText(activeCharacterId + " — Previewing: " + previewingExpressionName);
        } else {
            String shown = (currentExpressionName == null || currentExpressionName.isBlank())
                ? "neutral" : currentExpressionName;
            headerLabel.setText(activeCharacterId + " — Expression: " + shown);
        }
        applyButton.setDisable(!previewing);
        clearButton.setDisable(!previewing);
    }

    /** Sets who receives the name of the expression that the user selects to try it. */
    public void setOnExpressionChosen(Consumer<String> handler) { this.onExpressionChosen = handler; }
    /** Sets what happens when the user wants to keep the previewed expression. */
    public void setOnApply(Runnable handler) { this.onApply = handler; }
    /** Sets what happens when the user ends the preview. */
    public void setOnClear(Runnable handler) { this.onClear = handler; }

    /**
     * Returns the names that contain a text, without regard to case. A blank text gives all names. The result
     * is an unmodifiable copy.
     *
     * @param names names to search; {@code null} counts as an empty list
     */
    static List<String> filterExpressionNames(List<String> names, String query) {
        if (names == null) return List.of();
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (needle.isEmpty()) return List.copyOf(names);
        List<String> result = new ArrayList<>();
        for (String name : names) {
            if (name != null && name.toLowerCase(Locale.ROOT).contains(needle)) result.add(name);
        }
        return List.copyOf(result);
    }
}
