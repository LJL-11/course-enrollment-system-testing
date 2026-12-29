# 组合实验查阅与现场重跑

课堂端独立于 Maven 的应用代码与测试统计。成品中，双击 `00_组合测试查阅.html` 即可离线切换输入、核对覆盖和导出用例。Windows 双击 `00_现场运行.cmd`，其他系统执行 `sh 00_现场运行.sh`，可在本机 Java 17 或 21 上分别运行原版和修复版的同一条真实 JUnit 测试。

主分支 385 项全部通过。原有 365 项用于课堂对照，原版通过 323 项、修复版通过 365 项。主分支新增 20 项可单独查阅和重跑。

## 课堂投影

打开 `01_启动与复现.html`，用“放大演示”进入课程筛选或选课冲突。现场运行时从本机地址打开使用说明，顶部显示“Java 已连接”才可以重跑。直接打开 HTML 只读存档。

| 要展示的现象 | 入口及操作 |
| --- | --- |
| 从两门课缩小到一门 | 进入课程筛选 Q01，按数字 6 选中 Q06。点击“软件测试”，在关键词一行查看命中的“基础”。 |
| 三元覆盖从 68.75% 增至 93.75% | 在“覆盖分析”选择六因素，点击“载入 4 条高阶用例”。F04、F30、F51、F61 依次补上 12、12、9、7 种，累计从 110/160 增至 150/160。 |
| 筛选分支从 23/28 增至 28/28 | 在“用例库”打开“筛选拓展”或直接进入 `#cases/study`。含 14 条边界用例的补充组共 24 条，全部通过。打开 SB09、SB11 对照 5 门和 2 门返回结果。 |
| 同一时间冲突的两种处理结果 | 进入 EN02，比较原版和修复版的人数变化。在本机服务中点击“现场重跑两版”，核对下方的本次结果。 |

- 按 `T` 或点击顶栏日月图标切换暖白和黑金。按 `P` 或点击放大镜聚焦实验区或记录详情。按键不会重置样本、覆盖编辑或本次运行结果。
- 教室投影建议使用浏览器全屏。放大实验区最小宽度为 880 像素，详情对照为 760 像素。更窄的窗口保留正常的纵向布局。
- 录屏可直接在本机地址或离线 HTML 路径后加 `?project=1&theme=paper#lab/Q01` 或 `?project=1&theme=ink#cases/EN02`。链接只切换显示与定位用例，不会自动执行测试。

网页内嵌两张取自小组汇报无字背景的静帧和原有西文字体。中文优先选用本机 Noto Sans SC，缺少该字体时使用系统中文字体。页面无需外部网络资源。

## 按课堂要求核对交付包

在“分工与证据”页打开“按分工验收”，也可直接打开 `10_分工与要求核验.html`。第一部分按分工表链接每个人的用例和实验材料，第二部分区分有效输入、两两样本、另跑样本以及两版实际执行数。测试计划在 `09_测试计划.html`，规则与约束在 `02_模型与判定依据.html`，组内的最终报告与贡献说明另行汇总。

在完整的交付包根目录运行 `python runtime/verify_evidence.py`，或从源码目录运行 `python seminar-demo/verify_evidence.py ../classroom`。两种方式只读核对已保存的报告，无需联网。核对失败会显示异常项并返回非零。重新运行 Java 见下节。

- 用 `runtime/cases` 的唯一编号统计生成数，独立读取两版课堂对照与主分支 JUnit XML 的编号、类、方法、判定与输出。与明细表、缺陷编号以及分模型计数对照。
- 对照三套 JaCoCo XML 和各自的覆盖率明细。校验范围包括项目、包和类，三个层级单独核算。
- 结果见 `07_执行证据/生成与执行核对.csv`。课程筛选 3 因素、6 因素两组各自保留 4 条和 6 条独立抽样执行。生成与实际运行的数量都是每版 250 条，实际两两样本为 61 条。其它 115 项直接断言单独统计。主分支另加 6 条高阶和 14 条边界用例，共 270 条表驱动记录，另有 115 项直接断言。原有 FL01–FL04 仅计一次。

## 从 main 组装

在新的 `main` 克隆根目录执行。准备两个尚未使用的同级目录 `baseline` 和 `classroom`。第一步创建独立的临时工作树，第二步只在其中取回原始业务源码。两个版本共用当前测试与用例。请在工作树创建成功后再继续。

```sh
git worktree add --detach ../baseline HEAD
git -C ../baseline restore --source=0e98747bf543965d30457f0d605f535f740e51a4 --worktree -- src/main
python ../baseline/combinatorial-testing/scripts/run.py baseline --benchmark
python combinatorial-testing/scripts/run.py fixed
python seminar-demo/assemble.py --base ../baseline --fixed . --out ../classroom
python seminar-demo/verify_evidence.py ../classroom
python seminar-demo/verify_live.py ../classroom
```

