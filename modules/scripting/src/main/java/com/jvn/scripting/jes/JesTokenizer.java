package com.jvn.scripting.jes;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Splits JES source code into tokens. White space, {@code //} comments and the byte order mark that some text
 * editors put at the start of a file are dropped. An instance reads its source once.
 */
public class JesTokenizer {
  private final String src;
  private final int n;
  private int i = 0;
  private int line = 1;
  private int col = 1;

  /** Creates a tokenizer for source code. {@code null} is treated as an empty script. */
  public JesTokenizer(String src) {
    String text = src == null ? "" : src;
    this.src = text.startsWith("\uFEFF") ? text.substring(1) : text;
    this.n = this.src.length();
  }

  /**
   * Reads a UTF-8 script to its end, closes the stream and returns its tokens.
   *
   * @throws JesParseException if the script has an unexpected character or an unterminated string
   */
  public static List<JesToken> tokenize(InputStream in) throws IOException {
    try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
      StringBuilder sb = new StringBuilder();
      String s;
      while ((s = br.readLine()) != null) sb.append(s).append('\n');
      return new JesTokenizer(sb.toString()).tokenize();
    }
  }

  /**
   * Returns the tokens of the source, always ending with an {@link JesTokenType#EOF} token.
   *
   * @throws JesParseException if the source has an unexpected character or an unterminated string
   */
  public List<JesToken> tokenize() {
    List<JesToken> out = new ArrayList<>();
    while (true) {
      skipWs();
      if (i >= n) { out.add(tok(JesTokenType.EOF, "")); break; }
      char c = src.charAt(i);
      if (Character.isLetter(c) || c == '_' ) {
        out.add(ident());
      } else if (Character.isDigit(c) || (c == '-' && i + 1 < n && Character.isDigit(src.charAt(i+1)))) {
        out.add(number());
      } else if (c == '"') {
        out.add(string());
      } else {
        // Capture position BEFORE step() so the token records the char's actual column.
        int tokLine = line;
        int tokCol = col;
        switch (c) {
          case '{': out.add(new JesToken(JesTokenType.LBRACE, "{", tokLine, tokCol)); step(); break;
          case '}': out.add(new JesToken(JesTokenType.RBRACE, "}", tokLine, tokCol)); step(); break;
          case ':': out.add(new JesToken(JesTokenType.COLON, ":", tokLine, tokCol)); step(); break;
          case ',': out.add(new JesToken(JesTokenType.COMMA, ",", tokLine, tokCol)); step(); break;
          case '(': out.add(new JesToken(JesTokenType.LPAREN, "(", tokLine, tokCol)); step(); break;
          case ')': out.add(new JesToken(JesTokenType.RPAREN, ")", tokLine, tokCol)); step(); break;
          default:
            throw new JesParseException("Unexpected character '" + c + "'", tokLine, tokCol);
        }
      }
    }
    return out;
  }

  /** Reads a name or keyword: letters, digits, underscores, dots and minus signs. */
  private JesToken ident() {
    int start = i;
    int startCol = col;
    while (i < n && (Character.isLetterOrDigit(src.charAt(i))
        || src.charAt(i) == '_'
        || src.charAt(i) == '.'
        || src.charAt(i) == '-')) step();
    String lex = src.substring(start, i);
    return new JesToken(JesTokenType.IDENT, lex, line, startCol);
  }

  /** Reads a number, with its minus sign if it has one. */
  private JesToken number() {
    int start = i; int startCol = col;
    if (src.charAt(i) == '-') step();
    while (i < n && Character.isDigit(src.charAt(i))) step();
    if (i < n && src.charAt(i)=='.') { step(); while (i < n && Character.isDigit(src.charAt(i))) step(); }
    return new JesToken(JesTokenType.NUMBER, src.substring(start, i), line, startCol);
  }

  /**
   * Reads a text in double quotes. {@code \n}, {@code \t}, {@code \r}, {@code \"} and {@code \\} have their
   * usual meaning, and any other character after a backslash is kept as it is. The text can continue on the
   * next line.
   *
   * @throws JesParseException if the closing quote is missing
   */
  private JesToken string() {
    int startLine = line;
    int startCol = col;
    step(); // skip opening quote (advances col)
    StringBuilder sb = new StringBuilder();
    while (i < n && src.charAt(i) != '"') {
      char c = src.charAt(i++);
      if (c == '\n') { line++; col = 1; }
      else { col++; }
      if (c == '\\' && i < n) {
        char nx = src.charAt(i++);
        if (nx == '\n') { line++; col = 1; }
        else { col++; }
        switch (nx) {
          case 'n': sb.append('\n'); break;
          case 't': sb.append('\t'); break;
          case 'r': sb.append('\r'); break;
          case '"': sb.append('"'); break;
          case '\\': sb.append('\\'); break;
          default: sb.append(nx); break;
        }
      } else {
        sb.append(c);
      }
    }
    if (i < n && src.charAt(i) == '"') {
      step();
      return new JesToken(JesTokenType.STRING, sb.toString(), startLine, startCol);
    }
    throw new JesParseException("Unterminated string literal", startLine, startCol);
  }

  /** Moves past blanks and line breaks. */
  private void skipWs() {
    while (i < n) {
      char c = src.charAt(i);
      if (c == '\n') { i++; line++; col = 1; }
      else if (Character.isWhitespace(c)) { i++; col++; }
      else if (c=='/' && i+1<n && src.charAt(i+1)=='/') { while (i<n && src.charAt(i)!='\n') { i++; } }
      else break;
    }
  }

  /** Creates a token that starts at this place. */
  private JesToken tok(JesTokenType t, String lex) { return new JesToken(t, lex, line, col); }
  /** Moves one character on and keeps count of the line and column. */
  private void step() { i++; col++; }
}
