import tempfile
import unittest
from pathlib import Path

from exchange import (
    FILES, checksum_header, desktop_publications, drive_exchange_lock,
    filename, initialize, publish, publish_payloads,
)


DESKTOP = "desk-test"
CHINESE = "rime_ice"
ENGLISH = "personal_english"


def snapshot_bytes(db, tick, owner=DESKTOP):
    return (f"# Rime user dictionary\n#@/db_name\t{db}\n#@/db_type\tuserdb\n"
            f"#@/tick\t{tick}\n#@/user_id\t{owner}\n"
            f"entry\t测试\tc={tick} d=1 t={tick}\n").encode("utf-8")


def envelope(data):
    return checksum_header(data) + b"\n" + data


class PublishTest(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        root = Path(temporary.name)
        self.exchange = root / "exchange"
        self.local = root / "local"
        self.recovery = root / "drive-recovery"
        (self.local / DESKTOP).mkdir(parents=True)
        self.update_local(2)
        self.assertEqual(initialize(self.exchange, self.local, DESKTOP), 2)

    def update_local(self, tick):
        for db in FILES:
            (self.local / DESKTOP / filename(db)).write_bytes(snapshot_bytes(db, tick))

    def target(self, db):
        return self.exchange / FILES[db]

    def publish(self):
        return publish(self.exchange, self.local, DESKTOP)

    def test_newer_local_pair_updates_in_place_once(self):
        before = {db: self.target(db).stat().st_ino for db in FILES}
        self.update_local(3)
        self.assertEqual(self.publish(), 2)
        self.assertEqual(self.publish(), 0)
        for db in FILES:
            self.assertEqual(self.target(db).stat().st_ino, before[db])
            self.assertEqual(self.target(db).read_bytes(), envelope(snapshot_bytes(db, 3)))

    def test_stale_local_file_leaves_both_targets_alone(self):
        self.check_conflict(envelope(snapshot_bytes(ENGLISH, 4)), "落后")

    def test_other_desktop_leaves_both_targets_alone(self):
        self.check_conflict(envelope(snapshot_bytes(ENGLISH, 1, "different-pc")), "另一台电脑")

    def test_corrupt_remote_file_leaves_both_targets_alone(self):
        self.check_conflict(envelope(snapshot_bytes(ENGLISH, 2)) + b"extra", "校验失败")

    def check_conflict(self, english, message):
        self.update_local(3)
        self.target(ENGLISH).write_bytes(english)
        with self.assertRaisesRegex(ValueError, message):
            self.publish()
        self.assertEqual(self.target(CHINESE).read_bytes(), envelope(snapshot_bytes(CHINESE, 2)))
        self.assertEqual(self.target(ENGLISH).read_bytes(), english)

    def test_remote_changed_after_check(self):
        self.update_local(3)
        pending = desktop_publications(self.exchange, self.local, DESKTOP)
        newer = envelope(snapshot_bytes(CHINESE, 4))
        self.target(CHINESE).write_bytes(newer)
        with self.assertRaisesRegex(OSError, "同步期间更新"):
            publish_payloads(pending)
        self.assertEqual(self.target(CHINESE).read_bytes(), newer)
        self.assertEqual(self.target(ENGLISH).read_bytes(), envelope(snapshot_bytes(ENGLISH, 2)))

    def test_finishes_owned_partial_write_before_publishing_newer_pair(self):
        self.recovery.mkdir()
        partial = envelope(snapshot_bytes(ENGLISH, 3))
        (self.recovery / FILES[ENGLISH]).write_bytes(partial)
        target = self.target(ENGLISH)
        identity = target.stat().st_ino
        target.write_bytes(partial[:85])
        self.update_local(4)
        self.assertEqual(publish(self.exchange, self.local, DESKTOP, recovery=self.recovery), 2)
        self.assertEqual(publish(self.exchange, self.local, DESKTOP, recovery=self.recovery), 0)
        self.assertEqual(target.read_bytes(), envelope(snapshot_bytes(ENGLISH, 4)))
        self.assertEqual(target.stat().st_ino, identity)

    def test_ignores_unrelated_damage_even_if_journal_exists(self):
        self.recovery.mkdir()
        (self.recovery / FILES[ENGLISH]).write_bytes(envelope(snapshot_bytes(ENGLISH, 3)))
        self.target(ENGLISH).write_bytes(b"foreign bytes")
        self.update_local(4)
        with self.assertRaisesRegex(ValueError, "校验失败"):
            publish(self.exchange, self.local, DESKTOP, recovery=self.recovery)
        self.assertEqual(self.target(ENGLISH).read_bytes(), b"foreign bytes")
        self.assertEqual(self.target(CHINESE).read_bytes(), envelope(snapshot_bytes(CHINESE, 2)))

    def test_only_one_exchange_can_hold_the_same_recovery_lock(self):
        args = self.exchange, self.local, DESKTOP, self.recovery
        with drive_exchange_lock(*args) as state:
            with self.assertRaisesRegex(OSError, "交换正在运行"), drive_exchange_lock(*args):
                self.fail("A second exchange acquired the lock")
        with drive_exchange_lock(*args) as next_state:
            self.assertEqual(state, next_state)


if __name__ == "__main__":
    unittest.main()
