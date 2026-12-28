#!/usr/bin/env python3
#  Copyright (C) 2026  mrmercy82 (DBGL Extended Edition, written with the help of AI)
#  Part of a modified version of DBGL, Copyright (C) 2006-2025  Ronald Blankendaal
#
#  This program is free software; you can redistribute it and/or modify it under the terms of the GNU General Public License
#  as published by the Free Software Foundation; either version 2 of the License, or (at your option) any later version.
"""
Builds all packages of a release of DBGL Extended Edition from a commit of this repository (Java 21 JDK, git and Python 3):

  python3 tools/mkrelease.py [--jre OpenJDK21U-jre_x64_windows_hotspot_....zip] [--dosbox-svn-mac DOSBoxSVN.app.zip] [--out DIR] [commit]

  dbgl-<v>-update.zip                          launch.exe, lib, docs, plugins, db/dbconf.*, dbgl.jar, update-readme.txt
                                               (the one-click update finds it by this name, together with SHA256SUMS.txt)
  source-dbgl-<v>-update.zip                    update/, source/ (patch against 0.100 beta 17, git archive), README.md,
                                               LIESMICH-README.txt, COPYING.txt
  DBGL-Extended-Edition-<v>-windows.zip        with the Java of --jre in the folder jre (left out without --jre)
  DBGL-Extended-Edition-<v>-windows-without-java.zip, -linux.tar.xz, -macos-x86.tar.gz, -macos-arm.tar.gz   (layout of build.xml)
  DBGL-Extended-Edition-<v>-linux-x86_64.AppImage    Linux, one file with its Java (alpha 57; with --jre-linux and
                                               --appimage-runtime, needs mksquashfs)
  SHA256SUMS.txt

The texts update-readme.txt and LIESMICH-README.txt come from tools/release (@N@ = the number of the alpha).
With --dosbox-svn-mac (alpha 54) the macOS packages also hold DOSBox SVN r4484 by Dominus (universal, signed, notarized), as
DBGL.app/Contents/Resources/DOSBoxSVN.app unchanged, after tools/verify-macos-app.py found it to be exactly the signed app.
--dosbox-svn-source (once per file: the snapshot of r4484, the source of SDL_sound 1.0) puts those archives next to the
packages, as the GPL and LGPL ask for with the program; without them there is no macOS package with DOSBox SVN.
Since alpha 53 (rebuilt then and checked against the update packages of alpha 52).
"""
import argparse, contextlib, glob, gzip, hashlib, io, json, os, re, shutil, subprocess, sys, tarfile, tempfile, time, zipfile

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEXTS = os.path.join(REPO, 'tools', 'release')
EMPTY_DIRS = ['captures', 'db', 'dosroot', 'export', 'profiles']
# alpha 56: the license texts inside the libraries, copied to licenses/<library>/ (as licenses/README.txt says)
LICENSE_ENTRY = re.compile(r'^(about\.html|about_files/[^/]+|META-INF/(?:[^/]+/)?(?:LICENSE|NOTICE)[^/]*)$', re.I)


def add_licenses(tr, prefix, jar):
    name = os.path.basename(jar)[:-4]
    with zipfile.ZipFile(jar) as z:
        for i in z.infolist():
            if not i.is_dir() and LICENSE_ENTRY.match(i.filename):
                rel = i.filename[len('META-INF/'):] if i.filename.upper().startswith('META-INF/') else i.filename
                tr.add(prefix + 'licenses/' + name + '/' + rel, data=z.read(i))
DOCS = {'CHANGELOG-de.txt': 'changelog-de.txt', 'CHANGELOG-en.txt': 'changelog-en.txt', 'NEU-IN-DER-EXTENDED-EDITION.txt': 'whats-new-de.txt',
        'NEW-IN-EXTENDED-EDITION.txt': 'whats-new-en.txt'}
TS = None


def run(*cmd, **kw):
    return subprocess.run(cmd, check=True, **kw)


