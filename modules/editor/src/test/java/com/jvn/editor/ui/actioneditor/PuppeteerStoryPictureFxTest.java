package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.animation.TimelineDataParser;
import com.jvn.core.animation.TimelineRegistry;
import com.jvn.core.vn.DefaultVnInterop;
import com.jvn.core.vn.VnCharacterSceneAccessor;
import com.jvn.core.vn.VnExternalCommand;
import com.jvn.core.vn.VnNodeType;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.script.VnScriptParser;
import com.jvn.editor.ui.PuppeteerLauncherPanel;
import com.jvn.fx.scene2d.FxBlitter2D;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import com.jvn.fx.vn.VnRenderer;
import com.jvn.scripting.jes.runtime.JesScene2D;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

/**
 * Draws a story's characters during a timeline, once with the game's renderer and the exported code and once in
 * Puppeteer's preview, and compares the pictures. {@link PuppeteerTimelinePlaybackFxTest} compares the values in
 * between for every easing and arrangement of keyframes.
 */
@ExtendWith(FxToolkitExtension.class)
@SuppressWarnings("NullAway")
class PuppeteerStoryPictureFxTest {
    private static final int WIDTH = 1920;
    private static final int HEIGHT = 1080;
    private static final int END_MS = 1000;
    private static final int FRAME_MS = 20;
    /** Only every second pixel of each row and column is compared. */
    private static final int PIXEL_STEP = 2;
    /** Part of the characters' area that may differ, for edges that are smoothed differently. */
    private static final double SAME = 0.002;

    /** {@code hero} is made of layers; {@code mia} has one image. */
    private static final String STORY = """
        @scenario moves
        @character hero "Hero"
        @charlayer hero body body.png
        @charlayer hero eyes eyes.png
        @charpreset hero neutral $body | $eyes
        @character mia "Mia"
        @charimg mia smile smile.png
        @label start
        [show hero left neutral]
        [show mia right smile]
        Narrator: Here.
        [end]
        """;
    private static final List<String> TARGETS = List.of("hero_body", "mia");

    @TempDir Path root;
    private Canvas canvas;
    private VnRenderer gameRenderer;
    private FxBlitter2D previewBlitter;

    @BeforeEach
    void prepare() throws Exception {
        picture("body.png", 60, 80, 180, 520, 0x804020);
        picture("eyes.png", 100, 120, 100, 30, 0x20a0ff);
        picture("smile.png", 50, 50, 200, 550, 0x409040);
        FxToolkit.runFx(() -> {
            canvas = new Canvas(WIDTH, HEIGHT);
            gameRenderer = new VnRenderer(canvas.getGraphicsContext2D());
            gameRenderer.setProjectRoot(root.toFile());
            previewBlitter = new FxBlitter2D(canvas.getGraphicsContext2D());
            previewBlitter.setProjectRoot(root.toFile());
            previewBlitter.setViewport(WIDTH, HEIGHT);
            return null;
        });
    }

    @AfterEach
    void release() throws Exception {
        FxToolkit.runFx(() -> {
            gameRenderer.clearCache();
            previewBlitter.clearCache();
            return null;
        });
    }

    @Test
    void oneProperty() throws Exception {
        for (String target : TARGETS) {
            assertSame(target, PropertyType.ROTATION, 0, 40);
            assertSame(target, PropertyType.SCALE_X, 1, 1.5);
            assertSame(target, PropertyType.SCALE_Y, 1, 0.5);
            assertSame(target, PropertyType.MIRROR_X, 0, 1);
            assertSame(target, PropertyType.ALPHA, 1, 0.2);
            assertSame(target, PropertyType.PIVOT_X, 0.5, 0);
        }
    }

    @Test
    void movement() throws Exception {
        for (String target : TARGETS) assertSamePictures(target + " moves", project -> moveRight(project, target));
    }

    /** Code without Puppeteer's comments has to be turned back into positions of the pivot. */
    @Test
    void codeOfAMovingPivotOpensWithTheSamePositions() throws Exception {
        FxToolkit.runFx(() -> {
            int line = STORY.lines().toList().indexOf("Narrator: Here.") + 1;
            JesScene2D scene = new PuppeteerSnapshotSceneBuilder(root.toFile(), new ImageDimensions())
                .buildSceneFromSnapshot(PuppeteerLauncherPanel.resolveSnapshot(STORY, line));
            var baselines = PuppeteerTimelineBaselines.captureRuntimeExportBaselines(scene);
            var window = new PuppeteerWindow();
            try {
                window.setRuntimeExportBaselines(baselines);
                window.setScene(scene);
                window.project.setTotalDurationMs(END_MS);
                moveRight(window.project, "mia");
                change(window.project.getTrack("mia"), PropertyType.PIVOT_X, 0.5, 0);
                AnimationProject opened = CodeImporter.importCode("move", CodeExporter.export(window.project));
                PuppeteerTimelineBaselines.rebaseImportedPuppeteerProject(scene, opened, true, baselines);
                for (int time = 0; time <= END_MS; time += 100) {
                    assertEquals(window.project.getTrack("mia").getValueAt(PropertyType.X, time),
                        opened.getTrack("mia").getValueAt(PropertyType.X, time), 1.0, "at " + time + " ms");
                }
            } finally {
                PuppeteerWindows.closeWithoutSaving(window);
            }
            return null;
        });
    }

