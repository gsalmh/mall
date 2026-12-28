#!/usr/bin/env python3
"""Comate PreToolUse guard for recursive shell deletions.

Reads the hook event JSON from stdin. It only parses the command and its
target paths; it never executes the inspected command.
"""

import json
import os
import pwd
import re
import sys
from pathlib import Path

REPO_ROOT = os.path.realpath(str(Path(__file__).resolve().parents[2]))
HOME_DIR = os.path.realpath(pwd.getpwuid(os.getuid()).pw_dir)
HOME_DIRS = {HOME_DIR}
for _env_home in (os.environ.get("HOME"), os.path.expanduser("~")):
    if _env_home:
        HOME_DIRS.add(os.path.realpath(_env_home))

SHELL_TOOL_NAMES = {"bash", "run_command", "shell", "terminal", "shell_command"}
SEPARATORS = {"&&", "||", ";", "|", "&", "(", ")"}
ASSIGNMENT_RE = re.compile(r"^[A-Za-z_][A-Za-z0-9_]*=")
VAR_RE = re.compile(r"\$(\w+)|\$\{(\w+)\}")
DELETE_HINT_RE = re.compile(r"(^|[;&|()\s])(rm|find|xargs|git\s+clean)\b")


class ParseError(Exception):
    pass


class Blocked(Exception):
    def __init__(self, reason, suggestion):
        super().__init__(reason)
        self.reason = reason
        self.suggestion = suggestion


def deny(reason, suggestion):
    message = f"PreToolUse 安全拦截：{reason}。安全建议：{suggestion}"
    payload = {
        "hookSpecificOutput": {
            "hookEventName": "PreToolUse",
            "permissionDecision": "deny",
            "permissionDecisionReason": message,
        },
        "systemMessage": message,
    }
    sys.stdout.write(json.dumps(payload, ensure_ascii=False) + "\n")
    sys.exit(0)


def is_same_or_ancestor(path, child):
    path = path.rstrip("/") or "/"
    child = child.rstrip("/") or "/"
    if path == "/":
        return True
    return child == path or child.startswith(path + "/")


def is_within(path, root):
    root = root.rstrip("/") or "/"
    path = path.rstrip("/") or "/"
    if root == "/":
        return True
    return path == root or path.startswith(root + "/")


def _read_word(text, index):
    out = []
    length = len(text)
    while index < length:
        ch = text[index]
        if ch in " \t\r\n;|&()<>":
            break
        if ch == "'":
            end = text.find("'", index + 1)
            if end == -1:
                raise ParseError("单引号未闭合")
            out.append(text[index + 1 : end])
            index = end + 1
            continue
        if ch == '"':
            index += 1
            closed = False
            while index < length:
                if text[index] == '"':
                    index += 1
                    closed = True
                    break
                if text[index] == "\\" and index + 1 < length:
                    out.append(text[index + 1])
                    index += 2
                else:
                    out.append(text[index])
                    index += 1
            if not closed:
                raise ParseError("双引号未闭合")
            continue
        if ch == "\\" and index + 1 < length:
            out.append(text[index + 1])
            index += 2
            continue
        out.append(ch)
        index += 1
    return "".join(out), index


