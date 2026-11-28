#!/usr/bin/env python3
"""Checks community/known-games.json (or the files given) before it is published: run by the GitHub workflow
"Community list" on every change of it, and by hand before a commit.

Usage: python3 -I tools/check-known-games.py [file.json ...]

Fails (exit code 1) on: not JSON or another format than 1; a game without a title, without a start program, without any of
developer, publisher, year; a file name with a path or a drive in it; an MD5 that is not 32 small hex digits; more than 10
files; texts longer than 1000 characters; the same start program (name in any case + MD5) twice; a year that is not 4 digits.
Notes only (exit code 0): a title with something in brackets at its end that looks like a note of one's own."""
import json, os, re, sys

LIST = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'community', 'known-games.json')
MD5 = re.compile(r'[0-9a-f]{32}')
NOTE = re.compile(r'\((?:[^()]*\b(?:mit|with|Strg|Ctrl|Alt|CD-Wechsel|disc swap|patch|gepatcht|cracked|crack)\b[^()]*)\)\s*$', re.I)


def check(path):
    errors, notes = [], []
    try:
        with open(path, encoding='utf-8') as f:
            root = json.load(f)
    except (OSError, ValueError) as e:
        return ['not readable as JSON: %s' % e], notes
    if not isinstance(root, dict) or root.get('format') != 1 or not isinstance(root.get('games'), list):
        return ['not format 1 with a list "games"'], notes
    seen = {}
    for i, g in enumerate(root['games']):
        where = 'game %d' % (i + 1)
        if not isinstance(g, dict):
            errors.append(where + ': not an object')
            continue
        title = g.get('title')
        if not isinstance(title, str) or not title.strip():
            errors.append(where + ': no title')
            continue
        where = '%s (%s)' % (where, title)
        for k in ('title', 'developer', 'publisher', 'year', 'genre'):
            v = g.get(k)
            if v is not None and (not isinstance(v, str) or len(v) > 1000):
                errors.append('%s: %s is not a text of at most 1000 characters' % (where, k))
        if not any(isinstance(g.get(k), str) and g.get(k).strip() for k in ('developer', 'publisher', 'year')):
            errors.append(where + ': none of developer, publisher, year')
        year = g.get('year')
        if isinstance(year, str) and year.strip() and not re.fullmatch(r'\d{4}', year.strip()):
            errors.append('%s: year "%s" is not 4 digits' % (where, year))
        if NOTE.search(title):
            notes.append('%s: the brackets at the end look like a note of one\'s own' % where)
        files = g.get('files')
        if not isinstance(files, list) or not files:
            errors.append(where + ': no files')
            continue
        if len(files) > 10:
            errors.append(where + ': more than 10 files')
        main = None
        for kf in files:
            if not isinstance(kf, dict):
                errors.append(where + ': a file is not an object')
                continue
            name, md5 = kf.get('name'), kf.get('md5')
            if not isinstance(name, str) or not name.strip() or len(name) > 255 or any(c in name for c in '/\\:') or name in ('.', '..'):
                errors.append('%s: file name %r is not a plain name (no path or drive)' % (where, name))
            if not isinstance(md5, str) or not MD5.fullmatch(md5):
                errors.append('%s: MD5 %r of %s is not 32 small hex digits' % (where, md5, name))
            if 'setup' in kf and kf['setup'] is not True:
                errors.append('%s: "setup" of %s is not true' % (where, name))
            if not kf.get('setup') and main is None:
                main = kf
        if main is None:
            errors.append(where + ': no start program (only setup)')
        elif isinstance(main.get('name'), str) and isinstance(main.get('md5'), str):
            key = main['name'].upper() + '|' + main['md5']
            if key in seen:
                errors.append('%s: the same start program as %s' % (where, seen[key]))
            seen[key] = where
    return errors, notes


def main():
    paths = sys.argv[1:] or [LIST]
    failed = False
    for path in paths:
        errors, notes = check(path)
        for n in notes:
            print('%s: note: %s' % (path, n))
        for e in errors:
            print('%s: error: %s' % (path, e))
        print('%s: %s' % (path, 'ok' if not errors else '%d error(s)' % len(errors)))
        failed |= bool(errors)
    sys.exit(1 if failed else 0)


if __name__ == '__main__':
    main()
