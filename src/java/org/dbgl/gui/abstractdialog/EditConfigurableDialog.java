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
package org.dbgl.gui.abstractdialog;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.exception.DrivelettersExhaustedException;
import org.dbgl.gui.controls.BaseDaControlConvertor;
import org.dbgl.gui.controls.Button_;
import org.dbgl.gui.controls.Chain;
import org.dbgl.gui.controls.GridCompactor;
import org.dbgl.gui.controls.Composite_;
import org.dbgl.gui.controls.Group_;
import org.dbgl.gui.controls.Label_;
import org.dbgl.gui.controls.List_;
import org.dbgl.gui.controls.Mess_;
import org.dbgl.gui.controls.Text_;
import org.dbgl.gui.dialog.EditMountDialog;
import org.dbgl.gui.dialog.EditNativeCommandDialog;
import org.dbgl.gui.interfaces.DaControlConvertor;
import org.dbgl.model.NativeCommand;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.model.conf.Autoexec;
import org.dbgl.model.conf.Configuration;
import org.dbgl.model.entity.GenerationAwareConfigurable;
import org.dbgl.model.entity.TemplateProfileBase;
import org.dbgl.model.helper.DriveLetterHelper;
import org.dbgl.model.repository.BaseRepository;
import org.dbgl.model.repository.DosboxVersionRepository;
import org.dbgl.service.SettingsService;
import org.dbgl.service.TextService;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.MouseAdapter;
import org.eclipse.swt.events.MouseEvent;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;
import org.eclipse.swt.widgets.TreeItem;


public abstract class EditConfigurableDialog<T> extends SizeControlledPagedDialog<T> {

	protected enum DosboxConfAction {
		SET, SWITCH, RELOAD, LOAD_TEMPLATE, RELOAD_TEMPLATE
	}

	public enum MountsValidationResult {
		OK, INVALID_OVERLAY_NO_BASEDRIVE, INVALID_OVERLAY_MIXED_ABSREL_PATHS, INVALID_OVERLAY_PATHS_EQUAL
	}

	protected final List<Chain> metaControls_ = new ArrayList<>();
	protected Chain nativeCommandControl_;

	protected List<DosboxVersion> dbversionsList_;
	protected int dbversionIndex_;
	protected Combo dbversionCombo_;
	protected Button setButton_, dosRadio_, booterRadio_;
	protected org.eclipse.swt.widgets.List mountingpointsList_;

	protected Button switchButton_;
	private Button ipx_;
	private Text ipxNet_;

	/** the settings of the DOSBox version without a field of their own, on the pages of their topic */
	protected final ExtraSettings extras_ = new ExtraSettings(this);
	protected org.eclipse.swt.widgets.List nativeCommandsList_;

	protected EditConfigurableDialog(Shell parent, String dialogName) {
		super(parent, dialogName);
	}

	@Override
	protected void onShellInit() {
		super.onShellInit();
		// taking down the many fields of the dialog takes a second or two, during which DBGL did not answer: now the window is
		// gone at once and DBGL goes on, the fields are taken down afterwards, a part at a time between other events (alpha 47)
		shell_.addListener(SWT.Close, e -> {
			if (!e.doit || closedAhead_)
				return;
			e.doit = false;
			closedAhead_ = true;
			shell_.setVisible(false);
			disposeInParts(shell_);
		});
	}

	/** the controls of a window disposed in parts of some 100 each, one part per pass of the event loop, then the window */
	private static void disposeInParts(Shell shell) {
		java.util.Deque<Control> parts = new java.util.ArrayDeque<>();
		collectParts(shell, parts);
		Display display = shell.getDisplay();
		Runnable[] next = new Runnable[1];
		next[0] = () -> {
			try {
				if (shell.isDisposed())
					return;
				Control part = parts.pollFirst();
				if (part == null) {
					shell.dispose();
					return;
				}
				if (!part.isDisposed())
					part.dispose();
				again(display, next[0]);
			} catch (RuntimeException ex) {
				ex.printStackTrace();
				if (!shell.isDisposed())
					shell.dispose();
			}
		};
		again(display, next[0]);
	}

	/**
	 * The next part: on Windows after 5 ms, as before. Elsewhere (GTK) queued behind what else waits for the window: there
	 * timers that follow each other at once keep everything queued with asyncExec waiting until the last part is gone - on a
	 * slow computer more than 10 seconds, which DBGL then took for a freeze (alpha 49).
	 */
	private static void again(Display display, Runnable next) {
		if (org.dbgl.util.SystemUtils.IS_WINDOWS)
			display.timerExec(5, next);
		else
			display.asyncExec(next);
	}

	private static int collectParts(Composite composite, java.util.Deque<Control> parts) {
		int total = 0;
		for (Control c: composite.getChildren()) {
			int n = (c instanceof Composite cc) ? count(cc): 1;
			if ((n > 100) && (c instanceof Composite cc))
				collectParts(cc, parts); // too big as one part: its children first, then itself
			parts.addLast(c);
			total += n;
		}
		return total;
	}

	private static int count(Composite composite) {
		int n = 1;
		for (Control c: composite.getChildren())
			n += (c instanceof Composite cc) ? count(cc): 1;
		return n;
	}

	protected abstract void doPerformDosboxConfAction(DosboxConfAction action, DosboxVersion newDosboxVersion);
	protected abstract String doOpenMixerDialog(String command);

	@Override
	protected boolean prepare() {
		try {
			// alpha 52: ScummVM is no DOSBox to switch a profile or template to (its own games keep it, see indexKeeping)
			dbversionsList_ = new DosboxVersionRepository().listAll().stream().filter(v -> !org.dbgl.util.Scummvm.is(v)).collect(java.util.stream.Collectors.toList());
			dbversionIndex_ = BaseRepository.indexOfDefault(dbversionsList_);
			return true;
		} catch (SQLException e) {
			Mess_.on(getParent()).exception(e).warning();
			return false;
		}
	}
	
	/** alpha 52: the index of the version of what is edited; ScummVM is added back for a game of ScummVM opened here */
	protected int indexKeeping(DosboxVersion v) {
		int i = BaseRepository.indexOf(dbversionsList_, v);
		if ((i < 0) && org.dbgl.util.Scummvm.is(v)) {
			dbversionsList_.add(v);
			i = dbversionsList_.size() - 1;
		}
		return i;
	}

	/**
	 * alpha 48: main pages below "Drives": the backups of saved games (only for one profile: they belong to its game) and the saved
	 * states of DOSBox-X
	 */
	protected void addSavePageGenerators(boolean savegames) {
		if (savegames)
			addPageGenerator("dialog.template.tab.savegames", this::createSavegamesPage);
		addPageGenerator("dialog.template.tab.savestates", this::createSavestatesPage);
	}

	protected void addCommonPageGenerators(TreeItem dosboxItem) {
		addPageGenerator(dosboxItem, "dialog.template.tab.startup", this::createDosboxStartupPage);
		addPageGenerator(dosboxItem, "dialog.template.tab.dosboxautoexec", this::createDosboxAutoexecPage);
		TreeItem renderTreeItem = addPageGenerator(dosboxItem, "dialog.template.tab.rendering", this::createRenderingPage);
		addPageGenerator(renderTreeItem, "dialog.template.tab.ttf", this::createTtfPage);
		TreeItem dosTreeItem = addPageGenerator(dosboxItem, "dialog.template.dos", this::createDosPage);
		addPageGenerator(dosTreeItem, "dialog.template.tab.configsys", this::createConfigSysPage);
		addPageGenerator(dosTreeItem, "dialog.template.tab.dosv", this::createDosVPage);
		addPageGenerator(dosboxItem, SettingPlacement.LOGGING, (c, p) -> createPage("dialog.template.tab.dosbox", SettingPlacement.LOGGING, p, 1));
		TreeItem machineTreeItem = addPageGenerator("dialog.template.tab.system", this::createSystemPage);
		addPageGenerator(machineTreeItem, "dialog.template.tab.cpu", this::createCpuPage);
		addPageGenerator(machineTreeItem, "dialog.template.tab.memory", this::createMemoryPage);
		TreeItem disksTreeItem = addPageGenerator(machineTreeItem, "dialog.template.tab.disks", this::createDisksPage);
		addPageGenerator(disksTreeItem, SettingPlacement.CONTROLLERS, (c, p) -> createPage("dialog.template.tab.disks", SettingPlacement.CONTROLLERS, p, 1));
		addPageGenerator(machineTreeItem, SettingPlacement.MAINBOARD, this::createMainboardPage);
		addPageGenerator(machineTreeItem, SettingPlacement.PC98, (c, p) -> createPage("dialog.template.tab.system", SettingPlacement.PC98, p, 1));
		TreeItem videoTreeItem = addPageGenerator("dialog.template.tab.video", this::createVideoPage);
		addPageGenerator(videoTreeItem, SettingPlacement.VESA, this::createVesaPage);
		addPageGenerator(videoTreeItem, "dialog.template.tab.cgacomposite", this::createCgaCompositePage);
		addPageGenerator(videoTreeItem, "dialog.template.tab.voodoo", this::createVoodooPage);
		TreeItem audioTreeItem = addPageGenerator("dialog.template.tab.audio", this::createAudioPage);
		TreeItem midiTreeItem = addPageGenerator(audioTreeItem, "dialog.template.tab.midi", this::createMidiPage);
		addPageGenerator(midiTreeItem, "dialog.template.tab.fluidsynth", this::createFluidsynthPage);
		addPageGenerator(midiTreeItem, "dialog.template.tab.mt32", this::createMt32Page);
		addPageGenerator(audioTreeItem, "dialog.template.tab.soundblaster", this::createSoundBlasterPage);
		addPageGenerator(audioTreeItem, "dialog.template.tab.soundblaster2", this::createSoundBlaster2Page);
		addPageGenerator(audioTreeItem, "dialog.template.tab.gravisultrasound", this::createGravisUltrasoundPage);
		addPageGenerator(audioTreeItem, SettingPlacement.WSS, (c, p) -> createPage("dialog.template.tab.audio", SettingPlacement.WSS, p, 1));
		addPageGenerator(audioTreeItem, "dialog.template.tab.pcspeaker", this::createPCSpeakerPage);
		addPageGenerator(audioTreeItem, "dialog.template.tab.tandy", this::createTandyAudioPage);
		addPageGenerator(audioTreeItem, "dialog.template.tab.ps1", this::createPS1AudioPage);
		addPageGenerator(audioTreeItem, "dialog.template.tab.parallelportdac", this::createLptDacPage);
		addPageGenerator(audioTreeItem, "dialog.template.tab.imfc", this::createImfcPage);
		addPageGenerator(audioTreeItem, "dialog.template.tab.innova", this::createInnovaPage);
		TreeItem peripheralsTreeItem = addPageGenerator("dialog.template.tab.peripherals", this::createPeripheralsPage);
		addPageGenerator(peripheralsTreeItem, "dialog.template.tab.keyboard", this::createKeyboardPage);
		addPageGenerator(peripheralsTreeItem, "dialog.template.tab.mouse", this::createMousePage);
		addPageGenerator(peripheralsTreeItem, "dialog.template.tab.joystick", this::createJoystickPage);
		addPageGenerator(peripheralsTreeItem, "dialog.template.tab.printer", this::createPrinterPage);
		TreeItem networkTreeItem = addPageGenerator("dialog.template.tab.network", this::createNetworkPage);
		addPageGenerator(networkTreeItem, "dialog.template.tab.ipx", this::createIpxPage);
		addPageGenerator(networkTreeItem, "dialog.template.tab.modem", this::createModemPage);
		addPageGenerator(networkTreeItem, "dialog.template.tab.ne2000", this::createNe2000Page);
	}

	/** the settings without a field of their own are offered when editing one profile or template at a time */
	protected boolean supportsMoreSettingsPage() {
		return true;
	}

	/** every page gets a place at its end for the settings without a field of their own that belong there */
	@Override
	protected void onPageCreated(String key, Composite page) {
		if (supportsMoreSettingsPage())
			extras_.addArea(key, page);
	}

	/** the search jumped to a page: open its collapsed groups that contain a match */
	@Override
	protected void onSearchJump(Composite page, String s) {
		extras_.onSearchJump(page, s);
	}

	/** the search looks through all pages, so all settings must exist */
	@Override
	protected void beforeSearch(TemplateProfileBase base) {
		if (supportsMoreSettingsPage())
			extras_.buildAll(currentConfigurable());
	}

	/** write the changed settings without a field of their own into the profile/template */
	protected void updateConfigurableByMoreSettings(TemplateProfileBase configurable) {
		extras_.writeTo(configurable);
	}

	@Override
	protected void updatePageTree(TemplateProfileBase configurable, boolean hideEmptyPages) {
		// alpha 58: what is shown by the DOSBox version alone (the keys of Daum) is brought in line first: it counts as content
		followedVersion_ = configurable.getDosboxVersion();
		visibilityFollowers_.forEach(Runnable::run);
		String cacheKey = hideEmptyPages ? pageTreeCacheKey(configurable): null;
		PageTreeCache.Info known = cacheKey != null ? PageTreeCache.get(cacheKey): null;
		if (known != null) {
			// the same DOSBox version was shown before: no need to create all pages to find out which ones have content
			if (supportsMoreSettingsPage())
				extras_.useKnown(configurable.getDosboxVersion(), known.extrasByPage());
			showPages(configurable, known.shownPages());
			return;
		}
		if (hideEmptyPages && supportsMoreSettingsPage()) {
			// the settings themselves are only created when their page is shown; until then, mark the pages that will have some
			extras_.compute(configurable);
			extras_.markPagesWithContent();
		}
		super.updatePageTree(configurable, hideEmptyPages);
		if (cacheKey != null)
			PageTreeCache.put(cacheKey, new PageTreeCache.Info(shownPageKeys(), supportsMoreSettingsPage() ? extras_.byPage(): Map.of()));
	}

	private String pageTreeCacheKey(TemplateProfileBase configurable) {
		return pageTreeCacheKey(getClass(), configurable.getDosboxVersion(), supportsMoreSettingsPage());
	}

	/** alpha 55: also from outside, to tell whether the pages of a dialog for a DOSBox version are known already */
	static String pageTreeCacheKey(Class<?> dialog, DosboxVersion dbversion, boolean moreSettings) {
		if (dbversion == null)
			return null;
		String conf = dbversion.getConfigurationStringCached();
		return dialog.getName() + '|' + dbversion.getId() + '|' + dbversion.getConfigurationCanonicalFile() + '|' + conf.length() + '|' + conf.hashCode() + '|'
				+ SettingsService.getInstance().getBooleanValue("gui", "hideunsupportedsettings") + '|' + moreSettings;
	}

	/** alpha 55: the pages of this kind of dialog are known for that DOSBox version (it opens at once) */
	public static boolean pagesKnown(Class<? extends EditConfigurableDialog<?>> dialog, DosboxVersion dbversion) {
		String key = pageTreeCacheKey(dialog, dbversion, true);
		return (key == null) || PageTreeCache.contains(key);
	}

	/**
	 * alpha 55: the first time the dialog opens after an update (or for a DOSBox version not shown yet), it builds all its pages
	 * once to find out which have content; that takes a few seconds. This does it beforehand: the dialog built without being
	 * shown, its pages a few at a time while DBGL has nothing else to do, the result kept (PageTreeCache); then it goes again.
	 *
	 * @param done called when finished (also when there was nothing to do or it failed)
	 */
	public void prepareHidden(Runnable done) {
		try {
			if (!createHidden()) {
				done.run();
				return;
			}
		} catch (RuntimeException e) {
			e.printStackTrace(); // only a preparation: the dialog then builds its pages when it opens, as before
			if ((shell_ != null) && !shell_.isDisposed())
				shell_.dispose();
			done.run();
			return;
		}
		Runnable finish = () -> {
			if (!shell_.isDisposed() && !closedAhead_) {
				closedAhead_ = true;
				disposeInParts(shell_);
			}
			done.run();
		};
		if (stepwise_)
			afterPages_.add(finish);
		else
			finish.run();
	}

	/** a progress bar while the controls are filled (that takes a moment with all pages), or null */
	protected org.dbgl.gui.controls.UiProgress uiProgress_;
	private static final int CONTROLS_PER_STEP = 100;

	/** how many steps updateControlsByConfigurable makes on uiProgress_ */
	protected int controlsUpdateSteps() {
		return 3 * ((metaControls_.size() + CONTROLS_PER_STEP - 1) / CONTROLS_PER_STEP) + 2;
	}

	private void forEachControl(java.util.function.Consumer<Chain> action) {
		int i = 0;
		for (Chain c: metaControls_) {
			action.accept(c);
			if ((++i % CONTROLS_PER_STEP == 0) && (uiProgress_ != null))
				uiProgress_.step();
		}
		if ((i % CONTROLS_PER_STEP != 0) && (uiProgress_ != null))
			uiProgress_.step();
	}

	/** notes on pages that depend on the DOSBox version (e.g. which MIDI ROMs it finds): set anew when it changes */
	private final List<java.util.function.Consumer<TemplateProfileBase>> versionNotes_ = new ArrayList<>();

	/** a note below the controls of a page, set for the selected DOSBox version (hidden when it says nothing) */
	/** alpha 48: a field for a short value: as wide as needed, not over the whole width */
	private static void shorter(Text text, int width) {
		if (text.getLayoutData() instanceof GridData data) {
			data.widthHint = width;
			data.horizontalAlignment = SWT.BEGINNING;
			data.grabExcessHorizontalSpace = false;
		}
	}

	private void versionNote(Composite parent, int span, TemplateProfileBase configurable, java.util.function.Function<TemplateProfileBase, String> text) {
		org.eclipse.swt.widgets.Label note = new org.eclipse.swt.widgets.Label(parent, SWT.WRAP);
		GridData gd = new GridData(SWT.FILL, span == 1 ? SWT.CENTER: SWT.BEGINNING, true, false, span, 1); // alpha 48: next to its field: in the middle
		gd.widthHint = 400;
		note.setLayoutData(gd);
		java.util.function.Consumer<TemplateProfileBase> update = c -> {
			if (note.isDisposed())
				return;
			String t;
			try {
				t = c == null || c.getDosboxVersion() == null ? null: text.apply(c);
			} catch (RuntimeException e) {
				t = null; // a note only: never in the way of editing the profile
			}
			note.setText(StringUtils.defaultString(t));
			boolean show = StringUtils.isNotEmpty(t);
			if (note.getVisible() != show || gd.exclude == show) {
				note.setVisible(show);
				gd.exclude = !show;
				parent.layout(true);
			}
		};
		update.accept(configurable);
		versionNotes_.add(update);
	}

	protected void updateControlsByConfigurable(TemplateProfileBase configurable) {
		versionNotes_.forEach(n -> n.accept(configurable));
		showUnknownLines(configurable);
		Configuration combinedConf = configurable.getCombinedConfiguration();
		Autoexec combinedAuto = combinedConf.getAutoexec();

		// enable or disable controls, and leave pages without supported settings out of the tree
		// pages without any setting of the selected DOSBox version are always left out, hiding single settings is up to the user
		boolean hideEmptyPages = true;
		extras_.discardOutdated(configurable);
		forEachControl(x -> x.enableOrDisableControl(configurable));
		updatePageTree(configurable, hideEmptyPages);
		relayoutVisiblePage();
		if (uiProgress_ != null)
			uiProgress_.step();
		// set combo values
		forEachControl(x -> x.setComboValues(configurable));

		if (mountingpointsList_.isEnabled() && !Arrays.equals(mountingpointsList_.getItems(), configurable.getMountStringsForUI()))
			mountingpointsList_.setItems(configurable.getMountStringsForUI());
		dosRadio_.setSelection(combinedAuto.isDos());
		booterRadio_.setSelection(combinedAuto.isBooter());

		// set control values
		forEachControl(x -> x.setControlByConfigurable(configurable, combinedConf));
		nativeCommandControl_.setControlByConfigurable(configurable, combinedConf);
		if (uiProgress_ != null)
			uiProgress_.step();
		extras_.setValues(configurable); // the settings of the pages shown so far

		setButton_.setEnabled(false);
		switchButton_.setEnabled(false);

		ipxNet_.setEnabled(ipx_.getSelection());
	}

	/**
	 * A DOSBox version was selected, but neither 'Set' nor 'Keep all' was clicked: do what 'Set' does, so the profile keeps
	 * its own changes and takes everything else from the configuration of the selected DOSBox version.
	 */
	protected void applyPendingDosboxVersion() {
		if ((setButton_ != null) && !setButton_.isDisposed() && setButton_.isEnabled() && (dbversionCombo_.getSelectionIndex() != -1)) // its page maybe never built
			doPerformDosboxConfAction(DosboxConfAction.SWITCH, dbversionsList_.get(dbversionCombo_.getSelectionIndex()));
	}

	/**
	 * When the dialog opens: if this DOSBox version was shown before, the tree is right at once. Otherwise all pages must be
	 * created to find out which ones have content, which takes a moment; the dialog shows up first with all pages, and leaves
	 * out the empty ones right after.
	 */
	protected void updatePageTree(TemplateProfileBase configurable) {
		String cacheKey = pageTreeCacheKey(configurable);
		if ((cacheKey != null) && !PageTreeCache.contains(cacheKey)) {
			buildPagesStepwise();
			return;
		}
		updatePageTree(configurable, true);
	}

	/**
	 * the pages one by one, DBGL answering in between (alpha 48: all at once froze it for about two seconds the first time a
	 * DOSBox version was shown); then the empty ones are left out
	 */
	private static final long SLICE_NANOS = 60_000_000L;
	/** alpha 54: the bar is shown only when the pages take longer than this (no flicker when it is quick) */
	private static final long PROGRESS_AFTER_NANOS = 300_000_000L;
	/** alpha 55: prepared beforehand (see prepareHidden): shorter slices, longer pauses, and waiting while another window is open */
	private static final long HIDDEN_SLICE_NANOS = 20_000_000L;
	private static final int HIDDEN_PAUSE_MILLIS = 40;
	private static final int HIDDEN_WAIT_MILLIS = 1000;
	private long stepwiseStart_;
	private int pagesTotal_;
	private Composite pagesProgress_;
	private org.eclipse.swt.widgets.Label pagesLabel_;
	private org.eclipse.swt.widgets.ProgressBar pagesBar_;

	/**
	 * alpha 54: while the pages are built the first time (for this DOSBox version, after an update): a small bar next to the
	 * buttons that says why the window still changes
	 */
	private void showPagesProgress() {
		if ((pagesProgress_ == null) || pagesProgress_.isDisposed() || (System.nanoTime() - stepwiseStart_ < PROGRESS_AFTER_NANOS))
			return;
		if (!pagesProgress_.getVisible()) {
			DosboxVersion db = currentConfigurable().getDosboxVersion();
			pagesLabel_.setText(TextService.getInstance().get("dialog.template.preparingpages", new Object[] {db == null ? "DOSBox": db.getTitle()}));
			pagesLabel_.setToolTipText(TextService.getInstance().get("dialog.template.preparingpages.tooltip"));
			pagesBar_.setMaximum(pagesTotal_);
			pagesProgress_.setVisible(true);
			((GridData)pagesProgress_.getLayoutData()).exclude = false;
			okCancelButtons_.getParent().layout(true, true);
		}
		pagesBar_.setSelection(Math.max(0, pagesTotal_ - pagesToCompute()));
	}

	private void hidePagesProgress() {
		if ((pagesProgress_ == null) || pagesProgress_.isDisposed() || !pagesProgress_.getVisible())
			return;
		pagesProgress_.setVisible(false);
		((GridData)pagesProgress_.getLayoutData()).exclude = true;
		okCancelButtons_.getParent().layout(true, true);
	}

	private void buildPagesStepwise() {
		if (!stepwise_) {
			stepwiseStart_ = System.nanoTime();
			pagesTotal_ = Math.max(1, pagesToCompute());
		}
		stepwise_ = true;
		display_.timerExec(hidden_ ? HIDDEN_PAUSE_MILLIS: 10, () -> { // a pause in between: what the user does, and painting, come first
			if (shell_.isDisposed() || closedAhead_) { // closed meanwhile: its controls go away in parts
				stepwise_ = false;
				afterPages_.clear();
				return;
			}
			if (hidden_) {
				// alpha 55: prepared beforehand (see prepareHidden): only while no other window of DBGL is open, and done when that
				// dialog was opened meanwhile and found it out itself
				String key = pageTreeCacheKey(currentConfigurable());
				if ((key == null) || PageTreeCache.contains(key)) {
					stepwise_ = false;
					List<Runnable> after = new ArrayList<>(afterPages_);
					afterPages_.clear();
					after.forEach(Runnable::run);
					return;
				}
				Shell active = display_.getActiveShell();
				if ((active != null) && (active != getParent())) {
					display_.timerExec(HIDDEN_WAIT_MILLIS, this::buildPagesStepwise);
					return;
				}
			} else
				showPagesProgress();
			// alpha 54: as many pages as fit into a short time slice (one page per 20 ms took a few seconds until the empty pages
			// went away); then a pause again, so that what the user does and painting still come in between
			long until = System.nanoTime() + (hidden_ ? HIDDEN_SLICE_NANOS: SLICE_NANOS);
			boolean more;
			do
				more = computeNextPage(currentConfigurable());
			while (more && (System.nanoTime() < until));
			if (more) {
				buildPagesStepwise();
				return;
			}
			stepwise_ = false;
			hidePagesProgress();
			updatePageTree(currentConfigurable(), true);
			List<Runnable> after = new ArrayList<>(afterPages_);
			afterPages_.clear();
			after.forEach(Runnable::run);
		});
	}

	/**
	 * OK and Cancel, and next to them the switch to show also the settings the selected DOSBox version does not have (alpha
	 * 48: they are hidden by default now, the same as the setting in the settings dialog)
	 */
	@Override
	protected void createOkCancelButtons(org.eclipse.swt.events.SelectionListener listener) {
		super.createOkCancelButtons(listener);
		GridLayout layout = (GridLayout)okCancelButtons_.getLayout();
		layout.numColumns++;
		Button showAll = new Button(okCancelButtons_, SWT.CHECK);
		showAll.setText(TextService.getInstance().get("dialog.template.showallsettings"));
		showAll.setToolTipText(TextService.getInstance().get("dialog.template.showallsettings.tooltip"));
		GridData data = new GridData(SWT.BEGINNING, SWT.CENTER, false, false);
		data.horizontalIndent = 16;
		showAll.setLayoutData(data);
		// alpha 54: the bar for the first building of the pages, hidden until needed
		layout.numColumns++;
		pagesProgress_ = new Composite(okCancelButtons_, SWT.NONE);
		GridLayout pl = new GridLayout(2, false);
		pl.marginHeight = 0;
		pagesProgress_.setLayout(pl);
		GridData pd = new GridData(SWT.BEGINNING, SWT.CENTER, false, false);
		pd.horizontalIndent = 16;
		pd.exclude = true;
		pagesProgress_.setLayoutData(pd);
		pagesProgress_.setVisible(false);
		pagesLabel_ = new org.eclipse.swt.widgets.Label(pagesProgress_, SWT.NONE);
		pagesBar_ = new org.eclipse.swt.widgets.ProgressBar(pagesProgress_, SWT.SMOOTH);
		GridData bd = new GridData(SWT.BEGINNING, SWT.CENTER, false, false);
		bd.widthHint = 120;
		pagesBar_.setLayoutData(bd);
		showAll.setSelection(!SettingsService.getInstance().getBooleanValue("gui", "hideunsupportedsettings"));
		showAll.addListener(SWT.Selection, e -> {
			SettingsService.getInstance().setBooleanValue("gui", "hideunsupportedsettings", !showAll.getSelection());
			Runnable refresh = () -> {
				if (closedAhead_ || shell_.isDisposed())
					return;
				TemplateProfileBase configurable = currentConfigurable();
				forEachControl(x -> x.enableOrDisableControl(configurable));
				updatePageTree(configurable, true);
				relayoutVisiblePage();
			};
			if (stepwise_)
				afterPages_.add(refresh);
			else
				refresh.run();
		});
	}

	/** the pages are being built one by one (see above) */
	private boolean stepwise_;
	/** what needs all pages, done when they are built */
	private final List<Runnable> afterPages_ = new ArrayList<>();

	@Override
	protected void onPageShown(Composite page) {
		String key = extras_.keyOfPage(page);
		if ((key != null) && !extras_.isBuilt(key, currentConfigurable().getDosboxVersion())) {
			Runnable build = () -> {
				if (!closedAhead_ && !page.isDisposed() && !extras_.isBuilt(key, currentConfigurable().getDosboxVersion())) {
					extras_.build(currentConfigurable(), key);
					relayoutVisiblePage();
				}
			};
			// all other pages must exist first, which can't be done while this page is being created; while they are built one
			// by one, after them (alpha 48: else all at once, the dialog frozen)
			display_.asyncExec(() -> {
				if (stepwise_)
					afterPages_.add(build);
				else
					build.run();
			});
		}
		visibilityFollowers_.forEach(Runnable::run);
		org.dbgl.gui.controls.DarkTheme.apply(page); // pages and groups built later
		// alpha 48: the arrangement of a page is worked out again only when something on it was shown or hidden since (or the mode
		// changed): switching back to a page is immediate
		boolean hide = SettingsService.getInstance().getBooleanValue("gui", "hideunsupportedsettings");
		if (GridCompactor.signature(page, hide).equals(page.getData(LAYOUT_SIGNATURE)))
			return;
		GridCompactor.compact(page);
		GridCompactor.dropLeadingIndent(page);
		GridCompactor.alignColumns(page, hide);
		page.setData(LAYOUT_SIGNATURE, GridCompactor.signature(page, hide));
	}

	private static final String LAYOUT_SIGNATURE = "dbgl.layoutsignature";

	/** alpha 48: controls shown only together with a setting (e.g. headings above it), brought in line before compacting */
	private final List<Runnable> visibilityFollowers_ = new ArrayList<>();
	/** alpha 58: the DOSBox version the followers go by (the one chosen in the dialog) */
	private DosboxVersion followedVersion_;

	/** alpha 48: the profile whose saved games the page "Savegames" backs up (editing one profile), else null */
	protected org.dbgl.model.aggregate.Profile savegamesProfile() {
		return null;
	}

