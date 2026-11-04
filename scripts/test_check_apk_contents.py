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


if __name__ == "__main__":
    unittest.main()
