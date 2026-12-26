package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

/** The audio cue, event cue and recording dialogs, opened through the window as a user opens them. */
@ExtendWith(FxToolkitExtension.class)
class PuppeteerCueDialogsFxTest {
    @TempDir Path root;

    @Test
    void audioCueIsAddedAtThePlayhead() throws Exception {
        Files.createDirectories(root.resolve("assets/audio"));
        Files.write(root.resolve("assets/audio/rain.ogg"), new byte[] {1});
        Files.write(root.resolve("assets/audio/wind.ogg"), new byte[] {1});
        withWindow(window -> {
            window.project.setPlayheadMs(250);
            window.showAddAudioCueDialog();
            var overlay = window.overlayDialog;
            ListView<?> library = all(overlay, ListView.class).get(0);
            assertEquals(2, library.getItems().size());

            press(overlay, "Add Cue");
            assertTrue(overlay.isShowingOverlay());
            assertTrue(window.project.getAudioCues().isEmpty());

            field(overlay, "Filter project audio...").setText("WIND");
            assertEquals(1, library.getItems().size());
            library.getSelectionModel().select(0);
            all(overlay, RadioButton.class).stream()
                .filter(button -> button.getText().equals("voice")).findFirst().orElseThrow().setSelected(true);
            all(overlay, Slider.class).get(0).setValue(0.5);
            press(overlay, "Add Cue");

            assertFalse(overlay.isShowingOverlay());
            AudioCue cue = window.project.getAudioCues().get(0);
            assertEquals(250, cue.getTimeMs());
            assertEquals("assets/audio/wind.ogg", cue.getAudioFile());
            assertEquals("voice", cue.getChannel());
            assertEquals(0.5, cue.getVolume());
        });
    }

    @Test
    void eventCueIsCreatedEditedAndDeleted() throws Exception {
        withWindow(window -> {
            window.project.setPlayheadMs(100);
            window.showEventCueManagerDialog(null);
            var overlay = window.overlayDialog;
            type(overlay).setValue("scene");
            type(overlay).getOnAction().handle(new javafx.event.ActionEvent());
            assertTrue(all(overlay, Label.class).stream().anyMatch(label -> "Scene / BG Id".equals(label.getText())));
            field(overlay, "expression / id / name").setText(" forest ");
            field(overlay, "optional image path").setText("bg/forest.png");
            extra(overlay).setText("fade = 200\nnot a pair\n=x");
            press(overlay, "Save Cue");

            EditorEventCue cue = window.project.getEditorEventCues().get(0);
            assertEquals(100, cue.getTimeMs());
            assertEquals("scene", cue.getType());
            assertEquals(Map.of("id", "forest", "path", "bg/forest.png", "fade", "200"), cue.getPayloadView());

            field(overlay, "playhead ms").setText("soon");
            press(overlay, "Save Cue");
            assertEquals(100, cue.getTimeMs());
            field(overlay, "playhead ms").setText("300");
            press(overlay, "Save Cue");
            assertEquals(1, window.project.getEditorEventCues().size());
            assertEquals(300, window.project.getEditorEventCues().get(0).getTimeMs());

            press(overlay, "Delete Cue");
            assertTrue(window.project.getEditorEventCues().isEmpty());
        });
    }

    @Test
    void everyEventCueTypeKeepsItsDataWhenOpenedAndSaved() throws Exception {
        List<EditorEventCue> cues = List.of(
            new EditorEventCue(10, "hide", Map.of("target", "hero")),
            new EditorEventCue(20, "show", Map.of("target", "hero", "expression", "happy", "path", "h.png", "position", "left")),
            new EditorEventCue(30, "replace", Map.of("target", "hero", "expression", "sad", "path", "s.png")),
            new EditorEventCue(40, "dialogue_marker", Map.of("id", "line_4")),
            new EditorEventCue(50, "script_call", Map.of("name", "shake", "arg", "5")),
            new EditorEventCue(60, "sparkle", Map.of("value", "v", "path", "p", "position", "q", "size", "3")));
        withWindow(window -> {
            for (EditorEventCue cue : cues) {
                Map<String, String> before = Map.copyOf(cue.getPayloadView());
                String type = cue.getType();
                window.project.addEditorEventCue(cue);
                window.showEventCueManagerDialog(cue);
                press(window.overlayDialog, "Save Cue");
                assertEquals(type, cue.getType());
                assertEquals(before, cue.getPayloadView(), type);
            }
            assertEquals(cues.size(), window.project.getEditorEventCues().size());
        });
    }

