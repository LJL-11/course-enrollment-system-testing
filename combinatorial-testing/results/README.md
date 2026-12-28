# 组合测试执行结果

## 课程筛选主案例

隋咏轩负责课程筛选用例执行和结果分析，周涛负责组合用例生成。使用课程管理分支已有的 filter3、filter6 和 FL01–FL04 用例。

|测试范围|全组合|Pairwise|两两覆盖|缩减率|
|---|---:|---:|---:|---:|
|3因素|8|4|12/12|50%|
|6因素|64|6|60/60|90.625%|

本次 CourseManagementServiceTest 的 95 项 JUnit 测试全部通过，其中组合用例独立执行 82 次（72 条全组合和 10 条两两组合），另有 4 条补充探针及 9 项课程管理测试。JaCoCo 类级指令覆盖率为 97%，分支覆盖率为 96%。

## 结果文件

- [逐条执行记录](course-filter-execution.csv)
- [统计汇总](course-filter-summary.csv)
- [研讨分析](course-filter-analysis.md)
- [结果统计脚本](../scripts/summarize_course_filters.py)

## 复现

在仓库根目录执行

```sh
mvn clean test -Dtest=CourseManagementServiceTest
python combinatorial-testing/scripts/summarize_course_filters.py
```

JUnit 报告位于 target/surefire-reports，覆盖率位于 target/site/jacoco。执行中产生的逐条观察数据位于 target/observations。个人报告和运行截图另交小组。
