package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import com.jvn.core.animation.Easing;
import com.jvn.core.animation.EasingSpec;
import com.jvn.core.animation.EasingExtensions;

/**
 * Lists every easing that Puppeteer offers: built-in ones, those of plugins and the project's saved presets.
 */
final class PuppeteerEasingCatalog {

    /** Where an easing comes from. */
    enum Source {
        /** One of the engine's easings. */
        BUILTIN,
        /** Saved by the user in the project. */
        PRESET,
        /** Added by a plugin. */
        PLUGIN
    }

    /**
     * One easing in the list.
     *
     * @param id identifies the entry. It starts with {@code builtin:}, {@code plugin:} or {@code preset:}.
     * @param label name shown to the user
     * @param group kind of easing, such as its family or a plugin's category
     * @param source where it comes from
     * @param spec the easing with its parameters
     * @param searchText lowercase text that a search looks in
     */
    record Entry(
        String id,
        String label,
        String group,
        Source source,
        EasingSpec spec,
        String searchText
    ) {
        /** Returns whether this is a saved preset. */
        boolean isPreset() {
            return source == Source.PRESET;
        }

        /** Returns whether the easing comes from a plugin. */
        boolean isPlugin() {
            return source == Source.PLUGIN;
        }

        /** Returns the short label shown next to the name. */
        String badge() {
            return isPreset() ? "Preset" : isPlugin() ? "Plugin" : group;
        }

        /**
         * Returns whether the easing matches a search. Case is ignored, and a blank search matches everything.
         */
        boolean matches(String query) {
            if (query == null || query.isBlank()) return true;
            return searchText.contains(query.trim().toLowerCase(Locale.ROOT));
        }
    }

    private PuppeteerEasingCatalog() {}

    /** Returns the built-in easings, then those of plugins, then the presets sorted by name. */
    static List<Entry> buildEntries(List<PuppeteerEasingPresetStore.Preset> presets) {
        List<Entry> entries = new ArrayList<>();
        for (EasingPickerModel.Option option : EasingPickerModel.allOptions()) {
            entries.add(new Entry(
                "builtin:" + Easing.token(option.type()),
                option.label(),
                option.group(),
                Source.BUILTIN,
                option.defaultSpec(),
                buildSearchText(option.label(), option.group(), option.defaultSpec(), false)));
        }
        for (var extension : EasingExtensions.entries()) {
            var easing = extension.extension();
            EasingSpec spec = EasingSpec.extension(extension.id(), java.util.Map.of());
            entries.add(new Entry(
                "plugin:" + extension.id(),
                easing.label(),
                easing.category(),
                Source.PLUGIN,
                spec,
                String.join(" ", easing.label(), easing.description(), easing.category(),
                    extension.id(), spec.toDslString(), "plugin extension")
                    .toLowerCase(Locale.ROOT)));
        }
        if (presets != null && !presets.isEmpty()) {
            List<PuppeteerEasingPresetStore.Preset> sorted = new ArrayList<>(presets);
            sorted.sort((left, right) -> left.name().compareToIgnoreCase(right.name()));
            for (PuppeteerEasingPresetStore.Preset preset : sorted) {
                entries.add(new Entry(
                    "preset:" + preset.id(),
                    preset.name(),
                    describeGroup(preset.spec()),
                    Source.PRESET,
                    preset.spec(),
                    buildSearchText(preset.name(), "Preset " + describeGroup(preset.spec()), preset.spec(), true)));
            }
        }
        return Collections.unmodifiableList(entries);
    }

    /** Returns the entries that match a search. */
    static List<Entry> filter(List<Entry> entries, String query) {
        if (entries == null || entries.isEmpty()) return List.of();
        if (query == null || query.isBlank()) return entries;
        String needle = query.trim().toLowerCase(Locale.ROOT);
        List<Entry> matches = new ArrayList<>();
        for (Entry entry : entries) {
            if (entry.matches(needle)) matches.add(entry);
        }
        return matches;
    }

    /**
     * Returns the entry that best represents an easing: an equal preset, any equal entry, or a built-in one of
     * the same type. If nothing matches, the first entry is returned, and {@code null} only if the list is
     * empty.
     */
    static Entry matchForSpec(List<Entry> entries, EasingSpec spec) {
        if (entries == null || entries.isEmpty()) return null;
        EasingSpec resolved = spec != null ? spec : EasingSpec.of(Easing.Type.LINEAR);

        for (Entry entry : entries) {
            if (entry.isPreset() && entry.spec().equals(resolved)) return entry;
        }
        for (Entry entry : entries) {
            if (entry.spec().equals(resolved)) return entry;
        }
        for (Entry entry : entries) {
            if (!entry.isPreset() && !entry.isPlugin()
                && !resolved.isExtension() && entry.spec().getType() == resolved.getType()) return entry;
        }
        return entries.get(0);
    }

    /** Returns the group of the built-in easing that a preset is based on. */
    private static String describeGroup(EasingSpec spec) {
        return EasingPickerModel.findByType(spec != null ? spec.getType() : Easing.Type.LINEAR).group();
    }

    /**
     * Joins everything that a search for an entry can find: its name, group, type, code and the words for its
     * source.
     */
    private static String buildSearchText(String label, String group, EasingSpec spec, boolean preset) {
        EasingSpec resolved = spec != null ? spec : EasingSpec.of(Easing.Type.LINEAR);
        String token = Easing.token(resolved.getType()).replace('_', ' ');
        return String.join(" ",
            label.toLowerCase(Locale.ROOT),
            group.toLowerCase(Locale.ROOT),
            token.toLowerCase(Locale.ROOT),
            resolved.toDslString().toLowerCase(Locale.ROOT),
            preset ? "preset project saved" : "builtin default");
    }
}
