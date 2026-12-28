# 课程筛选组合测试执行记录

本案例由周涛负责组合用例生成，隋咏轩负责课程筛选执行与结果分析。按需求分析、因素与水平、三因素手排、六因素覆盖数组、分组执行、高阶与边界补充组织研讨。

|模型|全组合|Pairwise|两两覆盖|缩减率|
|---|---:|---:|---:|---:|
|3因素|8|4|12/12|50%|
|6因素|64|6|60/60|90.625%|

补充24项用例后，六因素Pairwise的三元覆盖由110/160提高至150/160，高级筛选谓词分支覆盖由23/28提高到28/28。完整课程管理JUnit测试115项均通过。

## 文件

- [分析](course-filter-analysis.md)
- [逐条实测](course-filter-execution.csv)
- [统计汇总](course-filter-summary.csv)
- [独立代码覆盖](course-filter-coverage.csv)
- [两两覆盖见证](../analysis/course-filter-pair-witnesses.csv)
- [补充用例](../cases/filter-supplement.csv)

## 复现方法

在仓库根目录执行：

```sh
python combinatorial-testing/scripts/course_filter_study.py
mvn clean test -Dtest=CourseManagementServiceTest
python combinatorial-testing/scripts/summarize_course_filters.py
```

按组执行时，先运行 `mvn test-compile` 生成测试类及JaCoCo agent，再准备 JUnit Platform Console Standalone 1.9.2、JaCoCo CLI 0.8.11 nodeps，以及 Maven 已下载的 Commons CSV 1.10.0。

```sh
python combinatorial-testing/scripts/run_course_filter_groups.py --junit-console junit-console.jar --jacoco-cli jacoco-cli.jar --commons-csv /path/to/commons-csv-1.10.0.jar --output target/course-filter-runs
python combinatorial-testing/scripts/collect_course_filter_coverage.py target/course-filter-runs combinatorial-testing/results/course-filter-coverage.csv
```

分组报告分别保存在指定输出目录的 full3、pair3、full6、pair6、supplement 和 all 子目录。所有截图和个人研讨材料另交小组。
