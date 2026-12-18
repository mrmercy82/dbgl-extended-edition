#!/usr/bin/env python3
#  Copyright (C) 2026  mrmercy82 (DBGL Extended Edition, written with the help of AI)
#  Part of a modified version of DBGL, Copyright (C) 2006-2025  Ronald Blankendaal
#
#  This program is free software; you can redistribute it and/or modify it under the terms of the GNU General Public License
#  as published by the Free Software Foundation; either version 2 of the License, or (at your option) any later version.
"""
alpha 57: builds the Windows installer from the packages of tools/mkrelease.py (on Windows, with Inno Setup 6):

  python -I tools/mkinstaller.py --iscc "C:\\...\\ISCC.exe" --out DIR

DIR is the --out of mkrelease. Takes DBGL-Extended-Edition-<v>-windows.zip from there and writes beside it:
  DBGL-Extended-Edition-<v>-windows-setup.exe   (src/installer/dbgl-ee.iss)
  SHA256SUMS.txt                                 (again, now with the setup)
  package-managers/winget/manifests/m/mrmercy82/DBGLExtendedEdition/<version>/*.yaml
                                                 (the manifest for a pull request to microsoft/winget-pkgs)
"""
import argparse, datetime, glob, hashlib, os, re, shutil, subprocess, sys, tempfile, zipfile

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
REPO_URL = 'https://github.com/mrmercy82/dbgl-extended-edition'
PACKAGE_ID = 'mrmercy82.DBGLExtendedEdition'
APP_ID = '{DD5E3EB1-B99A-45C1-B2E7-6DE716B93917}'  # as in dbgl-ee.iss
# the later the stage, the higher the number: alpha 57 = 0.101.57, beta 3 = 0.101.203, rc 1 = 0.101.401, the release 0.101.999
STAGE_BASE = {'alpha': 0, 'beta': 200, 'rc': 400}


def versions(v):
    """'0.101alpha57' -> ('0.101 alpha 57', '0.101.57', 'v0.101-alpha57'); Windows and winget compare numbers only"""
    m = re.fullmatch(r'(\d+\.\d+)(?:(alpha|beta|rc)(\d+))?', v)
    if not m:
        sys.exit('unknown version: ' + v)
    major, stage, n = m.groups()
    if not stage:
        return major, major + '.999', 'v' + major
    return '%s %s %s' % (major, stage, n), '%s.%d' % (major, STAGE_BASE[stage] + int(n)), 'v%s-%s%s' % (major, stage, n)


def sha256(path):
    h = hashlib.sha256()
    with open(path, 'rb') as f:
        for b in iter(lambda: f.read(1 << 20), b''):
            h.update(b)
    return h.hexdigest()


