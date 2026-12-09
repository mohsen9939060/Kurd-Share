# Manual source
`docs/Manual.html` is generated. Edit the content in `content*.py` (one `section(...)` per block),
colors in `lib.py` (THEMES), then run from the repo root:

    python3 docs/manual-src/build.py

Needs only Python 3 (no packages). Bump VERSION in `build.py` each step.
