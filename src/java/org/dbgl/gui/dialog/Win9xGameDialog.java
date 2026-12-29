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
import org.dbgl.model.factory.ProfileFactory;
import org.dbgl.model.repository.ProfileRepository;
import org.dbgl.service.FileLocationService;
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
 * alpha 58, Windows 95/98 steps 3 and 4: a game on a Windows that "Set up Windows 95/98" has set up. The game gets a hard
 * disk file of its own in the folder of that Windows, a VHD that only holds the differences to base.vhd (VHDMAKE of
 * DOSBox-X), and a profile that starts Windows from it with the CD of the game as drive D; the game is installed in that
 * Windows by the user. Before the first game the Windows is write-protected and its checksum noted, after the user has
 * confirmed that it is ready: a base that changes afterwards no longer fits the files built on it.
 *
 * Tried by hand before (2026-12-19, DOSBox-X 2026.12.01, Windows 98 SE): Windows starts from such a file without ScanDisk,
 * two games stay apart, the base keeps its checksum, the folder can be moved as a whole.
 */
public class Win9xGameDialog extends SizeControlledButtonDialog<Profile> {

	private final List<DosboxVersion> versions_; // DOSBox-X only
	private final List<File> bases_;
	private final File preselected_;
	private Combo base_, dosbox_;
	private Text title_, cd_;
	private Label state_, found_, baseFile_, gameFile_;
	private final java.util.Map<File, String[]> infos_ = new java.util.HashMap<>();
	private Button start_, cancel_;
	private boolean busy_;
	private Thread running_;
	private Runnable after_;
	private volatile IOException failed_;

	public Win9xGameDialog(Shell parent, List<DosboxVersion> versions, File preselectedBase) {
		super(parent, "win9xgamedialog");
		versions_ = versions.stream().filter(Win9xSetup::isDosboxX).toList();
		bases_ = Win9xSetup.allBases(FileLocationService.getInstance().getDosroot()); // also those in other folders
		preselected_ = preselectedBase;
	}

	@Override
	protected String getDialogTitle() {
		return text_.get("dialog.win9xgame.title");
	}

	@Override
	protected boolean prepare() {
		return !versions_.isEmpty() && !bases_.isEmpty();
	}

	@Override
	protected String helpTopic() {
		return "win9xguide";
	}

	@Override
	protected void onShellCreated() {
		contents_.setLayout(new GridLayout(3, false));
		org.eclipse.swt.custom.StyledText info = org.dbgl.gui.controls.ListText.create(contents_, text_.get("dialog.win9xgame.info"));
		GridData infoData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 3, 1);
		infoData.widthHint = 640;
		info.setLayoutData(infoData);

