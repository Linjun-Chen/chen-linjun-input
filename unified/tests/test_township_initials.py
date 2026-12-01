# SPDX-License-Identifier: GPL-3.0-or-later
"""Check that township abbreviations leave known and ambiguous codes alone."""

from io import BytesIO
import unittest
from zipfile import ZipFile

from build_township_initials import aliases, reserved_codes


class TownshipInitialsTest(unittest.TestCase):
    def test_selects_only_unambiguous_bundled_readings(self):
        readings = (
            ("东辛房街道", "dong xin fang jie dao"),
            ("东辛房街道", "dong xin fang jie dao"),
            ("八道沟镇", "ba dao gou zhen"),
            ("北大沟镇", "bei da gou zhen"),
            ("右北平镇", "you bei ping zhen"),
            ("大边镇", "da bian zhen"),
            ("某地某镇", "mou di mou zhen"),
            ("乌州镇", "wu zhou zhen"),
            ("阿坝子镇", "a ba zi zhen"),
        )
        bundled = {
            "东辛房街道": "dongxinfangjiedao",
            "八道沟镇": "badaogouzhen",
            "右北平镇": "youbeipingzhen",
            "大边镇": "dabianzhen",
            "某地某镇": "moudimeizhen",
            "乌州镇": "wuzhouzhen",
            "阿坝子镇": "abazizhen",
        }
        self.assertEqual(list(aliases(readings, bundled, {"ybpz"})), [("dxfjd", "东辛房街道")])

    def test_reads_reserved_code_columns_from_both_formats(self):
        with ZipFile(BytesIO(), "w") as archive:
            archive.writestr("assets/rime/lua/short_word_data/b.tsv", "bclz\t保持理智\t1\n")
            archive.writestr("assets/rime/suishen_reviewed_initials.txt", "# comment\n步调一致\tbdyz\t1\n")
            archive.writestr("assets/rime/suishen_exact_prefix_full.txt", "测试甲词\tceshi\t1\n")
            archive.writestr("assets/rime/subfolder/suishen_reviewed_initials.txt", "样本\tdmcs\t1\n")
            self.assertEqual(reserved_codes(archive), {"bclz", "bdyz"})


if __name__ == "__main__":
    unittest.main()
