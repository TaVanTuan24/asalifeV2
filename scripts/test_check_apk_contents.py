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

    def test_play_services_png_exemption_is_drawable_only(self):
        allowed = violations(
            [
                "res/drawable-hdpi-v4/common_full_open_on_phone.png",
                "res/drawable-xhdpi-v4/common_google_signin_btn_text_dark_normal_background.9.png",
                "res/drawable-mdpi-v4/googleg_standard_color_18.png",
            ]
        )
        self.assertEqual(allowed, [])
        rejected = violations(["assets/googleg_logo.png"])
        self.assertEqual(len(rejected), 1)

    def test_shared_ignore_rule_matches_suffixes_only(self):
        tokens = _module.ignore_tokens()
        self.assertNotIn("!*_1024*", tokens)
        self.assertIn("!*.wav", tokens)
        self.assertIn("!*_1024.bin", tokens)
        self.assertIn("!*README.md", tokens)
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

    def test_live2d_png_is_allowed_only_under_assets(self):
        allowed = violations(
            [
                "assets/live2d/hiyori/Hiyori.2048/texture_00.png",
                "res/mipmap-xxhdpi/ic_launcher.png",
            ]
        )
        self.assertEqual(allowed, [])
        rejected = violations(["assets/live2d.png", "res/drawable/live2d_texture.png"])
        self.assertEqual(len(rejected), 2)

    def test_asa_readme_is_not_packaged(self):
        found = violations(["assets/live2d/asa/README.md"])
        self.assertTrue(any(item.startswith("readme:") and item.endswith("README.md") for item in found))

    def test_core_requirement_names_the_jni_library_from_the_aar(self):
        missing = _module.core_requirements(["assets/live2d/hiyori/Hiyori.model3.json"])
        self.assertTrue(any("libLive2DCubismCoreJNI.so" in item for item in missing))
        present = _module.core_requirements(
            [
                "lib/arm64-v8a/libLive2DCubismCoreJNI.so",
                "lib/x86_64/libLive2DCubismCoreJNI.so",
                "assets/live2d/hiyori/Hiyori.model3.json",
            ]
        )
        self.assertEqual(present, [])

    def test_elf64_load_alignment_reads_pt_load(self):
        aligned = _elf64(16384)
        short = _elf64(4096)
        self.assertEqual(_module.elf64_load_alignments(aligned), [16384])
        self.assertEqual(_module.elf64_load_alignments(short), [4096])


def _elf64(align: int) -> bytes:
    header = bytearray(64)
    header[0:4] = b"\x7fELF"
    header[4] = 2
    header[5] = 1
    header[32:40] = (64).to_bytes(8, "little")
    header[54:56] = (56).to_bytes(2, "little")
    header[56:58] = (1).to_bytes(2, "little")
    program = bytearray(56)
    program[0:4] = (1).to_bytes(4, "little")
    program[48:56] = align.to_bytes(8, "little")
    return bytes(header + program)


if __name__ == "__main__":
    unittest.main()
