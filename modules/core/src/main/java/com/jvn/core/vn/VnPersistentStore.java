package com.jvn.core.vn;

import java.io.IOException;
import com.jvn.core.diagnostics.WarnOnce;
import com.jvn.core.io.AtomicFiles;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Cross-save persistent meta-state store for unlocks, gallery flags, and other
 * global VN progression data.
 *
 * <p>A file that cannot be read is never overwritten. Damaged files are renamed to
 * {@code <file>.corrupt} before the first write, and their intact values are kept.</p>
 */
public class VnPersistentStore {
  private static final Logger log = LoggerFactory.getLogger(VnPersistentStore.class);

  private enum Contents { COMPLETE, DAMAGED, INACCESSIBLE }

  private record Loaded(Contents contents, Map<String, Object> values) {}

  private final Path file;
  private final Map<String, Object> values = new LinkedHashMap<>();

  /** Values as last loaded, used to find this session's changes when the file needs recovery. */
  private Map<String, Object> loadedValues = Map.of();
  private boolean needsRecovery;

  public VnPersistentStore() {
    this(VnStoragePaths.persistentData());
  }

  /**
   * Loads the values from a file.
   *
   * @param file where the values are stored, or {@code null} to keep them in memory only
   */
  public VnPersistentStore(Path file) {
    this.file = file;
    load();
  }

  public Path getFile() {
    return file;
  }

  /** Returns an unmodifiable copy of all values. */
  public Map<String, Object> snapshot() {
    return Collections.unmodifiableMap(new LinkedHashMap<>(values));
  }

  /** Returns a value, or {@code null} if it isn't set. */
  public Object get(String key) {
    if (key == null || key.isBlank()) return null;
    return values.get(key.trim());
  }

  public boolean contains(String key) {
    if (key == null || key.isBlank()) return false;
    return values.containsKey(key.trim());
  }

  /**
   * Sets a value and saves the file. Anything but booleans and numbers is stored as text, and text that reads
   * as a boolean or number is converted to one. Does nothing if the key is blank.
   */
  public void put(String key, Object value) {
    if (key == null || key.isBlank()) return;
    values.put(key.trim(), sanitizeValue(value));
    save();
  }

  /** Removes a value and saves the file. */
  public void remove(String key) {
    if (key == null || key.isBlank()) return;
    values.remove(key.trim());
    save();
  }

  /** Removes all values and saves the file, even if it couldn't be read before. */
  public void clear() {
    needsRecovery = false;
    values.clear();
    save();
  }

  /**
   * Adds to a number and saves the file. A value that is missing or isn't a number counts as 0.
   *
   * @return the new value, or 0 if the key is blank
   */
  public double add(String key, double delta) {
    String normalized = key == null ? "" : key.trim();
    if (normalized.isEmpty()) return 0.0;
    if (needsRecovery) recover();
    double current = 0.0;
    Object existing = values.get(normalized);
    if (existing instanceof Number number) {
      current = number.doubleValue();
    } else if (existing instanceof String text) {
      current = WarnOnce.number(text, 0.0, "The number in persistent variable '" + normalized + "'");
    }
    double next = current + delta;
    values.put(normalized, VnNumbers.compact(next));
    save();
    return next;
  }

  /**
   * Replaces all values with those in the file. If the file is damaged, those that can still be read are
   * used.
   */
  public void load() {
    values.clear();
    needsRecovery = false;
    if (file == null) return;
    Loaded loaded = read();
    values.putAll(loaded.values());
    loadedValues = loaded.values();
    needsRecovery = loaded.contents() != Contents.COMPLETE;
    if (needsRecovery) {
      log.warn("Persistent data in {} is {}; {} values recovered so far",
          file, loaded.contents() == Contents.DAMAGED ? "damaged" : "not accessible", values.size());
    }
  }

