package com.jvn.core.vn;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Calculates the expressions in scripts, such as the condition of a choice or the value given to a variable.
 * Example: {@code gold >= 10 && !(met_bob or name == "Eve")}.
 *
 * <p>Operators, from the weakest to the strongest binding:
 * <ol>
 * <li>{@code ||}, {@code or}</li>
 * <li>{@code &&}, {@code and}</li>
 * <li>{@code ==}, {@code !=}</li>
 * <li>{@code >}, {@code <}, {@code >=}, {@code <=}</li>
 * <li>{@code +}, {@code -}; with a text on either side, {@code +} joins texts</li>
 * <li>{@code *}, {@code /}, {@code %}</li>
 * <li>{@code !}, {@code not}, and {@code -} in front of a value</li>
 * </ol>
 *
 * <p>Values are numbers, {@code true} and {@code false}, texts in single or double quotes, and names of
 * variables. Names may contain dots and hyphens, so a subtraction of variables needs spaces: {@code a - b}, not
 * {@code a-b}. Words such as {@code and} may be written in any case; names of variables are case sensitive.
 *
 * <p>Values are converted where needed. In arithmetic, everything that isn't a number counts as 0. As a
 * condition, {@code null}, 0, an empty text and {@code "false"} are false, and everything else is true. The
 * right side of {@code and} and {@code or} isn't calculated if the left side already decides the result, so
 * {@code n != 0 && 10 / n > 2} is safe.
 */
public final class VnConditionEvaluator {
  /**
   * Marks a value that isn't known, because only the syntax is checked or the result doesn't depend on it.
   * Calculations with it give an unknown value again and never fail.
   */
  private enum UnknownValue {
    INSTANCE
  }

  private VnConditionEvaluator() {
  }

  /**
   * Calculates a condition.
   *
   * @param expression the condition
   * @param variables values by name; {@code null} means none. Variables that are missing count as {@code null},
   *     which is false.
   * @return whether the condition is met
   * @throws IllegalArgumentException if the expression is blank or malformed, or can't be calculated with these
   *     values. That is the case for a division by 0 and for {@code <}, {@code >}, {@code <=} or {@code >=}
   *     with a missing variable.
   */
  public static boolean evaluate(String expression, Map<String, ?> variables) {
    if (expression == null || expression.isBlank()) {
      throw new IllegalArgumentException("Condition expression is empty");
    }
    Parser parser = new Parser(expression, variables == null ? Map.of() : variables, false);
    return asBoolean(parser.parseExpression());
  }

  /**
   * Calculates an expression and returns its value as it is, such as a number or a text.
   *
   * @param expression the expression
   * @param variables values by name; {@code null} means none
   * @return the value; {@code null} if the expression is just a variable that is missing. Calculated numbers
   *     are {@link Double}s; whole numbers written in the expression are {@link Long}s.
   * @throws IllegalArgumentException if the expression is blank or malformed, or can't be calculated with these
   *     values, as for {@link #evaluate}
   */
  public static Object evaluateValue(String expression, Map<String, ?> variables) {
    if (expression == null || expression.isBlank()) {
      throw new IllegalArgumentException("Condition expression is empty");
    }
    Parser parser = new Parser(expression, variables == null ? Map.of() : variables, false);
    return parser.parseExpression();
  }

  /**
   * Checks the syntax of an expression without knowing its variables. The parser uses this to report errors
   * before the game runs. Problems that depend on the variables' values aren't found.
   *
   * @param expression the expression
   * @throws IllegalArgumentException if it is blank or malformed. The message names the column.
   */
  public static void validate(String expression) {
    if (expression == null || expression.isBlank()) {
      throw new IllegalArgumentException("Condition expression is empty");
    }
    Parser parser = new Parser(expression, Map.of(), true);
    parser.parseExpression();
  }

