#!/usr/bin/env python3
#  Copyright (C) 2026  mrmercy82 (DBGL Extended Edition, written with the help of AI)
#  Part of a modified version of DBGL, Copyright (C) 2006-2025  Ronald Blankendaal
#
#  This program is free software; you can redistribute it and/or modify it under the terms of the GNU General Public License
#  as published by the Free Software Foundation; either version 2 of the License, or (at your option) any later version.
"""
alpha 55: compares two sets of release packages (as tools/mkrelease.py makes them) by what is in them, not byte for byte:

  python3 -I tools/compare-packages.py FOLDER_A FOLDER_B

For each package in both folders (ZIP, JAR, tar.gz, tar.xz): every file in it with its name, content, time and mode, the
archives in it (dbgl.jar in the ZIP, the libraries) the same way by what is in them, and the order. What is left out is
only how the data is compressed: zlib, zlib-ng (the Python of some systems) and the zlib in Java pack the same data into
slightly different bytes, so SHA256SUMS.txt of two builds on different systems can differ although the packages hold
exactly the same (on one system two builds of a commit are the same byte for byte).

Exit code 0 if every package in both folders has the same content, 1 otherwise. Nothing is unpacked to the disk.
"""
import hashlib, io, os, sys, tarfile, zipfile

NESTED = ('.jar', '.zip')


def content(name, data):
    """the content of an archive as a list of lines (name, kind, sha256, time, mode), nested archives within"""
    lines = []
    if name.lower().endswith(NESTED) and zipfile.is_zipfile(io.BytesIO(data)):
        with zipfile.ZipFile(io.BytesIO(data)) as z:
            for i in z.infolist():
                d = z.read(i)
                nested = i.filename.lower().endswith(NESTED) and zipfile.is_zipfile(io.BytesIO(d))
                # an archive within (dbgl.jar): by what is in it, not by its packed bytes (Java packs it with its own zlib)
                lines.append('%s|zip|%s|%s|%o' % (i.filename, 'archive' if nested else hashlib.sha256(d).hexdigest(), i.date_time, i.external_attr >> 16))
                if nested:
                    lines += ['  ' + l for l in content(i.filename, d)]
    elif '.tar' in name.lower():
        with tarfile.open(fileobj=io.BytesIO(data)) as t:
            for m in t.getmembers():
                d = t.extractfile(m).read() if m.isfile() else b''
                nested = m.isfile() and m.name.lower().endswith(NESTED) and zipfile.is_zipfile(io.BytesIO(d))
                lines.append('%s|tar%s|%s|%d|%o|%s' % (m.name, m.type.decode(), 'archive' if nested else hashlib.sha256(d).hexdigest(), m.mtime, m.mode, m.linkname))
                if nested:
                    lines += ['  ' + l for l in content(m.name, d)]
    else:
        lines.append('%s|file|%s' % (name, hashlib.sha256(data).hexdigest()))
    return lines


def main():
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    a, b = sys.argv[1:3]
    names = sorted(set(os.listdir(a)) & set(os.listdir(b)) - {'SHA256SUMS.txt'})
    for n in sorted(set(os.listdir(a)) ^ set(os.listdir(b))):
        print('only in one folder: ' + n)
    same = True
    for n in names:
        la = content(n, open(os.path.join(a, n), 'rb').read())
        lb = content(n, open(os.path.join(b, n), 'rb').read())
        if la == lb:
            print('same content: %s (%d entries)' % (n, len(la)))
            continue
        same = False
        sa, sb = set(la), set(lb)
        print('DIFFERENT: %s' % n)
        for l in [x for x in la if x not in sb][:10]:
            print('  only in A: ' + l)
        for l in [x for x in lb if x not in sa][:10]:
            print('  only in B: ' + l)
        if sa == sb:
            print('  (the same entries in another order)')
    sys.exit(0 if same and names else 1)


if __name__ == '__main__':
    main()
