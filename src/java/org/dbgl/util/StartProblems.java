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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.gui.DosboxStatusWindow;


/**
 * Alpha 60: why a game did not start: how DOSBox ended at the last start of each profile (kept while DBGL runs) and what that
 * most likely means. What is wrong with the profile itself is told by {@link ProfileFindings}.
 */
public final class StartProblems {

	/** the last start of a profile: how long DOSBox ran, its exit code and what it said */
	public record Start(String commandLine, List<String> lines, int exitCode, long millis) {

		/** ended within moments, or with an error */
		public boolean failed() {
			return quick() || (exitCode != 0);
		}

		public boolean quick() {
			return millis < DosboxStatusWindow.QUICK_EXIT_MILLIS;
		}
	}

	/** the key of a cause (dialog.startproblem.*) and what it names */
	public record Cause(String key, List<String> args) {
	}

	private static final int MAX_STARTS = 30, MAX_NAMED = 300;
	private static final Map<Integer, Start> STARTS = new LinkedHashMap<>();

	/** DOSBox: "Exit to error: ...", DOSBox Staging: "ABORT: ...", DOSBox-X: "E_Exit: ..." */
	private static final Pattern ABORTED = Pattern.compile("(?:Exit to error|E_Exit|ABORT)\\s*:\\s*(\\S.*)");
	/** Linux: "error while loading shared libraries: libX.so.1: cannot open ...", macOS: "Library not loaded: /x/libX.dylib" */
	private static final Pattern LIBRARY = Pattern.compile("(?:error while loading shared libraries|Library not loaded)\\s*:\\s*([^:\\s]+)");
	private static final Pattern NO_WINDOW = Pattern.compile("(?i)(?:could ?n[o']t|cannot|can't|unable to|failed to|failed|error)\\b.{0,40}\\b(?:init\\w*|creat\\w*|open\\w*|set\\w*)\\b.{0,30}\\b(?:SDL|window|video|renderer|OpenGL|display)\\b");
	/** the codes of Windows for a program it could not start: a DLL is missing; one of another kind (32/64 bit) */
	private static final int DLL_MISSING = 0xC0000135, DLL_WRONG = 0xC000007B;

	private StartProblems() {
	}

	/** may be called from any thread */
	public static void remember(int profileId, Start start) {
		if (profileId < 0)
			return;
		synchronized (STARTS) {
			STARTS.remove(profileId);
			STARTS.put(profileId, start);
			if (STARTS.size() > MAX_STARTS)
				STARTS.remove(STARTS.keySet().iterator().next());
		}
	}

	/** the last start of a profile since DBGL was opened, or null */
	public static Start last(int profileId) {
		synchronized (STARTS) {
			return STARTS.get(profileId);
		}
	}

	/**
	 * what the end of DOSBox most likely means
	 *
	 * @param program the program of the game to type after a manual start, or "" if DOS cannot take its name, null if
	 *                there is none (a game that is booted): then nothing about a start by hand
	 */
	public static List<Cause> causes(Start start, String program) {
		Set<Cause> found = new LinkedHashSet<>();
		boolean noWindow = false;
		for (String raw: start.lines()) {
			String line = StringUtils.defaultString(raw);
			Matcher aborted = ABORTED.matcher(line), library = LIBRARY.matcher(line);
			if (library.find())
				found.add(new Cause("missinglib", List.of(library.group(1))));
			else if (aborted.find())
				found.add(new Cause("aborted", List.of(StringUtils.abbreviate(aborted.group(1).strip(), MAX_NAMED))));
			else if (start.failed() && NO_WINDOW.matcher(line).find())
				noWindow = true;
		}
		if (noWindow)
			found.add(new Cause("nowindow", List.of()));
		if (start.exitCode() == DLL_MISSING)
			found.add(new Cause("missingdll", List.of()));
		else if (start.exitCode() == DLL_WRONG)
			found.add(new Cause("wrongbits", List.of()));
		else if (found.isEmpty() && crashed(start.exitCode()))
			found.add(new Cause("crash", List.of()));
		if (found.isEmpty() && start.quick() && (start.exitCode() == 0) && (program != null)) {
			found.add(new Cause("endedatonce", List.of()));
			if (StringUtils.isNotBlank(program))
				found.add(new Cause("type", List.of(program)));
		}
		if (found.isEmpty() && !start.quick())
			found.add(new Cause("inside", List.of()));
		return new ArrayList<>(found);
	}

	/** Windows: an exception (0xC...), Linux and macOS: ended by a signal such as SIGSEGV or SIGABRT (128 and its number) */
	static boolean crashed(int exitCode) {
		return ((exitCode >>> 28) == 0xC) || List.of(132, 134, 135, 136, 139).contains(exitCode);
	}

	/** the exit code as it is looked up: those of Windows for a crash in hexadecimal */
	public static String readable(int exitCode) {
		return (exitCode >>> 28) == 0xC ? String.format("0x%08X", exitCode): String.valueOf(exitCode);
	}

	/** the lines of the output that tell of an error or a warning, similar ones once */
	public static List<String> strikingLines(List<String> lines, int max) {
		Map<String, String> found = new LinkedHashMap<>();
		for (String line: lines)
			if (DosboxStatusWindow.isStriking(StringUtils.defaultString(line)) && (found.size() < max))
				found.putIfAbsent(DosboxStatusWindow.similarityKey(line), StringUtils.abbreviate(line.strip(), MAX_NAMED));
		return new ArrayList<>(found.values());
	}
}
