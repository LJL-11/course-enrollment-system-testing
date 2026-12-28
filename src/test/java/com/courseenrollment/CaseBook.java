package com.courseenrollment;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Load immutable expectations. Record the actual observation before asserting it. */
final class CaseBook {
    private CaseBook() {}

    static Stream<Row> rows(String... files) throws IOException {
        List<Row> cases = new ArrayList<>();
        for (String file : files) {
            Path path = Path.of("combinatorial-testing", "cases", file + ".csv");
            CSVFormat format = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).build();
            try (var reader = Files.newBufferedReader(path, UTF_8); var csv = format.parse(reader)) {
                for (CSVRecord record : csv) {
                    cases.add(new Row(Map.copyOf(record.toMap())));
                }
            }
        }
        return cases.stream();
    }

    static Stream<Row> probes(String pattern) throws IOException {
        return rows("scenarios").filter(row -> row.id().matches(pattern));
    }

    static String yn(boolean value) {
        return value ? "是" : "否";
    }

    static String decimal(double value) {
        return String.format(Locale.ROOT, "%.4f", value);
    }

    record Row(Map<String, String> fields) {
        String get(String name) {
            if (!fields.containsKey(name)) {
                throw new IllegalArgumentException("Unknown field: " + name);
            }
            return fields.get(name);
        }

        String id() {
            return get("id");
        }

        int number(String key) {
            return Integer.parseInt(get(key));
        }

        boolean yes(String key) {
            return switch (get(key)) {
                case "是" -> true;
                case "否" -> false;
                default -> throw new IllegalArgumentException("Expected 是 or 否 for " + key);
            };
        }

        void check(String actual) throws IOException {
            check(actual, "");
        }

        void check(String actual, String detail) throws IOException {
            if (!id().matches("[A-Z]+[0-9]+")) {
                throw new IllegalArgumentException("Invalid case ID " + id());
            }
            Path dir = Files.createDirectories(Path.of("target", "observations"));
            try (var file = Files.newBufferedWriter(dir.resolve(id() + ".csv"), UTF_8);
                 var out = CSVFormat.DEFAULT.print(file)) {
                out.printRecord(id(), actual, detail);
            }
            System.out.println("CASE[" + id() + "] " + actual);
            assertEquals(get("expected"), actual, id());
        }

        @Override
        public String toString() {
            return id() + " " + get("model");
        }
    }
}
