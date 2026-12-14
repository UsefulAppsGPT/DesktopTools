"""Offline release signing and CI validation. Requires Python 3 and OpenSSL 3."""
import argparse
import datetime as dt
import hashlib
import json
import re
import subprocess as sp
from pathlib import Path

APPS = ("DesktopKit", "ScreenOff", "CameraKit")
REPO = r"[A-Za-z0-9][A-Za-z0-9-]{0,38}/DesktopTools"
NUM = r"(?:0|[1-9][0-9]{0,8})"
VER = rf"({NUM})\.({NUM})\.({NUM})(?:-beta\.({NUM}))?"
TAG = rf"(DesktopKit|ScreenOff|CameraKit)-v({VER})"
MAX_FILE = 2 * 1024**3 - 1
ROOT = Path(__file__).resolve().parents[1]


def require(condition, message):
    if not condition:
        raise ValueError(message)


def parse_tag(tag):
    m = re.fullmatch(TAG, tag)
    require(m, "Tag musí odpovídat APP-vMAJOR.MINOR.PATCH[-beta.N].")
    app, version, major, minor, patch, beta = m.groups()
    return app, version, ("stable" if beta is None else "experimental"), (
        int(major), int(minor), int(patch), beta is None, int(beta or "0")
    )


def identity(repo, tag):
    require(re.fullmatch(REPO, repo, re.I | re.ASCII), "Neplatný OWNER/DesktopTools.")
    app, version, channel, rank = parse_tag(tag)
    name = f"{app}.exe"
    url = f"https://github.com/{repo}/releases/download/{tag}/{name}"
    return app, version, channel, rank, name, url


def strict_read(data):
    def unique(pairs):
        result = {}
        for key, value in pairs:
            require(key not in result, "Duplicitní klíč JSON.")
            result[key] = value
        return result

    require(len(data) <= 64 * 1024, "Manifest je příliš velký.")
    return json.loads(data.decode("utf-8"), object_pairs_hook=unique)


def metadata(repo, tag, raw):
    app, version, channel, _, _, url = identity(repo, tag)
    m = strict_read(raw)
    require(isinstance(m, dict) and set(m) == {"schemaVersion", "app", "channel", "release"}
            and type(m["schemaVersion"]) is int and m["schemaVersion"] == 1
            and m["app"] == app and m["channel"] == channel, "Neplatná identita manifestu.")
    r = m["release"]
    require(isinstance(r, dict) and set(r) == {"version", "url", "sha256", "sizeBytes",
            "releasedOn", "changes"} and r["version"] == version and r["url"] == url,
            "Neplatná identita vydání.")
    require(isinstance(r["sha256"], str) and re.fullmatch(r"[a-f0-9]{64}", r["sha256"]),
            "Neplatné SHA-256.")
    require(type(r["sizeBytes"]) is int and 0 < r["sizeBytes"] <= MAX_FILE,
            "Neplatná velikost EXE.")
    day = r["releasedOn"]
    require(isinstance(day, str) and dt.date.fromisoformat(day).isoformat() == day,
            "Datum musí být YYYY-MM-DD.")
    changes = r["changes"]
    require(isinstance(changes, list) and 1 <= len(changes) <= 100 and
            all(isinstance(x, str) and 0 < len(x) <= 500 and x == x.strip() for x in changes),
            "Změny musí být 1 až 100 neprázdných položek.")
    return r


def exe_info(path):
    n = path.stat().st_size
    require(64 <= n <= MAX_FILE, "Neplatná velikost PE.")
    with path.open("rb") as f:
        header = f.read(64)
        offset = int.from_bytes(header[60:64], "little")
        require(header[:2] == b"MZ" and 64 <= offset <= n - 24, "Chybí hlavička Windows PE.")
        f.seek(offset)
        require(f.read(4) == b"PE\0\0", "Chybí podpis formátu PE.")
        f.seek(0)
        return n, hashlib.file_digest(f, "sha256").hexdigest()


