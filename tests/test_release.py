import importlib.util
import json
from pathlib import Path
import subprocess as sp
import tempfile
import unittest

spec = importlib.util.spec_from_file_location("release", Path(__file__).resolve().parents[1] / "tools/release.py")
r = importlib.util.module_from_spec(spec)
spec.loader.exec_module(r)


class ReleaseTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.repo = "TestOwner/DesktopTools"
        keys = self.root / "keys"
        keys.mkdir()
        self.key = self.root / "private.pem"
        sp.run(["openssl", "genpkey", "-algorithm", "ED25519", "-out", self.key], check=True)
        for app in r.APPS:
            sp.run(["openssl", "pkey", "-in", self.key, "-pubout", "-out", keys/f"{app}.pub.pem"], check=True)
            for channel, folder in (("stable", self.root/app), ("experimental", self.root/app/"experimental")):
                folder.mkdir(parents=True, exist_ok=True)
                (folder/"updates.json").write_text(json.dumps({"schemaVersion": 1, "app": app,
                                                    "channel": channel, "release": None}))
        self.notes = self.root/"notes"
        self.notes.write_text("Test prostupu\nDruhá změna\n", encoding="utf-8")

    def pack(self, tag):
        app = r.parse_tag(tag)[0]
        exe = self.root/f"{app}.exe"
        blob = bytearray(128)  # inert CI fixture; never shipped as a file
        blob[:2], blob[60], blob[64:68] = b"MZ", 64, b"PE\0\0"
        exe.write_bytes(blob)
        out = self.root/tag
        r.prepare(self.repo, tag, exe, "2026-01-01", self.notes, self.key, out)
        (out/exe.name).write_bytes(blob)
        return out

    def test_isolation_and_idempotence(self):
        for tag, app, path in (("DesktopKit-v1.2.0", "DesktopKit", "updates.json"),
                               ("ScreenOff-v2.0.0-beta.3", "ScreenOff", "experimental/updates.json"),
                               ("CameraKit-v3.0.0", "CameraKit", "updates.json")):
            out = self.pack(tag)
            r.publish(self.repo, tag, out, self.root)
            self.assertEqual((self.root/app/path).read_bytes(), (out/"updates.json").read_bytes())
            r.publish(self.repo, tag, out, self.root)
        self.assertIsNone(json.loads((self.root/"ScreenOff/updates.json").read_bytes())["release"])
        self.assertIsNone(json.loads((self.root/"DesktopKit/experimental/updates.json").read_bytes())["release"])

    def test_modified_binary(self):
        tag = "DesktopKit-v1.0.0"
        out = self.pack(tag)
        p = out/"DesktopKit.exe"
        p.write_bytes(p.read_bytes()[:-1] + b"X")
        with self.assertRaisesRegex(ValueError, "SHA-256"):
            r.publish(self.repo, tag, out, self.root)
        self.assertFalse((self.root/"DesktopKit/updates.json.sig").exists())

    def test_modified_manifest(self):
        tag = "DesktopKit-v1.0.0"
        out = self.pack(tag)
        p = out/"updates.json"
        p.write_bytes(p.read_bytes() + b" ")
        with self.assertRaises(sp.CalledProcessError):
            r.publish(self.repo, tag, out, self.root)

    def test_wrong_key(self):
        tag = "ScreenOff-v1.0.0"
        out = self.pack(tag)
        wrong = self.root/"wrong.pem"
        sp.run(["openssl", "genpkey", "-algorithm", "ED25519", "-out", wrong], check=True)
        sp.run(["openssl", "pkey", "-in", wrong, "-pubout", "-out", self.root/"keys/ScreenOff.pub.pem"], check=True)
        with self.assertRaises(sp.CalledProcessError):
            r.publish(self.repo, tag, out, self.root)

    def test_refuse_downgrade_and_replacement(self):
        latest, old = "DesktopKit-v1.10.0", "DesktopKit-v1.9.9"
        a, b = self.pack(latest), self.pack(old)
        r.publish(self.repo, latest, a, self.root)
        r.publish(self.repo, old, b, self.root)
        pos = self.root/"DesktopKit/updates.json"
        self.assertIn(b"1.10.0", pos.read_bytes())
        pos.write_bytes(pos.read_bytes() + b" ")
        with self.assertRaisesRegex(ValueError, "Stejná verze"):
            r.publish(self.repo, latest, a, self.root)

    def test_tag_origin_and_duplicate_checks(self):
        for tag in ("DesktopKit-v1.0.01", "ScreenOff-v1.1.1-rc.2", "../x", "ScreenOff-v1.0.0\n"):
            with self.assertRaises(ValueError):
                r.parse_tag(tag)
        tag = "DesktopKit-v1.2.3"
        m = (self.pack(tag)/"updates.json").read_bytes()
        with self.assertRaises(ValueError):
            r.metadata(self.repo, tag, m.replace(b"https://github.com", b"https://example.org"))
        with self.assertRaisesRegex(ValueError, "Duplicitní"):
            r.metadata(self.repo, tag, m.replace(b'"schemaVersion": 1', b'"schemaVersion": 1, "schemaVersion": 1'))


if __name__ == "__main__":
    unittest.main()
