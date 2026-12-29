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
package org.dbgl.gui.dialog;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.gui.abstractdialog.SizeControlledButtonDialog;
import org.dbgl.gui.controls.Button_;
import org.dbgl.gui.controls.DarkTheme;
import org.dbgl.gui.controls.Mess_;
import org.dbgl.gui.controls.UiProgress;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.conf.mount.Mount;
import org.dbgl.model.conf.mount.OverlayMount;
import org.dbgl.model.repository.ProfileRepository;
import org.dbgl.util.ExecuteUtils;
import org.dbgl.util.Win3Shared;
import org.dbgl.util.Win3x;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;


/**
 * alpha 55: the setup of a game under a shared Windows 3.x. It cannot be relied on to work through the overlay of the profile
 * (CivNet with DOSBox Staging 0.83.1), so it runs on the shared Windows itself: "Start" starts Windows without the overlay
 * (after a backup and a snapshot, see Win3Shared), the user runs the setup and quits Windows, "Finish" moves what the setup
 * wrote into the overlay and puts the shared Windows back as it was; then the program of the game is chosen from the new
 * ones. Closed in between, the installation stays begun and DBGL offers to finish it.
 */
public class Win3InstallDialog extends SizeControlledButtonDialog<Boolean> {

	private static final int MAX_LISTED = 12;
	private static Shell open_;

	/** true while such a window is open (one at a time); it is brought to the front then */
	public static boolean showOpen() {
		if ((open_ == null) || open_.isDisposed())
			return false;
		open_.setMinimized(false);
		open_.forceActive();
		return true;
	}

	private final Profile profile_;
	private final Win3Shared.Plan plan_;
	private Win3Shared.Pending pending_;
	private final File windows_;
	private Label state_, chosen_;
	private Button start_, finish_, save_, use_, undo_;
	private Combo program_;
	private Thread running_;
	private boolean finished_, confirmed_;
	private File overlay_;

	/**
	 * @param plan    of a profile just made (nothing begun yet), or null
	 * @param pending an installation begun before, or null
	 */
	public Win3InstallDialog(Shell parent, Profile profile, Win3Shared.Plan plan, Win3Shared.Pending pending) {
		// not modal: the window of DBGL with the log of DOSBox (shown for DOSBox-X) could not be brought to the front while
		// this one was open, and one may want to look something up in DBGL while the setup runs
		super(parent, SWT.TITLE | SWT.CLOSE | SWT.BORDER | SWT.RESIZE, "win3installdialog");
		profile_ = profile;
		plan_ = plan;
		pending_ = pending;
		windows_ = plan != null ? plan.windows(): pending.windows();
		overlay_ = plan != null ? plan.overlay(): Win3Shared.overlayOf(pending);
		finished_ = (pending != null) && pending.choosing();
	}

	/** the setup may run or have run on the shared Windows, and was not taken over yet */
	private boolean inSetup() {
		return (pending_ != null) && !pending_.choosing();
	}

	@Override
	protected String getDialogTitle() {
		return text_.get("dialog.win3install.title", new Object[] {profile_.getTitle()});
	}

	@Override
	protected String helpTopic() {
		return "win3shared";
	}

	@Override
	protected org.eclipse.swt.graphics.Point firstSize() {
		return new org.eclipse.swt.graphics.Point(800, 420);
	}

