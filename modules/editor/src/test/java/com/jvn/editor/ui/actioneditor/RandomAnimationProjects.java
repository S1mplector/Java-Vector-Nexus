package com.jvn.editor.ui.actioneditor;

import com.jvn.core.animation.Easing;
import com.jvn.core.animation.EasingSpec;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Builds random, valid {@link AnimationProject}s for tests. A seed always gives the same project, so a failure can be
 * repeated from the seed in its message.
 *
 * <p>The projects use what an author can make in Puppeteer: entities inside and outside of nested groups, all built-in
 * properties, custom ones, the camera, every easing, cues and editor settings. Keyframes are placed at the start, at
 * the end, close together and at fractional times, and their values are often a default or a repetition, because such
 * keyframes are the easiest to lose. Unusual inputs that timeline code can't express, such as quotation marks in
 * names, are left out; {@link TimelineDiagnosticTest} checks that authors are warned about them.
 */
final class RandomAnimationProjects {
    private static final List<String> ENTITY_NAMES = List.of(
        "hero", "hero left arm", "Zoë", "ışık İ", "桜", "cat 🐱", "it's me", "a-b.c_d", "back\\slash", "50% + x=1", "// note");
    private static final List<String> GROUP_NAMES = List.of("rig", "outer rig", "gruppe ß", "🎭 cast", "a=b");
    private static final List<String> CUSTOM_KEYS = List.of("glow", "color.m04", "rim light", "éclat");
    /** Properties that a group's track can hand to its members. */
    private static final List<PropertyType> GROUP_PROPERTIES = List.of(
        PropertyType.X, PropertyType.Y, PropertyType.Z, PropertyType.PIVOT_X, PropertyType.PIVOT_Y,
        PropertyType.ROTATION, PropertyType.SCALE_X, PropertyType.SCALE_Y, PropertyType.MIRROR_X, PropertyType.ALPHA,
        PropertyType.VISIBILITY);

    /** Keyframes closer than a thousandth of a millisecond count as one. This is well above, but much less than a frame. */
    private static final double SHORTEST_STRETCH_MS = 0.05;

    private final Random random;
    private final AnimationProject project = new AnimationProject();

    private RandomAnimationProjects(long seed) {
        random = new Random(seed);
    }

    /** Returns the project of a seed. */
    static AnimationProject create(long seed) {
        return new RandomAnimationProjects(seed).build();
    }

    private AnimationProject build() {
        project.setName("random");
        project.setTotalDurationMs(chance(0.5) ? 200 + random.nextInt(3000) : 150 + random.nextDouble() * 3000);
        List<AnimationProject.SceneEntitySnapshot> snapshots = new ArrayList<>();
        for (String name : some(ENTITY_NAMES, 1 + random.nextInt(4))) {
            if (chance(0.5)) snapshots.add(snapshot(name));
            EntityTrack track = project.getOrCreateTrack(name);
            addSettings(track);
            for (PropertyType property : PropertyType.values()) {
                if (property.isEntityProperty() && chance(0.3)) track.setKeyframes(property, keyframes(property));
            }
            for (String key : some(CUSTOM_KEYS, random.nextInt(3))) track.setCustomKeyframes(key, keyframes(null));
        }
        setScene(snapshots);
        if (chance(0.6)) addGroups();
        if (chance(0.3)) addRigging();
        if (chance(0.5)) addCamera();
        addCues();
        if (chance(0.5)) project.setLooping(true);
        if (chance(0.5)) project.setLoopRegion(duration() * 0.25, duration() * (0.5 + random.nextDouble() / 2));
        project.setPlayheadMs(random.nextDouble() * duration());
        return project;
    }

    /** Sets the scene like the Puppeteer window does, with the values that the entities have without keyframes. */
    private void setScene(List<AnimationProject.SceneEntitySnapshot> snapshots) {
        Map<String, Map<PropertyType, Double>> initial = new LinkedHashMap<>();
        for (AnimationProject.SceneEntitySnapshot snapshot : snapshots) {
            Map<PropertyType, Double> values = new EnumMap<>(PropertyType.class);
            for (PropertyType property : PropertyType.values()) {
                if (property.isEntityProperty()) values.put(property, property.getDefaultValue());
            }
            values.put(PropertyType.X, snapshot.x());
            values.put(PropertyType.Y, snapshot.y());
            values.put(PropertyType.Z, snapshot.z());
            values.put(PropertyType.PIVOT_X, snapshot.originX());
            values.put(PropertyType.PIVOT_Y, snapshot.originY());
            values.put(PropertyType.ALPHA, snapshot.alpha());
            values.put(PropertyType.VISIBILITY, snapshot.visible() ? 1.0 : 0.0);
            if (chance(0.3)) {
                values.put(PropertyType.ROTATION, 12.5);
                values.put(PropertyType.SCALE_X, 1.1);
                values.put(PropertyType.SCALE_Y, 0.9);
            }
            initial.put(snapshot.name(), values);
        }
        project.setSceneEntitySnapshots(snapshots);
        project.setInitialSnapshot(initial);
    }

