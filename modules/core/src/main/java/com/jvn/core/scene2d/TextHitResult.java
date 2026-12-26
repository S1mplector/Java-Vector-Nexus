package com.jvn.core.scene2d;

/**
 * The character found at a point of a text layout.
 *
 * @param characterIndex index in the whole text of the nearest caret position
 * @param lineIndex index of the line
 * @param trailing whether the point lies to the right of that caret position
 */
public record TextHitResult(int characterIndex, int lineIndex, boolean trailing) {}
