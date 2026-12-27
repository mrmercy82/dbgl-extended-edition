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
package org.dbgl.gui;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.repository.DosboxVersionRepository;
import org.dbgl.model.repository.ProfileRepository;
import org.dbgl.service.DatabaseService;
import org.dbgl.service.SettingsService;
import org.dbgl.util.ExecuteUtils;
import org.dbgl.util.ExecuteUtils.ProfileRunMode;
import org.eclipse.swt.widgets.Display;


/**
 * Alpha 48: "dbgl --run &lt;id&gt;" starts one profile, e.g. from Steam, and ends when the game ends, so that Steam shows it as
 * being played. The play time is counted: by the DBGL that runs already (asked through its communication port, it starts the
 * game and answers when it ended), or else by this one, without a window.
 */
public final class RunProfile {

	public static final String RUN_PROFILE = "runprofile ";
	public static final String DONE = "done";
	/** alpha 59: play times were noted (PendingPlayTime): the DBGL that is open takes them over */
	public static final String PLAYTIME = "playtime";
	public static final String ARG = "--run";

	private RunProfile() {
	}

	/** @return the id after --run, or -1 */
	public static int idOf(String[] args) {
		for (int i = 0; i + 1 < args.length; i++)
			if (ARG.equals(args[i]))
				try {
					return Integer.parseInt(args[i + 1].trim());
				} catch (NumberFormatException e) {
					return -1;
				}
		return -1;
	}

	/** starts the profile, and returns when its game ended */
	public static void run(int id) {
		SettingsService settings = SettingsService.getInstance();
		if (settings.getBooleanValue("communication", "port_enabled") && byRunningDbgl(settings.getIntValue("communication", "port"), id))
			return;
		runHere(id);
	}

	/** @return false if no DBGL answers on the port */
	static boolean byRunningDbgl(int port, int id) {
		org.dbgl.util.Foreground.passOn();
		return tellRunningDbgl(port, RUN_PROFILE + id);
	}

