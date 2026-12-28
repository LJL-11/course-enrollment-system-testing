# 组合实验查阅与现场重跑

课堂端独立于 Maven 的应用代码与测试统计。成品中，双击 `00_组合测试查阅.html` 即可离线切换输入、核对覆盖和导出用例。Windows 双击 `00_现场运行.cmd`，其他系统执行 `sh 00_现场运行.sh`，可在本机 Java 17 或 21 上分别运行原版和修复版的同一条真实 JUnit 测试。

## 从源代码组装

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

输出目录应是新的独立位置。组装脚本只从两份构建中取去环境属性的 XML、报告、核对结果和运行用的类，检查两份工程的测试源码和输入是否一致。重新核对全部 365 个测试、补充截图或其他材料后，可重建离线页面与允许访问的材料索引。

```sh
python seminar-demo/verify_live.py ../classroom --all
python seminar-demo/build_site.py --fixed ../fixed --out ../classroom
python seminar-demo/build_runtime.py --out ../classroom --index-only
```

课件、个人实验报告及项目组最终合稿不由脚本生成。发放版中附加的工作簿、截图与源码包属于交付快照，组装脚本重建可运行部分、各模块核对材料和实测数据。

## 组合用例生成与验算

组装脚本会在 08_源码与复现 下另做一个轻量生成包。解压后只要 Python 3.10+ 即可重新生成并在目标目录独立验算输入和取值对。分工材料中，课程筛选和用例生成两个模块都有直接入口。包内 61 条样本及 82 条课程筛选执行对照表来自本轮测试。重生成仅修改导出目录中的输入、预期和覆盖数据，实测记录须由 Java 重新执行。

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

验证全部有效输入的控件和预期、两种列顺序的取值对、58 种独立补测增量、365 个详情的原始值、成员汇总、筛选导出、演示步骤及代表用例的现场执行。脚本只打开本地页面，不执行远程发布。
