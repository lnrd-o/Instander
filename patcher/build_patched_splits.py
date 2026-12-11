import glob
import hashlib
import os
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
STOCK_DIR = ROOT / "com.instagram.android"
STUBS_DIR = ROOT / "stubs"
SRC_DIR = ROOT / "src"
PATCHER_JAVA = ROOT / "patcher" / "DexPatcher.java"
VERIFIER_JAVA = ROOT / "patcher" / "DexVerifier.java"
TOOLS_LIB = ROOT / "tools" / "lib" / "*"
KEYSTORE = Path(os.environ.get("INSTANDER_KEYSTORE", str(ROOT / "keystore" / "instander.jks")))
KEY_ALIAS = os.environ.get("INSTANDER_KEY_ALIAS", "instander")
KEY_PASS = os.environ.get("INSTANDER_KEY_PASS", "instander")

BUILD_DIR = ROOT / "build"
STUBS_CLASSES = BUILD_DIR / "stubs_classes"
SRC_CLASSES = BUILD_DIR / "classes"
MOD_DEX_DIR = BUILD_DIR / "dex_test"
PATCHER_CLASSES = BUILD_DIR / "patcher_classes"
STOCK_DEX_DIR = BUILD_DIR / "stock_dex"
PATCHED_DEX_DIR = BUILD_DIR / "patched_dex"
UNSIGNED_DIR = BUILD_DIR / "unsigned_splits"
ALIGNED_DIR = BUILD_DIR / "aligned_splits"
DIST_DIR = ROOT / "dist"

TARGET_DEX_FILES = [
    "classes.dex",
    "classes2.dex",
    "classes3.dex",
    "classes5.dex",
    "classes6.dex",
    "classes7.dex",
    "classes9.dex",
    "classes11.dex",
    "classes12.dex",
    "classes16.dex",
    "classes20.dex",
    "classes21.dex",
]

SKIP_SIGN_FILES = {"stamp-cert-sha256", "META-INF/MANIFEST.MF"}


def is_signature_entry(name: str) -> bool:
    if name in SKIP_SIGN_FILES:
        return True
    upper = name.upper()
    if upper.startswith("META-INF/") and (
        upper.endswith(".SF")
        or upper.endswith(".RSA")
        or upper.endswith(".DSA")
        or upper.endswith(".EC")
        or upper.endswith(".MF")
        or upper.endswith(".SIG")
    ):
        return True
    return False


def find_sdk_tools():
    sdk_candidates = [
        os.environ.get("ANDROID_HOME"),
        os.environ.get("ANDROID_SDK_ROOT"),
        str(Path(os.environ.get("LOCALAPPDATA", "")) / "Android" / "Sdk") if os.environ.get("LOCALAPPDATA") else None,
        str(Path.home() / "Android" / "Sdk"),
        str(Path.home() / "Library" / "Android" / "sdk"),
    ]
    sdk_root = None
    for cand in sdk_candidates:
        if cand and Path(cand).is_dir():
            sdk_root = Path(cand)
            break
    if sdk_root is None:
        raise FileNotFoundError("Android SDK not found. Set ANDROID_HOME or ANDROID_SDK_ROOT.")

    android_jar = sdk_root / "platforms" / "android-35" / "android.jar"
    if not android_jar.is_file():
        candidates = sorted((sdk_root / "platforms").glob("android-*/android.jar"))
        if not candidates:
            raise FileNotFoundError(f"android.jar not found under {sdk_root / 'platforms'}")
        android_jar = candidates[-1]

    bt_dir = sdk_root / "build-tools" / "36.0.0"
    if not bt_dir.is_dir():
        candidates = sorted((sdk_root / "build-tools").glob("*"))
        if not candidates:
            raise FileNotFoundError(f"build-tools not found under {sdk_root}")
        bt_dir = candidates[-1]

    d8 = bt_dir / ("d8.bat" if os.name == "nt" else "d8")
    zipalign = bt_dir / ("zipalign.exe" if os.name == "nt" else "zipalign")
    apksigner = bt_dir / ("apksigner.bat" if os.name == "nt" else "apksigner")
    for tool in (d8, zipalign, apksigner):
        if not tool.is_file():
            raise FileNotFoundError(f"Missing SDK tool: {tool}")
    return android_jar, d8, zipalign, apksigner


