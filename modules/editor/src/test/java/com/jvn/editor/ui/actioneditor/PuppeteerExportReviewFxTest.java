package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.animation.TimelineRegistry;
import com.jvn.core.scene2d.Sprite2D;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import com.jvn.scripting.jes.runtime.JesScene2D;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

/** What Puppeteer shows before it registers a timeline or generates code, opened through the window. */
@ExtendWith(FxToolkitExtension.class)
class PuppeteerExportReviewFxTest {
    private static final String STRICT_ORBIT = "Treat orbit-pivot warnings as blocking for this ";
    private static final String STRICT_LAYERS = "Treat unresolved-layer warnings as blocking for this ";

    @TempDir Path root;

    @Test
    void stagingAnEditedSidestepUsesTheOriginalSceneOnEveryPass() throws Exception {
        withWindow(window -> {
            var scene = new JesScene2D();
            var actor = new Sprite2D("juniper.png", 100, 200);
            actor.setPosition(960, 800);
            scene.add(actor);
            scene.registerEntity("juniper", actor);
            window.setRuntimeExportBaselines(PuppeteerTimelineBaselines.captureRuntimeExportBaselines(scene));
            window.setScene(scene);
            var project = window.project;
            var track = project.getOrCreateTrack("juniper");
            int time = 0;
            for (double x : new double[]{960, 1020, 1200, 1020, 960}) {
                track.addKeyframe(PropertyType.X, new Keyframe(time, x));
                time += 750;
            }
            track.addKeyframe(PropertyType.Y, new Keyframe(0, 800));
            track.addKeyframe(PropertyType.Y, new Keyframe(1500, 760));
            project.setPlayheadMs(1500);
            String original = CodeExporter.export(project);
            assertTrue(original.contains("x: 240"), original);
            String edited = original.replace("x: 240", "x: 180");
            window.codePreview.setCode(edited);
            window.codePreview.markManuallyEdited();
            window.stagePreviewFromCode();
            assertEquals(List.of(960.0, 1020.0, 1140.0, 1020.0, 960.0),
                project.getTrack("juniper").getKeyframes(PropertyType.X).stream().map(Keyframe::getValue).toList());
            assertEquals(760, project.getTrack("juniper").getValueAt(PropertyType.Y, 1500));
            window.stagePreviewFromCode();
            assertEquals(1140, project.getTrack("juniper").getValueAt(PropertyType.X, 1500));
            window.discardStagedPreview();
            assertEquals(original, CodeExporter.export(project));

            window.codePreview.setCode(edited);
            window.codePreview.markManuallyEdited();
            window.stagePreviewFromCode();
            window.commitStagedPreview();
            assertEquals(960, project.getInitialSnapshotValue("juniper", PropertyType.X));
            assertEquals(1140, project.getTrack("juniper").getValueAt(PropertyType.X, 1500));
            assertEquals(edited, CodeExporter.export(project));
            window.codePreview.setCode(CodeExporter.exportEditableInline(project, false));
            window.stagePreviewFromCode();
            assertEquals(1140, project.getTrack("juniper").getValueAt(PropertyType.X, 1500));
        });
    }

