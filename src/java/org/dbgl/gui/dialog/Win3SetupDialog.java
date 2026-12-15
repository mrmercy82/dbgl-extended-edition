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
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.gui.abstractdialog.SizeControlledButtonDialog;
import org.dbgl.gui.controls.Button_;
import org.dbgl.gui.controls.DarkTheme;
import org.dbgl.gui.controls.Mess_;
import org.dbgl.gui.controls.UiProgress;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.aggregate.Template;
import org.dbgl.model.factory.MountFactory;
import org.dbgl.model.factory.ProfileFactory;
import org.dbgl.model.repository.ProfileRepository;
import org.dbgl.service.FileLocationService;
import org.dbgl.util.ExecuteUtils;
import org.dbgl.util.Presets;
import org.dbgl.util.SystemUtils;
import org.dbgl.util.Win3Setup;
import org.dbgl.util.Win3x;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.DirectoryDialog;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;


/**
 * alpha 57: a new Windows 3.x from the disks of the user, with as little to do as possible: the disks are pointed at (files,
 * folders, disk images, ZIP files: see Win3Setup), DBGL gathers their files in a new folder in dosroot, creates the profile
 * (drive C, the settings of the preset Windows 3.1) and runs the setup of Windows with an answer file, without a question.
 * When DOSBox has closed, the profile starts WIN.COM, has SETUP.EXE of Windows as its setup and the two lines the setup of
 * Windows wanted in AUTOEXEC.BAT. Sound, display and further programs follow in later steps of this window.
 */
public class Win3SetupDialog extends SizeControlledButtonDialog<Profile> {

	private static final String SETTING = "win3setup";

	private final List<DosboxVersion> versions_;
	private Text source_, title_, target_, display_, sound_;
	private File displayDir_, soundDir_; // the folders of the drivers in the new drive C, null if none was given
	private Runnable after_; // what follows when DOSBox has closed
	private boolean soundSet_, displaySet_;
	private Combo dosbox_;
	private Label state_;
	private Button start_, cancel_, browse_, noSounds_;
	private Profile profile_;
	private File drive_;
	private String windowsName_;
	private Thread running_;
	private File winCom_;
	private static final String TITLE = "Windows 3.x", FOLDER = "WIN3X";
	private boolean suggesting_;
	private String peeked_, suggestedTitle_ = TITLE, suggestedFolder_ = FOLDER;
	private Win3Setup.Windows peekedWindows_;

	public Win3SetupDialog(Shell parent, List<DosboxVersion> versions) {
		super(parent, "win3setupdialog");
		versions_ = versions;
	}

	@Override
	protected String getDialogTitle() {
		return text_.get("dialog.win3setup.title");
	}

	@Override
	protected boolean prepare() {
		return !versions_.isEmpty();
	}

	@Override
	protected void onShellCreated() {
		contents_.setLayout(new GridLayout(3, false));
		Label info = new Label(contents_, SWT.WRAP);
		info.setText(text_.get("dialog.win3setup.info"));
		GridData infoData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 3, 1);
		infoData.widthHint = 640;
		info.setLayoutData(infoData);

		new Label(contents_, SWT.NONE).setText(text_.get("dialog.win3setup.source"));
		source_ = new Text(contents_, SWT.BORDER);
		GridData sourceData = new GridData(SWT.FILL, SWT.CENTER, true, false);
		sourceData.widthHint = 420;
		source_.setLayoutData(sourceData);
		browse_ = new Button(contents_, SWT.PUSH);
		browse_.setText(text_.get("button.browse"));
		browse_.addListener(SWT.Selection, e -> {
			DirectoryDialog d = new DirectoryDialog(shell_);
			d.setFilterPath(source_.getText());
			String dir = d.open();
			if (dir != null)
				source_.setText(dir);
		});
		source_.setText(StringUtils.defaultString(settings_.getValue("gui", SETTING)));

		new Label(contents_, SWT.NONE).setText(text_.get("dialog.win3shared.gametitle"));
		title_ = new Text(contents_, SWT.BORDER);
		title_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		title_.setText(TITLE);