	protected Composite createSavegamesPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.savegames", parent, 1);
		org.dbgl.gui.controls.SavegamesPanel.create(composite, savegamesProfile());
		return composite;
	}

	/** alpha 48: the folder of the saved states (DOSBox-X) of the profile being edited, null for templates and new profiles */
	protected java.io.File savestatesDir() {
		return null;
	}

	/** all pages built and their values taken into the configurable (with a bar): what a preset would change can be told then */
	private void buildAllPagesFor(TemplateProfileBase configurable) {
		var text = TextService.getInstance();
		boolean extras = supportsMoreSettingsPage();
		try (org.dbgl.gui.controls.UiProgress progress = new org.dbgl.gui.controls.UiProgress(shell_, text.get("dialog.profile.working"),
				pagesToCompute() + (extras ? pageCount(): 0) + 1)) {
			computeAllPages(configurable, progress);
			if (extras) {
				progress.left(extras_.pagesToBuild(configurable) + 1);
				extras_.buildAll(configurable, progress::step);
			}
			updateConfigurableByControls(configurable);
			progress.step();
		}
	}

	/**
	 * alpha 55: a preset chosen with the button "Presets": what it changes is shown first (so far the values were set at once
	 * and only the preview at OK told them); set only when confirmed
	 */
	protected void previewAndApplyPreset(org.dbgl.util.Presets.Preset preset) {
		TemplateProfileBase configurable = currentConfigurable();
		var text = TextService.getInstance();
		buildAllPagesFor(configurable);
		java.util.List<String[]> changes = org.dbgl.util.Presets.preview(configurable, preset);
		if (changes.isEmpty()) {
			Mess_.on(shell_).key("dialog.template.presets.same").display();
			return;
		}
		java.util.List<String> lines = new java.util.ArrayList<>();
		for (String[] c: changes) {
			if (!c[1].isEmpty())
				lines.add("- " + c[0] + " = " + c[1]);
			lines.add("+ " + c[0] + " = " + c[2]);
		}
		if (org.dbgl.gui.controls.ChangePreview.confirm(shell_, text.get("dialog.template.presets.confirm", new Object[] {PresetsMenu.nameOf(preset)}), lines,
			"dbgl-preset-preview")) {
			applyPreset(preset);
			changesConfirmed();
		}
	}

	/**
	 * alpha 55: the user was shown what a preset changes and confirmed it; the values are set. A dialog that shows the changes
	 * again before saving can leave that out when nothing else was changed afterwards (asked for: not asked twice).
	 */
	protected void changesConfirmed() {
		// nothing to remember here
	}

	/**
	 * Settings the DOSBox-X guide recommends for booting Windows 95/98 from a disk image: 64 MB memory, Pentium MMX, the
	 * normal (most compatible) CPU core and no EMS of the built-in DOS. Only values the DOSBox version supports are set.
	 */
	protected void applyWindows9xSettings() {
		// alpha 55: not at once - first told which values change, and that it can be taken back
		org.dbgl.util.Presets.Preset preset = org.dbgl.util.Presets.BUILT_IN.get(0);
		TemplateProfileBase configurable = currentConfigurable();
		var text = TextService.getInstance();
		// the pages not built yet are built first (all settings count): with a bar, it can take a moment
		// (the further settings of each page count as much as the page itself: with DOSBox-X they are most of the work)
		// how many pages have further settings is known only when the pages are there: as many as pages for a start
		buildAllPagesFor(configurable);
		java.util.List<String[]> changes = org.dbgl.util.Presets.preview(configurable, preset);
		if (changes.isEmpty()) {
			Mess_.on(shell_).key("dialog.profile.win9xsettings.same").display();
			return;
		}
		String lines = changes.stream().map(c -> text.get("dialog.profile.win9xsettings.change", new Object[] {c[0], c[1].isEmpty() ? "-": c[1], c[2]})).collect(
			java.util.stream.Collectors.joining("\n"));
		if (Mess_.on(shell_).key("dialog.profile.win9xsettings.confirm", new Object[] {lines}).confirm()) {
			applyPreset(preset);
			changesConfirmed();
		}
	}

	/** set the values of a preset, as far as the DOSBox version has the settings and accepts the values */
	protected void applyPreset(org.dbgl.util.Presets.Preset preset) {
		TemplateProfileBase configurable = currentConfigurable();
		boolean extras = supportsMoreSettingsPage();
		int applied;
		// alpha 55: with a progress bar all the way - building the pages not built yet, and putting the values into all fields
		// (the first time that takes seconds with the many settings of DOSBox Staging and DOSBox-X)
		try (org.dbgl.gui.controls.UiProgress progress = new org.dbgl.gui.controls.UiProgress(shell_, TextService.getInstance().get("dialog.profile.working"),
				pagesToCompute() + (extras ? pageCount(): 0) + 2 + controlsUpdateSteps())) {
			computeAllPages(configurable, progress);
			if (extras) {
				progress.left(extras_.pagesToBuild(configurable) + 2 + controlsUpdateSteps());
				extras_.buildAll(configurable, progress::step); // a preset may set settings without a field of their own, on pages not shown yet
			}
			updateConfigurableByControls(configurable);
			progress.step();
			applied = org.dbgl.util.Presets.apply(configurable, preset);
			progress.step();
			uiProgress_ = progress;
			updateControlsByConfigurable(configurable);
		} finally {
			uiProgress_ = null;
		}
		if (applied == 0)
			Mess_.on(shell_).key("dialog.template.presets.nothing").display();
	}

	/** save the values of this profile/template that differ from the DOSBox defaults as an own preset */
	private void saveAsPreset() {
		TemplateProfileBase configurable = currentConfigurable();
		computeAllPages(configurable);
		updateConfigurableByControls(configurable);
		Configuration own = configurable.getConfiguration();
		Configuration dosboxConf = configurable.getDosboxVersion().getConfiguration();
		Map<String, Map<String, String>> values = new LinkedHashMap<>();
		for (String section: own.getSectionNames()) {
			if (section.equalsIgnoreCase("autoexec"))
				continue;
			for (String item: own.getItemNames(section)) {
				String value = own.getValue(section, item);
				if (StringUtils.isBlank(value) || ExtraSettings.DBGL_MANAGED_SETTINGS.contains(section.toLowerCase() + '/' + item.toLowerCase())
						|| org.apache.commons.lang3.Strings.CS.equals(StringUtils.strip(value), StringUtils.strip(dosboxConf.getValue(section, item))))
					continue;
				values.computeIfAbsent(section.toLowerCase(), k -> new LinkedHashMap<>()).put(item, value);
			}
		}
		if (values.isEmpty()) {
			Mess_.on(shell_).key("dialog.template.presets.nochanges").display();
			return;
		}
		var text = TextService.getInstance();
		String name = new org.dbgl.gui.dialog.TextInputDialog(shell_, text.get("dialog.template.presets.save"), text.get("dialog.template.presets.name",
			new Object[] {values.values().stream().mapToInt(Map::size).sum()}), "").open();
		if (name == null)
			return;
		try {
			org.dbgl.util.Presets.save(name, values);
		} catch (java.io.IOException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/** list the settings that differ from the defaults of the DOSBox version, as they are in the dialog right now */
	protected void showDifferences() {
		TemplateProfileBase configurable = currentConfigurable();
		computeAllPages(configurable);
		updateConfigurableByControls(configurable);
		// as a list, ticked ones set back to the defaults here in the dialog (saved with OK, alpha 48)
		new org.dbgl.gui.dialog.DeviationsDialog(shell_, configurable.getDosboxVersion().getTitle(), Deviations.of(configurable), chosen -> {
			if (Deviations.reset(configurable, chosen) == 0)
				return null;
			updateControlsByConfigurable(configurable);
			updateConfigurableByControls(configurable);
			return Deviations.of(configurable);
		}).open();
	}

	/** the profile or template being edited */
	protected abstract TemplateProfileBase currentConfigurable();

	/** false where there is no single profile or template to start, i.e. when editing several profiles at once */
	protected boolean canTryRun() {
		return true;
	}

	/**
	 * Next to the shader field: look into the shader folders again (a shader pack copied there while DBGL runs), and start the
	 * game once with the shader chosen, the only real preview, since only DOSBox can draw its shaders.
	 */
	private void createShaderButtons(Composite grid, org.eclipse.swt.widgets.Combo shaderCombo) {
		// a row of their own below the shader field, so the columns of the other fields stay as they are
		new org.eclipse.swt.widgets.Label(grid, SWT.NONE);
		Composite parent = new Composite(grid, SWT.NONE);
		parent.setLayoutData(new GridData(SWT.BEGINNING, SWT.CENTER, false, false, 5, 1));
		GridLayout row = new GridLayout(3, false);
		row.marginWidth = row.marginHeight = 0;
		parent.setLayout(row);
		Button_.on(parent).imageText(org.dbgl.service.ImageService.IMG_REFRESH, "dialog.template.glshader.refresh").tooltip("dialog.template.glshader.refresh.tooltip").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				org.dbgl.util.DosboxVersionDetector.clearShaderCaches();
				TemplateProfileBase configurable = currentConfigurable();
				if (configurable == null)
					return;
				String current = shaderCombo.getText();
				int before = shaderCombo.getItemCount();
				shaderCombo.setItems(configurable.glshaderValues());
				shaderCombo.setText(current);
				int added = shaderCombo.getItemCount() - before;
				Mess_.on(shell_).key("dialog.template.glshader.refreshed", new Object[] {shaderCombo.getItemCount(), Math.max(0, added)}).display();
			}
		}).ctrl();
		Button tryRun = Button_.on(parent).imageText(org.dbgl.service.ImageService.IMG_RUN, "dialog.template.glshader.tryrun").tooltip("dialog.template.glshader.tryrun.tooltip").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				TemplateProfileBase configurable = currentConfigurable();
				if (configurable == null)
					return;
				try {
					computeAllPages(configurable);
					updateConfigurableByControls(configurable);
					org.dbgl.util.ExecuteUtils.doTryRun(configurable, shell_.getDisplay());
				} catch (Exception e) {
					Mess_.on(shell_).exception(e).warning();
				}
			}
		}).ctrl();
		tryRun.setEnabled(canTryRun());
		// alpha 52: roughly what the shader does, on a built-in test picture (DBGL draws it, so only an approximation)
		Button preview = Button_.on(parent).imageText(org.dbgl.service.ImageService.IMG_ZOOM, "dialog.template.glshader.preview").tooltip("dialog.template.glshader.preview.tooltip").listen(
			new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent event) {
					org.dbgl.gui.dialog.ShaderPreviewDialog.open(shell_, shaderCombo.getText());
				}
			}).ctrl();

		// alpha 52: below, what the chosen shader does to the picture (own shader files have no description)
		new org.eclipse.swt.widgets.Label(grid, SWT.NONE);
		org.eclipse.swt.widgets.Label info = new org.eclipse.swt.widgets.Label(grid, SWT.WRAP);
		GridData infoData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 5, 1);
		infoData.widthHint = 480;
		info.setLayoutData(infoData);
		Runnable describe = () -> {
			String key = org.dbgl.util.ShaderInfo.keyOf(shaderCombo.getText());
			String text = key == null ? "": text_.get(key);
			boolean previewable = org.dbgl.util.ShaderPreview.kindOf(shaderCombo.getText()) != null;
			if (preview.getEnabled() != previewable)
				preview.setEnabled(previewable);
			if (!text.equals(info.getText())) {
				info.setText(text);
				grid.layout(new org.eclipse.swt.widgets.Control[] {info});
			}
		};
		shaderCombo.addModifyListener(e -> describe.run());
		shaderCombo.addListener(SWT.Selection, e -> describe.run());
		describe.run();
	}

	protected void updateConfigurableByControls(TemplateProfileBase configurable) {
		Configuration combinedConf = configurable.getCombinedConfiguration();
		metaControls_.forEach(x -> x.updateConfigurableByControl(configurable, combinedConf));
		nativeCommandControl_.updateConfigurableByControl(configurable, combinedConf);
		updateConfigurableByMoreSettings(configurable);

		configurable.setBooter(booterRadio_.getSelection());
	}

	/** the [autoexec] as DBGL writes it for a profile or template */
	protected static String autoexecText(TemplateProfileBase configurable) {
		return configurable.getConfiguration().getAutoexec().toString(false, configurable.getNettoMountingPoints());
	}

	/**
	 * Alpha 47: whether nothing done in this dialog changes what DBGL writes into [autoexec], so the [autoexec] of the file can
	 * stay as it is written. True only if the profile is still as it was when the dialog opened as far as [autoexec] goes (no
	 * mount added, no other DOSBox version), no field for [autoexec] was changed, and the changed fields for settings do not
	 * change [autoexec] either: the fields not changed, written into the profile read again from its file, give the same
	 * [autoexec] as all fields written into the profile now.
	 *
	 * @param now the profile, all fields written into it
	 * @param atOpen its [autoexec] when the dialog opened (as read from the file)
	 * @param dosboxAtOpen the id of its DOSBox version then
	 * @param before the [autoexec] of now before the fields were written into it
	 */
	protected boolean autoexecUnchanged(org.dbgl.model.aggregate.Profile now, String atOpen, int dosboxAtOpen, String before) {
		try {
			if ((atOpen == null) || (now.getDosboxVersion() == null) || (now.getDosboxVersion().getId() != dosboxAtOpen) || !atOpen.equals(before))
				return false;
			org.dbgl.model.aggregate.Profile copy = org.dbgl.model.factory.ProfileFactory.create(now);
			copy.resetAndLoadConfiguration(); // the file as it is
			if (!autoexecText(copy).equals(atOpen))
				return false;
			Configuration combinedConf = copy.getCombinedConfiguration();
			for (Chain c: metaControls_)
				if (!c.hasChangedValue())
					c.updateConfigurableByControl(copy, combinedConf);
				else if (c.writesAutoexec())
					return false;
			if ((nativeCommandControl_ != null) && nativeCommandControl_.hasChangedValue())
				return false;
			return autoexecText(copy).equals(autoexecText(now));
		} catch (java.io.IOException | RuntimeException e) {
			e.printStackTrace();
			return false;
		}
	}

	/** a field for a setting that only some DOSBox versions have (mostly DOSBox-X, ECE and Daum) */
	protected record AdditionalField(String labelKey, char kind, String section, String sectionNew, String item, String itemNew, String... values) {
	}

	protected static AdditionalField field(String labelKey, char kind, String section, String sectionNew, String item, String itemNew, String... values) {
		return new AdditionalField(labelKey, kind, section, sectionNew, item, itemNew, values);
	}

	/**
	 * A group 'Additional options' at the end of a page, two settings per row: 'b' a switch, 't' a text field, 'c' a combo
	 * box (that also takes other values). The tooltips are the help texts of the DOSBox version itself.
	 */
	protected void addAdditionalOptions(Composite composite, int span, TemplateProfileBase configurable, AdditionalField... fields) {
		addAdditionalOptions(composite, span, configurable, false, fields);
	}

	/** alpha 48: oneColumn: all below each other (else two in a row) */
	protected void addAdditionalOptions(Composite composite, int span, TemplateProfileBase configurable, boolean oneColumn, AdditionalField... fields) {
		GridData gd = new GridData(SWT.FILL, SWT.BEGINNING, true, false, span, 1);
		gd.verticalIndent = 20;
		Group group = Group_.on(composite).layoutData(gd).layout(new GridLayout(oneColumn ? 2: 5, false)).key("dialog.template.additionaloptions").build();
		for (int i = 0; i < fields.length; i++) {
			AdditionalField f = fields[i];
			Chain.Builder builder = Chain.on(group).lbl(l -> l.key(f.labelKey()));
			if (f.kind() == 'b')
				builder.but(b -> b);
			else if (f.kind() == 't')
				builder.txt(t -> t);
			else if (f.kind() == 'o')
				builder.cmb(c -> c.editable().items(documentedValues(configurable, f)));
			else
				builder.cmb(c -> c.editable().items(f.values()));
			builder.section(f.section(), f.sectionNew()).item(f.item(), f.itemNew()).dosboxHelp().build(metaControls_).init(configurable);
			if (!oneColumn && (i % 2 == 0) && (i < fields.length - 1))
				Label_.on(group).grabHorSpace().build();
		}
	}

	/** the values the DOSBox version documents for a setting, for 'o' fields (empty: free text) */
	private static String[] documentedValues(TemplateProfileBase configurable, AdditionalField f) {
		if ((configurable == null) || (configurable.getDosboxVersion() == null))
			return new String[0];
		org.dbgl.model.conf.ConfValueOptions docs = configurable.getDosboxVersion().getConfValueOptions();
		org.dbgl.model.conf.ConfValueOptions.Options o = f.sectionNew() != null ? docs.get(f.sectionNew(), f.itemNew() != null ? f.itemNew(): f.item()): null;
		if (o == null)
			o = docs.get(f.section(), f.item());
		return o == null ? new String[0]: o.getValues().toArray(new String[0]);
	}

	protected Composite createMainboardPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.system", SettingPlacement.MAINBOARD, parent, 1);
		// alpha 48: two in a row, the PCI bus clock below the PCI bus
		addAdditionalOptions(composite, 1, configurable,
			field("dialog.template.x.enablepcibus", 'b', "dosbox", null, "enable pci bus", null),
			field("dialog.template.x.isabusclock", 'c', "dosbox", null, "isa bus clock", null, "std8.3", "std8", "std6", "std4.77", "oc10", "oc12", "oc15", "oc16"),
			field("dialog.template.x.pcibusclock", 'c', "dosbox", null, "pci bus clock", null, "std33.3", "std30", "std25"));
		return composite;
	}

	protected Composite createVesaPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.video", SettingPlacement.VESA, parent, 1);
		addAdditionalOptions(composite, 1, configurable,
			field("dialog.template.x.vesamodelistcap", 't', "video", null, "vesa modelist cap", null),
			field("dialog.template.x.vesamodelistwidth", 't', "video", null, "vesa modelist width limit", null),
			field("dialog.template.x.vesamodelistheight", 't', "video", null, "vesa modelist height limit", null),
			field("dialog.template.x.vesahd", 'b', "video", null, "allow high definition vesa modes", null),
			field("dialog.template.x.vesalowres", 'b', "dosbox", "video", "allow low resolution vesa modes", "allow low resolution vesa modes"),
			field("dialog.template.x.vesa32", 'b', "dosbox", "video", "allow 32bpp vesa modes", "allow 32bpp vesa modes"),
			field("dialog.template.x.vesa24", 'b', "dosbox", "video", "allow 24bpp vesa modes", "allow 24bpp vesa modes"),
			field("dialog.template.x.vesa16", 'b', "dosbox", "video", "allow 16bpp vesa modes", "allow 16bpp vesa modes"),
			field("dialog.template.x.vesa15", 'b', "dosbox", "video", "allow 15bpp vesa modes", "allow 15bpp vesa modes"),
			field("dialog.template.x.vesa8", 'b', "dosbox", "video", "allow 8bpp vesa modes", "allow 8bpp vesa modes"),
			field("dialog.template.x.vesavbe12", 'c', "dosbox", "video", "vesa vbe 1.2 modes are 32bpp", "vesa vbe 1.2 modes are 32bpp", "auto", "true", "false"),
			field("dialog.template.x.videovbememsize", 'o', "video", null, "vbememsize", null),
			field("dialog.template.x.videoallowunusualvesamodes", 'b', "video", null, "allow unusual vesa modes", null),
			field("dialog.template.x.videoallowttyvesamodes", 'b', "dosbox", "video", "allow tty vesa modes", "allow tty vesa modes"),
			field("dialog.template.x.videoallow4bppvesamodes", 'b', "dosbox", "video", "allow 4bpp vesa modes", "allow 4bpp vesa modes"),
			field("dialog.template.x.videovesasetdisplayvsync", 'o', "video", null, "vesa set display vsync", null));
		// alpha 48: the maximum width (the second field) half as long, the page was wider than the window
		org.eclipse.swt.widgets.Control[] kids = composite.getChildren();
		if (kids.length > 0 && kids[kids.length - 1] instanceof Composite group) {
			java.util.List<Text> texts = java.util.Arrays.stream(group.getChildren()).filter(Text.class::isInstance).map(Text.class::cast).toList();
			if (texts.size() > 1)
				shorter(texts.get(1), 100);
		}
		return composite;
	}

	protected Composite createDosboxPage(TemplateProfileBase configurable, Composite parent, String capturesText, String configFileText) {
		Composite composite = createPage("dialog.template.tab.dosbox", parent, 1);

		Group associationGroup = Group_.on(composite).layoutData(new GridData(SWT.FILL, SWT.CENTER, true, false)).layout(new GridLayout(5, false)).key("dialog.template.association").build();
		dbversionCombo_ = Chain.on(associationGroup).lbl(l -> l.key("dialog.template.dosboxversion")).cmb(
			c -> c.wide().items(dbversionsList_.stream().map(DosboxVersion::getTitle).toArray(String[]::new)).select(dbversionIndex_).visibleItemCount(20)).combo();
		// 'Set' keeps only the own changes, everything else comes from the configuration of the new DOSBox version (SWITCH);
		// 'Keep all' also keeps the values that came from the defaults of the previous DOSBox version (SET)
		setButton_ = Button_.on(associationGroup).text().key("dialog.template.set").tooltip("dialog.template.set.tooltip").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doPerformDosboxConfAction(DosboxConfAction.SWITCH, dbversionsList_.get(dbversionCombo_.getSelectionIndex()));
			}
		}).enable(false).ctrl();
		switchButton_ = Button_.on(associationGroup).text().key("dialog.template.switch").tooltip("dialog.template.switch.tooltip").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doPerformDosboxConfAction(DosboxConfAction.SET, dbversionsList_.get(dbversionCombo_.getSelectionIndex()));
			}
		}).enable(false).ctrl();
		Button_.on(associationGroup).text().key("dialog.template.reloadsettings").tooltip("dialog.template.reloadsettings.tooltip").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doPerformDosboxConfAction(DosboxConfAction.RELOAD, dbversionsList_.get(dbversionCombo_.getSelectionIndex()));
			}
		}).ctrl();
		dbversionCombo_.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				setButton_.setEnabled(true);
				switchButton_.setEnabled(true);
			}
		});
		Composite toolsRow = new Composite(associationGroup, SWT.NONE);
		GridLayout toolsLayout = new GridLayout(2, false);
		toolsLayout.marginWidth = toolsLayout.marginHeight = 0;
		toolsRow.setLayout(toolsLayout);
		toolsRow.setLayoutData(new GridData(SWT.END, SWT.CENTER, true, false, 5, 1));
		Button presetsButton = Button_.on(toolsRow).text().key("dialog.template.presets").tooltip("dialog.template.presets.tooltip").ctrl();
		presetsButton.addListener(SWT.Selection, e -> PresetsMenu.show(shell_, presetsButton, this::previewAndApplyPreset, this::saveAsPreset));
		Button_.on(toolsRow).text().key("dialog.template.showdifferences").tooltip("dialog.template.showdifferences.tooltip").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				showDifferences();
			}
		}).ctrl();

		Group miscGroup = Group_.on(composite).layoutData(new GridData(SWT.FILL, SWT.FILL, true, true)).layout(new GridLayout(3, false)).key("dialog.template.miscellaneous").build();
		Chain activeInactive = Chain.on(miscGroup).lbl(l -> l).lbl(l -> l.key("dialog.template.active")).lbl(l -> l.key("dialog.template.inactive")).build();
		Chain priority = Chain.on(miscGroup).lbl(l -> l.key("dialog.template.priority")).cmb(c -> c.tooltip("dialog.template.priority.tooltip")
			.items("profile", configurable.priorityActiveSectionItem()).dynItem(GenerationAwareConfigurable::priorityActiveSectionItem)).cmb(c -> c.tooltip("dialog.template.priority.tooltip")
			.items("profile", configurable.priorityInactiveSectionItem()).dynItem(GenerationAwareConfigurable::priorityInactiveSectionItem)).section("sdl").item("priority")
			.convert(configurable.getPriorityConvertor()).customInputConvertor(TemplateProfileBase::detectPriorityConvertor).customOutputConvertor(TemplateProfileBase::getPriorityConvertor)
			.build(metaControls_).init(configurable);
		// alpha 48: 'active' and 'inactive' only above the priority, not without it (a DOSBox version without priority)
		Runnable headings = () -> activeInactive.getLabels().forEach(l -> {
			if (!l.isDisposed() && !priority.getCombo().isDisposed())
				l.setVisible(priority.getCombo().getVisible());
		});
		visibilityFollowers_.add(headings);
		headings.run();
		Chain.on(miscGroup).lbl(l -> l.key("dialog.template.waitonerror")).but(b -> b.horSpan(2).tooltip("dialog.template.waitonerror.tooltip")).section("sdl").item("waitonerror").build(metaControls_).init(configurable);
		Chain.on(miscGroup).lbl(l -> l.key("dialog.template.exitafterwards")).but(b -> b.horSpan(2).tooltip("dialog.template.exitafterwards.tooltip")).autoexec(Autoexec::getExit, Autoexec::setExit).build(metaControls_).init(configurable);
		Chain.on(miscGroup).lbl(l -> l.key("dialog.template.languagefile")).cmb(c -> c.editable().horSpan(2).tooltip("dialog.template.languagefile.tooltip").items("profile", "languages")).section("dosbox").item("language").build(
			metaControls_).init(configurable);
		Chain.on(miscGroup).lbl(l -> l.key("dialog.template.customconf")).txt(t -> t.horSpan(2).tooltip("dialog.template.customconf.tooltip").multi()).customSection(TemplateProfileBase::getCustomSection,
				TemplateProfileBase::setCustomSection).build(metaControls_).init(configurable);
		Chain.on(miscGroup).lbl(l -> l.key("dialog.template.captures")).txt(t -> t.horSpan(2).tooltip("dialog.template.captures.tooltip").val(capturesText).nonEditable()).build();
		Chain.on(miscGroup).lbl(l -> l.key("dialog.template.configfile")).txt(t -> t.horSpan(2).tooltip("dialog.template.configfile.tooltip").val(configFileText).nonEditable()).build();

		GridData gd = new GridData(SWT.FILL, SWT.BEGINNING, true, false);
		gd.verticalIndent = 20;
		Group expDosbox = Group_.on(composite).layoutData(gd).layout(new GridLayout(5, false)).key("dialog.template.tab.experimentaloptions").build();
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.startbanner")).but(b -> b.tooltip("dialog.template.startbanner.tooltip")).section("dosbox").item("startbanner").build(metaControls_).init(configurable);
		Label_.on(expDosbox).grabHorSpace().build();
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.bannercolortheme")).cmb(c -> c.tooltip("dialog.template.bannercolortheme.tooltip").items("profile", "bannercolortheme_x20240301"))
			.section("dosbox").item("bannercolortheme").build(metaControls_).init(configurable);
		
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.showbasic")).but(b -> b.tooltip("dialog.template.showbasic.tooltip")).section("sdl").item("showbasic").build(metaControls_).init(configurable);
		Label_.on(expDosbox).grabHorSpace().build();
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.startupverbosity")).cmb(c -> c.tooltip("dialog.template.startupverbosity.tooltip").items("profile", "startupverbosity_staging0810"))
			.section("dosbox").item("startup_verbosity").build(metaControls_).init(configurable);

		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.showdetails")).but(b -> b.tooltip("dialog.template.showdetails.tooltip")).section("sdl").item("showdetails").build(metaControls_).init(configurable);
		Label_.on(expDosbox).grabHorSpace().build();
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.titlebar")).txt(t -> t.tooltip("dialog.template.titlebar.tooltip")).section("sdl", "sdl").item("titlebar", "window_titlebar").build(metaControls_).init(configurable);
		
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.fastbioslogo")).but(b -> b.tooltip("dialog.template.fastbioslogo.tooltip")).section("dosbox").item("fastbioslogo").build(metaControls_).init(configurable);
		Label_.on(expDosbox).grabHorSpace().build();
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.addtitlebar")).txt(t -> t.tooltip("dialog.template.addtitlebar.tooltip")).section("dosbox").item("title").build(metaControls_).init(configurable);
		
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.logotext")).txt(t -> t.tooltip("dialog.template.logotext.tooltip")).section("dosbox").item("logo text").build(metaControls_).init(configurable);
		Label_.on(expDosbox).grabHorSpace().build();
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.logo")).txt(t -> t.tooltip("dialog.template.logo.tooltip")).section("dosbox").item("logo").build(metaControls_).init(configurable);
		
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.showmenu")).but(b -> b.tooltip("dialog.template.showmenu.tooltip")).section("sdl").item("showmenu").build(metaControls_).init(configurable);
		Label_.on(expDosbox).grabHorSpace().build();
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.quitwarning")).cmb(c -> c.tooltip("dialog.template.quitwarning.tooltip").items("profile", "quitwarning_x20240301"))
			.section("dosbox").item("quit warning").build(metaControls_).init(configurable);
	
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.showadvancedoptions")).but(b -> b.tooltip("dialog.template.showadvancedoptions.tooltip")).section("dosbox").item("show advanced options").build(metaControls_).init(configurable);
		Label_.on(expDosbox).grabHorSpace().build();
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.configurationtooltheme")).cmb(c -> c.tooltip("dialog.template.configurationtooltheme.tooltip").items("profile", "configurationtooltheme_x20241001").editable())
			.section("dosbox").item("configuration tool theme").build(metaControls_).init(configurable);
		
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.configshortcuts")).but(b -> b.tooltip("dialog.template.configshortcuts.tooltip")).section("dosbox", "dos").item("shell_config_shortcuts", "shell configuration as commands").build(metaControls_).init(configurable);
		Label_.on(expDosbox).grabHorSpace().build();
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.resolveconfigpath")).cmb(c -> c.tooltip("dialog.template.resolveconfigpath.tooltip").items("profile", "resolveconfigpath_x20240301"))
			.section("dosbox").item("resolve config path").build(metaControls_).init(configurable);
	
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.startcmd")).but(b -> b.tooltip("dialog.template.startcmd.tooltip")).section("dos").item("startcmd").build(metaControls_).init(configurable);
		Label_.on(expDosbox).grabHorSpace().build();
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.hostkey")).cmb(c -> c.tooltip("dialog.template.hostkey.tooltip").items("profile", "hostkey_x20240301"))
			.section("dosbox").item("hostkey").build(metaControls_).init(configurable);

		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.startquiet")).but(b -> b.tooltip("dialog.template.startquiet.tooltip")).section("dos").item("startquiet").build(metaControls_).init(configurable);
		Label_.on(expDosbox).grabHorSpace().build();
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.workingdiroption")).cmb(c -> c.tooltip("dialog.template.workingdiroption.tooltip").items("profile", "workingdiroption_x20240301"))
			.section("dosbox").item("working directory option").build(metaControls_).init(configurable);
		
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.startwait")).but(b -> b.tooltip("dialog.template.startwait.tooltip")).section("dos").item("startwait").build(metaControls_).init(configurable);
		Label_.on(expDosbox).grabHorSpace().build();
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.workingdirdefault")).txt(t -> t.tooltip("dialog.template.workingdirdefault.tooltip")).section("dosbox").item("working directory default").build(metaControls_).init(configurable);
		
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.startnopause")).but(b -> b.tooltip("dialog.template.startnopause.tooltip")).section("dos").item("startnopause").build(metaControls_).init(configurable);
		Label_.on(expDosbox).grabHorSpace().build();
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.autoexecsections")).cmb(c -> c.tooltip("dialog.template.autoexecsections.tooltip").items("profile", "autoexecsections_staging0810"))
			.section("dosbox").item("autoexec_section").build(metaControls_).init(configurable);
		
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.starttranspath")).but(b -> b.tooltip("dialog.template.starttranspath.tooltip")).section("dos").item("starttranspath").build(metaControls_).init(configurable);
		Label_.on(expDosbox).grabHorSpace().build();
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.imgcaptureformat")).cmb(c -> c.tooltip("dialog.template.imgcaptureformat.tooltip").items("profile", "imgcaptureformat_staging0810").editable()).section("capture").item("default_image_capture_formats")
			.build(metaControls_).init(configurable);
		
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.writeprotect")).but(b -> b.tooltip("dialog.template.writeprotect.tooltip")).section("dosbox").item("allow_write_protected_files").build(metaControls_).init(configurable);
		Label_.on(expDosbox).grabHorSpace().build();
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.logfile")).txt(t -> t.tooltip("dialog.template.logfile.tooltip")).section("log").item("logfile").build(metaControls_).init(configurable);

		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.pausewheninactive")).but(b -> b.tooltip("dialog.template.pausewheninactive.tooltip")).section("sdl").item("pause_when_inactive")
			.build(metaControls_).init(configurable);
		Label_.on(expDosbox).grabHorSpace().build();
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.debuggerrun")).cmb(c -> c.tooltip("dialog.template.debuggerrun.tooltip").items("profile", "debuggerrun_x20240301"))
			.section("log").item("debuggerrun").build(metaControls_).init(configurable);
		
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.synctime")).but(b -> b.tooltip("dialog.template.synctime.tooltip")).section("dosbox").item("synchronize time").build(metaControls_).init(configurable);
		Label_.on(expDosbox).grabHorSpace().build(); // alpha 48: the settings on saved states have a page of their own
		Label_.on(expDosbox).build();
		Label_.on(expDosbox).build();

		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.clipboardspeed")).spn(s -> s.min(0).tooltip("dialog.template.clipboardspeed.tooltip")).section("sdl").item("clip_paste_speed")
			.build(metaControls_).init(configurable);
		Label_.on(expDosbox).grabHorSpace().build();
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.clipboardbutton")).cmb(c -> c.tooltip("dialog.template.clipboardbutton.tooltip").items("profile", "clipboardbutton_x20240301")).section("sdl").item("clip_mouse_button")
			.build(metaControls_).init(configurable);
		
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.clipboardmod")).cmb(c -> c.tooltip("dialog.template.clipboardmod.tooltip").items("profile", "clipboardmod_x20240301")).section("sdl").item("clip_key_modifier")
			.build(metaControls_).init(configurable);
		Label_.on(expDosbox).grabHorSpace().build();
		Chain.on(expDosbox).lbl(l -> l.key("dialog.template.clipboardbios")).cmb(c -> c.tooltip("dialog.template.clipboardbios.tooltip").items("profile", "clipboardbios_x20240301")).section("sdl").item("clip_paste_bios")
			.build(metaControls_).init(configurable);
		
		return composite;
	}

	protected Composite createRenderingPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.dosbox", "dialog.template.tab.rendering", parent, 6);
		org.eclipse.swt.widgets.Combo outputCombo = Chain.on(composite).lbl(l -> l.key("dialog.template.output")).cmb(c -> c.tooltip("dialog.template.output.tooltip").items("profile", configurable.outputSectionItem()).dynItem(GenerationAwareConfigurable::outputSectionItem))
			.section("sdl").item("output").build(metaControls_).init(configurable).getCombo();
		Label_.on(composite).horSpan(2).grabHorSpace().build();
		Chain.on(composite).lbl(l -> l.key("dialog.template.fullscreen")).but(b -> b.tooltip("dialog.template.fullscreen.tooltip")).section("sdl").item("fullscreen").build(
			metaControls_).init(configurable);
		
		org.eclipse.swt.widgets.Combo windowCombo = Chain.on(composite).lbl(l -> l.key("dialog.template.windowresolution")).cmb(c -> c.editable().tooltip("dialog.template.windowresolution.tooltip").items("profile", configurable.windowresSectionItem()).dynItem(GenerationAwareConfigurable::windowresSectionItem))
			.section("sdl").item("windowresolution", "window_size").newItemLabel("dialog.template.windowsize").build(metaControls_).init(configurable).getCombo();
		Label_.on(composite).horSpan(2).grabHorSpace().build();
		Chain.on(composite).lbl(l -> l.key("dialog.template.fullscreenresolution")).cmb(
			c -> c.tooltip("dialog.template.fullscreenresolution.tooltip").items("profile", configurable.fullscreenmodeSectionItem()).dynItem(GenerationAwareConfigurable::fullscreenmodeSectionItem)).section("sdl").item("fullresolution", "fullscreen_mode").newItemLabel("dialog.template.fullscreenmode").build(metaControls_).init(configurable);
			
		Chain.on(composite).lbl(l -> l.key("dialog.template.scaler")).cmb(c -> c.tooltip("dialog.template.scaler.tooltip").items("profile", configurable.scalerSectionItem()).dynItem(GenerationAwareConfigurable::scalerSectionItem).visibleItemCount(15)).lbl(
			l -> l.key("dialog.template.scalerforced")).but(b -> b.tooltip("dialog.template.scalerforced.tooltip")).section("render").item("scaler").convert(new BaseDaControlConvertor() {
				@Override
				public String toConfValue(String existingValue, String[] values) {
					String joinedValues = values[0];
					if ((values.length >= 2) && Boolean.parseBoolean(values[1]))
						joinedValues += " forced";
					if (StringUtils.isBlank(existingValue))
						return joinedValues;

					String[] exVals = toControlValues(existingValue);
					if (exVals.length != values.length) {
						System.err.println("configuration values mismatch: [" + existingValue + "] vs. [" + joinedValues + "]");
						return existingValue;
					}

					joinedValues = StringUtils.isBlank(values[0]) ? exVals[0]: values[0];
					if (Boolean.parseBoolean(values[1]))
						joinedValues += " forced";
					return joinedValues;
				}

				@Override
				public String toConfValueForDisplay(String[] values) {
					String result = toConfValue(null, values);
					switch (result) {
						case StringUtils.EMPTY:
							return "... <not forced>";
						case " forced":
							return "... forced";
						default:
							return result;
					}
				}

				@Override
				public String[] toControlValues(String value) {
					if (value == null)
						return new String[0];
					String[] results = new String[2];
					if (value.endsWith("forced")) {
						results[0] = value.substring(0, Math.max(value.length() - 7, 0));
						results[1] = String.valueOf(true);
					} else {
						results[0] = value;
						results[1] = String.valueOf(false);
					}
					return results;
				}
			}).build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.doublebuffering")).but(b -> b.tooltip("dialog.template.doublebuffering.tooltip")).section("sdl").item("fulldouble").build(
				metaControls_).init(configurable);

		org.eclipse.swt.widgets.Combo aspectCombo = Chain.on(composite).lbl(l -> l.key("dialog.template.aspectcorrection")).cmb(c -> c.tooltip("dialog.template.aspectcorrection.tooltip").items("profile", configurable.aspectSectionItem()).dynItem(GenerationAwareConfigurable::aspectSectionItem))
			.section("render").item("aspect").build(metaControls_).init(configurable).getCombo();
		// alpha 48: output and window size as long as the aspect correction below them
		sameWidth(aspectCombo, outputCombo, windowCombo);
		Label_.on(composite).horSpan(2).grabHorSpace().build();
		Chain.on(composite).lbl(l -> l.key("dialog.template.frameskip")).cmb(
				c -> c.tooltip("dialog.template.frameskip.tooltip").items("profile", "frameskip").visibleItemCount(15)).section("render").item("frameskip").build(metaControls_).init(configurable);
		
		GridData gd = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 6, 1);
		gd.verticalIndent = 20;
		Group expRendering = Group_.on(composite).layoutData(gd).layout(new GridLayout(6, false)).key("dialog.template.tab.experimentaloptions").build();
		org.dbgl.util.DosboxVersionDetector.clearShaderCaches(); // shaders copied into the folders since the last dialog show up
		// alpha 48: the button "..." below the second column (the values at the right), not at the far right
		Chain shaderChain = Chain.on(expRendering).lbl(l -> l.key("dialog.template.glshader")).cmb(c -> c.horSpan(3).tooltip("dialog.template.glshader.tooltip").editable().wide().items(configurable.glshaderValues()).dynItems(GenerationAwareConfigurable::glshaderValues))
			.but(b -> b.browse(true, Button_.BrowseType.FILE, Button_.CanonicalType.GLSHADER, false)).section("render").item("glshader", "shader").newItemLabel("dialog.template.shader").build(metaControls_).init(configurable);
		Label_.on(expRendering).build();
		createShaderButtons(expRendering, shaderChain.getCombo());
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.pixelshader")).txt(t -> t.horSpan(3).tooltip("dialog.template.pixelshader.tooltip"))
			.but(b -> b.browse(true, Button_.BrowseType.FILE, Button_.CanonicalType.GLSHADER, false)).section("render").item("pixelshader").build(metaControls_).init(configurable);
		Label_.on(expRendering).build();
		
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.texturerenderer")).cmb(c -> c.tooltip("dialog.template.texturerenderer.tooltip").items("profile", "texturerenderer_staging0810"))
			.section("sdl").item("texture_renderer").build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.maximize")).but(b -> b.tooltip("dialog.template.maximize.tooltip"))
			.section("sdl").item("maximize").build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
	
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.videodriver")).txt(t -> t.tooltip("dialog.template.videodriver.tooltip"))
			.section("sdl").item("videodriver").build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.dpiaware")).cmb(c -> c.tooltip("dialog.template.dpiaware.tooltip").items("profile", "dpiaware_x20240301"))
			.section("dosbox").item("dpi aware").build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
		
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.windowpositionx")).cmb(c -> c.editable().tooltip("dialog.template.windowpositionx.tooltip").items("profile", "windowposition_x20240301"))
			.section("sdl").item("windowposition").build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.windowposition")).cmb(c -> c.editable().tooltip("dialog.template.windowposition.tooltip").items("profile", "windowposition_staging0810"))
			.section("sdl").item("window_position").build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
	
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.aspectratio")).cmb(c -> c.editable().tooltip("dialog.template.aspectratio.tooltip").items("profile", "aspectratio_x20240301"))
			.section("render").item("aspect_ratio").build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.overscan")).spn(s -> s.min(0).max(10).tooltip("dialog.template.overscan.tooltip"))
			.section("sdl").item("overscan").build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
		
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.integerscaling")).cmb(c -> c.tooltip("dialog.template.integerscaling.tooltip").items("profile", "integerscaling_staging0810"))
			.section("render").item("integer_scaling").build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.autofit")).but(b -> b.tooltip("dialog.template.autofit.tooltip")).section("render").item("autofit")
			.build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
		
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.viewport")).txt(t -> t.tooltip("dialog.template.viewport.tooltip"))
			.section("render").item("viewport").build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.windowdecorations")).but(b -> b.tooltip("dialog.template.windowdecorations.tooltip")).section("sdl").item("window_decorations")
			.build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
		
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.vsyncmode")).cmb(c -> c.tooltip("dialog.template.vsyncmode.tooltip").items("profile", configurable.vsyncmodeSectionItem()).dynItem(GenerationAwareConfigurable::vsyncmodeSectionItem))
			.section("sdl", "vsync").item("vsync", "vsyncmode").build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.vsyncrate")).spn(s -> s.min(30).max(120).tooltip("dialog.template.vsyncrate.tooltip"))
			.section("vsync").item("vsyncrate").build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
	
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.vsyncskip")).spn(s -> s.min(0).max(15000).tooltip("dialog.template.vsyncskip.tooltip")).section("sdl").item("vsync_skip")
			.build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.hostrefreshrate")).cmb(c -> c.editable().tooltip("dialog.template.hostrefreshrate.tooltip").items("profile", "hostrefreshrate_staging0810"))
			.section("sdl").item("host_rate").build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
	
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.framepresentationmode")).cmb(c -> c.tooltip("dialog.template.framepresentationmode.tooltip").items("profile", configurable.presentationmodeSectionItem()).dynItem(GenerationAwareConfigurable::presentationmodeSectionItem))
			.section("sdl").item("presentation_mode").build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.transparency")).spn(s -> s.min(0).max(90).tooltip("dialog.template.transparency.tooltip")).section("sdl").item("transparency", "window_transparency")
			.build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
	
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.displayno")).spn(s -> s.min(0).max(10).tooltip("dialog.template.displayno.tooltip"))
			.section("sdl").item("display").build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.doublescan")).but(b -> b.tooltip("dialog.template.doublescan.tooltip")).section("render").item("doublescan")
			.build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();

		Chain.on(expRendering).lbl(l -> l.key("dialog.template.screensaver")).cmb(c -> c.tooltip("dialog.template.screensaver.tooltip").items("profile", "screensaver_staging0810"))
			.section("sdl").item("screensaver").build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.euro")).txt(t -> t.tooltip("dialog.template.euro.tooltip"))
			.section("render").item("euro").build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();

		Chain.on(expRendering).lbl(l -> l.key("dialog.template.char9")).but(b -> b.tooltip("dialog.template.char9.tooltip")).section("render").item("char9")
			.build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.crtcolorprofile")).cmb(c -> c.tooltip("dialog.template.crtcolorprofile.tooltip").items("profile", "crtcolorprofile_staging0830"))
			.section("render").item("crt_color_profile").build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();

		Chain.on(expRendering).lbl(l -> l.key("dialog.template.deinterlacing")).cmb(c -> c.tooltip("dialog.template.deinterlacing.tooltip").items("profile", "deinterlacing_staging0830"))
			.section("render").item("deinterlacing").build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();
		Chain.on(expRendering).lbl(l -> l.key("dialog.template.dedithering")).cmb(c -> c.editable().tooltip("dialog.template.dedithering.tooltip").items("profile", "dedithering_staging0830"))
			.section("render").item("dedithering").build(metaControls_).init(configurable);
		Label_.on(expRendering).grabHorSpace().build();

		Chain.on(expRendering).lbl(l -> l.key("dialog.template.imageadjustments")).but(b -> b.tooltip("dialog.template.imageadjustments.tooltip")).section("render").item("image_adjustments")
			.build(metaControls_).init(configurable);

		addImageAdjustments(configurable, composite);

		addAdditionalOptions(composite, 6, configurable,
			field("dialog.template.x.renderxbrzslice", 'o', "render", null, "xbrz slice", null),
			field("dialog.template.x.renderxbrzmaxscalefactor", 'o', "render", null, "xbrz max scale factor", null));
		return composite;
	}
	
	/** alpha 48: the drop-downs (or fields) as wide as the first of them is by itself */
	protected static void sameWidth(org.eclipse.swt.widgets.Control model, org.eclipse.swt.widgets.Control... others) {
		if (model == null)
			return;
		int w = model.computeSize(SWT.DEFAULT, SWT.DEFAULT).x;
		for (org.eclipse.swt.widgets.Control c: java.util.stream.Stream.concat(java.util.stream.Stream.of(model), java.util.Arrays.stream(others)).toList()) {
			if (c == null)
				continue;
			GridData old = c.getLayoutData() instanceof GridData g ? g: new GridData();
			GridData d = new GridData(SWT.BEGINNING, old.verticalAlignment, false, false, old.horizontalSpan, old.verticalSpan);
			d.widthHint = (c instanceof Text t) ? Math.max(20, w - t.computeTrim(0, 0, 0, 0).width): w; // the hint of a text is without its border
			d.horizontalIndent = old.horizontalIndent;
			d.verticalIndent = old.verticalIndent;
			d.exclude = old.exclude;
			c.setLayoutData(d);
		}
	}

	/** DOSBox Staging 0.83 [render] image adjustments; alpha 48: a group on the page Display, no page of their own any more */
	private void addImageAdjustments(TemplateProfileBase configurable, Composite composite) {
		GridData data = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 6, 1);
		data.verticalIndent = 10;
		Group expImg = Group_.on(composite).layoutData(data).layout(new GridLayout(5, false)).key("dialog.template.tab.imageadjustments").build();
		Chain.on(expImg).lbl(l -> l.key("dialog.template.brightness")).spn(s -> s.min(0).max(100).tooltip("dialog.template.brightness.tooltip"))
			.section("render").item("brightness").build(metaControls_).init(configurable);
		Label_.on(expImg).grabHorSpace().build();
		Chain.on(expImg).lbl(l -> l.key("dialog.template.contrast")).spn(s -> s.min(0).max(100).tooltip("dialog.template.contrast.tooltip"))
			.section("render").item("contrast").build(metaControls_).init(configurable);

		Chain.on(expImg).lbl(l -> l.key("dialog.template.gamma")).spn(s -> s.min(-50).max(50).tooltip("dialog.template.gamma.tooltip"))
			.section("render").item("gamma").build(metaControls_).init(configurable);
		Label_.on(expImg).grabHorSpace().build();
		Chain.on(expImg).lbl(l -> l.key("dialog.template.saturation")).spn(s -> s.min(-50).max(50).tooltip("dialog.template.saturation.tooltip"))
			.section("render").item("saturation").build(metaControls_).init(configurable);

		Chain.on(expImg).lbl(l -> l.key("dialog.template.digitalcontrast")).spn(s -> s.min(-50).max(50).tooltip("dialog.template.digitalcontrast.tooltip"))
			.section("render").item("digital_contrast").build(metaControls_).init(configurable);
		Label_.on(expImg).grabHorSpace().build();
		Chain.on(expImg).lbl(l -> l.key("dialog.template.blacklevel")).cmb(c -> c.editable().tooltip("dialog.template.blacklevel.tooltip").items("profile", "blacklevel_staging0830"))
			.section("render").item("black_level").build(metaControls_).init(configurable);

		Chain.on(expImg).lbl(l -> l.key("dialog.template.colortemperature")).cmb(c -> c.editable().tooltip("dialog.template.colortemperature.tooltip").items("profile", "colortemperature_staging0830"))
			.section("render").item("color_temperature").build(metaControls_).init(configurable);
		Label_.on(expImg).grabHorSpace().build();
		Chain.on(expImg).lbl(l -> l.key("dialog.template.colortemperatureluma")).spn(s -> s.min(0).max(100).tooltip("dialog.template.colortemperatureluma.tooltip"))
			.section("render").item("color_temperature_luma_preserve").build(metaControls_).init(configurable);

		Chain.on(expImg).lbl(l -> l.key("dialog.template.redgain")).spn(s -> s.min(0).max(200).tooltip("dialog.template.redgain.tooltip"))
			.section("render").item("red_gain").build(metaControls_).init(configurable);
		Label_.on(expImg).grabHorSpace().build();
		Chain.on(expImg).lbl(l -> l.key("dialog.template.greengain")).spn(s -> s.min(0).max(200).tooltip("dialog.template.greengain.tooltip"))
			.section("render").item("green_gain").build(metaControls_).init(configurable);

		Chain.on(expImg).lbl(l -> l.key("dialog.template.bluegain")).spn(s -> s.min(0).max(200).tooltip("dialog.template.bluegain.tooltip"))
			.section("render").item("blue_gain").build(metaControls_).init(configurable);
		Label_.on(expImg).grabHorSpace().build();
		Chain.on(expImg).lbl(l -> l.key("dialog.template.colorspace")).cmb(c -> c.tooltip("dialog.template.colorspace.tooltip").items("profile", "colorspace_staging0830"))
			.section("render").item("color_space").build(metaControls_).init(configurable);

	}

	protected Composite createTtfPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.rendering", "dialog.template.tab.ttf", parent, 1);
		Group expTtf = Group_.on(composite).layoutData(new GridData(SWT.FILL, SWT.BEGINNING, true, false)).layout(new GridLayout(5, false)).key("dialog.template.tab.experimentaloptions").build();
		
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.bold")).but(b -> b.tooltip("dialog.template.ttf.bold.tooltip"))
			.section("ttf").item("bold").build(metaControls_).init(configurable);
		Label_.on(expTtf).grabHorSpace().build();
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.font")).txt(t -> t.tooltip("dialog.template.ttf.font.tooltip"))
			.section("ttf").item("font").build(metaControls_).init(configurable);
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.italic")).but(b -> b.tooltip("dialog.template.ttf.italic.tooltip"))
			.section("ttf").item("italic").build(metaControls_).init(configurable);
		Label_.on(expTtf).grabHorSpace().build();
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.fontbold")).txt(t -> t.tooltip("dialog.template.ttf.fontbold.tooltip"))
			.section("ttf").item("fontbold").build(metaControls_).init(configurable);
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.underline")).but(b -> b.tooltip("dialog.template.ttf.underline.tooltip"))
			.section("ttf").item("underline").build(metaControls_).init(configurable);
		Label_.on(expTtf).grabHorSpace().build();
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.fontital")).txt(t -> t.tooltip("dialog.template.ttf.fontital.tooltip"))
			.section("ttf").item("fontital").build(metaControls_).init(configurable);
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.strikeout")).but(b -> b.tooltip("dialog.template.ttf.strikeout.tooltip"))
			.section("ttf").item("strikeout").build(metaControls_).init(configurable);
		Label_.on(expTtf).grabHorSpace().build();
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.fontboit")).txt(t -> t.tooltip("dialog.template.ttf.fontboit.tooltip"))
			.section("ttf").item("fontboit").build(metaControls_).init(configurable);
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.righttoleft")).but(b -> b.tooltip("dialog.template.ttf.righttoleft.tooltip"))
			.section("ttf").item("righttoleft").build(metaControls_).init(configurable);
		Label_.on(expTtf).grabHorSpace().build();
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.blinkc")).cmb(c -> c.tooltip("dialog.template.ttf.blinkc.tooltip").items("profile", "ttfblinkc_x20240301").editable())
			.section("ttf").item("blinkc").build(metaControls_).init(configurable);
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.printfont")).but(b -> b.tooltip("dialog.template.ttf.printfont.tooltip"))
			.section("ttf").item("printfont").build(metaControls_).init(configurable);
		Label_.on(expTtf).grabHorSpace().build();
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.colors")).txt(t -> t.tooltip("dialog.template.ttf.colors.tooltip"))
			.section("ttf").item("colors").build(metaControls_).init(configurable);
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.autodbcs")).but(b -> b.tooltip("dialog.template.ttf.autodbcs.tooltip"))
			.section("ttf").item("autodbcs").build(metaControls_).init(configurable);
		Label_.on(expTtf).grabHorSpace().build();
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.winperc")).spn(s -> s.min(0).max(100).tooltip("dialog.template.ttf.winperc.tooltip"))
			.section("ttf").item("winperc").build(metaControls_).init(configurable);
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.gbk")).but(b -> b.tooltip("dialog.template.ttf.gbk.tooltip"))
			.section("ttf").item("gbk").build(metaControls_).init(configurable);
		Label_.on(expTtf).grabHorSpace().build();
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.ptsize")).spn(s -> s.min(0).tooltip("dialog.template.ttf.ptsize.tooltip"))
			.section("ttf").item("ptsize").build(metaControls_).init(configurable);
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.chinasea")).but(b -> b.tooltip("dialog.template.ttf.chinasea.tooltip"))
			.section("ttf").item("chinasea").build(metaControls_).init(configurable);
		Label_.on(expTtf).grabHorSpace().build();
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.lins")).spn(s -> s.min(0).tooltip("dialog.template.ttf.lins.tooltip"))
			.section("ttf").item("lins").build(metaControls_).init(configurable);
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.dosvfunc")).but(b -> b.tooltip("dialog.template.ttf.dosvfunc.tooltip"))
			.section("ttf").item("dosvfunc").build(metaControls_).init(configurable);
		Label_.on(expTtf).grabHorSpace().build();
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.cols")).spn(s -> s.min(0).tooltip("dialog.template.ttf.cols.tooltip"))
			.section("ttf").item("cols").build(metaControls_).init(configurable);
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.wp")).cmb(c -> c.tooltip("dialog.template.ttf.wp.tooltip").items("profile", "ttfwp_x20240301").editable())
			.section("ttf").item("wp").build(metaControls_).init(configurable);
		Label_.on(expTtf).grabHorSpace().build();
		Chain.on(expTtf).lbl(l -> l.key("dialog.template.ttf.outputswitch")).cmb(c -> c.tooltip("dialog.template.ttf.outputswitch.tooltip").items("profile", "ttfoutputswitch_x20240301"))
			.section("ttf").item("outputswitch").build(metaControls_).init(configurable);
		return composite;
	}
	
	/** alpha 48: the saved states of DOSBox-X (settings and, for a profile, its states), a page of its own below DOSBox */
	protected Composite createSavestatesPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.savestates", parent, 1);
		// alpha 48: two pairs per row, the fields right next to their labels
		Group expSave = Group_.on(composite).layoutData(new GridData(SWT.FILL, SWT.BEGINNING, true, false)).layout(new GridLayout(4, false)).key("dialog.template.tab.experimentaloptions").build();
		Chain.on(expSave).lbl(l -> l.key("dialog.template.saveslot")).spn(s -> s.min(1).max(100).tooltip("dialog.template.saveslot.tooltip")).section("dosbox").item("saveslot")
			.build(metaControls_).init(configurable);
		Chain savefile = Chain.on(expSave).lbl(l -> l.key("dialog.template.savefile")).txt(t -> t.tooltip("dialog.template.savefile.tooltip")).section("dosbox").item("savefile").build(metaControls_).init(configurable);
		
		Chain.on(expSave).lbl(l -> l.key("dialog.template.saveremark")).but(b -> b.tooltip("dialog.template.saveremark.tooltip")).section("dosbox").item("saveremark").build(metaControls_).init(configurable);
		Chain autosave = Chain.on(expSave).lbl(l -> l.key("dialog.template.autosave")).txt(t -> t.tooltip("dialog.template.autosave.tooltip")).section("dosbox").item("autosave").build(metaControls_).init(configurable);
		for (Chain c: new Chain[] {savefile, autosave}) {
			GridData d = new GridData(SWT.BEGINNING, SWT.CENTER, false, false);
			d.widthHint = 220;
			c.getText().setLayoutData(d);
			if (c.getLabel().getLayoutData() instanceof GridData ld)
				ld.horizontalIndent = 40;
			else {
				GridData ld = new GridData();
				ld.horizontalIndent = 40;
				c.getLabel().setLayoutData(ld);
			}
		}
		// alpha 48: the saved states of this game (DOSBox-X: its own folder per game, see ExecuteUtils), like the settings on them
		// alpha 58: DOSBox SVN-Daum has none of these settings but save states by keys it shows nowhere: the keys, and for a
		// profile its states (kept per profile by DBGL, see DaumStates)
		followedVersion_ = configurable.getDosboxVersion();
		org.eclipse.swt.widgets.Label daumKeys = new org.eclipse.swt.widgets.Label(expSave, SWT.WRAP);
		daumKeys.setText(TextService.getInstance().get("dialog.template.savestates.daumkeys"));
		GridData daumData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 4, 1);
		daumData.widthHint = 560;
		daumKeys.setLayoutData(daumData);
		java.io.File stateDir = savestatesDir();
		org.dbgl.model.aggregate.Profile stateProfile = savegamesProfile();
		Composite states = (stateDir == null) ? null: org.dbgl.gui.controls.SavestatesList.create(expSave, 4, () -> {
			if ((stateProfile != null) && org.dbgl.util.DaumStates.is(followedVersion_))
				return new org.dbgl.gui.controls.SavestatesList.View(org.dbgl.util.DaumStates.dir(stateProfile), TextService.getInstance().get("dialog.template.savestates.daumkeys"),
						org.dbgl.util.DaumStates.isRunning(stateProfile) ? TextService.getInstance().get("dialog.template.savestates.daumrunning"): null);
			return new org.dbgl.gui.controls.SavestatesList.View(stateDir, null, null);
		});
		Runnable follow = () -> {
			if (daumKeys.isDisposed() || autosave.getText().isDisposed())
				return;
			boolean daum = org.dbgl.util.DaumStates.is(followedVersion_);
			daumKeys.setVisible(daum);
			daumData.exclude = !daum;
			if ((states != null) && !states.isDisposed()) {
				boolean visible = autosave.getText().getVisible() || (daum && (stateProfile != null) && org.dbgl.util.DaumStates.usesOwn(followedVersion_));
				states.setVisible(visible);
				((GridData)states.getLayoutData()).exclude = !visible;
				if (visible)
					org.dbgl.gui.controls.SavestatesList.refresh(states);
			}
		};
		visibilityFollowers_.add(follow);
		follow.run();
		
		Chain.on(expSave).lbl(l -> l.key("dialog.template.forceloadstate")).but(b -> b.tooltip("dialog.template.forceloadstate.tooltip")).section("dosbox").item("forceloadstate").build(metaControls_).init(configurable);
		Label_.on(expSave).build();
		Label_.on(expSave).build();
		return composite;
	}

	protected Composite createDosPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.dosbox", "dialog.template.dos", parent, 1);
		Group expDos = Group_.on(composite).layoutData(new GridData(SWT.FILL, SWT.BEGINNING, true, false)).layout(new GridLayout(5, false)).key("dialog.template.tab.experimentaloptions").build();
		
		Chain.on(expDos).lbl(l -> l.key("dialog.template.dos.version")).cmb(c -> c.tooltip("dialog.template.dos.version.tooltip").editable().items("profile", configurable.dosverSectionItem()).dynItem(GenerationAwareConfigurable::dosverSectionItem))
			.section("dos").item("ver").build(metaControls_).init(configurable);
		Label_.on(expDos).grabHorSpace().build();
		Chain.on(expDos).lbl(l -> l.key("dialog.template.dosclipboardapi")).but(b -> b.tooltip("dialog.template.dosclipboardapi.tooltip")).section("dos").item("dos clipboard api")
			.build(metaControls_).init(configurable);
		
		Chain.on(expDos).lbl(l -> l.key("dialog.template.dos.setverfile")).txt(t -> t.tooltip("dialog.template.dos.setverfile.tooltip")).section("dos").item("setver_table_file").build(metaControls_).init(configurable);
		Label_.on(expDos).grabHorSpace().build();
		Chain.on(expDos).lbl(l -> l.key("dialog.template.dosclipboarddevice")).cmb(c -> c.tooltip("dialog.template.dosclipboarddevice.tooltip").items("profile", "dosclipboarddevice_x20240301"))
			.section("dos").item("dos clipboard device enable").build(metaControls_).init(configurable);
		
		Chain.on(expDos).lbl(l -> l.key("dialog.template.fat32setversion")).cmb(c -> c.tooltip("dialog.template.fat32setversion.tooltip").items("profile", "fat32setversion_x20240301"))
			.section("dos").item("fat32setversion").build(metaControls_).init(configurable);
		Label_.on(expDos).grabHorSpace().build();
		Chain.on(expDos).lbl(l -> l.key("dialog.template.dosclipboarddevicename")).txt(t -> t.tooltip("dialog.template.dosclipboarddevicename.tooltip"))
			.section("dos").item("dos clipboard device name").build(metaControls_).init(configurable);
		
		Chain.on(expDos).lbl(l -> l.key("dialog.template.dos.localeperiod")).cmb(c -> c.tooltip("dialog.template.dos.localeperiod.tooltip").items("profile", configurable.localeperiodSectionItem()).dynItem(GenerationAwareConfigurable::localeperiodSectionItem)).section("dos").item("locale_period").build(
			metaControls_).init(configurable);
		Label_.on(expDos).grabHorSpace().build();
		Chain.on(expDos).lbl(l -> l.key("dialog.template.dos.country")).txt(t -> t.tooltip("dialog.template.dos.country.tooltip")).section("dos").item("country").build(
			metaControls_).init(configurable);
		
		Chain.on(expDos).lbl(l -> l.key("dialog.template.dos.expandshellvar")).cmb(c -> c.tooltip("dialog.template.dos.expandshellvar.tooltip").items("profile", configurable.expandshellvarSectionItem()).dynItem(GenerationAwareConfigurable::expandshellvarSectionItem)).section("dos").item("expand_shell_variable").build(
			metaControls_).init(configurable);
		Label_.on(expDos).grabHorSpace().build();
		Chain.on(expDos).lbl(l -> l.key("dialog.template.dos.shellhistoryfile")).txt(t -> t.tooltip("dialog.template.dos.shellhistoryfile.tooltip")).section("dos").item("shell_history_file").build(
				metaControls_).init(configurable);
		
		Chain.on(expDos).lbl(l -> l.key("dialog.template.longfilenames")).cmb(c -> c.tooltip("dialog.template.longfilenames.tooltip").items("profile", "longfilenames_x20240301"))
			.section("dos").item("lfn").build(metaControls_).init(configurable);
		Label_.on(expDos).grabHorSpace().build();
		Chain.on(expDos).lbl(l -> l.key("dialog.template.fileaccesstries")).spn(s -> s.min(-1).tooltip("dialog.template.fileaccesstries.tooltip"))
			.section("dos").item("file access tries").build(metaControls_).init(configurable);

		Chain.on(expDos).lbl(l -> l.key("dialog.template.quickreboot")).but(b -> b.tooltip("dialog.template.quickreboot.tooltip"))
			.section("dos").item("quick reboot").build(metaControls_).init(configurable);
		Label_.on(expDos).grabHorSpace().build();
		Chain.on(expDos).lbl(l -> l.key("dialog.template.share")).cmb(c -> c.tooltip("dialog.template.share.tooltip").items("profile", configurable.filelockingSectionItem()).dynItem(GenerationAwareConfigurable::filelockingSectionItem))
			.section("dos").item("share", "file_locking").newItemLabel("dialog.template.filelocking").build(metaControls_).init(configurable);
		
		Chain.on(expDos).lbl(l -> l.key("dialog.template.doslogconsole")).cmb(c -> c.tooltip("dialog.template.doslogconsole.tooltip").items("profile", "doslogconsole_x20240301"))
			.section("dos").item("log console").build(metaControls_).init(configurable);
		Label_.on(expDos).grabHorSpace().build();
		Chain.on(expDos).lbl(l -> l.key("dialog.template.autofixwarning")).cmb(c -> c.tooltip("dialog.template.autofixwarning.tooltip").items("profile", "autofixwarning_x20240301"))
			.section("dos").item("autofixwarning").build(metaControls_).init(configurable);
		
		// alpha 48: below each other: EXEPACK, the programs started in the console, the one for unknown commands, then the two boxes
		addAdditionalOptions(composite, 1, configurable, true,
			field("dialog.template.x.dosexepack", 'o', "dos", null, "exepack", null),
			field("dialog.template.x.dosstartincon", 'o', "dos", null, "startincon", null),
			field("dialog.template.x.dosbadcommandhandler", 'o', "dos", null, "badcommandhandler", null),
			field("dialog.template.x.doshidenonrepresentable", 'b', "dos", null, "hidenonrepresentable", null),
			field("dialog.template.x.dosautomountdrivedirectories", 'b', "dos", null, "automount drive directories", null));
		return composite;
	}

	protected Composite createConfigSysPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.dos", "dialog.template.tab.configsys", parent, 1);
		Group expConfigSys = Group_.on(composite).layoutData(new GridData(SWT.FILL, SWT.BEGINNING, true, false)).layout(new GridLayout(8, false)).key("dialog.template.tab.experimentaloptions").build();
		Chain.on(expConfigSys).lbl(l -> l.key("dialog.template.configsys.shell")).cmb(c -> c.horSpan(7).tooltip("dialog.template.configsys.shell.tooltip").items("profile", "configsysshell_x20240301").editable())
			.section("config").item("shell").build(metaControls_).init(configurable);
		shorter(Chain.on(expConfigSys).lbl(l -> l.key("dialog.template.configsys.dos")).txt(t -> t.horSpan(7).tooltip("dialog.template.configsys.dos.tooltip"))
			.section("config").item("dos").build(metaControls_).init(configurable).getText(), 181); // alpha 48: about as wide as the shell above
		Chain.on(expConfigSys).lbl(l -> l.key("dialog.template.configsys.fcbs")).spn(s -> s.horSpan(7).min(0).max(255).tooltip("dialog.template.configsys.fcbs.tooltip"))
			.section("config").item("fcbs").build(metaControls_).init(configurable);
		Chain.on(expConfigSys).lbl(l -> l.key("dialog.template.configsys.files")).spn(s -> s.horSpan(7).min(0).max(255).tooltip("dialog.template.configsys.files.tooltip"))
			.section("config").item("files").build(metaControls_).init(configurable);
		shorter(Chain.on(expConfigSys).lbl(l -> l.key("dialog.template.configsys.country")).txt(t -> t.horSpan(7).tooltip("dialog.template.configsys.country.tooltip"))
			.section("config").item("country").build(metaControls_).init(configurable).getText(), 181); // alpha 48: about as wide as the shell above
		Chain.on(expConfigSys).lbl(l -> l.key("dialog.template.configsys.lastdrive")).cmb(c -> c.tooltip("dialog.template.configsys.lastdrive.tooltip").items("profile", "configsyslastdrive_x20240301"))
			.section("config").item("lastdrive").build(metaControls_).init(configurable);
		Label_.on(expConfigSys).grabHorSpace().build();
		Chain.on(expConfigSys).lbl(l -> l.key("dialog.template.configsys.numlock")).cmb(c -> c.tooltip("dialog.template.configsys.numlock.tooltip").items("profile", "configsysnumlock_x20240301").editable())
			.section("config").item("numlock").build(metaControls_).init(configurable);
		Label_.on(expConfigSys).grabHorSpace().build();
		Chain.on(expConfigSys).lbl(l -> l.key("dialog.template.configsys.break")).but(b -> b.tooltip("dialog.template.configsys.break.tooltip"))
			.section("config").item("break").onOff().build(metaControls_).init(configurable);
		Chain.on(expConfigSys).lbl(l -> l.key("dialog.template.configsys.setpath")).txt(t -> t.horSpan(7)).section("config").item("set path").build(metaControls_).init(configurable);
		Chain.on(expConfigSys).lbl(l -> l.key("dialog.template.configsys.setprompt")).txt(t -> t.horSpan(7)).section("config").item("set prompt").build(metaControls_).init(configurable);
		Chain.on(expConfigSys).lbl(l -> l.key("dialog.template.configsys.settemp")).txt(t -> t.horSpan(7)).section("config").item("set temp").build(metaControls_).init(configurable);
		Chain.on(expConfigSys).lbl(l -> l.key("dialog.template.configsys.install")).txt(t -> t.horSpan(7)).section("config").item("install").build(metaControls_).init(configurable);
		Chain.on(expConfigSys).lbl(l -> l.key("dialog.template.configsys.installhigh")).txt(t -> t.horSpan(7)).section("config").item("installhigh").build(metaControls_).init(configurable);
		Chain.on(expConfigSys).lbl(l -> l.key("dialog.template.configsys.device")).txt(t -> t.horSpan(7)).section("config").item("device").build(metaControls_).init(configurable);
		Chain.on(expConfigSys).lbl(l -> l.key("dialog.template.configsys.devicehigh")).txt(t -> t.horSpan(7)).section("config").item("devicehigh").build(metaControls_).init(configurable);
		return composite;
	}
	
	protected Composite createDosVPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.dos", "dialog.template.tab.dosv", parent, 1);
		Group expDosv = Group_.on(composite).layoutData(new GridData(SWT.FILL, SWT.BEGINNING, true, false)).layout(new GridLayout(8, false)).key("dialog.template.tab.experimentaloptions").build();
		Chain.on(expDosv).lbl(l -> l.key("dialog.template.dosvemu")).cmb(c -> c.tooltip("dialog.template.dosvemu.tooltip").items("profile", "dosv_x20240301"))
			.section("dosv").item("dosv").build(metaControls_).init(configurable);
		Label_.on(expDosv).grabHorSpace().build();
		Chain.on(expDosv).lbl(l -> l.key("dialog.template.dosdbcs")).but(b -> b.tooltip("dialog.template.dosdbcs.tooltip"))
			.section("dos").item("dbcs").build(metaControls_).init(configurable);
		Label_.on(expDosv).grabHorSpace().build();
		Chain.on(expDosv).lbl(l -> l.key("dialog.template.dosvgetsysfont")).but(b -> b.tooltip("dialog.template.dosvgetsysfont.tooltip"))
			.section("dosv").item("getsysfont").build(metaControls_).init(configurable);
		
		Chain.on(expDosv).lbl(l -> l.key("dialog.template.showdbcsnodosv")).cmb(c -> c.tooltip("dialog.template.showdbcsnodosv.tooltip").items("profile", "showdbcsnodosv_x20240301"))
			.section("dosv").item("showdbcsnodosv").build(metaControls_).init(configurable);
		Label_.on(expDosv).grabHorSpace().build();
		Chain.on(expDosv).lbl(l -> l.key("dialog.template.dosvyen")).but(b -> b.tooltip("dialog.template.dosvyen.tooltip"))
			.section("dosv").item("yen").build(metaControls_).init(configurable);
		Label_.on(expDosv).grabHorSpace().build();
		Chain.on(expDosv).lbl(l -> l.key("dialog.template.fepcontrol")).cmb(c -> c.tooltip("dialog.template.fepcontrol.tooltip").items("profile", "fepcontrol_x20240301"))
			.section("dosv").item("fepcontrol").build(metaControls_).init(configurable);
		
		Chain.on(expDosv).lbl(l -> l.key("dialog.template.vtext1")).cmb(c -> c.tooltip("dialog.template.vtext1.tooltip").items("profile", "vtext1_x20240301"))
			.section("dosv").item("vtext1").build(metaControls_).init(configurable);
		Label_.on(expDosv).grabHorSpace().build();
		Chain.on(expDosv).lbl(l -> l.key("dialog.template.vtext2")).cmb(c -> c.tooltip("dialog.template.vtext2.tooltip").items("profile", "vtext2_x20240301"))
			.section("dosv").item("vtext2").build(metaControls_).init(configurable);
		Label_.on(expDosv).grabHorSpace().build();
		Chain.on(expDosv).lbl(l -> l.key("dialog.template.dosvuse20pixelfont")).but(b -> b.tooltip("dialog.template.dosvuse20pixelfont.tooltip"))
			.section("dosv").item("use20pixelfont").build(metaControls_).init(configurable);
		
		Chain.on(expDosv).lbl(l -> l.key("dialog.template.j3100")).cmb(c -> c.tooltip("dialog.template.j3100.tooltip").items("profile", "dosvj3100_x20240301"))
			.section("dosv").item("j3100").build(metaControls_).init(configurable);
		Label_.on(expDosv).grabHorSpace().build();
		Chain.on(expDosv).lbl(l -> l.key("dialog.template.j3100type")).cmb(c -> c.tooltip("dialog.template.j3100type.tooltip").items("profile", "dosvj3100type_x20240301"))
			.section("dosv").item("j3100type").build(metaControls_).init(configurable);
		Label_.on(expDosv).grabHorSpace().build();
		Chain.on(expDosv).lbl(l -> l.key("dialog.template.dosvj3100colorscroll")).but(b -> b.tooltip("dialog.template.dosvj3100colorscroll.tooltip"))
			.section("dosv").item("j3100colorscroll").build(metaControls_).init(configurable);
		
		Chain.on(expDosv).lbl(l -> l.key("dialog.template.dosvfontxsbcs")).txt(t -> t.horSpan(7).tooltip("dialog.template.dosvfontxsbcs.tooltip"))
			.section("dosv").item("fontxsbcs").build(metaControls_).init(configurable);
		Chain.on(expDosv).lbl(l -> l.key("dialog.template.dosvfontxsbcs16")).txt(t -> t.horSpan(7).tooltip("dialog.template.dosvfontxsbcs16.tooltip"))
			.section("dosv").item("fontxsbcs16").build(metaControls_).init(configurable);
		Chain.on(expDosv).lbl(l -> l.key("dialog.template.dosvfontxsbcs24")).txt(t -> t.horSpan(7).tooltip("dialog.template.dosvfontxsbcs24.tooltip"))
			.section("dosv").item("fontxsbcs24").build(metaControls_).init(configurable);
		Chain.on(expDosv).lbl(l -> l.key("dialog.template.dosvfontxdbcs")).txt(t -> t.horSpan(7).tooltip("dialog.template.dosvfontxdbcs.tooltip"))
			.section("dosv").item("fontxdbcs").build(metaControls_).init(configurable);
		Chain.on(expDosv).lbl(l -> l.key("dialog.template.dosvfontxdbcs14")).txt(t -> t.horSpan(7).tooltip("dialog.template.dosvfontxdbcs14.tooltip"))
			.section("dosv").item("fontxdbcs14").build(metaControls_).init(configurable);
		Chain.on(expDosv).lbl(l -> l.key("dialog.template.dosvfontxdbcs24")).txt(t -> t.horSpan(7).tooltip("dialog.template.dosvfontxdbcs24.tooltip"))
			.section("dosv").item("fontxdbcs24").build(metaControls_).init(configurable);
		
		return composite;
	}
	
	protected Composite createSystemPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.system", parent, 2);
		Chain.on(composite).lbl(l -> l.key("dialog.template.machine")).cmb(c -> c.tooltip("dialog.template.machine.tooltip")
				.items("profile", configurable.machineSectionItem()).dynItem(GenerationAwareConfigurable::machineSectionItem)
				.visibleItemCount(20)).section("dosbox").item("machine").build(metaControls_).init(configurable);
		
		GridData gd = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 2, 1);
		gd.verticalIndent = 20;
		Group expSystem = Group_.on(composite).layoutData(gd).layout(new GridLayout(5, false)).key("dialog.template.tab.experimentaloptions").build();
		Chain.on(expSystem).lbl(l -> l.key("dialog.template.integrationdevice")).but(b -> b.tooltip("dialog.template.integrationdevice.tooltip"))
			.section("cpu").item("integration device").build(metaControls_).init(configurable);
		Label_.on(expSystem).grabHorSpace().build();
		Chain.on(expSystem).lbl(l -> l.key("dialog.template.vmware")).but(b -> b.tooltip("dialog.template.vmware.tooltip"))
			.section("dos").item("vmware").build(metaControls_).init(configurable);

		Chain.on(expSystem).lbl(l -> l.key("dialog.template.pc98256color")).but(b -> b.tooltip("dialog.template.pc98256color.tooltip"))
			.section("pc98").item("pc-98 enable 256-color").build(metaControls_).init(configurable);
		Label_.on(expSystem).grabHorSpace().build();
		Chain.on(expSystem).lbl(l -> l.key("dialog.template.pc98anex86font")).txt(t -> t.tooltip("dialog.template.pc98anex86font.tooltip"))
			.section("pc98").item("pc-98 anex86 font").build(metaControls_).init(configurable);
		
		Chain.on(expSystem).lbl(l -> l.key("dialog.template.pc9816color")).but(b -> b.tooltip("dialog.template.pc9816color.tooltip"))
			.section("pc98").item("pc-98 enable 16-color").build(metaControls_).init(configurable);
		Label_.on(expSystem).grabHorSpace().build();
		Chain.on(expSystem).lbl(l -> l.key("dialog.template.pc98fmboard")).cmb(c -> c.tooltip("dialog.template.pc98fmboard.tooltip").items("profile", "pc98fmboard_x20240301"))
			.section("pc98").item("pc-98 fm board").build(metaControls_).init(configurable);
		
		Chain.on(expSystem).lbl(l -> l.key("dialog.template.pc98grcg")).but(b -> b.tooltip("dialog.template.pc98grcg.tooltip"))
			.section("pc98").item("pc-98 enable grcg").build(metaControls_).init(configurable);
		Label_.on(expSystem).grabHorSpace().build();
		Chain.on(expSystem).lbl(l -> l.key("dialog.template.pc98busmouse")).but(b -> b.tooltip("dialog.template.pc98busmouse.tooltip"))
			.section("pc98").item("pc-98 bus mouse").build(metaControls_).init(configurable);

		Chain.on(expSystem).lbl(l -> l.key("dialog.template.pc98egc")).but(b -> b.tooltip("dialog.template.pc98egc.tooltip"))
			.section("pc98").item("pc-98 enable egc").build(metaControls_).init(configurable);
		Label_.on(expSystem).grabHorSpace().build();
		Chain.on(expSystem).lbl(l -> l.key("dialog.template.pc98forceibmkeyboard")).cmb(c ->c.tooltip("dialog.template.pc98forceibmkeyboard.tooltip").items("profile", "pc98forceibmkeyboard_x20240301"))
			.section("pc98").item("pc-98 force ibm keyboard layout").build(metaControls_).init(configurable);
		
		Chain.on(expSystem).lbl(l -> l.key("dialog.template.pc98fontrom")).but(b -> b.tooltip("dialog.template.pc98fontrom.tooltip"))
			.section("pc98").item("pc-98 try font rom").build(metaControls_).init(configurable);
		Label_.on(expSystem).grabHorSpace().build();
		Chain.on(expSystem).lbl(l -> l.key("dialog.template.pc98forcejiskeyboard")).cmb(c -> c.tooltip("dialog.template.pc98forcejiskeyboard.tooltip").items("profile", "pc98forcejiskeyboard_x20240301"))
			.section("pc98").item("pc-98 force jis keyboard layout").build(metaControls_).init(configurable);
		
		Chain.on(expSystem).lbl(l -> l.key("dialog.template.pc98biosstring")).but(b -> b.tooltip("dialog.template.pc98biosstring.tooltip"))
			.section("pc98").item("pc-98 bios copyright string").build(metaControls_).init(configurable);
		
		return composite;
	}
	
	protected Composite createCpuPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.system", "dialog.template.tab.cpu", parent, 6);
		org.eclipse.swt.widgets.Combo core = Chain.on(composite).lbl(l -> l.key("dialog.template.core")).cmb(c -> c.horSpan(5).tooltip("dialog.template.core.tooltip").items("profile", configurable.coreSectionItem()).dynItem(GenerationAwareConfigurable::coreSectionItem))
			.section("cpu").item("core").build(metaControls_).init(configurable).getCombo();
		org.eclipse.swt.widgets.Combo cputype = Chain.on(composite).lbl(l -> l.key("dialog.template.cputype")).cmb(c -> c.horSpan(5).tooltip("dialog.template.cputype.tooltip").items("profile", configurable.cputypeSectionItem()).dynItem(GenerationAwareConfigurable::cputypeSectionItem))
			.section("cpu").item("cputype").build(metaControls_).init(configurable).getCombo();
		sameWidth(cputype, core); // alpha 48: the core as long as the CPU type
		Chain.on(composite).lbl(l -> l.key("dialog.template.cycles")).cmb(c -> c.editable().tooltip("dialog.template.cycles.tooltip").items("profile", "cycles").visibleItemCount(15)).section(
			"cpu").item("cycles").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.up")).cmb(c -> c.editable().tooltip("dialog.template.up.tooltip").items("profile", "cycles_up")).section("cpu").item("cycleup").build(
			metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.down")).cmb(c -> c.editable().tooltip("dialog.template.down.tooltip").items("profile", "cycles_down")).section("cpu").item(
			"cycledown").build(metaControls_).init(configurable);
		
		GridData gd = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 6, 1);
		gd.verticalIndent = 20;
		Group expCpu = Group_.on(composite).layoutData(gd).layout(new GridLayout(4, false)).key("dialog.template.tab.experimentaloptions").build();
		Chain.on(expCpu).lbl(l -> l.key("dialog.template.cpucycles")).cmb(c -> c.editable().tooltip("dialog.template.cpucycles.tooltip").items("profile", "cpucycles_staging0820").visibleItemCount(15))
			.section("cpu").item("cpu_cycles").build(metaControls_).init(configurable);
		Chain.on(expCpu).lbl(l -> l.key("dialog.template.cpucyclesprotected")).cmb(c -> c.editable().tooltip("dialog.template.cpucyclesprotected.tooltip").items("profile", "cpucyclesprotected_staging0820").visibleItemCount(15))
			.section("cpu").item("cpu_cycles_protected").build(metaControls_).init(configurable);
		Chain.on(expCpu).lbl(l -> l.key("dialog.template.cputhrottle")).but(b -> b.horSpan(3).tooltip("dialog.template.cputhrottle.tooltip"))
			.section("cpu").item("cpu_throttle").build(metaControls_).init(configurable);
		Chain.on(expCpu).lbl(l -> l.key("dialog.template.fpuemulation")).cmb(c -> c.horSpan(3).tooltip("dialog.template.fpuemulation.tooltip").items("profile", "fpuemulation_x20240301"))
			.section("cpu").item("fpu").build(metaControls_).init(configurable);
		Chain.on(expCpu).lbl(l -> l.key("dialog.template.rdtscrate")).spn(s -> s.horSpan(3).min(0).tooltip("dialog.template.rdtscrate.tooltip"))
			.section("cpu").item("rdtsc rate").build(metaControls_).init(configurable);
		Chain.on(expCpu).lbl(l -> l.key("dialog.template.dosidleapi")).but(b -> b.horSpan(3).tooltip("dialog.template.dosidleapi.tooltip"))
			.section("dos").item("dos idle api").build(metaControls_).init(configurable);
		Chain.on(expCpu).lbl(l -> l.key("dialog.template.segmentlimits")).but(b -> b.horSpan(3).tooltip("dialog.template.segmentlimits.tooltip"))
			.section("cpu").item("segment limits").build(metaControls_).init(configurable);
		Chain.on(expCpu).lbl(l -> l.key("dialog.template.speedmods")).but(b -> b.horSpan(3).tooltip("dialog.template.speedmods.tooltip")).section("dosbox").item("speed_mods").build(metaControls_).init(configurable);
		Chain.on(expCpu).lbl(l -> l.key("dialog.template.turbo")).but(b -> b.horSpan(3).tooltip("dialog.template.turbo.tooltip"))
			.section("cpu").item("turbo").build(metaControls_).init(configurable);
		Chain.on(expCpu).lbl(l -> l.key("dialog.template.outputportreset")).but(b -> b.horSpan(3).tooltip("dialog.template.outputportreset.tooltip"))
			.section("keyboard").item("allow output port reset").build(metaControls_).init(configurable);
		Chain.on(expCpu).lbl(l -> l.key("dialog.template.apmbios")).but(b -> b.horSpan(3).tooltip("dialog.template.apmbios.tooltip"))
			.section("cpu").item("apmbios").build(metaControls_).init(configurable);
		Chain.on(expCpu).lbl(l -> l.key("dialog.template.isapnpbios")).but(b -> b.horSpan(3).tooltip("dialog.template.isapnpbios.tooltip"))
			.section("cpu").item("isapnpbios").build(metaControls_).init(configurable);
		Chain.on(expCpu).lbl(l -> l.key("dialog.template.cpuidle")).but(b -> b.horSpan(3).tooltip("dialog.template.cpuidle.tooltip"))
			.section("cpu").item("cpu_idle").build(metaControls_).init(configurable);
	
		addAdditionalOptions(composite, 6, configurable,
			field("dialog.template.x.enablemsr", 'b', "cpu", null, "enable msr", null),
			field("dialog.template.x.ignoreundefinedmsr", 'b', "cpu", null, "ignore undefined msr", null),
			field("dialog.template.x.stopturbokey", 'b', "cpu", null, "stop turbo on key", null),
			field("dialog.template.x.stopturbosecond", 't', "cpu", null, "stop turbo after second", null),
			field("dialog.template.x.dosboxweitek", 'b', "dosbox", null, "weitek", null),
			field("dialog.template.x.cpuenablecmpxchg8b", 'b', "cpu", null, "enable cmpxchg8b", null),
			field("dialog.template.x.cpuenablepse", 'o', "cpu", null, "enable pse", null),
			field("dialog.template.x.cpuenablesyscall", 'b', "cpu", null, "enable syscall", null),
			field("dialog.template.x.cpureportfdivbug", 'b', "cpu", null, "report fdiv bug", null),
			field("dialog.template.x.cpuprocessorserialnumber", 'o', "cpu", null, "processor serial number", null),
			field("dialog.template.x.cpuusedynamiccorewithpagingon", 'o', "cpu", null, "use dynamic core with paging on", null),
			field("dialog.template.x.cpucycleemulationpercentageadjust", 'o', "cpu", null, "cycle emulation percentage adjust", null));
		return composite;
	}
	
	protected Composite createMemoryPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.system", "dialog.template.tab.memory", parent, 4);
		Chain.on(composite).lbl(l -> l.key("dialog.template.memorysize")).cmb(c -> c.horSpan(3).tooltip("dialog.template.memorysize.tooltip").items("profile", "memsize")).section("dosbox").item(
			"memsize").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.xms")).but(b -> b.horSpan(3).tooltip("dialog.template.xms.tooltip")).section("dos").item("xms").build(metaControls_).init(configurable);
		org.eclipse.swt.widgets.Combo ems = Chain.on(composite).lbl(l -> l.key("dialog.template.ems")).cmb(c -> c.horSpan(3).tooltip("dialog.template.ems.tooltip").items("profile", configurable.emsSectionItem()).dynItem(GenerationAwareConfigurable::emsSectionItem))
			.section("dos").item("ems").build(metaControls_).init(configurable).getCombo();
		Chain.on(composite).lbl(l -> l.key("dialog.template.umb")).but(b -> b.horSpan(3).tooltip("dialog.template.umb.tooltip"))
			.section("dos").item("umb").build(metaControls_).init(configurable);
		
		createMemoryPageAdditions(configurable, composite);
		
		GridData gd = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 4, 1);
		gd.verticalIndent = 20;
		Group expMemory = Group_.on(composite).layoutData(gd).layout(new GridLayout(2, false)).key("dialog.template.tab.experimentaloptions").build();
		Chain.on(expMemory).lbl(l -> l.key("dialog.template.hma")).but(b -> b.tooltip("dialog.template.hma.tooltip"))
			.section("dos").item("hma").build(metaControls_).init(configurable);
		Chain.on(expMemory).lbl(l -> l.key("dialog.template.shellhigh")).cmb(c -> c.tooltip("dialog.template.shellhigh.tooltip").items("profile", "shellhigh_x20240301"))
			.section("dos").item("shellhigh").build(metaControls_).init(configurable);
		Chain.on(expMemory).lbl(l -> l.key("dialog.template.xmshandles")).spn(s -> s.tooltip("dialog.template.xmshandles.tooltip").min(0)).section("dos").item("xms handles").build(metaControls_).init(configurable);
		Chain.on(expMemory).lbl(l -> l.key("dialog.template.minimummcbfree")).spn(s -> s.tooltip("dialog.template.minimummcbfree.tooltip").min(0)).section("dos").item("minimum mcb free").build(metaControls_).init(configurable);
		Chain.on(expMemory).lbl(l -> l.key("dialog.template.a20")).cmb(c -> c.tooltip("dialog.template.a20.tooltip").items("profile", "a20_x20240301"))
			.section("dosbox").item("a20").build(metaControls_).init(configurable);
		org.eclipse.swt.widgets.Combo mcb = Chain.on(expMemory).lbl(l -> l.key("dialog.template.mcbfaults")).cmb(c -> c.tooltip("dialog.template.mcbfaults.tooltip").items("profile", "mcbfaults_staging0810"))
			.section("dosbox").item("mcb_fault_strategy").build(metaControls_).init(configurable).getCombo();
		sameWidth(ems, mcb); // alpha 48: as long as the one for expanded memory
		Chain.on(expMemory).lbl(l -> l.key("dialog.template.pcjrmemorylayout")).cmb(c -> c.tooltip("dialog.template.pcjrmemorylayout.tooltip").items("profile", "pcjrmemorylayout_staging0811"))
			.section("dos").item("pcjr_memory_config").build(metaControls_).init(configurable);
		Chain.on(expMemory).lbl(l -> l.key("dialog.template.memoryfile")).txt(t -> t.tooltip("dialog.template.memoryfile.tooltip"))
			.section("dosbox").item("memory file").build(metaControls_).init(configurable);

		addAdditionalOptions(composite, 4, configurable,
			field("dialog.template.x.memsizekb", 't', "dosbox", null, "memsizekb", null),
			field("dialog.template.x.allow640", 'b', "dosbox", null, "allow more than 640kb base memory", null),
			field("dialog.template.x.dosmemlimit", 't', "dosbox", null, "dos mem limit", null),
			field("dialog.template.x.vcpi", 'b', "dos", null, "vcpi", null),
			field("dialog.template.x.dosemsframe", 'o', "dos", null, "ems frame", null),
			field("dialog.template.x.dosumbstart", 'o', "dos", null, "umb start", null),
			field("dialog.template.x.dosumbend", 'o', "dos", null, "umb end", null),
			field("dialog.template.x.doshmafreespace", 'o', "dos", null, "hma free space", null),
			field("dialog.template.x.dosboxisamemoryholeat15mb", 'o', "dosbox", null, "isa memory hole at 15mb", null),
			field("dialog.template.x.dosautoa20fix", 'b', "dos", null, "autoa20fix", null),
			field("dialog.template.x.dosautoloadfix", 'b', "dos", null, "autoloadfix", null),
			field("dialog.template.x.dosemm386startupactive", 'b', "dos", null, "emm386 startup active", null),
			field("dialog.template.x.doskernelallocationinumb", 'b', "dos", null, "kernel allocation in umb", null));
		return composite;
	}
	
	protected void createMemoryPageAdditions(TemplateProfileBase configurable, Composite composite) {}
	
	protected Composite createDisksPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.system", "dialog.template.tab.disks", parent, 1);
		Group expDisks = Group_.on(composite).layoutData(new GridData(SWT.FILL, SWT.BEGINNING, true, false)).layout(new GridLayout(5, false)).key("dialog.template.tab.experimentaloptions").build();
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.fdc1enable")).but(b -> b.tooltip("dialog.template.fdc1enable.tooltip")).section("fdc, primary").item("enable").build(metaControls_).init(configurable);
		Label_.on(expDisks).grabHorSpace().build();
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.fdc1pnp")).but(b -> b.tooltip("dialog.template.fdc1pnp.tooltip")).section("fdc, primary").item("pnp").build(metaControls_).init(configurable);
		
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.floppydatarate")).spn(s -> s.min(-1).tooltip("dialog.template.floppydatarate.tooltip")).section("dos").item("floppy drive data rate limit").build(metaControls_).init(configurable);
		Label_.on(expDisks).grabHorSpace().build();
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.fdc1mode")).cmb(c -> c.tooltip("dialog.template.fdc1mode.tooltip").items("profile", "fdc1mode_x20240301"))
			.section("fdc, primary").item("mode").build(metaControls_).init(configurable);
		
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.ide1enable")).but(b -> b.tooltip("dialog.template.ide1enable.tooltip")).section("ide, primary").item("enable").build(metaControls_).init(configurable);
		Label_.on(expDisks).grabHorSpace().build();
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.ide1pnp")).but(b -> b.tooltip("dialog.template.ide1pnp.tooltip")).section("ide, primary").item("pnp").build(metaControls_).init(configurable);
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.ide2enable")).but(b -> b.tooltip("dialog.template.ide1enable.tooltip")).section("ide, secondary").item("enable").build(metaControls_).init(configurable);
		Label_.on(expDisks).grabHorSpace().build();
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.ide2pnp")).but(b -> b.tooltip("dialog.template.ide1pnp.tooltip")).section("ide, secondary").item("pnp").build(metaControls_).init(configurable);
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.ide3enable")).but(b -> b.tooltip("dialog.template.ide1enable.tooltip")).section("ide, tertiary").item("enable").build(metaControls_).init(configurable);
		Label_.on(expDisks).grabHorSpace().build();
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.ide3pnp")).but(b -> b.tooltip("dialog.template.ide1pnp.tooltip")).section("ide, tertiary").item("pnp").build(metaControls_).init(configurable);
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.ide4enable")).but(b -> b.tooltip("dialog.template.ide1enable.tooltip")).section("ide, quaternary").item("enable").build(metaControls_).init(configurable);
		Label_.on(expDisks).grabHorSpace().build();
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.ide4pnp")).but(b -> b.tooltip("dialog.template.ide1pnp.tooltip")).section("ide, quaternary").item("pnp").build(metaControls_).init(configurable);
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.ide5enable")).but(b -> b.tooltip("dialog.template.ide1enable.tooltip")).section("ide, quinternary").item("enable").build(metaControls_).init(configurable);
		Label_.on(expDisks).grabHorSpace().build();
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.ide5pnp")).but(b -> b.tooltip("dialog.template.ide1pnp.tooltip")).section("ide, quinternary").item("pnp").build(metaControls_).init(configurable);
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.ide6enable")).but(b -> b.tooltip("dialog.template.ide1enable.tooltip")).section("ide, sexternary").item("enable").build(metaControls_).init(configurable);
		Label_.on(expDisks).grabHorSpace().build();
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.ide6pnp")).but(b -> b.tooltip("dialog.template.ide1pnp.tooltip")).section("ide, sexternary").item("pnp").build(metaControls_).init(configurable);
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.ide7enable")).but(b -> b.tooltip("dialog.template.ide1enable.tooltip")).section("ide, sexternary").item("enable").build(metaControls_).init(configurable);
		Label_.on(expDisks).grabHorSpace().build();
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.ide7pnp")).but(b -> b.tooltip("dialog.template.ide1pnp.tooltip")).section("ide, sexternary").item("pnp").build(metaControls_).init(configurable);
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.ide8enable")).but(b -> b.tooltip("dialog.template.ide1enable.tooltip")).section("ide, sexternary").item("enable").build(metaControls_).init(configurable);
		Label_.on(expDisks).grabHorSpace().build();
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.ide8pnp")).but(b -> b.tooltip("dialog.template.ide1pnp.tooltip")).section("ide, sexternary").item("pnp").build(metaControls_).init(configurable);

		Chain.on(expDisks).lbl(l -> l.key("dialog.template.hddatarate")).spn(s -> s.min(-1).tooltip("dialog.template.hddatarate.tooltip")).section("dos").item("hard drive data rate limit").build(metaControls_).init(configurable);
		Label_.on(expDisks).horSpan(3).build();
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.harddiskspeed")).cmb(c -> c.tooltip("dialog.template.harddiskspeed.tooltip").items("profile", "diskspeed_staging0830"))
			.section("dosbox").item("hard_disk_speed").build(metaControls_).init(configurable);
		Label_.on(expDisks).grabHorSpace().build();
		Chain.on(expDisks).lbl(l -> l.key("dialog.template.floppydiskspeed")).cmb(c -> c.tooltip("dialog.template.floppydiskspeed.tooltip").items("profile", "diskspeed_staging0830"))
			.section("dosbox").item("floppy_disk_speed").build(metaControls_).init(configurable);
		addAdditionalOptions(composite, 1, configurable,
			field("dialog.template.x.int13ext", 'b', "dos", null, "int 13 extensions", null),
			field("dialog.template.x.int13lba48", 'b', "dos", null, "int 13 enable 48-bit lba", null));
		return composite;
	}
	
	protected Composite createVideoPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.video", parent, 1);
		Group expVideo = Group_.on(composite).layoutData(new GridData(SWT.FILL, SWT.BEGINNING, true, false)).layout(new GridLayout(5, false)).key("dialog.template.tab.experimentaloptions").build();
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.vmemsizemb")).cmb(c -> c.tooltip("dialog.template.vmemsizemb.tooltip").editable().items("profile", "vmemsizemb_x20240301")).section("video").item("vmemsize").build(metaControls_).init(configurable);
		Label_.on(expVideo).grabHorSpace().build();
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.scanlineondemand")).cmb(c -> c.tooltip("dialog.template.scanlineondemand.tooltip").items("profile", "scanlineondemand_x20240301"))
			.section("video").item("scanline render on demand").build(metaControls_).init(configurable);
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.vmemsizekb")).spn(s -> s.tooltip("dialog.template.vmemsizekb.tooltip").min(0)).section("video").item("vmemsizekb").build(metaControls_).init(configurable);
		Label_.on(expVideo).grabHorSpace().build();
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.vgarenderperscanline")).but(b -> b.tooltip("dialog.template.vgarenderperscanline.tooltip")).section("dosbox").item("vga_render_per_scanline").build(metaControls_).init(configurable);
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.vmemsize")).cmb(c -> c.tooltip("dialog.template.vmemsize.tooltip").items("profile", "vmemsize_staging0810")).section("dosbox").item("vmemsize").build(metaControls_).init(configurable);
		Label_.on(expVideo).grabHorSpace().build();
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.ioopt1")).but(b -> b.tooltip("dialog.template.ioopt1.tooltip")).section("video").item("memory io optimization 1").build(metaControls_).init(configurable);
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.vmemdelay")).cmb(c -> c.tooltip("dialog.template.vmemdelay.tooltip").editable().items("profile", "vmemdelay_staging0811")).section("dosbox").item("vmem_delay").build(metaControls_).init(configurable);
		Label_.on(expVideo).grabHorSpace().build();
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.dosrate")).cmb(c -> c.tooltip("dialog.template.dosrate.tooltip").editable().items("profile", "dosrate_staging0810")).section("dosbox").item("dos_rate").build(metaControls_).init(configurable);
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.monochromepalette")).cmb(c -> c.editable().tooltip("dialog.template.monochromepalette.tooltip").items("profile", configurable.monochromepalSectionItem()).dynItem(GenerationAwareConfigurable::monochromepalSectionItem))
			.section("render").item("monochrome_palette", "monochrome_pal").build(metaControls_).init(configurable);
		Label_.on(expVideo).grabHorSpace().build();
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.ansi")).but(b -> b.tooltip("dialog.template.ansi.tooltip")).section("dos").item("ansi.sys").build(metaControls_).init(configurable);
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.cgacolors")).cmb(c -> c.tooltip("dialog.template.cgacolors.tooltip").editable().items("profile", "cgacolors_staging0810"))
			.section("render").item("cga_colors").build(metaControls_).init(configurable);
		Label_.on(expVideo).grabHorSpace().build();
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.blinking")).but(b -> b.tooltip("dialog.template.blinking.tooltip")).section("video").item("high intensity blinking").build(metaControls_).init(configurable);
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.vesamodes")).cmb(c -> c.tooltip("dialog.template.vesamodes.tooltip").items("profile", "vesamodes_staging0810")).section("dosbox").item("vesa_modes").build(metaControls_).init(configurable);
		Label_.on(expVideo).grabHorSpace().build();
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.8pxvgafont")).but(b -> b.tooltip("dialog.template.8pxvgafont.tooltip")).section("dosbox").item("vga_8dot_font").build(metaControls_).init(configurable);
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.reelmagic")).cmb(c -> c.tooltip("dialog.template.reelmagic.tooltip").items("profile", "reelmagic_staging0810")).section("reelmagic").item("reelmagic").build(metaControls_).init(configurable);
		Label_.on(expVideo).grabHorSpace().build();		
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.reelmagicfcode")).spn(s -> s.min(0).max(7).tooltip("dialog.template.reelmagicfcode.tooltip")).section("reelmagic").item("reelmagic_fcode").build(metaControls_).init(configurable);
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.reelmagickey")).txt(t -> t.tooltip("dialog.template.reelmagickey.tooltip")).section("reelmagic").item("reelmagic_key").build(metaControls_).init(configurable);
		addAdditionalOptions(composite, 1, configurable,
			field("dialog.template.x.sierraramdac", 'b', "dosbox", "video", "sierra ramdac", "sierra ramdac"),
			field("dialog.template.x.enable8bitdac", 'b', "video", null, "enable 8-bit dac", null),
			field("dialog.template.x.hretraceeffects", 'b', "dosbox", "video", "allow hretrace effects", "allow hretrace effects"),
			field("dialog.template.x.videovmemdelay", 'o', "dosbox", "video", "vmemdelay", "vmemdelay"),
			field("dialog.template.x.videoforcerate", 'o', "dosbox", "video", "forcerate", "forcerate"),
			field("dialog.template.x.videovgafillactivememory", 'b', "video", null, "vga fill active memory", null),
			field("dialog.template.x.videopcivga", 'b', "video", null, "pci vga", null),
			field("dialog.template.x.videoskiprenderifnothingchanged", 'o', "video", null, "skip render if nothing changed", null),
			field("dialog.template.x.videovgabiosuseromimage", 'b', "video", null, "vga bios use rom image", null),
			field("dialog.template.x.videovgabiosromimage", 'o', "video", null, "vga bios rom image", null));
		return composite;
	}
		
	protected Composite createCgaCompositePage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.video", "dialog.template.tab.cgacomposite", parent, 1);
		Group expVideo = Group_.on(composite).layoutData(new GridData(SWT.FILL, SWT.BEGINNING, true, false)).layout(new GridLayout(2, false)).key("dialog.template.tab.experimentaloptions").build();	
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.composite")).cmb(c -> c.tooltip("dialog.template.composite.tooltip").items("profile", "composite_staging0810")).section("composite").item("composite").build(metaControls_).init(configurable);
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.compositeera")).cmb(c -> c.tooltip("dialog.template.compositeera.tooltip").items("profile", "compositeera_staging0810")).section("composite").item("era").build(metaControls_).init(configurable);
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.compositehue")).spn(s -> s.min(0).tooltip("dialog.template.compositehue.tooltip")).section("composite").item("hue").build(metaControls_).init(configurable);
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.compositesaturation")).spn(s -> s.min(0).max(100).tooltip("dialog.template.compositesaturation.tooltip")).section("composite").item("saturation").build(metaControls_).init(configurable);
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.compositecontrast")).spn(s -> s.min(0).max(100).tooltip("dialog.template.compositecontrast.tooltip")).section("composite").item("contrast").build(metaControls_).init(configurable);
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.compositebrightness")).spn(s -> s.min(0).tooltip("dialog.template.compositebrightness.tooltip")).section("composite").item("brightness").build(metaControls_).init(configurable);
		Chain.on(expVideo).lbl(l -> l.key("dialog.template.compositeconvergence")).spn(s -> s.min(0).tooltip("dialog.template.compositeconvergence.tooltip")).section("composite").item("convergence").build(metaControls_).init(configurable);
		addAdditionalOptions(composite, 1, configurable,
			field("dialog.template.x.cgasnow", 'b', "dosbox", "video", "cgasnow", "cgasnow"));
		return composite;
	}
	
	protected Composite createVoodooPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.video", "dialog.template.tab.voodoo", parent, 1);
		Group expVoodoo = Group_.on(composite).layoutData(new GridData(SWT.FILL, SWT.BEGINNING, true, false)).layout(new GridLayout(2, false)).key("dialog.template.tab.experimentaloptions").build();
		Chain.on(expVoodoo).lbl(l -> l.key("dialog.template.voodoo3dfx")).but(b -> b.tooltip("dialog.template.voodoo3dfx.tooltip")).section("voodoo").item("voodoo").build(metaControls_).init(configurable);
		Chain.on(expVoodoo).lbl(l -> l.key("dialog.template.voodooemu")).cmb(c -> c.tooltip("dialog.template.voodooemu.tooltip").items("profile", configurable.voodooSectionItem()).dynItem(GenerationAwareConfigurable::voodooSectionItem))
			.section("pci", "voodoo").item("voodoo", "voodoo_card").build(metaControls_).init(configurable);
		Chain.on(expVoodoo).lbl(l -> l.key("dialog.template.voodoomem")).cmb(c -> c.tooltip("dialog.template.voodoomem.tooltip").items("profile", "voodoomem_ecer4482")).section("pci").item("voodoomem").build(metaControls_).init(configurable);
		Chain.on(expVoodoo).lbl(l -> l.key("dialog.template.voodoomem")).cmb(c -> c.tooltip("dialog.template.voodoomemsize.tooltip").items("profile", "voodoomemsize_staging0810")).section("voodoo").item("voodoo_memsize").build(metaControls_).init(configurable);
		Chain.on(expVoodoo).lbl(l -> l.key("dialog.template.voodoomaxmem")).but(b -> b.tooltip("dialog.template.voodoomaxmem.tooltip")).section("voodoo").item("voodoo_maxmem").build(metaControls_).init(configurable);
		Chain.on(expVoodoo).lbl(l -> l.key("dialog.template.glide")).but(b -> b.tooltip("dialog.template.glide.tooltip")).section("glide", "voodoo").item("glide", "glide").build(metaControls_).init(configurable);
		Chain.on(expVoodoo).lbl(l -> l.key("dialog.template.lfbglide")).cmb(c -> c.tooltip("dialog.template.lfbglide.tooltip").items("profile", configurable.lfbglideSectionItem()).dynItem(GenerationAwareConfigurable::lfbglideSectionItem))
			.section("glide", "voodoo").item("lfb", "lfb").build(metaControls_).init(configurable);
		Chain.on(expVoodoo).lbl(l -> l.key("dialog.template.splash3dfx")).but(b -> b.tooltip("dialog.template.splash3dfx.tooltip")).section("glide", "voodoo").item("splash", "splash").build(metaControls_).init(configurable);
		Chain.on(expVoodoo).lbl(l -> l.key("dialog.template.voodoomultithreading")).cmb(c -> c.tooltip("dialog.template.voodoomultithreading.tooltip").items("profile", "voodoothreads_staging0820").editable())
			.section("voodoo").item("voodoo_threads").build(metaControls_).init(configurable);
		Chain.on(expVoodoo).lbl(l -> l.key("dialog.template.voodoobilinearfiltering")).but(b -> b.tooltip("dialog.template.voodoobilinearfiltering.tooltip")).section("voodoo").item("voodoo_bilinear_filtering").build(metaControls_).init(configurable);
		return composite;
	}
		
	protected Composite createAudioPage(TemplateProfileBase configurable, Composite parent) {
		Composite generalGroup = createPage("dialog.template.tab.audio", parent, 3);
		Chain.on(generalGroup).lbl(l -> l.key("dialog.template.silentmode")).but(b -> b.horSpan(2).tooltip("dialog.template.silentmode.tooltip")).section("mixer").item("nosound").build(metaControls_).init(configurable);
		Chain.on(generalGroup).lbl(l -> l.key("dialog.template.samplerate")).cmb(c -> c.horSpan(2).tooltip("dialog.template.samplerate.tooltip").items("profile", "rate")).section("mixer").item(
			"rate").build(metaControls_).init(configurable);
		Chain.on(generalGroup).lbl(l -> l.key("dialog.template.blocksize")).cmb(c -> c.horSpan(2).tooltip("dialog.template.blocksize.tooltip").items("profile", "blocksize")).section("mixer").item(
			"blocksize").build(metaControls_).init(configurable);
		Chain.on(generalGroup).lbl(l -> l.key("dialog.template.prebuffer")).cmb(c -> c.horSpan(2).editable().tooltip("dialog.template.prebuffer.tooltip").items("profile", "prebuffer")).section(
			"mixer").item("prebuffer").build(metaControls_).init(configurable);
		Chain chnMixer = Chain.on(generalGroup).lbl(l -> l.key("dialog.template.mixercommand")).txt(t -> t.tooltip("dialog.template.mixercommand.tooltip")).autoexec(Autoexec::getMixer, Autoexec::setMixer).but(b -> b.text().key("dialog.template.mixercommand.button").tooltip("dialog.template.mixercommand.button.tooltip")).build(
			metaControls_).init(configurable);
		chnMixer.getButton().addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				String command = doOpenMixerDialog(chnMixer.getText().getText());
				if (command != null)
					chnMixer.getText().setText(command);
			}
		});
		
		GridData gd = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 3, 1);
		gd.verticalIndent = 20;
		Group audioExpGroup = Group_.on(generalGroup).layoutData(gd).layout(new GridLayout(5, false)).key(
			"dialog.template.tab.experimentaloptions").build();
		Chain.on(audioExpGroup).lbl(l -> l.key("dialog.template.mutewheninactive")).but(b -> b.tooltip("dialog.template.mutewheninactive.tooltip")).section("sdl").item("mute_when_inactive")
			.build(metaControls_).init(configurable);
		Label_.on(audioExpGroup).grabHorSpace().build();
		Chain.on(audioExpGroup).lbl(l -> l.key("dialog.template.audiocrossfeed")).cmb(c -> c.tooltip("dialog.template.audiocrossfeed.tooltip").items("profile", "audiocrossfeed_staging0810"))
			.section("mixer").item("crossfeed").build(metaControls_).init(configurable);
		
		Chain.on(audioExpGroup).lbl(l -> l.key("dialog.template.sampleaccurate")).but(b -> b.tooltip("dialog.template.sampleaccurate.tooltip")).section("mixer").item("sample accurate")
			.build(metaControls_).init(configurable);
		Label_.on(audioExpGroup).grabHorSpace().build();
		Chain.on(audioExpGroup).lbl(l -> l.key("dialog.template.audioreverb")).cmb(c -> c.tooltip("dialog.template.audioreverb.tooltip").items("profile", "audioreverb_staging0810"))
			.section("mixer").item("reverb").build(metaControls_).init(configurable);
	
		Chain.on(audioExpGroup).lbl(l -> l.key("dialog.template.audionegotiate")).but(b -> b.tooltip("dialog.template.audionegotiate.tooltip")).section("mixer").item("negotiate")
			.build(metaControls_).init(configurable);
		Label_.on(audioExpGroup).grabHorSpace().build();
		Chain.on(audioExpGroup).lbl(l -> l.key("dialog.template.audiochorus")).cmb(c -> c.tooltip("dialog.template.audiochorus.tooltip").items("profile", "audiochorus_staging0810"))
			.section("mixer").item("chorus").build(metaControls_).init(configurable);
		
		Chain.on(audioExpGroup).lbl(l -> l.key("dialog.template.swapstereo")).but(b -> b.tooltip("dialog.template.swapstereo.tooltip")).section("mixer").item("swapstereo")
			.build(metaControls_).init(configurable);
		Label_.on(audioExpGroup).grabHorSpace().build();
		Chain.on(audioExpGroup).lbl(l -> l.key("dialog.template.audioleveling")).but(b -> b.tooltip("dialog.template.audioleveling.tooltip")).section("mixer").item("compressor")
			.build(metaControls_).init(configurable);

		Chain.on(audioExpGroup).lbl(l -> l.key("dialog.template.audiodenoiser")).but(b -> b.tooltip("dialog.template.audiodenoiser.tooltip")).section("mixer").item("denoiser")
			.build(metaControls_).init(configurable);
		Label_.on(audioExpGroup).grabHorSpace().build();
		Chain.on(audioExpGroup).lbl(l -> l.key("dialog.template.harddisknoise")).cmb(c -> c.tooltip("dialog.template.harddisknoise.tooltip").items("profile", "disknoise_staging0830"))
			.section("disknoise").item("hard_disk_noise").build(metaControls_).init(configurable);

		Label_.on(audioExpGroup).horSpan(3).build();
		Chain.on(audioExpGroup).lbl(l -> l.key("dialog.template.floppydisknoise")).cmb(c -> c.tooltip("dialog.template.floppydisknoise.tooltip").items("profile", "disknoise_staging0830"))
			.section("disknoise").item("floppy_disk_noise").build(metaControls_).init(configurable);
		return generalGroup;
	}
	
	protected Composite createMidiPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.audio", "dialog.template.tab.midi", parent, 2);
		Chain.on(composite).lbl(l -> l.key("dialog.template.mpu401")).cmb(c -> c.tooltip("dialog.template.mpu401.tooltip").items("profile", "mpu401")).section("midi", "midi").item(
				"intelligent", "mpu401").convert(new DaControlConvertor() {
					@Override
					public String toConfValue(String existingValue, String[] values) {
						return values[0];
					}

					@Override
					public String toConfValueForDisplay(String[] values) {
						return toConfValue(null, values);
					}

					@Override
					public String[] toControlValues(String value) {
						if (value == null)
							return new String[0];
						return new String[] {value};
					}

					@Override
					public String[] toConfValues(String[] values) {
						String[] result = new String[2];
						result[0] = String.valueOf(!values[0].equalsIgnoreCase("none"));
						result[1] = String.valueOf(!values[0].equalsIgnoreCase("uart"));
						return result;
					}

					@Override
					public String[] toControlValues(String[] values) {
						boolean intelligent = Boolean.parseBoolean(values[0]);
						boolean mpu = Boolean.parseBoolean(values[1]);
						return new String[] {mpu ? intelligent ? "intelligent": "uart": "none"};
					}
				}).build(metaControls_).init(configurable);

		org.eclipse.swt.widgets.Combo midiDevice = Chain.on(composite).lbl(l -> l.key("dialog.template.mididevice")).cmb(c -> c.tooltip("dialog.template.mididevice.tooltip").items("profile", configurable.midideviceSectionItem()).dynItem(GenerationAwareConfigurable::midideviceSectionItem))
			.section("midi").item("device", "mididevice").build(metaControls_).init(configurable).getCombo();
		Text midiConfig = Chain.on(composite).lbl(l -> l.key("dialog.template.midiconfig")).txt(t -> t.tooltip("dialog.template.midiconfig.tooltip")).section("midi").item("config", "midiconfig").build(
			metaControls_).init(configurable).getText();
		sameWidth(midiDevice, midiConfig); // alpha 48: ends where the MIDI device ends
		
		GridData gd = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 2, 1);
		gd.verticalIndent = 20;
		Group midiExpGroup = Group_.on(composite).layoutData(gd).layout(new GridLayout(3, false)).key(
				"dialog.template.tab.experimentaloptions").build();
		Chain.on(midiExpGroup).lbl(l -> l.key("dialog.template.midisamplerate")).cmb(c -> c.tooltip("dialog.template.midisamplerate.tooltip").items("profile", "midisamplerate_x20240301")).section("midi").item("samplerate").build(
				metaControls_).init(configurable);
		Label_.on(midiExpGroup).build(); // alpha 50: the third column is for the button of the folder
		Chain.on(midiExpGroup).lbl(l -> l.key("dialog.template.mpubase")).cmb(c -> c.tooltip("dialog.template.mpubase.tooltip").items("profile", "mpubase_x20240301")).section("midi").item("mpubase").build(
				metaControls_).init(configurable);
		Label_.on(midiExpGroup).build(); // alpha 50: the third column is for the button of the folder
		Chain.on(midiExpGroup).lbl(l -> l.key("dialog.template.mpuirq")).cmb(c -> c.tooltip("dialog.template.mpuirq.tooltip").items("profile", "mpuirq_x20240301")).section("midi").item("mpuirq").build(
				metaControls_).init(configurable);
		Label_.on(midiExpGroup).build(); // alpha 50: the third column is for the button of the folder
		Chain.on(midiExpGroup).lbl(l -> l.key("dialog.template.rawmidioutput")).but(b -> b.tooltip("dialog.template.rawmidioutput.tooltip")).section("midi").item("raw_midi_output")
			.build(metaControls_).init(configurable);
		Label_.on(midiExpGroup).build(); // alpha 50: the third column is for the button of the folder
		Chain.on(midiExpGroup).lbl(l -> l.key("dialog.template.soundcanvasmodel")).cmb(c -> c.tooltip("dialog.template.soundcanvasmodel.tooltip").items("profile", "soundcanvasmodel_staging0830"))
			.section("soundcanvas").item("soundcanvas_model").build(metaControls_).init(configurable);
		Label_.on(midiExpGroup).build(); // alpha 50: the third column is for the button of the folder
		// alpha 50: with a button to look for the folder, as the folder of the MT-32 has
		Text romDir = Chain.on(midiExpGroup).lbl(l -> l.key("dialog.template.soundcanvasromdir")).txt(t -> t.tooltip("dialog.template.soundcanvasromdir.tooltip"))
			.but(b -> b.browse(true, Button_.BrowseType.DIR, Button_.CanonicalType.NONE, false)).section("soundcanvas").item("soundcanvas_rom_dir").build(metaControls_).init(configurable).getText();
		shorter(romDir, 400); // alpha 48: a folder: twice as long
		scRomDirText_ = romDir;
		followRomDir(romDir);
		Chain.on(midiExpGroup).lbl(l -> l.key("dialog.template.soundcanvasfilter")).cmb(c -> c.editable().tooltip("dialog.template.soundcanvasfilter.tooltip").items(new String[] {"on", "off"}))
			.section("soundcanvas").item("soundcanvas_filter").build(metaControls_).init(configurable);
		Label_.on(midiExpGroup).build(); // alpha 50: the third column is for the button of the folder
		// which ROMs the DOSBox version finds (DOSBox Staging, DOSBox-X): an MT-32 or Sound Canvas without them stays silent
		romGroup(composite, configurable);
		addAdditionalOptions(composite, 2, configurable,
			field("dialog.template.x.rolandgssysex", 'b', "midi", null, "roland gs sysex", null));
		return composite;
	}
	
	/**
	 * A frame "ROMs" as the one of the experimental options: per device that needs them (MT-32/CM-32L, Sound Canvas) the models
	 * and versions the DOSBox version finds, aligned below each other; only where the DOSBox version emulates the device.
	 */
	private void romGroup(Composite composite, TemplateProfileBase configurable) {
		java.util.function.Consumer<TemplateProfileBase> update = infoGroup(composite, 2, "dialog.template.roms", configurable, new String[] {"MT-32/CM-32L:", "Sound Canvas:"}, // the names of the devices, in all languages
			(c, r) -> romValue(c, r == 0), null);
		romRefresh_ = () -> update.accept(configurable);
	}

	// alpha 50: the folders of the ROMs as they stand in their fields: the frame "ROMs" follows them at once (a folder chosen
	// with the button shows its ROMs right away, not only after the profile was saved and opened again)
	private Text mt32RomDirText_, scRomDirText_;
	private Runnable romRefresh_;
	private boolean romRefreshDue_;

	/** a field of a folder of ROMs: the frame "ROMs" is filled anew shortly after it changed */
	private void followRomDir(Text field) {
		if (field == null)
			return;
		field.addModifyListener(e -> {
			if (romRefreshDue_ || (romRefresh_ == null))
				return;
			romRefreshDue_ = true;
			field.getDisplay().timerExec(350, () -> {
				romRefreshDue_ = false;
				if (!field.isDisposed() && (romRefresh_ != null))
					romRefresh_.run();
			});
		});
	}

	private static String fieldOr(Text field, String stored) {
		return (field != null) && !field.isDisposed() ? field.getText(): stored;
	}

	/**
	 * A frame with rows "name: value" (the values aligned below each other) that depend on the DOSBox version, set anew when
	 * it changes; a row with the value null is left out, the frame if all are; at the same distance to the frames around it as
	 * those have to each other.
	 */
	private java.util.function.Consumer<TemplateProfileBase> infoGroup(Composite composite, int span, String key, TemplateProfileBase configurable, String[] names,
			java.util.function.BiFunction<TemplateProfileBase, Integer, String> values, java.util.function.Function<TemplateProfileBase, String> tooltip) {
		GridData groupData = new GridData(SWT.FILL, SWT.FILL, true, false, span, 1);
		groupData.verticalIndent = 20;
		Group group = Group_.on(composite).layoutData(groupData).layout(new GridLayout(2, false)).key(key).build();
		org.eclipse.swt.widgets.Label[][] rows = new org.eclipse.swt.widgets.Label[names.length][2];
		for (int r = 0; r < names.length; r++) {
			rows[r][0] = new org.eclipse.swt.widgets.Label(group, SWT.NONE);
			rows[r][0].setText(names[r]);
			rows[r][0].setLayoutData(new GridData(SWT.BEGINNING, SWT.BEGINNING, false, false));
			rows[r][1] = new org.eclipse.swt.widgets.Label(group, SWT.WRAP);
			GridData vd = new GridData(SWT.FILL, SWT.BEGINNING, true, false, names[r].isEmpty() ? 2: 1, 1); // no name: the value alone
			vd.widthHint = 380;
			rows[r][1].setLayoutData(vd);
		}
		java.util.function.Consumer<TemplateProfileBase> update = c -> {
			if (group.isDisposed())
				return;
			boolean any = false;
			for (int r = 0; r < names.length; r++) {
				String value;
				try {
					value = (c == null) || (c.getDosboxVersion() == null) ? null: values.apply(c, r);
				} catch (RuntimeException e) {
					value = null; // a note only: never in the way of editing the profile
				}
				boolean show = value != null;
				any |= show;
				rows[r][1].setText(StringUtils.defaultString(value));
				for (int i = 0; i < 2; i++) {
					boolean here = show && ((i == 1) || !names[r].isEmpty());
					rows[r][i].setVisible(here);
					((GridData)rows[r][i].getLayoutData()).exclude = !here;
				}
			}
			if (tooltip != null) { // the explanation, on the frame and its rows
				String tip;
				try {
					tip = c == null ? null: tooltip.apply(c);
				} catch (RuntimeException e) {
					tip = null;
				}
				group.setToolTipText(tip);
				for (org.eclipse.swt.widgets.Label[] row: rows)
					for (org.eclipse.swt.widgets.Label l: row)
						l.setToolTipText(tip);
			}
			group.setVisible(any);
			groupData.exclude = !any;
			composite.layout(true, true);
		};
		update.accept(configurable);
		versionNotes_.add(update);
		return update;
	}

	/**
	 * The folder ULTRASND with the patch files of the Gravis Ultrasound beside DOSBox (its program or configuration), and
	 * where the games look for it (ultradir, inside DOS): DOSBox does not use the one beside it by itself.
	 */
	private String gusValue(TemplateProfileBase c, int row) {
		org.dbgl.util.MidiRoms.Found found = org.dbgl.util.MidiRoms.ultrasnd(c.getDosboxVersion());
		if (found.dir() == null)
			return text_.get("dialog.template.roms.none");
		if (!found.models().isEmpty()) // the version of the patch library (ULTRASND.INI)
			return text_.get("dialog.template.gus.foundversion", new Object[] {found.dir().getPath(), found.files(), found.models().get(0)});
		return text_.get("dialog.template.gus.found", new Object[] {found.dir().getPath(), found.files()});
	}

	/** "CM-32L, MT-32 (v1.07)" and the folder, or that there are none; null where the DOSBox version has no such emulation */
	private String romValue(TemplateProfileBase c, boolean mt32) {
		GenerationAwareConfigurable.Generation gen = c.getGeneration();
		if (gen == null)
			return null;
		int family = GenerationAwareConfigurable.familyIdx(gen);
		boolean staging = family == GenerationAwareConfigurable.familyIdx(GenerationAwareConfigurable.Generation.staging_0830);
		boolean x = family == GenerationAwareConfigurable.familyIdx(GenerationAwareConfigurable.Generation.x_20241001);
		if (mt32 ? !(staging || x): (gen != GenerationAwareConfigurable.Generation.staging_0830))
			return null;
		Configuration combined = c.getCombinedConfigurationForReading();
		org.dbgl.util.MidiRoms.Found found = mt32
				? org.dbgl.util.MidiRoms.mt32(c.getDosboxVersion(), fieldOr(mt32RomDirText_, x ? combined.getValue("midi", "mt32.romdir"): combined.getValue("mt32", "romdir")), x)
				: org.dbgl.util.MidiRoms.soundCanvas(c.getDosboxVersion(), fieldOr(scRomDirText_, combined.getValue("soundcanvas", "soundcanvas_rom_dir")));
		if (found.dir() == null)
			return text_.get("dialog.template.roms.none");
		String models; // recognised by their checksums, as DOSBox does it: a model a line
		if (found.otherNames())
			models = text_.get("dialog.template.roms.xnames");
		else if (found.models().isEmpty())
			models = text_.get("dialog.template.roms.incomplete");
		else
			models = String.join("\n", found.models());
		String result = models + "\n" + text_.get("dialog.template.roms.in", new Object[] {found.dir().getPath(), found.files()});
		if (!mt32 && !org.dbgl.util.MidiRoms.soundCanvasPlugin(c.getDosboxVersion()))
			result += "\n" + text_.get("dialog.template.roms.noplugin");
		return result;
	}

	/** alpha 52: below the SoundFont: a folder for SoundFonts (kept in DBGL), and how many were found where */
	private void createSoundfontRow(Composite grid, org.eclipse.swt.widgets.Combo combo) {
		new org.eclipse.swt.widgets.Label(grid, SWT.NONE);
		Composite row = new Composite(grid, SWT.NONE);
		row.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		GridLayout layout = new GridLayout(2, false);
		layout.marginWidth = layout.marginHeight = 0;
		row.setLayout(layout);
		org.eclipse.swt.widgets.Label info = new org.eclipse.swt.widgets.Label(row, SWT.WRAP);
		Runnable fill = () -> {
			TemplateProfileBase c = currentConfigurable();
			String dir = null;
			try {
				dir = c == null ? null: c.getCombinedConfigurationForReading().getValue("fluidsynth", "soundfont_dir");
			} catch (RuntimeException e) {
				// none
			}
			org.dbgl.util.SoundFonts.Found found = org.dbgl.util.SoundFonts.find(c == null ? null: c.getDosboxVersion(), dir);
			String current = combo.getText();
			combo.setItems(found.files().stream().map(java.io.File::getPath).toArray(String[]::new));
			combo.setText(current);
			// the folders the SoundFonts are in (the others in the tooltip): at most two, the list stays short
			java.util.List<String> with = found.folders().stream().filter(d -> found.files().stream().anyMatch(f -> f.toPath().startsWith(d.toPath()))).map(java.io.File::getPath).toList();
			String shown = String.join(", ", with.subList(0, Math.min(2, with.size()))) + (with.size() > 2 ? ", ...": "");
			info.setText(found.files().isEmpty() ? text_.get("dialog.template.fluidsynth.soundfonts.none")
					: text_.get("dialog.template.fluidsynth.soundfonts.found", new Object[] {found.files().size(), shown}));
			info.setToolTipText(found.folders().stream().map(java.io.File::getPath).collect(java.util.stream.Collectors.joining("\n")));
			row.layout(true);
			grid.layout(true);
		};
		Button_.on(row).imageText(org.dbgl.service.ImageService.IMG_FOLDER, "dialog.template.fluidsynth.soundfontfolder").tooltip("dialog.template.fluidsynth.soundfontfolder.tooltip")
				.listen(new SelectionAdapter() {
					@Override
					public void widgetSelected(SelectionEvent event) {
						org.eclipse.swt.widgets.DirectoryDialog dialog = new org.eclipse.swt.widgets.DirectoryDialog(shell_);
						SettingsService settings = SettingsService.getInstance();
						if (settings.hasValue("gui", org.dbgl.util.SoundFonts.SETTING))
							dialog.setFilterPath(settings.getValue("gui", org.dbgl.util.SoundFonts.SETTING));
						String chosen = dialog.open();
						if (chosen == null)
							return;
						settings.setValue("gui", org.dbgl.util.SoundFonts.SETTING, chosen);
						fill.run();
					}
				}).ctrl();
		GridData infoData = new GridData(SWT.FILL, SWT.CENTER, true, false);
		infoData.widthHint = 380;
		info.setLayoutData(infoData);
		info.moveBelow(null); // after the button
		fill.run();
	}

	protected Composite createFluidsynthPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.midi", "dialog.template.tab.fluidsynth", parent, 1);
		Group fluidExpGroup = Group_.on(composite).layoutData(new GridData(SWT.FILL, SWT.FILL, true, false)).layout(new GridLayout(3, false)).key(
			"dialog.template.tab.experimentaloptions").build();
		Chain.on(fluidExpGroup).lbl(l -> l.key("dialog.template.fluidsynth.driver")).cmb(c -> c.tooltip("dialog.template.fluidsynth.driver.tooltip").horSpan(2).items("profile", configurable.fluidsynthdriverSectionItem()).dynItem(GenerationAwareConfigurable::fluidsynthdriverSectionItem))
			.section("midi").item("fluid.driver").build(metaControls_).init(configurable);
		// alpha 52: a list of the SoundFonts found (still to be typed in or chosen with "..."), a folder for them, what was found
		Chain soundfontChain = Chain.on(fluidExpGroup).lbl(l -> l.key("dialog.template.fluidsynth.soundfont")).cmb(c -> c.tooltip("dialog.template.fluidsynth.soundfont.tooltip").editable().wide()
				.items(configurable.soundfontValues()).dynItems(GenerationAwareConfigurable::soundfontValues)).but(b -> b.browse(true, Button_.BrowseType.FILE, Button_.CanonicalType.NONE, false)).section(
				"midi", "fluidsynth").item("fluid.soundfont", "soundfont").build(metaControls_).init(configurable);
		((GridData)soundfontChain.getCombo().getLayoutData()).widthHint = 420; // a path
		soundfontChain.getCombo().setData(org.dbgl.gui.controls.GridCompactor.KEEP_WIDTH, Boolean.TRUE);
		createSoundfontRow(fluidExpGroup, soundfontChain.getCombo());
		Chain.on(fluidExpGroup).lbl(l -> l.key("dialog.template.fluidsynth.samplerate")).cmb(c -> c.tooltip("dialog.template.fluidsynth.samplerate.tooltip").horSpan(2).items("profile", "fluidsynthsamplerate_ecer4482")).section("midi").item("fluid.samplerate").build(
				metaControls_).init(configurable);
		Chain.on(fluidExpGroup).lbl(l -> l.key("dialog.template.fluidsynth.gain")).spn(s -> s.digits(1).tooltip("dialog.template.fluidsynth.gain.tooltip").horSpan(2)).section("midi").item("fluid.gain").build(metaControls_).init(configurable);
		Chain.on(fluidExpGroup).lbl(l -> l.key("dialog.template.fluidsynth.chorus")).cmb(c -> c.tooltip("dialog.template.fluidsynth.chorus.tooltip").horSpan(2).editable().items("profile", "fluidsynthchorus_staging0810")).section("fluidsynth").item("fsynth_chorus").build(
				metaControls_).init(configurable);
		Chain.on(fluidExpGroup).lbl(l -> l.key("dialog.template.fluidsynth.reverb")).cmb(c -> c.tooltip("dialog.template.fluidsynth.reverb.tooltip").horSpan(2).editable().items("profile", "fluidsynthreverb_staging0810")).section("fluidsynth").item("fsynth_reverb").build(
				metaControls_).init(configurable);
		Chain.on(fluidExpGroup).lbl(l -> l.key("dialog.template.fluidsynth.filter")).txt(t -> t.tooltip("dialog.template.fluidsynth.filter.tooltip").horSpan(2)).section("fluidsynth").item("fsynth_filter").build(metaControls_).init(configurable);
		Text soundfontDir = Chain.on(fluidExpGroup).lbl(l -> l.key("dialog.template.fluidsynth.soundfontdir")).txt(t -> t.tooltip("dialog.template.fluidsynth.soundfontdir.tooltip")).but(b -> b.browse(false, Button_.BrowseType.DIR, Button_.CanonicalType.NONE, false))
			.section("fluidsynth").item("soundfont_dir").build(metaControls_).init(configurable).getText();
		if (soundfontDir.getLayoutData() instanceof GridData sd) { // alpha 52: as wide as the SoundFont above it, its button below the other
			sd.widthHint = 420;
			sd.horizontalAlignment = SWT.FILL;
			soundfontDir.setData(org.dbgl.gui.controls.GridCompactor.KEEP_WIDTH, Boolean.TRUE);
		}
		Chain.on(fluidExpGroup).lbl(l -> l.key("dialog.template.fluidsynth.soundfontvolume")).spn(s -> s.min(1).max(800).tooltip("dialog.template.fluidsynth.soundfontvolume.tooltip").horSpan(2))
			.section("fluidsynth").item("soundfont_volume").build(metaControls_).init(configurable);
		addAdditionalOptions(composite, 1, configurable,
			field("dialog.template.x.fluidreverb", 'c', "midi", null, "fluid.reverb", null, "yes", "no"),
			field("dialog.template.x.fluidreverbroomsize", 't', "midi", null, "fluid.reverb,roomsize", "fluid.reverb.roomsize"),
			field("dialog.template.x.fluidreverbdamping", 't', "midi", null, "fluid.reverb.damping", null),
			field("dialog.template.x.fluidreverbwidth", 't', "midi", null, "fluid.reverb.width", null),
			field("dialog.template.x.fluidreverblevel", 't', "midi", null, "fluid.reverb.level", null),
			field("dialog.template.x.fluidchorus", 'c', "midi", null, "fluid.chorus", null, "yes", "no"),
			field("dialog.template.x.fluidchorusnumber", 't', "midi", null, "fluid.chorus.number", null),
			field("dialog.template.x.fluidchoruslevel", 't', "midi", null, "fluid.chorus.level", null),
			field("dialog.template.x.fluidchorusspeed", 't', "midi", null, "fluid.chorus.speed", null),
			field("dialog.template.x.fluidchorusdepth", 't', "midi", null, "fluid.chorus.depth", null),
			field("dialog.template.x.fluidchorustype", 'c', "midi", null, "fluid.chorus.type", null, "0", "1"),
			field("dialog.template.x.fluidpolyphony", 't', "midi", null, "fluid.polyphony", null),
			field("dialog.template.x.fluidcores", 'c', "midi", null, "fluid.cores", null, "default", "1", "2", "4"),
			field("dialog.template.x.fluidperiods", 'c', "midi", null, "fluid.periods", null, "default", "8", "16"),
			field("dialog.template.x.fluidperiodsize", 'c', "midi", null, "fluid.periodsize", null, "default", "512", "1024"));
		return composite;
	}
	
	protected Composite createMt32Page(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.midi", "dialog.template.tab.mt32", parent, 1);
		Group mt32ExpGroup = Group_.on(composite).layoutData(new GridData(SWT.FILL, SWT.FILL, true, false)).layout(new GridLayout(6, false)).key(
			"dialog.template.tab.experimentaloptions").build();
		Chain.on(mt32ExpGroup).lbl(l -> l.key("dialog.template.mt32.model")).cmb(c -> c.tooltip("dialog.template.mt32.model.tooltip").items("profile", configurable.mt32modelSectionItem()).dynItem(GenerationAwareConfigurable::mt32modelSectionItem))
			.section("mt32", "midi").item("model", "mt32.model").build(metaControls_).init(configurable);
		Label_.on(mt32ExpGroup).build();
		Chain.on(mt32ExpGroup).lbl(l -> l.key("dialog.template.mt32.dac")).cmb(c -> c.tooltip("dialog.template.mt32.dac.tooltip").items("profile", "mt32dac_ecer4482").editable()).section("midi").item("mt32.dac").build(metaControls_).init(configurable);
		Label_.on(mt32ExpGroup).build();
		
		mt32RomDirText_ = Chain.on(mt32ExpGroup).lbl(l -> l.key("dialog.template.mt32.romdir")).txt(t -> t.horSpan(4).tooltip("dialog.template.mt32.romdir.tooltip")).but(b -> b.browse(true, Button_.BrowseType.DIR, Button_.CanonicalType.NONE, false)).section("midi", "mt32").item(
			"mt32.romdir", "romdir").build(metaControls_).init(configurable).getText();
		followRomDir(mt32RomDirText_);
		
		Chain.on(mt32ExpGroup).lbl(l -> l.key("dialog.template.mt32.rate")).cmb(c -> c.tooltip("dialog.template.mt32.rate.tooltip").items("profile", "mt32rate_ecer4482")).section("midi").item(
				"mt32.rate").build(metaControls_).init(configurable);
		Label_.on(mt32ExpGroup).build();
		Chain.on(mt32ExpGroup).lbl(l -> l.key("dialog.template.mt32.gain")).spn(s -> s.tooltip("dialog.template.mt32.gain.tooltip").min(0).max(1000)).section("midi").item("mt32.output.gain").build(metaControls_).init(configurable);
		Label_.on(mt32ExpGroup).build();
		
		Chain.on(mt32ExpGroup).lbl(l -> l.key("dialog.template.mt32.analog")).cmb(c -> c.tooltip("dialog.template.mt32.analog.tooltip").items("profile", "mt32analog_ecer4482")).section("midi").item("mt32.analog").build(metaControls_).init(configurable);
		Label_.on(mt32ExpGroup).build();
		Chain.on(mt32ExpGroup).lbl(l -> l.key("dialog.template.mt32.chunk")).spn(s -> s.tooltip("dialog.template.mt32.chunk.tooltip").min(2).max(100)).section("midi").item("mt32.chunk").build(metaControls_).init(configurable);
		Label_.on(mt32ExpGroup).build();
		
		Chain.on(mt32ExpGroup).lbl(l -> l.key("dialog.template.mt32.srcquality")).cmb(c -> c.tooltip("dialog.template.mt32.srcquality.tooltip").items("profile", "mt32srcquality_ecer4482")).section("midi").item("mt32.src.quality").build(
				metaControls_).init(configurable);
		Label_.on(mt32ExpGroup).build();
		Chain.on(mt32ExpGroup).lbl(l -> l.key("dialog.template.mt32.prebuffer")).spn(s -> s.tooltip("dialog.template.mt32.prebuffer.tooltip").min(3).max(200)).section("midi").item("mt32.prebuffer").build(metaControls_).init(configurable);
		Label_.on(mt32ExpGroup).build();
		
		Chain.on(mt32ExpGroup).lbl(l -> l.key("dialog.template.mt32.niceampramp")).but(b -> b.tooltip("dialog.template.mt32.niceampramp.tooltip")).section("midi").item("mt32.niceampramp").build(metaControls_).init(configurable);
		Label_.on(mt32ExpGroup).build();
		Chain.on(mt32ExpGroup).lbl(l -> l.key("dialog.template.mt32.partials")).spn(s -> s.tooltip("dialog.template.mt32.partials.tooltip").min(0).max(256)).section("midi").item("mt32.partials").build(metaControls_).init(configurable);
		Label_.on(mt32ExpGroup).build();
		
		Chain.on(mt32ExpGroup).lbl(l -> l.key("dialog.template.mt32.reverbmode")).cmb(c -> c.tooltip("dialog.template.mt32.reverbmode.tooltip").items("profile", "mt32reverbmode_ecer4482")).section("midi").item("mt32.reverb.mode").build(
			metaControls_).init(configurable);
		Label_.on(mt32ExpGroup).build();
		Chain.on(mt32ExpGroup).lbl(l -> l.key("dialog.template.mt32.reverboutputgain")).spn(s -> s.tooltip("dialog.template.mt32.reverboutputgain.tooltip").min(0).max(1000)).section("midi").item("mt32.reverb.output.gain").build(metaControls_).init(configurable);
		Label_.on(mt32ExpGroup).build();
		
		Chain.on(mt32ExpGroup).lbl(l -> l.key("dialog.template.mt32.reverbtime")).cmb(c -> c.tooltip("dialog.template.mt32.reverbtime.tooltip").items("profile", "mt32reverbtime_ecer4482")).section("midi").item("mt32.reverb.time").build(
			metaControls_).init(configurable);
		Label_.on(mt32ExpGroup).build();
		Chain.on(mt32ExpGroup).lbl(l -> l.key("dialog.template.mt32.reverblevel")).cmb(c -> c.tooltip("dialog.template.mt32.reverblevel.tooltip").items("profile", "mt32reverblevel_ecer4482")).section("midi").item("mt32.reverb.level").build(
			metaControls_).init(configurable);
		Label_.on(mt32ExpGroup).build();
		
		Chain.on(mt32ExpGroup).lbl(l -> l.key("dialog.template.mt32.filter")).txt(t -> t.tooltip("dialog.template.mt32.filter.tooltip")).section("mt32").item("mt32_filter").build(metaControls_).init(configurable);
		Label_.on(mt32ExpGroup).build();
		Chain.on(mt32ExpGroup).lbl(l -> l.key("dialog.template.swapstereo")).but(b -> b.tooltip("dialog.template.mt32.swapstereo.tooltip")).section("midi").item("mt32.reverse.stereo").build(metaControls_).init(configurable);
		Label_.on(mt32ExpGroup).build();
		
		Chain.on(mt32ExpGroup).lbl(l -> l.key("dialog.template.mt32.multithread")).but(b -> b.tooltip("dialog.template.mt32.multithread.tooltip")).section("midi").item("mt32.thread").build(metaControls_).init(configurable);
		Label_.on(mt32ExpGroup).build();
		Chain.on(mt32ExpGroup).lbl(l -> l.key("dialog.template.mt32.verboselogging")).but(b -> b.tooltip("dialog.template.mt32.verboselogging.tooltip")).section("midi").item("mt32.verbose").build(metaControls_).init(configurable);
		Label_.on(mt32ExpGroup).build();
		
		return composite;
	}
	
	/** DOSBox-X can emulate a second Sound Blaster card, section [sblaster2] */
	protected Composite createSoundBlaster2Page(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.audio", "dialog.template.tab.soundblaster2", parent, 5);
		Chain.on(composite).lbl(l -> l.key("dialog.template.sbtype")).cmb(c -> c.tooltip("dialog.template.sbtype.tooltip").items("profile", configurable.sbtypeSectionItem()).dynItem(GenerationAwareConfigurable::sbtypeSectionItem))
			.section("sblaster2").item("sbtype").build(metaControls_).init(configurable);
		Label_.on(composite).build();
		Chain.on(composite).lbl(l -> l.key("dialog.template.sbaddress")).cmb(c -> c.editable().tooltip("dialog.template.sbaddress.tooltip").items("profile", configurable.sbbaseSectionItem())
				.dynItem(GenerationAwareConfigurable::sbbaseSectionItem)).section("sblaster2").item("sbbase").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.sboplrate")).cmb(c -> c.tooltip("dialog.template.sboplrate.tooltip").items("profile", "oplrate")).section("sblaster2").item("oplrate")
			.build(metaControls_).init(configurable);
		Label_.on(composite).build();
		Chain.on(composite).lbl(l -> l.key("dialog.template.sbirq")).cmb(c -> c.editable().tooltip("dialog.template.sbirq.tooltip").items("profile", configurable.sbirqSectionItem()).dynItem(GenerationAwareConfigurable::sbirqSectionItem))
			.section("sblaster2").item("irq").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.sboplmode")).cmb(c -> c.tooltip("dialog.template.sboplmode.tooltip").items("profile", configurable.oplmodeSectionItem()).dynItem(GenerationAwareConfigurable::oplmodeSectionItem))
			.section("sblaster2").item("oplmode").build(metaControls_).init(configurable);
		Label_.on(composite).build();
		Chain.on(composite).lbl(l -> l.key("dialog.template.sbdma")).cmb(c -> c.editable().tooltip("dialog.template.sbdma.tooltip").items("profile", configurable.sbdmaSectionItem()).dynItem(GenerationAwareConfigurable::sbdmaSectionItem))
			.section("sblaster2").item("dma").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.sboplemu")).cmb(c -> c.tooltip("dialog.template.sboplemu.tooltip").items("profile", configurable.oplemuSectionItem()).dynItem(GenerationAwareConfigurable::oplemuSectionItem))
			.section("sblaster2").item("oplemu").build(metaControls_).init(configurable);
		Label_.on(composite).build();
		Chain.on(composite).lbl(l -> l.key("dialog.template.sbhdma")).cmb(c -> c.editable().tooltip("dialog.template.sbhdma.tooltip").items("profile", configurable.sbhdmaSectionItem()).dynItem(GenerationAwareConfigurable::sbhdmaSectionItem))
			.section("sblaster2").item("hdma").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.mixer")).but(b -> b.tooltip("dialog.template.mixer.tooltip")).section("sblaster2").item("sbmixer").build(metaControls_).init(configurable);
		Label_.on(composite).build();
		Chain.on(composite).lbl(l -> l.key("dialog.template.cms")).cmb(c -> c.editable().tooltip("dialog.template.cms.tooltip").items("profile", configurable.sbcmsSectionItem()).dynItem(GenerationAwareConfigurable::sbcmsSectionItem))
			.section("sblaster2").item("cms").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.sbenablespeaker")).but(b -> b.tooltip("dialog.template.sbenablespeaker.tooltip")).section("sblaster2").item("enable speaker").build(metaControls_).init(configurable);
		Label_.on(composite).build();
		Chain.on(composite).lbl(l -> l.key("dialog.template.goldplay")).but(b -> b.tooltip("dialog.template.goldplay.tooltip")).section("sblaster2").item("goldplay").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.sbenv")).but(b -> b.tooltip("dialog.template.sbenv.tooltip")).section("sblaster2").item("blaster environment variable").build(metaControls_).init(configurable);
		Label_.on(composite).build();
		Chain.on(composite).lbl(l -> l.key("dialog.template.sbrecordingsource")).cmb(c -> c.tooltip("dialog.template.sbrecordingsource.tooltip").items("profile", "sbrecordingsource_x20240301")).section("sblaster2").item("recording source")
			.build(metaControls_).init(configurable);
		return composite;
	}

	protected Composite createSoundBlasterPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.audio", "dialog.template.tab.soundblaster", parent, 5);
		Chain.on(composite).lbl(l -> l.key("dialog.template.sbtype")).cmb(c -> c.tooltip("dialog.template.sbtype.tooltip").items("profile", configurable.sbtypeSectionItem()).dynItem(GenerationAwareConfigurable::sbtypeSectionItem))
			.section("sblaster").item("type", "sbtype").build(metaControls_).init(configurable);
		Label_.on(composite).build();
		Chain.on(composite).lbl(l -> l.key("dialog.template.sbaddress")).cmb(c -> c.tooltip("dialog.template.sbaddress.tooltip").items("profile", configurable.sbbaseSectionItem())
				.dynItem(GenerationAwareConfigurable::sbbaseSectionItem)).section("sblaster").item("base", "sbbase").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.sboplrate")).cmb(c -> c.tooltip("dialog.template.sboplrate.tooltip").items("profile", "oplrate")).section("sblaster").item(
			"oplrate").build(metaControls_).init(configurable);
		Label_.on(composite).build();
		Chain.on(composite).lbl(l -> l.key("dialog.template.sbirq")).cmb(c -> c.tooltip("dialog.template.sbirq.tooltip").items("profile", configurable.sbirqSectionItem()).dynItem(GenerationAwareConfigurable::sbirqSectionItem))
			.section("sblaster").item("irq").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.sboplmode")).cmb(c -> c.tooltip("dialog.template.sboplmode.tooltip").items("profile", configurable.oplmodeSectionItem()).dynItem(GenerationAwareConfigurable::oplmodeSectionItem))
			.section("sblaster").item("oplmode").build(metaControls_).init(configurable);
		Label_.on(composite).build();
		Chain.on(composite).lbl(l -> l.key("dialog.template.sbdma")).cmb(c -> c.tooltip("dialog.template.sbdma.tooltip").items("profile", configurable.sbdmaSectionItem()).dynItem(GenerationAwareConfigurable::sbdmaSectionItem))
			.section("sblaster").item("dma").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.sboplemu")).cmb(c -> c.tooltip("dialog.template.sboplemu.tooltip").items("profile", configurable.oplemuSectionItem()).dynItem(GenerationAwareConfigurable::oplemuSectionItem))
			.section("sblaster").item("oplemu").build(metaControls_).init(configurable);
		Label_.on(composite).build();
		Chain.on(composite).lbl(l -> l.key("dialog.template.sbhdma")).cmb(c -> c.tooltip("dialog.template.sbhdma.tooltip").items("profile", configurable.sbhdmaSectionItem()).dynItem(GenerationAwareConfigurable::sbhdmaSectionItem))
			.section("sblaster").item("hdma").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.mixer")).but(b -> b.tooltip("dialog.template.mixer.tooltip")).section("sblaster").item("mixer", "sbmixer").build(metaControls_).init(configurable);
		
		GridData gd = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 5, 1);
		gd.verticalIndent = 20;
		Group soundblasterExpGroup = Group_.on(composite).layoutData(gd).layout(new GridLayout(5, false)).key(
				"dialog.template.tab.experimentaloptions").build();
		Chain.on(soundblasterExpGroup).lbl(l -> l.key("dialog.template.sbenv")).but(b -> b.tooltip("dialog.template.sbenv.tooltip")).section("sblaster").item("blaster environment variable").build(metaControls_).init(configurable);
		Label_.on(soundblasterExpGroup).grabHorSpace().build();
		Chain.on(soundblasterExpGroup).lbl(l -> l.key("dialog.template.sbwarmup")).spn(s -> s.tooltip("dialog.template.sbwarmup.tooltip").min(0).max(1000)).section("sblaster").item("sbwarmup")
			.build(metaControls_).init(configurable);
		Chain.on(soundblasterExpGroup).lbl(l -> l.key("dialog.template.sbenablespeaker")).but(b -> b.tooltip("dialog.template.sbenablespeaker.tooltip")).section("sblaster").item("enable speaker").build(metaControls_).init(configurable);
		Label_.on(soundblasterExpGroup).grabHorSpace().build();
		Chain.on(soundblasterExpGroup).lbl(l -> l.key("dialog.template.fmstrength")).spn(s -> s.tooltip("dialog.template.fmstrength.tooltip").min(1).max(1000)).section("sblaster").item("fmstrength")
			.build(metaControls_).init(configurable);
		Chain.on(soundblasterExpGroup).lbl(l -> l.key("dialog.template.cms")).cmb(c -> c.editable().tooltip("dialog.template.cms.tooltip").items("profile", configurable.sbcmsSectionItem()).dynItem(GenerationAwareConfigurable::sbcmsSectionItem))
			.section("sblaster").item("cms").build(metaControls_).init(configurable);
		Label_.on(soundblasterExpGroup).grabHorSpace().build();
		Chain.on(soundblasterExpGroup).lbl(l -> l.key("dialog.template.oplremovedcbias")).but(b -> b.tooltip("dialog.template.oplremovedcbias.tooltip")).section("sblaster").item("opl_remove_dc_bias")
			.build(metaControls_).init(configurable);
		Chain.on(soundblasterExpGroup).lbl(l -> l.key("dialog.template.goldplay")).but(b -> b.tooltip("dialog.template.goldplay.tooltip")).section("sblaster").item("goldplay").build(metaControls_).init(configurable);
		Label_.on(soundblasterExpGroup).grabHorSpace().build();
		Chain.on(soundblasterExpGroup).lbl(l -> l.key("dialog.template.sboplfadeout")).cmb(c -> c.editable().tooltip("dialog.template.sboplfadeout.tooltip").items("profile", "sboplfadeout_staging0810"))
			.section("sblaster").item("opl_fadeout").build(metaControls_).init(configurable);
		Chain.on(soundblasterExpGroup).lbl(l -> l.key("dialog.template.sbfilter")).cmb(c -> c.editable().tooltip("dialog.template.sbfilter.tooltip").items("profile", "sbfilter_staging0810")).section("sblaster").item("sb_filter").build(
				metaControls_).init(configurable);
		Label_.on(soundblasterExpGroup).grabHorSpace().build();
		Chain.on(soundblasterExpGroup).lbl(l -> l.key("dialog.template.sboplfilter")).cmb(c -> c.editable().tooltip("dialog.template.sboplfilter.tooltip").items("profile", "sboplfilter_staging0810")).section("sblaster").item("opl_filter").build(
				metaControls_).init(configurable);
		Chain.on(soundblasterExpGroup).lbl(l -> l.key("dialog.template.sbforcefilter")).but(b -> b.tooltip("dialog.template.sbforcefilter.tooltip")).section("sblaster").item("sb_filter_always_on").build(metaControls_).init(configurable);
		Label_.on(soundblasterExpGroup).grabHorSpace().build();
		Chain.on(soundblasterExpGroup).lbl(l -> l.key("dialog.template.sbcmsfilter")).cmb(c -> c.editable().tooltip("dialog.template.sbcmsfilter.tooltip").items("profile", "sbcmsfilter_staging0810")).section("sblaster").item("cms_filter").build(
				metaControls_).init(configurable);
		Chain.on(soundblasterExpGroup).lbl(l -> l.key("dialog.template.sblistentorecordingsource")).but(b -> b.tooltip("dialog.template.sblistentorecordingsource.tooltip")).section("sblaster").item("listen to recording source").build(metaControls_).init(configurable);
		Label_.on(soundblasterExpGroup).grabHorSpace().build();
		Chain.on(soundblasterExpGroup).lbl(l -> l.key("dialog.template.sbretrowavebus")).cmb(c -> c.tooltip("dialog.template.sbretrowavebus.tooltip").items("profile", "sbretrowavebus_x20240301")).section("sblaster").item("retrowave_bus").build(
				metaControls_).init(configurable);
		Chain.on(soundblasterExpGroup).lbl(l -> l.key("dialog.template.sbrecordingsource")).cmb(c -> c.tooltip("dialog.template.sbrecordingsource.tooltip").items("profile", "sbrecordingsource_x20240301")).section("sblaster").item("recording source").build(
				metaControls_).init(configurable);
		Label_.on(soundblasterExpGroup).grabHorSpace().build();
		Chain.on(soundblasterExpGroup).lbl(l -> l.key("dialog.template.retrowaveport")).txt(t -> t.tooltip("dialog.template.retrowaveport.tooltip")).section("sblaster").item("retrowave_port").build(metaControls_).init(configurable);
		Chain.on(soundblasterExpGroup).lbl(l -> l.key("dialog.template.sboplport")).txt(t -> t.tooltip("dialog.template.sboplport.tooltip")).section("sblaster").item("oplport").build(metaControls_).init(configurable);
		Label_.on(soundblasterExpGroup).grabHorSpace().build();
		Chain.on(soundblasterExpGroup).lbl(l -> l.key("dialog.template.sbhardwarebase")).cmb(c -> c.tooltip("dialog.template.sbhardwarebase.tooltip").items("profile", "sbhardwarebase_x20240301")).section("sblaster").item("hardwarebase").build(
				metaControls_).init(configurable);
		addAdditionalOptions(composite, 5, configurable,
			field("dialog.template.x.adlibpcmboost", 'b', "sblaster", null, "adlib pcm boost", null),
			field("dialog.template.x.enableasp", 'b', "sblaster", null, "enable asp", null),
			field("dialog.template.x.disablefiltering", 'b', "sblaster", null, "disable filtering", null),
			field("dialog.template.x.presetsbprostereo", 'b', "sblaster", null, "pre-set sbpro stereo", null),
			field("dialog.template.x.forcedspautoinit", 'b', "sblaster", null, "force dsp auto-init", null),
			field("dialog.template.x.instantdirectdac", 'b', "sblaster", null, "instant direct dac", null),
			field("dialog.template.x.goldplaystereo", 'b', "sblaster", null, "goldplay stereo", null),
			field("dialog.template.x.sampleratelimits", 'b', "sblaster", null, "sample rate limits", null),
			field("dialog.template.x.sblastermindma", 'o', "sblaster", null, "mindma", null),
			field("dialog.template.x.sblasterirqhack", 'o', "sblaster", null, "irq hack", null),
			field("dialog.template.x.emu8kmemsize", 'o', "emu8k", null, "memsize", null),
			field("dialog.template.x.emu8krompath", 'o', "emu8k", null, "rompath", null));
		return composite;
	}
	
	protected Composite createGravisUltrasoundPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.audio", "dialog.template.tab.gravisultrasound", parent, 4);
		Chain.on(composite).lbl(l -> l.key("dialog.template.enablegus")).but(b -> b.horSpan(3).tooltip("dialog.template.enablegus.tooltip")).section("gus").item("gus").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.gusrate")).cmb(c -> c.horSpan(3).tooltip("dialog.template.gusrate.tooltip").items("profile", "gusrate")).section("gus").item("rate", "gusrate").build(
			metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.gusaddress")).cmb(c -> c.horSpan(3).tooltip("dialog.template.gusaddress.tooltip").items("profile", configurable.gusbaseSectionItem()).dynItem(GenerationAwareConfigurable::gusbaseSectionItem))
			.section("gus").item("base", "gusbase").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.gusirq1")).cmb(c -> c.tooltip("dialog.template.gusirq1.tooltip").items("profile", configurable.gusirq1SectionItem()).dynItem(GenerationAwareConfigurable::gusirq1SectionItem))
			.section("gus").item("irq1", "gusirq").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.gusirq2")).cmb(c -> c.tooltip("dialog.template.gusirq1.tooltip").items("profile", "irq2")).section("gus").item("irq2").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.gusdma1")).cmb(c -> c.tooltip("dialog.template.gusdma1.tooltip").items("profile", configurable.gusdma1SectionItem()).dynItem(GenerationAwareConfigurable::gusdma1SectionItem))
			.section("gus").item("dma1", "gusdma").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.gusdma2")).cmb(c -> c.tooltip("dialog.template.gusdma1.tooltip").items("profile", "dma2")).section("gus").item("dma2").build(metaControls_).init(configurable);
		shorter(Chain.on(composite).lbl(l -> l.key("dialog.template.ultradir")).txt(t -> t.horSpan(3).tooltip("dialog.template.ultradir.tooltip")).section("gus").item("ultradir").build(metaControls_).init(configurable).getText(), 240); // alpha 48: a path or a short value, not over the whole width
		// the patch files of the GUS (folder ULTRASND): beside DOSBox, and where the games look for them
		infoGroup(composite, 4, "dialog.template.gus.patches", configurable, new String[] {""}, this::gusValue, c -> text_.get(
			"dialog.template.gus.ingame", new Object[] {StringUtils.defaultIfBlank(StringUtils.trim(c.getCombinedConfigurationForReading().getValue("gus", "ultradir")), "C:\\ULTRASND")}));
		
		GridData gd = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 4, 1);
		gd.verticalIndent = 20;
		Group gusExpGroup = Group_.on(composite).layoutData(gd).layout(new GridLayout(2, false)).key(
				"dialog.template.tab.experimentaloptions").build();
		Chain.on(gusExpGroup).lbl(l -> l.key("dialog.template.gustype")).cmb(c -> c.tooltip("dialog.template.gustype.tooltip").items("profile", "gustype_x20240301"))
			.section("gus").item("gustype").build(metaControls_).init(configurable);
		Chain.on(gusExpGroup).lbl(l -> l.key("dialog.template.gusmemsize")).cmb(c -> c.tooltip("dialog.template.gusmemsize.tooltip").editable().items("profile", "gusmemsize_x20240301"))
			.section("gus").item("gusmemsize").build(metaControls_).init(configurable);
		Chain.on(gusExpGroup).lbl(l -> l.key("dialog.template.gusmastervolume")).spn(s -> s.digits(2).tooltip("dialog.template.gusmastervolume.tooltip"))
			.section("gus").item("gus master volume").build(metaControls_).init(configurable);
		Chain.on(gusExpGroup).lbl(l -> l.key("dialog.template.gusglobalregisterreadalias")).cmb(c -> c.tooltip("dialog.template.gusglobalregisterreadalias.tooltip").items("profile", "gusglobalregisterreadalias_x20240301"))
			.section("gus").item("global register read alias").build(metaControls_).init(configurable);
		shorter(Chain.on(gusExpGroup).lbl(l -> l.key("dialog.template.gusfilter")).txt(t -> t.tooltip("dialog.template.gusfilter.tooltip")).section("gus").item("gus_filter").build(metaControls_).init(configurable).getText(), 80); // alpha 48: a short value (a third of before)
	
		addAdditionalOptions(composite, 4, configurable,
			field("dialog.template.x.gusautoamp", 'b', "gus", null, "autoamp", null),
			field("dialog.template.x.gusgusfixedrenderrate", 'b', "gus", null, "gus fixed render rate", null),
			field("dialog.template.x.gusirqhack", 'o', "gus", null, "irq hack", null));
		return composite;
	}
	
	protected Composite createPCSpeakerPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.audio", "dialog.template.tab.pcspeaker", parent, 2);
		Chain.on(composite).lbl(l -> l.key("dialog.template.enablepcspeaker")).cmb(c -> c.tooltip("dialog.template.enablepcspeaker.tooltip").items("profile", configurable.pcspeakerSectionItem()).dynItem(GenerationAwareConfigurable::pcspeakerSectionItem))
			.section("speaker").item("pcspeaker").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.pcrate")).cmb(c -> c.tooltip("dialog.template.pcrate.tooltip").items("profile", configurable.pcrateSectionItem()).dynItem(GenerationAwareConfigurable::pcrateSectionItem))
			.section("speaker").item("pcrate").build(metaControls_).init(configurable);
		
		GridData gd = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 2, 1);
		gd.verticalIndent = 20;
		Group pcspeakerExpGroup = Group_.on(composite).layoutData(gd).layout(new GridLayout(2, false)).key(
				"dialog.template.tab.experimentaloptions").build();
		Chain.on(pcspeakerExpGroup).lbl(l -> l.key("dialog.template.pcspeakerfilter")).cmb(c -> c.tooltip("dialog.template.pcspeakerfilter.tooltip").editable().items("profile", "pcspeakerfilter_staging0810"))
			.section("speaker").item("pcspeaker_filter").build(metaControls_).init(configurable);
		addAdditionalOptions(composite, 2, configurable,
			field("dialog.template.x.speakerinitialfrequency", 'o', "speaker", null, "initial frequency", null));
		return composite;
	}
	
	protected Composite createTandyAudioPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.audio", "dialog.template.tab.tandy", parent, 2);
		Chain.on(composite).lbl(l -> l.key("dialog.template.enabletandy")).cmb(c -> c.tooltip("dialog.template.enabletandy.tooltip").items("profile", configurable.tandySectionItem()).dynItem(GenerationAwareConfigurable::tandySectionItem))
			.section("speaker").item("tandy").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.tandyrate")).cmb(c -> c.tooltip("dialog.template.tandyrate.tooltip").items("profile", "tandyrate")).section("speaker").item(
			"tandyrate").build(metaControls_).init(configurable);
		
		GridData gd = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 2, 1);
		gd.verticalIndent = 20;
		Group tandyExpGroup = Group_.on(composite).layoutData(gd).layout(new GridLayout(2, false)).key(
				"dialog.template.tab.experimentaloptions").build();
		Chain.on(tandyExpGroup).lbl(l -> l.key("dialog.template.tandyfilter")).cmb(c -> c.tooltip("dialog.template.tandyfilter.tooltip").editable().items("profile", "tandyfilter_staging0810"))
			.section("speaker").item("tandy_filter").build(metaControls_).init(configurable);
		Chain.on(tandyExpGroup).lbl(l -> l.key("dialog.template.tandydacfilter")).cmb(c -> c.tooltip("dialog.template.tandydacfilter.tooltip").editable().items("profile", "tandydacfilter_staging0810"))
			.section("speaker").item("tandy_dac_filter").build(metaControls_).init(configurable);
		Chain.on(tandyExpGroup).lbl(l -> l.key("dialog.template.tandyfadeout")).cmb(c -> c.tooltip("dialog.template.tandyfadeout.tooltip").editable().items("profile", "tandyfadeout_staging0810"))
			.section("speaker").item("tandy_fadeout").build(metaControls_).init(configurable);
		return composite;
	}
	
	protected Composite createPS1AudioPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.audio", "dialog.template.tab.ps1", parent, 2);
		Group ps1ExpGroup = Group_.on(composite).layoutData(new GridData(SWT.FILL, SWT.FILL, true, false)).layout(new GridLayout(2, false)).key(
				"dialog.template.tab.experimentaloptions").build();
		Chain.on(ps1ExpGroup).lbl(l -> l.key("dialog.template.ps1enable")).cmb(c -> c.tooltip("dialog.template.ps1enable.tooltip").items("profile", configurable.ps1SectionItem()).dynItem(GenerationAwareConfigurable::ps1SectionItem))
			.section("speaker").item("ps1audio").build(metaControls_).init(configurable);
		Chain.on(ps1ExpGroup).lbl(l -> l.key("dialog.template.ps1rate")).cmb(c -> c.tooltip("dialog.template.ps1rate.tooltip").editable().items("profile", "ps1rate_x20240301"))
			.section("speaker").item("ps1audiorate").build(metaControls_).init(configurable);
		Chain.on(ps1ExpGroup).lbl(l -> l.key("dialog.template.ps1filter")).cmb(c -> c.tooltip("dialog.template.ps1filter.tooltip").editable().items("profile", "ps1filter_staging0810"))
			.section("speaker").item("ps1audio_filter").build(metaControls_).init(configurable);
		Chain.on(ps1ExpGroup).lbl(l -> l.key("dialog.template.ps1dacfilter")).cmb(c -> c.tooltip("dialog.template.ps1dacfilter.tooltip").editable().items("profile", "ps1dacfilter_staging0810"))
			.section("speaker").item("ps1audio_dac_filter").build(metaControls_).init(configurable);
		return composite;
	}
	
	protected Composite createLptDacPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.audio", "dialog.template.tab.parallelportdac", parent, 2);
		Chain.on(composite).lbl(l -> l.key("dialog.template.enablesoundsource")).but(b -> b.tooltip("dialog.template.enablesoundsource.tooltip")).section("speaker").item("disney").build(
				metaControls_).init(configurable);
		
		GridData gd = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 2, 1);
		gd.verticalIndent = 20;
		Group lptDacExpGroup = Group_.on(composite).layoutData(gd).layout(new GridLayout(2, false)).key(
				"dialog.template.tab.experimentaloptions").build();
		Chain.on(lptDacExpGroup).lbl(l -> l.key("dialog.template.lptdac")).cmb(c -> c.tooltip("dialog.template.lptdac.tooltip").items("profile", "lptdac_staging0810"))
			.section("speaker").item("lpt_dac").build(metaControls_).init(configurable);
		Chain.on(lptDacExpGroup).lbl(l -> l.key("dialog.template.lptdacfilter")).cmb(c -> c.tooltip("dialog.template.lptdacfilter.tooltip").editable().items("profile", "lptdacfilter_staging0810"))
			.section("speaker").item("lpt_dac_filter").build(metaControls_).init(configurable);
		return composite;
	}
	
	protected Composite createImfcPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.audio", "dialog.template.tab.imfc", parent, 1);
		Group imfcExpGroup = Group_.on(composite).layoutData(new GridData(SWT.FILL, SWT.FILL, true, false)).layout(new GridLayout(2, false)).key(
			"dialog.template.tab.experimentaloptions").build();
		Chain.on(imfcExpGroup).lbl(l -> l.key("dialog.template.imfcenable")).but(b -> b.tooltip("dialog.template.imfcenable.tooltip")).section("imfc").item("imfc").build(metaControls_).init(configurable);
		Chain.on(imfcExpGroup).lbl(l -> l.key("dialog.template.imfcbase")).cmb(c -> c.tooltip("dialog.template.imfcbase.tooltip").items("profile", "imfcbase_staging0810")).section("imfc").item("imfc_base").build(metaControls_).init(configurable);
		Chain.on(imfcExpGroup).lbl(l -> l.key("dialog.template.imfcirq")).cmb(c -> c.tooltip("dialog.template.imfcirq.tooltip").items("profile", "imfcirq_staging0810")).section("imfc").item("imfc_irq").build(metaControls_).init(configurable);
		Chain.on(imfcExpGroup).lbl(l -> l.key("dialog.template.imfcfilter")).cmb(c -> c.tooltip("dialog.template.imfcfilter.tooltip").editable().items("profile", "imfcfilter_staging0810")).section("imfc").item("imfc_filter").build(metaControls_).init(configurable);
		return composite;
	}
	
	protected Composite createInnovaPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.audio", "dialog.template.tab.innova", parent, 1);
		Group innovaExpGroup = Group_.on(composite).layoutData(new GridData(SWT.FILL, SWT.FILL, true, false)).layout(new GridLayout(2, false)).key(
			"dialog.template.tab.experimentaloptions").build();
		// alpha 49: DOSBox Staging 0.83.1 has three values (off, on, entertainer), not a switch: a list, so "entertainer" stays
		if (org.dbgl.util.ProfileChecks.staging0831(configurable.getDosboxVersion()))
			Chain.on(innovaExpGroup).lbl(l -> l.key("dialog.template.innovaenable")).cmb(c -> c.tooltip("dialog.template.innovaenable3.tooltip").items(new String[] {"off", "on", "entertainer"}))
					.section("innovation").item("innovation").build(metaControls_).init(configurable);
		else
			Chain.on(innovaExpGroup).lbl(l -> l.key("dialog.template.innovaenable")).but(b -> b.tooltip("dialog.template.innovaenable.tooltip")).section("innova", "innovation").item("innova", "innovation").build(metaControls_).init(configurable);
		Chain.on(innovaExpGroup).lbl(l -> l.key("dialog.template.innovamodel")).cmb(c -> c.tooltip("dialog.template.innovamodel.tooltip").items("profile", "innovamodel_staging0810")).section("innovation").item("sidmodel").build(metaControls_).init(configurable);
		Chain.on(innovaExpGroup).lbl(l -> l.key("dialog.template.innovarate")).cmb(c -> c.tooltip("dialog.template.innovarate.tooltip").items("profile", "innovarate_x20240301")).section("innova").item("samplerate").build(metaControls_).init(configurable);
		Chain.on(innovaExpGroup).lbl(l -> l.key("dialog.template.innovaport")).cmb(c -> c.tooltip("dialog.template.innovaport.tooltip").items("profile", configurable.innovaportSectionItem()).dynItem(GenerationAwareConfigurable::innovaportSectionItem))
			.section("innovation", "innova").item("sidport", "sidbase").build(metaControls_).init(configurable);
		Chain.on(innovaExpGroup).lbl(l -> l.key("dialog.template.innovaclock")).cmb(c -> c.tooltip("dialog.template.innovaclock.tooltip").items("profile", "innovaclock_staging0810")).section("innovation").item("sidclock").build(metaControls_).init(configurable);
		Chain.on(innovaExpGroup).lbl(l -> l.key("dialog.template.innovaquality")).spn(s -> s.tooltip("dialog.template.innovaquality.tooltip").min(0).max(3)).section("innova").item("quality").build(metaControls_).init(configurable).init(configurable);		
		Chain.on(innovaExpGroup).lbl(l -> l.key("dialog.template.innovafilter")).cmb(c -> c.tooltip("dialog.template.innovafilter.tooltip").editable().items("profile", "innovafilter_staging0810")).section("innovation").item("innovation_filter").build(metaControls_).init(configurable);
		Chain.on(innovaExpGroup).lbl(l -> l.key("dialog.template.innova6581")).spn(s -> s.tooltip("dialog.template.innova6581.tooltip").min(0).max(100)).section("innovation").item("6581filter").build(metaControls_).init(configurable).init(configurable);
		Chain.on(innovaExpGroup).lbl(l -> l.key("dialog.template.innova8580")).spn(s -> s.tooltip("dialog.template.innova8580.tooltip").min(0).max(100)).section("innovation").item("8580filter").build(metaControls_).init(configurable).init(configurable);
		Chain.on(innovaExpGroup).lbl(l -> l.key("dialog.template.innovasidfilter")).spn(s -> s.tooltip("dialog.template.innovasidfilter.tooltip").min(0).max(100)).section("innovation").item("innovation_sid_filter").build(metaControls_).init(configurable);
		return composite;
	}
	
	protected Composite createPeripheralsPage(TemplateProfileBase configurable, Composite parent) {
		return createPage("dialog.template.tab.peripherals", parent, 1);
	}
	
	protected Composite createKeyboardPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.peripherals", "dialog.template.tab.keyboard", parent, 3);
		Chain.on(composite).lbl(l -> l.key("dialog.template.usescancodes")).cmb(c-> c.horSpan(2).tooltip("dialog.template.usescancodes.tooltip").items("profile",  configurable.scancodesSectionItem()).dynItem(GenerationAwareConfigurable::scancodesSectionItem))
			.section("sdl").item("usescancodes").build(metaControls_).init(configurable);
		Text mapperfile = Chain.on(composite).lbl(l -> l.key("dialog.template.mapperfile")).txt(t -> t.tooltip("dialog.template.mapperfile.tooltip")).section("sdl").item("mapperfile").build(
			metaControls_).init(configurable).getText();
		Button_.on(composite).star().listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				mapperfile.setText(settings_.getValue("profile", "uniquemapperfile"));
			}
		}).ctrl();
		// alpha 48: both as long as the mapper file (its column, the star button next to it)
		org.eclipse.swt.widgets.Combo keyboardLayout = Chain.on(composite).lbl(l -> l.key("dialog.template.keyboardlayout")).cmb(
			c -> c.wide().editable().tooltip("dialog.template.keyboardlayout.tooltip").items("profile", "keyboardlayout").visibleItemCount(15)).section("dos").item("keyboardlayout", "keyboard_layout").build(
				metaControls_).init(configurable).getCombo();
		Label_.on(composite).build();
		Text keyb = Chain.on(composite).lbl(l -> l.key("dialog.template.keybcommand")).txt(t -> t.tooltip("dialog.template.keybcommand.tooltip")).autoexec(Autoexec::getKeyb, Autoexec::setKeyb).build(metaControls_).init(configurable).getText();
		Label_.on(composite).build();
		for (org.eclipse.swt.widgets.Control c: new org.eclipse.swt.widgets.Control[] {keyboardLayout, keyb}) {
			GridData d = new GridData(SWT.FILL, SWT.CENTER, true, false);
			if (mapperfile.getLayoutData() instanceof GridData m)
				d.widthHint = m.widthHint;
			c.setLayoutData(d);
			c.setData(org.dbgl.gui.controls.GridCompactor.KEEP_WIDTH, Boolean.TRUE);
		}
		if (mapperfile.getLayoutData() instanceof GridData m) {
			m.horizontalAlignment = SWT.FILL;
			m.grabExcessHorizontalSpace = true;
		}
		mapperfile.setData(org.dbgl.gui.controls.GridCompactor.KEEP_WIDTH, Boolean.TRUE);
		
		GridData gd = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 3, 1);
		gd.verticalIndent = 20;
		Group keybExpGroup = Group_.on(composite).layoutData(gd).layout(new GridLayout(5, false)).key(
				"dialog.template.tab.experimentaloptions").build();
		Chain.on(keybExpGroup).lbl(l -> l.key("dialog.template.controllertype")).cmb(c -> c.tooltip("dialog.template.controllertype.tooltip").items("profile", "controllertype_x20240301"))
			.section("keyboard").item("controllertype").build(metaControls_).init(configurable);
		Label_.on(keybExpGroup).grabHorSpace().build();
		Chain.on(keybExpGroup).lbl(l -> l.key("dialog.template.mappersendkey")).cmb(c -> c.tooltip("dialog.template.mappersendkey.tooltip").items("profile", "mappersendkey_x20240301"))
			.section("dosbox").item("mapper send key").build(metaControls_).init(configurable);
		Chain.on(keybExpGroup).lbl(l -> l.key("dialog.template.customcodepage")).txt(t -> t.tooltip("dialog.template.customcodepage.tooltip"))
			.section("dos").item("customcodepage").build(metaControls_).init(configurable);
		Label_.on(keybExpGroup).grabHorSpace().build();
		Chain.on(keybExpGroup).lbl(l -> l.key("dialog.template.ime")).cmb(c -> c.tooltip("dialog.template.ime.tooltip").items("profile", "ime_x20240301"))
			.section("dosbox").item("ime").build(metaControls_).init(configurable);
		Chain.on(keybExpGroup).lbl(l -> l.key("dialog.template.keyboardcapture")).but(b -> b.tooltip("dialog.template.keyboardcapture.tooltip"))
			.section("sdl").item("keyboard_capture").build(metaControls_).init(configurable);
	
		addAdditionalOptions(composite, 3, configurable,
			field("dialog.template.x.conint16h", 'b', "dos", null, "con device use int 16h to detect keyboard input", null));
		return composite;
	}
	
	protected Composite createMousePage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.peripherals", "dialog.template.tab.mouse", parent, 3); // alpha 48: 3, the x/y note right of the sensitivity
		Chain.on(composite).lbl(l -> l.key("dialog.template.autolock")).but(b -> b.tooltip("dialog.template.autolock.tooltip")).section("sdl").item("autolock").build(metaControls_).init(configurable);
		Label_.on(composite).build();
		Chain.on(composite).lbl(l -> l.key("dialog.template.sensitivity")).cmb(
			c -> c.editable().items("profile", "sensitivity").visibleItemCount(20).tooltip("dialog.template.sensitivity.tooltip")).section("sdl", "mouse").item("sensitivity", "mouse_sensitivity").convert(new BaseDaControlConvertor() {
				@Override
				public String toConfValue(String existingValue, String[] values) {
					return String.join(",", values);
				}

				@Override
				public String toConfValueForDisplay(String[] values) {
					return toConfValue(null, values);
				}

				@Override
				public String[] toControlValues(String value) {
					return value == null ? new String[0]: new String[] {value};
				}
			}).build(metaControls_).init(configurable);
		// DOSBox Staging and DOSBox-X take a second value for the vertical axis (DOSBox 0.74: one value only)
		versionNote(composite, 1, configurable, c -> {
			GenerationAwareConfigurable.Generation gen = c.getGeneration();
			if (gen == null)
				return null;
			int family = GenerationAwareConfigurable.familyIdx(gen);
			if (family == GenerationAwareConfigurable.familyIdx(GenerationAwareConfigurable.Generation.staging_0830))
				return text_.get("dialog.template.sensitivity.xy.staging");
			if (family == GenerationAwareConfigurable.familyIdx(GenerationAwareConfigurable.Generation.x_20241001))
				return text_.get("dialog.template.sensitivity.xy.x");
			return null;
		});
		
		GridData gd = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 3, 1);
		gd.verticalIndent = 20;
		Group mouseExpGroup = Group_.on(composite).layoutData(gd).layout(new GridLayout(5, false)).key(
				"dialog.template.tab.experimentaloptions").build();
		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.mouseemu")).cmb(c -> c.tooltip("dialog.template.mouseemu.tooltip").items("profile", "mouseemu_x20240301"))
			.section("sdl").item("mouse_emulation").build(metaControls_).init(configurable);
		Label_.on(mouseExpGroup).grabHorSpace().build();
		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.mousecapture")).cmb(c -> c.tooltip("dialog.template.mousecapture.tooltip").items("profile", "mousecapture_staging0810"))
			.section("mouse").item("mouse_capture").build(metaControls_).init(configurable);
		
		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.middleunlock")).cmb(c -> c.tooltip("dialog.template.middleunlock.tooltip").items("profile", "middleunlock_x20240301"))
			.section("sdl").item("middle_unlock").build(metaControls_).init(configurable);
		Label_.on(mouseExpGroup).grabHorSpace().build();
		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.mousemiddlerelease")).but(b -> b.tooltip("dialog.template.mousemiddlerelease.tooltip"))
			.section("mouse").item("mouse_middle_release").build(metaControls_).init(configurable);

		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.autolockfeedback")).cmb(c -> c.tooltip("dialog.template.autolockfeedback.tooltip").items("profile", "autolockfeedback_x20240301"))
			.section("sdl").item("autolock_feedback").build(metaControls_).init(configurable);
		Label_.on(mouseExpGroup).grabHorSpace().build();
		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.usesystemcursor")).but(b -> b.tooltip("dialog.template.usesystemcursor.tooltip"))
			.section("sdl").item("usesystemcursor").build(metaControls_).init(configurable);

		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.int33")).but(b -> b.tooltip("dialog.template.int33.tooltip"))
			.section("dos").item("int33").build(metaControls_).init(configurable);
		Label_.on(mouseExpGroup).grabHorSpace().build();
		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.aux8042")).but(b -> b.tooltip("dialog.template.aux8042.tooltip"))
			.section("keyboard").item("aux").build(metaControls_).init(configurable);

		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.mousevmware")).but(b -> b.tooltip("dialog.template.mousevmware.tooltip"))
			.section("mouse").item("vmware_mouse").build(metaControls_).init(configurable);
		Label_.on(mouseExpGroup).grabHorSpace().build();
		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.mousevirtualbox")).but(b -> b.tooltip("dialog.template.mousevirtualbox.tooltip"))
			.section("mouse").item("virtualbox_mouse").build(metaControls_).init(configurable);

		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.mousecommodel")).cmb(c -> c.tooltip("dialog.template.mousecommodel.tooltip").items("profile", "mousecommodel_staging0810"))
			.section("mouse").item("com_mouse_model").build(metaControls_).init(configurable);
		Label_.on(mouseExpGroup).grabHorSpace().build();
		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.mouseps2model")).cmb(c -> c.tooltip("dialog.template.mouseps2model.tooltip").items("profile", "mouseps2model_staging0810"))
			.section("mouse").item("ps2_mouse_model").build(metaControls_).init(configurable);
		
		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.mousedosdriver")).but(b -> b.tooltip("dialog.template.mousedosdriver.tooltip"))
			.section("mouse").item("dos_mouse_driver").build(metaControls_).init(configurable);
		Label_.on(mouseExpGroup).grabHorSpace().build();
		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.auxdevice")).cmb(c -> c.tooltip("dialog.template.auxdevice.tooltip").items("profile", "auxdevice_x20240301"))
			.section("keyboard").item("auxdevice").build(metaControls_).init(configurable);
	
		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.mouserawinput")).but(b -> b.tooltip("dialog.template.mouserawinput.tooltip"))
			.section("mouse").item("mouse_raw_input").build(metaControls_).init(configurable);
		Label_.on(mouseExpGroup).grabHorSpace().build();
		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.mouseimmediate")).but(b -> b.tooltip("dialog.template.mouseimmediate.tooltip"))
			.section("mouse").item("dos_mouse_immediate").build(metaControls_).init(configurable);
		
		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.mousemultidisplayaware")).but(b -> b.tooltip("dialog.template.mousemultidisplayaware.tooltip"))
			.section("mouse").item("mouse_multi_display_aware").build(metaControls_).init(configurable);
		Label_.on(mouseExpGroup).grabHorSpace().build();
		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.mousereportrate")).spn(s -> s.min(0).tooltip("dialog.template.mousereportrate.tooltip"))
			.section("dos").item("mouse report rate").build(metaControls_).init(configurable);

		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.mousewheelkey")).spn(s -> s.min(-7).max(7).tooltip("dialog.template.mousewheelkey.tooltip"))
			.section("sdl").item("mouse_wheel_key").build(metaControls_).init(configurable);
		Label_.on(mouseExpGroup).grabHorSpace().build();
		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.builtindosmousedriver")).cmb(c -> c.tooltip("dialog.template.builtindosmousedriver.tooltip").items("profile", "builtindosmousedriver_staging0830"))
			.section("mouse").item("builtin_dos_mouse_driver").build(metaControls_).init(configurable);

		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.builtindosmousedrivermodel")).cmb(c -> c.tooltip("dialog.template.builtindosmousedrivermodel.tooltip").items("profile", "builtindosmousedrivermodel_staging0830"))
			.section("mouse").item("builtin_dos_mouse_driver_model").build(metaControls_).init(configurable);
		Label_.on(mouseExpGroup).grabHorSpace().build();
		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.builtindosmousedrivermovethreshold")).cmb(c -> c.editable().tooltip("dialog.template.builtindosmousedrivermovethreshold.tooltip").items("profile", "builtindosmousedrivermovethreshold_staging0830"))
			.section("mouse").item("builtin_dos_mouse_driver_move_threshold").build(metaControls_).init(configurable);

		Chain.on(mouseExpGroup).lbl(l -> l.key("dialog.template.builtindosmousedriveroptions")).cmb(c -> c.editable().tooltip("dialog.template.builtindosmousedriveroptions.tooltip").items("profile", "builtindosmousedriveroptions_staging0830"))
			.section("mouse").item("builtin_dos_mouse_driver_options").build(metaControls_).init(configurable);

		addAdditionalOptions(composite, 3, configurable,
			field("dialog.template.x.biosps2", 'b', "dos", null, "biosps2", null),
			field("dialog.template.x.dosint33maxx", 'o', "dos", null, "int33 max x", null),
			field("dialog.template.x.dosint33maxy", 'o', "dos", null, "int33 max y", null),
			field("dialog.template.x.dosint33xyadjust", 'o', "dos", null, "int33 xy adjust", null),
			field("dialog.template.x.dosint33hidehostcursorwhenpolling", 'b', "dos", null, "int33 hide host cursor when polling", null),
			field("dialog.template.x.dosint33hidehostcursorifinterruptsubroutine", 'b', "dos", null, "int33 hide host cursor if interrupt subroutine", null));
		return composite;
	}
	
	protected Composite createJoystickPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.peripherals", "dialog.template.tab.joystick", parent, 2);
		Chain.on(composite).lbl(l -> l.key("dialog.template.joysticktype")).cmb(c -> c.tooltip("dialog.template.joysticktype.tooltip").items("profile", "joysticktype").dynItem(GenerationAwareConfigurable::joysticktypeSectionItem))
			.section("bios", "joystick").item("joysticktype", "joysticktype").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.timedemulation")).but(b -> b.tooltip("dialog.template.timedemulation.tooltip")).section("joystick").item("timed").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.autofire")).but(b -> b.tooltip("dialog.template.autofire.tooltip")).section("joystick").item("autofire").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.swap34")).but(b -> b.tooltip("dialog.template.swap34.tooltip")).section("joystick").item("swap34").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.buttonwrapping")).but(b -> b.tooltip("dialog.template.buttonwrapping.tooltip")).section("joystick").item("buttonwrap").build(
			metaControls_).init(configurable);
		
		GridData gd = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 2, 1);
		gd.verticalIndent = 20;
		Group joystickExpGroup = Group_.on(composite).layoutData(gd).layout(new GridLayout(5, false)).key(
				"dialog.template.tab.experimentaloptions").build();
		Chain.on(joystickExpGroup).lbl(l -> l.key("dialog.template.calibratex")).txt(t -> t.tooltip("dialog.template.calibratex.tooltip")).section("joystick").item("joy_x_calibration").build(metaControls_).init(configurable);
		Label_.on(joystickExpGroup).grabHorSpace().build();
		Chain.on(joystickExpGroup).lbl(l -> l.key("dialog.template.calibratey")).txt(t -> t.tooltip("dialog.template.calibratey.tooltip")).section("joystick").item("joy_y_calibration").build(metaControls_).init(configurable);

		Chain.on(joystickExpGroup).lbl(l -> l.key("dialog.template.calibratehotkeys")).but(b -> b.tooltip("dialog.template.calibratehotkeys.tooltip")).section("joystick").item("use_joy_calibration_hotkeys").build(metaControls_).init(configurable);
		Label_.on(joystickExpGroup).horSpan(3).grabHorSpace().build();

		Chain.on(joystickExpGroup).lbl(l -> l.key("dialog.template.deadzone")).spn(s -> s.tooltip("dialog.template.deadzone.tooltip").min(0).max(100)).section("joystick").item("deadzone").build(
				metaControls_).init(configurable);
		Label_.on(joystickExpGroup).grabHorSpace().build();
		Chain.on(joystickExpGroup).lbl(l -> l.key("dialog.template.circularinput")).but(b -> b.tooltip("dialog.template.circularinput.tooltip")).section("joystick").item("circularinput").build(
			metaControls_).init(configurable);
		
		for (int j = 1; j <= 2; j++) {
			for (int a = 0; a < 8; a++) {
				for (int s = 0; s < 2; s++) {
					Integer joy = j;
					Integer axis = a;
					char sign = s == 0 ? '-': '+';
					Chain.on(joystickExpGroup).lbl(l -> l.key("dialog.template.joydeadzone", new Object[]{joy, axis, sign}))
						.spn(sp -> sp.tooltip("dialog.template.deadzone.tooltip").min(0).max(10000).digits(2))
						.section("mapper").item("joy" + joy + "deadzone" + axis + sign)
						.build(metaControls_).init(configurable);
					if (s == 0) {
						Label_.on(joystickExpGroup).grabHorSpace().build();
					}
				}
			}
		}
		
		return composite;
	}
	
	protected Composite createPrinterPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.peripherals", "dialog.template.tab.printer", parent, 1);
		Group expPrinter = Group_.on(composite).layoutData(new GridData(SWT.FILL, SWT.BEGINNING, true, false)).layout(new GridLayout(5, false)).key("dialog.template.tab.experimentaloptions").build();
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.printerenable")).but(b -> b.tooltip("dialog.template.printerenable.tooltip")).section("printer").item("printer").build(metaControls_).init(configurable);
		Label_.on(expPrinter).grabHorSpace().build();
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.dongle")).but(b -> b.tooltip("dialog.template.dongle.tooltip")).section("parallel").item("dongle").build(metaControls_).init(configurable);
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.printoutput")).cmb(c -> c.tooltip("dialog.template.printoutput.tooltip").items("profile", "printoutput_x20240301"))
			.section("printer").item("printoutput").build(metaControls_).init(configurable);
		Label_.on(expPrinter).grabHorSpace().build();
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.printerdevice")).txt(t -> t.tooltip("dialog.template.printerdevice.tooltip")).section("printer").item("device").build(metaControls_).init(configurable);
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.printerwidth")).spn(s -> s.tooltip("dialog.template.printerwidth.tooltip").min(1)).section("printer").item("width").build(
				metaControls_).init(configurable);
		Label_.on(expPrinter).grabHorSpace().build();
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.printerdpi")).spn(s -> s.tooltip("dialog.template.printerdpi.tooltip").min(50)).section("printer").item("dpi").build(
				metaControls_).init(configurable);
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.printerheight")).spn(s -> s.tooltip("dialog.template.printerheight.tooltip").min(1)).section("printer").item("height").build(
				metaControls_).init(configurable);
		Label_.on(expPrinter).grabHorSpace().build();
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.printertimeout")).spn(s -> s.tooltip("dialog.template.printertimeout.tooltip").min(0)).section("printer").item("timeout").build(
				metaControls_).init(configurable);
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.printerdocpath")).txt(t -> t.tooltip("dialog.template.printerdocpath.tooltip")).section("printer").item("docpath").build(metaControls_).init(configurable);
		Label_.on(expPrinter).grabHorSpace().build();
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.printeropenwith")).txt(t -> t.tooltip("dialog.template.printeropenwith.tooltip")).section("printer").item("openwith").build(metaControls_).init(configurable);
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.printerfontpath")).txt(t -> t.tooltip("dialog.template.printerfontpath.tooltip")).section("printer").item("fontpath").build(metaControls_).init(configurable);
		Label_.on(expPrinter).grabHorSpace().build();
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.printeropenerror")).txt(t -> t.tooltip("dialog.template.printeropenerror.tooltip")).section("printer").item("openerror").build(metaControls_).init(configurable);
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.multipage")).but(b -> b.tooltip("dialog.template.multipage.tooltip")).section("printer").item("multipage").build(metaControls_).init(configurable);
		Label_.on(expPrinter).grabHorSpace().build();
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.shellhide")).but(b -> b.tooltip("dialog.template.shellhide.tooltip")).section("printer").item("shellhide").build(metaControls_).init(configurable);
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.parallel1")).txt(t -> t.tooltip("dialog.template.parallel1.tooltip")).section("parallel").item("parallel1").build(metaControls_).init(configurable);
		Label_.on(expPrinter).grabHorSpace().build();
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.parallel6")).txt(t -> t.tooltip("dialog.template.parallel1.tooltip")).section("parallel").item("parallel6").build(metaControls_).init(configurable);
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.parallel2")).txt(t -> t.tooltip("dialog.template.parallel1.tooltip")).section("parallel").item("parallel2").build(metaControls_).init(configurable);
		Label_.on(expPrinter).grabHorSpace().build();
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.parallel7")).txt(t -> t.tooltip("dialog.template.parallel1.tooltip")).section("parallel").item("parallel7").build(metaControls_).init(configurable);
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.parallel3")).txt(t -> t.tooltip("dialog.template.parallel1.tooltip")).section("parallel").item("parallel3").build(metaControls_).init(configurable);
		Label_.on(expPrinter).grabHorSpace().build();
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.parallel8")).txt(t -> t.tooltip("dialog.template.parallel1.tooltip")).section("parallel").item("parallel8").build(metaControls_).init(configurable);
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.parallel4")).txt(t -> t.tooltip("dialog.template.parallel1.tooltip")).section("parallel").item("parallel4").build(metaControls_).init(configurable);
		Label_.on(expPrinter).grabHorSpace().build();
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.parallel9")).txt(t -> t.tooltip("dialog.template.parallel1.tooltip")).section("parallel").item("parallel9").build(metaControls_).init(configurable);
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.parallel5")).txt(t -> t.tooltip("dialog.template.parallel1.tooltip")).section("parallel").item("parallel5").build(metaControls_).init(configurable);
		Label_.on(expPrinter).grabHorSpace().build();
		Chain.on(expPrinter).lbl(l -> l.key("dialog.template.printdbcs")).cmb(c -> c.tooltip("dialog.template.printdbcs.tooltip").items("profile", "printdbcs_x20240301"))
			.section("printer").item("printdbcs").build(metaControls_).init(configurable);
		return composite;
	}
	
	protected Composite createNetworkPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.network", parent, 1);
		Group expNetwork = Group_.on(composite).layoutData(new GridData(SWT.FILL, SWT.BEGINNING, true, false)).layout(new GridLayout(2, false)).key("dialog.template.tab.experimentaloptions").build();
		Chain.on(expNetwork).lbl(l -> l.key("dialog.template.networkredirector")).but(b -> b.tooltip("dialog.template.networkredirector.tooltip"))
			.section("dos").item("network redirector").build(metaControls_).init(configurable);
		Chain.on(expNetwork).lbl(l -> l.key("dialog.template.pcaprealnic")).txt(t -> t.tooltip("dialog.template.pcaprealnic.tooltip")).section("ethernet, pcap").item("realnic").build(metaControls_).init(configurable);
		Chain.on(expNetwork).lbl(l -> l.key("dialog.template.pcaptimeout")).txt(t -> t.tooltip("dialog.template.pcaptimeout.tooltip")).section("ethernet, pcap").item("timeout").build(metaControls_).init(configurable);
		Chain.on(expNetwork).lbl(l -> l.key("dialog.template.slirpnetwork")).txt(t -> t.tooltip("dialog.template.slirpnetwork.tooltip")).section("ethernet, slirp").item("ipv4_network").build(metaControls_).init(configurable);
		Chain.on(expNetwork).lbl(l -> l.key("dialog.template.slirpnetmask")).txt(t -> t.tooltip("dialog.template.slirpnetmask.tooltip")).section("ethernet, slirp").item("ipv4_netmask").build(metaControls_).init(configurable);
		Chain.on(expNetwork).lbl(l -> l.key("dialog.template.slirphost")).txt(t -> t.tooltip("dialog.template.slirphost.tooltip")).section("ethernet, slirp").item("ipv4_host").build(metaControls_).init(configurable);
		Chain.on(expNetwork).lbl(l -> l.key("dialog.template.slirpnameserver")).txt(t -> t.tooltip("dialog.template.slirpnameserver.tooltip")).section("ethernet, slirp").item("ipv4_nameserver").build(metaControls_).init(configurable);
		Chain.on(expNetwork).lbl(l -> l.key("dialog.template.slirpdhcpstart")).txt(t -> t.tooltip("dialog.template.slirpdhcpstart.tooltip")).section("ethernet, slirp").item("ipv4_dhcp_start").build(metaControls_).init(configurable);
		Chain.on(expNetwork).lbl(l -> l.key("dialog.template.webserverenabled")).but(b -> b.tooltip("dialog.template.webserverenabled.tooltip")).section("webserver").item("webserver_enabled").build(metaControls_).init(configurable);
		Chain.on(expNetwork).lbl(l -> l.key("dialog.template.webserverbindaddress")).txt(t -> t.tooltip("dialog.template.webserverbindaddress.tooltip")).section("webserver").item("webserver_bind_address").build(metaControls_).init(configurable);
		Chain.on(expNetwork).lbl(l -> l.key("dialog.template.webserverport")).txt(t -> t.tooltip("dialog.template.webserverport.tooltip")).section("webserver").item("webserver_port").build(metaControls_).init(configurable);
		return composite;
	}
	
	protected Composite createIpxPage(TemplateProfileBase configurable, Composite parent) {
		Composite networkGroup = createPage("dialog.template.tab.network", "dialog.template.tab.ipx", parent, 2);
		ipx_ = Chain.on(networkGroup).lbl(l -> l.key("dialog.template.enableipx")).but(b -> b.tooltip("dialog.template.enableipx.tooltip")).section("ipx").item("ipx").build(metaControls_).init(configurable).getButton();
		ipxNet_ = Chain.on(networkGroup).lbl(l -> l.key("dialog.template.ipxnetcommand")).txt(t -> t).autoexec(Autoexec::getIpxnet, Autoexec::setIpxnet).build(metaControls_).init(configurable).getText();
		ipxNet_.setEnabled(ipx_.getSelection());
		ipx_.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				ipxNet_.setEnabled(ipx_.getSelection());
			}
		});
		return networkGroup;
	}
	
	protected Composite createModemPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.network", "dialog.template.tab.modem", parent, 2);
		Chain.on(composite).lbl(l -> l.key("dialog.template.serial1")).txt(t -> t.tooltip("dialog.template.serial.tooltip")).section("serial").item("serial1").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.serial2")).txt(t -> t.tooltip("dialog.template.serial.tooltip")).section("serial").item("serial2").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.serial3")).txt(t -> t.tooltip("dialog.template.serial.tooltip")).section("serial").item("serial3").build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.template.serial4")).txt(t -> t.tooltip("dialog.template.serial.tooltip")).section("serial").item("serial4").build(metaControls_).init(configurable);
		GridData gd = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 2, 1);
		gd.verticalIndent = 20;
		Group expSerial = Group_.on(composite).layoutData(gd).layout(new GridLayout(2, false)).key("dialog.template.tab.experimentaloptions").build();
		Chain.on(expSerial).lbl(l -> l.key("dialog.template.serial5")).txt(t -> t.tooltip("dialog.template.serial.tooltip")).section("serial").item("serial5").build(metaControls_).init(configurable);
		Chain.on(expSerial).lbl(l -> l.key("dialog.template.serial6")).txt(t -> t.tooltip("dialog.template.serial.tooltip")).section("serial").item("serial6").build(metaControls_).init(configurable);
		Chain.on(expSerial).lbl(l -> l.key("dialog.template.serial7")).txt(t -> t.tooltip("dialog.template.serial.tooltip")).section("serial").item("serial7").build(metaControls_).init(configurable);
		Chain.on(expSerial).lbl(l -> l.key("dialog.template.serial8")).txt(t -> t.tooltip("dialog.template.serial.tooltip")).section("serial").item("serial8").build(metaControls_).init(configurable);
		Chain.on(expSerial).lbl(l -> l.key("dialog.template.serial9")).txt(t -> t.tooltip("dialog.template.serial.tooltip")).section("serial").item("serial9").build(metaControls_).init(configurable);
		Chain.on(expSerial).lbl(l -> l.key("dialog.template.serialphonebook")).txt(t -> t.tooltip("dialog.template.serialphonebook.tooltip")).section("serial").item("phonebookfile").build(metaControls_).init(configurable);
		return composite;
	}
	
	protected Composite createNe2000Page(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.network", "dialog.template.tab.ne2000", parent, 1);
		Group expNe2000 = Group_.on(composite).layoutData(new GridData(SWT.FILL, SWT.BEGINNING, true, false)).layout(new GridLayout(2, false)).key("dialog.template.tab.experimentaloptions").build();
		Chain.on(expNe2000).lbl(l -> l.key("dialog.template.ne2000enable")).but(b -> b.tooltip("dialog.template.ne2000enable.tooltip")).section("ethernet", "ne2000").item("ne2000", "ne2000").build(metaControls_).init(configurable);
		Chain.on(expNe2000).lbl(l -> l.key("dialog.template.ne2000backend")).cmb(c -> c.tooltip("dialog.template.ne2000backend.tooltip").items("profile", "ne2000backend_x20240301")).section("ne2000").item("backend").build(metaControls_).init(configurable);
		Chain.on(expNe2000).lbl(l -> l.key("dialog.template.ne2000base")).cmb(c -> c.tooltip("dialog.template.ne2000base.tooltip").items("profile", "ne2000base_staging0810")).section("ethernet", "ne2000").item("nicbase", "nicbase").build(metaControls_).init(configurable);
		Chain.on(expNe2000).lbl(l -> l.key("dialog.template.ne2000irq")).cmb(c -> c.tooltip("dialog.template.ne2000irq.tooltip").items("profile", "ne2000irq_staging0810")).section("ethernet", "ne2000").item("nicirq", "nicirq").build(metaControls_).init(configurable);
		Chain.on(expNe2000).lbl(l -> l.key("dialog.template.ne2000macaddress")).txt(t -> t.tooltip("dialog.template.ne2000macaddress.tooltip")).section("ethernet", "ne2000").item("macaddr", "macaddr").build(metaControls_).init(configurable);
		Chain.on(expNe2000).lbl(l -> l.key("dialog.template.ne2000udpforward")).txt(t -> t.tooltip("dialog.template.ne2000udpforward.tooltip")).section("ethernet").item("udp_port_forwards").build(metaControls_).init(configurable);
		Chain.on(expNe2000).lbl(l -> l.key("dialog.template.ne2000tcpforward")).txt(t -> t.tooltip("dialog.template.ne2000tcpforward.tooltip")).section("ethernet").item("tcp_port_forwards").build(metaControls_).init(configurable);
		return composite;
	}

	protected Composite createDosboxAutoexecPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.dosbox", "dialog.template.tab.dosboxautoexec", parent, 2);
		for (int i = 0; i < Autoexec.SECTIONS; i++) {
			int j = i + 1;
			Chain.on(composite).lbl(l -> l.key("dialog.template.customcommand" + j)).txt(Text_.Builder::multi).autoexec(i, Autoexec::getCustomSection, Autoexec::setCustomSection).build(
				metaControls_).init(configurable);
		}

		// lines DBGL does not know, kept where they are without its marker lines: shown, and on request put into the sections above
		Label_.on(composite).style(SWT.SEPARATOR | SWT.HORIZONTAL).layoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1)).build();
		org.eclipse.swt.widgets.Label unknownLabel = new org.eclipse.swt.widgets.Label(composite, SWT.WRAP);
		unknownLabel.setText(text_.get("dialog.template.unknownlines"));
		unknownLabel.setToolTipText(text_.get("dialog.template.unknownlines.tooltip"));
		unknownLabel.setLayoutData(new GridData(SWT.BEGINNING, SWT.BEGINNING, false, false));
		// alpha 48: StyledText, the places ("Before the start:") in grey, the lines themselves as before
		unknownLinesText_ = new org.eclipse.swt.custom.StyledText(composite, SWT.MULTI | SWT.READ_ONLY | SWT.BORDER | SWT.V_SCROLL | SWT.H_SCROLL);
		unknownLinesText_.setEditable(false);
		GridData textData = new GridData(SWT.FILL, SWT.FILL, true, false);
		textData.heightHint = 70;
		unknownLinesText_.setLayoutData(textData);
		unknownLinesText_.setToolTipText(text_.get("dialog.template.unknownlines.tooltip"));
		// a font of the same width for every character: the lines start at the same place after "Before the start:" and the others
		org.eclipse.swt.graphics.Font mono = new org.eclipse.swt.graphics.Font(composite.getDisplay(),
			org.dbgl.util.SystemUtils.IS_WINDOWS ? "Consolas": (org.dbgl.util.SystemUtils.IS_OSX ? "Menlo": "Monospace"), 9, SWT.NORMAL);
		unknownLinesText_.setFont(mono);
		unknownLinesText_.addDisposeListener(e -> mono.dispose());
		new org.eclipse.swt.widgets.Label(composite, SWT.NONE);
		Button take = new Button(composite, SWT.PUSH);
		take.setText(text_.get("dialog.template.unknownlines.take"));
		take.addListener(SWT.Selection, e -> doTakeUnknownLines(configurable));
		showUnknownLines(configurable);
		return composite;
	}

	private org.eclipse.swt.custom.StyledText unknownLinesText_;

	/** alpha 48: the [autoexec] as it would be with these choices, for the window that asks (nothing is changed) */
	private static String autoexecWith(TemplateProfileBase configurable, List<org.dbgl.util.UnknownAutoexecLines.Decision> decisions) {
		Autoexec autoexec = new Autoexec(configurable.getConfiguration().getAutoexec());
		for (org.dbgl.util.UnknownAutoexecLines.Decision d: decisions) {
			autoexec.removePlacedLine(d.line());
			if (d.keep())
				autoexec.placeLine(new Autoexec.UnknownLine(d.line().text(), d.section(), d.line().afterExit()), d.markers());
		}
		return autoexec.toString(false, configurable.getNettoMountingPoints());
	}

	/** show the lines of the [autoexec] DBGL does not know that are kept without its marker lines */
	private void showUnknownLines(TemplateProfileBase configurable) {
		if ((unknownLinesText_ == null) || unknownLinesText_.isDisposed())
			return;
		StringBuilder sb = new StringBuilder();
		List<Autoexec.UnknownLine> lines = configurable.getConfiguration().getAutoexec().getPlainLines();
		java.util.function.Function<Autoexec.UnknownLine, String> where = l -> (l.afterExit() ? text_.get("dialog.unknownlines.afterexit"): text_.get("dialog.template.customcommand" + (l.section() + 1))) + ":";
		int width = lines.stream().mapToInt(l -> where.apply(l).length()).max().orElse(0);
		List<int[]> places = new ArrayList<>();
		String delimiter = unknownLinesText_.getLineDelimiter();
		for (Autoexec.UnknownLine l: lines) { // the lines one below the other, after the place they are in
			places.add(new int[] {sb.length(), width});
			sb.append(org.apache.commons.lang3.StringUtils.rightPad(where.apply(l), width)).append(' ').append(l.text()).append(delimiter);
		}
		unknownLinesText_.setText(sb.length() == 0 ? text_.get("dialog.template.unknownlines.none"): sb.toString().stripTrailing());
		if (places.isEmpty())
			return;
		org.eclipse.swt.graphics.Color grey = org.dbgl.gui.controls.DarkTheme.darkWindows(org.eclipse.swt.widgets.Display.getDefault()) ? new org.eclipse.swt.graphics.Color(150, 150, 150): new org.eclipse.swt.graphics.Color(105, 105, 105);
		for (int[] p: places)
			unknownLinesText_.setStyleRange(new org.eclipse.swt.custom.StyleRange(p[0], p[1], grey, null));
	}

	/** put the lines DBGL does not know into the sections above (or remove them), line by line, as the user chooses */
	private void doTakeUnknownLines(TemplateProfileBase configurable) {
		computeAllPages(configurable);
		updateConfigurableByControls(configurable);
		Autoexec autoexec = configurable.getConfiguration().getAutoexec();
		List<Autoexec.UnknownLine> plain = autoexec.getPlainLines();
		if (plain.isEmpty())
			return;
		List<org.dbgl.util.UnknownAutoexecLines.Decision> decisions = new org.dbgl.gui.dialog.UnknownLinesDialog(shell_, configurable.getTitle(), plain)
			.withPreview(chosen -> autoexecWith(configurable, chosen)).open();
		if (decisions == null)
			return;
		if (configurable instanceof org.dbgl.model.aggregate.Profile profile) {
			org.dbgl.util.UnknownAutoexecLines.decide(profile, decisions, true);
		} else {
			for (org.dbgl.util.UnknownAutoexecLines.Decision d: decisions) {
				autoexec.removePlacedLine(d.line());
				if (d.keep())
					autoexec.placeLine(new Autoexec.UnknownLine(d.line().text(), d.section(), d.line().afterExit()), d.markers());
			}
		}
		java.util.Set<String> decided = decisions.stream().map(d -> d.line().text()).collect(java.util.stream.Collectors.toSet());
		autoexec.getUnknownLines().removeIf(l -> decided.contains(l.text())); // not asked about again in this dialog
		updateControlsByConfigurable(configurable);
	}
	
	protected Composite createDosboxStartupPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.dosbox", "dialog.template.tab.startup", parent, 2);
		nativeCommandControl_ = Chain.on(composite).lbl(l -> l.key("dialog.template.nativecommands")).lbl(l -> l).lst(l -> l).nativeCommands(TemplateProfileBase::getNativeCommands,
				TemplateProfileBase::setNativeCommandsWithObject).build().init(configurable);
		nativeCommandsList_ = nativeCommandControl_.getList();
		nativeCommandsList_.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseDoubleClick(MouseEvent event) {
				if (nativeCommandsList_.getSelectionIndex() == -1) {
					doAddNativeCommand();
				} else {
					doEditNativeCommand();
				}
			}
		});
		Composite nativeButComp = Composite_.on(composite).layoutData(new GridData(SWT.BEGINNING, SWT.BEGINNING, false, false)).innerLayout(1).vertSpacing().build();
		Chain.on(nativeButComp).but(b -> b.text().key("dialog.template.mount.add").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doAddNativeCommand();
			}
		})).but(b -> b.text().key("dialog.template.mount.edit").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doEditNativeCommand();
			}
		})).but(b -> b.text().key("dialog.template.mount.remove").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doRemoveNativeCommand();
			}
		})).but(b -> b.arrow(true).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				int sel = nativeCommandsList_.getSelectionIndex();
				if (sel > 0) {
					List<NativeCommand> cmds = getNativeCommands();
					Collections.swap(cmds, sel, sel - 1);
					nativeCommandControl_.setControlByNativeCommands(cmds);
					nativeCommandsList_.select(sel - 1);

				}
			}
		})).but(b -> b.arrow(false).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				int sel = nativeCommandsList_.getSelectionIndex();
				if (sel >= 0 && sel < nativeCommandsList_.getItemCount() - 1) {
					List<NativeCommand> cmds = getNativeCommands();
					Collections.swap(cmds, sel, sel + 1);
					nativeCommandControl_.setControlByNativeCommands(cmds);
					nativeCommandsList_.select(sel + 1);
				}
			}
		})).build();
		return composite;
	}

	private List<NativeCommand> getNativeCommands() {
		return new ArrayList<>(nativeCommandControl_.getCurrentNativeCommands());
	}

	protected void doAddNativeCommand() {
		EditNativeCommandDialog cmdDialog = new EditNativeCommandDialog(shell_, null);
		NativeCommand cmd = cmdDialog.open();
		if (cmd != null) {
			int nr = nativeCommandsList_.getSelectionIndex() + 1;
			List<NativeCommand> cmds = getNativeCommands();
			cmds.add(nr, cmd);
			nativeCommandControl_.setControlByNativeCommands(cmds);
		}
	}

	protected void doEditNativeCommand() {
		int sel = nativeCommandsList_.getSelectionIndex();
		if (sel != -1) {
			List<NativeCommand> cmds = getNativeCommands();
			NativeCommand cmd = cmds.get(sel);
			if (!cmd.isDosboxCommand()) {
				EditNativeCommandDialog cmdDialog = new EditNativeCommandDialog(shell_, cmd);
				cmd = cmdDialog.open();
				if (cmd != null) {
					cmds.set(sel, cmd);
					nativeCommandControl_.setControlByNativeCommands(cmds);
				}
			}
		}
	}

	protected void doRemoveNativeCommand() {
		int sel = nativeCommandsList_.getSelectionIndex();
		if (sel != -1) {
			List<NativeCommand> cmds = getNativeCommands();
			NativeCommand cmd = cmds.get(sel);
			if (!cmd.isDosboxCommand()) {
				cmds.remove(sel);
				nativeCommandControl_.setControlByNativeCommands(cmds);
				nativeCommandsList_.select(Math.min(sel, nativeCommandsList_.getItemCount() - 1));
			}
		}
	}

	protected Composite createMountingPage(TemplateProfileBase configurable, Composite parent, boolean multiEdit) {
		Composite composite = createPage("dialog.template.tab.mounting", parent, 2);

		mountingpointsList_ = List_.on(composite).build();
		if (mountingpointsList_.getLayoutData() instanceof GridData listData)
			listData.widthHint = 300; // alpha 48: a long path made the page wider than the window, it fills the width all the same
		if (!Arrays.equals(mountingpointsList_.getItems(), configurable.getMountStringsForUI()))
			mountingpointsList_.setItems(configurable.getMountStringsForUI());
		mountingpointsList_.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseDoubleClick(MouseEvent event) {
				if (mountingpointsList_.getSelectionIndex() == -1) {
					doAddMount(shell_, booterRadio_.getSelection(), mountingpointsList_, configurable);
				} else {
					doEditMount(shell_, mountingpointsList_, configurable);
				}
			}
		});
		
		Composite mntButComp = Composite_.on(composite).innerLayout(1).vertSpacing().build();
		Chain.on(mntButComp).but(b -> b.text().key("dialog.template.mount.add").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doAddMount(shell_, booterRadio_.getSelection(), mountingpointsList_, configurable);
			}
		})).but(b -> b.text().key("dialog.template.mount.edit").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doEditMount(shell_, mountingpointsList_, configurable);
			}
		})).but(b -> b.text().key("dialog.template.mount.remove").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				doRemoveMount(configurable);
			}
		})).build();
		
		if (multiEdit) {
			mountingpointsList_.setEnabled(false);
			Stream.of(mntButComp.getChildren()).forEach(x -> x.setEnabled(false));
		}
		
		Group executeGroup = Group_.on(composite).layoutData(new GridData(SWT.FILL, SWT.BEGINNING, true, false, 2, 1)).layout(new GridLayout(2, false)).key("dialog.template.execute").build();
		dosRadio_ = Chain.on(executeGroup).but(b -> b.radio().key("dialog.template.dos").select(configurable.getCombinedConfiguration().getAutoexec().isDos())).button();
		booterRadio_ = Chain.on(executeGroup).but(b -> b.radio().key("dialog.template.booter").select(configurable.getCombinedConfiguration().getAutoexec().isBooter())).button();
		return composite;
	}
	
	protected void createMountingPageAdditions(TemplateProfileBase configurable, Composite composite) {
		GridData gd = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 2, 1);
		// alpha 48: two pairs per row (FAT and the cache below the warning and the free room: the page was wider than the window)
		Group expMounting = Group_.on(composite).layoutData(gd).layout(new GridLayout(5, false)).key("dialog.template.tab.experimentaloptions").build();
		Chain.on(expMounting).lbl(l -> l.key("dialog.template.automount")).but(b -> b.tooltip("dialog.template.automount.tooltip"))
			.section("dos", "dosbox").item("automount", "automount").build(metaControls_).init(configurable);
		Label_.on(expMounting).grabHorSpace().build();
		Chain.on(expMounting).lbl(l -> l.key("dialog.template.automountall")).cmb(c -> c.tooltip("dialog.template.automountall.tooltip").items("profile", "automountall_x20240301"))
			.section("dos").item("automountall").build(metaControls_).init(configurable);

		Chain.on(expMounting).lbl(l -> l.key("dialog.template.automountwarning")).but(b -> b.tooltip("dialog.template.automountwarning.tooltip"))
			.section("dos").item("mountwarning").build(metaControls_).init(configurable);
		Label_.on(expMounting).grabHorSpace().build();
		Chain.on(expMounting).lbl(l -> l.key("dialog.template.freesizecap")).cmb(c -> c.tooltip("dialog.template.freesizecap.tooltip").items("profile", "freesizecap_x20240301"))
			.section("dosbox").item("freesizecap").build(metaControls_).init(configurable);

		Chain.on(expMounting).lbl(l -> l.key("dialog.template.convertdrivefat")).but(b -> b.tooltip("dialog.template.convertdrivefat.tooltip"))
			.section("dosbox").item("convertdrivefat").build(metaControls_).init(configurable);
		Label_.on(expMounting).grabHorSpace().build();
		Chain.on(expMounting).lbl(l -> l.key("dialog.template.nocachedir")).but(b -> b.tooltip("dialog.template.nocachedir.tooltip"))
			.section("dosbox").item("nocachedir").build(metaControls_).init(configurable);
	}

	public static void doAddMount(Shell shell, boolean floppy, org.eclipse.swt.widgets.List mountingpoints, TemplateProfileBase configurable) {
		char drive;
		try {
			drive = DriveLetterHelper.getFirstAvailable(floppy, configurable.getNettoMountedDrives());
		} catch (DrivelettersExhaustedException e) {
			// nothing we can do, just take a sensible default
			drive = 'C';
		}
		EditMountDialog addMountDialog = new EditMountDialog(shell, null, drive).withGeneration(configurable.getGeneration());
		String mount = addMountDialog.open();
		if (mount != null) {
			configurable.addMount(mount);
			configurable.adaptImageMountsToDosbox(); // alpha 54: an image as "mount" for DOSBox Staging 0.83+ (IMGMOUNT is deprecated there)
			mountingpoints.setItems(configurable.getMountStringsForUI());
			mountingpoints.select(mountingpoints.getItemCount() - 1);
		}
	}

	public static void doEditMount(Shell shell, org.eclipse.swt.widgets.List mountingpoints, TemplateProfileBase configurable) {
		int mounts = mountingpoints.getItemCount();
		int sel = mountingpoints.getSelectionIndex();
		if (sel == -1 && mounts == 1) {
			sel = 0;
			mountingpoints.select(sel);
		}
		if ((sel == -1) && (mounts > 1)) { // alpha 48: say why nothing happens
			Mess_.on(shell).key("dialog.template.mountingpoint.selectfirst").warning();
			return;
		}
		if ((sel != -1) && (!configurable.getMountingPointsForUI().get(sel).isUnmounted())) {
			EditMountDialog editMountDialog = new EditMountDialog(shell, mountingpoints.getItem(sel), 'C').withGeneration(configurable.getGeneration());
			String mount = editMountDialog.open();
			if (mount != null) {
				configurable.editMountBasedOnIndexUI(sel, mount);
				configurable.adaptImageMountsToDosbox(); // alpha 54: as when adding
				mountingpoints.setItems(configurable.getMountStringsForUI());
				if (mountingpoints.getItemCount() == mounts) {
					mountingpoints.select(sel);
				} else {
					mountingpoints.select(mountingpoints.getItemCount() - 1);
				}
			}
		}
	}

	protected void doRemoveMount(TemplateProfileBase configurable) {
		doRemoveMount(mountingpointsList_, configurable);
	}

	public static void doRemoveMount(org.eclipse.swt.widgets.List mountingpoints, TemplateProfileBase configurable) {
		int mounts = mountingpoints.getItemCount();
		int sel = mountingpoints.getSelectionIndex();
		if (sel == -1 && mounts == 1) {
			sel = 0;
			mountingpoints.select(sel);
		}
		if (sel != -1) {
			configurable.removeMountBasedOnIndexUI(sel);
			mountingpoints.setItems(configurable.getMountStringsForUI());
			if (mountingpoints.getItemCount() == mounts) {
				mountingpoints.select(sel);
			} else {
				if (mountingpoints.getItemCount() > 0) {
					mountingpoints.select(mountingpoints.getItemCount() - 1);
				}
			}
		}
	}

	protected void validateMounts(TemplateProfileBase configurable, Mess_.Builder mess) {
		if (mess.noErrors()) {
			String msg = null;
			switch (configurable.checkMounts()) {
				case INVALID_OVERLAY_NO_BASEDRIVE:
					msg = text_.get("dialog.template.notice.invalidmounts.overlaynobasedrive");
					break;
				case INVALID_OVERLAY_MIXED_ABSREL_PATHS:
					msg = text_.get("dialog.template.notice.invalidmounts.overlaymixedpaths");
					break;
				case INVALID_OVERLAY_PATHS_EQUAL:
					msg = text_.get("dialog.template.notice.invalidmounts.overlaypathsequal");
					break;
				default:
			}
			if ((msg != null) && !Mess_.on(shell_).txt(msg + StringUtils.LF + text_.get("dialog.template.notice.invalidmounts.ignore")).confirm()) {
				mess.txt(msg).bind(mountingpointsList_, getTreeItemByControl(mountingpointsList_));
			}
		}
	}
}
