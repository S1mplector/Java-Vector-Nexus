package com.jvn.core.scene2d;

/** Where lines may be broken: nowhere, between words or between any characters. */
public enum TextWrapMode {
  /** Lines end only at line breaks in the text. */
  NONE,
  /** Lines are broken where the language allows it. A word that is wider than a line is broken anyway. */
  WORD,
  /** Lines are broken between any two characters. */
  CHARACTER
}
