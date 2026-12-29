package com.jvn.editor.ui.actioneditor;

import static com.jvn.editor.ui.actioneditor.PuppeteerControls.STYLE_SIDEBAR_CARD;
import static com.jvn.editor.ui.actioneditor.PuppeteerControls.STYLE_TEXT_FIELD;
import static com.jvn.editor.ui.actioneditor.PuppeteerControls.makeToolbarLabel;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.stream.Collectors;
import javafx.geometry.Insets;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import org.jspecify.annotations.Nullable;

/** The dialogs that save part of a track as a reusable clip, and apply a saved clip to a track. */
final class PuppeteerClipDialogs {
    private static final String REPLACE_RANGE = "Replace Range";

    private final ActionEditorDialogOverlay overlay;
    private final PuppeteerErrorDialog errors;

    /** Creates the dialogs. They open in {@code overlay}, and failures are explained by {@code errors}. */
    PuppeteerClipDialogs(ActionEditorDialogOverlay overlay, PuppeteerErrorDialog errors) {
        this.overlay = overlay;
        this.errors = errors;
    }

    /**
     * Asks for a name and saves the keyframes of a track between two times as a clip. Does nothing if there are
     * no keyframes in that range. Without a project, it shows an error instead of the dialog.
     *
     * <p>The name can contain slashes to put the clip into a folder. The dialog stays open if the name isn't
     * usable or saving fails.
     *
     * @param projectRoot the project that owns the clip
     * @param track the track to copy from; it isn't changed
     * @param start start of the range in milliseconds
     * @param end end of the range in milliseconds
     * @param onSaved receives the clip's file name after it was saved
     */
    void showSave(@Nullable File projectRoot, EntityTrack track, double start, double end, Consumer<String> onSaved) {
        AnimationClip clip = new AnimationClip(track.getEntityName() + "_clip");
        clip.captureFromTrack(track, start, end);
        if (clip.getChannels().isEmpty()) return;

        AnimationClipLibrary library = AnimationClipLibrary.of(projectRoot);
        if (!library.canSave()) {
            errors.showSaveFailed("clip '" + clip.getName() + "'", "No project root set.");
            return;
        }

        TextField clipPathField = new TextField(clip.getName());
        clipPathField.setPromptText("motion/hero_enter");
        clipPathField.setStyle(STYLE_TEXT_FIELD);

        Label summary = makeToolbarLabel(
            String.format(
                Locale.ROOT,
                "Range %.0fms → %.0fms  •  %.0fms  •  %d animated channel(s)",
                start,
                end,
                clip.getDurationMs(),
                clip.getChannels().size()
            )
        );
        summary.setWrapText(true);

        Label hint = makeToolbarLabel("Use nested paths to organize clips into folders under config/puppeteer/clips.");
        hint.setWrapText(true);

        VBox content = new VBox(8,
            makeToolbarLabel("Clip Path"),
            clipPathField,
            summary,
            hint
        );
        content.setPadding(new Insets(4, 4, 0, 4));

        overlay.showDialog(
            "Save Clip",
            "Save the selected track range as a reusable clip.",
            content,
            ActionEditorDialogOverlay.ActionSpec.neutral("Cancel", overlay::hideOverlay).defaultFocus(true),
            ActionEditorDialogOverlay.ActionSpec.stayOpen("Save", ActionEditorDialogOverlay.ButtonStyle.ACCENT, () -> {
                try {
                    String fileName = library.save(clip, clipPathField.getText());
                    if (fileName == null) {
                        clipPathField.requestFocus();
                        return;
                    }
                    onSaved.accept(fileName);
                    overlay.hideOverlay();
                } catch (IOException ex) {
                    errors.showSaveFailed("clip '" + clip.getName() + "'", ex.getMessage());
                }
            })
        );
    }

