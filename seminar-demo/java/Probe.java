package classroom;

import org.apache.commons.csv.CSVFormat;
import org.junit.platform.engine.UniqueId;
import org.junit.platform.launcher.core.LauncherFactory;
import org.junit.platform.launcher.listeners.SummaryGeneratingListener;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectUniqueId;
import static org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder.request;

/** Runs in a separate, disposable JVM. JUnit (not the HTTP process) owns the test lifecycle. */
public final class Probe {
    private Probe() {}

    private static final Pattern NAME = Pattern.compile(
            "([A-Za-z0-9_]+)(?:\\(([^)]*)\\)\\[(\\d+)])?");

    // Surefire records template.invocation as e.g. advancedFilters(Row)[17].
    // Recover the full Java type names from the actual class, never from request text.
    private static UniqueId selector(String suite, String descriptor) throws Exception {
        var cls = Class.forName("com.courseenrollment." + suite);
        var m = NAME.matcher(descriptor);
        if (!m.matches()) {
            throw new IllegalArgumentException("Unsupported JUnit display name");
        }
        var candidates = Arrays.stream(cls.getDeclaredMethods())
                .filter(x -> x.getName().equals(m.group(1))).toList();
        if (candidates.size() != 1) {
            throw new IllegalArgumentException("Unknown or overloaded test name");
        }
        Method method = candidates.get(0);
        String types = Arrays.stream(method.getParameterTypes())
                .map(Class::getTypeName).collect(Collectors.joining(", "));
        String signature = method.getName() + "(" + types + ")";
        var id = UniqueId.forEngine("junit-jupiter").append("class", cls.getName());
        if (m.group(3) == null) {
            return id.append("method", signature);
        }
        return id.append("test-template", signature).append("test-template-invocation", "#" + m.group(3));
    }

    public static void main(String[] args) throws Exception {
        String id = args[0];
        var selector = selector(args[1], args[2]);
        var listener = new SummaryGeneratingListener();
        var output = new ByteArrayOutputStream();
        var original = System.out;
        try (var capture = new PrintStream(output, true, UTF_8)) {
            System.setOut(capture);
            var plan = request().selectors(selectUniqueId(selector)).build();
            LauncherFactory.create().execute(plan, listener);
        } finally {
            System.setOut(original);
        }

        var summary = listener.getSummary();
        long passed = summary.getTestsSucceededCount();
        long failed = summary.getTestsFailedCount();
        if (summary.getTestsFoundCount() != 1 || passed + failed != 1 || summary.getContainersFailedCount() != 0
                || summary.getTestsSkippedCount() + summary.getTestsAbortedCount() != 0) {
            throw new IllegalStateException("Expected exactly one test for " + selector + " but ran "
                    + (passed + failed), summary.getFailures().isEmpty() ? null : summary.getFailures().get(0).getException());
        }
        String errorType = "";
        if (failed == 1) {
            var failure = summary.getFailures().get(0).getException();
            if (!(failure instanceof AssertionError)) {
                throw new IllegalStateException("Execution error in " + id, failure);
            }
            errorType = failure.getClass().getSimpleName();
        }
        String trace = "";
        String evidence = "";
        if (id.matches("[A-Z]+\\d+")) {
            Path observation = Path.of("target", "observations", id + ".csv");
            try (var reader = Files.newBufferedReader(observation, UTF_8);
                 var csv = CSVFormat.DEFAULT.parse(reader)) {
                var rows = csv.getRecords();
                if (rows.size() != 1 || !rows.get(0).get(0).equals(id)) {
                    throw new IllegalStateException("Observation does not match the requested row");
                }
                trace = rows.get(0).get(1);
                evidence = rows.get(0).get(2);
            }
        } else if (id.startsWith("02-")) {
            trace = output.toString(UTF_8).lines().filter(s -> s.startsWith(id + " "))
                    .map(s -> s.substring(id.length() + 1)).findFirst().orElseThrow();
        }
        String status = passed == 1 ? "通过" : "失败";
        String response = "{\"status\":" + Json.text(status)
                + ",\"observation\":" + Json.text(trace)
                + ",\"evidence\":" + Json.text(evidence)
                + ",\"errorType\":" + Json.text(errorType)
                + ",\"duration\":" + (summary.getTimeFinished() - summary.getTimeStarted()) + "}";
        Files.writeString(Path.of("result.json"), response, UTF_8);
    }
}