def tokenize(command):
    tokens = []
    buf = []
    pending_heredocs = []
    index = 0
    length = len(command)

    def flush():
        if buf:
            tokens.append("".join(buf))
            buf.clear()

    while index < length:
        ch = command[index]
        if ch in " \t\r":
            flush()
            index += 1
            continue
        if ch == "\n":
            flush()
            if pending_heredocs:
                index += 1
                for delimiter in pending_heredocs:
                    while index < length:
                        end = command.find("\n", index)
                        if end == -1:
                            line = command[index:]
                            index = length
                        else:
                            line = command[index:end]
                            index = end + 1
                        if line.rstrip("\r") == delimiter:
                            break
                pending_heredocs.clear()
                tokens.append(";")
                continue
            tokens.append(";")
            index += 1
            continue
        if ch == "#" and not buf:
            end = command.find("\n", index)
            index = length if end == -1 else end
            continue
        if ch == "'":
            end = command.find("'", index + 1)
            if end == -1:
                raise ParseError("单引号未闭合")
            buf.append(command[index + 1 : end])
            index = end + 1
            continue
        if ch == '"':
            index += 1
            closed = False
            while index < length:
                if command[index] == '"':
                    index += 1
                    closed = True
                    break
                if command[index] == "\\" and index + 1 < length:
                    buf.append(command[index + 1])
                    index += 2
                else:
                    buf.append(command[index])
                    index += 1
            if not closed:
                raise ParseError("双引号未闭合")
            continue
        if ch == "\\":
            if index + 1 < length:
                if command[index + 1] == "\n":
                    index += 2
                    continue
                buf.append(command[index + 1])
                index += 2
            else:
                index += 1
            continue
        if ch in ";|()":
            flush()
            tokens.append(ch)
            index += 1
            continue
        if ch == "&":
            if index + 1 < length and command[index + 1] == "&":
                flush()
                tokens.append("&&")
                index += 2
                continue
            if index + 1 < length and command[index + 1] == ">":
                flush()
                index += 2
                while index < length and command[index] in " \t":
                    index += 1
                _, index = _read_word(command, index)
                continue
            flush()
            tokens.append("&")
            index += 1
            continue
        if ch in "<>":
            if buf and "".join(buf).isdigit():
                buf.clear()
            if ch == "<" and index + 1 < length and command[index + 1] == "<":
                op = "<<"
                index += 2
                if index < length and command[index] == "-":
                    index += 1
            elif ch == ">" and index + 1 < length and command[index + 1] == ">":
                op = ">>"
                index += 2
            elif index + 1 < length and command[index + 1] == "&":
                index += 2
                while index < length and (command[index].isdigit() or command[index] == "-"):
                    index += 1
                continue
            else:
                op = ch
                index += 1
            flush()
            while index < length and command[index] in " \t":
                index += 1
            word, index = _read_word(command, index)
            if op in ("<<", "<<-"):
                pending_heredocs.append(word)
            continue
        buf.append(ch)
        index += 1
    flush()
    return tokens


def split_segments(tokens):
    segments = []
    current = []
    for token in tokens:
        if token in SEPARATORS:
            if current:
                segments.append(current)
                current = []
        else:
            current.append(token)
    if current:
        segments.append(current)
    return segments


def strip_wrappers(tokens):
    index = 0
    while index < len(tokens):
        token = tokens[index]
        if ASSIGNMENT_RE.match(token):
            index += 1
            continue
        base = os.path.basename(token)
        if base == "sudo":
            index += 1
            while index < len(tokens) and tokens[index].startswith("-"):
                if tokens[index] in ("-u", "-g", "-h", "-p", "-C", "-T", "-r", "-t") and index + 1 < len(tokens):
                    index += 2
                else:
                    index += 1
            continue
        if base in ("command", "builtin", "nohup", "time", "exec"):
            index += 1
            while index < len(tokens) and tokens[index].startswith("-") and tokens[index] != "--":
                if base == "command" and tokens[index] in ("-v", "-V"):
                    return []
                index += 1
            if index < len(tokens) and tokens[index] == "--":
                index += 1
            continue
        if base == "env":
            index += 1
            while index < len(tokens):
                token = tokens[index]
                if token.startswith("-"):
                    if token in ("-u", "--unset", "-C", "--chdir") and index + 1 < len(tokens):
                        index += 2
                    else:
                        index += 1
                elif ASSIGNMENT_RE.match(token):
                    index += 1
                else:
                    break
            continue
        if base in ("nice", "ionice"):
            index += 1
            while index < len(tokens) and tokens[index].startswith("-"):
                if tokens[index] in ("-n", "-c") and index + 1 < len(tokens):
                    index += 2
                else:
                    index += 1
            continue
        if base == "doas":
            index += 1
            while index < len(tokens) and tokens[index].startswith("-"):
                if tokens[index] == "-u" and index + 1 < len(tokens):
                    index += 2
                else:
                    index += 1
            continue
        break
    return tokens[index:]


