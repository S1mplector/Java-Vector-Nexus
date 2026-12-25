package com.jvn.editor.ui.actioneditor;

import static com.jvn.editor.ui.actioneditor.PuppeteerControls.STYLE_BTN_DARK;
import static com.jvn.editor.ui.actioneditor.PuppeteerControls.sectionLabel;
import static com.jvn.editor.ui.actioneditor.PuppeteerControls.spacer;

import com.jvn.editor.ui.EditorPathExplorer;
import java.io.File;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.Window;
import org.jspecify.annotations.Nullable;

/** The dialog that records the preview as an animated GIF or a sequence of PNG images. */
final class PuppeteerRecordDialog {
    /** The timeline controls a recording needs. */
    interface Playback {
        void pause();

        /** Moves the playhead and draws that moment in the preview. */
        void showFrame(double timeMs);
    }

    private final ActionEditorDialogOverlay overlay;

    PuppeteerRecordDialog(ActionEditorDialogOverlay overlay) {
        this.overlay = overlay;
    }

    /** Asks what to record, then shows progress and the result. */
    void show(Window owner,
              @Nullable File projectRoot,
              @Nullable PuppeteerPreviewRecorder recorder,
              AnimationProject project,
              @Nullable String timelineName,
              @Nullable Canvas previewCanvas,
              Playback playback) {
        if (recorder == null || projectRoot == null) {
            overlay.showDialog(
                "Record Preview as GIF",
                "Recording requires a saved project (no project root is set).",
                null,
                ActionEditorDialogOverlay.ActionSpec.accent("Close", overlay::hideOverlay));
            return;
        }
        if (recorder.isActive()) {
            overlay.showDialog(
                "Record Preview as GIF",
                "A recording is already in progress.",
                null,
                ActionEditorDialogOverlay.ActionSpec.accent("OK", overlay::hideOverlay));
            return;
        }

        double durationMs = Math.max(100.0, project.getTotalDurationMs());
        double loopStart = project.hasLoopRegion() ? project.getLoopStartMs() : 0.0;
        double loopEnd = project.hasLoopRegion() ? project.getLoopEndMs() : durationMs;

        String defaultBaseName = (timelineName != null && !timelineName.isBlank())
            ? timelineName.trim()
            : "preview";
        File defaultDir = projectRoot.toPath().resolve("exports").resolve("puppeteer").toFile();

        TextField tfBaseName = new TextField(defaultBaseName);
        tfBaseName.setPrefColumnCount(20);
        TextField tfOutputDir = new TextField(defaultDir.getAbsolutePath());
        tfOutputDir.setPrefColumnCount(28);
        Button btnBrowse = new Button("Browse...");
        btnBrowse.setStyle(STYLE_BTN_DARK);
        btnBrowse.setOnAction(ev -> {
            DirectoryChooser chooser = new DirectoryChooser();
            chooser.setTitle("Choose recording output directory");
            File current = new File(tfOutputDir.getText().trim());
            File initial = current.isDirectory() ? current
                : (current.getParentFile() != null && current.getParentFile().isDirectory()
                    ? current.getParentFile()
                    : projectRoot);
            if (initial != null && initial.isDirectory()) chooser.setInitialDirectory(initial);
            File picked = chooser.showDialog(owner);
            if (picked != null) tfOutputDir.setText(picked.getAbsolutePath());
        });

        TextField tfStart = new TextField(String.valueOf((long) loopStart));
        tfStart.setPrefColumnCount(7);
        TextField tfEnd = new TextField(String.valueOf((long) loopEnd));
        tfEnd.setPrefColumnCount(7);
        Spinner<Integer> spFps = new Spinner<>();
        spFps.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 60, 24));
        spFps.setEditable(true);
        spFps.setPrefWidth(90);
        CheckBox cbGif = new CheckBox("Animated GIF");
        cbGif.setSelected(true);
        CheckBox cbPng = new CheckBox("PNG sequence");
        cbPng.setSelected(false);

        // Resolution controls — default to canvas dimensions, lock aspect by default.
        int nativeW = previewCanvas != null ? Math.max(1, (int) Math.round(previewCanvas.getWidth())) : 1280;
        int nativeH = previewCanvas != null ? Math.max(1, (int) Math.round(previewCanvas.getHeight())) : 720;
        double aspectRatio = nativeH == 0 ? 1.0 : (double) nativeW / nativeH;

        Spinner<Integer> spWidth = new Spinner<>();
        spWidth.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(16, 4096, nativeW, 16));
        spWidth.setEditable(true);
        spWidth.setPrefWidth(120);

        Spinner<Integer> spHeight = new Spinner<>();
        spHeight.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(16, 4096, nativeH, 16));
        spHeight.setEditable(true);
        spHeight.setPrefWidth(120);

        CheckBox cbLockAspect = new CheckBox("Lock aspect");
        cbLockAspect.setSelected(true);

        Button btnResetRes = new Button("Native");
        btnResetRes.setStyle(STYLE_BTN_DARK);
        btnResetRes.setTooltip(new Tooltip("Reset to native preview size (" + nativeW + " x " + nativeH + ")"));
        btnResetRes.setOnAction(ev -> {
            spWidth.getValueFactory().setValue(nativeW);
            spHeight.getValueFactory().setValue(nativeH);
        });

        // Lock aspect ratio: editing one side updates the other.
        final boolean[] aspectGuard = {false};
        spWidth.valueProperty().addListener((obs, oldV, newV) -> {
            if (!cbLockAspect.isSelected() || aspectGuard[0] || newV == null) return;
            aspectGuard[0] = true;
            try {
                int derivedH = Math.max(16, Math.min(4096, (int) Math.round(newV / aspectRatio)));
                spHeight.getValueFactory().setValue(derivedH);
            } finally {
                aspectGuard[0] = false;
            }
        });
        spHeight.valueProperty().addListener((obs, oldV, newV) -> {
            if (!cbLockAspect.isSelected() || aspectGuard[0] || newV == null) return;
            aspectGuard[0] = true;
            try {
                int derivedW = Math.max(16, Math.min(4096, (int) Math.round(newV * aspectRatio)));
                spWidth.getValueFactory().setValue(derivedW);
            } finally {
                aspectGuard[0] = false;
            }
        });

        ProgressBar progress = new ProgressBar(0.0);
        progress.setPrefWidth(420);
        progress.setMaxWidth(Double.MAX_VALUE);
        progress.setVisible(false);
        progress.setManaged(false);

        Label lblStatus = new Label("Captures the preview canvas frame-by-frame using the chosen FPS.");
        lblStatus.setWrapText(true);
        lblStatus.setStyle("-fx-text-fill: #989898; -fx-font-size: 11px;");

        HBox baseRow = new HBox(8, tfBaseName);
        HBox.setHgrow(tfBaseName, Priority.ALWAYS);
        tfBaseName.setMaxWidth(Double.MAX_VALUE);

        HBox outputRow = new HBox(6, tfOutputDir, btnBrowse);
        HBox.setHgrow(tfOutputDir, Priority.ALWAYS);
        tfOutputDir.setMaxWidth(Double.MAX_VALUE);

        HBox rangeRow = new HBox(6,
            new Label("Start"), tfStart,
            spacer(8),
            new Label("End"), tfEnd);
        rangeRow.setAlignment(Pos.CENTER_LEFT);

        HBox fpsRow = new HBox(6,
            new Label("FPS"), spFps,
            spacer(12),
            cbGif, cbPng);
        fpsRow.setAlignment(Pos.CENTER_LEFT);

        HBox resolutionRow = new HBox(6,
            new Label("Width"), spWidth,
            new Label("\u00d7"), spHeight,
            spacer(8),
            cbLockAspect,
            spacer(8),
            btnResetRes);
        resolutionRow.setAlignment(Pos.CENTER_LEFT);

        Label headerBaseName = sectionLabel("Base name");
        Label headerOutputDir = sectionLabel("Output directory");
        Label headerRange = sectionLabel("Time range (ms)");
        Label headerFps = sectionLabel("Playback");
        Label headerResolution = sectionLabel("Resolution");

        VBox content = new VBox(6,
            headerBaseName, baseRow,
            headerOutputDir, outputRow,
            headerRange, rangeRow,
            headerFps, fpsRow,
            headerResolution, resolutionRow,
            progress, lblStatus);
        content.setFillWidth(true);
        content.setSpacing(6);
        content.getStyleClass().add("puppeteer-record-form");

        // Holders so callbacks can mutate state.
        final Runnable[] showInitialActions = {null};
        final Runnable[] showRecordingActions = {null};
        final Runnable[] showFinishedActions = {null};
        // Captured at record-start so the post-export Reveal button can target it
        // even after the user typed something else into the directory field afterwards.
        final File[] lastOutputDir = {null};
        final AtomicReference<Consumer<String>> showErrorAction =
            new AtomicReference<>();

        Runnable beginRecording = () -> {
            double startMs;
            double endMs;
            try {
                startMs = NumberFields.parse(tfStart.getText().trim());
                endMs = NumberFields.parse(tfEnd.getText().trim());
            } catch (NumberFormatException ex) {
                lblStatus.setText("Start and End must be numeric milliseconds.");
                showInitialActions[0].run();
                return;
            }
            if (endMs <= startMs) {
                lblStatus.setText("End must be greater than Start.");
                showInitialActions[0].run();
                return;
            }
            String baseName = tfBaseName.getText().trim();
            if (baseName.isEmpty()) {
                lblStatus.setText("Choose a base name for the output files.");
                showInitialActions[0].run();
                return;
            }
            String dirPath = tfOutputDir.getText().trim();
            if (dirPath.isEmpty()) {
                lblStatus.setText("Choose an output directory.");
                showInitialActions[0].run();
                return;
            }
            File outputDir = new File(dirPath);
            if (!cbGif.isSelected() && !cbPng.isSelected()) {
                lblStatus.setText("Enable at least one output format (GIF or PNG sequence).");
                showInitialActions[0].run();
                return;
            }
            int fps = spFps.getValue() != null ? spFps.getValue() : 24;
            int outW = spWidth.getValue() != null ? spWidth.getValue() : nativeW;
            int outH = spHeight.getValue() != null ? spHeight.getValue() : nativeH;
            PuppeteerPreviewRecorder.Spec spec = new PuppeteerPreviewRecorder.Spec(
                outputDir, baseName, startMs, endMs, fps,
                cbPng.isSelected(), cbGif.isSelected(),
                outW, outH);

            if (project.isPlaying()) playback.pause();

            // Snapshot the output folder so the finished-state Reveal action survives
            // the user editing the directory field after recording completes.
            lastOutputDir[0] = outputDir;

            tfBaseName.setDisable(true);
            tfOutputDir.setDisable(true);
            btnBrowse.setDisable(true);
            tfStart.setDisable(true);
            tfEnd.setDisable(true);
            spFps.setDisable(true);
            cbGif.setDisable(true);
            cbPng.setDisable(true);
            spWidth.setDisable(true);
            spHeight.setDisable(true);
            cbLockAspect.setDisable(true);
            btnResetRes.setDisable(true);

            progress.setVisible(true);
            progress.setManaged(true);
            progress.setProgress(0.0);
            lblStatus.setText("Recording " + spec.frameCount() + " frames at " + fps + " fps...");
            showRecordingActions[0].run();

            recorder.record(spec, new PuppeteerPreviewRecorder.Hooks() {
                @Override
                public void seekAndRender(double timeMs) {
                    playback.showFrame(timeMs);
                }
                @Override
                public void onProgress(double normalizedProgress) {
                    progress.setProgress(normalizedProgress);
                }
                @Override
                public void onFinished(PuppeteerPreviewRecorder.Result result) {
                    if (result.success()) {
                        StringBuilder sb = new StringBuilder("Recording complete:\n");
                        for (File f : result.outputs()) {
                            sb.append("• ").append(f.getAbsolutePath()).append('\n');
                        }
                        lblStatus.setText(sb.toString().trim());
                        showFinishedActions[0].run();
                    } else {
                        showErrorAction.get().accept(result.error());
                    }
                }
            });
        };

        showInitialActions[0] = () -> overlay.showDialog(
            "Record Preview as GIF",
            "Capture the preview canvas frame-by-frame to PNG and/or animated GIF.",
            content,
            ActionEditorDialogOverlay.ActionSpec.neutral("Cancel", () -> {
                if (recorder.isActive()) recorder.cancel();
            }),
            ActionEditorDialogOverlay.ActionSpec.stayOpen("Start Recording",
                ActionEditorDialogOverlay.ButtonStyle.ACCENT, beginRecording));

        showRecordingActions[0] = () -> overlay.showDialog(
            "Recording Puppeteer Preview",
            "Recording is in progress. Stay on this dialog to monitor progress.",
            content,
            ActionEditorDialogOverlay.ActionSpec.danger("Cancel Recording", () -> {
                if (recorder.isActive()) recorder.cancel();
            }));

        showFinishedActions[0] = () -> overlay.showDialog(
            "Recording Complete",
            "Files were written to disk.",
            content,
            ActionEditorDialogOverlay.ActionSpec.accent("Reveal in Folder", () -> {
                File dir = lastOutputDir[0];
                if (dir == null || !dir.isDirectory()) {
                    lblStatus.setText("Output folder is no longer available.");
                    return;
                }
                if (!EditorPathExplorer.show(owner, dir)) {
                    lblStatus.setText("Could not reveal folder: " + dir.getAbsolutePath());
                }
            }),
            ActionEditorDialogOverlay.ActionSpec.neutral("Close", overlay::hideOverlay));

        showErrorAction.set(errorMessage -> {
            lblStatus.setText("Recording failed: " + errorMessage);
            tfBaseName.setDisable(false);
            tfOutputDir.setDisable(false);
            btnBrowse.setDisable(false);
            tfStart.setDisable(false);
            tfEnd.setDisable(false);
            spFps.setDisable(false);
            cbGif.setDisable(false);
            cbPng.setDisable(false);
            spWidth.setDisable(false);
            spHeight.setDisable(false);
            cbLockAspect.setDisable(false);
            btnResetRes.setDisable(false);
            progress.setVisible(false);
            progress.setManaged(false);
            showInitialActions[0].run();
        });

        showInitialActions[0].run();
    }
}
