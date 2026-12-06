import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/** Times a fresh compressor JVM, then validates its output independently. */
public class Grader {
    private static final long LIMIT_NANOS = TimeUnit.SECONDS.toNanos(5);

    public static void main(String[] args) throws Exception {
        boolean passed = true;
        if (args.length == 0) {
            for (int i = 2; i <= 17; i++) {
                if (!grade(Path.of("..", "tests", i + ".in"))) passed = false;
            }
        } else {
            for (String input : args) {
                if (!grade(Path.of(input))) passed = false;
            }
        }
        if (!passed) System.exit(1);
    }

    private static boolean grade(Path input) throws Exception {
        Path output = Files.createTempFile("spatial-compression-", ".out");
        try {
            String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
            ProcessBuilder command = new ProcessBuilder(java, "-cp", System.getProperty("java.class.path"), "Main")
                    .redirectInput(input.toFile()).redirectOutput(output.toFile())
                    .redirectError(ProcessBuilder.Redirect.INHERIT);
            long start = System.nanoTime();
            Process process = command.start();
            boolean finished;
            try {
                long remaining = LIMIT_NANOS - (System.nanoTime() - start);
                finished = process.waitFor(Math.max(0, remaining), TimeUnit.NANOSECONDS);
            } finally {
                if (process.isAlive()) {
                    process.destroyForcibly();
                    process.waitFor();
                }
            }
            long elapsed = System.nanoTime() - start;
            System.out.printf("%s  %.3f s%n", input, elapsed / 1e9);
            if (!finished || elapsed > LIMIT_NANOS) {
                System.err.println("[FAIL] Compressor exceeded 5 seconds: " + input);
                return false;
            }
            if (process.exitValue() != 0) {
                System.err.println("[FAIL] Compressor exit code " + process.exitValue() + ": " + input);
                return false;
            }
            try (InputStream model = Files.newInputStream(input); InputStream regions = Files.newInputStream(output)) {
                return Validator.validate(model, regions, input.getFileName().toString(), output.toString());
            }
        } finally {
            Files.deleteIfExists(output);
        }
    }
}
