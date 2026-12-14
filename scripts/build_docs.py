"""Render Markdown docs to styled HTML (design: design-system/MASTER.md)."""
import html
import re
import sys
from pathlib import Path

import markdown

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "docs" / "html"

CSS = """
:root{--bg:#F8FAFC;--card:#fff;--fg:#0F172A;--muted:#475569;--line:#CBD5E1;--accent:#15803D}
@media(prefers-color-scheme:dark){:root{--bg:#020617;--card:#0E1223;--fg:#F8FAFC;--muted:#94A3B8;--line:#334155;--accent:#22C55E}}
*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--fg);font:16px/1.65 'IBM Plex Sans',system-ui,sans-serif}
.layout{display:grid;grid-template-columns:260px minmax(0,1fr);gap:32px;max-width:1240px;margin:auto;padding:32px}
nav{position:sticky;top:32px;align-self:start;max-height:calc(100vh - 64px);overflow:auto}
nav a{display:block;padding:6px 12px;border-left:2px solid var(--line);color:var(--muted);text-decoration:none;transition:color .2s,border-color .2s}
nav a:hover,nav a[aria-current]{color:var(--fg);border-color:var(--accent)}
a{color:var(--accent)}a:focus-visible{outline:2px solid var(--accent);outline-offset:2px}
main{background:var(--card);border:1px solid var(--line);border-radius:12px;padding:40px}
h1,h2,h3,code,pre{font-family:'JetBrains Mono',ui-monospace,monospace}h1{margin-top:0;border-bottom:3px solid var(--accent);padding-bottom:12px}
h2{margin-top:2.2em;font-size:1.25rem}
.scroll{overflow-x:auto}table{border-collapse:collapse;width:100%}th,td{border:1px solid var(--line);padding:8px 12px;text-align:left}th{color:var(--accent)}
pre{background:#0E1223;color:#F8FAFC;border:1px solid #334155;border-radius:8px;padding:16px;overflow-x:auto}
.mermaid{background:#fff;color:#0F172A;border-radius:8px;padding:16px;text-align:center;overflow-x:auto;font-family:Arial,sans-serif;line-height:normal}
@media(max-width:768px){.layout{grid-template-columns:minmax(0,1fr);padding:12px}nav{position:static}main{padding:20px}}
@media(prefers-reduced-motion:reduce){*{transition:none!important}}
"""

PAGE = """<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>{title} · social-publisher</title>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=IBM+Plex+Sans:wght@400;600&family=JetBrains+Mono:wght@500;700&display=swap">
<style>{css}</style></head><body><div class="layout"><nav aria-label="Documents">{nav}</nav><main>{body}</main></div>
<script type="module">import mermaid from "https://cdn.jsdelivr.net/npm/mermaid@11/dist/mermaid.esm.min.mjs";
mermaid.initialize({{startOnLoad:false,theme:"neutral",fontFamily:"Arial, sans-serif",deterministicIds:true}});
await document.fonts.ready;
let n=0;for(const el of document.querySelectorAll(".mermaid")){{const {{svg}}=await mermaid.render("diagram-"+(n++),el.textContent);el.innerHTML=svg;}}</script></body></html>
"""


def title_of(path):
    first = path.read_text(encoding="utf-8").splitlines()[0]
    return first.lstrip("# ").strip()


def render(path):
    text = path.read_text(encoding="utf-8")
    diagrams = []

    def stash(match):
        diagrams.append(match.group(1))
        return f"\n\nMERMAID{len(diagrams) - 1}\n\n"

    text = re.sub(r"```mermaid\n(.*?)```", stash, text, flags=re.S)
    body = markdown.markdown(text, extensions=["tables", "fenced_code", "toc"])
    for i, source in enumerate(diagrams):
        body = body.replace(f"<p>MERMAID{i}</p>", f'<div class="mermaid">{html.escape(source)}</div>')
    return body.replace("<table>", '<div class="scroll"><table>').replace("</table>", "</table></div>")


def main():
    sources = sorted((ROOT / "docs").rglob("*.md"))
    extra = [Path(a).resolve() for a in sys.argv[1:]]
    pages = sources + [p for p in extra if p not in sources]
    OUT.mkdir(parents=True, exist_ok=True)
    for page in extra or pages:
        links = "".join(
            f'<a href="{p.stem}.html"{" aria-current=page" if p == page else ""}>{html.escape(title_of(p))}</a>'
            for p in pages)
        target = OUT / f"{page.stem}.html"
        target.write_text(PAGE.format(title=html.escape(title_of(page)), css=CSS, nav=links, body=render(page)),
                          encoding="utf-8")
        print(target.relative_to(ROOT))
    if not extra:
        index = "".join(f'<li><a href="{p.stem}.html">{html.escape(title_of(p))}</a></li>' for p in pages)
        nav = "".join(f'<a href="{p.stem}.html">{html.escape(title_of(p))}</a>' for p in pages)
        (OUT / "index.html").write_text(
            PAGE.format(title="Documentation", css=CSS, nav=nav, body=f"<h1>social-publisher</h1><ul>{index}</ul>"),
            encoding="utf-8")


if __name__ == "__main__":
    main()
