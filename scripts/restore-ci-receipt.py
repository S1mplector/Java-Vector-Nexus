"""Provision an exported JVN receipt for an ephemeral CI runner."""
import base64
import io
import os
from pathlib import Path
import tempfile
import zipfile

encoded = os.environ.get("JVN_RECEIPT_BASE64", "").strip()
if not encoded:
    raise SystemExit("Set JVN_RECEIPT_BASE64 to a base64-encoded ZIP from Export receipt.")
root = Path(tempfile.mkdtemp(prefix="jvn-legal-", dir=os.environ["RUNNER_TEMP"]))
receipt = root / "receipts" / "ci"
receipt.mkdir(parents=True)
names = {"receipt.properties", "LICENSE.md", "TERMS.md", "public-key.der"}
with zipfile.ZipFile(io.BytesIO(base64.b64decode(encoded, validate=True))) as archive:
    if sorted(archive.namelist()) != sorted(names):
        raise SystemExit("Expected a ZIP created by Export receipt.")
    for name in names:
        if archive.getinfo(name).file_size > 1024 * 1024:
            raise SystemExit("Receipt entry exceeds the supported size.")
        (receipt / name).write_bytes(archive.read(name))
(root / "identity").mkdir()
(root / "identity/public-key.der").write_bytes((receipt / "public-key.der").read_bytes())
with open(os.environ["GITHUB_ENV"], "a", encoding="utf-8") as environment:
    print(f"JVN_LEGAL_DIR={root}", file=environment)
