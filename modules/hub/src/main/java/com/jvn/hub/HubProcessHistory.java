package com.jvn.hub;

import java.util.Locale;
import javax.swing.DefaultListModel;
import javax.swing.JList;

/**
 * List of what happened in the process that the Hub started last. It shows the messages of the Hub itself and
 * the steps that {@link #milestone} finds in the output of the process. It keeps the last 500 entries. For use
 * on the Swing thread only.
 */
final class HubProcessHistory extends JList<String> {
  /** Start of an output line with which a process reports its progress. The rest of the line is the message. */
  private static final String PROGRESS_PREFIX = "[jvn-progress] ";
  private final DefaultListModel<String> events = new DefaultListModel<>();

  /** Creates an empty list. */
  HubProcessHistory() {
    setModel(events);
    getAccessibleContext().setAccessibleName("Process activity history");
  }

  /**
   * Empties the list for a new process.
   *
   * @param first first entry of the new list
   */
  void reset(String first) {
    events.clear();
    append(first);
  }

  /**
   * Adds an entry at the end. The same message twice in a row is added only once. The list scrolls to the new
   * entry if the end was visible, and otherwise stays where the user scrolled to.
   */
  void append(String message) {
    int last = events.size() - 1;
    if (last >= 0 && message.equals(events.lastElement())) return;
    boolean follow = last < 0 || getLastVisibleIndex() >= last || getLastVisibleIndex() < 0;
    if (events.size() >= 500) events.remove(0);
    events.addElement(message);
    if (follow) ensureIndexIsVisible(events.size() - 1);
  }

  /**
   * Returns the entry for a line of a process's output. A Gradle task is shown by its module and what it does,
   * with its outcome, such as {@code up to date}, in brackets.
   *
   * @param raw line of the output
   * @return the text of the entry, or an empty text if the line isn't worth one
   */
  static String milestone(String raw) {
    String line = raw.strip();
    if (line.startsWith(PROGRESS_PREFIX)) return line.substring(PROGRESS_PREFIX.length()).strip();
    if (line.startsWith("> Task ")) {
      String[] parts = line.substring(7).strip().split("\\s+", 2);
      String path = parts[0];
      int separator = path.lastIndexOf(':');
      String module = separator > 0 ? path.substring(1, separator) : "engine";
      String operation = switch (path.substring(separator + 1)) {
        case "compileJava" -> "Compile Java";
        case "processResources" -> "Prepare resources";
        case "compileTestJava" -> "Compile tests";
        case "processTestResources" -> "Prepare test resources";
        case "test" -> "Run tests";
        case "jar" -> "Package JAR";
        default -> "Gradle task " + path;
      };
      String description = operation.startsWith("Gradle task") ? operation : module + " – " + operation;
      return parts.length == 1 ? description
          : description + " (" + parts[1].toLowerCase(Locale.ROOT).replace('-', ' ') + ")";
    }
    if (line.startsWith("Starting a Gradle Daemon") || line.startsWith("> Configure project")
        || line.startsWith("Calculating task graph") || line.startsWith("Reusing configuration cache")
        || line.startsWith("Downloading ") || line.startsWith("BUILD FAILED")
        || line.startsWith("BUILD SUCCESSFUL")) return line;
    return "";
  }
}
