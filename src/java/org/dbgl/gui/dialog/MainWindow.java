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
package org.dbgl.gui.dialog;

import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.xml.xpath.XPathExpressionException;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.dbgl.connect.Messaging;
import org.dbgl.constants.Constants;
import org.dbgl.gui.abstractdialog.SizeControlledDialog;
import org.dbgl.gui.controls.Button_;
import org.dbgl.gui.controls.CTabFolder_;
import org.dbgl.gui.controls.Composite_;
import org.dbgl.gui.controls.DarkTheme;
import org.dbgl.gui.controls.MenuItem_;
import org.dbgl.gui.controls.Mess_;
import org.dbgl.gui.controls.ProfilesList;
import org.dbgl.gui.controls.ProfilesList.ProfilesListItem;
import org.dbgl.gui.controls.ProfilesList.ProfilesListType;
import org.dbgl.gui.controls.Table_;
import org.dbgl.gui.controls.Text_;
import org.dbgl.gui.dialog.wizard.AddGameWizardDialog;
import org.dbgl.gui.dialog.wizard.DFendImportDialog;
import org.dbgl.gui.dialog.wizard.ExportDialog;
import org.dbgl.gui.dialog.wizard.ImportDialog;
import org.dbgl.gui.dialog.wizard.ImportDirDialog;
import org.dbgl.gui.dialog.wizard.MigrateDialog;
import org.dbgl.gui.interfaces.ReOrderable;
import org.dbgl.gui.thread.DelayedAction;
import org.dbgl.model.OrderingVector;
import org.dbgl.model.SearchResult;
import org.dbgl.model.SearchResult.ResultType;
import org.dbgl.model.ThumbInfo;
import org.dbgl.model.ViewType;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.aggregate.Template;
import org.dbgl.model.entity.Filter;
import org.dbgl.model.factory.DosboxVersionFactory;
import org.dbgl.model.repository.BaseRepository;
import org.dbgl.model.repository.DosboxVersionRepository;
import org.dbgl.model.repository.FilterRepository;
import org.dbgl.model.repository.ProfileRepository;
import org.dbgl.model.repository.TemplateRepository;
import org.dbgl.model.repository.TitledEntityRepository;
import org.dbgl.service.DatabaseService;
import org.dbgl.service.FileLocationService;
import org.dbgl.service.ImageService;
import org.dbgl.service.ImportExportTemplatesService;
import org.dbgl.service.BackupService;
import org.dbgl.service.SettingsService;
import org.dbgl.util.DosboxVersionDetector;
import org.dbgl.util.ExecuteUtils;
import org.dbgl.util.ExecuteUtils.ProfileRunMode;
import org.dbgl.util.DosboxUpdateChecker;
import org.dbgl.util.FilesUtils;
import org.dbgl.util.SystemUtils;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.custom.CTabFolder2Adapter;
import org.eclipse.swt.custom.CTabFolderEvent;
import org.eclipse.swt.custom.CTabItem;
import org.eclipse.swt.custom.SashForm;
import org.eclipse.swt.custom.ScrolledComposite;
import org.eclipse.swt.dnd.DND;
import org.eclipse.swt.dnd.DropTarget;
import org.eclipse.swt.dnd.DropTargetAdapter;
import org.eclipse.swt.dnd.DropTargetEvent;
import org.eclipse.swt.dnd.FileTransfer;
import org.eclipse.swt.events.ControlAdapter;
import org.eclipse.swt.events.ControlEvent;
import org.eclipse.swt.events.KeyAdapter;
import org.eclipse.swt.events.KeyEvent;
import org.eclipse.swt.events.MenuAdapter;
import org.eclipse.swt.events.MenuEvent;
import org.eclipse.swt.events.MouseAdapter;
import org.eclipse.swt.events.MouseEvent;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.events.SelectionListener;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.layout.RowData;
import org.eclipse.swt.layout.RowLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.DirectoryDialog;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.Link;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Menu;
import org.eclipse.swt.widgets.MessageBox;
import org.eclipse.swt.widgets.ProgressBar;
import org.eclipse.swt.widgets.MenuItem;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.Text;
import org.eclipse.swt.widgets.ToolBar;
import org.eclipse.swt.widgets.ToolItem;
import org.xml.sax.SAXException;


public class MainWindow extends SizeControlledDialog<Boolean> implements ReOrderable {

	private static final String[] ICOS_DBGL = {"ico/016.png", "ico/024.png", "ico/032.png", "ico/048.png", "ico/064.png", "ico/128.png", "ico/256.png"};
	private static DelayedAction delayedAction_;

	private String filterClause_;
	private OrderingVector orderingVector_;

	private List<Profile> profilesList_;
	private List<DosboxVersion> dbversionsList_;
	private List<Template> templatesList_;
	private List<Filter> filtersList_;

	private Messaging mess_;

	private String[] columnNames_;
	private int[] columnIds_;

	private ToolItem setupToolItem_, viewSelector_;
	private CTabFolder filterFolder_;
	private ProfilesList profileTable_;
	private Text notesField_;
	private Label playInfo_; // play time, sessions and the last one, below the notes
	private Link[] link_;
	private SashForm sashInfoForm_;
	private ScrolledComposite scrolledCompositeForThumbs_;
	private Composite thumbsComposite_;
	private int thumbHeight_;
	private File currentThumbFile_ = null;
	private Menu thumbMenu_;
	private Composite rightThumbs_; // alpha 52: the screenshots at the right, above the description (setting)
	private File[] shownThumbs_ = new File[0];
	private int rightThumbsWidth_ = -1;
	private Table dbversionTable_, templateTable_;
	private org.eclipse.swt.widgets.ToolItem dbRemoveTool_; // alpha 52: not for ScummVM
	private MenuItem dbRemoveMenu_, dbRemoveFolderMenu_;

	public MainWindow() {
		super(mainShell(), SWT.PRIMARY_MODAL, StringUtils.EMPTY);
		result_ = false;
	}

	/**
	 * alpha 48: the theme before the main window itself is made: its title bar takes the dark colour only when it is set
	 * before (it stayed light while the dialogs had a dark one)
	 */
	private static Shell mainShell() {
		if (SystemUtils.IS_WINDOWS) {
			Display.getDefault();
			setTheme(DarkTheme.forced());
			if (DarkTheme.forced())
				logWindowsDarkMode();
		}
		return new Shell();
	}

	/**
	 * alpha 48: whether SWT could switch Windows itself to dark (scroll bars, trees, menus): it uses functions of Windows that are not
	 * documented and checks them first; if they changed in a newer Windows, menus and scroll bars stay light. Into the log, for
	 * finding out why
	 */
	private static void logWindowsDarkMode() {
		try {
			Class<?> os = Class.forName("org.eclipse.swt.internal.win32.OS");
			Object available = os.getMethod("IsDarkModeAvailable").invoke(null);
			java.lang.reflect.Field f = Display.class.getDeclaredField("useDarkModeExplorerTheme");
			f.setAccessible(true);
			System.out.println("Dark mode of Windows: available " + available + ", in use " + f.get(Display.getDefault()) + ", Windows "
					+ System.getProperty("os.version") + ", SWT " + SWT.getVersion());
		} catch (ReflectiveOperationException | RuntimeException e) {
			System.out.println("Dark mode of Windows: unknown (" + e + ")");
		}
	}

	private static volatile boolean processRestart_;

	/** alpha 48: when DBGL ends, it starts again as a new program (e.g. for the menus of Windows in another mode) */
	public static void requestProcessRestart() {
		processRestart_ = true;
	}

	public static boolean isProcessRestartRequested() {
		return processRestart_;
	}

	public static final void setTheme(boolean isDarkTheme) {
		Display display = Display.getCurrent();
		display.setData("org.eclipse.swt.internal.win32.useDarkModeExplorerTheme", isDarkTheme);
		// alpha 48: a dark title bar also when Windows itself is in dark mode (the rest of DBGL keeps its theme)
		display.setData("org.eclipse.swt.internal.win32.useShellTitleColoring", isDarkTheme || Display.isSystemDarkTheme());
		boolean hc = DarkTheme.HIGH_CONTRAST; // alpha 48: black menu bar, white text
		display.setData("org.eclipse.swt.internal.win32.menuBarForegroundColor", isDarkTheme ? (hc ? new Color(display, 0xFF, 0xFF, 0xFF): new Color(display, 0xD0, 0xD0, 0xD0)): null);
		display.setData("org.eclipse.swt.internal.win32.menuBarBackgroundColor", isDarkTheme ? (hc ? new Color(display, 0, 0, 0): new Color(display, 0x30, 0x30, 0x30)): null);
		display.setData("org.eclipse.swt.internal.win32.menuBarBorderColor", isDarkTheme ? (hc ? new Color(display, 0xFF, 0xFF, 0xFF): new Color(display, 0x50, 0x50, 0x50)): null);
		display.setData("org.eclipse.swt.internal.win32.Canvas.use_WS_BORDER", isDarkTheme);
		display.setData("org.eclipse.swt.internal.win32.List.use_WS_BORDER", isDarkTheme);
		display.setData("org.eclipse.swt.internal.win32.Table.use_WS_BORDER", isDarkTheme);
		display.setData("org.eclipse.swt.internal.win32.Text.use_WS_BORDER", isDarkTheme);
		display.setData("org.eclipse.swt.internal.win32.Tree.use_WS_BORDER", isDarkTheme);
		display.setData("org.eclipse.swt.internal.win32.Table.headerLineColor", isDarkTheme ? new Color(display, 0x50, 0x50, 0x50): null);
		display.setData("org.eclipse.swt.internal.win32.Label.disabledForegroundColor", isDarkTheme ? new Color(display, 0x80, 0x80, 0x80): null);
		display.setData("org.eclipse.swt.internal.win32.Combo.useDarkTheme", isDarkTheme);
		display.setData("org.eclipse.swt.internal.win32.ProgressBar.useColors", isDarkTheme);
	}

	@Override
	protected String getDialogTitle() {
		// e.g. "DOSBox Game Launcher - Extended Edition v0.101 alpha 42"
		return Constants.PROGRAM_NAME_FULL + " - " + Constants.EDITION_NAME + " v" + org.dbgl.util.EditionUpdateChecker.readable(Constants.PROGRAM_VERSION);
	}

	@Override
	protected boolean prepare() {
		if (!super.prepare())
			return false;

		try {
			dbversionsList_ = scummvmLast(new DosboxVersionRepository().listAll());

			ProfileRepository profileRepo = new ProfileRepository();

			List<Profile> invalidProfiles = profileRepo.listInvalidProfiles(dbversionsList_);
			if (!invalidProfiles.isEmpty()) {
				String titles = invalidProfiles.stream().map(Profile::getTitle).collect(Collectors.joining(", "));
				if (Mess_.on(new Shell()).key("dialog.main.confirm.removeinvalidprofiles", new Object[] {invalidProfiles.size(), titles}).confirm()) {
					for (Profile prof: invalidProfiles)
						profileRepo.remove(prof, false, false, false);
				}
			}

			templatesList_ = new TemplateRepository().listAll(dbversionsList_);

			orderingVector_ = new OrderingVector(settings_.getIntValues("gui", "sortcolumn"), settings_.getBooleanValues("gui", "sortascending"));

			filtersList_ = allFilters(new FilterRepository().listAll());
			int filterIdx = Math.min(settings_.getIntValue("gui", "filtertab"), filtersList_.size() - 1);
			filterClause_ = filtersList_.get(filterIdx).getFilter();

			ExecuteUtils.takeOverPlayTimes(); // alpha 59: of games started from outside meanwhile
			profilesList_ = listProfiles();
		} catch (Exception e) {
			Mess_.on(new Shell()).exception(e).warning();
			return false;
		}

		if (settings_.getBooleanValue("communication", "port_enabled")) {
			mess_ = new Messaging(settings_.getIntValue("communication", "port"), this, text_);
			mess_.start();
		}

		// alpha 53: a new installation opens the main window maximized (later, as it was left)
		// alpha 57 (asked by a tester with a 32:9 screen): not on a very wide screen, and with a size for the window when it is
		// no longer maximized that fits the screen (it was 904 x 475 everywhere)
		if (DatabaseService.getInstance().isInitializedNewDatabase()) {
			int[] first = firstWindowSize(display_.getPrimaryMonitor().getClientArea().width, display_.getPrimaryMonitor().getClientArea().height);
			settings_.setIntValue("gui", "width", first[0]);
			settings_.setIntValue("gui", "height", first[1]);
			settings_.setBooleanValue("gui", "maximized", first[2] == 1);
		}
		return true;
	}

	@Override
	protected void onShellCreated() {
		createAppMenuBar();

		shell_.setLayout(new FillLayout());
		shell_.setImages(ImageService.getResourceImages(display_, ICOS_DBGL));

		CTabFolder tabFolder = CTabFolder_.on(shell_).ctrl();
		createProfilesTab(tabFolder);
		createDosboxVersionsTab(tabFolder);
		createTemplatesTab(tabFolder);

		shell_.addListener(SWT.Activate, e -> {
			if (tabFolder.getSelectionIndex() == 0) {
				profileTable_.setFocus();
				displayProfileInformation(true);
			}
			lookForNoImages(false); // alpha 50: pictures may have come or gone
		});
		display_.asyncExec(() -> {
			if (!shell_.isDisposed())
				lookForNoImages(true);
		});

		// init values
		showProfileRows(); // alpha 50: a table fills its rows when they come into view
		dbversionsList_.stream().filter(this::versionShown).forEach(this::addDosboxVersionToTable);
		showUseOfVersions();
		templatesList_.forEach(this::addTemplateToTable);

		if (DatabaseService.getInstance().isInitializedNewDatabase()) {
			doLocateDosbox(false);
			if (!dbversionsList_.isEmpty())
				doImportDefaultTemplates(false);
		}
	}

	@Override
	protected void onShellOpened() {
		super.onShellOpened();

		profileTable_.setFocus();
		int selected = settings_.getIntValue("gui", "selectedprofile");
		// alpha 56: the profile chosen last, found by its ID (its row may be another one now), and scrolled into view. Alpha 58:
		// always, no longer a setting: a profile marked out of sight is of no use. Not known by its ID (settings of an earlier
		// version): its row as before, scrolled into view as well
		int jumpTo = -1;
		int lastId = settings_.getIntValue("gui", "selectedprofileid");
		for (int i = 0; (i < profilesList_.size()) && (jumpTo < 0); i++)
			if (profilesList_.get(i).getId() == lastId)
				jumpTo = i;
		if ((jumpTo < 0) && (selected >= 0) && (selected < profilesList_.size()))
			jumpTo = selected;
		if (jumpTo >= 0) {
			profileTable_.setSelection(jumpTo);
			profileTable_.showSelection();
			display_.asyncExec(() -> { // once the list has its size
				if (!shell_.isDisposed())
					profileTable_.showSelection();
			});
		} else if (selected >= 0)
			profileTable_.setSelection(selected);
		displayProfileInformation(false);

		if (settings_.getBooleanValue("dosbox", "checkversionsatstartup"))
			checkDosboxVersionsInBackground();
		if (settings_.getBooleanValue("dosbox", "checkforupdates"))
			checkForDosboxUpdatesInBackground();
		checkForEditionUpdateInBackground(); // has its own setting
		display_.asyncExec(this::syncScummvmVersions);
		checkAllProfilesInBackground();
		// alpha 53: a profile whose result was forgotten (DOSBox ended, repaired, settings) gets its sign and tooltip anew at once
		org.dbgl.util.ProfileWarnings.setOnForget(id -> {
			if (!display_.isDisposed())
				display_.asyncExec(() -> {
					if (!shell_.isDisposed() && markersOn())
						scheduleProfileWarnings();
				});
		});

		// alpha 56: the first start of a new version (not of a new installation): what is new, and the notices of this start in one window
		if (whatsNewDue())
			startNotices_ = new ArrayList<>();
		startStepsLeft_ = 3; // alpha 56: the two moves and the notices below; "What is new" after all three (a move can take a while)
		display_.asyncExec(() -> {
			try {
				moveSavegames(); // alpha 52: before the automatic backup, so that it has them at their new place
			} finally {
				startStepDone();
			}
		});
		display_.asyncExec(() -> {
			try {
				moveSavestates(true); // alpha 56: the same for the save states of DOSBox-X
			} finally {
				startStepDone();
			}
		});
		display_.asyncExec(this::welcomeIfDue); // alpha 53
		org.dbgl.util.WindowsSetupEntry.refreshInBackground(); // alpha 57: the version under "Apps" after an update with one click
		// alpha 54 (TEST21): one after the other in one go: as two, the question about DOSBox SVN was open while the notice about the
		// backup came, and on a Mac (both as sheets of the main window) the notice was never shown
		display_.asyncExec(() -> {
			tellSettingsPlace(); // alpha 55 (test 45): in this row too, not as windows of their own on top of the others
			tellVersionBackup();
			startStepDone(); // alpha 56: "What is new", with what was told above and while moving, once the moves are done too
			offerSvnMacIfDue();
			tellPendingWin3Install();
			tellDifferingPluginTexts();
		});
		display_.asyncExec(this::autoBackupIfDue);
		display_.asyncExec(this::cleanUpAfterEditionUpdate);
		display_.timerExec(PREPARE_PAGES_AFTER_MILLIS, this::prepareEditorPages); // alpha 55
		applyScreenshotRule(); // alpha 49: shown or hidden as the settings say for this view
		if (diskSpaceWanted())
			scheduleDiskUsage(listed_); // alpha 49: the sizes of the game folders not known yet
		createTvHint(); // alpha 48: once there are profiles
		createToolbarResetHint(); // alpha 49: once, if the order of the toolbar was reset
		createUpdateHint(); // alpha 49: once: the automatic update check can be turned on
		display_.asyncExec(this::offerOldFilesCleanup); // alpha 49: when the window is there
		// if the window ever stops answering: what DBGL was doing, written to freeze-<date>.txt for a report
		// (alpha 49: into the folder "logs", with the logs of DOSBox, not among the data of DBGL)
		org.dbgl.util.FreezeWatch.start(display_, org.dbgl.util.DosboxLog.logsDir());
		// alpha 48: an error in one listener must not end the whole user interface (SWT would throw it out of the event loop,
		// the window then stood still while DBGL kept running): written to the log, DBGL goes on
		display_.setRuntimeExceptionHandler(e -> {
			System.err.println("DBGL: " + e);
			e.printStackTrace();
		});
		// alpha 48: Windows, dark mode: the menu bar shows where the mouse is
		if (DarkTheme.forced() && SystemUtils.IS_WINDOWS && settings_.getBooleanValue("gui", "darkownframes"))
			org.dbgl.gui.controls.MenuBarHover.install(shell_);

		// messages of DOSBox about a setting open the profile dialog at that setting
		org.dbgl.gui.DosboxStatusWindow.setSettingLinkHandler((profileId, setting) -> display_.asyncExec(() -> doEditProfileSetting(profileId, setting)));
		org.dbgl.gui.DosboxStatusWindow.setWhyHandler(profileId -> display_.asyncExec(() -> doStartProblem(profileId))); // alpha 60

		// the play time is added when DOSBox ends; show it
		ExecuteUtils.setPlayTimeListener(id -> {
			if (!shell_.isDisposed() && profilesList_.stream().anyMatch(p -> p.getId() == id)) {
				updateProfilesList(getSelectedProfileIds());
				displayProfileInformation(false);
				offerNextPart(id); // alpha 52
			}
		});
	}

	/**
	 * alpha 52: after a game of a series, its next part if that was never started: select it, start it, or not (and on request
	 * never again); not in the TV mode, and not when it is switched off (settings, profile overview)
	 */
	private void offerNextPart(int playedId) {
		if (org.dbgl.gui.tv.TvMode.isShown() || !settings_.getBooleanValue("gui", "offernextpart"))
			return;
		Profile played = profilesList_.stream().filter(p -> p.getId() == playedId).findFirst().orElse(null);
		Profile next = org.dbgl.util.SeriesSuggester.nextPart(profilesList_, played);
		if ((next == null) || !org.dbgl.util.SeriesSuggester.neverPlayed(next))
			return;
		boolean[] never = {false};
		int answer = org.dbgl.gui.controls.Choice.ask(shell_, text_.get("dialog.main.nextpart.title"),
			text_.get("dialog.main.nextpart", new Object[] {played.getTitle(), next.getTitle(), played.getSeries().trim(), next.getSeriesPart()}), SWT.ICON_QUESTION,
			text_.get("dialog.main.nextpart.never"), never, text_.get("dialog.main.nextpart.start"), text_.get("dialog.main.nextpart.select"), text_.get("dialog.main.nextpart.no"));
		if (never[0])
			settings_.setBooleanValue("gui", "offernextpart", false);
		if ((answer != 0) && (answer != 1))
			return;
		int index = profilesList_.indexOf(next);
		if (index < 0)
			return;
		profileTable_.setSelection(index);
		displayProfileInformation(false);
		if (answer == 0)
			doRunProfile(ProfileRunMode.NORMAL, false);
	}

	/**
	 * alpha 52: the backups of saved games from next to the screenshots into their own folder (savegames): copied and checked,
	 * the earlier ones stay; before the first time all of them in a locked ZIP file in the folder of the backups
	 */
	private void moveSavegames() {
		if (shell_.isDisposed() || (profilesList_ == null))
			return;
		List<Profile> todo = profilesList_.stream().filter(org.dbgl.util.SavegameBackup::needsMove).toList();
		if (todo.isEmpty())
			return;
		try {
			org.dbgl.gui.controls.BusyTask.runToEnd(shell_, text_.get("dialog.savegames.moving"), () -> {
				org.dbgl.util.SavegameBackup.packEarlierPlaces(profilesList_, BackupService.backupDir());
				int failed = 0;
				for (Profile p: todo)
					failed += org.dbgl.util.SavegameBackup.moveToNewPlace(p).failed();
				if (failed > 0)
					System.err.println("Backups of saved games not moved: " + failed + " (they stay at the earlier place and are shown from there)");
				return null;
			});
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning(); // nothing is lost: the earlier place is not touched
		}
	}

	/**
	 * alpha 56: the save states of DOSBox-X from the folders of the screenshots into savestates\<number> (see Savestates): not
	 * while a DOSBox runs; before the first time all of them in a locked ZIP file in the folder of the backups. What could not
	 * move stays where it is and is told once (as long as it is the same); Steam entries of DBGL with the earlier folder are
	 * fitted (or told while Steam runs).
	 *
	 * @param atStart at the start of DBGL (else after bringing back a USB stick or importing: nothing told but problems)
	 */
	void moveSavestates(boolean atStart) {
		if (shell_.isDisposed() || (dbversionsList_ == null))
			return;
		List<Profile> all;
		try {
			all = new ProfileRepository().list(StringUtils.EMPTY, null, dbversionsList_);
		} catch (SQLException e) {
			return; // next time
		}
		org.dbgl.util.Savestates.ToMove todo = org.dbgl.util.Savestates.toMove(all);
		if (!todo.profiles().isEmpty()) {
			if (ExecuteUtils.anyDosboxRunning(dbversionsList_.stream().map(DosboxVersion::getCanonicalExecutable).toList())) {
				System.out.println("Save states not moved: a DOSBox is running (they stay where they are until the next start)");
				return;
			}
			boolean first = !org.dbgl.util.Savestates.packedBefore();
			File backups = BackupService.backupDir();
			// alpha 56: the first time asked before (an update with one click comes from the version before, which cannot warn):
			// whoever wants to back them up first chooses "Later"; until then DOSBox-X keeps using the earlier place
			if (first) {
				File captures = FileLocationService.getInstance().getCapturesDir();
				while (true) {
					int answer = org.dbgl.gui.controls.Choice.ask(shell_, text_.get("dialog.savestates.ask.title"), text_.get("dialog.savestates.ask",
						new Object[] {todo.profiles().size(), org.dbgl.util.DiskUsage.format(todo.size(), uiLocale()), captures.getPath()}), SWT.ICON_WARNING,
						text_.get("dialog.savestates.ask.now"), text_.get("dialog.savestates.ask.open"), text_.get("dialog.savestates.ask.later"));
					if (answer == 1) {
						SystemUtils.openDirForViewing(captures, shell_);
						continue;
					}
					if (answer != 0)
						return; // later (also closed): asked again at the next start
					break;
				}
			}
			if (first && !org.dbgl.util.Savestates.roomToPack(backups, todo.size())) {
				if (!Mess_.on(shell_).key("dialog.savestates.nospace", new Object[] {org.dbgl.util.DiskUsage.format(todo.size(), uiLocale()), backups.getPath()}).confirm())
					return; // later: they stay at the earlier place, DOSBox-X uses them there
				try {
					org.dbgl.util.Savestates.markPacked("not packed: no room in " + backups.getPath());
				} catch (IOException e) {
					return;
				}
			}
			File[] pack = {null};
			int[] moved = {0};
			List<File> conflicts = new ArrayList<>(), failed = new ArrayList<>();
			try {
				org.dbgl.gui.controls.BusyTask.runToEnd(shell_, text_.get("dialog.savestates.moving"), () -> {
					if (first)
						pack[0] = org.dbgl.util.Savestates.packEarlierPlaces(todo.profiles(), backups); // fails: nothing moves
					for (Profile p: todo.profiles()) {
						org.dbgl.util.Savestates.Moved m = org.dbgl.util.Savestates.moveToNewPlace(p);
						moved[0] += m.moved() + m.same();
						conflicts.addAll(m.conflicts());
						failed.addAll(m.failed());
					}
					return null;
				});
			} catch (Exception e) {
				Mess_.on(shell_).exception(e).warning(); // nothing is lost: what did not move is at the earlier place
				return;
			}
			if (first && (moved[0] > 0))
				notice(text_.get(pack[0] != null ? "dialog.savestates.moved": "dialog.savestates.movednopack",
					new Object[] {org.dbgl.util.Savestates.root().getPath(), moved[0], todo.profiles().size(), pack[0] != null ? pack[0].getPath(): ""}));
			String problems = conflicts.size() + "/" + failed.size() + "/" + (conflicts.hashCode() ^ failed.hashCode());
			if ((!conflicts.isEmpty() || !failed.isEmpty()) && !problems.equals(settings_.getValue("gui", "savestatesproblemstold"))) {
				StringBuilder msg = new StringBuilder();
				if (!conflicts.isEmpty())
					msg.append(text_.get("dialog.savestates.conflicts", new Object[] {conflicts.size(), list(conflicts)}));
				if (!failed.isEmpty())
					msg.append(msg.length() > 0 ? "\n\n": "").append(text_.get("dialog.savestates.failed", new Object[] {failed.size(), list(failed)}));
				Mess_.on(shell_).txt(msg.toString()).warning();
				settings_.setValue("gui", "savestatesproblemstold", problems);
			}
		}
		// alpha 56: empty folders of the earlier place go (not while a DOSBox or Steam runs: an entry of Steam not fitted yet
		// may still give DOSBox-X that folder, which does not make it itself)
		if (atStart && !org.dbgl.util.SteamShortcuts.steamRunning()
				&& !ExecuteUtils.anyDosboxRunning(dbversionsList_.stream().map(DosboxVersion::getCanonicalExecutable).toList()))
			org.dbgl.util.Savestates.removeEmptyEarlierFolders(all);
		if (atStart)
			fixSteamSavedirs(all);
	}

	private static String list(List<File> files) {
		return files.stream().limit(15).map(File::getPath).collect(Collectors.joining("\n")) + (files.size() > 15 ? "\n...": "");
	}

	/** alpha 56: Steam entries made by DBGL that still give DOSBox-X the earlier folder of the save states get the new one */
	private void fixSteamSavedirs(List<Profile> all) {
		File steam = org.dbgl.util.SteamShortcuts.steamDir();
		if (steam == null)
			return;
		java.util.Map<String, String> moved = new java.util.LinkedHashMap<>();
		for (Profile p: all) {
			File now = org.dbgl.util.Savestates.current(p);
			File old = org.dbgl.util.Savestates.oldDir(p);
			if (!now.equals(old))
				moved.put(old.getPath(), now.getPath());
		}
		if (moved.isEmpty())
			return;
		try {
			boolean running = org.dbgl.util.SteamShortcuts.steamRunning();
			int found = 0;
			java.util.Set<String> used = new java.util.HashSet<>();
			for (org.dbgl.util.SteamShortcuts.User user: org.dbgl.util.SteamShortcuts.users(steam))
				found += org.dbgl.util.SteamShortcuts.fixSavedirs(user, moved, !running, used);
			if (!running)
				for (String dir: used) // Steam starts DOSBox-X with it, which does not make the folder (it could not save then)
					try {
						java.nio.file.Files.createDirectories(new File(dir).toPath());
					} catch (IOException e) {
						// DOSBox-X tells it when saving
					}
			if (found > 0)
				notice(text_.get(running ? "dialog.savestates.steamrunning": "dialog.savestates.steamfixed", new Object[] {found}));
		} catch (IOException | RuntimeException e) {
			System.err.println("Steam entries with the earlier folder of the save states not fitted: " + e);
		}
	}

	/** the automatic backup, if one is due (see the settings) */
	private void autoBackupIfDue() {
		String today = java.time.LocalDate.now().toString();
		if (!BackupService.isAutoBackupDue(settings_.getValue("backup", "auto"), settings_.getValue("backup", "last"), java.time.LocalDate.now()))
			return;
		File dir = BackupService.backupDir();
		try {
			settings_.setValue("backup", "last", today);
			File zip = BackupService.autoBackup(dir, settings_.getIntValue("backup", "keep"), settings_.getBooleanValue("backup", "captures"), settings_.getBooleanValue("backup", "savegames"),
					BackupService.savestatesWanted());
			System.out.println("Automatic backup: " + zip);
		} catch (IOException | SQLException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/** open the profile dialog showing a setting, e.g. one DOSBox complained about in the status window */
	private void doEditProfileSetting(int profileId, String setting) {
		if (shell_.isDisposed())
			return;
		int index = -1;
		for (int i = 0; i < profilesList_.size(); i++)
			if (profilesList_.get(i).getId() == profileId)
				index = i;
		if (index == -1)
			return;
		shell_.forceActive();
		profileTable_.setSelection(index);
		Profile profile = new EditSingleProfileDialog(shell_, profilesList_.get(index), null, false).showSetting(setting).open();
		if (profile != null) {
			updateProfileListAfterEdit(index, profile);
			displayProfileInformation(false);
		}
	}

	/** alpha 60: why the game of a profile does not start: causes, findings with solutions and the log in one window */
	private void doStartProblem(int profileId) {
		if (shell_.isDisposed())
			return;
		int index = -1;
		for (int i = 0; i < profilesList_.size(); i++)
			if (profilesList_.get(i).getId() == profileId)
				index = i;
		Profile prof = index >= 0 ? profilesList_.get(index): null;
		try {
			if (prof == null) // not in the list as it is filtered now
				prof = new ProfileRepository().list(StringUtils.EMPTY, StringUtils.EMPTY, dbversionsList_).stream().filter(p -> p.getId() == profileId).findFirst().orElse(null);
		} catch (SQLException e) {
			Mess_.on(shell_).exception(e).warning();
		}
		if (prof == null)
			return;
		shell_.forceActive();
		if (index >= 0)
			profileTable_.setSelection(index);
		Object next = new StartProblemDialog(shell_, prof).open();
		org.dbgl.util.ProfileWarnings.forget(profileId);
		if (shell_.isDisposed())
			return;
		updateProfilesList(getSelectedProfileIds()); // solutions may have been applied
		displayProfileInformation(false);
		if (next == null)
			return;
		prof = profilesList_.stream().filter(p -> p.getId() == profileId).findFirst().orElse(prof);
		if (next == StartProblemDialog.Next.MANUAL) {
			try {
				prof.resetAndLoadConfiguration();
				if (startAllowed(prof, ProfileRunMode.NORMAL, true))
					ExecuteUtils.doRunProfile(ProfileRunMode.NORMAL, prof, true, display_);
			} catch (IOException e) {
				Mess_.on(shell_).exception(e).warning();
			}
		} else if (new EditSingleProfileDialog(shell_, prof, null, false).open() != null) {
			updateProfilesList(getSelectedProfileIds());
			displayProfileInformation(false);
		}
	}

	/** alpha 55: how long after the start the pages of the profile editor are prepared, and the pause between two DOSBox versions */
	private static final int PREPARE_PAGES_AFTER_MILLIS = 5000, PREPARE_PAGES_PAUSE_MILLIS = 2000, PREPARE_PAGES_VERSIONS = 5;

	/**
	 * alpha 55: after an update the profile editor builds all its pages the first time it opens for a DOSBox version, which
	 * takes a few seconds. Here that is done beforehand, without a window, for the DOSBox versions most profiles use.
	 */
	private void prepareEditorPages() {
		if (shell_.isDisposed() || (profilesList_ == null) || !settings_.getBooleanValue("gui", "prepareeditorpages"))
			return;
		java.util.Map<Integer, Long> uses = new java.util.HashMap<>();
		java.util.Map<Integer, Profile> first = new java.util.LinkedHashMap<>();
		for (Profile p: profilesList_) {
			DosboxVersion v = p.getDosboxVersion();
			if ((v == null) || org.dbgl.util.Scummvm.is(v))
				continue;
			uses.merge(v.getId(), 1L, Long::sum);
			first.putIfAbsent(v.getId(), p);
		}
		java.util.Deque<Profile> todo = first.values().stream().sorted(java.util.Comparator.comparingLong((Profile p) -> uses.get(p.getDosboxVersion().getId())).reversed()).limit(
			PREPARE_PAGES_VERSIONS).filter(p -> !org.dbgl.gui.abstractdialog.EditConfigurableDialog.pagesKnown(EditSingleProfileDialog.class, p.getDosboxVersion())).collect(
				java.util.stream.Collectors.toCollection(java.util.ArrayDeque::new));
		prepareEditorPages(todo);
	}

	private void prepareEditorPages(java.util.Deque<Profile> todo) {
		Profile p = todo.poll();
		if ((p == null) || shell_.isDisposed())
			return;
		new EditSingleProfileDialog(shell_, p, null, false).prepareHidden(() -> {
			if (!display_.isDisposed())
				display_.timerExec(PREPARE_PAGES_PAUSE_MILLIS, () -> prepareEditorPages(todo));
		});
	}

	/** alpha 52: the profile editor opened at its page of the saved games */
	private void doEditProfileSavegames() {
		int index = profileTable_.getSelectionIndex();
		if ((index == -1) || (profileTable_.getSelectionCount() != 1) || org.dbgl.util.Scummvm.is(profilesList_.get(index).getDosboxVersion()))
			return;
		Profile profile = new EditSingleProfileDialog(shell_, profilesList_.get(index), null, false).atPage("dialog.template.tab.savegames").open();
		if (profile != null) {
			updateProfileListAfterEdit(index, profile);
			displayProfileInformation(false);
		}
	}

	private void doCompareProfiles() {
		List<Profile> selected = getSelectedProfiles();
		if (selected.size() != 2) {
			Mess_.on(shell_).key("dialog.compareprofiles.selecttwo").warning();
			return;
		}
		try {
			StringBuilder warnings = new StringBuilder();
			for (Profile p: selected)
				warnings.append(p.resetAndLoadConfiguration());
			if (StringUtils.isNotBlank(warnings))
				System.err.println(warnings);
			new DifferencesDialog(shell_, text_.get("dialog.compareprofiles.title"), org.dbgl.util.ProfileReports.compare(selected.get(0), selected.get(1), text_)).withImage(ImageService.IMG_ZOOM).open();
		} catch (IOException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/** set the values of a preset in all selected profiles, as far as their DOSBox version has the settings */
	private void doApplyPreset(org.dbgl.util.Presets.Preset preset) {
		List<Profile> selected = getSelectedProfiles();
		if (selected.isEmpty())
			return;
		String name = org.dbgl.gui.abstractdialog.PresetsMenu.nameOf(preset);
		// alpha 55: what the preset changes in which profile is shown before (so far only a question without it)
		List<String> preview = new ArrayList<>();
		for (Profile prof: selected) {
			try {
				prof.resetAndLoadConfiguration();
				List<String[]> changes = org.dbgl.util.Presets.preview(prof, preset);
				if (changes.isEmpty())
					continue;
				preview.add(prof.getTitle());
				for (String[] c: changes) {
					if (!c[1].isEmpty())
						preview.add("- " + c[0] + " = " + c[1]);
					preview.add("+ " + c[0] + " = " + c[2]);
				}
				preview.add(StringUtils.EMPTY);
			} catch (IOException | RuntimeException e) {
				preview.add("! " + prof.getTitle() + ": " + e.getMessage());
			}
		}
		if (preview.isEmpty()) {
			Mess_.on(shell_).key("dialog.main.profile.applypreset.done", new Object[] {name, 0, selected.size()}).display();
			return;
		}
		if (!org.dbgl.gui.controls.ChangePreview.confirm(shell_, text_.get("dialog.main.profile.applypreset.confirm", new Object[] {name, selected.size()}), preview, "dbgl-preset-preview"))
			return;
		org.dbgl.util.BulkUndo.remember(text_.get("dialog.bulkundo.preset", new Object[] {name}), selected);
		int changed = 0;
		StringBuilder problems = new StringBuilder();
		for (Profile prof: selected) {
			try {
				String warnings = prof.resetAndLoadConfiguration();
				if (StringUtils.isNotBlank(warnings))
					System.err.println(warnings);
				if (org.dbgl.util.Presets.apply(prof, preset) > 0) {
					new ProfileRepository().update(prof);
					changed++;
				}
			} catch (IOException | SQLException e) {
				problems.append(prof.getTitle()).append(": ").append(e.getMessage()).append(SystemUtils.EOLN);
			}
		}
		updateProfilesList(getSelectedProfileIds());
		displayProfileInformation(false);
		if (problems.length() > 0)
			Mess_.on(shell_).txt(problems.toString()).warning();
		Mess_.on(shell_).key("dialog.main.profile.applypreset.done", new Object[] {name, changed, selected.size()}).display();
	}

	/** the differences of a profile from the defaults of its DOSBox version, as its file is now (none if it cannot be read) */
	private List<org.dbgl.gui.abstractdialog.Deviations.Entry> deviationsOf(Profile prof) {
		try {
			if (org.dbgl.util.ProfileWarnings.confMissing(prof) || (prof.getDosboxVersion() == null))
				return List.of();
			prof.resetAndLoadConfiguration();
			return org.dbgl.gui.abstractdialog.Deviations.of(prof);
		} catch (IOException e) {
			return List.of();
		}
	}

	/** "Differences from the defaults" of the chosen profile; ticked ones set back to the defaults and saved at once */
	private void doShowDeviations() {
		int index = profileTable_.getSelectionIndex();
		if (index == -1)
			return;
		Profile prof = profilesList_.get(index);
		String heading = prof.getTitle() + " \u2013 " + prof.getDosboxVersion().getTitle();
		boolean changed = Boolean.TRUE.equals(new DeviationsDialog(shell_, heading, deviationsOf(prof), chosen -> {
			try {
				org.dbgl.util.BulkUndo.remember(text_.get("dialog.bulkundo.resetdefaults"), List.of(prof));
				prof.resetAndLoadConfiguration();
				if (org.dbgl.gui.abstractdialog.Deviations.reset(prof, chosen) == 0)
					return null;
				new ProfileRepository().update(prof);
				return deviationsOf(prof);
			} catch (IOException | SQLException e) {
				Mess_.on(shell_).exception(e).warning();
				return null;
			}
		}).open());
		if (changed) {
			updateProfilesList(getSelectedProfileIds());
			displayProfileInformation(false);
		}
	}

	private void doRestoreProfileVersion() {
		int index = profileTable_.getSelectionIndex();
		if (index == -1)
			return;
		Profile prof = profilesList_.get(index);
		if (!org.dbgl.util.ProfileWarnings.confMissing(prof)) { // its file gone: an earlier version is just what can bring it back
			try {
				String warnings = prof.resetAndLoadConfiguration();
				if (StringUtils.isNotBlank(warnings))
					System.err.println(warnings);
			} catch (IOException e) {
				Mess_.on(shell_).exception(e).warning();
				return;
			}
		}
		if (Boolean.TRUE.equals(new ProfileHistoryDialog(shell_, prof).open())) {
			org.dbgl.util.ProfileWarnings.forget(prof.getId());
			updateProfilesList(getSelectedProfileIds());
			displayProfileInformation(false);
		}
	}

	private void doImportConf(int index, String file) {
		if (index == -1)
			return;
		if (file == null) {
			FileDialog dialog = new FileDialog(shell_, SWT.OPEN);
			dialog.setFilterExtensions(new String[] {"*.conf;*.cfg;*.ini", "*.*"});
			file = dialog.open();
			if (file == null)
				return;
		}
		Profile prof = profilesList_.get(index);
		try {
			String warnings = prof.resetAndLoadConfiguration();
			if (StringUtils.isNotBlank(warnings))
				System.err.println(warnings);
			String confText = java.nio.file.Files.readString(new File(file).toPath(), java.nio.charset.StandardCharsets.ISO_8859_1);
			org.dbgl.util.ProfileReports.ImportPlan plan = org.dbgl.util.ProfileReports.planImport(prof, confText);
			if ((plan.count() == 0) && plan.unknown().isEmpty()) {
				Mess_.on(shell_).key("dialog.importconf.nothing", new Object[] {new File(file).getName()}).display();
				return;
			}
			String title = text_.get("dialog.importconf.title", new Object[] {new File(file).getName()});
			if (!Boolean.TRUE.equals(new ConfirmTextDialog(shell_, title, org.dbgl.util.ProfileReports.describe(prof, plan, text_), "dialog.importconf.apply").open()) || (plan.count() == 0))
				return;
			org.dbgl.util.ProfileReports.applyImport(prof, plan);
			new ProfileRepository().update(prof);
			updateProfilesList(getSelectedProfileIds());
			displayProfileInformation(false);
		} catch (IOException | SQLException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/**
	 * remove what is left of removed profiles (play sessions, log entries), after asking
	 *
	 * @return the statistics again, or null if nothing was removed
	 */
	private String cleanRemovedProfileData(Shell shell, List<Profile> all, java.util.Locale locale) {
		try {
			ProfileRepository repo = new ProfileRepository();
			int[] counts = repo.countRemovedProfileData();
			if ((counts[0] == 0) && (counts[1] == 0)) {
				Mess_.on(shell).key("dialog.statistics.cleanremoved.nothing").display();
				return null;
			}
			if (!Mess_.on(shell).key("dialog.statistics.cleanremoved.confirm", new Object[] {counts[0], counts[1]}).confirm())
				return null;
			repo.removeRemovedProfileData();
			Mess_.on(shell).key("dialog.statistics.cleanremoved.done", new Object[] {counts[0], counts[1]}).display();
			return org.dbgl.util.ProfileReports.statistics(all, repo.listPlaySessions(), text_, locale, new java.util.Date());
		} catch (SQLException e) {
			Mess_.on(shell).exception(e).warning();
			return null;
		}
	}

	/** the two toolbars of the profiles tab (alpha 48: in a method of its own, they are made again after customizing) */
	private void createToolbars(Composite toolbarComposite) {
		// alpha 48: both bars first, so that a button can be in the other one (order and lines chosen by the user)
		tbPlan_ = org.dbgl.gui.controls.ToolbarCustomizer.tokens(settings_.getValue("gui", "toolbarlayout"));
		if ((tbPlan_ != null) && !tbPlan_.contains(org.dbgl.gui.controls.ToolbarCustomizer.RIGHT))
			tbPlan_.add(org.dbgl.gui.controls.ToolbarCustomizer.RIGHT);
		// alpha 49: the order as built, but the second bar begins where DBGL found it best for the width of the window
		tbAuto_ = false;
		if ((tbPlan_ == null) && (tbAutoSplit_ != null)) {
			List<String> plan = org.dbgl.gui.controls.ToolbarCustomizer.splitAt(tbDefault_, tbAutoSplit_);
			if (plan != null) {
				tbPlan_ = plan;
				tbAuto_ = true;
			}
		}
		tbDefault_.clear();
		ToolBar toolBar = createToolBar(toolbarComposite);
		ToolBar toolBarRight = createToolBar(toolbarComposite);
		tbLeft_ = toolBar;
		tbRight_ = toolBarRight;
		tbButton(toolBar, "dialog.main.addprofile", ImageService.IMG_TB_NEW, addProfAdapter);
		tbButton(toolBar, "dialog.main.editprofile", ImageService.IMG_TB_EDIT, editProfAdapter);
		// undo the last change of profiles (TEST4: one step after the other, up to BulkUndo.STEPS); its tooltip says which one it is
		ToolItem undoItem = tbButton(toolBar, "dialog.main.undobulk", ImageService.IMG_TB_UNDO, new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				if (org.dbgl.util.BulkUndo.last() == null)
					Mess_.on(shell_).key("dialog.main.undobulk.none").display();
				else
					doUndoBulkChange();
			}
		});
		// greyed out when there is nothing to undo (also after a change made in another dialog or thread)
		Runnable refreshUndoItem = () -> {
			if (!undoItem.isDisposed())
				undoItem.setEnabled(org.dbgl.util.BulkUndo.last() != null);
		};
		refreshUndoItem.run();
		org.dbgl.util.BulkUndo.onChange(() -> {
			if (!shell_.isDisposed() && !shell_.getDisplay().isDisposed())
				shell_.getDisplay().asyncExec(refreshUndoItem);
		});
		undoItem.getParent().addListener(SWT.MouseEnter, e -> {
			org.dbgl.util.BulkUndo.Info last = org.dbgl.util.BulkUndo.last();
			int more = org.dbgl.util.BulkUndo.count() - 1; // TEST4: up to BulkUndo.STEPS steps back
			undoItem.setToolTipText(last == null ? text_.get("dialog.main.undobulk.none"): text_.get("dialog.main.undobulk.tooltip", new Object[] {last.label(),
				java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(last.when()), last.profiles()})
					+ (more > 0 ? "\n" + text_.get("dialog.main.undobulk.more", new Object[] {more}): ""));
		});
		tbButton(toolBar, "dialog.main.removeprofile", ImageService.IMG_TB_DELETE, removeProfAdapter);
		// groups of buttons, all with the same space between them
		tbSeparator(toolBar);
		tbButton(toolBar, "dialog.main.runprofile", ImageService.IMG_TB_RUN, runProfAdapter);
		setupToolItem_ = tbButton(toolBar, "dialog.main.runprofilesetup", ImageService.IMG_TB_SETUP, setupProfAdapter);
		tbSeparator(toolBar);
		tbButton(toolBar, "dialog.main.addwizard", ImageService.IMG_TB_ADDGAMEWIZARD, new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				if (requireDefaultDBVersion() == null)
					return;

				addWithWizard();
			}
		});
		// alpha 48: the assistant for a USB stick, next to the profile assistant (the chosen profiles ticked)
		// alpha 50: one symbol, two ways: make a stick, bring one back
		tbButton(toolBar, "dialog.main.tb.portable", ImageService.IMG_USB, new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				Menu menu = new Menu(shell_, SWT.POP_UP);
				MenuItem_.on(menu).key("dialog.main.menu.portable").image(ImageService.IMG_USB).listen(new SelectionAdapter() {
					@Override
					public void widgetSelected(SelectionEvent e) {
						doMakePortable();
					}
				}).build();
				MenuItem_.on(menu).key("dialog.main.menu.stickreturn").image(ImageService.IMG_USB).listen(new SelectionAdapter() {
					@Override
					public void widgetSelected(SelectionEvent e) {
						doStickReturn();
					}
				}).build();
				if (event.widget instanceof ToolItem item) {
					org.eclipse.swt.graphics.Rectangle r = item.getBounds();
					menu.setLocation(item.getParent().toDisplay(r.x, r.y + r.height));
				}
				menu.addListener(SWT.Hide, e -> display_.asyncExec(() -> {
					if (!menu.isDisposed())
						menu.dispose();
				}));
				menu.setVisible(true);
			}
		});
		// quick access to what is otherwise in the menus: filters, game information from the internet, checking, a random game
		tbSeparator(toolBar);
		createLabelledToolItem(toolBar, "dialog.main.tb.addfilter", ImageService.IMG_TB_FILTER, "dialog.main.menu.addfilter", new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doAddFilter();
			}
		});
		createLabelledToolItem(toolBar, "dialog.main.tb.editfilter", ImageService.IMG_TB_EDITFILTER, "dialog.main.menu.editfilter", new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doEditFilter();
			}
		});
		// alpha 49: the quick search: a field above the list that filters while typing; after the filters
		searchItem_ = tbStyled(toolBar, SWT.CHECK, "dialog.main.tb.search", ImageService.getResourceImage(shell_.getDisplay(), ImageService.IMG_ZOOM), tip("dialog.main.menu.search"),
			new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent event) {
					toggleQuickSearch(((ToolItem)event.widget).getSelection());
				}
			});
		setToolItemLabel(searchItem_, text_.get("dialog.main.tb.search"));
		tbSeparator(toolBar);
		createLabelledToolItem(toolBar, "dialog.main.tb.onlineinfo", ImageService.IMG_GLOBE, "dialog.main.onlineinfo", new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doOnlineInfo();
			}
		});
		createLabelledToolItem(toolBar, "dialog.main.tb.checkprofiles", ImageService.IMG_CHECKPROFILES, "dialog.main.menu.checkprofiles", new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doCheckProfiles();
			}
		});
		tbSeparator(toolBar);
		createRandomToolItem(toolBar);
		tbSeparator(toolBar);


		ViewType[] views = VIEWS;
		// the view that is set (before, any tile or box view showed the symbol of small tiles after a start)
		ViewType currentViewType = views[currentViewIndex()];

		Menu viewMenu = new Menu(shell_, SWT.POP_UP);
		for (ViewType view: views) {
			MenuItem_.on(viewMenu).key(view.getDisplayName()).image(view.getImage()).listen(new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent event) {
					MenuItem menuItem = (MenuItem)event.widget;
					ViewType newViewType = views[menuItem.getParent().indexOf(menuItem)];
					if (!settings_.getValue("gui", "viewstyle").equalsIgnoreCase(newViewType.getName())) {
						toggleProfileViewType(newViewType);
					}
				}
			}).build();
		}

		// alpha 48: the TV mode, alpha 49: first of the views
		ToolItem tvItem = tbNew(toolBar, SWT.PUSH, "dialog.main.view.tv");
		tvItem.setImage(ImageService.getResourceImage(shell_.getDisplay(), ImageService.IMG_CONTROLLER));
		tvItem.setText(text_.get("dialog.main.view.tv"));
		tvItem.setToolTipText(text_.get("dialog.main.view.tv.tooltip"));
		tvItem.setData(TB_KEY, "dialog.main.view.tv");
		tvItem.addListener(SWT.Selection, e -> doTvMode());
		// List | Tiles | Boxes as labelled buttons, easy to see; the size comes from the arrow next to them or the View menu
		String[] kindKeys = {"dialog.main.view.list", "dialog.main.view.tiles", "dialog.main.view.boxes"};
		String[] kindImages = {ImageService.IMG_TABLE, ImageService.IMG_TILES_MEDIUM, ImageService.IMG_BOXES_MEDIUM};
		for (int k = 0; k < 3; k++) {
			final int kind = k;
			viewKindItems_[k] = tbNew(toolBar, SWT.RADIO, kindKeys[k]);
			viewKindItems_[k].setImage(ImageService.getResourceImage(shell_.getDisplay(), kindImages[k]));
			viewKindItems_[k].setText(text_.get(kindKeys[k]));
			viewKindItems_[k].setToolTipText(text_.get(kindKeys[k] + ".tooltip"));
			viewKindItems_[k].setData(TB_KEY, kindKeys[k]);
			viewKindItems_[k].addListener(SWT.Selection, e -> {
				if (viewKindItems_[kind].getSelection() && (kindOfView(currentViewIndex()) != kind))
					toggleProfileViewType(VIEWS[kind == 0 ? 0: 1 + 3 * (kind - 1) + settings_.getIntValue("gui", kind == 1 ? "viewsize_tiles": "viewsize_boxes")]);
			});
		}
		viewKindItems_[kindOfView(currentViewIndex())].setSelection(true);
		viewSelector_ = tbStyled(toolBar, SWT.DROP_DOWN, "dialog.main.tb.viewsize", ImageService.getResourceImage(shell_.getDisplay(), currentViewType.getImage()), text_.get(currentViewType.getDisplayName()),
			new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent event) {
					if (event.detail == SWT.ARROW) {
						Rectangle rect = viewSelector_.getBounds();
						Point pt = new Point(rect.x, rect.y + rect.height);
						pt = viewSelector_.getParent().toDisplay(pt);
						viewMenu.setLocation(pt.x, pt.y);
						viewMenu.setVisible(true);
					} else {
						for (int i = 0; i < views.length; i++) {
							if (settings_.getValue("gui", "viewstyle").equalsIgnoreCase(views[i].getName())) {
								toggleProfileViewType(views[(i + 1) % views.length]);
								break;
							}
						}
					}
				}
			});
		setToolItemLabel(viewSelector_, text_.get(currentViewType.getDisplayName()));
		viewSelector_.setData(TB_KEY, "dialog.main.tb.viewsize");
		tbSeparator(toolBar);
		ToolItem displayScreenshots = tbStyled(toolBar, SWT.CHECK, "dialog.main.profiles.togglebutton.screenshots", ImageService.getResourceImage(shell_.getDisplay(), ImageService.IMG_SCREENSHOTS),
			text_.get("dialog.main.profiles.togglebutton.screenshots"), new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent event) {
					ToolItem item = (ToolItem)event.widget;
					// alpha 49: in a view without a rule of its own (settings) this is the choice that is remembered
					if (screenshotRule() == 0)
						settings_.setBooleanValue("gui", "screenshotsmanual", item.getSelection());
					setScreenshotsVisible(item.getSelection());
				}
			});
		screenshotsItem_ = displayScreenshots;
		displayScreenshots.setSelection(settings_.getBooleanValue("gui", "screenshotsvisible"));
		displayScreenshots.setData(TB_KEY, "dialog.main.profiles.togglebutton.screenshots");
		setToolItemLabel(displayScreenshots, text_.get(displayScreenshots.getSelection() ? "dialog.main.tb.screenshots.on": "dialog.main.tb.screenshots.off"));
		ToolItem displayNotes = tbStyled(toolBar, SWT.CHECK, "dialog.main.profiles.togglebutton.notes", ImageService.getResourceImage(shell_.getDisplay(), ImageService.IMG_NOTES),
			text_.get("dialog.main.profiles.togglebutton.notes"), new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent event) {
					ToolItem item = (ToolItem)event.widget;
					sashInfoForm_.setMaximizedControl(item.getSelection() ? null: filterFolder_);
					settings_.setBooleanValue("gui", "notesvisible", item.getSelection());
					setToolItemLabel(item, text_.get(item.getSelection() ? "dialog.main.tb.notes.on": "dialog.main.tb.notes.off"));
					placeScreenshots(); // alpha 52: without the description, screenshots set to be at the right are below the list
					displayProfileInformation(false);
				}
			});
		displayNotes.setSelection(settings_.getBooleanValue("gui", "notesvisible"));
		displayNotes.setData(TB_KEY, "dialog.main.profiles.togglebutton.notes");
		setToolItemLabel(displayNotes, text_.get(displayNotes.getSelection() ? "dialog.main.tb.notes.on": "dialog.main.tb.notes.off"));
		// statistics and settings at the right, 'About' at the very right
		tbSeparator(toolBar);
		createLabelledToolItem(toolBar, "dialog.main.tb.statistics", ImageService.IMG_STATISTICS, "dialog.main.menu.statistics", new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent event) {
					doShowStatistics();
				}
			});
		// alpha 49: the second bar begins here, two buttons before the end (before: at the views)
		createLabelledToolItem(toolBarRight, "dialog.main.tb.settings", ImageService.IMG_TB_SETTINGS, "dialog.main.menu.adjustsettings", new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent event) {
					doOpenSettingsDialog();
				}
			});
		tbSeparator(toolBarRight);
		createLabelledToolItem(toolBarRight, "dialog.main.tb.about", ImageService.IMG_TB_ABOUT, "dialog.main.menu.about2", new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent event) {
					new AboutDialog(shell_).open();
				}
			});
		tbPlaceSeparators();
	}

	/** alpha 48: the order and lines the user chose (null: as built), what the code builds (keys, "|" a line, ">" the second bar) */
	private List<String> tbPlan_;
	/** alpha 49: true if tbPlan_ is the order as built with the second bar begun by DBGL at tbAutoSplit_ (not an order of the user) */
	private boolean tbAuto_;
	/** alpha 49: the button the second bar begins with when two rows are needed (null: as built) */
	private String tbAutoSplit_;
	private boolean tbRebuildPending_;
	private int tbSettledWidth_ = -1;
	private final List<String> tbDefault_ = new ArrayList<>();
	private ToolBar tbLeft_, tbRight_;

	/**
	 * alpha 48: a new button where the user's order puts it (in its bar, after the buttons before it); SWT cannot move a button
	 * later, so the place is chosen when it is made
	 */
	private ToolItem tbNew(ToolBar defaultBar, int style, String key) {
		if ((defaultBar == tbRight_) && !tbDefault_.contains(org.dbgl.gui.controls.ToolbarCustomizer.RIGHT))
			tbDefault_.add(org.dbgl.gui.controls.ToolbarCustomizer.RIGHT);
		tbDefault_.add(key);
		if (tbPlan_ == null)
			return new ToolItem(tbLeft_, style); // alpha 49: as built all buttons are in the first bar (see fitToolbars)
		int pos = tbPlan_.indexOf(key);
		if (pos < 0) {
			// not in the user's order (e.g. new in this version): after the button it follows as built, as in the customize window
			String before = null;
			for (int i = tbDefault_.size() - 2; (i >= 0) && (before == null); i--) {
				String t = tbDefault_.get(i);
				if (org.dbgl.gui.controls.ToolbarCustomizer.RIGHT.equals(t))
					before = t;
				else if (!org.dbgl.gui.controls.ToolbarCustomizer.LINE.equals(t) && tbPlan_.contains(t))
					before = t;
			}
			pos = before == null ? 0: tbPlan_.indexOf(before) + 1;
			tbPlan_.add(pos, key);
		}
		int right = tbPlan_.indexOf(org.dbgl.gui.controls.ToolbarCustomizer.RIGHT);
		ToolBar bar = (right >= 0) && (pos > right) ? tbRight_: tbLeft_;
		int index = 0;
		for (ToolItem other: bar.getItems())
			if ((other.getData(TB_KEY) instanceof String k) && (tbPlan_.indexOf(k) >= 0) && (tbPlan_.indexOf(k) < pos))
				index++;
			else if (!(other.getData(TB_KEY) instanceof String))
				index++; // not yet named (its key comes right after it is made): keep before
		return new ToolItem(bar, style, Math.min(index, bar.getItemCount()));
	}

	private ToolItem tbButton(ToolBar bar, String key, String img, SelectionListener listener) {
		ToolItem toolItem = tbNew(bar, SWT.PUSH | SWT.BORDER, key);
		int displaySelection = settings_.getIntValue("gui", "buttondisplay");
		if (displaySelection != 1)
			toolItem.setImage(ImageService.getResourceImage(bar.getDisplay(), img));
		if (displaySelection == 2)
			toolItem.setToolTipText(text_.get(key));
		else
			toolItem.setText(text_.get(key));
		toolItem.addSelectionListener(withWindowImage(menuPicture(img), listener)); // test 18: the symbol of the window it opens
		toolItem.setData(TB_KEY, key);
		return toolItem;
	}

	private ToolItem tbStyled(ToolBar bar, int style, String key, org.eclipse.swt.graphics.Image image, String tooltip, SelectionListener listener) {
		ToolItem toolItem = tbNew(bar, style, key);
		toolItem.setImage(image);
		toolItem.setToolTipText(tooltip);
		toolItem.addSelectionListener(listener);
		toolItem.setData(TB_KEY, key);
		return toolItem;
	}

	/** a line between groups: as built, or (with the user's order) placed afterwards */
	private void tbSeparator(ToolBar bar) {
		if ((bar == tbRight_) && !tbDefault_.contains(org.dbgl.gui.controls.ToolbarCustomizer.RIGHT))
			tbDefault_.add(org.dbgl.gui.controls.ToolbarCustomizer.RIGHT);
		tbDefault_.add(org.dbgl.gui.controls.ToolbarCustomizer.LINE);
		if (tbPlan_ == null)
			createSeparatorToolItem(tbLeft_, TOOLBAR_SEPARATOR);
	}

	/** the lines of the user's order, each after the button before it in the same bar */
	private void tbPlaceSeparators() {
		if (tbPlan_ == null)
			return;
		ToolBar bar = tbLeft_;
		int index = 0;
		for (String token: tbPlan_) {
			if (org.dbgl.gui.controls.ToolbarCustomizer.RIGHT.equals(token)) {
				bar = tbRight_;
				index = 0;
			} else if (org.dbgl.gui.controls.ToolbarCustomizer.LINE.equals(token)) {
				ToolItem line = new ToolItem(bar, SWT.SEPARATOR | SWT.BORDER, Math.min(index, bar.getItemCount()));
				line.setWidth(TOOLBAR_SEPARATOR);
				index++;
			} else {
				for (int i = 0; i < bar.getItemCount(); i++)
					if (token.equals(bar.getItem(i).getData(TB_KEY))) {
						index = i + 1;
						break;
					}
			}
		}
	}

	private static final String TB_KEY = "dbgl.tb"; // the key of a toolbar button, for hiding it
	private static final String TB_TEXT = "dbgl.tbtext"; // its text while only its symbol is shown (narrow window)
	private final List<org.dbgl.gui.controls.ToolbarCustomizer.Entry> toolbarItems_ = new ArrayList<>();

	/** alpha 48: the buttons hidden by the user are taken away, the right-click menu to customize, one row if possible */
	private void finishToolbars(Composite row) {
		toolbarItems_.clear();
		java.util.Set<String> hidden = org.dbgl.gui.controls.ToolbarCustomizer.hidden(settings_.getValue("gui", "toolbarhidden"));
		Menu menu = new Menu(row);
		MenuItem_.on(menu).key("dialog.main.tb.customize").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				customizeToolbar(shell_, row);
			}
		}).build();
		SettingsDialog.setToolbarCustomizer(parent -> customizeToolbar(parent, row)); // alpha 49: also from a button in the settings
		row.setMenu(menu);
		for (Control c: row.getChildren()) {
			if (!(c instanceof ToolBar bar))
				continue;
			bar.setMenu(menu);
			for (ToolItem item: bar.getItems()) {
				if (item.getData(TB_KEY) instanceof String key) {
					String label = StringUtils.isNotBlank(item.getText()) ? item.getText(): StringUtils.defaultString(item.getToolTipText());
					toolbarItems_.add(new org.dbgl.gui.controls.ToolbarCustomizer.Entry(key, label.replace("&", ""), item.getImage()));
					// alpha 49: a tooltip that says what the button does (before: none, or only its name again)
					String tipKey = TB_TIPS.get(key);
					if (tipKey != null)
						item.setToolTipText(label.replace("&", "").replace("...", "").strip() + " \u2013 " + text_.get("dialog.main.tb.tip." + tipKey));
					if (hidden.contains(key))
						item.dispose();
				}
			}
			// no separator at the start, at the end or right after another one
			boolean afterSeparator = true;
			for (ToolItem item: bar.getItems()) {
				boolean separator = (item.getStyle() & SWT.SEPARATOR) != 0;
				if (separator && afterSeparator)
					item.dispose();
				else
					afterSeparator = separator;
			}
			ToolItem[] items = bar.getItems();
			if ((items.length > 0) && ((items[items.length - 1].getStyle() & SWT.SEPARATOR) != 0))
				items[items.length - 1].dispose();
		}
		if (row.getData(TB_TEXT) == null) {
			row.setData(TB_TEXT, true);
			row.addListener(SWT.Resize, e -> fitToolbars(row));
		}
		fitToolbars(row);
		row.getParent().layout(true, true);
	}

	/** the window that arranges the toolbar: which buttons, their order, lines between them and which are in the second bar */
	private void customizeToolbar(Shell parent, Composite row) {
		if (row.isDisposed())
			return;
		org.dbgl.gui.controls.ToolbarCustomizer.Result chosen = org.dbgl.gui.controls.ToolbarCustomizer.ask(parent, toolbarItems_, new ArrayList<>(tbDefault_), tbAuto_ ? null: tbPlan_,
			org.dbgl.gui.controls.ToolbarCustomizer.hidden(settings_.getValue("gui", "toolbarhidden")));
		if (chosen == null)
			return;
		settings_.setValue("gui", "toolbarhidden", String.join(",", chosen.hidden()));
		settings_.setValue("gui", "toolbarlayout", chosen.layout() == null ? "": String.join(",", chosen.layout()));
		rebuildToolbars(row);
	}

	/** the toolbars made again: after they were arranged, or when the second bar begins elsewhere */
	private void rebuildToolbars(Composite row) {
		if (row.isDisposed())
			return;
		for (Control c: row.getChildren())
			c.dispose();
		createToolbars(row);
		finishToolbars(row);
		if ((searchItem_ != null) && !searchItem_.isDisposed())
			searchItem_.setSelection(quickSearchShown());
		displayProfileInformation(false);
	}

	/** alpha 49: the buttons of the toolbar that get a tooltip of their own, and the key of it */
	private static final java.util.Map<String, String> TB_TIPS = java.util.Map.ofEntries(java.util.Map.entry("dialog.main.addprofile", "add"),
		java.util.Map.entry("dialog.main.editprofile", "edit"), java.util.Map.entry("dialog.main.removeprofile", "remove"), java.util.Map.entry("dialog.main.runprofile", "run"),
		java.util.Map.entry("dialog.main.runprofilesetup", "setup"), java.util.Map.entry("dialog.main.addwizard", "wizard"), java.util.Map.entry("dialog.main.tb.portable", "usb"),
		java.util.Map.entry("dialog.main.tb.addfilter", "addfilter"), java.util.Map.entry("dialog.main.tb.editfilter", "editfilter"), java.util.Map.entry("dialog.main.tb.search", "search"),
		java.util.Map.entry("dialog.main.tb.checkprofiles", "check"), java.util.Map.entry("dialog.main.tb.statistics", "statistics"),
		java.util.Map.entry("dialog.main.tb.settings", "settings"));

	private boolean fitting_;

	/**
	 * alpha 48: the toolbars in one row as long as possible: in a narrow window, in steps and for all buttons alike, less space
	 * between them, the names without "...", smaller names (four steps, at least 6 points), at last the symbols only (the name as tooltip)
	 */
	private void fitToolbars(Composite row) {
		if (fitting_ || row.isDisposed() || !(row.getLayout() instanceof RowLayout layout))
			return;
		int available = row.getClientArea().width;
		if (available <= 0)
			return;
		fitting_ = true;
		try {
			// alpha 49: a bar without buttons (everything was put into the other one) takes no room and is not fitted
			// (test 14: with an empty second bar the names no longer got smaller in a narrow window)
			List<ToolBar> bars = new ArrayList<>();
			for (Control c: row.getChildren()) {
				if (c instanceof ToolBar bar) {
					boolean empty = bar.getItemCount() == 0;
					RowData data = new RowData();
					data.exclude = empty;
					bar.setLayoutData(data);
					bar.setVisible(!empty);
					if (!empty)
						bars.add(bar);
				}
			}
			if (bars.isEmpty())
				return;
			layout.center = true; // alpha 49: bars of different height stand on one line (test 12: the second bar stood higher)
			int before = row.computeSize(SWT.DEFAULT, SWT.DEFAULT).y;
			java.util.function.IntSupplier needed = () -> {
				int n = layout.marginLeft + layout.marginRight + (bars.size() - 1) * layout.spacing;
				for (ToolBar bar: bars)
					n += bar.computeSize(SWT.DEFAULT, SWT.DEFAULT).x;
				return n;
			};
			// alpha 49: in one row down to names at 80 %; then rather two rows with names that can be read (the first row as
			// full as it gets: test 15, it may end within a group of buttons) than tiny names; only when two rows are too wide as well, smaller names and at last symbols only.
			// {size of the names in percent, 0: normal, 1: less space, 2: names without "...", 3: symbols only}
			int[][] oneRow = {{100, 0}, {100, 1}, {100, 2}, {90, 2}, {80, 2}};
			int[][] twoRows = {{100, 1}, {100, 2}, {90, 2}, {80, 2}, {70, 2}, {62, 2}, {100, 3}};
			boolean fits = false;
			for (int i = 0; (i < oneRow.length) && !fits; i++) {
				fitStep(bars, layout, oneRow[i]);
				fits = needed.getAsInt() <= available;
			}
			boolean auto = (tbPlan_ == null) || tbAuto_; // not arranged by the user: DBGL chooses where the second bar begins
			String split = null;
			boolean oneRowFits = fits;
			if (!fits) {
				int room = available - layout.marginLeft - layout.marginRight;
				for (int i = 0; (i < twoRows.length) && !fits; i++) {
					fitStep(bars, layout, twoRows[i]);
					if (auto) {
						split = toolbarSplit(bars, room);
						fits = split != null;
					} else { // as the user arranged it: each bar must fit
						fits = true;
						for (ToolBar bar: bars)
							fits &= bar.computeSize(SWT.DEFAULT, SWT.DEFAULT).x <= room;
					}
				}
			}
			row.layout(true);
			if (row.computeSize(available, SWT.DEFAULT).y != before)
				row.getParent().layout(true, true);
			writeToolbarMetrics(bars);
			if (auto && !tbRebuildPending_ && (tbSettledWidth_ != available)) {
				// In one row all buttons are in one bar: two bars next to each other do not stand on one line on Windows
				// (test 12 to 14: the buttons of the second bar stood higher). In two rows the second bar begins where the
				// first row is fullest.
				String now = bars.size() == 2 ? firstKey(bars.get(1)): null;
				boolean change = split != null ? !split.equals(now): oneRowFits && (now != null);
				if (change) {
					tbAutoSplit_ = split;
					tbSettledWidth_ = available; // once per width: it cannot go back and forth
					tbRebuildPending_ = true;
					display_.asyncExec(() -> {
						tbRebuildPending_ = false;
						rebuildToolbars(row);
					});
				}
			}
		} finally {
			fitting_ = false;
		}
	}

	/**
	 * alpha 49, test versions only (or with -Ddbgl.toolbarmetrics=true): what the toolbars measure, written to
	 * toolbar-metrics.txt in the data folder - to find out why the buttons of the second bar stand higher on Windows than
	 * those of the first (not to be seen on Linux)
	 */
	private void writeToolbarMetrics(List<ToolBar> bars) {
		if (!Constants.PROGRAM_VERSION.toLowerCase().contains("test") && !Boolean.getBoolean("dbgl.toolbarmetrics"))
			return;
		try {
			StringBuilder sb = new StringBuilder("DBGL " + Constants.PROGRAM_VERSION + ", " + System.getProperty("os.name") + ", SWT " + SWT.getVersion() + ", zoom "
					+ org.eclipse.swt.internal.DPIUtil.getDeviceZoom() + "\n");
			int n = 0;
			for (ToolBar bar: bars) {
				sb.append("bar ").append(++n).append(": bounds ").append(bar.getBounds()).append(", preferred ").append(bar.computeSize(SWT.DEFAULT, SWT.DEFAULT)).append(", font ")
						.append(bar.getFont().getFontData()[0]).append(", rows ").append(bar.getRowCount()).append('\n');
				if (SystemUtils.IS_WINDOWS) {
					try {
						Class<?> os = Class.forName("org.eclipse.swt.internal.win32.OS");
						java.lang.reflect.Method send = os.getMethod("SendMessage", long.class, int.class, long.class, long.class);
						long handle = Control.class.getField("handle").getLong(bar);
						long size = (Long)send.invoke(null, handle, 0x43A, 0L, 0L), pad = (Long)send.invoke(null, handle, 0x456, 0L, 0L);
						sb.append("   native: button size ").append(size & 0xFFFF).append(" x ").append((size >> 16) & 0xFFFF).append(", padding ").append(pad & 0xFFFF).append(" x ")
								.append((pad >> 16) & 0xFFFF).append(", extended style 0x").append(Long.toHexString((Long)send.invoke(null, handle, 0x455, 0L, 0L))).append('\n');
					} catch (ReflectiveOperationException | RuntimeException e) {
						sb.append("   native: ").append(e).append('\n');
					}
				}
				for (ToolItem item: bar.getItems())
					sb.append("   ").append((item.getStyle() & SWT.SEPARATOR) != 0 ? "separator": (item.getStyle() & SWT.DROP_DOWN) != 0 ? "dropdown": (item.getStyle() & SWT.CHECK) != 0 ? "check"
							: (item.getStyle() & SWT.RADIO) != 0 ? "radio": "push").append(" [").append(item.getText()).append("] bounds ").append(item.getBounds()).append(", image ")
							.append(item.getImage() == null ? "none": String.valueOf(item.getImage().getBounds())).append('\n');
			}
			java.nio.file.Files.createDirectories(org.dbgl.util.DosboxLog.logsDir().toPath());
			java.nio.file.Files.writeString(new File(org.dbgl.util.DosboxLog.logsDir(), "toolbar-metrics.txt").toPath(), sb.toString(), java.nio.charset.StandardCharsets.UTF_8);
		} catch (IOException | RuntimeException | LinkageError e) {
			// only a note for finding a fault
		}
	}

	private void fitStep(List<ToolBar> bars, RowLayout layout, int[] step) {
		layout.spacing = (step[1] == 0) ? 20: 6;
		for (ToolBar bar: bars) {
			bar.setFont(toolbarFont(bar, step[0]));
			for (ToolItem item: bar.getItems())
				compactToolItem(item, step[1] == 3, step[1] >= 2);
		}
	}

	private static String firstKey(ToolBar bar) {
		for (ToolItem item: bar.getItems())
			if (item.getData(TB_KEY) instanceof String key)
				return key;
		return null;
	}

	/**
	 * alpha 49: where the second bar should begin so that both bars fit into the window and the first one is as full as it
	 * gets: at one of the lines between the groups of buttons
	 *
	 * @return the key of the button the second bar begins with, null if no place makes both fit
	 */
	private String toolbarSplit(List<ToolBar> bars, int room) {
		List<int[]> widths = new ArrayList<>(); // width, 1 for a line
		List<String> keys = new ArrayList<>();
		int pad = 0;
		for (ToolBar bar: bars) {
			int sum = 0;
			if ((bar != bars.get(0)) && !widths.isEmpty() && (bar.getItemCount() > 0)) { // between the bars: a line as built
				widths.add(new int[] {TOOLBAR_SEPARATOR, 1});
				keys.add(null);
			}
			for (ToolItem item: bar.getItems()) {
				boolean line = (item.getStyle() & SWT.SEPARATOR) != 0;
				widths.add(new int[] {item.getWidth(), line ? 1: 0});
				keys.add(line ? null: (item.getData(TB_KEY) instanceof String key) ? key: null);
				sum += item.getWidth();
			}
			pad = Math.max(pad, bar.computeSize(SWT.DEFAULT, SWT.DEFAULT).x - sum); // what a bar needs around its buttons
		}
		return org.dbgl.gui.controls.ToolbarCustomizer.bestSplit(widths, keys, room - pad);
	}

	private final java.util.Map<Integer, org.eclipse.swt.graphics.Font> toolbarFonts_ = new java.util.HashMap<>();

	/** the font of the toolbar names at that size (percent of the normal one; 100: the normal font, null) */
	private org.eclipse.swt.graphics.Font toolbarFont(ToolBar bar, int percent) {
		if (percent >= 100)
			return null;
		return toolbarFonts_.computeIfAbsent(percent, p -> {
			org.eclipse.swt.graphics.FontData[] data = bar.getDisplay().getSystemFont().getFontData();
			for (org.eclipse.swt.graphics.FontData d: data)
				d.setHeight(Math.max(6, Math.round(d.getHeight() * p / 100f)));
			org.eclipse.swt.graphics.Font font = new org.eclipse.swt.graphics.Font(bar.getDisplay(), data);
			shell_.addDisposeListener(e -> font.dispose());
			return font;
		});
	}

	private static final String TB_SHORT = "dbgl.tbshort"; // its full name while the short one is shown

	private static void compactToolItem(ToolItem item, boolean symbolOnly, boolean shortName) {
		if ((item.getStyle() & SWT.SEPARATOR) != 0)
			return;
		// back to the full name first
		if (item.getData(TB_TEXT) instanceof String text) {
			item.setData(TB_TEXT, null);
			item.setText(text);
		}
		if (item.getData(TB_SHORT) instanceof String text) {
			item.setData(TB_SHORT, null);
			item.setText(text);
		}
		if (StringUtils.isEmpty(item.getText()))
			return;
		if (symbolOnly && (item.getImage() != null)) {
			item.setData(TB_TEXT, item.getText());
			if (StringUtils.isBlank(item.getToolTipText()))
				item.setToolTipText(item.getText().replace("&", ""));
			item.setText(StringUtils.EMPTY);
		} else if (shortName) {
			String shorter = item.getText().replace("...", "").replace("\u2026", "").strip();
			if (!shorter.equals(item.getText())) {
				item.setData(TB_SHORT, item.getText());
				item.setText(shorter);
			}
		}
	}

	/** a toolbar button like those at the left (symbol with its name below), with a longer tooltip */
	private ToolItem createLabelledToolItem(ToolBar toolBar, String key, String img, String tooltipKey, SelectionAdapter listener) {
		ToolItem item = tbButton(toolBar, key, img, listener);
		if (settings_.getIntValue("gui", "buttondisplay") != 2)
			item.setToolTipText(tip(tooltipKey));
		return item;
	}

	/** a menu text as a tooltip: without the mnemonic '&' */
	private String tip(String key) {
		return text_.get(key).replace("&", "");
	}

	private void doCheckProfiles() {
		Boolean changed = new CheckProfilesDialog(shell_).open();
		// alpha 54: what was put right by hand outside DBGL (a program copied back, a folder made) does not change the profile, so
		// the warning signs are found anew: the check just done is the newer word
		org.dbgl.util.ProfileWarnings.forgetAll();
		if (Boolean.TRUE.equals(changed)) {
			updateProfilesList(getSelectedProfileIds());
			displayProfileInformation(false);
		} else {
			refreshMarkers(); // test 15: a profile changed outside DBGL got its warning sign only after a new start
		}
	}

	/** the profile dialog of the selected profile, asking the game database right away; several profiles: their dialog */
	private void doOnlineInfo() {
		int index = profileTable_.getSelectionIndex();
		if (index == -1) {
			Mess_.on(shell_).key("dialog.main.onlineinfo.select").display();
			return;
		}
		if (profileTable_.getSelectionCount() > 1) {
			doEditProfile(false);
			return;
		}
		Profile profile = org.dbgl.util.Scummvm.is(profilesList_.get(index).getDosboxVersion()) // alpha 52: its own window, asking at once
				? ScummvmEditDialogs.editProfile(shell_, profilesList_.get(index), true)
				: new EditSingleProfileDialog(shell_, profilesList_.get(index), null, false).consultSearchEngine().open();
		if (profile != null) {
			updateProfileListAfterEdit(index, profile);
			displayProfileInformation(false);
		}
	}

	/** which games the random game is picked from: all, never started ones, favorites */
	private static final String[] RANDOM_MODES = {"all", "neverstarted", "favorites", "mostplayed", "leastplayed"};

	private String randomMode() {
		String mode = settings_.getValue("gui", "randomgame");
		return java.util.Arrays.asList(RANDOM_MODES).contains(mode) ? mode: RANDOM_MODES[0];
	}

	/** 'Random game' with an arrow next to it: from which games */
	private void createRandomToolItem(ToolBar toolBar) {
		ToolItem item = tbNew(toolBar, SWT.DROP_DOWN, "dialog.main.tb.random");
		int displaySelection = settings_.getIntValue("gui", "buttondisplay");
		if (displaySelection != 1)
			item.setImage(ImageService.getResourceImage(toolBar.getDisplay(), ImageService.IMG_RANDOM));
		if (displaySelection != 2)
			item.setText(text_.get("dialog.main.tb.random"));
		item.setData(TB_KEY, "dialog.main.tb.random");
		Menu modeMenu = new Menu(shell_, SWT.POP_UP);
		Runnable tooltip = () -> item.setToolTipText(text_.get("dialog.main.random.tooltip2", new Object[] {text_.get("dialog.main.random.mode." + randomMode())}));
		for (String mode: RANDOM_MODES) {
			MenuItem menuItem = new MenuItem(modeMenu, SWT.RADIO);
			menuItem.setData(mode);
			menuItem.setText(text_.get("dialog.main.random.mode." + mode));
			menuItem.setSelection(mode.equals(randomMode()));
			menuItem.addListener(SWT.Selection, e -> {
				if (menuItem.getSelection()) {
					settings_.setValue("gui", "randomgame", mode);
					tooltip.run();
				}
			});
		}
		tooltip.run();
		// what the list (as filtered) does not have is grayed out, e.g. no favorites, nothing played yet
		modeMenu.addListener(SWT.Show, e -> {
			for (MenuItem m: modeMenu.getItems())
				m.setEnabled(!randomCandidates((String)m.getData()).isEmpty());
		});
		item.addListener(SWT.Selection, e -> {
			if (e.detail == SWT.ARROW) {
				Rectangle rect = item.getBounds();
				Point pt = item.getParent().toDisplay(new Point(rect.x, rect.y + rect.height));
				modeMenu.setLocation(pt.x, pt.y);
				modeMenu.setVisible(true);
			} else {
				doRandomGame();
			}
		});
	}

	/** pick a game of the list (as filtered, and as set at the arrow: all, never started, favorites) by chance: start it, or roll again */
	private void doRandomGame() {
		if (profilesList_.isEmpty()) {
			Mess_.on(shell_).key("dialog.main.random.none").display();
			return;
		}
		String mode = randomMode();
		List<Integer> candidates = randomCandidates(mode);
		if (candidates.isEmpty()) {
			Mess_.on(shell_).key("dialog.main.random.nonemode", new Object[] {text_.get("dialog.main.random.mode." + mode)}).display();
			return;
		}
		java.util.Random random = new java.util.Random();
		int last = -1;
		while (!shell_.isDisposed()) {
			int pick = random.nextInt(candidates.size());
			if ((pick == last) && (candidates.size() > 1))
				pick = (pick + 1 + random.nextInt(candidates.size() - 1)) % candidates.size();
			last = pick;
			int index = candidates.get(pick);
			profileTable_.setSelection(index);
			displayProfileInformation(false);
			org.eclipse.swt.widgets.MessageBox box = new org.eclipse.swt.widgets.MessageBox(shell_, SWT.ICON_QUESTION | SWT.YES | SWT.NO | SWT.CANCEL);
			box.setText(text_.get("dialog.main.random.title"));
			box.setMessage(text_.get("dialog.main.random.question2", new Object[] {profilesList_.get(index).getTitle(), text_.get("dialog.main.random.mode." + mode), candidates.size()}));
			box.setButtonLabels(java.util.Map.of(SWT.YES, text_.get("dialog.main.random.start"), SWT.NO, text_.get("dialog.main.random.again"), SWT.CANCEL, text_.get("button.cancel")));
			int answer = box.open();
			if (answer == SWT.YES)
				doRunProfile(ProfileRunMode.NORMAL, false);
			if (answer != SWT.NO)
				return;
		}
	}

	/** the games of the list a random game is picked from (indexes in the list); empty: none fits */
	private List<Integer> randomCandidates(String mode) {
		List<Integer> candidates = new ArrayList<>();
		for (int i = 0; i < profilesList_.size(); i++) {
			Profile p = profilesList_.get(i);
			if ("all".equals(mode) || ("neverstarted".equals(mode) && p.getStats().getRuns() == 0) || ("favorites".equals(mode) && Boolean.TRUE.equals(p.isFavorite())))
				candidates.add(i);
		}
		// most / least played: the list by play time (then starts) in two halves of the same size (with an odd number, the middle one in both)
		if ("mostplayed".equals(mode) || "leastplayed".equals(mode)) {
			java.util.function.ToLongFunction<Integer> played = i -> {
				Profile p = profilesList_.get(i);
				long seconds = p.getProfileStats() == null ? 0: p.getProfileStats().getPlayTime();
				return seconds * 100_000L + p.getStats().getRuns();
			};
			List<Integer> sorted = new ArrayList<>();
			for (int i = 0; i < profilesList_.size(); i++)
				sorted.add(i);
			sorted.sort(java.util.Comparator.comparingLong(played).reversed());
			int half = (sorted.size() + 1) / 2;
			// halves only make sense when something was played at all
			if (sorted.stream().anyMatch(i -> played.applyAsLong(i) > 0) && (sorted.size() > 1))
				candidates.addAll("mostplayed".equals(mode) ? sorted.subList(0, half): sorted.subList(sorted.size() - half, sorted.size()));
		}
		return candidates;
	}

	/** the ending of the files a list template makes: "fancy_html" -> "html" */
	public static String listExportEnding(String xslBaseName) {
		int at = xslBaseName.lastIndexOf('_');
		return (at < 0 ? xslBaseName: xslBaseName.substring(at + 1)).toLowerCase(java.util.Locale.ROOT);
	}

	/** the name suggested for an exported list: "dbgllist-2026-11-14_14-32.html" */
	public static String listExportName(String ending, java.time.LocalDateTime now) {
		return "dbgllist-" + now.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm")) + "." + ending;
	}

	/**
	 * Alpha 49: export the list of the profiles shown, as the report of the statistics is saved: choose the format, then the
	 * usual window to save a file, with a name that has date and time (it replaces a dialog with a file name to type in).
	 */
	private void doExportProfilesList() {
		FileLocationService locations = FileLocationService.getInstance();
		if (!locations.hasXslDir()) {
			Mess_.on(shell_).key("dialog.exportlist.error.noxsldir").fatal();
			return;
		}
		String[] templates = locations.listXslBaseNames();
		if (templates.length == 0) {
			Mess_.on(shell_).key("dialog.exportlist.error.noxslfiles").fatal();
			return;
		}
		List<String> names = new ArrayList<>();
		for (String t: templates)
			names.add(t + "  (*." + listExportEnding(t) + ")");
		names.add("XML  (*.xml)");
		names.add(text_.get("dialog.exportlist.columns.choice").replace("*.html)", "*.html, *.txt)")); // alpha 52: a table with the columns chosen
		Integer pick = new ChoiceDialog(shell_, text_.get("dialog.exportlist.title"), text_.get("dialog.exportlist.exportfiletype"), names).open();
		if (pick == null)
			return;
		ExportColumnsDialog.Choice columns = null;
		if (pick == templates.length + 1) {
			int[] ids = IntStream.range(0, columnNames_.length).filter(i -> (i != 20) && (columnNames_[i] != null)).toArray(); // not the picture
			// the columns of the profile list in the order they are shown there (they can be moved by dragging their titles)
			List<Integer> shown = new ArrayList<>();
			int[] order = settings_.getIntValues("gui", "columnorder");
			if ((order != null) && (order.length == columnIds_.length))
				for (int k: order)
					if ((k >= 0) && (k < columnIds_.length) && (columnIds_[k] != 20) && !shown.contains(columnIds_[k]))
						shown.add(columnIds_[k]);
			for (int id: columnIds_)
				if ((id != 20) && !shown.contains(id))
					shown.add(id);
			columns = ExportColumnsDialog.open(shell_, ids, columnNames_, shown);
			if (columns == null)
				return;
		}
		boolean xml = pick == templates.length;
		String ending = columns != null ? columns.kind(): xml ? "xml": listExportEnding(templates[pick]);
		FileDialog dialog = new FileDialog(shell_, SWT.SAVE);
		dialog.setText(text_.get("dialog.exportlist.title"));
		dialog.setFilterPath(locations.getExportDir().getAbsolutePath());
		dialog.setFilterExtensions(new String[] {"*." + ending, "*.*"});
		dialog.setFileName(listExportName(ending, java.time.LocalDateTime.now()));
		dialog.setOverwrite(true);
		String file = dialog.open();
		if (file == null)
			return;
		if (!file.toLowerCase().endsWith("." + ending))
			file += "." + ending;
		try {
			File target = new File(file);
			if (columns != null)
				java.nio.file.Files.writeString(target.toPath(), listTable(columns), java.nio.charset.StandardCharsets.UTF_8);
			else
				org.dbgl.service.ImportExportProfilesService.export(profilesList_, null, xml ? null: locations.xslBaseNameToFile(templates[pick]), target);
			if (Mess_.on(shell_).key("dialog.exportlist.confirm.viewexport").confirm())
				SystemUtils.openForBrowsing(target.getPath(), shell_);
		} catch (IOException | javax.xml.transform.TransformerException | javax.xml.parsers.ParserConfigurationException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/** alpha 52: the profiles of the list (as filtered and sorted there) with the columns chosen; ticks and stars as words */
	private String listTable(ExportColumnsDialog.Choice c) {
		List<String> headers = new ArrayList<>();
		for (int id: c.columns())
			headers.add(columnNames_[id]);
		List<List<String>> rows = new ArrayList<>();
		for (Profile p: profilesList_) {
			List<String> row = new ArrayList<>();
			for (int id: c.columns())
				row.add(id == 1 ? text_.get(p.hasSetup() ? "button.yes": "button.no"): id == 7 ? text_.get(Boolean.TRUE.equals(p.isFavorite()) ? "button.yes": "button.no"): columnValue(p, id));
			rows.add(row);
		}
		if ("csv".equals(c.kind()))
			return org.dbgl.util.ListTable.csv(uiLocale(), headers, rows);
		String date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, uiLocale()).format(new java.util.Date());
		String title = text_.get("dialog.exportlist.columns.pagetitle");
		return c.html() ? org.dbgl.util.ListTable.html(title, date, headers, rows): org.dbgl.util.ListTable.txt(title, date, headers, rows);
	}

	/**
	 * alpha 49: files of earlier versions that have another place now (diagnostic files in the main folder, the four texts of
	 * the package under their old names): asked once whether to put them in order, with their names; nothing else is touched.
	 */
	private void offerOldFilesCleanup() {
		if (shell_.isDisposed() || settings_.getBooleanValue("gui", "oldfilesasked"))
			return;
		File jar = org.dbgl.util.EditionUpdater.runningJar();
		org.dbgl.util.OldFiles.Found found = org.dbgl.util.OldFiles.find(jar == null ? null: jar.getAbsoluteFile().getParentFile(), FileLocationService.getInstance().getDataDir());
		if (found.isEmpty())
			return; // asked when there is something (after the update that brings the new places)
		settings_.setBooleanValue("gui", "oldfilesasked", true);
		String names = found.all().stream().map(File::getPath).collect(Collectors.joining("\n"));
		if (!Mess_.on(shell_).key("dialog.main.oldfiles", new Object[] {names}).confirmUnwrapped())
			return;
		List<File> failed = org.dbgl.util.OldFiles.clean(found, org.dbgl.util.DosboxLog.logsDir());
		if (!failed.isEmpty())
			Mess_.on(shell_).key("dialog.main.oldfiles.failed", new Object[] {failed.stream().map(File::getPath).collect(Collectors.joining("\n"))}).warning();
	}

	/** alpha 49: what differs between the configurations of two DOSBox versions, as "Compare versions" of the switch window lists it */
	private void doCompareDosboxVersions(DosboxVersion from, DosboxVersion to) {
		try {
			for (DosboxVersion v: new DosboxVersion[] {from, to})
				if (v.getConfiguration().getSectionNames().length == 0)
					v.resetAndLoadConfiguration();
			String title = text_.get("dialog.switchdosbox.compare.title", new Object[] {from.getTitle(), to.getTitle()});
			String report = org.dbgl.util.ProfileReports.compareVersions(from.getConfiguration(), from.getTitle(), to.getConfiguration(), to.getTitle(), text_);
			String base = "dbgl-compare-versions";
			new DifferencesDialog(shell_, title, report, org.dbgl.gui.controls.ReportSave.name(base, "txt", java.time.LocalDateTime.now()), "compareversionsdialog").withImage(ImageService.IMG_ZOOM)
					.withExport("html", text_.get("dialog.report.save.html"), () -> org.dbgl.util.ProfileReports.reportHtml(report, title))
					.withMenuAction(text_.get("dialog.statistics.save.pdf"), () -> org.dbgl.gui.controls.ReportSave.print(shell_, base, () -> org.dbgl.util.ProfileReports.reportHtml(report, title))).open();
		} catch (IOException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/** the web page of the statistics written to the export folder and opened in the browser, where it opens the print window */
	private void printStatistics(String html) {
		try {
			// the browser proposes the title of the page as the name of the PDF file: with date and time, like the other reports
			String name = "dbglstatistics-" + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm"));
			File page = new File(FileLocationService.getInstance().getExportDir(), "dbgl-statistics-print.html");
			// (test 12: a title set by the script was not used; so it is the title of the page itself)
			String printing = html.replaceFirst("<title>[^<]*</title>", "<title>" + name + "</title>").replace("</body>",
				"<script>window.addEventListener('load',function(){window.print();});</script>\n</body>");
			java.nio.file.Files.writeString(page.toPath(), printing, java.nio.charset.StandardCharsets.UTF_8);
			SystemUtils.openForBrowsing(page.getPath(), shell_);
		} catch (IOException | RuntimeException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/** the statistics as a web page (or a CSV table), with the play sessions as they are now */
	private String statisticsAs(boolean html, List<Profile> all, java.util.Locale locale, java.util.Date now) {
		try {
			List<ProfileRepository.PlaySession> sessions = new ProfileRepository().listPlaySessions();
			return html ? org.dbgl.util.ProfileReports.statisticsHtml(all, sessions, text_, locale, now): org.dbgl.util.ProfileReports.statisticsCsv(all, sessions, text_, locale, now);
		} catch (SQLException e) {
			throw new IllegalStateException(e);
		}
	}

	/**
	 * alpha 53: "Database cleanup": first what it does and a backup (on at first), then entries of the same name merged, those
	 * no profile uses removed, and similar ones offered to be merged by hand
	 */
	private void doDatabaseCleanup(Shell parent) {
		File backupDir = org.dbgl.service.BackupService.backupDir();
		Boolean backup = new DatabaseCleanupDialog(parent, backupDir).open();
		if (backup == null)
			return;
		String backupName = null;
		try {
			if (backup) {
				java.nio.file.Files.createDirectories(backupDir.toPath());
				File zip = new File(backupDir, "dbgl-backup-before-cleanup-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmmss").format(new java.util.Date()) + ".zip");
				parent.setCursor(display_.getSystemCursor(SWT.CURSOR_WAIT));
				try {
					org.dbgl.service.BackupService.backup(zip);
				} finally {
					parent.setCursor(null);
				}
				backupName = zip.getPath();
			}
			TitledEntityRepository repo = new TitledEntityRepository();
			int itemsRemoved = repo.cleanup();
			// entries of the same name apart from spaces and case are merged first; similar ones are offered to be merged by
			// hand ("Sierra On-Line" and "Sierra Online"), those merged then go with a second cleanup
			int merged = repo.lastMerged();
			java.util.List<TitledEntityRepository.Similar> similar = repo.similar();
			if (!similar.isEmpty()) {
				Integer byHand = new SimilarEntriesDialog(parent, similar).open();
				if ((byHand != null) && (byHand > 0)) {
					merged += byHand;
					itemsRemoved += repo.cleanup();
				}
			}
			String done = text_.get("dialog.main.notice.databasecleanupok2", new Object[] {merged, itemsRemoved});
			if (backupName != null)
				done += "\n\n" + text_.get("dialog.databasecleanup.backupdone", new Object[] {backupName});
			Mess_.on(parent).txt(done).display();
			if (merged > 0)
				updateProfilesList(getSelectedProfileIds());
		} catch (IOException | SQLException e) {
			Mess_.on(parent).exception(e).warning();
		}
	}

	/** alpha 53: the years to review: this one and the ones before with play sessions (at most 5) */
	private java.util.Map<String, Runnable> yearReviews(List<Profile> all, java.util.Locale locale, int thisYear) {
		java.util.Map<String, Runnable> result = new java.util.LinkedHashMap<>();
		java.util.TreeSet<Integer> years = new java.util.TreeSet<>(java.util.Comparator.reverseOrder());
		years.add(thisYear);
		try {
			for (ProfileRepository.PlaySession s: new ProfileRepository().listPlaySessions())
				years.add(s.started().toInstant().atZone(java.time.ZoneId.systemDefault()).getYear());
		} catch (SQLException e) {
			// this year only
		}
		years.stream().limit(5).forEach(y -> result.put(text_.get("dialog.statistics.yearreview", new Object[] {String.valueOf(y)}), () -> showYearReview(all, locale, y)));
		return result;
	}

	/** alpha 53: the review of a year as a web page in the browser */
	private void showYearReview(List<Profile> all, java.util.Locale locale, int year) {
		try {
			String html = org.dbgl.util.StatisticsExtra.yearReviewHtml(all, new ProfileRepository().listPlaySessions(), text_, locale, year);
			File page = new File(FileLocationService.getInstance().getExportDir(), "dbgl-year-review-" + year + ".html");
			java.nio.file.Files.writeString(page.toPath(), html, java.nio.charset.StandardCharsets.UTF_8);
			SystemUtils.openForBrowsing(page.getPath(), shell_);
		} catch (IOException | SQLException | RuntimeException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/** alpha 53: a game never started, by chance, to be chosen in the list */
	private void pickRandomUnplayed(Shell parent, List<Profile> all) {
		Profile p = org.dbgl.util.StatisticsExtra.randomUnplayed(all.stream().filter(x -> !x.isDisabled()).toList(), new java.util.Random());
		if (p == null) {
			Mess_.on(parent).key("dialog.statistics.random.none").display();
			return;
		}
		String extra = java.util.stream.Stream.of(p.getYear(), p.getGenre()).filter(StringUtils::isNotBlank).collect(java.util.stream.Collectors.joining(", "));
		if (Mess_.on(parent).key("dialog.statistics.random.pick", new Object[] {p.getTitle(), extra.isEmpty() ? "-": extra}).confirm())
			updateProfilesList(java.util.Set.of(p.getId()));
	}

	private void doShowStatistics() {
		try {
			List<Profile> all = new ProfileRepository().list(StringUtils.EMPTY, StringUtils.EMPTY, dbversionsList_);
			// alpha 59: without the disabled ones the user left out; their sessions count for nothing then
			java.util.Map<Integer, ProfileRepository.Disabled> disabled = new ProfileRepository().listDisabled();
			all.removeIf(p -> disabled.containsKey(p.getId()) && disabled.get(p.getId()).noStatistics());
			java.util.Date now = new java.util.Date();
			java.util.Locale locale = java.util.Locale.of(settings_.getValue("locale", "language"), settings_.getValue("locale", "country"));
			// alpha 49: the disk space at the top, in every form of the report
			shell_.setCursor(display_.getSystemCursor(SWT.CURSOR_WAIT));
			List<String> disk;
			try {
				disk = diskSpaceLines(all, locale);
			} finally {
				shell_.setCursor(null);
			}
			org.dbgl.util.ProfileReports.overviewExtra = disk;
			int thisYear = java.time.LocalDate.now().getYear();
			String report = org.dbgl.util.ProfileReports.statistics(all, new ProfileRepository().listPlaySessions(), text_, locale, now);
			new DifferencesDialog(shell_, text_.get("dialog.statistics.title"), report, "dbgl-statistics-" + new java.text.SimpleDateFormat("yyyy-MM-dd_HH-mm").format(now) + ".txt",
					"statisticsdialog").withImage(ImageService.IMG_STATISTICS).withAction("dialog.statistics.cleanremoved", s -> cleanRemovedProfileData(s, all, locale))
					// also as a web page with bars, or as a table for a spreadsheet (the type in the save dialog)
					.withExport("html", text_.get("dialog.statistics.save.html3"), () -> statisticsAs(true, all, locale, now))
					.withExport("csv", text_.get("dialog.statistics.save.csv"), () -> statisticsAs(false, all, locale, now))
					// alpha 49: as PDF: the web page opened in the browser with its print window ("Save as PDF" there), which
					// knows the letters of every language
					.withMenuAction(text_.get("dialog.statistics.save.pdf"), () -> printStatistics(statisticsAs(true, all, locale, now)))
					// alpha 53: the review of this and of last year, a game never started by chance, the cleanup of the lists
					.withButton(text_.get("dialog.statistics.yearreview.button"), yearReviews(all, locale, thisYear))
					.withButton(text_.get("dialog.statistics.random"), java.util.Map.of("", () -> pickRandomUnplayed(shell_, all)))
					.withButton(text_.get("dialog.databasecleanup.button"), java.util.Map.of("", () -> doDatabaseCleanup(shell_))).open();
		} catch (SQLException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/**
	 * Once a day, look on GitHub for newer releases of DOSBox Staging and DOSBox-X than the installed ones, and tell about each
	 * new release once. Nothing is downloaded, the download page can be opened.
	 */
	/**
	 * Check all profiles once in the background after the start (not only those in the list), so the tab 'With problems' opens
	 * without waiting. Profiles are only checked again when their configuration changes.
	 */
	/**
	 * With "ask" (see {@link org.dbgl.util.UnknownAutoexecLines}): before a profile is edited, let the user choose what happens
	 * to the lines of its [autoexec] DBGL does not know. The choice is saved to the configuration file right away. Cancelled,
	 * everything stays as it is and the user is asked again next time.
	 *
	 * @param loaded the profile was read already and is edited as it is (several profiles), else it is read here
	 */
	private void askUnknownAutoexecLines(Profile prof, boolean loaded) {
		if (!org.dbgl.util.UnknownAutoexecLines.ask())
			return;
		try {
			Profile p = loaded ? prof: org.dbgl.model.factory.ProfileFactory.create(prof);
			if (!loaded)
				p.resetAndLoadConfiguration();
			List<org.dbgl.model.conf.Autoexec.UnknownLine> open = org.dbgl.util.UnknownAutoexecLines.undecided(p);
			if (open.isEmpty())
				return;
			List<org.dbgl.util.UnknownAutoexecLines.Decision> decisions = new UnknownLinesDialog(shell_, p.getTitle(), open).open();
			if (decisions == null)
				return;
			org.dbgl.util.UnknownAutoexecLines.decide(p, decisions, true);
			p.saveConfiguration();
		} catch (IOException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/** warning signs in the list, or notes for profiles with hints (each can be turned on in the settings) */
	private boolean markersOn() {
		return settings_.getBooleanValue("gui", "profilewarnings") || settings_.getBooleanValue("gui", "profilehints");
	}

	/** the warning sign, or the note of hints (only if turned on), as known for the profile now */
	private void setMarker(ProfilesList.ProfilesListItem item, Profile prof) {
		// not checked since it changed: as the last check found it, until it was checked again (then set anew)
		List<String> problems = org.dbgl.util.ProfileWarnings.lastKnown(prof), hints = org.dbgl.util.ProfileWarnings.lastKnownHints(prof);
		boolean warning = settings_.getBooleanValue("gui", "profilewarnings") && (problems != null) && !problems.isEmpty();
		boolean hint = settings_.getBooleanValue("gui", "profilehints") && (hints != null) && !hints.isEmpty();
		item.setMarker(warning, warning && org.dbgl.util.ProfileWarnings.confMissing(prof), hint);
	}

	private void checkAllProfilesInBackground() {
		if (!markersOn())
			return;
		List<DosboxVersion> versions = new ArrayList<>(dbversionsList_);
		Thread checker = new Thread(() -> {
			try {
				for (Profile prof: new ProfileRepository().list("", null, versions)) {
					if (display_.isDisposed())
						return;
					if (prof.isDisabled())
						continue;
					org.dbgl.util.ProfileWarnings.check(prof);
					showWarningSign(prof); // also to take a sign away the list still showed from the last check
				}
			} catch (SQLException e) {
				// the list or tab will check them when needed
			}
		}, "DBGL check all profiles");
		checker.setDaemon(true);
		checker.setPriority(Thread.MIN_PRIORITY);
		checker.start();
	}

	/** once a day, if turned on: is a newer version of the Extended Edition out? Each new version is told about once */
	private void checkForEditionUpdateInBackground() {
		String section = org.dbgl.util.EditionUpdateChecker.SECTION;
		if (!settings_.getBooleanValue(section, org.dbgl.util.EditionUpdateChecker.CHECK))
			return;
		String today = java.time.LocalDate.now().toString();
		if (today.equals(settings_.getValue(section, org.dbgl.util.EditionUpdateChecker.CHECKED)))
			return;
		boolean prereleases = settings_.getBooleanValue(section, org.dbgl.util.EditionUpdateChecker.PRERELEASES);
		Thread checker = new Thread(() -> {
			org.dbgl.util.EditionUpdateChecker.Result result = org.dbgl.util.EditionUpdateChecker.check(prereleases);
			if (result.error() != null) {
				System.out.println("Extended Edition update check failed: " + result.error()); // tried again at the next start
				return;
			}
			if (!display_.isDisposed())
				display_.asyncExec(() -> settings_.setValue(section, org.dbgl.util.EditionUpdateChecker.CHECKED, today));
			if ((result.newer() == null) || display_.isDisposed())
				return;
			display_.asyncExec(() -> {
				if (shell_.isDisposed() || result.newer().version().equals(settings_.getValue(section, org.dbgl.util.EditionUpdateChecker.SHOWN)))
					return;
				settings_.setValue(section, org.dbgl.util.EditionUpdateChecker.SHOWN, result.newer().version());
				offerEditionRelease(result.newer());
			});
		}, "Extended Edition update check");
		checker.setDaemon(true);
		checker.start();
	}

	/** Help -> check for updates of the Extended Edition, right now */
	private void doCheckForEditionUpdate() {
		boolean prereleases = settings_.getBooleanValue(org.dbgl.util.EditionUpdateChecker.SECTION, org.dbgl.util.EditionUpdateChecker.PRERELEASES);
		shell_.setCursor(display_.getSystemCursor(SWT.CURSOR_WAIT));
		org.dbgl.util.EditionUpdateChecker.Result result;
		try {
			result = org.dbgl.util.EditionUpdateChecker.check(prereleases);
		} finally {
			shell_.setCursor(null);
		}
		if (result.error() != null)
			Mess_.on(shell_).key("dialog.main.editionupdate.error", new Object[] {result.error()}).warning();
		else if (result.newer() == null)
			Mess_.on(shell_).key("dialog.main.editionupdate.none", new Object[] {Constants.EDITION_NAME, org.dbgl.util.EditionUpdateChecker.readable(Constants.PROGRAM_VERSION)}).display();
		else
			offerEditionRelease(result.newer());
	}

	/**
	 * First start after an update installed with one click: keep its installation archive (in the backup folder, to install it
	 * again if GitHub can no longer be reached) or delete it; the other files of the update are deleted either way (alpha 47).
	 */
	private void cleanUpAfterEditionUpdate() {
		File archive = org.dbgl.util.EditionUpdater.installedArchive();
		if (shell_.isDisposed())
			return;
		if (archive == null) { // alpha 56: cleaned up (now or at an earlier start): its logs belong to the folder "logs"
			org.dbgl.util.EditionUpdater.moveLogs(org.dbgl.util.EditionUpdater.workDir(), org.dbgl.util.DosboxLog.logsDir());
			return;
		}
		boolean keep = org.dbgl.gui.controls.Choice.ask(shell_, text_.get("dialog.main.menu.editionupdate").replace("&", "").replace("...", ""),
			text_.get("dialog.main.editionupdate.keeparchive", new Object[] {Constants.EDITION_NAME, org.dbgl.util.EditionUpdateChecker.readable(Constants.PROGRAM_VERSION),
				archive.getName(), (archive.length() + 512 * 1024) / (1024 * 1024), org.dbgl.service.BackupService.backupDir().getPath()}),
			SWT.ICON_QUESTION, text_.get("dialog.main.editionupdate.keep"), text_.get("dialog.main.editionupdate.delete")) == 0;
		try {
			org.dbgl.util.EditionUpdater.cleanUp(archive, keep);
		} catch (IOException e) {
			Mess_.on(shell_).exception(e).warning();
		}
		org.dbgl.util.EditionUpdater.moveLogs(org.dbgl.util.EditionUpdater.workDir(), org.dbgl.util.DosboxLog.logsDir());
	}

	private void offerEditionRelease(org.dbgl.util.EditionUpdateChecker.Release r) {
		String pre = r.prerelease() ? text_.get("dialog.main.editionupdate.prerelease"): "";
		String title = text_.get("dialog.main.menu.editionupdate").replace("&", "").replace("...", "");
		// buttons as wide as their texts (in a MessageBox of Windows they were cut off, alpha 48); alpha 48: also the changelog
		boolean[] withJava = {false}, askedJava = {false};
		// alpha 57: installed with a package manager (Scoop): updated there; the changelog can be read here
		// alpha 57: an AppImage is one read-only file: the new one is downloaded from the page of the release and started instead
		if ("appimage".equalsIgnoreCase(org.dbgl.util.SystemUtils.PACKAGE_MANAGER)) {
			while (true) {
				int choice = org.dbgl.gui.controls.Choice.ask(shell_, title,
					text_.get("dialog.main.editionupdate.appimage", new Object[] {Constants.EDITION_NAME, r.version(),
						org.dbgl.util.EditionUpdateChecker.readable(Constants.PROGRAM_VERSION), pre, r.url()}).trim(),
					SWT.ICON_INFORMATION, text_.get("dialog.main.editionupdate.page"), text_.get("dialog.main.editionupdate.changelog"), text_.get("button.close"));
				if (choice == 1) {
					showReleaseNotes(r);
					continue;
				}
				if (choice == 0)
					SystemUtils.openForBrowsing(r.url(), shell_);
				return;
			}
		}
		if (org.dbgl.util.SystemUtils.PACKAGE_MANAGER != null) {
			String manager = org.dbgl.util.SystemUtils.PACKAGE_MANAGER;
			String command = "scoop".equalsIgnoreCase(manager) ? "scoop update dbgl-ee": manager;
			while (org.dbgl.gui.controls.Choice.ask(shell_, title,
				text_.get("dialog.main.editionupdate.packagemanager", new Object[] {Constants.EDITION_NAME, r.version(),
					org.dbgl.util.EditionUpdateChecker.readable(Constants.PROGRAM_VERSION), pre, "scoop".equalsIgnoreCase(manager) ? "Scoop": manager, command}).trim(),
				SWT.ICON_INFORMATION, text_.get("button.ok"), text_.get("dialog.main.editionupdate.changelog")) == 1)
				showReleaseNotes(r);
			return;
		}
		while (true) {
			// with one click: download, check, back up, install, start again (when the release has the files for it)
			if (r.installable() && org.dbgl.util.EditionUpdater.canUpdate()) {
				// alpha 52: on request a Java of DBGL's own comes along (Windows, Linux), or the one there is brought up to date
				String javaHas = org.dbgl.util.JavaRuntime.versionIn(org.dbgl.util.JavaRuntime.folder());
				String javaCheck = !org.dbgl.util.JavaRuntime.possible() ? null
						: javaHas == null ? text_.get("dialog.main.editionupdate.javanew", new Object[] {org.dbgl.util.JavaRuntime.FEATURE})
								: text_.get("dialog.main.editionupdate.javaupdate", new Object[] {javaHas, org.dbgl.util.JavaRuntime.FEATURE});
				if (javaCheck != null)
					withJava[0] = withJava[0] || ((javaHas != null) && !askedJava[0]);
				askedJava[0] = true;
				int answer = org.dbgl.gui.controls.Choice.ask(shell_, title,
					text_.get("dialog.main.editionupdate.oneclick2", new Object[] {Constants.EDITION_NAME, r.version(), org.dbgl.util.EditionUpdateChecker.readable(Constants.PROGRAM_VERSION), pre}).trim(),
					SWT.ICON_QUESTION, javaCheck, withJava, text_.get("dialog.main.editionupdate.install"), text_.get("dialog.main.editionupdate.manual"), text_.get("dialog.main.editionupdate.changelog"),
					text_.get("button.cancel"));
				if (answer == 0)
					installEditionUpdate(r, (javaCheck != null) && withJava[0]);
				else if (answer == 1)
					downloadEditionUpdateManually(r);
				else if (answer == 2) {
					showReleaseNotes(r);
					continue;
				}
				return;
			}
			int answer = org.dbgl.gui.controls.Choice.ask(shell_, title,
				text_.get("dialog.main.confirm.editionupdate", new Object[] {Constants.EDITION_NAME, r.version(), org.dbgl.util.EditionUpdateChecker.readable(Constants.PROGRAM_VERSION), pre}).trim(),
				SWT.ICON_QUESTION, text_.get("dialog.main.editionupdate.manual"), text_.get("dialog.main.editionupdate.changelog"), text_.get("button.close"));
			if (answer == 0)
				downloadEditionUpdateManually(r);
			else if (answer == 1) {
				showReleaseNotes(r);
				continue;
			}
			return;
		}
	}

	/** alpha 48: what is new in the release (its text on GitHub), or its page if it has none */
	private void showReleaseNotes(org.dbgl.util.EditionUpdateChecker.Release r) {
		// alpha 52: the changelog of the release as in the menu Help (laid out, in German or English), from the version running on
		String lang = "de".equals(settings_.getValue("locale", "language")) ? "de": "en";
		try {
			String since = org.dbgl.gui.controls.BusyTask.run(shell_, text_.get("dialog.main.editionupdate.changelog.loading"),
				() -> org.dbgl.util.EditionUpdateChecker.changelogSince(r.version(), lang, Constants.PROGRAM_VERSION));
			if (since != null) {
				new DocumentDialog(shell_, text_.get("dialog.main.editionupdate.changelog.title", new Object[] {Constants.EDITION_NAME, org.dbgl.util.EditionUpdateChecker.readable(r.version())}), since,
						ImageService.IMG_LOG).open();
				return;
			}
		} catch (org.dbgl.gui.controls.BusyTask.Cancelled e) {
			return;
		} catch (Exception e) {
			// not there (an older release): its text from GitHub as before
		}
		if (StringUtils.isBlank(r.notes())) {
			SystemUtils.openForBrowsing(r.url(), shell_);
			return;
		}
		String content = org.dbgl.util.EditionUpdateChecker.plainNotes(r.notes()).replace("\n", org.eclipse.swt.widgets.Text.DELIMITER); // alpha 48: without the marks of Markdown
		new DifferencesDialog(shell_, text_.get("dialog.main.editionupdate.changelog.title", new Object[] {Constants.EDITION_NAME, r.version()}), content)
			.withImage(ImageService.IMG_LOG).open();
	}

	/** the user downloads and installs the update: first, if wanted, everything backed up (see installEditionUpdate), then the download page */
	private void downloadEditionUpdateManually(org.dbgl.util.EditionUpdateChecker.Release r) {
		File programDir = org.dbgl.util.EditionUpdater.runningJar() != null ? org.dbgl.util.EditionUpdater.runningJar().getParentFile(): null;
		if (org.dbgl.gui.controls.UpdateBackupQuestion.ask(shell_, new ArrayList<>(dbversionsList_), programDir, Constants.PROGRAM_VERSION,
			true) == org.dbgl.gui.controls.UpdateBackupQuestion.Answer.CANCEL)
			return;
		SystemUtils.openForBrowsing(r.url(), shell_);
	}

	/** alpha 59: a game started by a shortcut runs: the DBGL that waits for its end uses the files the update replaces */
	private boolean gameHoldsDbgl() {
		if (!org.dbgl.util.PendingPlayTime.isGameRunning())
			return false;
		Mess_.on(shell_).key("dialog.main.editionupdate.gameruns").warning();
		return true;
	}

	/** download and check the update, make the backups, then end DBGL: a helper copies the new files and starts DBGL again */
	private void installEditionUpdate(org.dbgl.util.EditionUpdateChecker.Release r, boolean withJava) {
		if (gameHoldsDbgl())
			return;
		// first, if the user wants it: everything backed up, also the DOSBox versions, the program folder and the games
		File programDir = org.dbgl.util.EditionUpdater.runningJar() != null ? org.dbgl.util.EditionUpdater.runningJar().getParentFile(): null;
		org.dbgl.gui.controls.UpdateBackupQuestion.Answer backup = org.dbgl.gui.controls.UpdateBackupQuestion.ask(shell_, new ArrayList<>(dbversionsList_), programDir,
			Constants.PROGRAM_VERSION, false);
		if (backup == org.dbgl.gui.controls.UpdateBackupQuestion.Answer.CANCEL)
			return;
		File fullBackup = backup == org.dbgl.gui.controls.UpdateBackupQuestion.Answer.BACKED_UP ? org.dbgl.gui.controls.UpdateBackupQuestion.lastFile(): null;
		java.util.concurrent.atomic.AtomicInteger progress = new java.util.concurrent.atomic.AtomicInteger();
		org.dbgl.util.EditionUpdater.Prepared prepared;
		try {
			prepared = org.dbgl.gui.controls.BusyTask.run(shell_, text_.get("dialog.main.editionupdate.downloading", new Object[] {r.version()}), progress, 1000,
				() -> org.dbgl.util.EditionUpdater.prepare(r.updateZip(), r.sums(), Constants.PROGRAM_VERSION, r.version(), progress));
		} catch (org.dbgl.gui.controls.BusyTask.Cancelled e) {
			return;
		} catch (Exception e) {
			Mess_.on(shell_).key("dialog.main.editionupdate.failed", new Object[] {org.dbgl.util.EditionUpdateChecker.describe(e)}).exception(e).warning();
			return;
		}
		// alpha 52: the Java of DBGL's own, if wanted and there is a newer one; without it the update goes on all the same
		File newJre = null;
		String javaNote = "";
		if (withJava) {
			try {
				org.dbgl.util.JavaRuntime.Offer offer = org.dbgl.gui.controls.BusyTask.run(shell_, text_.get("dialog.main.editionupdate.javacheck"), org.dbgl.util.JavaRuntime::latest);
				String has = org.dbgl.util.JavaRuntime.versionIn(org.dbgl.util.JavaRuntime.folder());
				if (org.dbgl.util.JavaRuntime.newer(offer.version(), has)) {
					java.util.concurrent.atomic.AtomicInteger javaProgress = new java.util.concurrent.atomic.AtomicInteger();
					newJre = org.dbgl.gui.controls.BusyTask.run(shell_,
						text_.get("dialog.main.editionupdate.javadownloading", new Object[] {offer.version(), Math.max(1, (offer.size() + 512 * 1024) / (1024 * 1024))}), javaProgress, 1000,
						() -> org.dbgl.util.JavaRuntime.prepare(offer, javaProgress));
					javaNote = "\n\n" + text_.get("dialog.main.editionupdate.javaready", new Object[] {offer.version(), org.dbgl.util.JavaRuntime.folder().getPath()});
				} else {
					javaNote = "\n\n" + text_.get("dialog.main.editionupdate.javacurrent", new Object[] {has});
				}
			} catch (org.dbgl.gui.controls.BusyTask.Cancelled e) {
				newJre = null;
				javaNote = "\n\n" + text_.get("dialog.main.editionupdate.javaskipped");
			} catch (Exception e) {
				newJre = null;
				Mess_.on(shell_).key("dialog.main.editionupdate.javafailed", new Object[] {org.dbgl.util.EditionUpdateChecker.describe(e)}).exception(e).warning();
				javaNote = "\n\n" + text_.get("dialog.main.editionupdate.javaskipped");
			}
		}
		// one empty line between the backups (alpha 48)
		String backups = "\n" + prepared.programBackup().getPath() + (fullBackup != null ? "\n\n" + fullBackup.getPath(): "");
		if (!Mess_.on(shell_).txt(text_.get("dialog.main.editionupdate.ready", new Object[] {r.version(), prepared.dataBackup().getPath(), backups}) + javaNote).confirm())
			return;
		if (gameHoldsDbgl())
			return;
		if (!org.dbgl.util.EditionUpdater.launchInstaller(prepared, newJre)) {
			Mess_.on(shell_).key("dialog.main.editionupdate.failed", new Object[] {"installer"}).warning();
			return;
		}
		shell_.close();
	}

	/**
	 * Alpha 50: play time, starts, new and changed files (saved games, screenshots) of a USB stick made by the assistant come
	 * into this installation, after a preview. A file changed on both sides is not touched; a file that is replaced is kept.
	 */
	private void doStickReturn() {
		org.eclipse.swt.widgets.DirectoryDialog dialog = new org.eclipse.swt.widgets.DirectoryDialog(shell_);
		dialog.setMessage(text_.get("dialog.stickreturn.choose"));
		String chosen = dialog.open();
		if (chosen == null)
			return;
		File stick = new File(chosen);
		if (!org.dbgl.util.StickReturn.isStick(stick) && org.dbgl.util.StickReturn.isStick(new File(stick, "DBGL")))
			stick = new File(stick, "DBGL"); // the drive or the folder above was chosen
		if (!org.dbgl.util.StickReturn.isStick(stick)) {
			Mess_.on(shell_).key("dialog.stickreturn.nomanifest").warning();
			return;
		}
		File dataDir = FileLocationService.getInstance().getDataDir();
		org.dbgl.util.StickReturn.Plan plan;
		java.util.Map<File, String> gameFolders = new java.util.HashMap<>();
		shell_.setCursor(display_.getSystemCursor(SWT.CURSOR_WAIT));
		try {
			if (stick.getCanonicalFile().equals(new File(".").getCanonicalFile()) || stick.getCanonicalFile().equals(dataDir.getCanonicalFile())) {
				Mess_.on(shell_).key("dialog.stickreturn.same").warning();
				return;
			}
			java.util.Map<Integer, String> here = new java.util.HashMap<>();
			java.util.Set<Integer> onStick = org.dbgl.util.StickReturn.profilesOf(stick);
			for (Profile p: new ProfileRepository().list(StringUtils.EMPTY, null, dbversionsList_)) {
				here.put(p.getId(), p.getTitle());
				if (!onStick.contains(p.getId()))
					continue;
				// alpha 50: the folders of the games that went along, so the preview can tell which file belongs to which game
				try {
					gameFolders.merge(p.getCanonicalCaptures(), p.getTitle(), (a, b) -> a.equals(b) ? a: a + " / " + b);
					p.resetAndLoadConfiguration();
					File folder = org.dbgl.util.ExtrasFinder.gameFolder(p);
					if (folder != null)
						gameFolders.merge(folder.getCanonicalFile(), p.getTitle(), (a, b) -> a.equals(b) ? a: a + " / " + b);
				} catch (IOException | RuntimeException e) {
					// its files are listed without a game then
				}
			}
			// alpha 54: comparing the files can take a while (a large game on a slow stick): in the background, with a window that
			// says so and can cancel, instead of DBGL not reacting
			File from = stick;
			java.util.concurrent.atomic.AtomicBoolean stop = new java.util.concurrent.atomic.AtomicBoolean();
			try {
				plan = org.dbgl.gui.controls.BusyTask.run(shell_, text_.get("dialog.stickreturn.comparing"),
					() -> org.dbgl.util.StickReturn.plan(from, here, dataDir, FileLocationService.getInstance().getDosroot(), stop::get));
			} catch (org.dbgl.gui.controls.BusyTask.Cancelled e) {
				stop.set(true);
				return;
			}
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning();
			return;
		} finally {
			shell_.setCursor(null);
		}
		String noState = plan.stateThere() ? StringUtils.EMPTY: "\n\n" + text_.get("dialog.stickreturn.nostate");
		if (plan.isEmpty() && plan.gone().isEmpty()) {
			Mess_.on(shell_).txt(text_.get("dialog.stickreturn.nothing") + noState).display();
			return;
		}
		// alpha 50: a preview of its own: the kinds in colors, a box before each line - only what is ticked is taken over
		String info = text_.get("dialog.stickreturn.info2", new Object[] {stick.getPath(), text_.toString(new java.util.Date(plan.created()))}) + noState;
		plan = org.dbgl.gui.controls.StickReturnPreview.open(shell_, info, plan, gameFolders, dataDir, FileLocationService.getInstance().getDosroot(), uiLocale());
		if (plan == null)
			return;
		// asked once more, with the numbers, before anything is changed
		if (!Mess_.on(shell_).key("dialog.stickreturn.confirm", new Object[] {plan.files().size(), plan.stats().size()}).confirm())
			return;
		File backup = new File(org.dbgl.service.BackupService.backupDir(), "stick-return-" + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")));
		List<File> failed;
		List<Integer> taken = new ArrayList<>();
		shell_.setCursor(display_.getSystemCursor(SWT.CURSOR_WAIT));
		try {
			failed = org.dbgl.util.StickReturn.copy(plan, backup);
			ProfileRepository repo = new ProfileRepository();
			for (org.dbgl.util.StickReturn.StatChange s: plan.stats()) {
				repo.addRuns(s.id(), s.runs(), s.lastRun());
				// as play sessions that end when it was last played on the stick; a session holds 30 days at most
				long end = s.lastRun() > 0 ? s.lastRun(): System.currentTimeMillis();
				for (long left = s.seconds(); left > 0; left -= ProfileRepository.MAX_SESSION_SECONDS) {
					long part = Math.min(left, ProfileRepository.MAX_SESSION_SECONDS);
					repo.addPlayTime(s.id(), end - (left * 1000), part);
				}
				taken.add(s.id());
				org.dbgl.util.StickReturn.remember(plan, dataDir, taken); // after each profile: what is in is never added again
			}
		} catch (SQLException | IOException e) {
			Mess_.on(shell_).exception(e).warning();
			return;
		} finally {
			shell_.setCursor(null);
			updateProfilesList(getSelectedProfileIds());
			displayProfileInformation(true);
		}
		StringBuilder done = new StringBuilder(text_.get("dialog.stickreturn.done", new Object[] {plan.files().size() - failed.size(), taken.size()}));
		if (backup.isDirectory())
			done.append("\n\n").append(text_.get("dialog.stickreturn.kept", new Object[] {backup.getPath()}));
		if (!failed.isEmpty())
			done.append("\n\n").append(text_.get("dialog.stickreturn.failed", new Object[] {failed.stream().limit(15).map(File::getPath).collect(Collectors.joining("\n")) + (failed.size() > 15 ? "\n...": "")}));
		if (failed.isEmpty())
			Mess_.on(shell_).txt(done.toString()).display();
		else
			Mess_.on(shell_).txt(done.toString()).warning();
		moveSavestates(false); // alpha 56: save states from a stick of an earlier version came to the earlier place
	}

	/** the preview of what comes back from a stick: "+" new, ">" replaces, "!" not touched */
	private void doRewriteDosboxConf(DosboxVersion dbversion) {
		File conf = dbversion.getConfigurationCanonicalFile();
		if (!FilesUtils.isReadableFile(conf) || !FilesUtils.isReadableFile(dbversion.getCanonicalExecutable())) {
			List<org.dbgl.util.ProfileChecks.Problem> problems = org.dbgl.util.ProfileChecks.checkDosboxVersion(dbversion);
			if (!problems.isEmpty())
				Mess_.on(shell_).txt(text_.get("dialog.checkprofiles." + problems.get(0).key(), problems.get(0).args())).warning();
			return;
		}
		String written = StringUtils.defaultIfEmpty(DosboxVersionDetector.versionOfConf(conf), "?");
		if (!Mess_.on(shell_).key("dialog.main.dosboxversion.rewriteconf.confirm", new Object[] {conf.getPath(), written, dbversion.getFamily() + " " + dbversion.getVersion()}).confirm())
			return;
		shell_.setCursor(display_.getSystemCursor(SWT.CURSOR_WAIT));
		try {
			ExecuteUtils.recreateDosboxConf(dbversion);
			dbversion.resetAndLoadConfiguration();
		} catch (IOException e) {
			Mess_.on(shell_).exception(e).warning();
			return;
		} finally {
			shell_.setCursor(null);
		}
		updateDosboxVersionList(dbversion);
		Mess_.on(shell_).key("dialog.main.dosboxversion.rewriteconf.done", new Object[] {conf.getName() + ".bak"}).display();
	}

	/** @return true if the configuration file of the DOSBox version says it was written by this very version */
	private static boolean confIsFrom(DosboxVersion v) {
		String written = DosboxVersionDetector.versionOfConf(v.getConfigurationCanonicalFile());
		boolean same = (written != null) && (DosboxUpdateChecker.compareVersions(releaseOf(written), releaseOf(v.getVersion())) == 0);
		System.out.println("dosbox.conf of " + v.getTitle() + " written by " + written + ", executable " + v.getVersion() + (same ? ": kept": ": may be written again"));
		return same;
	}

	/** the release number only, e.g. "0.83.0-abc123" or "0.83.0 (git)" -> "0.83.0", "2026.10.01 SDL2" -> "2026.10.01" */
	private static String releaseOf(String version) {
		java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\d+(?:\\.\\d+)*").matcher(version);
		return m.find() ? m.group(): version;
	}

	private void checkForDosboxUpdatesInBackground() {
		String today = java.time.LocalDate.now().toString();
		if (today.equals(settings_.getValue("gui", "updatechecked")))
			return;
		settings_.setValue("gui", "updatechecked", today);
		List<DosboxVersion> versions = new ArrayList<>(dbversionsList_);
		Thread checker = new Thread(() -> {
			// what is really installed: the version of the executable, which may be newer than the entry (e.g. Staging 0.83 entered
			// as 0.82.2 under DBGL 0.100 beta 17, corrected at this start in parallel)
			java.util.Map<String, String> installed = new java.util.HashMap<>();
			for (DosboxVersion v: versions) {
				DosboxVersionDetector.Result r = DosboxVersionDetector.detectCached(v.getCanonicalExecutable(), v.getCwd());
				String family = r != null ? r.family_: v.getFamily(), version = r != null ? r.version_: v.getVersion();
				installed.merge(family, version, (a, b) -> DosboxUpdateChecker.compareVersions(a, b) >= 0 ? a: b);
			}
			// alpha 52: ScummVM too, when it is entered: its version from its scummvm.ini (it is not started for it)
			String scummvm = !settings_.getBooleanValue("gui", org.dbgl.util.Scummvm.SETTING) ? null: versions.stream().filter(org.dbgl.util.Scummvm::is).map(org.dbgl.util.Scummvm::installedVersion).filter(java.util.Objects::nonNull).findFirst().orElse(null);
			boolean dosbox = installed.containsKey(SettingsService.STAGING_DOSBOX_FAM.title_) || installed.containsKey(SettingsService.DOSBOX_X_DOSBOX_FAM.title_);
			if (!dosbox && (scummvm == null))
				return; // only for the DOSBox families in use
			List<DosboxUpdateChecker.Release> newer = new ArrayList<>(dosbox ? DosboxUpdateChecker.latestReleases().stream()
					.filter(r -> installed.containsKey(r.family()) && (DosboxUpdateChecker.compareVersions(r.version(), installed.get(r.family())) > 0)).toList(): List.of());
			if (scummvm != null) {
				DosboxUpdateChecker.Release latest = DosboxUpdateChecker.latestScummvm();
				if ((latest != null) && (DosboxUpdateChecker.compareVersions(latest.version(), scummvm) > 0)) {
					newer.add(DosboxUpdateChecker.withScummvmDownload(latest)); // alpha 54 (TEST16): on Windows to download and set up
					installed.put(latest.family(), scummvm);
				}
			}
			if (newer.isEmpty() || display_.isDisposed())
				return;
			display_.asyncExec(() -> {
				if (shell_.isDisposed())
					return;
				String shown = StringUtils.defaultString(settings_.getValue("gui", "updatenoticeshown"));
				for (DosboxUpdateChecker.Release r: newer) {
					String id = r.family() + ' ' + r.version();
					if (shown.contains(id))
						continue;
					shown = (shown + ';' + id).replaceFirst("^;", "");
					settings_.setValue("gui", "updatenoticeshown", shown);
					String question = text_.get("dialog.main.confirm.dosboxupdate", new Object[] {r.family(), r.version(), installed.get(r.family())});
					if (org.dbgl.util.Scummvm.FAMILY.equals(r.family()) && r.assets().isEmpty()) { // installed with its own installer: only its page
						if (Mess_.on(shell_).txt(question).confirm())
							SystemUtils.openForBrowsing(r.url(), getParent());
					} else
						offerDosboxRelease(r, question);
				}
			});
		}, "DOSBox update check");
		checker.setDaemon(true);
		checker.start();
	}

	/** menu DOSBox -> download: the latest releases of DOSBox Staging and DOSBox-X */
	private void doDownloadDosbox() {
		shell_.setCursor(display_.getSystemCursor(SWT.CURSOR_WAIT));
		boolean withScummvm = settings_.getBooleanValue("gui", org.dbgl.util.Scummvm.SETTING);
		Thread fetcher = new Thread(() -> {
			List<DosboxUpdateChecker.Release> releases = new ArrayList<>(DosboxUpdateChecker.latestReleases());
			// alpha 54 (TEST16): ScummVM too while it is on (on Windows its portable ZIP, elsewhere its page)
			if (withScummvm) {
				DosboxUpdateChecker.Release scummvm = DosboxUpdateChecker.withScummvmDownload(DosboxUpdateChecker.latestScummvm());
				if (scummvm != null)
					releases.add(scummvm);
			}
			// alpha 49: the windows open when the list has come, after the menu entry is done: they get its symbol all the same
			display_.asyncExec(org.dbgl.gui.abstractdialog.BaseDialog.withWindowImage(ImageService.IMG_IMPORT, () -> {
				if (shell_.isDisposed())
					return;
				shell_.setCursor(null);
				if (releases.isEmpty()) {
					Mess_.on(shell_).key("dialog.main.notice.noreleases").warning();
					return;
				}
				// alpha 49: one window with all versions, which are new, and the folder the files end up in (before: a question per
				// version, and the folder was only known afterwards)
				java.util.function.Predicate<DosboxUpdateChecker.Release> present = r -> dbversionsList_.stream()
						.anyMatch(v -> v.getFamily().equals(r.family()) && (DosboxUpdateChecker.compareVersions(v.getVersion(), r.version()) >= 0));
				if (releases.stream().allMatch(present)) { // nothing new: said, and asked whether to go on at all
					String names = releases.stream().map(r -> r.family() + " " + r.version()).collect(Collectors.joining(", "));
					if (!Mess_.on(shell_).key("dialog.dosboxdownload.uptodate", new Object[] {names}).confirm())
						return;
				}
				org.dbgl.gui.controls.DosboxDownload.Choice choice = org.dbgl.gui.controls.DosboxDownload.open(shell_, releases, present, FileLocationService.getInstance().getDosboxDir(), dbversionsList_);
				if (choice == null)
					return;
				String[] asset = choice.asset();
				if (((asset.length < 3) || StringUtils.isBlank(asset[2])) && !Mess_.on(shell_).key("dialog.main.confirm.nochecksum", new Object[] {asset[0]}).confirm())
					return;
				installDosboxRelease(choice.release(), asset, choice.dir(), choice.from());
			}));
		}, "DOSBox releases");
		fetcher.setDaemon(true);
		fetcher.start();
	}

	/**
	 * Ask what to do with a release: download and set up (when there is a build for this computer), open the download page, or
	 * nothing.
	 *
	 * @return true if the user chose to download or to open the page
	 */
	private boolean offerDosboxRelease(DosboxUpdateChecker.Release r, String question) {
		String[] asset = org.dbgl.util.DosboxInstaller.chooseAsset(r.assets(), SystemUtils.IS_WINDOWS, SystemUtils.IS_LINUX, System.getProperty("os.arch").toLowerCase().contains("aarch64") || System.getProperty("os.arch").toLowerCase().contains("arm"));
		// alpha 49: asked with DBGL's own window, which is dark in the dark mode
		int answer = Mess_.on(shell_)
				.txt(question + "\n\n" + (asset != null ? text_.get("dialog.main.confirm.dosboxrelease.install", new Object[] {asset[0]}): text_.get("dialog.main.confirm.dosboxrelease.page")))
				.choose(SWT.ICON_QUESTION | (asset != null ? SWT.YES | SWT.NO | SWT.CANCEL: SWT.YES | SWT.NO), text_.get("dialog.main.title.dosboxrelease", new Object[] {r.family(), r.version()}));
		if ((asset != null) && (answer == SWT.YES)) {
			// several builds fit (e.g. DOSBox-X: Visual Studio or MinGW, SDL1 or SDL2): let the user pick, the recommended one first
			boolean arm = System.getProperty("os.arch").toLowerCase().contains("aarch64") || System.getProperty("os.arch").toLowerCase().contains("arm");
			List<String[]> candidates = org.dbgl.util.DosboxInstaller.candidates(r.assets(), SystemUtils.IS_WINDOWS, SystemUtils.IS_LINUX, arm);
			if (candidates.size() > 1) {
				List<String> names = new ArrayList<>();
				for (int i = 0; i < candidates.size(); i++)
					names.add(org.dbgl.gui.controls.DosboxDownload.buildLabel(candidates.get(i), i == 0, text_));
				Integer pick = new ChoiceDialog(shell_, text_.get("dialog.main.title.dosboxrelease", new Object[] {r.family(), r.version()}),
					text_.get("dialog.main.notice.choosebuild"), names).open();
				if (pick == null)
					return false;
				asset = candidates.get(pick);
			}
			if (((asset.length < 3) || StringUtils.isBlank(asset[2])) && !Mess_.on(shell_).key("dialog.main.confirm.nochecksum", new Object[] {asset[0]}).confirm())
				return false;
			// alpha 61: it can take over from the version before it, if there is one of its kind
			installDosboxRelease(r, asset, null, org.dbgl.util.DosboxHandover.sources(r.family(), r.version(), null, dbversionsList_).stream().filter(v -> r.family().equalsIgnoreCase(v.getFamily())).findFirst().orElse(null));
			return true;
		}
		if (((asset != null) && (answer == SWT.NO)) || ((asset == null) && (answer == SWT.YES))) {
			SystemUtils.openForBrowsing(r.url(), getParent());
			return true;
		}
		return false;
	}

	/** download and unpack a release into the DOSBox folder, then add it with the DOSBox version dialog */
	private void installDosboxRelease(DosboxUpdateChecker.Release r, String[] asset, File chosenDir, DosboxVersion from) {
		// alpha 49: every window of the download with the symbol of its menu entry, also the progress and what is said at the end
		org.dbgl.gui.abstractdialog.BaseDialog.withWindowImage(ImageService.IMG_IMPORT, () -> installDosboxReleaseNow(r, asset, chosenDir, from)).run();
	}

	private void installDosboxReleaseNow(DosboxUpdateChecker.Release r, String[] asset, File chosenDir, DosboxVersion from) {
		// where to: a sub folder named after the release in the folder the user picks (DBGL's DOSBox folder by default)
		String folderName = org.dbgl.util.DosboxInstaller.folderName(r.family(), r.version());
		File wanted = chosenDir; // alpha 49: chosen in the download window already
		if (wanted == null) {
			DirectoryDialog dirDialog = new DirectoryDialog(shell_);
			dirDialog.setText(text_.get("dialog.main.title.dosboxrelease", new Object[] {r.family(), r.version()}));
			dirDialog.setMessage(text_.get("dialog.main.notice.choosedosboxdir", new Object[] {r.family() + " " + r.version(), folderName}));
			dirDialog.setFilterPath(FileLocationService.getInstance().getDosboxDir().getAbsolutePath());
			String chosen = dirDialog.open();
			if (chosen == null)
				return;
			wanted = org.dbgl.gui.controls.DosboxDownload.targetDir(chosen, r);
		}
		final File targetDir = wanted;
		boolean overwrite = false;
		if (org.dbgl.util.DosboxInstaller.hasContent(targetDir)) {
			int answer = Mess_.on(shell_).key("dialog.main.confirm.dosboxdirexists", new Object[] {targetDir.getPath()}).choose(SWT.ICON_WARNING | SWT.YES | SWT.NO | SWT.CANCEL,
				text_.get("dialog.main.title.dosboxrelease", new Object[] {r.family(), r.version()}));
			if (answer == SWT.CANCEL)
				return;
			overwrite = answer == SWT.YES;
		}
		final boolean replaceFiles = overwrite;
		Shell progressShell = new Shell(shell_, SWT.APPLICATION_MODAL | SWT.TITLE | SWT.BORDER);
		progressShell.setText(text_.get("dialog.main.title.dosboxrelease", new Object[] {r.family(), r.version()}));
		progressShell.setLayout(new GridLayout());
		Label label = new Label(progressShell, SWT.NONE);
		label.setText(text_.get("dialog.main.notice.downloading", new Object[] {asset[0]}));
		label.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		ProgressBar bar = new ProgressBar(progressShell, SWT.HORIZONTAL);
		bar.setMaximum(100);
		bar.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		java.util.concurrent.atomic.AtomicBoolean cancelled = new java.util.concurrent.atomic.AtomicBoolean();
		Button cancelButton = new Button(progressShell, SWT.PUSH);
		cancelButton.setText(text_.get("button.cancel"));
		cancelButton.setLayoutData(new GridData(SWT.END, SWT.CENTER, false, false));
		cancelButton.addListener(SWT.Selection, e -> {
			cancelled.set(true);
			cancelButton.setEnabled(false);
		});
		progressShell.addListener(SWT.Close, e -> cancelled.set(true));
		DarkTheme.window(progressShell); // alpha 49: dark in the dark mode
		org.dbgl.gui.abstractdialog.BaseDialog.inheritWindowImage(progressShell, shell_);
		progressShell.setSize(480, 150);
		progressShell.setLocation(shell_.getBounds().x + (shell_.getBounds().width - 480) / 2, shell_.getBounds().y + (shell_.getBounds().height - 150) / 2);
		progressShell.open();
		Thread worker = new Thread(() -> {
			File archive = null;
			Exception failure = null;
			File exe = null;
			try {
				archive = File.createTempFile("dbgl-dosbox-", "-" + asset[0]);
				org.dbgl.util.DosboxInstaller.download(asset[1], archive, percent -> display_.asyncExec(() -> {
					if (!bar.isDisposed())
						bar.setSelection(Math.max(0, percent));
				}), cancelled::get);
				// the checksum GitHub publishes: an incomplete or changed file is not unpacked
				if ((asset.length > 2) && org.dbgl.util.DosboxInstaller.verify(archive, asset[2]))
					System.out.println("SHA-256 verified: " + asset[0]);
				display_.asyncExec(() -> {
					if (!label.isDisposed())
						label.setText(text_.get("dialog.main.notice.unpacking", new Object[] {targetDir.getPath()}));
				});
				org.dbgl.util.DosboxInstaller.unpack(archive, targetDir, replaceFiles);
				exe = org.dbgl.util.DosboxInstaller.findExecutable(targetDir, org.dbgl.util.DosboxInstaller.executableNames(r.family()));
				if (exe == null)
					exe = org.dbgl.util.DosboxInstaller.findExecutable(targetDir);
			} catch (Exception e) {
				failure = e;
			} finally {
				if (archive != null)
					archive.delete();
			}
			Exception error = failure;
			File executable = exe;
			display_.asyncExec(org.dbgl.gui.abstractdialog.BaseDialog.withWindowImage(ImageService.IMG_IMPORT, () -> {
				if (!progressShell.isDisposed())
					progressShell.dispose();
				if (shell_.isDisposed())
					return;
				if (error instanceof org.dbgl.util.DosboxInstaller.CancelledException) {
					Mess_.on(shell_).key("dialog.main.notice.downloadcancelled").display();
					return;
				}
				if (error != null) {
					Mess_.on(shell_).key("dialog.main.error.dosboxinstall", new Object[] {r.family() + " " + r.version(), error.toString()}).exception(error).warning();
					return;
				}
				if (executable == null) {
					Mess_.on(shell_).key("dialog.main.error.dosboxinstall", new Object[] {r.family() + " " + r.version(), targetDir.getPath()}).warning();
					SystemUtils.openForBrowsing(targetDir.getPath(), getParent());
					return;
				}
				if (org.dbgl.util.Scummvm.FAMILY.equals(r.family())) { // alpha 54 (TEST16)
					enterDownloadedScummvm(r, executable);
					return;
				}
				// the executable with its full path unless it has the default name (e.g. dosbox-x.exe), and the configuration file
				// name DOSBox itself uses (dosbox-x.conf for DOSBox-X)
				String exePath = executable.getName().equalsIgnoreCase(FileLocationService.DOSBOX_EXE_STRING) ? StringUtils.EMPTY: executable.getAbsolutePath();
				File confFile = new File(executable.getParentFile(), org.dbgl.util.DosboxInstaller.configurationName(r.family()));
				DosboxVersion fresh = DosboxVersionFactory.create(r.family() + " " + r.version(), r.family(), r.version(), BaseRepository.findDefault(dbversionsList_) == null, true, false, null,
					executable.getParentFile().getAbsolutePath(), exePath, StringUtils.EMPTY, confFile.getAbsolutePath());
				DosboxVersion added = new EditDosboxVersionDialog(shell_, BaseRepository.findDefault(dbversionsList_) == null, fresh).open();
				if (added != null) {
					updateDosboxVersionList(added);
					if (from != null)
						handOver(from, added);
					else if (!profilesList_.isEmpty() && Mess_.on(shell_).key("dialog.main.confirm.switchtonewdosbox", new Object[] {added.getTitle()}).confirm()
							&& Boolean.TRUE.equals(new SwitchDosboxVersionDialog(shell_).open())) {
						updateProfilesList(getSelectedProfileIds());
						displayProfileInformation(false);
					}
				}
			}));
		}, "DOSBox download");
		worker.setDaemon(true);
		worker.start();
	}

	/**
	 * alpha 61: the settings, the files and the profiles of an older DOSBox version for a newer one, in one window
	 *
	 * @param from the version chosen for it from the start, or null for the likely one
	 */
	private void handOver(DosboxVersion from, DosboxVersion to) {
		DosboxVersion target = dbversionsList_.stream().filter(v -> v.getId() == to.getId()).findFirst().orElse(to);
		try {
			java.util.Map<Integer, Long> used = new ProfileRepository().list("", null, dbversionsList_).stream().filter(p -> p.getDosboxVersion() != null)
					.collect(Collectors.groupingBy(p -> p.getDosboxVersion().getId(), Collectors.counting()));
			org.dbgl.gui.controls.DosboxHandoverDialog.Result result = org.dbgl.gui.controls.DosboxHandoverDialog.open(shell_, target, from, dbversionsList_, v -> used.getOrDefault(v.getId(), 0L),
				v -> templatesList_.stream().filter(t -> (t.getDosboxVersion() != null) && (t.getDosboxVersion().getId() == v.getId())).count());
			if (result == null)
				return;
			StringBuilder said = new StringBuilder(result.said());
			if (result.asDefault()) {
				target.setDefault(true);
				new DosboxVersionRepository().update(target);
				said.append("\n- ").append(text_.get("dialog.dosboxhandover.done.default"));
			}
			updateDosboxVersionList(target); // read again from the file that was written
			if (result.profiles() && Boolean.TRUE.equals(new SwitchDosboxVersionDialog(shell_).withVersions(result.from().getId(), target.getId()).open())) {
				long left = new ProfileRepository().list("", null, dbversionsList_).stream().filter(p -> (p.getDosboxVersion() != null) && (p.getDosboxVersion().getId() == result.from().getId())).count();
				int moved = movePathsOfProfiles(result.from(), target);
				said.append("\n- ").append(text_.get("dialog.dosboxhandover.done.profiles", new Object[] {used.getOrDefault(result.from().getId(), 0L) - left}));
				if (moved > 0)
					said.append("\n- ").append(text_.get("dialog.dosboxhandover.done.paths", new Object[] {moved}));
			}
			if (result.templates())
				said.append("\n- ").append(text_.get("dialog.dosboxhandover.done.templates", new Object[] {switchTemplates(result.from(), target)}));
			updateProfilesList(getSelectedProfileIds());
			displayProfileInformation(false);
			if (!said.isEmpty())
				Mess_.on(shell_).key("dialog.dosboxhandover.done", new Object[] {target.getTitle(), said.toString().strip(), result.from().getTitle()}).display();
		} catch (SQLException | IOException | RuntimeException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/** alpha 61: the templates of a DOSBox version switched to another one, as the editor of templates does it; each file is kept as ".bak" */
	private int switchTemplates(DosboxVersion from, DosboxVersion to) throws SQLException, IOException {
		DosboxVersion target = dbversionsList_.stream().filter(v -> v.getId() == to.getId()).findFirst().orElse(to);
		File oldDir = org.dbgl.util.DosboxHandover.folder(from), newDir = org.dbgl.util.DosboxHandover.folder(to), dosroot = FileLocationService.getInstance().getDosroot();
		int switched = 0;
		for (Template t: new TemplateRepository().listAll(dbversionsList_)) {
			if ((t.getDosboxVersion() == null) || (t.getDosboxVersion().getId() != from.getId()))
				continue;
			File conf = t.getConfigurationCanonicalFile();
			if (conf.isFile())
				java.nio.file.Files.copy(conf.toPath(), new File(conf.getPath() + ".bak").toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			t.resetAndLoadConfiguration();
			t.switchToDosboxVersion(target);
			new TemplateRepository().update(t);
			if (conf.isFile() && (oldDir != null) && (newDir != null) && !oldDir.equals(newDir)) {
				String text = org.dbgl.util.ConfTakeover.read(conf), now = org.dbgl.util.DosboxHandover.movePaths(text, oldDir, newDir, dosroot);
				if (!now.equals(text))
					java.nio.file.Files.write(conf.toPath(), now.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
			}
			switched++;
		}
		int shown = templateTable_.getSelectionIndex();
		updateTemplateList((shown >= 0) && (shown < templatesList_.size()) ? templatesList_.get(shown): new TemplateRepository().listAll(dbversionsList_).stream().findFirst().orElseThrow());
		return switched;
	}

	/** alpha 61: profiles that name a ROM, SoundFont or shader in the folder of the old DOSBox: the one in the new folder, if it is there */
	private int movePathsOfProfiles(DosboxVersion from, DosboxVersion to) throws SQLException, IOException {
		File oldDir = org.dbgl.util.DosboxHandover.folder(from), newDir = org.dbgl.util.DosboxHandover.folder(to), dosroot = FileLocationService.getInstance().getDosroot();
		int moved = 0;
		if ((oldDir == null) || (newDir == null) || oldDir.equals(newDir))
			return moved;
		for (Profile p: new ProfileRepository().list("", null, dbversionsList_)) {
			File conf = p.getConfigurationCanonicalFile();
			if ((p.getDosboxVersion() == null) || (p.getDosboxVersion().getId() != to.getId()) || !conf.isFile())
				continue;
			String text = org.dbgl.util.ConfTakeover.read(conf), now = org.dbgl.util.DosboxHandover.movePaths(text, oldDir, newDir, dosroot);
			if (now.equals(text))
				continue;
			byte[] before = org.dbgl.util.ProfileHistory.read(p);
			java.nio.file.Files.write(conf.toPath(), now.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
			org.dbgl.util.ProfileHistory.recordIfChanged(p, before);
			moved++;
		}
		return moved;
	}

	/**
	 * alpha 54 (TEST16): a ScummVM downloaded: the ScummVM entered so far now starts this one (its games and profiles stay, its
	 * scummvm.ini is the one of the user as before), else it is entered new
	 */
	private void enterDownloadedScummvm(DosboxUpdateChecker.Release r, File executable) {
		try {
			DosboxVersion entered = dbversionsList_.stream().filter(org.dbgl.util.Scummvm::is).findFirst().orElse(null);
			if (entered != null) {
				if (!Mess_.on(shell_).key("dialog.main.confirm.scummvmdownloaded", new Object[] {r.version(), entered.getTitle()}).confirm())
					return;
				entered.setPath(executable.getParent());
				entered.setExe(executable.getPath());
				entered.setVersion(r.version());
				new DosboxVersionRepository().update(entered);
				updateDosboxVersionList(entered);
			} else {
				File conf = org.dbgl.util.Scummvm.versionConf(FileLocationService.getInstance().getDataDir());
				DosboxVersion added = new DosboxVersionRepository().add(DosboxVersionFactory.create(org.dbgl.util.Scummvm.FAMILY, org.dbgl.util.Scummvm.FAMILY, r.version(), false, false, false,
					null, executable.getParent(), executable.getPath(), "", conf.getPath()));
				updateDosboxVersionList(added);
			}
			Mess_.on(shell_).key("dialog.main.notice.scummvmentered", new Object[] {r.version()}).display();
		} catch (IOException | SQLException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/** alpha 50: the window with the logs of the DOSBox output of the profiles and the diagnostic files of DBGL */
	private final SelectionAdapter manageLogsAdapter = new SelectionAdapter() {
		@Override
		public void widgetSelected(SelectionEvent event) {
			org.dbgl.gui.controls.LogManager.open(shell_, uiLocale(), (parent, entry) -> {
				if (entry.file().getName().toLowerCase().endsWith(".zip")) { // alpha 51: the pictures of the windows: nothing to read
					SystemUtils.openDirForViewing(entry.file().getParentFile(), parent);
					return;
				}
				try {
					String content = org.dbgl.util.DosboxLog.read(entry.file(), 2_000_000).replace("\r\n", "\n").replace("\n", org.eclipse.swt.widgets.Text.DELIMITER);
					new DifferencesDialog(parent, (entry.profile().isEmpty() ? "DBGL": entry.profile()) + " - " + entry.file().getName(), content, entry.file().getName(), "lastlogdialog")
							.withImage(ImageService.IMG_LOG).open();
				} catch (IOException e) {
					Mess_.on(parent).exception(e).warning();
				}
			}, MainWindow.this::doWindowTour);
		}
	};

	/** alpha 49: the window with the backups DBGL made; one chosen there to restore is restored as by File > Restore backup */
	private final SelectionAdapter manageBackupsAdapter = new SelectionAdapter() {
		@Override
		public void widgetSelected(SelectionEvent event) {
			File chosen = org.dbgl.gui.controls.BackupManager.open(shell_, uiLocale());
			if (chosen != null)
				restoreBackup(chosen.getPath(), false); // asked in that window already
		}
	};

	private void restoreBackup(String file, boolean ask) {
		{
			if (!BackupService.isBackup(new File(file))) {
				Mess_.on(shell_).key("dialog.main.error.nobackup", new Object[] {file}).warning();
				return;
			}
			if (ask && !Mess_.on(shell_).key("dialog.main.confirm.restore", new Object[] {file}).confirm())
				return;
			try {
				BackupService.restore(new File(file));
				restored_ = true;
				Mess_.on(shell_).key("dialog.main.notice.restoredone").display();
				shell_.close();
			} catch (IOException | SQLException e) {
				Mess_.on(shell_).exception(e).warning();
			}
		}
	}

	/** after restoring a backup, the database is shut down and the settings were replaced: end without saving anything */
	private boolean restored_;

	/**
	 * Compare the family and version of every DOSBox entry with what the executable reports. A wrong version makes DBGL use the
	 * wrong setting names and leads to empty or invalid entries in the profiles. Runs in the background, as each check starts
	 * the executable once (the results are cached per executable file).
	 */
	private void checkDosboxVersionsInBackground() {
		List<DosboxVersion> versions = new ArrayList<>(dbversionsList_);
		Thread checker = new Thread(() -> {
			List<DosboxVersion> mismatching = new ArrayList<>();
			List<DosboxVersionDetector.Result> detected = new ArrayList<>();
			for (DosboxVersion v: versions) {
				DosboxVersionDetector.Result r = DosboxVersionDetector.detectCached(v.getCanonicalExecutable(), v.getCwd());
				if ((r != null) && !(r.family_.equalsIgnoreCase(v.getFamily()) && r.version_.equals(v.getVersion()))) {
					mismatching.add(v);
					detected.add(r);
				}
			}
			if (mismatching.isEmpty() || display_.isDisposed())
				return;
			display_.asyncExec(() -> {
				if (shell_.isDisposed())
					return;
				StringBuilder list = new StringBuilder();
				for (int i = 0; i < mismatching.size(); i++) {
					// short, so that a line fits: "title: 0.82.2 -> 0.83.0", the family only where it changes
					DosboxVersion v = mismatching.get(i);
					DosboxVersionDetector.Result r = detected.get(i);
					boolean sameFamily = r.family_.equalsIgnoreCase(v.getFamily());
					list.append(v.getTitle()).append(": ").append(sameFamily ? "": v.getFamily() + ' ').append(v.getVersion()).append(" -> ").append(sameFamily ? "": r.family_ + ' ').append(r.version_).append('\n');
				}
				if (!Mess_.on(shell_).key("dialog.main.confirm.versionmismatch", new Object[] {list.toString().trim()}).confirmUnwrapped())
					return;
				try {
					for (int i = 0; i < mismatching.size(); i++) {
						DosboxVersion v = mismatching.get(i);
						v.setFamily(detected.get(i).family_);
						v.setVersion(detected.get(i).version_);
						new DosboxVersionRepository().update(v);
					}
				} catch (SQLException e) {
					Mess_.on(shell_).exception(e).warning();
				}
				// the configuration files were written by the previous version, and may lack settings of the new one; a file the new
				// version wrote already (e.g. DBGL 0.100 beta 17 ran a newer DOSBox under the last version it knew) is kept as it is
				List<DosboxVersion> withConf = mismatching.stream().filter(v -> FilesUtils.isReadableFile(v.getConfigurationCanonicalFile()) && FilesUtils.isReadableFile(v.getCanonicalExecutable()))
						.filter(v -> !confIsFrom(v)).toList();
				if (!withConf.isEmpty() && Mess_.on(shell_).key("dialog.main.confirm.recreateconfs2",
					new Object[] {withConf.stream().map(v -> v.getTitle() + ": " + v.getConfigurationCanonicalFile() + "  [" + StringUtils.defaultIfEmpty(DosboxVersionDetector.versionOfConf(v.getConfigurationCanonicalFile()), "?")
							+ " -> " + v.getVersion() + "]").collect(Collectors.joining("\n"))}).confirm()) {
					shell_.setCursor(display_.getSystemCursor(SWT.CURSOR_WAIT));
					try {
						for (DosboxVersion v: withConf) {
							ExecuteUtils.recreateDosboxConf(v);
							v.resetAndLoadConfiguration();
						}
					} catch (IOException e) {
						Mess_.on(shell_).exception(e).warning();
					} finally {
						shell_.setCursor(null);
					}
				}
				updateDosboxVersionList(mismatching.get(0));
				// the profiles with the corrected versions, and their warning signs checked again for what the new version can
				org.dbgl.util.ProfileWarnings.forgetAll();
				updateProfilesList(getSelectedProfileIds());
				displayProfileInformation(false);
				checkAllProfilesInBackground();
				Mess_.on(shell_).key("dialog.main.notice.versioncorrected", new Object[] {list.toString().trim()}).display();
			});
		}, "DOSBox version check");
		checker.setDaemon(true);
		checker.start();
	}

	@Override
	protected void onClose() {
		super.onClose();

		ImageService.clearCache();
		display_.dispose();

		if (mess_ != null)
			mess_.close();

		if (!restored_) {
			try {
				settings_.save();
			} catch (IOException e) {
				Mess_.on(shell_).exception(e).warning();
			}
		}

		if (Boolean.TRUE.equals(result_))
			Mess_.on(null).key("dialog.main.notice.restart").display();
	}

	private void initColumnIds() {
		columnNames_ = new String[Constants.RO_COLUMN_NAMES + Constants.EDIT_COLUMN_NAMES + 8 + 3 + 2];

		int c = 0;
		columnNames_[c++] = text_.get("dialog.main.profiles.column.title");
		columnNames_[c++] = text_.get("dialog.main.profiles.column.setup");
		columnNames_[c++] = text_.get("dialog.main.profiles.column.developer");
		columnNames_[c++] = text_.get("dialog.main.profiles.column.publisher");
		columnNames_[c++] = text_.get("dialog.main.profiles.column.genre");
		columnNames_[c++] = text_.get("dialog.main.profiles.column.year");
		columnNames_[c++] = text_.get("dialog.main.profiles.column.status");
		columnNames_[c++] = text_.get("dialog.main.profiles.column.favorite");
		columnNames_[c++] = text_.get("dialog.main.profiles.column.id");
		columnNames_[c++] = text_.get("dialog.main.profiles.column.dosboxversionid");
		for (int i = 0; i < Constants.EDIT_COLUMN_NAMES_1; i++)
			columnNames_[c++] = settings_.getValue("gui", "custom" + (i + 1));
		columnNames_[c++] = text_.get("dialog.main.profiles.column.screenshot");
		columnNames_[c++] = text_.get("dialog.main.profiles.column.dosboxversiontitle");
		columnNames_[c++] = text_.get("dialog.main.generic.column.created");
		columnNames_[c++] = text_.get("dialog.main.generic.column.lastmodify");
		columnNames_[c++] = text_.get("dialog.main.generic.column.lastrun");
		columnNames_[c++] = text_.get("dialog.main.generic.column.lastsetup");
		columnNames_[c++] = text_.get("dialog.main.generic.column.runs");
		columnNames_[c++] = text_.get("dialog.main.generic.column.setups");
		for (int i = 0; i < Constants.EDIT_COLUMN_NAMES_2; i++)
			columnNames_[c++] = settings_.getValue("gui", "custom" + (i + 1 + Constants.EDIT_COLUMN_NAMES_1));
		columnNames_[c++] = text_.get("dialog.main.generic.column.playtime");
		columnNames_[c++] = text_.get("dialog.main.profiles.column.series"); // alpha 49
		columnNames_[c++] = text_.get("dialog.main.profiles.column.diskspace"); // alpha 49
		columnNames_[c++] = text_.get("dialog.main.profiles.column.gameversion"); // alpha 55
		columnNames_[c++] = text_.get("dialog.main.profiles.column.languages");

		columnIds_ = IntStream.range(0, c).filter(x -> settings_.getBooleanValue("gui", "column" + (x + 1) + "visible")).toArray();
	}

	private void createAppMenuBar() {
		Menu appMenuBar = display_.getMenuBar();
		if (appMenuBar == null) {
			appMenuBar = new Menu(shell_, SWT.BAR);
			shell_.setMenuBar(appMenuBar);
		}

		SelectionAdapter settingsAdapter = new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doOpenSettingsDialog();
			}
		};
		SelectionAdapter logAdapter = new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				new LogDialog(shell_).open();
			}
		};
		SelectionAdapter cleanupAdapter = new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doDatabaseCleanup(shell_);
			}
		};
		SelectionAdapter openAboutAdapter = new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				new AboutDialog(shell_).open();
			}
		};
		SelectionAdapter quitAdapter = new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				shell_.close();
			}
		};

		Menu systemMenu = display_.getSystemMenu();
		if (systemMenu != null) {
			addMenuItemListener(systemMenu, SWT.ID_PREFERENCES, settingsAdapter);
			addMenuItemListener(systemMenu, SWT.ID_ABOUT, openAboutAdapter);

			int prefsIndex = systemMenu.indexOf(getMenuItemById(systemMenu, SWT.ID_PREFERENCES));
			MenuItem_.on(systemMenu).pos(prefsIndex + 1).key("dialog.main.menu.log").listen(logAdapter).build();
			MenuItem_.on(systemMenu).pos(prefsIndex + 2).key("dialog.main.menu.databasecleanup").listen(cleanupAdapter).build();
			// alpha 50: creating a backup and restoring one from a file are buttons of the window of the backups now
			MenuItem_.on(systemMenu).pos(prefsIndex + 3).key("dialog.logs.menu").listen(manageLogsAdapter).build();
			MenuItem_.on(systemMenu).pos(prefsIndex + 4).key("dialog.backups.menu").listen(manageBackupsAdapter).build();
		} else {
			Menu fileMenu = createMenu(appMenuBar, "dialog.main.menu.file");
			MenuItem_.on(fileMenu).key("dialog.main.menu.adjustsettings").image(ImageService.IMG_TB_SETTINGS).listen(settingsAdapter).build();
			MenuItem_.on(fileMenu).key("dialog.main.menu.log").image(ImageService.IMG_LOG).listen(logAdapter).build();
			MenuItem_.on(fileMenu).key("dialog.main.menu.databasecleanup").image(ImageService.IMG_CLEAN).listen(cleanupAdapter).build();
			MenuItem_.on(fileMenu).build();
			MenuItem_.on(fileMenu).key("dialog.logs.menu").image(ImageService.IMG_LOG).listen(manageLogsAdapter).build();
			MenuItem_.on(fileMenu).key("dialog.backups.menu").image(ImageService.IMG_BACKUPS).listen(manageBackupsAdapter).build();
			MenuItem_.on(fileMenu).build();
			MenuItem_.on(fileMenu).key("dialog.main.menu.exit").image(ImageService.IMG_EXIT).listen(quitAdapter).build();
		}

		Menu profilesMenu = createMenu(appMenuBar, "dialog.main.menu.profiles");
		// alpha 53 (TEST24): all the imports in a submenu of their own: the games of a folder (one import for known and other
		// games), the collections and programs, and the files of DBGL
		Menu imports = createMenu(profilesMenu, "dialog.main.menu.importsub", ImageService.IMG_IMPORT);
		// alpha 58: what there is to add or set up for Windows 3.x and 95/98, below "Import" (was in it): the games first
		Menu windows = createMenu(profilesMenu, "dialog.main.menu.windowssub", ImageService.IMG_WINDOWS);
		// alpha 55 (W3-1): a game of Windows 3.x with a Windows shared by many games (an overlay per profile)
		MenuItem_.on(windows).key("dialog.main.menu.win3shared").image(ImageService.IMG_WIN3GAME).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doAddWin3SharedGame();
			}
		}).build();
		// alpha 58: a game on such a Windows, with a hard disk file of its own that holds only its differences
		MenuItem_.on(windows).key("dialog.main.menu.win9xgame").image(ImageService.IMG_WIN9XGAME).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				addWin9xGame(null);
			}
		}).build();
		MenuItem_.on(windows).build();
		// alpha 57: a new Windows 3.x from the disks of the user, its setup without a question
		MenuItem_.on(windows).key("dialog.main.menu.win3setup").image(ImageService.IMG_WIN3SETUP).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				Profile profile = new Win3SetupDialog(shell_, dbversionsList_).open();
				if (profile != null)
					updateProfilesList(java.util.Set.of(profile.getId()));
			}
		}).build();
		// alpha 58: a new Windows 95/98 from the CD of the user, on a hard disk image of its own (DOSBox-X only)
		MenuItem_.on(windows).key("dialog.main.menu.win9xsetup").image(ImageService.IMG_WIN9XSETUP).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				if (dbversionsList_.stream().noneMatch(org.dbgl.util.Win9xSetup::isDosboxX)) {
					if (Mess_.on(shell_).key("dialog.win9xsetup.needsx").confirm())
						doDownloadDosbox();
					return;
				}
				Profile profile = new Win9xSetupDialog(shell_, dbversionsList_).open();
				if (profile != null)
					updateProfilesList(java.util.Set.of(profile.getId()));
			}
		}).build();
		MenuItem_.on(imports).key("dialog.main.menu.importfolder").image(ImageService.IMG_IMPORT).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				importScanFolder();
			}
		}).build();
		// alpha 54: a game in a ZIP (or 7z) as a profile that starts it from the archive (ZipStart)
		MenuItem_.on(imports).key("dialog.main.menu.importzip").image(ImageService.IMG_IMPORT).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doAddGameFromZip();
			}
		}).build();
		MenuItem_.on(imports).build();
		MenuItem_.on(imports).key("dialog.main.menu.importstoregames").image(ImageService.IMG_IMPORT).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doImportStoreGames();
			}
		}).build();
		MenuItem_.on(imports).key("dialog.main.menu.importexo").image(ImageService.IMG_IMPORT).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doImportExo();
			}
		}).build();
		MenuItem_.on(imports).key("dialog.main.menu.importlaunchbox").image(ImageService.IMG_IMPORT).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doImportLaunchBox();
			}
		}).build();
		// alpha 52: only while ScummVM is wanted in the settings ([gui] scummvm); its games start anyway
		MenuItem launchBoxItem = imports.getItem(imports.getItemCount() - 1);
		MenuItem[] scummvmItem = new MenuItem[1];
		imports.addListener(SWT.Show, e -> {
			boolean wanted = settings_.getBooleanValue("gui", org.dbgl.util.Scummvm.SETTING);
			boolean shown = (scummvmItem[0] != null) && !scummvmItem[0].isDisposed();
			if (shown && !wanted)
				scummvmItem[0].dispose();
			else if (!shown && wanted)
				scummvmItem[0] = MenuItem_.on(imports).pos(imports.indexOf(launchBoxItem) + 1).key("dialog.main.menu.importscummvm").image(ImageService.IMG_IMPORT)
						.listen(new SelectionAdapter() {
							@Override
							public void widgetSelected(SelectionEvent event) {
								doImportScummvm();
							}
						}).build();
		});
		MenuItem_.on(imports).key("dialog.main.menu.importdfendprofiles").image(ImageService.IMG_DFEND).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doImportDfendProfiles(); // alpha 53: a method of its own, also for the welcome wizard
			}
		}).build();
		// alpha 48: a game archive of DFendX (the same dialog, with its part open)
		MenuItem_.on(imports).key("dialog.main.menu.importdfendx").image(ImageService.IMG_DFEND).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doImportDfendProfiles(true);
			}
		}).build();
		MenuItem_.on(imports).build();
		MenuItem_.on(imports).key("dialog.main.menu.import").image(ImageService.IMG_IMPORT).accel(SWT.MOD1 | SWT.MOD3 | 'I').listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doImportProfiles(true);
			}
		}).build();
		MenuItem_.on(imports).key("dialog.main.menu.importprofile").image(ImageService.IMG_IMPORT).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doImportProfiles(false);
			}
		}).build();
		MenuItem_.on(profilesMenu).build();
		MenuItem_.on(profilesMenu).key("dialog.main.menu.export").image(ImageService.IMG_TABLEEXPORT).accel(SWT.MOD1 | SWT.MOD3 | 'E').listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				if (profileTable_.getSelectionIndex() != -1) {
					List<Profile> loadedProfiles = new ProfileLoader(shell_, getSelectedProfiles()).open();
					if (loadedProfiles != null)
						new ExportDialog(shell_, loadedProfiles).open();
				}
			}
		}).build();
		MenuItem_.on(profilesMenu).key("dialog.main.menu.exportprofileslist").image(ImageService.IMG_TABLEEXPORT).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doExportProfilesList();
			}
		}).build();
		MenuItem_.on(profilesMenu).build();
		MenuItem_.on(profilesMenu).key("dialog.main.menu.migrateprofiles").image(ImageService.IMG_MIGRATE).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doMigrate();
			}
		}).build();
		// alpha 48: for a USB stick (another drive letter on each computer)
		MenuItem_.on(profilesMenu).build(); // alpha 50: a line below the migration
		MenuItem_.on(profilesMenu).key("dialog.main.menu.portable").image(ImageService.IMG_USB).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doMakePortable();
			}
		}).build();
		// alpha 50: what was played on such a stick back into this installation
		MenuItem_.on(profilesMenu).key("dialog.main.menu.stickreturn").image(ImageService.IMG_USB).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doStickReturn();
			}
		}).build();
		// the tools for all profiles, the statistics at the end
		MenuItem_.on(profilesMenu).build();
		// alpha 49: game series suggested from the titles
		MenuItem_.on(profilesMenu).key("dialog.main.menu.series").image(ImageService.IMG_DUPLICATE).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doSuggestSeries();
			}
		}).build();
		MenuItem_.on(profilesMenu).key("dialog.main.menu.duplicates").image(ImageService.IMG_DUPLICATE).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doFindDuplicates();
			}
		}).build();
		MenuItem_.on(profilesMenu).key("dialog.main.menu.checkprofiles").image(ImageService.IMG_CHECKPROFILES).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doCheckProfiles();
			}
		}).build();
		MenuItem_.on(profilesMenu).build(); // alpha 50: the covers between two lines
		// alpha 53: the selected profiles learned, so that Import known games recognizes these games by their files later;
		// alpha 54 (TEST9): with what was learned right above Complete profiles, a line above the two
		MenuItem_.on(profilesMenu).key("dialog.main.menu.learnknown").image(ImageService.IMG_IMPORT).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doLearnKnownGames();
			}
		}).build();
		// TEST26: what was learned, to change or forget
		MenuItem_.on(profilesMenu).key("dialog.main.menu.knowngames").image(ImageService.IMG_EDIT).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				new KnownGamesDialog(shell_).open();
			}
		}).build();
		MenuItem_.on(profilesMenu).build(); // alpha 54 (TEST15): a line between learned games and Complete profiles
		// alpha 53 (TEST24): title, details and covers in this order, for the profiles chosen
		MenuItem_.on(profilesMenu).key("dialog.main.menu.complete").image(ImageService.IMG_EDIT).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doCompleteProfiles(false);
			}
		}).build();
		MenuItem_.on(profilesMenu).key("dialog.main.menu.coverbatch").image(ImageService.IMG_GLOBE).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doCoverBatch();
			}
		}).build();
		MenuItem_.on(profilesMenu).build();
		MenuItem_.on(profilesMenu).key("dialog.main.menu.disabledprofiles").image(ImageService.IMG_DISABLE).listen(new SelectionAdapter() { // alpha 59
			@Override
			public void widgetSelected(SelectionEvent event) {
				doDisabledProfiles(Set.of());
			}
		}).build();
		MenuItem undoBulkItem = MenuItem_.on(profilesMenu).key("dialog.main.menu.undobulk").image(ImageService.IMG_UNDO).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doUndoBulkChange();
			}
		}).build();
		profilesMenu.addMenuListener(new MenuAdapter() {
			@Override
			public void menuShown(MenuEvent event) {
				undoBulkItem.setEnabled(org.dbgl.util.BulkUndo.last() != null);
			}
		});
		MenuItem_.on(profilesMenu).build();
		MenuItem_.on(profilesMenu).key("dialog.main.menu.statistics").image(ImageService.IMG_STATISTICS).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doShowStatistics();
			}
		}).build();

		Menu dbversionsMenu = createMenu(appMenuBar, "dialog.main.menu.dosboxversions");
		MenuItem_.on(dbversionsMenu).key("dialog.main.menu.locatedosbox").image(ImageService.IMG_ZOOM).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doLocateDosbox(true);
			}
		}).build();
		MenuItem downloadItem = MenuItem_.on(dbversionsMenu).key("dialog.main.menu.downloaddosbox").image(ImageService.IMG_IMPORT).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doDownloadDosbox();
			}
		}).build();
		// alpha 54 (TEST16): "DOSBox/ScummVM herunterladen..." while ScummVM is on
		dbversionsMenu.addListener(SWT.Show, e -> {
			if (!downloadItem.isDisposed())
				downloadItem.setText(text_.get(settings_.getBooleanValue("gui", org.dbgl.util.Scummvm.SETTING) ? "dialog.main.menu.downloaddosboxscummvm": "dialog.main.menu.downloaddosbox"));
		});
		MenuItem switchItem = MenuItem_.on(dbversionsMenu).key("dialog.main.menu.switchdosboxversion2").image(ImageService.IMG_MIGRATE).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				if (Boolean.TRUE.equals(new SwitchDosboxVersionDialog(shell_).open())) {
					updateProfilesList(getSelectedProfileIds());
					displayProfileInformation(false);
				}
			}
		}).build();
		// alpha 61: also here (and so in the search for commands): for the DOSBox version selected in its list, else the one entered last
		MenuItem_.on(dbversionsMenu).key("dialog.main.dosboxversion.handover").image(ImageService.IMG_IMPORT).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				int index = dbversionTable_.isVisible() ? dbversionTable_.getSelectionIndex(): -1;
				DosboxVersion to = (index != -1) && !org.dbgl.util.Scummvm.is(dbversionsList_.get(index)) ? dbversionsList_.get(index)
						: dbversionsList_.stream().filter(v -> !org.dbgl.util.Scummvm.is(v)).max(java.util.Comparator.comparingInt(DosboxVersion::getId)).orElse(null);
				if (to != null)
					handOver(null, to);
			}
		}).build();
		// alpha 50: for a version DBGL does not know yet: what is new in its settings, to send to the developer;
		// alpha 51: only in the menu while such a version is selected
		MenuItem[] reportItem = new MenuItem[1];
		dbversionsMenu.addListener(SWT.Show, e -> {
			int index = dbversionTable_ == null ? -1: dbversionTable_.getSelectionIndex();
			boolean unknown = (index != -1) && (index < dbversionsList_.size()) && !org.dbgl.util.Scummvm.is(dbversionsList_.get(index))
					&& (org.dbgl.util.DosboxSupport.status(dbversionsList_.get(index).getFamily(), dbversionsList_.get(index).getVersion()) != org.dbgl.util.DosboxSupport.Status.KNOWN);
			boolean shown = (reportItem[0] != null) && !reportItem[0].isDisposed();
			if (shown && !unknown) {
				reportItem[0].dispose();
			} else if (!shown && unknown) {
				reportItem[0] = MenuItem_.on(dbversionsMenu).pos(dbversionsMenu.indexOf(switchItem) + 1).key("dialog.main.menu.dosboxreport").image(ImageService.IMG_ZOOM).listen(new SelectionAdapter() {
					@Override
					public void widgetSelected(SelectionEvent event) {
						int sel = dbversionTable_.getSelectionIndex();
						if (sel != -1) {
							DosboxVersion dbversion = dbversionsList_.get(sel);
							EditDosboxVersionDialog.showSupportReport(shell_, dbversion.getFamily(), dbversion.getVersion(), dbversion.getConfigurationCanonicalFile());
						}
					}
				}).build();
			}
		});
		// alpha 52: SoundFonts, MT-32 and Sound Canvas ROMs, Gravis Ultrasound patches on the whole computer or in a folder
		MenuItem_.on(dbversionsMenu).key("dialog.main.menu.soundscan").image(ImageService.IMG_ZOOM).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				SoundScanDialog.open(shell_, BaseRepository.findDefault(dbversionsList_));
			}
		}).build();
		// alpha 49: what DOSBox said at its last start (the status window closes when DOSBox ends without a problem)
		MenuItem_.on(dbversionsMenu).build();
		MenuItem_.on(dbversionsMenu).key("dialog.main.menu.lastdosboxlog").image(ImageService.IMG_LOG).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				if (!org.dbgl.gui.DosboxStatusWindow.showLast(shell_))
					Mess_.on(shell_).key("dialog.statuswindow.nolast").display();
			}
		}).build();

		Menu templatesMenu = createMenu(appMenuBar, "dialog.main.menu.templates");
		if (SystemUtils.IS_WINDOWS && SystemUtils.IS_LINUX) // comment this line out to be able to export templates
			MenuItem_.on(templatesMenu).key("dialog.main.menu.exporttemplates").image(ImageService.IMG_TABLEEXPORT).listen(new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent event) {
					try {
						String warnings = ImportExportTemplatesService.export(templatesList_);
						if (StringUtils.isNotEmpty(warnings))
							Mess_.on(shell_).txt(warnings).warning();
					} catch (Exception e) {
						Mess_.on(shell_).txt(e.toString()).exception(e).fatal();
					}
				}
			}).build();
		MenuItem_.on(templatesMenu).key("dialog.main.menu.importdefaulttemplates").image(ImageService.IMG_IMPORT).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doImportDefaultTemplates(true);
			}
		}).build();
		MenuItem_.on(templatesMenu).key("dialog.main.menu.addwin9xtemplate").image(ImageService.IMG_NEW).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doAddWindows9xTemplate();
			}
		}).build();

		Menu filterMenu = createMenu(appMenuBar, "dialog.main.menu.filter");
		MenuItem_.on(filterMenu).key("dialog.main.menu.search").image(ImageService.IMG_ZOOM).accel(SWT.F3).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				if (quickSearchShown() && !searchField_.isFocusControl())
					searchField_.setFocus(); // shown already: back into the field
				else
					toggleQuickSearch(!quickSearchShown());
			}
		}).build();
		MenuItem_.on(filterMenu).build();
		MenuItem_.on(filterMenu).key("dialog.main.menu.addfilter").image(ImageService.IMG_FILTER).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doAddFilter();
			}
		}).build();
		MenuItem_.on(filterMenu).key("dialog.main.menu.editfilter").image(ImageService.IMG_EDITFILTER).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doEditFilter();
			}
		}).build();

		createViewMenu(appMenuBar);

		// the update check first, then what is new since DBGL 0.100 beta 17 and the full changelog, above 'About' (on macOS
		// 'About' is in the application menu)
		Menu helpMenu = createMenu(appMenuBar, "dialog.main.menu.help");
		MenuItem_.on(helpMenu).key("dialog.main.menu.editionupdate").image(ImageService.IMG_REFRESH).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doCheckForEditionUpdate();
			}
		}).build();
		MenuItem_.on(helpMenu).build();
		// the thread of the Extended Edition in the Vogons forum: news, feedback, bug reports
		MenuItem_.on(helpMenu).key("dialog.main.menu.vogons").image(ImageService.IMG_GLOBE).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				SystemUtils.openForBrowsing("https://www.vogons.org/viewtopic.php?t=113077", shell_);
			}
		}).build();
		// alpha 48: the repository of the Extended Edition (source, downloads, issues), then a line
		MenuItem_.on(helpMenu).key("dialog.main.menu.github").image(ImageService.IMG_GLOBE).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				SystemUtils.openForBrowsing(org.dbgl.constants.Constants.EDITION_URL, shell_);
			}
		}).build();
		MenuItem_.on(helpMenu).build();
		// alpha 54: a command or a setting found by a word of it (Ctrl+K, as in many programs); alpha 54 (TEST13): above the keys, the line above both
		MenuItem_.on(helpMenu).txt(text_.get("dialog.main.menu.commandsearch") + (SystemUtils.IS_OSX ? "\tCmd+K": "\tCtrl+K"))
				.image(ImageService.IMG_ZOOM).accel(SWT.MOD1 | 'K').listen(new SelectionAdapter() {
					@Override
					public void widgetSelected(SelectionEvent event) {
						doCommandSearch();
					}
				}).build();
		// alpha 48: all keys at a glance (DBGL can be used without a mouse), between two lines
		MenuItem_.on(helpMenu).key("dialog.main.menu.shortcuts").image(ImageService.IMG_KEYBOARD).accel(SWT.F1).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				new ShortcutsDialog(shell_, text_.get("dialog.shortcuts.title"), text_.get("dialog.shortcuts.text")).open();
			}
		}).build();
		// alpha 60: the help of the windows, topic by topic; as entries of a menu, Ctrl+K finds them, too
		Menu topicsMenu = createMenu(helpMenu, "dialog.main.menu.helptopics", ImageService.IMG_ABOUT);
		for (HelpDialog.Topic topic: HelpDialog.topics())
			if (!topic.id().endsWith("guide")) // the guides have entries of their own
				MenuItem_.on(topicsMenu).txt(topic.title().replace("&", "&&")).listen(new SelectionAdapter() {
					@Override
					public void widgetSelected(SelectionEvent event) {
						HelpDialog.showAll(shell_, topic.id());
					}
				}).build();
		// alpha 53: the wizard of the first start, again
		MenuItem_.on(helpMenu).key("dialog.main.menu.welcome").image(ImageService.IMG_WHATSNEW).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doWelcomeWizard();
			}
		}).build();
		// alpha 57: how to set up a new Windows 3.x, step by step (doc/win3guide_de.txt, _en.txt)
		MenuItem_.on(helpMenu).key("dialog.main.menu.win3guide").image(ImageService.IMG_WIN3).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				showDocument("win3guide", "dialog.main.menu.win3guide");
			}
		}).build();
		// alpha 58: the same for Windows 95/98 and the games on it (doc/win9xguide_de.txt, _en.txt)
		MenuItem_.on(helpMenu).key("dialog.main.menu.win9xguide").image(ImageService.IMG_WIN9X).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				showDocument("win9xguide", "dialog.main.menu.win9xguide");
			}
		}).build();
		MenuItem_.on(helpMenu).build();
		MenuItem_.on(helpMenu).key("dialog.main.menu.newfeatures").image(ImageService.IMG_WHATSNEW).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				openWhatsNew(List.of()); // alpha 60: the points of this version with their buttons first, all of them from there
			}
		}).build();
		MenuItem_.on(helpMenu).key("dialog.main.menu.changelog").image(ImageService.IMG_LOG).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				showDocument("changelog", "dialog.main.menu.changelog");
			}
		}).build();
		if (systemMenu == null) {
			MenuItem_.on(helpMenu).build();
			MenuItem_.on(helpMenu).key("dialog.main.menu.about2").image(ImageService.IMG_ABOUT).listen(openAboutAdapter).build();
		}
	}

	/** a text shipped inside DBGL (doc/&lt;name&gt;_de.txt or _en.txt): German for the German interface, else English */
	private void showDocument(String name, String titleKey) {
		showDocument(name, titleKey, "changelog".equals(name) ? ImageService.IMG_LOG: ImageService.IMG_WHATSNEW);
	}

	private void showDocument(String name, String titleKey, String img) {
		String lang = "de".equals(settings_.getValue("locale", "language")) ? "de": "en";
		try (java.io.InputStream in = MainWindow.class.getClassLoader().getResourceAsStream("doc/" + name + "_" + lang + ".txt")) {
			if (in == null)
				throw new IOException("doc/" + name + "_" + lang + ".txt");
			String content = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
			// alpha 48: laid out like the keys window (headings, parts, entries), no longer the plain text in a text box
			new DocumentDialog(shell_, text_.get(titleKey).replace("...", "").replace("\u2026", "").replace("&", ""), content, img).open();
		} catch (IOException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	private static MenuItem getMenuItemById(Menu menu, int id) {
		for (MenuItem item: menu.getItems())
			if (item.getID() == id)
				return item;
		return null;
	}

	private static void addMenuItemListener(Menu menu, int id, SelectionListener listener) {
		MenuItem item = getMenuItemById(menu, id);
		if (item != null)
			item.addSelectionListener(listener);
	}

	private void createProfilesTab(CTabFolder tabFolder) {
		Composite composite = Composite_.on(tabFolder).innerLayout(1).tab("dialog.main.profiles").build();

		Composite toolbarComposite = createRow(composite);
		// as wide as the window: when it is too narrow, the right part moves to a second row instead of being cut off
		toolbarComposite.setLayoutData(new GridData(SWT.FILL, SWT.TOP, true, false));

		initColumnIds();
		// alpha 49: once, for those who arranged their toolbar before: back to the order as built, so that the toolbar breaks
		// into a second row by itself in a narrow window (hidden buttons stay hidden); a hint says so and how to arrange it again
		if (!settings_.getBooleanValue("gui", "toolbarautoreset")) {
			settings_.setBooleanValue("gui", "toolbarautoreset", true);
			if (StringUtils.isNotBlank(settings_.getValue("gui", "toolbarlayout"))) {
				settings_.setValue("gui", "toolbarlayout", "");
				settings_.setBooleanValue("gui", "toolbarresethint", true);
			}
		}
		tbRow_ = toolbarComposite;
		createToolbars(toolbarComposite);
		finishToolbars(toolbarComposite);

		hintParent_ = composite;
		hintBelow_ = toolbarComposite;
		createViewHint(composite, toolbarComposite);
		sashInfoForm_ = createSashForm(composite, 1);
		filterFolder_ = CTabFolder_.on(sashInfoForm_).style(SWT.BORDER).ctrl();
		filterFolder_.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				updateProfilesAfterTabAction();
			}
		});
		filterFolder_.addCTabFolder2Listener(new CTabFolder2Adapter() {
			@Override
			public void close(CTabFolderEvent event) {
				if (Mess_.on(shell_).key("dialog.main.confirm.removefilter", new Object[] {((CTabItem)event.item).getText().trim()}).confirm()) {
					boolean currentTabToBeClosed = (event.item == filterFolder_.getSelection());
					try {
						FilterRepository filterRepo = new FilterRepository();
						filterRepo.remove(BaseRepository.findById(filtersList_, (Integer)event.item.getData()));
						filtersList_ = allFilters(filterRepo.listAll());
					} catch (SQLException e) {
						Mess_.on(shell_).exception(e).warning();
					}
					if (currentTabToBeClosed) {
						filterFolder_.setSelection(0);
						updateProfilesAfterTabAction();
					}
				} else {
					event.doit = false;
				}
			}
		});
		filterFolder_.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseDoubleClick(MouseEvent event) {
				doEditFilter();
			}
		});
		filtersList_.forEach(this::addFilterTab);
		int filterIdx = Math.min(settings_.getIntValue("gui", "filtertab"), filtersList_.size() - 1);
		filterFolder_.setSelection(filterIdx);
		// alpha 50: no tooltip on the tab (it lay over what stands below the tabs); the number of profiles is in the row of the
		// search, always

		constructProfilesList();

		Composite informationGroup = Composite_.on(sashInfoForm_).innerLayout(1).build();
		informationGroup.addControlListener(new ControlAdapter() {
			@Override
			public void controlResized(ControlEvent event) {
				settings_.setIntValues("gui", "sashweights", sashInfoForm_.getWeights());
				// alpha 52: the screenshots at the right fit the new width
				if ((rightThumbs_ != null) && screenshotsRight() && (Math.abs(informationGroup.getClientArea().width - rightThumbsWidth_) > 8))
					displayScreenshots(shownThumbs_);
			}
		});
		GridLayout rightThumbsLayout = new GridLayout(2, true);
		rightThumbsLayout.marginWidth = rightThumbsLayout.marginHeight = 0;
		rightThumbsLayout.horizontalSpacing = rightThumbsLayout.verticalSpacing = 4;
		rightThumbs_ = Composite_.on(informationGroup).layoutData(new GridData(SWT.FILL, SWT.TOP, true, false)).layout(rightThumbsLayout).build();
		notesField_ = Text_.on(informationGroup).multi().readOnly().wrap().build();
		notesField_.setFont(stringToFont(display_, settings_.getValues("gui", "notesfont"), notesField_.getFont()));
		notesField_.addDisposeListener(e -> notesField_.getFont().dispose());
		GridLayout linksGridLayout = new GridLayout();
		linksGridLayout.marginWidth = 0;
		linksGridLayout.marginHeight = 1;
		linksGridLayout.verticalSpacing = 2;
		Composite linksComposite = Composite_.on(informationGroup).layoutData(new GridData(SWT.FILL, SWT.BEGINNING, true, false)).layout(linksGridLayout).build();
		link_ = new Link[Profile.NR_OF_LINK_DESTINATIONS];
		for (int i = 0; i < link_.length; i++)
			link_[i] = createLink(linksComposite, StringUtils.EMPTY, browseAdapter);
		playInfo_ = new Label(informationGroup, SWT.WRAP);
		playInfo_.setLayoutData(new GridData(SWT.FILL, SWT.BEGINNING, true, false));

		thumbHeight_ = settings_.getIntValue("gui", "screenshotsheight");
		scrolledCompositeForThumbs_ = createScrolledComposite(composite, SWT.H_SCROLL);
		scrolledCompositeForThumbs_.setMinHeight(thumbHeight_ + 10);
		GridData thumbsGridData = new GridData(SWT.FILL, SWT.TOP, true, false);
		thumbsGridData.exclude = !settings_.getBooleanValue("gui", "screenshotsvisible");
		scrolledCompositeForThumbs_.setLayoutData(thumbsGridData);

		RowLayout thumbRowLayout = new RowLayout(SWT.HORIZONTAL);
		thumbRowLayout.marginLeft = thumbRowLayout.marginRight = thumbRowLayout.marginTop = thumbRowLayout.marginBottom = 0;
		thumbRowLayout.spacing = 5;
		thumbsComposite_ = Composite_.on(scrolledCompositeForThumbs_).layout(thumbRowLayout).build();
		scrolledCompositeForThumbs_.setContent(thumbsComposite_);
		scrolledCompositeForThumbs_.getHorizontalBar().setPageIncrement(300);
		scrolledCompositeForThumbs_.getHorizontalBar().setIncrement(50);
		placeScreenshots();

		sashInfoForm_.setWeights(settings_.getIntValues("gui", "sashweights"));
		sashInfoForm_.setMaximizedControl(settings_.getBooleanValue("gui", "notesvisible") ? null: filterFolder_);

		thumbMenu_ = new Menu(thumbsComposite_);
		MenuItem_.on(thumbMenu_).key("dialog.main.thumb.remove").image(ImageService.IMG_DELETE).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				if (currentThumbFile_ != null) {
					if (Mess_.on(shell_).key("dialog.main.confirm.removethumb", new Object[] {currentThumbFile_}).confirm()) {
						FilesUtils.removeFile(currentThumbFile_);
						ImageService.clearCache(currentThumbFile_.getPath());
						displayProfileInformation(true);
					}
					currentThumbFile_ = null;
				}
			}
		}).build();
		MenuItem_.on(thumbMenu_).build();
		MenuItem_.on(thumbMenu_).key("dialog.main.thumb.openfolder").image(ImageService.IMG_FOLDER).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				if (currentThumbFile_ != null)
					SystemUtils.openDirForViewing(currentThumbFile_.getParentFile(), getParent());
			}
		}).build();
		MenuItem_.on(thumbMenu_).key("dialog.main.thumb.refresh").image(ImageService.IMG_REFRESH).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				for (ProfilesListItem item: profileTable_.getItems())
					item.resetCachedInfo();
				ImageService.clearCache();
				displayProfileInformation(true);
			}
		}).build();
	}

	/** the width of the screen the columns of a new installation were made for (see SettingsService) */
	private static final int COLUMNS_SCREEN_WIDTH = 1920;

	/**
	 * alpha 56: a new installation (no settings.conf at this start) on a screen narrower than 1920 pixels: the shown columns
	 * of the list become narrower in the same ratio, so that they fit as on the wider screen; once
	 */
	private void fitColumnsToScreen() {
		String done = settings_.getValue("gui", "uidefaults");
		if (!settings_.isNewSettings() || java.util.Arrays.asList(done.split(" ")).contains("a56colsfit"))
			return;
		settings_.setValue("gui", "uidefaults", (done + " a56colsfit").strip());
		int screen = display_.getPrimaryMonitor().getClientArea().width;
		if ((screen <= 0) || (screen >= COLUMNS_SCREEN_WIDTH))
			return;
		double factor = (double)screen / COLUMNS_SCREEN_WIDTH;
		for (int i = 1; i <= 37; i++)
			if (settings_.getBooleanValue("gui", "column" + i + "visible"))
				settings_.setIntValue("gui", "column" + i + "width", Math.max(24, (int)Math.round(settings_.getIntValue("gui", "column" + i + "width") * factor)));
	}

	private void constructProfilesList() {
		fitColumnsToScreen();
		if (settings_.getValue("gui", "viewstyle").equalsIgnoreCase(ProfilesListType.SMALL_TILES.toString())) {
			profileTable_ = new ProfilesList(filterFolder_, ProfilesListType.SMALL_TILES);
		} else if (settings_.getValue("gui", "viewstyle").equalsIgnoreCase(ProfilesListType.MEDIUM_TILES.toString())) {
			profileTable_ = new ProfilesList(filterFolder_, ProfilesListType.MEDIUM_TILES);
		} else if (settings_.getValue("gui", "viewstyle").equalsIgnoreCase(ProfilesListType.LARGE_TILES.toString())) {
			profileTable_ = new ProfilesList(filterFolder_, ProfilesListType.LARGE_TILES);
		} else if (settings_.getValue("gui", "viewstyle").equalsIgnoreCase(ProfilesListType.SMALL_BOXES.toString())) {
			profileTable_ = new ProfilesList(filterFolder_, ProfilesListType.SMALL_BOXES);
		} else if (settings_.getValue("gui", "viewstyle").equalsIgnoreCase(ProfilesListType.MEDIUM_BOXES.toString())) {
			profileTable_ = new ProfilesList(filterFolder_, ProfilesListType.MEDIUM_BOXES);
		} else if (settings_.getValue("gui", "viewstyle").equalsIgnoreCase(ProfilesListType.LARGE_BOXES.toString())) {
			profileTable_ = new ProfilesList(filterFolder_, ProfilesListType.LARGE_BOXES);
		} else {
			profileTable_ = new ProfilesList(filterFolder_, ProfilesListType.TABLE, this, columnIds_, columnNames_);
		}

		for (CTabItem tab: filterFolder_.getItems())
			tab.setControl(profileTable_.getControl());
		profileTable_.setWarningHandlers(this::profileProblemsText, this::doShowProfileProblem);
		// alpha 50: the table asks for a row when it comes into view
		profileTable_.setSource((item, index) -> {
			if ((profilesList_ != null) && (index >= 0) && (index < profilesList_.size()))
				setProfileTableItem(item, profilesList_.get(index));
		}, index -> (profilesList_ != null) && (index >= 0) && (index < profilesList_.size()) ? columnValue(profilesList_.get(index), columnIds_[0] == 20 ? 0: columnIds_[0]): null);

		Menu menu = new Menu(profileTable_.getControl());
		MenuItem_.on(menu).build();
		MenuItem_.on(menu).key("dialog.main.profile.add").image(ImageService.IMG_NEW).listen(addProfAdapter).build();
		MenuItem_.on(menu).key("dialog.main.profile.edit").image(ImageService.IMG_EDIT).listen(editProfAdapter).build();
		MenuItem_.on(menu).key("dialog.main.profile.duplicate").image(ImageService.IMG_DUPLICATE).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doDuplicateProfile();
			}
		}).build();
		MenuItem_.on(menu).key("dialog.main.profile.remove").image(ImageService.IMG_DELETE).listen(removeProfAdapter).build();
		MenuItem_.on(menu).build();
		// alpha 50: the order as wished: the earlier version, then the submenus, checking, the controller and the extras
		MenuItem restoreVersionItem = MenuItem_.on(menu).key("dialog.main.profile.restoreversion").image(ImageService.IMG_REFRESH).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doRestoreProfileVersion();
			}
		}).build();
		MenuItem_.on(menu).build();
		Menu profileViewSubMenu = createMenu(menu, "dialog.main.profile.view", ImageService.IMG_ZOOM);
		// alpha 48: the tools and the folders in submenus, the menu had grown to 38 entries
		Menu tools = createMenu(menu, "dialog.main.profile.tools", ImageService.IMG_TOOLS);
		MenuItem_.on(tools).key("dialog.main.profile.compare").image(ImageService.IMG_ZOOM).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doCompareProfiles();
			}
		}).build();
		// alpha 48: also here, not only in the profile dialog; greyed out without differences
		MenuItem deviationsItem = MenuItem_.on(tools).key("dialog.template.showdifferences").image(ImageService.IMG_ZOOM).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doShowDeviations();
			}
		}).build();
		MenuItem_.on(tools).key("dialog.main.profile.replacevalues").image(ImageService.IMG_EDIT).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doReplaceValues();
			}
		}).build();
		MenuItem_.on(tools).build();
		MenuItem_.on(tools).key("dialog.main.profile.switchdosboxversion").image(ImageService.IMG_MIGRATE).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				if ((profileTable_.getSelectionIndex() != -1) && Boolean.TRUE.equals(new SwitchDosboxVersionDialog(shell_, getSelectedProfiles()).open())) {
					updateProfilesList(getSelectedProfileIds());
					displayProfileInformation(false);
				}
			}
		}).build();
		MenuItem_.on(tools).key("dialog.main.profile.importconf").image(ImageService.IMG_IMPORT).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doImportConf(profileTable_.getSelectionIndex(), null);
			}
		}).build();
		MenuItem_.on(tools).build();
		// alpha 54 (TEST2): what games started from a ZIP wrote, into their ZIP; between lines, above the Windows 3.x programs
		MenuItem_.on(tools).key("dialog.main.profile.zipwriteback").image(ImageService.IMG_BACKUPS).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doZipWriteBack();
			}
		}).build();
		// (alpha 58: the entries for a Windows 3.x - its programs as profiles, its drivers, its INI files - are in a menu
		// "Windows 3.x" of their own in the context menu of a profile that starts one)
		MenuItem_.on(tools).build();
		// alpha 53: as in the menu Profiles; alpha 54 (TEST9): right above Complete profiles, a line above the two
		MenuItem_.on(tools).key("dialog.main.menu.learnknown").image(ImageService.IMG_IMPORT).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doLearnKnownGames();
			}
		}).build();
		MenuItem_.on(tools).key("dialog.main.menu.knowngames").image(ImageService.IMG_EDIT).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				new KnownGamesDialog(shell_).open();
			}
		}).build();
		MenuItem_.on(tools).build(); // alpha 54 (TEST15): a line between learned games and Complete profiles
		MenuItem_.on(tools).key("dialog.main.menu.complete").image(ImageService.IMG_EDIT).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doCompleteProfiles(false);
			}
		}).build();
		MenuItem_.on(tools).key("dialog.main.menu.coverbatch").image(ImageService.IMG_GLOBE).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doCoverBatch();
			}
		}).build();
		MenuItem_.on(tools).build();
		MenuItem presetsItem = MenuItem_.on(tools).key("dialog.main.profile.applypreset").image(ImageService.IMG_SETTINGS).build();
		Menu presetsMenu = new Menu(presetsItem);
		presetsItem.setMenu(presetsMenu);
		presetsMenu.addMenuListener(new MenuAdapter() {
			@Override
			public void menuShown(MenuEvent event) {
				Stream.of(presetsMenu.getItems()).forEach(MenuItem::dispose); // own presets may have been added
				org.dbgl.gui.abstractdialog.PresetsMenu.addPresetItems(presetsMenu, MainWindow.this::doApplyPreset);
			}
		});
		Menu folders = createMenu(menu, "dialog.main.profile.openfolders", ImageService.IMG_FOLDER);
		MenuItem_.on(folders).key("dialog.main.profile.openfolder").image(ImageService.IMG_FOLDER).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				int index = profileTable_.getSelectionIndex();
				if (index != -1) {
					Profile prof = profilesList_.get(index);
					try {
						String warnings = prof.resetAndLoadConfiguration();
						if (StringUtils.isNotEmpty(warnings))
							Mess_.on(shell_).txt(warnings).warning();
						SystemUtils.openDirForViewing(prof.getConfiguration().getAutoexec().getCanonicalGameDir(), getParent());
					} catch (IOException e) {
						Mess_.on(shell_).exception(e).warning();
					}
				}
			}
		}).build();
		MenuItem_.on(folders).key("dialog.main.profile.opencapturesfolder").image(ImageService.IMG_FOLDER).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				int index = profileTable_.getSelectionIndex();
				if (index != -1)
					SystemUtils.openDirForViewing(profilesList_.get(index).getCanonicalCaptures(), getParent());
			}
		}).build();
		MenuItem_.on(folders).key("dialog.main.profile.openprofilesfolder").image(ImageService.IMG_FOLDER).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				int index = profileTable_.getSelectionIndex();
				if (index != -1) {
					File conf = profilesList_.get(index).getConfigurationCanonicalFile();
					if (conf != null)
						SystemUtils.openDirForViewing(conf.getParentFile(), getParent());
				}
			}
		}).build();
		// alpha 49: the other parts of the series of this profile; choosing one goes to it
		Menu seriesMenu = createMenu(menu, "dialog.main.profile.seriesparts", ImageService.IMG_DUPLICATE);
		menu.addMenuListener(new MenuAdapter() {
			@Override
			public void menuShown(MenuEvent event) {
				fillSeriesMenu(seriesMenu);
			}
		});
		MenuItem_.on(menu).build();
		// test 18: the picture of "Check profiles" as in the menu Profiles and the toolbar (it was the magnifier): one per window
		MenuItem_.on(menu).key("dialog.main.profile.checkprofile").image(ImageService.IMG_CHECKPROFILES).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				if (profileTable_.getSelectionIndex() == -1)
					return;
				List<Profile> checked = getSelectedProfiles();
				Boolean changed = new CheckProfilesDialog(shell_, checked).open();
				checked.forEach(p -> org.dbgl.util.ProfileWarnings.forget(p.getId())); // alpha 54: as above
				if (Boolean.TRUE.equals(changed)) {
					updateProfilesList(getSelectedProfileIds());
					displayProfileInformation(false);
				} else {
					refreshMarkers();
				}
			}
		}).build();
		MenuItem fixProblemsItem = MenuItem_.on(menu).key("dialog.main.profile.fixproblems").image(ImageService.IMG_WARNING).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doFixProfileProblems();
			}
		}).build();
		// alpha 60: also offered by the status window after a failed start
		MenuItem startProblemItem = MenuItem_.on(menu).key("dialog.main.profile.startproblem").image(ImageService.IMG_ABOUT).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				List<Profile> selected = getSelectedProfiles();
				if (!selected.isEmpty())
					doStartProblem(selected.get(0).getId());
			}
		}).build();
		menu.addMenuListener(new MenuAdapter() {
			@Override
			public void menuShown(MenuEvent event) {
				startProblemItem.setEnabled(profileTable_.getSelectionCount() == 1);
				// only for profiles with a warning sign
				fixProblemsItem.setEnabled(getSelectedProfiles().stream().map(org.dbgl.util.ProfileWarnings::known).anyMatch(p -> (p != null) && !p.isEmpty()));
			}
		});
		MenuItem_.on(menu).build();
		// alpha 52: straight to the backups of the saved games (the page "Savegames" of the profile)
		MenuItem savegamesItem = MenuItem_.on(menu).key("dialog.main.profile.savegames").image(ImageService.IMG_BACKUPS).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doEditProfileSavegames();
			}
		}).build();
		savegamesItem.setToolTipText(text_.get("dialog.main.profile.savegames.tooltip"));
		menu.addMenuListener(new MenuAdapter() {
			@Override
			public void menuShown(MenuEvent event) {
				// one profile of DOSBox (ScummVM keeps its saved games itself, its window has no such page)
				int index = profileTable_.getSelectionIndex();
				savegamesItem.setEnabled((index != -1) && (profileTable_.getSelectionCount() == 1)
						&& !org.dbgl.util.Scummvm.is(profilesList_.get(index).getDosboxVersion()));
			}
		});
		MenuItem_.on(menu).build();
		// alpha 48: the buttons of a game controller as keys, in the mapper file of the profile
		MenuItem controllerItem = MenuItem_.on(menu).key("dialog.main.profile.controller").image(ImageService.IMG_CONTROLLER).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				int index = profileTable_.getSelectionIndex();
				if ((index != -1) && Boolean.TRUE.equals(new ControllerDialog(shell_, profilesList_.get(index)).open())) {
					updateProfilesList(getSelectedProfileIds());
					displayProfileInformation(false);
				}
			}
		}).build();
		MenuItem_.on(menu).key("dialog.main.profile.findextras").image(ImageService.IMG_ZOOM).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doFindExtras();
			}
		}).build();
		menu.addMenuListener(new MenuAdapter() {
			@Override
			public void menuShown(MenuEvent event) {
				// greyed out while DBGL keeps no earlier version of the profile (nor its original)
				int index = profileTable_.getSelectionIndex();
				int id = (index >= 0) && (index < profilesList_.size()) ? profilesList_.get(index).getId(): -1;
				restoreVersionItem.setEnabled((id != -1) && (!org.dbgl.util.ProfileHistory.list(id).isEmpty() || (org.dbgl.util.ProfileHistory.original(id) != null)));
				controllerItem.setEnabled((id != -1) && (profileTable_.getSelectionCount() == 1) && (profilesList_.get(index).getDosboxVersion() != null));
				deviationsItem.setEnabled((id != -1) && (profileTable_.getSelectionCount() == 1) && !deviationsOf(profilesList_.get(index)).isEmpty());
			}
		});
		MenuItem_.on(menu).build();
		// alpha 48: the chosen profiles onto a USB stick (the assistant, with them ticked); a line between it and Steam
		MenuItem_.on(menu).key("dialog.main.menu.portable").image(ImageService.IMG_USB).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doMakePortable();
			}
		}).build();
		// alpha 50: the way back right below it
		MenuItem_.on(menu).key("dialog.main.menu.stickreturn").image(ImageService.IMG_USB).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doStickReturn();
			}
		}).build();
		MenuItem_.on(menu).build();
		// alpha 50: the favorite here, between two lines, above Steam
		MenuItem_.on(menu).key("dialog.main.profile.togglefavorite").image(ImageService.IMG_FAVORITE).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doToggleFavoriteProfile();
			}
		}).build();
		// alpha 59: out of the way, but kept
		MenuItem disableItem = MenuItem_.on(menu).key("dialog.main.profile.disable").image(ImageService.IMG_DISABLE).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doDisableProfiles();
			}
		}).build();
		menu.addMenuListener(new MenuAdapter() {
			@Override
			public void menuShown(MenuEvent event) {
				disableItem.setEnabled(profileTable_.getSelectionCount() > 0);
			}
		});
		MenuItem_.on(menu).build();
		// alpha 48: as non-Steam games (library, Big Picture, Steam Deck), above the shortcut on the desktop
		MenuItem_.on(menu).key("dialog.main.profile.addtosteam").image(ImageService.IMG_SHORTCUT).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				List<Profile> chosen = IntStream.of(profileTable_.getSelectionIndices()).mapToObj(profilesList_::get).toList();
				if (!chosen.isEmpty())
					SteamDialog.addToSteam(shell_, chosen);
			}
		}).build();
		// alpha 52: as games in LaunchBox (platform MS-DOS); LaunchBox is there for Windows only
		if (SystemUtils.IS_WINDOWS)
			MenuItem_.on(menu).key("dialog.main.profile.addtolaunchbox").image(ImageService.IMG_SHORTCUT).listen(new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent event) {
					List<Profile> chosen = IntStream.of(profileTable_.getSelectionIndices()).mapToObj(profilesList_::get).toList();
					if (!chosen.isEmpty())
						LaunchBoxDialog.addToLaunchBox(shell_, chosen);
				}
			}).build();
		if (SystemUtils.IS_WINDOWS || SystemUtils.IS_LINUX) {
			MenuItem_.on(menu).key("dialog.main.profile.createshortcut").image(ImageService.IMG_SHORTCUT).listen(new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent event) {
					IntStream.of(profileTable_.getSelectionIndices()).forEach(x -> {
						try {
							ExecuteUtils.createShortcut(profilesList_.get(x));
						} catch (IOException e) {
							Mess_.on(shell_).exception(e).warning();
						}
					});
				}
			}).build();
		}

		// alpha 58: the entries "Windows 3.x" and "Windows 95/98" of a profile, between the parts of its series and "check profile"
		final List<MenuItem> windowsItems = new ArrayList<>();
		menu.addMenuListener(new MenuAdapter() {
			@Override
			public void menuShown(MenuEvent event) {
				if (profileTable_.getSelectionIndex() != -1) {
					Profile prof = profilesList_.get(profileTable_.getSelectionIndex());

					windowsItems.stream().filter(it -> !it.isDisposed()).forEach(MenuItem::dispose);
					windowsItems.clear();
					List<Object[]> windowsMenus = new ArrayList<>();
					for (MenuItem it: menu.getItems()) {
						if (it.getStyle() == SWT.SEPARATOR)
							break;
						it.dispose();
					}

					if (dbversionsList_.size() > 1)
						MenuItem_.on(menu).pos(0).key("dialog.main.profile.startmanuallywith").image(ImageService.IMG_RUN).build().setMenu(createDosboxVersionsSubmenu(menu, ProfileRunMode.NORMAL, true));
					MenuItem_.on(menu).pos(0).key("dialog.main.profile.startmanually").image(ImageService.IMG_RUN).listen(new SelectionAdapter() {
						@Override
						public void widgetSelected(SelectionEvent evnt) {
							doRunProfile(ProfileRunMode.NORMAL, true);
						}
					}).build();
					if (prof.hasAltExe(1)) {
						if (dbversionsList_.size() > 1)
							MenuItem_.on(menu).pos(0).key(prof.getAltExeFilenames()[1]).image(ImageService.IMG_RUN).build().setMenu(createDosboxVersionsSubmenu(menu, ProfileRunMode.ALT2, false));
						MenuItem_.on(menu).pos(0).key(prof.getAltExeFilenames()[1]).image(ImageService.IMG_RUN).listen(new SelectionAdapter() {
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								doRunProfile(ProfileRunMode.ALT2, false);
							}
						}).build();
					}
					if (prof.hasAltExe(0)) {
						if (dbversionsList_.size() > 1)
							MenuItem_.on(menu).pos(0).key(prof.getAltExeFilenames()[0]).image(ImageService.IMG_RUN).build().setMenu(createDosboxVersionsSubmenu(menu, ProfileRunMode.ALT1, false));
						MenuItem_.on(menu).pos(0).key(prof.getAltExeFilenames()[0]).image(ImageService.IMG_RUN).listen(new SelectionAdapter() {
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								doRunProfile(ProfileRunMode.ALT1, false);
							}
						}).build();
					}
					java.io.File win9xBase = win9xGame(prof) == null ? win9xBaseOf(prof): null;
					if (win9xBase != null) { // alpha 58: the profile of a Windows 95/98 itself: a game onto it, its checksum
						Menu baseMenu = new Menu(menu);
						MenuItem_.on(baseMenu).key("dialog.win9xbase.addgame").image(ImageService.IMG_WIN9XGAME).listen(new SelectionAdapter() {
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								addWin9xGame(win9xBase);
							}
						}).build();
						MenuItem_.on(baseMenu).txt(text_.get("dialog.win9xlinked.title") + "...").image(ImageService.IMG_LINKED).listen(new SelectionAdapter() { // alpha 59
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								showWin9xLinked(win9xBase, prof);
							}
						}).build();
						MenuItem_.on(baseMenu).txt(text_.get("dialog.win9xinfo.title") + "...").image(ImageService.IMG_COMPUTER).listen(new SelectionAdapter() { // alpha 59
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								showWin9xEquipment(win9xBase, prof);
							}
						}).build();
						new MenuItem(baseMenu, SWT.SEPARATOR);
						// alpha 61: an exchange drive for the Windows itself, for drivers and DirectX before the first game is added
						MenuItem exchange = MenuItem_.on(baseMenu).txt(win9xLabel("dialog.main.profile.win9xexchange")).image(ImageService.IMG_EXCHANGE).listen(new SelectionAdapter() {
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								// only once DBGLSET was run: the setup of Windows needs its CD as drive D, and so has DBGLSET copied its files
								if (!org.dbgl.util.Win9xStart.isSetUp(win9xBase)) {
									Mess_.on(shell_).key("dialog.win9xexchange.notyet").warning();
									return;
								}
								createWin9xExchange(win9xBase);
								org.dbgl.util.DiskUsage.forget(prof.getId());
							}
						}).build();
						exchange.setEnabled(!org.dbgl.util.Win9xSetup.isFrozen(win9xBase));
						MenuItem noExchange = MenuItem_.on(baseMenu).key("dialog.main.profile.win9xexchangeremove").image(ImageService.IMG_DELETE).listen(new SelectionAdapter() {
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								if (!Mess_.on(shell_).key("dialog.win9xexchange.removeconfirm").confirm() || !Win9xFreeze.notRunning(shell_, dbversionsList_))
									return;
								try {
									java.nio.file.Files.deleteIfExists(org.dbgl.util.Win9xExchange.of(win9xBase).toPath());
								} catch (IOException e) {
									Mess_.on(shell_).exception(e).warning();
								}
								org.dbgl.util.DiskUsage.forget(prof.getId());
							}
						}).build();
						noExchange.setEnabled(org.dbgl.util.Win9xExchange.of(win9xBase).isFile());
						new MenuItem(baseMenu, SWT.SEPARATOR);
						MenuItem_.on(baseMenu).key("dialog.main.profile.win9xcopy").image(ImageService.IMG_DUPLICATE).listen(new SelectionAdapter() { // alpha 61
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								copyWin9x(prof, win9xBase);
							}
						}).build();
						MenuItem freeze = MenuItem_.on(baseMenu).txt(win9xLabel("dialog.main.profile.win9xfreeze")).image(ImageService.IMG_LOCK).listen(new SelectionAdapter() { // alpha 59
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								if (Win9xFreeze.notRunning(shell_, dbversionsList_) && Win9xFreeze.freeze(shell_, win9xBase))
									Mess_.on(shell_).key("dialog.win9xfreeze.done", new Object[] {prof.getTitle()}).display();
							}
						}).build();
						freeze.setEnabled(!org.dbgl.util.Win9xSetup.isFrozen(win9xBase)); // (unlocked it is when it is started)
						MenuItem_.on(baseMenu).txt(win9xLabel("dialog.main.profile.win9xverify")).image(ImageService.IMG_CHECKPROFILES).listen(new SelectionAdapter() {
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								verifyWin9x(win9xBase);
							}
						}).build();
						windowsMenus.add(new Object[] {text_.get("dialog.main.profile.win9xoptions"), baseMenu, ImageService.IMG_WIN9X});
					}
					// the configuration read once for all that follows
					Profile read = loadedCopy(prof);
					org.dbgl.util.Win3x.Started win3Started = read == null ? null: org.dbgl.util.Win3x.of(read);
					if (win3Started != null) { // alpha 58: what there is for a Windows 3.x, in one place
						Menu win3Menu = new Menu(menu);
						MenuItem_.on(win3Menu).key("dialog.main.profile.win3programs").image(ImageService.IMG_DUPLICATE).listen(new SelectionAdapter() {
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								doWin3Programs();
							}
						}).build();
						MenuItem_.on(win3Menu).key("dialog.main.profile.win3drivers").image(ImageService.IMG_TB_SETTINGS).listen(new SelectionAdapter() {
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								doWin3Drivers();
							}
						}).build();
						MenuItem_.on(win3Menu).txt(text_.get("dialog.win9xlinked.title") + "...").image(ImageService.IMG_LINKED).listen(new SelectionAdapter() { // alpha 59
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								showWin3Linked(win3Started.install().dir(), prof);
							}
						}).build();
						windowsMenus.add(new Object[] {text_.get("dialog.main.profile.win3options"), win3Menu, ImageService.IMG_WIN3});
					}
					java.io.File win9xGame = win9xGame(prof);
					if (win9xGame != null) { // alpha 58: its Windows without the game, and which program DBGL starts in it
						// one entry "Windows 95/98" with what there is to do with the game and its Windows
						Menu win9xMenu = new Menu(menu);
						MenuItem_.on(win9xMenu).txt(win9xLabel("dialog.main.profile.win9xstart")).image(ImageService.IMG_RUN).listen(new SelectionAdapter() {
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								chooseWin9xStart(prof, win9xGame);
							}
						}).build();
						MenuItem_.on(win9xMenu).txt(text_.get("dialog.win9xlinked.title") + "...").image(ImageService.IMG_LINKED).listen(new SelectionAdapter() { // alpha 59
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								showWin9xLinked(new java.io.File(win9xGame.getParentFile(), org.dbgl.util.Win9xSetup.BASE), prof);
							}
						}).build();
						MenuItem_.on(win9xMenu).txt(text_.get("dialog.win9xinfo.title") + "...").image(ImageService.IMG_COMPUTER).listen(new SelectionAdapter() { // alpha 59
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								showWin9xEquipment(win9xGame, prof);
							}
						}).build();
						new MenuItem(win9xMenu, SWT.SEPARATOR);
						MenuItem_.on(win9xMenu).txt(win9xLabel("dialog.main.profile.win9xexchange")).image(ImageService.IMG_EXCHANGE).listen(new SelectionAdapter() {
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								createWin9xExchange(win9xGame);
								org.dbgl.util.DiskUsage.forget(prof.getId()); // its size is another one now
							}
						}).build();
						MenuItem_.on(win9xMenu).txt(win9xLabel("dialog.main.profile.win9xfiles")).image(ImageService.IMG_EXPORT).listen(new SelectionAdapter() {
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								getWin9xFiles(prof, win9xGame);
							}
						}).build();
						new MenuItem(win9xMenu, SWT.SEPARATOR);
						MenuItem_.on(win9xMenu).txt(win9xLabel("dialog.main.profile.win9xverify")).image(ImageService.IMG_CHECKPROFILES).listen(new SelectionAdapter() {
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								verifyWin9x(new java.io.File(win9xGame.getParentFile(), org.dbgl.util.Win9xSetup.BASE));
							}
						}).build();
						MenuItem_.on(win9xMenu).txt(win9xLabel("dialog.main.profile.win9xreset")).image(ImageService.IMG_UNDO).listen(new SelectionAdapter() {
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								resetWin9xGame(prof, win9xGame);
							}
						}).build();
						windowsMenus.add(new Object[] {text_.get("dialog.main.profile.win9xoptions"), win9xMenu, ImageService.IMG_WIN9X});
						// alpha 59: called what it does: the Windows without the game (a setup file is not run there)
						MenuItem_.on(menu).pos(0).txt(text_.get("dialog.main.profile.startwindows", new Object[] {"9x"})).image(ImageService.IMG_WIN9X).listen(setupProfAdapter).build();
					}
					org.dbgl.util.Win3x.Alone win3 = win9xGame == null ? org.dbgl.util.Win3x.alone(read): org.dbgl.util.Win3x.Alone.NONE;
					if (prof.hasSetup() && (win9xGame == null)) {
						if (dbversionsList_.size() > 1)
							MenuItem_.on(menu).pos(0).key("dialog.main.profile.setupwith").image(ImageService.IMG_SETUP).build().setMenu(createDosboxVersionsSubmenu(menu, ProfileRunMode.SETUP, false));
						// alpha 59: called what it does if it belongs to a Windows 3.x: that itself, or its own setup
						String label = win3.setupIsWindows() ? text_.get("dialog.main.profile.startwindows", new Object[] {"3.x"})
								: win3.setupIsWindowsSetup() ? text_.get("dialog.main.profile.startwindowssetup", new Object[] {"3.x"}): text_.get("dialog.main.profile.setup");
						MenuItem_.on(menu).pos(0).txt(label).image(win3.setupIsWindows() || win3.setupIsWindowsSetup() ? ImageService.IMG_WIN3: ImageService.IMG_SETUP).listen(
							setupProfAdapter).build();
					}
					if ((win3.winCom() != null) && !win3.setupIsWindows()) // alpha 59: a game on a Windows 3.x: that Windows without the game
						MenuItem_.on(menu).pos(0).txt(text_.get("dialog.main.profile.startwindows", new Object[] {"3.x"})).image(ImageService.IMG_WIN3).listen(new SelectionAdapter() {
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								startWin3Alone(prof);
							}
						}).build();
					if (dbversionsList_.size() > 1)
						MenuItem_.on(menu).pos(0).key("dialog.main.profile.runwith").image(ImageService.IMG_RUN).build().setMenu(createDosboxVersionsSubmenu(menu, ProfileRunMode.NORMAL, false));
					MenuItem_.on(menu).pos(0).key("dialog.main.profile.run").image(ImageService.IMG_RUN).listen(runProfAdapter).build();

					if (!windowsMenus.isEmpty()) { // a line above and below, unless one is there already
						int at = menu.indexOf(seriesMenu.getParentItem()) + 1;
						boolean lineBelow = (at < menu.getItemCount()) && ((menu.getItem(at).getStyle() & SWT.SEPARATOR) != 0);
						windowsItems.add(MenuItem_.on(menu).pos(at++).build());
						for (Object[] w: windowsMenus) {
							MenuItem it = MenuItem_.on(menu).pos(at++).txt((String)w[0]).image((String)w[2]).build();
							it.setMenu((Menu)w[1]);
							windowsItems.add(it);
						}
						if (!lineBelow)
							windowsItems.add(MenuItem_.on(menu).pos(at).build());
					}
					for (MenuItem item: profileViewSubMenu.getItems())
						item.dispose();
					// the profile configuration file always first, then the links (manuals, extras, ...)
					MenuItem_.on(profileViewSubMenu).key("dialog.main.profile.view.conf").image(ImageService.IMG_PROFILE_CONF).listen(new SelectionAdapter() {
						@Override
						public void widgetSelected(SelectionEvent evnt) {
							SystemUtils.openForEditing(prof.getConfigurationCanonicalFile(), getParent());
						}
					}).build();
					if (win3Started != null) { // (alpha 58: here instead of in the entry "Windows 3.x")
						MenuItem_.on(profileViewSubMenu).key("dialog.main.profile.win3ini").image(ImageService.IMG_EDIT).listen(new SelectionAdapter() {
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								doWin3Ini();
							}
						}).build();
					}
					// the output of the last start, when the profile saves it (DOSBox page of the profile)
					File lastLog = org.dbgl.util.DosboxLog.latest(prof.getId());
					boolean links = Stream.of(prof.getLinks()).anyMatch(l -> StringUtils.isNotBlank(l.getDestination()));
					if ((lastLog != null) || links) // the line below the INI files, if something follows
						MenuItem_.on(profileViewSubMenu).build();
					if (lastLog != null) {
						MenuItem_.on(profileViewSubMenu).key("dialog.main.profile.view.lastlog").image(ImageService.IMG_LOG).listen(new SelectionAdapter() {
							@Override
							public void widgetSelected(SelectionEvent evnt) {
								doShowLastLog(prof, lastLog);
							}
						}).build();
					}
					if (links && (lastLog != null)) // between the log and the links
						MenuItem_.on(profileViewSubMenu).build();
					for (org.dbgl.model.Link lnk: prof.getLinks()) {
						String destination = lnk.getDestination();
						if (StringUtils.isNotBlank(destination)) {
							File linked = Profile.linkFile(lnk);
							String shown = StringUtils.abbreviateMiddle(lnk.getDisplayTitle(), "....", 80);
							if ((linked != null) && !linked.exists()) // moved or deleted: say so before the click does nothing
								shown = text_.get("dialog.main.profile.view.missinglink", new Object[] {shown});
							MenuItem_.on(profileViewSubMenu).txt(shown)
									.image(org.dbgl.util.ExtrasFinder.iconOf(lnk.getTitle(), destination)).listen(new SelectionAdapter() {
								@Override
								public void widgetSelected(SelectionEvent evnt) {
									SystemUtils.openForBrowsing(destination, getParent());
								}
							}).build();
						}
					}
				}
			}
		});

		profileTable_.setMenu(menu);
		profileTable_.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseDoubleClick(MouseEvent event) {
				doRunProfile(ProfileRunMode.NORMAL, false);
			}
		});
		profileTable_.addKeyListener(new KeyAdapter() {
			@Override
			public void keyPressed(KeyEvent event) {
				if (event.keyCode == SWT.DEL || (event.stateMask == SWT.MOD1 && (Character.toLowerCase(event.keyCode) == 'r'))) {
					doRemoveProfile();
				} else if (event.keyCode == SWT.INSERT || (event.stateMask == SWT.MOD1 && (Character.toLowerCase(event.keyCode) == 'n'))) {
					doAddProfile(null, null);
				} else if (event.keyCode == SWT.F2) {
					doEditProfile(true);
				} else if (event.stateMask == SWT.MOD1 && (Character.toLowerCase(event.keyCode) == 'm')) {
					doToggleFavoriteProfile();
				} else if (event.stateMask == SWT.MOD1 && (Character.toLowerCase(event.keyCode) == 'd')) {
					doDuplicateProfile();
				} else if (event.stateMask == SWT.MOD1 && (Character.toLowerCase(event.keyCode) == 'a')) {
					profileTable_.selectAll();
				} else if (event.stateMask == SWT.MOD1 && (Character.toLowerCase(event.keyCode) == 'f')) {
					doAddFilter();
				} else if (event.stateMask == SWT.MOD1 && (Character.toLowerCase(event.keyCode) == 'c')) {
					int index = profileTable_.getSelectionIndex();
					if (index != -1)
						SystemUtils.openForEditing(profilesList_.get(index).getConfigurationCanonicalFile(), getParent());
				} else if (event.stateMask == SWT.MOD1 && (Character.toLowerCase(event.keyCode) == 'w')) {
					if (requireDefaultDBVersion() == null)
						return;

					addWithWizard();
				}
			}
		});
		// alpha 48: F6 goes on from the list to the filters, the notes and back (also with only a keyboard)
		org.eclipse.swt.widgets.Listener f6 = e -> {
			if (e.keyCode != SWT.F6 || display_.getActiveShell() != shell_)
				return;
			Control[] ring = {profileTable_.getControl(), filterFolder_, notesField_};
			int at = -1;
			for (int i = 0; i < ring.length; i++)
				for (Control c = display_.getFocusControl(); c != null; c = c.getParent())
					if (c == ring[i])
						at = i;
			Control next = ring[((at + ((e.stateMask & SWT.SHIFT) != 0 ? ring.length - 1: 1)) % ring.length + ring.length) % ring.length];
			if (next != null && !next.isDisposed() && next.isVisible())
				next.setFocus();
			e.doit = false;
		};
		display_.addFilter(SWT.KeyDown, f6);
		shell_.addListener(SWT.Dispose, e -> display_.removeFilter(SWT.KeyDown, f6));
		profileTable_.addTraverseListener(event -> {
			if ((event.stateMask == SWT.MOD1) && (event.detail == SWT.TRAVERSE_RETURN))
				doEditProfile(false);
			else if ((event.stateMask == SWT.SHIFT) && (event.detail == SWT.TRAVERSE_RETURN))
				doRunProfile(ProfileRunMode.SETUP, false);
			else if (event.detail == SWT.TRAVERSE_RETURN)
				doRunProfile(ProfileRunMode.NORMAL, false);
		});
		profileTable_.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				if (delayedAction_ == null || !delayedAction_.isAlive()) {
					int delay = settings_.getIntValue("gui", "profileinfo_delay");
					delayedAction_ = new DelayedAction(display_, x -> displayProfileInformation(x), false, delay);
					delayedAction_.start();
				} else if (delayedAction_.isAlive()) {
					delayedAction_.restart();
				}
			}
		});

		DropTarget target = new DropTarget(profileTable_.getControl(), DND.DROP_MOVE | DND.DROP_COPY | DND.DROP_DEFAULT);
		target.setTransfer(FileTransfer.getInstance());
		target.addDropListener(new DropTargetAdapter() {
			@Override
			public void drop(DropTargetEvent event) {
				String[] filenames = (String[])event.data;
				if ((filenames != null) && (filenames.length == 1) && filenames[0].toLowerCase().endsWith(".conf") && (event.item instanceof org.eclipse.swt.widgets.TableItem item)) {
					// a DOSBox configuration dropped onto a profile: take over its settings
					int index = item.getParent().indexOf(item);
					if (index != -1) {
						profileTable_.setSelection(index);
						doImportConf(index, filenames[0]);
						return;
					}
				}
				if (filenames != null && filenames.length >= 1)
					doAddProfile(filenames[0], filenames);
			}
		});
	}

	private void rebuildProfilesTable() {
		Set<Integer> selectedProfileIds = getSelectedProfileIds();

		initColumnIds();

		for (CTabItem tab: filterFolder_.getItems())
			tab.setControl(null);
		profileTable_.dispose();

		constructProfilesList();

		updateProfilesList(selectedProfileIds);
	}

	/** the profile assistant; alpha 61: then the tried settings for the game, if DBGL knows some */
	private void addWithWizard() {
		Profile profile = new AddGameWizardDialog(shell_).open();
		updateWithAddedProfile(profile);
		if (profile != null)
			offerGameSettings(java.util.Set.of(profile.getId()));
	}

	/** the ids of all profiles, whatever the list shows; empty if they cannot be read */
	private java.util.Set<Integer> profileIds() {
		try {
			return new ProfileRepository().list("", null, dbversionsList_).stream().map(Profile::getId).collect(java.util.stream.Collectors.toCollection(HashSet::new));
		} catch (SQLException | RuntimeException e) {
			return new HashSet<>();
		}
	}

	/** alpha 61: settings that proved themselves for the games just added (GameSettings), taken over if the user wants them */
	private void offerGameSettings(java.util.Set<Integer> ids) {
		try {
			List<Profile> all = new ProfileRepository().list(" ORDER BY LOWER(GAM.TITLE)", null, dbversionsList_);
			List<Profile> known = all.stream().filter(p -> ids.contains(p.getId()) && ((org.dbgl.util.GameSettings.find(p.getTitle(), false) != null) || (org.dbgl.util.GameSettings.find(p.getTitle(), true) != null))).toList();
			if (known.isEmpty())
				return;
			java.util.Map<Profile, List<org.dbgl.util.ProfileFindings.Finding>> found = new java.util.LinkedHashMap<>();
			org.dbgl.util.ProfileFindings.Result[] checked = new org.dbgl.util.ProfileFindings.Result[1];
			org.eclipse.swt.custom.BusyIndicator.showWhile(display_, () -> checked[0] = org.dbgl.util.ProfileFindings.collect(known, all, dbversionsList_, text_));
			for (java.util.Map.Entry<Profile, List<org.dbgl.util.ProfileFindings.Finding>> e: checked[0].profiles().entrySet()) {
				List<org.dbgl.util.ProfileFindings.Finding> of = e.getValue().stream().filter(f -> org.dbgl.util.ProfileFindings.GAME_SETTINGS.equals(f.kind()) || f.kind().equals("paw1942jemmex")).toList();
				if (!of.isEmpty())
					found.put(e.getKey(), of);
			}
			if (found.isEmpty())
				return;
			java.util.Map<Profile, List<org.dbgl.util.ProfileFindings.Finding>> chosen = org.dbgl.gui.controls.GameSettingsDialog.open(shell_, found);
			if (chosen.isEmpty())
				return;
			try {
				for (java.util.Map.Entry<Profile, List<org.dbgl.util.ProfileFindings.Finding>> e: chosen.entrySet())
					org.dbgl.util.ProfileFindings.apply(e.getKey(), e.getValue(), dbversionsList_);
			} finally { // also if one of the files could not be written
				found.keySet().forEach(p -> org.dbgl.util.ProfileWarnings.forget(p.getId()));
				updateProfilesList(ids);
				displayProfileInformation(false);
			}
		} catch (IOException | SQLException | RuntimeException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	private void updateWithAddedProfile(Profile profile) {
		if (profile != null) {
			if (settings_.getBooleanValue("gui", "autosortonupdate") || (filterFolder_.getSelectionIndex() > 0)) {
				updateProfilesList(new HashSet<>(Arrays.asList(profile.getId())));
			} else {
				profilesList_.add(profile);
				noImagesCaptures_ = null;
				addProfileToTable(profile);
				profileTable_.setSelection(profileTable_.getItemCount() - 1);
				profileTable_.setFocus();
			}
			displayProfileInformation(false);
		}
	}

	private void updateProfileListAfterEdit(int index, Profile profile) {
		boolean quickUpdate = true;
		if (settings_.getBooleanValue("gui", "autosortonupdate") || (filterFolder_.getSelectionIndex() > 0)) {
			try {
				profilesList_ = listProfiles();
				if (index != BaseRepository.indexOf(profilesList_, profile))
					quickUpdate = false;
			} catch (SQLException e) {
				Mess_.on(shell_).exception(e).warning();
			}
		}
		if (quickUpdate) {
			profilesList_.set(index, profile);
			setProfileTableItem(profileTable_.getItem(index), profile);
		} else {
			updateProfilesList(new HashSet<>(Arrays.asList(profile.getId())));
		}
	}

	/** alpha 49: series suggested from the titles of all profiles (whatever the filter); what is ticked is taken over */
	private void doSuggestSeries() {
		List<org.dbgl.util.SeriesSuggester.Suggestion> suggestions;
		try {
			suggestions = org.dbgl.util.SeriesSuggester.suggest(new ProfileRepository().list("", "", dbversionsList_).stream().filter(p -> !p.isDisabled()).toList());
		} catch (SQLException e) {
			Mess_.on(shell_).exception(e).warning();
			return;
		}
		if (suggestions.isEmpty()) {
			Mess_.on(shell_).key("dialog.series.none").display();
			return;
		}
		Integer done = new SeriesDialog(shell_, suggestions).open();
		if ((done != null) && (done > 0)) {
			updateProfilesList(getSelectedProfileIds());
			displayProfileInformation(false);
		}
	}

	/** alpha 48: the ids of all profiles (whatever the filter) */
	private void doImportDfendProfiles() {
		doImportDfendProfiles(false);
	}

	/** D-Fend Reloaded, or (alpha 54: also from the welcome wizard) a game archive of DFendX */
	private void doImportDfendProfiles(boolean dfendX) {
		DosboxVersion defaultDbversion = requireDefaultDBVersion();
		if (defaultDbversion == null)
			return;

		if (settings_.getIntValue("profiledefaults", "confpath") == 1)
			Mess_.on(shell_).key("dialog.main.notice.dfendimportconflocation", SettingsDialog.getConfLocations().get(0)).display();

		Set<Integer> before = allProfileIds();
		if ((dfendX ? new DFendImportDialog(shell_, defaultDbversion, true): new DFendImportDialog(shell_, defaultDbversion)).open() != null)
			showImportedProfiles(before);
	}

	/** alpha 53: the welcome wizard by itself at the first start (no profiles yet); who has profiles never gets it by itself */
	private void welcomeIfDue() {
		if (shell_.isDisposed() || (profilesList_ == null))
			return;
		boolean shown = settings_.getBooleanValue(WelcomeWizard.SECTION, WelcomeWizard.SHOWN);
		if (WelcomeWizard.due(shown, profilesList_.size()))
			doWelcomeWizard();
		else if (!shown)
			settings_.setBooleanValue(WelcomeWizard.SECTION, WelcomeWizard.SHOWN, true);
	}

	/** alpha 53: language and appearance, DOSBox, the first games; DBGL starts again for a new language or appearance */
	private void doWelcomeWizard() {
		WelcomeWizard.Result r = WelcomeWizard.open(shell_, new WelcomeWizard.Actions() {
			@Override
			public List<String[]> dosboxVersions() {
				return dbversionsList_.stream().filter(v -> !org.dbgl.util.Scummvm.is(v)).map(v -> new String[] {v.getTitle(), v.getPath().getPath()}).toList();
			}

			@Override
			public void enterFoundDosbox() {
				enterFoundDosboxQuietly();
			}

			@Override
			public void locateDosbox() {
				doLocateDosbox(true);
			}

			@Override
			public void downloadDosbox() {
				doDownloadDosbox();
			}

			@Override
			public void watchDosbox(Runnable changed) {
				dosboxListWatcher_ = changed;
			}

			@Override
			public int profileCount() {
				return profilesList_.size();
			}

			@Override
			public void importFolder() {
				importScanFolder(); // alpha 53 (TEST24): one import from a folder, known and other games
			}

			@Override
			public void importZips() {
				doAddGameFromZip(); // alpha 54
			}

			@Override
			public void importStoreGames() {
				doImportStoreGames();
			}

			@Override
			public void importLaunchBox() {
				doImportLaunchBox();
			}

			@Override
			public void importExo() {
				doImportExo();
			}

			@Override
			public boolean scummvmWanted() {
				return settings_.getBooleanValue("gui", org.dbgl.util.Scummvm.SETTING);
			}

			@Override
			public void importScummvm() {
				doImportScummvm();
			}

			@Override
			public void importDfend() {
				doImportDfendProfiles();
			}

			@Override
			public void importDfendX() {
				doImportDfendProfiles(true); // alpha 54
			}

			@Override
			public void fetchCovers() {
				doCoverBatch();
			}

			@Override
			public void completeProfiles() {
				doCompleteProfiles(true);
			}

		});
		dosboxListWatcher_ = null;
		if (r.processRestart())
			requestProcessRestart();
		if (r.restart()) {
			result_ = true;
			shell_.close();
		}
	}

	private Set<Integer> allProfileIds() {
		try {
			return new ProfileRepository().list("", "", dbversionsList_).stream().map(Profile::getId).collect(java.util.stream.Collectors.toSet());
		} catch (SQLException e) {
			return Set.of();
		}
	}

	/** alpha 59: what the Windows 95/98 of a profile has (drivers, DirectX, ...); for a game next to the Windows it is built on */
	private void showWin9xEquipment(File image, Profile prof) {
		File base = new File(image.getParentFile(), org.dbgl.util.Win9xSetup.BASE);
		String language = org.dbgl.util.Win9xSetup.info(base)[1];
		org.dbgl.util.Win9xEquipment.Report own, below = null;
		shell_.setCursor(display_.getSystemCursor(SWT.CURSOR_WAIT));
		try {
			boolean voodoo = !"false".equalsIgnoreCase(StringUtils.trimToEmpty(prof.getCombinedConfigurationForReading().getValue("voodoo", "voodoo_card")));
			own = org.dbgl.util.Win9xEquipment.read(image, language, voodoo);
			if (!org.dbgl.util.Win9xSetup.canonical(image).equals(org.dbgl.util.Win9xSetup.canonical(base)))
				below = org.dbgl.util.Win9xEquipment.read(base, language, voodoo);
		} finally {
			shell_.setCursor(null);
		}
		if (own == null)
			Mess_.on(shell_).key("dialog.win9xinfo.unread", new Object[] {image.getPath()}).warning();
		else
			new Win9xInfoDialog(shell_, prof.getTitle(), own, below).open();
	}

	/** alpha 59: which profiles belong to this Windows 95/98: its own and those of its games; one can be gone to from there */
	private void showWin9xLinked(File base, Profile current) {
		List<org.dbgl.util.Win9xSetup.Linked> linked;
		shell_.setCursor(display_.getSystemCursor(SWT.CURSOR_WAIT));
		try {
			linked = org.dbgl.util.Win9xSetup.linked(base, new ProfileRepository().list("", null, dbversionsList_));
		} catch (SQLException e) {
			Mess_.on(shell_).exception(e).warning();
			return;
		} finally {
			shell_.setCursor(null);
		}
		Integer id = new Win9xLinkedDialog(shell_, base, linked, current.getId()).open();
		if (id != null)
			showProfiles(Set.of(id));
	}

	/** alpha 59: the same for a Windows 3.x: the profiles that start it or a game in it */
	private void showWin3Linked(File windows, Profile current) {
		List<org.dbgl.util.Win9xSetup.Linked> linked;
		shell_.setCursor(display_.getSystemCursor(SWT.CURSOR_WAIT));
		try {
			linked = org.dbgl.util.Win3Shared.linked(windows, new ProfileRepository().list("", null, dbversionsList_));
		} catch (SQLException e) {
			Mess_.on(shell_).exception(e).warning();
			return;
		} finally {
			shell_.setCursor(null);
		}
		Integer id = Win9xLinkedDialog.ofWindows3(shell_, windows, linked, current.getId()).open();
		if (id != null)
			showProfiles(Set.of(id));
	}

	/** alpha 49: the parts of the series of the chosen profile ("3. Space Quest III"), the chosen one marked; greyed without a series */
	private void fillSeriesMenu(Menu seriesMenu) {
		for (MenuItem it: seriesMenu.getItems())
			it.dispose();
		int index = profileTable_.getSelectionIndex();
		Profile prof = index == -1 ? null: profilesList_.get(index);
		List<ProfileRepository.SeriesMember> members = new ArrayList<>();
		if ((prof != null) && !prof.getSeriesName().isEmpty()) {
			try {
				members = new ProfileRepository().listSeriesMembers(prof.getSeriesName());
			} catch (SQLException e) {
				e.printStackTrace();
			}
		}
		seriesMenu.getParentItem().setEnabled(members.size() > 1);
		for (ProfileRepository.SeriesMember m: members) {
			MenuItem item = new MenuItem(seriesMenu, SWT.RADIO);
			item.setText(((m.part() > 0 ? m.part() + ". ": "") + m.title()).replace("&", "&&"));
			item.setSelection(m.id() == prof.getId());
			item.addSelectionListener(new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent event) {
					if (item.getSelection() && (m.id() != prof.getId()))
						showProfiles(Set.of(m.id()));
				}
			});
		}
	}

	/** the given profiles chosen in the list; if the filter of the tab leaves them out, the first tab (all) */
	private void showProfiles(Set<Integer> ids) {
		updateProfilesList(ids);
		if (profilesList_.stream().noneMatch(p -> ids.contains(p.getId())) && (filterFolder_.getItemCount() > 0) && (filterFolder_.getSelectionIndex() != 0)) {
			filterFolder_.setSelection(0);
			updateProfilesAfterTabAction();
			updateProfilesList(ids);
		}
		displayProfileInformation(false);
		if (profilesList_.stream().noneMatch(p -> ids.contains(p.getId())) && disabledIds().stream().anyMatch(ids::contains))
			doDisabledProfiles(ids); // alpha 59: it is there only
	}

	/** alpha 48: after an import, the new profiles chosen in the list; if the filter of the tab leaves them out, the first tab (all) */
	private void showImportedProfiles(Set<Integer> before) {
		Set<Integer> added = new java.util.HashSet<>(allProfileIds());
		added.removeAll(before);
		if (added.isEmpty()) {
			updateProfilesList(getSelectedProfileIds());
		} else {
			updateProfilesList(added);
			if (profilesList_.stream().noneMatch(p -> added.contains(p.getId())) && (filterFolder_.getItemCount() > 0) && (filterFolder_.getSelectionIndex() != 0)) {
				filterFolder_.setSelection(0);
				updateProfilesAfterTabAction();
				updateProfilesList(added);
			}
		}
		displayProfileInformation(false);
	}

	/** the profiles chosen last in any tab, see {@link #updateProfilesAfterTabAction} */
	private Set<Integer> chosenBeforeTabs_ = Set.of();

	private void updateProfilesAfterTabAction() {
		int tabIndex = filterFolder_.getSelectionIndex();
		settings_.setIntValue("gui", "filtertab", tabIndex);
		filterClause_ = filtersList_.get(tabIndex).getFilter();
		// alpha 59: a tab without the chosen profile (e.g. "With problems") chooses none; back in a tab that has it, it is chosen again
		Set<Integer> chosen = getSelectedProfileIds();
		if (!chosen.isEmpty())
			chosenBeforeTabs_ = chosen;
		updateProfilesList(chosenBeforeTabs_);
		if (profileTable_.getSelectionCount() > 0)
			profileTable_.showSelection();
		showSearchCount();
		displayProfileInformation(false);
	}

	/** the same space between all groups of buttons in the toolbar */
	private static final int TOOLBAR_SEPARATOR = 12;

	/** a name below a toolbar button that changes with what it shows (as a tooltip when only symbols are wanted) */
	private void setToolItemLabel(ToolItem item, String label) {
		if (item == null || item.isDisposed())
			return; // hidden by the user (alpha 48)
		if (settings_.getIntValue("gui", "buttondisplay") == 2) {
			item.setToolTipText(label);
		} else if (item.getData(TB_TEXT) != null) {
			item.setData(TB_TEXT, label); // only its symbol is shown just now
		} else if (item.getData(TB_SHORT) != null) {
			item.setData(TB_SHORT, label); // its short name is shown just now
			item.setText(label.replace("...", "").replace("\u2026", "").strip());
		} else {
			item.setText(label);
			item.getParent().getParent().layout(true, true);
		}
	}

	private void toggleProfileViewType(ViewType newViewType) {
		if ((viewSelector_ != null) && !viewSelector_.isDisposed()) {
			viewSelector_.setImage(ImageService.getResourceImage(shell_.getDisplay(), newViewType.getImage()));
			viewSelector_.setToolTipText(text_.get(newViewType.getDisplayName()));
		}
		setToolItemLabel(viewSelector_, text_.get(newViewType.getDisplayName()));
		settings_.setValue("gui", "viewstyle", newViewType.getName().toLowerCase());
		int index = currentViewIndex();
		if (index > 0) // remember the size per kind, for the List | Tiles | Boxes buttons
			settings_.setIntValue("gui", kindOfView(index) == 1 ? "viewsize_tiles": "viewsize_boxes", (index - 1) % 3);
		for (int k = 0; k < viewKindItems_.length; k++)
			if ((viewKindItems_[k] != null) && !viewKindItems_[k].isDisposed())
				viewKindItems_[k].setSelection(k == kindOfView(index));
		for (int i = 0; i < viewMenuItems_.length; i++)
			if (viewMenuItems_[i] != null)
				viewMenuItems_[i].setSelection(i == index);
		settings_.setBooleanValue("gui", "viewhintshown", true); // found it: no more hint
		if ((viewHint_ != null) && !viewHint_.isDisposed()) {
			Composite p = viewHint_.getParent();
			viewHint_.dispose();
			p.layout();
		}
		prepareTiles(newViewType);
		rebuildProfilesTable();
		applyScreenshotRule(); // alpha 49: the screenshots below the list as the settings say for this view
	}

	private ToolItem screenshotsItem_;

	/** alpha 49: what the settings say about the screenshots below the profiles in the view shown: 0 as chosen, 1 shown, 2 hidden */
	private int screenshotRule() {
		int rule = settings_.getIntValue("gui", new String[] {"screenshots_list", "screenshots_tiles", "screenshots_boxes"}[kindOfView(currentViewIndex())]);
		return (rule < 0) || (rule > 2) ? 0: rule;
	}

	/** alpha 49: shown or hidden as the settings say for this view; without a rule, as last chosen with the button */
	private void applyScreenshotRule() {
		if (StringUtils.isBlank(settings_.getValue("gui", "screenshotsmanual"))) // the first time: what was chosen until now
			settings_.setBooleanValue("gui", "screenshotsmanual", settings_.getBooleanValue("gui", "screenshotsvisible"));
		int rule = screenshotRule();
		boolean want = rule == 1 || ((rule == 0) && settings_.getBooleanValue("gui", "screenshotsmanual"));
		if (want != settings_.getBooleanValue("gui", "screenshotsvisible"))
			setScreenshotsVisible(want);
	}

	/** alpha 52: the screenshots at the right above the description (as set), if the description is shown; else below the list */
	private boolean screenshotsRight() {
		return "right".equals(settings_.getValue("gui", "screenshotsposition")) && settings_.getBooleanValue("gui", "notesvisible");
	}

	/** alpha 52: the screenshots in their place, the other place hidden */
	private void placeScreenshots() {
		if ((scrolledCompositeForThumbs_ == null) || scrolledCompositeForThumbs_.isDisposed() || (rightThumbs_ == null) || rightThumbs_.isDisposed())
			return;
		boolean visible = settings_.getBooleanValue("gui", "screenshotsvisible");
		boolean right = screenshotsRight();
		((GridData)scrolledCompositeForThumbs_.getLayoutData()).exclude = !visible || right;
		scrolledCompositeForThumbs_.setVisible(visible && !right);
		boolean rightShown = visible && right && (rightThumbs_.getChildren().length > 0);
		((GridData)rightThumbs_.getLayoutData()).exclude = !rightShown;
		rightThumbs_.setVisible(rightShown);
		scrolledCompositeForThumbs_.getParent().layout();
		rightThumbs_.getParent().layout();
	}

	/** the screenshots below the profiles shown or hidden, the button in the toolbar (if it is there) with it */
	private void setScreenshotsVisible(boolean visible) {
		if ((scrolledCompositeForThumbs_ == null) || scrolledCompositeForThumbs_.isDisposed())
			return;
		settings_.setBooleanValue("gui", "screenshotsvisible", visible);
		placeScreenshots();
		if ((screenshotsItem_ != null) && !screenshotsItem_.isDisposed()) {
			screenshotsItem_.setSelection(visible);
			setToolItemLabel(screenshotsItem_, text_.get(visible ? "dialog.main.tb.screenshots.on": "dialog.main.tb.screenshots.off"));
		}
		displayProfileInformation(false);
	}

	/** how many images of the tiles and boxes are read in advance (the rest when they are scrolled to) */
	private static final int PREPARED_TILES = 240;

	/**
	 * Tiles and boxes: read and scale the first images in the background, with a progress bar, instead of the window hanging
	 * while they are drawn. Cancel just shows the view without waiting.
	 */
	private void prepareTiles(ViewType viewType) {
		ProfilesListType type;
		try {
			type = ProfilesListType.valueOf(viewType.getName().toUpperCase());
		} catch (IllegalArgumentException e) {
			return;
		}
		if ((type == ProfilesListType.TABLE) || (shell_.getMonitor().getZoom() != 100) || profilesList_.isEmpty())
			return;
		String kind = type.name().toLowerCase().replace("_tiles", "_tile").replace("_boxes", "_box");
		int width = settings_.getIntValue("gui", kind + "_width") - 4;
		int height = settings_.getIntValue("gui", kind + "_height") - 22;
		boolean keepAspect = settings_.getBooleanValue("gui", "screenshotscolumnkeepaspectratio");
		// the selected ones first, they are shown
		Set<Integer> selected = getSelectedProfileIds();
		List<String> captures = new ArrayList<>();
		profilesList_.stream().filter(p -> selected.contains(p.getId())).forEach(p -> captures.add(p.getCapturesString()));
		profilesList_.stream().filter(p -> !selected.contains(p.getId())).limit(PREPARED_TILES).forEach(p -> captures.add(p.getCapturesString()));
		java.util.concurrent.atomic.AtomicInteger done = new java.util.concurrent.atomic.AtomicInteger();
		try {
			org.dbgl.gui.controls.BusyTask.run(shell_, text_.get("dialog.main.view.preparing"), done, captures.size(), () -> {
				for (String c: captures) {
					File[] thumbs = new org.dbgl.model.ThumbInfo(c).getAllThumbs();
					if (thumbs.length > 0)
						ImageService.prepareResizedImage(width, height, keepAspect, thumbs[0].getPath());
					done.incrementAndGet();
				}
				return null;
			});
		} catch (org.dbgl.gui.controls.BusyTask.Cancelled e) {
			// show the view now, the remaining images come when drawn
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	/** the 7 views: list, then small, medium and large tiles, then small, medium and large boxes */
	private static final ViewType[] VIEWS = {new ViewType(ProfilesListType.TABLE.toString(), ImageService.IMG_TABLE, "dialog.main.profiles.viewtype.table"),
			new ViewType(ProfilesListType.SMALL_TILES.toString(), ImageService.IMG_TILES_SMALL, "dialog.main.profiles.viewtype.smalltiles"),
			new ViewType(ProfilesListType.MEDIUM_TILES.toString(), ImageService.IMG_TILES_MEDIUM, "dialog.main.profiles.viewtype.mediumtiles"),
			new ViewType(ProfilesListType.LARGE_TILES.toString(), ImageService.IMG_TILES_LARGE, "dialog.main.profiles.viewtype.largetiles"),
			new ViewType(ProfilesListType.SMALL_BOXES.toString(), ImageService.IMG_BOXES_SMALL, "dialog.main.profiles.viewtype.smallboxes"),
			new ViewType(ProfilesListType.MEDIUM_BOXES.toString(), ImageService.IMG_BOXES_MEDIUM, "dialog.main.profiles.viewtype.mediumboxes"),
			new ViewType(ProfilesListType.LARGE_BOXES.toString(), ImageService.IMG_BOXES_LARGE, "dialog.main.profiles.viewtype.largeboxes")};
	private final ToolItem[] viewKindItems_ = new ToolItem[3];
	private final MenuItem[] viewMenuItems_ = new MenuItem[VIEWS.length];
	private Composite viewHint_;

	private int currentViewIndex() {
		String style = settings_.getValue("gui", "viewstyle");
		for (int i = 0; i < VIEWS.length; i++)
			if (VIEWS[i].getName().equalsIgnoreCase(style))
				return i;
		return 0;
	}

	/** 0 list, 1 tiles, 2 boxes */
	private static int kindOfView(int index) {
		return index == 0 ? 0: (index <= 3 ? 1: 2);
	}

	/** the View menu: all 7 views, Ctrl+1 to Ctrl+7 */
	private void createViewMenu(Menu appMenuBar) {
		Menu viewMenu = createMenu(appMenuBar, "dialog.main.menu.view");
		for (int i = 0; i < VIEWS.length; i++) {
			if ((i == 1) || (i == 4))
				new MenuItem(viewMenu, SWT.SEPARATOR);
			final int index = i;
			MenuItem item = new MenuItem(viewMenu, SWT.RADIO);
			item.setText(text_.get(VIEWS[i].getDisplayName()) + (SystemUtils.IS_OSX ? "\tCmd+": "\tCtrl+") + (i + 1));
			item.setAccelerator(SWT.MOD1 | ('1' + i));
			item.setImage(ImageService.getResourceImage(shell_.getDisplay(), VIEWS[i].getImage()));
			item.addListener(SWT.Selection, e -> {
				if (item.getSelection() && (currentViewIndex() != index))
					toggleProfileViewType(VIEWS[index]);
			});
			viewMenuItems_[i] = item;
		}
		viewMenuItems_[currentViewIndex()].setSelection(true);
		// alpha 48: the TV mode (full screen, keyboard or game controller)
		new MenuItem(viewMenu, SWT.SEPARATOR);
		MenuItem tv = new MenuItem(viewMenu, SWT.PUSH);
		tv.setText(text_.get("dialog.main.menu.tvmode") + "\tF11");
		tv.setAccelerator(SWT.F11);
		tv.setImage(ImageService.getResourceImage(shell_.getDisplay(), ImageService.IMG_CONTROLLER));
		tv.addListener(SWT.Selection, e -> doTvMode());
	}

	private Composite hintParent_;
	private Control hintBelow_;

	/**
	 * alpha 48: at the first start with profiles, a bar above the list: the TV mode is there (keyboard or XInput controller), to try
	 * it at once, and covers can be fetched for the profiles without pictures. A bar and not a window, so that it does not come in
	 * the way of the questions at the start (e.g. after an update). It goes for good with any of its buttons; meanwhile the hint
	 * about tiles and boxes waits.
	 */
	private void createTvHint() {
		if (settings_.getBooleanValue("gui", "tvhintshown") || profilesList_.isEmpty() || (hintParent_ == null) || hintParent_.isDisposed())
			return;
		if ((viewHint_ != null) && !viewHint_.isDisposed())
			viewHint_.dispose(); // shown at a later start
		Composite bar = new Composite(hintParent_, SWT.BORDER);
		bar.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		GridLayout layout = new GridLayout(5, false);
		layout.marginHeight = 2;
		bar.setLayout(layout);
		Label icon = new Label(bar, SWT.NONE);
		icon.setImage(ImageService.getResourceImage(shell_.getDisplay(), ImageService.IMG_NOTICE)); // alpha 49: the same sign for every hint
		icon.setLayoutData(new GridData(SWT.BEGINNING, SWT.BEGINNING, false, false));
		Label text = new Label(bar, SWT.WRAP);
		text.setText(text_.get("dialog.main.tvhint").replace("\n\n", " ").replace("\n", " "));
		GridData td = new GridData(SWT.FILL, SWT.CENTER, true, false);
		td.widthHint = 400;
		text.setLayoutData(td);
		Runnable close = () -> {
			settings_.setBooleanValue("gui", "tvhintshown", true);
			if (!bar.isDisposed()) {
				Composite p = bar.getParent();
				bar.dispose();
				p.layout();
			}
		};
		Button tryIt = new Button(bar, SWT.PUSH);
		tryIt.setText(text_.get("dialog.main.tvhint.try"));
		tryIt.addListener(SWT.Selection, e -> {
			close.run();
			display_.asyncExec(this::doTvMode);
		});
		Button covers = new Button(bar, SWT.PUSH);
		covers.setText(text_.get("dialog.main.tvhint.covers"));
		covers.addListener(SWT.Selection, e -> {
			close.run();
			display_.asyncExec(this::doCoverBatch);
		});
		Button never = new Button(bar, SWT.PUSH);
		never.setText(text_.get("dialog.main.view.hint.never"));
		never.addListener(SWT.Selection, e -> close.run());
		if (DarkTheme.forced()) {
			for (Control c: new Control[] {bar, icon, text}) {
				c.setBackground(DarkTheme.toolbarBackground);
				c.setForeground(DarkTheme.defaultForeground);
			}
		}
		bar.moveBelow(hintBelow_);
		hintParent_.layout(true, true);
	}

	/**
	 * Alpha 49: the check for new versions of the Extended Edition is off unless turned on. Once, a bar offers to turn it on
	 * (DBGL then asks GitHub once a day); "No thanks" or turning it on closes it for good.
	 */
	private void createUpdateHint() {
		if (settings_.getBooleanValue(org.dbgl.util.EditionUpdateChecker.SECTION, org.dbgl.util.EditionUpdateChecker.CHECK) || settings_.getBooleanValue("gui", "updatehintshown") || (hintParent_ == null)
				|| hintParent_.isDisposed())
			return;
		Composite bar = new Composite(hintParent_, SWT.BORDER);
		bar.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		GridLayout layout = new GridLayout(4, false);
		layout.marginHeight = 2;
		bar.setLayout(layout);
		Label icon = new Label(bar, SWT.NONE);
		icon.setImage(ImageService.getResourceImage(shell_.getDisplay(), ImageService.IMG_NOTICE)); // alpha 49: the same sign for every hint
		icon.setLayoutData(new GridData(SWT.BEGINNING, SWT.BEGINNING, false, false));
		Label text = new Label(bar, SWT.WRAP);
		text.setText(text_.get("dialog.main.updatehint", new Object[] {Constants.EDITION_NAME}));
		GridData td = new GridData(SWT.FILL, SWT.CENTER, true, false);
		td.widthHint = 400;
		text.setLayoutData(td);
		Runnable close = () -> {
			settings_.setBooleanValue("gui", "updatehintshown", true);
			if (!bar.isDisposed()) {
				Composite p = bar.getParent();
				bar.dispose();
				p.layout(true, true);
			}
		};
		Button on = new Button(bar, SWT.PUSH);
		on.setText(text_.get("dialog.main.updatehint.on"));
		on.addListener(SWT.Selection, e -> {
			settings_.setBooleanValue(org.dbgl.util.EditionUpdateChecker.SECTION, org.dbgl.util.EditionUpdateChecker.CHECK, true);
			close.run();
		});
		Button no = new Button(bar, SWT.PUSH);
		no.setText(text_.get("dialog.main.updatehint.no"));
		no.addListener(SWT.Selection, e -> close.run());
		if (DarkTheme.forced()) {
			for (Control c: new Control[] {bar, icon, text}) {
				c.setBackground(DarkTheme.toolbarBackground);
				c.setForeground(DarkTheme.defaultForeground);
			}
		}
		bar.moveBelow(hintBelow_);
		hintParent_.layout(true, true);
	}

	private Composite tbRow_;
	private boolean toolbarResetHintShown_;

	/** alpha 49: once after the update: the toolbar was set back to the order as built, why, and how to arrange it again */
	private void createToolbarResetHint() {
		if (toolbarResetHintShown_ || !settings_.getBooleanValue("gui", "toolbarresethint") || (hintParent_ == null) || hintParent_.isDisposed())
			return;
		toolbarResetHintShown_ = true;
		Composite bar = new Composite(hintParent_, SWT.BORDER);
		bar.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		GridLayout layout = new GridLayout(4, false);
		layout.marginHeight = 2;
		bar.setLayout(layout);
		Label icon = new Label(bar, SWT.NONE);
		icon.setImage(ImageService.getResourceImage(shell_.getDisplay(), ImageService.IMG_NOTICE));
		icon.setLayoutData(new GridData(SWT.BEGINNING, SWT.BEGINNING, false, false));
		Label text = new Label(bar, SWT.WRAP);
		// where the button for it is in the settings, in the words of the language
		String where = text_.get("dialog.main.menu.adjustsettings").replace("&", "").replace("...", "").strip() + " > " + text_.get("dialog.settings.tab.gui") + " > "
				+ text_.get("dialog.settings.profileoverview");
		text.setText(text_.get("dialog.main.toolbarresethint", new Object[] {where}));
		GridData td = new GridData(SWT.FILL, SWT.CENTER, true, false);
		td.widthHint = 400;
		text.setLayoutData(td);
		Runnable close = () -> {
			settings_.setBooleanValue("gui", "toolbarresethint", false);
			if (!bar.isDisposed()) {
				Composite p = bar.getParent();
				bar.dispose();
				p.layout(true, true);
			}
		};
		Button customize = new Button(bar, SWT.PUSH);
		customize.setText(text_.get("dialog.main.tb.customize"));
		customize.addListener(SWT.Selection, e -> {
			close.run();
			if ((tbRow_ != null) && !tbRow_.isDisposed())
				customizeToolbar(shell_, tbRow_);
		});
		Button ok = new Button(bar, SWT.PUSH);
		ok.setText(text_.get("dialog.main.javahint.ok"));
		ok.addListener(SWT.Selection, e -> close.run());
		if (DarkTheme.forced()) {
			for (Control c: new Control[] {bar, icon, text}) {
				c.setBackground(DarkTheme.toolbarBackground);
				c.setForeground(DarkTheme.defaultForeground);
			}
		}
		bar.moveBelow(hintBelow_);
		hintParent_.layout(true, true);
	}

	/** alpha 48: the profiles of the list in the TV mode; a game started there counts like one started here */
	private void doTvMode() {
		int index = profileTable_.getSelectionIndex();
		Profile current = (index >= 0 && index < profilesList_.size()) ? profilesList_.get(index): null;
		org.dbgl.gui.tv.TvMode.open(shell_, profilesList_, current, this::runProfileFromTvMode);
		updateProfilesList(getSelectedProfileIds());
	}

	/**
	 * alpha 48: a profile started from outside (Steam, "dbgl --run"), on any thread; it counts like one started here
	 * @return the thread that ends with the game, or null
	 */
	public Thread runProfileById(int id) {
		Thread[] game = new Thread[1];
		if (display_.isDisposed())
			return null;
		display_.syncExec(() -> {
			try {
				List<Profile> found = new ProfileRepository().list("", "GAM.ID = " + id, dbversionsList_);
				if (found.isEmpty())
					return;
				Thread before = ExecuteUtils.lastStarted();
				ExecuteUtils.fromOutside(display_, () -> runProfileFromTvMode(found.get(0)));
				game[0] = (ExecuteUtils.lastStarted() != before) ? ExecuteUtils.lastStarted(): null;
				updateProfilesList(getSelectedProfileIds());
			} catch (SQLException e) {
				Mess_.on(shell_).exception(e).warning();
			}
		});
		return game[0];
	}

	private void runProfileFromTvMode(Profile prof) {
		try {
			String warningsLog = prof.resetAndLoadConfiguration();
			if (StringUtils.isNotEmpty(warningsLog))
				System.out.println(warningsLog);
			if (!startAllowed(prof, ProfileRunMode.NORMAL, false))
				return;
			Thread before = ExecuteUtils.lastStarted();
			ExecuteUtils.doRunProfile(ProfileRunMode.NORMAL, prof, false, display_);
			if (ExecuteUtils.lastStarted() != before) // (not if a question was answered with no)
				new ProfileRepository().registerRun(prof);
		} catch (IOException | SQLException e) {
			Mess_.on(askingShell()).exception(e).warning();
		}
	}

	/** once, while the list view is used: a small bar that tells about the tile and box views */
	private void createViewHint(Composite parent, Control below) {
		if (settings_.getBooleanValue("gui", "viewhintshown") || (currentViewIndex() != 0))
			return;
		viewHint_ = new Composite(parent, SWT.BORDER);
		viewHint_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		GridLayout layout = new GridLayout(4, false);
		layout.marginHeight = 2;
		viewHint_.setLayout(layout);
		Label icon = new Label(viewHint_, SWT.NONE);
		icon.setImage(ImageService.getResourceImage(shell_.getDisplay(), ImageService.IMG_NOTICE)); // alpha 49: the same sign for every hint
		Label text = new Label(viewHint_, SWT.WRAP);
		text.setText(text_.get("dialog.main.view.hint"));
		text.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		Button tryIt = new Button(viewHint_, SWT.PUSH);
		tryIt.setText(text_.get("dialog.main.view.hint.try"));
		tryIt.addListener(SWT.Selection, e -> display_.asyncExec(() -> toggleProfileViewType(VIEWS[2])));
		Button never = new Button(viewHint_, SWT.PUSH);
		never.setText(text_.get("dialog.main.view.hint.never"));
		if (DarkTheme.forced()) { // alpha 48: no light bar in the dark mode
			for (Control c: new Control[] {viewHint_, icon, text}) {
				c.setBackground(DarkTheme.toolbarBackground);
				c.setForeground(DarkTheme.defaultForeground);
			}
		}
		never.addListener(SWT.Selection, e -> {
			settings_.setBooleanValue("gui", "viewhintshown", true);
			Composite p = viewHint_.getParent();
			viewHint_.dispose();
			p.layout();
		});
		viewHint_.moveBelow(below);
	}

	@Override
	public void doReorder(int columnId, int dir) {
		Set<Integer> selectedProfiles = getSelectedProfileIds();
		try {
			orderingVector_.addOrdering(columnIds_[columnId], dir == SWT.UP);
			profilesList_ = listProfiles();
		} catch (SQLException e) {
			Mess_.on(shell_).exception(e).warning();
		}
		int top = profileTable_.getTopIndex();
		if (profileTable_.showRows(profilesList_.size())) {
			profileTable_.setTopIndex(top); // alpha 50: the rows are filled anew as they come into view
		} else {
			for (int i = 0; i < profilesList_.size(); i++) {
				setProfileTableItem(profileTable_.getItem(i), profilesList_.get(i));
			}
		}
		profileTable_.setSelection(getIndicesByIds(selectedProfiles));
		// alpha 49: the list follows the chosen profile to its new place (once the click on the heading is done with)
		display_.asyncExec(() -> {
			if (!shell_.isDisposed() && (profileTable_.getSelectionCount() > 0))
				profileTable_.showSelection();
		});
		settings_.setIntValues("gui", "sortcolumn", orderingVector_.getColumns());
		settings_.setBooleanValues("gui", "sortascending", orderingVector_.getAscendings());
	}

	private Menu createDosboxVersionsSubmenu(Menu parent, ProfileRunMode mode, boolean prepareOnly) {
		Menu dosboxVersionsSubMenu = new Menu(parent);
		for (DosboxVersion dbVersion: dbversionsList_) {
			MenuItem_.on(dosboxVersionsSubMenu).txt(dbVersion.getTitle()).listen(new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent event) {
					Profile prof = profilesList_.get(profileTable_.getSelectionIndex());
					try {
						String warningsLog = prof.resetAndLoadConfiguration();
						if (StringUtils.isNotEmpty(warningsLog))
							Mess_.on(shell_).txt(warningsLog).warning();
						if (!startAllowed(prof, mode, prepareOnly))
							return;
						ExecuteUtils.doRunProfile(mode, prof, dbVersion, prepareOnly, display_);
					} catch (IOException e) {
						Mess_.on(shell_).exception(e).warning();
					}
				}
			}).build();
		}
		return dosboxVersionsSubMenu;
	}

	private void displayProfileInformation(boolean forceRefresh) {
		boolean screenshotsVisible = settings_.getBooleanValue("gui", "screenshotsvisible");
		boolean notesVisible = settings_.getBooleanValue("gui", "notesvisible");
		int index = profileTable_.getSelectionIndex();
		if (index == -1) {
			if (screenshotsVisible)
				displayScreenshots(new File[] {});
			if (notesVisible) {
				notesField_.setText(StringUtils.EMPTY);
				displayLinks(new org.dbgl.model.Link[] {});
				playInfo_.setText(StringUtils.EMPTY);
			}
			if (!setupToolItem_.isDisposed())
				setupToolItem_.setEnabled(false);
		} else {
			settings_.setIntValue("gui", "selectedprofile", index);
			Profile prof = profilesList_.get(index);
			settings_.setIntValue("gui", "selectedprofileid", prof.getId()); // alpha 56: for "jump to it at the start"
			ThumbInfo thumbInfo = (ThumbInfo)profileTable_.getItem(index).getData();
			if (forceRefresh)
				thumbInfo.resetCachedInfo();
			if (screenshotsVisible)
				displayScreenshots(thumbInfo.getAllThumbs());
			if (notesVisible) {
				if (!Strings.CS.equals(prof.getNotes(), notesField_.getText()))
					notesField_.setText(prof.getNotes());
				displayLinks(prof.getLinks());
				displayPlayInfo(prof);
			}
			if (!setupToolItem_.isDisposed()) {
				boolean win9x = win9xGame(prof) != null; // alpha 58: a game on a Windows 95/98: its Windows without the game
				setupToolItem_.setEnabled(prof.hasSetup() || win9x);
				setupToolItem_.setToolTipText(win9x ? text_.get("dialog.main.profile.startwindows", new Object[] {"9x"})
						: settings_.getIntValue("gui", "buttondisplay") == 2 ? text_.get("dialog.main.runprofilesetup"): null);
			}
		}
		if (forceRefresh)
			profileTable_.redraw();
	}

	/** the last log of the DOSBox output of a profile, shown in DBGL (to save it elsewhere, or to open its folder) */
	private void doShowLastLog(Profile prof, File log) {
		try {
			String content = org.dbgl.util.DosboxLog.read(log, 2_000_000).replace("\r\n", "\n").replace("\n", org.eclipse.swt.widgets.Text.DELIMITER);
			String name = log.getName().replace(".log", "");
			new DifferencesDialog(shell_, text_.get("dialog.main.profile.view.lastlog.title", new Object[] {prof.getTitle(), name}), content, "dosbox-" + name + ".log", "lastlogdialog")
					.withImage(ImageService.IMG_LOG).withAction("dialog.profile.dosboxlog.open", s -> {
						SystemUtils.openForBrowsing(log.getParentFile().getPath(), s);
						return null;
					}).open();
		} catch (IOException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/** below the notes: how long the game was played, in how many sessions, and when last */
	private void displayPlayInfo(Profile prof) {
		// alpha 48: can be switched off (settings, GUI)
		String text = settings_.getBooleanValue("gui", "showplaytimeinnotes") ? org.dbgl.util.ProfileReports.playInfo(prof, text_, "\n"): StringUtils.EMPTY;
		// alpha 49: before it the disk space of the game folder, once it was found
		String disk = settings_.getBooleanValue("gui", "showdiskspaceinnotes") ? org.dbgl.util.DiskUsage.line(prof, text_): StringUtils.EMPTY;
		if (!disk.isEmpty())
			text = text.isEmpty() ? disk: disk + "\n" + text;
		if (!text.equals(playInfo_.getText())) {
			playInfo_.setText(text);
			playInfo_.getParent().layout();
		}
	}

	private void displayLinks(org.dbgl.model.Link[] profileLinks) {
		boolean showLinks = false;
		for (int i = 0; i < profileLinks.length; i++) {
			String destination = profileLinks[i].getDestination();
			boolean isBlank = StringUtils.isBlank(destination);
			if (!isBlank) {
				if (SettingsService.getInstance().getIntValue("gui", "linking") == 1) {
					link_[i].setText(profileLinks[i].getPathBasedAnchor());
					link_[i].setToolTipText(destination);
				} else {
					link_[i].setText(profileLinks[i].getUrlBasedAnchor());
					link_[i].setToolTipText(profileLinks[i].getUrl());
				}
			} else {
				link_[i].setText(StringUtils.EMPTY);
				link_[i].setToolTipText(StringUtils.EMPTY);
			}
			link_[i].pack();
			((GridData)link_[i].getLayoutData()).exclude = isBlank;
			showLinks |= !isBlank;
		}
		((GridData)link_[0].getParent().getLayoutData()).exclude = !showLinks;
		link_[0].getParent().layout();
		link_[0].getParent().getParent().layout();
	}

	private void displayScreenshots(File[] files) {
		shownThumbs_ = files;
		for (Composite holder: new Composite[] {thumbsComposite_, rightThumbs_}) {
			for (Control c: holder.getChildren()) {
				c.setMenu(null);
				c.dispose();
			}
		}
		if (screenshotsRight()) {
			displayScreenshotsRight(files);
			return;
		}
		for (int i = 0; i < files.length; i++) {
			File file = files[i];
			String label = null;
			if (settings_.getBooleanValue("gui", "screenshotsfilename")) {
				label = file.getName().toLowerCase();
				label = ' ' + label.substring(0, label.lastIndexOf('.')) + ' ';
			}
			int j = i;
			Image img = ImageService.getCachedHeightLimitedImage(display_, thumbHeight_, file.getPath(), label);
			Button buttonItem = Button_.on(thumbsComposite_).layoutData(new RowData(img.getImageData().width + 10, img.getImageData().height + 10)).image(img, false).tooltipTxt(file.getPath()).listen(
				new SelectionAdapter() {
					@Override
					public void widgetSelected(SelectionEvent event) {
						new Thumb(shell_, files, j).open();
					}
				}).ctrl();
			buttonItem.addMenuDetectListener(e -> currentThumbFile_ = new File(file.getPath()));
			buttonItem.setMenu(thumbMenu_);
		}
		thumbsComposite_.setVisible(thumbsComposite_.getChildren().length != 0);
		thumbsComposite_.layout();
		thumbsComposite_.pack();
	}

	/** alpha 52: at most this many screenshots at the right, two in a row */
	private static final int RIGHT_THUMBS = 4;

	/**
	 * alpha 52: the first screenshots in two columns at the right, above the description, as wide as that column allows; the last
	 * one shows "+n" when there are more, a click on any of them shows them all enlarged (from that one on)
	 */
	private void displayScreenshotsRight(File[] files) {
		int width = rightThumbs_.getParent().getClientArea().width;
		rightThumbsWidth_ = width;
		int cell = Math.max(60, ((width > 0 ? width: 300) - 4) / 2 - 10);
		int n = Math.min(RIGHT_THUMBS, files.length);
		for (int i = 0; i < n; i++) {
			File file = files[i];
			String label = null;
			if ((i == n - 1) && (files.length > n))
				label = " +" + (files.length - n) + ' ';
			else if (settings_.getBooleanValue("gui", "screenshotsfilename")) {
				label = file.getName().toLowerCase();
				label = ' ' + label.substring(0, Math.max(0, label.lastIndexOf('.'))) + ' ';
			}
			int height = cell * 3 / 4;
			Image img = ImageService.getCachedHeightLimitedImage(display_, height, file.getPath(), label);
			if (img.getBounds().width > cell) { // wider than 4:3: as wide as the column
				height = Math.max(16, height * cell / img.getBounds().width);
				img = ImageService.getCachedHeightLimitedImage(display_, height, file.getPath(), label);
			}
			GridData cellData = new GridData(SWT.FILL, SWT.TOP, true, false);
			cellData.heightHint = cell * 3 / 4 + 10;
			int j = i;
			Button buttonItem = Button_.on(rightThumbs_).layoutData(cellData).image(img, false).tooltipTxt(file.getPath()).listen(new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent event) {
					new Thumb(shell_, files, j).open();
				}
			}).ctrl();
			buttonItem.addMenuDetectListener(e -> currentThumbFile_ = new File(file.getPath()));
			buttonItem.setMenu(thumbMenu_);
		}
		placeScreenshots();
		rightThumbs_.layout(true);
	}

	private void createDosboxVersionsTab(CTabFolder tabFolder) {
		SelectionAdapter addDosboxAdapter = new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doAddDosboxVersion();
			}
		};
		SelectionAdapter editDosboxAdapter = new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doEditDosboxVersion();
			}
		};
		SelectionAdapter removeDosboxAdapter = new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doRemoveDosboxVersion();
			}
		};
		SelectionAdapter runDosboxAdapter = new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doRunDosbox();
			}
		};

		Composite composite = Composite_.on(tabFolder).innerLayout(1).tab("dialog.main.dosboxversions").build();
		ToolBar toolBar = createToolBar(createRow(composite));
		createImageToolItem(toolBar, "dialog.main.addversion", ImageService.IMG_TB_NEW, addDosboxAdapter);
		createImageToolItem(toolBar, "dialog.main.editversion", ImageService.IMG_TB_EDIT, editDosboxAdapter);
		dbRemoveTool_ = createImageToolItem(toolBar, "dialog.main.removeversion", ImageService.IMG_TB_DELETE, removeDosboxAdapter);
		createImageToolItem(toolBar, "dialog.main.runversion", ImageService.IMG_TB_RUN, runDosboxAdapter);
		dbversionTable_ = Table_.on(composite).layoutData(new GridData(SWT.FILL, SWT.FILL, true, true)).header().build();
		addDBColumn("dialog.main.dosboxversions.column.title", 0);
		addDBColumn("dialog.main.dosboxversions.column.family", 1);
		addDBColumn("dialog.main.dosboxversions.column.version", 2);
		addDBColumn("dialog.main.dosboxversions.column.path", 3);
		addDBColumn("dialog.main.dosboxversions.column.default", 4);
		addDBColumn("dialog.main.dosboxversions.column.id", 5);
		addDBColumn("dialog.main.generic.column.created", 6);
		addDBColumn("dialog.main.generic.column.lastmodify", 7);
		addDBColumn("dialog.main.generic.column.lastrun", 8);
		addDBColumn("dialog.main.generic.column.runs", 9);
		addDBColumn("dialog.main.dosboxversions.column.used", 10); // alpha 61: by how many profiles and templates; shown after the version
		dbversionTable_.setColumnOrder(new int[] {0, 1, 2, 10, 3, 4, 5, 6, 7, 8, 9});
		tabFolder.addListener(SWT.Selection, e -> showUseOfVersions()); // the profiles may have changed

		Menu menu = new Menu(dbversionTable_);
		MenuItem_.on(menu).key("dialog.main.dosboxversion.run").image(ImageService.IMG_RUN).listen(runDosboxAdapter).build();
		MenuItem_.on(menu).build();
		// alpha 50: the order as wished: looking, the folder, the configuration file, then adding and the rest
		Menu viewDosboxSubMenu = createMenu(menu, "dialog.main.profile.view", ImageService.IMG_ZOOM);
		MenuItem_.on(viewDosboxSubMenu).key("dialog.main.dosboxversion.view.conf").image(ImageService.IMG_PROFILE_CONF).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				if (dbversionTable_.getSelectionIndex() != -1) {
					DosboxVersion dbversion = dbversionsList_.get(dbversionTable_.getSelectionIndex());
					SystemUtils.openForEditing(dbversion.getConfigurationCanonicalFile(), getParent());
				}
			}
		}).build();
		// alpha 49: what differs between the configuration of this DOSBox version and that of another one: the other versions
		// as a sub menu, filled when it is shown
		Menu compareMenu = createMenu(menu, "dialog.main.dosboxversion.compare", ImageService.IMG_ZOOM);
		compareMenu.addMenuListener(new MenuAdapter() {
			@Override
			public void menuShown(MenuEvent event) {
				for (MenuItem old: compareMenu.getItems())
					old.dispose();
				int index = dbversionTable_.getSelectionIndex();
				if (index == -1)
					return;
				DosboxVersion chosen = dbversionsList_.get(index);
				for (DosboxVersion other: dbversionsList_) {
					if (other.getId() == chosen.getId())
						continue;
					MenuItem item = new MenuItem(compareMenu, SWT.PUSH);
					item.setText(other.getTitle().replace("&", "&&"));
					item.addSelectionListener(org.dbgl.gui.abstractdialog.BaseDialog.withWindowImage(ImageService.IMG_ZOOM, new SelectionAdapter() {
						@Override
						public void widgetSelected(SelectionEvent e) {
							doCompareDosboxVersions(chosen, other);
						}
					}));
				}
			}
		});
		MenuItem_.on(menu).build();
		MenuItem_.on(menu).key("dialog.main.dosboxversion.openfolder").image(ImageService.IMG_FOLDER).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				int index = dbversionTable_.getSelectionIndex();
				if (index != -1)
					SystemUtils.openDirForViewing(dbversionsList_.get(index).getConfigurationCanonicalFile().getParentFile(), getParent());
			}
		}).build();
		MenuItem_.on(menu).build();
		// alpha 61: everything of an older version in one window: settings, files (ROMs, shaders...), profiles
		MenuItem_.on(menu).key("dialog.main.dosboxversion.handover").image(ImageService.IMG_IMPORT).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				int index = dbversionTable_.getSelectionIndex();
				if ((index != -1) && !org.dbgl.util.Scummvm.is(dbversionsList_.get(index)))
					handOver(null, dbversionsList_.get(index));
			}
		}).build();
		// alpha 49: the own settings of the file of another (older) DOSBox version taken over into the one of this version
		MenuItem_.on(menu).key("dialog.main.dosboxversion.takeover").image(ImageService.IMG_PROFILE_CONF).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				int index = dbversionTable_.getSelectionIndex();
				if (index == -1)
					return;
				DosboxVersion dbversion = dbversionsList_.get(index);
				if (org.dbgl.gui.controls.ConfTakeoverDialog.open(shell_, dbversion, dbversionsList_))
					updateDosboxVersionList(dbversion); // read again from the file that was written
			}
		}).build();
		// alpha 50: the configuration file written again by its DOSBox (after the program was replaced by a newer one): the
		// new settings come in, the own values and the [autoexec] stay
		MenuItem_.on(menu).key("dialog.main.dosboxversion.rewriteconf").image(ImageService.IMG_REFRESH).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				int index = dbversionTable_.getSelectionIndex();
				if (index != -1)
					doRewriteDosboxConf(dbversionsList_.get(index));
			}
		}).build();
		MenuItem_.on(menu).build();
		MenuItem_.on(menu).key("dialog.main.dosboxversion.add").image(ImageService.IMG_NEW).listen(addDosboxAdapter).build();
		MenuItem_.on(menu).key("dialog.main.dosboxversion.edit").image(ImageService.IMG_EDIT).listen(editDosboxAdapter).build();
		MenuItem_.on(menu).key("dialog.main.dosboxversion.toggledefault").image(ImageService.IMG_HOME).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doToggleDefaultVersion();
			}
		}).build();
		MenuItem_.on(menu).build();
		dbRemoveMenu_ = MenuItem_.on(menu).key("dialog.main.dosboxversion.remove").image(ImageService.IMG_DELETE).listen(removeDosboxAdapter).build();
		dbRemoveFolderMenu_ = MenuItem_.on(menu).key("dialog.main.dosboxversion.removewithfolder").image(ImageService.IMG_DELETE).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doRemoveDosboxVersionWithFolder();
			}
		}).build();

		dbversionTable_.setMenu(menu);
		dbversionTable_.addListener(SWT.Selection, e -> updateDosboxVersionButtons());
		dbversionTable_.addKeyListener(new KeyAdapter() {
			@Override
			public void keyPressed(KeyEvent event) {
				if (event.keyCode == SWT.DEL || (event.stateMask == SWT.MOD1 && (Character.toLowerCase(event.keyCode) == 'r'))) {
					doRemoveDosboxVersion();
				} else if (event.keyCode == SWT.INSERT || (event.stateMask == SWT.MOD1 && (Character.toLowerCase(event.keyCode) == 'n'))) {
					doAddDosboxVersion();
				} else if (event.stateMask == SWT.MOD1 && (Character.toLowerCase(event.keyCode) == 'm')) {
					doToggleDefaultVersion();
				}
			}
		});
		dbversionTable_.addTraverseListener(event -> {
			if ((event.stateMask == SWT.MOD1) && (event.detail == SWT.TRAVERSE_RETURN)) {
				doEditDosboxVersion();
			} else if (event.detail == SWT.TRAVERSE_RETURN) {
				doRunDosbox();
			}
		});
		dbversionTable_.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseDoubleClick(MouseEvent event) {
				doRunDosbox();
			}
		});
	}

	private void addDBColumn(String title, int colIndex) {
		String width = "column2_" + (colIndex + 1) + "width";
		createTableColumn(dbversionTable_, settings_.getIntValue("gui", width), title).addControlListener(new ControlAdapter() {
			@Override
			public void controlResized(ControlEvent event) {
				settings_.setIntValue("gui", width, ((TableColumn)event.widget).getWidth());
			}
		});
	}

	private void createTemplatesTab(CTabFolder tabFolder) {
		SelectionAdapter addTemplAdapter = new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doAddTemplate();
			}
		};
		SelectionAdapter editTemplAdapter = new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doEditTemplate();
			}
		};
		SelectionAdapter removeTemplAdapter = new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doRemoveTemplate();
			}
		};
		SelectionAdapter runTemplAdapter = new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doRunTemplate();
			}
		};

		Composite composite = Composite_.on(tabFolder).innerLayout(1).tab("dialog.main.templates").build();
		ToolBar toolBar = createToolBar(createRow(composite));
		createImageToolItem(toolBar, "dialog.main.addtemplate", ImageService.IMG_TB_NEW, addTemplAdapter);
		createImageToolItem(toolBar, "dialog.main.edittemplate", ImageService.IMG_TB_EDIT, editTemplAdapter);
		createImageToolItem(toolBar, "dialog.main.removetemplate", ImageService.IMG_TB_DELETE, removeTemplAdapter);
		createImageToolItem(toolBar, "dialog.main.runtemplate", ImageService.IMG_TB_RUN, runTemplAdapter);
		templateTable_ = Table_.on(composite).layoutData(new GridData(SWT.FILL, SWT.FILL, true, true)).header().build();
		addTemplateColumn("dialog.main.templates.column.title", 0);
		addTemplateColumn("dialog.main.templates.column.default", 1);
		addTemplateColumn("dialog.main.templates.column.id", 2);
		addTemplateColumn("dialog.main.generic.column.created", 3);
		addTemplateColumn("dialog.main.generic.column.lastmodify", 4);
		addTemplateColumn("dialog.main.generic.column.lastrun", 5);
		addTemplateColumn("dialog.main.generic.column.runs", 6);

		Menu menu = new Menu(templateTable_);
		MenuItem_.on(menu).key("dialog.main.template.run").image(ImageService.IMG_RUN).listen(runTemplAdapter).build();
		MenuItem_.on(menu).build();
		Menu viewTemplateSubMenu = createMenu(menu, "dialog.main.profile.view", ImageService.IMG_ZOOM);
		MenuItem_.on(viewTemplateSubMenu).key("dialog.main.template.view.conf").image(ImageService.IMG_PROFILE_CONF).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				if (templateTable_.getSelectionIndex() != -1) {
					Template template = templatesList_.get(templateTable_.getSelectionIndex());
					SystemUtils.openForEditing(template.getConfigurationCanonicalFile(), getParent());
				}
			}
		}).build();
		MenuItem_.on(menu).build();
		MenuItem_.on(menu).key("dialog.main.template.add").image(ImageService.IMG_NEW).listen(addTemplAdapter).build();
		MenuItem_.on(menu).key("dialog.main.template.edit").image(ImageService.IMG_EDIT).listen(editTemplAdapter).build();
		MenuItem_.on(menu).key("dialog.main.template.duplicate").image(ImageService.IMG_DUPLICATE).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doDuplicateTemplate();
			}
		}).build();
		MenuItem_.on(menu).key("dialog.main.template.remove").image(ImageService.IMG_DELETE).listen(removeTemplAdapter).build();
		MenuItem_.on(menu).build();
		MenuItem_.on(menu).key("dialog.main.template.toggledefault").image(ImageService.IMG_HOME).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doToggleDefaultTemplate();
			}
		}).build();

		templateTable_.setMenu(menu);
		templateTable_.addKeyListener(new KeyAdapter() {
			@Override
			public void keyPressed(KeyEvent event) {
				if (event.keyCode == SWT.DEL || (event.stateMask == SWT.MOD1 && (Character.toLowerCase(event.keyCode) == 'r'))) {
					doRemoveTemplate();
				} else if (event.keyCode == SWT.INSERT || (event.stateMask == SWT.MOD1 && (Character.toLowerCase(event.keyCode) == 'n'))) {
					doAddTemplate();
				} else if (event.stateMask == SWT.MOD1 && (Character.toLowerCase(event.keyCode) == 'm')) {
					doToggleDefaultTemplate();
				}
			}
		});
		templateTable_.addTraverseListener(event -> {
			if ((event.stateMask == SWT.MOD1) && (event.detail == SWT.TRAVERSE_RETURN)) {
				doEditTemplate();
			} else if (event.detail == SWT.TRAVERSE_RETURN) {
				doRunTemplate();
			}
		});
		templateTable_.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseDoubleClick(MouseEvent event) {
				doRunTemplate();
			}
		});
	}

	private void addTemplateColumn(String title, int colIndex) {
		String width = "column3_" + (colIndex + 1) + "width";
		createTableColumn(templateTable_, settings_.getIntValue("gui", width), title).addControlListener(new ControlAdapter() {
			@Override
			public void controlResized(ControlEvent event) {
				settings_.setIntValue("gui", width, ((TableColumn)event.widget).getWidth());
			}
		});
	}

	/** the list shows profilesList_: a table gets its rows empty and fills them when they come into view (alpha 50) */
	private void showProfileRows() {
		if (profileTable_.showRows(profilesList_.size())) {
			if (markersOn() && profilesList_.stream().anyMatch(p -> org.dbgl.util.ProfileWarnings.known(p) == null))
				scheduleProfileWarnings(); // also for the rows not in view
			return;
		}
		profileTable_.removeAll();
		for (Profile prof: profilesList_)
			addProfileToTable(prof);
	}

	/** the screenshots of a profile in the list; for a row that was not shown yet without filling it */
	private ThumbInfo thumbInfoOf(int index) {
		ProfilesListItem item = profileTable_.peekItem(index);
		return item != null ? (ThumbInfo)item.getData(): new ThumbInfo(profilesList_.get(index).getCapturesString());
	}

	private void addProfileToTable(Profile prof) {
		setProfileTableItem(profileTable_.new ProfilesListItem(profileTable_), prof);
	}

	private void addDosboxVersionToTable(DosboxVersion dbversion) {
		setDosboxTableItem(new TableItem(dbversionTable_, SWT.BORDER), dbversion);
	}

	private void addTemplateToTable(Template template) {
		setTemplateTableItem(new TableItem(templateTable_, SWT.BORDER), template);
	}

	/** what a column of the list shows for a profile (alpha 50: on its own, also for the search by typing in the list) */
	private String columnValue(Profile prof, int colId) {
		final String value;
		switch (colId) {
			case 0:
				value = prof.getTitle();
				break;
			case 1:
				value = prof.hasSetup() ? "\u2713": StringUtils.EMPTY; // alpha 48: a tick instead of yes, empty instead of no
				break;
			case 2:
				value = prof.getDeveloper();
				break;
			case 3:
				value = prof.getPublisher();
				break;
			case 4:
				value = prof.getGenre();
				break;
			case 5:
				value = prof.getYear();
				break;
			case 6:
				value = prof.getStatus();
				break;
			case 7:
				value = Boolean.TRUE.equals(prof.isFavorite()) ? "\u2605": StringUtils.EMPTY; // alpha 48: a star instead of yes
				break;
			case 8:
				value = String.valueOf(prof.getId());
				break;
			case 9:
				value = String.valueOf(prof.getDosboxVersion().getId());
				break;
			case 10:
			case 11:
			case 12:
			case 13:
			case 14:
			case 15:
			case 16:
			case 17:
				value = prof.getCustomStrings()[colId - Constants.RO_COLUMN_NAMES];
				break;
			case 18:
				value = prof.getCustomInts()[0] + " %";
				break;
			case 19:
				value = String.valueOf(prof.getCustomInts()[1]);
				break;
			case 21:
				value = prof.getDosboxVersion().getTitle();
				break;
			case 22:
				value = text_.toString(prof.getStats().getCreated(), DateFormat.SHORT);
				break;
			case 23:
				value = text_.toString(prof.getStats().getModified(), DateFormat.SHORT);
				break;
			case 24:
				value = text_.toString(prof.getStats().getLastRun(), DateFormat.SHORT);
				break;
			case 25:
				value = text_.toString(prof.getProfileStats().getLastSetup(), DateFormat.SHORT);
				break;
			case 26:
				value = String.valueOf(prof.getStats().getRuns());
				break;
			case 27:
				value = String.valueOf(prof.getProfileStats().getSetups());
				break;
			case 28:
			case 29:
			case 30:
			case 31:
				value = prof.getCustomStrings()[colId - Constants.RO_COLUMN_NAMES - Constants.EDIT_COLUMN_NAMES_1];
				break;
			case 32:
				value = org.dbgl.model.ProfileStats.formatPlayTime(prof.getProfileStats().getPlayTime());
				break;
			case 33:
				value = prof.getSeriesLabel(); // alpha 49: "Commander Keen 4"
				break;
			case org.dbgl.model.OrderingVector.DISK_COLUMN: { // alpha 49: the size of the game folder, once it was found
				Long size = org.dbgl.util.DiskUsage.known(prof);
				value = size == null ? StringUtils.EMPTY: org.dbgl.util.DiskUsage.format(size, uiLocale());
				break;
			}
			case org.dbgl.model.OrderingVector.VERSION_COLUMN: // alpha 55
				value = prof.getGameVersionText();
				break;
			case org.dbgl.model.OrderingVector.LANGUAGES_COLUMN:
				value = prof.getLanguagesText();
				break;
			default:
				value = StringUtils.EMPTY;
		}
		return value;
	}

	private void setProfileTableItem(ProfilesListItem newItemTableItem, Profile prof) {
		for (int i = 0; i < columnIds_.length; i++) {
			final int colId = columnIds_[i];
			if (colId != 20) {
				newItemTableItem.setText(i, colId, columnNames_[colId], columnValue(prof, colId));
			}
		}
		newItemTableItem.setData(new ThumbInfo(prof.getCapturesString()));
		if (markersOn()) {
			setMarker(newItemTableItem, prof);
			if (org.dbgl.util.ProfileWarnings.known(prof) == null)
				scheduleProfileWarnings();
		} else {
			newItemTableItem.setWarning(false);
		}
	}

	private volatile int warningsGeneration_;
	private volatile int warningsRetries_;
	private boolean warningsScheduled_;

	/**
	 * Check the profiles in the list in the background, and mark those with invalid values or missing folders or files with a
	 * warning sign. A profile is only checked again when its configuration file or that of its DOSBox version changed.
	 */
	private void scheduleProfileWarnings() {
		if (warningsScheduled_)
			return;
		warningsScheduled_ = true;
		display_.asyncExec(() -> {
			warningsScheduled_ = false;
			if (shell_.isDisposed() || (profilesList_ == null))
				return;
			int generation = ++warningsGeneration_;
			List<Profile> profiles = new ArrayList<>(profilesList_);
			Thread checker = new Thread(() -> {
				boolean unchecked = false;
				for (Profile prof: profiles) {
					if ((generation != warningsGeneration_) || display_.isDisposed())
						return;
					// check() answers at once when the profile was checked meanwhile (e.g. by the check of all profiles at startup);
					// such a profile must get its warning sign too
					org.dbgl.util.ProfileWarnings.check(prof);
					showWarningSign(prof); // also to take a sign away the list still showed from the last check
					unchecked |= org.dbgl.util.ProfileWarnings.known(prof) == null;
				}
				// a check that did not get through (e.g. a DOSBox configuration read again at that moment): tried again a little later
				if (unchecked && (generation == warningsGeneration_) && !display_.isDisposed() && (warningsRetries_++ < 3))
					display_.asyncExec(() -> display_.timerExec(10000, () -> {
						if (!shell_.isDisposed())
							scheduleProfileWarnings();
					}));
				else if (!unchecked)
					warningsRetries_ = 0;
			}, "DBGL profile warnings");
			checker.setDaemon(true);
			checker.setPriority(Thread.MIN_PRIORITY);
			checker.start();
		});
	}

	/** Show the warning sign of a profile in the list, if it is there. May be called from any thread. */
	private final java.util.Set<Profile> pendingWarningSigns_ = new java.util.LinkedHashSet<>();
	private boolean warningSignsScheduled_;

	/**
	 * Show the warning sign of a profile; called from the background checks, one profile at a time. The signs are collected and
	 * shown together a moment later: in the tile and box views each sign repainted the whole view, with 1000 profiles some 600
	 * times in a row at startup.
	 */
	private void showWarningSign(Profile prof) {
		if (display_.isDisposed())
			return;
		synchronized (pendingWarningSigns_) {
			pendingWarningSigns_.add(prof);
			if (warningSignsScheduled_)
				return;
			warningSignsScheduled_ = true;
		}
		display_.asyncExec(() -> display_.timerExec(150, this::applyWarningSigns));
	}

	private void applyWarningSigns() {
		List<Profile> profiles;
		synchronized (pendingWarningSigns_) {
			profiles = new ArrayList<>(pendingWarningSigns_);
			pendingWarningSigns_.clear();
			warningSignsScheduled_ = false;
		}
		if (shell_.isDisposed() || (profilesList_ == null) || !markersOn())
			return;
		profileTable_.setRedraw(false);
		try {
			// alpha 50: the place of each profile looked up once, not searched in the list for every profile
			java.util.Map<Integer, Integer> places = new java.util.HashMap<>();
			if (profiles.size() > 8)
				for (int i = 0; i < profilesList_.size(); i++)
					places.putIfAbsent(profilesList_.get(i).getId(), i);
			for (Profile prof: profiles) {
				int index = profiles.size() > 8 ? places.getOrDefault(prof.getId(), -1): BaseRepository.indexOf(profilesList_, prof);
				ProfilesListItem item = (index >= 0) && (index < profileTable_.getItemCount()) ? profileTable_.peekItem(index): null;
				if (item != null) // alpha 50: a row not shown yet gets its sign when it is filled
					setMarker(item, prof);
			}
		} finally {
			profileTable_.setRedraw(true);
		}
	}

	/** alpha 61: in the list of DOSBox versions, how many profiles and templates use each one: an old one nobody uses can go */
	private void showUseOfVersions() {
		if ((dbversionTable_ == null) || dbversionTable_.isDisposed())
			return;
		java.util.Map<Integer, int[]> used;
		try {
			used = new ProfileRepository().countByDosboxVersion();
		} catch (SQLException e) {
			System.err.println("The use of the DOSBox versions could not be counted: " + e);
			return;
		}
		for (int i = 0; i < Math.min(dbversionTable_.getItemCount(), dbversionsList_.size()); i++) {
			int[] n = used.getOrDefault(dbversionsList_.get(i).getId(), new int[2]);
			List<String> parts = new ArrayList<>();
			if (n[0] > 0)
				parts.add(text_.get("dialog.main.profiles") + ": " + n[0]);
			if (n[1] > 0)
				parts.add(text_.get("dialog.main.templates") + ": " + n[1]);
			dbversionTable_.getItem(i).setText(10, parts.isEmpty() ? text_.get("dialog.main.dosboxversions.notused"): String.join(", ", parts));
		}
	}

	private void setDosboxTableItem(TableItem newItemTableItem, DosboxVersion dbversion) {
		newItemTableItem.setText(0, dbversion.getTitle());
		newItemTableItem.setText(1, dbversion.getFamily());
		newItemTableItem.setText(2, dbversion.getVersion());
		newItemTableItem.setText(3, dbversion.getPath().getPath());
		newItemTableItem.setText(4, dbversion.isDefault() ? text_.get("general.yes"): text_.get("general.no"));
		newItemTableItem.setText(5, String.valueOf(dbversion.getId()));
		newItemTableItem.setText(6, text_.toString(dbversion.getStats().getCreated(), DateFormat.SHORT));
		newItemTableItem.setText(7, text_.toString(dbversion.getStats().getModified(), DateFormat.SHORT));
		newItemTableItem.setText(8, text_.toString(dbversion.getStats().getLastRun(), DateFormat.SHORT));
		newItemTableItem.setText(9, String.valueOf(dbversion.getStats().getRuns()));
	}

	private void setTemplateTableItem(TableItem newItemTableItem, Template template) {
		newItemTableItem.setText(0, template.getTitle());
		newItemTableItem.setText(1, template.isDefault() ? text_.get("general.yes"): text_.get("general.no"));
		newItemTableItem.setText(2, String.valueOf(template.getId()));
		newItemTableItem.setText(3, text_.toString(template.getStats().getCreated(), DateFormat.SHORT));
		newItemTableItem.setText(4, text_.toString(template.getStats().getModified(), DateFormat.SHORT));
		newItemTableItem.setText(5, text_.toString(template.getStats().getLastRun(), DateFormat.SHORT));
		newItemTableItem.setText(6, String.valueOf(template.getStats().getRuns()));
	}

	private void updateProfilesList(Set<Integer> profileIds) {
		try {
			profilesList_ = listProfiles();
		} catch (SQLException e) {
			Mess_.on(shell_).exception(e).warning();
		}
		profileTable_.setRedraw(false);
		showProfileRows();
		profileTable_.setSelection(getIndicesByIds(profileIds));
		profileTable_.setRedraw(true);
		if (!quickSearchShown() || !searchField_.isFocusControl()) // alpha 49: typing into the quick search goes on
			profileTable_.setFocus();
		showSearchCount();
		showUseOfVersions(); // alpha 61: profiles added, removed or switched
		if (diskSpaceWanted())
			scheduleDiskUsage(listed_); // alpha 49: sizes not known yet are found in the background
	}

	private void updateDosboxVersionList(DosboxVersion dbversion) {
		try {
			dbversionsList_ = scummvmLast(new DosboxVersionRepository().listAll());
		} catch (SQLException e) {
			Mess_.on(shell_).exception(e).warning();
		}
		dbversionTable_.removeAll();
		for (DosboxVersion version: dbversionsList_) {
			if (versionShown(version))
				addDosboxVersionToTable(version);
		}
		int index = BaseRepository.indexOf(dbversionsList_, dbversion);
		if (index < dbversionTable_.getItemCount())
			dbversionTable_.setSelection(index);
		showUseOfVersions();
		dbversionTable_.setFocus();
		updateDosboxVersionButtons();
		if (dosboxListWatcher_ != null) // alpha 53: the welcome wizard shows the new list at once
			dosboxListWatcher_.run();
	}

	/** alpha 53: told when the list of DOSBox versions has changed (the welcome wizard while it is open) */
	private Runnable dosboxListWatcher_;

	/**
	 * alpha 52: ScummVM at the end of the list of versions. Hidden by the setting, it is not in the table; the rows of the table
	 * keep the places of the list that way (the table is used by index all over).
	 */
	private static List<DosboxVersion> scummvmLast(List<DosboxVersion> versions) {
		List<DosboxVersion> result = new java.util.ArrayList<>(versions.stream().filter(v -> !org.dbgl.util.Scummvm.is(v)).toList());
		versions.stream().filter(org.dbgl.util.Scummvm::is).forEach(result::add);
		return result;
	}

	private boolean versionShown(DosboxVersion v) {
		return !org.dbgl.util.Scummvm.is(v) || settings_.getBooleanValue("gui", org.dbgl.util.Scummvm.SETTING);
	}

	/** alpha 52: ScummVM cannot be removed from the list (it can be hidden in the settings) */
	private void updateDosboxVersionButtons() {
		int index = dbversionTable_.getSelectionIndex();
		boolean removable = (index == -1) || (index >= dbversionsList_.size()) || !org.dbgl.util.Scummvm.is(dbversionsList_.get(index));
		if (dbRemoveTool_ != null && !dbRemoveTool_.isDisposed())
			dbRemoveTool_.setEnabled(removable);
		if (dbRemoveMenu_ != null && !dbRemoveMenu_.isDisposed())
			dbRemoveMenu_.setEnabled(removable);
		if (dbRemoveFolderMenu_ != null && !dbRemoveFolderMenu_.isDisposed())
			dbRemoveFolderMenu_.setEnabled(removable);
	}

	/** alpha 52: instead of removing ScummVM (e.g. with the Delete key): where it can be hidden */
	private boolean scummvmNotRemoved(int index) {
		if ((index < 0) || (index >= dbversionsList_.size()) || !org.dbgl.util.Scummvm.is(dbversionsList_.get(index)))
			return false;
		java.util.function.Function<String, String> plain = k -> text_.get(k).replace("&", "").replace("...", "").replace("\u2026", "").trim();
		Mess_.on(shell_).key("dialog.main.scummvm.noremove", new Object[] {plain.apply("dialog.main.menu.adjustsettings"), plain.apply("dialog.settings.tab.general"), plain.apply("dialog.settings.scummvm")})
				.display();
		return true;
	}

	private void updateTemplateList(Template template) {
		try {
			templatesList_ = new TemplateRepository().listAll(dbversionsList_);
		} catch (SQLException e) {
			Mess_.on(shell_).exception(e).warning();
		}
		templateTable_.removeAll();
		for (Template temp: templatesList_) {
			addTemplateToTable(temp);
		}
		templateTable_.setSelection(BaseRepository.indexOf(templatesList_, template));
		templateTable_.setFocus();
	}

	private void doAddProfile(String filename, String[] fileNames) {
		if (requireDefaultDBVersion() == null)
			return;

		if (filename == null || FilesUtils.isBooterImage(filename) || FilesUtils.isExecutable(filename) || FilesUtils.isConfFile(filename)) {
			Profile profile = new EditSingleProfileDialog(shell_, null, filename, false).open();
			if (profile != null)
				updateWithAddedProfile(profile);
		} else if (FilesUtils.isArchive(filename) && (fileNames.length == 1) && !org.dbgl.util.ZipStart.isDbglExport(new File(filename)) && addGameFromZip(new File(filename))) {
			// alpha 54: one ZIP of a game (not an export of DBGL): a profile that starts it from the archive
		} else if ((fileNames.length > 1) && Stream.of(fileNames).allMatch(f -> FilesUtils.isZipFile(f) && !org.dbgl.util.ZipStart.isDbglExport(new File(f)))) {
			addGamesFromZips(Stream.of(fileNames).map(File::new).toList()); // TEST2: several ZIPs of games at once
		} else if (FilesUtils.isArchive(filename)) {
			if (Stream.of(fileNames).allMatch(FilesUtils::isArchive)) {
				Boolean updateCustomFields = new ImportDialog(shell_, dbversionsList_, new File(filename), fileNames).open();
				if (updateCustomFields != null) {
					if (updateCustomFields) {
						rebuildProfilesTable();
					} else {
						updateProfilesList(getSelectedProfileIds());
					}
					displayProfileInformation(false);
				}
			} else {
				Mess_.on(shell_).key("dialog.import.error.mixedfiles").warning();
			}
		} else if (FilesUtils.isExistingDirectory(new File(filename))) {
			doImportScanFolder(filename);
		} else {
			Mess_.on(shell_).key("general.error.cannotimportunknownfile").warning();
		}
	}

	private void doAddGameFromZip() {
		if (requireDefaultDBVersion() == null)
			return;
		org.eclipse.swt.widgets.FileDialog dialog = new org.eclipse.swt.widgets.FileDialog(shell_, SWT.OPEN | SWT.MULTI); // TEST2: several at once
		dialog.setFilterPath(FileLocationService.getInstance().getDosroot().getPath());
		dialog.setFilterNames(new String[] {"ZIP (.zip)", FilesUtils.ALL_FILTER});
		dialog.setFilterExtensions(new String[] {"*.zip;*.ZIP", FilesUtils.ALL_FILTER});
		String file = dialog.open();
		if (file == null)
			return;
		List<File> zips = Stream.of(dialog.getFileNames()).map(n -> new File(dialog.getFilterPath(), n)).toList();
		if (zips.size() > 1)
			addGamesFromZips(zips);
		else if (!addGameFromZip(new File(file)))
			Mess_.on(shell_).key("dialog.main.zip.noprogram", new Object[] {new File(file).getName()}).warning();
	}

	/**
	 * alpha 54 (TEST2): several ZIPs of games at once: a profile each, without the profile dialog, as for one (the archive as
	 * drive C, its most likely start file, the default template and DOSBox version), the title from the name of the ZIP
	 */
	private void addGamesFromZips(List<File> zips) {
		DosboxVersion dbversion = requireDefaultDBVersion();
		if (dbversion == null)
			return;
		java.util.Map<File, String> mains = new java.util.LinkedHashMap<>();
		List<String> without = new ArrayList<>();
		for (File zip: zips) {
			try {
				String main = FilesUtils.isZipFile(zip.getName()) && !org.dbgl.util.ZipStart.isDbglExport(zip) ? org.dbgl.util.ZipStart.mainIn(zip): null;
				if (main != null)
					mains.put(zip, main);
				else
					without.add(zip.getName());
			} catch (IOException e) {
				without.add(zip.getName() + " (" + e.getMessage() + ")");
			}
		}
		if (mains.isEmpty()) {
			Mess_.on(shell_).key("dialog.main.zip.noprogram", new Object[] {String.join(", ", without)}).warning();
			return;
		}
		StringBuilder list = new StringBuilder();
		mains.forEach((zip, main) -> list.append(org.dbgl.util.UnlinkedGames.titleOf(new File(StringUtils.substringBeforeLast(zip.getName(), ".")))).append(" ← ").append(zip.getName())
				.append(" (").append(main).append(")\n"));
		if (!without.isEmpty())
			list.append('\n').append(text_.get("dialog.main.zip.skipped", new Object[] {String.join(", ", without)}));
		if (!Mess_.on(shell_).key("dialog.main.zip.confirmmany", new Object[] {mains.size(), list.toString().trim(), dbversion.getTitle()}).confirm())
			return;
		Template template = BaseRepository.findDefault(templatesList_);
		List<Profile> added = new ArrayList<>();
		StringBuilder failed = new StringBuilder();
		try {
			if (template != null)
				template.resetAndLoadConfiguration();
			for (java.util.Map.Entry<File, String> e: mains.entrySet()) {
				try {
					dbversion.resetAndLoadConfiguration();
					Profile p = org.dbgl.model.factory.ProfileFactory.create(dbversion, template);
					p.setTitle(org.dbgl.util.UnlinkedGames.titleOf(new File(StringUtils.substringBeforeLast(e.getKey().getName(), "."))));
					String main = e.getKey().getPath() + File.separator + e.getValue();
					p.addRequiredMount(false, main, false);
					p.setAutoexecSettings(main, StringUtils.EMPTY);
					added.add(new ProfileRepository().add(p));
				} catch (Exception ex) {
					failed.append(e.getKey().getName()).append(": ").append(ex.getMessage()).append('\n');
				}
			}
		} catch (IOException ex) {
			Mess_.on(shell_).exception(ex).warning();
		}
		if (!added.isEmpty())
			updateProfilesList(added.stream().map(Profile::getId).collect(Collectors.toSet()));
		if (failed.length() > 0)
			Mess_.on(shell_).txt(failed.toString().trim()).warning();
		if (!added.isEmpty())
			Mess_.on(shell_).key("dialog.main.zip.addedmany", new Object[] {added.size()}).display();
	}

	/**
	 * alpha 54: the profile dialog for a new profile with the ZIP as drive C and its most likely start file (the profile
	 * dialog's own way for a program in a ZIP, as Ronald's DBGL has it). A 7z DBGL cannot look into: not here.
	 *
	 * @return false if it is no ZIP or has no program
	 */
	private boolean addGameFromZip(File archive) {
		if (!FilesUtils.isZipFile(archive.getName()))
			return false;
		String main;
		try {
			main = org.dbgl.util.ZipStart.mainIn(archive);
		} catch (IOException e) {
			Mess_.on(shell_).exception(e).warning();
			return true;
		}
		if (main == null)
			return false;
		Profile profile = new EditSingleProfileDialog(shell_, null, archive.getPath() + File.separator + main, false).open();
		if (profile != null)
			updateWithAddedProfile(profile);
		return true;
	}

	public void addProfile(String file) {
		display_.syncExec(() -> doAddProfile(file, new String[] {file}));
	}

	private void doAddDosboxVersion() {
		DosboxVersion dbversion = new EditDosboxVersionDialog(shell_, BaseRepository.findDefault(dbversionsList_) == null, null).open();
		if (dbversion != null)
			updateDosboxVersionList(dbversion);
	}

	private void doAddTemplate() {
		if (requireDefaultDBVersion() == null)
			return;

		Template template = new EditTemplateDialog(shell_, null).open();
		if (template != null)
			updateTemplateList(template);
	}

	private void doAddFilter() {
		Filter filter = new EditFilterDialog(shell_, null, profileTable_.getSelectionCount() > 1 ? getSelectedProfileIds(): null, columnNames_).open();
		if (filter != null) {
			filtersList_.add(filter);
			addFilterTab(filter).setControl(profileTable_.getControl());
			filterFolder_.setSelection(filterFolder_.getItemCount() - 1);
			updateProfilesAfterTabAction();
		}
	}

	/** the filter clause of the built-in tab with the profiles that have a warning sign; not SQL, handled by listProfiles */
	private static final String PROBLEMS_FILTER = "/* dbgl: profiles with problems */";
	// alpha 50: the profiles that have no picture at all (no cover, no screenshot) in their folder of captures
	private static final String NOIMAGES_FILTER = "/* dbgl: profiles without pictures */";

	/** 'All profiles' first, the user's filters, and 'With problems' last (when the warning signs are turned on) */
	private List<Filter> allFilters(List<Filter> userFilters) {
		List<Filter> result = new ArrayList<>(userFilters);
		result.add(0, new Filter(text_.get("dialog.main.allprofiles"), null));
		if (settings_.getBooleanValue("gui", "profilewarnings"))
			result.add(new Filter(text_.get("dialog.main.problemprofiles"), PROBLEMS_FILTER));
		if (noImagesTabWanted())
			result.add(new Filter(text_.get("dialog.main.noimageprofiles"), NOIMAGES_FILTER));
		return result;
	}

	private static Set<Integer> disabledIds() {
		try {
			return new ProfileRepository().disabledIds();
		} catch (SQLException e) {
			e.printStackTrace();
			return Set.of();
		}
	}

	/** alpha 59: the chosen profiles are disabled: gone from the lists, but kept (menu Profiles > Disabled profiles) */
	private void doDisableProfiles() {
		int[] indices = profileTable_.getSelectionIndices();
		if (indices.length == 0)
			return;
		// what happens to them, and where they are afterwards
		StringBuilder titles = new StringBuilder();
		IntStream.of(indices).limit(10).forEach(i -> titles.append("\n\u2022 ").append(profilesList_.get(i).getTitle()));
		if (indices.length > 10)
			titles.append("\n\u2026 (").append(indices.length).append(")");
		String where = text_.get("dialog.main.menu.profiles").replace("&", "") + " > " + text_.get("dialog.main.menu.disabledprofiles");
		if (Mess_.on(shell_).key("dialog.main.confirm.disableprofiles", new Object[] {titles.substring(1), where}).confirm())
			disableProfiles(indices);
	}

	private void disableProfiles(int[] indices) {
		try {
			new ProfileRepository().setDisabled(IntStream.of(indices).mapToObj(profilesList_::get).toList(), true);
		} catch (SQLException e) {
			Mess_.on(shell_).exception(e).warning();
			return;
		}
		updateProfilesList(Set.of());
		if (!profilesList_.isEmpty()) {
			profileTable_.setSelection(Math.min(IntStream.of(indices).min().getAsInt(), profilesList_.size() - 1)); // the one that moved up
			profileTable_.showSelection();
		}
		displayProfileInformation(false);
	}

	/** alpha 59: the window with the disabled profiles; those enabled there are chosen in the list afterwards */
	private void doDisabledProfiles(Set<Integer> chosen) {
		Set<Integer> enabled = new DisabledProfilesDialog(shell_, dbversionsList_, chosen).open();
		if ((enabled != null) && !enabled.isEmpty())
			showProfiles(enabled);
	}

	/** alpha 50: is there a profile without pictures? null: not looked yet */
	private Boolean noImagesFound_;
	private long noImagesLooked_;
	/**
	 * alpha 51: the folders of the screenshots of all profiles, as read last; null once the profiles may have changed. So the
	 * database is not asked each time the window comes to the front (with thousands of profiles that took a moment).
	 */
	private List<String> noImagesCaptures_;

	/** the setting: 0 never, 1 always, 2 while there are profiles without pictures */
	private boolean noImagesTabWanted() {
		int mode = settings_.getIntValue("gui", "noimagestab");
		return (mode == 1) || ((mode == 2) && Boolean.TRUE.equals(noImagesFound_));
	}

	/** the tab is added or taken away as the setting and what was found say now */
	private void syncNoImagesTab() {
		if ((filterFolder_ == null) || filterFolder_.isDisposed() || (filtersList_ == null))
			return;
		int at = -1;
		for (int i = 0; i < filtersList_.size(); i++)
			if (NOIMAGES_FILTER.equals(filtersList_.get(i).getFilter()))
				at = i;
		boolean wanted = noImagesTabWanted();
		if (wanted && (at < 0)) {
			Filter filter = new Filter(text_.get("dialog.main.noimageprofiles"), NOIMAGES_FILTER);
			filtersList_.add(filter);
			addFilterTab(filter).setControl(profileTable_.getControl());
		} else if (!wanted && (at >= 0) && (at < filterFolder_.getItemCount())) {
			if (filterFolder_.getSelectionIndex() == at) {
				if (settings_.getIntValue("gui", "noimagestab") == 2)
					return; // the user is looking at it: it goes when another tab is chosen
				filterFolder_.setSelection(0);
				filtersList_.remove(at);
				filterFolder_.getItem(at).dispose();
				updateProfilesAfterTabAction();
				return;
			}
			int selected = filterFolder_.getSelectionIndex();
			filtersList_.remove(at);
			filterFolder_.getItem(at).dispose();
			settings_.setIntValue("gui", "filtertab", selected > at ? selected - 1: selected);
		}
	}

	/**
	 * Looks in the background whether a profile has no pictures (only with the setting "while there are any"), then shows or
	 * hides the tab; not more often than every ten seconds.
	 */
	private void lookForNoImages(boolean now) {
		if ((settings_.getIntValue("gui", "noimagestab") != 2) || (!now && (System.currentTimeMillis() - noImagesLooked_ < 10_000))) {
			syncNoImagesTab();
			return;
		}
		noImagesLooked_ = System.currentTimeMillis();
		try {
			if (noImagesCaptures_ == null)
				noImagesCaptures_ = new ProfileRepository().list(StringUtils.EMPTY, null, dbversionsList_).stream().filter(p -> !p.isDisabled()).map(Profile::getCapturesString).toList();
		} catch (SQLException | RuntimeException e) {
			return;
		}
		List<String> captures = noImagesCaptures_;
		Thread t = new Thread(() -> {
			boolean found = false;
			try {
				for (String s: captures)
					if (new ThumbInfo(s).getAllThumbs().length == 0) {
						found = true;
						break;
					}
			} catch (RuntimeException e) {
				return;
			}
			boolean result = found;
			if (!display_.isDisposed())
				display_.asyncExec(() -> {
					if (!shell_.isDisposed()) {
						noImagesFound_ = result;
						syncNoImagesTab();
					}
				});
		}, "dbgl-noimages");
		t.setDaemon(true);
		t.start();
	}

	private static boolean isBuiltInFilter(Filter filter) {
		return (filter.getFilter() == null) || PROBLEMS_FILTER.equals(filter.getFilter()) || NOIMAGES_FILTER.equals(filter.getFilter());
	}

	/** the profiles of the current filter tab; for 'With problems' every profile is checked (once, the result is kept) */
	private List<Profile> listProfiles() throws SQLException {
		noImagesCaptures_ = null; // read again: profiles may have come or gone
		boolean problems = PROBLEMS_FILTER.equals(filterClause_), noImages = NOIMAGES_FILTER.equals(filterClause_);
		List<Profile> list = new ProfileRepository().list(orderingVector_.toClause(), problems || noImages ? null: filterClause_, dbversionsList_);
		list.removeIf(Profile::isDisabled); // alpha 59: in their own window only
		sortByDiskSpace(list);
		if (!problems && !noImages)
			return quickSearched(listed_ = list);
		boolean busy = (shell_ != null) && !shell_.isDisposed();
		if (busy)
			shell_.setCursor(display_.getSystemCursor(SWT.CURSOR_WAIT));
		try {
			if (noImages) // looked up anew each time the list is built: pictures may have come since
				return quickSearched(listed_ = list.stream().filter(p -> new ThumbInfo(p.getCapturesString()).getAllThumbs().length == 0).collect(Collectors.toCollection(ArrayList::new)));
			return quickSearched(listed_ = list.stream().filter(p -> !org.dbgl.util.ProfileWarnings.check(p).isEmpty()).collect(Collectors.toCollection(ArrayList::new)));
		} finally {
			if (busy)
				shell_.setCursor(null);
		}
	}

	private java.util.Locale uiLocale() {
		return java.util.Locale.of(settings_.getValue("locale", "language"), settings_.getValue("locale", "country"));
	}

	/** alpha 49: the sizes are found when something shows them: the column, the info below the notes, the profile editor or the TV mode */
	private boolean diskSpaceWanted() {
		return diskColumnShown() || settings_.getBooleanValue("gui", "showdiskspaceinnotes") || settings_.getBooleanValue("gui", "showdiskspaceininfo")
				|| settings_.getBooleanValue("gui", "showdiskspaceintv");
	}

	private boolean diskColumnShown() {
		return settings_.getBooleanValue("gui", "column" + (org.dbgl.model.OrderingVector.DISK_COLUMN + 1) + "visible");
	}

	/**
	 * Alpha 49: sorted by the column "Disk space" (the last column clicked): the order of the sizes found, profiles without a
	 * size last; the order of the database stays within the same size
	 */
	private void sortByDiskSpace(List<Profile> list) {
		int[] columns = orderingVector_.getColumns();
		if ((columns.length == 0) || (columns[0] != org.dbgl.model.OrderingVector.DISK_COLUMN))
			return;
		boolean ascending = orderingVector_.getAscendings()[0];
		list.sort((a, b) -> {
			Long x = org.dbgl.util.DiskUsage.known(a), y = org.dbgl.util.DiskUsage.known(b);
			if ((x == null) || (y == null))
				return x == null ? (y == null ? 0: 1): -1;
			return ascending ? Long.compare(x, y): Long.compare(y, x);
		});
	}

	private volatile boolean diskUsageRunning_;

	/**
	 * Alpha 49: find the sizes of the game folders that are not known yet, in the background; when some were found and the
	 * column is shown, the list shows them. Started when the column is shown or the statistics are opened.
	 */
	private void scheduleDiskUsage(List<Profile> profiles) {
		if (diskUsageRunning_ || (profiles.stream().allMatch(org.dbgl.util.DiskUsage::looked) && org.dbgl.util.DiskUsage.rootsKnown()))
			return;
		diskUsageRunning_ = true;
		List<Profile> todo = new ArrayList<>(profiles);
		Thread finder = new Thread(() -> {
			int found = 0;
			try {
				found = org.dbgl.util.DiskUsage.find(todo, () -> display_.isDisposed());
			} finally {
				diskUsageRunning_ = false;
			}
			if ((found > 0) && !display_.isDisposed())
				display_.asyncExec(() -> {
					if (shell_.isDisposed())
						return;
					if (diskColumnShown()) {
						updateProfilesList(getSelectedProfileIds());
					} else { // only below the notes of the chosen profile
						int index = profileTable_.getSelectionIndex();
						if ((index >= 0) && (index < profilesList_.size()) && !playInfo_.isDisposed())
							displayPlayInfo(profilesList_.get(index));
					}
				});
		}, "DBGL disk space");
		finder.setDaemon(true);
		finder.setPriority(Thread.MIN_PRIORITY);
		finder.start();
	}

	/** alpha 49: the lines about the disk space at the top of the statistics: the game folders, the screenshots, the profile files */
	private List<String> diskSpaceLines(List<Profile> all, java.util.Locale locale) {
		long until = System.currentTimeMillis() + 3000; // what is not known yet: looked for 3 seconds here, the rest in the background
		if (!diskUsageRunning_)
			org.dbgl.util.DiskUsage.find(all, () -> System.currentTimeMillis() > until);
		long[] games = org.dbgl.util.DiskUsage.total(all);
		long limit = System.currentTimeMillis() + 2000;
		java.util.function.BooleanSupplier late = () -> System.currentTimeMillis() > limit;
		long captures = org.dbgl.util.DiskUsage.folderSize(FileLocationService.getInstance().getCapturesDir(), late)
				+ org.dbgl.util.DiskUsage.folderSize(org.dbgl.util.Savestates.root(), late); // alpha 56: they were in captures before
		long confs = org.dbgl.util.DiskUsage.folderSize(FileLocationService.getInstance().getProfilesDir(), late);
		List<String> lines = new ArrayList<>();
		if (late.getAsBoolean()) // too much to count in the time: no half numbers
			lines.add(text_.get("dialog.statistics.disk.games", new Object[] {org.dbgl.util.DiskUsage.format(games[0], locale)}));
		else
			lines.add(text_.get("dialog.statistics.disk", new Object[] {org.dbgl.util.DiskUsage.format(games[0] + captures + confs, locale), org.dbgl.util.DiskUsage.format(games[0], locale),
					org.dbgl.util.DiskUsage.format(captures, locale), org.dbgl.util.DiskUsage.format(confs, locale)}));
		// alpha 49: the folder of the games as a whole, and what in it belongs to no profile (test 12: 41 GB of 46 GB explained)
		// (test 14: not the folder DBGL calls dosroot, but the folders the game folders of the profiles are really in)
		boolean rootsKnown = org.dbgl.util.DiskUsage.rootsKnown();
		if (rootsKnown && (games[1] >= all.size()))
			org.dbgl.util.DiskUsage.roots().stream().limit(3).forEach(root -> lines.add(text_.get("dialog.statistics.disk.dosroot",
				new Object[] {root.path(), org.dbgl.util.DiskUsage.format(root.bytes(), locale), org.dbgl.util.DiskUsage.format(root.outside(), locale)})));
		if ((games[1] < all.size()) || !rootsKnown) {
			if (games[1] < all.size())
				lines.add(text_.get("dialog.statistics.disk.partial", new Object[] {games[1], all.size()}));
			scheduleDiskUsage(all);
		}
		return lines;
	}

	/** alpha 49: the profiles of the filter tab as last read, and what is typed into the quick search ("": nothing) */
	private List<Profile> listed_ = new ArrayList<>();
	private String quickSearch_ = "";
	private Composite searchBar_;
	private Text searchField_;
	private Label searchCount_;

	/** what a profile is found by: its title, developer, publisher, genre, year, status and series, in lower case */
	static String searchText(Profile p) {
		return String.join(" ", StringUtils.defaultString(p.getTitle()), StringUtils.defaultString(p.getDeveloper()), StringUtils.defaultString(p.getPublisher()), StringUtils.defaultString(p.getGenre()),
			StringUtils.defaultString(p.getYear()), StringUtils.defaultString(p.getStatus()), p.getSeriesName()).toLowerCase(java.util.Locale.ROOT);
	}

	/** alpha 49: the profiles that have every word typed into the quick search (in any order, anywhere in the text); all without a search */
	public static List<Profile> quickSearched(List<Profile> all, String search) {
		String[] words = StringUtils.trimToEmpty(search).toLowerCase(java.util.Locale.ROOT).split("\\s+");
		if ((words.length == 0) || words[0].isEmpty())
			return all;
		List<Profile> found = new ArrayList<>();
		for (Profile p: all) {
			String text = searchText(p);
			boolean every = true;
			for (String w: words)
				every &= text.contains(w);
			if (every)
				found.add(p);
		}
		return found;
	}

	/**
	 * alpha 49: the profile a search leads to: the first whose title begins with the text typed; else the first with a word of
	 * the title that begins with it
	 *
	 * @return its index, -1 if there is none (or nothing was typed)
	 */
	public static int bestMatch(List<Profile> found, String search) {
		String s = StringUtils.trimToEmpty(search).toLowerCase(java.util.Locale.ROOT);
		if (s.isEmpty())
			return -1;
		int word = -1;
		for (int i = 0; i < found.size(); i++) {
			String title = StringUtils.trimToEmpty(found.get(i).getTitle()).toLowerCase(java.util.Locale.ROOT);
			if (title.startsWith(s))
				return i;
			if ((word < 0) && java.util.Arrays.stream(title.split("[^\\p{L}\\p{N}]+")).anyMatch(w -> w.startsWith(s)))
				word = i;
		}
		return word;
	}

	private List<Profile> quickSearched(List<Profile> all) {
		return quickSearched(all, quickSearch_);
	}

	/** the bar with the search field above the profiles, made when first asked for; shown or hidden (then the search ends) */
	private void toggleQuickSearch(boolean show) {
		if ((hintParent_ == null) || hintParent_.isDisposed())
			return;
		if ((searchBar_ == null) || searchBar_.isDisposed()) {
			if (!show)
				return;
			searchBar_ = new Composite(hintParent_, SWT.NONE);
			searchBar_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
			GridLayout layout = new GridLayout(3, false);
			layout.marginHeight = 2;
			searchBar_.setLayout(layout);
			// at the right: the number of profiles found, the field, "Close"
			searchCount_ = new Label(searchBar_, SWT.RIGHT);
			searchCount_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
			searchField_ = new Text(searchBar_, SWT.SEARCH | SWT.ICON_SEARCH | SWT.ICON_CANCEL | SWT.BORDER);
			searchField_.setMessage(text_.get("dialog.main.search.hint"));
			GridData fd = new GridData(SWT.END, SWT.CENTER, false, false);
			fd.widthHint = 320;
			searchField_.setLayoutData(fd);
			Button close = new Button(searchBar_, SWT.PUSH);
			close.setText(text_.get("dialog.main.search.close"));
			close.addListener(SWT.Selection, e -> toggleQuickSearch(false));
			searchField_.addListener(SWT.Modify, e -> applyQuickSearch(searchField_.getText()));
			searchField_.addListener(SWT.DefaultSelection, e -> { // Enter, or the cross in the field
				if (e.detail == SWT.ICON_CANCEL)
					searchField_.setText("");
				else
					profileTable_.setFocus();
			});
			searchField_.addListener(SWT.KeyDown, e -> {
				if (e.keyCode == SWT.ESC)
					toggleQuickSearch(false);
				else if (e.keyCode == SWT.ARROW_DOWN)
					profileTable_.setFocus();
			});
			if (DarkTheme.forced()) {
				searchBar_.setBackground(DarkTheme.toolbarBackground);
				DarkTheme.apply(searchBar_);
			}
			searchBar_.moveBelow(hintBelow_);
		}
		GridData data = (GridData)searchBar_.getLayoutData();
		data.exclude = !show;
		searchBar_.setVisible(show);
		hintParent_.layout(true, true);
		if (show) {
			searchField_.setFocus();
			searchField_.selectAll();
			showSearchCount();
		} else {
			if (!searchField_.getText().isEmpty())
				searchField_.setText(""); // ends the search
			profileTable_.setFocus();
		}
		if ((searchItem_ != null) && !searchItem_.isDisposed())
			searchItem_.setSelection(show);
	}

	private ToolItem searchItem_;

	private boolean quickSearchShown() {
		return (searchBar_ != null) && !searchBar_.isDisposed() && searchBar_.getVisible();
	}

	private void showSearchCount() {
		if ((searchCount_ != null) && !searchCount_.isDisposed())
			searchCount_.setText(quickSearch_.isBlank() ? text_.get("dialog.main.profilecount", new Object[] {profilesList_.size()})
					: text_.get("dialog.main.search.count", new Object[] {profilesList_.size(), listed_.size()}));
	}

	/** while typing: the list shows what fits, without asking the database again; the profile chosen stays chosen if it still fits */
	private void applyQuickSearch(String search) {
		String s = StringUtils.trimToEmpty(search);
		if (s.equals(quickSearch_))
			return;
		quickSearch_ = s;
		Set<Integer> selected = getSelectedProfileIds();
		profilesList_ = quickSearched(listed_);
		profileTable_.setRedraw(false);
		showProfileRows();
		// alpha 49: the profile whose title begins with what was typed is chosen ("ran" goes to "Ran Soccer", not to the first
		// title with "ran" somewhere in it); without one, the profile chosen before stays, else the first one
		int best = bestMatch(profilesList_, s);
		int[] keep = getIndicesByIds(selected);
		if (best >= 0)
			profileTable_.setSelection(best);
		else if (keep.length > 0)
			profileTable_.setSelection(keep);
		else if (!profilesList_.isEmpty())
			profileTable_.setSelection(0);
		profileTable_.setRedraw(true);
		if (best >= 0)
			profileTable_.showSelectionAtTop(); // test 15: the title found as far up as it gets, what follows it below
		else if (profileTable_.getSelectionCount() > 0)
			profileTable_.showSelection();
		showSearchCount();
		displayProfileInformation(false);
	}

	/** jump from the warning sign of a profile to its first problem */
	private void doShowProfileProblem(int index) {
		if ((index < 0) || (index >= profilesList_.size()))
			return;
		List<String> problems = org.dbgl.util.ProfileWarnings.lastKnown(profilesList_.get(index));
		String first = (problems == null) || problems.isEmpty() ? null: problems.get(0);
		java.util.regex.Matcher m = first == null ? null: java.util.regex.Pattern.compile("^\\[[^\\]]+\\] ([^=]+)=").matcher(first);
		if ((m != null) && m.find())
			doEditProfileSetting(profilesList_.get(index).getId(), m.group(1).trim());
		else
			doFixProfileProblems();
	}

	/** the tooltip of the warning sign: what is wrong with the profile */
	private String profileProblemsText(int index) {
		if ((index < 0) || (index >= profilesList_.size()))
			return null;
		List<String> problems = org.dbgl.util.ProfileWarnings.lastKnown(profilesList_.get(index)); // as the sign shows it
		boolean warnings = settings_.getBooleanValue("gui", "profilewarnings");
		if (!warnings || (problems == null) || problems.isEmpty()) { // a note: the hints
			List<String> hints = org.dbgl.util.ProfileWarnings.lastKnownHints(profilesList_.get(index));
			if (!settings_.getBooleanValue("gui", "profilehints") || (hints == null) || hints.isEmpty())
				return null;
			StringBuilder sb = new StringBuilder(text_.get("dialog.main.profilehints"));
			hints.stream().limit(10).forEach(p -> sb.append("\n  ").append(p));
			if (hints.size() > 10)
				sb.append("\n  ...");
			return sb.append("\n").append(text_.get("dialog.main.profilehints.click")).toString();
		}
		StringBuilder sb = new StringBuilder(text_.get("dialog.main.profileproblems"));
		problems.stream().limit(10).forEach(p -> sb.append("\n  ").append(p));
		if (problems.size() > 10)
			sb.append("\n  ...");
		return sb.append("\n").append(text_.get("dialog.main.profileproblems.click")).toString();
	}

	/** bring back the profiles of the last change of many profiles at once */
	private void doUndoBulkChange() {
		org.dbgl.util.BulkUndo.Info info = org.dbgl.util.BulkUndo.last();
		if (info == null)
			return;
		// what goes back, profile by profile, in colors as in the preview of 'Check profiles'; profiles can be left out
		java.util.Set<Integer> restored = new BulkUndoDialog(shell_, info, dbversionsList_).open();
		if (restored == null)
			return;
		updateProfilesList(new HashSet<>(restored));
		displayProfileInformation(false);
		Mess_.on(shell_).key("dialog.main.notice.undobulkdone", new Object[] {restored.size()}).display();
	}

	/** the repair of 'Check profiles', for the selected profiles only */
	private void doFixProfileProblems() {
		List<Profile> selected = getSelectedProfiles();
		if (selected.isEmpty())
			return;
		new CheckProfilesDialog(shell_, selected).open();
		selected.forEach(p -> org.dbgl.util.ProfileWarnings.forget(p.getId()));
		updateProfilesList(getSelectedProfileIds());
		displayProfileInformation(false);
	}

	private CTabItem addFilterTab(Filter filter) {
		CTabItem item = new CTabItem(filterFolder_, isBuiltInFilter(filter) ? SWT.NONE: SWT.CLOSE);
		item.setText("   " + filter.getTitle() + "   ");
		item.setData(filter.getId());
		return item;
	}

	/** link manuals, walkthroughs, maps and soundtracks found in the game folders of the selected profiles (see ExtrasDialog) */
	/** covers for the selected profiles (or, with one or none selected, all in the list) that have no image yet */
	/**
	 * alpha 53 (TEST24): "Complete profiles": title, details of the game and covers, in this order, for the selected profiles (one
	 * or more), or all in the list when none or all is asked for (the welcome wizard)
	 */
	private void doCompleteProfiles(boolean all) {
		int[] indices = !all && (profileTable_.getSelectionCount() > 0) ? profileTable_.getSelectionIndices()
				: java.util.stream.IntStream.range(0, profilesList_.size()).toArray();
		if (indices.length == 0)
			return;
		List<Profile> chosen = new ArrayList<>();
		for (int i: indices)
			chosen.add(profilesList_.get(i));
		List<Profile> loaded = new ProfileLoader(shell_, chosen).open();
		if (loaded == null)
			return;
		CompleteProfilesDialog.Result r = new CompleteProfilesDialog(shell_, loaded).open();
		if (r == null)
			return;
		if (r.changed() > 0) {
			updateProfilesList(getSelectedProfileIds());
			displayProfileInformation(false);
		}
		if (r.covers()) {
			java.util.Set<Integer> ids = new HashSet<>();
			loaded.forEach(p -> ids.add(p.getId()));
			int[] now = java.util.stream.IntStream.range(0, profilesList_.size()).filter(i -> ids.contains(profilesList_.get(i).getId())).toArray();
			doCoverBatch(now);
		} else if (r.changed() > 0)
			Mess_.on(shell_).key("dialog.complete.done", new Object[] {r.changed()}).display();
	}

	private void doCoverBatch() {
		boolean selection = profileTable_.getSelectionCount() > 1;
		doCoverBatch(selection ? profileTable_.getSelectionIndices(): java.util.stream.IntStream.range(0, profilesList_.size()).toArray());
	}

	private void doCoverBatch(int[] indices) {
		List<Profile> without = new ArrayList<>();
		for (int i: indices) {
			// TEST33: the pictures as they are now in the folder, not as the list remembered them (a cover saved since, e.g. by
			// the last round, made the profile come again, greyed out with "not found")
			ThumbInfo info = new ThumbInfo(profilesList_.get(i).getCapturesString());
			if (info.getAllThumbs().length == 0)
				without.add(profilesList_.get(i));
		}
		if (without.isEmpty()) {
			Mess_.on(shell_).key("dialog.coverbatch.none").display();
			return;
		}
		Integer saved = new CoverBatchDialog(shell_, without).open();
		if ((saved != null) && (saved > 0)) {
			for (int i: indices) {
				ProfilesListItem item = profileTable_.peekItem(i);
				ThumbInfo info = item == null ? null: (ThumbInfo)item.getData();
				if (info != null)
					info.resetCachedInfo();
			}
			displayProfileInformation(true);
			Mess_.on(shell_).key("dialog.coverbatch.saved", new Object[] {saved}).display();
		}
	}

	private void doFindExtras() {
		if (profileTable_.getSelectionIndex() == -1)
			return;
		List<Profile> loadedProfiles = new ProfileLoader(shell_, getSelectedProfiles()).open();
		if (loadedProfiles == null)
			return;
		java.util.Map<Profile, List<org.dbgl.util.ExtrasFinder.Extra>> found;
		try { // many games or large folders take a moment: a bar shows how far it is, Cancel stops waiting
			java.util.concurrent.atomic.AtomicInteger done = new java.util.concurrent.atomic.AtomicInteger();
			found = org.dbgl.gui.controls.BusyTask.run(shell_, text_.get("dialog.extras.searching"), done, loadedProfiles.size(), () -> ExtrasDialog.search(loadedProfiles, done));
		} catch (org.dbgl.gui.controls.BusyTask.Cancelled e) {
			return;
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning();
			return;
		}
		Integer added = new ExtrasDialog(shell_, loadedProfiles, found).open();
		if (added != null) {
			updateProfilesList(getSelectedProfileIds());
			displayProfileInformation(false);
			Mess_.on(shell_).key("dialog.extras.done", new Object[] {added}).display();
		}
	}

	/** all profiles that start the same game (see DuplicateProfiles), with the offer to merge them */
	private void doFindDuplicates() {
		List<org.dbgl.util.DuplicateProfiles.Group> groups;
		try {
			List<Profile> all = new ProfileRepository().list("", "", dbversionsList_).stream().filter(p -> !p.isDisabled()).toList(); // (disabled ones are out of the way already)
			java.util.concurrent.atomic.AtomicInteger done = new java.util.concurrent.atomic.AtomicInteger();
			groups = org.dbgl.gui.controls.BusyTask.run(shell_, text_.get("dialog.duplicates.searching"), done, all.size(),
				() -> org.dbgl.util.DuplicateProfiles.find(all, p -> done.incrementAndGet()));
		} catch (org.dbgl.gui.controls.BusyTask.Cancelled e) {
			return;
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning();
			return;
		}
		if (groups.isEmpty()) {
			Mess_.on(shell_).key("dialog.duplicates.none").display();
			return;
		}
		Integer removed = new DuplicatesDialog(shell_, groups).open();
		if ((removed != null) && (removed > 0)) {
			updateProfilesList(getSelectedProfileIds());
			displayProfileInformation(false);
			Mess_.on(shell_).key("dialog.duplicates.done", new Object[] {removed}).display();
		}
	}

	/** the installed games of an eXo collection (eXoDOS), with LaunchBox's data on them and their covers (alpha 48, see ExoImport) */
	private void doImportExo() {
		DosboxVersion defaultVersion = requireDefaultDBVersion();
		if (defaultVersion == null)
			return;
		DirectoryDialog dialog = new DirectoryDialog(shell_);
		dialog.setMessage(text_.get("dialog.exoimport.choose"));
		String dir = dialog.open();
		if (dir == null)
			return;
		org.dbgl.util.ExoImport.Result found;
		java.util.Set<String> existing;
		try {
			List<Profile> all = new ProfileRepository().list("", "", dbversionsList_);
			Object[] result = org.dbgl.gui.controls.BusyTask.run(shell_, text_.get("dialog.exoimport.searching"),
				() -> new Object[] {org.dbgl.util.ExoImport.find(new File(dir)), StoreImportDialog.existingKeys(all)});
			found = (org.dbgl.util.ExoImport.Result)result[0];
			@SuppressWarnings("unchecked")
			java.util.Set<String> e = (java.util.Set<String>)result[1];
			existing = e;
		} catch (org.dbgl.gui.controls.BusyTask.Cancelled e) {
			return;
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning();
			return;
		}
		if (found == null) {
			Mess_.on(shell_).key("dialog.exoimport.none", new Object[] {dir}).display();
			return;
		}
		org.dbgl.util.ExoAdvice.setRoot(found.root()); // alpha 53: also the comparison for "Check profiles"
		if (found.games().isEmpty()) {
			Mess_.on(shell_).key("dialog.exoimport.noneinstalled", new Object[] {found.root().getPath(), found.notInstalled()}).display();
			return;
		}
		Integer added = new StoreImportDialog(shell_, found.games(), dbversionsList_, defaultVersion, existing, found.notInstalled()).open();
		if ((added != null) && (added > 0)) {
			updateProfilesList(getSelectedProfileIds());
			displayProfileInformation(false);
			Mess_.on(shell_).key("dialog.storeimport.done", new Object[] {added}).display();
		}
	}

	/** alpha 52: the version number of ScummVM as its scummvm.ini says it (it writes it there at every start) */
	private void syncScummvmVersions() {
		DosboxVersion changed = null;
		File dataDir = FileLocationService.getInstance().getDataDir();
		List<File> olds = org.dbgl.util.Scummvm.oldVersionConfs(dataDir);
		for (DosboxVersion v: dbversionsList_) {
			if (!org.dbgl.util.Scummvm.is(v))
				continue;
			// alpha 52: its configuration file from where the test versions put it (the top, the folder "scummvm") into "config"
			try {
				File conf = v.getConfigurationCanonicalFile();
				if ((conf != null) && olds.stream().anyMatch(old -> sameFile(conf, old))) {
					v.setConfigurationFileLocation(org.dbgl.util.Scummvm.versionConf(dataDir).getPath());
					new DosboxVersionRepository().update(v);
					changed = v;
				}
			} catch (IOException | SQLException | RuntimeException e) {
				// tried again at the next start
			}
			String found = org.dbgl.util.Scummvm.installedVersion(v);
			if ((found != null) && !found.equals(v.getVersion())) {
				v.setVersion(found);
				try {
					new DosboxVersionRepository().update(v);
					changed = v;
				} catch (SQLException e) {
					// shown again at the next start
				}
			}
		}
		for (File old: olds) {
			if (old.isFile() && (old.length() < 1000) && org.dbgl.util.Scummvm.writtenByDbgl(old) && dbversionsList_.stream().noneMatch(v -> {
				File c = v.getConfigurationCanonicalFile();
				return (c != null) && sameFile(c, old);
			})) {
				org.apache.commons.io.FileUtils.deleteQuietly(old); // no version uses it any more (DBGL wrote it, a comment only)
				String[] left = old.getParentFile().list();
				if (!old.getParentFile().equals(dataDir) && (left != null) && (left.length == 0))
					old.getParentFile().delete(); // the folder "scummvm" only if nothing else is in it
			}
		}
		if ((changed != null) && !shell_.isDisposed())
			updateDosboxVersionList(changed);
	}

	private static boolean sameFile(File a, File b) {
		try {
			return a.getCanonicalFile().equals(b.getCanonicalFile());
		} catch (IOException | RuntimeException e) {
			return a.getAbsoluteFile().equals(b.getAbsoluteFile());
		}
	}

	/** alpha 52: the games of ScummVM as profiles; ScummVM is entered on the tab "DOSBox versions" if it is not there */
	private void doImportScummvm() {
		ScummvmDialog.Result result = ScummvmDialog.importGames(shell_, dbversionsList_);
		if (result == null)
			return;
		if (result.newVersion())
			updateDosboxVersionList(result.version());
		if (result.added() > 0) {
			updateProfilesList(getSelectedProfileIds());
			displayProfileInformation(false);
			Mess_.on(shell_).key("dialog.storeimport.done", new Object[] {result.added()}).display();
		}
	}

	/** alpha 52: the MS-DOS games of an own LaunchBox collection (see LaunchBoxImport) */
	private void doImportLaunchBox() {
		DosboxVersion defaultVersion = requireDefaultDBVersion();
		if (defaultVersion == null)
			return;
		DirectoryDialog dialog = new DirectoryDialog(shell_);
		dialog.setMessage(text_.get("dialog.launchboximport.choose"));
		String dir = dialog.open();
		if (dir == null)
			return;
		org.dbgl.util.LaunchBoxImport.Result found;
		java.util.Set<String> existing;
		try {
			File work = java.nio.file.Files.createTempDirectory("dbgl-launchbox").toFile();
			work.deleteOnExit();
			List<Profile> all = new ProfileRepository().list("", "", dbversionsList_);
			Object[] result = org.dbgl.gui.controls.BusyTask.run(shell_, text_.get("dialog.launchboximport.searching"),
				() -> new Object[] {org.dbgl.util.LaunchBoxImport.find(new File(dir), work), StoreImportDialog.existingKeys(all)});
			found = (org.dbgl.util.LaunchBoxImport.Result)result[0];
			@SuppressWarnings("unchecked")
			java.util.Set<String> e = (java.util.Set<String>)result[1];
			existing = e;
			File[] made = work.listFiles();
			if (made != null)
				for (File f: made)
					f.deleteOnExit();
		} catch (org.dbgl.gui.controls.BusyTask.Cancelled e) {
			return;
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning();
			return;
		}
		if (found == null) {
			Mess_.on(shell_).key("dialog.launchboximport.none", new Object[] {dir}).display();
			return;
		}
		if (found.games().isEmpty()) {
			Mess_.on(shell_).key("dialog.launchboximport.nogames", new Object[] {found.root().getPath(), found.exo(), found.skipped()}).display();
			return;
		}
		String info = text_.get("dialog.launchboximport.info", new Object[] {found.games().size(), found.exo(), found.skipped()});
		if ((found.exo() > 0) || (found.skipped() > 0)) // alpha 60: why, tells the help of the window
			info += "\n" + text_.get("dialog.launchboximport.skipped", new Object[] {found.exo() + found.skipped(), found.exo(), found.skipped()});
		Integer added = StoreImportDialog.forLaunchBox(shell_, found.games(), dbversionsList_, defaultVersion, existing, info).open();
		if ((added != null) && (added > 0)) {
			updateProfilesList(getSelectedProfileIds());
			displayProfileInformation(false);
			Mess_.on(shell_).key("dialog.storeimport.done", new Object[] {added}).display();
		}
	}

	/** GOG and Steam DOS games in a folder: profiles from the DOSBox configuration they come with (see StoreGameImport) */
	private void doImportStoreGames() {
		DosboxVersion defaultVersion = requireDefaultDBVersion();
		if (defaultVersion == null)
			return;
		DirectoryDialog dialog = new DirectoryDialog(shell_);
		dialog.setMessage(text_.get("dialog.storeimport.choose2"));
		String dir = dialog.open();
		if (dir == null)
			return;
		List<org.dbgl.util.StoreGameImport.Found> found;
		java.util.Set<String> existing;
		try {
			List<Profile> all = new ProfileRepository().list("", "", dbversionsList_);
			Object[] result = org.dbgl.gui.controls.BusyTask.run(shell_, text_.get("dialog.storeimport.searching"),
				() -> new Object[] {org.dbgl.util.StoreGameImport.find(new File(dir)), StoreImportDialog.existingKeys(all)});
			@SuppressWarnings("unchecked")
			List<org.dbgl.util.StoreGameImport.Found> f = (List<org.dbgl.util.StoreGameImport.Found>)result[0];
			@SuppressWarnings("unchecked")
			java.util.Set<String> e = (java.util.Set<String>)result[1];
			found = f;
			existing = e;
		} catch (org.dbgl.gui.controls.BusyTask.Cancelled e) {
			return;
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning();
			return;
		}
		if (found.isEmpty()) {
			Mess_.on(shell_).key("dialog.storeimport.none", new Object[] {dir}).display();
			return;
		}
		java.util.Set<Integer> before = profileIds();
		Integer added = new StoreImportDialog(shell_, found, dbversionsList_, defaultVersion, existing).open();
		if ((added != null) && (added > 0)) {
			updateProfilesList(getSelectedProfileIds());
			displayProfileInformation(false);
			Mess_.on(shell_).key("dialog.storeimport.done", new Object[] {added}).display();
			java.util.Set<Integer> fresh = profileIds(); // alpha 61
			fresh.removeAll(before);
			if (!before.isEmpty() || (fresh.size() <= added))
				offerGameSettings(fresh);
		}
	}

	/** replace a setting value in all selected profiles at once, with a preview (see ReplaceValuesDialog) */
	private void doReplaceValues() {
		if (profileTable_.getSelectionIndex() == -1)
			return;
		List<Profile> loadedProfiles = new ProfileLoader(shell_, getSelectedProfiles()).open();
		if (loadedProfiles == null)
			return;
		Integer changed = new ReplaceValuesDialog(shell_, loadedProfiles).open();
		if (changed != null) {
			updateProfilesList(getSelectedProfileIds());
			displayProfileInformation(false);
			Mess_.on(shell_).key("dialog.replacevalues.done", new Object[] {changed}).display();
		}
	}

	private void doEditProfile(boolean focusTitle) {
		int index = profileTable_.getSelectionIndex();
		if (index != -1) {
			if (profileTable_.getSelectionCount() > 1) {
				if (requireDefaultDBVersion() == null)
					return;
				
				List<Profile> loadedProfiles = new ProfileLoader(shell_, getSelectedProfiles()).open();
				if (loadedProfiles != null) {
					if (loadedProfiles.size() > 1) // a single profile: its dialog asks itself
						for (Profile p: loadedProfiles)
							askUnknownAutoexecLines(p, true);
					Object results = (loadedProfiles.size() > 1) ? new EditMultiProfileDialog(shell_, loadedProfiles).open()
							: new EditSingleProfileDialog(shell_, loadedProfiles.get(0), null, focusTitle).open();
					if (results != null) {
						updateProfilesList(getSelectedProfileIds());
						displayProfileInformation(false);
					}
				}
			} else {
				Profile profile = org.dbgl.util.Scummvm.is(profilesList_.get(index).getDosboxVersion()) // alpha 52: a game of ScummVM, its own window
						? ScummvmEditDialogs.editProfile(shell_, profilesList_.get(index))
						: new EditSingleProfileDialog(shell_, profilesList_.get(index), null, focusTitle).open();
				if (profile != null) {
					updateProfileListAfterEdit(index, profile);
					displayProfileInformation(false);
				}
			}
		}
	}

	private void doEditDosboxVersion() {
		int index = dbversionTable_.getSelectionIndex();
		if (index != -1) {
			// the version it says, before (alpha 48: changed to the one found, its profiles are still written for the old one)
			org.dbgl.model.entity.GenerationAwareConfigurable.Generation genBefore = org.dbgl.model.entity.GenerationAwareConfigurable.determineGen(dbversionsList_.get(index));
			DosboxVersion dbversion = org.dbgl.util.Scummvm.is(dbversionsList_.get(index)) // alpha 52: its own window
					? ScummvmEditDialogs.editVersion(shell_, dbversionsList_.get(index))
					: new EditDosboxVersionDialog(shell_, false, dbversionsList_.get(index)).open();
			if (dbversion != null) {
				updateDosboxVersionList(dbversion);
				updateProfilesList(getSelectedProfileIds());
				try {
					templatesList_ = new TemplateRepository().listAll(dbversionsList_);
				} catch (SQLException e) {
					Mess_.on(shell_).exception(e).warning();
				}
				offerConversionAfterVersionChange(dbversion, genBefore);
			}
		}
	}

	/**
	 * Alpha 48: the version of a DOSBox version changed (e.g. "0.82" to "0.83" because DBGL found 0.83 in its executable): its
	 * profiles are still written for the old version, so their settings are offered to be converted, as when switched.
	 */
	private void offerConversionAfterVersionChange(DosboxVersion dbversion, org.dbgl.model.entity.GenerationAwareConfigurable.Generation genBefore) {
		org.dbgl.model.entity.GenerationAwareConfigurable.Generation genNow = org.dbgl.model.entity.GenerationAwareConfigurable.determineGen(dbversion);
		if ((genBefore == null) || (genNow == null) || (genBefore == genNow))
			return;
		long count = profilesList_.stream().filter(p -> (p.getDosboxVersion() != null) && (p.getDosboxVersion().getId() == dbversion.getId())).count();
		if (count == 0)
			return;
		String before = SwitchDosboxVersionDialog.generationTitle(genBefore), now = SwitchDosboxVersionDialog.generationTitle(genNow);
		if (Mess_.on(shell_).key("dialog.main.confirm.convertafterversionchange", new Object[] {count, dbversion.getTitle(), before, now}).confirm()
				&& Boolean.TRUE.equals(new SwitchDosboxVersionDialog(shell_).withWrittenFor(dbversion.getId(), genBefore).open())) {
			updateProfilesList(getSelectedProfileIds());
			displayProfileInformation(false);
		}
	}

	private void doEditTemplate() {
		int index = templateTable_.getSelectionIndex();
		if (index != -1) {
			Template template = new EditTemplateDialog(shell_, templatesList_.get(index)).open();
			if (template != null)
				updateTemplateList(template);
		}
	}

	private void doEditFilter() {
		int index = filterFolder_.getSelectionIndex();
		if ((index > 0) && !isBuiltInFilter(filtersList_.get(index))) {
			Filter filter = new EditFilterDialog(shell_, filtersList_.get(index), null, columnNames_).open();
			if (filter != null) {
				filtersList_.set(index, filter);
				filterFolder_.getSelection().setText("    " + filter.getTitle() + "    ");
				updateProfilesAfterTabAction();
			}
		}
	}

	private void doToggleFavoriteProfile() {
		int index = profileTable_.getSelectionIndex();
		if (index != -1) {
			Profile profile = profilesList_.get(index);
			profile.setFavorite(!profile.isFavorite());
			try {
				String warningsLog = profile.resetAndLoadConfiguration();
				if (StringUtils.isNotBlank(warningsLog))
					Mess_.on(shell_).txt(warningsLog).warning();
				new ProfileRepository().update(profile);
				setProfileTableItem(profileTable_.getItem(index), profile);
			} catch (SQLException | IOException e) {
				profile.setFavorite(!profile.isFavorite());
				Mess_.on(shell_).exception(e).warning();
			}
		}
	}

	private void doToggleDefaultVersion() {
		int index = dbversionTable_.getSelectionIndex();
		if (index != -1) {
			DosboxVersion dbversion = dbversionsList_.get(index);
			if (org.dbgl.util.Scummvm.is(dbversion) && !dbversion.isDefault()) { // alpha 52: new profiles would get ScummVM instead of DOSBox
				Mess_.on(shell_).key("dialog.scummvmversion.nodefault").warning();
				return;
			}
			dbversion.setDefault(!dbversion.isDefault());
			try {
				new DosboxVersionRepository().update(dbversion);
				updateDosboxVersionList(dbversion);
			} catch (SQLException e) {
				dbversion.setDefault(!dbversion.isDefault());
				Mess_.on(shell_).exception(e).warning();
			}
		}
	}

	private void doToggleDefaultTemplate() {
		int index = templateTable_.getSelectionIndex();
		if (index != -1) {
			Template template = templatesList_.get(index);
			template.setDefault(!template.isDefault());
			try {
				String warningsLog = template.resetAndLoadConfiguration();
				if (StringUtils.isNotBlank(warningsLog))
					Mess_.on(shell_).txt(warningsLog).warning();
				new TemplateRepository().update(template);
				updateTemplateList(template);
			} catch (SQLException | IOException e) {
				template.setDefault(!template.isDefault());
				Mess_.on(shell_).exception(e).warning();
			}
		}
	}

	private void doRemoveProfile() {
		int index = profileTable_.getSelectionIndex();
		if ((index != -1) && (new DeleteProfilesDialog(shell_, getSelectedProfiles()).open() != null)) {
			int[] idxs = profileTable_.getSelectionIndices();
			Arrays.sort(idxs);
			for (int i = idxs.length - 1; i >= 0; i--) {
				profileTable_.remove(idxs[i]);
				profilesList_.remove(idxs[i]);
				noImagesCaptures_ = null;
			}
			if (idxs[0] > 0)
				profileTable_.setSelection(idxs[0] - 1);
			displayProfileInformation(false);
		}
	}

	private void doRemoveDosboxVersion() {
		int index = dbversionTable_.getSelectionIndex();
		if (scummvmNotRemoved(index))
			return;
		if ((index != -1) && Mess_.on(shell_).key("dialog.main.confirm.removedosboxversion").confirm()) {
			try {
				new DosboxVersionRepository().remove(dbversionsList_.get(index));
				dbversionTable_.remove(index);
				dbversionsList_.remove(index);
			} catch (SQLException e) {
				Mess_.on(shell_).exception(e).warning();
			}
		}
	}

	/**
	 * Remove a DOSBox version that no profile or template uses, and delete its folder. Two safety questions: a confirmation with
	 * the folder and its number of files, then typing the folder name. DBGL's own folders, roots and folders shared with other
	 * DOSBox versions are never deleted.
	 */
	private void doRemoveDosboxVersionWithFolder() {
		int index = dbversionTable_.getSelectionIndex();
		if ((index == -1) || scummvmNotRemoved(index))
			return;
		DosboxVersion dbversion = dbversionsList_.get(index);
		File folder = dbversion.getCanonicalPath();
		FileLocationService fls = FileLocationService.getInstance();
		List<File> protectedDirs = List.of(new File("."), fls.getDataDir(), fls.getProfilesDir(), fls.getTemplatesDir(), fls.getDosroot(), fls.getDosboxDir());
		List<File> others = dbversionsList_.stream().filter(v -> v.getId() != dbversion.getId()).map(DosboxVersion::getCanonicalPath).toList();
		org.dbgl.util.DosboxFolderRemoval.Verdict verdict = org.dbgl.util.DosboxFolderRemoval.check(folder, protectedDirs, others);
		if (verdict != org.dbgl.util.DosboxFolderRemoval.Verdict.OK) {
			Mess_.on(shell_).key("dialog.main.error.removefolder." + verdict.name().toLowerCase(), new Object[] {String.valueOf(folder)}).warning();
			return;
		}
		long files = org.dbgl.util.DosboxFolderRemoval.countFiles(folder);
		// first safety question
		if (!Mess_.on(shell_).key("dialog.main.confirm.removewithfolder", new Object[] {dbversion.getTitle(), folder.getPath(), files}).confirm())
			return;
		// second safety question: type the name of the folder
		String typed = new TextInputDialog(shell_, text_.get("dialog.main.dosboxversion.removewithfolder"),
			text_.get("dialog.main.confirm.removewithfolder.type", new Object[] {folder.getName()}), "").open();
		if ((typed == null) || !typed.strip().equals(folder.getName())) {
			Mess_.on(shell_).key("dialog.main.notice.removefoldercancelled").display();
			return;
		}
		try {
			new DosboxVersionRepository().remove(dbversion); // refused while profiles or templates use it: then nothing is deleted
		} catch (SQLException e) {
			Mess_.on(shell_).exception(e).warning();
			return;
		}
		dbversionTable_.remove(index);
		dbversionsList_.remove(index);
		try {
			org.dbgl.util.DosboxFolderRemoval.delete(folder);
			Mess_.on(shell_).key("dialog.main.notice.removefolderdone", new Object[] {dbversion.getTitle(), folder.getPath()}).display();
		} catch (IOException e) {
			Mess_.on(shell_).key("dialog.main.error.removefolder.failed", new Object[] {folder.getPath(), e.toString()}).exception(e).warning();
		}
	}

	private void doRemoveTemplate() {
		int index = templateTable_.getSelectionIndex();
		if ((index != -1) && Mess_.on(shell_).key("dialog.main.confirm.removetemplate").confirm()) {
			Template template = templatesList_.get(index);
			boolean removeConfig = Mess_.on(shell_).key("dialog.main.confirm.removetemplateconf", template.getConfigurationFile().getPath()).confirm();
			try {
				new TemplateRepository().remove(template, removeConfig);
				templateTable_.remove(index);
				templatesList_.remove(index);
			} catch (SQLException e) {
				Mess_.on(shell_).exception(e).warning();
			}
		}
	}

	private void doDuplicateProfile() {
		int index = profileTable_.getSelectionIndex();
		if (index != -1) {
			try {
				Profile profile = profilesList_.get(index);
				String warnings = profile.resetAndLoadConfiguration();
				if (StringUtils.isNotEmpty(warnings))
					Mess_.on(shell_).txt(warnings).warning();
				Profile duplicate = new ProfileRepository().duplicate(profile);
				updateWithAddedProfile(duplicate);
			} catch (SQLException | IOException e) {
				Mess_.on(shell_).exception(e).warning();
			}
		}
	}

	/**
	 * Alpha 54: what the selected games started from a ZIP wrote (ZipStart), into their ZIP; a copy of each archive is kept
	 * first, then the folder of the written files is emptied
	 */
	private void doZipWriteBack() {
		List<Profile> selected = getSelectedProfiles();
		if (selected.isEmpty())
			return;
		List<java.util.Map.Entry<Profile, org.dbgl.util.ZipStart.WriteBack>> pending = new ArrayList<>();
		try {
			for (Profile p: selected) {
				p.resetAndLoadConfiguration();
				for (org.dbgl.util.ZipStart.WriteBack w: org.dbgl.util.ZipStart.pendingWriteBacks(p, p.getId()))
					pending.add(java.util.Map.entry(p, w));
			}
		} catch (IOException e) {
			Mess_.on(shell_).exception(e).warning();
			return;
		}
		if (pending.isEmpty()) {
			Mess_.on(shell_).key("dialog.zipwriteback.none").display();
			return;
		}
		List<String> running = pending.stream().map(java.util.Map.Entry::getKey).filter(p -> org.dbgl.util.ZipStart.isRunning(p.getId())).map(Profile::getTitle).distinct().toList();
		if (!running.isEmpty()) {
			Mess_.on(shell_).key("dialog.zipwriteback.running", new Object[] {String.join(", ", running)}).warning();
			return;
		}
		StringBuilder list = new StringBuilder();
		for (java.util.Map.Entry<Profile, org.dbgl.util.ZipStart.WriteBack> e: pending)
			list.append(text_.get("dialog.zipwriteback.line", new Object[] {e.getKey().getTitle(), e.getValue().archive().getName(), e.getValue().files().size(),
					org.dbgl.util.DiskUsage.shown(e.getValue().bytes()), String.join(", ", e.getValue().files().stream().limit(8).toList())
							+ (e.getValue().files().size() > 8 ? ", ...": "")})).append('\n');
		File backups = org.dbgl.util.ZipStart.backupDir(0).getParentFile();
		if (!Mess_.on(shell_).key("dialog.zipwriteback.confirm", new Object[] {list.toString().trim(), backups.getPath()}).confirm())
			return;
		int files = 0, archives = 0;
		StringBuilder failed = new StringBuilder();
		shell_.setCursor(display_.getSystemCursor(SWT.CURSOR_WAIT));
		try {
			for (java.util.Map.Entry<Profile, org.dbgl.util.ZipStart.WriteBack> e: pending) {
				try {
					org.dbgl.util.ZipStart.writeBack(e.getValue(), e.getKey().getId());
					files += e.getValue().files().size();
					archives++;
				} catch (IOException ex) {
					failed.append(e.getValue().archive().getName()).append(": ").append(ex.getMessage()).append('\n');
				}
			}
		} finally {
			shell_.setCursor(null);
		}
		if (failed.length() > 0)
			Mess_.on(shell_).txt(failed.toString().trim()).warning();
		if (archives > 0)
			Mess_.on(shell_).key("dialog.zipwriteback.done", new Object[] {files, archives, backups.getPath()}).display();
	}

	/**
	 * Alpha 53: profiles for programs in the groups of the Program Manager of the Windows 3.x the selected profile starts: each a
	 * copy of it, whose line that starts Windows starts the program right away ("win C:\\BADMOJO\\BADMOJO.EXE"), with the name
	 * of the program item as title
	 */
	/** a copy of a profile with its configuration read, null if that cannot be read */
	private static Profile loadedCopy(Profile prof) {
		try {
			Profile copy = org.dbgl.model.factory.ProfileFactory.create(prof);
			copy.resetAndLoadConfiguration();
			return copy;
		} catch (IOException | RuntimeException ex) {
			return null;
		}
	}

	/** alpha 59: the Windows 3.x a game runs in, without the game (to install or set something in it) */
	private void startWin3Alone(Profile prof) {
		String wasSetup = prof.hasSetup() ? prof.getSetupString(): null, wasParams = prof.getSetupParams();
		try {
			prof.resetAndLoadConfiguration();
			org.dbgl.util.Win3x.Alone win3 = org.dbgl.util.Win3x.alone(prof);
			if ((win3.winCom() == null) || !pendingWin3InstallAllows(prof))
				return;
			// as its setup program, for this start only (the start works on a copy made right away)
			prof.setSetupFileLocation(win3.winCom().getPath());
			prof.setSetupParams(win3.switches());
			ExecuteUtils.doRunProfile(ProfileRunMode.SETUP, prof, false, display_);
		} catch (IOException | RuntimeException e) {
			Mess_.on(shell_).exception(e).warning();
		} finally {
			prof.setSetupFileLocation(wasSetup);
			prof.setSetupParams(wasParams);
		}
	}

	/** alpha 54: the INI files of the Windows 3.x the selected profile starts, to edit */
	private void doWin3Ini() {
		int index = profileTable_.getSelectionIndex();
		if (index == -1)
			return;
		Profile profile = profilesList_.get(index);
		try {
			profile.resetAndLoadConfiguration();
		} catch (IOException e) {
			Mess_.on(shell_).exception(e).warning();
			return;
		}
		org.dbgl.util.Win3x.Started started = org.dbgl.util.Win3x.of(profile);
		if ((started == null) || Win3IniDialog.filesIn(started.install().dir()).isEmpty()) {
			Mess_.on(shell_).key("dialog.win3programs.nowindows", new Object[] {profile.getTitle()}).display();
			return;
		}
		// alpha 55: a shared Windows - the files as the profile sees them, changes into its overlay
		new Win3IniDialog(shell_, profile.getTitle(), started.install().dir(), started.install().over()).open();
		org.dbgl.util.ProfileWarnings.forget(profile.getId()); // what "Check profiles" says may differ now
	}

	/** alpha 55 (W3-1): Profiles > Import > game with a shared Windows 3.x; the new profile selected */
	private static boolean pendingWin3InstallTold_;

	/**
	 * alpha 55: where settings.conf is. Moved into the folder "config" at this start: said once, with what that means for
	 * older versions and the offer of the copy for them (asked for). Or an older version ran meanwhile and wrote one at the
	 * top again: said, with the name the other file has now.
	 */
	private void tellSettingsPlace() {
		if (shell_.isDisposed())
			return;
		if (settings_.settingsMovedNow()) {
			int answer = Mess_.on(shell_).key("dialog.main.notice.settingsmoved", new Object[] {settings_.getSettingsFile().getAbsolutePath(), text_.get("dialog.settings.settingscopy")})
					.choose(text_.get("general.information"), text_.get("dialog.main.notice.settingsmoved.copy"), null, text_.get("dialog.main.notice.settingsmoved.nocopy"));
			if (answer == SWT.YES)
				try {
					settings_.setBooleanValue("gui", "settingscopyforolder", true);
					settings_.save(); // writes the copy at the top
				} catch (IOException e) {
					Mess_.on(shell_).exception(e).warning();
				}
		}
		java.io.File olderSettings = settings_.olderSettingsRenamed(); // an older version ran meanwhile (settings.conf at the top)
		if ((olderSettings != null) && !shell_.isDisposed())
			notice(text_.get("dialog.main.notice.oldersettings", new Object[] {olderSettings.getPath()}));
	}

	/**
	 * alpha 55: language files in plugins/i18n that differ from the ones of this version (left from an earlier one: old texts
	 * are shown then, since the files there go first): said once per version and state, with the offer to put them aside
	 */
	private void tellDifferingPluginTexts() {
		if (shell_.isDisposed())
			return;
		try {
			File dir = new File(org.dbgl.util.PluginTexts.DIR);
			java.util.Locale locale = java.util.Locale.of(settings_.getValue("locale", "language"), settings_.getValue("locale", "country"), settings_.getValue("locale", "variant"));
			org.dbgl.util.PluginTexts.Difference diff = org.dbgl.util.PluginTexts.check(dir, locale);
			if (diff == null)
				return;
			String state = Constants.PROGRAM_VERSION + ":" + diff.changed() + ":" + diff.missing();
			if (state.equals(settings_.getValue("gui", "plugintextstold")))
				return;
			String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss").format(new java.util.Date());
			int answer = Mess_.on(shell_).key("dialog.main.plugintexts", new Object[] {dir.getAbsolutePath(), diff.changed(), diff.missing(),
				org.dbgl.util.PluginTexts.asideDir(dir, stamp).getName()}).choose(text_.get("dialog.main.plugintexts.title"), text_.get("dialog.main.plugintexts.use"), null,
					text_.get("dialog.main.plugintexts.keep"));
			if (answer == SWT.YES) {
				File aside = org.dbgl.util.PluginTexts.setAside(dir, diff, stamp);
				Mess_.on(shell_).key("dialog.main.plugintexts.done", new Object[] {aside.getPath()}).display();
			} else {
				settings_.setValue("gui", "plugintextstold", state);
				settings_.save();
			}
		} catch (IOException | RuntimeException e) {
			e.printStackTrace(); // no reason to stop the start
		}
	}

	/** alpha 55: an installation under a shared Windows 3.x begun and not finished: said once after the start, with where to finish it */
	private void tellPendingWin3Install() {
		if (pendingWin3InstallTold_ || shell_.isDisposed())
			return;
		pendingWin3InstallTold_ = true;
		askPendingWin3Install();
	}

	/**
	 * alpha 55: an installation under a shared Windows 3.x begun and not finished: finish it now (its window), give it up and
	 * put everything back, or later
	 *
	 * @return true if there was one and the user was asked
	 */
	private boolean askPendingWin3Install() {
		return askPendingWin3Install(null, false) != 0;
	}

	/**
	 * alpha 55: a profile is about to be started. If it starts Windows 3.x and an installation under a shared Windows is not
	 * finished, the question about that comes first (with the title and when it was begun): a profile on the Windows the
	 * setup ran on would see it half installed, and one that is that Windows would write into it what then goes into the
	 * folder for changes of the other game.
	 *
	 * @return false if the profile is not to be started now: the installation was finished or given up (start it again), or
	 *         it was put off and the profile uses that very Windows
	 */
	private boolean pendingWin3InstallAllows(Profile toStart) {
		try {
			List<org.dbgl.util.Win3Shared.Pending> all = org.dbgl.util.Win3Shared.pendingIn(org.dbgl.util.Win3Shared.overlaysDir());
			if (all.isEmpty())
				return true;
			org.dbgl.util.Win3x.Started started = org.dbgl.util.Win3x.of(toStart);
			if (started == null)
				return true; // no Windows 3.x
			if (ExecuteUtils.isFromOutside()) { // its questions belong to the main window: to be seen then
				shell_.setMinimized(false);
				shell_.forceActive();
			}
			// asked before any profile with Windows 3.x. With "Later" one that has nothing to do with the Windows of the
			// installation is started; the profile being installed and every profile on that Windows are not, until the
			// installation is finished or given up - also when only the program of the game is not chosen yet (test 34)
			int answer = askPendingWin3Install(toStart, true);
			if (answer == 0)
				return true; // none of a profile that is still there
			if (answer != SWT.CANCEL)
				return false;
			return !usesWindowsOfPending(toStart, started);
		} catch (RuntimeException e) {
			e.printStackTrace();
			return true; // the question is no reason not to start
		}
	}

	private static boolean usesWindowsOfPending(Profile prof, org.dbgl.util.Win3x.Started started) {
		return org.dbgl.util.Win3Shared.holdingBack(prof.getId(), started.install().dir()) != null;
	}

	/**
	 * @param toStart the profile about to be started, or null
	 * @param starting a profile with Windows 3.x is being started
	 * @return 0 if there is no installation to ask about, else the answer: SWT.YES finished (its window was shown), SWT.NO
	 *         given up, SWT.CANCEL later
	 */
	private int askPendingWin3Install(Profile toStart, boolean starting) {
		for (org.dbgl.util.Win3Shared.Pending pending: org.dbgl.util.Win3Shared.pendingIn(org.dbgl.util.Win3Shared.overlaysDir())) {
			// the profile of the installation: from the database, not from the list shown - with a filter or a search that hides
			// it, the question was left out and a profile on the same Windows was started (until test 40)
			Profile prof = profilesList_.stream().filter(p -> p.getId() == pending.profileId()).findFirst().orElse(null);
			if (prof == null)
				try {
					prof = new ProfileRepository().list(StringUtils.EMPTY, "GAM.ID = " + pending.profileId(), dbversionsList_).stream().findFirst().orElse(null);
				} catch (SQLException e) {
					e.printStackTrace();
					continue; // not known whether it is there: left alone
				}
			if (prof == null) {
				// no such profile any more (the database put back from a backup, the profile removed in another way): nothing to
				// finish the installation from. Not when a profile is started; else the note of one that left nothing on the
				// shared Windows just goes, and for one whose setup ran the user is asked whether to put Windows back
				if (starting || org.dbgl.util.Win3Shared.setupRunning(pending))
					continue;
				try {
					if (pending.fresh() || pending.choosing()) {
						org.dbgl.util.Win3Shared.forget(pending);
						continue;
					}
					String when = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(new java.util.Date(pending.begun()));
					int answer = Mess_.on(shell_).key("dialog.win3install.orphan", new Object[] {org.dbgl.util.Win3Shared.overlayOf(pending).getName(), when, pending.windows().getPath()})
							.tooltips(null, null, text_.get("dialog.win3install.later.tip"))
							.choose(text_.get("dialog.win3shared.title"), text_.get("dialog.win3install.undo"), null, text_.get("dialog.win3install.later"));
					if (answer == SWT.YES) {
						try (org.dbgl.gui.controls.UiProgress progress = new org.dbgl.gui.controls.UiProgress(shell_, text_.get("dialog.win3install.finishing"), 400)) {
							org.dbgl.util.Win3Shared.abortInstall(pending, progress::step);
						}
						File overlay = org.dbgl.util.Win3Shared.overlayOf(pending);
						if (org.dbgl.util.Win3Shared.overlaysDir().getAbsoluteFile().equals(overlay.getAbsoluteFile().getParentFile()) && overlay.isDirectory())
							org.apache.commons.io.FileUtils.deleteDirectory(overlay);
					}
				} catch (IOException | RuntimeException e) {
					Mess_.on(shell_).exception(e).warning();
				}
				continue;
			}
			String begun = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(new java.util.Date(pending.begun()));
			// a profile made for an installation that was never begun: nothing was done to the shared Windows. Told (when DBGL
			// starts, at the import, and when that profile is started: it only starts Windows), with the offer to install now or
			// to delete the profile, which has no consequences
			if (pending.fresh()) {
				if (starting && (pending.profileId() != toStart.getId()))
					continue;
				int answer = Mess_.on(shell_).key("dialog.win3install.pendingfresh", new Object[] {prof.getTitle(), begun}).tooltips(null, null, text_.get("dialog.win3install.later.tip"))
						.choose(text_.get("dialog.win3shared.title"), text_.get("dialog.win3install.installnow"), text_.get("dialog.win3install.deleteprofile"),
							text_.get("dialog.win3install.later"));
				try {
					if (answer == SWT.YES) {
						prof.resetAndLoadConfiguration();
						new Win3InstallDialog(shell_, prof, org.dbgl.util.Win3Shared.planOf(pending), null).open();
					} else if (answer == SWT.NO)
						Win3InstallDialog.giveUp(shell_, text_, prof, pending, org.dbgl.util.Win3Shared.overlayOf(pending), false);
					if (answer != SWT.CANCEL)
						updateProfilesList(java.util.Set.of(prof.getId()));
				} catch (IOException e) {
					Mess_.on(shell_).exception(e).warning();
				}
				return answer;
			}
			String question = text_.get(pending.choosing() ? "dialog.win3install.pendingchoose": "dialog.win3install.pending", new Object[] {prof.getTitle(), begun});
			org.dbgl.util.Win3x.Started started = toStart == null ? null: org.dbgl.util.Win3x.of(toStart);
			if ((started != null) && usesWindowsOfPending(toStart, started))
				question += "\n\n" + text_.get("dialog.win3install.pendingsame", new Object[] {toStart.getTitle()});
			int answer = Mess_.on(shell_).txt(question)
					.tooltips(text_.get("dialog.win3install.finishnow.tip"), text_.get("dialog.win3install.undo.tip"), text_.get("dialog.win3install.later.tip"))
					.choose(text_.get("dialog.win3shared.title"),
				text_.get("dialog.win3install.finishnow"), text_.get("dialog.win3install.undo"), text_.get("dialog.win3install.later"));
			try {
				if (answer == SWT.YES) {
					prof.resetAndLoadConfiguration();
					new Win3InstallDialog(shell_, prof, null, pending).open();
				} else if (answer == SWT.NO)
					Win3InstallDialog.giveUp(shell_, text_, prof, pending, org.dbgl.util.Win3Shared.overlayOf(pending));
				if (answer != SWT.CANCEL)
					updateProfilesList(java.util.Set.of(prof.getId())); // also if it was given up and the profile is gone
			} catch (IOException e) {
				Mess_.on(shell_).exception(e).warning();
			}
			return answer;
		}
		return 0;
	}

	private void doAddWin3SharedGame() {
		if (Win3InstallDialog.showOpen()) // one installation at a time: its window to the front
			return;
		// alpha 55: an installation under the shared Windows begun and not finished (the window closed, DBGL ended): first
		if (askPendingWin3Install())
			return;
		Profile profile = new Win3SharedDialog(shell_, dbversionsList_).open();
		if (profile != null)
			updateProfilesList(java.util.Set.of(profile.getId()));
	}

	/** alpha 55 (W3-3): the window of the drivers of the Windows 3.x the selected profile starts */
	private void doWin3Drivers() {
		int index = profileTable_.getSelectionIndex();
		if (index == -1)
			return;
		Profile profile = profilesList_.get(index);
		try {
			profile.resetAndLoadConfiguration();
		} catch (IOException e) {
			Mess_.on(shell_).exception(e).warning();
			return;
		}
		org.dbgl.util.Win3x.Started started = org.dbgl.util.Win3x.of(profile);
		File winCom = started == null ? null: org.dbgl.util.Win3x.file(started.install().dir(), "WIN.COM");
		if ((winCom == null) || (org.dbgl.util.Win3x.file(started.install().dir(), "SYSTEM.INI") == null)) {
			Mess_.on(shell_).key("dialog.win3programs.nowindows", new Object[] {profile.getTitle()}).display();
			return;
		}
		new Win3DriversDialog(shell_, profile, winCom).open();
		org.dbgl.util.ProfileWarnings.forget(profile.getId()); // what "Check profiles" says may differ now
	}

	private void doWin3Programs() {
		int index = profileTable_.getSelectionIndex();
		if (index == -1)
			return;
		try {
			Profile profile = profilesList_.get(index);
			profile.resetAndLoadConfiguration();
			org.dbgl.util.Win3x.Started started = org.dbgl.util.Win3x.of(profile);
			List<org.dbgl.util.Win3x.GroupItem> items = started == null ? List.of()
					: org.dbgl.util.Win3x.ownPrograms(started.install(), org.dbgl.util.Win3x.groups(started.install(), profile.getNettoMountingPoints()), profile.getNettoMountingPoints());
			if (items.isEmpty()) {
				Mess_.on(shell_).key(started == null ? "dialog.win3programs.nowindows": "dialog.win3programs.none", new Object[] {profile.getTitle()}).display();
				return;
			}
			List<Boolean> there = items.stream().map(it -> org.dbgl.util.Win3x.isThere(it.program(), started.install(), profile.getNettoMountingPoints())).toList();
			List<org.dbgl.util.Win3x.GroupItem> chosen = new Win3ProgramsDialog(shell_, profile.getTitle(), items, there).open();
			if ((chosen == null) || chosen.isEmpty())
				return;
			List<Profile> added = org.dbgl.util.Win3x.createProfiles(profile, chosen);
			for (Profile copy: added)
				updateWithAddedProfile(copy);
			Mess_.on(shell_).key("dialog.win3programs.done", new Object[] {added.size(), profile.getTitle()}).display();
		} catch (SQLException | IOException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	private void doDuplicateTemplate() {
		int index = templateTable_.getSelectionIndex();
		if (index != -1) {
			try {
				Template template = templatesList_.get(index);
				String warnings = template.resetAndLoadConfiguration();
				if (StringUtils.isNotEmpty(warnings))
					Mess_.on(shell_).txt(warnings).warning();
				Template duplicate = new TemplateRepository().duplicate(template);
				updateTemplateList(duplicate);
			} catch (SQLException | IOException e) {
				Mess_.on(shell_).exception(e).warning();
			}
		}
	}

	/** alpha 58: "Add Windows 95/98 game", for the Windows given or the first there is */
	private void addWin9xGame(java.io.File base) {
		java.io.File dosroot = org.dbgl.service.FileLocationService.getInstance().getDosroot();
		// a Windows in another folder than those DBGL looks into (set up while the setting was another one): from the profiles
		try {
			org.dbgl.util.Win9xSetup.learn(new ProfileRepository().list(StringUtils.EMPTY, StringUtils.EMPTY, dbversionsList_));
		} catch (SQLException | RuntimeException e) {
			// then only those in the folders
		}
		if (dbversionsList_.stream().noneMatch(org.dbgl.util.Win9xSetup::isDosboxX) || org.dbgl.util.Win9xSetup.allBases(dosroot).isEmpty()) {
			Mess_.on(shell_).key("dialog.win9xgame.nobase", new Object[] {org.dbgl.util.Win9xSetup.root(dosroot).getPath()}).display();
			return;
		}
		Profile profile = new Win9xGameDialog(shell_, dbversionsList_, base).open();
		if (profile != null)
			updateProfilesList(java.util.Set.of(profile.getId()));
	}

	/**
	 * alpha 58: the profile of a Windows 95/98 that is write-protected because games are built on it does not start as it is
	 * (Windows could not write to its hard disk): a game on it is offered, or to unlock it knowingly - what it changes then no
	 * longer fits the games built on it.
	 *
	 * @return whether the profile is to be started
	 */
	private boolean win9xBaseAllows(Profile prof) {
		Shell parent = askingShell();
		java.io.File base = org.dbgl.util.Win9xSetup.baseOf(prof);
		if ((base == null) || !org.dbgl.util.Win9xSetup.isFrozen(base))
			return true;
		List<String> games = win9xGamesOn(base);
		String names = games.isEmpty() ? "-": "\n\n" + String.join("\n", games);
		int choice = Mess_.on(parent).key("dialog.win9xbase.locked", new Object[] {prof.getTitle(), names}).choose(prof.getTitle(), text_.get("dialog.win9xbase.addgame"),
			text_.get("dialog.main.profile.win9xcopy"), text_.get("dialog.win9xbase.unlock"), text_.get("button.cancel"));
		if (choice == SWT.YES) {
			addWin9xGame(base);
			return false;
		}
		if (choice == SWT.NO) { // alpha 61: one to change, the games stay with this one
			copyWin9x(prof, base);
			return false;
		}
		if (choice != SWT.OK)
			return false;
		if (!games.isEmpty() && !Mess_.on(parent).key("dialog.win9xbase.unlockconfirm", new Object[] {prof.getTitle(), String.join("\n", games)}).confirm())
			return false;
		if (!Win9xFreeze.notRunning(parent, dbversionsList_)) // alpha 59: a game on it that runs would lose what it stands on
			return false;
		try {
			org.dbgl.util.Win9xSetup.unlock(base);
			return true;
		} catch (IOException e) {
			Mess_.on(parent).exception(e).warning();
			return false;
		}
	}

	/** alpha 61: a second Windows from this one, in a folder and with a profile of its own (Win9xCopy) */
	private void copyWin9x(Profile prof, java.io.File base) {
		// (one that is write-protected is not written to, whatever runs)
		if (!org.dbgl.util.Win9xSetup.isFrozen(base) && !Win9xFreeze.notRunning(shell_, dbversionsList_))
			return;
		java.io.File beside = org.dbgl.util.Win9xCopy.freeFolder(base), chosen = beside;
		java.util.concurrent.atomic.AtomicBoolean cancelled = new java.util.concurrent.atomic.AtomicBoolean();
		try {
			String title = org.dbgl.util.Win9xCopy.freeTitle(prof.getTitle(), new ProfileRepository().list("", null, dbversionsList_).stream().map(Profile::getTitle).toList());
			java.util.Locale locale = org.dbgl.util.DiskUsage.uiLocale();
			String size = org.dbgl.util.DiskUsage.format(base.length(), locale);
			String name = text_.get("dialog.main.profile.win9xcopy").replace("...", "");
			while (true) { // beside the Windows copied, or in another folder: then with what that means
				String info = text_.get("dialog.win9xcopy.info", new Object[] {title, chosen.getPath(), size});
				if (!chosen.getParentFile().equals(beside.getParentFile()))
					info += "\n\n" + text_.get("dialog.win9xcopy.elsewhere");
				long free = chosen.getParentFile().getUsableSpace();
				boolean room = free >= base.length() + (50L << 20);
				if (!room)
					info += "\n\n" + text_.get("dialog.win9xsetup.space", new Object[] {size, org.dbgl.util.DiskUsage.format(free, locale), chosen.getParent()});
				int answer = Mess_.on(shell_).txt(info).choose(name, room ? name: null, text_.get("dialog.win9xcopy.other"), text_.get("button.cancel"));
				if (answer == SWT.YES)
					break;
				if (answer != SWT.NO)
					return;
				DirectoryDialog other = new DirectoryDialog(shell_);
				other.setText(name);
				other.setFilterPath(chosen.getParent());
				String dir = other.open();
				if (dir == null)
					continue;
				java.io.File there = org.dbgl.util.Win9xCopy.freeFolder(base, new java.io.File(dir));
				if (org.dbgl.util.Win9xSetup.isPlainPath(there))
					chosen = there;
				else
					Mess_.on(shell_).key("dialog.win9xsetup.asciifolder", new Object[] {dir}).warning();
			}
			java.io.File folder = chosen;
			prof.resetAndLoadConfiguration();
			java.util.concurrent.atomic.AtomicInteger megabytes = new java.util.concurrent.atomic.AtomicInteger();
			java.io.File copy = org.dbgl.gui.controls.BusyTask.run(shell_, text_.get("dialog.win9xcopy.copying", new Object[] {folder.getPath()}), megabytes,
				(int)Math.max(1, base.length() >> 20), () -> org.dbgl.util.Win9xCopy.copy(base, folder, megabytes, cancelled::get));
			Profile added;
			try {
				added = org.dbgl.util.Win9xCopy.profile(prof, base, copy, title);
			} catch (IOException | SQLException | RuntimeException e) {
				org.dbgl.util.Win9xCopy.delete(folder);
				throw e;
			}
			win9xSeenAt_ = 0; // one Windows more
			updateProfilesList(java.util.Set.of(added.getId()));
			displayProfileInformation(false);
			Mess_.on(shell_).key("dialog.win9xcopy.done", new Object[] {title, text_.get("dialog.win9xbase.addgame")}).display();
		} catch (org.dbgl.gui.controls.BusyTask.Cancelled e) {
			cancelled.set(true); // the copying stops then and takes away what it wrote
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	private Shell askingShell() {
		Shell shell = ExecuteUtils.askingShell(display_);
		return shell != null ? shell: shell_;
	}

	/** the games whose Windows was changed that the user started all the same: asked once while DBGL runs */
	private final Set<Integer> win9xAskedChanged_ = new HashSet<>();

	/** alpha 59: a game on a Windows 95/98 that was changed since: said before it starts, as its files may be damaged */
	private boolean win9xGameAllows(Profile prof) {
		java.io.File game = org.dbgl.util.Win9xSetup.gameOf(prof);
		if ((game == null) || win9xAskedChanged_.contains(prof.getId())
				|| (org.dbgl.util.Win9xSetup.fits(new java.io.File(game.getParentFile(), org.dbgl.util.Win9xSetup.BASE), game) != org.dbgl.util.Win9xSetup.Fit.NO))
			return true;
		Shell parent = askingShell();
		if (!Mess_.on(parent).key("dialog.win9xgame.changed", new Object[] {prof.getTitle(), win9xLabel("dialog.main.profile.win9xreset").replace("...", "")}).confirm())
			return false;
		win9xAskedChanged_.add(prof.getId());
		return true;
	}

	/** alpha 59: the games built on a Windows, by the titles of their profiles, disabled ones among them; a file without a profile by its name */
	private List<String> win9xGamesOn(java.io.File base) {
		try {
			return org.dbgl.util.Win9xSetup.gamesOn(base, new ProfileRepository().list("", null, dbversionsList_), text_);
		} catch (SQLException | RuntimeException e) {
			return org.dbgl.util.Win9xSetup.games(base).stream().map(f -> "- " + f.getName()).toList(); // by their files then
		}
	}

	/**
	 * alpha 58: the hard disk file of the profile if it is a game on a Windows 95/98, else null. Asked for often (the
	 * buttons follow the selection): only looked for at all while there is such a Windows in dosroot.
	 */
	private java.io.File win9xGame(Profile prof) {
		long now = System.currentTimeMillis();
		if (now - win9xSeenAt_ > 5000) {
			java.io.File dosroot = org.dbgl.service.FileLocationService.getInstance().getDosroot();
			win9xAny_ = !org.dbgl.util.Win9xSetup.allBases(dosroot).isEmpty();
			if (!win9xAny_ && !win9xLearned_) {
				// none in the folders DBGL looks into: once per run from the profiles - a Windows set up elsewhere, or all
				// of DBGL moved (a stick), had the entries of its profiles missing until a game was added
				win9xLearned_ = true;
				org.dbgl.util.Win9xSetup.learn(profilesList_);
				win9xAny_ = !org.dbgl.util.Win9xSetup.allBases(dosroot).isEmpty();
			}
			win9xSeenAt_ = now;
		}
		return win9xAny_ && (prof != null) ? org.dbgl.util.Win9xSetup.gameOf(prof): null;
	}

	/** alpha 58: the hard disk file of the profile if it is that of a Windows 95/98 itself (games are built on it), else null */
	private java.io.File win9xBaseOf(Profile prof) {
		try {
			win9xGame(null); // (looks for the Windows there are, at most every few seconds)
			if (!win9xAny_)
				return null;
			Profile copy = org.dbgl.model.factory.ProfileFactory.create(prof);
			copy.resetAndLoadConfiguration();
			return org.dbgl.util.Win9xSetup.baseOf(copy);
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}

	/** the text of an entry without the "Windows 95/98: " it starts with, for the menu of that name */
	private String win9xLabel(String key) {
		return org.dbgl.util.Win9xSetup.menuLabel(text_, key);
	}

	private long win9xSeenAt_;
	private boolean win9xAny_, win9xLearned_;

	/** alpha 58: "Windows 95/98: program to start..." for the profile of a game on a Windows 95/98 */
	/** alpha 58: whether the Windows of a game is still as it was frozen (its checksum; a while for 2 GB, so with a progress bar) */
	private void verifyWin9x(java.io.File base) {
		org.dbgl.util.Win9xSetup.Verified found;
		java.util.concurrent.atomic.AtomicInteger megabytes = new java.util.concurrent.atomic.AtomicInteger();
		try {
			// with a bar that fills as the file is read (2 GB take a while)
			found = org.dbgl.gui.controls.BusyTask.run(shell_, text_.get("dialog.win9xverify.running"), megabytes, (int)Math.max(1, base.length() >> 20),
				() -> org.dbgl.util.Win9xSetup.verifyDetails(base, megabytes));
		} catch (org.dbgl.gui.controls.BusyTask.Cancelled e) {
			return;
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning();
			return;
		}
		if (found.same() == null) {
			Mess_.on(shell_).key("dialog.win9xverify.none").display();
			return;
		}
		// with the day it was frozen and the checksum (both, where they differ): as a list, which also makes the window wide
		// enough for its title
		String frozen = java.time.format.DateTimeFormatter.ofLocalizedDateTime(java.time.format.FormatStyle.MEDIUM, java.time.format.FormatStyle.SHORT)
				.format(java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(found.frozenAt()), java.time.ZoneId.systemDefault()));
		String facts = "\n\n- " + text_.get("dialog.win9xverify.frozen") + ": " + frozen;
		if (found.same())
			Mess_.on(shell_).txt(text_.get("dialog.win9xverify.ok") + facts + "\n- SHA-256: " + found.now()).display();
		else
			Mess_.on(shell_).txt(text_.get("dialog.win9xverify.changed", new Object[] {base.getPath()}) + facts + "\n- SHA-256 (" + text_.get("dialog.win9xverify.noted") + "): "
					+ found.noted() + "\n- SHA-256 (" + text_.get("dialog.win9xverify.now") + "): " + found.now()).warning();
	}

	/** alpha 58: the hard disk file of a Windows 95/98 game created anew, after a question */
	private void resetWin9xGame(Profile prof, java.io.File game) {
		if (!Win9xFreeze.notRunning(shell_, dbversionsList_))
			return;
		java.io.File base = new java.io.File(game.getParentFile(), org.dbgl.util.Win9xSetup.BASE);
		String question = text_.get("dialog.win9xreset.confirm", new Object[] {prof.getTitle()});
		if (org.dbgl.util.Win9xSetup.fits(base, game) == org.dbgl.util.Win9xSetup.Fit.NO)
			question += "\n\n" + text_.get("dialog.win9xreset.damaged");
		// alpha 59: the savegames can be taken out right here, as often as wanted; then the question comes again
		for (int choice = 0; choice != SWT.NO;) {
			choice = Mess_.on(shell_).txt(question).choose(prof.getTitle(), win9xLabel("dialog.main.profile.win9xfiles"), win9xLabel("dialog.main.profile.win9xreset").replace("...", ""),
				text_.get("button.cancel"));
			if (choice == SWT.YES)
				getWin9xFiles(prof, game);
			else if (choice != SWT.NO)
				return;
		}
		// alpha 59: an unlocked Windows is write-protected again first, as for a new game: else its next start would change it
		// and the game just made anew would not fit it either
		if (!org.dbgl.util.Win9xSetup.isFrozen(base) && !Win9xFreeze.freeze(shell_, base))
			return;
		// alpha 59: the savegames chosen for the backup before each start: those since the last start are in no backup yet
		if ((org.dbgl.util.Win9xFiles.mirror(game) != null) && org.dbgl.util.SavegameBackup.load(prof).enabled())
			try {
				org.dbgl.util.SavegameBackup.backup(prof, null);
			} catch (IOException | RuntimeException e) { // (a damaged game is often why it is reset: that must stay possible)
				if (!Mess_.on(shell_).key("dialog.win9xreset.nobackup", new Object[] {org.dbgl.util.StringRelatedUtils.toString(e)}).confirm())
					return;
			}
		boolean[] done = {false};
		IOException[] failed = {null};
		org.eclipse.swt.custom.BusyIndicator.showWhile(display_, () -> {
			try {
				done[0] = org.dbgl.util.Win9xSetup.resetGame(prof.getDosboxVersion(), game);
			} catch (IOException e) {
				failed[0] = e;
			}
		});
		org.dbgl.util.DiskUsage.forget(prof.getId());
		win9xAskedChanged_.remove(prof.getId());
		if (failed[0] != null)
			Mess_.on(shell_).exception(failed[0]).warning();
		else if (done[0])
			Mess_.on(shell_).key("dialog.win9xreset.done").display();
		else
			Mess_.on(shell_).key("dialog.win9xgame.nodiff", new Object[] {game.getPath()}).warning();
	}

	/** alpha 58: the exchange drive of a Windows 95/98 game, created from a folder (Win9xExchange) */
	private void createWin9xExchange(java.io.File game) {
		String setup = text_.get("dialog.main.profile.startwindows", new Object[] {"9x"}), where = text_.get("dialog.win9xstart.where");
		String info = text_.get("dialog.win9xexchange.info", new Object[] {setup, where});
		if (info.lastIndexOf("\n- ") > 0)
			info = info.substring(0, info.lastIndexOf("\n- "));
		if (game.getName().equalsIgnoreCase(org.dbgl.util.Win9xSetup.BASE)) // alpha 61: the Windows itself
			info = text_.get("dialog.win9xexchange.baseinfo", new Object[] {text_.get("dialog.main.profile.win9xexchangeremove").replace("...", "")});
		int choice = Mess_.on(shell_).txt(info + "\n\n" + text_.get("dialog.win9xexchange.source"))
				.choose(text_.get("dialog.main.profile.win9xexchange").replace("...", ""), text_.get("dialog.win9xexchange.folder"), text_.get("dialog.win9xexchange.zip"), text_.get("button.cancel"));
		String dir;
		if (choice == SWT.YES)
			dir = new org.eclipse.swt.widgets.DirectoryDialog(shell_).open();
		else if (choice == SWT.NO) {
			org.eclipse.swt.widgets.FileDialog zip = new org.eclipse.swt.widgets.FileDialog(shell_, SWT.OPEN);
			zip.setFilterExtensions(new String[] {"*.zip;*.ZIP", "*"});
			dir = zip.open();
		} else
			return;
		if ((dir == null) || !Win9xFreeze.notRunning(shell_, dbversionsList_)) // alpha 59: not below a Windows that uses it
			return;
		// with files on it already: to those, or in their place
		int there = 0;
		try {
			there = org.dbgl.util.Win9xFiles.readExchange(game).size();
		} catch (IOException e) { // alpha 59: damaged: only in its place, and only if wanted
			if (!Mess_.on(shell_).txt(org.dbgl.util.StringRelatedUtils.toString(e) + "\n\n" + text_.get("dialog.win9xexchange.replace") + "?").confirm())
				return;
		}
		boolean adding = false;
		if (there > 0) {
			int what = Mess_.on(shell_).key("dialog.win9xexchange.existing", new Object[] {there}).choose(text_.get("dialog.main.profile.win9xexchange").replace("...", ""),
				text_.get("dialog.win9xexchange.add"), text_.get("dialog.win9xexchange.replace"), text_.get("button.cancel"));
			if ((what != SWT.YES) && (what != SWT.NO))
				return;
			adding = what == SWT.YES;
		}
		boolean add = adding;
		int[] files = {0};
		IOException[] failed = {null};
		org.eclipse.swt.custom.BusyIndicator.showWhile(display_, () -> {
			try {
				java.io.File from = new java.io.File(dir), image = org.dbgl.util.Win9xExchange.of(game);
				files[0] = add ? org.dbgl.util.Win9xExchange.createAdding(game, from)
						: from.isDirectory() ? org.dbgl.util.Win9xExchange.create(from, image): org.dbgl.util.Win9xExchange.createFromZip(from, image);
			} catch (IOException e) {
				failed[0] = e;
			}
		});
		if (failed[0] == null)
			Mess_.on(shell_).key("dialog.win9xexchange.done", new Object[] {files[0], setup, where}).display();
		else if (org.dbgl.util.Win9xExchange.isRootFull(failed[0]))
			Mess_.on(shell_).key("dialog.win9xexchange.rootfull").warning();
		else if (org.dbgl.util.Win9xExchange.isTooMuch(failed[0]))
			Mess_.on(shell_).key("dialog.win9xexchange.toomuch").warning();
		else
			Mess_.on(shell_).exception(failed[0]).warning();
	}

	/** alpha 58: the files a Windows 95/98 game created or changed in its Windows, to copy them out of its hard disk file */
	private void getWin9xFiles(Profile prof, java.io.File game) {
		java.util.List<org.dbgl.util.Win9xFiles.Entry> files = new java.util.ArrayList<>();
		IOException[] failed = {null};
		org.eclipse.swt.custom.BusyIndicator.showWhile(display_, () -> {
			try {
				files.addAll(org.dbgl.util.Win9xFiles.own(game));
				files.addAll(org.dbgl.util.Win9xFiles.exchange(game)); // and what is on its exchange drive
			} catch (IOException e) {
				failed[0] = e;
			}
		});
		if (failed[0] != null)
			Mess_.on(shell_).exception(failed[0]).warning();
		else if (files.isEmpty())
			Mess_.on(shell_).key("dialog.win9xfiles.none").display();
		else
			new Win9xFilesDialog(shell_, prof, game, files).open();
	}

	private void chooseWin9xStart(Profile prof, java.io.File game) {
		try {
			String warnings = prof.resetAndLoadConfiguration();
			if (StringUtils.isNotEmpty(warnings))
				Mess_.on(shell_).txt(warnings).warning();
			// a game from before DBGL gave it a floppy disk: it gets one now, in drive A, if that drive is free
			if (!org.dbgl.util.Win9xStart.mountsFloppy(prof, game)
					&& prof.getNettoMountingPoints().stream().noneMatch(m -> !m.isUnmounted() && (Character.toUpperCase(m.getDrive()) == 'A'))) {
				String language = org.dbgl.util.Win9xSetup.info(new java.io.File(game.getParentFile(), org.dbgl.util.Win9xSetup.BASE))[1];
				org.dbgl.util.Win9xStart.writeFloppy(game, null, language, org.dbgl.util.Win9xStart.texts(language));
				prof.getConfiguration().getAutoexec().addMount(org.dbgl.util.Win9xStart
						.mountLine(FilesUtils.makeRelativeTo(org.dbgl.service.FileLocationService.getInstance().getDosroot(), org.dbgl.util.Win9xStart.floppyOf(game)).getPath()));
				new ProfileRepository().update(prof);
			}
		} catch (IOException | SQLException | RuntimeException e) {
			Mess_.on(shell_).exception(e).warning();
			return;
		}
		new Win9xStartDialog(shell_, prof.getTitle(), game, org.dbgl.util.Win9xStart.inside(game)).open();
	}

	/**
	 * alpha 59: what is asked before a profile starts, the same by every way: an installation under a Windows 3.x not finished, a
	 * write-protected Windows 95/98, a game that no longer fits it, the program to start in it
	 *
	 * @return whether it is to be started
	 */
	private boolean startAllowed(Profile prof, ProfileRunMode mode, boolean prepareOnly) {
		if (!pendingWin3InstallAllows(prof))
			return false;
		if (prepareOnly)
			return true;
		boolean play = mode == ProfileRunMode.NORMAL;
		if ((play && !win9xBaseAllows(prof)) || !win9xGameAllows(prof))
			return false;
		if (play)
			Win9xStartDialog.askFirst(askingShell(), prof);
		return true;
	}

	private void doRunProfile(ProfileRunMode mode, boolean prepareOnly) {
		int index = profileTable_.getSelectionIndex();
		if (index != -1) {
			Profile prof = profilesList_.get(index);
			if (mode != ProfileRunMode.SETUP || prof.hasSetup() || (win9xGame(prof) != null)) {
				try {
					String warningsLog = prof.resetAndLoadConfiguration();
					if (StringUtils.isNotEmpty(warningsLog))
						Mess_.on(shell_).txt(warningsLog).warning();
					if (!startAllowed(prof, mode, prepareOnly))
						return;
					Thread before = ExecuteUtils.lastStarted();
					ExecuteUtils.doRunProfile(mode, prof, prepareOnly, display_);
					if (ExecuteUtils.lastStarted() == before)
						return; // alpha 59: a question was answered with no: this counted as a start
					if (mode == ProfileRunMode.NORMAL) {
						prof = new ProfileRepository().registerRun(prof);
					} else if (mode == ProfileRunMode.SETUP) {
						prof = new ProfileRepository().registerSetup(prof);
					}
					updateProfileListAfterEdit(index, prof);
				} catch (IOException | SQLException e) {
					Mess_.on(shell_).exception(e).warning();
				}
			}
		}
	}

	private void doRunDosbox() {
		int index = dbversionTable_.getSelectionIndex();
		if (index != -1) {
			DosboxVersion dbversion = dbversionsList_.get(index);
			try {
				ExecuteUtils.doRunDosbox(dbversion);
				new DosboxVersionRepository().registerRun(dbversion);
				updateDosboxVersionList(dbversion);
			} catch (IOException | SQLException e) {
				Mess_.on(shell_).exception(e).warning();
			}
		}
	}

	private void doRunTemplate() {
		int index = templateTable_.getSelectionIndex();
		if (index != -1) {
			Template template = templatesList_.get(index);
			try {
				String warningsLog = template.resetAndLoadConfiguration();
				if (StringUtils.isNotEmpty(warningsLog))
					Mess_.on(shell_).txt(warningsLog).warning();
				ExecuteUtils.doRunTemplate(template, display_);
				new TemplateRepository().registerRun(template);
				updateTemplateList(template);
			} catch (IOException | SQLException e) {
				Mess_.on(shell_).exception(e).warning();
			}
		}
	}

	private DosboxVersion requireDefaultDBVersion() {
		DosboxVersion dbv = BaseRepository.findDefault(dbversionsList_);
		if (dbv == null)
			Mess_.on(shell_).key("dialog.main.required.defaultdosboxversion").display();
		return dbv;
	}

	/** alpha 54: the settings, built once a session (and again in another language) */
	private List<SettingsDialog.Place> settingsPlaces_;
	private String settingsPlacesLanguage_;

	/** alpha 54 (Ctrl+K): all commands of the menus and all settings, found by a word of them */
	private void doCommandSearch() {
		Runnable chosen = new CommandSearchDialog(shell_, searchableCommands()).open();
		if (chosen != null)
			display_.asyncExec(() -> {
				if (!shell_.isDisposed())
					chosen.run();
			});
	}

	private List<CommandSearchDialog.Command> searchableCommands() {
		List<CommandSearchDialog.Command> commands = new ArrayList<>();
		java.util.Set<String> seen = new java.util.HashSet<>();
		Menu bar = shell_.getMenuBar() != null ? shell_.getMenuBar(): display_.getMenuBar();
		if (bar != null)
			for (MenuItem top: bar.getItems())
				if (top.getMenu() != null && SettingsDialog.placeText(top.getText()) != null)
					CommandSearchDialog.collect(top.getMenu(), SettingsDialog.placeText(top.getText()), commands, seen);
		if (display_.getSystemMenu() != null)
			CommandSearchDialog.collect(display_.getSystemMenu(), "DBGL", commands, seen);
		if (profileTable_.getControl().getMenu() != null)
			CommandSearchDialog.collect(profileTable_.getControl().getMenu(), text_.get("dialog.commandsearch.context"), commands, seen);
		commands.removeIf(c -> c.name().equals(SettingsDialog.placeText(text_.get("dialog.main.menu.commandsearch"))));
		String language = settings_.getValue("locale", "language") + "_" + settings_.getValue("locale", "country");
		if (settingsPlaces_ == null || !language.equals(settingsPlacesLanguage_)) {
			try {
				settingsPlaces_ = SettingsDialog.places(shell_, columnNames_);
				settingsPlacesLanguage_ = language;
			} catch (RuntimeException e) {
				settingsPlaces_ = List.of(); // the commands alone
			}
		}
		commands.addAll(CommandSearchDialog.settings(settingsPlaces_, SettingsDialog.placeText(text_.get("dialog.settings.title")), this::doOpenSettingsDialog));
		return commands;
	}

	private void doOpenSettingsDialog() {
		doOpenSettingsDialog(null);
	}

	private void doOpenSettingsDialog(SettingsDialog.Place place) {
		if (Boolean.TRUE.equals(new SettingsDialog(shell_, columnNames_).focus(place).open())) {
			result_ = true;
			shell_.close();
			return;
		}
		Font f = notesField_.getFont();
		notesField_.setFont(stringToFont(display_, settings_.getValues("gui", "notesfont"), notesField_.getFont()));
		f.dispose();
		refreshMarkers(); // warning signs and notes turned on or off: at once, not only after a restart
		if (dbversionsList_.stream().filter(this::versionShown).count() != dbversionTable_.getItemCount()) { // alpha 52: ScummVM shown or hidden as set now
			int dbIndex = dbversionTable_.getSelectionIndex();
			updateDosboxVersionList((dbIndex >= 0) && (dbIndex < dbversionsList_.size()) ? dbversionsList_.get(dbIndex): null);
		}
		applyScreenshotRule(); // alpha 49
		placeScreenshots(); // alpha 52: below the list or at the right, as set now
		displayProfileInformation(false);
		lookForNoImages(true); // alpha 50: the tab of the profiles without pictures as set now
	}

	/** the warning signs and notes of all profiles in the list, as the settings say now */
	private void refreshMarkers() {
		if ((profilesList_ == null) || (profileTable_ == null))
			return;
		profileTable_.setRedraw(false);
		try {
			boolean unknown = false;
			for (int i = 0; (i < profilesList_.size()) && (i < profileTable_.getItemCount()); i++) {
				ProfilesListItem item = profileTable_.peekItem(i); // alpha 50: null for a row that was not shown yet
				if (markersOn()) {
					if (item != null)
						setMarker(item, profilesList_.get(i));
					unknown |= org.dbgl.util.ProfileWarnings.known(profilesList_.get(i)) == null;
				} else if (item != null) {
					item.setWarning(false);
				}
			}
			if (unknown)
				scheduleProfileWarnings();
		} finally {
			profileTable_.setRedraw(true);
		}
	}

	private void doImportProfiles(boolean defaultToGamepacks) {
		List<String> names = new ArrayList<>(Arrays.asList(text_.get("filetype.conf"), text_.get("filetype.exe") + ", " + text_.get("filetype.booterimage"), FilesUtils.ALL_FILTER));
		List<String> extensions = new ArrayList<>(Arrays.asList(FilesUtils.CNF_FILTER, FilesUtils.EXE_FILTER + ";" + FilesUtils.BTR_FILTER, FilesUtils.ALL_FILTER));
		if (defaultToGamepacks) {
			names.add(0, text_.get("filetype.gamepack"));
			extensions.add(0, FilesUtils.ARC_FILTER);
		}
		FileDialog dialog = new FileDialog(shell_, defaultToGamepacks ? SWT.OPEN | SWT.MULTI: SWT.OPEN);
		dialog.setFilterNames(names.toArray(new String[0]));
		dialog.setFilterExtensions(extensions.toArray(new String[0]));
		String result = dialog.open();
		if (result != null) {
			String[] fileNames = dialog.getFileNames();
			if (fileNames != null && fileNames.length > 0) {
				fileNames = Stream.of(fileNames).map(x -> new File(dialog.getFilterPath(), x).getPath()).toArray(String[]::new);
			} else {
				fileNames = new String[] {result};
			}
			doAddProfile(result, fileNames);
		}
	}

	/** alpha 53: the selected profiles into config/known-games.json (start and setup program with checksums, title, details) */
	private void doLearnKnownGames() {
		if (profileTable_.getSelectionIndex() == -1)
			return;
		List<Profile> loaded = new ProfileLoader(shell_, getSelectedProfiles()).open();
		if (loaded == null)
			return;
		File file = org.dbgl.util.OwnKnownGames.file();
		try {
			int learned = org.dbgl.util.OwnKnownGames.learn(file, loaded);
			if (learned == 0)
				Mess_.on(shell_).key("dialog.main.notice.learnknown.none").display();
			else
				Mess_.on(shell_).key("dialog.main.notice.learnknown", new Object[] {learned, loaded.size(), file.getPath()}).display();
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	private void importScanFolder() {
		DirectoryDialog dialog = new DirectoryDialog(shell_);
		dialog.setFilterPath(FileLocationService.getInstance().getDosroot().getPath());
		String result = dialog.open();
		if (result != null) {
			doImportScanFolder(result);
		}
	}

	private void doImportScanFolder(String dir) {
		if (requireDefaultDBVersion() == null)
			return;

		// TEST a55-6: the folder of one game chosen (a Windows in it, programs or a CD image right in it): as that one game?
		boolean single = false;
		if (org.dbgl.util.UnlinkedGames.looksLikeOneGame(new File(dir))) {
			int answer = Mess_.on(shell_).key("dialog.main.confirm.importonegame", new Object[] {new File(dir).getName()}).choose(
				SWT.ICON_QUESTION | SWT.YES | SWT.NO | SWT.CANCEL, text_.get("dialog.importdir.title2"));
			if (answer == SWT.CANCEL)
				return;
			single = answer == SWT.YES;
		}
		List<Profile> loadedProfiles = new ProfileLoader(shell_, profilesList_).open();
		ImportDirDialog importDialog = loadedProfiles == null ? null: new ImportDirDialog(shell_, new File(dir), loadedProfiles, single);
		if ((importDialog != null) && (importDialog.open() != null)) {
			// TEST a55-8: the profiles imported selected (and shown) in the list, else the selection as it was
			Set<Integer> imported = importDialog.importedIds();
			updateProfilesList(imported.isEmpty() ? getSelectedProfileIds(): imported);
			displayProfileInformation(false);
			// alpha 54 (TEST14): then the games of ScummVM in that folder that have no profile yet (if a ScummVM is entered)
			if (ScummvmDialog.importDetected(shell_, dbversionsList_, new File(dir), profilesList_) > 0) {
				updateProfilesList(getSelectedProfileIds());
				displayProfileInformation(false);
			}
			if (!imported.isEmpty())
				offerGameSettings(imported); // alpha 61
		}
	}

	private void doMigrate() {
		Mess_.on(shell_).key("dialog.main.notice.premigration").display();
		String from = new MigrateDialog(shell_).open();
		if (from != null) {
			updateProfilesList(getSelectedProfileIds());
			displayProfileInformation(false);
			Mess_.on(shell_).key("dialog.main.notice.postmigration", new Object[] {from, FileLocationService.getInstance().getDosroot()}).display();
		}
	}

	/** alpha 48: the assistant for a USB stick (a ZIP file with the chosen profiles and a DBGL that keeps everything in its folder) */
	/**
	 * alpha 51: for error reports - the windows of DBGL are opened one after the other, a picture is taken of each and they are
	 * closed again; nothing is saved (what a window returns is not used). The pictures go into a ZIP file in the folder "logs".
	 */
	private void doWindowTour() {
		List<org.dbgl.gui.controls.WindowTour.Step> steps = windowTourSteps();
		if (Mess_.on(shell_).key("dialog.windowtour.confirm", new Object[] {steps.size() + 1}).confirm())
			startWindowTour(steps);
	}

	/** the windows of the tour: each is opened as the menu opens it, but what it returns is not used */
	private List<org.dbgl.gui.controls.WindowTour.Step> windowTourSteps() {
		List<org.dbgl.gui.controls.WindowTour.Step> steps = new ArrayList<>();
		final org.dbgl.gui.controls.WindowTour.Pages none = org.dbgl.gui.controls.WindowTour.Pages.NONE, tabs = org.dbgl.gui.controls.WindowTour.Pages.TABS,
				tree = org.dbgl.gui.controls.WindowTour.Pages.TREE;
		int sel = profileTable_.getSelectionIndex();
		Profile prof = profilesList_.isEmpty() ? null: profilesList_.get(Math.max(0, Math.min(sel, profilesList_.size() - 1)));
		DosboxVersion version = dbversionsList_.isEmpty() ? null: BaseRepository.findDefault(dbversionsList_) != null ? BaseRepository.findDefault(dbversionsList_): dbversionsList_.get(0);
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("settings", tabs, () -> new SettingsDialog(shell_, columnNames_).open()));
		if (prof != null)
			steps.add(new org.dbgl.gui.controls.WindowTour.Step("profile", tree, () -> new EditSingleProfileDialog(shell_, prof, null, false).open()));
			steps.add(new org.dbgl.gui.controls.WindowTour.Step("start-problem", none, () -> new StartProblemDialog(shell_, prof).open())); // alpha 60
		if (version != null)
			steps.add(new org.dbgl.gui.controls.WindowTour.Step("dosbox-version", tree, () -> new EditDosboxVersionDialog(shell_, false, version).open()));
		if (version != null)
			steps.add(new org.dbgl.gui.controls.WindowTour.Step("template", tree, () -> new EditTemplateDialog(shell_, templatesList_.isEmpty() ? null: templatesList_.get(0)).open()));
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("filter", none, () -> new EditFilterDialog(shell_, null, null, columnNames_).open()));
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("check-profiles", none, () -> new CheckProfilesDialog(shell_).open()));
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("backups", none, () -> org.dbgl.gui.controls.BackupManager.open(shell_, uiLocale())));
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("logs", none, () -> org.dbgl.gui.controls.LogManager.open(shell_, uiLocale(), (parent, entry) -> {
		}, () -> {
		})));
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("statistics", none, this::doShowStatistics));
		// alpha 53: the learned games and completing profiles (opening them only reads the local databases; not the cover search,
		// which asks the cover database on the internet as soon as it opens)
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("known-games", none, () -> new KnownGamesDialog(shell_).open()));
		// alpha 54: the search of commands and settings, with a word typed, and the settings opened at one found
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("command-search", none, () -> new CommandSearchDialog(shell_, searchableCommands()).query(StringUtils.left(SettingsDialog.placeText(text_.get("dialog.settings.theme")), 4)).open()));
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("settings-at-setting", none, () -> {
			List<SettingsDialog.Place> places = SettingsDialog.places(shell_, columnNames_);
			new SettingsDialog(shell_, columnNames_).focus(places.isEmpty() ? null: places.get(places.size() / 2)).open();
		}));
		if (!profilesList_.isEmpty()) {
			steps.add(new org.dbgl.gui.controls.WindowTour.Step("complete-profiles", none, () -> {
				List<Profile> loaded = new ArrayList<>(profilesList_);
				for (Profile p: loaded) // as the ProfileLoader does, without its own window
					try {
						p.resetAndLoadConfiguration();
					} catch (IOException e) {
						throw new IllegalStateException(e);
					}
				new CompleteProfilesDialog(shell_, loaded).open();
			}));
		}
		if (version != null) {
			steps.add(new org.dbgl.gui.controls.WindowTour.Step("add-game-wizard", none, () -> new AddGameWizardDialog(shell_).open()));
			steps.add(new org.dbgl.gui.controls.WindowTour.Step("switch-dosbox", none, () -> new SwitchDosboxVersionDialog(shell_).open()));
			steps.add(new org.dbgl.gui.controls.WindowTour.Step("dfend-import", none, () -> new DFendImportDialog(shell_, version).open()));
			steps.add(new org.dbgl.gui.controls.WindowTour.Step("dfendx-import", none, () -> new DFendImportDialog(shell_, version, true).open()));
		}
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("migrate", none, () -> new MigrateDialog(shell_).open()));
		if (prof != null) {
			steps.add(new org.dbgl.gui.controls.WindowTour.Step("controller", none, () -> new ControllerDialog(shell_, prof).open()));
			// (not the earlier versions of a profile: without any it only shows a message, which has to be closed by hand)
			steps.add(new org.dbgl.gui.controls.WindowTour.Step("usb-stick", none, () -> {
				try {
					PortableDialog.open(shell_, new ProfileRepository().list(" ORDER BY LOWER(GAM.TITLE)", null, dbversionsList_), new HashSet<>(List.of(prof.getId())), prof.getId());
				} catch (SQLException e) {
					throw new IllegalStateException(e);
				}
			}));
			// the preview of bringing a stick back, with made-up lines (nothing is taken over: what it returns is not used)
			steps.add(new org.dbgl.gui.controls.WindowTour.Step("usb-stick-return", none, () -> {
				File data = FileLocationService.getInstance().getDataDir(), game = new File(FileLocationService.getInstance().getDosroot(), "GAME");
				List<org.dbgl.util.StickReturn.StatChange> stats = List.of(new org.dbgl.util.StickReturn.StatChange(prof.getId(), prof.getTitle(), 2, 4500, 0));
				List<org.dbgl.util.StickReturn.FileAction> files = List.of(new org.dbgl.util.StickReturn.FileAction(new File("SAVE1.DAT"), new File(game, "SAVE1.DAT"), false),
					new org.dbgl.util.StickReturn.FileAction(new File("SAVE0.DAT"), new File(game, "SAVE0.DAT"), true));
				org.dbgl.util.StickReturn.Plan plan = new org.dbgl.util.StickReturn.Plan("window-tour", System.currentTimeMillis(), stats, files, List.of(new File(game, "GAME.CFG")), List.of("Example"),
						new java.util.HashMap<>(), true);
				org.dbgl.gui.controls.StickReturnPreview.open(shell_, text_.get("dialog.main.menu.windowtour"), plan, java.util.Map.of(game, prof.getTitle()), data, FileLocationService.getInstance().getDosroot(), uiLocale());
			}));
		}
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("shortcuts", none, () -> new ShortcutsDialog(shell_, text_.get("dialog.shortcuts.title"), text_.get("dialog.shortcuts.text")).open()));
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("changelog", none, () -> showDocument("changelog", "dialog.main.menu.changelog")));
		// alpha 59: the texts of the help menu, the first start, and the windows for Windows 3.x and 95/98 and the disabled profiles,
		// with made-up lines where there may be nothing to show (nothing is read from or written to a hard disk image)
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("whats-new", none, () -> showDocument("whatsnew", "dialog.main.menu.newfeatures")));
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("whats-new-points", none, () -> openWhatsNew(List.of()))); // alpha 60
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("help", none, () -> HelpDialog.showAll(shell_, null)));
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("guide-windows3", none, () -> showDocument("win3guide", "dialog.main.menu.win3guide")));
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("guide-windows9x", none, () -> showDocument("win9xguide", "dialog.main.menu.win9xguide")));
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("welcome", none, () -> WelcomeWizard.open(shell_, idleWelcome())));
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("disabled-profiles", none, () -> new DisabledProfilesDialog(shell_, dbversionsList_, Set.of()).open()));
		if (version != null) {
			steps.add(new org.dbgl.gui.controls.WindowTour.Step("windows3-setup", none, () -> new Win3SetupDialog(shell_, dbversionsList_).open()));
			steps.add(new org.dbgl.gui.controls.WindowTour.Step("windows3-game", none, () -> new Win3SharedDialog(shell_, dbversionsList_).open()));
		}
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("windows3-programs", none, () -> new Win3ProgramsDialog(shell_, "Example",
			List.of(new org.dbgl.util.Win3x.GroupItem("Games", "Example", "C:\\GAME\\GAME.EXE", "C:\\GAME"), new org.dbgl.util.Win3x.GroupItem("Games", "Setup", "C:\\GAME\\SETUP.EXE", "C:\\GAME")),
			List.of(false, true)).open()));
		if (dbversionsList_.stream().anyMatch(org.dbgl.util.Win9xSetup::isDosboxX)) {
			steps.add(new org.dbgl.gui.controls.WindowTour.Step("windows9x-setup", none, () -> new Win9xSetupDialog(shell_, dbversionsList_).open()));
			if (!org.dbgl.util.Win9xSetup.allBases(FileLocationService.getInstance().getDosroot()).isEmpty())
				steps.add(new org.dbgl.gui.controls.WindowTour.Step("windows9x-game", none, () -> new Win9xGameDialog(shell_, dbversionsList_, null).open()));
		}
		File example = new File(new File(FileLocationService.getInstance().getDosroot(), "EXAMPLE"), "game.vhd");
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("windows9x-equipment", none, () -> {
			java.util.Map<org.dbgl.util.Win9xEquipment.What, String> values = new java.util.EnumMap<>(org.dbgl.util.Win9xEquipment.What.class);
			for (org.dbgl.util.Win9xEquipment.What w: org.dbgl.util.Win9xEquipment.What.values())
				values.put(w, "");
			values.put(org.dbgl.util.Win9xEquipment.What.VERSION, "Windows 98");
			values.put(org.dbgl.util.Win9xEquipment.What.FREE, (1L << 30) + "/" + (2L << 30));
			org.dbgl.util.Win9xEquipment.Report report = new org.dbgl.util.Win9xEquipment.Report(values, List.of(org.dbgl.util.Win9xEquipment.Hint.values()));
			new Win9xInfoDialog(shell_, "Example", report, report).open();
		}));
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("windows9x-files", none, () -> new Win9xFilesDialog(shell_, "Example", example,
			List.of(new org.dbgl.util.Win9xFiles.Entry("GAMES\\Example\\SAVE1.DAT", 2048, java.time.LocalDateTime.of(2026, 1, 1, 12, 0), true, false),
				new org.dbgl.util.Win9xFiles.Entry("GAMES\\Example\\GAME.CFG", 120, null, false, false))).open()));
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("windows9x-program", none, () -> new Win9xStartDialog(shell_, "Example", example,
			new org.dbgl.util.Win9xStart.Inside(true, "WINDOWS", List.of(), List.of("C:\\GAMES\\EXAMPLE\\GAME.EXE"))).open()));
		if (prof != null) {
			List<org.dbgl.util.Win9xSetup.Linked> linked = List.of(new org.dbgl.util.Win9xSetup.Linked(prof, example, false));
			steps.add(new org.dbgl.gui.controls.WindowTour.Step("windows9x-linked", none, () -> new Win9xLinkedDialog(shell_, new File(example.getParentFile(), org.dbgl.util.Win9xSetup.BASE), linked, prof.getId()).open()));
			steps.add(new org.dbgl.gui.controls.WindowTour.Step("windows3-linked", none, () -> Win9xLinkedDialog.ofWindows3(shell_, new File(example.getParentFile(), "WINDOWS"), linked, prof.getId()).open()));
			steps.add(new org.dbgl.gui.controls.WindowTour.Step("delete-profile", none, () -> new DeleteProfilesDialog(shell_, List.of(prof)).open()));
		}
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("new-image", none, () -> new NewImageDialog(shell_, FileLocationService.getInstance().getDosroot()).open()));
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("drive", none, () -> new EditMountDialog(shell_, null, 'C').open()));
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("native-command", none, () -> new EditNativeCommandDialog(shell_, null).open()));
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("languages", none, () -> new LanguagesDialog(shell_, "").open()));
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("activity-log", none, () -> new LogDialog(shell_).open()));
		steps.add(new org.dbgl.gui.controls.WindowTour.Step("about", none, () -> new AboutDialog(shell_).open()));
		return steps;
	}

	/** alpha 59: for the picture of the window of the first start: it finds nothing, and none of its buttons does anything */
	private static WelcomeWizard.Actions idleWelcome() {
		return (WelcomeWizard.Actions)java.lang.reflect.Proxy.newProxyInstance(WelcomeWizard.class.getClassLoader(), new Class<?>[] {WelcomeWizard.Actions.class}, (proxy, method, args) -> {
			Class<?> type = method.getReturnType();
			return type == boolean.class ? (Object)false: type == int.class ? (Object)0: type == List.class ? List.of(): null;
		});
	}

	private void startWindowTour(List<org.dbgl.gui.controls.WindowTour.Step> steps) {
		boolean dark = org.dbgl.gui.controls.DarkTheme.forced();
		org.eclipse.swt.graphics.Point dpi = display_.getDPI();
		Rectangle screen = shell_.getMonitor().getBounds();
		List<String> info = new ArrayList<>(List.of("DBGL Extended Edition " + Constants.PROGRAM_VERSION,
			System.getProperty("os.name") + " " + System.getProperty("os.version") + " " + System.getProperty("os.arch"), "Java " + System.getProperty("java.version"),
			"SWT " + SWT.getVersion() + " " + SWT.getPlatform(), "theme: " + (dark ? "dark": "light") + " (setting " + settings_.getValue("gui", "theme") + ")",
			"language: " + settings_.getValue("locale", "language"), "screen: " + screen.width + "x" + screen.height + ", " + dpi.x + " dpi", ""));
		String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss").format(new java.util.Date());
		org.dbgl.gui.controls.WindowTour.run(shell_, steps, org.dbgl.util.DosboxLog.logsDir(), stamp, dark ? "dark": "light", info, (zip, pictures) -> {
			if (zip == null)
				Mess_.on(shell_).key("dialog.windowtour.failed").warning();
			else if (Mess_.on(shell_).key("dialog.windowtour.done", new Object[] {pictures, zip.getName()}).confirm())
				SystemUtils.openDirForViewing(zip.getParentFile(), shell_);
		});
	}

	private void doMakePortable() {
		try {
			List<Profile> all = new ProfileRepository().list(" ORDER BY LOWER(GAM.TITLE)", null, dbversionsList_);
			java.util.Set<Integer> chosen = new java.util.HashSet<>();
			Integer first = null; // alpha 49: the first chosen profile of the list: the window shows it at once
			for (int i: profileTable_.getSelectionIndices()) {
				chosen.add(profilesList_.get(i).getId());
				if (first == null)
					first = profilesList_.get(i).getId();
			}
			PortableDialog.open(shell_, all, chosen, first);
		} catch (SQLException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	private void doLocateDosbox(boolean interactive) {
		SearchResult result = FileLocationService.getInstance().findDosbox();
		// alpha 57, on every system, asked for by hand (menu, welcome wizard): also a DOSBox Staging and a DOSBox-X of the system; of several
		// not entered yet the user chooses one, or all (each then in the window "Add DOSBox version")
		if (interactive) {
			List<String> labels = new ArrayList<>();
			List<Runnable> adds = new ArrayList<>();
			List<String> entered = new ArrayList<>(); // found, but DBGL has them already
			if ((result.result_ != ResultType.NOTFOUND) && dosboxEntered(result.dosbox_.getCanonicalExecutable()))
				entered.add(result.dosbox_.getCanonicalExecutable().getPath());
			if ((result.result_ != ResultType.NOTFOUND) && !dosboxEntered(result.dosbox_.getCanonicalExecutable())) {
				labels.add(result.dosbox_.getTitle() + "  (" + result.dosbox_.getCanonicalExecutable() + ")");
				adds.add(() -> {
					DosboxVersion dbversion = new EditDosboxVersionDialog(shell_, BaseRepository.findDefault(dbversionsList_) == null, result.dosbox_).open();
					if (dbversion != null)
						updateDosboxVersionList(dbversion);
				});
			}
			for (File fork: FileLocationService.findSystemForks()) {
				if (dosboxEntered(fork)) {
					entered.add(fork.getPath());
					continue;
				}
				DosboxVersion fresh = linuxFork(fork);
				labels.add(fresh.getTitle() + "  (" + fork + ")");
				adds.add(() -> {
					fresh.setDefault(BaseRepository.findDefault(dbversionsList_) == null);
					DosboxVersion added = new EditDosboxVersionDialog(shell_, BaseRepository.findDefault(dbversionsList_) == null, fresh).open();
					if (added != null)
						updateDosboxVersionList(added);
				});
			}
			if (adds.isEmpty() && !entered.isEmpty()) { // nothing new: said so, instead of offering the same again (a tester)
				Mess_.on(shell_).key("dialog.locatedosbox.notice.allentered", new Object[] {String.join("\n", entered)}).display();
				return;
			}
			if (adds.size() == 1) {
				adds.get(0).run();
				return;
			}
			if (adds.size() > 1) {
				List<String> buttons = new ArrayList<>();
				for (String label: labels)
					buttons.add(label.substring(0, label.indexOf("  (")));
				buttons.add(text_.get("dialog.locatedosbox.all"));
				buttons.add(text_.get("button.cancel"));
				int choice = org.dbgl.gui.controls.Choice.ask(shell_, text_.get("dialog.main.menu.locatedosbox").replace("&", "").replace("...", ""),
					text_.get("dialog.locatedosbox.several", new Object[] {String.join("\n", labels)}), SWT.ICON_QUESTION, buttons.toArray(new String[0]));
				if ((choice >= 0) && (choice < adds.size()))
					adds.get(choice).run();
				else if (choice == adds.size())
					adds.forEach(Runnable::run);
				return;
			}
		}
		if (result.result_ == ResultType.NOTFOUND) {
			Mess_.on(shell_).key("dialog.locatedosbox.notice.notfound").warning();
			// alpha 57: asked for by hand (menu, welcome wizard): the window to enter it by hand follows, as the notice says
			if (interactive)
				doAddDosboxVersion();
			return;
		}

		if (result.result_ == ResultType.COMPLETE && !interactive) {
			try {
				DosboxVersion newDbversion = new DosboxVersionRepository().add(result.dosbox_);
				updateDosboxVersionList(newDbversion);
				createMissingDosboxConf(newDbversion);
				Mess_.on(null).key("dialog.locatedosbox.notice.foundandadded").display();
			} catch (SQLException e) {
				Mess_.on(shell_).exception(e).warning();
			}
		} else {
			DosboxVersion dbversion = new EditDosboxVersionDialog(shell_, BaseRepository.findDefault(dbversionsList_) == null, result.dosbox_).open();
			if (dbversion != null)
				updateDosboxVersionList(dbversion);
		}
	}

	/**
	 * alpha 57: the main window of a new installation on a screen of this size (its area without task bars): width and height
	 * of the window (four fifths of the screen, at least 904 x 475, at most 1280 x 800), and 1 if it starts maximized: not on a
	 * very wide screen (21:9, 32:9), where a maximized list of games is of little use
	 */
	public static int[] firstWindowSize(int screenWidth, int screenHeight) {
		int w = Math.max(904, Math.min(1280, screenWidth * 4 / 5)), h = Math.max(475, Math.min(800, screenHeight * 4 / 5));
		return new int[] {w, h, (screenHeight > 0) && (screenWidth < 2 * screenHeight) ? 1: 0};
	}

	private boolean dosboxEntered(File executable) {
		if (executable == null)
			return false;
		File wanted;
		try {
			wanted = executable.getCanonicalFile();
		} catch (IOException e) {
			wanted = executable.getAbsoluteFile();
		}
		File exe = wanted;
		// (macOS: the DOSBox SVN of DBGL.app is reached through a link - both sides by the file they end at, or it was offered
		// and entered again each time, a tester)
		return dbversionsList_.stream().anyMatch(v -> exe.equals(v.getCanonicalExecutable()) || FileLocationService.sameFile(exe, v.getCanonicalExecutable()));
	}

	/**
	 * alpha 57: a DOSBox Staging or DOSBox-X of the system (Linux) as a version to enter: family and version as read from the
	 * program, a configuration file of DBGL's own in the data folder (the one of the user is left alone)
	 */
	private DosboxVersion linuxFork(File fork) {
		org.dbgl.util.DosboxVersionDetector.Result d = org.dbgl.util.DosboxVersionDetector.detect(fork, fork.getParentFile(), false);
		// (macOS: the program in the app of DOSBox Staging is named dosbox - the app tells them apart)
		boolean x = FileLocationService.isDosboxX(fork.getName()) || fork.getPath().toLowerCase(java.util.Locale.ROOT).matches(".*dosbox[-_ ]?x\\.app/.*");
		org.dbgl.model.DosboxFamily fam = x ? SettingsService.DOSBOX_X_DOSBOX_FAM: SettingsService.STAGING_DOSBOX_FAM;
		String family = d != null ? d.family_: fam.title_;
		String version = d != null ? d.version_: fam.versions_.get(fam.versions_.size() - 1);
		File conf = new File(new File(FileLocationService.getInstance().getDataDir(), org.dbgl.util.Scummvm.CONF_DIR), x ? "dosbox-x.conf": "dosbox-staging.conf");
		conf.getParentFile().mkdirs();
		return DosboxVersionFactory.create(family + " " + version, family, version, BaseRepository.findDefault(dbversionsList_) == null, true, false, null,
			fork.getParentFile().getAbsolutePath(), fork.getAbsolutePath(), StringUtils.EMPTY, conf.getAbsolutePath());
	}

	/**
	 * alpha 53: for the welcome wizard: the DOSBox that Locate DOSBox finds by itself (above all the DOSBox 0.74-3 that comes with
	 * DBGL), entered without asking when it is complete and not entered yet; the default only if there is none
	 */
	private void enterFoundDosboxQuietly() {
		SearchResult result = FileLocationService.getInstance().findDosbox();
		if (result.result_ != ResultType.COMPLETE)
			return;
		File found = result.dosbox_.getCanonicalPath();
		if (dbversionsList_.stream().anyMatch(v -> found.equals(v.getCanonicalPath())))
			return;
		if (BaseRepository.findDefault(dbversionsList_) != null)
			result.dosbox_.setDefault(false);
		try {
			DosboxVersion added = new DosboxVersionRepository().add(result.dosbox_);
			updateDosboxVersionList(added);
			createMissingDosboxConf(added);
			// alpha 54: on a Mac DOSBox SVN is the default, the DOSBox 0.74-3 of the package is entered too, as the other choice
			if (SystemUtils.IS_OSX && SettingsService.SVN_DOSBOX_FAM.title_.equals(added.getFamily())) {
				settings_.setBooleanValue("gui", "svnmacoffered", true);
				SearchResult official = FileLocationService.getInstance().findOfficialDosbox();
				if (official.result_ == ResultType.COMPLETE && dbversionsList_.stream().noneMatch(v -> official.dosbox_.getCanonicalPath().equals(v.getCanonicalPath()))) {
					official.dosbox_.setDefault(false);
					updateDosboxVersionList(new DosboxVersionRepository().add(official.dosbox_));
				}
			}
		} catch (SQLException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/**
	 * alpha 54 (TEST18): the data was kept before this version ran for the first time (VersionBackup, before the database was
	 * opened): said once, with where it is and how to get it back, so that nobody has to back up by hand before an update
	 */
	/** alpha 56: the notices of the first start of a new version, gathered for the window "What is new" (null: shown at once) */
	private List<String> startNotices_;

	/** alpha 56: the steps of the start whose notices go into "What is new" and that are not done yet */
	private int startStepsLeft_;

	private void startStepDone() {
		if ((startStepsLeft_ > 0) && (--startStepsLeft_ == 0))
			showWhatsNew();
	}

	/** alpha 56: a notice of the start: into the window "What is new" when it comes at this start, else at once */
	private void notice(String text) {
		if (startNotices_ != null)
			startNotices_.add(text);
		else if (!shell_.isDisposed())
			Mess_.on(shell_).txt(text).display();
	}

	/** alpha 56: the first start of this version after another one (a new installation has the welcome instead) */
	private boolean whatsNewDue() {
		String shown = settings_.getValue("gui", "whatsnewversion");
		if (Constants.PROGRAM_VERSION.equals(shown))
			return false;
		if (settings_.isNewSettings()) { // a new installation: nothing was new for it (the list may be filtered: not asked)
			settings_.setValue("gui", "whatsnewversion", Constants.PROGRAM_VERSION);
			return false;
		}
		return true;
	}

	/** alpha 56: what is new in this version (a few points, the changelog a click away), below it the notices of this start */
	private void showWhatsNew() {
		List<String> notices = startNotices_;
		startNotices_ = null;
		if ((notices == null) || shell_.isDisposed())
			return;
		settings_.setValue("gui", "whatsnewversion", Constants.PROGRAM_VERSION);
		openWhatsNew(notices);
	}

	private boolean whatsNewOpen_;

	private void openWhatsNew(List<String> notices) {
		if (whatsNewOpen_)
			return; // it is open beside this window already
		whatsNewOpen_ = true;
		String title = text_.get("dialog.whatsnew.title", new Object[] {Constants.EDITION_NAME, org.dbgl.util.EditionUpdateChecker.readable(Constants.PROGRAM_VERSION)});
		try {
			new WhatsNewDialog(shell_, title, notices, this::showNovelty,
					document -> showDocument(document, document.equals("changelog") ? "dialog.main.menu.changelog": "dialog.main.menu.newfeatures")).open();
		} finally {
			whatsNewOpen_ = false;
		}
	}

	/** alpha 60: the first of the targets that can be opened now (a menu entry may need a chosen profile), see {@link WhatsNewDialog#TARGETS} */
	private void showNovelty(String targets) {
		for (String target: targets.split("\\|")) {
			String key = target.substring(target.indexOf(':') + 1);
			if (target.startsWith("help:")) {
				HelpDialog.showAll(shell_, key);
				return;
			}
			if (key.startsWith("dialog.main.profile.") && (profileTable_.getSelectionIndex() == -1))
				continue;
			String name = SettingsDialog.placeText(text_.get(key)), help = SettingsDialog.placeText(text_.get("dialog.main.menu.helptopics"));
			Runnable run = searchableCommands().stream().filter(c -> c.name().equals(name) && !c.where().contains(help) && (c.run() != null)).map(CommandSearchDialog.Command::run).findFirst().orElse(null);
			if (run != null) {
				run.run();
				return;
			}
		}
	}

	private void tellVersionBackup() {
		File made = org.dbgl.util.VersionBackup.made();
		if (shell_.isDisposed() || (made == null) || !made.isFile())
			return;
		org.dbgl.util.VersionBackup.told(); // alpha 55: once - it came again with the main window opened anew (light/dark mode)
		notice(text_.get("dialog.main.notice.versionbackup", new Object[] {org.dbgl.util.EditionUpdateChecker.readable(Constants.PROGRAM_VERSION), made.getPath(),
			SettingsDialog.placeText(text_.get("dialog.backups.menu"))}));
	}

	/**
	 * alpha 54: a Mac package of DBGL with DOSBox SVN, not entered yet (an update of an installation with DOSBox 0.74-3): offered
	 * once, with the reasons, as the default and for the profiles of 0.74-3, each step a choice; the profiles are switched by the
	 * window that shows every change before
	 */
	private void offerSvnMacIfDue() {
		if (shell_.isDisposed() || !SystemUtils.IS_OSX)
			return;
		if (FileLocationService.isTranslocated()) // alpha 54 (TEST21): explained first, the rest would fail
			Mess_.on(shell_).key("dialog.main.notice.translocated").warning();
		SearchResult svn = FileLocationService.getInstance().findSvnMac();
		if (svn == null)
			return;
		File svnDir = svn.dosbox_.getCanonicalPath();
		moveSvnMacConf(svnDir);
		if (settings_.getBooleanValue("gui", "svnmacoffered"))
			return;
		if (dbversionsList_.stream().anyMatch(v -> svnDir.equals(v.getCanonicalPath()))) {
			settings_.setBooleanValue("gui", "svnmacoffered", true);
			return;
		}
		settings_.setBooleanValue("gui", "svnmacoffered", true); // asked once; afterwards through Locate DOSBox
		// the offer is about leaving DOSBox 0.74-3 (made default, its profiles switched): only asked when 0.74-3 is the default; with
		// another default (e.g. DOSBox Staging) neither the default nor the profiles of that version are touched
		DosboxVersion before = BaseRepository.findDefault(dbversionsList_);
		if ((before == null) || !SettingsService.OFFICIAL_DOSBOX_FAM.title_.equals(before.getFamily()) || !StringUtils.defaultString(before.getVersion()).startsWith("0.74"))
			return;
		String locate = SettingsDialog.placeText(text_.get("dialog.main.menu.locatedosbox"));
		if (!Mess_.on(shell_).key("dialog.main.svnmac.offer", new Object[] {locate}).confirm())
			return;
		try {
			DosboxVersion added = new DosboxVersionRepository().add(svn.dosbox_);
			updateDosboxVersionList(added);
			createMissingDosboxConf(added);
			long count = profilesList_.stream().filter(p -> p.getDosboxVersion() != null && p.getDosboxVersion().getId() == before.getId()).count();
			if ((count > 0) && Mess_.on(shell_).key("dialog.main.svnmac.switch", new Object[] {count, before.getTitle(), SettingsDialog.placeText(text_.get("dialog.main.menu.undobulk")),
				SettingsDialog.placeText(text_.get("dialog.main.menu.switchdosboxversion"))}).confirm()
					&& Boolean.TRUE.equals(new SwitchDosboxVersionDialog(shell_).withTarget(added.getId()).open())) {
				updateProfilesList(getSelectedProfileIds());
				displayProfileInformation(false);
			}
		} catch (SQLException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/** alpha 54: a DOSBox found without its configuration file writes it now (DOSBox SVN of the Mac package, the first time) */
	/**
	 * alpha 54 (TEST21): DOSBox SVN of the Mac package entered by a test version kept its configuration file in DBGL.app: moved to
	 * the data folder (copied when it is there, else DOSBox writes it anew)
	 */
	private void moveSvnMacConf(File svnDir) {
		File conf = FileLocationService.getInstance().svnMacConf();
		for (DosboxVersion v: dbversionsList_) {
			if (!svnDir.equals(v.getCanonicalPath()) || conf.equals(v.getConfigurationCanonicalFile()))
				continue;
			try {
				File old = v.getConfigurationCanonicalFile();
				conf.getParentFile().mkdirs();
				if (FilesUtils.isReadableFile(old) && !conf.exists())
					java.nio.file.Files.copy(old.toPath(), conf.toPath());
				v.setConfigurationFileLocation(conf.getPath());
				new DosboxVersionRepository().update(v);
				createMissingDosboxConf(v);
			} catch (IOException | SQLException e) {
				Mess_.on(shell_).exception(e).warning();
			}
		}
	}

	private void createMissingDosboxConf(DosboxVersion dbversion) {
		if ((dbversion != null) && SystemUtils.IS_OSX && (dbversion.getConfigurationCanonicalFile() != null))
			dbversion.getConfigurationCanonicalFile().getParentFile().mkdirs(); // alpha 54: the folder config of the data
		if ((dbversion == null) || FilesUtils.isExistingFile(dbversion.getConfigurationCanonicalFile()))
			return;
		try {
			ExecuteUtils.doCreateDosboxConf(dbversion);
		} catch (IOException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/**
	 * alpha 55 (W9-2): a template for Windows 95/98 booted from a hard disk image: with DOSBox-X if there is one (the default one,
	 * else the newest), the settings of the preset Windows 95/98 and an S3 card and a Sound Blaster 16, booting
	 */
	private void doAddWindows9xTemplate() {
		// alpha 56: there is one already (made here, in any language): open it, or make another one only if wanted
		Template existing = templatesList_.stream().filter(MainWindow::isWindows9xTemplate).findFirst().orElse(null);
		if (existing != null) {
			int answer = org.dbgl.gui.controls.Choice.ask(shell_, text_.get("dialog.main.menu.addwin9xtemplate"), text_.get("dialog.main.template.win9x.exists",
				new Object[] {existing.getTitle()}), SWT.ICON_QUESTION, text_.get("dialog.main.template.win9x.openexisting"), text_.get("dialog.main.template.win9x.addanother"),
				text_.get("button.cancel"));
			if (answer == 0) {
				templateTable_.setSelection(BaseRepository.indexOf(templatesList_, existing));
				doEditTemplate();
			}
			if (answer != 1)
				return;
		}
		DosboxVersion x = dbversionsList_.stream().filter(v -> StringUtils.defaultString(v.getFamily()).toLowerCase(java.util.Locale.ROOT).contains("dosbox-x"))
				.max(java.util.Comparator.comparing(DosboxVersion::isDefault).thenComparing(v -> StringUtils.defaultString(v.getVersion()))).orElse(null);
		DosboxVersion dbv = x != null ? x: requireDefaultDBVersion();
		if (dbv == null)
			return;
		try {
			dbv.resetAndLoadConfiguration();
			Template template = org.dbgl.model.factory.TemplateFactory.create(text_.get("dialog.main.template.win9x.title"), dbv);
			org.dbgl.util.Presets.Preset win9x = org.dbgl.util.Presets.BUILT_IN.stream().filter(p -> p.key().equals("dialog.preset.win9x")).findFirst().orElseThrow();
			org.dbgl.util.Presets.apply(template, win9x);
			org.dbgl.util.Presets.apply(template, new org.dbgl.util.Presets.Preset("win9xtemplate", true,
				List.of(new org.dbgl.util.Presets.Entry("dosbox", "machine", "svga_s3", "svga_s3trio64"), new org.dbgl.util.Presets.Entry("sblaster", "sbtype", "sb16"))));
			template.setBooter(true);
			template = new TemplateRepository().add(template);
			updateTemplateList(template);
			String done = text_.get("dialog.main.template.win9x.done", new Object[] {template.getTitle(), dbv.getTitle(), text_.get("dialog.template.tab.mounting"),
				text_.get("dialog.template.booter")});
			boolean staging = StringUtils.defaultString(dbv.getFamily()).toLowerCase(java.util.Locale.ROOT).contains("staging");
			Mess_.on(shell_).txt(x != null ? done: done + "\n\n" + text_.get("dialog.main.template.win9x.nox")
					+ (staging ? "\n\n" + text_.get("dialog.checkprofiles.win9xstaging", new Object[] {dbv.getTitle()}) + ".": "")).display();
		} catch (SQLException | IOException | RuntimeException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/** alpha 56: a template as "Create template for Windows 95/98" names it, in any of the languages */
	public static boolean isWindows9xTemplate(Template t) {
		String title = StringUtils.defaultString(t.getTitle());
		return title.startsWith("Windows 95/98") && title.contains("SB16");
	}

	private void doImportDefaultTemplates(boolean interactive) {
		if (!interactive || Mess_.on(shell_).key("dialog.importdefaulttemplates.confirm.start").confirm()) {
			if (requireDefaultDBVersion() == null)
				return;

			try {
				List<Template> importedTemplates = new ArrayList<>();
				String warnings = ImportExportTemplatesService.doImport(importedTemplates);
				if (StringUtils.isNotEmpty(warnings)) {
					Mess_.on(shell_).txt(warnings).warning();
				} else {
					if (interactive)
						Mess_.on(shell_).key("dialog.import.notice.importok").display();
				}
				if (!importedTemplates.isEmpty())
					updateTemplateList(importedTemplates.get(0));
			} catch (XPathExpressionException | SAXException e) {
				Mess_.on(shell_).key("dialog.importdefaulttemplates.error.defaultxmlinvalidformat", e.toString()).exception(e).fatal();
			} catch (Exception e) {
				Mess_.on(shell_).exception(e).txt(e.toString()).fatal();
			}
		}
	}

	public static void openSendToProfileDialog(String file) {
		Shell shell = new Shell();
		shell.setMinimized(true);
		shell.open();
		try {
			List<DosboxVersion> dbversionsList = new DosboxVersionRepository().listAll();
			if (BaseRepository.findDefault(dbversionsList) == null) {
				Mess_.on(shell).key("dialog.main.required.defaultdosboxversion").display();
			} else {
				if (FilesUtils.isGamePackArchiveFile(file))
					new ImportDialog(shell, dbversionsList, new File(file), null).open();
				else
					new EditSingleProfileDialog(shell, null, file, false).open();
			}
		} catch (SQLException e) {
			Mess_.on(shell).exception(e).warning();
		} finally {
			try {
				DatabaseService.getInstance().shutdown();
			} catch (SQLException e) {
				// nothing we can do
			}
		}
	}

	private List<Profile> getSelectedProfiles() {
		return Arrays.stream(profileTable_.getSelectionIndices()).mapToObj(x -> profilesList_.get(x)).toList();
	}

	private Set<Integer> getSelectedProfileIds() {
		return getSelectedProfiles().stream().map(Profile::getId).collect(Collectors.toSet());
	}

	private int[] getIndicesByIds(Set<Integer> profileIds) {
		return IntStream.range(0, profilesList_.size()).filter(x -> profileIds.contains(profilesList_.get(x).getId())).toArray();
	}

	private final SelectionAdapter addProfAdapter = new SelectionAdapter() {
		@Override
		public void widgetSelected(SelectionEvent event) {
			doAddProfile(null, null);
		}
	};
	private final SelectionAdapter editProfAdapter = new SelectionAdapter() {
		@Override
		public void widgetSelected(SelectionEvent event) {
			doEditProfile(false);
		}
	};
	private final SelectionAdapter removeProfAdapter = new SelectionAdapter() {
		@Override
		public void widgetSelected(SelectionEvent event) {
			doRemoveProfile();
		}
	};
	private final SelectionAdapter setupProfAdapter = new SelectionAdapter() {
		@Override
		public void widgetSelected(SelectionEvent event) {
			doRunProfile(ProfileRunMode.SETUP, false);
		}
	};
	private final SelectionAdapter runProfAdapter = new SelectionAdapter() {
		@Override
		public void widgetSelected(SelectionEvent event) {
			doRunProfile(ProfileRunMode.NORMAL, false);
		}
	};
}
