"""Create case inputs, independent oracles and coverage witnesses, without calling Java."""
import argparse
import csv
from decimal import Decimal, ROUND_HALF_UP
from itertools import combinations, product
from pathlib import Path

from design import BINARY, balanced, covered, design, impossible_in_five, interactions

ROOT = Path(__file__).resolve().parents[1]


def save(path, fields, rows):
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8", newline="") as f:
        writer = csv.DictWriter(f, fieldnames=fields, lineterminator="\n")
        writer.writeheader()
        writer.writerows(rows)


def case(key, req, model, group, membership, setup, action, expected, **factors):
    return dict(id=key, requirement=req, model=model, group=group, pairwise=membership,
                **factors, setup=setup, action=action, expected=expected)


def row_id(prefix, i):
    return f"{prefix}{i:02}"


def as_bits(values):
    return "".join(map(str, values))


def fmt(n):
    return str(Decimal(n).quantize(Decimal("0.0001"), rounding=ROUND_HALF_UP))


def yn(value):
    return "是" if value else "否"


# These are hand-classified eligibility sets, independent of the Java filter implementation.
# Order is the fixture creation order, never the iteration order of a Java HashMap.
NAMES = ("软件测试", "操作系统", "离散数学", "数学分析", "数论基础")
ALLOW = (
    ({0, 1, 2}, {3, 4}),                 # major
    ({2, 4}, {0, 1, 3}),                 # credits
    (set(range(5)), {0, 4}),              # seats left
    (set(range(5)), {0, 2, 4}),           # level 1
    (set(range(5)), {0, 2}),              # teacher contains 王
    (set(range(5)), {0, 4}),              # title/description contains 基础
)


def filter_expected(row):
    matching = set.intersection(*(ALLOW[i][value] for i, value in enumerate(row)))
    return "、".join(NAMES[index] for index in sorted(matching)) or "无"


class Book:
    def __init__(self, base):
        self.base = base
        self.summary = []
        self.pairs = []
        self.ids = set()

    def table(self, file, rows):
        for r in rows:
            if r["id"] in self.ids:
                raise ValueError("Duplicate id " + r["id"])
            self.ids.add(r["id"])
        save(self.base / "cases" / (file + ".csv"), list(rows[0]), rows)

    def record(self, stats, valid, sample, ids):
        self.summary.append(stats)
        labels = stats["factors"].split(" / ")
        for cols, vals in sorted(covered(valid)):
            hit = [key for key, r in zip(ids, sample) if (cols, vals) in interactions(r)]
            self.pairs.append(dict(model=stats["model"], factor_a=labels[cols[0]], value_a=vals[0],
                                   factor_b=labels[cols[1]], value_b=vals[1], witnesses=" ".join(hit)))

    def matrix(self, file, prefix, req, title, labels, levels, row_data, **kwargs):
        valid, sample, stat = design(title, labels, levels, **kwargs)
        ids = {r: row_id(prefix, i) for i, r in enumerate(valid, 1)}
        self.record(stat, valid, sample, [ids[r] for r in sample])
        rows = []
        for r in valid:
            setup, action, expected, values = row_data(*r)
            rows.append(case(ids[r], req, title, "有效全组合", yn(r in sample),
                             setup, action, expected, **values))
        self.table(file, rows)

    def filters(self):
        labels = ["专业", "学分", "只看有位", "限定一级", "教师含王", "关键词基础"]
        for n, prefix, check in [(3, "P", "E"), (6, "Q", "F")]:
            def select(_):
                if n == 3:
                    return [(a, b, a ^ b) for a, b in product(BINARY, repeat=2)]
                return balanced(6, (0, 1, 0, 0, 0, 0),
                                lambda rows: len({filter_expected(r) for r in rows}) >= 5)

            title = f"课程筛选{n}因素"
            valid, sample, stat = design(title, labels[:n], [BINARY] * n, select=select)
            self.record(stat, valid, sample, [row_id(prefix, i) for i in range(1, len(sample) + 1)])
            rows = []
            for code, group, matrix in [(prefix, "两两抽样", sample), (check, "全量复核", valid)]:
                for i, r in enumerate(matrix, 1):
                    a, b, c, d, e, f = r + (0,) * (6 - n)
                    rows.append(case(row_id(code, i), "R03", title, group, yn(r in sample),
                                     "按固定目录建五门课，容量均为2", "调用高级筛选，按建课次序核对完整结果",
                                     filter_expected(r), bits=as_bits(r), major=("计算机", "数学")[a],
                                     credits=2+b, availableOnly=yn(c), level="1" if d else "不限",
                                     instructor="王" if e else "不限", searchQuery="基础" if f else "不限",
                                     reference=row_id(check, valid.index(r)+1)))
            self.table(f"filter{n}", rows)
            if n == 6:
                strength = covered(sample, 3)
                additions = [dict(id=row_id("F", i), bits=as_bits(r),
                                  new_triples=len(interactions(r, 3)-strength), expected=filter_expected(r))
                             for i, r in enumerate(valid, 1) if r not in sample]
                save(self.base / "analysis/filter6-gain.csv", list(additions[0]), additions)
                if impossible_in_five(6) != 210:
                    raise ValueError("Check the binary minimality proof")

    def finish(self):
        save(self.base / "analysis/models.csv", list(self.summary[0]), self.summary)
        save(self.base / "analysis/witnesses.csv", list(self.pairs[0]), self.pairs)
        print(f"{len(self.ids)} case IDs, {len(self.summary)} models, {len(self.pairs)} feasible pairs")


