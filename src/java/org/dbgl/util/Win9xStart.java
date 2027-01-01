/*
 *  Copyright (C) 2026  mrmercy82 (DBGL Extended Edition, written with the help of AI)
 *  Part of a modified version of DBGL, Copyright (C) 2006-2025  Ronald Blankendaal
 *
 *  This program is free software; you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation; either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program; if not, write to the Free Software
 *  Foundation, Inc., 59 Temple Place - Suite 330, Boston, MA 02111-1307, USA.
 */
package org.dbgl.util;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.util.fat.BlockDevice;
import org.dbgl.util.fat.FatFileSystem;
import org.dbgl.util.fat.FatLfnDirectory;
import org.dbgl.util.fat.FatLfnDirectoryEntry;
import org.dbgl.util.fat.VhdDisk;


/**
 * alpha 58: starting the game of a Windows 95/98 profile from DBGL. DBGL does not write into the hard disk file of the
 * game; it hands Windows a floppy disk (drive A, an image next to the file of the game, written anew at each start):
 *
 * - DBGLSET.VBS, run once by the user in that Windows: it puts a small script into the Windows folder and a shortcut to
 * it into the startup folder, and a shortcut on the desktop that shuts Windows down.
 * - DBGLRUN.VBS, there only when the profile is started to play: the script of the startup folder runs it, and it starts
 * the shortcut of the start menu the user chose in DBGL. With "Run setup" it is left out: Windows comes up to its desktop.
 *
 * Tried by hand before (2026-12-20, Windows 98 SE in DOSBox-X 2026.12.01): a file on A: is run from the startup folder, a
 * Windows without it comes up as usual, the script creates the shortcut, the shortcut shuts Windows down and DOSBox-X
 * closes. Waiting for the end of a game and shutting down then was dropped: START /W returns when a game starts a second
 * program, and the shutdown ran into the starting game.
 */
public final class Win9xStart {

	public static final String RUN = "DBGLRUN.VBS", SET = "DBGLSET.VBS", STUB = "DBGLGO.VBS";
	/**
	 * The same for a Windows without the Windows Script Host - Windows 95, and a Windows 98 set up without its accessories:
	 * batch files. DBGLSET.BAT is the file the user runs in any case ("DBGLSET" on the disk; the script of the same name is
	 * a hidden file): where Windows has the Script Host it starts that script, else it writes DBGLGO.BAT into the folder of
	 * Windows and has Windows run it at each start (the registry, as the startup folder has another name in each language);
	 * DBGLGO.BAT takes DBGLRUN.BAT off the disk and runs it.
	 */
	// the DOS window of DBGLGO.BAT must neither close at once (a DOS game opening its own at that moment: a fault of
	// "Winoldap") nor wait for the game ("start /w": a game that Windows runs in MS-DOS mode cannot start while that
	// window is busy) - a German Windows 95 C, 2026-12-24. So it starts the game, idles for some seconds and ends
	private static final String START = "start ", LINGER = "choice /c:y /t:y,5 /n > nul";
	public static final String RUN_BAT = "DBGLRUN.BAT", SET_BAT = "DBGLSET.BAT", STUB_BAT = "DBGLGO.BAT";
	/** the script DBGL hands to a setup started from the DOS of DOSBox-X, where it stays: the sign of such a Windows (see Win9xSetup.installLines) */
	private static final String SCRIPT_95 = "C:\\WIN95\\dbgl.inf", SCRIPT_98 = "C:\\WIN98\\dbgl.inf";
	/** the batch file that starts a program for DOS; DBGLRUN.BAT copies it onto the desktop */
	public static final String DOS_BAT = "DBGLDOS.BAT";
	/** in the notes of a game: the shortcut to start, as Windows names it ("C:\WINDOWS\...\Game.lnk"); empty: none */
	static final String AUTOSTART = "autostart";
	/** alpha 59: in the notes of a game: the checksum of the Windows it was made on, and when that was written to last */
	private static final String WINDOWS = "windows", WINDOWS_TIME = "windowstime";

	/**
	 * alpha 59: CuteMouse (GPL 2, its source is in src/ctmouse), the mouse for the MS-DOS mode: Windows 95/98 has none of its own
	 * there. DBGLSET copies it into the folder of Windows and has DOSSTART.BAT load it, which Windows runs on its way to that mode
	 */
	public static final String MOUSE = "CTMOUSE.EXE", MOUSE_START = "DOSSTART.BAT";

	/**
	 * alpha 59: a CD drive for the MS-DOS mode: XCDROM (GPL 2, src/xcdrom) is the driver, DEVLOAD (GPL 2, src/devload) loads it
	 * from DOSSTART.BAT, so that CONFIG.SYS (which Windows itself starts with) stays as it is, and the MSCDEX.EXE Windows has
	 * gives it a letter. "/UX": no UltraDMA, DOSBox-X has none
	 */
	public static final String CD_DRIVER = "XCDROM.SYS", CD_LOADER = "DEVLOAD.COM";
	private static final String CD_NAME = "DBGLCD";

	/** the driver, null if it is not in this DBGL (then without) */
	private static byte[] mouseDriver() {
		return driver(MOUSE);
	}

	private static byte[] driver(String name) {
		try (java.io.InputStream in = Win9xStart.class.getResourceAsStream("/dos/" + name)) {
			return in == null ? null: in.readAllBytes();
		} catch (IOException e) {
			return null;
		}
	}

	/**
	 * What DBGLSET does with it in a Windows without the Scripting Host (else {@link #MOUSE_SCRIPT}). A second run adds nothing. The line comes last
	 * in DOSSTART.BAT, with /b: a mouse driver of the user, loaded before it, stays the only one.
	 */
	static List<String> mouseLines() {
		String driver = "%windir%\\" + MOUSE.toLowerCase(Locale.ROOT), start = "%windir%\\" + MOUSE_START.toLowerCase(Locale.ROOT);
		return List.of("if not exist a:\\" + MOUSE.toLowerCase(Locale.ROOT) + " goto mouse", "if not exist " + driver + " copy a:\\" + MOUSE.toLowerCase(Locale.ROOT) + " " + driver + " > nul", "if not exist " + driver + " goto mouse",
			"if not exist " + start + " goto addmouse", "find /i \"ctmouse\" " + start + " > nul", "if not errorlevel 1 goto mouse",
			"echo.>> " + start, // (its last line may have no end)
			":addmouse", "echo " + driver + " /b>> " + start, ":mouse");
	}

	/** the same for the CD drive, in a Windows without the Scripting Host */
	static List<String> cdLines() {
		String start = "%windir%\\" + MOUSE_START.toLowerCase(Locale.ROOT);
		List<String> lines = new ArrayList<>();
		for (String file: List.of(CD_DRIVER, CD_LOADER)) {
			String f = file.toLowerCase(Locale.ROOT);
			lines.add("if not exist %windir%\\" + f + " copy a:\\" + f + " %windir%\\" + f + " > nul");
			lines.add("if not exist %windir%\\" + f + " goto cd");
		}
		lines.addAll(List.of("if not exist " + start + " goto addcd", "find /i \"xcdrom\" " + start + " > nul", "if not errorlevel 1 goto cd", "echo.>> " + start, ":addcd"));
		for (String line: cdStart("%windir%"))
			lines.add("echo " + line + ">> " + start);
		lines.add(":cd");
		return lines;
	}

	/** the lines of DOSSTART.BAT for it */
	private static List<String> cdStart(String windir) {
		return List.of(windir + "\\" + CD_LOADER.toLowerCase(Locale.ROOT) + " /q " + windir + "\\" + CD_DRIVER.toLowerCase(Locale.ROOT) + " /d:" + CD_NAME + " /ux",
			windir + "\\command\\mscdex.exe /d:" + CD_NAME);
	}

	private Win9xStart() {
	}

	/**
	 * alpha 59: a program for Windows is started when the sound Windows starts with is over (7 seconds): one that itself starts a
	 * program for DOS stayed black before that (2026-12-28). CHOICE of the DOS of Windows waits, in a window that is not shown:
	 * the Scripting Host of Windows 98 has no WScript.Sleep
	 */
	private static final String WAIT = "choice /c:y /t:y,8 /n > nul";