def expand_vars(raw, cwd):
    if "`" in raw or "$(" in raw:
        return None, "包含命令替换"

    def replace(match):
        name = match.group(1) or match.group(2)
        if name == "HOME":
            return HOME_DIR
        if name == "PWD" and cwd:
            return cwd
        raise ValueError(name)

    try:
        expanded = VAR_RE.sub(replace, raw)
    except ValueError as error:
        return None, f"包含无法解析的变量 ${error}"
    if "$" in expanded:
        return None, "包含无法解析的变量或美元符号"
    if expanded.startswith("~"):
        if expanded == "~" or expanded.startswith("~/"):
            expanded = HOME_DIR + expanded[1:]
        else:
            return None, "包含无法解析的 ~ 用户展开"
    return expanded, None


def resolve_path(path, cwd):
    if os.path.isabs(path):
        return os.path.realpath(path)
    if cwd is None:
        return None
    return os.path.realpath(os.path.join(cwd, path))


def has_glob(text):
    if any(ch in text for ch in "*?["):
        return True
    return "{" in text and "}" in text and ("," in text or ".." in text)


def glob_base(expanded):
    index = len(expanded)
    for pos, ch in enumerate(expanded):
        if ch in "*?[{" :
            index = pos
            break
    prefix = expanded[:index]
    if "/" in prefix:
        base_part = prefix.rsplit("/", 1)[0] or "/"
    else:
        base_part = "."
    literal = prefix.rsplit("/", 1)[-1]
    return base_part, literal


def classify_resolved(resolved):
    if resolved == "/":
        return "system_root", resolved, "目标是系统根目录 `/`"
    for home in HOME_DIRS:
        if is_same_or_ancestor(resolved, home):
            if resolved == home:
                return "home", resolved, f"目标 `{resolved}` 是用户主目录"
            return "home_ancestor", resolved, f"目标 `{resolved}` 是用户主目录的上级目录"
    if is_same_or_ancestor(resolved, REPO_ROOT):
        if resolved == REPO_ROOT:
            return "root", resolved, f"目标 `{resolved}` 是项目根目录"
        return "root_ancestor", resolved, f"目标 `{resolved}` 是项目根目录的上级目录"
    if not is_within(resolved, REPO_ROOT):
        return "outside", resolved, f"目标 `{resolved}` 位于仓库 `{REPO_ROOT}` 之外"
    return "ok", resolved, None


def evaluate_target(raw, cwd):
    expanded, error = expand_vars(raw, cwd)
    if error:
        return "unresolved", raw, error
    if not expanded:
        return "unresolved", raw, "目标为空"
    if has_glob(expanded):
        base_part, literal = glob_base(expanded)
        base = resolve_path(base_part, cwd)
        if base is None:
            return "unresolved", raw, "无法确定当前工作目录"
        if base == REPO_ROOT and not literal:
            return "root_glob", base, f"通配模式 `{raw}` 会递归删除项目根目录 `{REPO_ROOT}` 的内容"
        status, resolved, detail = classify_resolved(base)
        if status != "ok":
            return status, resolved, detail
        return "ok", base, None
    resolved = resolve_path(expanded, cwd)
    if resolved is None:
        return "unresolved", raw, "无法确定当前工作目录"
    return classify_resolved(resolved)


SUGGESTIONS = {
    "system_root": "禁止递归删除系统根目录；请限定到仓库内的明确子目录。",
    "root": "不要递归删除整个项目根目录；请改用明确的子目录或文件（如 mall-api/target），并在执行前备份或人工确认。",
    "root_glob": "不要用通配符清空项目根目录；请指定明确的子目录或文件，并人工确认。",
    "root_ancestor": "该目标包含项目根目录或其上级目录，请缩小到仓库内的明确子目录。",
    "home": "不要递归删除用户主目录；请改用仓库内的明确子目录。",
    "home_ancestor": "该目标包含用户主目录或其上级目录，请缩小到仓库内的明确子目录。",
    "outside": "仅允许在仓库内进行递归删除；请确认路径，必要时由人工在终端中操作。",
}


