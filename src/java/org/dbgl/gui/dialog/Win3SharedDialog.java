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
import java.nio.file.Files;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.gui.abstractdialog.SizeControlledButtonDialog;
import org.dbgl.gui.controls.Button_;
import org.dbgl.gui.controls.DarkTheme;
import org.dbgl.gui.controls.Mess_;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.aggregate.Template;
import org.dbgl.model.factory.ProfileFactory;
import org.dbgl.model.repository.ProfileRepository;
import org.dbgl.service.FileLocationService;
import org.dbgl.util.Presets;
import org.dbgl.util.Win3Shared;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.DirectoryDialog;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;


/**
 * alpha 55 (W3-1): a profile for a game of Windows 3.x with a Windows shared by many games: the folder with Windows as drive
 * C:, an overlay of the profile's own on it for what Windows and the game write, the game as drive D: (see Win3Shared). The
 * Windows chosen is remembered for the next game.
 */
public class Win3SharedDialog extends SizeControlledButtonDialog<Profile> {

	private static final String SETTING = "win3shared";

	private final List<DosboxVersion> versions_, allVersions_;
	private Label found_;
	private String foundFor_;
	private Text windows_, program_, title_, media_;
	private Combo dosbox_;
	private Label overlay_, state_;
	private Button create_, there_, install_, programBrowse_, mediaImage_, mediaFolder_, lastBrowse_;

	public Win3SharedDialog(Shell parent, List<DosboxVersion> versions) {
		super(parent, "win3shareddialog");
		versions_ = versions.stream().filter(Win3Shared::supportsOverlay).toList();
		allVersions_ = versions;
	}

	@Override
	protected String getDialogTitle() {
		return text_.get("dialog.win3shared.title");
	}

	@Override
	protected boolean prepare() {
		if (versions_.isEmpty()) {
			Mess_.on(getParent()).key("dialog.win3shared.noversion").display();
			return false;
		}
		return true;
	}

	@Override
	protected String helpTopic() {
		return "win3shared";
	}

	@Override
	protected void onShellCreated() {
		contents_.setLayout(new GridLayout(3, false));
		Label info = new Label(contents_, SWT.WRAP);
		info.setText(text_.get("dialog.win3shared.info"));
		GridData infoData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 3, 1);
		infoData.widthHint = 640;
		info.setLayoutData(infoData);