  private Loaded read() {
    if (!Files.exists(file)) return new Loaded(Contents.COMPLETE, Map.of());
    byte[] bytes;
    try {
      bytes = Files.readAllBytes(file);
    } catch (IOException e) {
      return new Loaded(Contents.INACCESSIBLE, Map.of());
    }
    boolean complete = true;
    try {
      StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes));
    } catch (CharacterCodingException e) {
      complete = false;
    }
    Parser parser = new Parser(new String(bytes, StandardCharsets.UTF_8));
    Map<String, Object> parsed = parser.parseObject();
    return new Loaded(complete && parser.complete ? Contents.COMPLETE : Contents.DAMAGED, parsed);
  }

  /**
   * Reads the file again and applies this session's changes to it, because it may have become
   * accessible or been repaired by another store. Returns false if it still must not be replaced.
   */
  private boolean recover() {
    Loaded loaded = read();
    if (loaded.contents() == Contents.INACCESSIBLE) return false;
    if (loaded.contents() == Contents.DAMAGED && !setAside()) return false;

    Map<String, Object> merged = new LinkedHashMap<>(loaded.values());
    for (String key : loadedValues.keySet()) {
      if (!values.containsKey(key)) merged.remove(key);
    }
    values.forEach((key, value) -> {
      if (!loadedValues.containsKey(key) || !Objects.equals(loadedValues.get(key), value)) {
        merged.put(key, value);
      }
    });
    values.clear();
    values.putAll(merged);
    needsRecovery = false;
    return true;
  }

  private boolean setAside() {
    Path copy = file.resolveSibling(file.getFileName() + ".corrupt");
    for (int i = 2; Files.exists(copy); i++) {
      copy = file.resolveSibling(file.getFileName() + ".corrupt-" + i);
    }
    try {
      Files.move(file, copy);
      log.warn("Damaged persistent data was kept as {}", copy);
      return true;
    } catch (IOException e) {
      log.warn("Damaged persistent data could not be set aside: {}", e.toString());
      return false;
    }
  }

  /** Saves all values. Does nothing if there is no file. A failure is only logged. */
  public void save() {
    if (file == null) return;
    if (needsRecovery && !recover()) {
      log.warn("Persistent data was not saved because {} cannot be read safely", file);
      return;
    }
    try {
      Path parent = file.getParent();
      if (parent != null) Files.createDirectories(parent);
      AtomicFiles.write(file, toJson(values).getBytes(StandardCharsets.UTF_8));
    } catch (IOException e) {
      log.warn("Persistent data could not be saved: {}", e.toString());
    }
  }

  private static Object sanitizeValue(Object value) {
    if (value == null) return null;
    if (value instanceof Boolean || value instanceof Number) return value;
    String text = String.valueOf(value);
    if ("true".equalsIgnoreCase(text)) return Boolean.TRUE;
    if ("false".equalsIgnoreCase(text)) return Boolean.FALSE;
    try {
      if (text.contains(".")) return Double.parseDouble(text);
      return VnNumbers.parseWhole(text);
    } catch (NumberFormatException ignored) {
      // reason: a value that is not a number is kept as text
      return text;
    }
  }

  private static String toJson(Map<String, Object> values) {
    StringBuilder sb = new StringBuilder();
    sb.append("{\n");
    int index = 0;
    for (Map.Entry<String, Object> entry : values.entrySet()) {
      if (entry.getKey() == null || entry.getKey().isBlank()) continue;
      if (index++ > 0) sb.append(",\n");
      sb.append("  \"").append(escape(entry.getKey())).append("\": ");
      appendJsonValue(sb, entry.getValue());
    }
    if (index > 0) sb.append('\n');
    sb.append("}");
    return sb.toString();
  }

  private static void appendJsonValue(StringBuilder sb, Object value) {
    if (value == null) {
      sb.append("null");
    } else if (value instanceof Boolean || value instanceof Number) {
      sb.append(String.valueOf(value));
    } else {
      sb.append('"').append(escape(String.valueOf(value))).append('"');
    }
  }

  private static String escape(String text) {
    return text == null ? "" : text
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", "\\n")
        .replace("\r", "\\r")
        .replace("\t", "\\t");
  }

  private static final class Parser {
    private final String input;
    private int index = 0;

    /** Whether the whole object was read. If not, only the values before the damage are returned. */
    private boolean complete;

    private Parser(String input) {
      this.input = input.startsWith("\uFEFF") ? input.substring(1) : input;
    }

    private Map<String, Object> parseObject() {
      Map<String, Object> out = new LinkedHashMap<>();
      skipWhitespace();
      if (!consume('{')) return out;
      skipWhitespace();
      while (index < input.length() && input.charAt(index) != '}') {
        char quote = input.charAt(index);
        if (quote != '"' && quote != '\'') return out;
        String key = parseString();
        if (!consume(':')) return out;
        Object value = parseValue();
        // Without a separator the value may have been cut short.
        boolean more = consume(',');
        if (!more && !consume('}')) return out;
        out.put(key, value);
        if (!more) {
          complete = true;
          return out;
        }
        skipWhitespace();
      }
      complete = consume('}');
      return out;
    }

    private Object parseValue() {
      skipWhitespace();
      if (index >= input.length()) return null;
      char c = input.charAt(index);
      if (c == '"' || c == '\'') return parseString();
      if (startsWith("true")) {
        index += 4;
        return Boolean.TRUE;
      }
      if (startsWith("false")) {
        index += 5;
        return Boolean.FALSE;
      }
      if (startsWith("null")) {
        index += 4;
        return null;
      }
      return parseNumberOrString();
    }

    private Object parseNumberOrString() {
      int start = index;
      while (index < input.length()) {
        char c = input.charAt(index);
        if (c == ',' || c == '}' || Character.isWhitespace(c)) break;
        index++;
      }
      String token = input.substring(start, index).trim();
      if (token.isEmpty()) return "";
      try {
        if (token.contains(".")) return Double.parseDouble(token);
        return VnNumbers.parseWhole(token);
      } catch (NumberFormatException ignored) {
        // reason: a value that is not a number is kept as text
        return token;
      }
    }

    private String parseString() {
      skipWhitespace();
      if (index >= input.length()) return "";
      char quote = input.charAt(index);
      if (quote != '"' && quote != '\'') return "";
      index++;
      StringBuilder sb = new StringBuilder();
      boolean escaped = false;
      while (index < input.length()) {
        char c = input.charAt(index++);
        if (escaped) {
          switch (c) {
            case 'n' -> sb.append('\n');
            case 'r' -> sb.append('\r');
            case 't' -> sb.append('\t');
            case '\\' -> sb.append('\\');
            case '"' -> sb.append('"');
            case '\'' -> sb.append('\'');
            default -> sb.append(c);
          }
          escaped = false;
          continue;
        }
        if (c == '\\') {
          escaped = true;
          continue;
        }
        if (c == quote) break;
        sb.append(c);
      }
      return sb.toString();
    }

    private boolean startsWith(String token) {
      return input.regionMatches(true, index, token, 0, token.length());
    }

    private boolean consume(char expected) {
      skipWhitespace();
      if (index >= input.length() || input.charAt(index) != expected) return false;
      index++;
      return true;
    }

    private void skipWhitespace() {
      while (index < input.length() && Character.isWhitespace(input.charAt(index))) {
        index++;
      }
    }
  }
}