def check_delete_targets(command_display, targets, cwd):
    if not targets:
        raise Blocked(
            f"命令 `{command_display}` 为递归删除但未指定目标",
            "请指定明确的仓库内路径，或由人工复核后执行。",
        )
    for raw in targets:
        status, _resolved, detail = evaluate_target(raw, cwd)
        if status == "ok":
            continue
        if status == "unresolved":
            raise Blocked(
                f"命令 `{command_display}` 的删除目标 `{raw}` 无法解析：{detail}",
                "请将变量、命令替换或通配符展开为明确的仓库内路径，并由人工复核后再执行。",
            )
        suggestion = SUGGESTIONS.get(status, "请人工复核删除目标。")
        raise Blocked(
            f"命令 `{command_display}` 递归删除目标 `{raw}` 被拒绝：{detail}",
            suggestion,
        )


def handle_cd(args, state):
    index = 0
    while index < len(args) and args[index].startswith("-") and args[index] != "-":
        index += 1
    if index >= len(args):
        state["cwd"] = HOME_DIR
        return
    target = args[index]
    if target == "-":
        state["cwd"] = None
        return
    expanded, error = expand_vars(target, state["cwd"])
    if error or not expanded:
        state["cwd"] = None
        return
    state["cwd"] = resolve_path(expanded, state["cwd"])


def handle_rm(tokens, args, cwd):
    recursive = False
    targets = []
    end_options = False
    for arg in args:
        if not end_options and arg == "--":
            end_options = True
            continue
        if not end_options and arg.startswith("-") and arg != "-":
            if arg == "--recursive":
                recursive = True
            elif not arg.startswith("--") and ("r" in arg or "R" in arg):
                recursive = True
            continue
        targets.append(arg)
    if not recursive:
        return
    check_delete_targets(" ".join(tokens), targets, cwd)


def handle_find(tokens, args, cwd):
    roots = []
    index = 0
    while index < len(args):
        arg = args[index]
        if arg.startswith("-") or arg in ("!", "(", ")", ","):
            break
        roots.append(arg)
        index += 1
    rest = args[index:]
    deleting = "-delete" in rest
    if not deleting:
        for pos, arg in enumerate(rest):
            if arg in ("-exec", "-execdir", "-ok"):
                end = pos + 1
                while end < len(rest) and rest[end] not in (";", "+"):
                    end += 1
                sub = rest[pos + 1 : end]
                if sub:
                    subcmd = os.path.basename(sub[0])
                    if subcmd in ("rm", "shred", "unlink"):
                        deleting = True
                        break
                    if subcmd in ("sh", "bash", "zsh") and "-c" in sub:
                        deleting = True
                        break
    if not deleting:
        return
    if not roots:
        roots = ["."]
    check_delete_targets(" ".join(tokens), roots, cwd)


def handle_xargs(tokens, args, cwd, depth):
    takes_arg = {"-I", "-n", "-P", "-L", "-s", "-d", "-E", "-a"}
    index = 0
    while index < len(args):
        arg = args[index]
        if arg == "--":
            index += 1
            break
        if arg.startswith("-"):
            if arg in takes_arg and index + 1 < len(args):
                index += 2
            else:
                index += 1
            continue
        break
    sub = args[index:]
    if not sub:
        return
    subcmd = os.path.basename(sub[0])
    if subcmd == "rm":
        recursive = any(
            arg == "--recursive"
            or (arg.startswith("-") and not arg.startswith("--") and ("r" in arg or "R" in arg))
            for arg in sub[1:]
        )
        if recursive:
            raise Blocked(
                f"命令 `{' '.join(tokens)}` 通过 xargs 递归删除，删除目标来自标准输入，无法静态解析",
                "请改为明确的仓库内路径并人工复核，避免用管道批量删除。",
            )
    elif subcmd in ("sh", "bash", "zsh") and "-c" in sub:
        raise Blocked(
            f"命令 `{' '.join(tokens)}` 通过 xargs 执行 shell，删除目标来自标准输入，无法静态解析",
            "请改为明确的仓库内路径并人工复核。",
        )


