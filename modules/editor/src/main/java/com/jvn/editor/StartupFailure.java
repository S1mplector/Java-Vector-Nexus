package com.jvn.editor;

/** A startup check that stops the editor from opening, with a summary and detail for the splash screen. */
final class StartupFailure extends RuntimeException {
  private final String summary;
  private final String detail;

  StartupFailure(String summary, String detail) {
    super((summary == null ? "Startup failure" : summary) + ": " + (detail == null ? "" : detail));
    this.summary = summary == null ? "Startup failure" : summary;
    this.detail = detail == null ? "" : detail;
  }

  StartupFailure(String summary, String detail, Throwable cause) {
    super((summary == null ? "Startup failure" : summary) + ": " + (detail == null ? "" : detail), cause);
    this.summary = summary == null ? "Startup failure" : summary;
    this.detail = detail == null ? "" : detail;
  }

  String summary() {
    return summary;
  }

  String detail() {
    return detail;
  }
}
