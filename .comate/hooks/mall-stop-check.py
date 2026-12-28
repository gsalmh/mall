#!/usr/bin/env python3
"""Comate Stop hook for the mall project.

- Summarizes Java files changed in the current round (excluding generated dirs).
- Skips checks when only docs / no Java files were changed.
- Runs Checkstyle (or Spotless if configured) per affected Maven module, without
  rewriting source code.
- Runs regression tests per affected module.
- Requires concurrency + duplicate-callback test coverage when refund logic is
  touched.
- Blocks the first failed stop so the agent can fix and recheck. After one
  automatic recheck, remaining failures are reported as risks and handed to a
  human (stops execution with a message).
"""
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(os.environ.get("MALL_HOOK_ROOT", Path(__file__).resolve().parents[2])).resolve()
STATE_DIR = Path(os.environ.get("COMATE_MALL_HOOK_STATE", "/tmp/comate-mall-stop-hook"))
EXCLUDE_DIRS = {
    "target", "build", "out", "node_modules", "dist", "coverage",
    ".git", ".idea", ".vscode", "generated", ".gradle",
}
MAX_VIOLATIONS = 60
MAVEN_TIMEOUT = 600

CHECKSTYLE_RE = re.compile(
    r"^\[(?:ERROR|WARN)\]\s+(?P<file>[^:\n]+\.java):(?P<line>\d+)(?::(?P<col>\d+))?:\s*(?P<msg>.+?)\s*$"
)
TEST_FAIL_RE = re.compile(r"^(?P<case>[A-Za-z0-9_$.]+\.[A-Za-z0-9_$]+(?:\([^)]*\))?)(?::\d+)?\s")
TEST_SUMMARY_RE = re.compile(
    r"Tests run:\s*(\d+),\s*Failures:\s*(\d+),\s*Errors:\s*(\d+),\s*Skipped:\s*(\d+)"
)
REFUND_RE = re.compile(r"refund|退款", re.IGNORECASE)
CONCURRENT_RE = re.compile(
    r"concurrent|并发|ExecutorService|CountDownLatch|CyclicBarrier|CompletableFuture"
    r"|parallelStream|RepeatedTest|Thread\s*\(|new\s+Thread|ThreadPool",
    re.IGNORECASE,
)
DUP_CALLBACK_RE = re.compile(
    r"duplicate|重复|idempot|幂等|callback|回调", re.IGNORECASE
)
ASSERT_RE = re.compile(
    r"\bassert[A-Za-z]*\s*\(|\bverify\s*\(|\bfail\s*\("
)


def emit(payload):
    sys.stdout.write(json.dumps(payload, ensure_ascii=False) + "\n")


def state_file(session_id):
    safe = re.sub(r"[^A-Za-z0-9_.-]", "_", session_id)[:40]
    digest = hashlib.sha1(session_id.encode("utf-8")).hexdigest()[:8]
    return STATE_DIR / f"{safe}-{digest}.jsonl"


def load_tracked(session_id):
    path = state_file(session_id)
    records = []
    if not path.exists():
        return records
    try:
        for line in path.read_text(encoding="utf-8").splitlines():
            line = line.strip()
            if not line:
                continue
            try:
                item = json.loads(line)
            except ValueError:
                continue
            if isinstance(item, dict) and isinstance(item.get("path"), str):
                records.append(item)
    except OSError:
        return []
    return records


def clear_tracked(session_id):
    try:
        state_file(session_id).unlink()
    except OSError:
        pass


def git_output(*args):
    try:
        proc = subprocess.run(
            ["git", *args], cwd=str(ROOT), capture_output=True, text=True, timeout=30
        )
    except Exception:
        return None
    if proc.returncode != 0:
        return None
    return proc.stdout


def has_git_head():
    return git_output("rev-parse", "--verify", "HEAD") is not None


def is_excluded(path):
    try:
        rel = path.resolve().relative_to(ROOT)
    except ValueError:
        return True
    return any(part in EXCLUDE_DIRS for part in rel.parts)


def collect_changes(session_id):
    changed = {}
    deleted = set()

    for record in load_tracked(session_id):
        path = Path(record["path"])
        if path.suffix != ".java" or is_excluded(path):
            continue
        changed[path.resolve()] = record.get("action", "edit")
        if record.get("action") == "delete":
            deleted.add(path.resolve())

    if has_git_head():
        listed = []
        for args in (
            ("diff", "--name-only", "HEAD"),
            ("diff", "--cached", "--name-only"),
            ("ls-files", "--others", "--exclude-standard"),
        ):
            out = git_output(*args)
            if out:
                listed.extend(line.strip() for line in out.splitlines() if line.strip())
        for rel in listed:
            path = (ROOT / rel).resolve()
            if path.suffix != ".java" or is_excluded(path):
                continue
            changed.setdefault(path, "edit")
        diff_del = git_output("diff", "--name-only", "--diff-filter=D", "HEAD")
        if diff_del:
            for rel in diff_del.splitlines():
                path = (ROOT / rel.strip()).resolve()
                if path.suffix == ".java":
                    deleted.add(path)
    return changed, deleted


