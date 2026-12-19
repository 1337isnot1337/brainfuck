import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static java.nio.charset.StandardCharsets.UTF_8;

// javac BrainFuckInterpreter.java InterpreterTest.java && java InterpreterTest
class InterpreterTest {
    private static String run(String program, byte... input) throws Exception {
        InputStream in = System.in;
        PrintStream out = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (PrintStream capture = new PrintStream(bytes, false, UTF_8)) {
            System.setIn(new ByteArrayInputStream(input));
            System.setOut(capture);
            Interpreter.parse(program);
        } finally {
            System.setIn(in);
            System.setOut(out);
        }
        return bytes.toString(UTF_8);
    }

    private static void check(String program, String expected, byte... input) throws Exception {
        if (!expected.equals(run(program, input))) {
            throw new AssertionError("Unexpected output for " + program);
        }
    }

    public static void main(String[] args) throws Exception {
        check(Files.readString(Path.of("hello.bf")), "Hello, World!");
        check("- . + .", "\u00ff\0");
        check("+".repeat(257) + "[-]+++.[+].", "\3\0");
        check("[<+>-]ignored text [++++[.]].", "\0");
        check("++[>+++[>++<-]<-]>>.", "\14");
        check("+++[->+>++<<]>.>.+.", "\3\6\7");
        check("+++[>[-]++++<-]>.", "\4");
        check("++[>+>[-]+++<<-]>.>.", "\2\3");
        check("+++[.-]", "\3\2\1");
        check(",.,.", "\n(input:) \u0080\n(input:) \u00ff", (byte) 128);
        for (String broken : new String[]{"[", "]+", "[[]", "[]]"}) {
            try {
                run(broken);
                throw new AssertionError("Accepted " + broken);
            } catch (IllegalArgumentException expected) {
                // The malformed program must fail before executing.
            }
        }
    }
}
