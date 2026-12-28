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
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.gui.abstractdialog.SizeControlledButtonDialog;
import org.dbgl.gui.controls.Button_;
import org.dbgl.gui.controls.DarkTheme;
import org.dbgl.gui.controls.Mess_;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.conf.Configuration;
import org.dbgl.util.Win3Extras;
import org.dbgl.util.Win3Drivers;
import org.dbgl.util.Win3Drivers.Change;
import org.dbgl.util.Win3x;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;


/**
 * alpha 55 (W3-3): the drivers of the Windows 3.x a profile starts (display, sound) next to what DOSBox is set to, and SYSTEM.INI
 * fitted to DOSBox: the values of the sound (safe), Windows Setup started (SETUP.EXE under DOS, for display, keyboard, mouse),
 * (alpha 57: the experimental entering of the S3 or SB16 driver from the folder SYSTEM is gone). Before each change
 * SYSTEM.INI as it was goes next to it (SYSTEM.INI.dbgl-bak, see Win3IniDialog.write).
 */
public class Win3DriversDialog extends SizeControlledButtonDialog<Boolean> {

	/** before a line that says whether Windows and DOSBox fit: yes, no */
	private static final String YES = "\u2713 ", NO = "\u2717 ";

	private final Profile profile_;
	private final File winCom_;
	private Win3x.Install in_;
	/** the folder over the Windows folder in the overlay of the profile, or null */
	private File over_;
	private Label display_, displayDosbox_, displayState_, sound_, soundDosbox_, soundState_;
	private Button sync_, setup_, restore_, creative_;
	// alpha 55: the drivers the setup files offer (SETUP.INF of Windows, OEMSETUP.INF of a driver disk)
	private org.eclipse.swt.widgets.Combo infDisplay_, infSound_;
	private Button infDisplayEnter_, infSoundEnter_;
	private Label infState_, extras_;
	private boolean displayChosen_, soundChosen_; // the user chose an entry of the list: DBGL no longer chooses for him
	private Button extrasAdd_;
	private final java.util.Deque<Win3Extras.Kind> pendingExtras_ = new java.util.ArrayDeque<>();
	/** the DOSBox that runs with the setup of an extra program: the window stays until it has closed (the programs left would be dropped) */
	private Thread extraRunning_;
	private final Map<Win3Extras.Kind, File> placedExtras_ = new java.util.EnumMap<>(Win3Extras.Kind.class);
	private final List<File> infFolders_ = new java.util.ArrayList<>();
	private List<org.dbgl.util.Win3Inf.Driver> infDisplays_ = List.of(), infSounds_ = List.of();

	public Win3DriversDialog(Shell parent, Profile profile, File winCom) {
		super(parent, "win3driversdialog");
		profile_ = profile;
		winCom_ = winCom;
	}

	/** alpha 57: with folders of drivers already chosen (the assistant for a new Windows); the first is the one of the display */
	public Win3DriversDialog(Shell parent, Profile profile, File winCom, List<File> folders) {
		this(parent, profile, winCom);
		infFolders_.addAll(folders);
	}

	/** the display driver the window suggests of the first folder handed over, null if none */
	public static String suggested(File winCom, File folder) {
		Win3x.Install in = Win3x.of(winCom);
		if (in == null)
			return null;
		String fonts = null;
		try {
			File setupInf = Win3x.file(Win3x.folders(in, "SYSTEM").isEmpty() ? in.dir(): Win3x.folders(in, "SYSTEM").get(0), "SETUP.INF");
			fonts = setupInf == null ? null: org.dbgl.util.Win3Inf.read(setupInf);
		} catch (IOException e) {
			// without the fonts then
		}
		List<org.dbgl.util.Win3Inf.Driver> all = new java.util.ArrayList<>();
		for (File f: org.dbgl.util.Win3Inf.infs(folder))
			try {
				all.addAll(org.dbgl.util.Win3Inf.displays(org.dbgl.util.Win3Inf.read(f), fonts, f));
			} catch (IOException e) {
				// not to be read: as not there
			}
		int i = org.dbgl.util.Win3Inf.suggest(all, folder);
		return i < 0 ? null: all.get(i).description();
	}

	@Override
	protected String getDialogTitle() {
		return text_.get("dialog.win3drivers.title");
	}

	@Override
	protected boolean prepare() {
		in_ = Win3x.of(winCom_);
		if (in_ == null)
			return false;
		// alpha 55: a shared Windows - as the profile sees it through its overlay, and changes go into the overlay
		over_ = Win3x.overlayOf(profile_, in_.dir());
		in_ = Win3x.over(in_, over_);
		return true;
	}

	@Override
	protected String helpTopic() {
		return "win3drivers";
	}