def module_of(path):
    current = path.parent
    while True:
        if (current / "pom.xml").exists():
            rel = current.resolve().relative_to(ROOT).as_posix()
            return rel
        if current == ROOT or current.parent == current:
            return "."
        current = current.parent


def pom_has(root_pom_text, module, artifact):
    candidates = [root_pom_text]
    module_pom = ROOT / module / "pom.xml"
    if module != "." and module_pom.exists():
        try:
            candidates.append(module_pom.read_text(encoding="utf-8"))
        except OSError:
            pass
    return any(artifact in text for text in candidates)


def run_maven(module, goal_args):
    cmd = ["mvn", "-B", "-pl", module]
    if goal_args[0] == "test":
        cmd.extend(["-am"])
    cmd.extend(goal_args)
    try:
        proc = subprocess.run(
            cmd, cwd=str(ROOT), capture_output=True, text=True, timeout=MAVEN_TIMEOUT
        )
        return proc.returncode, (proc.stdout or "") + (proc.stderr or ""), cmd
    except subprocess.TimeoutExpired as exc:
        output = (exc.stdout or "") + (exc.stderr or "")
        return 124, output + f"\n[ERROR] 命令超时（{MAVEN_TIMEOUT}s）", cmd
    except Exception as exc:
        return 127, f"[ERROR] 无法执行命令: {exc}", cmd


def tail_lines(text, count=8):
    lines = [line for line in text.splitlines() if line.strip()]
    return "\n".join(lines[-count:])


def parse_checkstyle(output):
    violations = []
    for line in output.splitlines():
        match = CHECKSTYLE_RE.match(line.strip())
        if not match:
            continue
        file_path = match.group("file")
        try:
            file_path = str(Path(file_path).resolve().relative_to(ROOT))
        except Exception:
            pass
        violations.append({
            "file": file_path,
            "line": int(match.group("line")),
            "col": match.group("col"),
            "msg": match.group("msg"),
        })
    return violations


def check_style(module, root_pom_text):
    uses_spotless = pom_has(root_pom_text, module, "spotless-maven-plugin")
    uses_checkstyle = pom_has(root_pom_text, module, "maven-checkstyle-plugin")
    if uses_spotless:
        tool = "Spotless"
        goal = ["spotless:check"]
    elif uses_checkstyle:
        tool = "Checkstyle"
        goal = ["checkstyle:check"]
    else:
        return {
            "tool": "Checkstyle/Spotless",
            "status": "not_run",
            "detail": "未在 pom.xml 中找到 Checkstyle 或 Spotless 插件配置，未执行",
        }
    if shutil.which("mvn") is None:
        return {
            "tool": tool,
            "status": "not_run",
            "detail": "mvn 不可用，未执行",
            "cmd": "mvn -B -pl " + module + " " + goal[0],
        }
    code, output, cmd = run_maven(module, goal)
    violations = parse_checkstyle(output) if tool == "Checkstyle" else []
    if violations:
        return {
            "tool": tool,
            "status": "fail",
            "violations": violations,
            "detail": f"{len(violations)} 处违规",
            "cmd": " ".join(cmd),
        }
    if code != 0 and tool == "Spotless":
        return {
            "tool": tool,
            "status": "fail",
            "violations": [],
            "detail": "Spotless 检查未通过",
            "excerpt": tail_lines(output),
            "cmd": " ".join(cmd),
        }
    if code != 0:
        return {
            "tool": tool,
            "status": "not_run",
            "detail": "检查执行失败（工具/配置错误），未完成检查",
            "excerpt": tail_lines(output),
            "cmd": " ".join(cmd),
        }
    return {
        "tool": tool,
        "status": "pass",
        "detail": "通过",
        "cmd": " ".join(cmd),
    }


