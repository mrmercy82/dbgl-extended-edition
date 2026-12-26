# Contributing to the DBGL Extended Edition

Thank you for helping. Reports, translations and code are all welcome. *Auf Deutsch geht es genauso.*

DBGL is the work of **Ronald Blankendaal** ([dbgl.org](https://dbgl.org)). The Extended Edition continues it independently. His copyright notices stay in every file, and questions about the Extended Edition belong here, not to him.

## Reporting a problem

Open an [issue](https://github.com/mrmercy82/dbgl-extended-edition/issues) or write in the [VOGONS thread](https://www.vogons.org/viewtopic.php?t=113077). Please say:

- the version of DBGL (Help > About), your system, and the DOSBox version of the profile,
- what you did, what you expected, and what happened instead,
- what the DBGL log or the last DOSBox log says, if it says something.

Look through logs and screenshots before you send them: they can hold your user name and paths. Never send `settings.conf` (it holds your keys for online services), product keys, or files from Windows or from games.

## Building

You need Java 21 or later (a JDK) and [Apache Ant](https://ant.apache.org).

```
ant jar
```

This compiles the program and makes `dbgl.jar`. `ant` alone makes all packages.

## Testing

`python3 tools/battery.py` does what is done before every release: build, unit tests, checks of windows and data, rules for the texts, packages, and a start of DBGL. It needs Linux with `xvfb` and tests the **committed** state, so commit first.

| Tests | What they check |
|---|---|
| `Dbgl0102Tests` and the other `*Tests` | single parts, without windows (JUnit) |
| `WindowTests` | opens real windows and looks for cut off texts and wrong states |
| `DataTests` | export, import and undo with a real database |

GitHub runs the unit tests, `WindowTests` and `DataTests` on Linux and on Windows for every push and pull request.

A fix should come with a test that fails without it. Tests hold no paths, names or games from your own computer.

## Code

- One subject per pull request, with a few words about why.
- Keep the style around your change: tabs, and the line ends the file has (Java and text files: CRLF). Please do not reformat code you do not change.
- Files from DBGL 0.100 beta 17 keep the notice of Ronald Blankendaal. A file changed for the first time gets the line "Modified for the DBGL Extended Edition" like the others.
- DBGL never changes the files of a game without asking, never writes into an existing hard disk image, and downloads no files of Windows and no games.
- Downloads are checked (SHA-256) before they are used.

By contributing you agree that your contribution is under the license of the project, the GNU GPL version 2 or later ([`LICENSE`](LICENSE)).

## Translating

The texts are in `src/resources/i18n`, one file per language (`MessagesBundle_fr.properties`), in UTF-8. `MessagesBundle.properties` is English and the reference. Everything a user meets every day is translated; many long explanations of DOSBox settings (`dialog.template.*.tooltip`) are still English in most languages.

- Change only what is behind the ` = `. Keep the order of the lines.
- Keep `{0}`, `{1,number,integer}` and `\n` as they are.
- In a text with `{0}` use the typographic apostrophe `’`, not `'`: Java would swallow it.
- Keep names of settings and values (`auto`, `core=dynamic`) in English.

Many translations were not written by native speakers. Corrections of single words are welcome too, even without a pull request.

## Games for the community list

See [`community/README.md`](community/README.md).
