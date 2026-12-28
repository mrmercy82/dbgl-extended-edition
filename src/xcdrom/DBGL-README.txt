XCDROM 2.2, a CD-ROM driver for DOS by Jack R. Ellis, GNU General Public License
version 2 or later (GNU_GPL.TXT). From https://github.com/FDOS/cdrom, folder
driver/Jack, commit 0480c18, unchanged.

src/resources/dos/XCDROM.SYS was built from it on 2026-12-28 with NASM 2.16.01:
nasm -f bin -O9 -o XCDROM.SYS XCDROM.ASM
SHA-256 df47166f481cedabcdcaeab0617bc71dcedf27a871d1dfdbe79fd2280c40332e

DBGL does not run it. It puts it on the floppy disk it hands to a Windows 95/98
in DOSBox-X, for a CD drive in the MS-DOS mode of that Windows; DEVLOAD (see
src/devload) loads it there.

Checked on 2026-12-28 in DOSBox-X (built from its source of 2026-12-25): the
driver finds the drive of "imgmount d x.iso -t iso -ide 2m" and reads from it.