def parse_test_output(output):
    failures = []
    skipped = 0
    total = 0
    seen_fail = False
    for line in output.splitlines():
        stripped = line.strip()
        if stripped.startswith("[ERROR] Failures:") or stripped.startswith("[ERROR] Errors:"):
            seen_fail = True
            continue
        if stripped.startswith("[INFO] Results:"):
            seen_fail = False
        if "<<< FAILURE!" in stripped or "<<< ERROR!" in stripped:
            case = stripped.replace("[ERROR]", "").strip()
            case = re.split(r"\s+--\s+|<<<", case)[0].strip()
            if case:
                failures.append(case)
            seen_fail = False
            continue
        if seen_fail and stripped.startswith("[ERROR]"):
            candidate = stripped[len("[ERROR]"):].strip()
            match = TEST_FAIL_RE.match(candidate)
            if match:
                failures.append(match.group("case"))
                continue
        if "Tests run:" in stripped:
            match = TEST_SUMMARY_RE.search(stripped)
            if match:
                run_count, fail_count, error_count, skip_count = map(int, match.groups())
                total = run_count
                skipped = skip_count
                if fail_count or error_count:
                    seen_fail = True
    # Deduplicate while keeping order
    deduped = []
    for item in failures:
        if item not in deduped:
            deduped.append(item)
    return total, skipped, deduped


def run_tests(module):
    if shutil.which("mvn") is None:
        return {
            "status": "not_run",
            "detail": "mvn 不可用，测试未执行",
            "cmd": f"mvn -B -pl {module} -am test",
        }
    code, output, cmd = run_maven(module, ["test"])
    total, skipped, failures = parse_test_output(output)
    result = {
        "cmd": " ".join(cmd),
        "total": total,
        "skipped": skipped,
        "failures": failures,
    }
    if code == 0 and not failures:
        if total == 0:
            result.update({
                "status": "not_run",
                "detail": "未执行任何测试（无测试用例）",
            })
        elif skipped > 0:
            result.update({
                "status": "not_run",
                "detail": f"存在跳过测试，未完全执行（Skipped={skipped}）",
            })
        else:
            result.update({"status": "pass", "detail": f"通过（{total} 个用例）"})
        return result
    if failures or total > 0:
        result.update({
            "status": "fail",
            "detail": f"测试未通过（失败 {len(failures)} 个，跳过 {skipped} 个）",
        })
    else:
        result.update({
            "status": "not_run",
            "detail": "测试执行失败（编译或环境错误），未完成测试",
            "excerpt": tail_lines(output),
        })
    return result


def check_refund_coverage(modules, changed):
    refund_changed = False
    for path in changed:
        if path.name and REFUND_RE.search(path.name):
            refund_changed = True
            break
        try:
            if REFUND_RE.search(path.read_text(encoding="utf-8", errors="ignore")):
                refund_changed = True
                break
        except OSError:
            continue
    if not refund_changed:
        return None

    concurrency_covered = False
    duplicate_covered = False
    for module in modules:
        base = ROOT if module == "." else ROOT / module
        test_root = base / "src" / "test"
        if not test_root.exists():
            continue
        for path in test_root.rglob("*.java"):
            try:
                text = path.read_text(encoding="utf-8", errors="ignore")
            except OSError:
                continue
            if not REFUND_RE.search(text) and not REFUND_RE.search(path.name):
                continue
            if CONCURRENT_RE.search(text):
                concurrency_covered = True
            if DUP_CALLBACK_RE.search(text):
                duplicate_covered = True
    missing = []
    if not concurrency_covered:
        missing.append("并发申请")
    if not duplicate_covered:
        missing.append("重复回调")
    if not missing:
        return None
    return {
        "status": "fail",
        "detail": "退款逻辑改动缺少测试覆盖（未执行）：" + "、".join(missing),
        "missing": missing,
    }


def check_test_integrity(changed, deleted):
    issues = []
    for path in sorted(deleted):
        rel = path.relative_to(ROOT).as_posix() if path.is_relative_to(ROOT) else str(path)
        if path.name.endswith("Test.java") or "/src/test/" in rel:
            issues.append(f"禁止删除测试文件：{rel}")
    if has_git_head():
        for path in changed:
            if path in deleted or not path.exists():
                continue
            rel = path.relative_to(ROOT).as_posix() if path.is_relative_to(ROOT) else str(path)
            if "/src/test/" not in rel and not path.name.endswith("Test.java"):
                continue
            try:
                old = subprocess.run(
                    ["git", "show", f"HEAD:{rel}"],
                    cwd=str(ROOT), capture_output=True, text=True, timeout=15,
                )
            except Exception:
                continue
            if old.returncode != 0:
                continue
            try:
                new_text = path.read_text(encoding="utf-8", errors="ignore")
            except OSError:
                continue
            old_count = len(ASSERT_RE.findall(old.stdout or ""))
            new_count = len(ASSERT_RE.findall(new_text))
            if new_count < old_count:
                issues.append(
                    f"疑似弱化断言：{rel} 断言数量 {old_count} -> {new_count}"
                )
    return issues