def password(length, upper, lower, digit, special):
    chars = "".join(x for x, y in zip("Aa1!", (upper, lower, digit, special)) if y)
    word = chars.ljust(length, "~")
    return ("仅使用合成字符串，~ 不属于认可的特殊字符", "调用注册页口令校验",
            "接受" if length >= 8 and all((upper, lower, digit, special)) else "拒绝",
            dict(length=length, upper=yn(upper), lower=yn(lower), digit=yn(digit), special=yn(special), sample=word))


def enroll(portal, full, duplicate, conflict):
    before = 2 if full else 1
    allowed = not (full or duplicate or conflict)
    if portal:
        msg = ("Already enrolled in this course." if duplicate else
               "Schedule conflict with 已选课" if conflict else
               "Failed to enroll in course." if full else "Successfully enrolled in 目标课")
    else:
        msg = ("Successfully enrolled in course." if allowed else
               "Failed to enroll in course. Please check the course ID and try again.")
    return ("已选课周一09:00–10:00。目标课容量2，按条件预置名单后排课",
            "以本人学号从指定入口选目标课，检查提示、名单与人数",
            f"{msg} 人数{before}→{before+int(allowed)}，本人记录{int(duplicate or allowed)}条",
            dict(entry="门户" if portal else "学生菜单", full=yn(full), duplicate=yn(duplicate),
                 conflict=yn(conflict), start="09:30" if conflict else "11:00"))


def capacity(limit, full):
    n = limit if full else limit-1
    msg = ("Failed to enroll in course. Please check the course ID and try again." if full
           else "Successfully enrolled in course.")
    return ("按上限预置其他学生，本人未选", "从学生菜单输入课程编号，读取人数、剩余名额和原始提示",
            f"人数{n}→{limit}，余量{limit-n}→0。{msg}", dict(capacity=limit, before=n, full=yn(full)))


def gpa(c1, g1, c2, g2):
    points = c1*g1 + c2*g2
    formula = f"({c1}×{g1}+{c2}×{g2})÷({c1}+{c2})"
    return ("学生已选甲、乙两门课", "依次录入两门课成绩，读取门户绩点和总学分",
            f"GPA={fmt(Decimal(points) / (c1+c2))}，学分={c1+c2}",
            dict(creditA=c1, gradeA=g1, creditB=c2, gradeB=g2, calculation=formula))


def assignment(submitted, graded, overdue, exam):
    weight = submitted + 2*exam
    points = (80*graded + 120*exam)
    score = fmt(Decimal(points)/weight) if weight else "0.0000"
    return ("作业和考试均为百分制，截止日在两天前或两天后",
            "按列提交、批改并登记考试，再读取迟交、待办和进度",
            f"已提交{yn(submitted)}，得分{80*graded}，迟交{yn(submitted and overdue)}，"
            f"待办{int(not submitted and not overdue)}，进度{score}%",
            dict(state="已批改" if graded else "已提交" if submitted else "未提交",
                 due="已过期" if overdue else "未到期", exam="已考60分" if exam else "未考"))


def study(offset, midnight, minutes):
    return ("每次使用空计划，D 为运行机器的本地当天", "添加一段学习记录，查询本周总分钟数",
            f"{minutes if 0 <= offset < 7 else 0}分钟",
            dict(day=offset, time="00:00" if midnight else "12:00", minutes=minutes))


def auth(same_surname, same_email):
    return ("先注册一名学生，第二名使用另一个用户名", "在真实注册菜单中输入第二名学生信息，核对反馈",
            "Email is already registered. Please use a different email." if same_email else "Registration successful!",
            dict(sameSurname=yn(same_surname), sameEmail=yn(same_email)))


def generate(root):
    book = Book(root)
    book.filters()
    book.matrix("password", "PW", "R01", "密码规则", ["长度", "大写", "小写", "数字", "特殊字符"],
                [(7, 8)] + [BINARY]*4, password,
                select=lambda _: [(7+r[0], *r[1:]) for r in balanced(5, (1,)*5)])
    book.matrix("identity", "ID", "R02", "注册查重", ["同姓", "同邮箱"], [BINARY]*2, auth)
    book.matrix("enrollment", "EN", "R04", "选课规则", ["门户入口", "满员", "重复", "冲突"],
                [BINARY]*4, enroll)
    book.matrix("gpa", "GP", "R05", "加权绩点", ["甲学分", "甲成绩", "乙学分", "乙成绩"],
                [(2, 3), (0, 4), (1, 4), (2, 3)], gpa)
    book.matrix("assignment", "AS", "R06", "作业进度", ["提交", "批改", "过期", "考试完成"],
                [BINARY]*4, assignment, valid_if=lambda r: r[0] >= r[1])
    book.matrix("capacity", "CP", "R09", "课程容量", ["上限", "满员"], [(1, 2, 30), BINARY], capacity)
    book.matrix("weekly", "WK", "R10", "学习计划", ["相对日期", "零点", "分钟"],
                [(-1, 0, 1, 6, 7), BINARY, (30, 90)], study)
    from scenarios import add_scenarios
    add_scenarios(book, case)
    book.finish()


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--out", type=Path, default=ROOT)
    generate(parser.parse_args().out)
