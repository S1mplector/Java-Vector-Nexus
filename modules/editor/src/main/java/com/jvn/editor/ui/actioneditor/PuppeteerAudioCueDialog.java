package com.jvn.editor.ui.actioneditor;

import static com.jvn.editor.ui.actioneditor.PuppeteerControls.STYLE_BTN_DARK;
import static com.jvn.editor.ui.actioneditor.PuppeteerControls.STYLE_TEXT_FIELD;
import static com.jvn.editor.ui.actioneditor.PuppeteerControls.buildChannelButton;
import static com.jvn.editor.ui.actioneditor.PuppeteerControls.makeToolbarLabel;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import org.jspecify.annotations.Nullable;

/** The dialog that adds an audio cue. It can also preview sounds and import them into the project. */
final class PuppeteerAudioCueDialog {
    private final ActionEditorDialogOverlay overlay;
    private final Consumer<String> status;
    private @Nullable MediaPlayer previewPlayer;

    PuppeteerAudioCueDialog(ActionEditorDialogOverlay overlay, Consumer<String> status) {
        this.overlay = overlay;
        this.status = status;
    }

    /** Asks for a sound and adds it at the playhead. {@code onAdded} runs after the cue is in the project. */
    void show(Window owner, @Nullable File projectRoot, AnimationProject project, Runnable onAdded) {
        TextField tfPath = new TextField();
        tfPath.setPromptText("assets/audio/music/softbreeze.mp3");
        tfPath.setStyle(STYLE_TEXT_FIELD);

        List<PuppeteerAudioLibrary.AudioEntry> libraryEntries = new ArrayList<>(PuppeteerAudioLibrary.scan(projectRoot));
        TextField tfLibraryFilter = new TextField();
        tfLibraryFilter.setPromptText("Filter project audio...");
        tfLibraryFilter.setStyle(STYLE_TEXT_FIELD);

        ListView<PuppeteerAudioLibrary.AudioEntry> libraryList = new ListView<>();
        libraryList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(PuppeteerAudioLibrary.AudioEntry item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.relativePath());
            }
        });
        libraryList.setPrefHeight(180);
        libraryList.setMinHeight(120);
        libraryList.setStyle("-fx-background-color: #14171d; -fx-control-inner-background: #14171d;");

        Label libraryMeta = makeToolbarLabel("");
        filterLibrary(libraryList, libraryEntries, tfLibraryFilter.getText());
        libraryMeta.setText(libraryEntries.isEmpty()
            ? "No project audio found yet. Use Browse or Import to seed the library."
            : libraryEntries.size() + " project audio files");
        tfLibraryFilter.textProperty().addListener((obs, oldValue, newValue) ->
            filterLibrary(libraryList, libraryEntries, newValue)
        );
        libraryList.getSelectionModel().selectedItemProperty().addListener((obs, oldValue, newValue) -> {
            if (newValue != null) {
                tfPath.setText(newValue.relativePath());
            }
        });
        libraryList.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2 && libraryList.getSelectionModel().getSelectedItem() != null) {
                tfPath.setText(libraryList.getSelectionModel().getSelectedItem().relativePath());
                playPreview(projectRoot, tfPath.getText());
                event.consume();
            }
        });

        Button btnBrowseAudio = new Button("Browse...");
        btnBrowseAudio.setStyle(STYLE_BTN_DARK);
        btnBrowseAudio.setOnAction(e -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Choose Audio Cue");
            chooser.getExtensionFilters().setAll(
                new FileChooser.ExtensionFilter("Audio", "*.ogg", "*.wav", "*.mp3", "*.m4a", "*.aac", "*.flac", "*.opus"),
                new FileChooser.ExtensionFilter("All Files", "*.*"));
            if (projectRoot != null && projectRoot.isDirectory()) {
                chooser.setInitialDirectory(projectRoot);
            }
            File selected = chooser.showOpenDialog(owner);
            if (selected == null) return;
            if (projectRoot != null && projectRoot.isDirectory()) {
                Path rootPath = projectRoot.toPath().toAbsolutePath().normalize();
                Path selectedPath = selected.toPath().toAbsolutePath().normalize();
                if (selectedPath.startsWith(rootPath)) {
                    tfPath.setText(rootPath.relativize(selectedPath).toString().replace('\\', '/'));
                    return;
                }
            }
            tfPath.setText(selected.getAbsolutePath().replace('\\', '/'));
        });

        Button btnImportAudio = new Button("Import...");
        btnImportAudio.setStyle(STYLE_BTN_DARK);
        btnImportAudio.setOnAction(e -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Import Audio Into Project");
            chooser.getExtensionFilters().setAll(
                new FileChooser.ExtensionFilter("Audio", "*.ogg", "*.wav", "*.mp3", "*.m4a", "*.aac", "*.flac", "*.opus"),
                new FileChooser.ExtensionFilter("All Files", "*.*"));
            File initialDir = projectRoot != null && projectRoot.isDirectory()
                ? new File(projectRoot, PuppeteerAudioLibrary.IMPORT_RELATIVE_DIR)
                : null;
            if (initialDir != null && initialDir.isDirectory()) {
                chooser.setInitialDirectory(initialDir);
            } else if (projectRoot != null && projectRoot.isDirectory()) {
                chooser.setInitialDirectory(projectRoot);
            }
            File selected = chooser.showOpenDialog(owner);
            if (selected == null) return;
            if (projectRoot == null || !projectRoot.isDirectory()) {
                tfPath.setText(selected.getAbsolutePath().replace('\\', '/'));
                return;
            }
            try {
                Path importDir = projectRoot.toPath().resolve(PuppeteerAudioLibrary.IMPORT_RELATIVE_DIR);
                Files.createDirectories(importDir);
                Path target = PuppeteerAudioLibrary.resolveUniqueImportTarget(importDir, selected.getName());
                Files.copy(selected.toPath(), target, StandardCopyOption.REPLACE_EXISTING);
                String relativePath = projectRoot.toPath().toAbsolutePath().normalize()
                    .relativize(target.toAbsolutePath().normalize())
                    .toString()
                    .replace('\\', '/');
                tfPath.setText(relativePath);
                libraryEntries.clear();
                libraryEntries.addAll(PuppeteerAudioLibrary.scan(projectRoot));
                filterLibrary(libraryList, libraryEntries, tfLibraryFilter.getText());
                libraryMeta.setText(libraryEntries.size() + " project audio files");
            } catch (IOException ex) {
                status.accept("Audio import failed: " + ex.getMessage());
            }
        });

        Button btnPreviewAudio = new Button("Preview");
        btnPreviewAudio.setStyle(STYLE_BTN_DARK);
        btnPreviewAudio.setOnAction(e -> playPreview(projectRoot, tfPath.getText()));

        Button btnStopAudio = new Button("Stop");
        btnStopAudio.setStyle(STYLE_BTN_DARK);
        btnStopAudio.setOnAction(e -> stopPreview());

        HBox pathRow = new HBox(8, tfPath, btnBrowseAudio, btnImportAudio);
        HBox.setHgrow(tfPath, Priority.ALWAYS);
        pathRow.setAlignment(Pos.CENTER_LEFT);

        ToggleGroup channelGroup = new ToggleGroup();
        RadioButton rbMusic = buildChannelButton("music", channelGroup, true);
        RadioButton rbSound = buildChannelButton("sound", channelGroup, false);
        RadioButton rbVoice = buildChannelButton("voice", channelGroup, false);

        Slider volume = new Slider(0.0, 1.0, 1.0);
        volume.setBlockIncrement(0.05);
        volume.setMajorTickUnit(0.25);
        volume.setMinorTickCount(4);
        volume.setShowTickMarks(false);
        volume.setShowTickLabels(false);

        Label volumeLabel = new Label("1.00");
        volumeLabel.setStyle("-fx-text-fill: #a0a0a0; -fx-font-size: 11px;");
        volume.valueProperty().addListener((obs, ov, nv) -> volumeLabel.setText(String.format(Locale.ROOT, "%.2f", nv.doubleValue())));

        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setPadding(new Insets(8, 8, 4, 8));
        Label lPath = makeToolbarLabel("Path");
        Label lChannel = makeToolbarLabel("Channel");
        Label lVolume = makeToolbarLabel("Volume");
        grid.add(lPath, 0, 0);
        grid.add(pathRow, 1, 0);
        grid.add(lChannel, 0, 1);
        grid.add(new HBox(8, rbMusic, rbSound, rbVoice), 1, 1);
        grid.add(lVolume, 0, 2);
        grid.add(new HBox(8, volume, volumeLabel), 1, 2);

        Label libraryTitle = makeToolbarLabel("Project Audio");
        HBox libraryActions = new HBox(8, btnPreviewAudio, btnStopAudio, libraryMeta);
        libraryActions.setAlignment(Pos.CENTER_LEFT);
        VBox libraryBox = new VBox(8, libraryTitle, tfLibraryFilter, libraryList, libraryActions);
        libraryBox.setPadding(new Insets(0, 8, 8, 8));
        overlay.showDialog(
            "Add Audio Cue",
            "Create an audio trigger at playhead " + String.format(Locale.ROOT, "%.0fms", project.getPlayheadMs()),
            new VBox(8, grid, libraryBox),
            ActionEditorDialogOverlay.ActionSpec.neutral("Cancel", () -> {
                stopPreview();
                overlay.hideOverlay();
            }).defaultFocus(true),
            ActionEditorDialogOverlay.ActionSpec.stayOpen("Add Cue", ActionEditorDialogOverlay.ButtonStyle.ACCENT, () -> {
                String path = tfPath.getText() != null ? tfPath.getText().trim() : "";
                if (path.isBlank()) {
                    tfPath.requestFocus();
                    return;
                }
                RadioButton selectedChannel = (RadioButton) channelGroup.getSelectedToggle();
                String channel = selectedChannel != null ? selectedChannel.getText() : "music";
                AudioCue cue = new AudioCue(project.getPlayheadMs(), path, channel);
                cue.setVolume(volume.getValue());
                project.addAudioCue(cue);
                onAdded.run();
                stopPreview();
                overlay.hideOverlay();
            })
        );
    }

    private static void filterLibrary(ListView<PuppeteerAudioLibrary.AudioEntry> listView,
                                      List<PuppeteerAudioLibrary.AudioEntry> allEntries,
                                      String filterText) {
        if (listView == null) return;
        String query = filterText == null ? "" : filterText.trim().toLowerCase(Locale.ROOT);
        listView.getItems().clear();
        for (PuppeteerAudioLibrary.AudioEntry entry : allEntries) {
            if (entry == null) continue;
            if (query.isEmpty() || entry.relativePath().toLowerCase(Locale.ROOT).contains(query)) {
                listView.getItems().add(entry);
            }
        }
    }

    private void playPreview(@Nullable File projectRoot, String rawPath) {
        stopPreview();
        String uri = resolvePreviewUri(projectRoot, rawPath);
        if (uri == null || uri.isBlank()) {
            status.accept("Audio preview not found");
            return;
        }
        try {
            previewPlayer = new MediaPlayer(new Media(uri));
            previewPlayer.setOnError(() -> {
                status.accept("Audio preview failed");
                stopPreview();
            });
            previewPlayer.play();
        } catch (Exception ex) {
            status.accept("Audio preview failed: " + ex.getMessage());
            stopPreview();
        }
    }

    /** Stops the sound being previewed, if any. */
    void stopPreview() {
        if (previewPlayer == null) return;
        try {
            previewPlayer.stop();
            previewPlayer.dispose();
        } catch (Exception ignored) {
        }
        previewPlayer = null;
    }

    private static @Nullable String resolvePreviewUri(@Nullable File projectRoot, String rawPath) {
        String path = rawPath == null ? "" : rawPath.trim();
        if (path.isBlank()) return null;
        File direct = new File(path);
        if (direct.isFile()) return direct.toURI().toString();
        if (projectRoot != null) {
            File fromRoot = new File(projectRoot, path.replace('\\', '/'));
            if (fromRoot.isFile()) return fromRoot.toURI().toString();
        }
        return null;
    }
}
