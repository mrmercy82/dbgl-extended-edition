# DBGL Extended Edition

An unofficial, independent continuation of **DBGL – DOSBox Game Launcher 0.100 beta 17** by **Ronald Blankendaal** ([dbgl.org](https://dbgl.org), [announcement of 0.100 beta 17 on Vogons](https://www.vogons.org/viewtopic.php?p=1380082#p1380082)).

Ronald Blankendaal developed DBGL up to version 0.100 beta 17 and is **not involved** in this edition. The foundation and a large part of it are his work, the result of nearly 20 years of development. The Extended Edition mainly adds support for current DOSBox versions (DOSBox Staging up to 0.83.1, DOSBox-X up to 2027.01.01) and tools for large profile collections. Parts of his DBGL 0.100 beta 18 are taken over too: the DBConf database of shared DOSBox configurations (which he allowed the Extended Edition to ship) and the limits for field lengths when saving. It was initiated by mrmercy82 with the help of AI.

*Deutsch:* Eine inoffizielle, unabhängige Weiterführung von DBGL 0.100 beta 17 von Ronald Blankendaal, der an dieser Ausgabe nicht beteiligt ist. Das Fundament und ein Großteil daran sind sein Werk, das auf fast 20 Jahre Entwicklungszeit zurückgeht. Teile seines DBGL 0.100 beta 18 sind ebenfalls übernommen: die DBConf-Datenbank mit geteilten DOSBox-Konfigurationen (die er für die Extended Edition freigegeben hat) und die Grenzen für Feldlängen beim Speichern. Sie ergänzt vor allem die Unterstützung aktueller DOSBox-Versionen. Siehe `src/resources/doc/whatsnew_de.txt`.

## Links

- **This edition:** https://github.com/mrmercy82/dbgl-extended-edition – source code, [downloads (releases)](https://github.com/mrmercy82/dbgl-extended-edition/releases), [reporting problems (issues)](https://github.com/mrmercy82/dbgl-extended-edition/issues)
- **Discussion on VOGONS:** [the thread of the DBGL Extended Edition](https://www.vogons.org/viewtopic.php?t=113077) – news, questions, problems, bug reports and discussion
- **The original DBGL by Ronald Blankendaal:** https://dbgl.org – official website; [announcement of 0.100 beta 17 on Vogons](https://www.vogons.org/viewtopic.php?p=1380082#p1380082)
- **[Code signing policy and privacy](CODE_SIGNING_POLICY.md):** launch.exe is not code signed at present (Windows SmartScreen may warn); what would be signed, and what DBGL Extended Edition sends over the internet

## Highlights

- Full support for DOSBox Staging up to 0.83.1 and DOSBox-X up to 2027.01.01: every setting of every DOSBox version in the profile dialog, renamed settings converted automatically
- DOSBox Staging and DOSBox-X downloaded directly from GitHub (checksum verified), with an optional daily check for new versions; a new version takes over the settings, ROMs, SoundFonts, shaders, plugins, profiles and templates of the one before it, in one window (from 0.101 alpha 61 on)
- TV mode: the games full screen as large covers, chosen and started with the keyboard or an XInput controller (e.g. an Xbox controller), at any time with F11
- Stand-alone packages for Windows (with Java; also as a setup, with winget and with Scoop), Linux and macOS, and a one-click update of the Extended Edition itself
- A welcome wizard at the first start: language, appearance, DOSBox, the first games
- One import for a whole folder of games: known games recognized by their files (also games learned from your own profiles), the other game folders with their title from README files or CD labels; also imports from GOG and Steam, LaunchBox, eXoDOS, ScummVM and D-Fend Reloaded
- "Complete profiles": title, details and covers in this order, with a traffic light from the MobyGames database that comes with DBGL
- Windows 3.x and Windows 95/98 in DOSBox profiles: "Check" looks into their settings, program groups and start menu; programs of Windows 3.x as profiles of their own; one shared Windows 3.x for many games, with a guided installation of games under it; an assistant that sets up a new Windows 3.x from your own disks, with drivers and the runtime programs games need (from 0.101 alpha 57 on)
- Windows 95/98 games with DOSBox-X (from 0.101 alpha 58 on): an assistant that sets up a Windows 95 or 98 from the image of your own Windows CD, then a profile and a hard disk file of its own for each game, started from DBGL like any other game; files in and out, savegames in the backups; DOS games in the MS-DOS mode of that Windows with mouse and CD drive (from 0.101 alpha 59 on). Tried on Windows and macOS so far, reports from Linux are welcome
- ScummVM games next to the DOSBox profiles
- Savegames backed up before each start and restored with a click, with a manager for the backups
- Check and repair profiles, warning signs, presets, backups, undo for bulk changes
- Help beside almost every window (F1) in all languages, tooltips that fit the DOSBox version chosen, and "Why does my game not start?" with causes and solutions (from 0.101 alpha 60 on)
- Tried settings (cycles, memory, sound card, MIDI...) for more than 100 DOS games, each one to take or decline (from 0.101 alpha 61 on)
- Switching profiles to another DOSBox version with a preview; lines added by hand to the [autoexec] are never lost
- Game information and covers from IGDB, TheGamesDB, MobyGames, RAWG, ScreenScraper and SteamGridDB
- Controller as keyboard, Add to Steam, an assistant for a USB stick
- Dark mode and 19 languages

## Screenshots

![Main window with the profile list and the screenshots of the selected game](docs/screenshots/main-window.png)

| Dark mode | TV mode |
|---|---|
| ![Main window in dark mode](docs/screenshots/main-window-dark.png) | ![TV mode with large covers](docs/screenshots/tv-mode.jpg) |

<details>
<summary>More screenshots</summary>

Click a picture to see it in full size.

<table>
<tr>
<td width="50%" valign="top"><b>Welcome wizard</b><br><a href="docs/screenshots/welcome-wizard.png"><img src="docs/screenshots/welcome-wizard.png" alt="Welcome wizard"></a></td>
<td width="50%" valign="top"><b>Profile editor with every setting of DOSBox Staging</b><br><a href="docs/screenshots/profile-editor.png"><img src="docs/screenshots/profile-editor.png" alt="Profile editor"></a></td>
</tr>
<tr>
<td width="50%" valign="top"><b>Switching profiles to another DOSBox version, with a preview</b><br><a href="docs/screenshots/switch-dosbox-version.png"><img src="docs/screenshots/switch-dosbox-version.png" alt="Switch profiles to another DOSBox version"></a></td>
<td width="50%" valign="top"><b>Checking profiles, with solutions</b><br><a href="docs/screenshots/check-profiles.png"><img src="docs/screenshots/check-profiles.png" alt="Check profiles"></a></td>
</tr>
<tr>
<td colspan="2" valign="top"><b>Downloading DOSBox Staging and DOSBox-X from GitHub</b><br><a href="docs/screenshots/download-dosbox.png"><img src="docs/screenshots/download-dosbox.png" alt="Download DOSBox"></a></td>
</tr>
<tr>
<td width="50%" valign="top"><b>Finding a command or setting (Ctrl+K)</b><br><a href="docs/screenshots/command-search.png"><img src="docs/screenshots/command-search.png" alt="Find command or setting"></a></td>
<td width="50%" valign="top"><b>Importing games, also from ZIP files</b><br><a href="docs/screenshots/import-menu.png"><img src="docs/screenshots/import-menu.png" alt="Import menu"></a></td>
</tr>
<tr>
<td width="50%" valign="top"><b>Learned games with the community list</b><br><a href="docs/screenshots/learned-games.png"><img src="docs/screenshots/learned-games.png" alt="Learned games"></a></td>
<td width="50%" valign="top"><b>ScummVM finding its games in a folder</b><br><a href="docs/screenshots/scummvm-detect.png"><img src="docs/screenshots/scummvm-detect.png" alt="Import ScummVM games"></a></td>
</tr>
<tr>
<td width="50%" valign="top"><b>Bringing savegames and play time back from a USB stick</b><br><a href="docs/screenshots/stick-return.png"><img src="docs/screenshots/stick-return.png" alt="Bring back from the USB stick"></a></td>
<td width="50%" valign="top"><b>Statistics as a web page, also in dark mode</b><br><a href="docs/screenshots/statistics-dark.png"><img src="docs/screenshots/statistics-dark.png" alt="Statistics in dark mode"></a></td>
</tr>
</table>

</details>

## What's new

See [`src/resources/doc/whatsnew_en.txt`](src/resources/doc/whatsnew_en.txt) (also in DBGL under Help → New features) and the full [`CHANGELOG-en.txt`](CHANGELOG-en.txt) / [`CHANGELOG-de.txt`](CHANGELOG-de.txt).

## Installing

> [!WARNING]
> **This is an alpha. Back up your complete DBGL folder and all your DOSBox folders before installing** (on macOS also `~/Library/dbgl`, where DBGL keeps its data) – copy the whole folder(s) somewhere else. If anything goes wrong, put the copy back and everything is as before.

> [!IMPORTANT]
> **Java 21 is needed.** From 0.101 alpha 51 on, DBGL Extended Edition needs Java 21 or newer, e.g. [Eclipse Temurin 21](https://adoptium.net/temurin/releases/?version=21). With an older Java DBGL does not open but shows a window that says which Java was found. Please update Java before updating DBGL.
>
> *Deutsch:* **Java 21 ist nötig.** Ab 0.101 alpha 51 benötigt DBGL Extended Edition Java 21 oder neuer, z. B. Eclipse Temurin 21. Mit einem älteren Java öffnet sich DBGL nicht, sondern zeigt ein Fenster, das sagt, welches Java gefunden wurde. Bitte Java vor dem Update von DBGL aktualisieren.

- **New installation (from 0.101 alpha 51 on):** download the stand-alone package for your system (`DBGL-Extended-Edition-<version>-windows.zip` with Java 21, `-windows-without-java.zip` for a Java 21 you have already, `-linux.tar.xz`, `-macos-x86.tar.gz` or `-macos-arm.tar.gz`) from the [releases](https://github.com/mrmercy82/dbgl-extended-edition/releases), unpack it into a folder of your own and read `README-EXTENDED-EDITION.txt` in it. No DBGL 0.100 beta 17 is needed for it.
- **Windows, with a setup, winget or Scoop (from 0.101 alpha 57 on):** instead of the zip you can take `DBGL-Extended-Edition-<version>-windows-setup.exe` (with Java 21): it installs for the signed-in user without administrator rights, adds an entry to the Start menu and can be uninstalled in the Windows settings; a newer setup updates an installed version. The same setup comes with winget: `winget install mrmercy82.DBGLExtendedEdition` (later `winget upgrade mrmercy82.DBGLExtendedEdition`; a new version arrives there a few days after its release). Or use [Scoop](https://scoop.sh): `scoop bucket add dbgl https://github.com/mrmercy82/scoop-dbgl`, then `scoop install dbgl/dbgl-ee` (later `scoop update dbgl-ee`). All of them keep profiles, settings and games in `%LOCALAPPDATA%\DBGL`, where they stay when DBGL is uninstalled; with the zip they are kept in the folder of DBGL. The setup is not code signed, like launch.exe: if SmartScreen warns, click "More info", then "Run anyway".
- **Linux, as an AppImage (from 0.101 alpha 57 on):** instead of the `-linux.tar.xz` you can take `DBGL-Extended-Edition-<version>-linux-x86_64.AppImage` (in alpha 57: `...-x86_64.AppImage`), one file with a Java 21 of its own: make it executable (`chmod +x`, or in the properties of the file) and start it. It keeps its data in `~/.local/share/dbgl` like the other Linux package and starts the DOSBox of your system. It cannot update itself: DBGL tells about a new version and opens the page with the new AppImage. If it does not start because the system has no FUSE, start it with `--appimage-extract-and-run`.
- **macOS:** take `-macos-arm` for Apple silicon (M1 and later) and `-macos-x86` for Intel (Apple menu > About This Mac shows the chip). Install Java 21 first: [Eclipse Temurin 21 for macOS](https://adoptium.net/temurin/releases/?os=mac&version=21), package type **JRE** (a JDK works too, it is only larger), as `.pkg`, "aarch64" for Apple silicon, "x64" for Intel – if Java is missing, `DBGL.app` says so when opened and offers the download page. After unpacking, drag the folder with `DBGL.app` in the Finder to where it is to stay (e.g. Applications) and start it there. Otherwise macOS runs DBGL from a hidden, read-only copy ("App Translocation"), and DBGL cannot write into its folder (files of DOSBox SVN, updates); DBGL says so at the start. `DBGL.app` is not signed by Apple: if macOS refuses to open it, right-click it > Open > Open, or run `xattr -dr com.apple.quarantine /path/to/DBGL-folder` once in Terminal.
- **Update an existing installation** (the official DBGL, any version from 0.92 up to 0.100 beta 17, or an older version of the DBGL Extended Edition): back up your DBGL folder and all your DOSBox folders first, then unzip `dbgl-<version>-update.zip` from the [releases](https://github.com/mrmercy82/dbgl-extended-edition/releases) over your DBGL folder. From DBGL Extended Edition 0.101 alpha 46 on, Help > "Check for updates of the DBGL Extended Edition..." does this by itself. Profiles, database and settings are kept. DBGL older than 0.92: first update it to the official DBGL 0.92 (dbgl.org) and start it once; that converts the database.
- **Update on macOS:** take the new macOS package instead of the update package – only the package brings DOSBox SVN – and put its folder in place of the old one (same place, same name). Your data in `~/Library/dbgl` stays as it is.
- **Going back to an older version (from 0.101 alpha 55 on):** DBGL keeps its settings in `config/settings.conf` now; at the first start the file is moved there and DBGL says so once. Older versions (DBGL Extended Edition up to alpha 54, the official DBGL) look for `settings.conf` only at the top of the DBGL folder and would start with default settings. Before you start one of them in the same folder, turn on "Copy of the settings for older versions" in the settings (the notice at the first start offers it) or copy `config/settings.conf` to the top by hand. Profiles, database and games are not affected. Details: `update-readme.txt`.
  *Deutsch:* Ab 0.101 alpha 55 liegen die Einstellungen in `config/settings.conf`; beim ersten Start zieht die Datei um, und DBGL sagt das einmal. Ältere Versionen (DBGL Extended Edition bis alpha 54, das offizielle DBGL) suchen `settings.conf` nur oben im DBGL-Ordner und würden mit Standardeinstellungen starten. Vor dem Start einer solchen Version im selben Ordner in den Einstellungen „Kopie der Einstellungen für ältere Versionen“ einschalten (der Hinweis beim ersten Start bietet es an) oder `config/settings.conf` von Hand nach oben kopieren. Profile, Datenbank und Spiele sind nicht betroffen. Näheres in `update-readme.txt`.
- **Save states of DOSBox-X (from 0.101 alpha 56 on):** please back up your `captures` folder before updating, and please report whether the move worked ([Vogons thread](https://www.vogons.org/viewtopic.php?t=113077) or a GitHub issue). DBGL asks before the move ("Move now", "Open folder", "Later"). The save states are kept in `savestates/<number of the profile>` now; at the first start DBGL moves them there from the screenshot folder of each game (`captures/<number>/savestates`), after a backup of them in the folder of the backups. Older versions look for them in the screenshot folder: to use one of them, copy the folder `savestates/<number>` of the game back to `captures/<number>/savestates` (or take them from that backup).
  *Deutsch:* Bitte vor dem Update den Ordner `captures` sichern und melden, ob der Umzug geklappt hat (Vogons-Thread oder GitHub-Issue). DBGL fragt vor dem Umzug nach („Jetzt umziehen“, „Ordner öffnen“, „Später“). Ab 0.101 alpha 56 liegen die Savestates von DOSBox-X in `savestates/<Nummer des Profils>`; beim ersten Start holt DBGL sie aus dem Screenshot-Ordner jedes Spiels (`captures/<Nummer>/savestates`) dorthin, nachdem es sie im Sicherungsordner gesichert hat. Ältere Versionen suchen sie im Screenshot-Ordner: Für eine solche Version den Ordner `savestates/<Nummer>` des Spiels nach `captures/<Nummer>/savestates` zurückkopieren (oder sie aus dieser Sicherung nehmen).
- **From source:** `ant` with the `build.xml` in this folder (Java 21 or later), or apply `dbgl-0100beta17-to-<version>.patch` to the original 0.100 beta 17 source.

Please compare the SHA-256 checksums of the downloads with those published next to them.

## Acknowledgements

- **Ronald Blankendaal** for [DBGL](https://dbgl.org), the foundation of this edition.
- **DOSBox SVN for macOS:** the universal build by Dominus (DOSBox team), included unchanged in the macOS packages ([VOGONS thread](https://www.vogons.org/viewtopic.php?t=88211)).

## License

GNU General Public License version 2 or (at your option) any later version, like the original – see [`LICENSE`](LICENSE).

- The copyright notices of the original author are kept in every source file.
- Every file changed since 0.100 beta 17 says so in its header ("Modified for the DBGL Extended Edition ... since <date>"); files added by the Extended Edition carry their own copyright line. What changed and when is listed in the changelogs, with a date for every version, and in the Git history.
- The FAT image reader in `src/java/org/dbgl/util/fat` comes from fat32-lib (JNode.org, Matthias Treydte) and is under the GNU LGPL 2.1 or later.

Bundled libraries keep their own licenses (Eclipse SWT and Nebula Gallery: EPL; HSQLDB: BSD-style; Apache Commons: Apache 2.0; jsoup: MIT; JSON-java: public domain; Jersey: EPL 2.0 / GPL 2 with Classpath Exception). DOSBox 0.74-3 in `src/dist/winshared` is GPL 2. CuteMouse 2.1 beta 4, the DOS mouse driver for the MS-DOS mode of Windows 95/98, is GPL 2 too; its complete source is in `src/ctmouse`. So are XCDROM 2.2, a DOS driver for CD drives, and DEVLOAD 3.25, which loads it (GPL 2 or later, `src/xcdrom` and `src/devload`). The macOS packages bring DOSBox SVN r4484 (DOSBoxSVN.app, built, signed and notarized by Dominus) unchanged: DOSBox is GPL 2, SDL_sound LGPL, the other libraries in the app (SDL, SDL_net, libpng, zlib, Ogg, Vorbis, FLAC) keep their own free licenses. The source of DOSBox r4484 and of SDL_sound is attached to each release that brings it (`source-*` files).

## Feedback

News, questions, problems and bug reports: the [thread of the DBGL Extended Edition on VOGONS](https://www.vogons.org/viewtopic.php?t=113077), or open an issue here. Tested on Windows and Linux, and on an Intel Mac and a Mac with Apple silicon by a tester from VOGONS; reports from other Macs are welcome. To help with code, translations or games: [`CONTRIBUTING.md`](CONTRIBUTING.md).
