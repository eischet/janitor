// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.compiler;

import com.eischet.janitor.api.JanitorEnvironment;
import com.eischet.janitor.api.scopes.Location;
import com.eischet.janitor.api.scopes.NameDoc;
import com.eischet.janitor.api.scopes.ScriptSource;
import com.eischet.janitor.api.types.BuiltinTypes;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.builtin.JBool;
import com.eischet.janitor.api.types.builtin.JDate;
import com.eischet.janitor.api.types.builtin.JDateTime;
import com.eischet.janitor.api.types.builtin.JString;
import com.eischet.janitor.compiler.ast.Ast;
import com.eischet.janitor.compiler.ast.AstNode;
import com.eischet.janitor.compiler.ast.expression.Expression;
import com.eischet.janitor.compiler.ast.expression.ArgumentList;
import com.eischet.janitor.compiler.ast.expression.Identifier;
import com.eischet.janitor.compiler.ast.expression.binary.*;
import com.eischet.janitor.compiler.ast.expression.literal.*;
import com.eischet.janitor.compiler.ast.expression.ternary.IfThenElse;
import com.eischet.janitor.compiler.ast.expression.ternary.TernaryOperation;
import com.eischet.janitor.compiler.ast.expression.unary.LogicalNot;
import com.eischet.janitor.compiler.ast.expression.unary.Negation;
import com.eischet.janitor.compiler.ast.expression.unary.UnaryPlus;
import com.eischet.janitor.compiler.ast.function.ScriptFunction;
import com.eischet.janitor.compiler.ast.statement.*;
import com.eischet.janitor.compiler.ast.statement.assignment.*;
import com.eischet.janitor.compiler.ast.statement.controlflow.*;
import com.eischet.janitor.compiler.ast.statement.specops.PostfixDecrement;
import com.eischet.janitor.compiler.ast.statement.specops.PostfixIncrement;
import com.eischet.janitor.compiler.ast.statement.specops.PrefixDecrement;
import com.eischet.janitor.compiler.ast.statement.specops.PrefixIncrement;
import com.eischet.janitor.lang.JanitorBaseVisitor;
import org.antlr.v4.runtime.ParserRuleContext;
import com.eischet.janitor.lang.JanitorLexer;
import com.eischet.janitor.lang.JanitorParser;
import com.eischet.janitor.logging.JanitorLogger;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.misc.Interval;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.DateTimeException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.TreeMap;
import java.util.Map;
import java.util.Set;

import static com.eischet.janitor.api.util.ObjectUtilities.simpleClassNameOf;

/**
 * Compiler for the Janitor language.
 * This gets called by ANTLR4 to build the AST from the parse tree.
 */
public class JanitorAntlrCompiler extends JanitorBaseVisitor<Ast> implements JanitorCompiler {

    private static final JanitorLogger log = JanitorLogger.getLogger(JanitorAntlrCompiler.class);

    public static final String INDEXED_GET_METHOD = "__get__";
    private static final BooleanLiteral LITERAL_TRUE = new BooleanLiteral(Location.builtin(), JBool.TRUE);
    private static final BooleanLiteral LITERAL_FALSE = new BooleanLiteral(Location.builtin(), JBool.FALSE);
    private final ScriptSource module;
    private final boolean verbose;
    private final String source;
    private final JanitorEnvironment env;
    private final BuiltinTypes builtinTypes;
    private @Nullable DocComments docComments;
    private final TreeMap<Integer, Location> statementLocations = new TreeMap<>(); // the first statement of every line


    public JanitorAntlrCompiler(final JanitorEnvironment env, final ScriptSource module, final boolean verbose, final String source) {
        this.env = env;
        this.module = module;
        this.verbose = verbose;
        this.source = source;
        this.builtinTypes = env.getBuiltinTypes();
    }

    /**
     * Visits a node and attaches its location to compiler errors that do not know where they are, so that tools can show
     * them at the right place (see {@link com.eischet.janitor.api.RunnableScript#getDiagnostics()}). The innermost node
     * wins, because it sees the error first. Invalid literals (IllegalArgumentException) become compiler errors.
     */
    @Override
    public Ast visit(final ParseTree tree) {
        try {
            return super.visit(tree);
        } catch (CompilerError e) {
            throw tree instanceof ParserRuleContext ctx ? e.locatedAt(location(ctx.start, ctx.stop)) : e;
        } catch (IllegalArgumentException e) {
            final CompilerError error = new CompilerError(e.getMessage(), e);
            throw tree instanceof ParserRuleContext ctx ? error.locatedAt(location(ctx.start, ctx.stop)) : error;
        }
    }

    /**
     * Converts the text of a string literal from the source code into a string value, processing escape sequences.
     * @param env the environment
     * @param literal the literal's text, without the quotes
     * @return the string value
     */
    public static JString parseLiteral(final JanitorEnvironment env, final @NotNull String literal) {
        return env.getBuiltinTypes().string(env.getBuiltinTypes().intern(unescapeJava(literal)));
    }

    /**
     * Processes the escape sequences that the grammar allows in string literals (fragment EscapeSequence in Janitor.g4):
     * backslash followed by one of {@code b t n f r " ' \ /}, octal escapes up to {@code \377}, and unicode escapes, i.e. a
     * backslash, one or more {@code u} and four hex digits, as in Java and JSON.
     * <p>
     * This is a single pass on purpose: the unicode escape of the backslash (code 5C) yields a backslash character and does
     * not start a new escape sequence. {@code String.translateEscapes()}, used before, does not know unicode escapes at all.
     * </p>
     * @param literal the text to process
     * @return the text with the escape sequences replaced
     * @throws IllegalArgumentException if the text contains an invalid escape sequence
     */
    public static String unescapeJava(final String literal) {
        if (literal.indexOf('\\') < 0) {
            return literal;
        }
        final StringBuilder out = new StringBuilder(literal.length());
        final int length = literal.length();
        int i = 0;
        while (i < length) {
            final char ch = literal.charAt(i++);
            if (ch != '\\') {
                out.append(ch);
                continue;
            }
            if (i >= length) {
                throw new IllegalArgumentException("invalid escape sequence at the end of: " + literal);
            }
            final char next = literal.charAt(i++);
            switch (next) {
                case 'b' -> out.append('\b');
                case 't' -> out.append('\t');
                case 'n' -> out.append('\n');
                case 'f' -> out.append('\f');
                case 'r' -> out.append('\r');
                case '"' -> out.append('"');
                case '\'' -> out.append('\'');
                case '\\' -> out.append('\\');
                case '/' -> out.append('/'); // allowed in JSON, so every JSON text is a valid literal
                case 'u' -> {
                    while (i < length && literal.charAt(i) == 'u') {
                        i++; // like Java, allow any number of u's
                    }
                    if (i + 4 > length) {
                        throw new IllegalArgumentException("invalid unicode escape in: " + literal);
                    }
                    try {
                        out.append((char) Integer.parseInt(literal.substring(i, i + 4), 16));
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("invalid unicode escape in: " + literal, e);
                    }
                    i += 4;
                }
                default -> {
                    if (next < '0' || next > '7') {
                        throw new IllegalArgumentException("invalid escape sequence \\" + next + " in: " + literal);
                    }
                    // octal: up to three digits, the first of three at most 3, i.e. \0 to \377
                    int value = next - '0';
                    final int maxDigits = next <= '3' ? 3 : 2;
                    for (int digits = 1; digits < maxDigits && i < length && literal.charAt(i) >= '0' && literal.charAt(i) <= '7'; digits++) {
                        value = value * 8 + (literal.charAt(i++) - '0');
                    }
                    out.append((char) value);
                }
            }
        }
        return out.toString();
    }