  /**
   * Converts a value for arithmetic. A text with a number counts as this number, and everything else that isn't
   * a number counts as 0.
   */
  private static double asNumber(Object value) {
    if (value == null) return 0.0;
    if (value == UnknownValue.INSTANCE) return 0.0;
    if (value instanceof Number n) return n.doubleValue();
    String s = String.valueOf(value).trim();
    if (s.isEmpty()) return 0.0;
    try {
      return Double.parseDouble(s);
    } catch (NumberFormatException ignored) {
      // reason: scripts may compare text with numbers; text that is not a number counts as 0
      return 0.0;
    }
  }

  /**
   * Converts a value to true or false. Numbers are true unless they are 0. A text is false if it is empty,
   * {@code false} in any case or a number equal to 0, and true otherwise.
   */
  private static boolean asBoolean(Object value) {
    if (value == null) return false;
    if (value == UnknownValue.INSTANCE) return false;
    if (value instanceof Boolean b) return b;
    if (value instanceof Number n) return Math.abs(n.doubleValue()) > 1e-12;
    String s = String.valueOf(value).trim();
    if (s.isEmpty()) return false;
    if ("true".equalsIgnoreCase(s)) return true;
    if ("false".equalsIgnoreCase(s)) return false;
    try {
      return Math.abs(Double.parseDouble(s)) > 1e-12;
    } catch (NumberFormatException ignored) {
      // reason: any other text that is not empty counts as true
      return true;
    }
  }

  /**
   * Compares two values for {@code ==}. Two numbers are compared with {@link Double#compare}, so 1 equals 1.0,
   * but 0.0 doesn't equal -0.0. Otherwise the values are compared as texts, so the number 1 also equals
   * {@code "1"}. {@code null} only equals {@code null}.
   */
  private static boolean equalsValue(Object left, Object right) {
    if (left == right) return true;
    if (left == UnknownValue.INSTANCE || right == UnknownValue.INSTANCE) return false;
    if (left == null || right == null) return false;
    if (left instanceof Number ln && right instanceof Number rn) {
      return Double.compare(ln.doubleValue(), rn.doubleValue()) == 0;
    }
    if (left instanceof Boolean lb && right instanceof Boolean rb) {
      return lb == rb;
    }
    return String.valueOf(left).equals(String.valueOf(right));
  }

  /**
   * Compares two values for {@code <} and similar operators. Two numbers are compared with
   * {@link Double#compare}, for which -0.0 is less than 0.0, and everything else as text, character by
   * character. Thus {@code "10"} is less than {@code 9} if one of them is a text.
   *
   * @return a negative number, 0 or a positive number, as in {@link Comparable}
   * @throws IllegalArgumentException if one of the values is {@code null}
   */
  private static int compareValue(Object left, Object right) {
    if (left instanceof Number ln && right instanceof Number rn) {
      return Double.compare(ln.doubleValue(), rn.doubleValue());
    }
    if (left == UnknownValue.INSTANCE || right == UnknownValue.INSTANCE) {
      throw new IllegalArgumentException("Cannot compare unresolved identifiers with relational operators");
    }
    if (left == null || right == null) {
      throw new IllegalArgumentException("Cannot compare null values with relational operators");
    }
    return String.valueOf(left).compareTo(String.valueOf(right));
  }

  /** The kinds of tokens. {@code END} is always the last one. */
  private enum TokenType {
    LPAREN, RPAREN,
    OP_EQ, OP_NE, OP_GT, OP_LT, OP_GE, OP_LE,
    OP_AND, OP_OR, OP_NOT,
    OP_ADD, OP_SUB, OP_MUL, OP_DIV, OP_MOD,
    NUMBER, STRING, BOOLEAN, IDENT,
    END
  }

  /** The smallest unit of an expression, such as an operator or a name. */
  private static final class Token {
    final TokenType type;
    final String text;
    final int offset;

    /**
     * Creates a token.
     *
     * @param text the token as written, without the quotes and escapes of a text
     * @param offset index of its first character in the expression, for error messages
     */
    Token(TokenType type, String text, int offset) {
      this.type = type;
      this.text = text;
      this.offset = offset;
    }
  }

