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
import org.apache.commons.lang3.StringUtils;
import org.dbgl.gui.abstractdialog.SizeControlledButtonDialog;
import org.dbgl.gui.controls.Button_;
import org.dbgl.gui.controls.DarkTheme;
import org.dbgl.gui.controls.Mess_;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.aggregate.Template;
import org.dbgl.model.conf.Autoexec;
import org.dbgl.model.factory.ProfileFactory;
import org.dbgl.model.repository.ProfileRepository;
import org.dbgl.service.FileLocationService;
import org.dbgl.util.DiskUsage;
import org.dbgl.util.ExecuteUtils;
import org.dbgl.util.FilesUtils;
import org.dbgl.util.SystemUtils;
import org.dbgl.util.Win9xSetup;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;


/**
 * alpha 58, Windows 95/98 step 2: a new Windows 95 or 98 from the CD of the user, on a hard disk image of its own in
 * dosroot/WIN9X. The CD is pointed at as an image file; if it starts by itself (El Torito), DBGL lets DOSBox-X create the
 * hard disk image (IMGMAKE), creates the profile (the image as drive C, the CD as drive D, the settings Windows 95/98 needs
 * in DOSBox-X) and starts it: the CD starts the computer and the setup of Windows, which asks for the name and the product
 * key itself - DBGL never sees or keeps the key. Until the setup has made the hard disk startable the profile starts the CD,
 * from then on the hard disk (see Win9xSetup.installLines), also when the window was closed in between.
 *
 * A CD that does not start by itself: the window asks for the image of a boot floppy of the user, which starts the computer
 * instead; without one the setup is started from the DOS of DOSBox-X. That way left a German Windows 98 without its
 * accessories (their folder kept the name of the setup, "!$!$!$!$.acr"; tried twice by hand, 2026-12-18/19, without the
 * country of the CD set) - now with the country, the DOS version and the long names set (Win9xSetup.applyDosSetup), not
 * yet tried. Either way DOSBox-X copies the files of the CD to the hard disk first (Win9xSetup.installLines).
 */
public class Win9xSetupDialog extends SizeControlledButtonDialog<Profile> {

	private static final String SETTING = "win9xsetup", SETTING_FLOPPY = "win9xsetupfloppy";

	private final List<DosboxVersion> versions_; // DOSBox-X only
	private Text source_, title_;
	private Combo size_, dosbox_;
	private org.eclipse.swt.custom.StyledText state_;
	private Label foundLabel_, foundSpacer_, floppyLabel_;
	private Text floppy_;
	/** for a setup started from the DOS of DOSBox-X: what it would ask for, handed over in its script (the key is not kept) */
	private Text name_, org_, key_;
	private Label nameLabel_, orgLabel_, keyLabel_, keyNote_, keyNoteSpacer_;
	private boolean formatting_;
	private File script_;
	private Button floppyBrowse_;
	/** what stands in the field of the folder for the Windows is a full path */
	private boolean folderOk_ = true;
	private Button start_, finish_, cancel_, browse_;
	private Win9xSetup.Source found_ = Win9xSetup.inspect(null);
	private String peeked_, suggestedTitle_ = StringUtils.EMPTY;
	private boolean suggesting_, busy_;
	private Profile profile_;
	private File image_;
	private Thread running_;
	private Runnable after_;
	private volatile IOException failed_;

	public Win9xSetupDialog(Shell parent, List<DosboxVersion> versions) {
		super(parent, "win9xsetupdialog");
		versions_ = versions.stream().filter(Win9xSetup::isDosboxX).toList();
	}

	@Override
	protected String getDialogTitle() {
		return text_.get("dialog.win9xsetup.title");
	}

	@Override
	protected boolean prepare() {
		return !versions_.isEmpty();
	}