    @Override
    public Script visitScript(final JanitorParser.ScriptContext ctx) {
        if (verbose) log.info("visitScript");
        final List<Statement> topLevelStatements = new ArrayList<>(ctx.topLevelStatement().size());
        for (final JanitorParser.TopLevelStatementContext topLevelStatementContext : ctx.topLevelStatement()) {
            final Ast construct = visit(topLevelStatementContext);
            if (construct == null) {
                log.warn("null statement from: {}, parent {}, children {}", topLevelStatementContext.getText(), topLevelStatementContext.getParent(), topLevelStatementContext.getChildCount());
                for (int i = 0; i < topLevelStatementContext.getChildCount(); i++) {
                    final ParseTree element = topLevelStatementContext.getChild(i);
                    log.warn("child #{}: {} = {}", i, element.getClass().getSimpleName(), element.getText());
                }
            }
            if (construct instanceof final Expression expression) {
                // this also catches e.g. function call expressions!
                if (verbose) log.info("top level expression: {}", expression);
                final ExpressionStatement expressionStatement = new ExpressionStatement(location(topLevelStatementContext.start, topLevelStatementContext.stop), expression);
                topLevelStatements.add(step(expressionStatement));
            } else if (construct instanceof final Statement stmt) {
                if (verbose) log.info("top level statement: {}", stmt);
                topLevelStatements.add(step(stmt));
            } else {
                log.warn("invalid top level construct: {} in {} at {}, built from {} [{}]", construct, ctx.getText(), location(ctx.start, ctx.stop), topLevelStatementContext, simpleClassNameOf(topLevelStatementContext));
            }
        }
        module.setStatementLocations(List.copyOf(statementLocations.values()));
        return new Script(location(ctx.start, ctx.stop), topLevelStatements, source).setDocumentation(docComments().moduleText());
    }

    @Override
    public Ast visitExpressionStatement(final JanitorParser.ExpressionStatementContext ctx) {
        if (verbose) log.info("visitExpressionStatement");
        return visit(ctx.statementExpression);
    }


    @Override
    public Block visitBlock(final JanitorParser.BlockContext ctx) {
        if (ctx == null) {
            return null;
        }
        final List<Statement> statements = new ArrayList<>(ctx.blockStatement().size());
        for (final JanitorParser.BlockStatementContext blockStatementContext : ctx.blockStatement()) {
            final Ast blockStatementCandidate = visit(blockStatementContext);
            // Inside a block, an expression may only stand alone if it does something: a call or ++/--. Index and slice
            // expressions are compiled as calls of __get__, but have no effect, so they are rejected like x; or x == 1;
            // (which is usually a typo for x = 1;). At the top level, every expression is allowed: it is the script's result.
            final boolean indexAccess = blockStatementCandidate instanceof FunctionCallStatement call
                    && INDEXED_GET_METHOD.equals(call.getFunctionName());
            if (blockStatementCandidate instanceof final Statement stmt && !indexAccess) {
                if (verbose) log.info("block statement: {}", stmt);
                statements.add(step(stmt));
            } else {
                final String where = blockStatementContext.getText();
                throw new CompilerError("this expression has no effect: " + where
                        + "; inside a block, a statement must be a call, an assignment or ++/--",
                        location(blockStatementContext.start, blockStatementContext.stop), null);
            }


        }
        return new Block(location(ctx.start, ctx.stop), statements);
    }

    @Override
    public Ast visitTopLevelBlockStatement(final JanitorParser.TopLevelBlockStatementContext ctx) {
        if (verbose) log.info("visitTopLevelBlockStatement");
        final Ast result = visit(ctx.blockStatement());
        if (result == null) {
            log.warn("generated no code from statement {} at {}", ctx.getText(), location(ctx.start, ctx.stop));
        }
        return result;
    }

    @Override
    public AstNode visitReturnStatement(final JanitorParser.ReturnStatementContext ctx) {
        return new ReturnStatement(location(ctx.start, ctx.stop), ctx.expression() == null ? null : (Expression) visit(ctx.expression()));
    }

    @Override
    public Ast visitEmptyStatement(final JanitorParser.EmptyStatementContext ctx) {
        return new EmptyStatement(location(ctx.start, ctx.stop));
    }


    @Override
    public AstNode visitBreakStatement(final JanitorParser.BreakStatementContext ctx) {
        return new BreakStatement(location(ctx.start, ctx.stop));
    }

    @Override
    public AstNode visitContinueStatement(final JanitorParser.ContinueStatementContext ctx) {
        return new ContinueStatement(location(ctx.start, ctx.stop));
    }


    @Override
    public ArgumentList visitArgumentList(final JanitorParser.ArgumentListContext ctx) {
        final ArgumentList argumentList = new ArgumentList(location(ctx.start, ctx.stop));
        if (ctx.positionalArgs() != null) {
            for (final JanitorParser.ArgumentContext argumentContext : ctx.positionalArgs().argument()) {
                final Ast construct = visit(argumentContext);
                if (construct instanceof final Expression expression) {
                    argumentList.addExpression(expression);
                } else {
                    throw new CompilerError("invalid argument: " + construct);
                }
            }
        }
        // LATER: keywordArgContext.validIdentifier().getText() cannot be *args or **kwargs, because they are not
        // validIdentifier. However, I could put in an intermediate rule that allows the prefixes, enabling people
        // to use *args and *kwargs like in Python when calling functions. Not sure if that's ever needed in reality.
        if (ctx.keywordArgs() != null) {
            final Set<String> names = new HashSet<>();
            for (final JanitorParser.KeywordArgContext keywordArgContext : ctx.keywordArgs().keywordArg()) {
                final String parameterName = keywordArgContext.validIdentifier().getText();
                if (!names.add(parameterName)) {
                    throw new CompilerError("duplicate named argument: " + parameterName);
                }
                final Ast construct = visit(keywordArgContext.expression());
                if (construct instanceof final Expression expression) {
                    argumentList.addNamedExpression(parameterName, expression);
                } else {
                    throw new CompilerError("invalid argument: " + construct);
                }
            }
        }
        return argumentList;
    }

    @Override
    public Ast visitIdentifier(final JanitorParser.IdentifierContext ctx) {
        //String text = ctx.getText();
        // System.out.println("visitIdentifier: " + text + ", TO = " + ctx.TO() + ", FROM = " + ctx.FROM());
        // Special handling for keywords that can also be identifiers, e.g. from and to: they would have to be handled separately here.
        // Strangely, this does not seem to be needed here, because...?
        return new Identifier(location(ctx.start, ctx.stop), builtinTypes.intern(ctx.getText()));
    }

    @Override
    public Identifier visitValidIdentifier(final JanitorParser.ValidIdentifierContext ctx) {
        return new Identifier(location(ctx.start, ctx.stop), builtinTypes.intern(ctx.getText()));
    }

    @Override
    public IntegerLiteral visitIntegerLiteral(final JanitorParser.IntegerLiteralContext ctx) {
        if (verbose) log.info("visitIntegerLiteral {}", ctx.getText());
        final Location location = location(ctx.start, ctx.stop);
        return new IntegerLiteral(location, env.getBuiltinTypes().integer(parseIntegerLiteral(ctx.getText(), location)));
    }

