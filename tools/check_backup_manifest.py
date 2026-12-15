#!/usr/bin/env python3
"""DIV-024 item 2 (Laws 5, 6): the merged release manifest must keep app data off cloud backup and
device-to-device transfer. Usage: check_backup_manifest.py <merged AndroidManifest.xml> <res/xml dir>."""
import sys
import xml.etree.ElementTree as ET

ANDROID = "{http://schemas.android.com/apk/res/android}"
DOMAINS = {"root", "file", "database", "sharedpref", "external",
           "device_root", "device_file", "device_database", "device_sharedpref"}


def main(manifest: str, xml_dir: str) -> int:
    errors = []
    app = ET.parse(manifest).getroot().find("application")
    if app is None:
        print("::error::no <application> in the merged manifest")
        return 1
    if app.get(ANDROID + "allowBackup") != "false":
        errors.append("android:allowBackup must be false")
    if app.get(ANDROID + "fullBackupContent") != "false":
        errors.append('android:fullBackupContent must be "false" (API 30 and below)')
    rules = app.get(ANDROID + "dataExtractionRules")
    if not rules or not rules.startswith("@xml/"):
        errors.append("android:dataExtractionRules must reference an @xml resource")
    else:
        root = ET.parse(f"{xml_dir}/{rules[5:]}.xml").getroot()
        for section in ("cloud-backup", "device-transfer"):
            node = root.find(section)
            if node is None:
                errors.append(f"<{section}> is missing from {rules}")
                continue
            if node.find("include") is not None:
                errors.append(f"<{section}> must not include anything")
            excluded = {e.get("domain") for e in node.findall("exclude") if e.get("path") in (".", "./")}
            missing = DOMAINS - excluded
            if missing:
                errors.append(f"<{section}> does not exclude {sorted(missing)}")
        if root.find("cross-platform-transfer") is not None:
            errors.append("<cross-platform-transfer> must not be declared")
    for e in errors:
        print(f"::error::{e} (DIV-024 item 2)")
    if not errors:
        print("Backup and device transfer are off in the merged manifest.")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1], sys.argv[2]))