	private static boolean tellRunningDbgl(int port, String message) {
		try (Socket socket = new Socket(java.net.InetAddress.getLoopbackAddress(), port); // alpha 53: as DBGL listens, only on this computer
				PrintWriter out = new PrintWriter(new java.io.OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
				BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
			out.println(message);
			for (String line; (line = in.readLine()) != null;)
				if (line.startsWith(DONE))
					return true;
			return true; // the DBGL ended before the game: nothing to wait for any more
		} catch (IOException e) {
			return false;
		}
	}

	/** without a window: the database of this DBGL, DOSBox, the play time */
	static void runHere(int id) {
		// alpha 55: what is written goes into logs/dbgl-run-output.txt (started by a shortcut there is no console), and a
		// start that fails is said in a window instead of nothing happening
		org.dbgl.util.OutputLog.start(org.dbgl.util.OutputLog.RUN_NAME);
		System.out.println("DBGL --run " + id + " in " + new File(".").getAbsolutePath());
		Display display = Display.getDefault();
		boolean[] open = {true};
		try {
			List<DosboxVersion> versions = new DosboxVersionRepository().listAll();
			List<Profile> found = new ProfileRepository().list("", "GAM.ID = " + id, versions);
			if (found.isEmpty()) {
				System.err.println("DBGL --run: no profile " + id);
				failed(display, new IllegalStateException("DBGL --run: no profile " + id));
				return;
			}
			Profile prof = found.get(0);
			prof.resetAndLoadConfiguration();
			// alpha 55: not while an installation under the shared Windows 3.x this profile uses is not finished (as in the main
			// window, where it can be finished or given up; here it is only said)
			if (heldBack(prof, display) || !win9xAllows(prof, display))
				return;
			Exception[] failed = {null};
			ExecuteUtils.notePlayTimeOnly(true);
			ExecuteUtils.fromOutside(display, () -> { // alpha 59: with windows for its questions, until the game ends (it may fail to start)
				try {
					org.dbgl.gui.dialog.Win9xStartDialog.askFirst(ExecuteUtils.askingShell(display), prof);
					ExecuteUtils.doRunProfile(ProfileRunMode.NORMAL, prof, false, display);
					Thread game = ExecuteUtils.lastStarted();
					if (game == null)
						return; // not started: a question was answered with no
					new ProfileRepository().registerRun(prof);
					// alpha 59: the database closed while the game runs: DBGL can be opened, another game started
					try (java.io.Closeable running = org.dbgl.util.PendingPlayTime.gameRuns()) {
						try {
							DatabaseService.getInstance().shutdown();
							open[0] = false;
						} catch (java.sql.SQLException e) {
							e.printStackTrace(); // the game runs: it stays open then
						}
						waitFor(game, display);
					}
				} catch (IOException | java.sql.SQLException e) {
					failed[0] = e;
				}
			});
			if (failed[0] instanceof IOException io)
				throw io;
			if (failed[0] instanceof java.sql.SQLException sql)
				throw sql;
			if (org.dbgl.util.PendingPlayTime.isAny()) {
				SettingsService settings = SettingsService.getInstance();
				if (!settings.getBooleanValue("communication", "port_enabled") || !tellRunningDbgl(settings.getIntValue("communication", "port"), PLAYTIME)) {
					open[0] = true;
					ExecuteUtils.takeOverPlayTimes(); // open in a DBGL that does not listen: that one does it at its next start
				}
			}
		} catch (IOException | java.sql.SQLException | RuntimeException | LinkageError e) {
			System.err.println("DBGL --run " + id + ": " + e);
			e.printStackTrace();
			failed(display, e);
		} finally {
			if (open[0])
				try {
					DatabaseService.getInstance().shutdown();
				} catch (java.sql.SQLException e) {
					// nothing to do
				}
		}
	}

	private static void waitFor(Thread game, Display display) {
		while (game.isAlive())
			if (!display.readAndDispatch())
				display.sleep(); // the executor wakes the display when it ends (asyncExec)
	}

	private static void failed(Display display, Throwable e) {
		try {
			org.eclipse.swt.widgets.Shell shell = new org.eclipse.swt.widgets.Shell(display);
			org.dbgl.gui.controls.Mess_.on(shell).txt("DBGL --run: " + e + "\n\n" + new File(org.dbgl.util.DosboxLog.logsDir(), org.dbgl.util.OutputLog.RUN_NAME).getPath()).warning();
			shell.dispose();
		} catch (RuntimeException | LinkageError x) {
			x.printStackTrace();
		}
	}

	private static boolean heldBack(Profile prof, Display display) {
		try {
			org.dbgl.util.Win3x.Started started = org.dbgl.util.Win3x.of(prof);
			if ((started == null) || (org.dbgl.util.Win3Shared.holdingBack(prof.getId(), started.install().dir()) == null))
				return false;
			org.dbgl.service.ITextService text = org.dbgl.service.TextService.getInstance();
			org.eclipse.swt.widgets.Shell shell = new org.eclipse.swt.widgets.Shell(display);
			org.dbgl.gui.controls.Mess_.on(shell).key("dialog.win3install.heldback", new Object[] {prof.getTitle(), org.dbgl.gui.dialog.Win3InstallDialog.menuPath(text)}).warning();
			shell.dispose();
			return true;
		} catch (RuntimeException e) {
			e.printStackTrace();
			return false; // the check is no reason not to start
		}
	}

	/** alpha 59: a write-protected Windows 95/98 does not start this way, and a game that no longer fits its Windows only after a question */
	private static boolean win9xAllows(Profile prof, Display display) {
		org.eclipse.swt.widgets.Shell shell = null;
		try {
			org.dbgl.service.ITextService text = org.dbgl.service.TextService.getInstance();
			File base = org.dbgl.util.Win9xSetup.baseOf(prof), game = base != null ? null: org.dbgl.util.Win9xSetup.gameOf(prof);
			if ((base != null) && org.dbgl.util.Win9xSetup.isFrozen(base)) {
				shell = new org.eclipse.swt.widgets.Shell(display);
				org.dbgl.gui.controls.Mess_.on(shell).key("dialog.win9xbase.lockedrun", new Object[] {prof.getTitle()}).warning();
				return false;
			}
			if ((game != null) && (org.dbgl.util.Win9xSetup.fits(new File(game.getParentFile(), org.dbgl.util.Win9xSetup.BASE), game) == org.dbgl.util.Win9xSetup.Fit.NO)) {
				shell = new org.eclipse.swt.widgets.Shell(display);
				return org.dbgl.gui.controls.Mess_.on(shell).key("dialog.win9xgame.changed", new Object[] {prof.getTitle(), org.dbgl.util.Win9xSetup.menuLabel(text, "dialog.main.profile.win9xreset").replace("...", "")}).confirm();
			}
		} catch (RuntimeException e) {
			e.printStackTrace(); // the check is no reason not to start
		} finally {
			if (shell != null)
				shell.dispose();
		}
		return true;
	}

	/** how Steam (or a shortcut) starts this DBGL with a profile: the program and its options */
	public static List<String> command(int id) {
		List<String> cmd = new ArrayList<>(org.dbgl.util.EditionUpdater.restartCommand());
		int at = cmd.indexOf(ARG); // started with --run itself: without it
		if (at >= 0)
			cmd.subList(at, Math.min(cmd.size(), at + 2)).clear();
		cmd.add(ARG);
		cmd.add(String.valueOf(id));
		return cmd;
	}

	/** the folder to start in (where dbgl.jar is) */
	public static File startDir() {
		return new File(".").getAbsoluteFile().getParentFile();
	}
}
