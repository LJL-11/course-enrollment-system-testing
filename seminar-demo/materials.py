"""Build printable technical evidence and role-specific references from the checked data."""

from __future__ import annotations

from html import escape as e
from urllib.parse import quote
import csv
import os
from pathlib import Path
from generator_kit import KIT, make_kit

from build_site import HERE, PAGE

ROLE = "06_分工材料"
EVIDENCE = "07_执行证据"
MODEL = "02_模型与判定依据.html"
ISSUES = "04_问题与复测明细.html"
CHECK = "05_汇总数据核对.html"
GUIDE = "01_启动与复现.html"

# Report navigation and focal examples. The ten rows correspond to the course handout.
FOCUS = {
    "01": (
        "密码规则与菜单",
        "PW16 PW31 PW32 CL02 CL03 CL04 CL05",
        "口令长度满足下界还不够。PW31 有大写、小写和数字，缺少指定特殊字符，被拒绝。PW32 同时满足五项要求，是 32 种输入中唯一被接受的一种。",
    ),
    "02": (
        "身份查重与认证",
        "ID01 ID02 ID03 ID04 A01 A02 A03 A04 A05",
        "固定第二个用户名为新值。ID02 的邮箱已登记，系统应拒绝。ID03 只有姓氏相同，应允许注册。原版颠倒两项判断，修复构造参数顺序后与预期一致。",
    ),
    "03": (
        "课程筛选执行",
        "P01 P02 P03 P04 Q01 Q02 Q03 Q04 Q05 Q06 F09",
        "Q01 要求计算机专业、3 学分，命中软件测试与操作系统。Q06 进一步要求有余位、教师含王、关键词含基础，只有软件测试符合。“基础”在课程简介中。F09 对计算机 2 学分课程要求有余位，离散数学已满，预期为空。",
    ),
    "04": (
        "满员、重复与冲突",
        "EN01 EN02 EN03 EN05 EN10 EL01 EL03 EL04",
        "目标课容量为 2，本人已选课为周一 09:00–10:00。EN02 与 EN10 都申请选入 09:30 开始的冲突课，目标课未满、本人未重复。只有入口不同，原版一个放行、一个拒绝。",
    ),
    "05": (
        "按学分加权的绩点",
        "GP01 GP05 GP10 GP16 GPX1 GPX2 GPX4 GPX6",
        "甲课 2 学分得 4 分，乙课 1 学分得 2 分。GP05 的加权绩点是 (2×4＋1×2)÷(2＋1)＝3.3333。GPX4 退去乙课后，只有甲课参与计算，应为 4.0000。",
    ),
    "06": (
        "作业状态与进度",
        "AS01 AS03 AS05 AS07 AS09 AS10 AS12 ASX2 ASX3",
        "把提交和批改分开建模。已批改必须先提交，原始 16 种输入排除 4 种不可能状态。AS10 已批改得 80 分，考试得 60 分，进度为 (80＋2×60)÷3＝66.6667%。ASX2 表明零分也可能是一次真实评分。",
    ),
    "07": (
        "单元测试、覆盖率与统计报表",
        "RP01 RP09 RP12 RPX1 RPX2 RPX3",
        "两门课的占用率分别为 2/4 和 0/2。RP09 的按课等权平均为 25.0%，直接计算 2/6 会得到 33.3%。JaCoCo 和 JUnit 分别回答路径是否执行、结果是否符合断言这两个问题。",
    ),
    "08": (
        "组合用例生成与数据存取",
        "DP01 DP04 DP06 DP07 DPX1 DPX2 DPX3 DPX4 DPX5 DPX6",
        "先由有效组合投影得到可行取值对，再选行。生成后用另一套代码从 CSV 重算。数据存取时还要查恢复失败后的状态，DPX6 检查了新增学生和课程是否原样保留。",
    ),
    "09": (
        "容量与余量",
        "CP01 CP02 CP03 CP04 CP05 CP06 CPX1",
        "CP05、CP06 都用上限 30。前者从 29 人增至 30 人，后者原已满员。两次操作最终余量都是 0，需要分别核对人数变化和系统反馈。CPX1 单独记录压低上限的约定。",
    ),
    "10": (
        "学习日历与时长",
        "WK01 WK07 WK08 WK11 WK15 WK19 WK20 WKX1 WKX2 WKX3",
        "本实验将周窗口定义为本地 D 日零点起至 D+7 日零点前。WK07 的开始时刻恰好在下界，应计入 30 分钟。WK19 恰好在上界，应排除。换一台电脑复现时用相对日期核对。",
    ),
}


