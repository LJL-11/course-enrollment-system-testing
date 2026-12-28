# 生成、验证和计时

Python 脚本只用标准库，按 Python 3.10+ 编写。Java 需要 JDK 17 或 21。依赖版本以根目录 pom.xml 为准，JUnit Jupiter 5.9.2，JaCoCo 0.8.11，PIT 1.15.2，Commons CSV 1.10.0。

| 程序 | 功能 |
| --- | --- |
| design.py | 二元与三元投影、平衡构造、精确或贪心搜索 |
| generate.py | 输出输入、独立预期、模型统计与见证 |
| scenarios.py | 报表、持久化模型及 42 条补充场景 |
| audit.py | 从 CSV 的业务字段复算全量、约束和覆盖，并隔离重新生成 |
| collect.py | 联查 Surefire XML、CaseBook 观测与 JaCoCo 进程，输出结果 |
| issues.py | 维护本地 24 组问题与失败编号映射 |
| run.py | 一次执行生成、构建、核验及快照比对 |
| public-report.xsl | 移除 JUnit XML 的本机环境属性 |
| benchmark.py、FilterBenchmark.java | 独立筛选计时，共 606 个测量点 |

在工程根目录执行。`generate.py` 不传 `--out` 时会重写仓库用例和分析表，可优先输出到临时目录。

```sh
python combinatorial-testing/scripts/generate.py --out target/generated
python combinatorial-testing/scripts/audit.py --source target/generated
python combinatorial-testing/scripts/audit.py
python combinatorial-testing/scripts/run.py baseline --benchmark
```

修复工程最后一行用 `python combinatorial-testing/scripts/run.py fixed`，并自动调用本分支的 `restart.py`。复现脚本每次执行 clean，单独计时和变异分析应放在最后一次 clean 之后。命令和环境说明见[研讨验收](../../docs/研讨验收.md)。