`run.py baseline`、`run.py fixed` 和对应的现场重跑选用 `classroom` 组，保留原版和修复版同一批 365 个编号。默认 `mvn clean test` 另外运行 20 条课程筛选扩展记录，总计 385 项。组装脚本默认在独立临时目录执行 `python combinatorial-testing/scripts/run.py main`，避免覆盖两份 365 项报告。若已在第三份修复工程中执行 main 并按[分组复现说明](../combinatorial-testing/results/README.md)完成六组实验，可给 assemble.py 添加 `--full ../full`，一并发布去除机器信息的独立报告。准备演示时，在两版的 `run.py` 和组装命令之间勿再运行会清空 `target` 的其他命令。

## 从已发放的两份源码包组装

假定两份源码同级，目录名分别为 baseline 和 fixed。使用 UTF-8，保留整个目录结构。首次构建需 JDK、Maven、Ant 和 Python，版本见[研讨验收](../docs/研讨验收.md)。

```sh
cd baseline
python combinatorial-testing/scripts/run.py baseline --benchmark
cd ../fixed
python combinatorial-testing/scripts/run.py fixed
cd ../baseline
python seminar-demo/assemble.py --fixed ../fixed --out ../classroom
python seminar-demo/verify_live.py ../classroom
```

需 PIT 报告时在原版 run.py 之后、组装之前另运行 `ant mutation`。默认执行器由 Surefire 测试类路径定位依赖，Launcher 取同版本的本地 Maven JAR。若本机没有该 JAR，在原版目录运行 `mvn dependency:get "-Dartifact=org.junit.platform:junit-platform-launcher:1.9.2"`。

输出目录应是新的独立位置。组装脚本从三份构建中提取已去除环境属性的 XML、报告、核对结果和运行用的类，检查两份工程的测试源码和输入是否一致。重新核对 365 项两版对照和 20 项主分支新增测试、补充截图或其他材料后，可重建离线页面与允许访问的材料索引。

```sh
python seminar-demo/verify_live.py ../classroom --all
python seminar-demo/build_site.py --fixed ../fixed --out ../classroom
python seminar-demo/build_runtime.py --out ../classroom --index-only
```

课件、个人实验报告及项目组最终合稿不由脚本生成。发放版中附加的工作簿、截图与源码包属于交付快照，组装脚本重建可运行部分、各模块核对材料和实测数据。

## 组合用例生成与验算

组装脚本会在 08_源码与复现 下另做一个轻量生成包。解压后只要 Python 3.10+ 即可重新生成并在目标目录独立验算输入和取值对。分工材料中，课程筛选和用例生成两个模块都有直接入口。包内保留 61 条样本和 82 条课堂筛选执行对照，另附新增 20 条输入、106 条筛选实测和 6 组独立覆盖率。重生成仅修改导出目录中的输入、预期和覆盖数据，实测记录须由 Java 重新执行。

## 操作

- “组合实验”标题旁可以切换 11 个模型。旋转方阵、切换平铺、点击样本或改动条件。图中每格都有确定的输入。点击课程查看逐项判定。
- “覆盖分析”支持修改样本集合、查看任意两个因素的见证编号、检查三元缺口、按实际新增覆盖选择补测行并导出。编辑仅在浏览器内计算，不改动历史记录。
- “用例库”支持按编号、分工、模型、类型和原版状态筛选。UT 为页面查阅编号，原始 JUnit 类与方法保留。单条执行状态与初始快照分开显示。
- “缺陷复测”给出代表用例、诊断、修复和原始证据。“分工与证据”按测试类归属汇总并链接模块材料和报告。
- 快捷键 F 切换全屏，H 打开使用说明，左右键切换样本或演示步骤。按 Esc 可关闭对话框或结束演示。

## 运行边界

`java -jar runtime/seminar.jar --no-browser` 会输出当前本机地址。端口自动分配，也可以传 `--port=8989`。服务不读取账户目录，限本机请求，按生成时列出的文件清单提供报告。POST 只接收白名单中的一个 ID。JUnit Platform 使用固定类和测试方法恢复真实参数化调用，并检查恰有一项完成。两个版本分别启动独立 JVM，使用临时工作目录和原始案例 CSV。超时、异常、跳过和业务断言失败有不同的处理路径。关闭启动窗口或按 Ctrl+C 停止服务。

页面的 11 个模型、用例和断言由本地结果数据生成。前端没有运行时 CDN 或依赖安装步骤。字体取自 Geist 与 Geist Mono，许可随字体和离线页面保留。Java 组件见 [THIRD-PARTY.md](THIRD-PARTY.md)。

## 浏览器复核

这部分只用于开发验收。需要 Node.js 及可解析的 Playwright 和 Chromium，可用环境变量 `TEST_CHROME` 指向本地 Chrome。准备好浏览器后在原版工程中运行。

```sh
node seminar-demo/verify_ui.mjs ../classroom
```

验证全部有效输入的控件和预期、两种列顺序的取值对、58 种独立补测增量、365 个对照详情及 20 个新增详情的原始值、成员汇总、筛选导出、演示步骤、两套主题、投影放大、键盘操作、典型视口下的样本可见性及代表用例的现场执行。脚本只打开本地页面，不执行远程发布。
