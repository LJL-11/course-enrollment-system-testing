package classroom;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.awt.Desktop;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static java.nio.charset.StandardCharsets.UTF_8;

/**
 * Loopback-only presentation server. The test index, test classes, case CSVs and the list
 * of public reports are created at build time. The client can select only one existing ID.
 */
public final class Server {
    private final Path runtime;
    private final Path root;
    private final Map<String, Test> tests = new HashMap<>();
    private final Set<String> publicFiles = new HashSet<>();
    private final Semaphore capacity = new Semaphore(2);
    private final String address;
    private final HttpServer http;

    private record Test(String id, String suite, String method, boolean mainOnly) {}
    private final int comparisonCount;

    private void loadTests(String name, boolean mainOnly) throws IOException {
        for (String line : Files.readAllLines(runtime.resolve(name), UTF_8)) {
            String[] cols = line.split("\t", -1);
            if (cols.length != 3 || tests.put(cols[0], new Test(cols[0], cols[1], cols[2], mainOnly)) != null) {
                throw new IOException("Invalid or duplicate entry in " + name);
            }
        }
    }

    private Server(Path runtime, int port) throws Exception {
        this.runtime = runtime;
        root = runtime.getParent();
        loadTests("tests.tsv", false);
        comparisonCount = tests.size();
        loadTests("extended.tsv", true);
        publicFiles.addAll(Files.readAllLines(runtime.resolve("public.txt"), UTF_8));
        if (comparisonCount != 365 || tests.size() != 385 || !publicFiles.contains("00_组合测试查阅.html")) {
            throw new IOException("Incomplete build. Unzip the entire classroom project first.");
        }
        http = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 10);
        address = "127.0.0.1:" + http.getAddress().getPort();
        http.createContext("/", this::handle);
        http.setExecutor(Executors.newFixedThreadPool(8));
    }

    private static String mediaType(String name) {
        String ext = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        return switch (ext) {
            case "html", "htm" -> "text/html; charset=utf-8";
            case "css" -> "text/css; charset=utf-8";
            case "js" -> "text/javascript; charset=utf-8";
            case "csv" -> "text/csv; charset=utf-8";
            case "xml" -> "application/xml; charset=utf-8";
            case "json" -> "application/json; charset=utf-8";
            case "gif", "png" -> "image/" + ext;
            case "jpg", "jpeg" -> "image/jpeg";
            case "svg" -> "image/svg+xml";
            case "txt", "md", "patch" -> "text/plain; charset=utf-8";
            case "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case "pdf" -> "application/pdf";
            case "zip" -> "application/zip";
            default -> "application/octet-stream";
        };
    }

    private static void send(HttpExchange x, int code, String content) throws IOException {
        byte[] bytes = content.getBytes(UTF_8);
        x.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        x.sendResponseHeaders(code, bytes.length);
        x.getResponseBody().write(bytes);
    }

    private static void problem(HttpExchange x, int code, String message) throws IOException {
        send(x, code, "{\"error\":" + Json.text(message) + "}");
    }

    private void handle(HttpExchange x) throws IOException {
        try (x) {
            var headers = x.getResponseHeaders();
            headers.set("Cache-Control", "no-store");
            headers.set("X-Content-Type-Options", "nosniff");
            headers.set("X-Frame-Options", "SAMEORIGIN");
            headers.set("Referrer-Policy", "no-referrer");
            headers.set("Cross-Origin-Resource-Policy", "same-origin");
            String origin = x.getRequestHeaders().getFirst("Origin");
            if (!address.equals(x.getRequestHeaders().getFirst("Host"))
                    || (origin != null && !origin.equals("http://" + address))) {
                problem(x, 403, "仅允许本机演示页访问");
                return;
            }
            String path = x.getRequestURI().getPath();
            boolean get = x.getRequestMethod().equals("GET");
            if (path.equals("/api/run")) {
                if (!x.getRequestMethod().equals("POST")
                        || !"single".equals(x.getRequestHeaders().getFirst("X-Classroom-Run"))) {
                    problem(x, 405, "请从用例详情启动重跑");
                    return;
                }
                byte[] bytes = x.getRequestBody().readNBytes(513);
                Test test = tests.get(new String(bytes, UTF_8));
                if (bytes.length > 512 || test == null) {
                    problem(x, 400, "未知测试编号");
                    return;
                }
                if (!capacity.tryAcquire()) {
                    problem(x, 429, "已有两个用例正在运行，请稍后重试");
                    return;
                }
                try {
                    String result;
                    try {
                        result = runTest(test);
                    } catch (Exception e) {
                        System.err.println("Failed to run " + test.id() + ": " + e.getMessage());
                        problem(x, 500, "运行未完成。请检查 Java 版本和解压目录，已有快照仍可查看。");
                        return;
                    }
                    send(x, 200, result);
                } finally {
                    capacity.release();
                }
                return;
            }
            if (!get && !x.getRequestMethod().equals("HEAD")) {
                problem(x, 405, "不支持的请求");
                return;
            }
            if (path.equals("/api/info")) {
                send(x, 200, "{\"version\":1,\"tests\":" + comparisonCount + ",\"mainTests\":" + tests.size()
                        + ",\"java\":" + Json.text(System.getProperty("java.version")) + "}");
                return;
            }
            String relative = path.equals("/") ? "00_组合测试查阅.html" : path.substring(1);
            if (!publicFiles.contains(relative)) {
                problem(x, 404, "未找到材料，请确认已经解压完整项目");
                return;
            }
            Path file = root.resolve(relative).normalize();
            if (!file.startsWith(root) || !Files.isRegularFile(file) || !file.toRealPath().startsWith(root)) {
                problem(x, 404, "材料不可用");
                return;
            }
            headers.set("Content-Type", mediaType(relative));
            if (relative.equals("00_组合测试查阅.html")) {
                headers.set("Content-Security-Policy", "default-src 'self'; connect-src 'self'; "
                        + "script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; "
                        + "img-src 'self' data: blob:; font-src 'self' data:; object-src 'none'; base-uri 'none'");
            }
            long size = Files.size(file);
            headers.set("Content-Length", Long.toString(size));
            x.sendResponseHeaders(200, get ? size : -1);
            if (get) {
                Files.copy(file, x.getResponseBody());
            }
        }
    }

    private String runTest(Test test) throws Exception {
        long start = System.nanoTime();
        if (test.mainOnly()) {
            String main = run(test, "fixed");
            long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            return "{\"id\":" + Json.text(test.id()) + ",\"main\":" + main
                    + ",\"elapsed\":" + elapsed + "}";
        }
        Callable<String> task = () -> run(test, "baseline");
        var original = new FutureTask<>(task);
        var worker = new Thread(original, "classroom-baseline");
        worker.setDaemon(true);
        worker.start();
        try {
            String fixed = run(test, "fixed");
            String base = original.get();
            long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            return "{\"id\":" + Json.text(test.id()) + ",\"baseline\":" + base
                    + ",\"fixed\":" + fixed + ",\"elapsed\":" + elapsed + "}";
        } catch (ExecutionException e) {
            throw new IOException(e.getCause());
        } finally {
            if (!original.isDone()) {
                original.cancel(true);
            }
            worker.join(3000);
        }
    }

    private String run(Test test, String edition) throws Exception {
        Path work = Files.createTempDirectory("course-test-");
        try {
            Path inputs = Files.createDirectories(work.resolve("combinatorial-testing/cases"));
            try (var files = Files.list(runtime.resolve("cases"))) {
                for (Path item : files.filter(p -> p.toString().endsWith(".csv")).toList()) {
                    Files.copy(item, inputs.resolve(item.getFileName()));
                }
            }
            if (test.mainOnly()) {
                Files.createDirectory(inputs.resolve("extended"));
                Path extra = Path.of("extended", "filter-supplement.csv");
                Files.copy(runtime.resolve("cases").resolve(extra), inputs.resolve(extra));
            }
            String cp = Arrays.asList("seminar.jar", edition + ".jar", "tests.jar", "lib").stream()
                    .map(name -> runtime.resolve(name).toString()
                            + (name.equals("lib") ? java.io.File.separator + "*" : ""))
                    .collect(Collectors.joining(java.io.File.pathSeparator));
            var javaBin = Path.of(System.getProperty("java.home"), "bin", "java");
            var log = work.resolve("process.txt");
            Process child = new ProcessBuilder(javaBin.toString(), "-Dfile.encoding=UTF-8",
                    "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8",
                    "-Dcourse.filter.group=" + (test.mainOnly() ? "all" : "classroom"),
                    "-Duser.language=en", "-Duser.country=US", "-Xmx192m", "-cp", cp,
                    "classroom.Probe", test.id(), test.suite(), test.method())
                    .directory(work.toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
            try {
                child.getOutputStream().close();
                if (!child.waitFor(60, TimeUnit.SECONDS)) {
                    throw new IOException("Timeout running " + edition);
                }
                if (child.exitValue() != 0) {
                    var trace = Files.readString(log, UTF_8);
                    throw new IOException(edition + ": " + trace.substring(0, Math.min(trace.length(), 1500)));
                }
                return Files.readString(work.resolve("result.json"), UTF_8);
            } finally {
                if (child.isAlive()) {
                    child.descendants().forEach(ProcessHandle::destroyForcibly);
                    child.destroyForcibly().waitFor(3, TimeUnit.SECONDS);
                }
            }
        } finally {
            try (var paths = Files.walk(work)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(path);
                }
            } catch (IOException ex) {
                System.err.println("Temporary workspace could not be fully removed: " + ex.getMessage());
            }
        }
    }

    public static void main(String[] args) throws Exception {
        int port = 0;
        boolean browse = true;
        for (String option : args) {
            if (option.equals("--no-browser")) {
                browse = false;
            } else if (option.startsWith("--port=")) {
                port = Integer.parseInt(option.substring(7));
            } else {
                throw new IllegalArgumentException("Use --no-browser or --port=<number>");
            }
        }
        var location = Server.class.getProtectionDomain().getCodeSource().getLocation().toURI();
        var server = new Server(Path.of(location).toRealPath().getParent(), port);
        server.http.start();
        String url = "http://" + server.address + "/";
        System.out.println("Course testing lab  |  Java " + System.getProperty("java.version"));
        System.out.println("Open  " + url + "   (Ctrl+C to stop)");
        if (browse) {
            try {
                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                    Desktop.getDesktop().browse(URI.create(url));
                }
            } catch (Exception e) {
                System.out.println("Copy the local address above into your browser.");
            }
        }
    }
}
