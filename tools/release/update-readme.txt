DBGL 0.101 alpha @N@ - Extended Edition
======================================

Builds on DBGL 0.100 beta 17 by Ronald Blankendaal (https://dbgl.org).
This is an alpha: back up your DBGL folder and your DOSBox folders first
(on macOS also ~/Library/dbgl).


NEW INSTALLATION (no DBGL yet)

Do not use this archive. Take the stand-alone package for your system from
https://github.com/mrmercy82/dbgl-extended-edition/releases
  Windows  ...-windows.zip               (Java included)
           ...-windows-without-java.zip  (for a Java 21 you have already)
  Linux    ...-linux.tar.xz
  macOS    ...-macos-...tar.gz       (with the DOSBox SVN universal build by Dominus)
Unzip it into a folder of its own and start launch.exe (Windows), dbgl
(Linux) or DBGL.app (macOS). Linux and macOS need Java 21:
https://adoptium.net/temurin/releases/?version=21


UPDATING AN EXISTING INSTALLATION
(the official DBGL from 0.92 up to 0.100 beta 17, or an older version of
the DBGL Extended Edition)

1. Close DBGL. Java 21 must be installed (or come with the Windows package).
2. Unzip this archive into your DBGL folder and replace existing files.
3. Start DBGL. Profiles, database and settings are kept.

From DBGL Extended Edition 0.101 alpha 46 on, Help > "Check for updates of
the DBGL Extended Edition..." does this by itself. DBGL older than 0.92:
update it to the official DBGL 0.92 first and start it once.

macOS: do not use this archive either. Take the new macOS package (only it
brings DOSBox SVN) and put its folder in place of the old one; your data in
~/Library/dbgl stays as it is.


SETTINGS.CONF (from 0.101 alpha 55 on)

DBGL keeps its settings in the folder config now (config/settings.conf); at
the first start the file is moved there from the top of the DBGL folder, and
DBGL says so once. Profiles, database and games are not touched.

Older versions (DBGL Extended Edition up to 0.101 alpha 54, the official
DBGL) look for settings.conf only at the top of the DBGL folder. Started in
this folder again, they run with default settings and create a new
settings.conf there. If you want to go back to an older version or use both:
  - turn on "Copy of the settings for older versions" (the notice at the
    first start offers it, later it is in the settings): DBGL then puts a
    copy at the top every time the settings are saved, or
  - copy config/settings.conf to the top of the DBGL folder by hand before
    you start the older version.
Changes made in the older version are not taken over into config. If an
older version did create a settings.conf at the top, the next start of this
version keeps the one in config and renames the other
(settings.conf.older-version-DATE).
If the data of DBGL is in another folder (the entry "data" in settings.conf
is not "."), settings.conf stays at the top and nothing changes.

SAVE STATES OF DOSBOX-X (from 0.101 alpha 56 on)

Before updating to 0.101 alpha 56 please back up the folder captures (or
the whole DBGL folder) yourself, and please report whether the move
worked (Vogons thread or GitHub issue, with logs/dbgl-output.txt).

The save states of DOSBox-X (with "own save states per game" in the
settings) are kept in savestates/<number of the profile> now. At the first
start DBGL moves them there from the screenshot folder of each game
(captures/<number>/savestates): never while a DOSBox runs, after a locked
backup of all of them in the folder of the backups (if there is room), and
no original is removed before it is safely at the new place. A file of the
same name with another content at the new place: both stay, and DBGL says
so. Steam entries made by DBGL are fitted (Steam must not run).
Older versions look for the save states in the screenshot folder. To use
one of them, copy savestates/<number> of the game back to
captures/<number>/savestates, or take them from the backup
dbgl-savestates-before-move-DATE.zip.

In this archive: dbgl.jar, launch.exe (Windows), lib, plugins, docs, db
(the DBConf database, from 0.101 alpha 53 on) and update-readme.txt (this
file, in the main folder of DBGL).


------------------------------------------------------------------------

DBGL 0.101 alpha @N@ - Extended Edition
======================================

Baut auf DBGL 0.100 beta 17 von Ronald Blankendaal auf (https://dbgl.org).
Dies ist eine Alpha: vorher den DBGL-Ordner und die DOSBox-Ordner sichern
(auf dem Mac auch ~/Library/dbgl).


NEUINSTALLATION (noch kein DBGL)

Dieses Archiv nicht verwenden, sondern das eigenstaendige Paket fuer das
eigene System von
https://github.com/mrmercy82/dbgl-extended-edition/releases
  Windows  ...-windows.zip               (mit Java)
           ...-windows-without-java.zip  (fuer ein vorhandenes Java 21)
  Linux    ...-linux.tar.xz
  macOS    ...-macos-...tar.gz       (mit dem Universal-Build von DOSBox SVN von Dominus)
In einen eigenen Ordner entpacken und launch.exe (Windows), dbgl (Linux)
oder DBGL.app (macOS) starten. Linux und macOS brauchen Java 21:
https://adoptium.net/temurin/releases/?version=21


EINE BESTEHENDE INSTALLATION AKTUALISIEREN
(das offizielle DBGL von 0.92 bis 0.100 beta 17 oder eine aeltere Version
der DBGL Extended Edition)

1. DBGL schliessen. Java 21 muss installiert sein (oder im Windows-Paket
   mitgekommen sein).
2. Dieses Archiv in den DBGL-Ordner entpacken, vorhandene Dateien ersetzen.
3. DBGL starten. Profile, Datenbank und Einstellungen bleiben erhalten.

Ab DBGL Extended Edition 0.101 alpha 46 erledigt das Hilfe > "Nach Updates
der DBGL Extended Edition suchen..." von selbst. DBGL aelter als 0.92:
zuerst auf das offizielle DBGL 0.92 aktualisieren und einmal starten.

macOS: auch dieses Archiv nicht verwenden, sondern das neue macOS-Paket
(nur dieses bringt DOSBox SVN mit) und seinen Ordner an die Stelle des
alten setzen; die Daten in ~/Library/dbgl bleiben, wie sie sind.


SETTINGS.CONF (ab 0.101 alpha 55)

DBGL legt seine Einstellungen jetzt im Ordner config ab
(config/settings.conf); beim ersten Start zieht die Datei von oben im
DBGL-Ordner dorthin um, und DBGL sagt das einmal. Profile, Datenbank und
Spiele werden nicht angefasst.

Aeltere Versionen (DBGL Extended Edition bis 0.101 alpha 54, das offizielle
DBGL) suchen settings.conf nur oben im DBGL-Ordner. Noch einmal in diesem
Ordner gestartet, laufen sie mit Standardeinstellungen und legen dort eine
neue settings.conf an. Wer zu einer aelteren Version zurueck oder beide
nutzen will:
  - "Kopie der Einstellungen fuer aeltere Versionen" einschalten (der
    Hinweis beim ersten Start bietet es an, spaeter steht es in den
    Einstellungen): DBGL legt dann bei jedem Speichern der Einstellungen
    eine Kopie oben ab, oder
  - config/settings.conf von Hand nach oben in den DBGL-Ordner kopieren,
    bevor die aeltere Version gestartet wird.
Aenderungen aus der aelteren Version werden nicht nach config uebernommen.
Hat eine aeltere Version oben doch eine settings.conf angelegt, behaelt der
naechste Start dieser Version die in config und benennt die andere um
(settings.conf.older-version-DATUM).
Liegen die Daten von DBGL in einem anderen Ordner (der Eintrag "data" in
settings.conf ist nicht "."), bleibt settings.conf oben und es aendert sich
nichts.

SAVESTATES VON DOSBOX-X (ab 0.101 alpha 56)

Vor dem Update auf 0.101 alpha 56 bitte den Ordner captures (oder den
ganzen DBGL-Ordner) selbst sichern, und bitte melden, ob der Umzug
geklappt hat (Vogons-Thread oder GitHub-Issue, mit logs/dbgl-output.txt).

Die Savestates von DOSBox-X (mit "eigene Savestates je Spiel" in den
Einstellungen) liegen jetzt in savestates/<Nummer des Profils>. Beim ersten
Start holt DBGL sie aus dem Screenshot-Ordner jedes Spiels
(captures/<Nummer>/savestates) dorthin: nie, waehrend eine DOSBox laeuft,
nach einer gesperrten Sicherung aller Savestates im Sicherungsordner (wenn
Platz ist), und kein Original wird entfernt, bevor es sicher am neuen Platz
liegt. Liegt dort schon eine andere Datei gleichen Namens, bleiben beide,
und DBGL sagt es. Steam-Eintraege von DBGL werden angepasst (Steam darf
nicht laufen).
Aeltere Versionen suchen die Savestates im Screenshot-Ordner. Fuer eine
solche Version savestates/<Nummer> des Spiels nach
captures/<Nummer>/savestates zurueckkopieren oder sie aus der Sicherung
dbgl-savestates-before-move-DATUM.zip nehmen.

In diesem Archiv: dbgl.jar, launch.exe (Windows), lib, plugins, docs, db
(die DBConf-Datenbank, ab 0.101 alpha 53) und update-readme.txt (diese
Datei, im Hauptordner von DBGL).