    /**
     * Converts the text of an integer literal into its value. Decimal literals range from 0 to {@code Long.MAX_VALUE}
     * (negative numbers are literals with a unary minus). Hexadecimal ({@code 0x}) and binary ({@code 0b}) literals are bit
     * patterns of up to 64 bits, as in Java, so {@code 0xFFFFFFFFFFFFFFFF} is -1. Underscores separate digits. Octal literals
     * with a leading zero, e.g. {@code 017}, are rejected, because {@code 010 == 8} is a classic trap.
     * @param text the literal's text from the source code
     * @param location where the literal is, for error messages
     * @return the value
     * @throws CompilerError if the literal is out of range or octal
     */
    public static long parseIntegerLiteral(final String text, final @Nullable Location location) {
        final String digits = text.replace("_", "");
        try {
            if (digits.length() > 1 && digits.charAt(0) == '0') {
                final char kind = Character.toLowerCase(digits.charAt(1));
                if (kind == 'x') {
                    return Long.parseUnsignedLong(digits.substring(2), 16);
                }
                if (kind == 'b') {
                    return Long.parseUnsignedLong(digits.substring(2), 2);
                }
                throw located("integer literals must not start with 0, and octal literals are not supported: " + text
                        + "; write " + stripLeadingZeros(digits) + ", or use 0x for hex and 0b for binary", location, null);
            }
            return Long.parseLong(digits);
        } catch (NumberFormatException e) {
            throw located("integer literal out of range: " + text, location, e);
        }
    }

    private static String stripLeadingZeros(final String digits) {
        final String stripped = digits.replaceFirst("^0+", "");
        return stripped.isEmpty() ? "0" : stripped;
    }

    private static CompilerError located(final String detail, final @Nullable Location location, final @Nullable Throwable cause) {
        return location == null ? new CompilerError(detail, cause) : new CompilerError(detail, location, cause);
    }

    @Override
    public StringLiteral visitStringLiteralSingle(final JanitorParser.StringLiteralSingleContext ctx) {
        final String text = ctx.getText();
        return new StringLiteral(location(ctx.start, ctx.stop), parseLiteral(env, text.substring(1, text.length() - 1)));
    }

    @Override
    public Literal visitDateLiteral(final JanitorParser.DateLiteralContext ctx) {
        final String text = ctx.getText().substring(1); // cut @
        if ("today".equals(text)) {
            return new TodayLiteral(location(ctx.start, ctx.stop));
        }
        final JanitorObject litConst;
        try {
            litConst = env.getBuiltinTypes().nullableDateFromLiteral(text);
        } catch (DateTimeException e) {
            throw located("invalid date literal: @" + text + ", there is no such date; write @YYYY-MM-DD with an existing date",
                    location(ctx.start, ctx.stop), e);
        }
        if (litConst instanceof JDate date) {
            return new DateLiteral(location(ctx.start, ctx.stop), date);
        } else {
            throw new CompilerError("invalid date literal: " + text);
        }
    }

    @Override
    public Literal visitDateTimeLiteral(final JanitorParser.DateTimeLiteralContext ctx) {
        final String text = ctx.getText().substring(1); // cut @
        if ("now".equals(text)) {
            return new NowLiteral(location(ctx.start, ctx.stop));
        }
        final @NotNull JanitorObject literalValue;
        try {
            literalValue = env.getBuiltinTypes().nullableDateTimeFromLiteral(text);
        } catch (DateTimeException e) {
            throw located("invalid datetime literal: @" + text
                    + ", there is no such date or time; write @YYYY-MM-DD-HH:MM or @YYYY-MM-DD-HH:MM:SS with an existing date and a time up to 23:59",
                    location(ctx.start, ctx.stop), e);
        }
        if (literalValue instanceof JDateTime dt) {
            return new DateTimeLiteral(location(ctx.start, ctx.stop), dt);
        } else {
            throw new CompilerError("invalid datetime literal: " + text);
        }
    }

    @Override
    public Ast visitDurationLiteral(final JanitorParser.DurationLiteralContext ctx) {
        final String text = ctx.getText().substring(1); // cut @
        return new DurationLiteral(location(ctx.start, ctx.stop), text, env.getBuiltinTypes());
    }


    @Override
    public Literal visitRegexLiteral(final JanitorParser.RegexLiteralContext ctx) {
        final String raw = ctx.getText();
        final String text = raw.substring(3, raw.length() - 1);
        return new RegexLiteral(location(ctx.start, ctx.stop), text);
    }


    @Override
    public StringLiteral visitStringLiteralDouble(final JanitorParser.StringLiteralDoubleContext ctx) {
        final String text = ctx.getText();
        return new StringLiteral(location(ctx.start, ctx.stop), parseLiteral(env, text.substring(1, text.length() - 1)));
    }

    @Override
    public StringLiteral visitStringLiteralTripleSingle(final JanitorParser.StringLiteralTripleSingleContext ctx) {
        final String text = ctx.getText();
        return new StringLiteral(location(ctx.start, ctx.stop), parseLiteral(env, text.substring(3, text.length() - 3)));
    }

    @Override
    public StringLiteral visitStringLiteralTripleDouble(final JanitorParser.StringLiteralTripleDoubleContext ctx) {
        final String text = ctx.getText();
        return new StringLiteral(location(ctx.start, ctx.stop), parseLiteral(env, text.substring(3, text.length() - 3)));
    }

    @Override
    public IfStatement visitIfStatement(final JanitorParser.IfStatementContext ctx) {
        if (verbose) log.info("visitIfStatement");
        return visitIfStatementDef(ctx.ifStatementDef());
    }


    @Override
    public Block visitFinallyBlock(final JanitorParser.FinallyBlockContext ctx) {
        return visitBlock(ctx.block());
    }

    @Override
    public TryCatchFinally visitTryCatchStatement(final JanitorParser.TryCatchStatementContext ctx) {
        final Block tryBlock = visitBlock(ctx.block());
        Block catchBlock = null;
        Block finallyBlock = null;
        String catchBind = null;

        final JanitorParser.CatchClauseContext catchClause = ctx.catchClause();
        if (catchClause != null) {
            catchBlock = visitBlock(catchClause.block());
            catchBind = catchClause.validIdentifier().getText();
        }

        final JanitorParser.FinallyBlockContext finallyBlockContext = ctx.finallyBlock();
        if (finallyBlockContext != null) {
            finallyBlock = visitBlock(finallyBlockContext.block());
        }

        if (verbose) {
            log.info("tryBlock: {}\ncatchBlock: (identifier {}) {}\nfinallyBlock: {}\n", tryBlock, catchBind, catchBlock, finallyBlock);
        }

        return new TryCatchFinally(location(ctx.start, ctx.stop), tryBlock, catchBind, catchBlock, finallyBlock);
    }

    @Override
    public IfStatement visitIfStatementDef(final JanitorParser.IfStatementDefContext ctx) {
        final Location loc = location(ctx.start, ctx.stop);
        if (ctx.ifStatementDef() != null) { // else if
            final Block elseBlock = new Block(location(ctx.start, ctx.stop), List.of(step(visitIfStatementDef(ctx.ifStatementDef()))));
            final Ast nested = visit(ctx.expression());
            if (nested instanceof Expression expr) {
                return new IfStatement(loc,
                        expr,
                        visitBlock(ctx.block(0)),
                        elseBlock);
            } else {
                throw new CompilerError("invalid if clause " + nested + " ; expected an expression but got " + simpleClassNameOf(nested));
            }
        } else {
            final Ast nested = visit(ctx.expression());
            if (nested instanceof Expression expr) {
                return new IfStatement(loc,
                        expr,
                        visitBlock(ctx.block(0)),
                        visitBlock(ctx.block(1)));
            } else {
                throw new CompilerError("invalid if clause " + nested + " ; expected an expression but got " + simpleClassNameOf(nested));
            }

        }
    }

    @Override
    public Ast visitPostfixExpression(final JanitorParser.PostfixExpressionContext ctx) {
        if (verbose) log.info("postfixExpression");
        final Expression expr = (Expression) visit(ctx.expression());
        return switch (ctx.postfix.getType()) {
            case JanitorLexer.INC -> new PostfixIncrement(location(ctx.start, ctx.stop), expr);
            case JanitorLexer.DEC -> new PostfixDecrement(location(ctx.start, ctx.stop), expr);
            default -> throw new CompilerError("unimplemented postfix expression: " + ctx.getText());
        };
    }