	@Override
	protected void onShellCreated() {
		contents_.setLayout(new GridLayout(3, false));
		org.eclipse.swt.custom.StyledText info = org.dbgl.gui.controls.ListText.create(contents_, text_.get("dialog.win9xsetup.info"));
		GridData infoData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 3, 1);
		infoData.widthHint = 640;
		info.setLayoutData(infoData);

		new Label(contents_, SWT.NONE).setText(text_.get("dialog.win9xsetup.source"));
		source_ = new Text(contents_, SWT.BORDER);
		GridData sourceData = new GridData(SWT.FILL, SWT.CENTER, true, false);
		sourceData.widthHint = 420;
		source_.setLayoutData(sourceData);
		browse_ = new Button(contents_, SWT.PUSH);
		browse_.setText(text_.get("button.browse"));
		browse_.addListener(SWT.Selection, e -> {
			org.eclipse.swt.widgets.FileDialog d = new org.eclipse.swt.widgets.FileDialog(shell_, SWT.OPEN);
			d.setFilterExtensions(new String[] {"*.iso;*.cue;*.bin;*.toast;*.cdr;*.ISO;*.CUE;*.BIN;*.TOAST;*.CDR", "*"});
			File was = StringUtils.isBlank(source_.getText()) ? null: new File(source_.getText().strip());
			if (was != null)
				d.setFilterPath(was.isFile() ? was.getParent(): was.getPath());
			String file = d.open();
			if (file != null)
				source_.setText(file);
		});
		source_.setText(StringUtils.defaultString(settings_.getValue("gui", SETTING)));

