package com.jvn.editor.ui.actioneditor;

import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.function.DoubleConsumer;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextInputDialog;
import javafx.stage.Window;

/**
 * The menu entries that change when the selected keyframes happen. The timeline shows them above the tracks and in the menu
 * of a keyframe. The changes themselves are made by {@link TimelinePanel}, each as one step in the history.
 */
final class KeyframeTimingMenu {
    /** Asks the user for a number. */
    @FunctionalInterface
    interface NumberPrompt {
        /**
         * Shows the question and waits for the answer.
         *
         * @param title what the number is for
         * @param message explanation, including the unit
         * @param initial number to start with
         * @return the number, or empty if the user cancelled or typed something else
         */
        OptionalDouble ask(String title, String message, double initial);
    }

    private static final double DEFAULT_STAGGER_MS = 100;

    private final TimelinePanel timeline;
    private final NumberPrompt prompt;

    /**
     * Creates the menu of a timeline.
     *
     * @param timeline holds the selection and makes the changes
     * @param prompt asks for lengths and delays
     */
    KeyframeTimingMenu(TimelinePanel timeline, NumberPrompt prompt) {
        this.timeline = timeline;
        this.prompt = prompt;
    }

    /**
     * Returns new entries for the current selection. Those that can't do anything with it are disabled, so create them anew
     * whenever a menu opens.
     */
    List<MenuItem> items() {
        KeyframeRetiming selection = timeline.retimeSelection();
        boolean severalPoses = selection.poseCount() > 1;
        return List.of(
            item("Move to Playhead", timeline.getSelectionCount() > 0, timeline::moveSelectionToPlayhead),
            item("Distribute Evenly", selection.poseCount() > 2, timeline::distributeSelectedKeyframes),
            item("Reverse Motion", severalPoses, timeline::reverseSelectedKeyframes),
            new SeparatorMenuItem(),
            item("Set Length…", severalPoses, () -> ask("Set length",
                "Time from the first to the last selected keyframe, in milliseconds.",
                selection.lengthMs(), timeline::setSelectionLength)),
            item("Stagger Targets…", selection.targetCount() > 1, () -> ask("Stagger targets",
                "Delay between the starts of the selected targets, in milliseconds. Use a negative number to begin with the last one.",
                DEFAULT_STAGGER_MS, timeline::staggerSelection)));
    }

    /** Returns a prompt that opens a dialog in front of a window. */
    static NumberPrompt dialog(java.util.function.Supplier<Window> owner) {
        return (title, message, initial) -> {
            TextInputDialog dialog = new TextInputDialog(format(initial));
            dialog.setGraphic(com.jvn.editor.ui.WatercolorIcon.view("clock", 48));
            dialog.initOwner(owner.get());
            dialog.setTitle(title);
            dialog.setHeaderText(message);
            try {
                return dialog.showAndWait().map(text -> OptionalDouble.of(NumberFields.parse(text)))
                    .orElse(OptionalDouble.empty());
            } catch (NumberFormatException notANumber) {
                return OptionalDouble.empty();
            }
        };
    }

    private void ask(String title, String message, double initial, DoubleConsumer apply) {
        prompt.ask(title, message, initial).ifPresent(apply);
    }

    private static MenuItem item(String text, boolean enabled, Runnable action) {
        MenuItem item = new MenuItem(text);
        item.setDisable(!enabled);
        item.setOnAction(event -> action.run());
        return item;
    }

    /** Writes a number without needless decimals and always with a decimal point. */
    private static String format(double number) {
        return number == Math.rint(number) ? String.format(Locale.ROOT, "%.0f", number)
            : String.format(Locale.ROOT, "%.2f", number);
    }
}
