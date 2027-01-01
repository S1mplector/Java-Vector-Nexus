"""Exercise public upload bundles using the host's existing portable smoke package."""
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import tempfile
from contextlib import ExitStack, contextmanager

ROOT = Path(__file__).resolve().parents[1]

# Use the packaging JDK so the smoke job needs no OpenSSL executable or Python dependencies.
KEY_FIXTURE = r"""
import java.nio.file.*;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
class BundleKeys {
  static void write(String name, String type, Key key) throws Exception {
    String data = Base64.getEncoder().encodeToString(key.getEncoded());
    Files.writeString(Path.of(name), "-----BEGIN " + type + "-----\n" + data + "\n-----END " + type + "-----\n");
  }
  public static void main(String... args) throws Exception {
    if (args.length == 0) {
      var generator = KeyPairGenerator.getInstance("Ed25519");
      var pair = generator.generateKeyPair();
      write("private.pem", "PRIVATE KEY", pair.getPrivate());
      write("public.pem", "PUBLIC KEY", pair.getPublic());
      write("unrelated.pem", "PUBLIC KEY", generator.generateKeyPair().getPublic());
      return;
    }
    var dir = Path.of(args[0]);
    var bytes = Base64.getDecoder().decode(Files.readAllLines(Path.of("public.pem")).get(1));
    var verifier = Signature.getInstance("Ed25519");
    verifier.initVerify(KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(bytes)));
    verifier.update(Files.readAllBytes(dir.resolve("updates.json")));
    if (!verifier.verify(Base64.getDecoder().decode(Files.readString(dir.resolve("updates.sig")).trim())))
      throw new AssertionError("Invalid update catalog signature");
  }
}
"""


def digest(file):
    with file.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


@contextmanager
def isolated_output(directory):
    directory.parent.mkdir(parents=True, exist_ok=True)
    # Keep the standard build directory so verification can find the engine jars from this build.
    if directory.is_symlink() or (directory.exists() and not directory.is_dir()):
        raise ValueError(f"Unexpected smoke bundle path: {directory}")
    previous = Path(tempfile.mkdtemp(dir=directory.parent)) / "previous"
    if directory.exists():
        directory.rename(previous)
    try:
        yield
    finally:
        if directory.exists():
            shutil.rmtree(directory)
        if previous.exists():
            previous.rename(directory)
        previous.parent.rmdir()


def test_bundles(args, game, work, artifact):
    distributions = ROOT / "build/distributions"
    store = distributions / "stores/steam/JVN-Native-Smoke-1.0.0-demo"
    updates = distributions / "updates/JVN-Native-Smoke/1.0.0-demo"
    profile = game / "config/release/jvn-release.properties"
    original = profile.read_bytes()
    keys = work / "BundleKeys.java"
    keys.write_text(KEY_FIXTURE, encoding="utf-8")
    subprocess.run(["java", str(keys)], cwd=work, check=True, timeout=60)
    store_task, update_task = "assembleJvnGameStoreBundle", "writeJvnGameUpdateBundle"

    def invoke(*tasks, public="public.pem", app_id="42", error=None):
        config = ["store.preset=steam", "update.enabled=true", "update.privateKey=../private.pem",
                  "update.baseUrl=https://example.invalid/releases/"]
        if app_id:
            config.append(f"store.steam.appId={app_id}")
        if public:
            config.append(f"update.publicKey=../{public}")
        profile.write_bytes(original + b"\n" + "".join(f"profile.release.{s}\n" for s in config).encode())
        cmd = [args[0], *tasks, *args[2:]]
        print("+", *cmd, flush=True)
        result = subprocess.run(cmd, cwd=ROOT, check=not error, timeout=1200,
                                capture_output=bool(error), text=True, errors="replace")
        if error:
            assert result.returncode and error in result.stdout + result.stderr, result.stdout + result.stderr

    def snapshot(folder):
        return {p.name: digest(p) for p in folder.iterdir()}

    with ExitStack() as cleanup:
        cleanup.callback(profile.write_bytes, original)
        cleanup.enter_context(isolated_output(store))
        cleanup.enter_context(isolated_output(updates))
        invoke(store_task, update_task)
        expected = digest(artifact)
        for directory in (store, updates):
            assert digest(directory / artifact.name) == expected
            assert (directory / (artifact.name + ".sha256")).read_text().strip() == f"{expected}  {artifact.name}"
            for path in directory.glob("*.json"):
                data = json.loads(path.read_text(encoding="utf-8"))
                record, = data["artifacts"]
                assert record["name"] == artifact.name and record["sha256"] == expected
                assert record["bytes"] == artifact.stat().st_size
                assert not data.keys() & {"projectRoot", "workspaceRoot", "buildDir", "releaseConfig", "provenance"}
                if path.name == "release-manifest.json":
                    assert record["path"] == artifact.name and record["checksumPath"] == artifact.name + ".sha256"
                if path.name == "updates.json":
                    assert record["url"] == "https://example.invalid/releases/" + artifact.name
        assert (store / "steam_appid.txt").read_text().strip() == "42"
        assert (updates / "updates-public-key.pem").read_bytes() == (work / "public.pem").read_bytes()
        subprocess.run(["java", str(keys), str(updates)], cwd=work, check=True, timeout=60)

        previous_store, previous_updates = snapshot(store), snapshot(updates)
        files = {artifact.name, artifact.name + ".sha256"}
        assert previous_store.keys() == files | {"store-manifest.json", "release-manifest.json", "steam_appid.txt"}
        assert previous_updates.keys() == files | {"updates.json", "updates.sig", "updates-public-key.pem"}
        invoke(store_task, app_id=None, error="requires store.steam.appId")
        invoke(update_task, public="unrelated.pem", error="does not match the update signing key")
        assert snapshot(store) == previous_store and snapshot(updates) == previous_updates
        for directory in (store, updates):
            (directory / "old-target.zip").write_bytes(b"obsolete")
        invoke(store_task, update_task, public=None)
        assert snapshot(store).keys() == previous_store.keys()
        assert snapshot(updates).keys() == previous_updates.keys() - {"updates-public-key.pem"}
        for directory in (store, updates):
            assert not list(directory.parent.glob(".jvn-bundle-*"))
        print("PASS store and signed update bundle replacement", flush=True)