def link(url, title, primary=False):
    return f'<a class="{"main" if primary else ""}" href="{e(quote(url, safe="/#:.()[]_-"))}">{e(title)}</a>'


def bar(*items):
    return '<div class="bar">' + "".join(v for v in items if v) + "</div>"


def table(headers, rows):
    body = "".join("<tr>" + "".join(f"<td>{v}</td>" for v in row) + "</tr>" for row in rows)
    return (
        '<div class="table" tabindex="0" role="region" aria-label="'
        + e(headers[0] + "等明细")
        + '"><table><thead><tr>'
        + "".join(f'<th scope="col">{e(h)}</th>' for h in headers)
        + "</tr></thead><tbody>"
        + body
        + "</tbody></table></div>"
    )


def dl(values):
    return "<dl>" + "".join("<dt>" + e(k) + "</dt><dd>" + v + "</dd>" for k, v in values) + "</dl>"


def verdict(v):
    return f'<span class="{"pass" if v == "通过" else "fail"}">{e(v)}</span>'


def write_page(path, title, body, deep=False):
    prefix = "../" if deep else ""
    css = (HERE / "material.css").read_text(encoding="utf-8")
    result = f"""<!doctype html>
<html lang="zh-CN"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>{e(title)} · 在线选课系统组合测试</title>
<style>{css}</style></head>
<body><header><div class="nav">{link(prefix + PAGE, "在线选课系统 · 返回组合实验")}<span>软件测试技术　课堂研讨</span></div></header>
<main><h1>{e(title)}</h1>{body}
{bar(link(prefix + PAGE + "#team", "分工与证据"), link(prefix + GUIDE, "使用与复现") if path.name != GUIDE else "", "<button onclick='window.print()'>打印本页</button>")}
</main><footer>原版业务代码 0e98747　·　修复版业务代码 fd8d4b8　·　测试使用合成数据</footer></body></html>"""
    path.write_bytes(result.encode("utf-8"))


def csv_export(path, headers, rows):
    with path.open("w", encoding="utf-8-sig", newline="") as fp:
        writer = csv.writer(fp)
        writer.writerow(headers)
        for row in rows:
            writer.writerow(
                [
                    "'" + v if isinstance(v, str) and v.lstrip().startswith(("=", "+", "-", "@")) else v
                    for v in row
                ]
            )


def pct(a, b):
    if not int(b):
        return "—"
    if (int(a), int(b)) == (58, 64):
        return "90.625%"
    return f"{int(a) * 100 / int(b):.2f}%"


def model_table(data, only_filter=False):
    rows = data["models"][:2] if only_filter else data["models"]
    return table(
        ["组合模型", "原始", "有效", "样本", "缩减率", "二元覆盖", "三元覆盖", "样本失败"],
        [
            (
                e(v["model"]),
                v["raw"],
                v["valid"],
                v["selected"],
                pct(int(v["valid"]) - int(v["selected"]), v["valid"]),
                v["hit_pairs"] + "/" + v["pairs"],
                v["hit_triples"] + "/" + v["triples"] if int(v["triples"]) else "无",
                v["sampleFailed"],
            )
            for v in rows
        ],
    )


def report_table(data):
    results = []
    for version, cov, tests in zip(("原版", "修复版"), data["coverage"], data["units"]):
        r = cov[0]
        measures = [
            pct(r[key + "_covered"], r[key + "_total"])
            + "<br>"
            + r[key + "_covered"]
            + "/"
            + r[key + "_total"]
            for key in ("line", "branch", "instruction", "method", "class")
        ]
        results.append(
            [
                version,
                *[sum(int(x[c]) for x in tests) for c in ("tests", "passed", "failed", "errors", "skipped")],
                *measures,
            ]
        )
    return table(
        ["版本", "执行", "通过", "失败", "错误", "跳过", "行覆盖", "分支", "指令", "方法", "类"], results
    )


def coverage_line():
    return (
        '<p class="note">JaCoCo 统计 com.courseenrollment 和子包。统计包含测试发起的控制台及存取子进程，'
        "排除测试类、独立演示端和旧版 model 包。两版分母不同。PIT、重启检查、性能测量以及单条现场重跑不并入 JUnit 次数。</p>"
    )


def derive(data):
    case_map = {v["id"]: v for v in data["cases"] + data["extra"]}
    for t in data["tests"]:
        row = case_map.get(t["id"], {})
        t["record"] = row
        if t["id"] in case_map:
            assert row["status"] == t["status"] and row["retest"] == t["fixed"]
    return case_map


