"""Build the offline classroom page using the same snapshots as the two JUnit projects."""

from argparse import ArgumentParser
from base64 import b64encode
from pathlib import Path
import os
import json

HERE = Path(__file__).resolve().parent
WEB = HERE / "web"
FONTS = HERE / "fonts"
PAGE = "00_组合测试查阅.html"
FAVICON = (
    "data:image/svg+xml,"
    "%3Csvg viewBox='0 0 32 32' xmlns='http://www.w3.org/2000/svg'%3E"
    "%3Cpath fill='%23d7ab66' d='M3 8L16 1L29 8L16 15Z M3 11L14 17V30L3 24Z'/%3E"
    "%3Cpath fill='%23565e65' d='M18 30V17L29 11V24Z'/%3E"
    "%3C/svg%3E"
)
CSS = ("palette", "styles", "board", "records", "responsive", "projection")
JS = ("base", "space", "lab", "coverage", "records", "study", "evidence", "app")


def text(path):
    return path.read_text(encoding="utf-8")


def render(data, out):
    out.mkdir(parents=True, exist_ok=True)
    styles = "\n".join(text(WEB / (f + ".css")) for f in CSS)
    for theme in ("paper", "ink"):
        # Use the same background plates in the offline file and the local Java demo.
        plate = b64encode((WEB / "art" / (theme + ".webp")).read_bytes()).decode("ascii")
        styles = styles.replace("@@" + theme + "@@", plate)
    for family in ["geist", "geist-mono"]:
        encoded = b64encode((FONTS / (family + "-latin-wght-normal.woff2")).read_bytes()).decode()
        license_text = text(FONTS / (family + "-LICENSE.txt")).replace("*/", "* /")
        styles = "/*\n" + license_text + "\n*/\n" + styles.replace("@@" + family + "@@", encoded)
    body = "\n".join(text(WEB / (f + ".js")) for f in JS)
    if "</script" in body.lower() or "</style" in styles.lower():
        raise ValueError("Unexpected closing tag")
    data["links"] = [
        f.name
        for f in sorted(out.glob("[0-9][0-9]_*"))
        if f.name != PAGE and f.is_file() and f.suffix in (".xlsx", ".html", ".pdf", ".md", ".txt")
    ]
    data["extras"] = [
        p.relative_to(out).as_posix()
        for p in sorted(out.rglob("*"))
        if p.is_file() and p.relative_to(out).parts[0] in ("06_分工材料", "07_执行证据", "08_源码与复现")
    ]
    payload = json.dumps(data, ensure_ascii=False, separators=(",", ":")).replace("<", r"\u003c")
    result = (
        text(WEB / "index.html")
        .replace("@@icon@@", FAVICON)
        .replace("/*STYLES*/", styles)
        .replace("/*APP*/", body)
        .replace("/*DATA*/", payload)
    )
    (out / PAGE).write_bytes(result.encode("utf-8"))
    print(f"Offline page: {data['study']['tests']} main tests, {len(data['tests'])} comparisons, {len(data['models'])} models.")


if __name__ == "__main__":
    p = ArgumentParser()
    p.add_argument("--base", type=Path, default=HERE.parent)
    p.add_argument("--fixed", type=Path, required=True)
    p.add_argument("--out", type=Path, required=True)
    args = p.parse_args()
    os.environ.update(
        SEMINAR_BASE=str(args.base.resolve()),
        SEMINAR_FIX=str(args.fixed.resolve()),
        SEMINAR_OUT=str(args.out.resolve()),
    )
    from data_model import load
    from materials import build_materials

    snapshot = load()
    build_materials(snapshot, args.out.resolve())
    render(snapshot, args.out.resolve())
