"""Merge the 6.0.5 additions into the existing translation archive, preserving other languages."""
import json
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
ARCHIVE = ROOT / "config/axiom/translations.zip"
CHINESE = "axiom/mod/mod/zh_Hans.json"


def main():
    additions = json.loads(Path(__file__).with_name("zh_cn-6.0.5.json").read_text(encoding="utf-8"))
    with ZipFile(ARCHIVE) as source:
        entries = [(info, source.read(info)) for info in source.infolist()]
    assert sum(info.filename == CHINESE for info, _ in entries) == 1
    temporary = ARCHIVE.with_suffix(".tmp.zip")
    with ZipFile(temporary, "w") as target:
        for info, data in entries:
            if info.filename == CHINESE:
                translated = json.loads(data)
                translated.update(additions)
                data = (json.dumps(translated, ensure_ascii=False, indent=4) + "\n").encode("utf-8")
            target.writestr(info, data)
    temporary.replace(ARCHIVE)
    print(f"Merged {len(additions)} translation keys; preserved {len(entries) - 1} other languages")


if __name__ == "__main__":
    main()