  /** Splits an expression into tokens. */
  private static final class Lexer {
    private final String input;
    private int index = 0;

    /** Prepares a condition for splitting. {@code null} counts as an empty text. */
    Lexer(String input) {
      this.input = input == null ? "" : input;
    }

    /**
     * Returns all tokens, the last one being {@code END}.
     *
     * @throws IllegalArgumentException if there is a character that can't start a token, or a text isn't closed
     */
    List<Token> tokenize() {
      java.util.ArrayList<Token> tokens = new java.util.ArrayList<>();
      Token t;
      do {
        t = next(tokens.isEmpty() ? null : tokens.get(tokens.size() - 1));
        tokens.add(t);
      } while (t.type != TokenType.END);
      return tokens;
    }

    /**
     * Returns whether a token ends a value. A minus sign after it is a subtraction, and otherwise it is part of
     * a negative value.
     */
    private boolean isValueToken(Token prev) {
      if (prev == null) return false;
      return prev.type == TokenType.NUMBER || prev.type == TokenType.IDENT
          || prev.type == TokenType.STRING || prev.type == TokenType.BOOLEAN
          || prev.type == TokenType.RPAREN;
    }

    /**
     * Reads the next token. Operators with two characters are tried before those with one.
     *
     * @param prev the token before it, or {@code null} at the start
     */
    private Token next(Token prev) {
      skipWs();
      if (index >= input.length()) return new Token(TokenType.END, "", index);

      int start = index;
      char c = input.charAt(index);
      char n = index + 1 < input.length() ? input.charAt(index + 1) : '\0';

      if (c == '(') {
        index++;
        return new Token(TokenType.LPAREN, "(", start);
      }
      if (c == ')') {
        index++;
        return new Token(TokenType.RPAREN, ")", start);
      }
      if (c == '=' && n == '=') {
        index += 2;
        return new Token(TokenType.OP_EQ, "==", start);
      }
      if (c == '!' && n == '=') {
        index += 2;
        return new Token(TokenType.OP_NE, "!=", start);
      }
      if (c == '>' && n == '=') {
        index += 2;
        return new Token(TokenType.OP_GE, ">=", start);
      }
      if (c == '<' && n == '=') {
        index += 2;
        return new Token(TokenType.OP_LE, "<=", start);
      }
      if (c == '&' && n == '&') {
        index += 2;
        return new Token(TokenType.OP_AND, "&&", start);
      }
      if (c == '|' && n == '|') {
        index += 2;
        return new Token(TokenType.OP_OR, "||", start);
      }
      if (c == '!') {
        index++;
        return new Token(TokenType.OP_NOT, "!", start);
      }
      if (c == '>') {
        index++;
        return new Token(TokenType.OP_GT, ">", start);
      }
      if (c == '<') {
        index++;
        return new Token(TokenType.OP_LT, "<", start);
      }
      if (c == '+') {
        index++;
        return new Token(TokenType.OP_ADD, "+", start);
      }
      if (c == '*') {
        index++;
        return new Token(TokenType.OP_MUL, "*", start);
      }
      if (c == '/') {
        index++;
        return new Token(TokenType.OP_DIV, "/", start);
      }
      if (c == '%') {
        index++;
        return new Token(TokenType.OP_MOD, "%", start);
      }
      if (c == '"' || c == '\'') {
        return readString(c, start);
      }
      // '-': subtraction after a value token, negative literal otherwise
      if (c == '-') {
        if (isValueToken(prev)) {
          index++;
          return new Token(TokenType.OP_SUB, "-", start);
        }
        if (index + 1 < input.length() && Character.isDigit(input.charAt(index + 1))) {
          return readNumber(start);
        }
        index++;
        return new Token(TokenType.OP_SUB, "-", start);
      }
      if (Character.isDigit(c)) {
        return readNumber(start);
      }
      if (isIdentStart(c)) {
        return readWord(start);
      }
      throw error("Unexpected character '" + c + "'", start);
    }