		windows_ = row("dialog.win3shared.windows", () -> {
			DirectoryDialog d = new DirectoryDialog(shell_);
			d.setFilterPath(windows_.getText());
			String dir = d.open();
			if (dir != null)
				windows_.setText(dir);
		});
		windows_.setText(StringUtils.defaultString(settings_.getValue("gui", SETTING)));
		new Label(contents_, SWT.NONE);
		found_ = new Label(contents_, SWT.WRAP); // which Windows that is: the title and language of its profile, and its size
		found_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		// alpha 55: the game is in a folder already, or its setup runs under Windows first (from a CD image or a folder)
		there_ = new Button(contents_, SWT.RADIO);
		there_.setText(text_.get("dialog.win3shared.mode.there"));
		there_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 3, 1));
		there_.setSelection(true);
		program_ = row("dialog.win3shared.program", () -> {
			FileDialog d = new FileDialog(shell_, SWT.OPEN);
			d.setFilterExtensions(new String[] {"*.exe;*.EXE;*.com;*.COM;*.bat;*.BAT", "*"});
			if (StringUtils.isNotBlank(program_.getText()))
				d.setFilterPath(new File(program_.getText()).getParent());
			String f = d.open();
			if (f != null) {
				program_.setText(f);
				if (StringUtils.isBlank(title_.getText()))
					title_.setText(new File(f).getAbsoluteFile().getParentFile().getName());
			}
		});
		programBrowse_ = lastBrowse_;
		install_ = new Button(contents_, SWT.RADIO);
		install_.setText(text_.get("dialog.win3shared.mode.install"));
		install_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 3, 1));
		new Label(contents_, SWT.NONE).setText(text_.get("dialog.win3shared.media"));
		media_ = new Text(contents_, SWT.BORDER);
		GridData mediaData = new GridData(SWT.FILL, SWT.CENTER, true, false);
		mediaData.widthHint = 420;
		media_.setLayoutData(mediaData);
		org.eclipse.swt.widgets.Composite mediaButtons = new org.eclipse.swt.widgets.Composite(contents_, SWT.NONE);
		GridLayout mb = new GridLayout(2, false);
		mb.marginWidth = 0;
		mb.marginHeight = 0;
		mediaButtons.setLayout(mb);
		mediaImage_ = new Button(mediaButtons, SWT.PUSH);
		mediaImage_.setText(text_.get("dialog.win3shared.media.image"));
		mediaImage_.addListener(SWT.Selection, e -> {
			FileDialog d = new FileDialog(shell_, SWT.OPEN);
			d.setFilterExtensions(new String[] {org.dbgl.util.FilesUtils.CDI_FILTER, "*"});
			String f = d.open();
			if (f != null)
				mediaChosen(f);
		});
		mediaFolder_ = new Button(mediaButtons, SWT.PUSH);
		mediaFolder_.setText(text_.get("dialog.win3shared.media.folder"));
		mediaFolder_.addListener(SWT.Selection, e -> {
			DirectoryDialog d = new DirectoryDialog(shell_);
			String dir = d.open();
			if (dir != null)
				mediaChosen(dir);
		});
		title_ = row("dialog.win3shared.gametitle", null);
		new Label(contents_, SWT.NONE).setText(text_.get("dialog.win3shared.dosbox"));
		dosbox_ = new Combo(contents_, SWT.READ_ONLY);
		dosbox_.setItems(versions_.stream().map(DosboxVersion::getTitle).toArray(String[]::new));
		int def = 0;
		for (int i = 0; i < versions_.size(); i++)
			if (versions_.get(i).isDefault())
				def = i;
		dosbox_.select(def);
		dosbox_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		new Label(contents_, SWT.NONE).setText(text_.get("dialog.win3shared.overlay"));
		overlay_ = new Label(contents_, SWT.WRAP);
		overlay_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		state_ = new Label(contents_, SWT.WRAP);
		GridData stateData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 3, 1);
		stateData.widthHint = 640;
		state_.setLayoutData(stateData);

		create_ = Button_.on(okCancelButtons_).text().key("dialog.win3shared.create").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				create();
			}
		}).ctrl();
		Button cancel = Button_.on(okCancelButtons_).text().key("button.cancel").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				shell_.close();
			}
		}).ctrl();
		setLayoutDataButtons(create_, cancel);
		windows_.addModifyListener(e -> update());
		program_.addModifyListener(e -> update());
		title_.addModifyListener(e -> update());
		media_.addModifyListener(e -> update());
		there_.addListener(SWT.Selection, e -> update());
		install_.addListener(SWT.Selection, e -> update());
		update();
		DarkTheme.apply(shell_);
	}

	private Text row(String key, Runnable browse) {
		new Label(contents_, SWT.NONE).setText(text_.get(key));
		Text t = new Text(contents_, SWT.BORDER);
		GridData d = new GridData(SWT.FILL, SWT.CENTER, true, false, browse == null ? 2: 1, 1);
		d.widthHint = 420;
		t.setLayoutData(d);
		if (browse != null) {
			Button b = new Button(contents_, SWT.PUSH);
			b.setText(text_.get("button.browse"));
			b.addListener(SWT.Selection, e -> browse.run());
			lastBrowse_ = b;
		}
		return t;
	}

	private File overlays() {
		return new File(FileLocationService.getInstance().getDosroot(), Win3Shared.OVERLAYS);
	}

	/** the image or folder to install from: the title from its name if there is none yet */
	private void mediaChosen(String path) {
		media_.setText(path);
		if (StringUtils.isBlank(title_.getText()))
			title_.setText(org.apache.commons.io.FilenameUtils.getBaseName(new File(path).getName()));
	}

	private boolean installing() {
		return install_.getSelection();
	}

	/** what the game is installed from: a file (CD image) or folder that is there, null if none is given */
	private File media() {
		return StringUtils.isBlank(media_.getText()) ? null: new File(media_.getText().strip());
	}

	private Win3Shared.Plan plan() {
		File overlay = Win3Shared.newOverlayDir(overlays(), title_.getText());
		if (installing())
			return Win3Shared.planToInstall(StringUtils.isBlank(windows_.getText()) ? null: new File(windows_.getText()), overlay);
		return Win3Shared.plan(StringUtils.isBlank(windows_.getText()) ? null: new File(windows_.getText()),
			StringUtils.isBlank(program_.getText()) ? null: new File(program_.getText()), overlay);
	}

	/** the languages of a profile by their names in the language of DBGL ("De" as "Deutsch"); what is no code stays as it is */
	private String languages(String codes) {
		java.util.Locale ui = java.util.Locale.of(StringUtils.defaultIfBlank(settings_.getValue("locale", "language"), "en"));
		List<String> names = new java.util.ArrayList<>();
		for (String code: StringUtils.defaultString(codes).split("[,;/]")) {
			String c = code.strip();
			if (c.isEmpty())
				continue;
			String name = c.matches("[A-Za-z]{2,3}([_-][A-Za-z]{2})?") ? java.util.Locale.forLanguageTag(c.replace('_', '-')).getDisplayName(ui): c;
			// (a code Java has no name for comes back as it went in, in small letters: then as the profile has it)
			names.add(name.isEmpty() || name.equalsIgnoreCase(c) ? c: name);
		}
		return String.join(", ", names);
	}

	/** the Windows in the folder: the title and the language of the profile that starts it (if there is one), and its size */
	private String found(File windows) {
		List<String> parts = new java.util.ArrayList<>();
		try {
			File dir = windows.getCanonicalFile();
			for (org.dbgl.model.aggregate.Profile p: new org.dbgl.model.repository.ProfileRepository().list(StringUtils.EMPTY, StringUtils.EMPTY, allVersions_)) {
				p.resetAndLoadConfiguration();
				org.dbgl.util.Win3x.Started started = org.dbgl.util.Win3x.of(p);
				// the Windows itself, not a game that shares it (that one has files of its own over it)
				if ((started != null) && (started.install().over() == null) && started.install().dir().getCanonicalFile().equals(dir)) {
					parts.add(StringUtils.defaultString(p.getTitle()));
					parts.add(languages(p.getLanguagesText()));
					break;
				}
			}
		} catch (java.io.IOException | java.sql.SQLException | RuntimeException e) {
			// without the profile then
		}
		// (the drive the folder is on: with what was installed next to Windows)
		File drive = windows.getName().equalsIgnoreCase("WINDOWS") && (windows.getParentFile() != null) ? windows.getParentFile(): windows;
		parts.add(org.dbgl.util.DiskUsage.format(org.dbgl.util.DiskUsage.folderSize(drive, () -> false), org.dbgl.util.DiskUsage.uiLocale()));
		return parts.stream().filter(StringUtils::isNotBlank).collect(java.util.stream.Collectors.joining(", "));
	}

	/** what the profile gets, or what is missing for it */
	private void update() {
		Win3Shared.Plan plan = plan();
		File windows = Win3Shared.windowsDir(StringUtils.isBlank(windows_.getText()) ? null: new File(windows_.getText()));
		String key = windows == null ? StringUtils.EMPTY: windows.getPath();
		if (!key.equals(foundFor_)) { // looked up once for each folder, not at every key in the other fields
			foundFor_ = key;
			found_.setText(windows == null ? StringUtils.EMPTY: found(windows));
		}
		overlay_.setText(Win3Shared.newOverlayDir(overlays(), title_.getText()).getPath());
		String state;
		boolean inst = installing(), mediaOk = (media() == null) || media().exists();
		program_.setEnabled(!inst);
		programBrowse_.setEnabled(!inst);
		media_.setEnabled(inst);
		mediaImage_.setEnabled(inst);
		mediaFolder_.setEnabled(inst);
		if (Win3Shared.windowsDir(StringUtils.isBlank(windows_.getText()) ? null: new File(windows_.getText())) == null)
			state = text_.get("dialog.win3shared.nowindows");
		else if (plan == null)
			state = text_.get("dialog.win3shared.noprogram");
		else if (inst && !mediaOk)
			state = text_.get("dialog.win3shared.nomedia");
		else if (StringUtils.isBlank(title_.getText()))
			state = text_.get("dialog.win3shared.notitle");
		else if (inst)
			state = text_.get(media() == null ? "dialog.win3shared.plan.installnomedia": "dialog.win3shared.plan.install",
				new Object[] {plan.drive().getPath(), media() == null ? "": media().getPath()});
		else
			state = text_.get(plan.gameOnC() ? "dialog.win3shared.plan.onc": "dialog.win3shared.plan",
				new Object[] {plan.drive().getPath(), plan.overlay().getPath(), plan.gameOnC() ? "": plan.gameDir().getPath(), Win3Shared.dosPath(plan, new File(program_.getText()))});
		state_.setText(state);
		create_.setEnabled((plan != null) && StringUtils.isNotBlank(title_.getText()) && (!inst || mediaOk));
		contents_.layout(true, true);
	}

	/** the profile with the settings of the preset Windows 3.1, saved; the overlay folder made */
	private void create() {
		Win3Shared.Plan plan = plan();
		if ((plan == null) || StringUtils.isBlank(title_.getText()))
			return;
		try {
			DosboxVersion dv = versions_.get(Math.max(0, dosbox_.getSelectionIndex()));
			dv.resetAndLoadConfiguration();
			Files.createDirectories(plan.overlay().toPath());
			Profile p = ProfileFactory.create(dv, (Template)null);
			p.setTitle(title_.getText().strip());
			if (installing()) {
				// the profile as it will be (C:, its overlay, what the game is installed from), Windows without a program yet;
				// the setup then runs without the overlay, see Win3InstallDialog
				org.dbgl.model.conf.mount.Mount media = null;
				if (media() != null)
					media = media().isDirectory() ? org.dbgl.model.factory.MountFactory.createDirMount("D", media().getPath(), null, null, null, null, null)
							: org.dbgl.model.factory.MountFactory.create("imgmount D \"" + media().getPath() + "\" -t cdrom");
				p.getConfiguration().getAutoexec().setMountingpoints(new java.util.ArrayList<>(Win3Shared.installedMounts(plan, media)));
				p.setAutoexecSettings(org.dbgl.util.Win3x.file(plan.windows(), "WIN.COM").getPath(), StringUtils.EMPTY);
			} else {
				p.getConfiguration().getAutoexec().setMountingpoints(new java.util.ArrayList<>(Win3Shared.mounts(plan)));
				p.setAutoexecSettings(org.dbgl.util.Win3x.file(plan.windows(), "WIN.COM").getPath(), Win3Shared.dosPath(plan, new File(program_.getText())));
			}
			Presets.BUILT_IN.stream().filter(x -> x.key().equals("dialog.preset.win31")).findFirst().ifPresent(x -> Presets.apply(p, x));
			// alpha 57: the joystick driver of Windows 3.x needs joystick timed=false in DOSBox (where DOSBox has that setting)
			if (org.dbgl.util.Win3Extras.installed(org.dbgl.util.Win3Extras.Kind.JOYSTICK, plan.windows()) && p.getCombinedConfigurationForReading().hasValue("joystick", "timed"))
				p.getConfiguration().setValue("joystick", "timed", Win3SetupDialog.timedOff(p));
			Profile added = new ProfileRepository().add(p);
			result_ = added;
			settings_.setValue("gui", SETTING, windows_.getText());
			boolean inst = installing();
			if (inst)
				Win3Shared.notePlanned(plan, added.getId(), false); // until the installation is begun: the profile only starts Windows
			shell_.close();
			if (inst && Boolean.FALSE.equals(new Win3InstallDialog(getParent(), added, plan, null).open()))
				result_ = null; // given up: the profile is gone again
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}
}
