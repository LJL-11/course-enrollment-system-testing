---
name: "在线选课系统组合测试"
description: "用暖白宣纸与石墨黑金呈现同一次选课实验，从输入方块追到测试断言和复测报告。"
colors:
  paper-accent: "#8c571b"
  paper-accent-text: "#fffefa"
  paper-accent-hover: "#734411"
  paper-accent-pressed: "#563709"
  paper-focus: "#744009"
  paper-tint: "#f4ead7"
  paper-tint-strong: "#ead7b5"
  paper-tint-ink: "#61390b"
  paper-sample: "#39434a"
  paper-sample-fill: "#535e65"
  paper-pass: "#754b14"
  paper-danger: "#a53a32"
  paper-danger-fill: "#f8e6df"
  paper-danger-dot: "#ba4535"
  paper-bg: "#faf9f6"
  paper-panel: "#fffefa"
  paper-stage: "#f5f4ef"
  paper-shell: "#f6f5f0"
  paper-mid: "#f2f1ec"
  paper-raised: "#eae9e3"
  paper-line: "#d4d3ca"
  paper-text: "#181c21"
  paper-secondary: "#3e464a"
  paper-muted: "#555e63"
  ink-accent: "#f1cc90"
  ink-accent-text: "#201a11"
  ink-accent-hover: "#ffdfa8"
  ink-accent-pressed: "#dfb779"
  ink-focus: "#ffdf9f"
  ink-tint: "#393126"
  ink-tint-strong: "#54432c"
  ink-tint-ink: "#ffe4b7"
  ink-sample: "#dee2e3"
  ink-sample-fill: "#c5ced2"
  ink-pass: "#efd5a8"
  ink-danger: "#f49b8e"
  ink-danger-fill: "#422d2c"
  ink-danger-dot: "#ee897a"
  ink-bg: "#101316"
  ink-panel: "#1b1f23"
  ink-stage: "#14181c"
  ink-shell: "#14181d"
  ink-mid: "#23282d"
  ink-raised: "#2d3338"
  ink-line: "#3e4448"
  ink-text: "#fffefa"
  ink-secondary: "#e1e1de"
  ink-muted: "#b8bdbe"
typography:
  display:
    fontFamily: "Geist, \"Noto Sans SC\", \"Microsoft YaHei UI\", \"PingFang SC\", \"Noto Sans CJK SC\", \"Microsoft YaHei\", sans-serif"
    fontSize: "clamp(31px, 2.9vw, 48px)"
    fontWeight: 725
    lineHeight: 1.36
    letterSpacing: "0.005em"
  headline:
    fontFamily: "Geist, \"Noto Sans SC\", \"Microsoft YaHei UI\", \"PingFang SC\", \"Noto Sans CJK SC\", \"Microsoft YaHei\", sans-serif"
    fontSize: "clamp(28px, 2.35vw, 42px)"
    fontWeight: 725
    lineHeight: 1.36
    letterSpacing: "0.005em"
  title:
    fontFamily: "Geist, \"Noto Sans SC\", \"Microsoft YaHei UI\", \"PingFang SC\", \"Noto Sans CJK SC\", \"Microsoft YaHei\", sans-serif"
    fontSize: "clamp(18px, 1.3vw, 23px)"
    fontWeight: 660
    lineHeight: 1.36
  body:
    fontFamily: "Geist, \"Noto Sans SC\", \"Microsoft YaHei UI\", \"PingFang SC\", \"Noto Sans CJK SC\", \"Microsoft YaHei\", sans-serif"
    fontSize: "15px"
    fontWeight: 430
    lineHeight: 1.56
  label:
    fontFamily: "\"Geist Mono\", Consolas, monospace"
    fontSize: "clamp(15px, 1.13vw, 19px)"
    fontWeight: 650
    lineHeight: 1.56
  status:
    fontFamily: "Geist, \"Noto Sans SC\", \"Microsoft YaHei UI\", \"PingFang SC\", \"Noto Sans CJK SC\", \"Microsoft YaHei\", sans-serif"
    fontSize: "14px"
    fontWeight: 560
    lineHeight: 1.56
  table:
    fontFamily: "Geist, \"Noto Sans SC\", \"Microsoft YaHei UI\", \"PingFang SC\", \"Noto Sans CJK SC\", \"Microsoft YaHei\", sans-serif"
    fontSize: "14px"
    fontWeight: 430
    lineHeight: 1.6
  action:
    fontFamily: "Geist, \"Noto Sans SC\", \"Microsoft YaHei UI\", \"PingFang SC\", \"Noto Sans CJK SC\", \"Microsoft YaHei\", sans-serif"
    fontSize: "14px"
    fontWeight: 680
    lineHeight: 1.56
  detail-count:
    fontFamily: "Geist, \"Noto Sans SC\", \"Microsoft YaHei UI\", \"PingFang SC\", \"Noto Sans CJK SC\", \"Microsoft YaHei\", sans-serif"
    fontSize: "24px"
    fontWeight: 690
    lineHeight: 1.52
