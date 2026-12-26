package com.jvn.scripting.jes;

/**
 * The kinds of token in a JES script. Keywords are {@link #IDENT} tokens, and a number's leading minus sign
 * is part of its {@link #NUMBER} token.
 */
public enum JesTokenType {
  EOF,
  IDENT,
  STRING,
  NUMBER,
  LBRACE, RBRACE,
  COLON, COMMA,
  LPAREN, RPAREN,
}
