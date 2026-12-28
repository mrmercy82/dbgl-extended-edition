#!/usr/bin/env python3
#  Copyright (C) 2026  mrmercy82 (DBGL Extended Edition, written with the help of AI)
#  Part of a modified version of DBGL, Copyright (C) 2006-2025  Ronald Blankendaal
#
#  This program is free software; you can redistribute it and/or modify it under the terms of the GNU General Public License
#  as published by the Free Software Foundation; either version 2 of the License, or (at your option) any later version.
"""
The full check of a commit of this repository, to be run before a state is handed on (Java 21 JDK, git and Python 3;
on Linux without a screen also xvfb-run):

  python3 tools/battery.py [commit]            (the commit: HEAD if none is given)

  1 a clean copy of the commit - what is checked is what was committed, not the working tree
  2 the build, as build.xml does it: all sources for Java 21, the class that starts DBGL for Java 8
  3 the unit tests without the internet, twice: the second time with the old character set of the system
    and the checks that need all of DBGL (org.dbgl.test.WindowTests, in an empty folder): the export for a USB stick from
    the profile to the ZIP file, and windows opened and read (deleting profiles, Windows 3.x/9x, the menus); and
    org.dbgl.test.DataTests: undoing a change of several profiles, profiles exported to a package and imported again
  4 the rules for the texts: the change logs and "what is new" equal to their copies in the program, line ends, the
    length of the lines of the section in work, the texts of all languages (keys, placeholders, apostrophes)
  5 all packages of a release that need no outside files, with tools/mkrelease.py as the build on GitHub uses it
  6 DBGL started once from the update package of step 5, in an empty folder: it has to run without reporting an error

Prints "== result: ok" at the end, or "== result: FAILED" with what failed, and leaves with 0 or 1. The packages of step 5
are test builds: they are deleted again and are not to be uploaded anywhere.
"""
import glob, io, os, re, shutil, subprocess, sys, tarfile, tempfile

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
# four sources that have had Unix line ends since before this check existed
LF_KNOWN = {'UnlinkedGames.java', 'Win3InstallDialog.java', 'WinSubclass.java', 'TableTips.java'}
ENV = {k: v for k, v in os.environ.items() if k not in ('JAVA_TOOL_OPTIONS', '_JAVA_OPTIONS')}
failed = []


def say(text):
    print('== ' + text, flush=True)


def fail(step, lines=()):
    failed.append(step)
    say('  FAILED')
    for line in list(lines)[:25]:
        print('   ' + line.rstrip()[:300], flush=True)


def git(*a):
    return subprocess.run(['git', '-C', REPO] + list(a), check=True, capture_output=True).stdout


def libs(tree):
    sep = ';' if os.name == 'nt' else ':'
    system = 'winshared' if os.name == 'nt' else 'linuxshared'
    jars = sorted(glob.glob(tree + '/src/dist/shared/lib/*.jar') + glob.glob(tree + '/src/dist/' + system + '/lib/*.jar') + glob.glob(tree + '/libtest/*.jar'))
    return sep, sep.join(jars)


def build(tree, out):
    sep, cp = libs(tree)
    sources = [os.path.join(r, f) for r, _, fs in os.walk(tree + '/src/java') for f in fs if f.endswith('.java')]
    with open(out + '.txt', 'w', encoding='utf-8') as f:
        f.write('\n'.join('"' + s.replace('\\', '/') + '"' for s in sources))
    r = subprocess.run(['javac', '-nowarn', '-encoding', 'UTF-8', '--release', '21', '-d', out, '-cp', cp, '@' + out + '.txt'], env=ENV, capture_output=True, text=True)
    if r.returncode:
        return [l for l in (r.stdout + r.stderr).splitlines() if not l.startswith('Note:')]
    r = subprocess.run(['javac', '-nowarn', '-encoding', 'UTF-8', '--release', '8', '-d', out, tree + '/src/java/org/dbgl/gui/Start.java'], env=ENV, capture_output=True, text=True)
    if r.returncode:
        return (r.stdout + r.stderr).splitlines()
    shutil.copytree(tree + '/src/resources', out, dirs_exist_ok=True)
    for r_, _, fs in os.walk(tree + '/src/java'):
        if os.sep + 'test' + os.sep + 'data' in r_ + os.sep:
            continue
        for f in fs:
            if not f.endswith('.java'):
                to = os.path.join(out, os.path.relpath(r_, tree + '/src/java'))
                os.makedirs(to, exist_ok=True)
                shutil.copy2(os.path.join(r_, f), to)
    return []


def screen():
    """a screen for what opens windows: xvfb-run where there is none"""
    return ['xvfb-run', '-a', '-s', '-screen 0 1280x1024x24'] if os.name != 'nt' and not os.environ.get('DISPLAY') and shutil.which('xvfb-run') else []