rounded:
  fact: "6px"
  control: "7px"
  row: "8px"
  sample: "9px"
  verdict: "11px"
  board: "12px"
spacing:
  inline: "7px"
  action: "9px"
  samples: "12px"
  section: "16px"
  inset: "clamp(18px, 1.85vw, 32px)"
  gutter: "clamp(22px, 4vw, 82px)"
components:
  button-primary:
    backgroundColor: "{colors.paper-accent}"
    textColor: "{colors.paper-accent-text}"
    rounded: "{rounded.control}"
    typography: "{typography.action}"
    padding: "0 17px"
  button-primary-hover:
    backgroundColor: "{colors.paper-accent-hover}"
  button-primary-active:
    backgroundColor: "{colors.paper-accent-pressed}"
  button-primary-ink:
    backgroundColor: "{colors.ink-accent}"
    textColor: "{colors.ink-accent-text}"
    rounded: "{rounded.control}"
    typography: "{typography.action}"
    padding: "0 17px"
  button-secondary:
    backgroundColor: "{colors.paper-raised}"
    textColor: "{colors.paper-text}"
    rounded: "{rounded.control}"
    padding: "0 17px"
  button-tool:
    textColor: "{colors.paper-secondary}"
    rounded: "{rounded.control}"
    height: "38px"
    padding: "0 12px"
  button-tool-selected:
    backgroundColor: "{colors.paper-tint}"
    textColor: "{colors.paper-accent}"
  navigation-current:
    textColor: "{colors.paper-accent}"
  search:
    backgroundColor: "{colors.paper-panel}"
    textColor: "{colors.paper-text}"
    rounded: "{rounded.control}"
    height: "42px"
    padding: "0 13px"
  option-selected:
    backgroundColor: "{colors.paper-tint-strong}"
    textColor: "{colors.paper-tint-ink}"
    rounded: "{rounded.control}"
    padding: "3px 2px"
  board:
    backgroundColor: "{colors.paper-panel}"
    textColor: "{colors.paper-text}"
    rounded: "{rounded.board}"
  sample:
    backgroundColor: "{colors.paper-panel}"
    textColor: "{colors.paper-text}"
    rounded: "{rounded.sample}"
    height: "clamp(61px, 7.8vh, 84px)"
    padding: "0 clamp(12px, 1.1vw, 19px)"
  sample-selected:
    backgroundColor: "{colors.paper-tint}"
    textColor: "{colors.paper-accent}"
    rounded: "{rounded.sample}"
  sample-projected:
    backgroundColor: "{colors.paper-accent}"
    textColor: "{colors.paper-accent-text}"
    rounded: "{rounded.control}"
  sample-id:
    typography: "{typography.label}"
  course-hit:
    backgroundColor: "{colors.paper-tint}"
    textColor: "{colors.paper-tint-ink}"
    rounded: "{rounded.row}"
    padding: "8px"
  fact:
    backgroundColor: "{colors.paper-shell}"
    textColor: "{colors.paper-secondary}"
    rounded: "{rounded.fact}"
    padding: "5px 10px"
  status-failed:
    textColor: "{colors.paper-danger}"
    typography: "{typography.status}"
  status-passed:
    textColor: "{colors.paper-pass}"
    typography: "{typography.status}"
  verdict:
    backgroundColor: "{colors.paper-line}"
    textColor: "{colors.paper-text}"
    rounded: "{rounded.verdict}"
  verdict-failed:
    backgroundColor: "{colors.paper-danger-fill}"
    textColor: "{colors.paper-text}"
    padding: "15px"
  verdict-passed:
    backgroundColor: "{colors.paper-tint}"
    textColor: "{colors.paper-text}"
    padding: "15px"
  verdict-ink:
    backgroundColor: "{colors.ink-line}"
    textColor: "{colors.ink-text}"
    rounded: "{rounded.verdict}"
---

# 在线选课系统组合测试界面设计

## Overview

**课堂演示中的组合方阵**

讲解者从 Q01 切到 Q06，听众要看清哪几个条件变了，为什么只剩一门课。金色方块标出当前输入，引线指向全量编号。沿着同一组编号，可以从方阵找到样本、命中课程和原始断言。

暖白宣纸沿用课件里的淡墨山水，石墨黑金沿用暗底上的香槟金波纹。远山留在页边，表格、课程和返回值落在实色面板上。课堂投影放大关键数字，课后查阅保留逐项核对所需的细节。