    @Override
    public Ast visitPrefixExpression(final JanitorParser.PrefixExpressionContext ctx) {
        if (verbose) log.info("prefixExpression");
        final Expression expr = (Expression) visit(ctx.expression());
        return switch (ctx.prefix.getType()) {
            case JanitorLexer.INC -> new PrefixIncrement(location(ctx.start, ctx.stop), expr);
            case JanitorLexer.DEC -> new PrefixDecrement(location(ctx.start, ctx.stop), expr);
            case JanitorLexer.SUB -> new Negation(location(ctx.start, ctx.stop), expr);
            case JanitorLexer.ADD -> new UnaryPlus(location(ctx.start, ctx.stop), expr);
            default -> throw new CompilerError("unimplemented prefix expression: " + ctx.getText());
        };
    }

    @Override
    public AstNode visitAssignmentStatement(final JanitorParser.AssignmentStatementContext ctx) {
        if (verbose) log.info("visitAssignmentExpression");
        final Expression left = (Expression) visit(ctx.expression(0));
        final Expression right = (Expression) visit(ctx.expression(1));
        return documented(ctx.start, left, ctx.expression(1), switch (ctx.bop.getType()) {
            case JanitorLexer.ASSIGN -> new RegularAssignment(location(ctx.start, ctx.stop), left, right);
            case JanitorLexer.PLUS_ASSIGN -> new PlusAssignment(location(ctx.start, ctx.stop), left, right);
            case JanitorLexer.MINUS_ASSIGN -> new MinusAssignment(location(ctx.start, ctx.stop), left, right);
            case JanitorLexer.DIV_ASSIGN -> new DivAssignment(location(ctx.start, ctx.stop), left, right);
            case JanitorLexer.MOD_ASSIGN -> new ModAssignment(location(ctx.start, ctx.stop), left, right);
            case JanitorLexer.MUL_ASSIGN -> new MulAssignment(location(ctx.start, ctx.stop), left, right);
            default -> throw new CompilerError("unimplemented assignment operation: " + ctx.getText() + " (" + ctx.bop.getText() + ")");
        });
    }

    @Override
    public LogicalNot visitNotExpression(final JanitorParser.NotExpressionContext ctx) {
        return new LogicalNot(location(ctx.start, ctx.stop), (Expression) visit(ctx.expression()));
    }

    @Override
    public Expression visitInExpression(final JanitorParser.InExpressionContext ctx) {
        final Expression left = (Expression) visit(ctx.expression(0));
        final Expression right = (Expression) visit(ctx.expression(1));
        if (ctx.negation != null) {
            return new NotIn(location(ctx.start, ctx.stop), left, right);
        }
        return new In(location(ctx.start, ctx.stop), left, right);
    }

    @Override
    public Expression visitBinaryExpression(final JanitorParser.BinaryExpressionContext ctx) {
        if (verbose) log.info("visitBinaryExpression");
        final Expression left = (Expression) visit(ctx.expression(0));
        final Expression right = (Expression) visit(ctx.expression(1));
        return switch (ctx.bop.getType()) {
            case JanitorLexer.LT -> new LessThan(location(ctx.start, ctx.stop), left, right);
            case JanitorLexer.LE -> new LessThanOrEquals(location(ctx.start, ctx.stop), left, right);
            case JanitorLexer.GT -> new GreaterThan(location(ctx.start, ctx.stop), left, right);
            case JanitorLexer.GE -> new GreaterThanOrEquals(location(ctx.start, ctx.stop), left, right);
            case JanitorLexer.MUL -> new Multiplication(location(ctx.start, ctx.stop), left, right);
            case JanitorLexer.DIV -> new Division(location(ctx.start, ctx.stop), left, right);
            case JanitorLexer.MOD -> new Modulo(location(ctx.start, ctx.stop), left, right);
            case JanitorLexer.ADD -> new Addition(location(ctx.start, ctx.stop), left, right);
            case JanitorLexer.SUB -> new Subtraction(location(ctx.start, ctx.stop), left, right);
            case JanitorLexer.AND, JanitorLexer.CAND -> new LogicAnd(location(ctx.start, ctx.stop), left, right);
            case JanitorLexer.OR, JanitorLexer.COR -> new LogicOr(location(ctx.start, ctx.stop), left, right);
            case JanitorLexer.EQUAL -> new Equality(location(ctx.start, ctx.stop), left, right);
            case JanitorLexer.CI_EQUAL -> new CaseInsensitiveEquality(location(ctx.start, ctx.stop), left, right);
            case JanitorLexer.ALT_NOTEQUAL, JanitorLexer.NOTEQUAL -> new NonEquality(location(ctx.start, ctx.stop), left, right);
            case JanitorLexer.MATCH -> new MatchesGlob(location(ctx.start, ctx.stop), left, right);
            case JanitorLexer.MATCH_NOT -> new MatchesNotGlob(location(ctx.start, ctx.stop), left, right);
            default -> throw new CompilerError("unimplemented binary operation: " + ctx.getText() + " (" + ctx.bop.getText() + ")");
        };
    }

    @Override
    public DoWhileLoop visitDoWhileStatement(final JanitorParser.DoWhileStatementContext ctx) {
        final Expression expression = (Expression) visit(ctx.expression());
        final Block block = visitBlock(ctx.block());
        return new DoWhileLoop(location(ctx.start, ctx.stop), block, expression);
    }

    @Override
    public WhileLoop visitWhileStatement(final JanitorParser.WhileStatementContext ctx) {
        final Expression expression = (Expression) visit(ctx.expression());
        final Block block = visitBlock(ctx.block());
        return new WhileLoop(location(ctx.start, ctx.stop), expression, block);
    }

    @Override
    public Ast visitForStatement(final JanitorParser.ForStatementContext ctx) {
        final String loopVar = ctx.validIdentifier().getText();
        final Expression expression = (Expression) visit(ctx.expression());
        final Block block = visitBlock(ctx.block(0));
        final Block elseBlock = ctx.elseBlock == null ? null : visitBlock(ctx.elseBlock);
        return new ForLoop(location(ctx.start, ctx.stop), loopVar, expression, block, elseBlock);
    }

    @Override
    public Ast visitForRangeStatement(final JanitorParser.ForRangeStatementContext ctx) {
        final String loopVar = ctx.validIdentifier().getText();
        final Expression from = (Expression) visit(ctx.expression(0));
        final Expression to = (Expression) visit(ctx.expression(1));
        final Block block = visitBlock(ctx.block(0));
        final Block elseBlock = ctx.elseBlock == null ? null : visitBlock(ctx.elseBlock);
        return new ForRangeLoop(location(ctx.start, ctx.stop), loopVar, from, to, block, elseBlock);
    }

    @Override
    public BooleanLiteral visitBoolLiteral(final JanitorParser.BoolLiteralContext ctx) {
        final String text = ctx.getText();
        if ("true".equals(text)) {
            return LITERAL_TRUE;
        }
        if ("false".equals(text)) {
            return LITERAL_FALSE;
        }
        throw new CompilerError("invalid bool literal: " + text);
    }


    @Override
    public Ast visitTopLevelImportStatement(final JanitorParser.TopLevelImportStatementContext ctx) {
        return visit(ctx.importStatement()); // just unpack, the top level import statement is not important by itself
    }

    @Override
    public Ast visitImportAlias(final JanitorParser.ImportAliasContext ctx) {
        return ctx == null ? null : visitValidIdentifier(ctx.validIdentifier()); // just unpack, we only need the alias identifier
    }

    @Override
    public ImportClause visitImportStringSingle(final JanitorParser.ImportStringSingleContext ctx) {
        final String text = ctx.STRING_LITERAL_SINGLE().getText();
        final String string = unescapeJava(text.substring(1, text.length() - 1));
        return new ImportClause(location(ctx.start, ctx.stop), string, (Identifier) visitImportAlias(ctx.importAlias()));
    }

