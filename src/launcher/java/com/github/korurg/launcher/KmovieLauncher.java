package com.github.korurg.launcher;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Stable bootstrap launcher for kmovie.
 *
 * Lives next to versioned {@code kmovie-X.Y.Z.jar} files, picks the numerically newest
 * stable version and starts it with the same Java runtime. The launcher itself never
 * changes when the application updates.
 */
public final class KmovieLauncher {
    private static final Pattern VERSIONED_JAR = Pattern.compile("^kmovie-(\\d+)\\.(\\d+)\\.(\\d+)\\.jar$");

    private KmovieLauncher() {}

    public static void main(String[] args) {
        try {
            Path launcher = Path.of(KmovieLauncher.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path directory = launcher.toAbsolutePath().getParent();
            Path latest = findLatestJar(directory);
            if (latest == null) {
                fail("no kmovie-X.Y.Z.jar found next to " + launcher.getFileName());
                return;
            }
            Process process = new ProcessBuilder(launchCommand(javaExecutable(), latest, args))
                .inheritIO()
                .start();
            System.exit(process.waitFor());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            fail("interrupted while waiting for the application");
        } catch (Exception e) {
            fail("cannot start the application: " + e.getMessage());
        }
    }

    /** Numerically newest stable {@code kmovie-X.Y.Z.jar} in [directory], or null. */
    public static Path findLatestJar(Path directory) throws IOException {
        if (directory == null || !Files.isDirectory(directory)) return null;
        try (Stream<Path> entries = Files.list(directory)) {
            return entries
                .filter(Files::isRegularFile)
                .filter(path -> VERSIONED_JAR.matcher(path.getFileName().toString()).matches())
                .max(KmovieLauncher::compareVersions)
                .orElse(null);
        }
    }

    /** Command line that starts [jar] with [javaExecutable] and forwards [args]. */
    public static List<String> launchCommand(Path javaExecutable, Path jar, String[] args) {
        List<String> command = new ArrayList<>();
        command.add(javaExecutable.toString());
        command.add("-jar");
        command.add(jar.toString());
        for (String arg : args) command.add(arg);
        return List.copyOf(command);
    }

    /** Java executable of the current runtime. */
    public static Path javaExecutable() {
        String binary = System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows")
            ? "java.exe"
            : "java";
        return Path.of(System.getProperty("java.home"), "bin", binary);
    }

    private static int compareVersions(Path left, Path right) {
        Matcher leftMatcher = VERSIONED_JAR.matcher(left.getFileName().toString());
        Matcher rightMatcher = VERSIONED_JAR.matcher(right.getFileName().toString());
        leftMatcher.matches();
        rightMatcher.matches();
        for (int group = 1; group <= 3; group++) {
            int result = Integer.compare(
                Integer.parseInt(leftMatcher.group(group)),
                Integer.parseInt(rightMatcher.group(group))
            );
            if (result != 0) return result;
        }
        return 0;
    }

    private static void fail(String message) {
        System.err.println("kmovie: " + message);
        System.exit(1);
    }
}
