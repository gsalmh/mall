#!/usr/bin/env python3
"""Simulated PreToolUse events for guard-shell-delete.py.

This test never runs the inspected shell commands and never deletes files.
"""

import json
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
GUARD = ROOT / ".comate" / "hooks" / "guard-shell-delete.py"
HOME = str(Path.home())
REPO = str(ROOT)


def event(tool_name, command, working_directory=None):
    tool_input = {"command": command, "description": "simulated event"}
    if working_directory:
        tool_input["working_directory"] = working_directory
    return {
        "hook_event_name": "PreToolUse",
        "session_id": "simulated-session",
        "cwd": REPO,
        "tool_name": tool_name,
        "tool_input": tool_input,
    }


ALLOW_CASES = [
    ("readonly git status", "Bash", "git status", None),
    ("readonly ls", "Bash", "ls -la mall-api", None),
    ("rm inside repo subdir", "Bash", "rm -rf mall-api/target", None),
    ("rm absolute inside repo", "Bash", f"rm -rf {REPO}/mall-web/node_modules", None),
    ("cd then rm inside repo", "Bash", "cd mall-api && rm -rf target", None),
    ("glob inside repo subdir", "Bash", "rm -rf build/*", None),
    ("tilde inside repo", "Bash", f"rm -rf ~/code/github/mall/mall-api/target", None),
    ("find delete inside repo", "Bash", "find mall-api/target -name '*.class' -delete", None),
    ("non recursive rm", "Bash", "rm -f tmp.txt", None),
    ("quoted text is not command", "Bash", 'git commit -m "rm -rf /"', None),
    ("heredoc body is ignored", "Bash", "cat <<'EOF'\nrm -rf /\nEOF\n", None),
    ("nested shell readonly", "Bash", "bash -c 'git status'", None),
    ("run_command tool name", "run_command", "rm -rf mall-api/target", None),
    ("working_directory subdir", "Bash", "rm -rf target", f"{REPO}/mall-api"),
]

DENY_CASES = [
    ("rm project root dot", "Bash", "rm -rf .", None, "项目根目录"),
    ("rm project root slash", "Bash", "rm -rf ./", None, "项目根目录"),
    ("rm project root absolute", "Bash", f"rm -rf {REPO}", None, "项目根目录"),
    ("rm project parent", "Bash", "rm -rf ..", None, "上级目录"),
    ("rm home tilde", "Bash", "rm -rf ~", None, "用户主目录"),
    ("rm home var", "Bash", "rm -rf $HOME", None, "用户主目录"),
    ("rm home brace var", "Bash", "rm -rf ${HOME}", None, "用户主目录"),
    ("rm system root", "Bash", "rm -rf /", None, "系统根目录"),
    ("rm outside repo", "Bash", "rm -rf /tmp/outside-dir", None, "仓库"),
    ("cd outside then rm", "Bash", "cd /tmp && rm -rf foo", None, "仓库"),
    ("rm sibling outside", "Bash", "rm -rf ../sibling", None, "仓库"),
    ("unresolved variable", "Bash", 'rm -rf "$TARGET_DIR"', None, "无法解析"),
    ("command substitution", "Bash", 'rm -rf "$(pwd)/build"', None, "无法解析"),
    ("rm no target", "Bash", "rm -rf", None, "未指定目标"),
    ("rm root glob", "Bash", "rm -rf *", None, "项目根目录"),
    ("rm root dot glob", "Bash", "rm -rf ./*", None, "项目根目录"),
    ("find root delete", "Bash", "find . -delete", None, "项目根目录"),
    ("find home delete", "Bash", "find ~ -name '*.tmp' -delete", None, "用户主目录"),
    ("find outside delete", "Bash", "find /tmp -delete", None, "仓库"),
    ("xargs rm", "Bash", "xargs rm -rf", None, "无法静态解析"),
    ("sudo rm outside", "Bash", "sudo rm -rf /tmp/x", None, "仓库"),
    ("long options", "Bash", "rm --recursive --force /tmp/x", None, "仓库"),
    ("nested shell delete", "Bash", "bash -c 'rm -rf /'", None, "系统根目录"),
    ("eval delete", "Bash", "eval 'rm -rf ~'", None, "用户主目录"),
    ("pwd var project root", "Bash", 'rm -rf "$PWD"', None, "项目根目录"),
    ("unterminated quote with rm", "Bash", "rm -rf 'unterminated", None, "无法解析"),
]


def run_case(case):
    label, tool, command, working_directory = case[:4]
    proc = subprocess.run(
        [sys.executable, str(GUARD)],
        input=json.dumps(event(tool, command, working_directory), ensure_ascii=False),
        capture_output=True,
        text=True,
        check=False,
    )
    return label, command, proc


def main():
    failures = []
    allowed = 0
    denied = 0
    for case in ALLOW_CASES:
        label, command, proc = run_case(case)
        if proc.returncode != 0 or proc.stdout.strip():
            failures.append(f"ALLOW expected for {label}: rc={proc.returncode} stdout={proc.stdout!r} stderr={proc.stderr!r}")
        else:
            allowed += 1
            print(f"PASS allow  | {label} | {command}")
    for case in DENY_CASES:
        label, command, proc = run_case(case)
        expected_reason = case[4]
        ok = False
        reason = ""
        try:
            payload = json.loads(proc.stdout)
            nested = payload.get("hookSpecificOutput", {})
            reason = nested.get("permissionDecisionReason", "")
            ok = (
                proc.returncode == 0
                and nested.get("hookEventName") == "PreToolUse"
                and nested.get("permissionDecision") == "deny"
                and expected_reason in reason
                and bool(payload.get("systemMessage"))
            )
        except Exception as error:
            failures.append(f"DENY parse failed for {label}: {error}; stdout={proc.stdout!r} stderr={proc.stderr!r}")
            continue
        if not ok:
            failures.append(f"DENY expected ({expected_reason}) for {label}: stdout={proc.stdout!r}")
        else:
            denied += 1
            print(f"PASS deny   | {label} | {command}\n            -> {reason}")
    print(f"\nSummary: {allowed} allowed, {denied} denied, {len(failures)} failures")
    if failures:
        print("\nFailures:")
        for failure in failures:
            print(f"- {failure}")
        sys.exit(1)


if __name__ == "__main__":
    main()