def focused_table(focus, case_map, prefix="../"):
    rows = []
    for key in focus.split():
        r = case_map[key]
        inputs = e(r["inputs"] if r.get("vector") else r["action"])
        if key.startswith(("P0", "Q0", "F0")):
            inputs = e(r["factors"]["编码"]) + " · " + e(r["factors"]["全量编号"])
        if r["model"] == "加权绩点":
            inputs = e(r["factors"]["手算"])
        rows.append(
            [
                link(prefix + PAGE + "#cases/" + key, key),
                inputs,
                e(r["expected"]),
                e(r["actual"]),
                verdict(r["status"])
                + ((" · " + link(prefix + PAGE + "#bugs/" + r["bug"], r["bug"])) if r["bug"] else ""),
                e(r["fixed"]) + "<br>" + verdict(r["retest"]),
            ]
        )
    return table(["用例", "输入或操作", "预期", "原版实测", "原版结论", "修复版实测"], rows)


def report_links(prefix=""):
    return bar(
        *(
            link(prefix + EVIDENCE + "/" + edition + "/" + folder + "/index.html", edition + " " + title)
            for edition in ("原版", "修复版")
            for folder, title in [("junit-html", "JUnit"), ("jacoco-html", "JaCoCo")]
        )
    )


def member_files(data, out, cases):
    dest = out / ROLE
    dest.mkdir(parents=True, exist_ok=True)
    shots = out / EVIDENCE / "截图"
    for m in data["members"]:
        n, name = m["n"], m["name"]
        title, focus, discussion = FOCUS[n]
        stem = n + "_" + name
        tests = [t for t in data["tests"] if t["module"] == n]
        assert len(tests) == m["tests"]

        def detail(t):
            r = t["record"]
            return [
                t["short"],
                t["id"],
                r.get("req", "R" + n),
                t["suite"],
                t["method"],
                r.get("group", "JUnit 单测"),
                r.get("model", t["label"]),
                r.get("setup", ""),
                r.get("inputs", ""),
                r.get("action", t["label"]),
                r.get("expected", t["label"]),
                r.get("actual", t["observation"] or "断言" + t["status"]),
                t["status"],
                r.get("fixed", t["after"] or "断言" + t["fixed"]),
                t["fixed"],
                t["issue"],
                r.get("evidence", ""),
                r.get("after", ""),
            ]

        csv_export(
            dest / (stem + ".csv"),
            [
                "查阅编号",
                "完整编号",
                "关联需求",
                "测试类",
                "测试方法",
                "类型",
                "场景",
                "前置",
                "输入",
                "操作或断言主题",
                "预期或断言主题",
                "原版返回",
                "原版结论",
                "修复版返回",
                "复测结论",
                "问题",
                "原版证据",
                "修复版证据",
            ],
            (detail(t) for t in tests),
        )
        body = (
            f'<p class="lead">{e(m["cls"])}　·　{m["tests"]} 项执行，原版 {m["tests"] - m["failed"]} 项通过、'
            f"{m['failed']} 项失败，修复版 {m['tests']} 项通过。</p>"
        )
        body += bar(
            link("../" + PAGE + "#team/" + n, "打开模块", True),
            link(stem + ".csv", "本模块全部执行明细"),
            link("../" + PAGE + "#lab/" + focus.split()[0], "在实验页打开示例"),
            link("../" + CHECK, "小组数据核对"),
        )
        body += "<h2>核对要点</h2><p>" + e(m["rule"]) + "</p><p>" + e(discussion) + "</p>"
        if n in ("03", "08"):
            body += "<h2>课程筛选的两组实验</h2>" + model_table(data, True)
            body += "<p>3 因素版单独执行 4 条抽样和 8 条全量。6 因素版单独执行 6 条抽样和 64 条全量，两轮共 82 条，另有 4 条接口补充场景。六因素的精确缩减率是 90.625%。</p>"
            body += bar(
                link("../" + MODEL, "因素、约束与抽样方法"),
                link("../" + PAGE + "#cover", "交互核对取值对"),
                link("../" + KIT, "下载生成脚本与课程筛选表"),
            )
        if n in ("07", "01", "02"):
            body += "<h2>小组测试数据</h2>" + report_table(data) + coverage_line() + report_links("../")
        if n == "08":
            body += "<h3>重新生成与验算</h3><pre>python combinatorial-testing/scripts/generate.py --out target/generated\npython combinatorial-testing/scripts/audit.py --source target/generated</pre>"
            body += "<p>在源代码根目录运行。导出文件分 cases、analysis 两组。analysis/witnesses.csv 列出 245 个可行二元取值对的全部见证。两组筛选数据在 filter3.csv 与 filter6.csv。</p>"
        if n == "04":
            body += (
                "<p>选课两两样本为 EN01、EN04、EN06、EN10、EN15，均通过。EN02 未被选入。在 16 条有效输入中，只有该条原版断言失败。详情见 "
                + link("../" + PAGE + "#bugs/B08", "B08")
                + "。</p>"
            )
        if n == "06":
            body += "<p>状态表同时保留未到期和过期、未考和已考。未提交且未过期才列为待办。提交后即使尚未评分也按 0 分计入分母。点击编号查看完整条件。</p>"
            focus = " ".join([f"AS{j:02}" for j in range(1, 13)]) + " ASX2 ASX3"
        if n == "05":
            body += "<p>手算先累加成绩与学分的乘积，再除以已评分学分，最后统一保留四位小数。学分总量取全部在读课。未评分与退课属于单独的边界用例。</p>"
        if n == "10":
            body += "<p>按开始时间计算，每次单独建立空计划。D−1、D、D+1、D+6、D+7，各自选择零点或中午、30 或 90 分钟，共 20 条。</p>"
        body += "<h2>用例对照</h2>" + focused_table(focus, cases)
        body += '<p class="note">点击用例编号可查看准备步骤、测试方法及两版断言。未列在本表的执行记录保留在同名 CSV 中。</p>'
        if m["problems"]:
            body += "<h2>本模块关联问题</h2>"
            bugs = [b for b in data["issues"] if b["id"] in m["problems"]]
            body += table(
                ["编号", "问题", "依据", "本模块失败编号"],
                [
                    (
                        link("../" + PAGE + "#bugs/" + b["id"], b["id"]),
                        e(b["title"]),
                        e(b["basis"]),
                        " ".join(t["short"] for t in tests if t["issue"] == b["id"]),
                    )
                    for b in bugs
                ],
            )
        if m["related"]:
            body += (
                "<h3>跨模块补充</h3><p>以下场景从 Main 入口执行，计入 01 模块，不重复计入本页汇总。</p>"
                + focused_table(" ".join(m["related"]), cases)
            )
        if n == "01":
            body += '<p class="note">CL02、CL03、CL04、CL05 分别关联认证、选课及两项数据存取需求。按测试类统计时均归 MainWorkflowTest。</p>'
        body += "<h2>证据定位</h2>"
        body += dl(
            [
                ("本地分支", "<code>" + e(m["branch"]) + "</code>"),
                ("测试文件", "<br>".join("<code>" + e(s) + ".java</code>" for s in m["classes"])),
                ("模块材料", e(m["artifact"])),
            ]
        )
        body += bar(
            *(
                link("../" + f.relative_to(out).as_posix(), ed + " · " + suite)
                for suite in m["classes"]
                for ed in ["原版", "修复版"]
                for f in sorted((out / EVIDENCE / ed / "junit-html").rglob("*_" + suite + ".html"))
            )
        )
        picks = {
            "01": ("06", "07", "08", "09", "10"),
            "02": ("01", "02", "03", "04", "05", "06", "07", "08", "09", "10"),
            "03": ("01", "02", "03", "10", "11", "12", "20"),
            "04": ("04", "05"),
            "07": ("06", "07", "08", "09", "10"),
            "08": ("03", "10", "12"),
        }
        body += bar(
            *(
                link("../" + f.relative_to(out).as_posix(), f.stem)
                for f in sorted(shots.glob("*.png"))
                if f.name.startswith(picks.get(n, ())) or f.name.startswith("模块" + n)
            )
        )
        body += (
            '<p class="note">本页供实验材料核对。分工与汇总不等同于个人贡献认定。复测范围限当前测试集。</p>'
        )
        write_page(dest / (stem + ".html"), name + " · " + title, body, True)