    /** The editor's story preview plays the registered timeline, and the game plays the saved file. */
    @Test
    void registeredTimelineMovesAStoryLikeItsFile() throws Exception {
        String name = "story_picture_registered";
        try {
            FxToolkit.runFx(() -> {
                int line = STORY.lines().toList().indexOf("Narrator: Here.") + 1;
                JesScene2D scene = new PuppeteerSnapshotSceneBuilder(root.toFile(), new ImageDimensions())
                    .buildSceneFromSnapshot(PuppeteerLauncherPanel.resolveSnapshot(STORY, line));
                var window = new PuppeteerWindow();
                try {
                    window.setProjectRoot(root.toFile());
                    window.setRuntimeExportBaselines(PuppeteerTimelineBaselines.captureRuntimeExportBaselines(scene));
                    window.setScene(scene);
                    window.project.setTotalDurationMs(END_MS);
                    moveRight(window.project, "mia");
                    window.tfTimelineName.setText(name);
                    window.requestRegisterTimeline();
                    register(window.overlayDialog);
                } finally {
                    PuppeteerWindows.closeWithoutSaving(window);
                }
                return null;
            });
            double registered = movedInStory(name);
            String saved = Files.readString(root.resolve("scripts/timelines/" + name + ".jes"));
            TimelineRegistry.register(TimelineDataParser.parse(name, saved));
            assertEquals(200, movedInStory(name), 0.01, "saved file");
            assertEquals(200, registered, 0.01, "registered timeline");
        } finally {
            TimelineRegistry.remove(name);
        }
    }

    /** Returns how far {@code mia} is from the usual place after a registered timeline. */
    private static double movedInStory(String timeline) throws Exception {
        var characters = new VnCharacterSceneAccessor();
        var interop = new DefaultVnInterop();
        interop.setSceneAccessor(characters);
        var story = storyWithCharacters(new VnScriptParser().parseFromString(STORY), interop);
        interop.handle(new VnExternalCommand("jes_timeline", timeline), story);
        assertFalse(story.hasActiveError());
        for (int elapsed = 0; elapsed <= END_MS; elapsed += FRAME_MS) story.getState().updateTimelineRunners(FRAME_MS);
        return characters.findEntity("mia").getX();
    }

    /** Presses the button that confirms the registration. */
    private static void register(Node dialog) {
        if (dialog instanceof Button button && button.getText() != null && button.getText().startsWith("Register")) {
            button.fire();
        } else if (dialog instanceof Parent parent) {
            List.copyOf(parent.getChildrenUnmodifiable()).forEach(PuppeteerStoryPictureFxTest::register);
        }
    }

    @Test
    void rotationAroundAMovingPivot() throws Exception {
        for (String target : TARGETS) {
            assertSamePictures(target + " rotates", project -> {
                change(project.getOrCreateTrack(target), PropertyType.ROTATION, 0, 40);
                change(project.getOrCreateTrack(target), PropertyType.PIVOT_X, 0.5, 0);
            });
        }
    }

    @Test
    void groupOfLayers() throws Exception {
        assertSameGroup(PropertyType.X, 0, 200);
        assertSameGroup(PropertyType.ROTATION, 0, 40);
        assertSameGroup(PropertyType.SCALE_X, 1, 1.5);
        assertSameGroup(PropertyType.MIRROR_X, 0, 1);
        assertSameGroup(PropertyType.ALPHA, 1, 0.2);
    }

    @Test
    void effects() throws Exception {
        for (String target : TARGETS) {
            assertSame(target, PropertyType.BLUR, 0, 30);
            assertSame(target, PropertyType.BRIGHTNESS, 1, 2);
            assertSame(target, PropertyType.BRIGHTNESS, 1, 0.3);
            assertSame(target, PropertyType.MATRIX_MXX, 1, 0.5);
            assertSame(target, PropertyType.MATRIX_MXY, 0, 0.5);
            assertSame(target, PropertyType.MATRIX_MYX, 0, 0.5);
            assertSame(target, PropertyType.MATRIX_TX, 0, 200);
            assertSamePictures(target + " color", project -> lessRed(project.getOrCreateTrack(target)));
        }
    }