def run(cmd, desc: str):
    print(f"\n==> {desc}")
    proc = subprocess.run([str(c) for c in cmd], cwd=str(ROOT))
    if proc.returncode != 0:
        raise RuntimeError(f"{desc} failed with exit code {proc.returncode}")


def clean_dir(path: Path):
    if path.exists():
        shutil.rmtree(path)
    path.mkdir(parents=True, exist_ok=True)


def clone_zipinfo(src_info: zipfile.ZipInfo, compress_type=None) -> zipfile.ZipInfo:
    zi = zipfile.ZipInfo(filename=src_info.filename, date_time=src_info.date_time)
    zi.compress_type = src_info.compress_type if compress_type is None else compress_type
    zi.external_attr = src_info.external_attr
    zi.create_system = src_info.create_system
    return zi


def update_secondary_metadata(raw_bytes: bytes, modified_sha1: dict) -> bytes:
    text = raw_bytes.decode("utf-8")
    lines = text.splitlines()
    out_lines = []
    updated = 0
    for line in lines:
        parts = line.split()
        if len(parts) >= 3 and parts[0] in modified_sha1:
            parts[1] = modified_sha1[parts[0]]
            out_lines.append(" ".join(parts))
            updated += 1
        else:
            out_lines.append(line)
    print(f"  Updated {updated} secondary DEX hashes in metadata.txt")
    return ("\n".join(out_lines) + "\n").encode("utf-8")


def build_unsigned_base_apk(src_apk: Path, out_apk: Path, patched_dex_dir: Path):
    print(f"\n==> Repacking unsigned {out_apk.name}")
    patched_bytes = {}
    modified_sha1 = {}
    for p in patched_dex_dir.glob("*.dex"):
        data = p.read_bytes()
        patched_bytes[p.name] = data
        if p.name != "classes.dex" and p.name != "classes32.dex":
            modified_sha1[p.name] = hashlib.sha1(data).hexdigest()

    with zipfile.ZipFile(src_apk, "r") as zin, zipfile.ZipFile(out_apk, "w") as zout:
        for info in zin.infolist():
            name = info.filename
            if is_signature_entry(name):
                continue
            if name in patched_bytes:
                zi = clone_zipinfo(info, zipfile.ZIP_STORED)
                zout.writestr(zi, patched_bytes[name])
                continue
            data = zin.read(name)
            if name == "assets/secondary-program-dex-jars/metadata.txt":
                data = update_secondary_metadata(data, modified_sha1)
            zi = clone_zipinfo(info)
            zout.writestr(zi, data)

        dex32 = patched_bytes.get("classes32.dex")
        if not dex32:
            raise FileNotFoundError("Missing classes32.dex in patched_dex output")
        zi32 = zipfile.ZipInfo(filename="classes32.dex", date_time=(2026, 1, 1, 0, 0, 0))
        zi32.compress_type = zipfile.ZIP_STORED
        zout.writestr(zi32, dex32)
    print(f"  Wrote {out_apk} ({out_apk.stat().st_size:,} bytes)")


def strip_signatures_copy_split(src_apk: Path, out_apk: Path):
    print(f"  Stripping signatures & copying {src_apk.name}")
    with zipfile.ZipFile(src_apk, "r") as zin, zipfile.ZipFile(out_apk, "w") as zout:
        for info in zin.infolist():
            if is_signature_entry(info.filename):
                continue
            zi = clone_zipinfo(info)
            zout.writestr(zi, zin.read(info.filename))


def ensure_keystore():
    if KEYSTORE.is_file():
        return
    KEYSTORE.parent.mkdir(parents=True, exist_ok=True)
    run(
        [
            "keytool",
            "-genkeypair",
            "-v",
            "-keystore",
            str(KEYSTORE),
            "-storetype",
            "PKCS12",
            "-alias",
            KEY_ALIAS,
            "-keyalg",
            "RSA",
            "-keysize",
            "2048",
            "-validity",
            "10000",
            "-storepass",
            KEY_PASS,
            "-keypass",
            KEY_PASS,
            "-dname",
            "CN=Instander, OU=Mod, O=Instander, L=None, S=None, C=US",
        ],
        f"Generate signing keystore {KEYSTORE}",
    )