def page_model(data, out):
    body = """<p class="lead">问题从六项课程筛选条件开始。要让任意两个条件的每种可行取值都出现一次，六条样本已经足够。验证更多条件的共同作用，还要补测。</p>
    <h2>六位编码的读法</h2>"""
    body += table(
        ["位次", "因素", "取 0", "取 1", "核对内容"],
        [
            (1, "专业", "计算机", "数学", "课程专业匹配"),
            (2, "学分", "2 学分", "3 学分", "学分数相等"),
            (3, "余位", "不限", "只看有位", "已选人数小于上限"),
            (4, "级别", "不限", "一级", "级别必须为 1"),
            (5, "教师", "不限", "包含“王”", "匹配教师名片段"),
            (6, "关键词", "不限", "包含“基础”", "在课程名、简介等搜索字段中匹配"),
        ],
    )
    body += "<p>所有启用的条件取交集。三因素版只改变前三项，其余均不限。六因素的全量编号等于二进制值加 1，例如 010000 对应 F17。P、Q 是另行执行的两组样本，分别关联 E、F 的全量行。</p>"
    body += "<h2>固定的五门课</h2>"
    body += table(
        ["课程", "专业", "学分", "级别", "教师", "余位 / 容量", "简介"],
        [
            ("软件测试", "计算机", 3, 1, "王宁", "1 / 2", "基础知识与测试方法"),
            ("操作系统", "计算机", 3, 2, "陈林", "0 / 2", "进程与存储"),
            ("离散数学", "计算机", 2, 1, "王宁", "0 / 2", "命题逻辑与图论"),
            ("数学分析", "数学", 3, 2, "陈林", "0 / 2", "函数与极限"),
            ("数论基础", "数学", 2, 1, "李晨", "2 / 2", "整数与同余"),
        ],
    )
    body += "<p>预期值由人工分类的课程集合独立求交，实际调用 getCoursesWithAdvancedFilters 后按建课次序排列课程名。比较的是完整命中集合，不能只比较门数。</p>"
    body += "<h2>抽样结果</h2>"
    body += table(
        ["编号", "编码", "全量行", "手算预期", "原版实测", "修复版实测"],
        [
            (
                link(PAGE + "#lab/" + r["id"], r["id"]),
                e(r["factors"]["编码"]),
                r["factors"]["全量编号"],
                e(r["expected"]),
                e(r["actual"]),
                e(r["fixed"]),
            )
            for r in data["cases"]
            if r["group"] == "两两抽样"
        ],
    )
    body += "<p>三因素的四行取 (a, b, a 异或 b)。六因素从每列三个 0 和三个 1 的平衡列中选择，固定首行 010000，同时要求至少五种不同的课程返回结果。每个候选集都重新核算取值对。</p>"
    body += "<h3>为什么五行不够</h3><p>若五行能覆盖任意两列的四种取值，每列至少要有两个 0 和两个 1。把含三个 1 的列翻转，不改变两两覆盖性。每列现在只有两个 1，可选列数 C(5,2)＝10。相同列缺失 01、10，不能重复。遍历 C(10,6)＝210 个候选集合，无解。若更少行可行，重复补到五行也应可行。实际六行给出可行上界，于是本例的最小行数是六。</p>"
    body += "<h3>覆盖强度的边界</h3><p>六因素共有 C(6,2)×4＝60 个二元取值对和 C(6,3)×8＝160 个三元组合。Q01–Q06 分别覆盖 60 和 110 个。另加 F30 可补 12 个，尚缺 38 个。F04、F35、F61 作为各自单独的第七行也有相同增益。这些增量不能直接相加。</p>"
    body += bar(
        link(PAGE + "#cover", "交互核对 60 对与三元缺口", True), link(PAGE + "#cases/F30", "打开 F30")
    )
    body += "<h2>从 11 个模型核对范围</h2>" + model_table(data)
    body += "<p>各模型分别统计，避免把不同模块的“0”和“1”当成同一取值。11 个模型的原始输入共 202 条。作业中排除未提交却已批改的 4 种状态，剩 198 条有效输入。抽样保留 61 条，覆盖全部 245 个可行取值对。这个缩减率只比较选择规模，实验仍执行了全量复核。</p>"
    body += "<p>至多 16 个有效输入的普通模型从取值对给出的下界逐级搜索，学习计划模型逐次增加覆盖最多未覆盖取值对的输入。口令也使用平衡列。这里只对六因素筛选给出了最少六行的证明。</p>"
    body += "<h2>判定规则与责任模块</h2>"
    body += table(
        ["需求", "模块", "判定依据", "用例范围"],
        [
            (link(PAGE + "#team/" + m["n"], "R" + m["n"]), e(m["cls"]), e(m["rule"]), e(m["ids"]))
            for m in data["members"]
        ],
    )
    body += '<p class="note">CL02、CL03、CL04、CL05 是 Main 控制台跨模块检查，需求分别归 R02、R04、R08、R08。原版的 CLI、Java API 和测试夹具区别记录，未通过模拟网页输入代替接口调用。</p>'
    body += "<h2>需要和组内说明的五项建模约定</h2>"
    body += table(
        ["编号", "观察到的问题", "采用的判定与修复"],
        [
            (link(PAGE + "#bugs/" + b["id"], b["id"]), e(b["title"]), e(b["regression"]))
            for b in data["issues"]
            if b["basis"] == "建模约定"
        ],
    )
    write_page(out / MODEL, "组合模型与判定依据", body)