    /**
     * Reads a text in quotes. A backslash takes the next character literally, except that {@code \n},
     * {@code \r} and {@code \t} stand for a line break, carriage return and tab.
     *
     * @param quote the quote that ends the text; the other kind may appear in it
     */
    private Token readString(char quote, int start) {
      index++; // opening quote
      StringBuilder out = new StringBuilder();
      boolean escaped = false;
      while (index < input.length()) {
        char c = input.charAt(index++);
        if (escaped) {
          switch (c) {
            case 'n' -> out.append('\n');
            case 'r' -> out.append('\r');
            case 't' -> out.append('\t');
            case '\\' -> out.append('\\');
            case '"' -> out.append('"');
            case '\'' -> out.append('\'');
            default -> out.append(c);
          }
          escaped = false;
          continue;
        }
        if (c == '\\') {
          escaped = true;
          continue;
        }
        if (c == quote) {
          return new Token(TokenType.STRING, out.toString(), start);
        }
        out.append(c);
      }
      throw error("Unterminated string literal", start);
    }

    /** Reads a number, optionally with a minus sign and decimals. Exponents aren't supported. */
    private Token readNumber(int start) {
      int i = index;
      if (input.charAt(i) == '-') i++;
      while (i < input.length() && Character.isDigit(input.charAt(i))) i++;
      if (i < input.length() && input.charAt(i) == '.') {
        i++;
        while (i < input.length() && Character.isDigit(input.charAt(i))) i++;
      }
      String text = input.substring(index, i);
      index = i;
      return new Token(TokenType.NUMBER, text, start);
    }

    /** Reads a name, or a word that stands for an operator, {@code true} or {@code false}. */
    private Token readWord(int start) {
      int i = index;
      while (i < input.length() && isIdentPart(input.charAt(i))) i++;
      String word = input.substring(index, i);
      index = i;

      if ("true".equalsIgnoreCase(word) || "false".equalsIgnoreCase(word)) {
        return new Token(TokenType.BOOLEAN, word, start);
      }
      if ("and".equalsIgnoreCase(word)) {
        return new Token(TokenType.OP_AND, word, start);
      }
      if ("or".equalsIgnoreCase(word)) {
        return new Token(TokenType.OP_OR, word, start);
      }
      if ("not".equalsIgnoreCase(word)) {
        return new Token(TokenType.OP_NOT, word, start);
      }
      return new Token(TokenType.IDENT, word, start);
    }

    /** Moves on to the next character that isn't whitespace, or to the end. */
    private void skipWs() {
      while (index < input.length() && Character.isWhitespace(input.charAt(index))) {
        index++;
      }
    }

    /** Returns whether a name can start with this character. */
    private boolean isIdentStart(char c) {
      return Character.isLetter(c) || c == '_' || c == '$';
    }

    /** Returns whether a name can continue with this character. */
    private boolean isIdentPart(char c) {
      return Character.isLetterOrDigit(c) || c == '_' || c == '$' || c == '.' || c == '-';
    }

    /** Creates an error that tells the column, counted from 1. */
    private IllegalArgumentException error(String message, int offset) {
      return new IllegalArgumentException(message + " at column " + (offset + 1));
    }
  }

  /**
   * Calculates the expression while it reads the tokens. There is one method for each level of operators; each
   * calls the method of the next stronger level for its operands.
   */
  private static final class Parser {
    private final String input;
    private final Map<String, ?> vars;
    private final boolean syntaxOnly;
    private final List<Token> tokens;
    private int cursor = 0;
    /** Above 0 while reading an operand that cannot change the result, so it must not be calculated. */
    private int skipped = 0;