    @Override
    public ImportClause visitImportStringDouble(final JanitorParser.ImportStringDoubleContext ctx) {
        final String text = ctx.STRING_LITERAL_DOUBLE().getText();
        final String string = unescapeJava(text.substring(1, text.length() - 1));
        return new ImportClause(location(ctx.start, ctx.stop), string, (Identifier) visitImportAlias(ctx.importAlias()));
    }

    @Override
    public ImportStatement visitImportStatement(final JanitorParser.ImportStatementContext ctx) {
        final List<ImportClause> clauses = new ArrayList<>(ctx.importClause().size());
        for (final JanitorParser.ImportClauseContext clauseContext : ctx.importClause()) {
            final Ast ast = visit(clauseContext);
            if (ast instanceof ImportClause clause) {
                clauses.add(clause);
            } else {
                throw new CompilerError("invalid import clause: " + ast);
            }
        }
        return new ImportStatement(location(ctx.start, ctx.stop), clauses);
        // old: final String alias = Optional.ofNullable(ctx.importAlias()).map(RuleContext::getText).orElse(null);
        // return new ImportStatement(location(ctx.start, ctx.stop), /* qname, alias */ clauses);
    }

    @Override
    public Ast visitImportPlain(final JanitorParser.ImportPlainContext ctx) {
        return new ImportClause(location(ctx.start, ctx.stop),
                visitValidIdentifier(ctx.validIdentifier()),
                (Identifier) visitImportAlias(ctx.importAlias()));
    }

    @Override
    public Block visitNestedBlock(final JanitorParser.NestedBlockContext ctx) {
        return visitBlock(ctx.block());
    }

    @Override
    public Ast visitParensExpression(final JanitorParser.ParensExpressionContext ctx) {
        return visit(ctx.expression()); // just unpack
    }

    @Override
    public Ast visitIfThenElseExpression(final JanitorParser.IfThenElseExpressionContext ctx) {
        Expression ifClause = (Expression) visit(ctx.expression(0));
        Expression thenClause = (Expression) visit(ctx.expression(1));
        final JanitorParser.ExpressionContext elseExpression = ctx.expression(2);
        Expression elseClause = elseExpression == null ? null : (Expression) visit(elseExpression);
        return new IfThenElse(location(ctx.start, ctx.stop), ifClause, thenClause, elseClause);
    }

    @Override
    public TernaryOperation visitTernaryExpression(final JanitorParser.TernaryExpressionContext ctx) {
        Expression ifClause = (Expression) visit(ctx.expression(0));
        Expression thenClause = (Expression) visit(ctx.expression(1));
        Expression elseClause = (Expression) visit(ctx.expression(2));
        return new IfThenElse(location(ctx.start, ctx.stop), ifClause, thenClause, elseClause);
    }

    @Override
    public Ast visitNullLiteral(final JanitorParser.NullLiteralContext ctx) {
        return NullLiteral.NULL;
    }

    @Override
    public Ast visitFunctionDeclarationStatement(final JanitorParser.FunctionDeclarationStatementContext ctx) {
        if (verbose) log.info("functionDeclarationStatement");
        return visit(ctx.functionDeclaration());
    }

    @Override
    public AstNode visitFunctionDeclaration(final JanitorParser.FunctionDeclarationContext ctx) {
        if (verbose) log.info("functionDeclaration");
        final JanitorParser.FormalParametersContext formalParameters = ctx.formalParameters();
        final FormalParameters finishedParams = helpExtractFormalParameters(formalParameters);

        final Location loc = location(ctx.start, ctx.stop);

        final String name = ctx.validIdentifier().getText();
        final RegularAssignment assignment = new RegularAssignment(loc,
                new Identifier(loc, name),
                new ScriptFunction(loc, name, finishedParams, visitBlock(ctx.block()))
        );
        final List<String> parameters = new ArrayList<>();
        final List<NameDoc.Param> parameterDocs = new ArrayList<>();
        describeParameters(ctx.formalParameters().formalParameterList(), parameters, parameterDocs);
        assignment.document(name, List.of(), new NameDoc(docComments().before(ctx.start), signature(name, parameters), parameterDocs, Map.of()));
        return assignment;
    }

    private FormalParameters helpExtractFormalParameters(final JanitorParser.FormalParametersContext formalParameters) {
        if (verbose) log.info("formal parameters: {}", formalParameters);
        if (formalParameters != null) {
            return helpExtractFormalParametersList(formalParameters.formalParameterList());
        } else {
            return FormalParameters.empty();
        }
    }

    private FormalParameters helpExtractFormalParametersList(final JanitorParser.FormalParameterListContext fpl) {
        if (verbose) log.info("fpl: {}", fpl);
        if (fpl != null) {
            @Nullable JanitorParser.NonDefaultParamListContext nonDefaultParameters = null;
            @Nullable JanitorParser.DefaultParamListContext defaultParameters = null;
            @Nullable JanitorParser.VarArgListContext varArgParameters = null;
            @Nullable JanitorParser.KwArgListContext kwArgParameters = null;

            final List<FormalParameter> parameters = new ArrayList<>();
            if (fpl instanceof JanitorParser.FormalParameterList1Context f1) {
                kwArgParameters = f1.kwArgList();
            } else if (fpl instanceof JanitorParser.FormalParameterList2Context f2) {
                varArgParameters = f2.varArgList();
                kwArgParameters = f2.kwArgList();
            } else if (fpl instanceof JanitorParser.FormalParameterList3Context f3) {
                nonDefaultParameters = f3.nonDefaultParamList();
                kwArgParameters = f3.kwArgList();
                varArgParameters = f3.varArgList();
            } else if (fpl instanceof JanitorParser.FormalParameterList4Context f4) {
                nonDefaultParameters = f4.nonDefaultParamList();
                kwArgParameters = f4.kwArgList();
                varArgParameters = f4.varArgList();
                defaultParameters = f4.defaultParamList();
            }
            if (nonDefaultParameters != null) {
                for (final JanitorParser.FormalParameterContext formalParameterContext : nonDefaultParameters.formalParameter()) {
                    parameters.add(FormalParameter.nonDefault(formalParameterContext.validIdentifier().getText()));
                }
            }
            if (defaultParameters != null) {
                for (final JanitorParser.FormalParameterWithDefaultContext formalParameterWithDefaultContext : defaultParameters.formalParameterWithDefault()) {
                    parameters.add(FormalParameter.defaulted(formalParameterWithDefaultContext.validIdentifier().getText(), visitExpression(formalParameterWithDefaultContext.expression())));
                }
            }
            if (varArgParameters != null) {
                parameters.add(FormalParameter.varargs(varArgParameters.validIdentifier().getText()));
            }
            if (kwArgParameters != null) {
                if (!"**".equals(kwArgParameters.DOUBLE_STAR().getText())) {
                    throw new CompilerError("invalid kwargs parameter not annotated with **: " + kwArgParameters.getText());
                }
                parameters.add(FormalParameter.kwargs(kwArgParameters.validIdentifier().getText()));
            }
            return FormalParameters.of(parameters);
        } else {
            return FormalParameters.empty();
        }
    }

    @Override
    public Ast visitGenericInvocationExpression(final JanitorParser.GenericInvocationExpressionContext ctx) {
        if (verbose) log.info("genericInvocation??");
        return super.visitGenericInvocationExpression(ctx);
    }

    @Override
    public Statement visitExplicitGenericInvocationSuffix(final JanitorParser.ExplicitGenericInvocationSuffixContext ctx) {
        if (verbose) log.info("genericInvocationSuffix??");
        return new FunctionCallStatement(location(ctx.start, ctx.stop), ctx.validIdentifier().getText(), null, visitArguments(ctx.arguments()));
    }