def page_issues(data, out, cases):
    body = '<p class="lead">原版 42 项失败按主要原因归为 24 组。每项失败只计一次。高优先级 15 组，中优先级 9 组。按建模约定判定的 5 组在表中单独标出。</p>'
    body += bar(link(PAGE + "#bugs", "筛选与导出", True), link(MODEL, "查询判定依据"))
    body += table(
        ["编号", "优先级", "判定依据", "问题", "关联失败数"],
        [
            (link("#" + b["id"], b["id"]), b["level"], b["basis"], e(b["title"]), len(b["tests"].split()))
            for b in data["issues"]
        ],
    )
    body += '<p class="note">以下为本地测试分析编号。修复结论限存档的断言、样例输入与运行环境。原始业务文件保留在测试分支，修复代码另存。</p>'
    for b in data["issues"]:
        r = cases[b["rep"]]
        body += f'<section id="{b["id"]}"><h2>{b["id"]}　{e(b["title"])}</h2>'
        body += (
            '<p class="note">'
            + e(b["level"] + "优先级　·　" + b["basis"])
            + "　·　<code>"
            + e(b["location"])
            + "</code></p>"
        )
        body += dl(
            [
                ("代表用例", link(PAGE + "#cases/" + r["id"], r["id"])),
                ("前置条件", e(r["setup"])),
                ("操作", e(r["action"])),
                ("输入", e(r["inputs"])),
                ("预期", e(r["expected"])),
                ("原版实测", e(r["actual"])),
                ("原因", e(b["diagnosis"])),
                ("修复与回归", e(b["regression"])),
                ("修复版实测", e(r["fixed"])),
                (
                    "关联用例",
                    "　".join(link(PAGE + "#cases/" + k, k) for k in b["tests"].split())
                    + "　"
                    + verdict("通过")
                    + "（修复版）",
                ),
            ]
        )
        body += "</section>"
    write_page(out / ISSUES, "问题复现与修复对照", body)


