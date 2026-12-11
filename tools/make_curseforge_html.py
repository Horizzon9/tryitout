"""Turn the Modrinth markdown descriptions (publish/ready/*.md) into plain HTML for CurseForge.

Run: python tools/make_curseforge_html.py
Writes publish/curseforge/DESCRIPTION.html and ACIKLAMA_TR.html.
CurseForge's editor only keeps simple tags, so keys use <strong> instead of <code>, and the banner/headers get a
fixed pixel width instead of 100%.
"""
import os
import re

import markdown

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "publish")
OUT = os.path.join(ROOT, "curseforge")


def convert(text: str) -> str:
    html = markdown.markdown(text, extensions=["tables"])
    html = re.sub(r"<code>(.*?)</code>", r"<strong>\1</strong>", html)
    # A key inside bold text would nest <strong> tags: flatten them.
    html = re.sub(r"<strong>([^<]*)<strong>([^<]*)</strong>([^<]*)</strong>", r"<strong>\1\2\3</strong>", html)
    html = html.replace('width="100%"', 'width="800"')
    html = re.sub(r'(<img [^>]*alt="[^"]*")\s*/?>', r"\1>", html)
    return html


def main() -> None:
    os.makedirs(OUT, exist_ok=True)
    for name in ("DESCRIPTION", "ACIKLAMA_TR"):
        with open(os.path.join(ROOT, "ready", name + ".md"), encoding="utf-8") as src:
            html = convert(src.read())
        with open(os.path.join(OUT, name + ".html"), "w", encoding="utf-8") as dst:
            dst.write(html)
        print(name, len(html), "chars")


if __name__ == "__main__":
    main()
