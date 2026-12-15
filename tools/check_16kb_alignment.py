#!/usr/bin/env python3
"""Play requires 16 KB page-size support for apps targeting Android 15 and later (Play Console
Help, "Support 16 KB page sizes"). Over an APK this checks, for the 64-bit ABIs (arm64-v8a and
x86_64, the only ones 16 KB devices run):

  - every native library's PT_LOAD segments are aligned to at least 16384 bytes (ELF p_align);
  - every stored (uncompressed) native library starts at a 16 KB-aligned offset in the zip.

    python3 tools/check_16kb_alignment.py app-release.apk
"""
from __future__ import annotations

import struct
import sys
import zipfile

PAGE = 16384
ABIS = ("lib/arm64-v8a/", "lib/x86_64/")


def load_alignments(data: bytes) -> list[int]:
    if data[:4] != b"\x7fELF" or data[4] != 2:
        return []  # not a 64-bit ELF
    phoff, = struct.unpack_from("<Q", data, 0x20)
    phentsize, phnum = struct.unpack_from("<HH", data, 0x36)
    out = []
    for i in range(phnum):
        base = phoff + i * phentsize
        p_type, = struct.unpack_from("<I", data, base)
        if p_type == 1:  # PT_LOAD
            out.append(struct.unpack_from("<Q", data, base + 48)[0])
    return out


def main(path: str) -> int:
    errors = []
    checked = 0
    with zipfile.ZipFile(path) as z, open(path, "rb") as raw:
        for info in z.infolist():
            if not info.filename.endswith(".so") or not info.filename.startswith(ABIS):
                continue
            checked += 1
            aligns = load_alignments(z.read(info))
            if not aligns or min(aligns) < PAGE:
                errors.append(f"{info.filename}: ELF segment alignment {sorted(set(aligns))} is below {PAGE}")
            if info.compress_type == zipfile.ZIP_STORED:
                raw.seek(info.header_offset + 26)
                name_len, extra_len = struct.unpack("<HH", raw.read(4))
                data_offset = info.header_offset + 30 + name_len + extra_len
                if data_offset % PAGE:
                    errors.append(f"{info.filename}: stored at zip offset {data_offset}, not a multiple of {PAGE}")
    print(f"16 KB alignment: {checked} native libraries checked, {len(errors)} problem(s)")
    for e in errors:
        print("  " + e)
    return 1 if errors or checked == 0 else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1]))
