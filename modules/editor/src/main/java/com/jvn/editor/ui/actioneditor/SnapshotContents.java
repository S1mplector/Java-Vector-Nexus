package com.jvn.editor.ui.actioneditor;

import com.jvn.editor.ui.PuppeteerLauncherPanel.CharacterEntry;
import com.jvn.editor.ui.PuppeteerLauncherPanel.SceneSnapshot;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * What a story shows at a line, reduced to what makes a difference in Puppeteer's preview. Two of these are equal if building
 * the scene again would give the same picture. Line numbers and everything that is declared but not shown are left out, so
 * that most edits of a script make no difference.
 *
 * @param background name and image of the background
 * @param stage name and file of the stage lighting
 * @param cast each character on stage with its position, expression and images
 * @param groups groups that characters were put in
 * @param earlierAnimations names or code of the animations before the line, which leave characters in other places
 */
record SnapshotContents(String background, String stage, List<String> cast, Map<String, String> groups,
                        List<String> earlierAnimations) {
    /**
     * Reads the contents of a snapshot. Changes inside of image and timeline files aren't noticed, only other files.
     *
     * @param snapshot scene at a line
     * @param end line from 0 before which animations count as earlier. The one that is edited isn't part of the contents.
     */
    static SnapshotContents of(SceneSnapshot snapshot, int end) {
        var animations = new TreeMap<Integer, String>();
        snapshot.references().forEach((line, name) -> animations.put(line, name));
        for (var block : snapshot.inlineTimelineHistory) animations.put(block.startLine(), block.body());
        return new SnapshotContents(
            snapshot.backgroundId + "=" + snapshot.backgroundPaths.get(snapshot.backgroundId),
            snapshot.activeStagePresetId + "=" + snapshot.stagePresetPaths.get(snapshot.activeStagePresetId),
            snapshot.characters.stream().map(character -> describe(snapshot, character)).toList(),
            Map.copyOf(snapshot.dynamicGroups),
            List.copyOf(animations.headMap(end).values()));
    }

    private static String describe(SceneSnapshot snapshot, CharacterEntry character) {
        String look = character.characterId + "/" + character.expression;
        return String.join(" ", look, character.position, String.valueOf(character.displaySlot),
            String.valueOf(character.positionX), String.valueOf(character.positionY), String.valueOf(character.scale),
            String.valueOf(character.layerOrder), String.valueOf(snapshot.characterImagePaths.get(look)));
    }
}