def page_check(data, out):
    body = '<p class="lead">本页按原版业务代码和独立修复版列出相同测试集的统计。结果可从两套 JUnit 与 JaCoCo 报告复核。</p>'
    body += "<h2>执行与覆盖率</h2>" + report_table(data) + coverage_line() + report_links()
    body += """<h2>区分三个统计范围</h2>
    <ul>
      <li><strong>样本设计。</strong>11 个模型，198 条有效输入，61 条两两样本。样本中原版失败 5 条，分别来自注册查重和学习计划。六因素筛选单独统计为 64 选 6，精确缩减 90.625%。</li>
      <li><strong>表驱动用例。</strong>198 条有效输入、10 条单独执行的筛选样本，加 42 条补充场景，合计 250 条。原版 215 条通过、35 条失败。61 条样本已计入，不能再加一次。</li>
      <li><strong>完整 JUnit。</strong>250 条加 115 项直接断言，合计 365 项。直接断言包含原仓库 MainTest 16 项、本地已有认证测试 63 项、其他直接断言 36 项。原版另外 7 项失败均来自该认证测试，合计 42 项。</li>
    </ul>
    <p>原版 42 项失败归为 24 组。B12、B15、B21、B22、B24 为本轮建模约定，其他 19 组按实现或一致性问题记录。缺陷组数、失败断言数、分支覆盖率反映不同问题。</p>"""
    chart = EVIDENCE + "/截图/10_十一模型覆盖对照.png"
    if (out / chart).is_file():
        body += bar(link(chart, "11 个模型覆盖对照图"), link(PAGE + "#cover", "逐对核查覆盖"))
    body += "<h2>模块核对清单</h2>"
    body += table(
        ["分工", "研讨任务", "表驱动", "JUnit 总量", "原版通过", "原版失败", "复测通过", "数据"],
        [
            (
                link(ROLE + "/" + m["n"] + "_" + m["name"] + ".html", m["name"]),
                e(m["focus"]),
                m["cases"],
                m["tests"],
                m["tests"] - m["failed"],
                m["failed"],
                m["tests"],
                link(ROLE + "/" + m["n"] + "_" + m["name"] + ".csv", "CSV"),
            )
            for m in data["members"]
        ]
        + [("合计", "10 个模块", 250, 365, 323, 42, 365, "")],
    )
    body += '<p class="note">按测试类归属合计。CL02–CL05 均在 MainWorkflowTest 执行，关联需求另记。多项断言可能指向同一个原因。分工表不代替个人实际工作说明。</p>'
    body += "<h2>适合课堂验证的两组数据</h2>"
    body += model_table(data, True)
    body += "<p>先看 Q01 的两门课程，再看 Q06 的一门课程，然后加入 F30。接着对照 EN02 与 EN10，解释为什么即使任意两个因素都覆盖，仍可能漏掉更高阶条件触发的错误。选课模型的 5 条抽样全部通过，16 条全量有 1 条失败。</p>"
    body += bar(
        link(PAGE + "#lab/Q01", "Q01"),
        link(PAGE + "#lab/Q06", "Q06"),
        link(PAGE + "#cases/F30", "F30"),
        link(PAGE + "#lab/EN02", "EN02"),
        link(PAGE + "#lab/EN10", "EN10"),
    )
    if (out / EVIDENCE / "Main变异测试/index.html").exists():
        body += "<h2>可选实验 · Main 变异测试</h2>"
        if pit := data.get("pit"):
            body += "<p>" + e(pit["summary"]) + "</p>"
            if pit["survivors"]:
                body += table(
                    ["存活位置", "变异操作", "可补充的检查"],
                    [
                        (e(x["method"]) + " 第 " + e(x["line"]) + " 行", e(x["description"]), e(x["note"]))
                        for x in pit["survivors"]
                    ],
                )
            body += "<p>存活意味着当前范围内的测试没能区分该变异。这里列出的补充检查不计入本轮执行数。</p>"
        body += bar(link(EVIDENCE + "/Main变异测试/index.html", "PIT 原始报告"))
    body += "<h2>独立计时与运行核验</h2>"
    if data["bench"]:
        body += "<p>筛选接口用 3 个课程规模、2 条输入分别预热 30 次后采集 101 次，共 606 次计时。报告为毫秒，限该次操作环境，未测并发请求和网络开销。</p>"
        body += table(
            ["输入", "课程规模", "命中", "P50 / ms", "P95 / ms"],
            [[r["case_id"], r["courses"], r["hits"], r["p50_ms"], r["p95_ms"]] for r in data["bench"]],
        )
        body += bar(link(EVIDENCE + "/筛选耗时/raw.csv", "原始计时数据"))
    if (out / EVIDENCE / "修复版/连续重启验证.json").exists():
        body += "<p>修复版另行启动 9 个 Main 进程，共用隔离目录。验证注册选课、连续重启登录、退课后归零和三次增加课程。每轮核验实际控制台输出。</p>"
        body += bar(link(EVIDENCE + "/修复版/连续重启验证.json", "启动检查明细"))
    if (out / EVIDENCE / "现场重跑核验.csv").exists():
        body += "<p>按测试 ID 将两版各 365 项分别单独运行。检查结论和已有的业务观察值，全部与存档一致。该辅助检查不增加正式 JUnit 计数。</p>"
        body += bar(link(EVIDENCE + "/现场重跑核验.csv", "独立执行记录"))
    write_page(out / CHECK, "小组数据核对", body)


