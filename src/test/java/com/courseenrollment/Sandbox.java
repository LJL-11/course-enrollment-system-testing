package com.courseenrollment;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.StandardOpenOption.APPEND;
import static java.nio.file.StandardOpenOption.CREATE;

/** Isolate code using relative data/ and backups/ directories, including shutdown hooks. */
final class Sandbox {
    private Sandbox() {}

    static String run(Path dir, Class<?> entry, String input, String... args) throws Exception {
        if (!Files.isDirectory(dir) || Files.isSameFile(dir, Path.of("."))) {
            throw new IllegalArgumentException("A separate temporary working directory is required");
        }
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        // On Windows, JDK 21 can redirect both streams using GBK even when file.encoding is UTF-8.
        var cmd = new ArrayList<>(List.of(java, "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8",
                "-Dstderr.encoding=UTF-8", "-Duser.language=en", "-Duser.country=US"));
        // The parent agent dumps at VM exit. Append each completed child session once.
        String agent = ManagementFactory.getRuntimeMXBean().getInputArguments().stream()
                .filter(a -> a.startsWith("-javaagent:") && a.contains("jacoco"))
                .findFirst().orElse(null);
        Path dump = dir.resolve("child.exec");
        if (agent != null) {
            Path source = Path.of(agent.substring("-javaagent:".length(), agent.indexOf('=')));
            Path local = dir.resolve("jacoco-agent.jar");
            if (!Files.exists(local)) {
                Files.copy(source, local);
            }
            cmd.add("-javaagent:jacoco-agent.jar=destfile=child.exec,append=false,"
                    + "sessionid=" + entry.getSimpleName() + ",includes=com.courseenrollment.*");
        }
        String cp = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        cmd.addAll(List.of("-cp", cp, entry.getName()));
        cmd.addAll(List.of(args));
        Path out = dir.resolve("stdout.txt");
        Path err = dir.resolve("stderr.txt");
        Process child = new ProcessBuilder(cmd).directory(dir.toFile()).redirectOutput(out.toFile())
                .redirectError(err.toFile()).start();
        try {
            try (var stdin = child.getOutputStream()) {
                stdin.write(input.getBytes(UTF_8));
            }
            if (!child.waitFor(20, TimeUnit.SECONDS)) {
                throw new IOException("Timed out running " + entry.getSimpleName());
            }
            if (child.exitValue() != 0) {
                throw new IOException("Child failed: " + Files.readString(err, UTF_8));
            }
            if (agent != null) {
                Files.write(Path.of("target", "jacoco.exec"), Files.readAllBytes(dump), CREATE, APPEND);
            }
            return Files.readString(out, UTF_8).replace("\r\n", "\n");
        } finally {
            if (child.isAlive()) {
                child.destroyForcibly().waitFor();
            }
        }
    }
}
