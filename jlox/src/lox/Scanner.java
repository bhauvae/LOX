package lox;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Imports all TokenType enum constants statically so we can write
// LEFT_PAREN instead of TokenType.LEFT_PAREN.
import static lox.TokenType.*;

class Scanner {
  // Holds the complete source code being scanned.
  private final String source;

  // resizable array list of Token objects, store every token produced during
  // scanning
  private final List<Token> tokens = new ArrayList<>();

  // creating a keyword map to convert reserved keywords to their token type
  private static final Map<String, TokenType> keywords;
  static {
    keywords = new HashMap<>();

    keywords.put("and", AND);
    keywords.put("class", CLASS);
    keywords.put("else", ELSE);
    keywords.put("false", FALSE);
    keywords.put("for", FOR);
    keywords.put("fun", FUN);
    keywords.put("if", IF);
    keywords.put("nil", NIL);
    keywords.put("or", OR);
    keywords.put("print", PRINT);
    keywords.put("return", RETURN);
    keywords.put("super", SUPER);
    keywords.put("this", THIS);
    keywords.put("true", TRUE);
    keywords.put("var", VAR);
    keywords.put("while", WHILE);
    keywords.put("break", BREAK);
  }

  // index where the current lexeme begins
  private int start = 0;
  // current character being examined
  private int current = 0;
  // line number for error reporting
  private int line = 1;

  // Scanner class constructor
  // Store the input source code inside this Scanner object.
  Scanner(String source) {
    this.source = source;
  }

  // scan the source code and return a list of tokens
  List<Token> scanTokens() {
    // Continue scanning until we reach the end of the source
    while (!isAtEnd()) {

      // We are the begining of the next lexeme
      start = current;

      // Scan exactly one token starting at 'current'.
      scanToken();
    }

    // append special EOF token at the end of the file so that the parser know when
    // to stop
    tokens.add(new Token(EOF, "", null, line));
    return tokens;
  }

  private void scanToken() {
    // consume the next character and store it in c
    char c = advance();

    // assign tokens based on the character encountered
    switch (c) {
      case '(':
        addToken(LEFT_PAREN);
        break;
      case ')':
        addToken(RIGHT_PAREN);
        break;
      case '{':
        addToken(LEFT_BRACE);
        break;
      case '}':
        addToken(RIGHT_BRACE);
        break;
      case ',':
        addToken(COMMA);
        break;
      case '.':
        addToken(DOT);
        break;
      case '-':
        addToken(MINUS);
        break;
      case '+':
        addToken(PLUS);
        break;
      case ';':
        addToken(SEMICOLON);
        break;
      case '*':
        addToken(STAR);
        break;
      case '?':
        addToken(QUESTION);
        break;
      case ':':
        addToken(COLON);
        break;

      // for 2 character tokens match the next character to produce the correct token
      case '!':
        addToken(match('=') ? BANG_EQUAL : BANG);
        break;
      case '=':
        addToken(match('=') ? EQUAL_EQUAL : EQUAL);
        break;
      case '<':
        addToken(match('=') ? LESS_EQUAL : LESS);
        break;
      case '>':
        addToken(match('=') ? GREATER_EQUAL : GREATER);
        break;

      case '/':
        if (match('/')) {
          // a comment goes until the end of the line
          // keep peeking to the next character until you encounter the end of line or
          // file and consume them, without actually creating any tokens
          while (peek() != '\n' && !isAtEnd())
            advance();
        }

        // Comment Block
        else if (match('*')) {
          while (!isAtEnd()) {
            if (peek() == '\n')
              line++;
            if (peek() != '*' && peekNext() != '/') {
              advance(); // consume *
              advance(); // consume /
              break;
            }
            advance(); // consume the current character
          }
          if (isAtEnd())
            Lox.error(line, "Unterminated block comment");
        }

        // if not a comment add the SLASH token
        else {
          addToken(SLASH);
        }
        break;

      case ' ':
      case '\r':
      case '\t':
        // ignore whitespaces
        break;

      // increment line number at the end of each line
      case '\n':
        line++;
        break;

      case '"':
        string();
        break;

      default:
        // if its a number literal
        if (isDigit(c)) {
          number();
        }
        // if its an identifier
        else if (isAlpha(c)) {
          indentifier();
        } else {
          Lox.error(line, "Unexpected character.");
        }
    }
  }

  // chech to see if we are at the end of the source file
  // True when current has moved past the last character
  private boolean isAtEnd() {
    return current >= source.length();
  }

  // return the current char and advance to the next one
  private char advance() {
    char c = source.charAt(current);
    current++;
    return c;
  }

  // add tokens to the list
  private void addToken(TokenType type, Object literal) {

    // extract the exact characters that makew up the lexeme
    String text = source.substring(start, current);

    // create and store the token
    tokens.add(new Token(type, text, literal, line));
  }

  // Convenience overload for tokens that don't carry literal values
  private void addToken(TokenType type) {
    addToken(type, null);
  }

  // to match with the expected char for specific tokens
  private boolean match(char expected) {

    // next char wasnt what we expected
    if (isAtEnd())
      return false;

    // next char wasnt what we expected
    if (source.charAt(current) != expected)
      return false;

    // if all tests pass, consume the next character
    current++;
    return true;
  }

  // Look at the next character without consuming it
  private char peek() {
    if (isAtEnd())
      return '\0';

    return source.charAt(current);
  }

  // called when you first encounter a " char
  private void string() {

    // keep peeking ahead until you encounter the closing " character
    // and keep consuming the char to skip over string contents
    while (peek() != '"' && !isAtEnd()) {
      // has support for multi-line strings, if you encounter a new line in a string
      // increment line num
      if (peek() == '\n')
        line++;
      advance();
    }

    if (isAtEnd()) {
      Lox.error(line, "Unterminated string");
      return;
    }

    // Consume the closing quote
    advance();

    // Trim the surrounding quotes
    String value = source.substring(start + 1, current - 1);
    addToken(STRING, value);
  }

  // Returns true if c is between '0' and '9'
  private boolean isDigit(char c) {
    return c >= '0' && c <= '9';
  }

  private void number() {
    // keep peeking the next char and keep consuming, ie advancing
    while (isDigit(peek()))
      advance();

    // Look for a fractional part, and a digit after the decimal
    // 123. is illegal
    if (peek() == '.' && isDigit(peekNext())) {
      // Consume "."
      advance();

      while (isDigit(peek()))
        advance();
    }

    // all numerical values are stored as java double
    addToken(NUMBER, Double.parseDouble(source.substring(start, current)));
  }

  // another peek helper, to peek another char ahead without consuming it
  // the methods only allow to peek atmost 2 char ahead
  private char peekNext() {
    if (current + 1 >= source.length())
      return '\0';

    return source.charAt(current + 1);
  }

  // consume letters, digits and underscore to produce the identifier
  private void indentifier() {

    // peek a character ahead if its good, consume it
    while (isAlphaNumeric(peek()))
      advance();

    // perform a match to either store an reserved keyword token
    String text = source.substring(start, current);
    TokenType type = keywords.get(text);

    // if no match, its an identifier, ie user defined name
    if (type == null)
      type = IDENTIFIER;

    addToken(type);
  }

  // // Valid first character of an identifier:
  // lowercase letter, uppercase letter, or underscore.
  private boolean isAlpha(char c) {
    return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c == '_');
  }

  // Valid subsequent character of an identifier:
  // letter, underscore, or digit.
  private boolean isAlphaNumeric(char c) {
    return isAlpha(c) || isDigit(c);
  }
}
