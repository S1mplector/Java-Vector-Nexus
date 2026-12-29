package com.jvn.editor.hotreload;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/**
 * Tells a running game that a script was saved, so that it loads the script again. The command
 * {@code RELOAD <path>} is sent to the hot reload server of the runtime on this computer.
 *
 * <p>The port comes from the system property {@code jvn.hotReload.port}. Hot reload is an extra, so nothing is
 * reported to the user if the property is missing or no game answers; a failed connection only shows up in the
 * debug log.
 */
public final class HotReloadClient {

  private static final Logger log = LoggerFactory.getLogger(HotReloadClient.class);
  /** System property with the port of the running game. */
  private static final String PROP_PORT = "jvn.hotReload.port";

  private HotReloadClient() {}

  /**
   * Sends the command and closes the connection without waiting for an answer. The caller waits until the
   * connection is made, at most a second, and usually much less.
   *
   * <p>Nothing is sent for a blank path or one with a line break, which would end the command early.
   *
   * @param scriptPath path of the saved script within the scripts folder, such as {@code story/ch01.vns}
   */
  public static void sendReload(String scriptPath) {
    if (scriptPath == null || scriptPath.isBlank() || scriptPath.contains("\n") || scriptPath.contains("\r")) return;
    String portProp = System.getProperty(PROP_PORT);
    if (portProp == null || portProp.isBlank()) return;
    int port;
    try {
      port = Integer.parseInt(portProp.trim());
      if (port < 1 || port > 65535) return;
    } catch (NumberFormatException e) {
      log.debug("HotReloadClient: invalid port '{}', skipping reload", portProp);
      return;
    }
    try (Socket sock = new Socket()) {
      sock.connect(new InetSocketAddress("127.0.0.1", port), 1000);
      try (PrintWriter pw = new PrintWriter(
             new OutputStreamWriter(sock.getOutputStream(), StandardCharsets.UTF_8), true)) {
        pw.println("RELOAD " + scriptPath);
        if (pw.checkError()) throw new IOException("Could not write reload command");
        log.debug("HotReloadClient: sent RELOAD '{}' to port {}", scriptPath, port);
      }
    } catch (IOException e) {
      log.debug("HotReloadClient: could not connect to runtime on port {}: {}", port, e.getMessage());
    }
  }
}
