// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor;

import com.eischet.janitor.api.RunnableScript;
import com.eischet.janitor.api.errors.compiler.JanitorCompilerException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.modules.files.FilesModule;
import com.eischet.janitor.modules.janitor.JanitorInternalsModule;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.intellij.lang.annotations.Language;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

/**
 * Testing Janitor using <a href="https://sampleprograms.io/">SamplePrograms.io</a>.
 * <p>
 * Why? Because reading sample code is very important to understand how a language works, looks and feels.
 * But most existing code is currently "buried" in various customer systems, and will not likely ever be available.
 * So here's some synthetic code that makes Janitor comparable to other languages. You probably wouldn't write
 * programs like these in reality.
 */
public class SampleProgramsIOTestCase extends JanitorTest {

    private static final String RELATIVE_LOCATION = "../sample-scripts/sampleprograms.io"; // where the scripts are located
    private static final Path OUTPUT_FILE = Path.of("output.txt"); // written by FileInputOutput.janitor
    private static final String WEIGHTS = "0, 2, 0, 6, 0, 2, 0, 3, 8, 5, 0, 3, 0, 0, 7, 6, 8, 0, 0, 9, 0, 5, 7, 9, 0"; // graph used by several projects
    private static final String TREE = "0, 1, 1, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 1, 1, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0";

    /**
     * Strip off the trailing newline to make assertEquals more readable for the usual one-liners.
     * This is a concession to the fact that Janitor's default print statement automatically emits a newline at the end.
     *
     * @param text some text
     * @return the text with trailing newline removed
     */
    private String trimTrailingNewline(final String text) {
        if (text.endsWith("\n")) {
            return text.substring(0, text.length() - 1);
        } else {
            return text;
        }
    }

    private String runScriptAndReturnOutput(final String scriptFile, final List<String> args)
            throws IOException, JanitorCompilerException, JanitorRuntimeException {
        final Path scriptPath = Path.of(RELATIVE_LOCATION, scriptFile);
        final String[] previousArgs = JanitorInternalsModule.args;
        // The scripts read their arguments from janitor.args, exactly as they do in the standalone interpreter.
        JanitorInternalsModule.args = args.toArray(new String[0]);
        try {
            @Language("Janitor") final String scriptCode = Files.readString(scriptPath, StandardCharsets.UTF_8);
            final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh(env -> {
                env.addModule(JanitorInternalsModule.REGISTRATION);
                env.addModule(FilesModule.REGISTRATION);
            });
            final RunnableScript script = runtime.compile(scriptPath.getFileName().toString(), scriptCode);
            script.run(runtime);
            return trimTrailingNewline(runtime.getAllOutput());
        } catch (NoSuchFileException | FileNotFoundException e) {
            throw new RuntimeException("File not found: " + scriptPath.toAbsolutePath(), e);
        } finally {
            JanitorInternalsModule.args = previousArgs;
        }
    }

    private String runScriptAndReturnOutput(final String scriptFile)
            throws IOException, JanitorCompilerException, JanitorRuntimeException {
        return runScriptAndReturnOutput(scriptFile, Collections.emptyList());
    }

    @Test
    public void helloWorld() throws JanitorRuntimeException, IOException, JanitorCompilerException {
        final String file = "HelloWorld.janitor";
        Assertions.assertEquals("Hello, World!", runScriptAndReturnOutput(file));
    }

    /**
     * <a href="https://sampleprograms.io/projects/even-odd/">Even Odd test</a>.
     *
     * @throws JanitorRuntimeException  on errors
     * @throws IOException              on errors
     * @throws JanitorCompilerException on errors
     */
    @Test
    public void evenOdd() throws JanitorRuntimeException, IOException, JanitorCompilerException {
        final String file = "EvenOdd.janitor";
        // Even Odd Valid Tests
        Assertions.assertEquals("Even", runScriptAndReturnOutput(file, List.of("2")));
        Assertions.assertEquals("Odd", runScriptAndReturnOutput(file, List.of("5")));
        Assertions.assertEquals("Even", runScriptAndReturnOutput(file, List.of("-14")));
        Assertions.assertEquals("Odd", runScriptAndReturnOutput(file, List.of("-27")));
        // Even Odd Invalid Tests
        final String usage = "Usage: please input a number";
        Assertions.assertEquals(usage, runScriptAndReturnOutput(file, Collections.emptyList()));
        // assertEquals(usage, runScriptAndReturnOutput(file, List.of("")));
        Assertions.assertEquals(usage, runScriptAndReturnOutput(file, List.of("a")));
    }

    @Test
    public void countDuplicateCharacters() throws JanitorRuntimeException, IOException, JanitorCompilerException {
        final String file = "DuplicateCharacterCounter.janitor";
        // Duplicate Character Counter Valid Tests
        Assertions.assertEquals("No duplicate characters", runScriptAndReturnOutput(file, List.of("hola")));
        Assertions.assertEquals("""
                o: 2
                b: 2
                e: 2""", runScriptAndReturnOutput(file, List.of("goodbyeblues")));
        Assertions.assertEquals("Usage: please provide a string", runScriptAndReturnOutput(file, Collections.emptyList()));
        Assertions.assertEquals("Usage: please provide a string", runScriptAndReturnOutput(file, List.of("")));
    }

