#!/usr/bin/env python3
"""Build and headlessly launch every desktop format for this host."""
import hashlib
import json
import os
from pathlib import Path
import platform
import shutil
import subprocess
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parents[1]
FIXTURE = ROOT / ".github/fixtures/native-smoke-game"


def run(*args, cwd=ROOT, timeout=1200):
    print("+", *args, flush=True)
    subprocess.run(args, cwd=cwd, check=True, timeout=timeout)


def test_packages(work):
    host = platform.system()
    arch = platform.machine().lower()
    targets = {
        ("Darwin", "arm64"): ("macos-aarch64", ["dmg", "pkg"]),
        ("Darwin", "x86_64"): ("macos-x64", ["dmg", "pkg"]),
        ("Linux", "x86_64"): ("linux-x64", ["deb", "rpm"]),
        ("Windows", "amd64"): ("windows-x64", ["msi", "exe"]),
    }
    target, installers = targets[host, arch]
    game = work / "Game Project"
    shutil.copytree(FIXTURE, game)
    if os.name == "nt" and "JVN_TEST_SIGNTOOL" in os.environ:
        profile = game / "config/release/jvn-release.properties"
        with profile.open("a", encoding="utf-8") as config:
            config.write("\nprofile.release.win.sign=true\nprofile.release.win.timestamp=false\n")
            config.write("profile.release.win.subjectName=JVN Shipping Fixture\n")
            config.write(f"profile.release.win.signtool={Path(os.environ['JVN_TEST_SIGNTOOL']).as_posix()}\n")
    wrapper = ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew")
    output = work / "Game packages"
    failures = []
    for kind in ["portable", "app-image", *installers, "bundled"]:
        try:
            test_format(kind, wrapper, game, output, work, target)
        except (OSError, AssertionError, ValueError, subprocess.SubprocessError) as error:
            print(f"FAIL {target} {kind}: {error}", flush=True)
            failures.append(kind)
    if failures:
        raise SystemExit(f"{target} failed formats: {', '.join(failures)}")


def test_format(kind, wrapper, game, output, work, target):
    mode = kind if kind in ("portable", "bundled") else "native"
    args = [str(wrapper), "assembleJvnGameRelease", f"-PjvnGameProject={game}",
            f"-PjvnBuildOutputDir={output}", f"-PjvnPackageMode={mode}",
            f"-PjvnGameTarget={target}", "-PjvnSmokeLaunch=true"]
    if kind == "portable":
        args.append("-PjvnPackageVariant=demo")
    if mode == "native":
        args.append(f"-PjvnNativePackageType={kind}")
        if os.name == "nt" and "JVN_TEST_SIGNTOOL" in os.environ:
            args.append("releaseJvnGameNativeCurrent")
    run(*args)
    manifest = json.loads((ROOT / "build/reports/jvn-game-release/release-manifest.json").read_text())
    record, = manifest["artifacts"]
    assert record["target"] == target and record["packageType"] == kind, record
    artifact = Path(record["path"])
    assert artifact.is_file() and artifact.parent == output, artifact
    digest, filename = Path(str(artifact) + ".sha256").read_text().strip().split("  ", 1)
    with artifact.open("rb") as stream:
        assert record["sha256"] == digest == hashlib.file_digest(stream, "sha256").hexdigest() and filename == artifact.name
    if mode != "native":
        unpacked = work / kind
        unpacked.mkdir()
        if os.name == "nt":
            with zipfile.ZipFile(artifact) as archive:
                archive.extractall(unpacked)
            launcher, = unpacked.glob("*/bin/*.bat")
        else:
            run("unzip", "-q", artifact, "-d", unpacked)
            launcher, = unpacked.glob("*/bin/*")
        run(str(launcher), "--jvn-verify-package", cwd=work, timeout=90)
        shutil.rmtree(unpacked)
    print(f"PASS {target} {kind} {digest}  {artifact.name}", flush=True)


if __name__ == "__main__":
    with tempfile.TemporaryDirectory(prefix="jvn-shipping-") as temp:
        test_packages(Path(temp))
