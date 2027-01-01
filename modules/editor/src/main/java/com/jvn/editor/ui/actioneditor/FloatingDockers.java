package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/**
 * The frames of all toolbars that have left the toolbar row, and the layer they are on. It knows which ones stick
 * together and saves their positions.
 *
 * <p>A toolbar keeps its frame while it is hidden or in the edge bar, so that it returns to where it was. Toolbars are
 * identified by the ids of their {@link DockItem}s. Whether one is hidden or in the edge bar is decided by the
 * {@link DockingWorkspace}.
 */
final class FloatingDockers {
    private final FloatingDockerLayer layer = new FloatingDockerLayer();
    private final Map<String, FloatingDocker> dockers = new LinkedHashMap<>();
    private final FloatingDockerSnapLinks links = new FloatingDockerSnapLinks(dockers::containsKey);
    private final Predicate<String> parked;
    private final FloatingDocker.Actions actions;

    /**
     * Creates an empty layer without toolbars.
     *
     * @param parked whether the toolbar with this id is hidden or in the edge bar, so that others can't stick to it
     * @param actions carries out what the user does with a toolbar
     */
    FloatingDockers(Predicate<String> parked, FloatingDocker.Actions actions) {
        this.parked = parked;
        this.actions = actions;
    }

    /** Returns the layer to put over the window's content. */
    FloatingDockerLayer layer() {
        return layer;
    }

    /** Returns the frame of a toolbar, or {@code null} if it has none. */
    @Nullable FloatingDocker get(String id) {
        return dockers.get(id);
    }

    /** Returns whether a toolbar has a frame. It can be hidden or in the edge bar all the same. */
    boolean contains(String id) {
        return dockers.containsKey(id);
    }

    /** Returns a copy of all frames in the order they were created. */
    List<FloatingDocker> all() {
        return List.copyOf(dockers.values());
    }

    /** Creates a visible frame for a toolbar that has none and puts it on the layer. */
    FloatingDocker create(DockItem item, double x, double y) {
        FloatingDocker docker = new FloatingDocker(item, x, y, actions);
        dockers.put(item.id(), docker);
        layer.getChildren().addAll(docker, docker.restoreTab());
        return docker;
    }

    /** Puts a frame back on the layer, in front, after it was in the edge bar. This doesn't make it visible. */
    void attach(FloatingDocker docker) {
        DockNodes.detach(docker);
        DockNodes.detach(docker.restoreTab());
        docker.setInEdgeBar(false);
        layer.getChildren().addAll(docker, docker.restoreTab());
    }

    /**
     * Drops the frame of a toolbar, wherever it is. The links to others are kept but have no effect until the toolbar
     * gets a new frame, see {@link #unlink}. Nothing happens if it has no frame.
     */
    void remove(String id) {
        FloatingDocker docker = dockers.remove(id);
        if (docker == null) return;
        DockNodes.detach(docker);
        DockNodes.detach(docker.restoreTab());
    }

    /** Moves the tabs of stashed toolbars back to the edges after the window was resized. */
    void refreshRestoreTabs() {
        dockers.values().forEach(FloatingDocker::refreshRestoreTab);
    }

    /**
     * Returns the usable toolbars that stick together with this one, itself first. The result is empty if it can't be
     * used itself and sticks to nothing.
     */
    List<FloatingDocker> groupOf(FloatingDocker docker) {
        List<FloatingDocker> group = new ArrayList<>();
        for (String id : links.group(docker.item().id())) {
            FloatingDocker member = dockers.get(id);
            if (member != null && isUsable(member)) group.add(member);
        }
        if (group.isEmpty() && isUsable(docker)) group.add(docker);
        return group;
    }

    /** Returns how far to move toolbars that are dragged together so that they snap to one of the others. */
    FloatingDockerSnapping.Adjustment snap(List<FloatingDocker> group) {
        return FloatingDockerSnapping.adjustment(
            group.stream().map(FloatingDocker::bounds).toList(),
            others(group).stream().map(FloatingDocker::bounds).toList());
    }

    /** Links the dragged toolbars to those they now touch, so that they move together from now on. */
    void linkTouching(List<FloatingDocker> group) {
        List<FloatingDocker> others = others(group);
        for (FloatingDocker docker : group) {
            if (!isUsable(docker)) continue;
            for (FloatingDocker other : others) {
                if (FloatingDockerSnapping.touching(docker.bounds(), other.bounds())) {
                    links.connect(docker.item().id(), other.item().id());
                }
            }
        }
    }

    private List<FloatingDocker> others(List<FloatingDocker> group) {
        return dockers.values().stream().filter(docker -> isUsable(docker) && !group.contains(docker)).toList();
    }

    /** Returns whether a toolbar floats visibly and isn't just fading out. */
    private boolean isUsable(FloatingDocker docker) {
        return docker.isVisible() && docker.isManaged() && !docker.isMouseTransparent()
            && !parked.test(docker.item().id());
    }

    /** Returns whether a toolbar sticks to any other. */
    boolean isLinked(String id) {
        return links.isLinked(id);
    }

    /** Returns whether a toolbar with a frame sticks to another one with a frame. */
    boolean isInGroup(String id) {
        return links.group(id).size() > 1;
    }

    /** Lets a toolbar move on its own again. */
    void unlink(String id) {
        links.disconnect(id);
    }

    /** Lets all toolbars that stick together with this one move on their own again. */
    void unlinkGroup(String id) {
        links.disconnectGroup(id);
    }

    /** Writes the positions of all frames, including hidden ones, and the links. Older positions are removed. */
    void save(PuppeteerWorkspacePrefs prefs) {
        prefs.removeKeysStartingWith(PuppeteerWorkspacePrefs.KEY_FLOATING_DOCKER_PREFIX);
        dockers.forEach((id, docker) ->
            prefs.setString(PuppeteerWorkspacePrefs.KEY_FLOATING_DOCKER_PREFIX + id, docker.formatPosition()));
        prefs.setString(PuppeteerWorkspacePrefs.KEY_FLOATING_DOCKER_SNAP_LINKS, links.format());
    }

    /**
     * Returns the ids of the toolbars whose positions are in the preferences. Hand-edited ones can contain anything,
     * and the key of the links looks like an id too, so check them.
     */
    static List<String> savedIds(PuppeteerWorkspacePrefs prefs) {
        return prefs.snapshotEntries().keySet().stream()
            .filter(key -> key.startsWith(PuppeteerWorkspacePrefs.KEY_FLOATING_DOCKER_PREFIX))
            .map(key -> key.substring(PuppeteerWorkspacePrefs.KEY_FLOATING_DOCKER_PREFIX.length()))
            .toList();
    }

    /**
     * Reads the links and positions written by {@link #save}, and shows or hides each frame at once. Toolbars without a
     * frame are skipped, so create those first; frames without a saved position stay where they are.
     */
    void restore(PuppeteerWorkspacePrefs prefs) {
        links.restore(prefs.getString(PuppeteerWorkspacePrefs.KEY_FLOATING_DOCKER_SNAP_LINKS).orElse(null));
        dockers.forEach((id, docker) -> {
            docker.restorePosition(
                prefs.getString(PuppeteerWorkspacePrefs.KEY_FLOATING_DOCKER_PREFIX + id).orElse(null));
            if (parked.test(id)) {
                docker.hideNow();
            } else {
                attach(docker);
                docker.showNow();
            }
        });
    }
}
