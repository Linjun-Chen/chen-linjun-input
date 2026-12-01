# SPDX-License-Identifier: GPL-3.0-or-later
"""Check the collision rule used when installing one-key dictionary completions."""

from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from prepare import write_exact_prefix_table


class ExactPrefixTest(unittest.TestCase):
    def test_requires_one_missing_key_and_a_unique_catalog_completion(self):
        # Give the writer unsorted input. Cap the cases at ordinary letter-code prefixes.
        rows = (
            "甲\tabcdefg\t1",
            "乙\tabczab\t1",
            "丙\tbabcdef\t1",
            "丁\tbabcdeg\t1",
            "戊\tcabcde\t1",
            "己\tcabcdef\t1",
            "庚\tdabcdef\t1",
            "辛\tdabcdefgh\t1",
            "壬\teabcdefg\t1",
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
                "甲\tabcdef\t1",
                "辛\tdabcdefg\t1",
                "壬\teabcdef\t1",
            ])


if __name__ == "__main__":
    unittest.main()
