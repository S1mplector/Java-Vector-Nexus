package com.jvn.web;

import org.teavm.jso.dom.html.HTMLDocument;
import org.teavm.jso.dom.html.HTMLElement;

/**
 * The program that the web page runs.
 *
 * <p>The page contains a canvas, an element with the configuration as JSON and one for messages, which are
 * found by the ids below. Only the canvas is required. The game then runs until the page is closed.
 */
public final class WebMain {
  /** Id of the canvas that the game draws on. */
  static final String CANVAS_ELEMENT_ID = "jvn-canvas";
  /** Id of the element with the configuration. Without it, the defaults are used. */
  static final String CONFIG_ELEMENT_ID = "jvn-config";
  /** Id of the element for messages. Without it, none are shown. */
  static final String STATUS_ELEMENT_ID = "jvn-status";

  private WebMain() {}

  /** Starts the game with the configuration in the page and shows on the page whether that worked. */
  public static void main(String[] args) {
    HTMLDocument document = HTMLDocument.current();
    HTMLElement configElement = document.getElementById(CONFIG_ELEMENT_ID);
    String configJson = configElement == null ? "" : configElement.getTextContent();
    HTMLElement statusElement = document.getElementById(STATUS_ELEMENT_ID);

    try {
      WebRuntimeSession session = WebLauncher.startGame(configJson, CANVAS_ELEMENT_ID);
      document.setTitle(session.engine().getConfig().title() + " — JVN Web");
      setStatus(statusElement, "Engine loop online · Canvas 2D bootstrap");
    } catch (RuntimeException error) {
      setStatus(statusElement, "JVN web startup failed: " + safeMessage(error));
      throw error;
    }
  }

  /** Shows a message on the page if there is an element for it. */
  private static void setStatus(HTMLElement element, String status) {
    if (element != null) element.setInnerText(status);
  }

  /** Returns the message of an exception, or the name of its class if it has none. */
  private static String safeMessage(RuntimeException error) {
    String message = error.getMessage();
    return message == null || message.isBlank() ? error.getClass().getSimpleName() : message;
  }
}
