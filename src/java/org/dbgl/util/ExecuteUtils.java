/*
 *  Copyright (C) 2006-2025  Ronald Blankendaal
 *  Modified for the DBGL Extended Edition by mrmercy82 (with the help of AI)
 *  since 2026-10-31. Changes and their dates: CHANGELOG-en.txt, CHANGELOG-de.txt.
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

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import javax.swing.filechooser.FileSystemView;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.dbgl.gui.DosboxStatusWindow;
import org.dbgl.gui.controls.Mess_;
import org.dbgl.model.FileLocation;
import org.dbgl.model.NativeCommand;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.aggregate.Template;
import org.dbgl.model.entity.GenerationAwareConfigurable;
import org.dbgl.model.entity.TemplateProfileBase;
import org.dbgl.model.factory.ProfileFactory;
import org.dbgl.model.factory.TemplateFactory;
import org.dbgl.service.FileLocationService;
import org.dbgl.service.SettingsService;
import org.dbgl.service.TextService;
import org.eclipse.swt.widgets.Display;


public class ExecuteUtils {

	public enum ProfileRunMode {
		NORMAL, SETUP, ALT1, ALT2, INSTALLER
	}

	private static class ConfigurableExecutor extends Thread {

		private final TemplateProfileBase templateOrProfile_;
		private final DosboxVersion dosboxVersion_;
		private final File conf_;
		private final Display display_;
		private final int playTimeProfileId_;
		private File saveDir_;
		private Profile daumStatesOf_, askAfter_;
		private boolean outsideStart_;

		private List<ZipStart.Unpacked> unpacked_ = List.of();

		/** alpha 54: archives unpacked for this start; what the game wrote is kept and the work folders deleted when DOSBox has ended */
		ConfigurableExecutor unpacked(List<ZipStart.Unpacked> unpacked) {
			unpacked_ = unpacked;
			return this;
		}

		/** alpha 48: DOSBox-X keeps the saved states of this start in this folder (-savedir), null: where it keeps them by itself */
		ConfigurableExecutor saveDir(File saveDir) {
			saveDir_ = saveDir;
			return this;
		}

		/** alpha 59: a game on a Windows 95/98: asked for its program right after it was installed, not only before its next start */
		ConfigurableExecutor askAfter(Profile profile) {
			askAfter_ = profile;
			outsideStart_ = isFromOutside();
			return this;
		}

		private void askForProgram() {
			// (the disk is read in this thread; nothing to ask as long as there is no program, or if one was chosen)
			if ((askAfter_ == null) || display_.isDisposed() || (Win9xStart.toChooseFrom(askAfter_) == null))
				return;
			display_.syncExec(() -> {
				Runnable ask = () -> org.dbgl.gui.dialog.Win9xStartDialog.askFirst(askingShell(display_), askAfter_);
				if (outsideStart_ && !isFromOutside())
					fromOutside(display_, ask); // in front, wherever the window of DBGL is
				else
					ask.run();
			});
		}

		/** alpha 58: DOSBox SVN-Daum keeps the save states of this profile for the time of this start (see DaumStates), null: not */
		ConfigurableExecutor daumStatesOf(Profile profile) {
			daumStatesOf_ = profile;
			return this;
		}

		private String[] withSaveDir(String[] args) {
			if (saveDir_ == null)
				return args;
			try {
				java.nio.file.Files.createDirectories(saveDir_.toPath());
			} catch (IOException e) {
				return args; // DOSBox-X then uses its own folder
			}
			String[] result = java.util.Arrays.copyOf(args, args.length + 2);
			result[args.length] = "-savedir";
			result[args.length + 1] = saveDir_.getPath();
			return result;
		}

		public ConfigurableExecutor(TemplateProfileBase templateOrProfile, DosboxVersion dosboxVersion, File conf, Display display) {
			this(templateOrProfile, dosboxVersion, conf, display, -1);
		}

		/** @param playTimeProfileId the profile to add the time DOSBox ran to, or -1 */
		public ConfigurableExecutor(TemplateProfileBase templateOrProfile, DosboxVersion dosboxVersion, File conf, Display display, int playTimeProfileId) {
			templateOrProfile_ = templateOrProfile;
			dosboxVersion_ = dosboxVersion;
			conf_ = conf;
			display_ = display;
			playTimeProfileId_ = playTimeProfileId;
		}

		@Override
		public void run() {
			LINK_PROFILE.set(templateOrProfile_ instanceof Profile p ? p.getId(): -1);
			LINK_TITLE.set(templateOrProfile_ instanceof Profile p ? p.getTitle(): "");
			FROM_OUTSIDE.set(outsideStart_);
			try {
				for (NativeCommand cmd: templateOrProfile_.getNativeCommands()) {
					if (cmd.isDosboxCommand()) {
						long start = System.currentTimeMillis();
						long startNanos = System.nanoTime(); // the duration not changed when the clock is set while playing
						DaumStates.Handle daumStates = (daumStatesOf_ != null) ? DaumStates.bringIn(daumStatesOf_): null;
						try {
							doRunDosbox(dosboxVersion_, withSaveDir(new String[] {"-conf", conf_.getPath()}), false, dosboxVersion_.getCwd(), true);
						} finally {
							DaumStates.takeOut(daumStates);
						}
						registerPlayTime(playTimeProfileId_, start, (System.nanoTime() - startNanos) / 1_000_000L);
					} else {
						execute(cmd.getCanonicalCommandAndParameters(), cmd.getCanonicalCwd(), cmd.isWaitFor());
					}
				}
			} catch (IOException e) {
				if (!display_.isDisposed()) {
					display_.syncExec(() -> Mess_.on(askingShell(display_)).exception(e).warning());
				}
			} finally {
				if (!unpacked_.isEmpty())
					ZipStart.finish(unpacked_, System.err);
			}
			askForProgram();
		}
	}

	/** the profile DOSBox is started for in this thread, so the status window can link its messages to the profile's settings */
	/** alpha 59: the start of this thread came from a shortcut or Steam: the game in front, the status window only in the taskbar */
	private static final ThreadLocal<Boolean> FROM_OUTSIDE = ThreadLocal.withInitial(() -> false);
	private static final ThreadLocal<Integer> LINK_PROFILE = ThreadLocal.withInitial(() -> -1);
	/** its title, for the folder of its DOSBox logs (see {@link DosboxLog}) */
	private static final ThreadLocal<String> LINK_TITLE = ThreadLocal.withInitial(() -> "");

	/** told about the play time added to a profile (profile id, total seconds), on the UI thread */
	private static volatile java.util.function.IntConsumer playTimeListener_;

	public static void setPlayTimeListener(java.util.function.IntConsumer listener) {
		playTimeListener_ = listener;
	}

	/**
	 * Alpha 50: DBGL on a USB stick made by the assistant keeps next to itself how often and how long its profiles were
	 * played, for "Bring back from USB stick" in the installation the stick was made from. Nothing happens in any other
	 * installation.
	 */
	public static void writeStickState() {
		File dir = new File(".").getAbsoluteFile();
		if (!StickReturn.isStick(dir))
			return;
		try {
			java.util.Map<Integer, StickReturn.Stats> played = new java.util.LinkedHashMap<>();
			for (org.dbgl.model.aggregate.Profile p: new org.dbgl.model.repository.ProfileRepository().list("", null, new org.dbgl.model.repository.DosboxVersionRepository().listAll()))
				played.put(p.getId(), PortableExport.statsOf(p));
			StickReturn.writeState(dir, played);
		} catch (java.sql.SQLException e) {
			e.printStackTrace();
		}
	}

	/** alpha 59: "dbgl --run" without an open DBGL: play times are only noted, the database is closed while the game runs */
	private static volatile boolean notePlayTimeOnly_;

	public static void notePlayTimeOnly(boolean only) {
		notePlayTimeOnly_ = only;
	}

	/** the play times noted by games started from outside into the database; the list of this DBGL shows them then */
	public static void takeOverPlayTimes() {
		if (!PendingPlayTime.isAny())
			return;
		try {
			java.util.Set<Integer> played = PendingPlayTime.takeOver();
			writeStickState();
			java.util.function.IntConsumer listener = playTimeListener_;
			Display display = Display.getDefault();
			if ((listener != null) && !display.isDisposed())
				display.asyncExec(() -> played.forEach(listener::accept));
		} catch (IOException | java.sql.SQLException e) {
			e.printStackTrace(); // the next time
		}
	}

	/** add the time DOSBox ran to the profile; very short runs are failed starts and don't count */
	private static void registerPlayTime(int profileId, long start, long millis) {
		if ((profileId < 0) || (millis < DosboxStatusWindow.QUICK_EXIT_MILLIS))
			return;
		if (notePlayTimeOnly_) { // alpha 59: the database is not open here (see PendingPlayTime)
			try {
				PendingPlayTime.note(profileId, start, millis / 1000);
			} catch (IOException e) {
				e.printStackTrace();
			}
			return;
		}
		try {
			new org.dbgl.model.repository.ProfileRepository().addPlayTime(profileId, start, millis / 1000);
			writeStickState();
			java.util.function.IntConsumer listener = playTimeListener_;
			Display display = Display.getDefault();
			if ((listener != null) && !display.isDisposed())
				display.asyncExec(() -> listener.accept(profileId));
		} catch (java.sql.SQLException e) {
			e.printStackTrace();
		}
	}

	private static class StreamGobbler extends Thread {

		private final InputStream istream_;
		private final String logType_;
		private final DosboxStatusWindow statusWindow_;
		private final List<String> collector_;
		private final DosboxLog log_;

		public StreamGobbler(InputStream istream, String logType) {
			this(istream, logType, null, null, null);
		}

		public StreamGobbler(InputStream istream, String logType, DosboxStatusWindow statusWindow, List<String> collector, DosboxLog log) {
			istream_ = istream;
			logType_ = logType;
			statusWindow_ = statusWindow;
			collector_ = collector;
			log_ = log;
		}

		@Override
		public void run() {
			try (BufferedReader bReader = new BufferedReader(new InputStreamReader(istream_))) {
				String line = null;
				while ((line = bReader.readLine()) != null) {
					System.out.println(logType_ + "> " + line);
					if (statusWindow_ != null)
						statusWindow_.append(line);
					if (log_ != null)
						log_.line(line);
					if (collector_ != null) {
						synchronized (collector_) {
							if (collector_.size() < MAX_COLLECTED_LINES) {
								collector_.add(line);
							} else { // alpha 60: the first and the last ones: why DOSBox ended is said at the end
								collector_.set(MAX_COLLECTED_LINES / 2, "...");
								collector_.remove(MAX_COLLECTED_LINES / 2 + 1);
								collector_.add(line);
							}
						}
					}
				}

			} catch (IOException ioe) {
				ioe.printStackTrace();
			} finally {
				try {
					istream_.close();
				} catch (IOException e) {
					e.printStackTrace();
				}
				if (statusWindow_ != null)
					statusWindow_.streamClosed();
			}
		}
	}

	/**
	 * DOSBox with the profile, straight into its key mapper (alpha 48, for the controller assistant); waits until DOSBox is
	 * closed. DOSBox Staging writes the option with two dashes, the others with one.
	 */
	public static void runMapper(Profile prof) throws IOException {
		DosboxVersion v = prof.getDosboxVersion();
		if (Scummvm.is(v))
			return; // alpha 52: ScummVM has no key mapper of DOSBox
		GenerationAwareConfigurable.Generation gen = GenerationAwareConfigurable.determineGen(v);
		boolean staging = (gen != null) && (GenerationAwareConfigurable.familyIdx(gen) == GenerationAwareConfigurable.familyIdx(GenerationAwareConfigurable.Generation.staging_0830));
		doRunDosbox(v, new String[] {"-conf", prof.getConfigurationCanonicalFile().getPath(), staging ? "--startmapper": "-startmapper"}, false, v.getCwd(), true, false);
	}

	public static void doRunDosbox(DosboxVersion dbversion) throws IOException {
		doRunDosbox(dbversion, new String[] {}, true, dbversion.getCwd(), false);
	}

	/**
	 * alpha 58: DOSBox with one more configuration file (after that of the version), started in a folder; returns when DOSBox
	 * has ended. For a job DBGL gives DOSBox, such as creating a hard disk image with IMGMAKE of DOSBox-X in that folder.
	 */
	public static void runDosboxWithConf(DosboxVersion dbversion, File conf, File cwd) throws IOException {
		doRunDosbox(dbversion, new String[] {"-conf", conf.getPath()}, false, cwd, true, false);
	}

	/**
	 * Let DOSBox write its configuration file again, e.g. after the executable was replaced by a newer version, so that new
	 * settings are known. The current file is kept as .bak, and put back if DOSBox writes none.
	 */
	public static void recreateDosboxConf(DosboxVersion dbversion) throws IOException {
		File configFile = dbversion.getConfigurationCanonicalFile();
		File backup = new File(configFile.getPath() + ".bak");
		boolean existed = FilesUtils.isReadableFile(configFile);
		if (existed) {
			java.nio.file.Files.copy(configFile.toPath(), backup.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			java.nio.file.Files.delete(configFile.toPath());
		}
		doCreateDosboxConf(dbversion);
		if (existed && !FilesUtils.isReadableFile(configFile))
			java.nio.file.Files.copy(backup.toPath(), configFile.toPath()); // DOSBox did not write it, keep the old one
		else if (existed)
			ConfMerge.keepPrevious(backup, configFile); // the [autoexec] (e.g. mount lines) and the user's values stay
	}

	public static void doCreateDosboxConf(DosboxVersion dbversion) throws IOException {
		if (Scummvm.is(dbversion)) { // alpha 52: no DOSBox to write it; the file of DBGL with no settings
			File conf = dbversion.getConfigurationCanonicalFile();
			if (!conf.isFile())
				java.nio.file.Files.writeString(conf.toPath(), "# ScummVM: DBGL keeps no settings for it here. ScummVM keeps its own in scummvm.ini.\r\n");
			return;
		}
		String quote = SystemUtils.IS_WINDOWS ? "'": "\"";
		if ((dbversion.getVersionAsInt() <= 650))
			quote = StringUtils.EMPTY;

		String[] cmds = switch (GenerationAwareConfigurable.determineGen(dbversion)) {
			case daum_20150125 -> new String[] {"-c", "config -writeconf " + quote +
				(SystemUtils.IS_LINUX ? dbversion.getConfigurationFile().getName(): dbversion.getConfigurationCanonicalFile()) + quote, "-c", "exit"};
			// 0.83 dropped the early-exit protection of 0.82.1/0.82.2, so the plain 'exit' works again
			case staging_0810, staging_0830 -> new String[] {"-noprimaryconf", "-c", "config -writeconf " + quote + dbversion.getConfigurationCanonicalFile() + quote, "-c", "exit"};
			case staging_0820 -> 
				dbversion.getVersion().equals("0.82.0")
					? new String[] {"-noprimaryconf", "-c", "config -writeconf " + quote + dbversion.getConfigurationCanonicalFile() + quote, "-c", "exit"}
					: new String[] {"-noprimaryconf", "-c", "config -writeconf " + quote + dbversion.getConfigurationCanonicalFile() + quote, "-c", "exit", "exit.exe"};
			case x_08220 -> new String[] {"-c", "config -all -writeconf " + quote + dbversion.getConfigurationCanonicalFile() + quote, "-c", "exit"};
			// -all: without it DOSBox-X only writes the common settings, and DBGL would not know the others
			case x_20240301, x_20241001 -> new String[] {"-nopromptfolder", "-c", "config -writeconf -all " + dbversion.getConfigurationCanonicalFile(), "-c", "exit"};
			default -> new String[] {"-c", "config -writeconf " + quote + dbversion.getConfigurationCanonicalFile() + quote, "-c", "exit"};
		};

		doRunDosbox(dbversion, cmds, false, dbversion.getCwd(), true, false); // no status window when just creating the config
	}

	public static void doRunTemplate(Template template, Display display) throws IOException {
		Template preparedTemplate = TemplateFactory.createCopy(template);
		preparedTemplate.loadConfigurationData(TextService.getInstance(), template.getConfigurationString(), template.getConfigurationCanonicalFile());
		preparedTemplate.getConfiguration().setCharset(template.getConfiguration().getCharset());
		preparedTemplate.getConfiguration().setFileLocation(FileLocationService.getInstance().getTmpConfLocation());
		preparedTemplate.saveConfiguration(true);
		new ConfigurableExecutor(preparedTemplate, preparedTemplate.getDosboxVersion(), preparedTemplate.getConfigurationCanonicalFile(), display).start();
	}

	/**
	 * Start a profile or template once as it is in its dialog right now, e.g. to try a shader, without saving anything: it
	 * runs from a temporary copy of its configuration, and a profile run is not counted.
	 */
	public static void doTryRun(TemplateProfileBase configurable, Display display) throws IOException {
		if (configurable instanceof Template template) {
			doRunTemplate(template, display);
			return;
		}
		Profile prof = (Profile)configurable;
		if (Scummvm.is(prof.getDosboxVersion())) {
			runScummvm(prof, prof.getDosboxVersion(), -1, display);
			return;
		}
		Profile tryProfile = ProfileFactory.createCopy(prof);
		tryProfile.loadConfigurationData(TextService.getInstance(), prof.getConfigurationString(), prof.getConfigurationCanonicalFile());
		tryProfile.getConfiguration().setCharset(prof.getConfiguration().getCharset());
		tryProfile.getConfiguration().setFileLocation(FileLocationService.getInstance().getTmpConfLocation());
		tryProfile.saveConfiguration(false);
		new ConfigurableExecutor(tryProfile, prof.getDosboxVersion(), tryProfile.getConfigurationCanonicalFile(), display, -1).start();
	}

	/**
	 * Names in the [autoexec] DOS can't use, which DOSBox gets as short names from a temporary copy. Not when the long names
	 * work as they are (DOSBox-X with long file names on), and not when a "-pr" mount takes its path from the folder of the
	 * configuration file and the copy is in another folder (the game would not be found at all).
	 */
	static boolean needsShortNamesForStart(Profile prof) {
		if (!prof.getConfiguration().getAutoexec().hasLongNamesWithSpaces())
			return false;
		GenerationAwareConfigurable.Generation gen = prof.getGeneration();
		boolean dosboxX = (gen != null) && (GenerationAwareConfigurable.familyIdx(gen) == GenerationAwareConfigurable.familyIdx(GenerationAwareConfigurable.Generation.x_20241001));
		if (dosboxX && (prof.getDosboxVersion() != null) && dosboxXLongNames(prof.getCombinedConfigurationForReading()))
			return false;
		if (ProfileChecks.hasPrMount(prof)) {
			try {
				File own = prof.getConfigurationCanonicalFile().getParentFile();
				File tmp = FileLocationService.getInstance().getTmpConfLocation().getCanonicalFile().getParentFile();
				return own != null && own.getCanonicalFile().equals(tmp.getCanonicalFile());
			} catch (IOException e) {
				return false;
			}
		}
		return true;
	}

	/** DOSBox-X: [dos] lfn=true or autostart, or auto with a DOS version of 7 or newer */
	static boolean dosboxXLongNames(org.dbgl.model.conf.Configuration combined) {
		String lfn = StringUtils.defaultString(combined.getValue("dos", "lfn")).trim().toLowerCase();
		if (lfn.equals("true") || lfn.equals("autostart") || lfn.equals("1") || lfn.equals("on"))
			return true;
		if (lfn.equals("auto")) {
			String ver = StringUtils.defaultString(combined.getValue("dos", "ver")).trim();
			return ver.matches("([7-9]|[1-9][0-9]+)(\\..*)?");
		}
		return false;
	}

	/** alpha 59: the hidden window the questions of a start from outside (a shortcut, Steam) belong to, null else */
	private static volatile org.eclipse.swt.widgets.Shell outside_;

	/** a start from outside, in the thread of the windows: its questions come in windows of their own, in front of the other programs */
	public static void fromOutside(Display display, Runnable start) {
		org.eclipse.swt.widgets.Shell hidden = new org.eclipse.swt.widgets.Shell(display);
		hidden.setData(org.dbgl.gui.abstractdialog.BaseDialog.ALONE, Boolean.TRUE);
		outside_ = hidden;
		try {
			start.run();
		} finally {
			outside_ = null;
			if (!hidden.isDisposed())
				hidden.dispose();
		}
	}

	/** whether a start from outside is under way */
	public static boolean isFromOutside() {
		return outside_ != null;
	}

	/**
	 * the window a question or message of a start belongs to: the hidden one of a start from outside, else the window in front
	 * (e.g. the TV mode), else one that is shown. Without one a question counted as "no" and a failed start said nothing
	 */
	public static org.eclipse.swt.widgets.Shell askingShell(Display display) {
		org.eclipse.swt.widgets.Shell outside = outside_;
		if ((outside != null) && !outside.isDisposed())
			return outside;
		org.eclipse.swt.widgets.Shell active = display.getActiveShell();
		if (active != null)
			return active;
		for (org.eclipse.swt.widgets.Shell shell: display.getShells())
			if (shell.isVisible() && ((shell.getStyle() & org.eclipse.swt.SWT.TOOL) == 0))
				return shell;
		return null;
	}

	public static void doRunProfile(ProfileRunMode mode, Profile prof, boolean prepareOnly, Display display) throws IOException {
		doRunProfile(mode, prof, prof.getDosboxVersion(), prepareOnly, display);
	}

	public static void doRunProfile(ProfileRunMode mode, Profile prof, DosboxVersion dosboxVersion, boolean prepareOnly, Display display) throws IOException {
		if (Scummvm.is(dosboxVersion)) { // alpha 52: a game of ScummVM, no DOSBox at all
			if (!prepareOnly) {
				runScummvm(prof, dosboxVersion, mode == ProfileRunMode.NORMAL ? prof.getId(): -1, display);
				if (mode == ProfileRunMode.NORMAL)
					org.dbgl.gui.controls.StartHint.show(display, prof); // alpha 54
			}
			return;
		}
		Profile preparedProfile = prof;

		// alpha 58: hardly any room left on the drive of DBGL: DOSBox then cannot write save states, screenshots or saved games
		// and mostly says nothing (seen: save states of Daum). Asked once per run of DBGL
		if (!prepareOnly && !lowSpaceAccepted_ && (display != null) && !display.isDisposed()) {
			File data = FileLocationService.getInstance().getDataDir();
			if ((data != null) && (data.getTotalSpace() > 0L) && (data.getUsableSpace() < LOW_SPACE_BYTES)) {
				if (!Mess_.on(askingShell(display)).key("general.confirm.lowdiskspace", new Object[] {data.getPath(), DiskUsage.format(data.getUsableSpace(), DiskUsage.uiLocale())}).confirm())
					return;
				lowSpaceAccepted_ = true;
			}
		}

		if (!prepareOnly && (mode != ProfileRunMode.INSTALLER) && (display != null) && !display.isDisposed()) {
			// say which folder or image is missing, instead of DOSBox failing with a message that is hard to relate to it
			List<String> missing = prof.listMissingPaths();
			if (!missing.isEmpty() && !Mess_.on(askingShell(display)).key("general.confirm.missingpaths", new Object[] {String.join("\n", missing)}).confirm())
				return;
			// a PC-98 image (.hdi etc.) only works with DOSBox-X
			if (prof.needsDosboxXForPc98() && !Mess_.on(askingShell(display)).key("dialog.profile.pc98needsdosboxx", new Object[] {prof.getDosboxVersion().getTitle()}).confirm())
				return;
			if (SettingsService.getInstance().getBooleanValue("dosbox", "checkbeforestart")) {
				// values the DOSBox version does not know are ignored by DOSBox, often with a message that is easy to miss
				List<String[]> invalid = prof.listInvalidValues();
				if (!invalid.isEmpty()) {
					StringBuilder list = new StringBuilder();
					invalid.forEach(v -> list.append('[').append(v[0]).append("] ").append(v[1]).append('=').append(v[2]).append('\n'));
					if (!Mess_.on(askingShell(display)).key("general.confirm.invalidvalues", new Object[] {list.toString().trim()}).confirm())
						return;
				}
			}
		}
		// alpha 52: which state of the saved games is there now, and the chance to start with another backup (restored first)
		if (mode == ProfileRunMode.NORMAL && !prepareOnly) {
			// only from the thread of the windows (the one that can show it); started from elsewhere: as always, without it
			org.dbgl.gui.controls.SavegameStart.Choice choice = (display != null) && (outside_ == null) && (org.eclipse.swt.widgets.Display.getCurrent() == display)
					? org.dbgl.gui.controls.SavegameStart.ask(display.getActiveShell(), prof): null;
			if ((choice != null) && !choice.start())
				return;
			if ((choice != null) && (choice.restore() != null))
				SavegameBackup.restore(prof, choice.restore()); // the state now goes into a backup first
		}
		// alpha 48 (wish 11): the saved games into a backup first, if switched on for this profile (page "Savegames")
		if (mode == ProfileRunMode.NORMAL && !prepareOnly)
			SavegameBackup.beforeStart(prof);
		boolean pc98Changed = prof.ensurePc98MachineForHdi(); // DOSBox-X crashes when booting an .HDI in IBM PC mode
		// "mount D game.cue" works in Staging 0.83+ only; DOSBox-X quits with "PHYSFS couldn't mount ... unsupported"
		boolean mountsChanged = prof.adaptImageMountsToDosbox();
		// names DOS can't use: written by an older DBGL version ("cd \M&M 3", "MM 3.EXE") or too long ("cd \DEATHGATE"); DOSBox
		// gets them with the short names it gives them (M&M3~1, MM3~1.EXE, DEATHG~1). Since alpha 46 only in a temporary copy for
		// this start: the file of the profile is not changed without the user knowing it ("Check profiles" offers it)
		// alpha 54: a ZIP mounted as a drive: DOSBox-X mounts it itself with an overlay for what the game writes, other versions
		// get it unpacked by DBGL (ZipStart); both only in the copy for this start
		boolean archives = (mode != ProfileRunMode.INSTALLER) && !prepareOnly && ZipStart.needsAdapting(prof, dosboxVersion);
		// alpha 58: so does the exchange drive of a game on a Windows 95/98, attached for each start (below)
		File win9xGame = (mode == ProfileRunMode.NORMAL) || (mode == ProfileRunMode.SETUP) ? Win9xSetup.gameOf(prof): null;
		boolean exchange = (win9xGame != null) && Win9xExchange.of(win9xGame).isFile();
		if ((mode == ProfileRunMode.NORMAL) && !prepareOnly)
			Win9xSetup.endInstallation(prof); // alpha 61
		// and the floppy disk of a Windows 95/98 itself, with DBGLSET: run there once, all games built on it have it
		File win9xBase = (mode == ProfileRunMode.NORMAL) && !prepareOnly ? Win9xSetup.baseOf(prof): null;
		boolean runFromCopy = (mode == ProfileRunMode.NORMAL) && !prepareOnly
				&& (pc98Changed || mountsChanged || archives || exchange || (win9xBase != null) || needsShortNamesForStart(prof));
		List<ZipStart.Unpacked> unpacked = new ArrayList<>();

		if (mode != ProfileRunMode.NORMAL || prepareOnly || runFromCopy) {
			preparedProfile = ProfileFactory.createCopy(prof);
			preparedProfile.loadConfigurationData(TextService.getInstance(), prof.getConfigurationString(),
				mode == ProfileRunMode.INSTALLER ? new File(StringUtils.EMPTY): prof.getConfigurationCanonicalFile());
			preparedProfile.getConfiguration().setCharset(prof.getConfiguration().getCharset()); // the same charset as the file
			switch (mode) {
				case SETUP:
					// alpha 58: a game on a Windows 95/98 has no setup program of DOS: "Run setup" starts its Windows as it is,
					// without the program DBGL starts in it otherwise (Win9xStart.prepare below)
					if (Win9xSetup.gameOf(prof) == null)
						preparedProfile.setAutoexecSettings(preparedProfile.getSetupString(), preparedProfile.getSetupParams());
					break;
				case ALT1:
					preparedProfile.setAutoexecSettings(preparedProfile.getAltExeStrings()[0], preparedProfile.getAltExeParams()[0]);
					break;
				case ALT2:
					preparedProfile.setAutoexecSettings(preparedProfile.getAltExeStrings()[1], preparedProfile.getAltExeParams()[1]);
					break;
				case INSTALLER:
					preparedProfile.setAutoexecSettings(true, true);
					break;
				default:
			}
			preparedProfile.getConfiguration().setFileLocation(FileLocationService.getInstance().getTmpConfLocation());
			// DOSBox finds a relative mapper file next to the file it reads: the copy may be in another folder (alpha 48)
			File mapper = prof.getCustomMapperFile();
			if ((mapper != null) && !new File(preparedProfile.getConfiguration().getValue("sdl", "mapperfile")).isAbsolute()
					&& !mapper.getParentFile().equals(preparedProfile.getConfigurationCanonicalFile().getParentFile()))
				preparedProfile.getConfiguration().setValue("sdl", "mapperfile", mapper.getPath());
			// alpha 58: a game on a Windows 95/98 with its exchange drive, if it has one, as the second hard disk (Win9xExchange)
			if (win9xBase != null)
				try {
					Win9xStart.writeFloppy(win9xBase, null, Win9xSetup.info(win9xBase)[1], Win9xStart.texts(Win9xSetup.info(win9xBase)[1]));
					String lines = String.join(SystemUtils.EOLN,
						Win9xStart.baseMountLines(FilesUtils.makeRelativeTo(FileLocationService.getInstance().getDosroot(), Win9xStart.floppyOf(win9xBase)).getPath()));
					File baseExchange = Win9xExchange.of(win9xBase); // alpha 61: for drivers and DirectX, if the user wants one
					if (baseExchange.isFile())
						lines += SystemUtils.EOLN + Win9xExchange.mountLine(FilesUtils.makeRelativeTo(FileLocationService.getInstance().getDosroot(), baseExchange).getPath());
					// where the profile starts the hard disk: after the label of the lines of the installation while it still
					// has them (before it the CD is started, from a floppy disk of its own in drive A), else at their place
					preparedProfile.getConfiguration().getAutoexec().setCustomSection(1,
						Win9xStart.afterHdLabel(preparedProfile.getConfiguration().getAutoexec().getCustomSection(1), lines, SystemUtils.EOLN));
				} catch (IOException | RuntimeException e) {
					// without the floppy disk then
				}
			if (exchange) {
				String line = Win9xExchange.mountLine(FilesUtils.makeRelativeTo(FileLocationService.getInstance().getDosroot(), Win9xExchange.of(win9xGame)).getPath());
				String emptyCd = Win9xStart.emptyCdLine(preparedProfile); // alpha 59: so that every game has its CD drive, E
				if (emptyCd != null)
					line += SystemUtils.EOLN + emptyCd;
				String custom = preparedProfile.getConfiguration().getAutoexec().getCustomSection(1);
				preparedProfile.getConfiguration().getAutoexec().setCustomSection(1, StringUtils.isBlank(custom) ? line: custom + SystemUtils.EOLN + line);
			}
			if (archives)
				unpacked = ZipStart.prepare(preparedProfile, dosboxVersion, prof.getId());
			preparedProfile.saveConfiguration(prepareOnly);
		}

		if (!prepareOnly && ((mode == ProfileRunMode.NORMAL) || (mode == ProfileRunMode.SETUP)))
			Win9xStart.prepare(prof, mode == ProfileRunMode.NORMAL); // alpha 58: the floppy disk that tells a Windows 95/98 which program to start

		if (mode == ProfileRunMode.INSTALLER)
			doRunDosbox(dosboxVersion, new String[] {"-conf", preparedProfile.getConfigurationCanonicalFile().getPath()}, false, dosboxVersion.getCwd(), true);
		else {
			ConfigurableExecutor executor = new ConfigurableExecutor(preparedProfile, dosboxVersion, preparedProfile.getConfigurationCanonicalFile(), display,
					(!prepareOnly && (mode != ProfileRunMode.SETUP)) ? prof.getId(): -1).saveDir(usesOwnSavestates(dosboxVersion) ? savestatesDir(prof): null)
					.daumStatesOf((!prepareOnly && DaumStates.usesOwn(dosboxVersion)) ? prof: null).unpacked(unpacked).askAfter(!prepareOnly && (win9xGame != null) ? prof: null);
			lastStarted_ = executor;
			executor.start();
			// alpha 54: the hint of the profile (e.g. how to change the CD), above the window of DOSBox for a while
			if ((mode == ProfileRunMode.NORMAL) && !prepareOnly)
				org.dbgl.gui.controls.StartHint.show(display, prof);
		}
	}

	private static volatile Thread lastStarted_;
	private static final Map<Thread, Long> PIDS = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

	/** alpha 55: true while a DOSBox (or ScummVM) this DBGL started still runs */
	public static boolean dosboxRunning() {
		List<Long> pids;
		synchronized (PIDS) {
			pids = new ArrayList<>(PIDS.values());
		}
		return pids.stream().anyMatch(pid -> ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false));
	}

	/**
	 * alpha 56: also a DOSBox not started by this DBGL (before it was restarted, from Steam or a shortcut): a process of this
	 * computer running one of the programs of these versions, as far as the system tells (it may not for other users)
	 */
	public static boolean anyDosboxRunning(java.util.Collection<File> executables) {
		if (dosboxRunning())
			return true;
		java.util.Set<String> wanted = new java.util.HashSet<>();
		for (File f: executables)
			if (f != null)
				wanted.add(comparable(f.getAbsolutePath()));
		if (wanted.isEmpty())
			return false;
		try {
			return ProcessHandle.allProcesses().anyMatch(ph -> ph.info().command().map(c -> wanted.contains(comparable(c))).orElse(false));
		} catch (RuntimeException e) {
			return false; // not known: as far as DBGL knows
		}
	}

	private static String comparable(String path) {
		String p = path.replace('\\', '/');
		return org.apache.commons.lang3.SystemUtils.IS_OS_WINDOWS || org.apache.commons.lang3.SystemUtils.IS_OS_MAC ? p.toLowerCase(java.util.Locale.ROOT): p;
	}

	/** alpha 55: the process of the DOSBox a thread of {@link #lastStarted()} started, null while it has not started one */
	public static Long pidOf(Thread started) {
		return started == null ? null: PIDS.get(started);
	}


	/** alpha 52: ScummVM with the game of the profile (its target), in a thread like DOSBox; the play time counted for playTimeProfileId */
	private static void runScummvm(Profile prof, DosboxVersion v, int playTimeProfileId, Display display) throws IOException {
		if (Scummvm.targetOf(prof) == null)
			throw new IOException(TextService.getInstance().get("general.error.scummvmtarget", new Object[] {prof.getTitle()}));
		List<String> cmd = new ArrayList<>();
		cmd.add(v.getCanonicalExecutable().getPath());
		cmd.addAll(Scummvm.arguments(prof, v));
		if (!v.getCanonicalExecutable().isFile())
			throw new IOException(TextService.getInstance().get("general.error.startdosbox", new Object[] {StringUtils.join(cmd, ' ')}));
		Thread game = new Thread(() -> {
			long start = System.currentTimeMillis();
			long startNanos = System.nanoTime();
			try {
				execute(cmd, v.getCanonicalExecutable().getParentFile(), true);
				// the screenshots made in the game (Alt+S) into the folder of the profile, copied: ScummVM keeps its own
				Scummvm.copyScreenshots(Scummvm.screenshotDir(v.getCanonicalExecutable()), Scummvm.targetOf(prof), start, prof.getCanonicalCaptures());
				registerPlayTime(playTimeProfileId, start, (System.nanoTime() - startNanos) / 1_000_000L);
			} catch (IOException e) {
				if ((display != null) && !display.isDisposed())
					display.syncExec(() -> Mess_.on(askingShell(display)).exception(e).warning());
			} finally {
				if ((display != null) && !display.isDisposed())
					display.wake(); // for "--run", which waits for the end
			}
		}, "ScummVM");
		lastStarted_ = game;
		game.start();
	}

	/** alpha 48: the thread of the DOSBox started last; it ends with DOSBox (after the play time is written) */
	public static Thread lastStarted() {
		return lastStarted_;
	}

	/**
	 * alpha 48: the folder of the saved states of DOSBox-X for this game. Alpha 56: savestates\<number> in the data folder (was
	 * "savestates" in its folder of screenshots; there until they moved, see {@link Savestates#current})
	 */
	public static File savestatesDir(Profile profile) {
		return Savestates.current(profile);
	}

	/** alpha 48: DOSBox-X, and each game is to have its own saved states (Settings, on by default) */
	public static boolean usesOwnSavestates(DosboxVersion dosboxVersion) {
		return (dosboxVersion != null) && StringUtils.defaultString(dosboxVersion.getFamily()).toLowerCase(java.util.Locale.ROOT).contains("dosbox-x")
				&& SettingsService.getInstance().getBooleanValue("dosbox", "ownsavestates");
	}

	/**
	 * alpha 55: true if a shortcut of the profile has to start it by DBGL: a game in an archive, or one that starts Windows 3.x.
	 * Alpha 58: also one of DOSBox SVN-Daum with save states of its own. Alpha 59: and all on a Windows 95/98. (Shortcuts on the
	 * desktop go by DBGL always now; this is for Steam and LaunchBox, where the user can choose.)
	 */
	public static boolean shortcutNeedsDbgl(Profile profile) {
		try {
			if (Scummvm.is(profile.getDosboxVersion()))
				return false;
			if (DaumStates.usesOwn(profile.getDosboxVersion()))
				return true; // alpha 58: DBGL brings its save states in and takes them out
			if (profile.getConfiguration().getAutoexec().getMountingpoints().isEmpty())
				profile.resetAndLoadConfiguration();
			if (profile.getNettoMountingPoints().stream().anyMatch(ZipStart::isArchiveMount))
				return true;
			// alpha 59: also a Windows 95/98 and the games on it: whether it is write-protected or still fits is only asked by
			// DBGL, which gives the game its exchange drive, its program to start and its savegame backup, too
			if ((Win9xSetup.baseOf(profile) != null) || (Win9xSetup.gameOf(profile) != null))
				return true;
			return Win3x.of(profile) != null;
		} catch (IOException | RuntimeException e) {
			return false; // as before then
		}
	}

	public static void createShortcut(Profile profile) throws IOException {
		DosboxVersion dbversion = profile.getDosboxVersion();
		String strictFilename = profile.getTitle().replaceAll("[\\/:*?\"<>|]", " ").trim();
		StringBuilder params = new StringBuilder(128);
		// alpha 55: a profile that needs DBGL at its start is started by DBGL ("dbgl --run <id>", as from Steam), not by DOSBox
		// directly: a game in a ZIP archive (DBGL unpacks it or gives DOSBox-X an overlay; the profile file alone does not
		// start with most DOSBox versions) and one that starts Windows 3.x (held back while a game is being installed under a
		// shared Windows). All others as before, by DOSBox itself.
		String target = dbversion.getCanonicalExecutable().getPath();
		File workDir = FileLocationService.getInstance().getDosroot();
		// alpha 59: every profile now, as from Steam by default: with the savegame backup, the play time and all DBGL does before and
		// after a game. Directly only if this DBGL cannot tell how it was started
		List<String> cmd = org.dbgl.gui.RunProfile.command(profile.getId());
		if (cmd.size() > 2) {
			target = cmd.get(0);
			workDir = org.dbgl.gui.RunProfile.startDir();
			for (String arg: cmd.subList(1, cmd.size()))
				params.append(params.length() > 0 ? " ": "").append(arg.contains(" ") ? "\"\"" + arg + "\"\"": arg);
		} else if (Scummvm.is(dbversion)) { // alpha 52
			for (String arg: Scummvm.arguments(profile, dbversion))
				params.append(params.length() > 0 ? " ": "").append(arg.contains(" ") ? "\"\"" + arg + "\"\"": arg);
		} else {
		if (dbversion.isMultiConfig()) {
			params.append("-conf \"\"").append(dbversion.getConfigurationCanonicalFile()).append("\"\" ");
		}
		params.append("-conf \"\"").append(profile.getConfigurationCanonicalFile()).append("\"\"");
		if (SettingsService.getInstance().getBooleanValue("dosbox", "hideconsole")) {
			params.append(" -noconsole");
		}
		}

		if (SystemUtils.IS_WINDOWS) {

			File desktopDir = FileSystemView.getFileSystemView().getHomeDirectory();
			File lnkFile = new File(desktopDir, strictFilename + ".lnk");
			File vbsFile = new FileLocation("shortcut.vbs", FileLocationService.getInstance().dataRelative()).getCanonicalFile();
			try (BufferedWriter vbsWriter = new BufferedWriter(new FileWriter(vbsFile))) {
				vbsWriter.write("Set oWS = WScript.CreateObject(\"WScript.Shell\")" + SystemUtils.EOLN);
				vbsWriter.write("Set oLink = oWS.CreateShortcut(\"" + lnkFile.getCanonicalPath() + "\")" + SystemUtils.EOLN);
				vbsWriter.write("oLink.TargetPath = \"" + target + "\"" + SystemUtils.EOLN);
				vbsWriter.write("oLink.Arguments = \"" + params.toString() + "\"" + SystemUtils.EOLN);
				vbsWriter.write("oLink.Description = \"" + TextService.getInstance().get("general.shortcut.title", new Object[] {strictFilename}) + "\"" + SystemUtils.EOLN);
				vbsWriter.write("oLink.IconLocation = \"" + dbversion.getCanonicalExecutable().getPath() + ",0\"" + SystemUtils.EOLN); // alpha 59: that of DOSBox, not of Java
				vbsWriter.write("oLink.WorkingDirectory = \"" + workDir + "\"" + SystemUtils.EOLN);
				vbsWriter.write("oLink.Save" + SystemUtils.EOLN);
			}
			Process proc = Runtime.getRuntime().exec(new String[] {"CSCRIPT", vbsFile.getPath()}, null, vbsFile.getParentFile());
			try (InputStream err = proc.getErrorStream(); InputStream out = proc.getInputStream()) {
				StreamGobbler errorGobbler = new StreamGobbler(err, "CSCRIPT stderr");
				StreamGobbler outputGobbler = new StreamGobbler(out, "CSCRIPT stdout");
				outputGobbler.start();
				errorGobbler.start();
				proc.waitFor();
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			FilesUtils.removeFile(vbsFile);

		} else if (SystemUtils.IS_LINUX) {

			File desktopDir = determineLinuxDesktopDir();
			if (desktopDir != null) {
				File desktopFile = new File(desktopDir, strictFilename + ".desktop");
				try (BufferedWriter desktopWriter = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(desktopFile), StandardCharsets.UTF_8))) {
					desktopWriter.write("[Desktop Entry]" + SystemUtils.EOLN);
					desktopWriter.write("Version=1.0" + SystemUtils.EOLN);
					desktopWriter.write("Type=Application" + SystemUtils.EOLN);
					desktopWriter.write("Name=" + strictFilename + SystemUtils.EOLN);
					desktopWriter.write("Comment=" + TextService.getInstance().get("general.shortcut.title", new Object[] {strictFilename}) + SystemUtils.EOLN);
					desktopWriter.write("Icon=" + new File(dbversion.getCanonicalExecutable().getParent(), "dosbox.ico").getPath() + SystemUtils.EOLN);
					desktopWriter.write("TryExec=" + dbversion.getCanonicalExecutable().getPath() + SystemUtils.EOLN);
					boolean viaDbgl = !target.equals(dbversion.getCanonicalExecutable().getPath());
					desktopWriter.write("Exec=" + (viaDbgl ? (target.contains(" ") ? "\"" + target + "\"": target): dbversion.getExecutable().getPath()) + " "
							+ Strings.CS.replace(params.toString(), "\"\"", "\"") + SystemUtils.EOLN);
					desktopWriter.write("Path=" + workDir + SystemUtils.EOLN);
				}
				if (!desktopFile.setExecutable(true)) {
					throw new IOException(TextService.getInstance().get("general.error.savefile", new Object[] {desktopDir.getPath()}));
				}
			}

		}
	}

	private static File determineLinuxDesktopDir() {
		try {
			Process process = Runtime.getRuntime().exec(new String[] {"xdg-user-dir", "DESKTOP"});
			try (InputStream is = process.getInputStream()) {
				process.waitFor();
				String xdgDesktopDir = IOUtils.toString(is, StandardCharsets.UTF_8);
				if (xdgDesktopDir != null) {
					xdgDesktopDir = xdgDesktopDir.replace(SystemUtils.EOLN, "");
					if (!xdgDesktopDir.isEmpty()) {
						File desktopDirFile = new File(xdgDesktopDir);
						if (desktopDirFile.exists() && desktopDirFile.isDirectory())
							return desktopDirFile;
					}
				}
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (Exception e) {
			e.printStackTrace();
		}

		File defaultDesktopDir = new File(SystemUtils.USER_HOME, "Desktop");
		if (defaultDesktopDir.exists() && defaultDesktopDir.isDirectory())
			return defaultDesktopDir;

		return null;
	}

	private static void doRunDosbox(DosboxVersion dbversion, String[] parameters, boolean forceDBConf, File cwd, boolean waitFor) throws IOException {
		doRunDosbox(dbversion, parameters, forceDBConf, cwd, waitFor, true);
	}

	/**
	 * DOSBox Staging 0.83 no longer opens a status window (console) on Windows by itself, and DOSBox-X never did (it is a
	 * Windows GUI program that only opens a console with -console), so DBGL shows the DOSBox output itself unless the 'hide
	 * status window' option is set. DOSBox, SVN, ECE, Daum and DOSBox Staging up to 0.82 open their own console. The system
	 * property dbgl.statuswindow=true enables this on other platforms as well.
	 */
	static boolean dbglShowsStatusWindow(DosboxVersion dbversion) {
		if (SettingsService.getInstance().getBooleanValue("dosbox", "hideconsole") || dbversion.isUsingCurses() || !(SystemUtils.IS_WINDOWS || Boolean.getBoolean("dbgl.statuswindow")))
			return false;
		GenerationAwareConfigurable.Generation gen = GenerationAwareConfigurable.determineGen(dbversion);
		if ((gen == GenerationAwareConfigurable.Generation.staging_0830)
				|| ((gen != null) && (GenerationAwareConfigurable.familyIdx(gen) == GenerationAwareConfigurable.familyIdx(GenerationAwareConfigurable.Generation.x_20241001))))
			return true;
		if ((gen != null) && (GenerationAwareConfigurable.familyIdx(gen) == GenerationAwareConfigurable.familyIdx(GenerationAwareConfigurable.Generation.staging_0830))) {
			// The DOSBox version in DBGL may still say 0.82 or older while the executable was updated to 0.83 or newer, then
			// nothing at all would be shown. Ask the executable itself (the result is cached per executable file).
			DosboxVersionDetector.Result detected = DosboxVersionDetector.detectCached(dbversion.getCanonicalExecutable(), dbversion.getCwd());
			boolean newer = (detected != null) && SettingsService.STAGING_DOSBOX_FAM.title_.equals(detected.family_) && DosboxVersionDetector.isStaging083OrNewer(detected.version_);
			if (newer)
				System.out.println("DOSBox version '" + dbversion.getTitle() + "' is set to " + dbversion.getVersion() + ", but the executable is " + detected + "; showing the status window");
			return newer;
		}
		return false;
	}

	private static void doRunDosbox(DosboxVersion dbversion, String[] parameters, boolean forceDBConf, File cwd, boolean waitFor, boolean allowStatusWindow) throws IOException {
		if (Scummvm.is(dbversion)) { // alpha 52: ScummVM knows none of the options of DOSBox: it opens its own list of games
			execute(List.of(dbversion.getCanonicalExecutable().getPath()), dbversion.getCanonicalExecutable().getParentFile(), waitFor);
			return;
		}
		List<String> commandItems = new ArrayList<>();
		if (dbversion.isUsingCurses()) {
			if (SystemUtils.IS_WINDOWS) {
				commandItems.add("rundll32");
				commandItems.add("SHELL32.DLL,ShellExec_RunDLL");
			} else if (SystemUtils.IS_LINUX) {
				commandItems.add("xterm");
				commandItems.add("-e");
			}
		}
		commandItems.add(dbversion.getCanonicalExecutable().getPath());
		if ((dbversion.isMultiConfig() && FilesUtils.isReadableFile(dbversion.getConfiguration().getFile())) || forceDBConf) {
			// selected default dosbox config file
			commandItems.add("-conf");
			commandItems.add(dbversion.getConfigurationCanonicalFile().getPath());
		}
		commandItems.addAll(Arrays.asList(parameters));
		if (dbversion.getExecutableParameters().length() > 0) {
			Collections.addAll(commandItems, StringUtils.split(dbversion.getExecutableParameters(), ' '));
		}
		if (SettingsService.getInstance().getBooleanValue("dosbox", "hideconsole"))
			commandItems.add("-noconsole");
		// alpha 53: DOSBox Staging without its configuration in the user folder, if so chosen (it reads that one first)
		if (StagingPrimaryConf.skipped(dbversion) && !commandItems.contains("-noprimaryconf"))
			commandItems.add("-noprimaryconf");
		if (SystemUtils.IS_OSX && dbversion.isUsingCurses()) {
			String command = StringUtils.join(commandItems, ' ');
			commandItems.clear();
			commandItems.add("osascript");
			commandItems.add("-e");
			commandItems.add("tell application \"Terminal\" to do script \"cd '" + cwd + "'; " + command + "; exit;\"");
		}

		try {
			execute(commandItems, cwd, waitFor, allowStatusWindow && dbglShowsStatusWindow(dbversion), allowStatusWindow && !dbversion.isUsingCurses(), true);
		} catch (IOException e) {
			e.printStackTrace();
			throw new IOException(TextService.getInstance().get("general.error.startdosbox", new Object[] {StringUtils.join(commandItems, ' ')}));
		}
	}

	private static final int MAX_COLLECTED_LINES = 5000;
	/** alpha 58: below this much free room on the drive of the data folder, a start asks first */
	static final long LOW_SPACE_BYTES = 100L * 1024 * 1024;
	private static volatile boolean lowSpaceAccepted_;

	private static void execute(List<String> execCommands, File cwd, boolean waitFor) throws IOException {
		execute(execCommands, cwd, waitFor, false, false, false);
	}

	/**
	 * @param showStatusWindow show DBGL's status window with the output of DOSBox
	 * @param detectFailedStart if DOSBox ends within moments without a status window, show its output afterwards, as starting
	 *                          the game most likely failed and DOSBox closed before its message could be read
	 */
	private static void execute(List<String> execCommands, File cwd, boolean waitFor, boolean showStatusWindow, boolean detectFailedStart, boolean dosbox) throws IOException {
		System.out.print(StringUtils.join(execCommands, ' '));
		ProcessBuilder pb = new ProcessBuilder(execCommands.toArray(new String[execCommands.size()]));
		pb.directory(cwd);
		Map<String, String> environment = pb.environment();
		Map<String, String> env = SettingsService.getInstance().getBooleanValue("environment", "use")
				? StringRelatedUtils.stringArrayToMap(SettingsService.getInstance().getValues("environment", "value"))
				: null;
		if (env != null) {
			environment.putAll(env);
			System.out.print(env);
		}
		if (dosbox && SystemUtils.IS_LINUX)
			execCommands.stream().filter(AppImages::is).findFirst().ifPresent(p -> AppImages.prepare(p, environment)); // alpha 61
		System.out.println();
		long startMillis = System.currentTimeMillis();
		Process proc = pb.start();
		if (dosbox)
			PIDS.put(Thread.currentThread(), proc.pid());
		DosboxStatusWindow statusWindow = showStatusWindow ? DosboxStatusWindow.open(StringUtils.join(execCommands, ' '), FROM_OUTSIDE.get()): null;
		int linkProfile = LINK_PROFILE.get();
		if (statusWindow != null)
			statusWindow.setProfileId(linkProfile);
		boolean quickExitCheck = (statusWindow == null) && detectFailedStart && SettingsService.getInstance().getBooleanValue("dosbox", "detectfailedstart");
		boolean runIssues = dosbox && (linkProfile >= 0); // alpha 53: what the output tells, for "Check profiles"
		boolean keepLast = dosbox && (statusWindow == null); // alpha 58: for "Last DOSBox log"
		List<String> collected = quickExitCheck || runIssues || keepLast ? new ArrayList<>(): null;
		if (statusWindow != null)
			proc.onExit().thenAccept(p -> statusWindow.processEnded(p.exitValue()));
		try {
			// the output of DOSBox into a log file, for the profiles that want that
			DosboxLog log = dosbox ? DosboxLog.open(linkProfile, LINK_TITLE.get(), StringUtils.join(execCommands, ' ')): null;
			StreamGobbler errorGobbler = new StreamGobbler(proc.getErrorStream(), "DOSBox stderr", statusWindow, collected, log);
			StreamGobbler outputGobbler = new StreamGobbler(proc.getInputStream(), "DOSBox stdout", statusWindow, collected, log);
			outputGobbler.start();
			errorGobbler.start();
			if (log != null)
				proc.onExit().thenAccept(p -> {
					try {
						outputGobbler.join(3000);
						errorGobbler.join(3000);
					} catch (InterruptedException e) {
						Thread.currentThread().interrupt();
					}
					log.close(p.exitValue());
				});
			if (keepLast)
				proc.onExit().thenAccept(p -> {
					try {
						outputGobbler.join(3000);
						errorGobbler.join(3000);
					} catch (InterruptedException e) {
						Thread.currentThread().interrupt();
					}
					List<String> lines;
					synchronized (collected) {
						lines = new ArrayList<>(collected);
					}
					DosboxStatusWindow.rememberLast(StringUtils.join(execCommands, ' '), lines, p.exitValue());
					// alpha 58: DOSBox SVN-Daum says "Save failed! - <path>" when it cannot write a save state (seen with a full
					// disk) and shows nothing in its window: told once it has ended
					if (lines.stream().anyMatch(l -> StringUtils.defaultString(l).contains("Save failed!"))) {
						Display display = Display.getDefault();
						if (!display.isDisposed())
							display.asyncExec(() -> {
								if (display.isDisposed())
									return;
								File data = FileLocationService.getInstance().getDataDir();
								Mess_.on(askingShell(display)).key("general.notice.savestatefailed", new Object[] {data.getPath(), DiskUsage.format(data.getUsableSpace(), DiskUsage.uiLocale())}).display();
							});
					}
				});
			if (runIssues)
				proc.onExit().thenAccept(p -> {
					long endedMillis = System.currentTimeMillis();
					try {
						outputGobbler.join(3000);
						errorGobbler.join(3000);
					} catch (InterruptedException e) {
						Thread.currentThread().interrupt();
					}
					List<String> lines;
					synchronized (collected) {
						lines = new ArrayList<>(collected);
					}
					StartProblems.remember(linkProfile, new StartProblems.Start(StringUtils.join(execCommands, ' '), lines, p.exitValue(), endedMillis - startMillis)); // alpha 60
					List<RunIssues.Issue> issues = RunIssues.withoutSaveDirNoise(RunIssues.scan(lines), execCommands);
					Display display = Display.getDefault();
					if (!display.isDisposed())
						display.asyncExec(() -> {
							RunIssues.save(linkProfile, issues);
							ProfileWarnings.forget(linkProfile); // its marks in the list are found again with them
						});
				});
			if (quickExitCheck) {
				proc.onExit().thenAccept(p -> {
					long elapsed = System.currentTimeMillis() - startMillis;
					if (elapsed >= DosboxStatusWindow.QUICK_EXIT_MILLIS)
						return;
					try {
						outputGobbler.join(2000);
						errorGobbler.join(2000);
					} catch (InterruptedException e) {
						Thread.currentThread().interrupt();
					}
					List<String> lines;
					synchronized (collected) {
						lines = new ArrayList<>(collected);
					}
					DosboxStatusWindow.showAfterQuickExit(StringUtils.join(execCommands, ' '), lines, p.exitValue(), elapsed, linkProfile);
				});
			}
			if (waitFor)
				proc.waitFor();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}
}