    /**
     * As simple as it gets: <a href="https://sampleprograms.io/projects/baklava/">Baklava pattern test</a>.
     *
     * @throws JanitorRuntimeException  on errors
     * @throws IOException              on errors
     * @throws JanitorCompilerException on errors
     */
    @Test
    public void baklava() throws JanitorRuntimeException, IOException, JanitorCompilerException {
        final String expected = """
                          *
                         ***
                        *****
                       *******
                      *********
                     ***********
                    *************
                   ***************
                  *****************
                 *******************
                *********************
                 *******************
                  *****************
                   ***************
                    *************
                     ***********
                      *********
                       *******
                        *****
                         ***
                          *""";
        //                 ^ The final newline is stripped off by the test runner, so we need to omit it here, too.
        Assertions.assertEquals(expected, runScriptAndReturnOutput("Baklava.janitor"));
    }

    /**
     * <a href="https://sampleprograms.io/projects/remove-all-whitespace/">Remove all whitespace test</a>.
     *
     * @throws JanitorRuntimeException  when it feels like it
     * @throws IOException              when it feels like it
     * @throws JanitorCompilerException seriously, why is this even required for unit tests in 2024?
     */
    @Test
    public void removeAllWhitespace() throws JanitorRuntimeException, IOException, JanitorCompilerException {
        final String file = "RemoveAllWhitespace.janitor";
        final String good = "RemoveAllWhitespace";
        final String bad = "Usage: please provide a string";
        // Remove All Whitespace Valid Tests
        Assertions.assertEquals(good, runScriptAndReturnOutput(file, List.of("RemoveAllWhitespace")));
        Assertions.assertEquals(good, runScriptAndReturnOutput(file, List.of(" RemoveAllWhitespace")));
        Assertions.assertEquals(good, runScriptAndReturnOutput(file, List.of("RemoveAllWhitespace ")));
        Assertions.assertEquals(good, runScriptAndReturnOutput(file, List.of("Remove All Whitespace")));
        Assertions.assertEquals(good, runScriptAndReturnOutput(file, List.of("\tRemove\tAll\tWhitespace\t")));
        Assertions.assertEquals(good, runScriptAndReturnOutput(file, List.of("\nRemove\nAll\nWhitespace\n")));
        Assertions.assertEquals(good, runScriptAndReturnOutput(file, List.of("\rRemove\rAll\rWhitespace\r")));
        // Remove All Whitespace Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()));
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("")));
    }

    /**
     * <a href="https://sampleprograms.io/projects/fibonacci/">Fibonacci number test</a>.
     *
     * @throws JanitorRuntimeException  on errors
     * @throws IOException              on errors
     * @throws JanitorCompilerException guess when
     */
    @Test
    public void fibonacci() throws JanitorRuntimeException, IOException, JanitorCompilerException {
        final String file = "Fibonacci.janitor";
        final String bad = "Usage: please input the count of fibonacci numbers to output";
        // Fibonacci Valid Tests
        Assertions.assertEquals("", runScriptAndReturnOutput(file, List.of("0")));
        Assertions.assertEquals("1: 1", runScriptAndReturnOutput(file, List.of("1")));
        Assertions.assertEquals("1: 1\n2: 1", runScriptAndReturnOutput(file, List.of("2")));
        Assertions.assertEquals("""
                1: 1
                2: 1
                3: 2
                4: 3
                5: 5""", runScriptAndReturnOutput(file, List.of("5")));
        Assertions.assertEquals("""
                1: 1
                2: 1
                3: 2
                4: 3
                5: 5
                6: 8
                7: 13
                8: 21
                9: 34
                10: 55""", runScriptAndReturnOutput(file, List.of("10")));

        // Fibonacci Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()));
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("")));
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("a")));
    }

    /**
     * Looking for unbreakable string encryption? Go look elsewhere. ;-)
     * <a href="https://sampleprograms.io/projects/rot13/">Rot13 test</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void rot13() throws Exception {
        final String file = "Rot13.janitor";
        final String bad = "Usage: please provide a string to encrypt";
        // Rot13 Valid Tests
        Assertions.assertEquals("gur dhvpx oebja sbk whzcrq bire gur ynml qbt", runScriptAndReturnOutput(file, List.of("the quick brown fox jumped over the lazy dog")));
        Assertions.assertEquals("GUR DHVPX OEBJA SBK WHZCRQ BIRE GUR YNML QBT", runScriptAndReturnOutput(file, List.of("THE QUICK BROWN FOX JUMPED OVER THE LAZY DOG")));
        Assertions.assertEquals("Gur dhvpx oebja sbk whzcrq. Jnf vg bire gur ynml qbt?", runScriptAndReturnOutput(file, List.of("The quick brown fox jumped. Was it over the lazy dog?")));
        // Rot13 Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("")));
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()));
    }

    /**
     * <a href="https://sampleprograms.io/projects/longest-word/">Longest word test</a>.
     * Finds the longest word in a text and prints its length.
     *
     * @throws Exception on errors
     */
    @Test
    public void longestWord() throws Exception {
        final String file = "LongestWord.janitor";
        final String bad = "Usage: please provide a string";
        // Longest Word Valid Tests
        Assertions.assertEquals("5", runScriptAndReturnOutput(file, List.of("May the force be with you")));
        Assertions.assertEquals("29", runScriptAndReturnOutput(file, List.of("Floccinaucinihilipilification")));
        Assertions.assertEquals("5", runScriptAndReturnOutput(file, List.of("Hi,\nMy name is Paul!")));
        // Longest Word Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("")));
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()));
    }

    @Test
    public void fizzBuzz() throws Exception {
        // First 15 lines out output are expected to be:
        final String expected = """
                1
                2
                Fizz
                4
                Buzz
                Fizz
                7
                8
                Fizz
                Buzz
                11
                Fizz
                13
                14
                FizzBuzz
                """;
        Assertions.assertEquals(expected, runScriptAndReturnOutput("FizzBuzz.janitor").substring(0, expected.length()));
        Assertions.assertTrue(runScriptAndReturnOutput("FizzBuzz.janitor").startsWith(expected));
    }

    /**
     * <a href="https://sampleprograms.io/projects/quine/">Quine</a>.
     * A quine is a program that prints its own source code. We're doing it Kobayashi Maru style here. ;-)
     *
     * @throws Exception on errors
     */
    @Test
    public void quine() throws Exception {
        final Path scriptPath = Path.of(RELATIVE_LOCATION, "Quine.janitor");
        @Language("Janitor") final String scriptCode = Files.readString(scriptPath, StandardCharsets.UTF_8);
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        final RunnableScript script = runtime.compile(scriptPath.getFileName().toString(), scriptCode);
        // Run the script, and provide a function "quine" to it that, when called, returns the script code we just loaded.
        // This can safely be considered as cheating, and I bet it would make Glen Matthews proud.
        // What the script actually does is totally irrelevant, as long as it does not print anything but the quine() call's result.
        script.run(runtime, globals -> globals.bindF("quine", (process, arguments) -> process.getBuiltins().string(scriptCode)));
        // We have to trim the final newline added by print(); alternatively, the quine function could remove the final newline
        // from the script code, but then this would break when the script file does not end on a newline.
        final String output = trimTrailingNewline(runtime.getAllOutput());
        Assertions.assertEquals(scriptCode, output);
        // There's a valid point to be taken from this "quine": we do NOT have to do everything in the scripting language but can
        // delegate any boring or complicated stuff to the runtime, which we can freely customize for the task at hand.
    }

    /**
     * <a href="https://sampleprograms.io/projects/binary-search/">Binary Search</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void binarySearch() throws Exception {
        final String file = "BinarySearch.janitor";
        final String bad = "Usage: please provide a list of sorted integers (\"1, 4, 5, 11, 12\") and the integer to find (\"11\")";
        // Binary Search Valid Tests
        Assertions.assertEquals("true", runScriptAndReturnOutput(file, List.of("1, 3, 5, 7", "1")), "Sample Input: First True");
        Assertions.assertEquals("true", runScriptAndReturnOutput(file, List.of("1, 3, 5, 7", "7")), "Sample Input: Last True");
        Assertions.assertEquals("true", runScriptAndReturnOutput(file, List.of("1, 3, 5, 7", "5")), "Sample Input: Middle True");
        Assertions.assertEquals("true", runScriptAndReturnOutput(file, List.of("5", "5")), "Sample Input: One True");
        Assertions.assertEquals("false", runScriptAndReturnOutput(file, List.of("5", "7")), "Sample Input: One False");
        Assertions.assertEquals("false", runScriptAndReturnOutput(file, List.of("1, 3, 5, 6", "7")), "Sample Input: Many False");
        Assertions.assertEquals("true", runScriptAndReturnOutput(file, List.of("1, 2, 3, 4, 5, 6, 7", "3")), "Sample Input: Middle True");
        // Binary Search Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("1,2,3,4")), "Missing Input: Target");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("", "5")), "Missing Input: List");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("3,5,1,2", "3")), "Out Of Order Input");
    }

    /**
     * <a href="https://sampleprograms.io/projects/reverse-string/">Reverse String</a>.
     *
     * @throws Exception on errors
     */
    @SuppressWarnings("SpellCheckingInspection") // ynnuf yrev, IntelliJ.
    @Test
    public void reverseString() throws Exception {
        final String file = "ReverseString.janitor";
        Assertions.assertEquals("dlroW ,olleH", runScriptAndReturnOutput(file, List.of("Hello, World")), "Ascii String");
        Assertions.assertEquals("", runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals("", runScriptAndReturnOutput(file, List.of("")), "Empty Input");
    }

    @Test
    public void capitalize() throws Exception {
        final String file = "Capitalize.janitor";
        final String bad = "Usage: please provide a string";
        // Capitalize Valid Tests
        Assertions.assertEquals("Hello", runScriptAndReturnOutput(file, List.of("hello")), "Sample Input: Lowercase String");
        Assertions.assertEquals("Hello", runScriptAndReturnOutput(file, List.of("Hello")), "Sample Input: Uppercase String");
        Assertions.assertEquals("Hello world", runScriptAndReturnOutput(file, List.of("hello world")), "Sample Input: Long String");
        Assertions.assertEquals("HeLLo World", runScriptAndReturnOutput(file, List.of("heLLo World")), "Sample Input: Mixed Casing");
        Assertions.assertEquals("12345", runScriptAndReturnOutput(file, List.of("12345")), "Sample Input: Symbols");
        // Capitalize Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("")), "Empty Input");
    }

    /**
     * <a href="https://sampleprograms.io/projects/palindromic-number/">Palindromic Number</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void palindromicNumber() throws Exception {
        final String file = "PalindromicNumber.janitor";
        final String bad = "Usage: please input a non-negative integer";
        // Palindromic Number Valid Tests
        Assertions.assertEquals("true", runScriptAndReturnOutput(file, List.of("7")), "Sample Input: One Digit");
        Assertions.assertEquals("true", runScriptAndReturnOutput(file, List.of("2442")), "Sample Input: Even Digits");
        Assertions.assertEquals("true", runScriptAndReturnOutput(file, List.of("232")), "Sample Input: Odd Digits");
        Assertions.assertEquals("false", runScriptAndReturnOutput(file, List.of("5215")), "Sample Input: Even Digits Not Palindrome");
        Assertions.assertEquals("false", runScriptAndReturnOutput(file, List.of("521")), "Sample Input: Odd Digits Not Palindrome");
        // Palindromic Number Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("")), "Empty Input");
        // I'm not sure why palindromes are restricted to numbers in this context, but we're playing by other people's rules here, so...
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("a")), "Invalid Input: Not A Number");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("-7")), "Invalid Input: Negative Integer");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("5.41")), "Invalid Input: Float");
    }

    /**
     * <a href="https://sampleprograms.io/projects/factorial/">Factorial</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void factorial() throws Exception {
        final String file = "Factorial.janitor";
        final String bad = "Usage: please input a non-negative integer";
        // Factorial Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("")), "Empty Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("a")), "Invalid Input: Not A Number");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("-7")), "Invalid Input: Negative");

        // Factorial Valid Tests
        Assertions.assertEquals("1", runScriptAndReturnOutput(file, List.of("0")), "Sample Input: Zero");
        Assertions.assertEquals("1", runScriptAndReturnOutput(file, List.of("1")), "Sample Input: One");
        Assertions.assertEquals("24", runScriptAndReturnOutput(file, List.of("4")), "Sample Input: Four");
        Assertions.assertEquals("40320", runScriptAndReturnOutput(file, List.of("8")), "Sample Input: Eight");
        Assertions.assertEquals("3628800", runScriptAndReturnOutput(file, List.of("10")), "Sample Input: Ten");


    }

    /**
     * All sorting projects on the website have the same tests, plus one of our own for negative numbers.
     */
    private void checkSort(final String file) throws Exception {
        final String bad = "Usage: please provide a list of at least two integers to sort in the format \"1, 2, 3, 4, 5\"";
        // Valid Tests
        Assertions.assertEquals("1, 2, 3, 4, 5", runScriptAndReturnOutput(file, List.of("4, 5, 3, 1, 2")), "Sample Input");
        Assertions.assertEquals("1, 2, 3, 4, 4, 5", runScriptAndReturnOutput(file, List.of("4, 5, 3, 1, 4, 2")), "Sample Input: With Duplicate");
        Assertions.assertEquals("1, 2, 3, 4, 5", runScriptAndReturnOutput(file, List.of("1, 2, 3, 4, 5")), "Sample Input: Already Sorted");
        Assertions.assertEquals("1, 2, 3, 4, 5, 6, 7, 8, 9", runScriptAndReturnOutput(file, List.of("9, 8, 7, 6, 5, 4, 3, 2, 1")), "Sample Input: Reverse Sorted");
        Assertions.assertEquals("-10, -2, 0, 3", runScriptAndReturnOutput(file, List.of("3, -2, 0, -10")), "Negative Numbers");
        // Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("")), "Empty Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("1")), "Invalid Input: Not A List");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("4 5 3")), "Invalid Input: Wrong Format");
    }

    /**
     * <a href="https://sampleprograms.io/projects/bubble-sort/">Bubble Sort</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void bubbleSort() throws Exception {
        checkSort("BubbleSort.janitor");
    }

    /**
     * <a href="https://sampleprograms.io/projects/insertion-sort/">Insertion Sort</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void insertionSort() throws Exception {
        checkSort("InsertionSort.janitor");
    }

    /**
     * <a href="https://sampleprograms.io/projects/selection-sort/">Selection Sort</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void selectionSort() throws Exception {
        checkSort("SelectionSort.janitor");
    }

    /**
     * <a href="https://sampleprograms.io/projects/merge-sort/">Merge Sort</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void mergeSort() throws Exception {
        checkSort("MergeSort.janitor");
    }

    /**
     * <a href="https://sampleprograms.io/projects/quick-sort/">Quick Sort</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void quickSort() throws Exception {
        checkSort("QuickSort.janitor");
    }

    /**
     * <a href="https://sampleprograms.io/projects/linear-search/">Linear Search</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void linearSearch() throws Exception {
        final String file = "LinearSearch.janitor";
        final String bad = "Usage: please provide a list of integers (\"1, 4, 5, 11, 12\") and the integer to find (\"11\")";
        // Linear Search Valid Tests
        Assertions.assertEquals("true", runScriptAndReturnOutput(file, List.of("1, 3, 5, 7", "1")), "Sample Input: First True");
        Assertions.assertEquals("true", runScriptAndReturnOutput(file, List.of("1, 3, 5, 7", "7")), "Sample Input: Last True");
        Assertions.assertEquals("true", runScriptAndReturnOutput(file, List.of("1, 3, 5, 7", "5")), "Sample Input: Middle True");
        Assertions.assertEquals("true", runScriptAndReturnOutput(file, List.of("5", "5")), "Sample Input: One True");
        Assertions.assertEquals("false", runScriptAndReturnOutput(file, List.of("5", "7")), "Sample Input: One False");
        Assertions.assertEquals("false", runScriptAndReturnOutput(file, List.of("1, 3, 5, 6", "7")), "Sample Input: Many False");
        // Linear Search Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("1, 2, 3, 4")), "Missing Input: Target");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("", "5")), "Missing Input: List");
    }

    /**
     * <a href="https://sampleprograms.io/projects/base64-encode-decode/">Base64 Encode Decode</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void base64EncodeDecode() throws Exception {
        final String file = "Base64EncodeDecode.janitor";
        final String bad = "Usage: please provide a mode and a string to encode/decode";
        // Base64 Encode Decode Valid Tests
        Assertions.assertEquals("aGVsbG8gd29ybGQ=", runScriptAndReturnOutput(file, List.of("encode", "hello world")), "Encode: Lowercase String");
        Assertions.assertEquals("VGhleSBzd2FtIGFsb25nIHRoZSBib2F0IGF0IGluY3JlZGlibGUgc3BlZWRzLg==", runScriptAndReturnOutput(file, List.of("encode", "They swam along the boat at incredible speeds.")), "Encode: Long String");
        Assertions.assertEquals("MTIzNDU2Nzg5MA==", runScriptAndReturnOutput(file, List.of("encode", "1234567890")), "Encode: Numbers");
        Assertions.assertEquals("eHl6ISMkJSYoKSorLC0uLzo7PD0+P0BbXF1eX2B7fH1+", runScriptAndReturnOutput(file, List.of("encode", "xyz!#$%&()*+,-./:;<=>?@[\\]^_`{|}~")), "Encode: Symbols");
        Assertions.assertEquals("ISAgfWdnZ0lJVDU1O3FxcyEhR2pqYj8/PX5+MiQkKzs7aTo6eC4uNGtrLHBwbm9v", runScriptAndReturnOutput(file, List.of("encode", "!  }gggIIT55;qqs!!Gjjb??=~~2$$+;;i::x..4kk,ppnoo")), "Encode: All Base64 Characters");
        Assertions.assertEquals("hello world", runScriptAndReturnOutput(file, List.of("decode", "aGVsbG8gd29ybGQ=")), "Decode: Lowercase String");
        Assertions.assertEquals("They swam along the boat at incredible speeds.", runScriptAndReturnOutput(file, List.of("decode", "VGhleSBzd2FtIGFsb25nIHRoZSBib2F0IGF0IGluY3JlZGlibGUgc3BlZWRzLg==")), "Decode: Long String");
        Assertions.assertEquals("1234567890", runScriptAndReturnOutput(file, List.of("decode", "MTIzNDU2Nzg5MA==")), "Decode: Numbers");
        Assertions.assertEquals("xyz!#$%&()*+,-./:;<=>?@[\\]^_`{|}~", runScriptAndReturnOutput(file, List.of("decode", "eHl6ISMkJSYoKSorLC0uLzo7PD0+P0BbXF1eX2B7fH1+")), "Decode: Symbols");
        Assertions.assertEquals("!  }gggIIT55;qqs!!Gjjb??=~~2$$+;;i::x..4kk,ppnoo", runScriptAndReturnOutput(file, List.of("decode", "ISAgfWdnZ0lJVDU1O3FxcyEhR2pqYj8/PX5+MiQkKzs7aTo6eC4uNGtrLHBwbm9v")), "Decode: All Base64 Characters");
        // Base64 Encode Decode Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("blue", "Oh look a Pascal triangle")), "Invalid Mode");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("encode")), "Encode: Missing String");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("encode", "")), "Encode: Empty String");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("decode")), "Decode: Missing String");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("decode", "")), "Decode: Empty String");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("decode", "hello+world")), "Decode: Length Not Multiple Of 4");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("decode", "hello world=")), "Decode: Invalid Characters");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("decode", "MTIzNDU2Nzg5M===")), "Decode: Too Many Pad Characters At End");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("decode", "MTIzNDU2=Nzg5M==")), "Decode: Pad Characters In Middle");
    }

    /**
     * <a href="https://sampleprograms.io/projects/convex-hull/">Convex Hull</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void convexHull() throws Exception {
        final String file = "ConvexHull.janitor";
        final String bad = "Usage: please provide at least 3 x and y coordinates as separate lists (e.g. \"100, 440, 210\")";
        // Convex Hull Valid Tests
        Assertions.assertEquals("(100, 220)\n(240, 20)\n(180, 120)", runScriptAndReturnOutput(file, List.of("100, 180, 240", "220, 120, 20")), "Sample Input: Triangle");
        Assertions.assertEquals("(100, 240)\n(140, 60)\n(320, 40)\n(480, 200)\n(280, 300)", runScriptAndReturnOutput(file, List.of("100, 140, 320, 480, 280", "240, 60, 40, 200, 300")), "Sample Input: Pentagon");
        Assertions.assertEquals("(20, 200)\n(240, 0)\n(600, 160)\n(360, 320)", runScriptAndReturnOutput(file, List.of("260, 280, 300, 320, 600, 360, 20, 240", "160, 100, 180, 140, 160, 320, 200, 0")), "Sample Input: Cluster");
        Assertions.assertEquals("(0, 0)\n(2, 0)\n(2, 2)\n(0, 2)", runScriptAndReturnOutput(file, List.of("0, 1, 2, 2, 2, 0, 0, 0", "0, 0, 0, 1, 2, 2, 1, 0")), "Points On The Edges And Duplicates"); // not on the website
        // Convex Hull Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("100, 180, 240")), "Missing Y");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("100, 180", "240, 300")), "Invalid Shape");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("100, 180, 240", "240, 60, 40, 200, 300")), "Different Cardinality");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("100, 1A0, 240", "220, 120, 20")), "Invalid Integers");
    }

    /**
     * <a href="https://sampleprograms.io/projects/depth-first-search/">Depth First Search</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void depthFirstSearch() throws Exception {
        final String file = "DepthFirstSearch.janitor";
        final String bad = "Usage: please provide a tree in an adjacency matrix form (\"" + TREE + "\") together with a list of vertex values (\"1, 3, 5, 2, 4\") and the integer to find (\"4\")";
        // Depth First Search Valid Tests
        Assertions.assertEquals("true", runScriptAndReturnOutput(file, List.of(TREE, "1, 3, 5, 2, 4", "1")), "Sample Input: First True");
        Assertions.assertEquals("true", runScriptAndReturnOutput(file, List.of(TREE, "1, 3, 5, 2, 4", "4")), "Sample Input: Last True");
        Assertions.assertEquals("true", runScriptAndReturnOutput(file, List.of(TREE, "1, 3, 5, 2, 4", "5")), "Sample Input: Middle True");
        Assertions.assertEquals("true", runScriptAndReturnOutput(file, List.of("0", "1", "1")), "Sample Input: One True");
        Assertions.assertEquals("false", runScriptAndReturnOutput(file, List.of("0", "1", "6")), "Sample Input: One False");
        Assertions.assertEquals("false", runScriptAndReturnOutput(file, List.of(TREE, "1, 3, 5, 2, 4", "7")), "Sample Input: Many False");
        // Depth First Search Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("", "1, 3, 5, 2, 4", "4")), "Missing Input: Tree");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of(TREE, "", "1")), "Missing Input: Vertex Values");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of(TREE, "1, 3, 5, 2, 4", "")), "Missing Input: Target");
    }

    /**
     * <a href="https://sampleprograms.io/projects/dijkstra/">Dijkstra</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void dijkstra() throws Exception {
        final String file = "Dijkstra.janitor";
        final String bad = "Usage: please provide three inputs: a serialized matrix, a source node and a destination node";
        // Dijkstra Valid Tests
        Assertions.assertEquals("2", runScriptAndReturnOutput(file, List.of(WEIGHTS, "0", "1")), "Sample Input: Routine");
        Assertions.assertEquals("7", runScriptAndReturnOutput(file, List.of(WEIGHTS, "0", "4")), "Way With Several Steps"); // not on the website
        // Dijkstra Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("", "", "")), "Empty Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("1, 0, 3, 0, 5, 1", "1", "2")), "Non-Square Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of(WEIGHTS, "0", "")), "No Destination");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of(WEIGHTS, "", "")), "No Source Or Destination");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of(WEIGHTS, "-1", "2")), "Source Or Destination < 0");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("0, 2, 0, -6, 0, 2, 0, 3, 8, 5, 0, 3, 0, 0, 7, -6, 8, 0, 0, 9, 0, 5, 7, 9, 0", "1", "2")), "Weight < 0");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("0, 2, 0, -6, 0, 2, 0, 3, 8, 5, 0, 3, 0, 0, 7, -6, 8, 0, 0, 9, 0, 5, 7, 9, 0", "1", "10")), "Source Or Destination > Number Of Vertices");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of(WEIGHTS, "1", "10")), "Destination > Number Of Vertices, Valid Weights"); // not on the website
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("0, 0, 0, 0", "0", "1")), "No Way");
    }

    /**
     * <a href="https://sampleprograms.io/projects/fraction-math/">Fraction Math</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void fractionMath() throws Exception {
        final String file = "FractionMath.janitor";
        final String bad = "Usage: ./fraction-math operand1 operator operand2";
        // Fraction Math Valid Tests
        Assertions.assertEquals("22/15", runScriptAndReturnOutput(file, List.of("2/3", "+", "4/5")), "Sample Input: Addition");
        Assertions.assertEquals("8/15", runScriptAndReturnOutput(file, List.of("2/3", "*", "4/5")), "Sample Input: Multiplication");
        Assertions.assertEquals("-2/15", runScriptAndReturnOutput(file, List.of("2/3", "-", "4/5")), "Sample Input: Subtraction");
        Assertions.assertEquals("5/6", runScriptAndReturnOutput(file, List.of("2/3", "/", "4/5")), "Sample Input: Division");
        Assertions.assertEquals("0", runScriptAndReturnOutput(file, List.of("2/3", "==", "4/5")), "Sample Input: Equals");
        Assertions.assertEquals("0", runScriptAndReturnOutput(file, List.of("2/3", ">", "4/5")), "Sample Input: Greater Than");
        Assertions.assertEquals("1", runScriptAndReturnOutput(file, List.of("2/3", "<", "4/5")), "Sample Input: Less Than");
        Assertions.assertEquals("0", runScriptAndReturnOutput(file, List.of("2/3", ">=", "4/5")), "Sample Input: Greater Than Equals");
        Assertions.assertEquals("1", runScriptAndReturnOutput(file, List.of("2/3", "<=", "4/5")), "Sample Input: Less Than Equals");
        Assertions.assertEquals("1", runScriptAndReturnOutput(file, List.of("2/3", "!=", "4/5")), "Sample Input: Not Equals");
        Assertions.assertEquals("13/4", runScriptAndReturnOutput(file, List.of("6/2", "+", "1/4")), "Example From The Requirements"); // not on the website
        Assertions.assertEquals("-2/3", runScriptAndReturnOutput(file, List.of("1/2", "/", "-3/4")), "Division By A Negative Number"); // not on the website
        // Fraction Math Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("")), "Empty Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("1/2", "%", "1/3")), "Unknown Operator"); // not on the website
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("1/0", "+", "1/3")), "Denominator 0"); // not on the website
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("1/2", "/", "0/3")), "Division By Zero"); // not on the website
    }

    /**
     * <a href="https://sampleprograms.io/projects/job-sequencing/">Job Sequencing</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void jobSequencing() throws Exception {
        final String file = "JobSequencing.janitor";
        final String bad = "Usage: please provide a list of profits and a list of deadlines";
        // Job Sequencing Valid Tests
        Assertions.assertEquals("50", runScriptAndReturnOutput(file, List.of("25, 15, 10, 5", "3, 1, 2, 2")), "Sample Input One");
        Assertions.assertEquals("40", runScriptAndReturnOutput(file, List.of("20, 15, 10, 5, 1", "2, 2, 1, 3, 3")), "Sample Input Two");
        // Job Sequencing Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("")), "Empty Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("25, 15, 10, 5")), "Missing Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("1, 2, 3, 4", "1, 2, 3, 4, 5")), "Lists Different Lengths");
    }

    /**
     * <a href="https://sampleprograms.io/projects/josephus-problem/">Josephus Problem</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void josephusProblem() throws Exception {
        final String file = "JosephusProblem.janitor";
        final String bad = "Usage: please input the total number of people and number of people to skip.";
        // Josephus Problem Valid Tests
        Assertions.assertEquals("3", runScriptAndReturnOutput(file, List.of("5", "2")), "Sample Input 5, 2");
        Assertions.assertEquals("4", runScriptAndReturnOutput(file, List.of("7", "3")), "Sample Input 7, 3");
        Assertions.assertEquals("11", runScriptAndReturnOutput(file, List.of("41", "4")), "Sample Input 41, 4");
        // Josephus Problem Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("")), "Empty Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("a")), "Invalid Input: Not A Number");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("1")), "Invalid Input: No K");
    }

    /**
     * <a href="https://sampleprograms.io/projects/longest-common-subsequence/">Longest Common Subsequence</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void longestCommonSubsequence() throws Exception {
        final String file = "LongestCommonSubsequence.janitor";
        final String bad = "Usage: please provide two lists in the format \"1, 2, 3, 4, 5\"";
        // Longest Common Subsequence Valid Tests
        Assertions.assertEquals("1, 4, 5, 6", runScriptAndReturnOutput(file, List.of("1, 4, 5, 3, 15, 6", "1, 7, 4, 5, 11, 6")), "Sample Input Same Length");
        Assertions.assertEquals("1, 4, 8, 11, 6", runScriptAndReturnOutput(file, List.of("1, 4, 8, 6, 9, 3, 15, 11, 6", "1, 7, 4, 5, 8, 11, 6")), "Sample Input Different Length");
        // Longest Common Subsequence Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("")), "Empty Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("25 15 10 5")), "Missing Input");
    }

    /**
     * <a href="https://sampleprograms.io/projects/longest-palindromic-substring/">Longest Palindromic Substring</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void longestPalindromicSubstring() throws Exception {
        final String file = "LongestPalindromicSubstring.janitor";
        final String bad = "Usage: please provide a string that contains at least one palindrome";
        // Longest Palindromic Substring Valid Tests
        Assertions.assertEquals("racecar", runScriptAndReturnOutput(file, List.of("racecar")), "Sample Input: One Palindrome");
        Assertions.assertEquals("kayak", runScriptAndReturnOutput(file, List.of("kayak mom")), "Sample Input: Two Palindrome");
        Assertions.assertEquals("step on no pets", runScriptAndReturnOutput(file, List.of("step on no pets")), "Sample Input: Complex Palindrome");
        // Longest Palindromic Substring Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("")), "Empty Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("polip")), "Invalid Input: No Palindromes");
    }

    /**
     * <a href="https://sampleprograms.io/projects/maximum-array-rotation/">Maximum Array Rotation</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void maximumArrayRotation() throws Exception {
        final String file = "MaximumArrayRotation.janitor";
        final String bad = "Usage: please provide a list of integers (e.g. \"8, 3, 1, 2\")";
        // Maximum Array Rotation Valid Tests
        Assertions.assertEquals("29", runScriptAndReturnOutput(file, List.of("3, 1, 2, 8")), "Sample Input No Rotation");
        Assertions.assertEquals("29", runScriptAndReturnOutput(file, List.of("1, 2, 8, 3")), "Sample Input One Rotation");
        Assertions.assertEquals("29", runScriptAndReturnOutput(file, List.of("8, 3, 1, 2")), "Sample Input Many Rotations");
        // Maximum Array Rotation Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("")), "Empty Input");
    }

    /**
     * <a href="https://sampleprograms.io/projects/maximum-subarray/">Maximum Subarray</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void maximumSubarray() throws Exception {
        final String file = "MaximumSubarray.janitor";
        final String bad = "Usage: Please provide a list of integers in the format: \"1, 2, 3, 4, 5\"";
        // Maximum Subarray Valid Tests
        Assertions.assertEquals("1", runScriptAndReturnOutput(file, List.of("1")), "Sample Input: One Element");
        Assertions.assertEquals("6", runScriptAndReturnOutput(file, List.of("1, 2, 3")), "Sample Input: Many Positive Values");
        Assertions.assertEquals("-1", runScriptAndReturnOutput(file, List.of("-1, -2, -3")), "Sample Input: Many Negative Values");
        Assertions.assertEquals("12", runScriptAndReturnOutput(file, List.of("-2, -1, 3, 4, 5")), "Sample Input: Many Negative Followed By Positive Values");
        Assertions.assertEquals("9", runScriptAndReturnOutput(file, List.of("-1, -4, 2, 3, -3, -4, 9")), "Sample Input: Many Alternating Positive And Negative Values");
        // Maximum Subarray Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("")), "Empty Input");
    }

    /**
     * <a href="https://sampleprograms.io/projects/minimum-spanning-tree/">Minimum Spanning Tree</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void minimumSpanningTree() throws Exception {
        final String file = "MinimumSpanningTree.janitor";
        final String bad = "Usage: please provide a comma-separated list of integers";
        // Minimum Spanning Tree Valid Tests
        Assertions.assertEquals("16", runScriptAndReturnOutput(file, List.of(WEIGHTS)), "Sample Input: Routine");
        // Minimum Spanning Tree Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("")), "Empty Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("1, 0, 3, 0, 5, 1")), "Non-Square Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("0, 0, 0, 0")), "Vertices Without Connection"); // not on the website
    }

    /**
     * <a href="https://sampleprograms.io/projects/prime-number/">Prime Number</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void primeNumber() throws Exception {
        final String file = "PrimeNumber.janitor";
        final String bad = "Usage: please input a non-negative integer";
        // Prime Number Valid Tests
        Assertions.assertEquals("composite", runScriptAndReturnOutput(file, List.of("0")), "Sample Input 0");
        Assertions.assertEquals("composite", runScriptAndReturnOutput(file, List.of("1")), "Sample Input 1");
        Assertions.assertEquals("prime", runScriptAndReturnOutput(file, List.of("2")), "Sample Input 2");
        Assertions.assertEquals("composite", runScriptAndReturnOutput(file, List.of("4")), "Sample Input Small Composite");
        Assertions.assertEquals("prime", runScriptAndReturnOutput(file, List.of("7")), "Sample Input Small Prime");
        Assertions.assertEquals("composite", runScriptAndReturnOutput(file, List.of("4011")), "Sample Input Large Composite");
        Assertions.assertEquals("prime", runScriptAndReturnOutput(file, List.of("3727")), "Sample Input Large Prime");
        // Prime Number Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("")), "Empty Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("a")), "Invalid Input: Not A Number");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("6.7")), "Invalid Input: Not An Integer");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("-7")), "Invalid Input: Negative");
    }

    /**
     * <a href="https://sampleprograms.io/projects/roman-numeral/">Roman Numeral</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void romanNumeral() throws Exception {
        final String file = "RomanNumeral.janitor";
        final String bad = "Usage: please provide a string of roman numerals";
        // Roman Numeral Valid Tests
        Assertions.assertEquals("0", runScriptAndReturnOutput(file, List.of("")), "Empty Input");
        Assertions.assertEquals("1", runScriptAndReturnOutput(file, List.of("I")), "Single I");
        Assertions.assertEquals("5", runScriptAndReturnOutput(file, List.of("V")), "Single V");
        Assertions.assertEquals("10", runScriptAndReturnOutput(file, List.of("X")), "Single X");
        Assertions.assertEquals("50", runScriptAndReturnOutput(file, List.of("L")), "Single L");
        Assertions.assertEquals("100", runScriptAndReturnOutput(file, List.of("C")), "Single C");
        Assertions.assertEquals("500", runScriptAndReturnOutput(file, List.of("D")), "Single D");
        Assertions.assertEquals("1000", runScriptAndReturnOutput(file, List.of("M")), "Single M");
        Assertions.assertEquals("25", runScriptAndReturnOutput(file, List.of("XXV")), "Addition");
        Assertions.assertEquals("14", runScriptAndReturnOutput(file, List.of("XIV")), "Subtraction");
        Assertions.assertEquals("Error: invalid string of roman numerals", runScriptAndReturnOutput(file, List.of("XT")), "Invalid Input");
        // Roman Numeral Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
    }

    /**
     * <a href="https://sampleprograms.io/projects/transpose-matrix/">Transpose Matrix</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void transposeMatrix() throws Exception {
        final String file = "TransposeMatrix.janitor";
        final String bad = "Usage: please enter the dimension of the matrix and the serialized matrix";
        // Transpose Matrix Valid Tests
        Assertions.assertEquals("1, 4, 2, 5, 3, 6", runScriptAndReturnOutput(file, List.of("3", "2", "1, 2, 3, 4, 5, 6")), "Sample Input: Routine");
        // Transpose Matrix Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("", "", "1, 2, 3, 4, 5, 6")), "Missing Input: No Columns Or Rows");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("3", "3", "")), "Missing Input: No Matrix");
    }

    /**
     * <a href="https://sampleprograms.io/projects/zeckendorf/">Zeckendorf</a>.
     *
     * @throws Exception on errors
     */
    @Test
    public void zeckendorf() throws Exception {
        final String file = "Zeckendorf.janitor";
        final String bad = "Usage: please input a non-negative integer";
        // Zeckendorf Valid Tests
        Assertions.assertEquals("", runScriptAndReturnOutput(file, List.of("0")), "Zero");
        Assertions.assertEquals("55", runScriptAndReturnOutput(file, List.of("55")), "Small Fibonacci Value");
        Assertions.assertEquals("55, 8, 3, 1", runScriptAndReturnOutput(file, List.of("67")), "Small Non-Fibonacci Value");
        Assertions.assertEquals("10946", runScriptAndReturnOutput(file, List.of("10946")), "Large Fibonacci Value");
        Assertions.assertEquals("10946, 4181, 987, 233, 34, 2", runScriptAndReturnOutput(file, List.of("16383")), "Large Non-Fibonacci Value");
        // Zeckendorf Invalid Tests
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, Collections.emptyList()), "No Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("")), "Empty Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("-2")), "Negative Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("2.6")), "Floating Point Input");
        Assertions.assertEquals(bad, runScriptAndReturnOutput(file, List.of("bad")), "Non-Numeric Input");
    }

    /**
     * <a href="https://sampleprograms.io/projects/file-input-output/">File Input Output</a>.
     * The script writes to the working directory, so the test cleans up behind it.
     *
     * @throws Exception on errors
     */
    @Test
    public void fileInputOutput() throws Exception {
        try {
            Assertions.assertEquals("Hello from Janitor!\nThis is the second line.", runScriptAndReturnOutput("FileInputOutput.janitor"));
            Assertions.assertEquals("Hello from Janitor!\nThis is the second line.\n", Files.readString(OUTPUT_FILE, StandardCharsets.UTF_8));
        } finally {
            Files.deleteIfExists(OUTPUT_FILE);
        }
    }

}
