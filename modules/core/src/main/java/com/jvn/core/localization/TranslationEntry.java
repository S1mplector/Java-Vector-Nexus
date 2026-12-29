package com.jvn.core.localization;

import com.jvn.core.text.TextValues;
import java.util.List;

/**
 * A text that can be translated, with the places where it is used.
 *
 * @param key key of the translation, see {@link Localization#sourceKey}
 * @param sourceText the original text
 * @param kind what it is used for, such as {@code dialogue} or {@code choice}
 * @param occurrences the places, as file and line with a short description
 */
public record TranslationEntry(
    String key,
    String sourceText,
    String kind,
    List<String> occurrences
) {
  /** Replaces {@code null} with empty values, and a blank kind with {@code text}. */
  public TranslationEntry {
    key = TextValues.trimOr(key, "");
    sourceText = sourceText == null ? "" : sourceText;
    kind = TextValues.trimOr(kind, "text");
    occurrences = occurrences == null ? List.of() : List.copyOf(occurrences);
  }
}
