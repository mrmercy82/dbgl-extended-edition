CuteMouse 2.1 beta 4, a mouse driver for DOS, GNU General Public License
version 2 (file "copying"). By Nagy Daniel, Eric Auer and others; this version
by Davide Bresolin, https://github.com/davidebreso/ctmouse, commit 0dd8f32
(2024-12-14), unchanged.

The complete source is in this folder. The program built from it by the author
of that version is src/resources/dos/CTMOUSE.EXE, also unchanged, SHA-256
54269b90198f3ad4390e8454ca24bba6ea775adea34f009ab8fd74c5981c49ff

Checked on 2026-12-27: built from this source (make AS=<path to jwasm>
ctmouse.exe) with JWasm 2.13, 2.14 and commit b2d4720 (2026-12-10) of
https://github.com/Baron-von-Riedesel/JWasm the result is the same, byte for
byte.

DBGL does not run it. It puts it on the floppy disk it hands to a Windows 95/98
in DOSBox-X; DBGLSET there copies it into that Windows for its MS-DOS mode.
