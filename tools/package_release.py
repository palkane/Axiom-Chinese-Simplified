"""Package only active runtime files and installation notes, never old patches or full mod JARs."""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED

ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT
OUTPUT = ROOT / "Axiom-Chinese-Simplified-6.0.5-MC26.1-VaultPatcher-1.5.3-fix.zip"
FILES = [
    "README.md",
    "LICENSE",
    "config/axiom/translations.zip",
    "config/vaultpatcher_asm/config.json",
    "vaultpatcher/modules/axiom.json",
    "vaultpatcher/patch/com/moulberry/axiom/i18n/LocalizationLoader.class",
]

with ZipFile(OUTPUT, "w", ZIP_DEFLATED) as archive:
    for name in FILES:
        archive.write(PACK / name, name)

with ZipFile(OUTPUT) as archive:
    assert archive.testzip() is None
    assert archive.namelist() == FILES
    for name in FILES:
        assert archive.read(name) == (PACK / name).read_bytes()

print(f"Release verified: {OUTPUT.name} ({OUTPUT.stat().st_size} bytes, {len(FILES)} files)")