		new Label(contents_, SWT.NONE).setText(text_.get("dialog.win9xgame.base"));
		base_ = new Combo(contents_, SWT.READ_ONLY);
		File dosroot = FileLocationService.getInstance().getDosroot();
		for (File b: bases_)
			base_.add(FilesUtils.makeRelativeTo(dosroot, b.getParentFile()).getPath());
		int chosen = 0;
		for (int i = 0; i < bases_.size(); i++)
			if (bases_.get(i).equals(preselected_))
				chosen = i;
		base_.select(chosen);
		base_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		new Label(contents_, SWT.NONE);
		found_ = new Label(contents_, SWT.WRAP); // which Windows that is: its name, language and size
		found_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));

		new Label(contents_, SWT.NONE).setText(text_.get("dialog.win3shared.gametitle"));
		title_ = new Text(contents_, SWT.BORDER);
		GridData titleData = new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1);
		titleData.widthHint = 420;
		title_.setLayoutData(titleData);

		new Label(contents_, SWT.NONE).setText(text_.get("dialog.win9xgame.cd"));
		cd_ = new Text(contents_, SWT.BORDER);
		cd_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		// a game comes on CDs (images, into the CD drive) or as files (a folder or a ZIP file, onto its exchange drive)
		org.eclipse.swt.widgets.Composite pick = new org.eclipse.swt.widgets.Composite(contents_, SWT.NONE);
		org.eclipse.swt.layout.GridLayout pickLayout = new org.eclipse.swt.layout.GridLayout(2, false);
		pickLayout.marginWidth = 0;
		pickLayout.marginHeight = 0;
		pick.setLayout(pickLayout);
		Button browse = new Button(pick, SWT.PUSH);
		browse.setText(text_.get("button.browse"));
		Button folder = new Button(pick, SWT.PUSH);
		folder.setText(text_.get("dialog.win9xexchange.folder"));
		folder.addListener(SWT.Selection, e -> {
			String dir = new org.eclipse.swt.widgets.DirectoryDialog(shell_).open();
			if (dir != null)
				cd_.setText(dir);
		});
		browse.addListener(SWT.Selection, e -> {
			// several CDs of a game can be chosen at once; they go into drive D in the order of their names
			org.eclipse.swt.widgets.FileDialog d = new org.eclipse.swt.widgets.FileDialog(shell_, SWT.OPEN | SWT.MULTI);
			d.setFilterExtensions(new String[] {"*.cue;*.iso;*.bin;*.toast;*.cdr;*.mds;*.ccd;*.zip;*.CUE;*.ISO;*.BIN;*.TOAST;*.CDR;*.MDS;*.CCD;*.ZIP", "*"});
			List<File> were = Win9xSetup.cdsOf(cd_.getText());
			if (!were.isEmpty())
				d.setFilterPath(were.get(0).isFile() ? were.get(0).getParent(): were.get(0).getPath());
			if (d.open() != null) { // the .cue next to an .iso: only it tells the audio tracks of the CD
				java.util.LinkedHashSet<String> cds = new java.util.LinkedHashSet<>();
				String[] names = d.getFileNames().clone();
				java.util.Arrays.sort(names, String.CASE_INSENSITIVE_ORDER);
				for (String name: names)
					cds.add(Win9xSetup.cdOf(new File(d.getFilterPath(), name)).getPath());
				cd_.setText(String.join(Win9xSetup.CD_SEPARATOR + " ", cds));
			}
		});

		new Label(contents_, SWT.NONE).setText(text_.get("dialog.win3shared.dosbox"));
		dosbox_ = new Combo(contents_, SWT.READ_ONLY);
		dosbox_.setItems(versions_.stream().map(DosboxVersion::getTitle).toArray(String[]::new));
		int def = versions_.size() - 1;
		for (int i = 0; i < versions_.size(); i++)
			if (versions_.get(i).isDefault())
				def = i;
		dosbox_.select(def);
		dosbox_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));

		// the two files, their paths one below the other
		org.eclipse.swt.widgets.Composite files = new org.eclipse.swt.widgets.Composite(contents_, SWT.NONE);
		GridLayout filesLayout = new GridLayout(2, false);
		filesLayout.marginWidth = 0;
		filesLayout.marginHeight = 0;
		files.setLayout(filesLayout);
		GridData filesData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 3, 1);
		filesData.verticalIndent = 8;
		files.setLayoutData(filesData);
		new Label(files, SWT.NONE).setText(text_.get("dialog.win9xgame.basefile", new Object[] {StringUtils.EMPTY}).strip());
		baseFile_ = new Label(files, SWT.NONE);
		baseFile_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		new Label(files, SWT.NONE).setText(text_.get("dialog.win9xgame.target", new Object[] {StringUtils.EMPTY}).strip());
		gameFile_ = new Label(files, SWT.NONE);
		gameFile_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		state_ = new Label(contents_, SWT.WRAP);
		GridData stateData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 3, 1);
		stateData.widthHint = 640;
		state_.setLayoutData(stateData);

		start_ = Button_.on(okCancelButtons_).text().key("button.ok").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				create();
			}
		}).ctrl();
		cancel_ = Button_.on(okCancelButtons_).text().key("button.cancel").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				shell_.close();
			}
		}).ctrl();
		setLayoutDataButtons(start_, cancel_);
		shell_.addListener(SWT.Close, e -> {
			if ((running_ != null) && running_.isAlive())
				e.doit = false;
		});
		title_.addModifyListener(e -> update());
		cd_.addModifyListener(e -> update());
		base_.addListener(SWT.Selection, e -> update());
		update();
		DarkTheme.apply(shell_);
	}

	private File base() {
		return bases_.get(Math.max(0, base_.getSelectionIndex()));
	}

	private void say(String state) {
		state_.setText(state);
		contents_.layout(true, true);
		shell_.layout(true, true);
	}

	/** name and language of a Windows: as noted when it was set up, else from the profile that starts it */
	private String[] info(File base) {
		return infos_.computeIfAbsent(base, b -> {
			String[] noted = Win9xSetup.info(b);
			if (!noted[0].isEmpty())
				return noted;
			try { // a Windows set up before DBGL noted it (or by hand): the title and language of its profile
				for (Profile p: new ProfileRepository().list("", "", versions_))
					if (b.equals(Win9xSetup.baseOf(p)))
						return new String[] {StringUtils.defaultString(p.getTitle()), StringUtils.defaultString(p.getLanguagesText())};
			} catch (java.sql.SQLException | RuntimeException e) {
				// not known
			}
			return noted;
		});
	}

	static String language(String code) {
		if (StringUtils.isBlank(code) || !code.matches("[A-Za-z]{2,3}([_-][A-Za-z]{2})?"))
			return StringUtils.defaultString(code).strip();
		java.util.Locale ui = java.util.Locale.of(StringUtils.defaultIfBlank(org.dbgl.service.SettingsService.getInstance().getValue("locale", "language"), "en"));
		return java.util.Locale.forLanguageTag(code.replace('_', '-')).getDisplayName(ui);
	}

	private void update() {
		if (busy_)
			return;
		File base = base();
		String[] info = info(base);
		found_.setText(java.util.stream.Stream.of(info[0], language(info[1]), org.dbgl.util.DiskUsage.format(base.length(), org.dbgl.util.DiskUsage.uiLocale())).filter(StringUtils::isNotBlank)
				.collect(java.util.stream.Collectors.joining(", ")));
		String title = title_.getText().strip();
		List<File> all = Win9xSetup.cdsOf(cd_.getText()), cds = all.stream().filter(f -> !Win9xSetup.isFiles(f)).toList();
		List<String> missing = new java.util.ArrayList<>();
		for (File cd: cds)
			missing.addAll(Win9xSetup.missingCdFiles(cd));
		start_.setEnabled(!title.isEmpty() && all.stream().allMatch(File::exists) && cds.stream().allMatch(File::isFile) && (all.size() - cds.size() <= 1) && missing.isEmpty());
		baseFile_.setText(base.getPath().replace("&", "&&"));
		gameFile_.setText(title.isEmpty() ? StringUtils.EMPTY: Win9xSetup.freeGame(base.getParentFile(), title).getPath().replace("&", "&&"));
		say(missing.isEmpty() ? StringUtils.EMPTY: text_.get("dialog.win9xgame.cdmissing", new Object[] {String.join(", ", missing)}));
	}

	private void lock(boolean locked) {
		busy_ = locked;
		for (org.eclipse.swt.widgets.Control c: contents_.getChildren())
			if (!(c instanceof Label) && !(c instanceof org.eclipse.swt.custom.StyledText) && (c.getClass() != org.eclipse.swt.widgets.Composite.class))
				c.setEnabled(!locked);
		start_.setEnabled(!locked);
		cancel_.setEnabled(!locked);
	}

	/** in a thread of its own, the window waiting for it */
	private void inBackground(String name, String state, IoJob job, Runnable then) {
		lock(true);
		say(state);
		failed_ = null;
		Thread t = new Thread(() -> {
			try {
				job.run();
			} catch (IOException e) {
				failed_ = e;
			} catch (RuntimeException e) { // alpha 59: went on as if it had worked
				failed_ = new IOException(e);
			}
		}, name);
		t.setDaemon(true);
		running_ = t;
		after_ = then;
		t.start();
		watch();
	}

	@FunctionalInterface
	private interface IoJob {
		void run() throws IOException;
	}

	private void watch() {
		shell_.getDisplay().timerExec(300, () -> {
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

	private boolean failed() {
		if (failed_ == null)
			return false;
		Mess_.on(shell_).exception(failed_).warning();
		lock(false);
		update();
		return true;
	}

	/** the Windows write-protected if it is not yet (asked), then the file of the game, then its profile, and Windows starts */
	private void create() {
		File base = base();
		if (Win9xSetup.isFrozen(base)) {
			makeFile(base);
			return;
		}
		if (Win9xFreeze.notRunning(shell_, versions_) && Win9xFreeze.freeze(shell_, base))
			makeFile(base);
	}

	private void makeFile(File base) {
		File folder = base.getParentFile(), file = Win9xSetup.freeGame(folder, title_.getText().strip()), conf = new File(folder, Win9xSetup.GAME_CONF);
		DosboxVersion dv = versions_.get(Math.max(0, dosbox_.getSelectionIndex()));
		try {
			java.nio.file.Files.write(conf.toPath(), (String.join(SystemUtils.EOLN, Win9xSetup.gameConf(file.getName())) + SystemUtils.EOLN).getBytes(java.nio.charset.StandardCharsets.UTF_8));
		} catch (IOException e) {
			Mess_.on(shell_).exception(e).warning();
			lock(false);
			update();
			return;
		}
		// with it its exchange drive: from the start the second hard disk (D), so that the CD drive is E for good - empty, or
		// with the game on it if it comes as a folder or a ZIP file
		File files = Win9xSetup.cdsOf(cd_.getText()).stream().filter(Win9xSetup::isFiles).findFirst().orElse(null);
		File exchange = org.dbgl.util.Win9xExchange.of(file);
		String tooMuch = text_.get("dialog.win9xexchange.toomuch");
		inBackground("VHDMAKE of DOSBox-X", text_.get("dialog.win9xgame.creating"), () -> {
			ExecuteUtils.runDosboxWithConf(dv, conf, folder);
			try {
				if (files == null)
					org.dbgl.util.Win9xExchange.createEmpty(exchange);
				else if (files.isDirectory())
					org.dbgl.util.Win9xExchange.create(files, exchange);
				else
					org.dbgl.util.Win9xExchange.createFromZip(files, exchange);
			} catch (IOException e) {
				throw org.dbgl.util.Win9xExchange.isRootFull(e) ? new IOException(text_.get("dialog.win9xexchange.rootfull"))
						: org.dbgl.util.Win9xExchange.isTooMuch(e) ? new IOException(tooMuch): e;
			}
		}, () -> {
			conf.delete();
			if (failed()) {
				file.delete();
				exchange.delete();
				return;
			}
			if (!Win9xSetup.isDiffVhd(file)) {
				Mess_.on(shell_).key("dialog.win9xgame.nodiff", new Object[] {file.getPath()}).warning();
				file.delete();
				exchange.delete();
				lock(false);
				update();
				return;
			}
			try {
				org.dbgl.util.Win9xStart.noteWindows(file, base); // alpha 59: which Windows it fits
			} catch (IOException e) {
				// told by the times then
			}
			profile(file, dv);
		});
	}

	private void profile(File file, DosboxVersion dv) {
		try {
			dv.resetAndLoadConfiguration();
			Profile p = ProfileFactory.create(dv, (Template)null);
			p.setTitle(title_.getText().strip());
			List<String> cd = Win9xSetup.cdsOf(cd_.getText()).stream().filter(f -> !Win9xSetup.isFiles(f)).map(File::getAbsolutePath).toList(); // also for paths typed in
			p.getConfiguration().getAutoexec().load(Win9xSetup.profileLines(FilesUtils.makeRelativeTo(FileLocationService.getInstance().getDosroot(), file).getPath(), cd), null, null);
			// the floppy disk DBGL tells this Windows with which program to start: in drive A, written anew at each start
			org.dbgl.util.Win9xStart.writeFloppy(file, null, Win9xSetup.info(base())[1], org.dbgl.util.Win9xStart.texts(Win9xSetup.info(base())[1]));
			p.getConfiguration().getAutoexec().addMount(
				org.dbgl.util.Win9xStart.mountLine(FilesUtils.makeRelativeTo(FileLocationService.getInstance().getDosroot(), org.dbgl.util.Win9xStart.floppyOf(file)).getPath()));
			Win9xSetup.applyGameSettings(p, System.getProperty("os.arch"));
			result_ = new ProfileRepository().add(p);
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning();
			file.delete();
			org.dbgl.util.Win9xStart.floppyOf(file).delete();
			org.dbgl.util.Win9xExchange.of(file).delete();
			lock(false);
			update();
			return;
		}
		// what to do there depends on how the game comes (alpha 59: the CD drive is always there, empty without a CD)
		List<File> sources = Win9xSetup.cdsOf(cd_.getText());
		boolean fromFiles = sources.stream().anyMatch(Win9xSetup::isFiles), fromCd = sources.stream().anyMatch(f -> !Win9xSetup.isFiles(f));
		String drives = text_.get("dialog.win9xgame.drives");
		String starting = text_.get("dialog.win9xgame.starting", new Object[] {result_.getTitle(), text_.get("dialog.win9xstart.floppypath"),
				text_.get(fromFiles ? "dialog.win9xgame.fromfiles": fromCd ? "dialog.win9xgame.fromcd": "dialog.win9xgame.fromnothing")});
		// DBGLSET was run in the Windows the game is built on: not to be done again here (the point about it goes)
		String[] points = starting.split("\n- ");
		if ((points.length == 4) && org.dbgl.util.Win9xStart.isSetUp(bases_.get(Math.max(0, base_.getSelectionIndex()))))
			starting = points[0] + "\n- " + points[1] + "\n- " + points[3];
		Mess_.on(shell_).txt(starting + "\n\n" + drives).display();
		try { // Windows from the new file, to install the game in it
			ExecuteUtils.doRunProfile(ExecuteUtils.ProfileRunMode.NORMAL, result_, false, shell_.getDisplay());
		} catch (IOException | RuntimeException e) {
			Mess_.on(shell_).exception(e).warning();
		}
		shell_.close();
	}
}