		// what was found there, right below the field it was chosen in: which Windows, and its language if the CD tells it
		foundSpacer_ = new Label(contents_, SWT.NONE);
		foundSpacer_.setLayoutData(new GridData());
		foundLabel_ = new Label(contents_, SWT.WRAP);
		foundLabel_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));

		// for a CD that does not start the computer by itself: the image of a boot floppy of the user (only shown then)
		floppyLabel_ = new Label(contents_, SWT.NONE);
		floppyLabel_.setText(text_.get("dialog.win9xsetup.bootfloppy"));
		floppyLabel_.setLayoutData(new GridData());
		floppy_ = new Text(contents_, SWT.BORDER);
		floppy_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		floppyBrowse_ = new Button(contents_, SWT.PUSH);
		floppyBrowse_.setText(text_.get("button.browse"));
		floppyBrowse_.setLayoutData(new GridData());
		floppyBrowse_.addListener(SWT.Selection, e -> {
			org.eclipse.swt.widgets.FileDialog d = new org.eclipse.swt.widgets.FileDialog(shell_, SWT.OPEN);
			d.setFilterExtensions(new String[] {"*.img;*.ima;*.vfd;*.flp;*.dsk;*.IMG;*.IMA;*.VFD;*.FLP;*.DSK", "*"});
			File was = StringUtils.isBlank(floppy_.getText()) ? (StringUtils.isBlank(source_.getText()) ? null: new File(source_.getText().strip())): new File(floppy_.getText().strip());
			if ((was != null) && (was.getParent() != null))
				d.setFilterPath(was.getParent());
			String file = d.open();
			if (file != null)
				floppy_.setText(file);
		});
		floppy_.setText(StringUtils.defaultString(settings_.getValue("gui", SETTING_FLOPPY)));
		floppy_.addModifyListener(e -> update());

		nameLabel_ = new Label(contents_, SWT.NONE);
		nameLabel_.setText(text_.get("dialog.win9xsetup.username"));
		nameLabel_.setLayoutData(new GridData());
		name_ = new Text(contents_, SWT.BORDER);
		name_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		orgLabel_ = new Label(contents_, SWT.NONE);
		orgLabel_.setText(text_.get("dialog.win9xsetup.company"));
		orgLabel_.setLayoutData(new GridData());
		org_ = new Text(contents_, SWT.BORDER);
		org_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		keyLabel_ = new Label(contents_, SWT.NONE);
		keyLabel_.setText(text_.get("dialog.win9xsetup.productkey"));
		keyLabel_.setLayoutData(new GridData());
		key_ = new Text(contents_, SWT.BORDER);
		key_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		// Windows 98 and later: the hyphens of the five groups by themselves, also for a key pasted without them
		key_.addModifyListener(e -> {
			if (formatting_ || (found_.edition() == null) || (found_.edition() == Win9xSetup.Edition.WINDOWS_95))
				return;
			String typed = key_.getText(), key = Win9xSetup.productKey(found_.edition(), typed);
			if ((typed.length() % 6 == 5) && (key.length() == typed.length()) && (key.length() < 29) && (key_.getCaretPosition() == typed.length()))
				key += "-"; // a group is full: the hyphen before the next
			if (!key.equals(typed) && (key_.getCaretPosition() == typed.length())) {
				formatting_ = true;
				key_.setText(key);
				key_.setSelection(key.length());
				formatting_ = false;
			}
		});
		keyNoteSpacer_ = new Label(contents_, SWT.NONE);
		keyNoteSpacer_.setLayoutData(new GridData());
		keyNote_ = new Label(contents_, SWT.WRAP);
		keyNote_.setText(text_.get("dialog.win9xsetup.keynote"));
		GridData noteData = new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1);
		noteData.widthHint = 420;
		keyNote_.setLayoutData(noteData);

		new Label(contents_, SWT.NONE).setText(text_.get("dialog.win3shared.gametitle"));
		title_ = new Text(contents_, SWT.BORDER);
		title_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));

		new Label(contents_, SWT.NONE).setText(text_.get("dialog.win9xsetup.size"));
		size_ = new Combo(contents_, SWT.READ_ONLY);
		for (int mb: Win9xSetup.SIZES)
			size_.add((mb / 1000) + " GB");
		size_.select(0);
		size_.setLayoutData(new GridData(SWT.BEGINNING, SWT.CENTER, false, false, 2, 1));

		// where the Windows go: dosroot/WIN9X, or a folder of the user's choice (kept as a setting)
		new Label(contents_, SWT.NONE).setText(text_.get("dialog.win9xsetup.folder"));
		// typed into as well as chosen: a full path is taken at once (checked as a chosen one is, below), anything else is not
		// and comes back as it was when the field is left
		Text folder = new Text(contents_, SWT.BORDER);
		folder.setText(Win9xSetup.root(dosroot()).getPath());
		folder.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		folder.addModifyListener(e -> {
			String typed = folder.getText().strip();
			folderOk_ = !typed.isEmpty() && new File(typed).isAbsolute();
			if (folderOk_) {
				boolean standard = new File(typed).getAbsoluteFile().equals(new File(dosroot(), Win9xSetup.FOLDER).getAbsoluteFile());
				settings_.setValue(Win9xSetup.SETTING_SECTION, Win9xSetup.SETTING_FOLDER, standard ? StringUtils.EMPTY: typed);
			}
			update();
		});
		folder.addListener(SWT.FocusOut, e -> {
			if (!folderOk_)
				folder.setText(Win9xSetup.root(dosroot()).getPath());
			try {
				settings_.save();
			} catch (java.io.IOException ex) {
				Mess_.on(shell_).exception(ex).warning();
			}
		});
		Button folderBrowse = new Button(contents_, SWT.PUSH);
		folderBrowse.setText(text_.get("button.browse"));
		folderBrowse.addListener(SWT.Selection, e -> {
			org.eclipse.swt.widgets.DirectoryDialog d = new org.eclipse.swt.widgets.DirectoryDialog(shell_);
			d.setFilterPath(folder.getText());
			String dir = d.open();
			if (dir == null)
				return;
			if (!Win9xSetup.isPlainPath(org.dbgl.util.FilesUtils.makeRelativeTo(dosroot(), new File(dir)))) { // DOSBox-X would not find the image
				Mess_.on(shell_).key("dialog.win9xsetup.asciifolder", new Object[] {dir}).warning();
				return;
			}
			// the folder in dosroot is the setting left empty, so that a DBGL that is moved takes it along
			boolean standard = new File(dir).getAbsoluteFile().equals(new File(dosroot(), Win9xSetup.FOLDER).getAbsoluteFile());
			settings_.setValue(Win9xSetup.SETTING_SECTION, Win9xSetup.SETTING_FOLDER, standard ? StringUtils.EMPTY: dir);
			try {
				settings_.save();
			} catch (java.io.IOException ex) {
				Mess_.on(shell_).exception(ex).warning();
			}
			folder.setText(Win9xSetup.root(dosroot()).getPath());
			update();
		});

		new Label(contents_, SWT.NONE).setText(text_.get("dialog.win3shared.dosbox"));
		dosbox_ = new Combo(contents_, SWT.READ_ONLY);
		dosbox_.setItems(versions_.stream().map(DosboxVersion::getTitle).toArray(String[]::new));
		int def = versions_.size() - 1; // the default version if it is a DOSBox-X, else the one added last
		for (int i = 0; i < versions_.size(); i++)
			if (versions_.get(i).isDefault())
				def = i;
		dosbox_.select(def);
		dosbox_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));

		state_ = org.dbgl.gui.controls.ListText.create(contents_, StringUtils.EMPTY); // its steps are a list
		GridData stateData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 3, 1);
		stateData.widthHint = 640;
		stateData.verticalIndent = 8;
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
		finish_ = Button_.on(okCancelButtons_).text().key("dialog.win9xsetup.finish").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				finish();
			}
		}).ctrl();
		finish_.setEnabled(false);
		cancel_ = Button_.on(okCancelButtons_).text().key("button.cancel").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				shell_.close();
			}
		}).ctrl();
		((GridLayout)okCancelButtons_.getLayout()).numColumns = 3;
		setLayoutDataButtons(start_, finish_, cancel_);
		// while DOSBox-X runs for the assistant the window stays: it goes on when DOSBox-X ends
		shell_.addListener(SWT.Close, e -> {
			if ((running_ != null) && running_.isAlive())
				e.doit = false;
		});
		source_.addModifyListener(e -> update());
		title_.addModifyListener(e -> update());
		size_.addListener(SWT.Selection, e -> update());
		update();
		shell_.getDisplay().asyncExec(() -> { // once the window has its size
			if (!shell_.isDisposed())
				fit();
		});
		DarkTheme.apply(shell_);
	}

	/** the image of a boot floppy the user chose for a CD that does not start by itself, null: none (or the CD starts by itself) */
	private File bootFloppy() {
		return !Boolean.FALSE.equals(found_.bootable()) || StringUtils.isBlank(floppy_.getText()) ? null: new File(floppy_.getText().strip());
	}

	/** the steps of the setup as the user is told them: the first one by the way the setup is started */
	private String steps() {
		String steps = text_.get("dialog.win9xsetup.steps");
		if (!Boolean.FALSE.equals(found_.bootable()))
			return steps;
		String first = bootFloppy() != null ? text_.get("dialog.win9xsetup.step1.floppy", new Object[] {Win9xSetup.setupCommand(found_)}): text_.get("dialog.win9xsetup.step1.dos");
		int at = steps.indexOf("\n1. "), end = at < 0 ? -1: steps.indexOf('\n', at + 1);
		steps = (at < 0) || (end < 0) ? steps: steps.substring(0, at + 1) + first + steps.substring(end);
		// from the DOS of DOSBox-X only the compact installation: what is to be added in Windows afterwards
		return bootFloppy() != null ? steps: steps.stripTrailing() + "\n\n" + text_.get("dialog.win9xsetup.dos.later");
	}

	/** what was found, below the field of the source; with nothing to say its line takes no room */
	private void showFound(String found) {
		foundLabel_.setText(found);
		for (Label l: new Label[] {foundSpacer_, foundLabel_}) {
			((GridData)l.getLayoutData()).exclude = found.isEmpty();
			l.setVisible(!found.isEmpty());
		}
	}

	/** all of the window visible: it grows when its text does, never beyond the screen */
	private void fit() {
		org.eclipse.swt.graphics.Point size = shell_.getSize();
		int want = shell_.computeSize(size.x, SWT.DEFAULT).y;
		int max = shell_.getDisplay().getClientArea().height - 40;
		if (want > size.y)
			shell_.setSize(size.x, Math.min(want, Math.max(size.y, max)));
	}

	private void say(String state) {
		org.dbgl.gui.controls.ListText.setText(state_, state);
		contents_.layout(true, true);
		shell_.layout(true, true);
		if (shell_.isVisible())
			fit();
	}

	private static File dosroot() {
		return FileLocationService.getInstance().getDosroot();
	}

	private int megabytes() {
		return Win9xSetup.SIZES[Math.max(0, size_.getSelectionIndex())];
	}

	/** how the CD names its Windows, else the name DBGL has for it */
	private static String name(Win9xSetup.Source source) {
		return StringUtils.isNotBlank(source.title()) ? source.title(): source.edition() != null ? source.edition().title(): source.file().getName();
	}

	/** the language by its name in the language of DBGL, "" if not told */
	private String language(String code) {
		if (StringUtils.isBlank(code))
			return StringUtils.EMPTY;
		java.util.Locale ui = java.util.Locale.of(StringUtils.defaultIfBlank(settings_.getValue("locale", "language"), "en"));
		return java.util.Locale.forLanguageTag(code.replace('_', '-')).getDisplayName(ui);
	}

	/** what was found where the user points, or what is missing */
	private void update() {
		if ((profile_ != null) || suggesting_ || busy_)
			return;
		File chosen = StringUtils.isBlank(source_.getText()) ? null: new File(source_.getText().strip());
		// a CD image is looked into once for each file chosen, not at every key in the other fields
		String key = chosen == null ? StringUtils.EMPTY: chosen.getPath() + '|' + chosen.length() + '|' + chosen.lastModified();
		if (!key.equals(peeked_)) {
			peeked_ = key;
			found_ = Win9xSetup.inspect(chosen);
			// another source: the title of the one before goes, the one of this Windows is suggested below
			suggesting_ = true;
			title_.setText(StringUtils.EMPTY);
			suggestedTitle_ = null;
			suggesting_ = false;
		}
		Win9xSetup.Source source = found_;
		String state;
		boolean ok = false, plain = true;
		String foundLanguage = language(source.language());
		showFound(source.edition() == null ? StringUtils.EMPTY: foundLanguage.isEmpty() ? text_.get("dialog.win3setup.foundwindowsonly", new Object[] {name(source)})
				: text_.get("dialog.win3setup.foundwindowslang", new Object[] {name(source), foundLanguage}));
		if ((source.kind() != Win9xSetup.Kind.CD) || (source.edition() == null))
			state = text_.get("dialog.win9xsetup.nosource");
		else if (!source.supported())
			state = text_.get("dialog.win9xsetup.unsupported", new Object[] {name(source)});
		else {
			// a CD that does not start by itself: from a boot floppy of the user, or from the DOS of DOSBox-X
			String way = StringUtils.EMPTY;
			if (Boolean.FALSE.equals(source.bootable())) {
				way = text_.get("dialog.win9xsetup.notbootable") + "\n\n";
				File floppy = bootFloppy();
				if ((floppy != null) && !Win9xSetup.isBootFloppy(floppy)) {
					way += text_.get("dialog.win9xsetup.nofloppy", new Object[] {floppy.getPath()}) + "\n\n";
					plain = false;
				} else if ((floppy != null) && !Win9xSetup.isPlainPath(floppy)) {
					way += text_.get("dialog.win9xsetup.asciifolder", new Object[] {floppy.getParent()}) + "\n\n";
					plain = false;
				}
			}
			// the title as long as the user set none
			String title = title_.getText().strip();
			if (title.isEmpty() || title.equals(suggestedTitle_)) {
				suggesting_ = true;
				suggestedTitle_ = name(source);
				title_.setText(suggestedTitle_);
				suggesting_ = false;
			}
			File image = new File(Win9xSetup.freeFolder(dosroot(), Win9xSetup.folderName(source.edition())), Win9xSetup.BASE);
			state = way + text_.get("dialog.win9xsetup.target", new Object[] {image.getPath()});
			// by the path the profile will name it with (inside dosroot that is one from there, whatever dosroot is called)
			if (!Win9xSetup.isPlainPath(org.dbgl.util.FilesUtils.makeRelativeTo(dosroot(), image))) { // a folder chosen before this was checked
				state += "\n\n" + text_.get("dialog.win9xsetup.asciifolder", new Object[] {image.getParentFile().getParent()});
				plain = false;
			}
			File root = Win9xSetup.root(dosroot()), there = root;
			while ((there != null) && !there.exists())
				there = there.getParentFile(); // the folder may not be there yet: the room of the disk it will be on
			long needs = Win9xSetup.bytes(megabytes()), free = there == null ? 0: there.getUsableSpace();
			if (free < needs)
				state += "\n\n" + text_.get("dialog.win9xsetup.space",
					new Object[] {DiskUsage.format(needs, DiskUsage.uiLocale()), DiskUsage.format(free, DiskUsage.uiLocale()), root.getPath()});
			else
				ok = StringUtils.isNotBlank(title_.getText());
		}
		// the field of the boot floppy only for a CD that needs it
		boolean needsFloppy = source.supported() && (source.kind() == Win9xSetup.Kind.CD) && Boolean.FALSE.equals(source.bootable());
		for (org.eclipse.swt.widgets.Control c: new org.eclipse.swt.widgets.Control[] {floppyLabel_, floppy_, floppyBrowse_}) {
			((GridData)c.getLayoutData()).exclude = !needsFloppy;
			c.setVisible(needsFloppy);
		}
		// and those of the name and the key only where DBGL writes the script of the setup: no CD that starts, no boot floppy
		boolean script = needsFloppy && (bootFloppy() == null);
		for (org.eclipse.swt.widgets.Control c: new org.eclipse.swt.widgets.Control[] {nameLabel_, name_, orgLabel_, org_, keyLabel_, key_, keyNoteSpacer_, keyNote_}) {
			boolean shown = script && (((c != keyLabel_) && (c != key_)) || Win9xSetup.takesKey(source)); // Windows 95 asks for its key itself
			((GridData)c.getLayoutData()).exclude = !shown;
			c.setVisible(shown);
		}
		start_.setEnabled(ok && plain && folderOk_);
		say(state);
	}

	private void lock(boolean locked) {
		busy_ = locked;
		for (org.eclipse.swt.widgets.Control c: contents_.getChildren())
			if (!(c instanceof Label) && !(c instanceof org.eclipse.swt.custom.StyledText) && (c.getClass() != org.eclipse.swt.widgets.Composite.class))
				c.setEnabled(!locked);
		start_.setEnabled(!locked);
		cancel_.setEnabled(!locked);
	}

	/** the folder and the hard disk image (DOSBox-X creates it), then the profile, then the CD is started */
	private void setUp() {
		Win9xSetup.Source source = found_;
		if (!source.supported() || (source.kind() != Win9xSetup.Kind.CD))
			return;
		// what comes now, before DOSBox-X covers DBGL (in full screen its steps could not be read any more): the window
		// that stays black while the image is written, then the steps of the setup
		String steps = steps(), before = text_.get("dialog.win9xsetup.before");
		int list = steps.indexOf("\n\n"), second = before.lastIndexOf("\n- ");
		if (Boolean.FALSE.equals(source.bootable()) && (second > 0)) // no CD that starts: what DOSBox-X does then, said without it
			before = before.substring(0, second + 1) + text_.get("dialog.win9xsetup.before.other");
		if (!Mess_.on(shell_).txt(before + (list < 0 ? "\n\n" + steps: steps.substring(list))).okCancel())
			return;
		File folder = Win9xSetup.freeFolder(dosroot(), Win9xSetup.folderName(source.edition()));
		int megabytes = megabytes();
		DosboxVersion dv = versions_.get(Math.max(0, dosbox_.getSelectionIndex()));
		File conf = new File(folder, Win9xSetup.IMAGE_CONF);
		try {
			java.nio.file.Files.createDirectories(folder.toPath());
			java.nio.file.Files.write(conf.toPath(), (String.join(SystemUtils.EOLN, Win9xSetup.imageConf(megabytes)) + SystemUtils.EOLN).getBytes(java.nio.charset.StandardCharsets.UTF_8));
		} catch (IOException e) {
			Mess_.on(shell_).exception(e).warning();
			tidy(folder);
			return;
		}
		lock(true);
		say(text_.get("dialog.win9xsetup.creating"));
		failed_ = null;
		Thread creator = new Thread(() -> {
			try {
				ExecuteUtils.runDosboxWithConf(dv, conf, folder);
			} catch (IOException e) {
				failed_ = e;
			}
		}, "IMGMAKE of DOSBox-X");
		creator.setDaemon(true);
		running_ = creator;
		after_ = () -> created(source, folder, megabytes, dv);
		creator.start();
		watch();
	}

	/** what DBGL made in the folder is removed again, and the folder if nothing else is in it */
	private static void tidy(File folder) {
		new File(folder, Win9xSetup.IMAGE_CONF).delete();
		new File(folder, Win9xSetup.BASE).delete();
		new File(folder, Win9xSetup.SCRIPT_FLOPPY).delete();
		if (folder.delete()) // empty only
			folder.getParentFile().delete();
	}

	private void created(Win9xSetup.Source source, File folder, int megabytes, DosboxVersion dv) {
		File image = new File(folder, Win9xSetup.BASE);
		new File(folder, Win9xSetup.IMAGE_CONF).delete();
		if ((failed_ != null) || !Win9xSetup.isVhd(image, megabytes * 1000000L)) {
			if (failed_ != null)
				Mess_.on(shell_).exception(failed_).warning();
			else
				Mess_.on(shell_).key("dialog.win9xsetup.noimage", new Object[] {image.getPath()}).warning();
			tidy(folder);
			lock(false);
			update();
			return;
		}
		try {
			dv.resetAndLoadConfiguration();
			Profile p = ProfileFactory.create(dv, (Template)null);
			p.setTitle(title_.getText().strip());
			p.setDeveloper("Microsoft Corporation");
			p.setPublisher("Microsoft Corporation");
			p.setGenre(text_.get("dialog.win3setup.genre"));
			p.setYear(Win9xSetup.year(source.edition()));
			if (StringUtils.isNotBlank(source.language()))
				p.setLanguagesText(source.language());
			Autoexec autoexec = p.getConfiguration().getAutoexec();
			autoexec.load(Win9xSetup.profileLines(FilesUtils.makeRelativeTo(dosroot(), image).getPath(), source.file().getAbsolutePath()), null, null);
			File floppy = bootFloppy();
			script_ = null;
			if (Boolean.FALSE.equals(source.bootable()) && (floppy == null) && Win9xSetup.hasScriptEntries(source, name_.getText(), org_.getText(), key_.getText())) {
				script_ = new File(folder, Win9xSetup.SCRIPT_FLOPPY);
				Win9xSetup.writeScriptFloppy(script_, source, name_.getText(), org_.getText(), key_.getText());
				formatting_ = true;
				key_.setText(StringUtils.EMPTY); // handed over: not kept in the window either
				formatting_ = false;
			}
			autoexec.setCustomSection(1, String.join(SystemUtils.EOLN, Win9xSetup.installLines(source, floppy, script_)));
			Win9xSetup.applySettings(p);
			if (Boolean.FALSE.equals(source.bootable()) && (floppy == null))
				Win9xSetup.applyDosSetup(p, source); // the setup runs in the DOS of DOSBox-X
			settings_.setValue("gui", SETTING_FLOPPY, floppy_.getText().strip());
			profile_ = new ProfileRepository().add(p);
			result_ = profile_;
			image_ = image;
			Win9xSetup.noteInfo(image, name(source), source.language());
			settings_.setValue("gui", SETTING, source_.getText());
			lock(true); // the fields stay as they are from here on
			cancel_.setEnabled(true);
			runSetup();
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning();
			if (profile_ == null) {
				tidy(folder);
				lock(false);
				update();
			}
		}
	}

	/** the profile in DOSBox-X: the CD or, once the setup has made it startable, the hard disk; DBGL goes on when DOSBox-X has closed */
	private void runSetup() {
		try {
			Thread before = ExecuteUtils.lastStarted();
			ExecuteUtils.doRunProfile(ExecuteUtils.ProfileRunMode.NORMAL, profile_, false, shell_.getDisplay());
			Thread started = ExecuteUtils.lastStarted();
			running_ = started != before ? started: null;
		} catch (IOException | RuntimeException e) {
			Mess_.on(shell_).exception(e).warning();
			running_ = null;
		}
		if (running_ == null) { // DOSBox-X did not start: the buttons stay, to try once more
			closed();
			return;
		}
		after_ = this::closed;
		start_.setEnabled(false);
		finish_.setEnabled(false);
		cancel_.setEnabled(false);
		// and at the end DBGLSET from the floppy disk DBGL puts into drive A: once here, for all games on this Windows
		say(steps() + "\n\n"
				+ text_.get("dialog.win9xsetup.dbglset", new Object[] {text_.get("dialog.win9xstart.floppypath"), text_.get("dialog.win9xstart.shutdown")}));
		watch();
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
			after_.run();
		});
	}

	/** DOSBox-X has closed: to go on with the setup, or to say that Windows is done */
	private void closed() {
		boolean windows = Win9xSetup.state(image_) != Win9xSetup.State.EMPTY;
		if (windows && (script_ != null) && script_.delete())
			script_ = null; // the script is on drive C by now: the floppy disk with the key is not kept
		start_.setText(text_.get("dialog.win9xsetup.continue"));
		cancel_.setText(text_.get("button.close")); // nothing is undone by it: the profile is there and goes on by itself as well
		start_.setEnabled(true);
		finish_.setEnabled(windows);
		cancel_.setEnabled(true);
		setLayoutDataButtons(start_, finish_, cancel_); // the longer text needs a wider button
		say(text_.get(windows ? "dialog.win9xsetup.closed": "dialog.win9xsetup.notyet"));
	}

	/** Windows is set up: the profile starts the hard disk only from now on */
	private void finish() {
		if (!org.dbgl.util.Win9xStart.isSetUp(image_) && !Mess_.on(shell_)
				.key("dialog.win9xsetup.nodbglset", new Object[] {text_.get("dialog.win9xstart.floppypath"), text_.get("dialog.win9xsetup.continue")}).confirm())
			return;
		try {
			if (script_ != null)
				script_.delete();
			profile_.getConfiguration().getAutoexec().setCustomSection(1, StringUtils.EMPTY);
			new ProfileRepository().update(profile_);
			result_ = profile_;
			Mess_.on(shell_).key("dialog.win9xsetup.done", new Object[] {name(found_), profile_.getTitle(), image_.getPath()}).display();
			shell_.close();
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}
}
