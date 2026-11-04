#!/usr/bin/env python3
import importlib.util
import unittest
from pathlib import Path

_spec = importlib.util.spec_from_file_location(
    "check_apk_contents",
    Path(__file__).with_name("check-apk-contents.py"),
)
_module = importlib.util.module_from_spec(_spec)
assert _spec.loader is not None
_spec.loader.exec_module(_module)
violations = _module.violations


class ViolationTest(unittest.TestCase):
    def test_wav_and_root_master_and_previews_fail(self):
        found = violations(
            [
                "assets/sneaky.wav",
                "master/ui/hero.png",
                "previews/room.png",
                "assets/compose/master/strip.webp",
                "ic_launcher_face_cutout_master.png",
            ]
        )
        self.assertTrue(any(item.startswith("wav:") for item in found))
        self.assertTrue(any("master/ui/hero.png" in item for item in found))
        self.assertTrue(any("previews/room.png" in item for item in found))
        self.assertTrue(any("master/strip.webp" in item for item in found))

    def test_notification_png_exemption_is_drawable_only(self):
        allowed = violations(
            [
                "res/drawable-hdpi-v4/notification_bg_normal.9.png",
                "res/drawable-mdpi-v4/notify_panel_notification_icon_bg.png",
                "res/mipmap-xxhdpi/ic_launcher.png",
            ]
        )
        self.assertEqual(allowed, [])
        rejected = violations(
            [
                "assets/notification_secret.png",
                "res/raw/notification_clip.png",
            ]
        )
        self.assertEqual(len(rejected), 2)

    def test_shared_ignore_rule_matches_suffixes_only(self):
        tokens = _module.ignore_tokens()
        self.assertNotIn("!*_1024*", tokens)
        self.assertIn("!*.wav", tokens)
        self.assertIn("!*_1024.bin", tokens)
        found = violations(
            [
                "assets/compose/asalife_probe_drop.wav",
                "assets/compose/asalife_probe_1024.bin",
                "assets/compose/icon_glasses_1024.webp",
                "assets/compose/notes_1024_draft.png",
            ],
            tokens,
        )
        self.assertTrue(any(item.endswith("asalife_probe_drop.wav") for item in found))
        self.assertTrue(any(item.endswith("asalife_probe_1024.bin") for item in found))
        self.assertTrue(any(item.endswith("icon_glasses_1024.webp") for item in found))
        self.assertFalse(any(item.startswith("1024:") and "notes_1024_draft.png" in item for item in found))
        self.assertTrue(any(item.startswith("png outside mipmap:") and "notes_1024_draft.png" in item for item in found))


if __name__ == "__main__":
    unittest.main()
