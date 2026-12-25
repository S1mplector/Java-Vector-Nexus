package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.animation.Easing;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(FxToolkitExtension.class)
class PuppeteerClipDialogsFxTest {
    @TempDir Path project;

    @Test
    void savesAClipAndAppliesItAtThePlayhead() throws Exception {
        FxToolkit.runFx(() -> {
            var overlay = new ActionEditorDialogOverlay();
            var dialogs = new PuppeteerClipDialogs(overlay, new PuppeteerErrorDialog(overlay));
            EntityTrack hero = new EntityTrack("hero");
            hero.addKeyframe(PropertyType.X, new Keyframe(0, 10, Easing.Type.LINEAR));
            hero.addKeyframe(PropertyType.X, new Keyframe(200, 30, Easing.Type.LINEAR));

            List<String> saved = new ArrayList<>();
            dialogs.showSave(project.toFile(), hero, 0, 200, saved::add);
            all(overlay, TextField.class).get(0).setText("motion/enter");
            press(overlay, "Save");
            assertEquals(List.of("enter.clip"), saved);
            assertFalse(overlay.isShowingOverlay());

            EntityTrack villain = new EntityTrack("villain");
            int[] applied = {0};
            dialogs.showLoad(project.toFile(), villain, () -> 1000, () -> applied[0]++);
            assertTrue(all(overlay, Label.class).stream().anyMatch(label -> label.getText().startsWith("Target: villain")));
            press(overlay, "Apply");
            assertEquals(1, applied[0]);
            assertFalse(overlay.isShowingOverlay());
            assertEquals(List.of(1000.0, 1200.0),
                villain.getKeyframes(PropertyType.X).stream().map(Keyframe::getTimeMs).toList());
            return null;
        });
    }

    @Test
    void replacingARangeRemovesOnlyTheKeyframesInside() {
        EntityTrack source = new EntityTrack("source");
        source.addKeyframe(PropertyType.X, new Keyframe(0, 1, Easing.Type.LINEAR));
        AnimationClip clip = new AnimationClip("clip");
        clip.captureFromTrack(source, 0, 100);
        EntityTrack target = new EntityTrack("target");
        for (double time : new double[] {40, 60, 250, 270}) {
            target.addKeyframe(PropertyType.X, new Keyframe(time, 5, Easing.Type.LINEAR));
        }
        PuppeteerClipDialogs.applyClipToTrack(clip, target, 50, 2, true);
        assertEquals(List.of(40.0, 50.0, 270.0),
            target.getKeyframes(PropertyType.X).stream().map(Keyframe::getTimeMs).toList());
    }

    @Test
    void theLibraryListsReadableClipsAndStaysInsideItsFolder() throws Exception {
        var library = AnimationClipLibrary.of(project.toFile());
        assertFalse(library.hasClips());
        assertEquals("b.clip", library.save(new AnimationClip("x"), " /motion\\b.clip "));
        assertEquals("a.clip", library.save(new AnimationClip("x"), "a"));
        for (String bad : new String[] {"", " / ", "../outside", "what?*"}) {
            if (!bad.contains("?") || java.io.File.separatorChar == '\\') {
                assertNull(library.save(new AnimationClip("x"), bad), bad);
            }
        }
        Files.write(project.resolve("config/puppeteer/clips/broken.clip"), new byte[] {(byte) 0xff, (byte) 0xfe, 0});

        List<AnimationClipLibrary.Entry> clips = library.list();
        assertEquals(List.of("a.clip", "motion/b.clip"),
            clips.stream().map(AnimationClipLibrary.Entry::relativePath).toList());
        assertEquals("motion", clips.get(1).folder());
        assertEquals("b", clips.get(1).displayName());
        assertFalse(AnimationClipLibrary.of(null).canSave());
    }

    private static void press(Parent root, String text) {
        all(root, Button.class).stream().filter(button -> text.equals(button.getText())).findFirst().orElseThrow().fire();
    }

    private static <T extends Node> List<T> all(Node node, Class<T> type) {
        List<T> found = new ArrayList<>();
        if (type.isInstance(node)) found.add(type.cast(node));
        if (node instanceof ScrollPane scroll) found.addAll(all(scroll.getContent(), type));
        else if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) found.addAll(all(child, type));
        }
        return found;
    }
}