	@Override
	protected void onShellCreated() {
		shell_.addListener(SWT.Close, e -> {
			if ((extraRunning_ != null) && extraRunning_.isAlive())
				e.doit = false;
		});
		contents_.setLayout(new GridLayout(1, false));
		Label info = new Label(contents_, SWT.WRAP);
		info.setText(text_.get("dialog.win3drivers.info", new Object[] {profile_.getTitle(), in_.dir().getPath()})
				+ (over_ == null ? "": "\n" + text_.get("dialog.win3drivers.sharedshort")));
		GridData infoData = new GridData(SWT.FILL, SWT.BEGINNING, true, false);
		infoData.widthHint = 640;
		info.setLayoutData(infoData);

		Group display = group("dialog.win3drivers.displaygroup");
		display_ = label(display);
		displayDosbox_ = label(display);
		displayState_ = label(display);

		Group sound = group("dialog.win3drivers.soundgroup");
		sound_ = label(sound);
		soundDosbox_ = label(sound);
		soundState_ = label(sound);
		sync_ = button(sound, "dialog.win3drivers.syncsound", () -> write(Win3Drivers.soundToDosbox(in_, dosboxSound())));
		// alpha 57: the setup of Creative for the Sound Blaster 16, for a Windows the assistant set up without it. Its files
		// are in C:\\DRIVERS\\SOUND already (the assistant put them there), or a folder or ZIP file is asked for
		creative_ = new Button(sound, SWT.PUSH);
		creative_.setText(text_.get("dialog.win3drivers.creative"));
		org.eclipse.swt.widgets.Menu creativeMenu = folderOrZipMenu(creative_, this::driveC, this::creativeSetup);
		creative_.addListener(SWT.Selection, e -> {
			File drive = driveC(), drivers = drive == null ? null: Win3x.folder(drive, "DRIVERS"), there = drivers == null ? null: Win3x.folder(drivers, "SOUND");
			File install = there == null ? null: Win3Extras.holding(there, "INSTALL.EXE", 0);
			if (install != null)
				creativeRun(Win3x.file(install, "INSTALL.EXE"));
			else {
				org.eclipse.swt.graphics.Rectangle r = creative_.getBounds();
				creativeMenu.setLocation(creative_.getParent().toDisplay(r.x, r.y + r.height));
				creativeMenu.setVisible(true);
			}
		});

		// alpha 57: the runtime programs and small drivers many games need - what this Windows has, and the rest on request
		Group extras = group("dialog.win3drivers.extrasgroup");
		if (over_ != null)
			label(extras).setText(text_.get("dialog.win3drivers.extrasshared"));
		extras_ = label(extras);
		extrasAdd_ = button(extras, "dialog.win3drivers.extrasadd", () -> {
		});
		org.dbgl.gui.SettingTips.set(extrasAdd_, text_.get("dialog.win3drivers.extrasinfo")); // alpha 60: no longer in the window itself
		folderOrZip(extrasAdd_, () -> driveC(), this::addExtras);

		Group inf = group("dialog.win3drivers.infgroup");
		org.eclipse.swt.widgets.Composite rows = new org.eclipse.swt.widgets.Composite(inf, SWT.NONE);
		GridLayout rl = new GridLayout(3, false);
		rl.marginWidth = 0;
		rl.marginHeight = 0;
		rows.setLayout(rl);
		rows.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		new Label(rows, SWT.NONE).setText(text_.get("dialog.win3drivers.displaygroup"));
		infDisplay_ = new org.eclipse.swt.widgets.Combo(rows, SWT.READ_ONLY);
		infDisplay_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		infDisplayEnter_ = new Button(rows, SWT.PUSH);
		infDisplayEnter_.setText(text_.get("dialog.win3drivers.infenter"));
		infDisplayEnter_.addListener(SWT.Selection, e -> enterFromInf(infDisplays_, infDisplay_, false));
		new Label(rows, SWT.NONE).setText(text_.get("dialog.win3drivers.soundgroup"));
		infSound_ = new org.eclipse.swt.widgets.Combo(rows, SWT.READ_ONLY);
		infSound_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		infSoundEnter_ = new Button(rows, SWT.PUSH);
		infSoundEnter_.setText(text_.get("dialog.win3drivers.infenter"));
		infSoundEnter_.addListener(SWT.Selection, e -> enterFromInf(infSounds_, infSound_, true));
		infState_ = label(inf);
		Button infChoose = button(inf, "dialog.win3drivers.inffolder", () -> {
		});
		org.dbgl.gui.SettingTips.set(infChoose, text_.get("dialog.win3drivers.infinfo"));
		folderOrZip(infChoose, () -> in_.dir(), this::addDrivers);
		infDisplay_.addListener(SWT.Selection, e -> {
			displayChosen_ = true;
			infButtons();
		});
		infSound_.addListener(SWT.Selection, e -> {
			soundChosen_ = true;
			infButtons();
		});

		Group setup = group("dialog.win3drivers.setupgroup");
		Label setupInfo = label(setup);
		setupInfo.setText(text_.get("dialog.win3drivers.setupend"));
		setup_ = button(setup, "dialog.win3drivers.setup", this::startSetup);
		org.dbgl.gui.SettingTips.set(setup_, text_.get("dialog.win3drivers.setupinfo"));
		// alpha 57: the last backup of this Windows folder put back from here, where a driver made Windows fail
		restore_ = button(setup, "dialog.win3drivers.restore", () -> {
			File last = over_ != null ? null: org.dbgl.util.Win3Shared.lastWindowsBackup(in_.dir(), org.dbgl.service.BackupService.backupDir());
			if (last != null) {
				org.dbgl.gui.controls.BackupManager.restoreWindows3x(shell_, last);
				refresh();
			}
		});

		Button close = Button_.on(okCancelButtons_).text().key("button.close").listen(new org.eclipse.swt.events.SelectionAdapter() {
			@Override
			public void widgetSelected(org.eclipse.swt.events.SelectionEvent event) {
				shell_.close();
			}
		}).ctrl();
		setLayoutDataButtons(close);
		refresh();
		if (!infFolders_.isEmpty()) { // handed over by the assistant: its suggestion is chosen, entering it stays a click of the user
			int i = org.dbgl.util.Win3Inf.suggest(infDisplays_, infFolders_.get(0));
			if (i >= 0) {
				infDisplay_.select(i);
				infButtons();
			}
		}
		// all of it visible on opening (the size saved, or 800x600 at first, may be too low for the four groups)
		org.eclipse.swt.graphics.Point size = shell_.getSize();
		int want = shell_.computeSize(size.x, SWT.DEFAULT).y;
		int max = shell_.getDisplay().getClientArea().height - 40;
		if (want > size.y)
			shell_.setSize(size.x, Math.min(want, Math.max(size.y, max)));
		DarkTheme.apply(shell_);
	}

	private Group group(String key) {
		Group g = new Group(contents_, SWT.NONE);
		g.setText(text_.get(key));
		g.setLayout(new GridLayout(1, false));
		g.setLayoutData(new GridData(SWT.FILL, SWT.BEGINNING, true, false));
		return g;
	}

	private static Label label(Group g) {
		Label l = new Label(g, SWT.WRAP);
		GridData d = new GridData(SWT.FILL, SWT.CENTER, true, false);
		d.widthHint = 600;
		l.setLayoutData(d);
		return l;
	}

	/** the button asks whether a folder or a ZIP file is chosen (as the fields of the assistant do), then hands on the choice */
	private void folderOrZip(Button button, java.util.function.Supplier<File> from, java.util.function.Consumer<File> chosen) {
		org.eclipse.swt.widgets.Menu menu = folderOrZipMenu(button, from, chosen);
		button.addListener(SWT.Selection, e -> {
			org.eclipse.swt.graphics.Rectangle r = button.getBounds();
			menu.setLocation(button.getParent().toDisplay(r.x, r.y + r.height));
			menu.setVisible(true);
		});
	}

	private org.eclipse.swt.widgets.Menu folderOrZipMenu(Button button, java.util.function.Supplier<File> from, java.util.function.Consumer<File> chosen) {
		org.eclipse.swt.widgets.Menu menu = new org.eclipse.swt.widgets.Menu(button);
		org.eclipse.swt.widgets.MenuItem asFolder = new org.eclipse.swt.widgets.MenuItem(menu, SWT.PUSH);
		asFolder.setText(text_.get("dialog.win3setup.browsefolder"));
		asFolder.addListener(SWT.Selection, e -> {
			org.eclipse.swt.widgets.DirectoryDialog d = new org.eclipse.swt.widgets.DirectoryDialog(shell_);
			File start = from.get();
			if (start != null)
				d.setFilterPath(start.getPath());
			String dir = d.open();
			if (dir != null)
				chosen.accept(new File(dir));
		});
		org.eclipse.swt.widgets.MenuItem asFile = new org.eclipse.swt.widgets.MenuItem(menu, SWT.PUSH);
		asFile.setText(text_.get("dialog.win3setup.browsefile"));
		asFile.addListener(SWT.Selection, e -> {
			org.eclipse.swt.widgets.FileDialog d = new org.eclipse.swt.widgets.FileDialog(shell_, SWT.OPEN);
			d.setFilterExtensions(new String[] {"*.zip;*.ZIP", "*"});
			File start = from.get();
			if (start != null)
				d.setFilterPath(start.getPath());
			String file = d.open();
			if (file != null)
				chosen.accept(new File(file));
		});
		return menu;
	}