    @Test
    void aCleanTimelineIsRegisteredAfterItsReview() throws Exception {
        String name = "review_clean";
        try {
            withWindow(window -> {
                move(window, "hero");
                window.tfTimelineName.setText(name);
                int[] followUps = {0};
                window.requestRegisterTimeline(() -> followUps[0]++);
                var overlay = window.overlayDialog;
                assertTrue(says(overlay, "Register Timeline?"));
                assertTrue(says(overlay,
                    "Review exactly what Puppeteer will do before it saves and registers \"" + name + "\"."));
                assertTrue(says(overlay, "Affected: hero"));
                assertTrue(says(overlay, "Write the file to: "
                    + root.resolve("scripts/timelines/" + name + ".jes").toFile().getAbsolutePath()));
                assertTrue(says(overlay, "If that file already exists, write a backup to: "
                    + root.resolve("scripts/timelines/.backups/" + name + ".jes.bak")));
                assertTrue(says(overlay, "Run the requested follow-up action after registration succeeds, "
                    + "such as closing this Puppeteer window."));
                assertFalse(says(overlay,
                    "Keep the currently staged code-preview model as the saved registered model."));
                assertTrue(all(overlay, CheckBox.class).isEmpty());
                assertFalse(Files.exists(saved(name)));

                all(overlay, RadioButton.class).stream()
                    .filter(button -> button.getText().startsWith("Blocking")).findFirst().orElseThrow()
                    .setSelected(true);
                press(overlay, "Register");
                assertFalse(overlay.isShowingOverlay());
                assertEquals(1, followUps[0]);
                assertTrue(read(saved(name)).contains("jes_timeline " + name + " wait"), read(saved(name)));
            });
        } finally {
            TimelineRegistry.remove(name);
        }
    }

    @Test
    void anUnsafeNameIsNotRegistered() throws Exception {
        withWindow(window -> {
            window.tfTimelineName.setText("not safe");
            window.requestRegisterTimeline();
            var overlay = window.overlayDialog;
            assertTrue(says(overlay, "Registration Blocked"));
            assertTrue(says(overlay, "not safe"));
            assertTrue(says(overlay, "ERROR"));
            assertEquals(List.of("Close"), buttons(overlay));
        });
    }

    @Test
    void orbitWarningsBlockRegistrationOnlyWhenStrict() throws Exception {
        String name = "review_orbit";
        try {
            withWindow(window -> {
                rotate(window, "hero");
                window.tfTimelineName.setText(name);
                window.requestRegisterTimeline();
                var overlay = window.overlayDialog;
                assertTrue(says(overlay, "Register Timeline With Warnings?"));
                assertTrue(says(overlay, "Warnings that will be accepted if you continue:"));
                assertEquals(List.of(STRICT_ORBIT + "registration"), checks(overlay));
                all(overlay, CheckBox.class).get(0).setSelected(true);
                press(overlay, "Register");
                assertTrue(says(overlay, "Registration Blocked"));
                assertTrue(says(overlay, "Strict validation is on for this registration. "
                    + "Resolve the orbit-pivot warnings below before registering."));
                assertFalse(Files.exists(saved(name)));

                window.requestRegisterTimeline();
                press(overlay, "Register");
                assertTrue(Files.exists(saved(name)));
            });
        } finally {
            TimelineRegistry.remove(name);
        }
    }

    @Test
    void theReportOffersToRegisterUnlessThereAreErrors() throws Exception {
        withWindow(window -> {
            move(window, "hero");
            window.tfTimelineName.setText("review_report");
            window.showRuntimeVerificationReport();
            var overlay = window.overlayDialog;
            assertTrue(says(overlay, "Runtime Verification Passed"));
            assertEquals(List.of("Cancel", "Register Now"), buttons(overlay));
            press(overlay, "Register Now");
            assertTrue(says(overlay, "Register Timeline?"));

            rotate(window, "hero");
            window.showRuntimeVerificationReport();
            assertTrue(says(overlay, "Runtime Verification (Warnings Found)"));
            assertTrue(says(overlay, "WARN"));
            assertEquals(List.of("Cancel", "Register Anyway"), buttons(overlay));

            window.project.addAudioCue(new AudioCue(10, "missing.ogg", "sound"));
            window.showRuntimeVerificationReport();
            assertTrue(says(overlay, "Runtime Verification (Errors Found)"));
            assertEquals(List.of("Close"), buttons(overlay));
        });
    }

