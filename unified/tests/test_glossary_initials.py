# SPDX-License-Identifier: GPL-3.0-or-later
"""Exercise glossary abbreviations against protected codes and conflicting readings."""

from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from build_initials import GLOSSARY_ANCHOR, GLOSSARY_FILTER, glossary_initials, install_glossary_initials


class GlossaryInitialsTest(unittest.TestCase):
    def test_requires_unique_explicit_reading_across_bundled_tables(self):
        with TemporaryDirectory() as temporary:
            directory = Path(temporary)
            glossary = directory / "glossary.dict.yaml"
            glossary.write_text(
                "...\n"
                "公共社会学\tgong gong she hui xue\t1\n"
                "公共社会学\tgong gong she hui xue\t1\n"
                "场铸混凝土\tchang zhu hun ning tu\t1\n"
                "土木工程\ttu mu gong cheng\t1\n"
                "先进技术\txian jin ji shu\t1\n"
                "恩格尔曲线\ten ge er qu xian\t1\n",
                encoding="utf-8",
            )
            stock = directory / "base.dict.yaml"
            stock.write_text(
                "...\n土木工厂\ttu mu gong chang\t3000\n"
                "场铸混凝土\tchang zhu hun neng tu\t3000\n",
                encoding="utf-8",
            )
            self.assertEqual(
                list(glossary_initials([glossary], [stock], {"xjjs"})),
                [("ggshx", "公共社会学", "gong'gong'she'hui'xue")],
            )

    def test_rebuild_with_glossaries_disabled_removes_old_index(self):
        with TemporaryDirectory() as temporary:
            profile = Path(temporary)
            for source in ("rime_ice.dict.yaml", "suishen_collocations.dict.yaml"):
                (profile / source).write_text("...\n", encoding="utf-8")
            glossary = profile / "specialty.dict.yaml"
            glossary.write_text("...\n公共社会学\tgong gong she hui xue\t1\n", encoding="utf-8")
            schema = profile / "rime_ice.custom.yaml"
            schema.write_text(GLOSSARY_ANCHOR, encoding="utf-8")

            index = profile / "lua/glossary_initials"
            install_glossary_initials(profile, [glossary])
            self.assertIn(GLOSSARY_FILTER, schema.read_text(encoding="utf-8"))
            self.assertTrue((index / "g.txt").is_file())

            install_glossary_initials(profile, [])
            self.assertEqual(schema.read_text(encoding="utf-8"), GLOSSARY_ANCHOR)
            self.assertEqual(list(index.glob("*.txt")), [])


if __name__ == "__main__":
    unittest.main()
