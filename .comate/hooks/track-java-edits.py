#!/usr/bin/env python3
"""Record Java files edited through Comate file tools for the current session.

Stop hook uses this list to determine which Java files were changed in the
current round. The script is best-effort and must never block tool execution.
"""
import hashlib
import json
import os
import re
import sys
from pathlib import Path

STATE_DIR = Path(os.environ.get("COMATE_MALL_HOOK_STATE", "/tmp/comate-mall-stop-hook"))
EXCLUDE_DIRS = {
    "target", "build", "out", "node_modules", "dist", "coverage",
    ".git", ".idea", ".vscode", "generated", ".gradle",
}


def state_file(session_id: str) -> Path:
    safe = re.sub(r"[^A-Za-z0-9_.-]", "_", session_id)[:40]
    digest = hashlib.sha1(session_id.encode("utf-8")).hexdigest()[:8]
    return STATE_DIR / f"{safe}-{digest}.jsonl"


def is_excluded(path: Path, root: Path) -> bool:
    try:
        rel = path.resolve().relative_to(root.resolve())
    except ValueError:
        return True
    return any(part in EXCLUDE_DIRS for part in rel.parts)


def main() -> int:
    try:
        raw = sys.stdin.read()
        if not raw.strip():
            return 0
        data = json.loads(raw)
    except Exception:
        return 0

    session_id = str(data.get("session_id") or data.get("conversation_id") or "default")
    root = Path(data.get("cwd") or os.getcwd())
    tool_name = str(data.get("tool_name") or "")
    tool_input = data.get("tool_input") or {}
    if not isinstance(tool_input, dict):
        return 0

    candidates = []
    for key in ("file_path", "target_file", "path"):
        value = tool_input.get(key)
        if isinstance(value, str) and value.strip():
            candidates.append(value)
    files = tool_input.get("files")
    if isinstance(files, list):
        for item in files:
            if isinstance(item, str):
                candidates.append(item)
            elif isinstance(item, dict):
                for key in ("file_path", "target_file", "path"):
                    if isinstance(item.get(key), str):
                        candidates.append(item[key])

    action = "delete" if "delete" in tool_name.lower() else "edit"
    records = []
    for value in candidates:
        p = Path(value)
        if not p.is_absolute():
            p = root / p
        if p.suffix != ".java":
            continue
        if is_excluded(p, root):
            continue
        records.append({"path": str(p.resolve()), "action": action})

    if records:
        try:
            STATE_DIR.mkdir(parents=True, exist_ok=True)
            with state_file(session_id).open("a", encoding="utf-8") as fh:
                for record in records:
                    fh.write(json.dumps(record, ensure_ascii=False) + "\n")
        except Exception:
            pass
    return 0


if __name__ == "__main__":
    sys.exit(main())
