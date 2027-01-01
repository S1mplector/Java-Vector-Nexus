package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.animation.Easing;
import com.jvn.core.animation.TimelineData;
import com.jvn.core.animation.TimelineDataParser;
import org.junit.jupiter.api.Test;

/**
 * Small cases in which an exported timeline once played differently in the game than in Puppeteer, or came back
 * changed. {@link TimelineRoundTripPropertyTest} finds such cases, and each that was fixed has a test here.
 */
@SuppressWarnings("NullAway")
class TimelineExportFidelityTest {

    @Test
    void easingIsKeptOnTheWayToAKeyframeBetweenTwoMicroseconds() {
        AnimationProject project = new AnimationProject();
        project.setTotalDurationMs(400);
        EntityTrack hero = project.getOrCreateTrack("hero");
        hero.addKeyframe(PropertyType.ALPHA, new Keyframe(0, 1));
        hero.addKeyframe(PropertyType.ALPHA, new Keyframe(177.4020541, 0, Easing.Type.EASE_IN_CUBIC));
        hero.addKeyframe(PropertyType.ALPHA, new Keyframe(300, 1));

        TimelineData game = game(CodeExporter.export(project));

        for (double time = 0; time <= 400; time += 10) {
            assertEquals(hero.getValueAt(PropertyType.ALPHA, time),
                game.getTrack("hero").getValueAt(TimelineData.Property.ALPHA, time), 0.001, "at " + time);
        }
        assertOlderCodeRestores(project, false, CodeExporter.Format.UNEVEN_ROUNDING);
    }

    private static TimelineData game(String code) {
        return TimelineDataParser.parse("test", code);
    }

    /** Checks that code which an older version wrote for the project isn't taken for edited by hand. */
    private static void assertOlderCodeRestores(AnimationProject project, boolean nested, CodeExporter.Format format) {
        String body = CodeExporter.export(project, nested, format);
        assertNotEquals(CodeExporter.export(project, nested), body, "the case should depend on the format");
        String code = CodeExporter.exportNamed(project, "older", nested)
            .replace(CodeExporter.export(project, nested), body);
        assertTrue(code.endsWith(body));
        assertEquals(describe(project), describe(CodeImporter.importCode("older", code)));
    }

    private static String describe(AnimationProject project) {
        return String.join("\n", AnimationProjectText.describe(project));
    }
}
