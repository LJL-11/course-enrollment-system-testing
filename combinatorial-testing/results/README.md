# 课程筛选组合测试执行记录

本案例由周涛负责组合用例生成，隋咏轩负责课程筛选执行与结果分析。按需求分析、因素与水平、三因素手排、六因素覆盖数组、分组执行、高阶与边界补充组织研讨。

|模型|全组合|Pairwise|两两覆盖|缩减率|
|---|---:|---:|---:|---:|
|3因素|8|4|12/12|50%|
|6因素|64|6|60/60|90.625%|

六因素 Pairwise 加入4条高阶用例后，三元覆盖由110/160提高至150/160。独立运行24条补充用例时，高级筛选谓词的28个分支全部覆盖。完整课程管理JUnit测试115项均通过。

## 研讨设计思路

### 1. 分析测试需求

以高级课程筛选为主案例。专业、年级、学分等条件分别匹配，多个条件共同输入时取交集。开启只看有位时排除满员课程，省略条件时不进行相应限制，交集为空时返回空列表。先根据业务规则明确预期，再设计输入。固定五门课程，每次测试重新建课，容量均为2，余量覆盖0、1、2。

### 2. 等价类划分、因素与水平

|因素|0水平|1水平|补充验证|
|---|---|---|---|
|A 专业|计算机|数学|未知专业|
|B 学分|2|3|0、-1、1、4|
|C 只看有位|否|是|余量0、1、2|
|D 年级|不限|1|0、2、3|
|E 教师|不限|王|未知教师|
|F 关键词|不限|基础|空串、未知词、描述、教师、课程编号|

三因素模型使用 A、B、C，六因素模型加入 D、E、F。条件可以同时输入，空查询结果属于有效业务结果，两种模型分别有8和64条有效全组合。边界查询结合固定课程目录确定预期。例如 P02 先按计算机专业和3学分筛出软件测试、操作系统，再开启只看有位。操作系统已满员，预期只剩软件测试。

### 3. 三因素手排

三个二水平因素全组合数为 2³ = 8。手工构造以下四条用例。

|编号|A|B|C|预期结果|
|---|---:|---:|---:|---|
|P01|0|0|0|离散数学|
|P02|0|1|1|软件测试|
|P03|1|0|1|数论基础|
|P04|1|1|0|数学分析|

逐对检查 AB、AC、BC，每对因素的00、01、10、11均出现，覆盖 C(3,2)×4 = 12 种两两取值组合。全组合从8条减少到4条，缩减率50%。

### 4. 六因素覆盖数组

加入三个因素后，全组合数为 2⁶ = 64，需覆盖 C(6,2)×4 = 60 种两两取值组合。构造平衡六行二值覆盖数组，逐对核验覆盖见证。

|编号|A|B|C|D|E|F|预期结果|
|---|---:|---:|---:|---:|---:|---:|---|
|Q01|0|1|0|0|0|0|软件测试、操作系统|
|Q02|1|0|1|1|1|0|无|
|Q03|1|0|1|0|0|1|数论基础|
|Q04|1|1|0|1|1|1|无|
|Q05|0|0|0|1|0|0|离散数学|
|Q06|0|1|1|0|1|1|软件测试|

以专业和学分为例，Q05、Q01、Q02、Q04 分别覆盖 00、01、10、11。六条用例覆盖60种两两取值组合，缩减率90.625%。[两两覆盖见证表](../analysis/course-filter-pair-witnesses.csv)记录每组交互对应的用例编号。

### 5. 实际执行与结果分析

JUnit参数化读取用例，调用高级筛选方法，核对完整课程名单，记录命中数量，并检查筛选后课程总数仍为5。三因素全组合、三因素Pairwise、六因素全组合、六因素Pairwise、补充用例及完整课程管理测试分别在独立JVM运行，保存JUnit和JaCoCo报告。

|组别|通过/总数|筛选谓词指令覆盖|筛选谓词分支覆盖|
|---|---|---|---|
|三因素全组合|8/8|67/129|12/28|
|三因素Pairwise|4/4|67/129|12/28|
|六因素全组合|64/64|129/129|23/28|
|六因素Pairwise|6/6|129/129|23/28|
|补充用例|24/24|129/129|28/28|
|完整课程管理|115/115|129/129|28/28|

### 6. 高阶交互及边界扩展

- 三因素Pairwise三元覆盖为4/8，补充E02、E08对应的空结果场景后达到6/8。
- 六因素Pairwise三元覆盖为110/160。选取F04、F30、F51、F61四条高阶用例后，提升到150/160（93.75%）。
- 补充学分、年级、余量边界和关键词、教师、课程编号等查询场景，检查可选条件的缺省情况及不同字段的匹配路径。
- 六因素Pairwise与全组合的筛选谓词代码覆盖相同。六因素模型始终传入专业、学分和余位条件，也只用“基础”搜索。补充组通过省略这些条件及按教师、课程编号搜索，覆盖了剩余5个分支。

详细设计依据和数据见[课堂研讨分析](course-filter-analysis.md)。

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