def main():
    if not (STOCK_DIR / "base.apk").is_file():
        raise FileNotFoundError(
            f"Missing stock APK at {STOCK_DIR / 'base.apk'}. Pull split APKs from your device into com.instagram.android/ first."
        )
    ensure_keystore()
    android_jar, d8, zipalign, apksigner = find_sdk_tools()

    for d in (
        STUBS_CLASSES,
        SRC_CLASSES,
        MOD_DEX_DIR,
        PATCHER_CLASSES,
        STOCK_DEX_DIR,
        PATCHED_DEX_DIR,
        UNSIGNED_DIR,
        ALIGNED_DIR,
        DIST_DIR,
    ):
        clean_dir(d)

    stub_files = [str(p) for p in sorted(STUBS_DIR.rglob("*.java"))]
    src_files = [str(p) for p in sorted(SRC_DIR.rglob("*.java"))]

    run(
        ["javac", "--release", "8", "-cp", str(android_jar), "-d", str(STUBS_CLASSES)] + stub_files,
        "Compile compile-only stubs",
    )
    cp_sep = ";" if os.name == "nt" else ":"
    run(
        ["javac", "--release", "8", "-cp", f"{android_jar}{cp_sep}{STUBS_CLASSES}", "-d", str(SRC_CLASSES)] + src_files,
        "Compile Instander mod classes",
    )
    mod_classes = [str(p) for p in sorted(SRC_CLASSES.rglob("*.class"))]
    run(
        [d8, "--min-api", "28", "--lib", str(android_jar), "--output", str(MOD_DEX_DIR)] + mod_classes,
        "Convert mod classes to DEX via d8",
    )
    run(
        ["javac", "-cp", str(TOOLS_LIB), "-d", str(PATCHER_CLASSES), str(PATCHER_JAVA), str(VERIFIER_JAVA)],
        "Compile DexPatcher and DexVerifier",
    )

    print("\n==> Extracting target DEX files from base.apk")
    with zipfile.ZipFile(STOCK_DIR / "base.apk", "r") as zin:
        for dex_name in TARGET_DEX_FILES:
            (STOCK_DEX_DIR / dex_name).write_bytes(zin.read(dex_name))

    run(
        [
            "java",
            "-Xmx3g",
            "-cp",
            f"{PATCHER_CLASSES}{cp_sep}{TOOLS_LIB}",
            "DexPatcher",
            str(MOD_DEX_DIR / "classes.dex"),
            str(STOCK_DEX_DIR),
            str(PATCHED_DEX_DIR),
        ],
        "Patch stock DEX files & rewrite classes32.dex",
    )

    split_apks = sorted(STOCK_DIR.glob("*.apk"))
    if not split_apks:
        raise FileNotFoundError(f"No stock APKs found in {STOCK_DIR}")

    for src_apk in split_apks:
        unsigned_apk = UNSIGNED_DIR / src_apk.name
        if src_apk.name == "base.apk":
            build_unsigned_base_apk(src_apk, unsigned_apk, PATCHED_DEX_DIR)
        else:
            strip_signatures_copy_split(src_apk, unsigned_apk)

        aligned_apk = ALIGNED_DIR / src_apk.name
        run([zipalign, "-p", "-f", "4", str(unsigned_apk), str(aligned_apk)], f"zipalign {src_apk.name}")

        dist_apk = DIST_DIR / src_apk.name
        run(
            [
                apksigner,
                "sign",
                "--ks",
                str(KEYSTORE),
                "--ks-key-alias",
                KEY_ALIAS,
                "--ks-pass",
                f"pass:{KEY_PASS}",
                "--key-pass",
                f"pass:{KEY_PASS}",
                "--min-sdk-version",
                "28",
                "--v1-signing-enabled",
                "false",
                "--v2-signing-enabled",
                "true",
                "--v3-signing-enabled",
                "true",
                "--out",
                str(dist_apk),
                str(aligned_apk),
            ],
            f"apksigner sign {src_apk.name}",
        )
        run(
            [apksigner, "verify", "--verbose", "--min-sdk-version", "28", str(dist_apk)],
            f"apksigner verify {src_apk.name}",
        )

    run(
        ["java", "-Xmx3g", "-cp", f"{PATCHER_CLASSES}{cp_sep}{TOOLS_LIB}", "DexVerifier", str(DIST_DIR / "base.apk")],
        "Verify all cross-DEX app references in signed base.apk",
    )

    print("\nBuild complete! Signed split APKs in:", DIST_DIR)
    for apk in sorted(DIST_DIR.glob("*.apk")):
        print(f"  - {apk.name} ({apk.stat().st_size:,} bytes)")


if __name__ == "__main__":
    main()
