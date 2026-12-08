# SPDX-License-Identifier: GPL-3.0-or-later
"""Check the collision rule used when installing one-key dictionary completions."""

from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from prepare import write_exact_prefix_table


class ExactPrefixTest(unittest.TestCase):
    def test_glossary_completions_respect_existing_complete_codes_and_prefixes(self):
        with TemporaryDirectory() as directory:
            profile = Path(directory)
            (profile / "cn_dicts").mkdir()
            header = "---\nname: example\n...\n"
            (profile / "rime_ice.dict.yaml").write_text(header, encoding="utf-8")
            (profile / "suishen_collocations.dict.yaml").write_text(
                header + "青竹松\tqing zhu song\t20\n", encoding="utf-8",
            )
            (profile / "cn_dicts/base.dict.yaml").write_text(
                header + "威尼斯\twei ni si\t20\n"
                         "水轮架\tshui lun jia\t20\n"
                         "青石山道\tqing shi shan dao\t20\n", encoding="utf-8",
            )
            glossary = profile / "cn_dicts/glossary.dict.yaml"
            glossary.write_text(
                header + "威尼斯湾\twei ni si wan\t1\n"
                         "水轮间\tshui lun jian\t1\n"
                         "青竹诵\tqing zhu song\t1\n"
                         "青石山\tqing shi shan\t1\n"
                         "蓝石图\tlan shi tu\t1\n",
                encoding="utf-8",
            )
            catalog = profile / "catalog.txt"
            catalog.write_text("蓝石土\tlanshitu\t1\n", encoding="utf-8")
            target = profile / "prefixes.txt"
            write_exact_prefix_table(catalog, target, glossary_tables=[glossary])
            self.assertEqual([line for line in target.read_text(encoding="utf-8").splitlines()
                              if not line.startswith("#")], [
                "蓝石土\tlanshit\t1",
                "威尼斯湾\tweinisiwa\t1",
            ])

            write_exact_prefix_table(
                catalog, target, glossary_tables=[glossary],
                preserved_glossary={"qingshisha": "青石山", "shuilunjia": "水轮间"},
            )
            self.assertEqual([line for line in target.read_text(encoding="utf-8").splitlines()
                              if not line.startswith("#")], [
                "蓝石土\tlanshit\t1",
                "青石山\tqingshisha\t1",
                "威尼斯湾\tweinisiwa\t1",
            ])
            with self.assertRaisesRegex(ValueError, "Invalid preserved glossary prefix"):
                write_exact_prefix_table(catalog, target, glossary_tables=[glossary],
                                         preserved_glossary={"qingshisha": "不存在的词"})

    def test_requires_one_missing_key_and_a_unique_catalog_completion(self):
        # Give the writer unsorted input. Cap the cases at ordinary letter-code prefixes.
        rows = (
            "门店码\tabcdefg\t1",
            "测试词\tabczab\t1",
            "备用键\tbabcdef\t1",
            "备用码\tbabcdeg\t1",
            "完整词\tcabcde\t1",
            "完整码\tcabcdef\t1",
            "短编码\tdabcdef\t1",
            "长编码\tdabcdefgh\t1",
            "一键装\teabcdefg\t1",
            "短词\tfabcdefg\t1",
        )
        with TemporaryDirectory() as directory:
            source = Path(directory) / "exact.txt"
            target = Path(directory) / "prefixes.txt"
            source.write_text("# Rime table\n# Source notice\n" + "\n".join(reversed(rows)) + "\n",
                              encoding="utf-8")
            write_exact_prefix_table(source, target)
            self.assertEqual(target.read_text(encoding="utf-8").splitlines(), [
                "# Rime table",
                "# Source notice",
                "# Unique one-key completions.",
                "门店码\tabcdef\t1",
                "长编码\tdabcdefg\t1",
                "一键装\teabcdef\t1",
            ])

    def test_keeps_an_existing_prefix_when_a_longer_word_shares_it(self):
        with TemporaryDirectory() as directory:
            source = Path(directory) / "exact.txt"
            target = Path(directory) / "prefixes.txt"
            source.write_text("黄冠菊\thuangguanju\t1\n皇冠箭毒蛙\thuangguanjianduwa\t1\n", encoding="utf-8")
            write_exact_prefix_table(source, target, {"huangguanj": "黄冠菊"})
            self.assertIn("黄冠菊\thuangguanj\t1", target.read_text(encoding="utf-8"))
            self.assertIn("皇冠箭毒蛙\thuangguanjianduw\t1", target.read_text(encoding="utf-8"))

            with source.open("a", encoding="utf-8") as stream:
                stream.write("甲\thuangguanj\t1\n")
            with self.assertRaisesRegex(ValueError, "Invalid preserved exact prefix"):
                write_exact_prefix_table(source, target, {"huangguanj": "黄冠菊"})


if __name__ == "__main__":
    unittest.main()
