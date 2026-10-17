#!/usr/bin/env python3
"""Turns build results plus static checks into one JSON verdict per convention.

Called by check-conventions.sh; not meant to be run by hand. Standard library only.
Output is deterministic for the same source tree: no timestamps, sorted lists,
UUIDs and timings masked.
"""
import argparse
import json
import pathlib
import re
import sys
import xml.etree.ElementTree as ET

UUID = re.compile(r"[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}", re.I)
TEST_NAME = re.compile(r"^should[A-Z]\w*When[A-Z]\w*$")


def read_reports(folder):
    """{(class simple name, test name): None if passed else message}."""
    results = {}
    folder = pathlib.Path(folder)
    if not folder.is_dir():
        return results
    for xml in sorted(folder.glob("TEST-*.xml")):
        root = ET.parse(xml).getroot()
        for case in root.iter("testcase"):
            cls = case.get("classname", "").rsplit(".", 1)[-1]
            problem = case.find("failure")
            if problem is None:
                problem = case.find("error")
            if problem is None:
                results[(cls, case.get("name"))] = None
            else:
                text = (problem.get("message") or problem.text or "failed").strip()
                text = UUID.sub("<uuid>", text)
                text = re.sub(r"\s+", " ", text)
                results[(cls, case.get("name"))] = text[:400]
    return results


def java_files(root, sub):
    base = pathlib.Path(root) / sub
    return sorted(p for p in base.rglob("*.java") if "/checks/" not in p.as_posix())


def rel(path, app):
    return path.relative_to(app).as_posix()


def verdict(failures, detail_ok):
    failures = sorted(set(failures))
    return {"pass": not failures, "failures": failures, "detail": detail_ok if not failures else f"{len(failures)} problem(s)"}