	/** the folder or ZIP file with the disks of the Sound Blaster 16: onto drive C if it is not there, then its setup */
	private void creativeSetup(File chosen) {
		File drive = driveC();
		if (drive == null)
			return;
		try {
			File install = null;
			if (chosen.isDirectory() && (Win3Extras.dosPath(drive, chosen) != null)) { // on drive C already
				File holds = Win3Extras.holding(chosen, "INSTALL.EXE", 0);
				install = holds == null ? null: Win3x.file(holds, "INSTALL.EXE");
			} else {
				Win3Extras.Found found = Win3Extras.inspect(chosen);
				if ((found != null) && found.readable() && (found.kind() == Win3Extras.Kind.SOUND)) {
					File holds = Win3Extras.place(found, new File(drive, Win3Extras.folder(Win3Extras.Kind.SOUND)));
					if (found.archive())
						said(chosen);
					install = holds == null ? null: Win3x.file(holds, "INSTALL.EXE");
				}
			}
			if (install == null) {
				Mess_.on(shell_).key("dialog.win3drivers.creativenone", new Object[] {chosen.getPath()}).display();
				return;
			}
			creativeRun(install);
		} catch (IOException | RuntimeException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/**
	 * The setup of Creative as the assistant runs it: its answers shown before, DOSBox with INSTALL.EXE, then the values of
	 * the driver set to those of DOSBox, Windows once (the setup finishes its work there) and the values once more.
	 */
	private void creativeRun(File install) {
		creativeRun(install, true);
	}

	private void creativeRun(File install, boolean first) {
		File drive = driveC();
		if ((install == null) || (drive == null) || (first && !backupFirst())) // (a second try does not ask for the backup again)
			return;
		String steps = text_.get("dialog.win3setup.soundsteps",
			new Object[] {StringUtils.defaultIfBlank(dosboxSound().get("irq"), "7"), StringUtils.defaultIfBlank(Win3Extras.dosPath(drive, in_.dir()), "C:\\WINDOWS")});
		if (Mess_.on(shell_).txt(steps).choose(getDialogTitle(), text_.get("dialog.win3setup.soundstart"), text_.get("dialog.win3setup.skip"), null) != SWT.YES)
			return;
		Thread setup = startWith(install.getPath(), StringUtils.EMPTY);
		if (setup == null)
			return;
		result_ = Boolean.TRUE;
		waitThen(setup, () -> {
			try {
				Win3x.Install after = Win3x.of(winCom_);
				if ((after == null) || Win3x.sound(after).isEmpty()) {
					refresh();
					if (Mess_.on(shell_).key("dialog.win3setup.soundmissing").confirm())
						creativeRun(install, false);
					return;
				}
				alignSound(after);
				Mess_.on(shell_).key("dialog.win3setup.soundwindows").display();
				Thread windows = startWith(winCom_.getPath(), StringUtils.EMPTY);
				waitThen(windows, () -> {
					try {
						Win3x.Install then = Win3x.of(winCom_);
						if (then != null)
							alignSound(then); // again, should the part in Windows have set its own values
					} catch (IOException | RuntimeException e) {
						Mess_.on(shell_).exception(e).warning();
					}
					refresh();
				});
			} catch (IOException | RuntimeException e) {
				Mess_.on(shell_).exception(e).warning();
				refresh();
			}
		});
	}

	/** port, IRQ and DMA of the Sound Blaster driver of Windows set to those of DOSBox, where they differ */
	private void alignSound(Win3x.Install in) throws IOException {
		List<Change> changes = Win3Drivers.soundToDosbox(in, dosboxSound());
		File ini = Win3x.file(in, "SYSTEM.INI");
		if (!changes.isEmpty() && (ini != null))
			Win3IniDialog.write(ini, Win3Drivers.apply(Win3IniDialog.read(ini), changes));
	}

	/** DOSBox with this program as the setup program of the profile, for this start only; null if it did not start */
	private Thread startWith(String program, String params) {
		String wasSetup = profile_.hasSetup() ? profile_.getSetupString(): null, wasParams = profile_.getSetupParams();
		try { // (the start works on a copy made right away)
			Thread before = org.dbgl.util.ExecuteUtils.lastStarted();
			profile_.setSetupFileLocation(program);
			profile_.setSetupParams(params);
			org.dbgl.util.ExecuteUtils.doRunProfile(org.dbgl.util.ExecuteUtils.ProfileRunMode.SETUP, profile_, false, shell_.getDisplay());
			Thread now = org.dbgl.util.ExecuteUtils.lastStarted();
			return now != before ? now: null;
		} catch (IOException | RuntimeException e) {
			Mess_.on(shell_).exception(e).warning();
			return null;
		} finally {
			profile_.setSetupFileLocation(wasSetup);
			profile_.setSetupParams(wasParams);
		}
	}

	/** the window locked while DOSBox runs (it stays open, nothing else is changed in Windows from here), then what follows */
	private void waitThen(Thread running, Runnable then) {
		contents_.setEnabled(false);
		extraRunning_ = running;
		waitStep(running, then);
	}

	private void waitStep(Thread running, Runnable then) {
		shell_.getDisplay().timerExec(500, () -> {
			if (shell_.isDisposed())
				return;
			if ((running != null) && running.isAlive())
				waitStep(running, then);
			else {
				contents_.setEnabled(true);
				then.run();
			}
		});
	}

	/**
	 * A folder with setup files of drivers joins the lists; a ZIP file with a driver is unpacked into the folder of drivers on
	 * drive C first (C:\\DRIVERS\\..., where the assistant puts them; not again if it is there).
	 */
	private void addDrivers(File chosen) {
		File folder = chosen;
		try {
			if (chosen.isFile()) {
				Win3Extras.Found found = Win3Extras.inspect(chosen);
				File drive = driveC();
				// (the sound driver of Creative comes with its own setup program, not with a setup file: nothing to list here)
				boolean driver = (found != null) && found.readable() && (found.kind() == Win3Extras.Kind.DISPLAY);
				if (!driver || (drive == null)) {
					Mess_.on(shell_).key("dialog.win3drivers.infnone", new Object[] {chosen.getPath()}).display();
					return;
				}
				File target = null;
				if (Win3Extras.known(chosen) != null)
					target = new File(drive, Win3Extras.displayFolder(found, 0));
				for (int nth = 0; (target == null) && (nth < 20); nth++) // an archive DBGL has no name for: the first folder free
					if (!new File(drive, Win3Extras.displayFolder(found, nth)).exists())
						target = new File(drive, Win3Extras.displayFolder(found, nth));
				if (target == null)
					return;
				folder = target.isDirectory() ? Win3Extras.holding(target, Win3Extras.marker(found.kind()), 0): null;
				if (folder == null) {
					folder = Win3Extras.place(found, target);
					said(chosen);
				}
				if (folder == null)
					folder = target;
			}
			if (org.dbgl.util.Win3Inf.infs(folder).isEmpty())
				Mess_.on(shell_).key("dialog.win3drivers.infnone", new Object[] {chosen.getPath()}).display();
			else if (!infFolders_.contains(folder))
				infFolders_.add(folder);
		} catch (IOException | RuntimeException e) {
			Mess_.on(shell_).exception(e).warning();
		}
		refresh();
	}

	/** says how many files of an archive were left out for their names, if any */
	private void said(File archive) {
		int skipped = Win3Extras.skipped(archive);
		if (skipped > 0)
			Mess_.on(shell_).txt(archive.getName() + ": " + text_.get("dialog.win3setup.skipped", new Object[] {skipped})).display();
	}

	private Button button(Group g, String key, Runnable action) {
		Button b = new Button(g, SWT.PUSH);
		b.setText(text_.get(key));
		b.addListener(SWT.Selection, e -> action.run());
		return b;
	}

	private Configuration applies() {
		return profile_.getCombinedConfigurationForReading();
	}

	private Map<String, String> dosboxSound() {
		return Win3Drivers.dosboxSound(applies());
	}

	/** what Windows and DOSBox are set to now, and which buttons there is something to do for */
	private void refresh() {
		in_ = Win3x.over(Win3x.of(winCom_), over_);
		if (restore_ != null)
			restore_.setEnabled((over_ == null) && (org.dbgl.util.Win3Shared.lastWindowsBackup(in_.dir(), org.dbgl.service.BackupService.backupDir()) != null));
		String drv = StringUtils.defaultIfBlank(in_.system().get("boot", "display.drv"), "-");
		String desc = in_.system().get("boot.description", "display.drv");
		display_.setText(text_.get("dialog.win3drivers.display", new Object[] {StringUtils.isBlank(desc) ? drv: drv + " (" + desc.strip() + ")"}));
		displayDosbox_.setText(text_.get("dialog.win3drivers.dosbox", new Object[] {"[dosbox] machine=" + StringUtils.defaultString(applies().getValue("dosbox", "machine"))}));
		String wave = StringUtils.defaultIfBlank(in_.system().get("drivers", "wave"), "-");
		Map<String, String> windows = Win3x.sound(in_), dosbox = dosboxSound();
		sound_.setText(text_.get("dialog.win3drivers.sound", new Object[] {windows.isEmpty() ? wave + " - " + text_.get("dialog.win3drivers.nosb"): wave + ", " + values(windows)}));
		soundDosbox_.setText(text_.get("dialog.win3drivers.dosbox", new Object[] {"[sblaster] sbtype=" + Win3Drivers.dosboxSbtype(applies()) + ", " + values(dosbox)}));
		List<Change> sync = Win3Drivers.soundToDosbox(in_, dosbox);
		soundState_.setText(windows.isEmpty() ? "": sync.isEmpty() ? YES + text_.get("dialog.win3drivers.soundsame"): NO + text_.get("dialog.win3drivers.soundother", new Object[] {lines(sync)}));
		// the display: an S3 driver needs the S3 card of DOSBox; the drivers of Windows for VGA run on every card of DOSBox since VGA
		String machine = StringUtils.defaultString(applies().getValue("dosbox", "machine")).toLowerCase(java.util.Locale.ROOT);
		String d = drv.toLowerCase(java.util.Locale.ROOT);
		boolean vgaCard = machine.startsWith("svga") || machine.startsWith("vga") || machine.startsWith("vesa");
		if (Win3x.s3Display(in_))
			displayState_.setText(machine.startsWith("svga_s3") ? YES + text_.get("dialog.win3drivers.displaysame"): NO + text_.get("dialog.win3drivers.displayother", new Object[] {drv}));
		else if ((d.equals("vga.drv") || d.equals("supervga.drv") || d.equals("vgamono.drv")) && vgaCard)
			displayState_.setText(YES + text_.get("dialog.win3drivers.displaysame"));
		else {
			// alpha 57: the drivers for the other cards of DOSBox (ET4000, Paradise) are told by their description
			String needs = Win3Extras.machineOf(StringUtils.defaultString(in_.system().get("boot.description", "display.drv")));
			displayState_.setText(needs == null ? text_.get("dialog.win3drivers.displayunknown", new Object[] {drv})
					: machine.equals(needs) ? YES + text_.get("dialog.win3drivers.displaysame"): NO + text_.get("dialog.win3drivers.displaycard", new Object[] {drv, needs}));
		}
		sync_.setEnabled(!sync.isEmpty());
		// (not for a Windows shared by a game, and not for Windows 3.0, which has no sound drivers of this kind)
		creative_.setEnabled((over_ == null) && (driveC() != null) && !Win3Extras.windows30(in_.dir()));
		setup_.setEnabled(Win3x.file(in_.dir(), "SETUP.EXE") != null);
		loadInfs();
		StringBuilder lines = new StringBuilder();
		boolean missing = false;
		// Windows 3.0: of the programs only WinG runs with it (tried); the others and the driver for audio CDs are not offered
		boolean windows30 = Win3Extras.windows30(in_.dir());
		for (Win3Extras.Kind kind: Win3Extras.PROGRAMS) {
			if (windows30 && (kind != Win3Extras.Kind.WING))
				continue;
			boolean has = Win3Extras.installed(kind, in_.dir());
			missing |= !has;
			String version = has ? Win3Extras.installedVersion(kind, in_.dir()): "";
			lines.append(has ? YES: NO).append(extraTitle(kind)).append(version.isEmpty() ? "": " " + version).append('\n');
		}
		boolean cd = Win3Extras.cdAudioInstalled(in_.dir());
		String cdTitle = text_.get("dialog.win3drivers.cdaudio");
		File cdSystem = Win3x.folder(in_.dir(), "SYSTEM");
		String cdVersion = cd && (cdSystem != null) ? Win3Extras.fileVersion(Win3x.file(cdSystem, "MCICDA.DRV")): "";
		if (windows30)
			lines.append(text_.get("dialog.win3drivers.extras30"));
		else
			lines.append(cd ? YES: NO).append(cdTitle.substring(0, 1).toUpperCase()).append(cdTitle.substring(1)).append(cdVersion.isEmpty() ? "": " " + cdVersion);
		extras_.setText(lines.toString());
		extrasAdd_.setEnabled((over_ == null) && (missing || (!cd && !windows30)) && (driveC() != null));
		contents_.layout(true, true);
		shell_.layout(true, true);
	}

	private String extraTitle(Win3Extras.Kind kind) {
		String title = Win3Extras.title(kind);
		if (title != null)
			return title;
		String joystick = text_.get("dialog.win3setup.joystick");
		return joystick.substring(0, 1).toUpperCase() + joystick.substring(1);
	}

	/** the folder that is drive C of the profile and holds this Windows; null if it is not on such a drive (an image, another letter) */
	private File driveC() {
		try {
			java.nio.file.Path windows = in_.dir().getCanonicalFile().toPath();
			for (org.dbgl.model.conf.mount.Mount m: profile_.getConfiguration().getAutoexec().getMountingpoints())
				if ((m instanceof org.dbgl.model.conf.mount.DirMount dm) && !(m instanceof org.dbgl.model.conf.mount.OverlayMount) && !(m instanceof org.dbgl.model.conf.mount.PhysFsMount)
						&& !m.isUnmounted() && m.matchesDrive('C')) {
					File root = dm.getCanonicalPath();
					if (windows.startsWith(root.toPath()))
						return root;
				}
		} catch (IOException | RuntimeException e) {
			// as not found
		}
		return null;
	}

	/**
	 * alpha 57: what is missing of the extra programs, from a folder with the downloads: the driver for audio CDs and the
	 * joystick driver entered by DBGL, the programs by their own setups under Windows, one after the other, each with what to
	 * click shown before (as the assistant for a new Windows does it).
	 */
	private void addExtras(File folder) {
		File drive = driveC();
		if (drive == null)
			return;
		File windows = in_.dir();
		boolean windows30 = Win3Extras.windows30(windows); // only WinG then, which runs with it: no warning, the backup is offered
		List<Win3Extras.Found> found = new java.util.ArrayList<>();
		// a folder with the downloads (archives or unpacked), or one archive
		Win3Extras.Found one = folder.isFile() ? Win3Extras.inspect(folder): null;
		for (Win3Extras.Found f: folder.isFile() ? (one == null ? List.<Win3Extras.Found>of(): List.of(one)): Win3Extras.scan(folder))
			if (Win3Extras.PROGRAMS.contains(f.kind()) && f.readable() && !Win3Extras.installed(f.kind(), windows) && (!windows30 || (f.kind() == Win3Extras.Kind.WING)))
				found.add(f);
		boolean cd = !windows30 && !Win3Extras.cdAudioInstalled(windows) && ((Win3x.file(folder, "MCICDA.DR_") != null) || (Win3x.file(folder, "MCICDA.DRV") != null)
				|| (Win3x.file(new File(drive, "INSTALL"), "MCICDA.DR_") != null) || (Win3x.file(new File(drive, "INSTALL"), "MCICDA.DRV") != null));
		if (found.isEmpty() && !cd) {
			Mess_.on(shell_).key("dialog.win3drivers.extrasnothing", new Object[] {folder.getPath()}).display();
			return;
		}
		if (!backupFirst(!windows30))
			return;
		try {
			if (cd)
				Win3SetupDialog.enterCdAudio(windows, List.of(new File(drive, "INSTALL"), folder));
			pendingExtras_.clear();
			placedExtras_.clear();
			for (Win3Extras.Found f: found) {
				File target = new File(drive, Win3Extras.folder(f.kind()));
				File holds = target.isDirectory() ? Win3Extras.holding(target, Win3Extras.marker(f.kind()), 0): null; // there from the assistant
				if (holds == null) {
					holds = Win3Extras.place(f, target);
					if (f.archive())
						said(f.source());
				}
				if (holds == null)
					continue;
				if (f.kind() == Win3Extras.Kind.JOYSTICK)
					Win3SetupDialog.enterJoystick(windows, holds, profile_);
				else
					placedExtras_.put(f.kind(), holds);
			}
			for (Win3Extras.Kind kind: Win3Extras.PROGRAMS)
				if (placedExtras_.containsKey(kind))
					pendingExtras_.add(kind);
			result_ = Boolean.TRUE;
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning();
		}
		refresh();
		nextExtra(drive);
	}

	private void nextExtra(File drive) {
		Win3Extras.Kind kind = pendingExtras_.poll();
		if (kind == null) {
			refresh();
			return;
		}
		File setup = Win3x.file(placedExtras_.get(kind), Win3Extras.marker(kind));
		String dos = setup == null ? null: Win3Extras.dosPath(drive, setup);
		String steps = text_.get("dialog.win3setup.extrarun", new Object[] {Win3Extras.title(kind), text_.get(Win3SetupDialog.stepsKey(kind))});
		if ((dos == null) || (Mess_.on(shell_).txt(steps).choose(getDialogTitle(), text_.get("dialog.win3setup.extrastart"), text_.get("dialog.win3setup.skip"), null) != SWT.YES)) {
			nextExtra(drive);
			return;
		}
		String wasSetup = profile_.hasSetup() ? profile_.getSetupString(): null, wasParams = profile_.getSetupParams();
		Thread started = null;
		try { // Windows with the setup program, for this start only (the start works on a copy made right away)
			Thread before = org.dbgl.util.ExecuteUtils.lastStarted();
			profile_.setSetupFileLocation(winCom_.getPath());
			profile_.setSetupParams(dos);
			org.dbgl.util.ExecuteUtils.doRunProfile(org.dbgl.util.ExecuteUtils.ProfileRunMode.SETUP, profile_, false, shell_.getDisplay());
			Thread now = org.dbgl.util.ExecuteUtils.lastStarted();
			started = now != before ? now: null;
		} catch (IOException | RuntimeException e) {
			Mess_.on(shell_).exception(e).warning();
		} finally {
			profile_.setSetupFileLocation(wasSetup);
			profile_.setSetupParams(wasParams);
		}
		// while Windows runs with the setup nothing else is changed in it from here
		contents_.setEnabled(false);
		extraRunning_ = started;
		waitFor(started, drive);
	}

	/** goes on with the next program when DOSBox has closed */
	private void waitFor(Thread running, File drive) {
		shell_.getDisplay().timerExec(500, () -> {
			if (shell_.isDisposed())
				return;
			if ((running != null) && running.isAlive())
				waitFor(running, drive);
			else {
				contents_.setEnabled(true);
				refresh();
				nextExtra(drive);
			}
		});
	}

	/** the drivers of the setup files: of the folder SYSTEM (and its overlay), of Windows itself and of the folders chosen */
	private void loadInfs() {
		List<File> folders = new java.util.ArrayList<>(Win3x.folders(in_, "SYSTEM"));
		if (over_ != null)
			folders.add(over_);
		folders.add(in_.dir());
		folders.addAll(infFolders_);
		// alpha 57: the folders of drivers on drive C (C:\\DRIVERS, where the assistant puts them) count without being chosen
		// each time, so all the resolutions of the driver in use and the drivers for other graphics cards are there to choose
		File drive = driveC(), drivers = drive == null ? null: Win3x.folder(drive, "DRIVERS");
		if (drivers != null)
			try (java.util.stream.Stream<java.nio.file.Path> walk = java.nio.file.Files.walk(drivers.toPath(), 2)) {
				walk.map(java.nio.file.Path::toFile).filter(File::isDirectory).sorted().filter(f -> !folders.contains(f) && !org.dbgl.util.Win3Inf.infs(f).isEmpty()).forEach(folders::add);
			} catch (IOException | RuntimeException e) {
				// without them then
			}
		String fonts = null; // SETUP.INF of Windows has the fonts for each resolution; a driver disk often has none
		List<org.dbgl.util.Win3Inf.Driver> displays = new java.util.ArrayList<>(), sounds = new java.util.ArrayList<>();
		java.util.Map<File, String> texts = new java.util.LinkedHashMap<>();
		for (File folder: folders)
			for (File f: org.dbgl.util.Win3Inf.infs(folder))
				try {
					String text = org.dbgl.util.Win3Inf.read(f);
					texts.putIfAbsent(f, text);
					if ((fonts == null) && f.getName().equalsIgnoreCase("SETUP.INF"))
						fonts = text;
				} catch (IOException e) {
					// not to be read: as not there
				}
		// the same driver in several setup files (OEM0.INF in SYSTEM is the copy Windows Setup kept of the driver disk's
		// OEMSETUP.INF): once, from the file next to which its files are (alpha 55: it was the first, and the folder chosen
		// counted for nothing)
		java.util.Map<String, Integer> seen = new java.util.HashMap<>();
		List<File> system = systemFolders(), windows = windowsFolders();
		for (java.util.Map.Entry<File, String> e: texts.entrySet()) {
			for (org.dbgl.util.Win3Inf.Driver d: org.dbgl.util.Win3Inf.displays(e.getValue(), fonts, e.getKey()))
				once(displays, seen, "d|", d, system, windows);
			for (org.dbgl.util.Win3Inf.Driver d: org.dbgl.util.Win3Inf.installable(e.getValue(), e.getKey()))
				once(sounds, seen, "s|", d, system, windows);
		}
		infDisplays_ = displays;
		infSounds_ = sounds;
		// alpha 57: each list names what this Windows uses now, and has it chosen; if no setup file has it, as a line of its own
		String drv = StringUtils.defaultString(in_.system().get("boot", "display.drv")), desc = StringUtils.defaultString(in_.system().get("boot.description", "display.drv")).strip();
		java.util.Set<Integer> activeDisplays = new java.util.TreeSet<>(), activeSounds = new java.util.TreeSet<>();
		for (int i = 0; (i < displays.size()) && activeDisplays.isEmpty(); i++)
			if (!desc.isEmpty() && displays.get(i).description().strip().replaceAll("\\s+", " ").equalsIgnoreCase(desc.replaceAll("\\s+", " ")))
				activeDisplays.add(i);
		java.util.Set<String> used = new java.util.TreeSet<>();
		for (String section: new String[] {"drivers", "mci"})
			for (String v: in_.system().section(section).values())
				used.add(v.strip().toLowerCase(java.util.Locale.ROOT));
		for (int i = 0; i < sounds.size(); i++) {
			List<Change> own = sounds.get(i).changes().stream().filter(c -> c.section().equalsIgnoreCase("drivers") || c.section().equalsIgnoreCase("mci")).toList();
			if (!own.isEmpty() && own.stream().allMatch(c -> used.contains(c.value().strip().toLowerCase(java.util.Locale.ROOT))))
				activeSounds.add(i);
		}
		String wave = StringUtils.defaultString(in_.system().get("drivers", "wave")).strip();
		boolean first = !displayChosen_; // nothing chosen by the user yet (also after a folder was added)
		fill(infDisplay_, displays, activeDisplays, drv.isBlank() ? null: desc.isEmpty() ? drv: drv + " (" + desc + ")", false);
		// if the driver in use is not one for the graphics card of the profile, a fitting one is chosen for the user to enter
		java.util.regex.Pattern card = org.dbgl.util.Win3Inf.card(applies().getValue("dosbox", "machine"));
		if (first && (card != null) && !card.matcher(desc).find()) {
			int fitting = org.dbgl.util.Win3Inf.suggest(displays, x -> card.matcher(x.description()).find());
			if (fitting >= 0)
				infDisplay_.select(fitting);
		}
		// the sound driver without a setup file (the one of Creative comes by its own setup): as a line of its own, by the
		// name the Control Panel shows
		String waveName = "";
		try {
			File control = Win3x.file(in_, "CONTROL.INI");
			waveName = (control == null) || wave.isEmpty() ? "": StringUtils.defaultString(Win3x.Ini.read(control).get("drivers.desc", wave)).strip();
		} catch (IOException | RuntimeException e) {
			// by its file name then
		}
		int waveAt = -1;
		for (int i = 0; (i < sounds.size()) && (waveAt < 0); i++)
			if (activeSounds.contains(i) && sounds.get(i).files().stream().anyMatch(n -> n.equalsIgnoreCase(wave)))
				waveAt = i;
		fill(infSound_, sounds, activeSounds, wave.isEmpty() || (waveAt >= 0) ? null: waveName.isEmpty() ? wave: waveName + " (" + wave + ")", true);
		if (!soundChosen_) // the sound card rather than a driver for MIDI or audio CDs that is active as well
			infSound_.select(waveAt >= 0 ? waveAt: wave.isEmpty() ? infSound_.getSelectionIndex(): infSound_.getItemCount() - 1);
		infState_.setText(displays.isEmpty() && sounds.isEmpty() ? text_.get("dialog.win3drivers.infempty")
				: text_.get("dialog.win3drivers.inffound", new Object[] {texts.keySet().stream().map(File::getName).distinct().collect(Collectors.joining(", "))}));
		infButtons();
	}

	/** names in rows of six, for a message whose lines are not wrapped */
	private static String rows(List<String> names) {
		StringBuilder s = new StringBuilder();
		for (int i = 0; i < names.size(); i++)
			s.append(i == 0 ? "": i % 6 == 0 ? ",\n": ", ").append(names.get(i));
		return s.toString();
	}

	/** a paragraph of several sentences with each on a line of its own (the lines of SYSTEM.INI in it stay as they are) */
	private static String sentences(String text) {
		return text.replaceAll("(?<=[.:!?。]) (?=\\p{Lu})", "\n");
	}

	private static void once(List<org.dbgl.util.Win3Inf.Driver> list, java.util.Map<String, Integer> seen, String kind, org.dbgl.util.Win3Inf.Driver d, List<File> system,
			List<File> windows) {
		String key = kind + d.description().toLowerCase(java.util.Locale.ROOT) + "|" + d.changes();
		Integer at = seen.get(key);
		if (at == null) {
			seen.put(key, list.size());
			list.add(d);
		} else if (lacks(d, system, windows) < lacks(list.get(at), system, windows))
			list.set(at, d);
	}

	/** how much of a driver is not there: nothing, some files Windows does without (their number), or files it needs */
	private static int lacks(org.dbgl.util.Win3Inf.Driver d, List<File> system, List<File> windows) {
		org.dbgl.util.Win3Inf.Files_ f = org.dbgl.util.Win3Inf.files(d, system, windows);
		return f.complete() ? f.skipped().size(): Integer.MAX_VALUE;
	}

	/** the folders of Windows itself: its folder and, with a shared Windows, the one over it in the overlay */
	private List<File> windowsFolders() {
		List<File> result = new java.util.ArrayList<>();
		if (over_ != null)
			result.add(over_);
		result.add(in_.dir());
		return result;
	}

	/** the drivers by their description, those whose files are not all there marked; the one chosen before stays chosen */
	/**
	 * The list of a kind of driver: those of the setup files, the ones this Windows uses now marked as active; if none of them
	 * is, what Windows uses as a last line of its own (it cannot be entered: there is no setup file for it). What was chosen
	 * stays chosen, else the active one is.
	 */
	private void fill(org.eclipse.swt.widgets.Combo combo, List<org.dbgl.util.Win3Inf.Driver> drivers, java.util.Set<Integer> active, String current, boolean always) {
		int was = combo.getSelectionIndex();
		String wasText = (was >= 0) && (was < combo.getItemCount()) ? plain(combo.getItem(was)): null;
		String mark = " - " + text_.get("dialog.win3drivers.active");
		List<File> system = systemFolders(), windows = windowsFolders();
		List<String> items = new java.util.ArrayList<>();
		for (int i = 0; i < drivers.size(); i++) {
			org.dbgl.util.Win3Inf.Driver d = drivers.get(i);
			String item = org.dbgl.util.Win3Inf.files(d, system, windows, moreSources()).complete() ? d.description(): text_.get("dialog.win3drivers.infincomplete", new Object[] {d.description()});
			items.add(active.contains(i) ? item + mark: item);
		}
		if ((always || active.isEmpty()) && (current != null))
			items.add(current + mark);
		combo.setItems(items.toArray(String[]::new));
		int select = -1;
		for (int i = 0; (i < items.size()) && (select < 0); i++)
			if (plain(items.get(i)).equals(wasText))
				select = i;
		if (select < 0)
			select = !active.isEmpty() ? active.iterator().next(): items.size() > drivers.size() ? items.size() - 1: -1;
		if (select >= 0)
			combo.select(select);
		combo.setEnabled(!items.isEmpty());
	}

	/** an entry of a list without the mark of the active one */
	private String plain(String item) {
		return org.apache.commons.lang3.Strings.CS.removeEnd(item, " - " + text_.get("dialog.win3drivers.active"));
	}

	/** where the files of the disks of Windows are, if the assistant set this Windows up: C:\INSTALL */
	private List<File> moreSources() {
		File drive = driveC(), install = drive == null ? null: Win3x.folder(drive, "INSTALL");
		return install == null ? List.of(): List.of(install);
	}

	private List<File> systemFolders() {
		return Win3x.folders(in_, "SYSTEM");
	}

	private void infButtons() {
		// the line of what Windows uses now without a setup file (the last one) is to see, not to enter
		infDisplayEnter_.setEnabled((infDisplay_.getSelectionIndex() >= 0) && (infDisplay_.getSelectionIndex() < infDisplays_.size()));
		infSoundEnter_.setEnabled((infSound_.getSelectionIndex() >= 0) && (infSound_.getSelectionIndex() < infSounds_.size()));
	}

	/**
	 * the driver chosen as Windows Setup would enter it: its files copied into the folder SYSTEM if they are next to the setup
	 * file (not packed), then its lines into SYSTEM.INI; for a Sound Blaster driver also its values from DOSBox
	 */
	private void enterFromInf(List<org.dbgl.util.Win3Inf.Driver> drivers, org.eclipse.swt.widgets.Combo combo, boolean sound) {
		int i = combo.getSelectionIndex();
		if ((i < 0) || (i >= drivers.size()))
			return;
		org.dbgl.util.Win3Inf.Driver driver = drivers.get(i);
		org.dbgl.util.Win3Inf.Files_ files = org.dbgl.util.Win3Inf.files(driver, systemFolders(), windowsFolders(), moreSources());
		if (!files.complete()) {
			Mess_.on(shell_).key("dialog.win3drivers.infmissing", new Object[] {driver.description(), String.join(", ", files.missing()), String.join(", ", files.packed())}).display();
			return;
		}
		List<Change> changes = new java.util.ArrayList<>(org.dbgl.util.Win3Inf.changes(driver, files));
		String name = driver.files().isEmpty() ? "": driver.files().get(0);
		if (sound && (name.startsWith("sb") || name.startsWith("sndblst")))
			changes.addAll(Win3Drivers.soundValues(dosboxSound()));
		File seen = Win3x.file(in_, "SYSTEM.INI");
		if (seen == null)
			return;
		// alpha 55: also the packed ones (S3TRIO.DR_), unpacked by DBGL as Windows Setup would
		List<String> brought = new java.util.ArrayList<>(files.toCopy().stream().map(File::getName).toList());
		brought.addAll(files.toExpand().keySet());
		// the question is shown without wrapping its lines (they are lines of SYSTEM.INI): long lists of names in rows
		String copies = brought.isEmpty() ? "": "\n\n" + text_.get("dialog.win3drivers.infcopy", new Object[] {rows(brought), driver.inf().getParent()});
		if (!files.skipped().isEmpty())
			copies += "\n\n" + text_.get("dialog.win3drivers.infskipped", new Object[] {rows(files.skipped())});
		if (!Mess_.on(shell_).txt(text_.get("dialog.win3drivers.infconfirm", new Object[] {driver.description(), driver.inf().getName(), seen.getName() + Win3IniDialog.BACKUP, lines(changes)}) + copies
				+ "\n\n" + text_.get("dialog.win3drivers.infgoon")).confirmUnwrapped())
			return;
		if (!backupFirst())
			return;
		try {
			if (!brought.isEmpty()) {
				// unpacked first (a damaged file: nothing is changed then)
				Map<String, byte[]> unpacked = new java.util.LinkedHashMap<>();
				for (Map.Entry<String, File> e: files.toExpand().entrySet())
					unpacked.put(e.getKey(), org.dbgl.util.Win3Inf.expand(e.getValue()));
				// into SYSTEM of the overlay with a shared Windows, else of Windows itself
				File base = over_ != null ? over_: in_.dir();
				File system = Win3x.folder(base, "SYSTEM") != null ? Win3x.folder(base, "SYSTEM"): new File(base, "SYSTEM");
				java.nio.file.Files.createDirectories(system.toPath());
				// a file for the folder of Windows itself (an INI file of the driver) goes there
				java.util.function.Function<String, File> target = n -> new File(driver.toWindows().contains(n.toLowerCase(java.util.Locale.ROOT)) ? base: system,
					n.toUpperCase(java.util.Locale.ROOT));
				for (File f: files.toCopy())
					java.nio.file.Files.copy(f.toPath(), target.apply(f.getName()).toPath());
				for (Map.Entry<String, byte[]> e: unpacked.entrySet())
					java.nio.file.Files.write(target.apply(e.getKey()).toPath(), e.getValue());
			}
			File ini = Win3IniDialog.forWriting(seen, over_);
			File backup = Win3IniDialog.write(ini, Win3Drivers.apply(Win3IniDialog.read(ini), changes));
			Mess_.on(shell_).txt(text_.get("dialog.win3drivers.done", new Object[] {backup.getName(), lines(changes)}) + "\n\n"
					+ text_.get("dialog.win3drivers.orig", new Object[] {ini.getName() + Win3IniDialog.ORIGINAL})).display();
			result_ = Boolean.TRUE;
			if (!sound)
				offerMachine(driver.description());
		} catch (IOException e) {
			Mess_.on(shell_).exception(e).warning();
		}
		refresh();
	}

	/**
	 * alpha 57: a display driver for another graphics card of DOSBox than the profile has was entered: the profile can be set
	 * to that card right away (Windows would not start with the other one).
	 */
	private void offerMachine(String description) {
		String needs = Win3Extras.machineOf(description), has = StringUtils.defaultString(applies().getValue("dosbox", "machine")).strip();
		if ((needs == null) || has.equalsIgnoreCase(needs) || (needs.equals("svga_s3") && has.toLowerCase(java.util.Locale.ROOT).startsWith("svga_s3")))
			return;
		if (!Mess_.on(shell_).key("dialog.win3drivers.machineask", new Object[] {needs, has}).confirm())
			return;
		try {
			profile_.getConfiguration().setValue("dosbox", "machine", needs);
			new org.dbgl.model.repository.ProfileRepository().update(profile_);
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/**
	 * alpha 57: before a driver is entered (from a setup file): offers a backup of the Windows folder, kept
	 * with the backups of DBGL as before an installation into a shared Windows. Not with a shared Windows whose changes go into
	 * the overlay of the profile: Windows itself stays as it is then.
	 *
	 * @return false if called off
	 */
	private boolean backupFirst() {
		return backupFirst(true);
	}

	private boolean backupFirst(boolean warn30) {
		// alpha 57: a Windows 3.0 mostly does not start any more with drivers and programs for 3.1: said before anything changes
		boolean windows30 = Win3Extras.windows30(in_.dir());
		if (windows30 && warn30 && !Mess_.on(shell_).key("dialog.win3drivers.win30").confirm())
			return false;
		// (turned off in the settings - but asked all the same for Windows 3.0: only the whole folder brings that one back)
		if ((over_ != null) || (!windows30 && !settings_.getBooleanValue("backup", "win3ask")))
			return true;
		File windows = in_.dir();
		File backups = org.dbgl.service.BackupService.backupDir();
		String question = text_.get("dialog.win3drivers.backup", new Object[] {windows.getPath(), org.dbgl.util.Win3Shared.windowsBackupsDir(backups).getPath()});
		File last = org.dbgl.util.Win3Shared.lastWindowsBackup(windows, backups);
		if (last != null)
			question += "\n\n" + text_.get("dialog.win3install.backuplast", new Object[] {last.getName(),
				java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(new java.util.Date(last.lastModified()))});
		int answer = Mess_.on(shell_).txt(question).choose(getDialogTitle(), text_.get("dialog.win3drivers.backupyes"), text_.get("dialog.win3drivers.backupno"),
			text_.get("button.cancel"));
		if (answer == SWT.CANCEL)
			return false;
		if (answer == SWT.YES)
			try (org.dbgl.gui.controls.UiProgress progress = new org.dbgl.gui.controls.UiProgress(shell_, text_.get("dialog.win3install.backingup"), 400)) {
				org.dbgl.util.Win3Shared.backupWindows(windows, backups, progress::step);
			} catch (IOException e) {
				Mess_.on(shell_).exception(e).warning();
				return false;
			}
		return true;
	}

	private String values(Map<String, String> m) {
		return m.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining(", "));
	}

	private static String lines(List<Change> changes) {
		return changes.stream().map(Change::toString).collect(Collectors.joining("\n"));
	}

	/** the changes into SYSTEM.INI after asking, the file as it was next to it */
	private void write(List<Change> changes) {
		if ((changes == null) || changes.isEmpty())
			return;
		File seen = Win3x.file(in_, "SYSTEM.INI");
		if (seen == null)
			return;
		String key = "dialog.win3drivers.confirm";
		if (!Mess_.on(shell_).txt(sentences(text_.get(key, new Object[] {seen.getName() + Win3IniDialog.BACKUP, lines(changes)}))).confirmUnwrapped())
			return;
		try {
			File ini = Win3IniDialog.forWriting(seen, over_); // with a shared Windows: its copy in the overlay of the profile
			File backup = Win3IniDialog.write(ini, Win3Drivers.apply(Win3IniDialog.read(ini), changes));
			Mess_.on(shell_).txt(text_.get("dialog.win3drivers.done", new Object[] {backup.getName(), lines(changes)}) + "\n\n"
					+ text_.get("dialog.win3drivers.orig", new Object[] {ini.getName() + Win3IniDialog.ORIGINAL})).display();
			result_ = Boolean.TRUE;
		} catch (IOException e) {
			Mess_.on(shell_).exception(e).warning();
		}
		refresh();
	}

	/**
	 * SETUP.EXE of this Windows under DOS, in the profile as it is: for this start it is the setup program of the profile (the
	 * start works on a copy of its own made right away), then the profile has its own setup again - nothing of it is saved
	 */
	private void startSetup() {
		File setup = Win3x.file(in_.dir(), "SETUP.EXE");
		if (setup == null)
			return;
		String wasSetup = profile_.hasSetup() ? profile_.getSetupString(): null, wasParams = profile_.getSetupParams();
		try {
			profile_.setSetupFileLocation(setup.getPath());
			profile_.setSetupParams(StringUtils.EMPTY);
			org.dbgl.util.ExecuteUtils.doRunProfile(org.dbgl.util.ExecuteUtils.ProfileRunMode.SETUP, profile_, false, shell_.getDisplay());
			result_ = Boolean.TRUE;
		} catch (IOException | RuntimeException e) {
			Mess_.on(shell_).exception(e).warning();
		} finally {
			profile_.setSetupFileLocation(wasSetup);
			profile_.setSetupParams(wasParams);
		}
	}
}