def format_report(title, changed, modules, checks, refund_issue, integrity_issues):
    lines = [title, "", "本轮修改的 Java 文件："]
    for path in sorted(changed):
        rel = path.relative_to(ROOT).as_posix() if path.is_relative_to(ROOT) else str(path)
        lines.append(f"- {rel}")
    lines.append("")
    lines.append("受影响模块：" + (", ".join(modules) if modules else "无"))
    if integrity_issues:
        lines.append("")
        lines.append("[测试完整性] 未通过：")
        lines.extend(f"- {issue}" for issue in integrity_issues)
    if refund_issue:
        lines.append("")
        lines.append(f"[退款测试覆盖] {refund_issue['detail']}")
    for module, results in checks.items():
        lines.append("")
        lines.append(f"模块 {module}：")
        style = results["style"]
        if style["status"] == "pass":
            lines.append(f"- [{style['tool']}] 通过")
        elif style["status"] == "fail":
            lines.append(f"- [{style['tool']}] 未通过：{style['detail']}")
            violations = style.get("violations", [])
            shown = 0
            for violation in violations:
                if shown >= MAX_VIOLATIONS:
                    break
                col = f":{violation['col']}" if violation.get("col") else ""
                lines.append(
                    f"  {violation['file']}:{violation['line']}{col}: {violation['msg']}"
                )
                shown += 1
            if len(violations) > shown:
                remaining = len(violations) - shown
                lines.append(f"  ... 其余 {remaining} 处违规详情已省略，文件与行号汇总：")
                by_file = {}
                for violation in violations:
                    by_file.setdefault(violation["file"], []).append(str(violation["line"]))
                for file_path, line_nums in by_file.items():
                    lines.append(f"  {file_path}: 行 {', '.join(line_nums)}")
            if style.get("excerpt"):
                lines.extend(f"  {line}" for line in style["excerpt"].splitlines())
            lines.append(f"  复跑命令：{style['cmd']}")
        else:
            lines.append(f"- [{style['tool']}] 未执行：{style['detail']}")
            if style.get("excerpt"):
                lines.extend(f"  {line}" for line in style["excerpt"].splitlines())
            if style.get("cmd"):
                lines.append(f"  复跑命令：{style['cmd']}")
        tests = results["tests"]
        if tests["status"] == "pass":
            lines.append(f"- [回归测试] 通过：{tests['detail']}")
        elif tests["status"] == "fail":
            lines.append(f"- [回归测试] 未通过：{tests['detail']}")
            for case in tests.get("failures", []):
                lines.append(f"  失败用例：{case}")
            if tests.get("excerpt"):
                lines.extend(f"  {line}" for line in tests["excerpt"].splitlines())
            lines.append(f"  复跑命令：{tests['cmd']}")
        else:
            lines.append(f"- [回归测试] 未执行：{tests['detail']}")
            if tests.get("excerpt"):
                lines.extend(f"  {line}" for line in tests["excerpt"].splitlines())
            lines.append(f"  复跑命令：{tests['cmd']}")
    return "\n".join(lines)


def main():
    try:
        raw = sys.stdin.read()
        event = json.loads(raw) if raw.strip() else {}
    except Exception:
        event = {}
    if not isinstance(event, dict):
        event = {}

    session_id = str(event.get("session_id") or event.get("conversation_id") or "default")
    try:
        loop_count = int(event.get("loop_count") or 0)
    except (TypeError, ValueError):
        loop_count = 0

    changed, deleted = collect_changes(session_id)
    if not changed:
        clear_tracked(session_id)
        return 0

    modules = sorted({module_of(path) for path in changed})
    root_pom = ""
    try:
        root_pom = (ROOT / "pom.xml").read_text(encoding="utf-8")
    except OSError:
        pass

    checks = {}
    failed = False
    for module in modules:
        style = check_style(module, root_pom)
        tests = run_tests(module)
        checks[module] = {"style": style, "tests": tests}
        if style["status"] != "pass" or tests["status"] != "pass":
            failed = True

    integrity_issues = check_test_integrity(changed, deleted)
    refund_issue = check_refund_coverage(modules, changed)
    if integrity_issues or refund_issue:
        failed = True

    if not failed:
        clear_tracked(session_id)
        return 0

    if loop_count == 0:
        report = format_report(
            "[Stop Hook] 检查未通过，已阻止结束。请修复以下问题后重新结束（最多自动复查一次）；不得删除测试或弱化断言。",
            changed, modules, checks, refund_issue, integrity_issues,
        )
        emit({"decision": "block", "reason": report})
        return 0

    report = format_report(
        "[Stop Hook] 自动复查后仍未通过，已停止自动修复并转人工处理。风险：遗留违规或失败测试可能合入；请人工确认后再继续。",
        changed, modules, checks, refund_issue, integrity_issues,
    )
    clear_tracked(session_id)
    emit({"continue": False, "stopReason": report})
    return 0


if __name__ == "__main__":
    sys.exit(main())
