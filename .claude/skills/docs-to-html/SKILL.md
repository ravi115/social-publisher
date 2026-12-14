---
name: docs-to-html
description: Turn the Markdown docs (PRD, architecture, LLD, ADRs) into styled HTML pages.
---
```bash
python3 -m venv .venv && .venv/bin/pip install -q markdown==3.7
.venv/bin/python scripts/build_docs.py               # all docs
.venv/bin/python scripts/build_docs.py path/to.md    # one file
```
Output goes to `docs/html/`. The look follows `design-system/MASTER.md`; use the `ui-ux-pro-max` skill to change it. Diagrams and fonts load from a CDN, so viewing needs a network connection.