def winget_manifests(shown, num, tag, setup):
    """the three files of a winget manifest (version, installer, defaultLocale), schema 1.28.0"""
    head = 'PackageIdentifier: %s\nPackageVersion: %s\n' % (PACKAGE_ID, num)
    tail = 'ManifestVersion: 1.28.0\n'
    # (winget validate warns without the line that names the schema of each file - first seen at the alpha 57 release)
    schema = lambda kind: '# yaml-language-server: $schema=https://aka.ms/winget-manifest.%s.1.28.0.schema.json\n\n' % kind
    url = '%s/releases/download/%s/%s' % (REPO_URL, tag, os.path.basename(setup))
    return {
        PACKAGE_ID + '.yaml': schema('version') + head + 'DefaultLocale: en-US\nManifestType: version\n' + tail,
        PACKAGE_ID + '.installer.yaml': schema('installer') + head
        + 'InstallerType: inno\nScope: user\nUpgradeBehavior: install\n'
        + 'ReleaseDate: %s\n' % datetime.date.today().isoformat()
        + 'Installers:\n- Architecture: x64\n  InstallerUrl: %s\n  InstallerSha256: %s\n' % (url, sha256(setup).upper())
        + '  ProductCode: \'%s_is1\'\n' % APP_ID
        # exit code 7: the setup did not go on because a game started from DBGL is running (PrepareToInstall, alpha 58)
        + 'ExpectedReturnCodes:\n- InstallerReturnCode: 7\n  ReturnResponse: packageInUse\n'
        + 'ManifestType: installer\n' + tail,
        PACKAGE_ID + '.locale.en-US.yaml': schema('defaultLocale') + head
        + 'PackageLocale: en-US\nPublisher: mrmercy82\nPublisherUrl: https://github.com/mrmercy82\n'
        + 'PublisherSupportUrl: %s/issues\n' % REPO_URL
        + 'PackageName: DBGL Extended Edition\nPackageUrl: %s\n' % REPO_URL
        + 'License: GPL-2.0-or-later\nLicenseUrl: %s/blob/main/src/dist/shared/COPYING\n' % REPO_URL
        + 'ShortDescription: A front end for DOSBox, DOSBox Staging, DOSBox-X and ScummVM (unofficial continuation of DBGL'
        + ' by Ronald Blankendaal)\n'
        + 'Description: |-\n  DBGL Extended Edition %s. Profiles, settings and games are kept in %%LOCALAPPDATA%%\\DBGL\n' % shown
        + '  and stay there when DBGL is uninstalled.\n'
        + 'Tags:\n- dosbox\n- dos\n- emulator\n- frontend\n- launcher\n- retro-gaming\n- scummvm\n'
        + 'ReleaseNotesUrl: %s/releases/tag/%s\n' % (REPO_URL, tag)
        + 'ManifestType: defaultLocale\n' + tail,
    }


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('--iscc', required=True, help='ISCC.exe of Inno Setup 6')
    ap.add_argument('--out', required=True, help='the folder with the packages of mkrelease.py')
    a = ap.parse_args()
    out = os.path.abspath(a.out)
    zips = glob.glob(os.path.join(out, 'DBGL-Extended-Edition-*-windows.zip'))
    if len(zips) != 1:
        sys.exit('expected one DBGL-Extended-Edition-<v>-windows.zip in %s, found %d' % (out, len(zips)))
    v = re.fullmatch(r'DBGL-Extended-Edition-(.+)-windows\.zip', os.path.basename(zips[0])).group(1)
    shown, num, tag = versions(v)
    name = 'DBGL-Extended-Edition-%s-windows-setup' % v

    work = tempfile.mkdtemp(prefix='dbgl-setup-')
    try:
        src = os.path.join(work, 'files')
        with zipfile.ZipFile(zips[0]) as z:
            base = os.path.realpath(src)
            for n in z.namelist():  # nothing may land outside (the zip comes from mkrelease, but still)
                if not os.path.realpath(os.path.join(src, n)).startswith(base + os.sep):
                    sys.exit('unexpected path in the zip: ' + n)
            z.extractall(src)
        for f in ('launch.exe', 'dbgl.jar', 'COPYING', 'jre'):
            if not os.path.exists(os.path.join(src, f)):
                sys.exit('missing in the zip: ' + f)
        iss = os.path.join(REPO, 'src', 'installer', 'dbgl-ee.iss')
        subprocess.run([a.iscc, '/Qp', '/DSrcDir=' + src, '/DOutDir=' + out, '/DOutName=' + name,
                        '/DAppVer=' + shown, '/DVerNum=' + num, iss], check=True)
    finally:
        shutil.rmtree(work, ignore_errors=True)
    setup = os.path.join(out, name + '.exe')
    if not os.path.isfile(setup):
        sys.exit('ISCC wrote no ' + setup)

    with open(os.path.join(out, 'SHA256SUMS.txt'), 'w', newline='\n') as f:
        for n in sorted(os.listdir(out)):
            if n != 'SHA256SUMS.txt' and os.path.isfile(os.path.join(out, n)):
                f.write(sha256(os.path.join(out, n)) + '  ' + n + '\n')
    print(open(os.path.join(out, 'SHA256SUMS.txt')).read())

    d = os.path.join(out, 'package-managers', 'winget', 'manifests', 'm', 'mrmercy82', 'DBGLExtendedEdition', num)
    os.makedirs(d, exist_ok=True)
    for n, text in winget_manifests(shown, num, tag, setup).items():
        with open(os.path.join(d, n), 'w', newline='\n', encoding='utf-8') as f:
            f.write(text)
    print('winget manifest in', d)


if __name__ == '__main__':
    main()
