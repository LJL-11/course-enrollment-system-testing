---
name: 在线选课系统组合测试
description: 从一次选课筛选追到取值对、执行记录和修复结果
colors:
  primary: "#cbf86b"
  primary-text: "#19290a"
  success: "#58e5bb"
  failure: "#ff957e"
  partial: "#ffce83"
  ground: "#081412"
  panel: "#10231f"
  raised: "#1b3932"
  line: "#29443d"
  ink: "#f0f7f4"
  secondary: "#b5c9c3"
  muted: "#9ab5ab"
typography:
  headline:
    fontFamily: "Geist, Microsoft YaHei UI, PingFang SC, Noto Sans CJK SC, Microsoft YaHei, sans-serif"
    fontSize: "clamp(28px, 2.35vw, 42px)"
    fontWeight: 660
    lineHeight: 1.36
    letterSpacing: "-0.03em"
  title:
    fontFamily: "Geist, Microsoft YaHei UI, PingFang SC, Noto Sans CJK SC, Microsoft YaHei, sans-serif"
    fontSize: "clamp(18px, 1.3vw, 23px)"
    fontWeight: 660
    lineHeight: 1.36
    letterSpacing: "-0.014em"
  body:
    fontFamily: "Geist, Microsoft YaHei UI, PingFang SC, Noto Sans CJK SC, Microsoft YaHei, sans-serif"
    fontSize: "15px"
    fontWeight: 430
    lineHeight: 1.56
  label:
    fontFamily: "Geist Mono, Consolas, monospace"
    fontSize: "clamp(15px, 1.13vw, 19px)"
    fontWeight: 650
rounded:
  option: "7px"
  control: "9px"
  sample: "11px"
  board: "15px"
spacing:
  control: "9px"
  inset: "clamp(18px, 1.85vw, 32px)"
  gutter: "clamp(22px, 4vw, 82px)"
components:
  button-primary:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.primary-text}"
    rounded: "{rounded.control}"
    padding: "0 17px"
  button-secondary:
    backgroundColor: "{colors.raised}"
    textColor: "{colors.ink}"
    rounded: "{rounded.control}"
    padding: "0 17px"
  nav-active:
    textColor: "{colors.primary}"
  search:
    backgroundColor: "{colors.panel}"
    textColor: "{colors.ink}"
    rounded: "{rounded.control}"
    height: "42px"
  board:
    backgroundColor: "{colors.panel}"
    rounded: "{rounded.board}"
  sample:
    typography: "{typography.label}"
    rounded: "{rounded.sample}"
    backgroundColor: "{colors.panel}"
---

# 组合测试界面

## Overview

**课堂排课墙**

学生改变一个选课条件时，应能同时看到代表这次输入的方块和命中课程。讲解者选中一条样本时，其他人从相同的编号回查原始断言。

三维方阵负责解释输入空间，平铺方阵供逐条查找。两种排列共享当前选择。覆盖分析、用例库和复测沿用这些编号。

- 先显示输入和结果，原因可逐项展开。
- 通过、失败与覆盖缺口均有文字或数字。
- 本次运行与存档分开显示。

## Colors

清亮黄绿指向当前选择和主要操作。薄荷绿标记样本、命中与通过，珊瑚色标记失败。琥珀色表示仍有三元取值未覆盖。近墨绿底和相邻的深绿面板用细线划分读数，冷白正文配灰绿色说明。

## Typography

中文采用本机中文字体，拉丁字和数字使用随包提供的 Geist，样本编号、编码和方法名采用 Geist Mono。覆盖数与分母保留等宽数字，正文用自然行距，长断言允许换行。原始返回值保留原文。

## Layout

页面居中，内容宽度上限 1600px。主实验区的输入、方阵和结果在宽屏按 26、44、30 分配空间。高度有限时先收紧上下留白。窗口窄于 880px 时调整为纵向阅读，手机端把结果摘要放在输入旁，点击可跳到课程列表。表格可在自己的区域内水平滚动。

## Elevation & Depth

工作区主要使用底色和分隔线。模型菜单与临时消息采用投影。方阵按二或四个取值构建每一条轴，正交投影、深度排序与发光面共同区分位置和选择。编号避开工具与图例。启用减少动画偏好后，直接绘制最终状态。

## Shapes

工作区外框使用 15px 圆角，样本使用 11px，按钮和搜索框使用 9px，分段选择内部使用 7px。数据表共享行边界，选中态增加底色与边线。

## Components

- 顶栏当前页有下划线和文字高亮。全屏、帮助与连接方式各有独立控件。
- 主要按钮在连接 Java 时显示现场重跑，离线打开时查阅存档。键盘焦点有可见外圈。
- 分段选项同步更新条件、编码、格子和结果。作业模型排除未提交却已批改的取值。
- 搜索框按编号、课程、方法或返回值定位。筛选和导出作用于同一批记录。
- 样本按钮显示编号、各因素编码概览和结果。课程返回条数为零时明确写出无匹配。
- 详情中并列对照预期、原版、修复版，保留测试类、方法与原始报告入口。

## Do's and Don'ts

- 保留样本与全量编号的对应关系。
- 尽量让投影画面同时呈现操作和变化结果。
- 避免仅凭颜色传递失败或选中状态。
- 不用动态计算或现场重跑覆盖存档值。
- 不把未执行的组合描述为测试通过。