def tests(tree, out, work, old_charset):
    sep, cp = libs(tree)
    cmd = screen() + ['java'] + (['-Dfile.encoding=COMPAT'] if old_charset else []) + ['-Ddbgl.testdata=' + tree + '/src/java/org/dbgl/test/data',
        '-Ddbgl.officialconf=' + tree + '/src/dist/winshared/DOSBox-0.74-3/dosbox.conf', '-cp', out + sep + cp, 'org.junit.runner.JUnitCore', 'org.dbgl.test.OfflineTests']
    os.makedirs(work, exist_ok=True)
    r = subprocess.run(cmd, env=ENV, cwd=work, capture_output=True, text=True, errors='replace', timeout=1800)
    lines = (r.stdout + r.stderr).splitlines()
    result = [l for l in lines if l.startswith('OK (') or l.startswith('Tests run:')]
    return (result[-1] if result else 'no result'), ([] if any(l.startswith('OK (') for l in lines) else [l for l in lines if re.match(r'\d+\) ', l)] or lines[-10:])


def windows(tree, out, work, name='WindowTests', mark='WINDOW TESTS'):
    """the checks that need all of DBGL: WindowTests (the export for a stick, windows opened and read), DataTests (undoing,
    exporting and importing profiles)"""
    sep, cp = libs(tree)
    here = os.path.join(work, 'DBGL')
    os.makedirs(here, exist_ok=True)
    cmd = screen() + ['java', '-Duser.home=' + os.path.join(work, 'home'), '-cp', out + sep + cp, 'org.dbgl.test.' + name]
    try:
        r = subprocess.run(cmd, env=ENV, cwd=here, capture_output=True, text=True, errors='replace', timeout=420)
    except subprocess.TimeoutExpired:
        return 'no end after 7 minutes', [name + ' did not end']
    lines = (r.stdout + r.stderr).splitlines()
    result = [l for l in lines if l.startswith(mark)]
    wrong = [l.strip() for l in lines if l.startswith('  WRONG')]
    ok = r.returncode == 0 and any(l.startswith(mark + ' OK') for l in lines)
    return (result[-1] if result else 'no result'), ([] if ok else wrong or lines[-10:])


def texts(tree):
    bad = []

    def rd(p):
        with open(os.path.join(tree, p), 'rb') as f:
            return f.read()

    for a, b in (('CHANGELOG-de.txt', 'src/resources/doc/changelog_de.txt'), ('CHANGELOG-en.txt', 'src/resources/doc/changelog_en.txt'),
            ('NEU-IN-DER-EXTENDED-EDITION.txt', 'src/resources/doc/whatsnew_de.txt'), ('NEW-IN-EXTENDED-EDITION.txt', 'src/resources/doc/whatsnew_en.txt')):
        if rd(a) != rd(b):
            bad.append('differ: %s / %s' % (a, b))
    for f in ('CHANGELOG-de.txt', 'CHANGELOG-en.txt'):
        t = rd(f).decode('utf-8')
        if re.search(r'(?<!\r)\n', t):
            bad.append('not CRLF throughout: ' + f)
        # only the section of the version in work, below the head of the file: older sections have a few long links
        lines = t.split('\r\n')
        heads = [i for i, l in enumerate(lines) if re.match(r'0\.101 alpha \d+', l)]
        for n, l in enumerate(lines[:heads[1] if len(heads) > 1 else len(lines)], 1):
            if n > 8 and len(l) > 80:
                bad.append('%s line %d longer than 80' % (f, n))
    for f in glob.glob(tree + '/src/resources/doc/*guide_*.txt') + glob.glob(tree + '/src/resources/doc/help_*.txt'):
        if re.search(rb'(?<!\r)\n', open(f, 'rb').read()):
            bad.append('not CRLF: ' + os.path.relpath(f, tree))
    sources = 0
    for r, _, fs in os.walk(tree + '/src/java'):
        for f in fs:
            if f.endswith('.java'):
                sources += 1
                if f not in LF_KNOWN and re.search(rb'(?<!\r)\n', open(os.path.join(r, f), 'rb').read()):
                    bad.append('not CRLF: ' + os.path.relpath(os.path.join(r, f), tree))

    def props(p):
        name, keys = os.path.basename(p), {}
        t = open(p, 'rb').read().decode('utf-8')
        if re.search(r'(?<!\r)\n', t):
            bad.append('not CRLF: ' + name)
        for l in t.split('\r\n'):
            if not l.strip() or l.lstrip().startswith(('#', '!')):
                continue
            m = re.match(r'\s*([^=:\s]+)\s*[=:]\s?(.*)$', l)
            if not m:
                bad.append('%s: no key in line %r' % (name, l[:50]))
            elif m.group(1) in keys:
                bad.append('%s: key twice: %s' % (name, m.group(1)))
            else:
                keys[m.group(1)] = m.group(2)
        return keys

    def apostrophe(v):
        return re.search(r'\{\d', v) and "'" in v.replace("''", '')

    d = tree + '/src/resources/i18n'
    en = props(d + '/MessagesBundle.properties')
    for key, v in en.items():
        if apostrophe(v):
            bad.append('English: ASCII apostrophe in a text with {n}: ' + key)
    for p in sorted(glob.glob(d + '/MessagesBundle_*.properties')):
        if not os.path.getsize(p):
            continue
        name, k = os.path.basename(p), props(p)
        for key, v in k.items():
            if key not in en:
                bad.append('%s: key not in the English texts: %s' % (name, key))
            elif re.search(r'\{\d', v):
                if apostrophe(v):
                    bad.append('%s: ASCII apostrophe in a text with {n}: %s' % (name, key))
                if set(re.findall(r'\{(\d)', v)) != set(re.findall(r'\{(\d)', en[key])):
                    bad.append('%s: other {n} than English: %s' % (name, key))
        if name == 'MessagesBundle_de.properties':
            bad.extend('%s: key missing: %s' % (name, key) for key in en if key not in k)
    return '%d sources, %d English keys, %d problems' % (sources, len(en), len(bad)), bad


