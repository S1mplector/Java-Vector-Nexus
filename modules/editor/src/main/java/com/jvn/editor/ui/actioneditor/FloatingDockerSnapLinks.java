package com.jvn.editor.ui.actioneditor;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/**
 * Remembers which floating toolbars stick together, so that dragging one moves the others. Toolbars are named by
 * their dock item ids. Links work in both directions and are saved with the workspace.
 */
final class FloatingDockerSnapLinks {
    private final Predicate<String> floating;
    private final Map<String, Set<String>> links = new LinkedHashMap<>();

    /** @param floating whether the toolbar with this id is floating now; links to others are ignored */
    FloatingDockerSnapLinks(Predicate<String> floating) {
        this.floating = floating;
    }

    /** Links two floating toolbars. Does nothing when they are the same or one is not floating. */
    void connect(String firstId, String secondId) {
        if (firstId.equals(secondId)) return;
        if (!floating.test(firstId) || !floating.test(secondId)) return;
        links.computeIfAbsent(firstId, key -> new LinkedHashSet<>()).add(secondId);
        links.computeIfAbsent(secondId, key -> new LinkedHashSet<>()).add(firstId);
    }

    /** Removes every link of a toolbar. */
    void disconnect(String itemId) {
        links.remove(itemId);
        links.values().forEach(peers -> peers.remove(itemId));
        links.values().removeIf(Set::isEmpty);
    }

    /** Removes every link between the toolbars that stick together with this one. */
    void disconnectGroup(String itemId) {
        group(itemId).forEach(this::disconnect);
    }

    /** Returns whether the toolbar sticks to any other. */
    boolean isLinked(String itemId) {
        return links.containsKey(itemId);
    }

    /** Returns the toolbars that stick together with this one, itself first, or nothing when it is not floating. */
    Set<String> group(String itemId) {
        Set<String> group = new LinkedHashSet<>();
        if (!floating.test(itemId)) return group;
        Deque<String> waiting = new ArrayDeque<>();
        group.add(itemId);
        waiting.push(itemId);
        while (!waiting.isEmpty()) {
            for (String peer : links.getOrDefault(waiting.pop(), Set.of())) {
                if (floating.test(peer) && group.add(peer)) waiting.push(peer);
            }
        }
        return group;
    }

    /** Writes the links as {@code first~second} pairs separated by commas, each pair once. */
    String format() {
        Set<String> pairs = new LinkedHashSet<>();
        for (Map.Entry<String, Set<String>> entry : links.entrySet()) {
            String first = entry.getKey();
            for (String second : entry.getValue()) {
                if (!floating.test(first) || !floating.test(second)) continue;
                pairs.add(first.compareTo(second) <= 0 ? first + "~" + second : second + "~" + first);
            }
        }
        return String.join(",", pairs);
    }

    /** Replaces the links with those written by {@link #format()}, leaving out malformed pairs. */
    void restore(@Nullable String saved) {
        links.clear();
        if (saved == null || saved.isBlank()) return;
        for (String pair : saved.split(",")) {
            String[] ids = pair.trim().split("~", 2);
            if (ids.length == 2) connect(ids[0].trim(), ids[1].trim());
        }
    }
}