    /** Ties some entities to others. Each depends only on earlier ones, so that there is no circle. */
    private void addRigging() {
        List<String> names = new ArrayList<>();
        for (EntityTrack track : project.getTracks()) names.add(track.getEntityName());
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            if (i > 0 && chance(0.3)) {
                String target = names.get(random.nextInt(i));
                project.setConstraint(name, chance(0.3) ? Constraint.lookAt(target)
                    : new Constraint(Constraint.Type.PARENT_CHILD, target, random.nextInt(50), -7.5, chance(0.5), chance(0.5)));
            }
            if (chance(0.2)) project.setOrbitAnchor(name, random.nextInt(800), random.nextDouble() * 600);
            if (chance(0.2)) project.setAnchor(name, new Anchor("hand é", 0.25, random.nextDouble(), chance(0.5)));
        }
    }

    private void addSettings(EntityTrack track) {
        track.setVisible(chance(0.8));
        track.setLocked(chance(0.2));
        track.setExpanded(chance(0.5));
        track.setLayerOrder(random.nextInt(9) - 4);
    }

    /** Puts some entities into groups, and each group but the first into an earlier one or none. */
    private void addGroups() {
        List<String> names = some(GROUP_NAMES, 1 + random.nextInt(3));
        for (int i = 0; i < names.size(); i++) {
            EntityGroup group = project.getOrCreateGroup(names.get(i));
            group.setLocked(chance(0.2));
            group.setExpanded(chance(0.5));
            group.setLayerOrder(random.nextInt(9) - 4);
            if (i > 0 && chance(0.7)) project.addGroupToGroup(names.get(i), names.get(random.nextInt(i)));
            for (PropertyType property : GROUP_PROPERTIES) {
                if (chance(0.25)) group.getGroupTrack().setKeyframes(property, keyframes(property));
            }
        }
        for (EntityTrack track : project.getTracks()) {
            if (chance(0.7)) project.addEntityToGroup(track.getEntityName(), names.get(random.nextInt(names.size())));
        }
    }

    private void addCamera() {
        EntityTrack camera = project.getOrCreateTrack(TimelinePanel.RUNTIME_CAMERA_TARGET);
        for (PropertyType property : PropertyType.values()) {
            if (property.isCameraProperty() && chance(0.6)) camera.setKeyframes(property, keyframes(property));
        }
        if (chance(0.3)) camera.setCustomKeyframes("shake", keyframes(null));
    }

    private void addCues() {
        for (int i = random.nextInt(4); i > 0; i--) {
            AudioCue cue = new AudioCue(time(), pick("audio/thème.ogg", "audio/a b/hit #1 (ü).wav", "sfx/back\\slash.wav"),
                pick("music", "sound", "voice"));
            cue.setVolume(chance(0.3) ? 1 : random.nextDouble());
            if (chance(0.4)) {
                cue.setFadeIn(true);
                cue.setFadeDurationMs(1 + random.nextDouble() * 500);
            }
            project.addAudioCue(cue);
        }
        for (int i = random.nextInt(4); i > 0; i--) {
            Map<String, String> payload = new LinkedHashMap<>();
            String type = pick("expression", "show", "hide", "replace", "scene", "script_call", "özel", "dialogue_marker");
            if (type.equals("dialogue_marker")) {
                payload.put("speaker", pick("Zoë", ""));
                payload.put("text", pick("He said \"no\" // and left: {x}", "two\nlines"));
            } else {
                if (!type.equals("scene") || chance(0.5)) payload.put("target", pick("hero", "Zoë", "cat 🐱"));
                if (!type.equals("hide")) payload.put("value", pick("smile", "a \"quoted\" word", "https://example.org/a b", "key: value, {b}", "open { // brace", "}", ""));
                if (!type.equals("hide") && chance(0.3)) payload.put("path", pick("img/a.png", "C:\\img\\new.png"));
            }
            project.addEditorEventCue(new EditorEventCue(time(), type, payload));
        }
    }

    private AnimationProject.SceneEntitySnapshot snapshot(String name) {
        double x = random.nextInt(1000);
        double y = random.nextDouble() * 700;
        double originX = pick(0.0, 0.5, 0.25);
        double originY = pick(0.0, 0.5, 1.0);
        boolean moved = chance(0.3);
        return new AnimationProject.SceneEntitySnapshot(name, "sprite", "img/é.png", x, y, 100, 200, originX, originY,
            random.nextInt(3), chance(0.8), chance(0.7) ? 1 : 0.5,
            x - originX * 100, y - originY * 200, x + 100 - originX * 100, y + 200 - originY * 200,
            moved ? x + 40 : x, moved ? y - 12.5 : y);
    }

    /**
     * Returns one to five keyframes in order of time.
     *
     * @param property a built-in property, or {@code null} for a custom one
     */
    List<Keyframe> keyframes(PropertyType property) {
        List<Keyframe> keyframes = new ArrayList<>();
        double time = chance(0.5) ? 0 : time();
        double value = value(property);
        int count = 1 + random.nextInt(5);
        for (int i = 0; i < count && time <= duration(); i++) {
            keyframes.add(new Keyframe(time, value, easing(), interpolation(property)));
            if (i == count - 2 && chance(0.3)) time = Math.max(time + SHORTEST_STRETCH_MS, duration());
            else time += chance(0.2) ? SHORTEST_STRETCH_MS + random.nextDouble() * 3 : 5 + random.nextDouble() * duration() / 2;
            if (chance(0.75)) value = value(property);
        }
        return keyframes;
    }

    private Easing.Interpolation interpolation(PropertyType property) {
        // The preview and the game differ for a tweened visibility, which Puppeteer warns about.
        if (property != PropertyType.VISIBILITY && chance(0.7)) return Easing.Interpolation.TWEEN;
        return chance(0.5) ? Easing.Interpolation.HOLD : Easing.Interpolation.STEP;
    }

    private EasingSpec easing() {
        if (chance(0.3)) return EasingSpec.of(Easing.Type.LINEAR);
        Easing.Type type = pick(Easing.Type.values());
        return switch (type) {
            case CUSTOM -> EasingSpec.cubicBezier(
                random.nextDouble(), random.nextDouble() * 2 - 0.5, random.nextDouble(), random.nextDouble() * 2 - 0.5);
            case CURVE -> EasingSpec.curve(0.2, random.nextDouble(), 0.45, random.nextDouble() * 1.4, 0.8, 0.9);
            case SPRING -> EasingSpec.spring(50 + random.nextDouble() * 200, 5 + random.nextDouble() * 30, 1.25, 0.5);
            case DAMPED_SPRING -> EasingSpec.dampedSpring(1 + random.nextDouble(), 0.3 + random.nextDouble(), 0.9, -0.25);
            default -> EasingSpec.of(type);
        };
    }

    /** Returns a value that is valid for a property, and in some cases its default. */
    private double value(PropertyType property) {
        if (property == null) return chance(0.2) ? 0 : random.nextDouble() * 10 - 5;
        if (chance(0.2)) return property.getDefaultValue();
        return switch (property) {
            case X, Y, CAMERA_X, CAMERA_Y -> chance(0.5) ? random.nextInt(2000) - 500 : random.nextDouble() * 1500 - 400;
            case Z -> random.nextInt(20) - 5;
            case PIVOT_X, PIVOT_Y -> chance(0.2) ? random.nextInt(2) : random.nextDouble();
            case ROTATION -> random.nextDouble() * 720 - 360;
            case ALPHA, MIRROR_X -> random.nextDouble();
            case VISIBILITY -> random.nextInt(2);
            case CAMERA_ZOOM, SCALE_X, SCALE_Y -> 0.1 + random.nextDouble() * 3;
            case BLUR, BRIGHTNESS, CAMERA_DOF_FOCUS, CAMERA_DOF_STRENGTH, CAMERA_DOF_MAX_BLUR -> random.nextDouble() * 20;
            default -> random.nextDouble() * 20 - 10;
        };
    }

    private double time() {
        if (chance(0.15)) return 0;
        if (chance(0.15)) return duration();
        return chance(0.5) ? random.nextInt((int) duration()) : random.nextDouble() * duration();
    }

    private double duration() {
        return project.getTotalDurationMs();
    }

    private boolean chance(double probability) {
        return random.nextDouble() < probability;
    }

    @SafeVarargs
    private <T> T pick(T... values) {
        return values[random.nextInt(values.length)];
    }

    private List<String> some(List<String> values, int count) {
        List<String> shuffled = new ArrayList<>(values);
        java.util.Collections.shuffle(shuffled, random);
        return shuffled.subList(0, Math.min(count, shuffled.size()));
    }
}
