import json
import re
import unittest
from collections import Counter
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT


class TranslationTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        with ZipFile(ROOT / "Axiom-6.0.5-for-MC26.1.jar") as jar:
            cls.english = json.loads(jar.read("assets/axiom/lang/en_us.json"))
        with ZipFile(PACK / "config/axiom/translations.zip") as archive:
            assert archive.testzip() is None
            cls.chinese = json.loads(archive.read("axiom/mod/mod/zh_Hans.json"))

    def test_all_605_keys_present(self):
        missing = [k for k in self.english if not self.chinese.get(k)]
        self.assertEqual(missing, [])
        print(f"Covered all {len(self.english)} Axiom 6.0.5 language keys")

    def test_format_arguments(self):
        def arguments(s):
            return Counter(re.findall(r"%(?:\d+\$)?[-#+ 0,(]*\d*(?:\.\d+)?([sdif])", s))
        mismatches = [k for k, text in self.english.items() if arguments(text) != arguments(self.chinese[k])]
        self.assertEqual(mismatches, [])

    def test_no_blank_replacement_keys(self):
        module = json.loads((PACK / "vaultpatcher/modules/axiom.json").read_text(encoding="utf-8"))
        for group in module[1:]:
            for pair in group["pairs"]:
                self.assertTrue(pair["key"].strip())
                self.assertTrue(pair["value"].strip())


if __name__ == "__main__":
    unittest.main()
