package com.jvn.core.localization;

import com.jvn.core.text.TextValues;
import java.util.List;

/**
 * One extracted translatable source string and the places it appears.
 */
public record TranslationEntry(
    String key,
    String sourceText,
    String kind,
    List<String> occurrences
) {
  public TranslationEntry {
    key = TextValues.trimOr(key, "");
    sourceText = sourceText == null ? "" : sourceText;
    kind = TextValues.trimOr(kind, "text");
    occurrences = occurrences == null ? List.of() : List.copyOf(occurrences);
  }
}