- 一次只突出一个输入，其他样本保留可辨认的灰阶。
- 编号、条件、命中结果和执行记录相互对应。
- 每个结论都能回查输入、预期、实测值和报告。

## Colors

默认主题为暖白宣纸（`paper`）。石墨黑金（`ink`）提高了暗底上样本和标注的亮度。两套主题用相同的图标和文字表达判定。颜色名以主题名为前缀，立体方块各面另按光照方向着色。

| 用途 | 暖白宣纸 | 石墨黑金 |
| --- | --- | --- |
| 当前输入、主操作、导航下划线 | 古铜金，主按钮用暖白字 | 香槟金，主按钮用深墨字 |
| 选中的条件、命中的课程 | 浅金底配棕字 | 棕金底配浅金字 |
| 其余两两样本 | 板岩灰，方块顶面稍亮 | 银灰，侧面压暗 |
| 其余组合、次要说明 | 雾灰方块与灰黑字 | 半透明石墨方块与浅灰字 |
| 通过与失败 | 棕金勾与砖红叉 | 浅金勾与珊瑚红叉 |

**选中状态**　方阵里只有当前格用金色。切换主题时，图例、平铺格和立体方块一起换色。平铺视图中的原版失败另加红点，详情保留“失败”文字和叉形图标。

## Typography

界面内嵌 Geist 和 Geist Mono。中文依次使用本机的 Noto Sans SC、微软雅黑 UI、苹方等字体。标题靠字重拉开层级，正文字距自然，测试类名、方法名和长返回值可在面板内折行。

- 普通页标题和区域标题分别使用 `headline` 和 `title`。投影实验页使用 `display`，矮屏演示先压缩间距。
- 正文和表格使用等宽数字（`tabular-nums`）。样本编号、二进制编码和方法名使用等宽字体，保留前导零。
- 投影详情把原版与修复版的人数变化单列一行（24px），状态文字放大到 18px。筛选结果中，命中数的字号大于课程总数和单位的字号。

**统计口径**　分母要写清统计对象。六因素示例中，“6 / 64 条”表示从 64 条有效输入中选了 6 条，“60 / 60 个取值对”表示 60 个可行的二元取值对全部得到覆盖。两者都不表示测试通过率。

## Layout

实验区居中，最大宽度为 1600px。输入、方阵和结果共用一个外框，样本在下方依次排列。窗口变矮时先减小标题和行间留白，给图例、编码和命中数留出位置。

| 可用宽度 | 排列与阅读顺序 |
| --- | --- |
| 880px 及以上 | 左侧输入，中间方阵，右侧结果。宽屏三栏分别占 26%、44%、30%，收窄时给结果栏多留空间。 |
| 641–879px | 输入与方阵并排，结果横跨下一行。输入下方的命中摘要可跳到完整结果。 |
| 640px 及以下 | 先看方阵和编号，再看双列条件、编码与摘要，接着看单列课程和双列样本。用例表改为逐条显示，明确标出“原版”和“复测”。宽矩阵在自身区域内横向滚动。 |

### 课堂投影

投影放大默认关闭。浏览器窗口宽度达到 880px 时，实验页显示放大按钮。详情的放大按钮在窗口宽度达到 760px 时显示。按 `P` 在实验页或已打开的详情中切换。按 `T` 切换主题，关闭详情后可按 `F` 控制浏览器全屏。输入文字时不触发这些快捷键。

- 放大实验页会收起顶栏、页脚提示和样本小柱，放大条件、编号、课程名和命中数。当前样本改用纯金色底，仍可选择其他输入。
- 放大用例详情时，预期横跨首行，原版和修复版在下方并排。当前输入与已有的现场运行结果保持不变。窗口低于相应宽度时使用常规布局。
- 在离线查阅页文件名后加 `?project=1&theme=paper#lab/Q01` 可直接投影课程筛选。加 `?project=1&theme=ink#cases/EN02` 可打开黑金主题的冲突用例。重新载入时按链接恢复主题和放大设置。

### 配套材料

独立材料页用深色页眉，正文白底墨字，最大宽度为 1150px，行高为 1.75。窄屏下表格可以单独滚动。打印使用 A4 纸，隐藏导航与操作按钮，重复表头，保留判定文字和代码。

## Elevation & Depth

常规面板用实色和细分隔线区分区域。模型菜单与短暂提示才使用柔和阴影。详情打开后遮住背景并在内部滚动，投影中的用例详情直接以当前主题的山水底图衬托。