def verify_sig(key, manifest, sig):
    der = sp.check_output(["openssl", "pkey", "-pubin", "-in", str(key),
                           "-pubout", "-outform", "DER"])
    ed25519_spki = bytes.fromhex("302a300506032b6570032100")
    require(len(der) == 44 and der.startswith(ed25519_spki),
            "Veřejný klíč není Ed25519 SPKI.")
    require(sig.stat().st_size == 64, "Neplatná délka podpisu Ed25519.")
    sp.run(["openssl", "pkeyutl", "-verify", "-rawin", "-pubin", "-inkey", str(key),
            "-in", str(manifest), "-sigfile", str(sig)], check=True)


def prepare(repo, tag, exe, dated, notes, key, out):
    app, version, channel, _, name, url = identity(repo, tag)
    require(exe.name == name, f"Soubor se musí jmenovat {name}.")
    n, checksum = exe_info(exe)
    manifest = {"schemaVersion": 1, "app": app, "channel": channel, "release":
                {"version": version, "url": url, "sha256": checksum, "sizeBytes": n,
                 "releasedOn": dated, "changes": [s.strip() for s in
                 notes.read_text(encoding="utf-8-sig").splitlines() if s.strip()]}}
    raw = (json.dumps(manifest, indent=2, ensure_ascii=False) + "\n").encode()
    metadata(repo, tag, raw)
    out.mkdir(parents=True, exist_ok=False)
    m, s = out / "updates.json", out / "updates.json.sig"
    m.write_bytes(raw)
    sp.run(["openssl", "pkeyutl", "-sign", "-rawin", "-inkey", str(key),
            "-in", str(m), "-out", str(s)], check=True)
    require(s.stat().st_size == 64, "Podepisovací klíč musí být Ed25519.")


def publish(repo, tag, inbox, root):
    app, version, channel, rank, name, _ = identity(repo, tag)
    m, s = inbox / "updates.json", inbox / "updates.json.sig"
    raw = m.read_bytes()
    r = metadata(repo, tag, raw)
    verify_sig(root / "keys" / f"{app}.pub.pem", m, s)
    require(exe_info(inbox / name) == (r["sizeBytes"], r["sha256"]),
            "Publikovaný EXE neodpovídá podepsané velikosti nebo SHA-256.")
    folder = root / app
    if channel == "experimental":
        folder /= channel
    dest = folder / "updates.json"
    previous = strict_read(dest.read_bytes())["release"]
    if previous:
        _, _, _, old_rank = parse_tag(f'{app}-v{previous["version"]}')
        if rank < old_rank:
            print("Starší vydání: manifest zůstává beze změny.")
            return
        if rank == old_rank:
            require(dest.read_bytes() == raw and (folder / s.name).read_bytes() == s.read_bytes(),
                    "Stejná verze má jiný obsah; publikuj novou verzi.")
            return
    dest.write_bytes(raw)
    (folder / s.name).write_bytes(s.read_bytes())
    print(f"Ověřeno: {app} {version} ({channel}), SHA-256 {r['sha256']}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    modes = parser.add_subparsers(dest="mode", required=True)
    a, b = modes.add_parser("prepare"), modes.add_parser("publish")
    for p in (a, b):
        p.add_argument("--repo", required=True)
        p.add_argument("--tag", required=True)
    for name in ("exe", "notes", "key", "out"):
        a.add_argument(f"--{name}", type=Path, required=True)
    a.add_argument("--date", required=True)
    b.add_argument("--inbox", type=Path, required=True)
    p = parser.parse_args()
    if p.mode == "prepare":
        prepare(p.repo, p.tag, p.exe, p.date, p.notes, p.key, p.out)
    else:
        publish(p.repo, p.tag, p.inbox, ROOT)


if __name__ == "__main__":
    try:
        main()
    except (ValueError, KeyError, TypeError, OSError, sp.CalledProcessError) as exc:
        raise SystemExit(f"Vydání odmítnuto: {exc}") from None