    @Test
    void changingTheExpressionReplacesTheOldSprites() throws Exception {
        assertEquals(Map.of("target", "hero", "value", "sad", "path", "hero/sad.png", "layers", "face=hero/sad_face.png"),
            changeExpression(Map.of("target", "hero", "value", "happy",
                "path", "hero/happy.png", "layers", "face=hero/happy_face.png"), "sad", null));
    }

    @Test
    void spritesChosenByHandAreKept() throws Exception {
        Map<String, String> custom = Map.of("target", "hero", "value", "happy",
            "path", "mine.png", "layers", "face=mine_face.png");
        assertEquals(custom, changeExpression(custom, "happy", null));
        assertEquals(Map.of("target", "hero", "value", "sad", "path", "mine.png", "layers", "face=other.png"),
            changeExpression(custom, "sad", "layers=face=other.png"));
    }

    /** Opens a cue, changes its expression and perhaps its extra payload, saves it and returns its payload. */
    private static Map<String, String> changeExpression(Map<String, String> before, String expression, String extra)
            throws Exception {
        return FxToolkit.runFx(() -> {
            var overlay = new ActionEditorDialogOverlay();
            var project = new AnimationProject();
            var cue = new EditorEventCue(10, "expression", before);
            project.addEditorEventCue(cue);
            new PuppeteerEventCueDialog(overlay).show(project, cue, (type, payload, target, name, path) -> {
                payload.putIfAbsent("path", target + "/" + name + ".png");
                payload.putIfAbsent("layers", "face=" + target + "/" + name + "_face.png");
            }, () -> {});
            field(overlay, "expression / id / name").setText(expression);
            if (extra != null) extra(overlay).setText(extra);
            press(overlay, "Save Cue");
            return Map.copyOf(cue.getPayloadView());
        });
    }

    @Test
    void expressionKeyframeIsAddedAtTheChosenTime() throws Exception {
        withWindow(window -> {
            window.project.setPlayheadMs(80);
            window.showExpressionKeyframeDialog("hero", "missing");
            var overlay = window.overlayDialog;
            List<ComboBox<String>> combos = combos(overlay);
            assertEquals("hero", combos.get(0).getValue());
            assertEquals("neutral", combos.get(1).getValue());
            assertTrue(says(overlay,
                "No mapping found; the expression name will still export for VN runtime playback."));

            combos.get(1).getEditor().setText(" ");
            combos.get(1).setValue("");
            press(overlay, "Add Keyframe");
            assertTrue(overlay.isShowingOverlay());
            combos.get(1).setValue("smile");
            field(overlay, "ms").setText("later");
            press(overlay, "Add Keyframe");
            assertTrue(overlay.isShowingOverlay());
            assertTrue(window.project.getEditorEventCues().isEmpty());

            field(overlay, "ms").setText("120");
            field(overlay, "optional path override").setText(" hero/smile.png ");
            assertTrue(says(overlay, "Sprite path resolved:  hero/smile.png "));
            String preview = all(overlay, TextArea.class).get(0).getText();
            press(overlay, "Add Keyframe");

            assertFalse(overlay.isShowingOverlay());
            EditorEventCue cue = window.project.getEditorEventCues().get(0);
            assertEquals(120, cue.getTimeMs());
            assertEquals("expression", cue.getType());
            assertEquals(Map.of("target", "hero", "value", "smile", "path", "hero/smile.png"), cue.getPayloadView());
            assertEquals(preview, cue.getDslPreview());
            assertTrue(window.dirty);
        });
    }

    @Test
    void recordingChecksItsSettingsBeforeStarting() throws Exception {
        withWindow(window -> {
            window.showRecordGifDialog();
            var overlay = window.overlayDialog;
            List<TextField> fields = all(overlay, TextField.class);
            assertTrue(fields.stream().anyMatch(f -> f.getText().equals(
                root.resolve("exports").resolve("puppeteer").toFile().getAbsolutePath())));
            TextField start = fields.stream().filter(f -> f.getText().equals("0")).findFirst().orElseThrow();
            start.setText("999999999");
            press(overlay, "Start Recording");
            assertTrue(says(overlay, "End must be greater than Start."));
            start.setText("x");
            press(overlay, "Start Recording");
            assertTrue(says(overlay, "Start and End must be numeric milliseconds."));
            assertFalse(Files.exists(root.resolve("exports")));
            press(overlay, "Cancel");
            assertFalse(overlay.isShowingOverlay());
        });
    }