def version(tree):
    m = re.search(r'minorversion=(\w+)', open(tree + '/src/resources/version.properties', encoding='latin-1').read())
    return m.group(1) if m else '101alpha0'


def start(update, tree, work):
    import zipfile
    os.makedirs(work, exist_ok=True)
    zipfile.ZipFile(update).extractall(work)
    system = 'winshared' if os.name == 'nt' else 'linuxshared'
    for j in glob.glob(tree + '/src/dist/shared/lib/*.jar') + glob.glob(tree + '/src/dist/' + system + '/lib/*.jar'):
        if not os.path.exists(os.path.join(work, 'lib', os.path.basename(j))):
            shutil.copy2(j, os.path.join(work, 'lib'))
    try:
        r = subprocess.run(screen() + ['java', '-Duser.home=' + os.path.join(work, 'home'), '-jar', 'dbgl.jar'], env=ENV, cwd=work, capture_output=True, text=True, errors='replace', timeout=40)
        return ['DBGL ended by itself with %d' % r.returncode] + (r.stdout + r.stderr).splitlines()[:15]
    except subprocess.TimeoutExpired as e:  # the good case: it ran until it was stopped
        out = ((e.stdout or b'') + (e.stderr or b''))
        lines = (out.decode('utf-8', 'replace') if isinstance(out, bytes) else out).splitlines()
        if not any(l.startswith('Launching DBGL') for l in lines):
            return ['DBGL did not report its start'] + lines[:15]
        return [l for l in lines if re.search(r'exception|error:', l, re.I)]


def main():
    commit = sys.argv[1] if len(sys.argv) > 1 else 'HEAD'
    if commit == 'HEAD' and git('status', '--short').strip():
        say('the working tree has changes that are not committed: they are not part of this check')
    say('commit ' + git('log', '--oneline', '-1', commit).decode('utf-8', 'replace').strip())
    with tempfile.TemporaryDirectory(prefix='dbgl-battery-') as t:
        tree, out = t + '/src', t + '/classes'
        tarfile.open(fileobj=io.BytesIO(git('archive', commit))).extractall(tree)
        say('1 build')
        errors = build(tree, out)
        if errors:
            fail('build', errors)
        else:
            say('  ok')
            say('2 tests')
            for old in (False, True):
                result, problems = tests(tree, out, t + ('/run2' if old else '/run1'), old)
                say('  ' + ('old character set: ' if old else '') + result)
                if problems:
                    fail('tests' + (' (old character set)' if old else ''), problems)
        if not errors:
            say('2b windows and stick')
            result, problems = windows(tree, out, t + '/windows')
            say('  ' + result)
            if problems:
                fail('windows', problems)
            result, problems = windows(tree, out, t + '/data', 'DataTests', 'DATA TESTS')
            say('  ' + result)
            if problems:
                fail('data', problems)
        say('3 texts')
        result, problems = texts(tree)
        say('  ' + result)
        if problems:
            fail('texts', problems)
        say('4 packages')
        r = subprocess.run([sys.executable, os.path.join(REPO, 'tools', 'mkrelease.py'), '--test-version', version(tree), '--out', t + '/rel', commit], env=ENV, cwd=REPO, capture_output=True, text=True,
            errors='replace')
        update = glob.glob(t + '/rel/dbgl-*-update.zip')
        if r.returncode or not update:
            fail('packages', (r.stdout + r.stderr).splitlines()[-15:])
        else:
            for f in sorted(os.listdir(t + '/rel')):
                say('  ' + f)
            say('5 start')
            problems = start(update[0], tree, t + '/start')
            if problems:
                fail('start', problems)
            else:
                say('  ok (ran until stopped, nothing reported)')
    say('result: ' + ('FAILED (' + ', '.join(failed) + ')' if failed else 'ok'))
    return 1 if failed else 0


if __name__ == '__main__':
    sys.exit(main())
