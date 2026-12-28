DEVLOAD 3.25, loads a device driver from the command line of DOS, by David
Woodhouse and Eric Auer, GNU General Public License version 2 or later
(GNU_GPL.TXT). From https://github.com/FDOS/devload, commit 7f1f087, unchanged
(without its devload.pdf, a description of the program).

src/resources/dos/DEVLOAD.COM was built from it on 2026-12-28 with NASM 2.16.01:
nasm -O5 -o DEVLOAD.COM devload.asm
SHA-256 fdb305baf928bfa72186ac18159e4f88ef71822019cbfcb155b3ab0e76761d35

DBGL does not run it. It puts it on the floppy disk it hands to a Windows 95/98
in DOSBox-X, to load the CD-ROM driver (see src/xcdrom) in its MS-DOS mode.