    @Test
    void effectsTogetherWithMovement() throws Exception {
        for (String target : TARGETS) {
            assertSamePictures(target + " all effects", project -> {
                EntityTrack track = project.getOrCreateTrack(target);
                moveRight(project, target);
                change(track, PropertyType.ROTATION, 0, 40);
                change(track, PropertyType.SCALE_X, 1, 1.5);
                change(track, PropertyType.ALPHA, 1, 0.6);
                change(track, PropertyType.MATRIX_MXY, 0, 0.5);
                change(track, PropertyType.BLUR, 0, 10);
                change(track, PropertyType.BRIGHTNESS, 1, 1.5);
                lessRed(track);
            });
        }
    }

    @Test
    void depthOfLayers() throws Exception {
        assertSamePictures("hero_body in front of the eyes", project -> changeDepth(project, "hero_body", 50));
        assertSamePictures("hero_eyes behind the body", project -> changeDepth(project, "hero_eyes", -50));
        assertSameGroup(PropertyType.Z, 0, 50);
    }

    /** A layer can also pass the other character, and a character can pass single layers. */
    @Test
    void depthAcrossCharacters() throws Exception {
        for (double depth : new double[] {-50, 50}) {
            assertSamePictures("hero_body over mia, depth " + depth, project -> {
                moveBy(project, "hero_body", 1000);
                changeDepth(project, "hero_body", depth);
            });
            assertSamePictures("mia over hero, depth " + depth, project -> {
                moveBy(project, "mia", -900);
                changeDepth(project, "mia", depth);
            });
        }
    }

    private static void lessRed(EntityTrack track) {
        track.addCustomKeyframe("color.m00", new Keyframe(0, 1));
        track.addCustomKeyframe("color.m00", new Keyframe(END_MS, 0));
    }

    private static void changeDepth(AnimationProject project, String target, double by) {
        double start = project.getInitialSnapshotValue(target, PropertyType.Z);
        change(project.getOrCreateTrack(target), PropertyType.Z, start, start + by);
    }

    /** In the preview a position is that of the pivot. In a story it is an offset of the picture. */
    @Test
    void pivotTogetherWithPosition() throws Exception {
        for (String target : TARGETS) {
            assertSamePictures(target + " fixed pivot and X", project -> {
                moveRight(project, target);
                project.getOrCreateTrack(target).upsertKeyframe(PropertyType.PIVOT_X, new Keyframe(0, 0.2));
                change(project.getOrCreateTrack(target), PropertyType.ROTATION, 0, 40);
            });
            assertSamePictures(target + " pivot and X", project -> {
                moveRight(project, target);
                change(project.getOrCreateTrack(target), PropertyType.PIVOT_X, 0.5, 0);
            });
        }
    }

    private void assertSame(String target, PropertyType property, double from, double to) throws Exception {
        assertSamePictures(target + " " + property, project -> change(project.getOrCreateTrack(target), property, from, to));
    }

    private void assertSameGroup(PropertyType property, double from, double to) throws Exception {
        assertSamePictures("group " + property, project -> {
            project.getOrCreateGroup("rig");
            project.addEntityToGroup("hero_body", "rig");
            project.addEntityToGroup("hero_eyes", "rig");
            change(project.getGroup("rig").getGroupTrack(), property, from, to);
        });
    }

    private static void moveRight(AnimationProject project, String target) {
        moveBy(project, target, 200);
    }

    private static void moveBy(AnimationProject project, String target, double distance) {
        double start = project.getInitialSnapshotValue(target, PropertyType.X);
        change(project.getOrCreateTrack(target), PropertyType.X, start, start + distance);
    }

    private static void change(EntityTrack track, PropertyType property, double from, double to) {
        track.upsertKeyframe(property, new Keyframe(0, from));
        track.upsertKeyframe(property, new Keyframe(END_MS, to));
    }

    private void assertSamePictures(String description, Consumer<AnimationProject> edit) throws Exception {
        for (int timeMs : new int[] {0, 400, END_MS}) {
            double difference = differenceOnceLoaded(edit, timeMs);
            assertTrue(difference <= SAME, "%s: %.1f%% differs at %d ms".formatted(description, difference * 100, timeMs));
        }
    }

    /** Images load in the background, so the first pictures can lack some of them. */
    private double differenceOnceLoaded(Consumer<AnimationProject> edit, int timeMs) throws Exception {
        double difference = difference(edit, timeMs);
        for (int attempt = 0; attempt < 40 && difference > SAME; attempt++) {
            Thread.sleep(25);
            difference = difference(edit, timeMs);
        }
        return difference;
    }

