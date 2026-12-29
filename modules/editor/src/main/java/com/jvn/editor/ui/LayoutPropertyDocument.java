package com.jvn.editor.ui;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Changes single properties in the text of a layout file and leaves everything else as the user wrote it:
 * comments, order, spaces and unknown properties. Writing the file with {@link Properties} would lose all of
 * that.
 */
final class LayoutPropertyDocument {
  /**
   * A property, comment or empty line. A property may cover several lines.
   *
   * @param from position of its first character
   * @param to position after its last character, including the line break
   * @param key name of the property, or {@code null} if it is none
   */
  private record Entry(int from, int to, String key) {}

  /**
   * Reads the properties of a text by the usual rules of Java.
   *
   * @throws IllegalArgumentException if the text contains an invalid Unicode escape
   */
  static Properties read(String source) {
    Properties result = new Properties();
    try {
      result.load(new StringReader(source));
    } catch (IOException impossible) {
      throw new IllegalStateException(impossible);
    }
    return result;
  }

  /**
   * Returns the text with some properties changed. If a property occurs several times, the last one is changed,
   * because that is the one that counts. New properties are added at the end.
   *
   * @param source contents of the file
   * @param changes new values by name; {@code null} removes all lines with the property
   */
  static String edit(String source, Map<String, String> changes) {
    String newline = source.contains("\r\n") ? "\r\n" : "\n";
    List<Entry> entries = new ArrayList<>();
    Map<String, Integer> last = new HashMap<>();
    for (int from = 0; from < source.length();) {
      int to = from;
      String key = null;
      boolean continued;
      do {
        int end = source.indexOf('\n', to);
        int next = end < 0 ? source.length() : end + 1;
        String line = source.substring(to, end < 0 ? next : end);
        if (line.endsWith("\r")) line = line.substring(0, line.length() - 1);
        boolean comment = to == from && (line.stripLeading().startsWith("#") || line.stripLeading().startsWith("!"));
        int i = line.length();
        while (i > 0 && line.charAt(i - 1) == '\\') i--;
        continued = !comment && next < source.length() && (line.length() - i) % 2 == 1;
        to = next;
      } while (continued);
      Properties row = read(source.substring(from, to));
      if (!row.isEmpty()) {
        key = row.stringPropertyNames().iterator().next();
        last.put(key, from);
      }
      entries.add(new Entry(from, to, key));
      from = to;
    }
    StringBuilder out = new StringBuilder();
    for (Entry entry : entries) {
      String key = entry.key;
      if (key == null || !changes.containsKey(key)) out.append(source, entry.from, entry.to);
      else if (changes.get(key) != null) {
        if (entry.from != last.get(key)) out.append(source, entry.from, entry.to);
        else {
          out.append(escape(key, true)).append('=').append(escape(changes.get(key), false));
          if (source.charAt(entry.to - 1) == '\n') out.append(newline);
        }
      }
    }
    changes.forEach((key, value) -> {
      if (!last.containsKey(key) && value != null) {
        if (!out.isEmpty() && out.charAt(out.length() - 1) != '\n') out.append(newline);
        out.append(escape(key, true)).append('=').append(escape(value, false)).append(newline);
      }
    });
    return out.toString();
  }

  /**
   * Puts backslashes before characters that would otherwise be read differently.
   *
   * @param key whether the text is a name, in which more characters are special than in a value
   */
  private static String escape(String value, boolean key) {
    StringBuilder out = new StringBuilder();
    for (int i = 0; i < value.length(); i++) {
      char c = value.charAt(i);
      switch (c) {
        case '\\' -> out.append("\\\\");
        case '\n' -> out.append("\\n");
        case '\r' -> out.append("\\r");
        case '\t' -> out.append("\\t");
        case '\f' -> out.append("\\f");
        default -> {
          if ((c == ' ' && (i == 0 || key)) || (key && "=:#!".indexOf(c) >= 0)) out.append('\\');
          out.append(c);
        }
      }
    }
    return out.toString();
  }
}
