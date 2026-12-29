package com.jvn.editor.ui;

import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * How a searchable combo box shows its items and matches them to the search text. The functions run on the
 * JavaFX thread each time a cell is drawn or a letter is typed, so they must be fast.
 *
 * @param buttonText text of an item while the list is closed
 * @param popupText text of an item in the open list
 * @param tooltipText tooltip of an item; {@code null} or a blank text for none
 * @param matches returns whether an item matches the search text as typed. A blank text should match every
 *     item.
 */
record SearchableComboAdapter<T>(
    Function<T, String> buttonText,
    Function<T, String> popupText,
    Function<T, String> tooltipText,
    BiPredicate<T, String> matches
) {}