    @Override
    public ArgumentList visitArguments(final JanitorParser.ArgumentsContext ctx) {
        final JanitorParser.ArgumentListContext expList = ctx.argumentList();
        return expList == null ? null : visitArgumentList(expList);
    }

    @Override
    public AstNode visitFunctionCall(final JanitorParser.FunctionCallContext ctx) {
        if (verbose) log.info("functionCall");
        throw new CompilerError("function call not implemented yet, at " + location(ctx.start, ctx.stop) + ": " + ctx.getText());
        // return null;
    }

    @Override
    public FunctionCallStatement visitIndexExpression(final JanitorParser.IndexExpressionContext ctx) {
        final JanitorParser.ExpressionContext index = ctx.expression(1);
        return new FunctionCallStatement(
                location(ctx.start, ctx.stop),
                INDEXED_GET_METHOD,
                (Expression) visit(ctx.expression(0)),
                new ArgumentList(location(index.start, index.stop)).addExpression((Expression) visit(index))
        );
    }

    @Override
    public ThrowStatement visitThrowStatement(final JanitorParser.ThrowStatementContext ctx) {
        return new ThrowStatement(location(ctx.start, ctx.stop), visitExpression(ctx.expression()));
    }

    @Override
    public Ast visitIndexExpressionRangeHead(final JanitorParser.IndexExpressionRangeHeadContext ctx) {
        final JanitorParser.ExpressionContext head = ctx.expression(1);
        return parseIndexExpression(ctx.expression(0), ctx.start, ctx.stop, head, null);
    }

    @Override
    public Ast visitIndexExpressionRangeTail(final JanitorParser.IndexExpressionRangeTailContext ctx) {
        final JanitorParser.ExpressionContext tail = ctx.expression(1);
        return parseIndexExpression(ctx.expression(0), ctx.start, ctx.stop, null, tail);
    }

    @Override
    public Ast visitIndexExpressionRange(final JanitorParser.IndexExpressionRangeContext ctx) {
        final JanitorParser.ExpressionContext head = ctx.expression(1);
        final JanitorParser.ExpressionContext tail = ctx.expression(2);
        return parseIndexExpression(ctx.expression(0), ctx.start, ctx.stop, head, tail);
    }

    @Override
    public Ast visitIndexExpressionSteppedRange(final JanitorParser.IndexExpressionSteppedRangeContext ctx) {
        // Grammar: expression LBRACK expression? COLON expression? COLON expression RBRACK
        // The main expression (the thing being indexed) and the up-to-three bracket-internal
        // expressions (head, tail, step) all show up as an undifferentiated, in-source-order list
        // here (ctx.expression()), because head/tail are optional -- so we can't just address them
        // by a fixed index like the non-stepped range visitors do. Instead: the first expression is
        // always the main one, and every subsequent expression is classified as head/tail/step by
        // comparing its token position against the two COLON tokens' positions.
        final List<JanitorParser.ExpressionContext> expressions = ctx.expression();
        final JanitorParser.ExpressionContext main = expressions.get(0);
        final int colon1 = ctx.COLON(0).getSourceInterval().a;
        final int colon2 = ctx.COLON(1).getSourceInterval().a;
        JanitorParser.ExpressionContext head = null;
        JanitorParser.ExpressionContext tail = null;
        JanitorParser.ExpressionContext step = null;
        for (int i = 1; i < expressions.size(); i++) {
            final JanitorParser.ExpressionContext e = expressions.get(i);
            final int pos = e.getSourceInterval().a;
            if (pos < colon1) {
                head = e;
            } else if (pos < colon2) {
                tail = e;
            } else {
                step = e;
            }
        }
        return new FunctionCallStatement(
                location(ctx.start, ctx.stop),
                INDEXED_GET_METHOD,
                (Expression) visit(main),
                new ArgumentList(location(ctx.start, ctx.stop))
                        .addExpression(head == null ? NullLiteral.NULL : (Expression) visit(head))
                        .addExpression(tail == null ? NullLiteral.NULL : (Expression) visit(tail))
                        .addExpression((Expression) visit(step))
        );
    }

    @Override
    public Ast visitIndexExpressionFullRange(final JanitorParser.IndexExpressionFullRangeContext ctx) {
        return new FunctionCallStatement(
                location(ctx.start, ctx.stop),
                INDEXED_GET_METHOD,
                (Expression) visit(ctx.expression()),
                new ArgumentList(location(ctx.start, ctx.stop))
                        .addExpression(NullLiteral.NULL)
                        .addExpression(NullLiteral.NULL)
        );
    }

    private Ast parseIndexExpression(JanitorParser.ExpressionContext main,
                                     Token start,
                                     Token stop,
                                     JanitorParser.ExpressionContext head,
                                     JanitorParser.ExpressionContext tail) {
        if (head == null && tail == null) {
            return new FunctionCallStatement(
                    location(start, stop),
                    INDEXED_GET_METHOD,
                    (Expression) visit(main),
                    new ArgumentList(location(start, stop))
                            .addExpression(NullLiteral.NULL)
                            .addExpression(NullLiteral.NULL)
            );
        } else if (tail == null) {
            return new FunctionCallStatement(
                    location(start, stop),
                    INDEXED_GET_METHOD,
                    (Expression) visit(main),
                    new ArgumentList(location(head.start, head.stop))
                            .addExpression((Expression) visit(head))
                            .addExpression(NullLiteral.NULL)
            );
        } else if (head == null) {
            return new FunctionCallStatement(
                    location(start, stop),
                    INDEXED_GET_METHOD,
                    (Expression) visit(main),
                    new ArgumentList(location(tail.start, tail.stop))
                            .addExpression(NullLiteral.NULL)
                            .addExpression((Expression) visit(tail))
            );
        } else {
            return new FunctionCallStatement(
                    location(start, stop),
                    INDEXED_GET_METHOD,
                    (Expression) visit(main),
                    new ArgumentList(location(head.start, head.stop))
                            .addExpression((Expression) visit(head))
                            .addExpression((Expression) visit(tail))
            );
        }

    }

    /**
     * Visits an expression node.
     * @param ctx the parse tree
     * @return the expression
     */
    public Expression visitExpression(final JanitorParser.ExpressionContext ctx) {
        return (Expression) visit(ctx);
    }

    /**
     * "expression.identifier"
     *
     * @param ctx the parse tree
     * @return the expression
     */
    @Override
    public MemberAccessExpression visitMemberAccess(final JanitorParser.MemberAccessContext ctx) {
        final Expression expression = visitExpression(ctx.expression());
        final String identifier = ctx.validIdentifier().getText();
        return new MemberAccessExpression(location(ctx.start, ctx.stop), expression, identifier, false);
    }

    /**
     * "expression?.identifier"
     *
     * @param ctx the parse tree
     * @return the expression
     */
    @Override
    public MemberAccessExpression visitOptionalMemberAccess(final JanitorParser.OptionalMemberAccessContext ctx) {
        final Expression expression = visitExpression(ctx.expression());
        final String identifier = ctx.validIdentifier().getText();
        return new MemberAccessExpression(location(ctx.start, ctx.stop), expression, identifier, true);
    }

    @Override
    public Ast visitMemberCall(final JanitorParser.MemberCallContext ctx) {
        final Expression expression = visitExpression(ctx.expression());
        final String identifier = ctx.validIdentifier().getText();
        final @Nullable ArgumentList args = ctx.argumentList() == null ? null : visitArgumentList(ctx.argumentList());
        return new MemberCallExpression(location(ctx.start, ctx.stop), expression, identifier, args, false);
    }

