package com.jvn.editor.ui.actioneditor;

import java.util.List;
import javafx.scene.control.Alert;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;

/** The toolbar and the key context menu use the same actions and selection rules. */
final class MotionMenu {
    private final TimelinePanel panel;
    private final KeyframeTimingMenu.NumberPrompt prompt;

    MotionMenu(TimelinePanel panel, KeyframeTimingMenu.NumberPrompt prompt) {
        this.panel = panel;
        this.prompt = prompt;
    }

    List<MenuItem> items() {
        var breakdown = new Menu("Breakdown");
        breakdown.setDisable(!panel.hasPoseSpace(true));
        for (int percent : new int[]{25, 50, 75}) {
            breakdown.getItems().add(item(percent + "% toward next", true, () -> panel.insertBreakdown(percent / 100.0)));
        }
        breakdown.getItems().add(item("Custom…", true, () ->
            prompt.ask("Breakdown", "Percentage from the previous pose toward the next (0–100).", 50)
                .ifPresent(value -> {
                    if (value >= 0 && value <= 100) panel.insertBreakdown(value / 100);
                    else explain("Enter a percentage between 0 and 100.");
                })));
        boolean span = !panel.selectionLocked() && panel.retimeSelection().poseCount() > 1;
        var bake = new Menu("Bake Holds");
        bake.setDisable(!span);
        int fps = panel.previewFps();
        for (int frames : new int[]{1, 2, 3}) {
            String label = (frames == 1 ? "Every frame" : "Every " + frames + " frames") + " at " + fps + " fps";
            bake.getItems().add(item(label, true, () -> explain(panel.bakeHolds(frames))));
        }
        return List.of(
            item("Key Animated Pose", panel.hasPoseSpace(false), panel::keyAnimatedPose),
            breakdown, new SeparatorMenuItem(),
            item("Ping-Pong", span, () -> explain(panel.appendMotion(1, true))),
            item("Repeat…", span, () ->
                prompt.ask("Repeat motion", "Extra copies (1–100). Each begins one "
                    + (panel.isSnapEnabled() ? "snap interval" : "preview frame") + " after the last pose.", 1)
                    .ifPresent(value -> explain(value == Math.rint(value)
                        ? panel.appendMotion((int) value, false) : "Enter a whole number of copies."))), bake);
    }

    private void explain(String message) {
        if (message == null) return;
        var alert = new Alert(Alert.AlertType.INFORMATION, message);
        if (panel.getScene() != null) alert.initOwner(panel.getScene().getWindow());
        alert.setGraphic(com.jvn.editor.ui.WatercolorIcon.view("info", 48));
        alert.setHeaderText("Motion unchanged");
        alert.show();
    }

    private static MenuItem item(String text, boolean enabled, Runnable action) {
        var item = new MenuItem(text);
        item.setDisable(!enabled);
        item.setOnAction(event -> action.run());
        return item;
    }
}
