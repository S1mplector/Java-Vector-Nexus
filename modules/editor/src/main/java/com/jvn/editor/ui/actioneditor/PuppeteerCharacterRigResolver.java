package com.jvn.editor.ui.actioneditor;

import com.jvn.core.vn.VnCharacter;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.script.VnScriptParser;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;

/**
 * Best-effort, silent-on-failure resolution of a {@link VnCharacter}'s rig
 * declarations ({@code @charlayer}/{@code @chargroup}) from the {@code .vns}
 * script Puppeteer is currently animating. Used only by diagnostics that can
 * safely no-op when rig context is unavailable — never for anything whose
 * correctness depends on the parse succeeding.
 */
final class PuppeteerCharacterRigResolver {
    private PuppeteerCharacterRigResolver() {
    }

    /**
     * Returns a character as it is declared in a script. The script is parsed on every call, so don't call this
     * for each frame.
     *
     * @param scriptFile the {@code .vns} file; it may be {@code null} or missing
     * @param characterId ID of the character, with the same case as in the script
     * @return the character, or {@code null} if the script doesn't declare it or can't be read or parsed
     */
    static VnCharacter resolve(File scriptFile, String characterId) {
        if (scriptFile == null || !scriptFile.isFile()) return null;
        String id = characterId == null ? "" : characterId.trim();
        if (id.isBlank()) return null;

        VnScriptParser parser = new VnScriptParser();
        try (InputStream in = Files.newInputStream(scriptFile.toPath())) {
            VnScenario scenario = parser.parse(in, scriptFile.getName(), null);
            return scenario == null ? null : scenario.getCharacter(id);
        } catch (IOException | RuntimeException ex) {
            return null;
        }
    }
}