方阵采用正交投影。先画远处的格子，再画样本与当前格，减淡前排的遮挡。方块顶面亮、侧面暗，下方两圈细金线呼应课件水纹。选中时短暂转向目标（460ms），拖动或键盘聚焦方阵时保留手动视角。系统偏好减少动态效果时直接显示结果。

**编号位置**　当前格即使在方阵内部，也要能顺着引线找到编号。标注避开上方的视图切换按钮和下方的图例。

## Shapes

常规桌面上，实验面板用大圆角（12px），样本用中圆角（9px），按钮、选项和搜索框用小圆角（7px）。同一条件的选项共用一块底色，课程行用浅底区分命中。平铺格右上角的实心圆点标记原版失败。工具、课程和判定图标均采用随文字变色的内嵌 SVG。

## Components

### 导航、操作与焦点

当前导航项用强调色和底线标识。离线主按钮显示“执行对照 Q01”，连接本机 Java 后显示“现场重跑 Q01”。悬停和按下分别改变底色，禁用时降低不透明度。搜索框支持按编号、课程、方法或返回值查找，导出沿用当前筛选集合。

键盘焦点通常使用外移 3px 的 2px 描边。方阵描边向内收，搜索框聚焦时改变外框颜色。打开详情时焦点落到关闭按钮。方阵聚焦时，左右键逐条切换全量输入，上下键旋转，`Home` 恢复视角，回车打开记录。切换到平铺可逐格选择内部输入。

### 输入、方阵和课程

六因素筛选按专业、学分、余位、级别、教师、关键词排列。相邻两位编码组成一条轴的坐标，形成 4 × 4 × 4 方阵。调整选项或点选方块时，编码、全量编号、对应样本和右侧结果一起更新。全量输入被抽中时，F 编号旁会出现对应的 Q 编号。样本与全量记录使用相同输入，分别保留各自的执行结果。三因素筛选使用 2 × 2 × 2 方阵，其他模型平铺满足约束的输入。

| 课堂记录 | 编码 | 可以从界面核对的变化 |
| --- | --- | --- |
| F17 / Q01 | `010000` | 计算机专业、3 学分，命中《软件测试》和《操作系统》。 |
| F28 / Q06 | `011011` | 再要求有余位、教师姓名含“王”、关键词含“基础”。《软件测试》的简介含“基础知识与测试方法”，只有这门课命中。 |
| F09 | `001000` | 计算机专业、2 学分、仅有余位。《离散数学》已满员，命中数为零，实测与预期一致。 |

点开课程可按因素逐项核对要求、课程属性与判定。命中列表取自 Java 接口的执行快照。条件解释可以随选择更新，存档中的返回值保持原样。

### 覆盖分析

选中的两列从表头到单元格都使用金色系底纹。每个取值对列出能证明它已被覆盖的用例编号。暂未覆盖的有效组合显示“缺失 · 加入”，不可行的组合显示“约束排除”。增减样本只更新当前集合。六因素初始样本加入 F30 后，二元覆盖仍为 60 / 60，三元覆盖由 110 / 160 变为 122 / 160。

### 执行对照与报告

用例详情先列输入和预期，再对照原版与修复版。以 EN02 为例，学生从菜单选课，有余位、未重复，但上课时间冲突。原版错误放行，人数从 1 变为 2，本人记录 1 条。修复版拒绝选课，人数保持 1，本人记录 0 条。保留原始返回语句、关联问题 B08、测试方法和两版断言入口。

课堂存档固定对照同一批 365 项 JUnit 测试。原版的 42 项失败按原因归为 24 组，其中 5 组涉及建模约定。修复版 365 项全部通过。仓库常规回归另含 20 项，共 385 项。分工与证据页按版本提供 JUnit 和 JaCoCo 报告，离线查阅时需保留相邻的证据目录。

本机连接 Java 17 或 21 后可选“现场重跑两版”。详情在“本次运行”中单列时间、耗时、两版结果及与存档的比较。若结果与存档一致，投影中的重跑记录可收起重复的返回语句，保留人数变化。出现差异时保留完整返回值，执行失败时保留原快照和错误提示。

## Do's and Don'ts

### 验收要点

- 用同一条记录核对选项、编码、方块、命中数和原始断言。
- 在两套主题中都检查金色当前格、灰色样本和带图标的判定文字。
- 让投影上的人数变化与报告中的实际返回值逐字对应。

### 注意事项

- 金色用于当前格。其余样本使用灰阶，状态用图标和文字说明。
- 测试判定以实际执行的断言为准。命中数与组合覆盖率不能代替通过率。
- 现场重跑不得覆盖存档。常规回归的 385 项和课堂对照的 365 项分开统计。
- 投影直接显示实际用例、状态、人数和报告链接。
