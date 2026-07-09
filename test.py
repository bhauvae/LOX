#!/usr/bin/env python3
import argparse
import re
import subprocess
import sys
from pathlib import Path

EXPECTED_OUTPUT_RE = re.compile(r"// expect: ?(.*)")
EXPECTED_ERROR_RE = re.compile(r"// (Error.*)")
ERROR_LINE_RE = re.compile(r"// \[((java|c) )?line (\d+)\] (Error.*)")
EXPECTED_RUNTIME_ERROR_RE = re.compile(r"// expect runtime error: (.+)")
SYNTAX_ERROR_RE = re.compile(r"\[.*line (\d+)\] (Error.+)")
STACK_TRACE_RE = re.compile(r"\[line (\d+)\]")
NON_TEST_RE = re.compile(r"// nontest")

RESET = "\033[0m"
GREEN = "\033[32m"
RED = "\033[31m"
YELLOW = "\033[33m"
CYAN = "\033[36m"
DIM = "\033[2m"
BOLD = "\033[1m"


def use_color():
    return sys.stdout.isatty() and os.environ.get("NO_COLOR") is None


def c(text, code):
    return f"{code}{text}{RESET}" if sys.stdout.isatty() else text


def pretty_status(label, text):
    if label == "PASS":
        return c(label, GREEN)
    if label == "FAIL":
        return c(label, RED)
    if label == "SKIP":
        return c(label, YELLOW)
    return label


def parse_test(path: Path):
    expected_output = []
    expected_errors = set()
    expected_runtime_error = None
    runtime_error_line = 0
    expected_exit_code = 0

    for lineno, line in enumerate(
        path.read_text(encoding="utf-8").splitlines(), start=1
    ):
        if NON_TEST_RE.search(line):
            return None

        m = EXPECTED_OUTPUT_RE.search(line)
        if m:
            expected_output.append((lineno, m.group(1)))
            continue

        m = EXPECTED_ERROR_RE.search(line)
        if m:
            expected_errors.add(f"[{lineno}] {m.group(1)}")
            expected_exit_code = 65
            continue

        m = ERROR_LINE_RE.search(line)
        if m:
            lang = m.group(2)
            if lang is None or lang == "java":
                expected_errors.add(f"[{m.group(3)}] {m.group(4)}")
                expected_exit_code = 65
            continue

        m = EXPECTED_RUNTIME_ERROR_RE.search(line)
        if m:
            expected_runtime_error = m.group(1)
            runtime_error_line = lineno
            expected_exit_code = 70

    if expected_errors and expected_runtime_error is not None:
        raise ValueError(f"{path}: cannot expect both compile and runtime errors")

    return {
        "expected_output": expected_output,
        "expected_errors": expected_errors,
        "expected_runtime_error": expected_runtime_error,
        "runtime_error_line": runtime_error_line,
        "expected_exit_code": expected_exit_code,
    }


def run_test_file(path: Path):
    cmd = ["java", "-cp", "jlox/out", "lox.Lox", str(path)]
    p = subprocess.run(cmd, text=True, capture_output=True)
    return p.returncode, p.stdout.splitlines(), p.stderr.splitlines()


def validate_runtime_error(expected_message, runtime_line, stderr, failures):
    if len(stderr) < 2:
        failures.append(f"Expected runtime error '{expected_message}' and got none.")
        return

    if stderr[0] != expected_message:
        failures.append(f"Expected runtime error '{expected_message}' and got:")
        failures.append(f"  {stderr[0]}")

    found = None
    for line in stderr[1:]:
        m = STACK_TRACE_RE.search(line)
        if m:
            found = int(m.group(1))
            break

    if found is None:
        failures.append("Expected stack trace and got:")
        failures.extend("  " + line for line in stderr[1:])
    elif found != runtime_line:
        failures.append(
            f"Expected runtime error on line {runtime_line} but was on line {found}."
        )


def validate_compile_errors(expected_errors, stderr, failures):
    found = set()
    unexpected = 0

    for line in stderr:
        m = SYNTAX_ERROR_RE.search(line)
        if m:
            err = f"[{m.group(1)}] {m.group(2)}"
            if err in expected_errors:
                found.add(err)
            else:
                if unexpected < 10:
                    failures.append("Unexpected error:")
                    failures.append(f"  {line}")
                unexpected += 1
        elif line != "":
            if unexpected < 10:
                failures.append("Unexpected output on stderr:")
                failures.append(f"  {line}")
            unexpected += 1

    if unexpected > 10:
        failures.append(f"(truncated {unexpected - 10} more...)")

    for err in expected_errors - found:
        failures.append(f"Missing expected error: {err}")


def validate_exit_code(expected, actual, stderr, failures):
    if expected == actual:
        return
    lines = stderr[:10]
    if len(stderr) > 10:
        lines.append("(truncated...)")
    failures.append(f"Expected return code {expected} and got {actual}. Stderr:")
    failures.extend("  " + line for line in lines)


def validate_output(expected_output, stdout, failures):
    if stdout and stdout[-1] == "":
        stdout = stdout[:-1]

    i = 0
    while i < len(stdout):
        if i >= len(expected_output):
            failures.append(f"Got output '{stdout[i]}' when none was expected.")
            i += 1
            continue

        line_no, expected = expected_output[i]
        if stdout[i] != expected:
            failures.append(
                f"Expected output '{expected}' on line {line_no} and got '{stdout[i]}'."
            )
        i += 1

    while i < len(expected_output):
        line_no, expected = expected_output[i]
        failures.append(f"Missing expected output '{expected}' on line {line_no}.")
        i += 1


def main():
    parser = argparse.ArgumentParser(
        description="Pretty Crafting Interpreters Lox test runner"
    )
    parser.add_argument(
        "filter", nargs="?", default=None, help="Optional prefix filter under test/"
    )
    args = parser.parse_args()

    tests = sorted(Path("test").glob("**/*.lox"))
    total = 0
    passed = 0
    failed = 0
    skipped = 0
    expectations = 0

    for test_path in tests:
        if "benchmark" in str(test_path):
            continue

        rel = test_path.as_posix()
        if args.filter is not None:
            rel_from_test = Path(rel).relative_to("test").as_posix()
            if not rel_from_test.startswith(args.filter):
                continue

        parsed = parse_test(test_path)
        if parsed is None:
            skipped += 1
            continue

        total += 1
        prefix = f"[{total}]"
        print(f"{DIM}{prefix}{RESET} running {rel}")

        rc, stdout, stderr = run_test_file(test_path)
        failures = []

        if parsed["expected_runtime_error"] is not None:
            expectations += 1
            validate_runtime_error(
                parsed["expected_runtime_error"],
                parsed["runtime_error_line"],
                stderr,
                failures,
            )
        else:
            expectations += len(parsed["expected_output"]) + len(
                parsed["expected_errors"]
            )
            validate_compile_errors(parsed["expected_errors"], stderr, failures)

        validate_exit_code(parsed["expected_exit_code"], rc, stderr, failures)
        validate_output(parsed["expected_output"], stdout, failures)

        if failures:
            failed += 1
            print(f"{RED}FAIL{RESET} {rel}")
            for msg in failures:
                print(f"  {msg}")
            print()
        else:
            passed += 1
            print(f"{GREEN}PASS{RESET} {rel}")

    print()
    print(
        f"{CYAN}Summary{RESET}: {passed} passed, {failed} failed, {skipped} skipped, {expectations} expectations"
    )
    return 1 if failed else 0


if __name__ == "__main__":
    raise SystemExit(main())
