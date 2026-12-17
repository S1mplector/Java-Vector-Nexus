package com.jvn.hub;

import java.util.Locale;
import javax.swing.DefaultListModel;
import javax.swing.JList;

/** A bounded, scrollable list of observations from the current child process. Swing EDT only. */
final class HubProcessHistory extends JList<String> {
  private static final String PROGRESS_PREFIX = "[jvn-progress] ";
  private final DefaultListModel<String> events = new DefaultListModel<>();

  HubProcessHistory() {
    setModel(events);
    getAccessibleContext().setAccessibleName("Process activity history");
  }

  void reset(String first) {
    events.clear();
    append(first);
  }

  void append(String message) {
    int last = events.size() - 1;
    if (last >= 0 && message.equals(events.lastElement())) return;
    boolean follow = last < 0 || getLastVisibleIndex() >= last || getLastVisibleIndex() < 0;
    if (events.size() >= 500) events.remove(0);
    events.addElement(message);
    if (follow) ensureIndexIsVisible(events.size() - 1);
  }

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
