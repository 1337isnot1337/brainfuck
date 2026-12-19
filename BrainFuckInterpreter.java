import java.util.Arrays;
import java.util.Scanner;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.io.BufferedReader;
import java.io.InputStreamReader;

class Main {
    public static void main(String[] args) throws IOException, InterruptedException {
        System.out.println("Welcome! this will 100% work ");
        System.out.println("Use '!help' to get some info ");
        try (Scanner inputScanner = new Scanner(System.in)) {
            boolean isRunning = true;
            while (isRunning) {
                System.out.print("(enter file name)> ");
                String userInput = inputScanner.nextLine();
                if (userInput.startsWith("!exit")) {
                    isRunning = false;
                    System.out.println("baiii >.<");

                } else if (userInput.startsWith("!help")) {
                    System.out.println(
                            "Welcome! This is a brainfuck interpreter written in java. To get started, at the prompt, just enter the filename of the code you want to run. Or, you can run some commands. \nCommands:\n!exit - exits the program\n!help - displays this help message\n!ex [command] - will run [command] in your native shell");

                } else if (userInput.startsWith("!ex")) {
                    String Command = userInput.replaceFirst("!ex", "");
                    System.out.println("<-- BEGINNING OF SHELL OUTPUT -->\n");
                    ShellExecutor.runCommand(Command);
                    System.out.println("\n<-- END OF SHELL OUTPUT -->");
                } else {
                    String code = BrainfuckReader.getCode(userInput);
                    try {
                        Interpreter.parse(code);
                    } catch (IllegalArgumentException e) {
                        System.err.println(e.getMessage());
                    }
                    System.out.println("");

                }
            }
        }
    }
}

class Interpreter {
    public static void parse(String code) throws IOException {
        // Fold runs and pair brackets once, before any I/O. An unmatched '['
        // stores the previous opening index until we find its closing ']'.
        char[] ops = new char[Math.min(code.length(), 1024)];
        int[] args = new int[ops.length];
        int size = 0, open = -1;
        for (int i = 0; i < code.length(); i++) {
            char op = code.charAt(i);
            // Size the instruction arrays by compiled operations, so large
            // comments and runs do not allocate a slot per source character.
            if (size == ops.length) {
                int next = size + Math.min(size, code.length() - size);
                ops = Arrays.copyOf(ops, next);
                args = Arrays.copyOf(args, next);
            }
            switch (op) {
                case '+': case '-': case '>': case '<':
                    if (size > 0 && ops[size - 1] == '=' && (op == '+' || op == '-')) {
                        args[size - 1] += op == '+' ? 1 : -1;
                        continue;
                    }
                    if (size > 0 && ops[size - 1] == op) {
                        args[size - 1]++;
                        continue;
                    }
                    args[size] = 1;
                    break;
                case '[':
                    args[size] = open;
                    open = size;
                    break;
                case ']':
                    if (open < 0) {
                        throw new IllegalArgumentException("Unmatched ] at offset " + i);
                    }
                    int start = open;
                    open = args[start];
                    if (size == start + 2 && args[start + 1] == 1
                            && (ops[start + 1] == '-' || ops[start + 1] == '+')) {
                        // [-] and [+] both clear a wrapping byte.
                        ops[start] = '=';
                        args[start] = 0;
                        size = start + 1;
                        continue;
                    }
                    if (canScale(ops, args, start + 1, size)) {
                        ops[start] = 'T';
                        op = 'E';
                    }
                    args[start] = size;
                    args[size] = start;
                    break;
                case ',': case '.':
                    break;
                default:
                    continue;
            }
            ops[size++] = op;
        }
        if (open >= 0) {
            throw new IllegalArgumentException("Unmatched [");
        }

        byte[] tape = new byte[1000];
        int pointer = 0, scale = 1;
        for (int pc = 0; pc < size; pc++) {
            switch (ops[pc]) {
                case '>': pointer += args[pc]; break;
                case '<': pointer -= args[pc]; break;
                case '+': tape[pointer] += scale * args[pc]; break;
                case '-': tape[pointer] -= scale * args[pc]; break;
                case '=': tape[pointer] = (byte) args[pc]; break;
                case 'T':
                    if (tape[pointer] == 0) pc = args[pc];
                    else scale = tape[pointer] & 0xff;
                    break;
                case 'E': scale = 1; break;
                case '.': System.out.print((char) (tape[pointer] & 0xff)); break;
                case ',':
                    System.out.print("\n(input:) ");
                    tape[pointer] = (byte) System.in.read();
                    break;
                case '[':
                    if (tape[pointer] == 0) pc = args[pc];
                    break;
                case ']':
                    if (tape[pointer] != 0) pc = args[pc];
                    break;
            }
        }
    }

    // A loop like [->>>+<<<] returns to its starting cell and consumes
    // one unit per trip. Apply its increments in one pass. Repeated
    // assignments also need just one pass, but mixing the two could
    // overwrite a sum, so leave those loops alone.
    private static boolean canScale(char[] ops, int[] args, int start, int end) {
        int offset = 0, change = 0;
        boolean adds = false, assigns = false;
        for (int i = start; i < end; i++) {
            switch (ops[i]) {
                case '>': offset += args[i]; break;
                case '<': offset -= args[i]; break;
                case '+': case '-':
                    if (offset == 0) change += ops[i] == '+' ? args[i] : -args[i];
                    else adds = true;
                    break;
                case '=':
                    if (offset == 0) return false;
                    assigns = true;
                    break;
                default: return false;
            }
        }
        return offset == 0 && change == -1 && !(adds && assigns);
    }
}

class BrainfuckReader {
    public static String getCode(String fileName) {
        try {
            return Files.readString(new File(fileName).toPath());
        } catch (Exception err) {
            System.err.println(err);
        }
        return "";
    }
}

class ShellExecutor {
    public static void runCommand(String command) throws IOException, InterruptedException {
        ProcessBuilder processBuilder;
        String os = System.getProperty("os.name").toLowerCase();
        if (os.contains("win")) {
            processBuilder = new ProcessBuilder("cmd.exe", "/c", command);
        } else {
            processBuilder = new ProcessBuilder("bash", "-c", command);
        }

        Process process = processBuilder.start();
        process.waitFor();

        try (BufferedReader processReader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = processReader.readLine()) != null) {
                System.out.println(line);
            }
        }
        try (BufferedReader errorReader = new BufferedReader(new InputStreamReader(process.getErrorStream()))) {
            String line;
            while ((line = errorReader.readLine()) != null) {
                System.err.println(line);
            }
        }
    }

}