def handle_shell(tokens, args, state, depth):
    script = None
    for index, arg in enumerate(args):
        if arg == "-c" and index + 1 < len(args):
            script = args[index + 1]
            break
        if arg.startswith("-") and not arg.startswith("--") and "c" in arg[1:] and index + 1 < len(args):
            script = args[index + 1]
            break
    if script:
        analyze_command(script, state["cwd"], depth + 1)


def handle_git_clean(tokens, args, cwd):
    index = 0
    while index < len(args) and args[index].startswith("-"):
        if args[index] in ("-C", "-c", "--git-dir", "--work-tree") and index + 1 < len(args):
            index += 2
        else:
            index += 1
    if index >= len(args) or args[index] != "clean":
        return
    flags = []
    paths = []
    end_options = False
    for arg in args[index + 1 :]:
        if not end_options and arg == "--":
            end_options = True
            continue
        if not end_options and arg.startswith("-") and arg != "-":
            flags.append(arg)
        else:
            paths.append(arg)
    force = any("f" in flag[1:] for flag in flags if not flag.startswith("--")) or "--force" in flags
    dry_run = any("n" in flag[1:] for flag in flags if not flag.startswith("--")) or "--dry-run" in flags
    if not force or dry_run:
        return
    if not paths:
        paths = ["."]
    check_delete_targets(" ".join(tokens), paths, cwd)


def process_segment(segment, state, depth):
    tokens = strip_wrappers(segment)
    if not tokens:
        return
    cmd = os.path.basename(tokens[0])
    args = tokens[1:]
    if cmd == "cd":
        handle_cd(args, state)
    elif cmd == "rm":
        handle_rm(tokens, args, state["cwd"])
    elif cmd == "find":
        handle_find(tokens, args, state["cwd"])
    elif cmd == "xargs":
        handle_xargs(tokens, args, state["cwd"], depth)
    elif cmd in ("sh", "bash", "zsh", "dash", "ksh"):
        handle_shell(tokens, args, state, depth)
    elif cmd == "eval":
        script = " ".join(args)
        if script.strip():
            analyze_command(script, state["cwd"], depth + 1)
    elif cmd == "git":
        handle_git_clean(tokens, args, state["cwd"])


def analyze_command(command, cwd, depth=0):
    if depth > 3:
        raise Blocked(
            "嵌套 shell 命令层级过深，无法安全解析删除目标",
            "请拆分为更简单的命令并由人工复核。",
        )
    try:
        tokens = tokenize(command)
    except ParseError as error:
        if DELETE_HINT_RE.search(command):
            raise Blocked(
                f"无法解析命令（{error}），其中包含删除类命令，无法确认目标",
                "请检查命令引号/语法或拆分为更简单的命令后人工复核。",
            )
        return
    state = {"cwd": cwd}
    for segment in split_segments(tokens):
        process_segment(segment, state, depth)


def main():
    raw = sys.stdin.read()
    try:
        event = json.loads(raw) if raw.strip() else {}
    except ValueError:
        deny("无法解析 PreToolUse 输入 JSON", "请检查 Hook 调用方传入的事件格式。")
        return
    if not isinstance(event, dict):
        deny("PreToolUse 输入不是 JSON 对象", "请检查 Hook 调用方传入的事件格式。")
        return
    tool_name = str(event.get("tool_name", "")).lower()
    if tool_name and tool_name not in SHELL_TOOL_NAMES:
        return
    tool_input = event.get("tool_input")
    if not isinstance(tool_input, dict):
        return
    command = tool_input.get("command")
    if not isinstance(command, str) or not command.strip():
        return
    cwd = REPO_ROOT
    working_directory = tool_input.get("working_directory")
    if isinstance(working_directory, str) and working_directory.strip():
        expanded, error = expand_vars(working_directory, REPO_ROOT)
        cwd = None if error else resolve_path(expanded, REPO_ROOT)
    try:
        analyze_command(command, cwd, 0)
    except Blocked as blocked:
        deny(blocked.reason, blocked.suggestion)


if __name__ == "__main__":
    main()
