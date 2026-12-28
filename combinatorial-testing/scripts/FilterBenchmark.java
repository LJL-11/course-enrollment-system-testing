import com.courseenrollment.model.Course;
import com.courseenrollment.service.CourseManagementService;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Single-threaded service latency sample, not a throughput or concurrency benchmark. */
public final class FilterBenchmark {
    private static final int WARMUP = 30;
    private static final int RUNS = 101;

    private static void add(CourseManagementService db, String name, String about, String major,
                            int level, int credits, int left, String teacher) {
        var c = db.createCourse(name, about, major, level, credits, 2, teacher);
        for (int i = left; i < 2; i++) {
            c.incrementEnrollment();
        }
    }

    private static CourseManagementService catalogue(int n) {
        var db = new CourseManagementService();
        for (int i = 0; i < n / 5; i++) {
            add(db, "软件测试", "基础知识与测试方法", "计算机", 1, 3, 1, "王宁");
            add(db, "操作系统", "进程与存储", "计算机", 2, 3, 0, "陈林");
            add(db, "离散数学", "命题逻辑与图论", "计算机", 1, 2, 0, "王宁");
            add(db, "数学分析", "函数与极限", "数学", 2, 3, 0, "陈林");
            add(db, "数论基础", "整数与同余", "数学", 1, 2, 2, "李晨");
        }
        return db;
    }

    private static double quantile(long[] values, double p) {
        return values[(int) Math.ceil(values.length * p) - 1] / 1_000_000.0;
    }

    private static void run(CourseManagementService db, int n, String id, Map<String, Object> query, int wanted) {
        long[] times = new long[RUNS];
        for (int i = -WARMUP; i < RUNS; i++) {
            long start = System.nanoTime();
            List<Course> result = db.getCoursesWithAdvancedFilters(query);
            long elapsed = System.nanoTime() - start;
            if (result.size() != wanted) {
                throw new AssertionError("Invalid benchmark result: " + id + "/" + n);
            }
            if (i >= 0) {
                times[i] = elapsed;
            }
        }
        for (int i = 0; i < times.length; i++) {
            System.out.printf(Locale.ROOT, "%s,%d,%d,%d,%d%n", id, n, i + 1, wanted, times[i]);
        }
        Arrays.sort(times);
        System.err.printf(Locale.ROOT, "%s: n=%d p50=%.4f ms p95=%.4f ms%n",
                id, n, quantile(times, .50), quantile(times, .95));
    }

    public static void main(String[] args) {
        System.out.println("case_id,courses,run,hits,elapsed_ns");
        for (int n : new int[]{100, 1000, 10000}) {
            var db = catalogue(n);
            run(db, n, "Q01", Map.of("major", "计算机", "credits", 3, "availableOnly", false), 2*n/5);
            run(db, n, "Q06", Map.of("major", "计算机", "credits", 3, "availableOnly", true,
                    "instructor", "王", "searchQuery", "基础"), n/5);
        }
    }
}
