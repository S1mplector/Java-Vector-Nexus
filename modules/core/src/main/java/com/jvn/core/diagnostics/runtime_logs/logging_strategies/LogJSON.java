package com.jvn.core.diagnostics.runtime_logs.logging_strategies;

import com.jvn.core.diagnostics.runtime_logs.warnings.Warning;

import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.format.DateTimeFormatter;

/**
 * Writes each warning to its own JSON file in the {@code logs} folder of the working directory, which is
 * created if needed. A failed write is reported on standard error and otherwise ignored.
 *
 * <p>The file is named after the time of the warning in milliseconds, so of two warnings in the same
 * millisecond only the later one is kept.
 */
public class LogJSON implements LoggingStrategy {

    private static final String LOGS_DIR = "logs";
    private static final DateTimeFormatter FILE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");
    private static final DateTimeFormatter ISO_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    @Override
    public void log(Warning warning) {
        try {
            Files.createDirectories(Paths.get(LOGS_DIR));

            String fileName = LOGS_DIR + "/warning_" +
                    warning.getTimestamp().format(FILE_FORMATTER) + ".json";

            String json = buildJson(warning);

            try (FileWriter writer = new FileWriter(fileName)) {
                writer.write(json);
            }

            System.out.println("[LogJSON] Warning written to: " + fileName);

        } catch (IOException e) {
            System.err.println("[LogJSON] Failed to write warning log: " + e.getMessage());
        }
    }

    /**
     * Returns a warning as a JSON object with its time, source and message. The time has no time zone and no
     * fractions of a second.
     */
    private String buildJson(Warning warning) {
        return "{\n" +
                "  \"timestamp\": \"" + warning.getTimestamp().format(ISO_FORMATTER) + "\",\n" +
                "  \"source\": \"" + escapeJson(warning.getSource()) + "\",\n" +
                "  \"message\": \"" + escapeJson(warning.getMessage()) + "\"\n" +
                "}";
    }

    /**
     * Escapes quotes, backslashes, line breaks and tabs for a JSON string. Other control characters are left as
     * they are.
     */
    private String escapeJson(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}