	private static final String COPYING = "The setup files of Windows are now copied to drive C IN THE BACKGROUND.\n\nThis can take 1 to 2 minutes, and nothing of it can be seen.\n\n"
			+ "Please wait until the message \"Done\" appears, and do not shut Windows down before.\n\nAfterwards Windows no longer asks for its CD when drivers are installed.\n\n"
			+ "OK starts the copying at once, otherwise it starts by itself after 20 seconds.";

	private static String stem(File game) {
		String name = game.getName();
		return name.toLowerCase(Locale.ROOT).endsWith(".vhd") ? name.substring(0, name.length() - 4): name;
	}

	/** the floppy disk of a game: next to its hard disk file, named like it with "-a" */
	public static File floppyOf(File game) {
		return new File(game.getParentFile(), stem(game) + "-a.img");
	}

	/** what DBGL notes for a game, next to its hard disk file */
	public static File notesOf(File game) {
		return new File(game.getParentFile(), stem(game) + ".dbgl");
	}

	private static Properties notes(File game) {
		Properties p = new Properties();
		File f = notesOf(game);
		if (f.isFile())
			try (java.io.Reader in = Files.newBufferedReader(f.toPath(), StandardCharsets.UTF_8)) {
				p.load(in);
			} catch (IOException | IllegalArgumentException e) {
				// as if nothing was noted
			}
		return p;
	}

	/** the shortcut DBGL starts in the Windows of the game: null if not chosen yet, "" for none */
	public static String autostart(File game) {
		return notes(game).getProperty(AUTOSTART);
	}

	/** something else DBGL noted for the game, null if nothing */
	public static String note(File game, String key) {
		return notes(game).getProperty(key);
	}

	public static void setNote(File game, String key, String value) throws IOException {
		setProperty(game, key, StringUtils.defaultString(value));
	}

	public static void setAutostart(File game, String link) throws IOException {
		setProperty(game, AUTOSTART, StringUtils.defaultString(link));
	}

	/** the choice of what to start forgotten: DBGL asks again (the game was reset: nothing of it is in its Windows any more) */
	public static void forgetAutostart(File game) throws IOException {
		setProperty(game, AUTOSTART, null);
	}

	/** alpha 59: the Windows as it is now is the one the file of this game fits */
	public static void noteWindows(File game, File base) throws IOException {
		setProperty(game, WINDOWS, Win9xSetup.notedChecksum(base));
		setProperty(game, WINDOWS_TIME, String.valueOf(base.lastModified()));
	}

	static String windowsOf(File game) {
		return notes(game).getProperty(WINDOWS);
	}