    /** Lets the user choose a clip and applies it at the playhead. Does nothing when there are no clips. */
    void showLoad(@Nullable File projectRoot, EntityTrack track, DoubleSupplier playheadMs, Runnable onApplied) {
        List<AnimationClipLibrary.Entry> entries = AnimationClipLibrary.of(projectRoot).list();
        if (entries.isEmpty()) return;

        TextField filterField = new TextField();
        filterField.setPromptText("Filter clips...");
        filterField.setStyle(STYLE_TEXT_FIELD);

        ListView<AnimationClipLibrary.Entry> clipList = new ListView<>();
        clipList.setCellFactory(list -> new ClipCell());
        clipList.setPrefHeight(280);
        clipList.setMinHeight(180);
        clipList.setStyle("-fx-background-color: #14171d; -fx-control-inner-background: #14171d;");

        Label selectionMeta = makeToolbarLabel("");
        selectionMeta.setWrapText(true);
        Label selectionProps = makeToolbarLabel("");
        selectionProps.setWrapText(true);

        TextField durationScaleField = new TextField("1.00");
        durationScaleField.setStyle(STYLE_TEXT_FIELD);
        durationScaleField.setPrefColumnCount(5);

        ComboBox<String> applyModeBox = new ComboBox<>();
        applyModeBox.getItems().setAll("Layer On Top", REPLACE_RANGE);
        applyModeBox.setValue("Layer On Top");
        applyModeBox.setStyle(STYLE_TEXT_FIELD);

        CheckBox reverseClipCheck = new CheckBox("Reverse motion");
        reverseClipCheck.setTooltip(new Tooltip("Apply the clip backwards without modifying the saved clip."));
        reverseClipCheck.setStyle("-fx-text-fill: #d0d0d0;");

        Runnable refreshClipFilter = () -> {
            String query = filterField.getText() == null ? "" : filterField.getText().trim().toLowerCase(Locale.ROOT);
            clipList.getItems().clear();
            for (AnimationClipLibrary.Entry entry : entries) {
                if (query.isBlank()
                    || entry.displayName().toLowerCase(Locale.ROOT).contains(query)
                    || entry.relativePath().toLowerCase(Locale.ROOT).contains(query)) {
                    clipList.getItems().add(entry);
                }
            }
            if (!clipList.getItems().isEmpty() && clipList.getSelectionModel().getSelectedItem() == null) {
                clipList.getSelectionModel().select(0);
            }
        };
        filterField.textProperty().addListener((obs, oldValue, newValue) -> refreshClipFilter.run());

        clipList.getSelectionModel().selectedItemProperty().addListener((obs, oldValue, newValue) -> {
            if (newValue == null) {
                selectionMeta.setText("");
                selectionProps.setText("");
                return;
            }
            selectionMeta.setText("Target: " + track.getEntityName() + "  •  " + clipMetaLine(newValue.clip()));
            selectionProps.setText("Channels: " + clipPropertySummary(newValue.clip()));
        });
        refreshClipFilter.run();

        HBox options = new HBox(10,
            new VBox(4, makeToolbarLabel("Scale"), durationScaleField),
            new VBox(4, makeToolbarLabel("Apply Mode"), applyModeBox),
            new VBox(4, makeToolbarLabel("Transform"), reverseClipCheck)
        );
        VBox preview = new VBox(6,
            makeToolbarLabel("Clip Preview"),
            selectionMeta,
            selectionProps
        );
        preview.setStyle(STYLE_SIDEBAR_CARD);

        VBox content = new VBox(10,
            filterField,
            clipList,
            preview,
            options
        );
        content.setPadding(new Insets(4, 4, 0, 4));

        overlay.showDialog(
            "Load Clip",
            "Apply a saved clip to '" + track.getEntityName() + "' at playhead.",
            content,
            ActionEditorDialogOverlay.ActionSpec.neutral("Cancel", overlay::hideOverlay).defaultFocus(true),
            ActionEditorDialogOverlay.ActionSpec.stayOpen("Apply", ActionEditorDialogOverlay.ButtonStyle.ACCENT, () -> {
                AnimationClipLibrary.Entry selectedClip = clipList.getSelectionModel().getSelectedItem();
                if (selectedClip == null) {
                    clipList.requestFocus();
                    return;
                }
                double scale;
                try {
                    scale = Math.max(0.05, NumberFields.parse(durationScaleField.getText().trim()));
                } catch (Exception ex) {
                    durationScaleField.requestFocus();
                    return;
                }
                boolean replaceRange = REPLACE_RANGE.equals(applyModeBox.getValue());
                try {
                    AnimationClip clip = reverseClipCheck.isSelected()
                        ? selectedClip.clip().reversed()
                        : selectedClip.clip();
                    applyClipToTrack(clip, track, playheadMs.getAsDouble(), scale, replaceRange);
                    onApplied.run();
                    overlay.hideOverlay();
                } catch (Exception ex) {
                    errors.show(PuppeteerErrorType.CLIP, "Clip Load Failed",
                        "Could not apply clip '" + selectedClip.displayName() + "'", ex.getMessage(), ex);
                }
            })
        );
    }