	@Override
	protected void onShellCreated() {
		open_ = shell_;
		contents_.setLayout(new GridLayout(2, false));
		Label info = new Label(contents_, SWT.WRAP);
		info.setText(text_.get("dialog.win3install.info"));
		GridData infoData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 2, 1);
		infoData.widthHint = 640;
		info.setLayoutData(infoData);
		// asked for: said in general, not only when DBGL finds a DOSBox it started itself still running
		Label others = new Label(contents_, SWT.WRAP);
		others.setText(text_.get("dialog.win3install.closeothers"));
		GridData othersData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 2, 1);
		othersData.widthHint = 640;
		others.setLayoutData(othersData);

		start_ = new Button(contents_, SWT.PUSH);
		start_.setText(text_.get("dialog.win3install.start"));
		start_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, false, false));
		start_.addListener(SWT.Selection, e -> start());
		finish_ = new Button(contents_, SWT.PUSH);
		finish_.setText(text_.get("dialog.win3install.finish"));
		finish_.setLayoutData(new GridData(SWT.BEGINNING, SWT.CENTER, false, false));
		finish_.addListener(SWT.Selection, e -> finish());

		state_ = new Label(contents_, SWT.WRAP);
		GridData stateData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 2, 1);
		stateData.widthHint = 640;
		state_.setLayoutData(stateData);

		// the program of the game right below what was done (not at the bottom of the window); it counts when it was
		// confirmed with the button next to it, only then OK can be chosen
		new Label(contents_, SWT.NONE).setText(text_.get("dialog.win3install.program"));
		org.eclipse.swt.widgets.Composite choice = new org.eclipse.swt.widgets.Composite(contents_, SWT.NONE);
		GridLayout cl = new GridLayout(2, false);
		cl.marginWidth = 0;
		cl.marginHeight = 0;
		choice.setLayout(cl);
		choice.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		program_ = new Combo(choice, SWT.DROP_DOWN);
		program_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		use_ = new Button(choice, SWT.PUSH);
		use_.setText(text_.get("dialog.win3install.use"));
		use_.addListener(SWT.Selection, e -> {
			confirmed_ = true;
			chosen();
			buttons();
		});
		program_.addModifyListener(e -> {
			if (confirmed_) {
				confirmed_ = false;
				chosen();
				buttons();
			}
		});
		chosen_ = new Label(contents_, SWT.WRAP);
		GridData chosenData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 2, 1);
		chosenData.widthHint = 640;
		chosen_.setLayoutData(chosenData);
		Label hint = new Label(contents_, SWT.WRAP);
		hint.setText(text_.get("dialog.win3install.changehint", new Object[] {
			(text_.get("dialog.main.menu.profiles") + " > " + text_.get("dialog.main.profile.edit")).replace("...", StringUtils.EMPTY).replace("&", StringUtils.EMPTY),
			text_.get("dialog.template.tab.mounting"), text_.get("dialog.profile.mainparameters"), text_.get("dialog.profile.mainexe")}));
		GridData hintData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 2, 1);
		hintData.widthHint = 640;
		hint.setLayoutData(hintData);

		save_ = Button_.on(okCancelButtons_).text().key("button.ok").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				save();
			}
		}).ctrl();
		Button close = Button_.on(okCancelButtons_).text().key("button.close").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				shell_.close();
			}
		}).ctrl();
		// alpha 55: giving it up: the shared Windows as it was, nothing of the game kept, the profile gone
		undo_ = Button_.on(otherButtons_).text().key("dialog.win3install.undo").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				undo();
			}
		}).ctrl();
		setLayoutDataButtons(save_, close);
		setLayoutDataButtons(undo_);
		// an installation begun stays begun when the window is closed: said, and offered again later
		shell_.addListener(SWT.Close, e -> {
			// not while the DOSBox started from this window runs the setup (one started by an earlier DBGL is found again by
			// its process when the window is opened the next time, so this window may be closed)
			if ((running_ != null) && running_.isAlive()) {
				Mess_.on(shell_).key("dialog.win3install.running").warning();
				e.doit = false;
				return;
			}
			if ((pending_ != null)
					&& !Mess_.on(shell_).key(inSetup() ? "dialog.win3install.confirmclose": "dialog.win3install.confirmclosechoose", new Object[] {menuPath(text_)}).confirm())
				e.doit = false;
		});
		// opened again: where the installation stands (begun when; whether the setup wrote anything yet, or it was taken over
		// already and only the program is to be chosen) and the step that comes next as the default button
		if (pending_ != null) {
			String begun = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(new java.util.Date(pending_.begun()));
			if (pending_.choosing()) {
				state_.setText(text_.get("dialog.win3install.resumechoose", new Object[] {begun})
						+ (pending_.programs().isEmpty() ? "\n\n" + text_.get("dialog.win3install.noprograms"): StringUtils.EMPTY));
				program_.setItems(pending_.programs().toArray(String[]::new));
				if (!pending_.programs().isEmpty())
					program_.select(0);
				shell_.setDefaultButton(use_);
			} else if (Win3Shared.setupRunning(pending_)) {
				external_ = true; // nothing can be done here until that DOSBox has ended (watch sees it)
				state_.setText(text_.get("dialog.win3install.running"));
			} else {
				int written = Win3Shared.newFiles(pending_);
				state_.setText(written > 0 ? text_.get("dialog.win3install.resumewritten", new Object[] {begun, written})
						: text_.get("dialog.win3install.resumenothing", new Object[] {begun}));
				shell_.setDefaultButton(written > 0 ? finish_: start_);
			}
		}
		buttons();
		watch();
		DarkTheme.apply(shell_);
	}

	/** where an installation begun is offered again: "Profiles > Import > Game with a shared Windows 3.x..." */
	public static String menuPath(org.dbgl.service.ITextService text) {
		return String.join(" > ", List.of("dialog.main.menu.profiles", "dialog.main.menu.importsub", "dialog.main.menu.win3shared").stream()
				.map(k -> text.get(k).replace("&", StringUtils.EMPTY)).toList());
	}

	/** a DOSBox started by an earlier DBGL still runs the setup (DBGL was ended meanwhile): found by its process, see Win3Shared */
	private boolean external_;
	private boolean noted_;

	private boolean dosboxRuns() {
		return ((running_ != null) && running_.isAlive()) || external_;
	}

	private void buttons() {
		start_.setEnabled(!finished_ && !dosboxRuns());
		finish_.setEnabled(!finished_ && inSetup() && !dosboxRuns());
		program_.setEnabled(finished_);
		use_.setEnabled(finished_ && !confirmed_);
		save_.setEnabled(finished_ && confirmed_);
		undo_.setEnabled(!dosboxRuns());
	}

	/** what Windows will start, once it was confirmed */
	private void chosen() {
		String program = program_.getText().strip();
		chosen_.setText(!confirmed_ ? StringUtils.EMPTY
				: program.isEmpty() ? text_.get("dialog.win3install.chosennone"): text_.get("dialog.win3install.chosen", new Object[] {program}));
		contents_.layout(true, true);
	}

	/**
	 * the installation given up: what the setup wrote is deleted and the shared Windows put back (if it was begun), the folder
	 * for changes of the profile and the profile itself are removed
	 */
	private void undo() {
		if (giveUp(shell_, text_, profile_, pending_, overlay_)) {
			pending_ = null;
			result_ = Boolean.FALSE;
			shell_.close();
		} else
			buttons();
	}

	/**
	 * An installation given up, after asking (also from the message about one not finished, without this window): see undo.
	 *
	 * @param pending the installation begun, or null if the setup never ran
	 * @return true if it was given up (the profile is gone then)
	 */
	public static boolean giveUp(Shell shell, org.dbgl.service.ITextService text, Profile profile, Win3Shared.Pending pending, File overlay) {
		return giveUp(shell, text, profile, pending, overlay, true);
	}

	/** @param ask false if the user was asked already (a profile whose installation was never begun, deleted on request) */
	public static boolean giveUp(Shell shell, org.dbgl.service.ITextService text, Profile profile, Win3Shared.Pending pending, File overlay, boolean ask) {
		// not under a Windows that is still running the setup
		if ((pending != null) && Win3Shared.setupRunning(pending)) {
			Mess_.on(shell).key("dialog.win3install.running").warning();
			return false;
		}
		if (ask && !Mess_.on(shell).key("dialog.win3install.confirmundo", new Object[] {profile.getTitle()}).confirm())
			return false;
		try {
			if (pending != null)
				try (UiProgress progress = new UiProgress(shell, text.get("dialog.win3install.finishing"), 400)) {
					Win3Shared.abortInstall(pending, progress::step);
				}
			// the folder for changes: only one DBGL made, in its folder of them
			File overlays = Win3Shared.overlaysDir().getAbsoluteFile();
			if ((overlay != null) && overlays.equals(overlay.getAbsoluteFile().getParentFile())) {
				if (overlay.isDirectory())
					org.apache.commons.io.FileUtils.deleteDirectory(overlay);
				org.apache.commons.io.FileUtils.deleteDirectory(Win3Shared.installDir(overlay)); // also the note of one never begun
			}
			new ProfileRepository().remove(profile, true, true, true);
			return true;
		} catch (java.io.IOException | java.sql.SQLException | RuntimeException e) {
			Mess_.on(shell).exception(e).warning();
			return false;
		}
	}

	/** DOSBox has ended: said, and "Finish" can be chosen */
	private void watch() {
		shell_.getDisplay().timerExec(500, () -> {
			if (shell_.isDisposed())
				return;
			// the process of DOSBox noted while it runs: DBGL may be ended before it
			if ((running_ != null) && running_.isAlive() && !noted_ && inSetup()) {
				Long pid = ExecuteUtils.pidOf(running_);
				if (pid != null)
					try {
						Win3Shared.noteRunning(pending_, pid);
						noted_ = true;
					} catch (java.io.IOException | RuntimeException e) {
						noted_ = true; // not noted: as it was before
					}
			}
			boolean externalEnded = external_ && ((pending_ == null) || !Win3Shared.setupRunning(pending_));
			if (externalEnded)
				external_ = false;
			if (((running_ != null) && !running_.isAlive()) || externalEnded) {
				running_ = null;
				noted_ = false;
				if (pending_ != null)
					Win3Shared.noteNotRunning(pending_);
				if (inSetup())
					try {
						Win3Shared.noteSetupEnded(pending_); // the new files now are the ones of the setup
					} catch (java.io.IOException | RuntimeException e) {
						e.printStackTrace(); // finishing takes every new file then, as it did
					}
				if (!finished_)
					state_.setText(text_.get("dialog.win3install.ended"));
				buttons();
			}
			watch();
		});
	}

	private static boolean dosboxX(Profile prof) {
		return (prof.getDosboxVersion() != null) && StringUtils.defaultString(prof.getDosboxVersion().getFamily()).toLowerCase(Locale.ROOT).contains("dosbox-x");
	}

	/**
	 * Windows of the profile without its overlay, in a copy of the profile for this start (as its setup is started): the
	 * profile itself is not changed. Before the first start the backup and the snapshot are made.
	 */
	private void start() {
		File winCom = null;
		try {
			if (pending_ == null) {
				// a DOSBox started before and still open may be running this very Windows: what it writes would be taken for
				// the setup's, and it would run on files that are put back under it
				if (ExecuteUtils.dosboxRunning() && !Mess_.on(shell_).key("dialog.win3install.otherdosbox").confirm())
					return;
				if (!askLastingBackup())
					return;
				try (UiProgress progress = new UiProgress(shell_, text_.get("dialog.win3install.preparing"), 400)) {
					pending_ = Win3Shared.beginInstall(plan_, profile_.getId(), dosboxX(profile_), progress::step);
				}
			}
			else
				Win3Shared.forgetSetupEnded(pending_); // the setup runs once more: what it writes now is not in the note of the last time
			winCom = Win3x.file(pending_.windows(), "WIN.COM");
		} catch (java.io.IOException | RuntimeException e) {
			Mess_.on(shell_).exception(e).warning();
			buttons();
			return;
		}
		if (winCom == null)
			return;
		List<Mount> was = profile_.getConfiguration().getAutoexec().getMountingpoints();
		String wasSetup = profile_.hasSetup() ? profile_.getSetupString(): null, wasParams = profile_.getSetupParams();
		try {
			List<Mount> without = new ArrayList<>();
			for (Mount m: was)
				if (!(m instanceof OverlayMount))
					without.add(m);
			profile_.getConfiguration().getAutoexec().setMountingpoints(without);
			profile_.setSetupFileLocation(winCom.getPath());
			profile_.setSetupParams(StringUtils.EMPTY);
			Thread before = ExecuteUtils.lastStarted();
			ExecuteUtils.doRunProfile(ExecuteUtils.ProfileRunMode.SETUP, profile_, false, shell_.getDisplay());
			Thread started = ExecuteUtils.lastStarted();
			running_ = started != before ? started: null;
			state_.setText(text_.get("dialog.win3install.running"));
		} catch (java.io.IOException | RuntimeException e) {
			Mess_.on(shell_).exception(e).warning();
		} finally {
			profile_.getConfiguration().getAutoexec().setMountingpoints(was);
			profile_.setSetupFileLocation(wasSetup);
			profile_.setSetupParams(wasParams);
		}
		buttons();
	}

	/**
	 * alpha 55: before the setup runs on the shared Windows the first time, a lasting backup of the Windows folder is offered
	 * (a ZIP archive in the folder of DBGL's backups): DBGL puts Windows back itself when the installation is finished or
	 * given up, but its own backup is gone then.
	 *
	 * @return false if the start was called off
	 */
	private boolean askLastingBackup() throws java.io.IOException {
		File backups = org.dbgl.service.BackupService.backupDir();
		File last = Win3Shared.lastWindowsBackup(windows_, backups);
		String question = text_.get("dialog.win3install.backup", new Object[] {windows_.getPath(), Win3Shared.windowsBackupsDir(backups).getPath()});
		if (last != null)
			question += "\n\n" + text_.get("dialog.win3install.backuplast", new Object[] {last.getName(),
				java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(new java.util.Date(last.lastModified()))});
		int answer = Mess_.on(shell_).txt(question).choose(getDialogTitle(), text_.get("dialog.win3install.backupyes"), text_.get("dialog.win3install.backupno"),
			text_.get("button.cancel"));
		if (answer == SWT.CANCEL)
			return false;
		if (answer == SWT.YES)
			try (UiProgress progress = new UiProgress(shell_, text_.get("dialog.win3install.backingup"), 400)) {
				Win3Shared.backupWindows(windows_, backups, progress::step);
			}
		return true;
	}

	private static String listed(List<String> names) {
		String s = String.join("\n", names.subList(0, Math.min(MAX_LISTED, names.size())));
		return names.size() > MAX_LISTED ? s + "\n...": s;
	}

	/** what the setup wrote into the overlay of the profile, the shared Windows as before; the new programs to choose from */
	private void finish() {
		try {
			Win3Shared.Installed done;
			try (UiProgress progress = new UiProgress(shell_, text_.get("dialog.win3install.finishing"), 400)) {
				done = Win3Shared.finishInstall(pending_, progress::step);
			}
			pending_ = Win3Shared.pending(pending_.dir()); // not finished yet: the program is to be chosen (and confirmed with OK)
			finished_ = true;
			shell_.setDefaultButton(use_);
			StringBuilder s = new StringBuilder(text_.get("dialog.win3install.done", new Object[] {done.moved(), done.restored()}));
			if (done.programs().isEmpty())
				s.append("\n\n").append(text_.get("dialog.win3install.noprograms"));
			if (!done.deleted().isEmpty())
				s.append("\n\n").append(text_.get("dialog.win3install.deleted", new Object[] {listed(done.deleted())}));
			if (!done.changedElsewhere().isEmpty())
				s.append("\n\n").append(text_.get("dialog.win3install.elsewhere", new Object[] {listed(done.changedElsewhere())}));
			state_.setText(s.toString());
			program_.setItems(done.programs().toArray(String[]::new));
			if (!done.programs().isEmpty())
				program_.select(0);
			contents_.layout(true, true);
		} catch (java.io.IOException | RuntimeException e) {
			Mess_.on(shell_).exception(e).warning();
		}
		buttons();
	}

	/** Windows of the profile starts the program chosen */
	private void save() {
		try {
			File winCom = Win3x.file(windows_, "WIN.COM");
			if (winCom != null) {
				profile_.setAutoexecSettings(winCom.getPath(), program_.getText().strip());
				new ProfileRepository().update(profile_);
			}
			if (pending_ != null) { // now the installation is finished
				Win3Shared.forget(pending_);
				pending_ = null;
			}
			result_ = Boolean.TRUE;
			shell_.close();
		} catch (java.io.IOException | java.sql.SQLException | RuntimeException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}
}