    @Test
    void regeneratingCodeIsReviewedFirst() throws Exception {
        withWindow(window -> {
            rotate(window, "hero");
            window.codePreview.setCode("// edited by hand");
            window.requestRefreshGeneratedCode();
            var overlay = window.overlayDialog;
            assertTrue(says(overlay, "Regenerate Timeline Code?"));
            assertTrue(says(overlay, "Affected: hero"));
            assertTrue(says(overlay, "Refresh parse and timeline diagnostics for the generated code."));
            assertTrue(says(overlay, "Orbit-pivot warnings that will be accepted if you continue:"));
            assertTrue(says(overlay, "\"hero\" " + PuppeteerVerification.ORBIT_PIVOT_RISK_MARKER
                + "; rotation will export as a plain positional move instead of pivoting"));
            assertEquals(List.of(STRICT_ORBIT + "action"), checks(overlay));

            all(overlay, CheckBox.class).get(0).setSelected(true);
            press(overlay, "Regenerate");
            assertTrue(says(overlay, "Action Blocked"));
            assertEquals("// edited by hand", window.codePreview.getCode());

            window.requestRefreshGeneratedCode();
            press(overlay, "Regenerate");
            assertFalse(overlay.isShowingOverlay());
            assertTrue(window.codePreview.getCode().contains("hero"));
        });
    }

    @Test
    void layersMissingFromTheSceneBlockOnlyWhenStrict() throws Exception {
        Path script = Files.writeString(root.resolve("story.vns"), """
            @character arm_l "Hero"
            @charlayer arm_l arm_l arm.png
            @charlayer arm_l face face.png
            @charpreset arm_l neutral arm_l face
            """);
        Files.write(root.resolve("other.png"), new byte[] {1});
        String name = "review_layers";
        withWindow(window -> {
            var scene = new JesScene2D();
            var other = new Sprite2D("other.png", 10, 10);
            scene.add(other);
            scene.registerEntity("other", other);
            window.setScene(scene);
            window.setSourceScriptFile(script.toFile());
            // The character is found from the selected entity, so the layer has the character's name here.
            move(window, "arm_l");
            window.timelinePanel.setSelectedTarget("arm_l", false);

            window.requestRefreshGeneratedCode();
            var overlay = window.overlayDialog;
            assertEquals(List.of(STRICT_LAYERS + "action"), checks(overlay));
            assertTrue(says(overlay, "Unresolved-layer warnings that will be accepted if you continue:"));
            all(overlay, CheckBox.class).get(0).setSelected(true);
            press(overlay, "Regenerate");
            assertTrue(says(overlay, "Strict validation is on for this action. "
                + "Resolve the unresolved-layer warnings below before continuing."));

            window.tfTimelineName.setText(name);
            window.requestRegisterTimeline();
            assertEquals(List.of(STRICT_LAYERS + "registration"), checks(overlay));
            all(overlay, CheckBox.class).get(0).setSelected(true);
            press(overlay, "Register");
            assertTrue(says(overlay, "Strict validation is on for this registration. "
                + "Resolve the unresolved-layer warnings below before registering."));
            assertFalse(Files.exists(saved(name)));
        });
    }

    private Path saved(String name) {
        return root.resolve("scripts/timelines/" + name + ".jes");
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (java.io.IOException ex) {
            throw new java.io.UncheckedIOException(ex);
        }
    }

    private static void move(PuppeteerWindow window, String entity) {
        EntityTrack track = window.project.getOrCreateTrack(entity);
        track.addKeyframe(PropertyType.X, new Keyframe(0, 0));
        track.addKeyframe(PropertyType.X, new Keyframe(500, 90));
    }

    /** Rotates an entity that has no orbit anchor, which is reported as a warning. */
    private static void rotate(PuppeteerWindow window, String entity) {
        EntityTrack track = window.project.getOrCreateTrack(entity);
        track.addKeyframe(PropertyType.ROTATION, new Keyframe(0, 0));
        track.addKeyframe(PropertyType.ROTATION, new Keyframe(500, 90));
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

    private static List<String> checks(Node overlay) {
        return all(overlay, CheckBox.class).stream().map(CheckBox::getText).toList();
    }

    private static List<String> buttons(Node overlay) {
        return all(overlay, Button.class).stream().map(Button::getText).toList();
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