		new Label(contents_, SWT.NONE).setText(text_.get("dialog.win3setup.target"));
		target_ = new Text(contents_, SWT.BORDER);
		target_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		target_.setTextLimit(8);
		target_.setText(Win3Setup.freeFolder(dosroot(), FOLDER).getName());

		new Label(contents_, SWT.NONE).setText(text_.get("dialog.win3shared.dosbox"));
		dosbox_ = new Combo(contents_, SWT.READ_ONLY);
		dosbox_.setItems(versions_.stream().map(DosboxVersion::getTitle).toArray(String[]::new));
		int def = 0;
		for (int i = 0; i < versions_.size(); i++)
			if (versions_.get(i).isDefault())
				def = i;
		dosbox_.select(def);
		dosbox_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));

		Label hint = new Label(contents_, SWT.WRAP);
		hint.setText(text_.get("dialog.win3setup.drivershint"));
		GridData hintData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 3, 1);
		hintData.widthHint = 640;
		hintData.verticalIndent = 8;
		hint.setLayoutData(hintData);
		display_ = folderRow("dialog.win3setup.display");
		sound_ = folderRow("dialog.win3setup.sound");

		noSounds_ = new Button(contents_, SWT.CHECK);
		noSounds_.setText(text_.get("dialog.win3setup.nosounds"));
		noSounds_.setSelection(true);
		GridData noSoundsData = new GridData(SWT.FILL, SWT.CENTER, true, false, 3, 1);
		noSoundsData.verticalIndent = 8;
		noSounds_.setLayoutData(noSoundsData);
		Label noSoundsInfo = new Label(contents_, SWT.WRAP);
		noSoundsInfo.setText(text_.get("dialog.win3setup.nosoundsinfo"));
		GridData noSoundsInfoData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 3, 1);
		noSoundsInfoData.widthHint = 640;
		noSoundsInfoData.horizontalIndent = 20;
		noSoundsInfo.setLayoutData(noSoundsInfoData);

		state_ = new Label(contents_, SWT.WRAP);
		GridData stateData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 3, 1);
		stateData.widthHint = 640;
		state_.setLayoutData(stateData);

		start_ = Button_.on(okCancelButtons_).text().key("dialog.win3setup.start").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				if (profile_ == null)
					setUp();
				else
					runSetup();
			}
		}).ctrl();
		cancel_ = Button_.on(okCancelButtons_).text().key("button.cancel").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				shell_.close();
			}
		}).ctrl();
		setLayoutDataButtons(start_, cancel_);
		source_.addModifyListener(e -> update());
		title_.addModifyListener(e -> update());
		target_.addModifyListener(e -> update());
		display_.addModifyListener(e -> update());
		sound_.addModifyListener(e -> update());
		update();
		fit();
		DarkTheme.apply(shell_);
	}

	/** all of the window visible: it grows when its text does (the steps of the sound setup), never beyond the screen */
	private void fit() {
		org.eclipse.swt.graphics.Point size = shell_.getSize();
		int want = shell_.computeSize(size.x, SWT.DEFAULT).y;
		int max = shell_.getDisplay().getClientArea().height - 40;
		if (want > size.y)
			shell_.setSize(size.x, Math.min(want, Math.max(size.y, max)));
	}

	/** a row for a folder that may stay empty */
	private Text folderRow(String key) {
		new Label(contents_, SWT.NONE).setText(text_.get(key));
		Text text = new Text(contents_, SWT.BORDER);
		text.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		Button browse = new Button(contents_, SWT.PUSH);
		browse.setText(text_.get("button.browse"));
		browse.addListener(SWT.Selection, e -> {
			DirectoryDialog d = new DirectoryDialog(shell_);
			d.setFilterPath(StringUtils.isBlank(text.getText()) ? source_.getText(): text.getText());
			String dir = d.open();
			if (dir != null)
				text.setText(dir);
		});
		return text;
	}

	/** the language by its name in the language of DBGL, "-" if SETUP.INF names none DBGL knows */
	private String language(String code) {
		if (StringUtils.isBlank(code))
			return "-";
		java.util.Locale ui = java.util.Locale.of(StringUtils.defaultIfBlank(settings_.getValue("locale", "language"), "en"));
		return java.util.Locale.of(code).getDisplayLanguage(ui);
	}

	/** an INI file of the new Windows changed (nothing if it is not there or cannot be read: Windows runs as it is) */
	private static void change(File windows, String name, java.util.function.UnaryOperator<String> how) {
		File f = Win3x.file(windows, name);
		if (f == null)
			return;
		try {
			String was = Win3IniDialog.read(f), now = how.apply(was);
			if (!now.equals(was))
				Win3IniDialog.write(f, now);
		} catch (java.io.IOException | RuntimeException e) {
			e.printStackTrace();
		}
	}

	private static File chosen(Text text) {
		return StringUtils.isBlank(text.getText()) ? null: new File(text.getText().strip());
	}

	/** INSTALL.EXE of the setup of Creative in the folder of the sound driver, null if it has none */
	private static File creative(File dir) {
		return (dir == null) || !dir.isDirectory() ? null: Win3x.file(dir, "INSTALL.EXE");
	}

	private static boolean hasInf(File dir) {
		return (dir != null) && dir.isDirectory() && !org.dbgl.util.Win3Inf.infs(dir).isEmpty();
	}

	private static File dosroot() {
		return FileLocationService.getInstance().getDosroot();
	}

	private File target() {
		String name = target_.getText().strip();
		return name.matches("[A-Za-z0-9_\\-]{1,8}") ? new File(dosroot(), name.toUpperCase(java.util.Locale.ROOT)): null;
	}

	/** what was found where the user points, or what is missing */
	private void update() {
		if ((profile_ != null) || suggesting_)
			return;
		Win3Setup.Source source = Win3Setup.inspect(StringUtils.isBlank(source_.getText()) ? null: new File(source_.getText().strip()));
		// which Windows it is can be read at once, also from disk images: title and folder as long as the user set none
		// (read once for each place chosen, not at every key in the other fields)
		if (source.kind() != Win3Setup.Kind.NONE) {
			String key = source.kind() + "|" + source.parts();
			if (!key.equals(peeked_)) {
				peeked_ = key;
				peekedWindows_ = Win3Setup.peek(source);
			}
			Win3Setup.Windows w = peekedWindows_;
			if (w != null) {
				suggesting_ = true;
				String title = title_.getText().strip(), folder = target_.getText().strip();
				if (TITLE.equals(title) || title.equals(suggestedTitle_)) {
					suggestedTitle_ = w.name();
					title_.setText(suggestedTitle_);
				}
				if (folder.toUpperCase(java.util.Locale.ROOT).startsWith(FOLDER) || folder.equals(suggestedFolder_)) {
					suggestedFolder_ = Win3Setup.freeFolder(dosroot(), w.folder()).getName();
					target_.setText(suggestedFolder_);
				}
				suggesting_ = false;
			}
		}
		File target = target();
		String state;
		boolean ok = false;
		if (source.kind() == Win3Setup.Kind.NONE)
			state = text_.get("dialog.win3setup.nosource");
		else if ((target == null) || target.exists())
			state = text_.get("dialog.win3setup.targetexists", new Object[] {target == null ? target_.getText(): target.getPath()});
		else if ((chosen(display_) != null) && !hasInf(chosen(display_)))
			state = text_.get("dialog.win3setup.nodisplay", new Object[] {chosen(display_).getPath()});
		else if ((chosen(sound_) != null) && (creative(chosen(sound_)) == null) && !hasInf(chosen(sound_)))
			state = text_.get("dialog.win3setup.nosound", new Object[] {chosen(sound_).getPath()});
		else {
			// which Windows, its version and its language, for files in a folder as for disk images
			state = peekedWindows_ != null
					? text_.get("dialog.win3setup.foundwindows", new Object[] {peekedWindows_.name(), StringUtils.defaultIfBlank(peekedWindows_.shortVersion(), "-"), language(peekedWindows_.language())})
					: source.kind() == Win3Setup.Kind.FILES ? text_.get("dialog.win3setup.found"): text_.get("dialog.win3setup.foundimages", new Object[] {source.parts().size()});
			ok = StringUtils.isNotBlank(title_.getText());
		}
		state_.setText(state);
		start_.setEnabled(ok);
		contents_.layout(true, true);
	}

	/** the files into the new folder, the profile, then the setup of Windows */
	private void setUp() {
		Win3Setup.Source source = Win3Setup.inspect(new File(source_.getText().strip()));
		File drive = target();
		if ((source.kind() == Win3Setup.Kind.NONE) || (drive == null) || drive.exists())
			return;
		File install = new File(drive, Win3Setup.INSTALL);
		try {
			try (UiProgress progress = new UiProgress(shell_, text_.get("dialog.win3setup.copying"), 700)) {
				Win3Setup.gather(source, install, progress::step);
			}
			Win3Setup.Windows windows = Win3Setup.windows(install);
			if (windows == null) {
				org.apache.commons.io.FileUtils.deleteDirectory(drive); // made by DBGL just now, nothing else in it
				Mess_.on(shell_).key("dialog.win3setup.notwindows", new Object[] {drive.getPath()}).warning();
				return;
			}
			// disk images: only now it is known which Windows it is; the folder gets its name if the user set none
			if (drive.getName().startsWith(FOLDER)) {
				File named = Win3Setup.freeFolder(dosroot(), windows.folder());
				if (drive.renameTo(named)) {
					drive = named;
					install = new File(drive, Win3Setup.INSTALL);
				}
			}
			Win3Setup.writeAnswer(install);
			// the drivers next to it, as they are: C:\\DRIVERS\\VIDEO and C:\\DRIVERS\\SOUND in DOSBox
			displayDir_ = copyDriver(chosen(display_), new File(drive, "DRIVERS/VIDEO"));
			soundDir_ = copyDriver(chosen(sound_), new File(drive, "DRIVERS/SOUND"));
			DosboxVersion dv = versions_.get(Math.max(0, dosbox_.getSelectionIndex()));
			dv.resetAndLoadConfiguration();
			Profile p = ProfileFactory.create(dv, (Template)null);
			String title = title_.getText().strip();
			p.setTitle(TITLE.equals(title) ? windows.name(): title);
			p.setDeveloper("Microsoft Corporation");
			p.setPublisher("Microsoft Corporation");
			p.setGenre(text_.get("dialog.win3setup.genre"));
			p.setYear(windows.year());
			p.setGameVersionText(windows.shortVersion());
			p.setLanguagesText(windows.language());
			p.getConfiguration().getAutoexec().setMountingpoints(new java.util.ArrayList<>(List.of(MountFactory.createDirMount("C", drive.getPath(), null, null, null, null, null))));
			p.setAutoexecSettings(Win3x.file(install, "SETUP.EXE").getPath(), Win3Setup.setupParameter());
			p.setAutoexecSettings(Boolean.FALSE, Boolean.TRUE);
			Presets.BUILT_IN.stream().filter(x -> x.key().equals("dialog.preset.win31")).findFirst().ifPresent(x -> Presets.apply(p, x));
			profile_ = new ProfileRepository().add(p);
			result_ = profile_;
			drive_ = drive;
			windowsName_ = windows.name();
			settings_.setValue("gui", SETTING, source_.getText());
			for (org.eclipse.swt.widgets.Control c: contents_.getChildren())
				if (!(c instanceof Label))
					c.setEnabled(false);
			runSetup();
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/** the folder of a driver into the new drive C, as it is; null if none was given */
	private File copyDriver(File from, File to) throws java.io.IOException {
		if ((from == null) || !from.isDirectory())
			return null;
		long[] sum = new long[2];
		try (java.util.stream.Stream<java.nio.file.Path> walk = java.nio.file.Files.walk(from.toPath(), 6)) {
			walk.filter(java.nio.file.Files::isRegularFile).forEach(p -> {
				sum[0]++;
				sum[1] += p.toFile().length();
			});
		}
		if ((sum[0] > 3000) || (sum[1] > 64L * 1024 * 1024)) // a driver disk, not a whole drive chosen by mistake
			throw new java.io.IOException(text_.get("dialog.win3setup.toolarge", new Object[] {from.getPath()}));
		org.apache.commons.io.FileUtils.copyDirectory(from, to);
		return to;
	}

	/** the setup of Windows in DOSBox; DBGL goes on when DOSBox has closed */
	private void runSetup() {
		run(ExecuteUtils.ProfileRunMode.NORMAL, text_.get("dialog.win3setup.running"), this::finish);
	}

	private boolean run(ExecuteUtils.ProfileRunMode mode, String state, Runnable after) {
		try {
			Thread before = ExecuteUtils.lastStarted();
			ExecuteUtils.doRunProfile(mode, profile_, false, shell_.getDisplay());
			Thread started = ExecuteUtils.lastStarted();
			running_ = started != before ? started: null;
			if (running_ == null)
				return false;
			after_ = after;
			state_.setText(state);
			start_.setEnabled(false);
			cancel_.setEnabled(false);
			shell_.layout(true, true);
			fit();
			watch();
			return true;
		} catch (java.io.IOException | RuntimeException e) {
			Mess_.on(shell_).exception(e).warning();
			return false;
		}
	}

	private void watch() {
		shell_.getDisplay().timerExec(500, () -> {
			if (shell_.isDisposed())
				return;
			if ((running_ != null) && running_.isAlive()) {
				watch();
				return;
			}
			running_ = null;
			cancel_.setEnabled(true);
			after_.run();
		});
	}

	/** Windows is there: the profile starts it from now on; if not: the setup can be started once more */
	private void finish() {
		File winCom = Win3Setup.installed(drive_);
		if (winCom == null) {
			state_.setText(text_.get("dialog.win3setup.failed", new Object[] {drive_.getPath(), profile_.getTitle()}));
			start_.setText(text_.get("dialog.win3setup.again"));
			start_.setEnabled(true);
			setLayoutDataButtons(start_, cancel_); // the longer text needs a wider button
			shell_.layout(true, true); // the row of the buttons grows with them
			return;
		}
		try {
			File windows = winCom.getParentFile();
			File temp = Win3x.folder(windows, "TEMP") != null ? Win3x.folder(windows, "TEMP"): new File(windows, "TEMP");
			java.nio.file.Files.createDirectories(temp.toPath());
			profile_.setAutoexecSettings(winCom.getPath(), StringUtils.EMPTY);
			File setup = Win3x.file(windows, "SETUP.EXE");
			if (setup != null) { // the setup of Windows under DOS: display, keyboard and mouse, also when Windows no longer starts
				profile_.setSetupFileLocation(setup.getPath());
				profile_.setSetupParams(StringUtils.EMPTY);
			}
			profile_.getConfiguration().getAutoexec().setCustomSection(1, String.join(SystemUtils.EOLN, Win3Setup.prelaunch()));
			change(windows, "PROGMAN.INI", Win3Setup::maximizeProgman); // the Program Manager fills the screen
			if (noSounds_.getSelection())
				change(windows, "WIN.INI", Win3Setup::silence);
			new ProfileRepository().update(profile_);
			result_ = profile_;
			winCom_ = winCom;
			if ((displayDir_ == null) && (soundDir_ == null)) {
				Mess_.on(shell_).key("dialog.win3setup.done", new Object[] {windowsName_, profile_.getTitle(), drive_.getPath()}).display();
				shell_.close();
				return;
			}
			start_.setEnabled(false);
			soundStep();
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/** the values of the Sound Blaster of DOSBox as the profile has them */
	private java.util.Map<String, String> dosboxSound() {
		return org.dbgl.util.Win3Drivers.dosboxSound(profile_.getCombinedConfigurationForReading());
	}

	private String soundSteps() {
		return text_.get("dialog.win3setup.soundsteps", new Object[] {StringUtils.defaultIfBlank(dosboxSound().get("irq"), "7"), "C:\\WINDOWS"});
	}

	/**
	 * Sound: the setup of Creative cannot be answered for the user (only it unpacks its files), so its answers are shown before
	 * and while it runs; when DOSBox has closed, the values of the driver are set to those of DOSBox. A folder with a setup
	 * file instead goes to the drivers window with the one of the display.
	 */
	private void soundStep() {
		File install = creative(soundDir_);
		if (install == null) {
			displayStep();
			return;
		}
		int answer = Mess_.on(shell_).txt(soundSteps()).choose(getDialogTitle(), text_.get("dialog.win3setup.soundstart"), text_.get("dialog.win3setup.skip"), null);
		if (answer != SWT.YES) {
			displayStep();
			return;
		}
		String wasSetup = profile_.hasSetup() ? profile_.getSetupString(): null;
		boolean started;
		try { // as the setup program of the profile for this start only (the start works on a copy made right away)
			profile_.setSetupFileLocation(install.getPath());
			started = run(ExecuteUtils.ProfileRunMode.SETUP, soundSteps(), this::soundDone);
		} finally {
			profile_.setSetupFileLocation(wasSetup);
		}
		if (!started)
			displayStep();
	}

	private void soundDone() {
		try {
			Win3x.Install in = Win3x.of(winCom_);
			if ((in == null) || Win3x.sound(in).isEmpty()) {
				if (Mess_.on(shell_).key("dialog.win3setup.soundmissing").confirm())
					soundStep();
				else
					displayStep();
				return;
			}
			alignSound(in);
			soundSet_ = true;
			// the setup of Creative finishes its work at the next start of Windows: once now, before the display driver
			String text = text_.get("dialog.win3setup.soundwindows");
			Mess_.on(shell_).txt(text).display();
			if (run(ExecuteUtils.ProfileRunMode.NORMAL, text, () -> {
				try {
					Win3x.Install after = Win3x.of(winCom_);
					if (after != null)
						alignSound(after); // again, should the part in Windows have set its own values
				} catch (java.io.IOException | RuntimeException e) {
					Mess_.on(shell_).exception(e).warning();
				}
				displayStep();
			}))
				return;
		} catch (java.io.IOException | RuntimeException e) {
			Mess_.on(shell_).exception(e).warning();
		}
		displayStep();
	}

	/** port, IRQ and DMA of the Sound Blaster driver of Windows set to those of DOSBox, where they differ */
	private void alignSound(Win3x.Install in) throws java.io.IOException {
		List<org.dbgl.util.Win3Drivers.Change> changes = org.dbgl.util.Win3Drivers.soundToDosbox(in, dosboxSound());
		File ini = Win3x.file(in, "SYSTEM.INI");
		if (!changes.isEmpty() && (ini != null))
			Win3IniDialog.write(ini, org.dbgl.util.Win3Drivers.apply(Win3IniDialog.read(ini), changes));
	}

	/** Display (and a sound driver with a setup file): in the drivers window, with the folders chosen and a suggestion */
	private void displayStep() {
		List<File> folders = new java.util.ArrayList<>();
		if (displayDir_ != null)
			folders.add(displayDir_);
		if ((soundDir_ != null) && (creative(soundDir_) == null))
			folders.add(soundDir_);
		if (!folders.isEmpty()) {
			state_.setText(StringUtils.EMPTY);
			String suggested = displayDir_ == null ? null: Win3DriversDialog.suggested(winCom_, displayDir_);
			Mess_.on(shell_).txt(suggested == null ? text_.get("dialog.win3setup.driverschoose"): text_.get("dialog.win3setup.driversnext", new Object[] {suggested})).display();
			displaySet_ = Boolean.TRUE.equals(new Win3DriversDialog(shell_, profile_, winCom_, folders).open());
		}
		String yes = text_.get("dialog.win3setup.set"), no = text_.get("dialog.win3setup.notset");
		Mess_.on(shell_).key("dialog.win3setup.doneall", new Object[] {windowsName_, profile_.getTitle(), drive_.getPath(), soundSet_ ? yes: no, displaySet_ ? yes: no}).display();
		shell_.close();
	}
}
