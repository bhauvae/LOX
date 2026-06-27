package lox;

public class AstPrinter implements Expr.Visitor<String> {

  /*
   * expr is Expr, but might actually be a Binary, Unary, etc
   * expr.accept(this) calls the corresponding overridden accept based on runtime
   * type
   * Suppose expr is a Binary. Then Binary.accept calls:
   * visitor.visitBinaryExpr(this);
   * Since this visitor is an AstPrinter, visitBinaryExpr in AstPrinter runs.
   */
  String print(Expr expr) {
    return expr.accept(this);
  }

  @Override
  public String visitTernaryExpr(Expr.Ternary expr) {
    return parenthesize("?:", expr.condition, expr.thenExpr, expr.elseExpr);
  }

  @Override
  public String visitBinaryExpr(Expr.Binary expr) {
    return parenthesize(expr.operator.lexeme, expr.left, expr.right);
  }

  @Override
  public String visitGroupingExpr(Expr.Grouping expr) {
    return parenthesize("group", expr.expression);
  }

  @Override
  public String visitLiteralExpr(Expr.Literal expr) {
    if (expr.value == null)
      return "nil";
    return expr.value.toString();
  }

  @Override
  public String visitUnaryExpr(Expr.Unary expr) {
    return parenthesize(expr.operator.lexeme, expr.right);
  }

  /*
   * This is where the recursion happens:
   * For each child Expr expr, it calls expr.accept(this) again.
   * That again triggers the whole visitor dispatch chain for that child node.
   * So AstPrinter walks the entire AST and builds a string in prefix notation
   * like: ( - ( * 123 45 ) 67 ) style.
   * So the whole tree traversal is driven by accept calls, and the behavior is
   * entirely defined by the visitor implementation (AstPrinter).
   */
  private String parenthesize(String name, Expr... exprs) {
    StringBuilder builder = new StringBuilder();

    builder.append("(").append(name);
    for (Expr expr : exprs) {
      builder.append(" ");
      builder.append(expr.accept(this));
    }
    builder.append(")");

    return builder.toString();

  }

}
