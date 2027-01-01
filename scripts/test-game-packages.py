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

from game_bundles import test_bundles

ROOT = Path(__file__).resolve().parents[1]
FIXTURE = ROOT / ".github/fixtures/native-smoke-game"


def run(*args, cwd=ROOT, timeout=1200):
    print("+", *args, flush=True)
    subprocess.run(args, cwd=cwd, check=True, timeout=timeout)


PRIVATE_FIXTURES = {
    "scripts/timelines/.backups/intro.jes", "scripts/story/prologue.vns.bak",
    "config/puppeteer/.draft/intro.jes", "config/puppeteer/.draft/copies/intro.drafts/session.jes",
    "config/puppeteer/workspace.properties", ".env", "tools/.env.local", "gradle.properties",
    "local.properties", ".jvn/maintenance.properties", ".github/workflows/local.yml", "config/signing/author.PFX",
    "config/signing/signing.pem", "config/signing/developer.keystore", "release/author.p12",
    "config/release/older-signature.dat", "sensitive/update-material.bin",
    "build/distributions/game.zip", "out/old.log", "dist/previous.zip", "saves/slot.json",
    "assets/authored-no-export.txt", "assets/profile-no-export.txt",
}
PUBLIC_FIXTURES = {"assets/build/chapter.txt", "assets/keys/castle.key.png", "config/ui/player.txt"}
DEMO_OMISSION = "assets/bonus/full-game.txt"


def assert_game_files(paths, mode):
    private = PRIVATE_FIXTURES | {"config/release/jvn-release.properties", ".jvnignore"}
    required = PUBLIC_FIXTURES | {"jvn.project", "scripts/story/prologue.vns"}
    if mode == "portable":
        private.add(DEMO_OMISSION)
    else:
        required.add(DEMO_OMISSION)
    assert not paths & private, f"{mode} leaked private project files: {sorted(paths & private)}"
    assert required <= paths, f"{mode} omitted game files: {sorted(required - paths)}"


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
    for relative in PRIVATE_FIXTURES | PUBLIC_FIXTURES | {DEMO_OMISSION}:
        path = game / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text("JVN shipping probe", encoding="utf-8")
    (game / ".jvnignore").write_text("assets/authored-no-export.txt\n", encoding="utf-8")
    with (game / "config/release/jvn-release.properties").open("a", encoding="utf-8") as config:
        config.write("\nprofile.release.package.exclude.1=assets/profile-no-export.txt\n")
        config.write("variant.demo.exclude.1=assets/bonus/**\n")
        config.write("profile.inactive.win.certificateFile=older-signature.dat\n")
        config.write("profile.inactive.update.privateKey=sensitive/update-material.bin\n")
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


def check_verification(args, artifact):
    """The smoke test may read the original checksum but must never replace it."""
    command = [args[0], "smokeTestJvnGameRelease", *args[2:]]
    sidecar = Path(str(artifact) + ".sha256")
    expected = sidecar.read_bytes()
    run(*command)
    assert sidecar.read_bytes() == expected
    size = artifact.stat().st_size
    try:
        with artifact.open("ab") as stream:
            stream.write(b"modified after build")
        result = subprocess.run(command, cwd=ROOT, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                text=True, errors="replace", timeout=180)
        assert result.returncode and "JVN checksum verification failed" in result.stdout, result.stdout[-2000:]
        assert sidecar.read_bytes() == expected, "Verification replaced the original checksum"
    finally:
        with artifact.open("r+b") as stream:
            stream.truncate(size)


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
    if mode == "native":
        stage = "content" if target.startswith("macos-") else "input"
        staged = ROOT / "build/generated/jvnGameJpackage" / target / stage / "game"
        assert_game_files({p.relative_to(staged).as_posix() for p in staged.rglob("*") if p.is_file()}, mode)
    else:
        with zipfile.ZipFile(artifact) as archive:
            paths = {name.split("/", 2)[2] for name in archive.namelist()
                     if name.partition("/")[2].startswith("game/") and not name.endswith("/")}
            assert_game_files(paths, mode)
        unpacked = work / kind
        unpacked.mkdir()
        if os.name == "nt":
            with zipfile.ZipFile(artifact) as archive:
                archive.extractall(unpacked)
            launcher, = unpacked.glob("*/bin/*.bat")
        else:
            run("unzip", "-q", artifact, "-d", unpacked)
            launcher, = unpacked.glob("*/bin/*")
        assert "-Djvn.packaged=true" in launcher.read_text(encoding="utf-8"), "Developer shortcuts would work in this package"
        run(str(launcher), "--jvn-verify-package", cwd=work, timeout=90)
        shutil.rmtree(unpacked)
    if kind == "portable":
        check_verification(args, artifact)
        test_bundles(args, game, work, artifact)
    print(f"PASS {target} {kind} {digest}  {artifact.name}", flush=True)


if __name__ == "__main__":
    with tempfile.TemporaryDirectory(prefix="jvn-shipping-") as temp:
        test_packages(Path(temp))
