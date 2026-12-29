// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.api.errors.compiler.JanitorCompilerException;
import com.eischet.janitor.api.errors.compiler.ScriptDiagnostic;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Diagnostics with positions, as an editor shows them: syntax errors from the parser, and errors from the compiler. */
public class ScriptDiagnosticsTestCase {

    private static List<ScriptDiagnostic> check(final String source) throws JanitorCompilerException {
        return OutputCatchingTestRuntime.fresh().checkCompile("test", source).getDiagnostics();
    }

    @Test
    void validScriptHasNone() throws JanitorCompilerException {
        assertEquals(List.of(), check("x = 1\nprint(x)\n"));
    }

    @Test
    void syntaxErrorMarksTheOffendingToken() throws JanitorCompilerException {
        final List<ScriptDiagnostic> diagnostics = check("x = 1\ny = foo(1, 2 bar)\n");
        assertEquals(1, diagnostics.size());
        final ScriptDiagnostic first = diagnostics.getFirst();
        assertEquals(ScriptDiagnostic.Severity.ERROR, first.getSeverity());
        assertEquals(2, first.getLine());
        assertEquals(13, first.getColumn());
        assertEquals(16, first.getEndColumn());
        assertEquals("unexpected 'bar' after '2'; is an operator, a comma or a line break missing before it?", first.getMessage());
    }

    @Test
    void longListsOfExpectedTokensAreLeftOut() throws JanitorCompilerException {
        final ScriptDiagnostic first = check("x = 1\ntotal += i ** 2\n").getFirst();
        assertEquals(2, first.getLine());
        assertEquals("unexpected '**'", first.getMessage());
    }

    @Test
    void expectedTokensAreNamedPlainly() throws JanitorCompilerException {
        final ScriptDiagnostic missing = check("x = [1, 2\nprint(x)\n").get(1);
        assertEquals("unexpected 'print', expected ']' or ','", missing.getMessage());
    }

    @Test
    void theTokenBeforeIsNamed() throws JanitorCompilerException {
        final ScriptDiagnostic first = check("if (a) {\n    x = 1 +\n    throw 'no'\n}\n").getFirst();
        assertEquals("unexpected 'throw' after '+'", first.getMessage());
        assertEquals("unexpected \"hallo\" after 'print'; is an operator, a comma or a line break missing before it?",
                check("print \"hallo\"\n").getFirst().getMessage());
    }

    @Test
    void onlyTheFirstProblemOfALineIsReported() throws JanitorCompilerException {
        final List<ScriptDiagnostic> diagnostics = check("x = foo(1, 2 bar baz qux and more\nprint(x)\n");
        assertEquals(1, diagnostics.size(), diagnostics.toString());
    }

    @Test
    void unclosedBracketIsNamed() throws JanitorCompilerException {
        final ScriptDiagnostic paren = check("print(1)\nx = foo(1, 2 bar\n").getFirst();
        assertEquals(2, paren.getLine());
        assertEquals(7, paren.getColumn());
        assertEquals("'(' is not closed", paren.getMessage());

        final ScriptDiagnostic brace = check("function f() {\n    print(1)\n\nprint(2)\n").getFirst();
        assertEquals(1, brace.getLine());
        assertEquals("'{' is not closed", brace.getMessage());

        assertEquals("'(' is not closed", check("if (x > 1 {\n    print(x)\n}\n").getFirst().getMessage());
        assertEquals("'[' is not closed before ')'", check("print([1, 2)\n").getFirst().getMessage());
        assertEquals("')' has no matching '(' before it", check("print(x))\n").getFirst().getMessage());
    }

    @Test
    void unclosedStringIsNamed() throws JanitorCompilerException {
        final ScriptDiagnostic string = check("s = \"not closed\nprint(s)\n").getFirst();
        assertEquals(1, string.getLine());
        assertEquals(4, string.getColumn());
        assertEquals("string not closed: \" is missing at the end of the line", string.getMessage());
    }

    @Test
    void unknownCharacterIsNamed() throws JanitorCompilerException {
        assertEquals("unknown character '#'", check("x = 1 # comment\n").getFirst().getMessage());
    }

    @Test
    void compilerErrorHasThePositionOfTheLiteral() throws JanitorCompilerException {
        final ScriptDiagnostic octal = check("a = 1\nb = 017\n").getFirst();
        assertEquals(2, octal.getLine());
        assertEquals(4, octal.getColumn());
        assertTrue(octal.getMessage().startsWith("integer literals must not start with 0"), octal.getMessage());
        assertFalse(octal.getMessage().contains(" at Module"), octal.getMessage());

        final ScriptDiagnostic date = check("\n\nd = @2026-02-30\n").getFirst();
        assertEquals(3, date.getLine());
        assertEquals(4, date.getColumn());
    }

    @Test
    void invalidEscapeIsLocated() throws JanitorCompilerException {
        final ScriptDiagnostic escape = check("s = 'ok'\nt = 'bad \\x'\n").getFirst();
        assertEquals(2, escape.getLine());
        assertEquals(4, escape.getColumn());
        assertTrue(escape.getMessage().startsWith("invalid escape sequence '\\x'"), escape.getMessage()); // the lexer already rejects it
    }

    @Test
    void anUnfinishedMemberAccessIsOnlyASyntaxError() throws JanitorCompilerException {
        // what an editor checks while the user types: the check stops at the syntax error instead of compiling the broken tree
        final List<ScriptDiagnostic> diagnostics = check("cc = 1\ncc.");
        assertEquals(1, diagnostics.size(), diagnostics.toString());
        assertEquals(2, diagnostics.getFirst().getLine());
    }

    @Test
    void statementWithoutEffectIsLocated() throws JanitorCompilerException {
        final ScriptDiagnostic noEffect = check("function f() {\n    x == 1\n}\n").getFirst();
        assertEquals(2, noEffect.getLine());
        assertEquals(4, noEffect.getColumn());
        assertTrue(noEffect.getMessage().startsWith("this expression has no effect"), noEffect.getMessage());
    }
}
