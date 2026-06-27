package lox;

public class RPNPrinter implements Expr.Visitor<String> {
  String print(Expr expr) {
    return expr.accept(this);
  }

  @Override
  public String visitTernaryExpr(Expr.Ternary expr) {
    return reversePolishNotation("?:", expr.condition, expr.thenExpr, expr.elseExpr);
  }

  @Override
  public String visitBinaryExpr(Expr.Binary expr) {
    return reversePolishNotation(expr.operator.lexeme, expr.left, expr.right);
  }

  @Override
  public String visitUnaryExpr(Expr.Unary expr) {
    // Unary operators in RPN still go after the operand
    return reversePolishNotation(expr.operator.lexeme, expr.right);
  }

  @Override
  public String visitGroupingExpr(Expr.Grouping expr) {
    // Groupings don't exist in RPN (the order implies the grouping),
    // so we just pass the inner expression along.
    return expr.expression.accept(this);
  }

  @Override
  public String visitLiteralExpr(Expr.Literal expr) {
    if (expr.value == null)
      return "nil";
    return expr.value.toString();
  }

  private String reversePolishNotation(String operator, Expr... exprs) {
    StringBuilder builder = new StringBuilder();

    for (int i = 0; i < exprs.length; i++) {
      builder.append(exprs[i].accept(this));

      // Ensure spaces between operands
      if (i < exprs.length - 1) {
        builder.append(" ");
      }
    }

    // Check if operator is not empty correctly in Java
    if (!operator.isEmpty()) {
      builder.append(" ");
      builder.append(operator);
    }

    return builder.toString();
  }

  public static void main(String[] args) {
    // -123 * 45.67
    Expr expr1 = new Expr.Binary(
        new Expr.Unary(
            new Token(TokenType.MINUS, "-", null, 1),
            new Expr.Literal(123)),
        new Token(TokenType.STAR, "*", null, 1),
        new Expr.Grouping(
            new Expr.Literal(45.67)));

    // (1 + 2) * ( 4 - 3 )
    Expr expr2 = new Expr.Binary(
        new Expr.Grouping(
            new Expr.Binary(new Expr.Literal(1), new Token(TokenType.AND, "+", null, 1), new Expr.Literal(2))),
        new Token(TokenType.STAR, "*", null, 1), new Expr.Grouping(
            new Expr.Binary(new Expr.Literal(4), new Token(TokenType.MINUS, "-", null, 1), new Expr.Literal(3))));

    System.out.println(new RPNPrinter().print(expr1));
    System.out.println(new RPNPrinter().print(expr2));

  }
}