    /**
     * Creates a parser and splits the input into tokens.
     *
     * @param vars values by name
     * @param syntaxOnly whether only the syntax is checked. All variables are unknown then.
     */
    Parser(String input, Map<String, ?> vars, boolean syntaxOnly) {
      this.input = input;
      this.vars = vars;
      this.syntaxOnly = syntaxOnly;
      this.tokens = new Lexer(input).tokenize();
    }

    /**
     * Reads the whole expression and returns its value.
     *
     * @throws IllegalArgumentException if it is malformed, or something is left after its end
     */
    Object parseExpression() {
      Object value = parseOr();
      Token end = peek();
      if (end.type != TokenType.END) {
        throw error("Unexpected token '" + end.text + "'", end);
      }
      return value;
    }

    /** Calculates {@code or}. If the left side is true, the right side is read but not calculated. */
    private Object parseOr() {
      Object left = parseAnd();
      while (match(TokenType.OP_OR)) {
        boolean known = asBoolean(left);
        if (known) skipped++;
        Object right = parseAnd();
        if (known) skipped--;
        left = known || asBoolean(right);
      }
      return left;
    }

    /**
     * Calculates {@code and}. If the left side is false, the right side is read but not calculated, except when
     * only the syntax is checked.
     */
    private Object parseAnd() {
      Object left = parseEquality();
      while (match(TokenType.OP_AND)) {
        boolean known = !syntaxOnly && !asBoolean(left);
        if (known) skipped++;
        Object right = parseEquality();
        if (known) skipped--;
        left = asBoolean(left) && asBoolean(right);
      }
      return left;
    }

    /** Calculates {@code ==} and {@code !=}. An unknown value differs from everything. */
    private Object parseEquality() {
      Object left = parseComparison();
      while (true) {
        if (match(TokenType.OP_EQ)) {
          Object right = parseComparison();
          if (isUnknown(left, right)) {
            left = false;
          } else {
            left = equalsValue(left, right);
          }
          continue;
        }
        if (match(TokenType.OP_NE)) {
          Object right = parseComparison();
          if (isUnknown(left, right)) {
            left = true;
          } else {
            left = !equalsValue(left, right);
          }
          continue;
        }
        return left;
      }
    }

    /** Calculates {@code <}, {@code >}, {@code <=} and {@code >=}. With an unknown value, the result is false. */
    private Object parseComparison() {
      Object left = parseAdditive();
      while (true) {
        if (match(TokenType.OP_GT)) {
          Object right = parseAdditive();
          if (isUnknown(left, right)) {
            left = false;
          } else {
            left = compareValue(left, right) > 0;
          }
          continue;
        }
        if (match(TokenType.OP_LT)) {
          Object right = parseAdditive();
          if (isUnknown(left, right)) {
            left = false;
          } else {
            left = compareValue(left, right) < 0;
          }
          continue;
        }
        if (match(TokenType.OP_GE)) {
          Object right = parseAdditive();
          if (isUnknown(left, right)) {
            left = false;
          } else {
            left = compareValue(left, right) >= 0;
          }
          continue;
        }
        if (match(TokenType.OP_LE)) {
          Object right = parseAdditive();
          if (isUnknown(left, right)) {
            left = false;
          } else {
            left = compareValue(left, right) <= 0;
          }
          continue;
        }
        return left;
      }
    }

    /** Calculates {@code +} and {@code -}. If one side is a text, {@code +} joins both as text. */
    private Object parseAdditive() {
      Object left = parseMultiplicative();
      while (true) {
        if (match(TokenType.OP_ADD)) {
          Object right = parseMultiplicative();
          if (isUnknown(left, right)) {
            left = UnknownValue.INSTANCE;
          } else if (left instanceof String || right instanceof String) {
            left = String.valueOf(left) + String.valueOf(right);
          } else {
            left = asNumber(left) + asNumber(right);
          }
          continue;
        }
        if (match(TokenType.OP_SUB)) {
          Object right = parseMultiplicative();
          left = isUnknown(left, right) ? UnknownValue.INSTANCE : (Object) (asNumber(left) - asNumber(right));
          continue;
        }
        return left;
      }
    }

