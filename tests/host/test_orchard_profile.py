# SPDX-License-Identifier: GPL-3.0-or-later
"""Static consistency checks for the new package, device selection and refresh resource IDs."""
import pathlib
import re
import unittest
import xml.etree.ElementTree as ET
ROOT = pathlib.Path(__file__).resolve().parents[2]
JAVA = ROOT / "app/src/dev/orchardnative/panel"
ANDROID = "{http://schemas.android.com/apk/res/android}"
class OrchardProfile(unittest.TestCase):
    def test_identity(self):
        manifest = ET.parse(ROOT / "app/AndroidManifest.xml").getroot()
        self.assertEqual(manifest.attrib["package"], "dev.orchardnative.panel")
        app = manifest.find("application")
        self.assertEqual(app.attrib[ANDROID+"label"], "Orchard Native")
        self.assertEqual(app.attrib[ANDROID+"resizeableActivity"], "true")
        for provider in app.findall("provider"):
            self.assertTrue(provider.attrib[ANDROID+"authorities"].startswith("dev.orchardnative.panel."))
        for p in JAVA.glob("*.java"):
            self.assertIn("package dev.orchardnative.panel;", p.read_text())
        display = (ROOT/"app/jni/display.c").read_text()
        self.assertIn("Java_dev_orchardnative_panel_DisplayLink_setSurface", display)
        self.assertNotIn("Java_dev_idroid_panel", display)
    def test_mac_default_and_explicit_phone_choice(self):
        source=(JAVA/"Device.java").read_text()
        self.assertIn("return new Device[] {MAC, PHONE, PAD, WATCH, TV, HOMEVIEW};", source)
        self.assertIn("Device d = MAC;", source)
        self.assertIn("Files.write(choice(c).toPath(), d.model.getBytes", source)
        self.assertNotIn("Files.deleteIfExists(choice(c).toPath())", source)
    def test_refresh_settings_resources(self):
        src=(JAVA/"Gpu.java").read_text()
        for hz in (90,120):
            ids=(f"orchard_refresh_{hz}",f"orchard_refresh_{hz}_detail")
            self.assertIn(f"HZ{hz}(R.string.{ids[0]}, R.string.{ids[1]}, {hz})", src)
            for loc in ("values","values-ko"):
                res=ET.parse(ROOT/"app/res"/loc/"strings.xml").getroot()
                names={x.attrib.get("name") for x in res.findall("string")}
                self.assertTrue(set(ids)<=names)
        self.assertIn("RefreshMode.current(c).hz",src)
        self.assertIn("allowedRate(c, false)",src)
    def test_fork_update_is_not_upstream_install(self):
        for n in ("MainActivity.java","SetupActivity.java"):
            self.assertNotIn("UpdateCheck.onLaunch(this);",(JAVA/n).read_text())
        self.assertIn('R.string.orchard_upstream',(JAVA/"SettingsActivity.java").read_text())
if __name__=="__main__": unittest.main()