    @Override
    public Ast visitOptionalMemberCall(final JanitorParser.OptionalMemberCallContext ctx) {
        final Expression expression = visitExpression(ctx.expression());
        final String identifier = ctx.validIdentifier().getText();
        final @Nullable ArgumentList args = ctx.argumentList() == null ? null : visitArgumentList(ctx.argumentList());
        return new MemberCallExpression(location(ctx.start, ctx.stop), expression, identifier, args, true);
    }


    @Override
    public Expression visitCallExpression(final JanitorParser.CallExpressionContext ctx) {
        if (verbose) log.info("callExpression");

        String identifierText = null;

        if (ctx.validIdentifier() != null) {
            identifierText = ctx.validIdentifier().getText();
        }

        // additionally: get the function name from the functionCall
        if (identifierText == null && ctx.functionCall() != null) {
            final JanitorParser.FunctionCallContext fc = ctx.functionCall();
            if (fc.validIdentifier() != null) {
                identifierText = fc.validIdentifier().getText();
            }
        }

        if (identifierText == null) {
            log.warn("*** invalid call expression {} (no identifier)", ctx.getText());
        }

        identifierText = env.getBuiltinTypes().intern(identifierText);

        final JanitorParser.FunctionCallContext functionCallContext = ctx.functionCall();
        final JanitorParser.ExpressionContext expr = ctx.expression();

        if (verbose) {
            log.info("identifier: {}", identifierText);
            log.info("functionCallContext: {}", functionCallContext);
            log.info("expression: {}", expr);
        }

        if (identifierText != null && functionCallContext != null) {
            if (verbose) log.info("case 1: call with identifier and function call context");
            final JanitorParser.ArgumentListContext expList = functionCallContext.argumentList();
            final ArgumentList arguments = expList == null ? null : visitArgumentList(expList);
            final FunctionCallStatement call = new FunctionCallStatement(
                    location(ctx.start, ctx.stop),
                    identifierText,
                    expr == null ? null : (Expression) visit(expr),
                    arguments
            );
            final @Nullable List<Expression> helpPath = expr == null ? HelpCall.pathOfHelpArgument(identifierText, arguments) : null;
            return helpPath == null ? call : new HelpCall(location(ctx.start, ctx.stop), helpPath, call);
        }

        if (identifierText != null && expr != null) {
            final boolean guarded = ctx.QDOT() != null;
            return new FunctionLookup(
                    location(ctx.start, ctx.stop),
                    identifierText,
                    (Expression) visit(expr),
                    null,
                    guarded
            );
        }

        if (identifierText == null && expr != null && functionCallContext != null) {
            final ArgumentList callExpr =
                    functionCallContext.argumentList() == null ? null : visitArgumentList(functionCallContext.argumentList());
            return new FunctionCallStatement(
                    location(ctx.start, ctx.stop),
                    functionCallContext.validIdentifier().getText(),
                    (Expression) visit(expr),
                    callExpr
            );
        }

        log.warn("invalid call expression {}", ctx.getText());
        return null;
    }

    @Override
    public Ast visitLambdaExpression(final JanitorParser.LambdaExpressionContext ctx) {
        if (verbose) log.info("lambdaExpression");

        final FormalParameters lambdaParameters = helpExtractLambdaParameters(ctx.lambdaParameters());
        if (verbose) log.info("lambda parameters: {}", lambdaParameters);

        final JanitorParser.LambdaBodyContext lambdaBodyContext = ctx.lambdaBody();
        final JanitorParser.ExpressionContext lambdaExpressionContext = lambdaBodyContext.expression();
        final JanitorParser.BlockContext lambdaBlockContext = lambdaBodyContext.block();

        final Location loc = location(ctx.start, ctx.stop);

        if (lambdaExpressionContext instanceof JanitorParser.MapExpressionContext map && map.propertyAssignment().isEmpty()) {
            // the grammar reads {} as an empty map, but as the body of a lambda, it is an empty block
            return new ScriptFunction(loc, "lambda", lambdaParameters, new Block(loc, List.of()));
        }
        if (lambdaExpressionContext != null) {
            if (verbose) log.info("it's an expression lambda");

            return new ScriptFunction(loc, "lambda", lambdaParameters,
                    new Block(loc, List.of(
                            step(new ReturnStatement(loc, (Expression) visit(lambdaExpressionContext)))
                    ))
            );

        }
        if (lambdaBlockContext != null) {
            if (verbose) log.info("it's a block lambda");
            return new ScriptFunction(loc, "lambda", lambdaParameters,
                    visitBlock(lambdaBlockContext));
        }

        log.error("unknown lambda construction at {}: {}", loc, ctx.getText());
        return super.visitLambdaExpression(ctx);
    }

    private FormalParameters helpExtractLambdaParameters(final JanitorParser.LambdaParametersContext ctx) {
        if (verbose) log.info("lambdaParameters");
        final List<JanitorParser.ValidIdentifierContext> identifiers = ctx.validIdentifier();
        final JanitorParser.FormalParameterListContext formalParams = ctx.formalParameterList();
        if (formalParams != null) {
            if (verbose) log.info("this lambda uses formal params");
            final FormalParameters fp = helpExtractFormalParametersList(formalParams);
            if (verbose) log.info("names: {}", fp);
            return fp;
        }
        if (identifiers != null) {
            if (verbose) log.info("this lambda uses identifiers");

            final List<FormalParameter> names = new ArrayList<>(identifiers.size());
            for (final var identifier : identifiers) {
                names.add(FormalParameter.nonDefault(identifier.getText()));
            }
            if (verbose) log.info("names: {}", names);
            return FormalParameters.of(names);
            //para
        }
        if (verbose) log.warn("unable to extract parameters!");
        return null;
    }

    @Override
    public Ast visitLambdaBody(final JanitorParser.LambdaBodyContext ctx) {
        return super.visitLambdaBody(ctx); // it's not actually used, because higher-up code picks up these parts manually
    }

    @Override
    public Ast visitLambdaParameters(final JanitorParser.LambdaParametersContext ctx) {
        return super.visitLambdaParameters(ctx); // it's not actually used, because higher-up code picks up these parts manually
    }

    @Override
    public Ast visitFloatLiteral(final JanitorParser.FloatLiteralContext ctx) {
        if (verbose) log.info("visitFloatLiteral {}", ctx.getText());
        // Double.parseDouble accepts the suffixes f and d, but not the underscores that the grammar allows between digits
        return new FloatLiteral(location(ctx.start, ctx.stop), Double.parseDouble(ctx.getText().replace("_", "")), env.getBuiltinTypes());
    }

    @Override
    public Ast visitExplicitGenericInvocation(final JanitorParser.ExplicitGenericInvocationContext ctx) {
        return super.visitExplicitGenericInvocation(ctx); // LATER: what the fck is this?
    }

    @Override
    public Ast visitListExpression(final JanitorParser.ListExpressionContext ctx) {
        final List<JanitorParser.ExpressionContext> containedExpressions = ctx.expression();
        if (containedExpressions != null && !containedExpressions.isEmpty()) {
            final List<Expression> elements = new ArrayList<>(containedExpressions.size());
            for (final JanitorParser.ExpressionContext containedExpression : containedExpressions) {
                final Ast expr = visit(containedExpression);
                // log.info("list, contained expression: {}", expr);
                elements.add((Expression) expr);
            }
            return new ListLiteral(location(ctx.start, ctx.stop), elements);
        } else {
            return new ListLiteral(location(ctx.start, ctx.stop), Collections.emptyList());
        }

    }

