# 输入表

每张表是 UTF-8 CSV。`id` 是稳定测试编号，`requirement` 是需求编号，`setup`、`action`、`expected` 依次给出准备、操作和预期。新增输入要先修改生成器和测试，再重新导出和核对。

| 文件 | 编号 | 输入规模与说明 |
| --- | --- | --- |
| filter3.csv | P01–04、E01–08 | P 为单独执行的样本，E 为全量 |
| filter6.csv | Q01–06、F01–64 | Q 为单独执行的样本，F 为全量 |
| [extended/filter-supplement.csv](extended/filter-supplement.csv) | SH301–302、SH601–604、SB01–14 | 主分支新增的 20 条课程筛选用例，课堂 365 项归档单独保留 |
| password.csv | PW01–32 | 口令规则，全部为合成字符串 |
| identity.csv | ID01–04 | 固定新用户名，改变姓氏与邮箱 |
| enrollment.csv | EN01–16 | 入口、满员、重复、冲突 |
| gpa.csv | GP01–16 | 两门课的学分和成绩，附手算式 |
| assignment.csv | AS01–12 | 只保留可达到的作业、考试状态 |
| report.csv | RP01–12 | 两课的人次与平均占用率 |
| persistence.csv | DP01–08 | 合成学生与关系表往返 |
| capacity.csv | CP01–06 | 容量 1、2、30 的最后一席和已满 |
| weekly.csv | WK01–20 | 相对日期、开始时刻和分钟数 |
| scenarios.csv | 42 条具名边界与跨模块场景 | 无组合强度统计 |

`pairwise` 标记输入是否属于样本。P、Q 另跑一次，所以统计抽样执行时，取 `pairwise＝是` 且 `group≠全量复核`。只保留全量复核和有效全组合两组时，得到 198 条模型有效输入。筛选结果按建课顺序比较，避免 HashMap 返回次序影响结论。