    /** Returns the part of the characters' area that looks different. */
    private double difference(Consumer<AnimationProject> edit, int timeMs) throws Exception {
        return FxToolkit.runFx(() -> {
            String[] code = new String[1];
            BufferedImage preview = inPreview(edit, timeMs, code);
            BufferedImage game = inGame(code[0], timeMs);
            int drawn = 0;
            int different = 0;
            for (int y = 0; y < HEIGHT; y += PIXEL_STEP) {
                for (int x = 0; x < WIDTH; x += PIXEL_STEP) {
                    int a = game.getRGB(x, y);
                    int b = preview.getRGB(x, y);
                    if ((a & 0xffffff) != 0) drawn++;
                    if (!looksSame(a, b)) different++;
                }
            }
            return drawn == 0 ? 1.0 : different / (double) drawn;
        });
    }

    private static boolean looksSame(int a, int b) {
        for (int shift = 0; shift <= 16; shift += 8) {
            if (Math.abs((a >> shift & 0xff) - (b >> shift & 0xff)) > 24) return false;
        }
        return true;
    }

    /** Draws the edited timeline in Puppeteer and stores its exported code in {@code code}. */
    private BufferedImage inPreview(Consumer<AnimationProject> edit, int timeMs, String[] code) {
        int line = STORY.lines().toList().indexOf("Narrator: Here.") + 1;
        var snapshot = PuppeteerLauncherPanel.resolveSnapshot(STORY, line);
        JesScene2D scene = new PuppeteerSnapshotSceneBuilder(root.toFile(), new ImageDimensions())
            .buildSceneFromSnapshot(snapshot);
        var window = new PuppeteerWindow();
        try {
            window.setLaunchSceneSnapshot(snapshot);
            window.setRuntimeExportBaselines(PuppeteerTimelineBaselines.captureRuntimeExportBaselines(scene));
            window.setScene(scene);
            window.project.setTotalDurationMs(END_MS);
            edit.accept(window.project);
            code[0] = CodeExporter.export(window.project);
            window.project.setPlayheadMs(timeMs);
            window.updatePreview();
            clear();
            scene.render(previewBlitter, WIDTH, HEIGHT);
            return capture();
        } finally {
            PuppeteerWindows.closeWithoutSaving(window);
        }
    }

    /** Starts the story and continues to its dialogue, where both characters are on stage. */
    private static VnScene storyWithCharacters(VnScenario scenario, DefaultVnInterop interop) {
        var story = new VnScene(scenario);
        story.setInterop(interop);
        story.onEnter();
        for (int i = 0; i < 20 && story.getState().getCurrentNode().getType() != VnNodeType.DIALOGUE; i++) {
            story.update(100);
        }
        story.getState().updateCharacterAnimations(60_000);
        return story;
    }

    /** Plays the code in the story and draws it without its dialogue. */
    private BufferedImage inGame(String code, int timeMs) {
        VnScenario scenario;
        try {
            scenario = new VnScriptParser().parseFromString(STORY);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        var characters = new VnCharacterSceneAccessor();
        var interop = new DefaultVnInterop();
        interop.setSceneAccessor(characters);
        var story = storyWithCharacters(scenario, interop);
        interop.handle(new VnExternalCommand("jes_timeline_inline", code), story);
        assertFalse(story.hasActiveError(), () -> "The story refused the timeline:\n" + code);
        story.getState().updateTimelineRunners(0);
        for (int elapsed = 0; elapsed < timeMs; elapsed += FRAME_MS) story.getState().updateTimelineRunners(FRAME_MS);

        gameRenderer.setTimelineAccessor(characters);
        story.getState().setCurrentNodeIndex(scenario.getNodes().size());
        clear();
        gameRenderer.renderFrozen(story.getState(), scenario, WIDTH, HEIGHT);
        return capture();
    }

    private void clear() {
        canvas.getGraphicsContext2D().setFill(javafx.scene.paint.Color.BLACK);
        canvas.getGraphicsContext2D().fillRect(0, 0, WIDTH, HEIGHT);
    }

    private BufferedImage capture() {
        return SwingFXUtils.fromFXImage(canvas.snapshot(null, null), null);
    }

    /** Writes a transparent picture with one filled rectangle. */
    private void picture(String name, int x, int y, int width, int height, int rgb) throws Exception {
        BufferedImage image = new BufferedImage(300, 600, BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();
        graphics.setColor(new Color(rgb));
        graphics.fillRect(x, y, width, height);
        graphics.dispose();
        ImageIO.write(image, "png", root.resolve(name).toFile());
    }
}