    @Test
    void recordingWritesTheChosenFiles() throws Exception {
        var window = FxToolkit.runFx(() -> {
            var opened = new PuppeteerWindow();
            opened.setProjectRoot(root.toFile());
            opened.showRecordGifDialog();
            var overlay = opened.overlayDialog;
            List<TextField> fields = all(overlay, TextField.class);
            fields.stream().filter(f -> f.getText().equals("0")).findFirst().orElseThrow().setText("40");
            fields.stream().filter(f -> f.getText().equals(String.valueOf((long) opened.project.getTotalDurationMs())))
                .findFirst().orElseThrow().setText("120");
            all(overlay, CheckBox.class).stream()
                .filter(box -> box.getText().equals("PNG sequence")).findFirst().orElseThrow().setSelected(true);
            press(overlay, "Start Recording");
            return opened;
        });
        try {
            long deadline = System.nanoTime() + 20_000_000_000L;
            while (!FxToolkit.runFx(() -> says(window.overlayDialog, "Recording Complete"))) {
                assertTrue(System.nanoTime() < deadline, "the recording did not finish");
                Thread.sleep(20);
            }
            assertEquals(120, FxToolkit.runFx(window.project::getPlayheadMs), 1);
            try (var files = Files.walk(root.resolve("exports/puppeteer"))) {
                List<String> names = files.filter(Files::isRegularFile).map(p -> p.getFileName().toString()).toList();
                assertEquals(1, names.stream().filter(name -> name.endsWith(".gif")).count(), names.toString());
                assertEquals(3, names.stream().filter(name -> name.endsWith(".png")).count(), names.toString());
            }
        } finally {
            FxToolkit.runFx(() -> { PuppeteerWindows.closeWithoutSaving(window); return null; });
        }
    }

    @Test
    void recordingNeedsAProject() throws Exception {
        FxToolkit.runFx(() -> {
            var window = new PuppeteerWindow();
            try {
                window.showRecordGifDialog();
                assertTrue(says(window.overlayDialog, "Recording requires a saved project (no project root is set)."));
            } finally {
                PuppeteerWindows.closeWithoutSaving(window);
            }
            return null;
        });
    }

    private void withWindow(Consumer<PuppeteerWindow> test) throws Exception {
        FxToolkit.runFx(() -> {
            var window = new PuppeteerWindow();
            try {
                window.setProjectRoot(root.toFile());
                test.accept(window);
            } finally {
                PuppeteerWindows.closeWithoutSaving(window);
            }
            return null;
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static List<ComboBox<String>> combos(Node overlay) {
        return (List) all(overlay, ComboBox.class);
    }

    private static ComboBox<String> type(Node overlay) {
        return combos(overlay).get(0);
    }

    private static TextArea extra(Node overlay) {
        return all(overlay, TextArea.class).stream().filter(TextArea::isEditable).findFirst().orElseThrow();
    }

    private static TextField field(Node overlay, String prompt) {
        return all(overlay, TextField.class).stream()
            .filter(field -> prompt.equals(field.getPromptText())).findFirst().orElseThrow();
    }

    private static boolean says(Node overlay, String text) {
        return all(overlay, Label.class).stream().anyMatch(label -> text.equals(label.getText()));
    }

    private static void press(Node overlay, String text) {
        all(overlay, Button.class).stream()
            .filter(button -> text.equals(button.getText())).findFirst().orElseThrow().fire();
    }

    private static <T> List<T> all(Node node, Class<T> type) {
        List<T> found = new ArrayList<>();
        collect(node, type, found);
        return found;
    }

    private static <T> void collect(Node node, Class<T> type, List<T> found) {
        if (type.isInstance(node)) found.add(type.cast(node));
        if (node instanceof ScrollPane scroll && scroll.getContent() != null) collect(scroll.getContent(), type, found);
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) collect(child, type, found);
        }
    }
}
