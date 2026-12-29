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
import org.dbgl.util.Win3Extras;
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
	private static final String MACHINE = "svga_s3"; // the graphics card the preset for Windows 3.x gives the profile
	private Text source_, title_, target_, display_, sound_, extras_;
	private String planned_; // the fields the plan was made for (archives are read and hashed once, not at every key)
	private java.util.Map<Win3Extras.Kind, Win3Extras.Found> plan_ = new java.util.EnumMap<>(Win3Extras.Kind.class);
	private String planError_;
	private final List<Win3Extras.Found> moreDisplays_ = new java.util.ArrayList<>(); // display drivers besides the one suggested: placed, to choose later
	private final java.util.Map<Win3Extras.Kind, File> placed_ = new java.util.EnumMap<>(Win3Extras.Kind.class);
	private final java.util.Deque<Win3Extras.Kind> pending_ = new java.util.ArrayDeque<>();
	private final List<String> extrasDone_ = new java.util.ArrayList<>();
	private File displayDir_, soundDir_; // the folders of the drivers in the new drive C, null if none was given
	private Runnable after_; // what follows when DOSBox has closed
	private boolean soundSet_, displaySet_, manual_;
	private Combo dosbox_;
	private Label foundLabel_, foundSpacer_;
	private org.eclipse.swt.custom.StyledText state_; // alpha 58: its steps are a list that keeps its shape when a line wraps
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
	protected String helpTopic() {
		return "win3guide";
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
		// a folder, or one file: a CD image, a disk image (the others next to it count too) or a ZIP file
		org.eclipse.swt.widgets.Menu sourceMenu = new org.eclipse.swt.widgets.Menu(browse_);
		org.eclipse.swt.widgets.MenuItem sourceFolder = new org.eclipse.swt.widgets.MenuItem(sourceMenu, SWT.PUSH);
		sourceFolder.setText(text_.get("dialog.win3setup.browsefolder"));
		sourceFolder.addListener(SWT.Selection, e -> {
			DirectoryDialog d = new DirectoryDialog(shell_);
			File was = chosen(source_);
			d.setFilterPath(was == null ? "": was.isFile() ? was.getParent(): was.getPath());
			String dir = d.open();
			if (dir != null)
				source_.setText(dir);
		});
		org.eclipse.swt.widgets.MenuItem sourceImage = new org.eclipse.swt.widgets.MenuItem(sourceMenu, SWT.PUSH);
		sourceImage.setText(text_.get("dialog.win3setup.browseimage"));
		sourceImage.addListener(SWT.Selection, e -> {
			org.eclipse.swt.widgets.FileDialog d = new org.eclipse.swt.widgets.FileDialog(shell_, SWT.OPEN);
			d.setFilterExtensions(new String[] {"*.iso;*.cue;*.bin;*.toast;*.cdr;*.ima;*.img;*.imz;*.zip;*.ISO;*.CUE;*.BIN;*.TOAST;*.CDR;*.IMA;*.IMG;*.IMZ;*.ZIP", "*"});
			File was = chosen(source_);
			if (was != null)
				d.setFilterPath(was.isFile() ? was.getParent(): was.getPath());
			String file = d.open();
			if (file != null)
				source_.setText(file);
		});
		browse_.addListener(SWT.Selection, e -> {
			org.eclipse.swt.graphics.Rectangle r = browse_.getBounds();
			sourceMenu.setLocation(browse_.getParent().toDisplay(r.x, r.y + r.height));
			sourceMenu.setVisible(true);
		});
		source_.setText(StringUtils.defaultString(settings_.getValue("gui", SETTING)));

		// alpha 58: which Windows was found there, right below the field it was chosen in (as for Windows 95/98)
		foundSpacer_ = new Label(contents_, SWT.NONE);
		foundSpacer_.setLayoutData(new GridData());
		foundLabel_ = new Label(contents_, SWT.WRAP);
		foundLabel_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));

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
		display_ = folderRow("dialog.win3setup.display", true);
		sound_ = folderRow("dialog.win3setup.sound", true);
		extras_ = folderRow("dialog.win3setup.extras", false);
		Label extrasHint = new Label(contents_, SWT.WRAP);
		extrasHint.setText(text_.get("dialog.win3setup.extrashint"));
		GridData extrasHintData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 3, 1);
		extrasHintData.widthHint = 640;
		extrasHint.setLayoutData(extrasHintData);

		noSounds_ = new Button(contents_, SWT.CHECK);
		noSounds_.setText(text_.get("dialog.win3setup.nosounds"));
		noSounds_.setSelection(true);
		GridData noSoundsData = new GridData(SWT.FILL, SWT.CENTER, true, false, 3, 1);
		noSoundsData.verticalIndent = 8;
		noSounds_.setLayoutData(noSoundsData);
		for31_.add(noSounds_);
		Label noSoundsInfo = new Label(contents_, SWT.WRAP);
		noSoundsInfo.setText(text_.get("dialog.win3setup.nosoundsinfo"));
		GridData noSoundsInfoData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 3, 1);
		noSoundsInfoData.widthHint = 640;
		noSoundsInfoData.horizontalIndent = 20;
		noSoundsInfo.setLayoutData(noSoundsInfoData);

		state_ = org.dbgl.gui.controls.ListText.create(contents_, StringUtils.EMPTY);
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
		// while DOSBox runs for the assistant the window stays: closed, it could not go on when DOSBox ends, and the profile
		// would be left starting the setup instead of Windows
		shell_.addListener(SWT.Close, e -> {
			if ((running_ != null) && running_.isAlive())
				e.doit = false;
		});
		source_.addModifyListener(e -> update());
		title_.addModifyListener(e -> update());
		target_.addModifyListener(e -> update());
		display_.addModifyListener(e -> update());
		sound_.addModifyListener(e -> update());
		extras_.addModifyListener(e -> update());
		update();
		shell_.getDisplay().asyncExec(() -> { // once the window has its size
			if (!shell_.isDisposed()) {
				// the source the window opens with is looked at once more, as if it had just been chosen: what was found in
				// it did not show before the window was open (on Windows; choosing it again helped)
				peeked_ = null;
				update();
				contents_.layout(true, true);
				shell_.layout(true, true);
			}
			if (!shell_.isDisposed())
				fit();
		});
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

	/** a row for a folder that may stay empty; for a driver also a ZIP file (the button then asks which of the two) */
	private Text folderRow(String key, boolean orArchive) {
		new Label(contents_, SWT.NONE).setText(text_.get(key));
		Text text = new Text(contents_, SWT.BORDER);
		text.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		Button browse = new Button(contents_, SWT.PUSH);
		browse.setText(text_.get("button.browse"));
		for31_.add(text);
		for31_.add(browse);
		Runnable folder = () -> {
			DirectoryDialog d = new DirectoryDialog(shell_);
			File was = chosen(text);
			d.setFilterPath(was == null ? source_.getText(): was.isFile() ? was.getParent(): was.getPath());
			String dir = d.open();
			if (dir != null)
				text.setText(dir);
		};
		if (!orArchive) {
			browse.addListener(SWT.Selection, e -> folder.run());
			return text;
		}
		org.eclipse.swt.widgets.Menu menu = new org.eclipse.swt.widgets.Menu(browse);
		org.eclipse.swt.widgets.MenuItem asFolder = new org.eclipse.swt.widgets.MenuItem(menu, SWT.PUSH);
		asFolder.setText(text_.get("dialog.win3setup.browsefolder"));
		asFolder.addListener(SWT.Selection, e -> folder.run());
		org.eclipse.swt.widgets.MenuItem asFile = new org.eclipse.swt.widgets.MenuItem(menu, SWT.PUSH);
		asFile.setText(text_.get("dialog.win3setup.browsefile"));
		asFile.addListener(SWT.Selection, e -> {
			org.eclipse.swt.widgets.FileDialog d = new org.eclipse.swt.widgets.FileDialog(shell_, SWT.OPEN);
			d.setFilterExtensions(new String[] {"*.zip;*.ZIP", "*"});
			File was = chosen(text);
			d.setFilterPath(was == null ? source_.getText(): was.isFile() ? was.getParent(): was.getPath());
			String file = d.open();
			if (file != null)
				text.setText(file);
		});
		browse.addListener(SWT.Selection, e -> {
			org.eclipse.swt.graphics.Rectangle r = browse.getBounds();
			menu.setLocation(browse.getParent().toDisplay(r.x, r.y + r.height));
			menu.setVisible(true);
		});
		return text;
	}

	/**
	 * What the three fields bring, one of each kind: all the folder of the extra programs holds (also drivers), then what the
	 * fields of the drivers name, which count more. planError_ says what is wrong with a field, null if nothing.
	 */
	private void plan() {
		String key = display_.getText() + "|" + sound_.getText() + "|" + extras_.getText();
		if (key.equals(planned_))
			return;
		planned_ = key;
		plan_.clear();
		planError_ = null;
		moreDisplays_.clear();
		List<Win3Extras.Found> displays = new java.util.ArrayList<>();
		File extras = chosen(extras_);
		if (extras != null) {
			for (Win3Extras.Found f: Win3Extras.scan(extras))
				if (f.kind() == Win3Extras.Kind.DISPLAY)
					displays.add(f);
				else
					plan_.put(f.kind(), f);
			if (plan_.isEmpty() && displays.isEmpty())
				planError_ = text_.get("dialog.win3setup.noextras", new Object[] {extras.getPath()});
		}
		driver(chosen(display_), Win3Extras.Kind.DISPLAY, "dialog.win3setup.nodisplay");
		driver(chosen(sound_), Win3Extras.Kind.SOUND, "dialog.win3setup.nosound");
		// of several display drivers the one for the graphics card of the new profile (S3) is suggested and entered; the
		// others (for the other cards of DOSBox) are placed next to it, to choose in the drivers window later
		// (a single driver DBGL cannot tell the card of is taken as the user's choice)
		for (Win3Extras.Found f: displays) {
			String machine = Win3Extras.machine(f);
			if (!plan_.containsKey(Win3Extras.Kind.DISPLAY) && (MACHINE.equals(machine) || ((machine == null) && (displays.size() == 1))))
				plan_.put(Win3Extras.Kind.DISPLAY, f);
			else if (!f.source().equals(chosen(display_)))
				moreDisplays_.add(f);
		}
	}

	private void driver(File chosen, Win3Extras.Kind kind, String missing) {
		if (chosen == null)
			return;
		Win3Extras.Found found = Win3Extras.inspect(chosen);
		if ((found != null) && (found.kind() == kind) && found.readable())
			plan_.put(kind, found);
		else if (chosen.isDirectory() && (hasInf(chosen) || ((kind == Win3Extras.Kind.SOUND) && (creative(chosen) != null))))
			plan_.put(kind, new Win3Extras.Found(kind, chosen, false, false, true)); // a driver DBGL has no name for
		else if (planError_ == null)
			planError_ = chosen.isFile() && ((found == null) || !found.readable()) ? text_.get("dialog.win3setup.notarchive", new Object[] {chosen.getPath()})
					: text_.get(missing, new Object[] {chosen.getPath()});
	}

	/** "s3drivers.zip - recognized" for the lines that say what was found */
	private String named(Win3Extras.Found f) {
		String named = text_.get(!f.readable() ? "dialog.win3setup.unpack": f.recognized() ? "dialog.win3setup.recognized": "dialog.win3setup.unknown");
		// files of an archive DBGL does not write for their names (not those of DOS) are said, not left out silently
		int skipped = f.archive() && f.readable() ? skipped_.computeIfAbsent(f.source(), Win3Extras::skipped): 0;
		return skipped == 0 ? named: named + ", " + text_.get("dialog.win3setup.skipped", new Object[] {skipped});
	}

	private final java.util.Map<File, Integer> skipped_ = new java.util.HashMap<>();
	/** the fields that are for Windows 3.1 and later only: drivers, extra programs, the sounds */
	private final List<org.eclipse.swt.widgets.Control> for31_ = new java.util.ArrayList<>();

	private String foundLines() {
		StringBuilder sb = new StringBuilder();
		Win3Extras.Found display = plan_.get(Win3Extras.Kind.DISPLAY), sound = plan_.get(Win3Extras.Kind.SOUND);
		if (display != null)
			sb.append('\n').append(text_.get("dialog.win3setup.founddisplay", new Object[] {display.source().getName(), named(display)}));
		for (Win3Extras.Found f: moreDisplays_)
			sb.append('\n').append(text_.get("dialog.win3setup.founddisplay", new Object[] {f.source().getName(), named(f)}));
		if (sound != null)
			sb.append('\n').append(text_.get("dialog.win3setup.foundsound", new Object[] {sound.source().getName(), named(sound)}));
		List<String> extras = new java.util.ArrayList<>();
		for (Win3Extras.Found f: plan_.values())
			if ((f.kind() != Win3Extras.Kind.DISPLAY) && (f.kind() != Win3Extras.Kind.SOUND))
				extras.add(title(f.kind()) + " (" + named(f) + ")");
		if (!extras.isEmpty())
			sb.append('\n').append(text_.get("dialog.win3setup.foundextras", new Object[] {String.join(", ", extras)}));
		return sb.toString();
	}

	private String title(Win3Extras.Kind kind) {
		return kind == Win3Extras.Kind.JOYSTICK ? text_.get("dialog.win3setup.joystick"): Win3Extras.title(kind);
	}

	/** what was found, below the field of the source; with nothing to say its line takes no room */
	private void showFound(String found) {
		foundLabel_.setText(found);
		for (Label l: new Label[] {foundSpacer_, foundLabel_}) {
			((GridData)l.getLayoutData()).exclude = found.isEmpty();
			l.setVisible(!found.isEmpty());
		}
		contents_.layout(true, true); // (also for the source the window opens with: the line had no room yet)
	}

	/** "Found: Windows 3.11, language: German." - the version only where the name does not say it, the language if known */
	private String found(Win3Setup.Windows w) {
		String version = w.shortVersion(), language = language(w.language());
		boolean named = version.isEmpty() || w.name().contains(version);
		if (language.isEmpty())
			return named ? text_.get("dialog.win3setup.foundwindowsonly", new Object[] {w.name()}): text_.get("dialog.win3setup.foundwindows", new Object[] {w.name(), version, "-"});
		return named ? text_.get("dialog.win3setup.foundwindowslang", new Object[] {w.name(), language}): text_.get("dialog.win3setup.foundwindows", new Object[] {w.name(), version, language});
	}

	/** the language by its name in the language of DBGL, "" if SETUP.INF names none DBGL knows */
	private String language(String code) {
		if (StringUtils.isBlank(code))
			return "";
		java.util.Locale ui = java.util.Locale.of(StringUtils.defaultIfBlank(settings_.getValue("locale", "language"), "en"));
		return java.util.Locale.of(code).getDisplayLanguage(ui);
	}

	/** an INI file of the new Windows changed (nothing if it is not there or cannot be read: Windows runs as it is) */
	static void change(File windows, String name, java.util.function.UnaryOperator<String> how) {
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

	private String planError() {
		plan();
		return planError_;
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
		// Windows 3.0: what is for 3.1 and later only cannot be chosen
		boolean only30 = (source.kind() != Win3Setup.Kind.NONE) && (peekedWindows_ != null) && !peekedWindows_.unattended();
		for (org.eclipse.swt.widgets.Control c: for31_)
			if (c.getEnabled() == only30)
				c.setEnabled(!only30);
		File target = target();
		String state;
		boolean ok = false;
		boolean told = (source.kind() != Win3Setup.Kind.NONE) && (peekedWindows_ != null);
		if (told) // kept as soon as a Windows was found there, not only when the setup starts
			settings_.setValue("gui", SETTING, source_.getText().strip());
		showFound(told ? found(peekedWindows_): StringUtils.EMPTY);
		if (source.kind() == Win3Setup.Kind.NONE)
			state = text_.get("dialog.win3setup.nosource");
		else if ((target == null) || target.exists())
			state = text_.get("dialog.win3setup.targetexists", new Object[] {target == null ? target_.getText(): target.getPath()});
		else if (planError() != null)
			state = planError_;
		else {
			// which Windows, its version and its language, for files in a folder as for disk images
			// (which Windows stands below the field of the source; here only where it could not be told)
			state = peekedWindows_ != null ? StringUtils.EMPTY
					: (source.kind() == Win3Setup.Kind.FILES) || (source.kind() == Win3Setup.Kind.CD) ? text_.get("dialog.win3setup.found"): text_.get("dialog.win3setup.foundimages", new Object[] {source.parts().size()});
			// the drivers and programs found, each with whether DBGL knows its archive; none of them is for Windows 3.0
			state += (peekedWindows_ != null) && !peekedWindows_.unattended() ? "\n" + text_.get("dialog.win3setup.only30", new Object[] {peekedWindows_.name()}): foundLines();
			state = state.strip();
			ok = StringUtils.isNotBlank(title_.getText());
		}
		org.dbgl.gui.controls.ListText.setText(state_, state);
		start_.setEnabled(ok);
		contents_.layout(true, true);
		if (shell_.isVisible())
			fit(); // the lines that say what was found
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
			Win3Setup.Windows copied = Win3Setup.windows(install);
			// what was read before copying knows more: the date of the files tells Windows 3.11 from 3.1, and copies lose it
			Win3Setup.Windows windows = (copied != null) && (peekedWindows_ != null) ? peekedWindows_: copied;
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
			// the drivers and the extra programs next to it, folders as they are and archives unpacked: C:\\DRIVERS\\... and
			// C:\\TOOLS\\... in DOSBox
			plan();
			placed_.clear();
			if (!windows.unattended()) { // Windows 3.0: the drivers and programs are for 3.1 and later, Windows would not start with them
				plan_.clear();
				moreDisplays_.clear();
			}
			for (Win3Extras.Found f: plan_.values()) {
				if (!f.readable())
					continue;
				File target = new File(drive, Win3Extras.folder(f.kind())), holds = Win3Extras.place(f, target);
				boolean driver = (f.kind() == Win3Extras.Kind.DISPLAY) || (f.kind() == Win3Extras.Kind.SOUND);
				if ((holds != null) || driver)
					placed_.put(f.kind(), holds != null ? holds: target);
			}
			int nth = 1;
			for (Win3Extras.Found f: moreDisplays_)
				Win3Extras.place(f, new File(drive, Win3Extras.displayFolder(f, nth++)));
			displayDir_ = placed_.get(Win3Extras.Kind.DISPLAY);
			soundDir_ = placed_.get(Win3Extras.Kind.SOUND);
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
			p.setAutoexecSettings(Win3x.file(install, "SETUP.EXE").getPath(), windows.unattended() ? Win3Setup.setupParameter(): "");
			// if the setup ends without a Windows (it refused something), DOSBox waits for a key: its message stays readable
			// (a setup by hand may put Windows into another folder: no such check then)
			if (windows.unattended())
				p.getConfiguration().getAutoexec().setCustomSection(2, "IF NOT EXIST C:\\WINDOWS\\WIN.COM PAUSE");
			manual_ = !windows.unattended();
			p.setAutoexecSettings(Boolean.FALSE, Boolean.TRUE);
			Presets.BUILT_IN.stream().filter(x -> x.key().equals("dialog.preset.win31")).findFirst().ifPresent(x -> Presets.apply(p, x));
			profile_ = new ProfileRepository().add(p);
			result_ = profile_;
			drive_ = drive;
			windowsName_ = windows.name();
			settings_.setValue("gui", SETTING, source_.getText());
			for (org.eclipse.swt.widgets.Control c: contents_.getChildren())
				if (!(c instanceof Label) && !(c instanceof org.eclipse.swt.custom.StyledText))
					c.setEnabled(false);
			runSetup();
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning();
			// nothing half-made stays behind: without a profile the folder (made by DBGL just now) would only block the next try
			if ((profile_ == null) && drive.isDirectory())
				try {
					org.apache.commons.io.FileUtils.deleteDirectory(drive);
				} catch (java.io.IOException e2) {
					// it stays then; the window says so when the folder is chosen again
				}
			planned_ = null;
			update();
		}
	}

	/** the setup of Windows in DOSBox; DBGL goes on when DOSBox has closed */
	private void runSetup() {
		String state = text_.get("dialog.win3setup.running");
		if (manual_) { // Windows 3.0: no answer file, the user goes through its setup
			state = text_.get("dialog.win3setup.manualsetup", new Object[] {windowsName_});
			Mess_.on(shell_).txt(state).display();
		}
		if (!run(ExecuteUtils.ProfileRunMode.NORMAL, state, this::finish))
			finish(); // DOSBox did not start: said in the window, with the button to try once more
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
			org.dbgl.gui.controls.ListText.setText(state_, state);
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
			org.dbgl.gui.controls.ListText.setText(state_, text_.get("dialog.win3setup.failed", new Object[] {drive_.getPath(), profile_.getTitle()}));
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
			profile_.getConfiguration().getAutoexec().setCustomSection(1, String.join(SystemUtils.EOLN, Win3Setup.prelaunch(Win3Setup.dosPath(drive_, windows))));
			profile_.getConfiguration().getAutoexec().setCustomSection(2, StringUtils.EMPTY); // the wait of the setup run
			change(windows, "PROGMAN.INI", Win3Setup::maximizeProgman); // the Program Manager fills the screen
			if (noSounds_.getSelection())
				change(windows, "WIN.INI", Win3Setup::silence);
			new ProfileRepository().update(profile_);
			result_ = profile_;
			winCom_ = winCom;
			auto(windows);
			if (placed_.isEmpty()) {
				String done = text_.get("dialog.win3setup.done", new Object[] {windowsName_, profile_.getTitle(), drive_.getPath()});
				if (manual_) // Windows 3.0: the one display driver of the guide that is written for it
					done += "\n\n" + text_.get("dialog.win3setup.paradise30", new Object[] {windowsName_});
				Mess_.on(shell_).txt(done).display();
				shell_.close();
				return;
			}
			start_.setEnabled(false);
			soundStep();
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/**
	 * What needs no click: the driver for audio CDs where the setup of Windows did not enter it (its file is on the disks), and
	 * the joystick driver, entered as the Control Panel does.
	 */
	private void auto(File windows) throws Exception {
		enterCdAudio(windows, List.of(new File(drive_, Win3Setup.INSTALL)));
		File joystick = placed_.remove(Win3Extras.Kind.JOYSTICK);
		if ((joystick != null) && enterJoystick(windows, joystick, profile_))
			extrasDone_.add(text_.get("dialog.win3setup.joystick"));
	}

	/**
	 * The driver for audio CDs ([mci] CDAudio=mcicda.drv) entered if it is not: its file MCICDA.DRV from one of the folders
	 * (packed as MCICDA.DR_ on the disks of Windows) into the folder SYSTEM.
	 *
	 * @return whether Windows has it now
	 */
	static boolean enterCdAudio(File windows, List<File> sources) throws java.io.IOException {
		if (Win3Extras.cdAudioInstalled(windows))
			return true;
		// (the setup of Windows may have entered the line without copying the file: both are seen to)
		File system = Win3x.folder(windows, "SYSTEM") != null ? Win3x.folder(windows, "SYSTEM"): new File(windows, "SYSTEM");
		for (File source: sources) {
			if (Win3x.file(system, "MCICDA.DRV") != null)
				break;
			File packed = source == null ? null: Win3x.file(source, "MCICDA.DR_"), plain = source == null ? null: Win3x.file(source, "MCICDA.DRV");
			if (plain != null)
				java.nio.file.Files.copy(plain.toPath(), new File(system, "MCICDA.DRV").toPath());
			else if (packed != null)
				java.nio.file.Files.write(new File(system, "MCICDA.DRV").toPath(), org.dbgl.util.Win3Inf.expand(packed));
		}
		if (Win3x.file(system, "MCICDA.DRV") == null)
			return false;
		change(windows, "SYSTEM.INI", Win3Extras::cdAudio);
		return Win3Extras.cdAudioInstalled(windows);
	}

	/**
	 * The joystick driver of IBM from its folder, entered as the Control Panel does; the profile gets joystick timed=false with
	 * it, where its DOSBox has that setting.
	 */
	static boolean enterJoystick(File windows, File folder, Profile profile) throws Exception {
		File driver = Win3x.file(folder, "IBMJOY.DRV");
		if (driver == null)
			return false;
		File system = Win3x.folder(windows, "SYSTEM") != null ? Win3x.folder(windows, "SYSTEM"): new File(windows, "SYSTEM");
		if (Win3x.file(system, "IBMJOY.DRV") == null)
			java.nio.file.Files.copy(driver.toPath(), new File(system, "IBMJOY.DRV").toPath());
		change(windows, "SYSTEM.INI", Win3Extras::joystickSystem);
		change(windows, "CONTROL.INI", Win3Extras::joystickControl);
		if (profile.getCombinedConfigurationForReading().hasValue("joystick", "timed")) {
			profile.getConfiguration().setValue("joystick", "timed", timedOff(profile));
			new ProfileRepository().update(profile);
		}
		return true;
	}

	/** "off" where the DOSBox of the profile writes the setting as on or off (DOSBox Staging 0.83), else "false" */
	static String timedOff(Profile profile) {
		String now = StringUtils.defaultString(profile.getCombinedConfigurationForReading().getValue("joystick", "timed")).strip();
		return now.equalsIgnoreCase("on") || now.equalsIgnoreCase("off") ? "off": "false";
	}

	/** the key of the text with the clicks of the setup of a program */
	static String stepsKey(Win3Extras.Kind kind) {
		return switch (kind) {
			case VFW -> "dialog.win3setup.vfwsteps";
			case WING -> "dialog.win3setup.wingsteps";
			case WIN32S -> "dialog.win3setup.win32ssteps";
			default -> "dialog.win3setup.qtsteps";
		};
	}

	/** the values of the Sound Blaster of DOSBox as the profile has them */
	private java.util.Map<String, String> dosboxSound() {
		return org.dbgl.util.Win3Drivers.dosboxSound(profile_.getCombinedConfigurationForReading());
	}

	private String soundSteps() {
		return text_.get("dialog.win3setup.soundsteps", new Object[] {StringUtils.defaultIfBlank(dosboxSound().get("irq"), "7"),
			winCom_ != null ? Win3Setup.dosPath(drive_, winCom_.getParentFile()): "C:\\WINDOWS"});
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
			org.dbgl.gui.controls.ListText.setText(state_, StringUtils.EMPTY);
			String suggested = displayDir_ == null ? null: Win3DriversDialog.suggested(winCom_, displayDir_);
			Mess_.on(shell_).txt(suggested == null ? text_.get("dialog.win3setup.driverschoose"): text_.get("dialog.win3setup.driversnext", new Object[] {suggested})).display();
			displaySet_ = Boolean.TRUE.equals(new Win3DriversDialog(shell_, profile_, winCom_, folders).open());
		}
		for (Win3Extras.Kind kind: new Win3Extras.Kind[] {Win3Extras.Kind.VFW, Win3Extras.Kind.WING, Win3Extras.Kind.WIN32S, Win3Extras.Kind.QUICKTIME})
			if (placed_.containsKey(kind))
				pending_.add(kind);
		extraStep();
	}

	private String steps(Win3Extras.Kind kind) {
		return text_.get("dialog.win3setup.extrarun", new Object[] {Win3Extras.title(kind), text_.get(stepsKey(kind))});
	}

	/**
	 * The extra programs one after the other: each is a setup under Windows, started as WIN.COM with its setup program; what to
	 * answer is shown before and while it runs. When none is left, the message that says what is set up.
	 */
	private void extraStep() {
		Win3Extras.Kind kind = pending_.poll();
		if (kind == null) {
			String yes = text_.get("dialog.win3setup.set"), no = text_.get("dialog.win3setup.notset");
			Mess_.on(shell_).txt(text_.get("dialog.win3setup.doneall", new Object[] {windowsName_, profile_.getTitle(), drive_.getPath(), soundSet_ ? yes: no, displaySet_ ? yes: no})
					+ "\n\n" + text_.get("dialog.win3setup.doneextras", new Object[] {extrasDone_.isEmpty() ? "-": String.join(", ", extrasDone_)})).display();
			shell_.close();
			return;
		}
		File setup = Win3x.file(placed_.get(kind), Win3Extras.marker(kind));
		String dos = setup == null ? null: Win3Extras.dosPath(drive_, setup);
		if ((dos == null) || (Mess_.on(shell_).txt(steps(kind)).choose(getDialogTitle(), text_.get("dialog.win3setup.extrastart"), text_.get("dialog.win3setup.skip"), null) != SWT.YES)) {
			extraStep();
			return;
		}
		String wasSetup = profile_.hasSetup() ? profile_.getSetupString(): null, wasParams = profile_.getSetupParams();
		boolean started;
		try { // Windows with the setup program, for this start only (the start works on a copy made right away)
			profile_.setSetupFileLocation(winCom_.getPath());
			profile_.setSetupParams(dos);
			started = run(ExecuteUtils.ProfileRunMode.SETUP, steps(kind), () -> {
				if (Win3Extras.installed(kind, winCom_.getParentFile()))
					extrasDone_.add(Win3Extras.title(kind));
				extraStep();
			});
		} finally {
			profile_.setSetupFileLocation(wasSetup);
			profile_.setSetupParams(wasParams);
		}
		if (!started)
			extraStep();
	}
}