	static long windowsTimeOf(File game) {
		try {
			return Long.parseLong(notes(game).getProperty(WINDOWS_TIME, "0").strip());
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	private static void setProperty(File game, String key, String link) throws IOException {
		Properties p = notes(game);
		if (link == null)
			p.remove(key);
		else
			p.setProperty(key, link);
		try (java.io.Writer out = Files.newBufferedWriter(notesOf(game).toPath(), StandardCharsets.UTF_8)) {
			p.store(out, null);
		}
	}

	/** the character set a Windows 95/98 of a language reads its scripts in (its ANSI code page) */
	public static Charset charset(String language) {
		String l = StringUtils.defaultString(language).toLowerCase(Locale.ROOT);
		String name = Set.of("pl", "cs", "sk", "sl", "hu", "hr", "ro").contains(l) ? "windows-1250"
				: Set.of("ru", "uk", "bg").contains(l) ? "windows-1251": l.equals("el") ? "windows-1253": l.equals("tr") ? "windows-1254": l.equals("he") ? "windows-1255": l.equals("ar") ? "windows-1256"
						: l.equals("th") ? "x-windows-874": l.equals("ja") ? "windows-31j": l.equals("ko") ? "x-windows-949": l.equals("zh") ? "GBK": l.equals("zh_tw") ? "Big5": "windows-1252";
		try {
			return Charset.forName(name);
		} catch (RuntimeException e) {
			return StandardCharsets.ISO_8859_1;
		}
	}

	/**
	 * Whether what is to be started is a program for DOS: a shortcut Windows keeps for such programs (.pif), a .com or .bat
	 * file, or an .exe file without the header of a program for Windows.
	 *
	 * @param link as noted for the game ("C:\\GAMES\\GO.EXE", or a shortcut)
	 */
	public static boolean isDos(File game, String link) {
		return isDosProgram(game, program(game, link).target());
	}

	/**
	 * alpha 59: what a shortcut (.lnk) starts, else the program itself. A game may put a .lnk to its program for DOS into the Start
	 * menu: that was started by DBGL like one for Windows. (Not told: a program for Windows that itself starts one for DOS.)
	 */
	static Win9x.Link program(File game, String link) {
		String l = StringUtils.defaultString(link);
		if (l.toLowerCase(Locale.ROOT).endsWith(".lnk") && (l.length() > 3)) {
			byte[] d = Win9xFiles.head(game, l.substring(3), 65536);
			Win9x.Link target = d == null ? null: Win9x.link(d);
			if (target != null)
				return target;
		}
		return new Win9x.Link(l, "");
	}

	private static boolean isDosProgram(File game, String link) {
		String lower = StringUtils.defaultString(link).toLowerCase(Locale.ROOT);
		if (lower.endsWith(".pif") || lower.endsWith(".com") || lower.endsWith(".bat"))
			return true;
		if (!lower.endsWith(".exe") || (link.length() < 4) || (link.charAt(1) != ':'))
			return false;
		byte[] head = Win9xFiles.head(game, link.substring(3), HEAD);
		long next = nextHeader(head);
		if ((head != null) && (head.length == HEAD) && (next + 0x40 > HEAD) && (next < MAX_STUB)) // a large part for DOS in front
			head = Win9xFiles.head(game, link.substring(3), (int)next + 0x40);
		return isDosExe(head);
	}

	private static final int HEAD = 4096, MAX_STUB = 16 << 20;

	/** where the header of a program for Windows would be; a program for DOS may have anything at that place; -1: nowhere */
	private static long nextHeader(byte[] head) {
		return (head == null) || (head.length < 0x40) || (head[0] != 'M') || (head[1] != 'Z') ? -1
				: (head[0x3C] & 0xFFL) | ((head[0x3D] & 0xFFL) << 8) | ((head[0x3E] & 0xFFL) << 16) | ((head[0x3F] & 0xFFL) << 24);
	}

	/**
	 * @param head the file as far as to the header of a program for Windows, or all of it. Alpha 59: without such a header it is
	 *             one for DOS, also if the place where that would be is behind the end (it was taken for one for Windows: a
	 *             small program has its own data at 3Ch). So is one with the header of a DOS extender: "LE" or "LX" (DOS/4GW), or "NE"
	 *             that names another system than Windows (its byte 36h: 2 and 4 are Windows, 0 is not told)
	 */
	public static boolean isDosExe(byte[] head) {
		if ((head == null) || (head.length < 2))
			return false; // not read: nothing to say
		int next = (int)Math.min(Integer.MAX_VALUE - 2, nextHeader(head));
		if ((next < 0) || (next + 2 > head.length))
			return true;
		if (head[next + 1] != 'E')
			return true;
		int system = next + 0x36 < head.length ? head[next + 0x36]: 0;
		return (head[next] != 'P') && ((head[next] != 'N') || ((system != 0) && (system != 2) && (system != 4)));
	}

	public static String plainQuotes(String text) {
		return text.replaceAll("\u00AB[ \u00A0\u202F]?|[ \u00A0\u202F]?\u00BB|[\u201C\u201D\u201E\u201F\u300C\u300D]", "\"").replaceAll("[\u2018\u2019\u201A\u2039\u203A]", "\u0027");
	}

	/** a text as a string of VBScript, its lines joined by vbCrLf */
	public static String vbs(String text) {
		return List.of(text.split("\\R", -1)).stream().map(l -> '"' + l.replace("\"", "\"\"") + '"').collect(Collectors.joining(" & vbCrLf & "));
	}

	/** a longer text put together in a variable, a statement for each of its lines: none gets too long for the Scripting Host */
	private static String lines(String variable, String text) {
		List<String> result = new ArrayList<>();
		for (String l: text.split("\\R", -1))
			result.add(variable + " = " + (result.isEmpty() ? "": variable + " & vbCrLf & ") + vbs(l));
		return String.join("\r\n", result);
	}

	/**
	 * The script the user runs once in the Windows of the game.
	 *
	 * @param shutdown the name of the shortcut on the desktop that shuts Windows down
	 * @param done     what the script says at its end
	 */
	public static String setupScript(String shutdown, String done) {
		return setupScript(shutdown, done, null);
	}

	/**
	 * alpha 59: also has the files of the setup of Windows copied from its CD to drive C, and tells Windows that they are there:
	 * later it wants them for each driver or part added, when the CD in the drive is that of a game. Only in the Windows itself
	 * (all games have them then), only with room for them, and not if they are there already
	 *
	 * @param copying what the script says while it copies (the box closes by itself), null: nothing is copied
	 */
	public static String setupScript(String shutdown, String done, String copying) {
		String copy = copying == null ? "": String.join("\r\n", "c = \"\"", "On Error Resume Next", "For Each d In f.Drives", "If d.DriveType = 4 Then", "If d.IsReady Then",
			"For Each e In Array(\"WIN95\", \"WIN98\")", "If f.FileExists(d.DriveLetter & \":\\\" & e & \"\\PRECOPY1.CAB\") Then", "c = d.DriveLetter & \":\\\" & e", "z = \"C:\\\" & e", "End If", "Next",
			"End If", "End If", "Next", "If c <> \"\" Then", "If Not f.FileExists(z & \"\\PRECOPY1.CAB\") And f.GetDrive(\"C:\").FreeSpace > 419430400 Then", lines("m", copying), "s.Popup m, 20, \"DBGL\", 64",
			"If Not f.FolderExists(z) Then f.CreateFolder z", "Err.Clear", "f.CopyFile c & \"\\*.*\", z & \"\\\", True",
			"If Err.Number = 0 Then s.RegWrite \"HKLM\\Software\\Microsoft\\Windows\\CurrentVersion\\Setup\\SourcePath\", z", "End If", "End If", "On Error GoTo 0", "");
		String name = shutdown.replaceAll("[\\\\/:*?\"<>|]", " ").strip();
		return String.join("\r\n", "' DBGL: sets up this Windows for games started from DBGL. To be run once in this Windows.", "Set s = CreateObject(\"WScript.Shell\")",
			"Set f = CreateObject(\"Scripting.FileSystemObject\")", "w = s.ExpandEnvironmentStrings(\"%WINDIR%\")", "Set t = f.CreateTextFile(w & \"\\" + STUB + "\", True)",
			"t.WriteLine \"On Error Resume Next\"", "t.WriteLine \"Set f = CreateObject(\"\"Scripting.FileSystemObject\"\")\"",
			"t.WriteLine \"If f.FileExists(\"\"A:\\" + RUN + "\"\") Then CreateObject(\"\"WScript.Shell\"\").Run \"\"wscript.exe A:\\" + RUN + "\"\", 1, False\"", "t.Close",
			"Set l = s.CreateShortcut(s.SpecialFolders(\"Startup\") & \"\\DBGL.lnk\")", "l.TargetPath = \"wscript.exe\"", "l.Arguments = \"\"\"\" & w & \"\\" + STUB + "\"\"\"", "l.Save",
			"Set l = s.CreateShortcut(s.SpecialFolders(\"Desktop\") & \"\\\" & " + vbs(name) + " & \".lnk\")", "l.TargetPath = \"rundll32.exe\"",
			"l.Arguments = \"shell32.dll,SHExitWindowsEx 1\"", "l.IconLocation = \"shell32.dll,27\"", "l.Save",
			// a Windows set up from the DOS of DOSBox-X (it has the script of DBGL among the files of its setup): the folder of the
			// accessories has a short name ScanDisk objects to and cannot be opened ("ZUBEH?R", a German Windows 98 SE; none in a
			// Greek and a Hungarian one, whose folders have English names). ScanDisk puts that right without a question when
			// started like this (2026-12-24); what the setup left of its own name for that folder goes if nothing is in it
			"If f.FileExists(\"" + SCRIPT_95 + "\") Or f.FileExists(\"" + SCRIPT_98 + "\") Then", // ("/n" alone starts and ends ScanDisk but does not keep it from asking what to do with a fault: that is its check box
			// "Automatically fix errors", kept in the registry - b1 03 00 00 without, b1 02 00 00 with the check mark, read in a
			// German Windows 98 SE, 2026-12-25. The script clears that bit for its run and puts back what was there; where
			// ScanDisk has never run there is no value yet, and the one without the check mark is taken for it)
			"k = \"HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Applets\\Check Drive\\Settings\"", "n = &H3B1", "On Error Resume Next", "a = s.RegRead(k)",
			"If Err.Number = 0 Then If a(3) < 128 Then n = a(0) + 256 * a(1) + 65536 * a(2) + 16777216 * a(3)", "Err.Clear", "s.RegWrite k, n And Not &H100, \"REG_BINARY\"", "On Error GoTo 0",
			"s.Run \"scandskw.exe c: /n\", 1, True", "On Error Resume Next", "s.RegWrite k, n, \"REG_BINARY\"",
			"p = s.RegRead(\"HKLM\\Software\\Microsoft\\Windows\\CurrentVersion\\ProgramFilesDir\") & \"\\!$!$!$!$.acr\"",
			"If f.FolderExists(p) Then If f.GetFolder(p).Size = 0 Then f.DeleteFolder p, True", "On Error GoTo 0", "End If", "On Error Resume Next", String.join("\r\n", MOUSE_SCRIPT), "On Error GoTo 0", copy + "MsgBox " + vbs(done) + ", 64, \"DBGL\"", "");
	}

	/** the character set the DOS of a Windows 95/98 of a language reads its batch files in (its OEM code page) */
	public static Charset oemCharset(String language) {
		String l = StringUtils.defaultString(language).toLowerCase(Locale.ROOT);
		String name = Set.of("pl", "cs", "sk", "sl", "hu", "hr", "ro").contains(l) ? "IBM852": Set.of("ru", "uk", "bg").contains(l) ? "IBM866": l.equals("el") ? "x-IBM737"
				: l.equals("tr") ? "IBM857": l.equals("he") ? "IBM862": l.equals("th") ? "x-IBM874": l.equals("ja") ? "windows-31j": l.equals("ko") ? "x-windows-949"
						: l.equals("zh") ? "GBK": l.equals("zh_tw") ? "Big5": l.equals("is") ? "IBM861": l.equals("ar") ? "US-ASCII": "IBM850";
		try {
			return Charset.forName(name);
		} catch (RuntimeException e) {
			return StandardCharsets.US_ASCII;
		}
	}

	/** a line of text for ECHO of a batch file: without the characters that mean something there */
	private static String echo(String line) {
		String plain = line.replaceAll("[%<>|&^]", " ").strip();
		return plain.isEmpty() ? "echo.": "echo " + plain;
	}

	/**
	 * The batch file the user runs once in a Windows (see {@link #SET_BAT}). What it writes: DBGLGO.BAT in the folder of
	 * Windows, and for the registry the line that has Windows start it - minimized, and through COMMAND.COM, whose window
	 * closes when it is done (the window of a batch file started by itself stays). Not tried on a Windows yet (2026-12-23).
	 *
	 * @param done what it says at its end, lines
	 */
	public static String setupBatch(String done) {
		return setupBatch(done, null);
	}

	/**
	 * The folder of the desktop below the folder of Windows, as some languages name it (German and English for sure - the
	 * others from memory, not seen; names with a space or letters of a code page are left out, a batch file tests them
	 * badly). A batch file cannot ask Windows for the folder as the script does.
	 */
	static final List<String> DESKTOPS = List.of("Desktop", "Bureau", "Escritorio", "Bureaublad", "Skrivbord", "Skrivebord", "Pulpit", "Plocha", "Asztal");

	/**
	 * As above, and the way to shut Windows down from the desktop: no shortcut, which a batch file cannot make (and one
	 * brought along would name the folder of another Windows), but a batch file of one line with the same name, copied to
	 * the desktop where its folder is one of {@link #DESKTOPS}.
	 *
	 * @param shutdown the name of that file on the desktop, null for none
	 * @param told     what the batch file says about it where it put it there (a line), null for nothing
	 */
	public static String setupBatch(String done, String told) {
		return setupBatch(done, told, null);
	}

	/**
	 * alpha 61: a text for the DOS window of a batch file, its lines broken at the width of the screen: COMMAND.COM takes at most 127
	 * characters a line. Without the last paragraph, which is about the button of the box of the script
	 */
	static List<String> echoes(String text) {
		List<String> result = new ArrayList<>();
		int last = text.lastIndexOf("\n\n");
		for (String line: (last > 0 ? text.substring(0, last): text).split("\n", -1)) {
			String rest = line.strip();
			int width = rest.chars().anyMatch(c -> c >= 0x1100) ? 36: 74; // (two bytes, and two columns, each)
			while (rest.length() > width) {
				int at = rest.lastIndexOf(' ', width);
				result.add(echo(rest.substring(0, at > 0 ? at: width)));
				rest = rest.substring(at > 0 ? at: width).strip();
			}
			result.add(echo(rest));
		}
		return result;
	}

	/** @param copying as with {@link #setupScript(String, String, String)}, null: nothing is copied */
	public static String setupBatch(String done, String told, String copying) {
		String go = "%windir%\\" + STUB_BAT, reg = "%windir%\\dbgl.reg", run = "%windir%\\dbglrun1.bat";
		List<String> lines = new ArrayList<>(List.of("@echo off", "rem DBGL: sets up this Windows for games started from DBGL. To be run once in this Windows.",
			"if exist %windir%\\wscript.exe goto wsh")); // (the script does all of it where it can)
		lines.addAll(mouseLines());
		lines.addAll(List.of("echo @echo off> " + go, "echo if not exist a:\\" + RUN_BAT.toLowerCase(Locale.ROOT) + " goto end>> " + go,
			"echo copy a:\\" + RUN_BAT.toLowerCase(Locale.ROOT) + " " + run + ">> " + go, "echo del a:\\" + RUN_BAT.toLowerCase(Locale.ROOT) + ">> " + go, "echo call " + run + ">> " + go,
			"echo :end>> " + go, "echo REGEDIT4> " + reg, "echo.>> " + reg, "echo [HKEY_LOCAL_MACHINE\\Software\\Microsoft\\Windows\\CurrentVersion\\Run]>> " + reg,
			"echo \"DBGL\"=\"start /m command.com /c " + STUB_BAT.toLowerCase(Locale.ROOT) + "\">> " + reg, "regedit /s " + reg, "echo."));
		// (no batch file on the desktop that shuts Windows down any more, alpha 58: it worked at one time and not at another -
		// the window it runs in is itself what Windows has to close - so the text points to the Start menu instead)
		// (ScanDisk once for a Windows set up from the DOS of DOSBox-X, see setupScript)
		for (String script: List.of(SCRIPT_95, SCRIPT_98))
			lines.add("if exist " + script.toLowerCase(Locale.ROOT) + " start /w scandskw c: /n");
		if (copying != null) { // alpha 59: the files of the setup of Windows onto drive C, as the script does
			lines.add("set dbglcd=");
			for (String folder: List.of("win95", "win98"))
				for (String set: List.of("dbglcd=%%d:\\" + folder, "dbglto=" + folder))
					lines.add("for %%d in (d e) do if exist %%d:\\" + folder + "\\precopy1.cab set " + set);
			lines.addAll(List.of("if \"%dbglcd%\"==\"\" goto copied", "if exist c:\\%dbglto%\\precopy1.cab goto copied"));
			lines.addAll(echoes(copying));
			lines.addAll(List.of("if not exist c:\\%dbglto%\\nul md c:\\%dbglto%",
				"copy %dbglcd%\\*.* c:\\%dbglto% > nul", "if not exist c:\\%dbglto%\\precopy1.cab goto copied", "echo REGEDIT4> " + reg, "echo.>> " + reg,
				"echo [HKEY_LOCAL_MACHINE\\Software\\Microsoft\\Windows\\CurrentVersion\\Setup]>> " + reg, "echo \"SourcePath\"=\"C:\\\\%dbglto%\">> " + reg, "regedit /s " + reg, ":copied",
				"set dbglcd=", "set dbglto=", "echo."));
		}
		for (String line: done.split("\\R"))
			lines.add(echo(line));
		if (StringUtils.isNotBlank(told))
			lines.add(echo(told));
		lines.addAll(List.of("echo.", "pause", "goto end", ":wsh", "start a:\\" + SET.toLowerCase(Locale.ROOT), ":end", "cls", "")); // (Windows 95/98 closes the window by itself if nothing is left in it)
		return String.join("\r\n", lines);
	}

	/**
	 * The batch file that starts the shortcut (or program) of the game, by START of Windows as a double click does.
	 *
	 * @param link      as noted for the game
	 * @param shortPath the same with the short names of its folders ("C:\\WINDOWS\\STARTM~1\\..."), which need no quotes and no
	 *                  letters of a code page; null if not known: the long names in quotes then
	 */
	public static String runBatch(String link, String shortPath) {
		String path = StringUtils.defaultIfBlank(shortPath, link), lower = link.toLowerCase(Locale.ROOT);
		boolean quote = (shortPath == null) && !path.matches("[A-Za-z0-9_:.~\\\\-]+");
		List<String> lines = new ArrayList<>(List.of("@echo off", "rem DBGL: starts the game of this profile. Written anew at each start."));
		lines.add(WAIT);
		int slash = path.lastIndexOf('\\');
		if (!lower.endsWith(".lnk") && !lower.endsWith(".pif") && (slash > 1)) {
			// a program itself: from its folder
			String folder = path.substring(0, slash);
			lines.addAll(List.of(folder.substring(0, 2), "cd " + (quote ? "\"": "") + (folder.length() == 2 ? "\\": folder.substring(2)) + (quote ? "\"": ""),
				START + (quote ? "\"": "") + path.substring(slash + 1) + (quote ? "\"": "")));
		} else
			lines.add(START + (quote ? "\"": "") + path + (quote ? "\"": ""));
		lines.add(LINGER);
		lines.add("");
		return String.join("\r\n", lines);
	}

	/**
	 * The name of what is put onto the desktop for a program for DOS: the name of its file without the ending, as far as any
	 * Windows can write it.
	 */
	public static String deskName(String link) {
		String name = link.substring(link.lastIndexOf('\\') + 1);
		name = name.contains(".") ? name.substring(0, name.lastIndexOf('.')): name;
		return name.matches("[A-Za-z0-9 _-]+") ? name.strip(): "Game";
	}

	/**
	 * A program for DOS is not started by DBGL (alpha 58): one that Windows runs in the MS-DOS mode cannot start while
	 * anything else runs, the window of DBGLGO.BAT included, and that window ending at once made "Winoldap" fail (a German
	 * Windows 95 C, 2026-12-24). The script puts a shortcut to it onto the desktop instead: to START of Windows with the
	 * folder of the program as the one it works in (see {@link #runScript}), or a copy of the shortcut Windows keeps (.pif).
	 */
	public static String deskScript(String link) {
		return deskScript(link, List.of());
	}

	/** @param before the names of the shortcut for the MS-DOS mode, if that was chosen before: it goes */
	static String deskScript(String link, java.util.Collection<String> before) {
		String lower = link.toLowerCase(Locale.ROOT), name = deskName(link);
		List<String> lines = new ArrayList<>(List.of("' DBGL: puts a shortcut to the program for DOS of this profile onto the desktop. Written anew at each start.", ONCE[0], ONCE[1], ONCE[2],
			"Set s = CreateObject(\"WScript.Shell\")", "Set f = CreateObject(\"Scripting.FileSystemObject\")", "d = s.SpecialFolders(\"Desktop\")", "On Error Resume Next"));
		if (lower.endsWith(".pif"))
			lines.add("f.CopyFile " + vbs(link) + ", d & \"\\\", True");
		else if (lower.endsWith(".lnk")) // (not over one the game put there itself)
			lines.add("f.CopyFile " + vbs(link) + ", d & \"\\\", False");
		else {
			String folder = link.substring(0, link.lastIndexOf('\\'));
			lines.addAll(List.of("Set l = s.CreateShortcut(d & " + vbs("\\" + name + ".lnk") + ")", "l.TargetPath = s.ExpandEnvironmentStrings(\"%WINDIR%\") & \"\\COMMAND\\START.EXE\"",
				"l.Arguments = " + vbs("\"" + link + "\""), "l.WorkingDirectory = " + vbs(folder.length() == 2 ? folder + "\\": folder), "l.WindowStyle = 7", "l.Save"));
		}
		for (String old: before)
			lines.add("f.DeleteFile d & " + vbs("\\" + old + ".pif") + ", True");
		lines.add("");
		return String.join("\r\n", lines);
	}

	/** alpha 59: the shortcut that starts a program for DOS in the MS-DOS mode (see {@link PifFile}), and whether the user wants it */
	public static final String DOS_PIF = "DBGLDOS.PIF";
	private static final String DOS_MODE = "msdosmode";

	/** on unless the user does not want it: the mouse works there, and Windows does not get in the way of the game */
	public static boolean isDosMode(File game) {
		return !"false".equals(note(game, DOS_MODE));
	}

	/** whether a profile (with its configuration read) has a CD, as an image or a folder */
	public static boolean hasCd(org.dbgl.model.aggregate.Profile profile) {
		return hasCd(profile.getNettoMountingPoints(), StringUtils.join(profile.getConfiguration().getAutoexec().getCustomSections(), "\n"));
	}

	private static final java.util.regex.Pattern CD = java.util.regex.Pattern.compile("(?im)^(?!\\s*(?:rem\\s|imgmount\\s+\\S+\\s+empty\\b)).*(?:\\s-t\\s+(?:iso|cdrom)\\b"
			// without -t, as DBGL writes it itself: by the ending of the file, as DOSBox-X does
			+ "|\\bimgmount\\s+[a-z]\\s(?!.*\\s-t\\s).*\\.(?:iso|cue|bin|gog|ins|inst|game|toast|cdr|chd|mds|mdf|ccd)\"?(?:\\s|$))");

	/** @param own the lines of the user */
	static boolean hasCd(java.util.List<org.dbgl.model.conf.mount.Mount> mounts, String own) {
		return mounts.stream().anyMatch(m -> !m.isUnmounted() && CD.matcher(m.toString()).find()) || CD.matcher(StringUtils.defaultString(own)).find();
	}

	public static void setDosMode(File game, boolean on) throws IOException {
		setNote(game, DOS_MODE, String.valueOf(on));
	}

	/** in the notes of a game: the name DBGL gave that shortcut last, to take it away when the profile gets another title */
	private static final String DOS_NAME = "msdosshortcut";
	/** the same for the shortcut (or batch file) without the MS-DOS mode, without its ending */
	private static final String DESK_NAME = "dosshortcut";
	private static final int NAME_MAX = 60;

	/**
	 * alpha 59: what DBGL put onto the desktop for a program for DOS goes, once another one is to be started, or none.
	 *
	 * @param pif  the name of that for the MS-DOS mode, null for none
	 * @param desk that of the other, null for none; it goes only if it is that of DBGL (it starts START.EXE)
	 */
	static String cleanScript(String pif, String desk) {
		if ((pif == null) && (desk == null))
			return "";
		List<String> lines = new ArrayList<>(List.of("On Error Resume Next", "Set s = CreateObject(\"WScript.Shell\")", "Set f = CreateObject(\"Scripting.FileSystemObject\")", "d = s.SpecialFolders(\"Desktop\")"));
		if (pif != null)
			lines.add("f.DeleteFile d & " + vbs("\\" + pif + ".pif") + ", True");
		if (desk != null)
			lines.addAll(List.of("t = \"\"", "o = d & " + vbs("\\" + desk + ".lnk"), "If f.FileExists(o) Then", "t = UCase(s.CreateShortcut(o).TargetPath)", "End If",
				"If Right(t, 10) = \"\\START.EXE\" Then", "f.DeleteFile o, True", "End If"));
		lines.add("");
		return String.join("\r\n", lines);
	}

	static String cleanBatch(String pif, String desk) {
		StringBuilder lines = new StringBuilder();
		for (String desktop: DESKTOPS)
			for (String name: new String[] {pif == null ? null: pif + ".pif", desk == null ? null: desk + ".bat"})
				if (name != null)
					lines.append("if exist \"%windir%\\").append(desktop).append('\\').append(name).append("\" del \"%windir%\\").append(desktop).append('\\').append(name).append("\"\r\n");
		return lines.toString();
	}

	/** a name noted, null if there is none, or none the Windows can show */
	private static String noted(File game, String key, String language) {
		String name = note(game, key);
		return StringUtils.isNotBlank(name) && shown(name, language) ? name: null;
	}

	/**
	 * Its name on the desktop: the title of the profile, else that of the program; not that of a shortcut the game may have put
	 * there itself.
	 *
	 * @param language of the Windows, for the characters it can show; blank: not known
	 */
	public static String dosModeName(String title, String link, String language) {
		String name = plainQuotes(StringUtils.defaultString(title)).replaceAll("[\\\\/:*?\"<>|%\\p{Cntrl}]", " ").replaceAll(" {2,}", " ").strip();
		if (!shown(name, language))
			name = java.text.Normalizer.normalize(name.replace("\u00DF", "ss"), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
		name = StringUtils.left(name, NAME_MAX).strip();
		return (name.isEmpty() || !shown(name, language) ? deskName(link): name) + " (MS-DOS)";
	}

	private static boolean shown(String name, String language) {
		return name.chars().allMatch(c -> (c >= 32) && (c < 127))
				|| (StringUtils.isNotBlank(language) && charset(language).newEncoder().canEncode(name) && oemCharset(language).newEncoder().canEncode(name));
	}

	/** the names such a shortcut may have there from before */
	private static java.util.Set<String> dosModeNames(File game, String title, String link, String language) {
		java.util.Set<String> names = new java.util.LinkedHashSet<>(List.of(dosModeName(title, link, language), dosModeName(null, link, language)));
		String last = note(game, DOS_NAME);
		if (StringUtils.isNotBlank(last) && shown(last, language))
			names.add(last);
		return names;
	}

	/** null if there can be none: then the shortcut as before */
	static byte[] dosModePif(File game, String name, String link) {
		String title = java.text.Normalizer.normalize(name.replace("\u00DF", "ss"), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", ""); // (it holds plain letters only)
		Win9x.Link program = program(game, link);
		if (!program.target().equals(link) && !program.target().toLowerCase(Locale.ROOT).endsWith(".pif"))
			return PifFile.msdosMode(title, shortPath(game, program.target()), program.parameters());
		return dosModePif(game, title, program.target(), shortPath(game, program.target()));
	}

	private static byte[] dosModePif(File game, String title, String link, String shortPath) {
		return link.toLowerCase(Locale.ROOT).endsWith(".pif") ? PifFile.withMsdosMode((link.length() > 3) ? Win9xFiles.head(game, link.substring(3), 65536): null): PifFile.msdosMode(title, shortPath);
	}

	/** the same as {@link #mouseLines()} for the script: no second run of DBGLSET is needed in a Windows set up by an older DBGL */
	private static final List<String> MOUSE_SCRIPT = List.of("w = s.ExpandEnvironmentStrings(\"%WINDIR%\")", "If f.FileExists(\"A:\\" + MOUSE + "\") Then",
		"If Not f.FileExists(w & \"\\" + MOUSE + "\") Then f.CopyFile \"A:\\" + MOUSE + "\", w & \"\\" + MOUSE + "\"", "b = \"\"", "If f.FileExists(w & \"\\" + MOUSE_START + "\") Then",
		"Set t = f.OpenTextFile(w & \"\\" + MOUSE_START + "\", 1)", "b = t.ReadAll", "t.Close", "End If", "If InStr(UCase(b), \"CTMOUSE\") = 0 Then",
		"Set t = f.OpenTextFile(w & \"\\" + MOUSE_START + "\", 8, True)", "t.WriteLine \"\"", "t.WriteLine w & \"\\ctmouse.exe /b\"", "t.Close", "End If", "End If");

	/** the same for the CD drive, see {@link #CD_DRIVER} */
	private static List<String> cdScript() {
		List<String> lines = new ArrayList<>();
		lines.add("w = s.ExpandEnvironmentStrings(\"%WINDIR%\")");
		for (String file: List.of(CD_DRIVER, CD_LOADER))
			lines.add("If Not f.FileExists(w & \"\\" + file + "\") Then f.CopyFile \"A:\\" + file + "\", w & \"\\" + file + "\"");
		lines.addAll(List.of("If f.FileExists(w & \"\\" + CD_DRIVER + "\") And f.FileExists(w & \"\\" + CD_LOADER + "\") Then", "b = \"\"", "If f.FileExists(w & \"\\" + MOUSE_START + "\") Then",
			"Set t = f.OpenTextFile(w & \"\\" + MOUSE_START + "\", 1)", "b = t.ReadAll", "t.Close", "End If", "If InStr(UCase(b), \"XCDROM\") = 0 Then",
			"Set t = f.OpenTextFile(w & \"\\" + MOUSE_START + "\", 8, True)", "t.WriteLine \"\""));
		for (String line: cdStart("\0"))
			lines.add("t.WriteLine " + ("\"" + line + "\"").replace("\0", "\" & w & \"").replace("\"\" & ", ""));
		lines.addAll(List.of("t.Close", "End If", "End If"));
		return lines;
	}

	/** sets up the mouse and puts it onto the desktop; the shortcut DBGL put there before for this program goes (only that one: it starts START.EXE) */
	public static String dosModeScript(String link, String name, java.util.Collection<String> before, boolean cd) {
		return String.join("\r\n", "' DBGL: puts a shortcut to the program for DOS of this profile onto the desktop. Written anew at each start.", ONCE[0], ONCE[1], ONCE[2],
			"Set s = CreateObject(\"WScript.Shell\")", "Set f = CreateObject(\"Scripting.FileSystemObject\")", "d = s.SpecialFolders(\"Desktop\")", "On Error Resume Next", String.join("\r\n", MOUSE_SCRIPT) + (cd ? "\r\n" + String.join("\r\n", cdScript()): ""),
			"f.CopyFile \"A:\\" + DOS_PIF + "\", d & " + vbs("\\" + name + ".pif") + ", True", before.stream().filter(n -> !n.equalsIgnoreCase(name)).map(n -> "f.DeleteFile d & " + vbs("\\" + n + ".pif") + ", True\r\n").collect(Collectors.joining()) + "t = \"\"", "o = d & " + vbs("\\" + deskName(link) + ".lnk"), "If f.FileExists(o) Then",
			"t = UCase(s.CreateShortcut(o).TargetPath)", "End If", "If Right(t, 10) = \"\\START.EXE\" Then", "f.DeleteFile o, True", "End If", "");
	}

	public static String dosModeBatch(String link, String name, java.util.Collection<String> before, boolean cd) {
		List<String> lines = new ArrayList<>(List.of("@echo off", "rem DBGL: puts a shortcut to the program for DOS of this profile onto the desktop."));
		lines.addAll(mouseLines());
		if (cd)
			lines.addAll(cdLines());
		for (String desktop: DESKTOPS) {
			String on = "%windir%\\" + desktop + "\\";
			lines.add("if exist " + on + "nul copy a:\\" + DOS_PIF.toLowerCase(Locale.ROOT) + " \"" + on + name + ".pif\" > nul");
			for (String n: before)
				if (!n.equalsIgnoreCase(name))
					lines.add("if exist \"" + on + n + ".pif\" del \"" + on + n + ".pif\"");
			lines.add("if exist \"" + on + deskName(link) + ".bat\" del \"" + on + deskName(link) + ".bat\"");
		}
		lines.add("");
		return String.join("\r\n", lines);
	}

	/** the same without the Scripting Host: DBGLDOS.BAT of the floppy disk copied onto the desktop, under the name of the program */
	public static String deskBatch(String link) {
		return deskBatch(link, List.of());
	}

	static String deskBatch(String link, java.util.Collection<String> before) {
		List<String> lines = new ArrayList<>(List.of("@echo off", "rem DBGL: puts a batch file that starts the program for DOS of this profile onto the desktop."));
		for (String desktop: DESKTOPS)
			lines.add("if exist %windir%\\" + desktop + "\\nul copy a:\\" + DOS_BAT.toLowerCase(Locale.ROOT) + " \"%windir%\\" + desktop + "\\" + deskName(link) + ".bat\" > nul");
		for (String desktop: DESKTOPS)
			for (String old: before) {
				String pif = "\"%windir%\\" + desktop + "\\" + old + ".pif\"";
				lines.add("if exist " + pif + " del " + pif);
			}
		lines.add("");
		return String.join("\r\n", lines);
	}

	/** the batch file on the desktop: the program in its own window, from its folder; a shortcut by START */
	public static String dosBatch(String link, String shortPath) {
		String path = StringUtils.defaultIfBlank(shortPath, link), lower = link.toLowerCase(Locale.ROOT);
		boolean quote = (shortPath == null) && !path.matches("[A-Za-z0-9_:.~\\\\-]+");
		String q = quote ? "\"": "";
		List<String> lines = new ArrayList<>(List.of("@echo off"));
		int slash = path.lastIndexOf('\\');
		if (!lower.endsWith(".pif") && !lower.endsWith(".lnk") && (slash > 1)) {
			String folder = path.substring(0, slash);
			lines.addAll(List.of(folder.substring(0, 2), "cd " + q + (folder.length() == 2 ? "\\": folder.substring(2)) + q, q + path.substring(slash + 1) + q));
		} else
			lines.add(START + q + path + q);
		lines.add("");
		return String.join("\r\n", lines);
	}

	/**
	 * A path in the Windows of a game with the short names of its folders and file, as DOS names them; null if the path
	 * is not on drive C of that hard disk file or cannot be followed.
	 */
	public static String shortPath(File game, String path) {
		if ((game == null) || (path == null) || (path.length() < 4) || !path.substring(0, 3).equalsIgnoreCase("C:\\"))
			return null;
		try {
			BlockDevice disk = VhdDisk.open(game);
			try {
				FatLfnDirectory dir = new FatFileSystem(disk).getRoot();
				StringBuilder shortened = new StringBuilder("C:");
				String[] parts = path.substring(3).split("\\\\");
				for (int i = 0; i < parts.length; i++) {
					FatLfnDirectoryEntry e = (dir == null) ? null: Win9x.find(dir, parts[i]);
					if (e == null)
						return null;
					shortened.append('\\').append(Win9x.shortName(e).toUpperCase(Locale.ROOT));
					dir = (i < parts.length - 1) && e.isDirectory() ? e.getDirectory(): null;
				}
				return shortened.toString().matches("[A-Z0-9_:.~!#$&'()@^`{}\\\\-]+") ? shortened.toString(): null;
			} finally {
				disk.close();
			}
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}

	/**
	 * The first lines of the script that starts the game: it takes itself off the floppy disk, so that it runs once for each
	 * start of the profile - a Windows that starts again in the same run (a game for the MS-DOS mode ends in a restart of
	 * Windows; a restart asked for by an installation) comes up to its desktop and does not start the game again.
	 */
	private static final String[] ONCE = {"On Error Resume Next", "CreateObject(\"Scripting.FileSystemObject\").DeleteFile WScript.ScriptFullName, True", "On Error GoTo 0"};

	private static final String WAITING = "On Error Resume Next\r\nCreateObject(\"WScript.Shell\").Run \"command.com /c " + WAIT + "\", 0, True\r\nOn Error GoTo 0";

	/** the script that starts the shortcut (or program) of the game */
	public static String runScript(String link) {
		String lower = link.toLowerCase(Locale.ROOT);
		if (!lower.endsWith(".lnk") && !lower.endsWith(".pif") && (link.lastIndexOf('\\') > 1)) {
			// a program itself: started by START of Windows, as a double click on it in its folder does, from a shortcut to START
			// that makes the folder of the program the one it works in. No shortcut to the program itself: Windows keeps what it
			// was told about a program for DOS (the MS-DOS mode) in a shortcut it makes itself next to the program, and did not
			// do so with one DBGL had made (a trial of 2026-12-21)
			String folder = link.substring(0, link.lastIndexOf('\\'));
			return String.join("\r\n", "' DBGL: starts the game of this profile. Written anew at each start.", ONCE[0], ONCE[1], ONCE[2], WAITING, "Set s = CreateObject(\"WScript.Shell\")",
				"Set f = CreateObject(\"Scripting.FileSystemObject\")", "w = s.ExpandEnvironmentStrings(\"%WINDIR%\")", "n = w & \"\\DBGLRUN.lnk\"",
				"If f.FileExists(n) Then f.DeleteFile n, True", "Set l = s.CreateShortcut(n)", "l.TargetPath = w & \"\\COMMAND\\START.EXE\"", "l.Arguments = " + vbs("\"" + link + "\""),
				"l.WorkingDirectory = " + vbs(folder.length() == 2 ? folder + "\\": folder), "l.WindowStyle = 7", "l.Save", "If Not f.FileExists(n) Then n = w & \"\\DBGLRUN.pif\"",
				"s.Run \"\"\"\" & n & \"\"\"\", 1, False", "");
		}
		return String.join("\r\n", "' DBGL: starts the game of this profile. Written anew at each start.", ONCE[0], ONCE[1], ONCE[2], WAITING, "CreateObject(\"WScript.Shell\").Run \"\"\"\" & " + vbs(link) + " & \"\"\"\", 1, False", "");
	}

	/**
	 * The floppy disk of a game, written anew.
	 *
	 * @param link     the shortcut to start, null or empty for none (Windows comes up to its desktop)
	 * @param language of the Windows, for the characters of its scripts
	 * @param texts    {name of the shortcut that shuts Windows down, what the setup says at its end}, in the language of
	 *                 DBGL; if that Windows cannot show one of them, both in English
	 */
	public static void writeFloppy(File game, String link, String language, String[] texts) throws IOException {
		writeFloppy(game, link, language, texts, null, false);
	}

	/**
	 * @param title of the profile, for the name of the shortcut to a program for DOS
	 * @param cd    whether the profile has a CD: the MS-DOS mode gets a drive for it then
	 */
	public static void writeFloppy(File game, String link, String language, String[] texts, String title, boolean cd) throws IOException {
		Charset cs = charset(language);
		// plain quotation marks: the message boxes of Windows 95/98 show the typographic ones as bars
		String shutdown = plainQuotes(texts[0]), done = plainQuotes(texts[1]);
		// alpha 59: the files of the setup are copied in the Windows itself only, not in that of a game (each would have them again)
		String copying = !game.getName().equalsIgnoreCase(Win9xSetup.BASE) ? null: texts.length > 3 ? plainQuotes(texts[3]): COPYING;
		if ((copying != null) && (StringUtils.isBlank(language) || !cs.newEncoder().canEncode(copying) || !oemCharset(language).newEncoder().canEncode(copying)))
			copying = COPYING;
		// in English where the language of that Windows is not known (its characters may be others than those of DBGL's
		// language) or cannot show one of the texts
		if (StringUtils.isBlank(language) || !cs.newEncoder().canEncode(shutdown) || !cs.newEncoder().canEncode(done)) {
			shutdown = "Shut down Windows";
			done = "Done.\n\nDBGL is set up in this Windows.\n\nFrom now on DBGL starts the game by itself.\nTo shut Windows down use \"" + shutdown + "\" on the desktop.";
		}
		// the same for the batch file, in the characters of the DOS of that Windows: what it says is the text above without
		// its last line (the shortcut on the desktop, which a batch file cannot make)
		Charset oem = oemCharset(language);
		// (instead of that line: Windows is shut down by its Start menu)
		String said = done.contains("\n") ? done.substring(0, done.lastIndexOf('\n')).strip(): done, told = (texts.length > 2) ? plainQuotes(texts[2]): "";
		if (StringUtils.isBlank(language) || StringUtils.isBlank(told) || !oem.newEncoder().canEncode(said) || !oem.newEncoder().canEncode(told)) {
			said = "Done.\n\nDBGL is set up in this Windows.\n\nFrom now on DBGL starts the game by itself.";
			told = "To shut Windows down, use the Start menu.";
		}
		Map<String, byte[]> files = new LinkedHashMap<>();
		files.put(SET_BAT, setupBatch(said, told, copying).getBytes(oem));
		files.put(SET, setupScript(shutdown, done, copying).getBytes(cs));
		String oldPif = noted(game, DOS_NAME, language), oldDesk = noted(game, DESK_NAME, language);
		if ("".equals(link) && ((oldPif != null) || (oldDesk != null))) { // "none" chosen (null: Windows alone, for its settings)
			files.put(RUN, ("' DBGL: takes the shortcut to the program for DOS chosen before off the desktop.\r\n" + String.join("\r\n", ONCE) + "\r\n" + cleanScript(oldPif, oldDesk)).getBytes(cs));
			String batch = "@echo off\r\n" + cleanBatch(oldPif, oldDesk);
			files.put(RUN_BAT, batch.getBytes(oem.newEncoder().canEncode(batch) ? oem: StandardCharsets.ISO_8859_1));
		}
		if (StringUtils.isNotBlank(link)) {
			boolean dos = isDos(game, link);
			String shortPath = shortPath(game, link);
			byte[] pif = dos && isDosMode(game) ? dosModePif(game, dosModeName(title, link, language), link): null;
			String name = dosModeName(title, link, language);
			java.util.Set<String> names = dosModeNames(game, title, link, language);
			// what is left there of another program chosen before
			String pifGone = dos ? null: oldPif, deskGone = dos && (pif == null) && deskName(link).equalsIgnoreCase(oldDesk) ? null: oldDesk;
			byte[] cdDriver = (pif != null) && cd ? driver(CD_DRIVER): null, cdLoader = cdDriver == null ? null: driver(CD_LOADER);
			boolean withCd = cdLoader != null;
			files.put(RUN, ((pif != null ? dosModeScript(link, name, names, withCd): dos ? deskScript(link, names): runScript(link)) + cleanScript(pifGone, deskGone)).getBytes(cs));
			String batch = (pif != null ? dosModeBatch(link, name, names, withCd): dos ? deskBatch(link, names): runBatch(link, shortPath)) + cleanBatch(pifGone, deskGone);
			files.put(RUN_BAT, batch.getBytes(oem.newEncoder().canEncode(batch) ? oem: StandardCharsets.ISO_8859_1));
			if (pif != null) {
				files.put(DOS_PIF, pif);
				if (withCd) {
					files.put(CD_DRIVER, cdDriver);
					files.put(CD_LOADER, cdLoader);
				}
				if (!name.equals(note(game, DOS_NAME)))
					setNote(game, DOS_NAME, name);
			} else if (dos) {
				if (!deskName(link).equals(note(game, DESK_NAME)))
					setNote(game, DESK_NAME, deskName(link));
				String own = dosBatch(link, shortPath);
				files.put(DOS_BAT, own.getBytes(oem.newEncoder().canEncode(own) ? oem: StandardCharsets.ISO_8859_1));
			}
		}
		byte[] mouse = mouseDriver();
		if (mouse != null)
			files.put(MOUSE, mouse);
		File floppy = floppyOf(game), part = new File(floppy.getPath() + ".part");
		Files.write(part.toPath(), FloppyWriter.fat12(files, "DBGL", Set.of(SET)));
		Files.move(part.toPath(), floppy.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
	}

	/** the line of a profile that puts the floppy disk of the game into drive A */
	public static String mountLine(String floppy) {
		return "imgmount a \"" + floppy + "\" -t floppy";
	}

	/** whether the profile has the floppy disk of its game in drive A (profiles from before DBGL wrote one have not) */
	public static boolean mountsFloppy(org.dbgl.model.aggregate.Profile profile, File game) {
		try {
			File floppy = floppyOf(game).getCanonicalFile();
			for (org.dbgl.model.conf.mount.Mount m: profile.getNettoMountingPoints())
				if ((m instanceof org.dbgl.model.conf.mount.ImageMount im) && !m.isUnmounted() && (Character.toUpperCase(m.getDrive()) == 'A'))
					for (File f: im.getCanonicalImgPaths())
						if (f.getCanonicalFile().equals(floppy))
							return true;
		} catch (IOException | RuntimeException e) {
			// not to be told: as if not
		}
		return false;
	}

	/** the texts of the setup script in the language of DBGL: the name of the shortcut that shuts Windows down, and what the script says at its end */
	public static String language(File game) {
		return Win9xSetup.info(new File(game.getParentFile(), Win9xSetup.BASE))[1];
	}

	public static String[] texts() {
		return texts(org.dbgl.service.TextService.getInstance());
	}

	/** the languages DBGL has texts in, by the codes the CDs of Windows are told apart with ("pt": Portugal, served by the Brazilian texts) */
	private static final Map<String, Locale> BUNDLES = Map.ofEntries(Map.entry("de", Locale.GERMAN), Map.entry("ar", Locale.of("ar")), Map.entry("da", Locale.of("da")),
		Map.entry("el", Locale.of("el")), Map.entry("es", Locale.of("es")), Map.entry("fi", Locale.of("fi")), Map.entry("fr", Locale.FRENCH), Map.entry("it", Locale.ITALIAN),
		Map.entry("ko", Locale.KOREAN), Map.entry("nl", Locale.of("nl")), Map.entry("pl", Locale.of("pl")), Map.entry("pt_BR", Locale.of("pt", "BR")), Map.entry("pt", Locale.of("pt", "BR")),
		Map.entry("ru", Locale.of("ru")), Map.entry("sk", Locale.of("sk")), Map.entry("sl", Locale.of("sl")), Map.entry("sv", Locale.of("sv")), Map.entry("zh", Locale.of("zh")),
		Map.entry("zh_TW", Locale.of("zh", "TW")));

	/**
	 * The texts in the language of the Windows they are shown in, where DBGL has them (a Spanish Windows of a German DBGL
	 * said them in German); else in English, as with a language that is not known.
	 */
	public static String[] texts(String language) {
		return texts(org.dbgl.service.TextService.of(BUNDLES.getOrDefault(StringUtils.defaultString(language), Locale.ENGLISH)));
	}

	private static String[] texts(org.dbgl.service.ITextService text) {
		String shutdown = text.get("dialog.win9xstart.shutdown");
		return new String[] {shutdown, text.get("dialog.win9xstart.setupdone", new Object[] {shutdown}), text.get("dialog.win9xstart.shutdownhint"),
				text.get("dialog.win9xstart.copying")};
	}

	/**
	 * Before a profile starts: if it is a game on a Windows 95/98 with its floppy disk in drive A, the disk is written anew -
	 * with the program to start, or without for "Run setup". A disk that cannot be written (the game still runs) stays.
	 */
	public static void prepare(org.dbgl.model.aggregate.Profile profile, boolean play) {
		File game = Win9xSetup.gameOf(profile);
		if ((game == null) || !mountsFloppy(profile, game))
			return;
		try {
			writeFloppy(game, play ? autostart(game): null, language(game), texts(language(game)), profile.getTitle(), hasCd(profile));
		} catch (IOException | RuntimeException e) {
			// the disk as it was
		}
	}

	/**
	 * Whether DBGLSET was run in the Windows of a hard disk file - that of a game, or the one games are built on (they
	 * all have it then): its script is in the folder of Windows.
	 */
	public static boolean isSetUp(File image) {
		try {
			BlockDevice disk = VhdDisk.open(image);
			try {
				FatLfnDirectory root = new FatFileSystem(disk).getRoot();
				FatLfnDirectoryEntry win = Win9x.find(root, Win9x.windowsDir(root));
				return (win != null) && win.isDirectory() && ((Win9x.find(win.getDirectory(), STUB) != null) || (Win9x.find(win.getDirectory(), STUB_BAT) != null));
			} finally {
				disk.close();
			}
		} catch (IOException | RuntimeException e) {
			return false;
		}
	}

	/**
	 * alpha 59: an empty CD drive for a game that has no CD: Windows only knows the drives there are when it starts, so that a CD
	 * can be put in later by the menu of DOSBox-X. (The line of the guide of DOSBox-X for Windows 98.) null if the profile has a
	 * CD or something else in drive D.
	 */
	public static String emptyCdLine(org.dbgl.model.aggregate.Profile profile) {
		for (org.dbgl.model.conf.mount.Mount m: profile.getNettoMountingPoints())
			if (!m.isUnmounted() && (Character.toUpperCase(m.getDrive()) != 'A') && (Character.toUpperCase(m.getDrive()) != 'C'))
				return null;
		if (StringUtils.join(profile.getConfiguration().getAutoexec().getCustomSections(), "\n").toLowerCase(Locale.ROOT).contains("imgmount d"))
			return null; // by a line of the user
		return "imgmount d empty -t iso -ide 2m";
	}

	/** the lines that put the floppy disk of a Windows itself into drive A, whatever was there (the floppy the CD started from) */
	public static List<String> baseMountLines(String floppy) {
		return List.of("imgmount -u a", mountLine(floppy));
	}

	/**
	 * Lines put into the part of a profile of a Windows itself where it starts the hard disk: right after the label of the
	 * lines of the installation (Win9xSetup.installLines) while it has them, else at the end.
	 */
	public static String afterHdLabel(String custom, String lines, String eol) {
		String c = StringUtils.defaultString(custom), label = ":" + Win9xSetup.HD_LABEL;
		int at = c.lastIndexOf(label);
		if (at >= 0)
			return c.substring(0, at + label.length()) + eol + lines + c.substring(at + label.length());
		return StringUtils.isBlank(c) ? lines: c + eol + lines;
	}

	/** what DBGL knows of the Windows of a game by looking into its hard disk file */
	public record Inside(boolean setUp, String windir, List<Win9x.Shortcut> shortcuts, List<String> programs) {

		/** a shortcut as Windows names its file */
		public String link(Win9x.Shortcut s) {
			return "C:\\" + windir + "\\" + (s.folder().isEmpty() ? "": s.folder() + "\\") + s.name() + ".lnk";
		}
	}

	/**
	 * alpha 59: what the user is to be asked about before this profile starts: a game on a Windows 95/98 whose program to start
	 * was not chosen yet, with shortcuts or programs of its own by now; null if there is nothing to ask. Also where DBGLSET was
	 * not run yet: the window says so and how, which is what the user needs to know then.
	 */
	public static Inside toChooseFrom(org.dbgl.model.aggregate.Profile prof) {
		File game = Win9xSetup.gameOf(prof);
		if ((game == null) || !mountsFloppy(prof, game) || (autostart(game) != null))
			return null;
		Inside inside = inside(game);
		return (inside != null) && (!inside.shortcuts().isEmpty() || !inside.programs().isEmpty()) ? inside: null;
	}

	/**
	 * Looks into the Windows of a game: whether DBGLSET was run in it (its script is in the Windows folder), and the
	 * shortcuts the game added to those of the Windows it is built on (the candidates for "start this program").
	 *
	 * @return null if the file cannot be read
	 */
	public static Inside inside(File game) {
		Win9x.Report mine = Win9x.read(game);
		if (mine == null)
			return null;
		String windir = "WINDOWS";
		boolean setUp = false;
		try {
			BlockDevice disk = VhdDisk.open(game);
			try {
				FatLfnDirectory root = new FatFileSystem(disk).getRoot();
				windir = Win9x.windowsDir(root);
				FatLfnDirectoryEntry win = Win9x.find(root, windir);
				setUp = (win != null) && win.isDirectory() && ((Win9x.find(win.getDirectory(), STUB) != null) || (Win9x.find(win.getDirectory(), STUB_BAT) != null));
			} finally {
				disk.close();
			}
		} catch (IOException | RuntimeException e) {
			// as far as it was read
		}
		Set<String> ofWindows = new java.util.HashSet<>();
		File base = new File(game.getParentFile(), Win9xSetup.BASE);
		Win9x.Report windows = Win9xSetup.isBase(base) ? Win9x.read(base): null;
		if (windows != null)
			windows.shortcuts().forEach(s -> ofWindows.add((s.folder() + '\\' + s.name()).toLowerCase(Locale.ROOT)));
		List<Win9x.Shortcut> own = new ArrayList<>();
		for (Win9x.Shortcut s: mine.shortcuts())
			if (!s.startup() && !ofWindows.contains((s.folder() + '\\' + s.name()).toLowerCase(Locale.ROOT)) && !s.target().toLowerCase(Locale.ROOT).contains("rundll32"))
				own.add(s);
		// and the programs it added outside the folder of Windows: a game copied into its Windows has no shortcut
		List<String> programs = new ArrayList<>();
		try {
			for (Win9xFiles.Entry e: Win9xFiles.own(game)) {
				String lower = e.path().toLowerCase(Locale.ROOT);
				if (e.added() && !e.inWindows() && (lower.endsWith(".exe") || lower.endsWith(".com") || lower.endsWith(".bat")) && (programs.size() < 300))
					programs.add("C:\\" + e.path());
			}
		} catch (IOException | RuntimeException e) {
			// then only the shortcuts
		}
		return new Inside(setUp, windir, own, programs);
	}
}