    @Override
    public Ast visitMapExpression(final JanitorParser.MapExpressionContext ctx) {
        final List<JanitorParser.PropertyAssignmentContext> props = ctx.propertyAssignment();
        if (props != null && !props.isEmpty()) {
            final List<MapLiteral.Preset> presets = new ArrayList<>();
            for (final JanitorParser.PropertyAssignmentContext prop : props) {
                StringLiteral lit = null;
                final TerminalNode litS = prop.STRING_LITERAL_SINGLE();
                final TerminalNode litD = prop.STRING_LITERAL_DOUBLE();
                final TerminalNode litTS = prop.STRING_LITERAL_TRIPLE_SINGLE();
                final TerminalNode litTD = prop.STRING_LITERAL_TRIPLE_DOUBLE();
                final JanitorParser.ValidIdentifierContext litIdent = prop.validIdentifier();
                if (litS != null) {
                    final String text = litS.getText();
                    lit = new StringLiteral(location(prop.start, ctx.stop), parseLiteral(env, text.substring(1, text.length() - 1)));
                } else if (litD != null) {
                    final String text = litD.getText();
                    lit = new StringLiteral(location(prop.start, ctx.stop), parseLiteral(env, text.substring(1, text.length() - 1)));
                } else if (litTS != null) {
                    final String text = litTS.getText();
                    lit = new StringLiteral(location(prop.start, ctx.stop), parseLiteral(env, text.substring(3, text.length() - 3)));
                } else if (litTD != null) {
                    final String text = litTD.getText();
                    lit = new StringLiteral(location(prop.start, ctx.stop), parseLiteral(env, text.substring(3, text.length() - 3)));
                } else if (litIdent != null) {
                    final String text = litIdent.getText();

                    lit = new StringLiteral(location(prop.start, ctx.stop), env.getBuiltinTypes().string(text));
                }
                if (lit == null) {
                    throw new CompilerError("map literal: keys must be single or double quoted strings, instead of: " + prop.getText());
                }
                final Expression expr = (Expression) visit(prop.expression());
                // log.info("map, property assignment: {} = {}", lit, expr);
                presets.add(new MapLiteral.Preset(lit, expr));
            }
            return new MapLiteral(location(ctx.start, ctx.stop), presets);
        } else {
            return new MapLiteral(location(ctx.start, ctx.stop), Collections.emptyList());
        }
    }

    private DocComments docComments() {
        if (docComments == null) {
            docComments = DocComments.of(source);
        }
        return docComments;
    }

    /**
     * Records on an assignment what the doc comment in front of it documents, if it assigns to a name or a member path like
     * {@code foo.bar}: the text of the comment, the signature of a function literal, and the keys of a map literal.
     */
    private Assignment documented(final Token start, final Expression left, final JanitorParser.ExpressionContext right, final Assignment assignment) {
        final List<Expression> path = HelpCall.namePath(left);
        if (path == null) {
            return assignment;
        }
        final List<String> names = HelpCall.names(path);
        final NameDoc doc = docOf(docComments().before(start), names.getLast(), right);
        if (doc != null) {
            assignment.document(names.getFirst(), names.subList(1, names.size()), doc);
        }
        return assignment;
    }

    /**
     * The documentation of a name: its doc comment, plus the signature of a function literal or the documentation of the
     * keys of a map literal that it is assigned.
     *
     * @return the documentation, or null if there is nothing to document
     */
    private @Nullable NameDoc docOf(final @Nullable String text, final String name, final JanitorParser.ExpressionContext value) {
        String signature = null;
        final List<NameDoc.Param> parameterDocs = new ArrayList<>();
        final Map<String, NameDoc> members = new LinkedHashMap<>();
        if (value instanceof JanitorParser.LambdaExpressionContext lambda) {
            final List<String> parameters = new ArrayList<>();
            final JanitorParser.LambdaParametersContext lambdaParameters = lambda.lambdaParameters();
            if (lambdaParameters.formalParameterList() != null) {
                describeParameters(lambdaParameters.formalParameterList(), parameters, parameterDocs);
            } else {
                for (final JanitorParser.ValidIdentifierContext identifier : lambdaParameters.validIdentifier()) {
                    describeParameter(identifier.start, identifier.getText(), identifier.getText(), parameters, parameterDocs);
                }
            }
            signature = signature(name, parameters);
        } else if (value instanceof JanitorParser.MapExpressionContext map) {
            for (final JanitorParser.PropertyAssignmentContext property : map.propertyAssignment()) {
                final String key = keyOf(property);
                final NameDoc member = docOf(docComments().before(property.start), key, property.expression());
                if (member != null) {
                    members.put(key, member);
                }
            }
        }
        final NameDoc doc = new NameDoc(text, signature, parameterDocs, members);
        return doc.isEmpty() ? null : doc;
    }

    private String keyOf(final JanitorParser.PropertyAssignmentContext property) {
        if (property.validIdentifier() != null) {
            return property.validIdentifier().getText();
        }
        final String text = property.getStart().getText();
        final int quotes = text.startsWith("\"\"\"") || text.startsWith("\'\'\'") ? 3 : 1;
        return parseLiteral(env, text.substring(quotes, text.length() - quotes)).janitorToString();
    }

    private static String signature(final String name, final List<String> parameters) {
        return name + "(" + String.join(", ", parameters) + ")";
    }

    /**
     * Describes the parameters of a function as written in the source code, e.g. {@code timeout = 30} or {@code **filters},
     * together with the doc comments in front of them.
     */
    private void describeParameters(final JanitorParser.@Nullable FormalParameterListContext list, final List<String> parameters, final List<NameDoc.Param> docs) {
        if (list == null) {
            return;
        }
        for (final ParseTree child : list.children) {
            if (child instanceof JanitorParser.NonDefaultParamListContext nonDefault) {
                for (final JanitorParser.FormalParameterContext parameter : nonDefault.formalParameter()) {
                    describeParameter(parameter.start, parameter.getText(), parameter.getText(), parameters, docs);
                }
            } else if (child instanceof JanitorParser.DefaultParamListContext defaults) {
                for (final JanitorParser.FormalParameterWithDefaultContext parameter : defaults.formalParameterWithDefault()) {
                    final String parameterName = parameter.validIdentifier().getText();
                    describeParameter(parameter.start, parameterName, parameterName + " = " + sourceOf(parameter.expression()), parameters, docs);
                }
            } else if (child instanceof JanitorParser.VarArgListContext varArgs) {
                final String parameterName = varArgs.validIdentifier().getText();
                describeParameter(varArgs.start, parameterName, "*" + parameterName, parameters, docs);
            } else if (child instanceof JanitorParser.KwArgListContext kwArgs) {
                final String parameterName = kwArgs.validIdentifier().getText();
                describeParameter(kwArgs.start, parameterName, "**" + parameterName, parameters, docs);
            }
        }
    }

    private void describeParameter(final Token start, final String name, final String written, final List<String> parameters, final List<NameDoc.Param> docs) {
        parameters.add(written);
        final String text = docComments().before(start);
        if (text != null) {
            docs.add(new NameDoc.Param(name, text));
        }
    }

    private static String sourceOf(final ParserRuleContext ctx) {
        return ctx.start.getInputStream().getText(Interval.of(ctx.start.getStartIndex(), ctx.stop.getStopIndex()));
    }

    // remembers where a debugger can stop; the lines are visited inside out, so the leftmost statement wins
    private <T extends Statement> T step(final T statement) {
        if (statement.isStep()) {
            statementLocations.merge(statement.getLocation().getLine(), statement.getLocation(),
                    (known, added) -> added.getColumn() < known.getColumn() ? added : known);
        }
        return statement;
    }

    /**
     * Creates a source code location from the start and stop tokens of a parse tree node.
     * @param start the first token
     * @param stop the last token, or null if the node consists of a single token
     * @return the location
     */
    protected Location location(final Token start, final Token stop) {
        return Location.at(module, start.getLine(), start.getCharPositionInLine(),
                stop == null ? start.getLine() : stop.getLine(),
                stop == null ? start.getCharPositionInLine() : stop.getCharPositionInLine());
    }

}