    /**
     * Calculates {@code *}, {@code /} and {@code %}. The divisor isn't checked in parts of the expression that
     * don't count for the result.
     */
    private Object parseMultiplicative() {
      Object left = parseUnary();
      while (true) {
        if (match(TokenType.OP_MUL)) {
          Object right = parseUnary();
          left = isUnknown(left, right) ? UnknownValue.INSTANCE : (Object) (asNumber(left) * asNumber(right));
          continue;
        }
        if (match(TokenType.OP_DIV)) {
          Object right = parseUnary();
          if (skipped > 0 || isUnknown(left, right)) {
            left = UnknownValue.INSTANCE;
            continue;
          }
          double divisor = asNumber(right);
          if (Math.abs(divisor) < 1e-15) {
            throw new IllegalArgumentException("Division by zero");
          }
          left = asNumber(left) / divisor;
          continue;
        }
        if (match(TokenType.OP_MOD)) {
          Object right = parseUnary();
          if (skipped > 0 || isUnknown(left, right)) {
            left = UnknownValue.INSTANCE;
            continue;
          }
          double divisor = asNumber(right);
          if (Math.abs(divisor) < 1e-15) {
            throw new IllegalArgumentException("Modulo by zero");
          }
          left = asNumber(left) % divisor;
          continue;
        }
        return left;
      }
    }

    /** Calculates {@code not} and a minus sign in front of a value that isn't a plain number. */
    private Object parseUnary() {
      if (match(TokenType.OP_NOT)) {
        return !asBoolean(parseUnary());
      }
      if (match(TokenType.OP_SUB)) {
        Object value = parseUnary();
        return value == UnknownValue.INSTANCE ? value : (Object) (-asNumber(value));
      }
      return parsePrimary();
    }

    /**
     * Reads a single value or an expression in parentheses. A variable that is missing gives {@code null}, or
     * an unknown value if only the syntax is checked.
     */
    private Object parsePrimary() {
      Token t = peek();
      switch (t.type) {
        case NUMBER:
          consume();
          try {
            return t.text.contains(".") ? Double.parseDouble(t.text) : Long.parseLong(t.text);
          } catch (NumberFormatException ex) {
            throw error("Invalid number '" + t.text + "'", t);
          }
        case STRING:
          consume();
          return t.text;
        case BOOLEAN:
          consume();
          return Boolean.parseBoolean(t.text.toLowerCase(Locale.ROOT));
        case IDENT:
          consume();
          if (skipped > 0) return UnknownValue.INSTANCE;
          if (vars.containsKey(t.text)) return vars.get(t.text);
          return syntaxOnly ? UnknownValue.INSTANCE : null;
        case LPAREN:
          consume();
          Object value = parseOr();
          Token close = peek();
          if (close.type != TokenType.RPAREN) {
            throw error("Expected ')'", close);
          }
          consume();
          return value;
        default:
          throw error("Unexpected token '" + t.text + "'", t);
      }
    }

    /** Returns whether at least one of two values is unknown. */
    private static boolean isUnknown(Object left, Object right) {
      return left == UnknownValue.INSTANCE || right == UnknownValue.INSTANCE;
    }

    /** Returns the next token without going past it. */
    private Token peek() {
      if (cursor < 0 || cursor >= tokens.size()) return new Token(TokenType.END, "", input.length());
      return tokens.get(cursor);
    }

    private void consume() {
      if (cursor < tokens.size()) cursor++;
    }

    /**
     * Goes past the next token if it has the given type.
     *
     * @return whether it had
     */
    private boolean match(TokenType type) {
      Token t = peek();
      if (t.type != type) return false;
      consume();
      return true;
    }

    /** Creates an error that tells the column of a token, counted from 1. */
    private IllegalArgumentException error(String message, Token token) {
      int col = (token == null ? input.length() : token.offset) + 1;
      return new IllegalArgumentException(message + " at column " + col);
    }
  }
}
