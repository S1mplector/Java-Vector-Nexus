package com.jvn.core.localization;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Opens the version of a script for a language, or the original one. For {@code example.vns} and Japanese, it
 * tries {@code example.ja.vns}, then {@code ja/example.vns} and then {@code example.vns}. For {@code en}, only
 * the original is used.
 *
 * <p>The methods that open a script read the class path. {@link com.jvn.core.vn.VnScenarioLoader} uses only the
 * list of paths to try and finds the files itself.
 *
 * @see Localization
 */
public final class LocalizedScriptLoader {

    /** Classloader used to resolve script resources. */
    private final ClassLoader loader;

    /** Base classpath directory for scripts (always ends with {@code /}). */
    private final String basePath;

    /**
     * Create a loader using the default script base path ({@code game/scripts/}).
     *
     * @param loader the classloader for resource resolution
     */
    public LocalizedScriptLoader(ClassLoader loader) {
        this(loader, "game/scripts/");
    }

    /**
     * Create a loader with a custom base path.
     *
     * @param loader   the classloader for resource resolution
     * @param basePath the classpath directory containing scripts
     */
    public LocalizedScriptLoader(ClassLoader loader, String basePath) {
        this.loader = loader;
        this.basePath = basePath.endsWith("/") ? basePath : basePath + "/";
    }

    /**
     * Load a script with locale fallback.
     *
     * @param scriptName script file name (e.g. "chapter1.vns")
     * @param locale     target locale code (e.g. "ja", "de", "fr")
     * @return an {@link InputStream} for the best matching script,
     *         or {@code null} if no candidate was found
     * @throws IOException if an I/O error occurs while opening the stream
     */
    public InputStream load(String scriptName, String locale) throws IOException {
        for (String path : getCandidatePaths(scriptName, locale)) {
            InputStream in = loader.getResourceAsStream(path);
            if (in != null) return in;
        }
        return null;
    }

    /**
     * Load a script using the current global locale from
     * {@link Localization#locale()}.
     *
     * @param scriptName script file name
     * @return an {@link InputStream} or {@code null}
     * @throws IOException if an I/O error occurs
     */
    public InputStream load(String scriptName) throws IOException {
        return load(scriptName, Localization.locale());
    }

    /** Returns whether a script has its own version for a language. This is always {@code false} for {@code en}. */
    public boolean hasLocalizedVersion(String scriptName, String locale) {
        List<String> paths = getCandidatePaths(scriptName, locale);
        // Skip the last one (fallback) when checking for localized versions
        for (int i = 0; i < paths.size() - 1; i++) {
            if (loader.getResourceAsStream(paths.get(i)) != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns the paths to try for a script, best one first. The last one is always the original script.
     *
     * @param scriptName path of the script; if it has no ending, versions for a language get {@code .vns}
     * @param locale language code; may be {@code null}
     */
    public List<String> getCandidatePaths(String scriptName, String locale) {
        List<String> paths = new ArrayList<>();
        String nameWithoutExt = scriptName.contains(".") 
            ? scriptName.substring(0, scriptName.lastIndexOf('.'))
            : scriptName;
        String ext = scriptName.contains(".")
            ? scriptName.substring(scriptName.lastIndexOf('.'))
            : ".vns";

        if (locale != null && !locale.isBlank() && !locale.equals("en")) {
            // 1. scripts/example.ja.vns
            paths.add(basePath + nameWithoutExt + "." + locale + ext);
            // 2. scripts/ja/example.vns
            paths.add(basePath + locale + "/" + scriptName);
        }
        // 3. scripts/example.vns (fallback)
        paths.add(basePath + scriptName);

        return paths;
    }

    /**
     * Returns which of ten common languages a script can be loaded for. The original script counts for every
     * language, so if it exists, all ten are returned. Use {@link #hasLocalizedVersion} to find out whether
     * there really is a translation.
     */
    public List<String> getAvailableLocales(String scriptName) {
        List<String> available = new ArrayList<>();
        String[] commonLocales = {"en", "ja", "zh", "ko", "de", "fr", "es", "it", "pt", "ru"};
        
        for (String locale : commonLocales) {
            List<String> paths = getCandidatePaths(scriptName, locale);
            for (String path : paths) {
                if (loader.getResourceAsStream(path) != null) {
                    if (!available.contains(locale)) {
                        available.add(locale);
                    }
                    break;
                }
            }
        }
        return available;
    }
}