def git(*a, **kw):
    return subprocess.run(['git', '-C', REPO] + list(a), check=True, capture_output=True, **kw).stdout


def unix(b):
    return b.replace(b'\r\n', b'\n')


class Tree:
    """files of a package: path -> (bytes or source file, mode); kept in order"""

    def __init__(self):
        self.files, self.dirs, self.links = {}, [], {}

    def add(self, path, src=None, data=None, mode=0o644):
        self.files[path] = (data if data is not None else open(src, 'rb').read(), mode)

    def adddir(self, src, prefix, crlf_to_lf=False, skip=()):
        for root, ds, fs in os.walk(src):
            ds.sort()
            rel = os.path.relpath(root, src)
            for f in sorted(fs):
                p = os.path.normpath(os.path.join(prefix, rel, f)).replace(os.sep, '/')
                if any(p.endswith(x) for x in skip):
                    continue
                full = os.path.join(root, f)
                mode = 0o755 if os.access(full, os.X_OK) and not f.endswith(('.jar', '.dll', '.txt', '.conf')) else 0o644
                self.add(p, full, mode=mode)

    def zip(self, path, top=''):
        with zipfile.ZipFile(path, 'w', zipfile.ZIP_DEFLATED, compresslevel=9) as z:
            done = set()
            if top:
                zi = zipfile.ZipInfo(top, TS); zi.external_attr = (0o40755 << 16) | 0x10; z.writestr(zi, b''); done.add(top)
            for p in sorted(set(self.dirs)):
                z.writestr(zipfile.ZipInfo(top + p.rstrip('/') + '/', TS), b'')
            for p, (data, mode) in self.files.items():
                parts = p.split('/')
                for i in range(1, len(parts)):
                    d = top + '/'.join(parts[:i]) + '/'
                    if d not in done and d.rstrip('/') + '/' not in [top + x.rstrip('/') + '/' for x in self.dirs]:
                        zi = zipfile.ZipInfo(d, TS); zi.external_attr = (0o40755 << 16) | 0x10; z.writestr(zi, b''); done.add(d)
                zi = zipfile.ZipInfo(top + p, TS); zi.compress_type = zipfile.ZIP_DEFLATED; zi.external_attr = (0o100000 | mode) << 16
                z.writestr(zi, data, compresslevel=9)

    def tar(self, path, mode, top=''):
        with contextlib.ExitStack() as stack:
            if mode == 'w:gz':  # alpha 55: the gzip header with the time of the commit (tarfile puts in the time of packing), no name
                raw = stack.enter_context(open(path, 'wb'))
                gz = stack.enter_context(gzip.GzipFile(filename='', mode='wb', compresslevel=9, fileobj=raw, mtime=TS_EPOCH))
                t = stack.enter_context(tarfile.open(fileobj=gz, mode='w'))
            else:
                t = stack.enter_context(tarfile.open(path, mode))
            def info(name, typ, m, size=0):
                ti = tarfile.TarInfo(name); ti.type = typ; ti.mode = m; ti.size = size; ti.mtime = TS_EPOCH; ti.uname = ti.gname = ''; return ti
            seen = set()
            def parents(p):
                parts = p.split('/')
                for i in range(1, len(parts)):
                    d = top + '/'.join(parts[:i])
                    if d and d not in seen:
                        t.addfile(info(d, tarfile.DIRTYPE, 0o755)); seen.add(d)
            for d in sorted(self.dirs):
                parents(d + '/x')
            for p, (data, m) in self.files.items():
                parents(p)
                t.addfile(info(top + p, tarfile.REGTYPE, m, len(data)), io.BytesIO(data))
            for p, target in self.links.items():
                parents(p)
                ti = info(top + p, tarfile.SYMTYPE, 0o755); ti.linkname = target; t.addfile(ti)