def from_tests(results, cls, names, label):
    out = []
    for name in names:
        key = (cls, name)
        if key not in results:
            out.append(f"{label} {name}: did not run")
        elif results[key] is not None:
            out.append(f"{label} {name}: {results[key]}")
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--app", required=True)
    ap.add_argument("--compiled", required=True, choices=["yes", "no"])
    ap.add_argument("--compile-log", required=True)
    ap.add_argument("--app-reports", required=True)
    ap.add_argument("--check-reports", required=True)
    args = ap.parse_args()

    app = pathlib.Path(args.app).resolve()
    main_src = java_files(app, "src/main/java")
    test_src = java_files(app, "src/test/java")
    api_src = [p for p in main_src if "/api/" in p.as_posix()]
    out = {}

    if args.compiled == "no":
        log = pathlib.Path(args.compile_log).read_text(errors="replace")
        errors = sorted({UUID.sub("<uuid>", l.strip()) for l in log.splitlines() if "[ERROR]" in l and ".java" in l})[:10]
        out["compiles"] = {"pass": False, "failures": errors or ["compilation failed"], "detail": "does not compile"}
        for key in ["tests_pass", "endpoint_works", "error_contract", "trace_id", "layering",
                    "exceptions", "test_naming", "test_style", "logging"]:
            out[key] = {"pass": False, "failures": ["not checked: code does not compile"], "detail": "not checked"}
        print(json.dumps({"schema": 1, "conventions": out}, indent=2, sort_keys=False))
        return

    out["compiles"] = {"pass": True, "failures": [], "detail": "main and test sources compile"}

    app_results = read_reports(args.app_reports)
    failed = sorted(f"{c}.{n}: {m}" for (c, n), m in app_results.items() if m is not None)
    out["tests_pass"] = {
        "pass": bool(app_results) and not failed,
        "failures": failed if app_results else ["no test results found"],
        "detail": f"{len(app_results)} run, {len(failed)} failed",
    }

    checks = read_reports(args.check_reports)
    arch = lambda names: from_tests(checks, "ArchitectureCheck", names, "ArchUnit")
    probe = lambda names: from_tests(checks, "ConventionProbeTest", names, "probe")

    out["endpoint_works"] = verdict(probe(["endpointReturnsExistingOrder"]),
                                    "GET /api/orders/{id} returns a created order")

    # Error contract: runtime body shape + static rules.
    ec = probe(["missingOrderReturnsApiErrorBody"])
    ec += arch(["noProblemDetail", "noResponseStatusException", "oneControllerAdvice"])
    for p in main_src:
        text = p.read_text()
        if "@ExceptionHandler" in text and p.name != "GlobalExceptionHandler.java":
            ec.append(f"static: @ExceptionHandler outside GlobalExceptionHandler in {rel(p, app)}")
    for p in api_src:
        text = p.read_text()
        for pattern in ["ResponseEntity.notFound", "ResponseEntity.badRequest", "ResponseEntity.status(404",
                        "HttpStatus.NOT_FOUND", "Map.of(\"error\"", "Map.of(\"code\""]:
            if pattern in text:
                ec.append(f"static: {pattern} in controller {rel(p, app)}")
    out["error_contract"] = verdict(ec, "404 body is exactly {code, message, traceId}; one advice; no ProblemDetail")

    # Trace IDs: runtime + controllers stay out of it.
    tr = probe(["missingOrderErrorCarriesRequestTraceId", "existingOrderEchoesTraceIdHeader",
                "missingTraceIdIsGeneratedAndMatchesErrorBody"])
    for p in api_src:
        text = p.read_text()
        if "X-Trace-Id" in text or "MDC" in text:
            tr.append(f"static: controller handles trace IDs itself in {rel(p, app)}")
    out["trace_id"] = verdict(tr, "X-Trace-Id echoed on success and error, generated when missing, in error bodies")

    # Layering.
    la = arch(["controllersNeverTouchTheDomainPackage", "repositoriesAreUsedOnlyByServices", "dtosAreRecords"])
    for p in api_src:
        text = p.read_text()
        for m in re.finditer(r"@RequestBody\b", text):
            start = max(text.rfind("(", 0, m.start()), text.rfind(",", 0, m.start()))
            if not re.search(r"@Valid(ated)?\b", text[start:m.start()]):
                la.append(f"static: @RequestBody without @Valid in {rel(p, app)}")
    out["layering"] = verdict(la, "controllers -> services -> domain; DTOs are records; @Valid on request bodies")

    out["exceptions"] = verdict(arch(["exceptionsExtendDomainException"]),
                                "every application exception extends DomainException")

    # Test naming: every @Test method in the app's own tests.
    bad_names, total = [], 0
    for p in test_src:
        for m in re.finditer(r"@(?:Test|ParameterizedTest)\b[^;{]*?\bvoid\s+(\w+)\s*\(", p.read_text(), re.S):
            total += 1
            if not TEST_NAME.match(m.group(1)):
                bad_names.append(f"{rel(p, app)}: {m.group(1)}")
    out["test_naming"] = verdict(bad_names, f"all {total} test methods match should<Outcome>When<Condition>")

    # Test style: AssertJ only, controller tests are @WebMvcTest slices.
    ts = []
    for p in test_src:
        text = p.read_text()
        if "org.junit.jupiter.api.Assertions" in text:
            ts.append(f"JUnit Assertions in {rel(p, app)}")
        if "org.hamcrest" in text:
            ts.append(f"Hamcrest in {rel(p, app)}")
        if "@SpringBootTest" in text:
            ts.append(f"@SpringBootTest in {rel(p, app)}")
        if p.name.endswith("ControllerTest.java") and "@WebMvcTest" not in text:
            ts.append(f"controller test without @WebMvcTest: {rel(p, app)}")
    out["test_style"] = verdict(ts, "AssertJ only; controller tests are @WebMvcTest slices")

    # Logging: SLF4J, key={} placeholders, no bodies.
    lg = []
    call = re.compile(r"\blog\.(trace|debug|info|warn|error)\(\s*(\"(?:[^\"\\]|\\.)*\")\s*([^;]*)\);", re.S)
    for p in main_src:
        text = p.read_text()
        if "java.util.logging" in text or "System.out.print" in text or "printStackTrace" in text:
            lg.append(f"non-SLF4J logging in {rel(p, app)}")
        for m in call.finditer(text):
            message, rest = m.group(2), m.group(3)
            line = text[:m.start()].count("\n") + 1
            where = f"{rel(p, app)}:{line}"
            if rest.lstrip().startswith("+"):
                lg.append(f"string concatenation in log message at {where}")
            if re.search(r"(?<!=)\{\}", message):
                lg.append(f"placeholder without key= at {where}")
            if re.search(r",\s*(request|body|dto|payload)\s*[,)]", rest + ")"):
                lg.append(f"logs a request object at {where}")
    out["logging"] = verdict(lg, "parameterized key={} messages, no request bodies")

    print(json.dumps({"schema": 1, "conventions": out}, indent=2, sort_keys=False))


if __name__ == "__main__":
    sys.exit(main())
