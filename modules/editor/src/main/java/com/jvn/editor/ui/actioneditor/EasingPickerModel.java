package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import com.jvn.core.animation.Easing;
import com.jvn.core.animation.EasingSpec;

/**
 * Lists the built-in easings with their labels and groups. {@link PuppeteerEasingCatalog} adds plugin easings
 * and saved presets. The list is built once and never changes.
 */
final class EasingPickerModel {
  /**
   * One built-in easing.
   *
   * @param type the easing
   * @param label name shown to the user
   * @param group heading under which it is listed: "Standard", "Spring", "Named" or "Custom"
   * @param searchText label, name in timeline code and group in lowercase, for searching
   */
  record Option(Easing.Type type, String label, String group, String searchText) {
    /** Returns the easing with its default parameters. */
    EasingSpec defaultSpec() {
      return EasingSpec.of(type);
    }

    /** Returns whether the easing matches a search. Case is ignored, and a blank search matches everything. */
    boolean matches(String query) {
      if (query == null || query.isBlank()) return true;
      return searchText.contains(query.trim().toLowerCase(Locale.ROOT));
    }

    @Override
    public String toString() {
      return label;
    }
  }

  private static final List<Option> OPTIONS = buildOptions();

  private EasingPickerModel() {}

  /** Returns every built-in easing in the order of {@link Easing.Type}. The list can't be changed. */
  static List<Option> allOptions() {
    return OPTIONS;
  }

  /** Returns the option of an easing type; {@code null} means linear. */
  static Option findByType(Easing.Type type) {
    Easing.Type resolved = type != null ? type : Easing.Type.LINEAR;
    for (Option option : OPTIONS) {
      if (option.type() == resolved) return option;
    }
    return OPTIONS.get(0);
  }

  /** Returns the options that match a search. A blank search gives all of them. */
  static List<Option> filter(String query) {
    if (query == null || query.isBlank()) return OPTIONS;
    String needle = query.trim().toLowerCase(Locale.ROOT);
    List<Option> matches = new ArrayList<>();
    for (Option option : OPTIONS) {
      if (option.matches(needle)) matches.add(option);
    }
    return matches;
  }

  /** Builds an option for every easing type, so new types appear without a change here. */
  private static List<Option> buildOptions() {
    List<Option> options = new ArrayList<>();
    for (Easing.Type type : Easing.Type.values()) {
      String group = categorize(type);
      String label = Easing.displayName(type);
      String searchText = String.join(" ",
          label.toLowerCase(Locale.ROOT),
          Easing.token(type),
          group.toLowerCase(Locale.ROOT));
      options.add(new Option(type, label, group, searchText));
    }
    return Collections.unmodifiableList(options);
  }

  /** Returns the heading under which an easing is listed. */
  private static String categorize(Easing.Type type) {
    if (type == Easing.Type.CUSTOM || type == Easing.Type.CURVE) return "Custom";
    if (Easing.isNamedCurve(type)) return "Named";
    if (type == Easing.Type.SPRING || type == Easing.Type.DAMPED_SPRING) return "Spring";
    return "Standard";
  }
}
