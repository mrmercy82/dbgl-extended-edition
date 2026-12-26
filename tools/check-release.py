#!/usr/bin/env python3
"""
alpha 59: whether the checked out state may be built as the release its tag names - run by the workflow "Release packages"
before anything is built (a tag set on the commit before the release commit would have given packages of the version before).

  python3 tools/check-release.py v0.101-alpha58     the tag (another ref, a branch or a commit, is no release: only told)

Checked: the version in src/resources/version.properties, the section of the version in all changelogs (first, with a date,
the copies in the program equal), the section in the two overviews of what is new. Ends with 1 if something does not fit.
"""
import os
import re
import sys

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def read(name):
    with open(os.path.join(REPO, name), encoding='utf-8') as f:
        return f.read().replace('\r\n', '\n')


def problems(tag):
    m = re.fullmatch(r'v(\d+)\.(\d+)(?:-(alpha|beta|rc)(\d+))?', tag)
    major, minor, stage, n = m.groups()
    shown = '%s.%s' % (major, minor) + (' %s %s' % (stage, n) if stage else '')
    result = []
    props = dict(l.split('=', 1) for l in read('src/resources/version.properties').splitlines() if '=' in l)
    have = props.get('majorversion', '').strip() + '.' + props.get('minorversion', '').strip()
    want = '%s.%s%s' % (major, minor, stage + n if stage else '')
    if have != want:
        result.append('the tag %s is for %s, but version.properties says %s: is the tag on the release commit?' % (tag, want, have))
    for lang in ('de', 'en'):
        top, inside = read('CHANGELOG-%s.txt' % lang), read('src/resources/doc/changelog_%s.txt' % lang)
        if top != inside:
            result.append('CHANGELOG-%s.txt and src/resources/doc/changelog_%s.txt differ' % (lang, lang))
        first = re.search(r'^\d+\.\d+ (?:alpha|beta|rc) \d+.*$|^\d+\.\d+ \(.*$', top, re.M)
        if not first or not re.fullmatch(re.escape(shown) + r' \(\d{4}-\d\d-\d\d\)', first.group(0)):
            result.append('CHANGELOG-%s.txt: the first section is "%s", expected "%s (date)"' % (lang, first.group(0) if first else '-', shown))
    for name in ('NEU-IN-DER-EXTENDED-EDITION.txt', 'NEW-IN-EXTENDED-EDITION.txt'):
        if (shown.upper() + '\n') not in read(name):
            result.append('%s has no section for %s' % (name, shown.upper()))
    return result


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    tag = sys.argv[1].removeprefix('refs/tags/')
    if not re.fullmatch(r'v\d+\.\d+(-(alpha|beta|rc)\d+)?', tag):
        print('%s is no tag of a version: packages for tests, not for a release' % tag)
        return
    found = problems(tag)
    for p in found:
        print('::error::' + p if os.environ.get('GITHUB_ACTIONS') else 'WRONG  ' + p)
    if found:
        sys.exit(1)
    print('%s: version, changelogs and overviews fit' % tag)
    if any(l.startswith('ssh-') for l in read('src/resources/release-keys.txt').splitlines()):
        print(('::notice::' if os.environ.get('GITHUB_ACTIONS') else '') + 'this release needs a signature: sh tools/sign-release.sh <folder with the packages>, '
              'then attach SHA256SUMS.txt.sig - without it the one-click update refuses it')


if __name__ == '__main__':
    main()
