"""Regression tests for Windows fields that truncate text on insertion."""

import sys
import unittest
from unittest.mock import patch


@unittest.skipUnless(sys.platform == "win32", "requires Win32 Edit messages")
class WindowsInsertTest(unittest.TestCase):
    def setUp(self):
        import windows_insert as native

        self.native = native
        self.target = native.EditTarget(1, 2, 3, 4, False)
        for function, value in (("focused_edit", self.target), ("window_style", native.ES_AUTOHSCROLL)):
            mock = patch.object(native, function, return_value=value)
            setattr(self, function, mock.start())
            self.addCleanup(mock.stop)

    def test_copy_fallback_for_a_field_that_clips_at_its_visible_edge(self):
        self.window_style.return_value = 0
        with patch.object(self.native, "send_with_timeout") as send:
            self.assertFalse(self.native.insert_draft(self.target, "公式是 3²=9"))
        send.assert_not_called()

    def test_respects_the_character_limit_and_accounts_for_the_selection(self):
        native = self.native
        with (patch.object(native, "read_edit_value", side_effect=[0, 3, 4, 1 << 16, 3, 4]),
              patch.object(native, "send_with_timeout", return_value=True) as send):
            self.assertFalse(native.insert_draft(self.target, "x²"))
            send.assert_not_called()
            self.assertTrue(native.insert_draft(self.target, "x²"))
        self.assertEqual(send.call_args.args[:3], (self.target.control, native.EM_REPLACESEL, 1))

    def test_counts_supplementary_characters_as_two_utf16_units(self):
        native = self.native
        with (patch.object(native, "read_edit_value", side_effect=[0, 0, 1]),
              patch.object(native, "send_with_timeout") as send):
            self.assertFalse(native.insert_draft(self.target, "𝑥"))
        send.assert_not_called()


if __name__ == "__main__":
    unittest.main()