    /** Shows a clip's name above its folder, length and number of keyframes. */
    private static final class ClipCell extends ListCell<AnimationClipLibrary.Entry> {
        @Override
        protected void updateItem(AnimationClipLibrary.Entry item, boolean empty) {
            super.updateItem(item, empty);
            setText(null);
            if (empty || item == null) {
                setGraphic(null);
                return;
            }
            Label name = new Label(item.displayName());
            name.setStyle("-fx-text-fill: #f0f0f0; -fx-font-size: 12px; -fx-font-weight: bold;");
            Label meta = new Label(item.folder().isBlank()
                ? clipMetaLine(item.clip())
                : item.folder() + "  •  " + clipMetaLine(item.clip()));
            meta.setStyle("-fx-text-fill: #8c8c8c; -fx-font-size: 10px;");
            VBox box = new VBox(2, name, meta);
            box.setMinWidth(0);
            setGraphic(box);
        }
    }

    /** Returns the clip's length, number of animated properties and number of keyframes as one line. */
    private static String clipMetaLine(AnimationClip clip) {
        return String.format(
            Locale.ROOT,
            "%.0fms  •  %d channel(s)  •  %d key(s)",
            clip.getDurationMs(),
            clip.getChannels().size(),
            clip.getKeyframeCount()
        );
    }

    /** Returns the names of the properties that a clip animates, separated by commas. */
    private static String clipPropertySummary(AnimationClip clip) {
        if (clip.getChannels().isEmpty()) return "No animated channels";
        return clip.getChannels().keySet().stream()
            .map(PropertyType::getDisplayName)
            .collect(Collectors.joining(", "));
    }

    /**
     * Copies a clip's keyframes to a track.
     *
     * @param insertTimeMs time on the timeline where the clip starts
     * @param durationScale factor for the clip's length: 2 plays it half as fast. Values below 0.05 count as
     *     0.05.
     * @param replaceRange whether keyframes that the track already has during the clip are removed first. Only
     *     properties that the clip animates are affected.
     */
    static void applyClipToTrack(
        AnimationClip clip,
        EntityTrack track,
        double insertTimeMs,
        double durationScale,
        boolean replaceRange
    ) {
        double scale = Math.max(0.05, durationScale);
        if (replaceRange) {
            double endTimeMs = insertTimeMs + clip.getDurationMs() * scale;
            for (PropertyType property : clip.getChannels().keySet()) {
                List<Keyframe> existing = new ArrayList<>(track.getKeyframes(property));
                for (Keyframe keyframe : existing) {
                    double time = keyframe.getTimeMs();
                    if (time >= insertTimeMs - 0.001 && time <= endTimeMs + 0.001) {
                        track.removeKeyframe(property, keyframe);
                    }
                }
            }
        }
        clip.applyToTrack(track, insertTimeMs, scale);
    }
}
