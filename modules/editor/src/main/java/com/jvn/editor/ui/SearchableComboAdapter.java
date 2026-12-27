package com.jvn.editor.ui;

import java.util.function.BiPredicate;
import java.util.function.Function;

/** How a searchable combo box shows its items and matches them to the search text. */
record SearchableComboAdapter<T>(
    Function<T, String> buttonText,
    Function<T, String> popupText,
    Function<T, String> tooltipText,
    BiPredicate<T, String> matches
) {}
