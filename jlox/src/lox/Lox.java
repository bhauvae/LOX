package lox;

/*
package: declares the folder namespace for the class
import the buffered reader package
IOException package: exceptions that might occur during input output operation
InputStreamReader: converts raw byte input from System.in into character input
Charset: import character encodings
Files: utility method for working with files
Paths: utility methods for working with Paths
*/

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

public class Lox {

  private static final Interpreter interpreter = new Interpreter();

  // global flag to remember if an error has occurred in the pipeline and not
  // performs steps after scanning
  static boolean hadError = false;
  static boolean hadRuntimeError = false;
  static boolean REPLMode = false;

  // The method signature includes throws IOException, which is a Java-specific
  // concept for "checked exceptions". Unlike Python or C, Java requires you to
  // explicitly declare if a method might trigger certain errors (like a missing
  // output directory) so the compiler can force the caller to handle them. If the
  // error occurs, it is handed off to the Java Virtual Machine to abort the
  // process since it is not wrapped in a try-catch block.
  public static void main(String args[]) throws IOException {
    // run jlox from terminal, if the argument len is greater then 1, wrong usage
    // if arg length is 1, ie run the file provided
    // if no argument run REPL
    if (args.length > 1) {
      System.out.println("Usage: jlox [script]");
      System.exit(64);
    }
    // if valid args, run the file or run as REPL
    else if (args.length == 1) {
      runFile(args[0]);
    } else {
      runPrompt();
    }
  }

  private static void runFile(String path) throws IOException {
    // read the file as arrays of bytes
    byte[] bytes = Files.readAllBytes(Paths.get(path));
    // convert the array of bytes into a string using the system default Charset
    // encoding and then run
    run(new String(bytes, Charset.defaultCharset()));

    // Indiacte an error in the exit code
    if (hadError)
      System.exit(65);

    if (hadRuntimeError)
      System.exit(70);
  }

  private static void runPrompt() throws IOException {
    // cathes keyboard inputs through System.in, then converts the bytes to
    // charaters through InputStreamReader
    // and wraps the input stream for line by line reading with buffered reader
    InputStreamReader input = new InputStreamReader(System.in);
    BufferedReader reader = new BufferedReader(input);

    while (true) {
      System.out.print("> ");
      String line = reader.readLine();
      if (line == null)
        break;

      Scanner scanner = new Scanner(line);
      List<Token> tokens = scanner.scanTokens();
      Parser parser = new Parser(tokens);
      List<Stmt> statements = parser.parse();
      for (Stmt statement : statements) {
        interpreter.executeRepl(statement);
      }

      // Indiacte an error in the exit code
      if (hadError)
        System.exit(65);
    }
  }

  // recieve the source file or line, then generate a list of tokens, from the
  // class Token
  private static void run(String source) {
    Scanner scanner = new Scanner(source);
    List<Token> tokens = scanner.scanTokens();
    Parser parser = new Parser(tokens);
    List<Stmt> statements = parser.parse();

    // Stop if there was a syntax error
    if (hadError)
      return;

    // the expression is a AST: ultimately builds a tree of Expr nodes (Expr.Binary,
    // Expr.Unary, Expr.Literal, Expr.Grouping) and returns the root Expr.
    // ie: “Expr objects nested within Expr objects”.
    // The tree shape encodes precedence and associativity.
    // to visualise, see how the AST printer prints the output

    interpreter.interpret(statements);

  }

  static void error(int line, String message) {
    report(line, "", message);
  }

  private static void report(int line, String where, String message) {
    System.err.println("[line " + line + "] Error" + where + ": " + message);
    hadError = true;

  }

  static void error(Token token, String message) {
    if (token.type == TokenType.EOF) {
      report(token.line, " at end", message);
    } else {
      report(token.line, " at '" + token.lexeme + "'", message);
    }
  }

  static void runtimeError(RuntimeError error) {
    System.err.println(error.getMessage() + "\n[line " + error.token.line + "]");
    hadRuntimeError = true;
  }
}
