DBGL Extended Edition
=====================

An unofficial, independent continuation of DBGL - DOSBox Game Launcher
0.100 beta 17 by Ronald Blankendaal (https://dbgl.org). Ronald Blankendaal
developed DBGL up to version 0.100 beta 17 and is not involved in this
edition. The foundation and a large part of it are his work, the result of
nearly 20 years of development. This edition was made with AI assistance.

This is NOT the official DBGL. Please report problems with it here, not to
the original author:
  https://github.com/mrmercy82/dbgl-extended-edition/issues
News, questions, problems and bug reports also in the thread of the
Extended Edition on VOGONS:
  https://www.vogons.org/viewtopic.php?t=113077


What you need
-------------
Windows: nothing with the package "...-windows.zip"; it comes with Java 21
(Eclipse Temurin, in the folder "jre"), which the one-click update can
bring up to date. The package "...-windows-without-java.zip" is the same
without it, for a Java 21 that is installed already.
Linux, macOS and Windows without Java in the package: Java 21 or newer
(64 bit), for example Eclipse Temurin:
  https://adoptium.net/temurin/releases/?version=21
With an older Java, DBGL says so at the start instead of opening.


How to start
------------
Windows:  unpack the archive into a folder of your own (not into "Program
          Files"), then start launch.exe (or dbgl.cmd). DOSBox 0.74-3 is
          included; other versions (DOSBox Staging, DOSBox-X) can be added
          in DBGL on the tab "DOSBox versions".
          launch.exe takes the Java in the folder "jre" if there is one;
          without it, it looks in JAVA_HOME, in the PATH, then in the
          registry. dbgl.cmd uses the Java in "jre" or the
          one in the PATH.
          launch.exe is not signed: if SmartScreen says "Windows protected
          your PC", click "More info", then "Run anyway".
          Instead of the archive there is a setup ("...-windows-setup.exe",
          with Java 21): it installs for the signed-in user without
          administrator rights, adds an entry to the Start menu and can be
          uninstalled in the Windows settings; a newer setup updates an
          installed version. DBGL can also be installed with winget:
            winget install mrmercy82.DBGLExtendedEdition
          or with Scoop:
            scoop bucket add dbgl https://github.com/mrmercy82/scoop-dbgl
            scoop install dbgl/dbgl-ee
          Both keep profiles, settings and games in %LOCALAPPDATA%\DBGL,
          where they stay when DBGL is uninstalled (with the archive they
          are kept in the folder of DBGL).
Linux:    unpack the archive, then start ./dbgl. DOSBox is not included:
          install it with your distribution and add it on the tab "DOSBox
          versions". DBGL keeps its data in your home folder.
          Instead of the archive there is an AppImage
          ("...-linux-x86_64.AppImage"), one file with its own Java 21: make
          it executable (chmod +x) and start it. It keeps the same data
          and cannot update itself; DBGL names the page of a new version.
macOS:    take the package for your Mac: "...-macos-arm" for Apple
          silicon (M1 and later), "...-macos-x86" for Intel (Apple menu >
          About This Mac shows the chip). Install Java 21 first: Eclipse
          Temurin 21, package type "JRE" (a JDK works too, it is only
          larger), as .pkg, "aarch64" for Apple silicon, "x64" for Intel:
            https://adoptium.net/temurin/releases/?os=mac&version=21
          If Java is missing, DBGL.app says so and offers the download.
          Unpack the archive, then drag the folder with DBGL.app in the
          Finder to where it is to stay (e.g. Applications or a folder of
          your own) and open DBGL.app there. Otherwise macOS runs DBGL from a
          hidden read-only copy, and DBGL cannot write into its folder (the
          files of DOSBox SVN, updates). DBGL keeps its data in your home
          folder (~/Library/dbgl). DBGL.app is not signed by Apple: if macOS
          says it "cannot be opened" or "is damaged", right-click DBGL.app >
          Open > Open, or run once in Terminal:
            xattr -dr com.apple.quarantine /path/to/DBGL.app

This is an alpha version. Keep backups of your games and of the DBGL
folder, on macOS also of ~/Library/dbgl (File menu > Manage backups).


Updating an existing installation? (the official DBGL, any version from
0.92 up to 0.100 beta 17, or an older version of the Extended Edition)
-----------------------------------------------------------------------
Windows and Linux: you do not need this package. Unzip the update package
(dbgl-<version>-update.zip from the same download page) over your DBGL
folder; from DBGL Extended Edition 0.101 alpha 46 on, Help > Check for
updates of the DBGL Extended Edition does this by itself. Profiles,
database and settings are kept. DBGL older than 0.92: first update it to
the official DBGL 0.92 (dbgl.org) and start it once; that converts the
database.
macOS: take this package instead of the update (only the package brings
DOSBox SVN) and put its folder in place of the old one (same place, same
name); your data in ~/Library/dbgl stays as it is.


What is new, licenses
---------------------
docs/whats-new-en.txt and docs/changelog-en.txt (also in the Help menu).
DBGL is free software under the GNU General Public License, see COPYING.
The libraries that come with it have their own licenses: see the folder
"licenses".
Source code: https://github.com/mrmercy82/dbgl-extended-edition


Deutsch
=======

Eine inoffizielle, unabhaengige Weiterfuehrung von DBGL - DOSBox Game
Launcher 0.100 beta 17 von Ronald Blankendaal (https://dbgl.org). Ronald
Blankendaal hat DBGL bis Version 0.100 beta 17 entwickelt und ist an dieser
Ausgabe nicht beteiligt. Das Fundament und ein Grossteil daran sind sein
Werk, das auf fast 20 Jahre Entwicklungszeit zurueckgeht. Diese Ausgabe ist
mit KI-Unterstuetzung entstanden.

Dies ist NICHT das offizielle DBGL. Probleme bitte hier melden, nicht beim
urspruenglichen Autor:
  https://github.com/mrmercy82/dbgl-extended-edition/issues
Neuigkeiten, Fragen, Probleme und Fehlerberichte auch im Thread der
Extended Edition auf VOGONS:
  https://www.vogons.org/viewtopic.php?t=113077

Voraussetzung: unter Windows mit dem Paket "...-windows.zip" nichts, es
bringt Java 21 mit (Eclipse Temurin, im Ordner "jre"), das das
Ein-Klick-Update aktuell halten kann. Das Paket
"...-windows-without-java.zip" ist dasselbe ohne Java, fuer ein schon
installiertes Java 21.
Unter Linux, macOS und Windows ohne Java im Paket: Java 21 oder neuer
(64 Bit), z. B. Eclipse Temurin:
  https://adoptium.net/temurin/releases/?version=21
Mit einem aelteren Java meldet DBGL das beim Start, statt sich zu oeffnen.

Starten:
Windows:  Archiv in einen eigenen Ordner entpacken (nicht unter
          "Programme"), dann launch.exe (oder dbgl.cmd) starten. DOSBox
          0.74-3 liegt bei; weitere Versionen (DOSBox Staging, DOSBox-X)
          lassen sich in DBGL auf dem Reiter "DOSBox-Versionen" hinzufuegen.
          launch.exe nimmt das Java im Ordner "jre", wenn es da ist; sonst
          sucht sie ueber JAVA_HOME und den PATH, zuletzt in der Registry.
          dbgl.cmd nimmt das Java aus "jre" oder aus dem PATH.
          launch.exe ist nicht signiert: Meldet SmartScreen "Der Computer
          wurde durch Windows geschuetzt", auf "Weitere Informationen" und
          dann "Trotzdem ausfuehren" klicken.
          Statt des Archivs gibt es ein Setup ("...-windows-setup.exe", mit
          Java 21): Es installiert ohne Administratorrechte fuer den
          angemeldeten Benutzer, legt einen Eintrag im Startmenue an und
          laesst sich ueber die Windows-Einstellungen deinstallieren; ein
          neueres Setup aktualisiert eine installierte Version. DBGL laesst
          sich auch mit winget installieren:
            winget install mrmercy82.DBGLExtendedEdition
          oder mit Scoop:
            scoop bucket add dbgl https://github.com/mrmercy82/scoop-dbgl
            scoop install dbgl/dbgl-ee
          Bei beiden liegen Profile, Einstellungen und Spiele in
          %LOCALAPPDATA%\DBGL und bleiben beim Deinstallieren erhalten (beim
          Archiv liegen sie im Ordner von DBGL).
Linux:    Archiv entpacken, dann ./dbgl starten. DOSBox liegt nicht bei:
          ueber die Distribution installieren und auf dem Reiter
          "DOSBox-Versionen" eintragen. DBGL legt seine Daten im
          Benutzerordner ab.
          Statt des Archivs gibt es ein AppImage ("...-linux-x86_64.AppImage"),
          eine Datei mit eigenem Java 21: ausfuehrbar machen (chmod +x) und
          starten. Es nutzt dieselben Daten und kann sich nicht selbst
          aktualisieren; DBGL nennt die Seite einer neuen Version.
macOS:    Das passende Paket nehmen: "...-macos-arm" fuer Apple-Chips
          (M1 und neuer), "...-macos-x86" fuer Intel (Apple-Menue > Ueber
          diesen Mac zeigt den Chip). Vorher Java 21 installieren: Eclipse
          Temurin 21, Pakettyp "JRE" (ein JDK geht auch, ist nur groesser),
          als .pkg, "aarch64" fuer Apple-Chips, "x64" fuer Intel:
            https://adoptium.net/temurin/releases/?os=mac&version=21
          Fehlt Java, sagt DBGL.app das und bietet den Download an.
          Archiv entpacken, den Ordner mit DBGL.app im Finder dorthin
          ziehen, wo er bleiben soll (z. B. Programme oder ein eigener
          Ordner), und DBGL.app dort oeffnen. Sonst startet macOS DBGL aus
          einer versteckten, schreibgeschuetzten Kopie, und DBGL kann nicht
          in seinen Ordner schreiben (Dateien von DOSBox SVN, Updates). DBGL
          legt seine Daten im Benutzerordner ab (~/Library/dbgl). DBGL.app
          ist nicht von Apple signiert: Meldet
          macOS, es "kann nicht geoeffnet werden" oder "ist beschaedigt",
          mit Rechtsklick auf DBGL.app > Oeffnen > Oeffnen starten, oder
          einmal im Terminal:
            xattr -dr com.apple.quarantine /Pfad/zu/DBGL.app

Dies ist eine Alpha-Version. Bitte Sicherungen der Spiele und des
DBGL-Ordners behalten, auf dem Mac auch von ~/Library/dbgl (Menue Datei >
Sicherungen verwalten).

Eine bestehende Installation aktualisieren (das offizielle DBGL, eine
Version von 0.92 bis 0.100 beta 17, oder eine aeltere Version der Extended
Edition):
Windows und Linux: Dieses Paket ist nicht noetig. Das Update-Paket
(dbgl-<Version>-update.zip von derselben Download-Seite) ueber den
DBGL-Ordner entpacken; ab DBGL Extended Edition 0.101 alpha 46 erledigt
das auch Hilfe > Nach Updates der DBGL Extended Edition suchen. Profile,
Datenbank und Einstellungen bleiben erhalten. DBGL aelter als 0.92: zuerst
auf das offizielle DBGL 0.92 (dbgl.org) aktualisieren und einmal starten;
das wandelt die Datenbank um.
macOS: statt des Updates dieses Paket nehmen (nur das Paket bringt DOSBox
SVN mit) und seinen Ordner an die Stelle des alten setzen (gleicher Ort,
gleicher Name); die Daten in ~/Library/dbgl bleiben, wie sie sind.

Was neu ist: docs/whats-new-de.txt und docs/changelog-de.txt (auch im
Hilfe-Menue). DBGL ist freie Software unter der GNU General Public License,
siehe COPYING. Die mitgelieferten Bibliotheken haben eigene Lizenzen: siehe
Ordner "licenses".