def compile_tree(T, out):
    """the classes of the tree as ant's target jar has them: all sources for Java 21, Start for Java 8 (it tells an old Java what is needed)"""
    cp = ':'.join(glob.glob(T + '/src/dist/shared/lib/*.jar') + glob.glob(T + '/src/dist/linuxshared/lib/*.jar') + glob.glob(T + '/libtest/*.jar'))
    sources = [os.path.join(r, f) for r, _, fs in os.walk(T + '/src/java') for f in fs if f.endswith('.java')]
    open(out + '.txt', 'w').write('\n'.join(sources))
    env = {k: v for k, v in os.environ.items() if k != 'JAVA_TOOL_OPTIONS'}
    run('javac', '-nowarn', '-encoding', 'UTF-8', '--release', '21', '-d', out, '-cp', cp, '@' + out + '.txt', env=env, stdout=subprocess.DEVNULL)
    run('javac', '-nowarn', '-encoding', 'UTF-8', '--release', '8', '-d', out + '-start', '-cp', out + ':' + cp, T + '/src/java/org/dbgl/gui/Start.java', env=env,
        stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    shutil.copytree(out + '-start', out, dirs_exist_ok=True)
    shutil.copytree(T + '/src/resources', out, dirs_exist_ok=True)


SVN_MAC_README = """DOSBox SVN r4484 for macOS (universal: Intel and Apple Silicon), built, signed and notarized by Dominus (Dominik
Reichardt, Developer ID 5PRK96AWD5) on 4 April 2025. It is here unchanged; DBGL Extended Edition checked its signature when
the package was made (tools/verify-macos-app.py). Thanks to Dominus.

DOSBox is free software under the GNU General Public License, version 2 (Contents/Documents/COPYING in DOSBoxSVN.app).
Its source: https://sourceforge.net/p/dosbox/code-0/4484/tree/dosbox/trunk/ (revision 4484), and as the source-* files with
each release of DBGL Extended Edition that brings it (also the source of SDL_sound, which is under the GNU LGPL). The other
libraries in Contents/Resources/lib_* (SDL, SDL_net, libpng, zlib, Ogg, Vorbis, FLAC) are under their own free licenses.
"""


def dosbox_svn_mac(path):
    """the files of DOSBoxSVN.app (path -> (bytes, mode)), only if it is exactly the app Dominus signed"""
    import importlib.util
    spec = importlib.util.spec_from_file_location('verify_macos_app', os.path.join(REPO, 'tools', 'verify-macos-app.py'))
    v = importlib.util.module_from_spec(spec); spec.loader.exec_module(v)
    work = tempfile.mkdtemp(prefix='dbgl-svnmac-')
    try:
        app = v.app_folder(path, work)
        try:
            notes, found, n = v.verify(app)
        except (v.Bad, OSError, ValueError, KeyError) as e:
            sys.exit('--dosbox-svn-mac: NOT the signed DOSBox SVN r4484: %s' % e)
        for note in notes:
            print('--dosbox-svn-mac:', note)
        print('--dosbox-svn-mac: DOSBox SVN r4484 checked (%s; %d sealed files)' % (', '.join(sorted(found)), n))
        files = {}
        for root, ds, fs in os.walk(app):
            ds.sort()
            for f in sorted(fs):
                full = os.path.join(root, f)
                rel = os.path.relpath(full, app).replace(os.sep, '/')
                files[rel] = (open(full, 'rb').read(), 0o755 if rel == 'Contents/MacOS/dosbox' else 0o644)
        return files
    finally:
        shutil.rmtree(work, ignore_errors=True)


REPO_URL = 'https://github.com/mrmercy82/dbgl-extended-edition'


APPRUN = """#!/bin/sh
# DBGL Extended Edition as an AppImage: its own Java; the data in ~/.local/share/dbgl as with the other Linux package (so
# both can be used in turn); "appimage" tells DBGL that it cannot update itself (the file is read-only).
# A new start of DBGL (e.g. for another appearance) is done here: this script has to stay, as the AppImage is unmounted
# when it ends; DBGL then ends with the code 75.
export SWT_GTK3=0
cd "$(dirname "$(readlink -f "$0")")" || exit 1
while :; do
  ./jre/bin/java -Djdk.util.zip.disableZip64ExtraFieldValidation=true -Djava.library.path=lib -Ddbgl.data.userhome=true \\
    -Ddbgl.packagemanager=appimage -Ddbgl.restart.exitcode=75 -jar dbgl.jar "$@"
  code=$?
  [ "$code" -eq 75 ] || exit "$code"
done
"""
DESKTOP = """[Desktop Entry]
Type=Application
Name=DBGL Extended Edition
GenericName=DOSBox Game Launcher
Comment=Front end for DOSBox, DOSBox Staging, DOSBox-X and ScummVM
Comment[de]=Oberfläche für DOSBox, DOSBox Staging, DOSBox-X und ScummVM
Exec=AppRun
Icon=dbgl-ee
Categories=Game;Emulator;
Terminal=false
"""


def appimage(lin, jre, runtime, icon, out):
    """alpha 57: the Linux package with a Java of its own as one file: the runtime of AppImage (type 2), then the files as a
    squashfs image (zstd). DOSBox is not inside: as an AppImage has no sandbox, DBGL starts the DOSBox of the system as ever"""
    if open(runtime, 'rb').read(4) != b'\x7fELF':
        sys.exit('--appimage-runtime: not a program for Linux: ' + runtime)
    d = W + '/AppDir'
    for p, (data, mode) in lin.files.items():
        os.makedirs(os.path.dirname(d + '/' + p), exist_ok=True)
        with open(d + '/' + p, 'wb') as f:
            f.write(data)
        os.chmod(d + '/' + p, mode)
    for p in lin.dirs:
        os.makedirs(d + '/' + p, exist_ok=True)
    # the native libraries of SWT beside the jar (java.library.path is lib): otherwise SWT unpacks them into ~/.swt and loads
    # them from there, which fails where the home folder allows no programs (noexec, e.g. in a sandbox like firejail)
    with zipfile.ZipFile(d + '/lib/swtlin64.jar') as z:
        natives = [n for n in z.namelist() if re.fullmatch(r'libswt-[^/]+\.so', n)]
        if not natives:
            sys.exit('no native libraries in swtlin64.jar')
        for n in natives:
            with open(d + '/lib/' + n, 'wb') as f:
                f.write(z.read(n))
            os.chmod(d + '/lib/' + n, 0o755)
    with tarfile.open(jre) as t:  # jdk-21.0.x+y-jre/... -> jre/...
        members = []
        for m in t.getmembers():
            if '/' not in m.name:
                continue
            m.name = 'jre/' + m.name.split('/', 1)[1]
            if m.islnk() and '/' in m.linkname:  # a hard link names its target from the top of the archive
                m.linkname = 'jre/' + m.linkname.split('/', 1)[1]
            members.append(m)
        t.extractall(d, members=members, filter='data')
    if not os.access(d + '/jre/bin/java', os.X_OK):
        sys.exit('--jre-linux: no bin/java in ' + jre)
    for p, text, mode in (('AppRun', APPRUN, 0o755), ('dbgl-ee.desktop', DESKTOP, 0o644)):
        with open(d + '/' + p, 'w', newline='\n', encoding='utf-8') as f:
            f.write(text)
        os.chmod(d + '/' + p, mode)
    shutil.copyfile(icon, d + '/dbgl-ee.png'); shutil.copyfile(icon, d + '/.DirIcon')
    sq = W + '/app.squashfs'
    run('mksquashfs', d, sq, '-noappend', '-root-owned', '-no-xattrs', '-comp', 'zstd', '-Xcompression-level', '19', '-b', '1M',
        '-all-time', str(TS_EPOCH), '-mkfs-time', str(TS_EPOCH), '-quiet', '-no-progress')
    with open(out, 'wb') as f:
        for part in (runtime, sq):
            with open(part, 'rb') as g:
                shutil.copyfileobj(g, f)
    os.chmod(out, 0o755)


def scoop_manifest(v, win_zip):
    """alpha 57: the manifest for the Scoop bucket (bucket/dbgl-ee.json): the -windows.zip with its Java; launch.l4j.ini
    tells launch.exe to keep the data in %LOCALAPPDATA%\\DBGL (so that it survives updates) and that Scoop updates DBGL"""
    tag = 'v' + re.sub(r'(\d)(alpha|beta|rc)', r'\1-\2', v)
    return {
        'version': tag[1:],
        'description': 'DBGL Extended Edition: a front end for DOSBox, DOSBox Staging, DOSBox-X and ScummVM '
                       '(unofficial continuation of DBGL by Ronald Blankendaal)',
        'homepage': REPO_URL,
        'license': 'GPL-2.0-or-later',
        'notes': ['Profiles, settings and games are kept in %LOCALAPPDATA%\\DBGL, not in the folder of Scoop.',
                  'Update with: scoop update dbgl-ee'],
        'architecture': {'64bit': {
            'url': '%s/releases/download/%s/%s' % (REPO_URL, tag, os.path.basename(win_zip)),
            'hash': hashlib.sha256(open(win_zip, 'rb').read()).hexdigest()}},
        'pre_install': 'Set-Content -Path "$dir\\launch.l4j.ini" -Value \'-Ddbgl.data.localappdata=true\', '
                       '\'-Ddbgl.packagemanager=scoop\' -Encoding Ascii',
        'shortcuts': [['launch.exe', 'DBGL Extended Edition']],
        # the newest release whose tag is a version (not e.g. "build-inputs"), pre-releases too (the alphas are)
        'checkver': {'url': 'https://api.github.com/repos/mrmercy82/dbgl-extended-edition/releases',
                     'regex': r'"tag_name":\s*"v(?<version>(?<major>[\d.]+)-(?<pre>[a-z]+\d+))"'},
        'autoupdate': {'architecture': {'64bit': {
            'url': REPO_URL + '/releases/download/v$version/DBGL-Extended-Edition-$matchMajor$matchPre-windows.zip'}},
            'hash': {'url': '$baseurl/SHA256SUMS.txt'}},
    }


def main():
    global TS, TS_EPOCH, W, OUT
    ap = argparse.ArgumentParser(description='all packages of a release of DBGL Extended Edition')
    ap.add_argument('commit', nargs='?', default='HEAD')
    ap.add_argument('--jre', help='the Java 21 JRE for Windows as Eclipse Temurin publishes it (zip); without it there is no -windows.zip')
    ap.add_argument('--jre-linux', help='the Java 21 JRE for Linux x64 as Eclipse Temurin publishes it (tar.gz), for the AppImage')
    ap.add_argument('--appimage-runtime', help='runtime-x86_64 of github.com/AppImage/type2-runtime; with --jre-linux: the AppImage')
    ap.add_argument('--dosbox-svn-mac', help='DOSBoxSVN.app (folder or ZIP) for the macOS packages; checked against its signature first')
    ap.add_argument('--dosbox-svn-source', action='append', default=[], help='source archive published with DOSBox SVN (r4484 snapshot, SDL_sound 1.0); once per file')
    ap.add_argument('--test-version', metavar='MINOR', help='for tests only, never for a release: build as this version '
                    '(e.g. 101alpha55), to try how an older DBGL finds and takes an update')
    ap.add_argument('--out', default=os.path.join(REPO, 'dist-release'), help='folder for the packages (emptied first)')
    a = ap.parse_args()
    svn_mac, svn_sources = None, list(a.dosbox_svn_source)
    if a.dosbox_svn_mac:
        if not a.dosbox_svn_source:
            sys.exit('--dosbox-svn-mac needs --dosbox-svn-source: DOSBox (GPL) and SDL_sound (LGPL) go out only with their source')
        svn_mac = dosbox_svn_mac(a.dosbox_svn_mac)  # before anything is built: a wrong file stops it at once
        for src in a.dosbox_svn_source:
            if not zipfile.is_zipfile(src) and not tarfile.is_tarfile(src):
                sys.exit('--dosbox-svn-source: not an archive: ' + src)
    W, OUT = tempfile.mkdtemp(prefix='dbgl-release-'), os.path.abspath(a.out)
    shutil.rmtree(OUT, ignore_errors=True); os.makedirs(W + '/tree'); os.makedirs(OUT)
    commit = git('rev-parse', a.commit).decode().strip()
    base = git('rev-list', '--max-parents=0', commit).decode().split()[-1]  # the first commit: DBGL 0.100 beta 17 as published
    TS_EPOCH = int(git('show', '-s', '--format=%ct', commit).decode())
    TS = time.localtime(TS_EPOCH)[:6]
    arch = W + '/src.zip'
    with open(arch, 'wb') as f:
        f.write(git('archive', '--format=zip', commit))
    with zipfile.ZipFile(arch) as z:
        z.extractall(W + '/tree')
    T = W + '/tree'
    if a.test_version:  # alpha 57: packages that say they are an older version (their names say so too), to test updating
        if not re.fullmatch(r'\d+(?:(?:alpha|beta|rc)\d+)?', a.test_version):
            sys.exit('--test-version: expected e.g. 101alpha55')
        vp = T + '/src/resources/version.properties'
        text, n = re.subn(r'(?m)^minorversion=.*$', 'minorversion=' + a.test_version, open(vp).read())
        if n != 1:
            sys.exit('no minorversion in version.properties')
        with open(vp, 'w', newline='') as f:
            f.write(text)
        with open(OUT + '/TEST-BUILD-NOT-A-RELEASE.txt', 'w') as f:
            f.write('These packages were built from %s but say they are version %s, to test updating. Never publish them.\n'
                    % (commit, a.test_version))
    props = dict(l.split('=', 1) for l in open(T + '/src/resources/version.properties').read().split('\n') if '=' in l)
    v = props['majorversion'].strip() + '.' + props['minorversion'].strip()          # 0.101alpha53
    vf = v.replace('.', '')                                                             # 0101alpha53
    num = props['minorversion'].strip().split('alpha')[1]
    print('version', v, 'commit', commit[:7])

    # 1. dbgl.jar as ant would make it (resources, compacted i18n, the manifest of alpha 52)
    c = W + '/classes'
    compile_tree(T, c)
    libs = sorted(os.listdir(T + '/src/dist/shared/lib'))
    cp = ':'.join([c] + [T + '/src/dist/shared/lib/' + l for l in libs])
    jc = W + '/jarc'; shutil.copytree(c, jc)
    for d in ('org/dbgl/test', 'org/dbgl/preprocess', 'org/dbgl/app'):
        shutil.rmtree(jc + '/' + d, ignore_errors=True)
    run('java', '-cp', cp, 'org.dbgl.preprocess.CompactResourceBundles', jc + '/i18n', stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    manifest = ('Main-Class: org.dbgl.gui.Start\nEnable-Native-Access: ALL-UNNAMED\nClass-Path: ' + ' '.join(['lib/' + l for l in libs]
                + ['lib/swtwin64.jar', 'lib/swtlin64.jar', 'lib/swtmac64.jar', 'lib/swtmac64.jar', './']) + '\n'
                + 'Created-By: DBGL Extended Edition (tools/mkrelease.py)\n')  # alpha 55: not the vendor of the JDK that packed it
    open(W + '/m.txt', 'w').write(manifest)
    jar = W + '/dbgl.jar'
    # alpha 55: the same jar wherever it is built (the workflow "Release packages" and by hand): every entry with the time of the
    # commit, not of packing (jar sorts the entries itself and keeps those of the folders)
    run('jar', '-J-Duser.timezone=UTC', '--create', '--file', jar, '--manifest', W + '/m.txt',
        '--date', time.strftime('%Y-%m-%dT%H:%M:%SZ', time.gmtime(TS_EPOCH)), '-C', jc, '.')
    jarbytes = open(jar, 'rb').read()

    docs = {('docs/' + n): open(T + '/' + o, 'rb').read() for o, n in DOCS.items()}

    # 2. update zip
    up = Tree()
    up.add('launch.exe', T + '/src/dist/winshared/launch.exe')
    up.dirs.append('lib')
    for l in libs:
        up.add('lib/' + l, T + '/src/dist/shared/lib/' + l)
    up.add('lib/swtwin64.jar', T + '/src/dist/winshared/lib/swtwin64.jar')
    up.add('lib/swtlin64.jar', T + '/src/dist/linuxshared/lib/swtlin64.jar')
    for p in sorted(docs):
        up.add(p, data=docs[p])
    up.add('plugins/version.properties', T + '/src/resources/version.properties')
    for f in sorted(os.listdir(T + '/src/resources/i18n')):
        up.add('plugins/i18n/' + f, T + '/src/resources/i18n/' + f)
    for f in ('dbconf.data', 'dbconf.properties', 'dbconf.script'):
        up.add('db/' + f, T + '/src/dist/shared/db/' + f)
    up.add('dbgl.jar', data=jarbytes)
    readme = open(TEXTS + '/update-readme.txt').read().replace('@N@', num).encode()
    up.add('update-readme.txt', data=readme)
    upd = OUT + '/dbgl-%s-update.zip' % v
    up.zip(upd)

    # 3. update-source zip
    top = 'source-dbgl-%s-update/' % v
    so = Tree()
    so.add('source/dbgl-0100beta17-to-%s.patch' % vf, data=git('diff', '--binary', base, commit))
    so.add('source/src%s.zip' % vf, data=open(arch, 'rb').read())
    so.add('README.md', T + '/README.md')
    for p, (d, m) in up.files.items():
        so.files['update/' + p] = (d, m)
    so.dirs += ['update/lib']
    so.add('update/COPYING.txt', T + '/src/dist/shared/COPYING')
    so.add('LIESMICH-README.txt', data=open(TEXTS + '/LIESMICH-README.txt').read().replace('@N@', num).encode())
    so.add('COPYING.txt', T + '/src/dist/shared/COPYING')
    so.zip(OUT + '/source-dbgl-%s-update.zip' % v, top)

    name = 'DBGL-Extended-Edition-%s' % v

    def shared(tr, prefix='', lf=False):
        tr.adddir(T + '/src/dist/shared', prefix)
        if lf:
            for p in list(tr.files):
                if p.startswith(prefix + 'templates/') or p.startswith(prefix + 'xsl/') or p == prefix + 'COPYING':
                    d, m = tr.files[p]; tr.files[p] = (unix(d), m)
        tr.add(prefix + 'dbgl.jar', data=jarbytes)
        for l in libs:
            add_licenses(tr, prefix, T + '/src/dist/shared/lib/' + l)
        for p in sorted(docs):
            tr.add(prefix + p, data=docs[p])
        for d in EMPTY_DIRS:
            if not any(x.startswith(prefix + d + '/') for x in tr.files):
                tr.dirs.append(prefix + d)

    # 4. Windows, with and without Java
    win = Tree(); shared(win); win.adddir(T + '/src/dist/winshared', '')
    add_licenses(win, '', T + '/src/dist/winshared/lib/swtwin64.jar')
    win.zip(OUT + '/%s-windows-without-java.zip' % name)
    if not a.jre:
        print('no --jre: no %s-windows.zip' % name)
    else:
      with zipfile.ZipFile(a.jre) as z:
        for i in z.infolist():
            if i.is_dir():
                continue
            rel = i.filename.split('/', 1)[1]  # jdk-21.0.x+y-jre/... -> jre/...
            win.add('jre/' + rel, data=z.read(i))
      win.zip(OUT + '/%s-windows.zip' % name)

    # 5. Linux
    lin = Tree(); shared(lin, lf=True); lin.adddir(T + '/src/dist/linuxshared', '')
    add_licenses(lin, '', T + '/src/dist/linuxshared/lib/swtlin64.jar')
    d, m = lin.files['dbgl']; lin.files['dbgl'] = (unix(d), 0o755)
    lin.tar(OUT + '/%s-linux.tar.xz' % name, 'w:xz')
    if bool(a.jre_linux) != bool(a.appimage_runtime):
        sys.exit('the AppImage needs both --jre-linux and --appimage-runtime')
    if a.jre_linux:
        appimage(lin, a.jre_linux, a.appimage_runtime, T + '/src/resources/img/ico/256.png', OUT + '/%s-linux-x86_64.AppImage' % name)

    # 6. macOS
    for a in ('x86', 'arm'):
        mac = Tree(); mo = 'DBGL.app/Contents/MacOS/'
        mac.adddir(T + '/src/dist/macshared', '')
        mac.adddir(T + '/src/dist/mac_' + a, '')
        shared(mac, mo, lf=True)
        add_licenses(mac, mo, T + '/src/dist/mac_' + a + '/' + mo + 'lib/swtmac64.jar')
        d, m = mac.files[mo + 'dbgl']; mac.files[mo + 'dbgl'] = (unix(d), 0o755)
        p = 'DBGL.app/Contents/Resources/DOSBox.app/Contents/MacOS/DOSBox'; d, m = mac.files[p]; mac.files[p] = (d, 0o755)
        d, m = mac.files['DBGL.app/Contents/Info.plist']; mac.files['DBGL.app/Contents/Info.plist'] = (d.replace(b'@@version@@', v.encode()), m)
        mac.links[mo + 'DOSBox-0.74-3'] = '../Resources/DOSBox.app/Contents/MacOS'
        if svn_mac:
            for rel, (data, m) in svn_mac.items():
                mac.files['DBGL.app/Contents/Resources/DOSBoxSVN.app/' + rel] = (data, m)
            mac.add('DBGL.app/Contents/Resources/DOSBoxSVN-README.txt', data=SVN_MAC_README.encode())
            mac.links[mo + 'DOSBox-SVN'] = '../Resources/DOSBoxSVN.app/Contents/MacOS'
        mac.tar(OUT + '/%s-macos-%s.tar.gz' % (name, a), 'w:gz', 'dbgl%s/' % vf)

    # the source of what the macOS packages bring of others (DOSBox SVN, SDL_sound), next to them
    if svn_mac:
        for src in svn_sources:
            shutil.copyfile(src, OUT + '/source-' + os.path.basename(src).lower())
    # alpha 59: that of the drivers for DOS in dbgl.jar (all GPL) by itself too; it is also in the source of DBGL
    for folder, versioned in (('ctmouse', 'ctmouse-2.1b4'), ('xcdrom', 'xcdrom-2.2'), ('devload', 'devload-3.25')):
        if os.path.isdir(T + '/src/' + folder):
            with open(OUT + '/source-%s.zip' % versioned, 'wb') as f:
                f.write(git('archive', '--format=zip', '--prefix=%s/' % versioned, commit + ':src/' + folder))

    # 7. sums
    with open(OUT + '/SHA256SUMS.txt', 'w') as f:
        for n in sorted(os.listdir(OUT)):
            if n != 'SHA256SUMS.txt' and os.path.isfile(OUT + '/' + n):
                f.write(hashlib.sha256(open(OUT + '/' + n, 'rb').read()).hexdigest() + '  ' + n + '\n')
    print(open(OUT + '/SHA256SUMS.txt').read())
    # 8. alpha 57: for the package managers (not to be uploaded with the release): the manifest of the Scoop bucket
    win_zip = OUT + '/%s-windows.zip' % name
    if os.path.isfile(win_zip):
        os.makedirs(OUT + '/package-managers/scoop')
        with open(OUT + '/package-managers/scoop/dbgl-ee.json', 'w', newline='\n') as f:
            json.dump(scoop_manifest(v, win_zip), f, indent=4, ensure_ascii=False)
            f.write('\n')
    shutil.rmtree(W, ignore_errors=True)


if __name__ == '__main__':
    main()