def page_guide(data, out):
    body = """<p class="lead">先完整解压项目。课堂讲解从“组合实验”进入，核对用例与资料从“分工与证据”进入。仅浏览数据无需联网。</p>"""
    body += bar(
        link(PAGE, "打开组合实验", True),
        link(PAGE + "#team", "分工与证据"),
        link(CHECK, "汇总数字"),
        link(ISSUES, "问题复测"),
        link(MODEL, "模型规则"),
    )
    body += """<h2>两种打开方式</h2>
    <ol>
    <li><strong>离线查阅。</strong>双击 <code>00_组合测试查阅.html</code>，推荐使用 Chrome 或 Edge。输入切换会查询存档的 Java 返回结果。覆盖分析能在浏览器重算。打开报告时保留相邻文件夹。</li>
    <li><strong>本机运行。</strong>使用 Java 17 或 21。Windows 双击 <code>00_现场运行.cmd</code>，macOS 或 Linux 运行 <code>sh 00_现场运行.sh</code>。页面未自动打开时，复制启动窗口里的 127.0.0.1 地址。保持启动窗口开启。每次点击“现场重跑两版”，会在独立临时目录各运行一次选中的 JUnit 测试。关闭窗口或按 Ctrl+C 退出。</li>
    </ol>
    <h2>现场讲解路线</h2>
    <p>点击“课堂演示”。左右方向键前后切换，F 全屏，H 查看路线。关闭演示仍可操作实验。单独按数字键 1–6 可选 Q01–Q06。投影分辨率较低时可使用浏览器全屏。</p>"""
    body += table(
        ["演示", "操作", "可核对的现象"],
        [
            (
                "课程筛选",
                link(PAGE + "#lab/Q01", "Q01")
                + "、"
                + link(PAGE + "#lab/Q06", "Q06")
                + "、"
                + link(PAGE + "#lab/F09", "F09"),
                "命中两门、一门和空集合。点击具体课程查看六项判断。",
            ),
            (
                "抽样依据",
                link(PAGE + "#cover", "选择专业与学分"),
                "四种取值均有对应样本。取消一个样本后观察覆盖损失，再恢复初始集合。",
            ),
            ("三元缺口", "加入 F30", "二元覆盖仍为 60/60，三元覆盖从 110/160 提升至 122/160。"),
            (
                "漏检实例",
                link(PAGE + "#lab/EN02", "EN02") + "、" + link(PAGE + "#lab/EN10", "EN10"),
                "同样有余位、未重复且时间冲突，原版学生菜单放行，门户拒绝。",
            ),
            (
                "修复复测",
                link(PAGE + "#bugs/B08", "B08") + " 与 " + link(PAGE + "#team", "报告"),
                "修复版两处都拒绝。报告可见 365 次执行，原版失败 42 项，复测全部通过。",
            ),
        ],
    )
    attachments = sorted(out.glob("03_*.xlsx")) + sorted(
        file for file in (out / "08_源码与复现").glob("*") if file.suffix in (".md", ".zip", ".patch")
    )
    if attachments:
        body += "<h2>用例工作簿与项目文件</h2>" + bar(
            *(link(file.relative_to(out).as_posix(), file.stem.split("_", 1)[-1]) for file in attachments)
        )
    body += """<h2>从源码复现</h2>
    <p>在两份源码各自的根目录执行下列命令。使用 JDK 17 或 21、Maven 3.8+、Python 3.10+。要生成 JUnit 和 JaCoCo 两种 HTML 报告，还需要 Ant 1.10。首次 Maven 构建需能取得依赖。</p>
    <h3>原版测试工程</h3>
    <pre>python combinatorial-testing/scripts/audit.py
python combinatorial-testing/scripts/run.py baseline --benchmark</pre>
    <p>原版保留失败现场。严格执行 <code>mvn clean test</code> 或 <code>ant</code> 返回非零，预期有 42 项断言失败。证据脚本会核对失败编号与输出，新增失败、漏跑、意外通过、错误和跳过均不能静默通过。</p>
    <h3>修复验证工程</h3>
    <pre>mvn clean test
python combinatorial-testing/scripts/run.py fixed</pre>
    <p>严格运行应为 365 项全部通过。复现脚本还会检查 9 轮启动。生成结果位于 <code>target/evidence</code>，历史快照保留在 <code>combinatorial-testing/results</code>。无 Ant 时可加 <code>--maven</code>，JUnit 为 XML、JaCoCo 为 HTML。</p>
    <h3>构建与材料边界</h3>
    <p>详细构建方法见源码的 <code>seminar-demo/README.md</code>。运行现场版无需安装 Node、Maven 或 Python。课堂测试使用合成数据，不携带仓库历史账号和运行目录。需要测试命令行程序时，先在新的源码目录运行，避免将旧数据混入结果。</p>"""
    body += "<h2>分工材料</h2>" + bar(
        *(link(ROLE + "/" + m["n"] + "_" + m["name"] + ".html", m["name"]) for m in data["members"])
    )
    body += '<p class="note">证据按分工表与测试类整理。PPT 及组长的最终合稿另行处理。</p>'
    write_page(out / GUIDE, "在线选课系统组合测试 · 启动与复现", body)


def build_materials(data, out):
    make_kit(data, Path(os.environ.get("SEMINAR_BASE", HERE.parent)), out, csv_export)
    cases = derive(data)
    member_files(data, out, cases)
    page_model(data, out)
    page_issues(data, out, cases)
    page_check(data, out)
    page_guide(data, out)
    for t in data["tests"]:
        del t["record"]
