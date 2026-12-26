package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** The review dialogs on their own, with findings that are hard to produce through the window. */
@ExtendWith(FxToolkitExtension.class)
class PuppeteerExportReviewDialogsFxTest {
    private static final TimelineExportSummary SMALL =
        new TimelineExportSummary(2, 3, 1, 4, 1500, Set.of("hero"));

    @Test
    void findingsAlwaysSaySomething() throws Exception {
        withDialogs((overlay, dialogs) -> {
            dialogs.showFindings("Title", "Header", List.of());
            assertTrue(says(overlay, "No issues found."));
            assertFalse(says(overlay, "Fix: "));

            dialogs.showFindings("Title", "Header", List.of(
                new TimelineDiagnostic.Message(null, " ", "", " do this ")));
            assertEquals(List.of("INFO", "(timeline)", "No details available.", "Fix: do this"),
                labels(overlay).subList(2, 6));
        });
    }

    @Test
    void aLargeExportIsPointedOut() throws Exception {
        withDialogs((overlay, dialogs) -> {
            String warning = "Large export - may increase editor parse time and runtime script load.";
            dialogs.confirmCodeGeneration(generation(SMALL, List.of(), List.of()), () -> {});
            assertTrue(says(overlay,
                "5 lines (2 metadata comments, 3 script actions) - 1 tracks - 4 actions - 1.5s duration"));
            assertFalse(says(overlay, warning));
            dialogs.confirmCodeGeneration(
                generation(new TimelineExportSummary(0, 401, 1, 1, 0, Set.of()), List.of(), List.of()), () -> {});
            assertTrue(says(overlay, warning));
        });
    }

    @Test
    void theFirstTickedStrictCheckIsReported() throws Exception {
        var orbit = warning("orbit", PuppeteerVerification.ORBIT_PIVOT_RISK_MARKER);
        var layer = warning("layer", PuppeteerVerification.UNRESOLVED_LAYER_PROXY_MARKER);
        withDialogs((overlay, dialogs) -> {
            int[] runs = {0};
            var generation = generation(SMALL, List.of(orbit), List.of(layer));
            dialogs.confirmCodeGeneration(generation, () -> runs[0]++);
            all(overlay, CheckBox.class).forEach(box -> box.setSelected(true));
            press(overlay, "Go");
            assertTrue(says(overlay, "orbit"));
            assertFalse(says(overlay, "layer"));

            dialogs.confirmCodeGeneration(generation, () -> runs[0]++);
            all(overlay, CheckBox.class).get(1).setSelected(true);
            press(overlay, "Go");
            assertTrue(says(overlay, "layer"));
            assertFalse(says(overlay, "orbit"));
            assertEquals(0, runs[0]);

            dialogs.confirmCodeGeneration(generation, () -> runs[0]++);
            press(overlay, "Go");
            assertEquals(1, runs[0]);
        });
    }

    @Test
    void registrationReportsThePlaybackModeAndWhatItWillDo() throws Exception {
        withDialogs((overlay, dialogs) -> {
            List<Boolean> blocking = new ArrayList<>();
            var registration = new PuppeteerExportReviewDialogs.Registration(
                "intro", SMALL, List.of(), "a/intro.jes", "b/intro.jes.bak", true, false);
            dialogs.confirmRegistration(registration, blocking::add);
            assertTrue(says(overlay, "Register Timeline?"));
            assertTrue(says(overlay, "Write the file to: a/intro.jes"));
            assertTrue(says(overlay, "Keep the currently staged code-preview model as the saved registered model."));
            assertFalse(labels(overlay).stream().anyMatch(text -> text.startsWith("Run the requested follow-up")));
            press(overlay, "Register");

            dialogs.confirmRegistration(registration, blocking::add);
            all(overlay, RadioButton.class).get(1).setSelected(true);
            press(overlay, "Register");
            dialogs.confirmRegistration(registration, blocking::add);
            press(overlay, "Cancel");
            assertEquals(List.of(false, true), blocking);
        });
    }

    private static PuppeteerExportReviewDialogs.CodeGeneration generation(
        TimelineExportSummary summary,
        List<TimelineDiagnostic.Message> orbitWarnings,
        List<TimelineDiagnostic.Message> layerWarnings
    ) {
        return new PuppeteerExportReviewDialogs.CodeGeneration(
            "Title", "Header", "Go", List.of("One step."), summary, orbitWarnings, layerWarnings);
    }

    private static TimelineDiagnostic.Message warning(String entity, String description) {
        return new TimelineDiagnostic.Message(TimelineDiagnostic.Severity.WARNING, entity, description, "");
    }

    private interface DialogTest {
        void run(ActionEditorDialogOverlay overlay, PuppeteerExportReviewDialogs dialogs);
    }

    private static void withDialogs(DialogTest test) throws Exception {
        FxToolkit.runFx(() -> {
            var overlay = new ActionEditorDialogOverlay();
            test.run(overlay, new PuppeteerExportReviewDialogs(overlay));
            return null;
        });
    }

    private static List<String> labels(Node overlay) {
        return all(overlay, Label.class).stream().map(Label::getText).toList();
    }

    private static boolean says(Node overlay, String text) {
        return labels(overlay).contains(text);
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
