/*
 *  Copyright (C) 2006-2025  Ronald Blankendaal
 *  Modified for the DBGL Extended Edition by mrmercy82 (with the help of AI)
 *  since 2026-11-07. Changes and their dates: CHANGELOG-en.txt, CHANGELOG-de.txt.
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
package org.dbgl.gui.dialog.wizard;

import java.io.File;
import java.io.IOException;
import java.security.NoSuchAlgorithmException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.filefilter.NameFileFilter;
import org.apache.commons.io.filefilter.TrueFileFilter;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.dbgl.constants.Constants;
import org.dbgl.gui.abstractdialog.JobWizardDialog;
import org.dbgl.gui.controls.Button_;
import org.dbgl.gui.controls.Chain;
import org.dbgl.gui.controls.Group_;
import org.dbgl.gui.controls.Label_;
import org.dbgl.gui.controls.Mess_;
import org.dbgl.gui.controls.ProgressBar_;
import org.dbgl.gui.controls.Table_;
import org.dbgl.gui.controls.Text_;
import org.dbgl.gui.thread.ImportDirThread;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.aggregate.Template;
import org.dbgl.model.conf.Configuration;
import org.dbgl.model.factory.ProfileFactory;
import org.dbgl.model.repository.BaseRepository;
import org.dbgl.model.repository.DosboxVersionRepository;
import org.dbgl.model.repository.GameFilesRepository;
import org.dbgl.model.repository.GameFilesRepository.FileData;
import org.dbgl.model.repository.GameFilesRepository.FileSet;
import org.dbgl.model.repository.GameFilesRepository.FileType;
import org.dbgl.model.repository.GameFilesRepository.GameData;
import org.dbgl.model.repository.GameFilesRepository.GameDirEntry;
import org.dbgl.model.repository.TemplateRepository;
import org.dbgl.service.DBConfDatabaseService;
import org.dbgl.service.ImageService;
import org.dbgl.util.FilesUtils;
import org.dbgl.util.searchengine.MetropolisSearchEngine;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.TableEditor;
import org.eclipse.swt.events.ControlAdapter;
import org.eclipse.swt.events.ControlEvent;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Listener;
import org.eclipse.swt.widgets.ProgressBar;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.Text;


public class ImportDirDialog extends JobWizardDialog<Object> {

	private static final String TRIANGLE_DOWN = "\u25BE";

	private final File dir_;
	private final List<Profile> existingProfiles_;

	private DosboxVersion defaultDosboxVersion_;
	private List<Template> templatesList_;
	private Profile profile_;

	private ProgressBar progress_, finished_;
	private Text scanInfo_;
	private Label scanStatus_;
	private List<GameDirEntry> games_;
	private Table table_;

	private Combo machine_, core_, cycles_, mapper_;
	private Button consultConf_;

	/** TEST a55-6: the chosen folder is one game (asked when it looks like one), the folders in it are parts of it */
	private final boolean single_;

	public ImportDirDialog(Shell parent, File dir, List<Profile> exisitingProfiles) {
		this(parent, dir, exisitingProfiles, false);
	}

	/** TEST a55-8: the profiles the import made, to select them in the list when the window is closed */
	public java.util.Set<Integer> importedIds() {
		return job_ instanceof ImportDirThread t ? new java.util.LinkedHashSet<>(t.importedIds()): java.util.Set.of();
	}

	public ImportDirDialog(Shell parent, File dir, List<Profile> exisitingProfiles, boolean single) {
		super(parent, "importdirdialog");
		dir_ = dir;
		existingProfiles_ = exisitingProfiles;
		single_ = single;
	}

	@Override
	protected String getDialogTitle() {
		return text_.get("dialog.importdir.title2"); // alpha 53 (TEST24): one import from a folder
	}

	@Override
	protected boolean prepare() {
		try {
			List<DosboxVersion> dbversionsList = new DosboxVersionRepository().listAll();
			templatesList_ = new TemplateRepository().listAll(dbversionsList);

			StringBuilder warningsLog = new StringBuilder();

			defaultDosboxVersion_ = BaseRepository.findDefault(dbversionsList);
			warningsLog.append(defaultDosboxVersion_.resetAndLoadConfiguration());

			Template template = BaseRepository.findDefault(templatesList_);
			if (template != null)
				warningsLog.append(template.resetAndLoadConfiguration());

			profile_ = ProfileFactory.create(defaultDosboxVersion_, template);

			if (StringUtils.isNotBlank(warningsLog))
				Mess_.on(getParent()).txt(warningsLog.toString()).warning();

			return true;
		} catch (Exception e) {
			Mess_.on(getParent()).exception(e).warning();
			return false;
		}
	}

	@Override
	protected void onShellCreated() {
		Group progressGroup = Group_.on(shell_).layoutData(new GridData(SWT.FILL, SWT.CENTER, true, false)).layout(new GridLayout()).key("dialog.importdir.processing").build();
		Label_.on(progressGroup).key("dialog.importdir.intro2", dir_.getPath()).build();
		progress_ = ProgressBar_.on(progressGroup).indeterminate().build();
		finished_ = ProgressBar_.on(progressGroup).sel(100).build();
		((GridData)finished_.getLayoutData()).exclude = true;
		finished_.setVisible(false);
		scanInfo_ = Text_.on(progressGroup).multi().wrap().readOnly().build();
		scanStatus_ = Label_.on(progressGroup).build(); // TEST26: which game folder is looked at now
		scanStatus_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		addStep(progressGroup);

		Group gamesGroup = Group_.on(shell_).layout(new GridLayout(6, true)).key("dialog.importdir.selectgames").build();

		table_ = Table_.on(gamesGroup).horSpan(6).check().scroll().header().build();

		Listener sortListener = e -> {
			int selIndex = table_.getSelectionIndex();
			GameDirEntry selWebProfile = selIndex != -1 ? games_.get(selIndex): null;
			TableColumn column = (TableColumn)e.widget;
			int index = (Integer)column.getData();
			switch (index) {
				case 1:
					Collections.sort(games_, new GameDirEntry.byDir());
					break;
				case 2:
					Collections.sort(games_, new GameDirEntry.byTitle());
					break;
				case 3:
					Collections.sort(games_, new GameDirEntry.byMain());
					break;
				case 4:
					Collections.sort(games_, new GameDirEntry.bySetup());
					break;
				case 5:
					Collections.sort(games_, new GameDirEntry.byPublisher());
					break;
				case 6:
					Collections.sort(games_, new GameDirEntry.byYear());
					break;
				case 7:
					Collections.sort(games_, new GameDirEntry.byScore());
					break;
				default: // do nothing
			}
			table_.removeAll();
			populate(table_);
			table_.setSortColumn(column);
			table_.setSortDirection(SWT.UP);
			for (int i = 0; i < games_.size(); i++) {
				if (selWebProfile == games_.get(i)) {
					table_.setSelection(i);
					break;
				}
			}
		};

		addColumn("dialog.importdir.column.choose", 0, sortListener);
		addColumn("dialog.importdir.column.folder", 1, sortListener);
		addColumn("dialog.importdir.column.title", 2, sortListener);
		addColumn("dialog.importdir.column.main", 3, sortListener);
		addColumn("dialog.importdir.column.setup", 4, sortListener);
		addColumn("dialog.importdir.column.publisher", 5, sortListener);
		addColumn("dialog.importdir.column.year", 6, sortListener);
		addColumn("dialog.importdir.column.score", 7, sortListener);
		addColumn("dialog.importdir.column.notes", 8, sortListener); // TEST29: what to know about the entry, before ticking it

		Chain.on(gamesGroup).but(b -> b.text().key("button.all").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				for (TableItem item: table_.getItems())
					item.setChecked(true);
			}
		})).but(b -> b.text().key("button.none").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				for (TableItem item: table_.getItems())
					item.setChecked(false);
			}
		})).but(b -> b.text().key("dialog.importdir.button.deselectwithoutmain").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				IntStream.range(0, games_.size()).filter(x -> !games_.get(x).getOptMain().isPresent()).forEach(x -> table_.getItem(x).setChecked(false));
			}
		})).but(b -> b.text().key("dialog.importdir.button.deselectexistinggames").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				IntStream.range(0, games_.size()).filter(
					x -> existingProfiles_.stream().anyMatch(y -> games_.get(x).dir_.equals(y.getCombinedConfiguration().getAutoexec().getCanonicalGameDir()))).forEach(
						x -> table_.getItem(x).setChecked(false));
			}
		})).build();
		Chain scoreFilter = Chain.on(gamesGroup).but(b -> b.text().key("dialog.importdir.button.deselectbelowscore")).spn(s -> s.min(10).max(100).select(35)).build();
		scoreFilter.getButton().addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				int score = scoreFilter.getSpinner().getSelection();
				IntStream.range(0, games_.size()).filter(x -> games_.get(x).score_ < score).forEach(x -> table_.getItem(x).setChecked(false));
			}
		});
		addStep(gamesGroup);

		Group step6Group = Group_.on(shell_).layout(new GridLayout(3, false)).key("dialog.addgamewizard.step6").build();
		Combo template = Chain.on(step6Group).lbl(l -> l.key("dialog.profile.template")).cmb(
			c -> c.wide().items(templatesList_.stream().map(Template::getTitle).toArray(String[]::new)).select(BaseRepository.indexOfDefault(templatesList_))).combo();
		Button_.on(step6Group).text().key("dialog.profile.reloadsettings").tooltip("dialog.profile.reloadsettings.tooltip").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				if (template.getSelectionIndex() != -1) {
					doReloadTemplate(templatesList_.get(template.getSelectionIndex()));
				}
			}
		}).build();
		machine_ = Chain.on(step6Group).lbl(l -> l.key("dialog.template.machine")).cmb(
			c -> c.horSpan(2).items("profile", profile_.machineSectionItem()).visibleItemCount(20).tooltip(
				"dialog.template.machine.tooltip")).combo();
		core_ = Chain.on(step6Group).lbl(l -> l.key("dialog.template.core")).cmb(c -> c.horSpan(2).items("profile", "core").visibleItemCount(20).tooltip("dialog.template.core.tooltip")).combo();
		cycles_ = Chain.on(step6Group).lbl(l -> l.key("dialog.template.cycles")).cmb(
			c -> c.editable().horSpan(2).items("profile", "cycles").visibleItemCount(15).tooltip("dialog.template.cycles.tooltip")).combo();
		mapper_ = Chain.on(step6Group).lbl(l -> l.key("dialog.template.mapperfile")).cmb(
			c -> c.horSpan(2).items(new String[] {text_.get("dialog.addgamewizard.mapper.generic"), text_.get("dialog.addgamewizard.mapper.specific")}).visibleItemCount(5).tooltip(
				"dialog.template.mapperfile.tooltip")).combo();
		mapper_.select(settings_.getBooleanValue("addgamewizard", "useuniquemapperfile") ? 1: 0);
		mapper_.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				settings_.setBooleanValue("addgamewizard", "useuniquemapperfile", ((Combo)event.widget).getSelectionIndex() == 1);
			}
		});
		consultConf_ = Chain.on(step6Group).lbl(l -> l).but(b -> b.layoutData(new GridData(SWT.BEGINNING, SWT.CENTER, false, false)).horSpan(2).imageText(ImageService.IMG_SHARE,
			"dialog.importdir.dbconf").tooltip("dialog.importdir.dbconf.tooltip").toggle()).button(); // TEST26: what it does now (the database next to DBGL)
		// alpha 53: DBConf from the database next to DBGL (DBGL 0.100 beta 18); without it the button is not shown
		if (!DBConfDatabaseService.available()) {
			consultConf_.setSelection(false);
			consultConf_.setVisible(false);
			((GridData)consultConf_.getLayoutData()).exclude = true;
		}
		addStep(step6Group);

		addFinalStep("dialog.importdir.progress", "dialog.importdir.startimport");

		updateControlsByProfile();
	}

	private void addColumn(String title, int colIndex, Listener sortListener) {
		String width = "importdir_column_" + (colIndex + 1) + "width";
		org.dbgl.gui.controls.ColumnWidths.leaveAlone(table_); // (keeps them itself)
		TableColumn column = createTableColumn(table_, settings_.getIntValue("gui", width), title);
		column.addControlListener(new ControlAdapter() {
			@Override
			public void controlResized(ControlEvent event) {
				settings_.setIntValue("gui", width, ((TableColumn)event.widget).getWidth());
			}
		});
		column.addListener(SWT.Selection, sortListener);
		column.setData(colIndex);
	}

	@Override
	protected void onShellOpened() {
		super.onShellOpened();

		nextButton_.setEnabled(false);

		new Thread() {
			@Override
			public void run() {
				try {
					defaultDosboxVersion_.resetAndLoadConfiguration();

					GameFilesRepository repo = new GameFilesRepository();

					// alpha 53: also the games learned from profiles (config/known-games.json), after the database of DBGL
					List<org.dbgl.util.OwnKnownGames.Entry> own = org.dbgl.util.OwnKnownGames.load(org.dbgl.util.OwnKnownGames.file());
					// alpha 54: and those of the list of the community, if it was loaded (before the own ones: an own one wins)
					List<org.dbgl.util.OwnKnownGames.Entry> community = org.dbgl.util.OwnKnownGames.load(org.dbgl.util.OwnKnownGames.communityFile());
					List<org.dbgl.util.OwnKnownGames.Entry> known = org.dbgl.util.OwnKnownGames.withCommunity(own, community);
					java.util.function.Function<org.dbgl.util.OwnKnownGames.Entry, String> sourceOf = sourceOf(community, text_.get("dialog.importdir.ownrecognition"),
						text_.get("dialog.importdir.communityrecognition"));
					List<String> knownFilenames = new ArrayList<>(repo.listAllFilenames());
					knownFilenames.addAll(org.dbgl.util.OwnKnownGames.filenames(known));
					// alpha 53: how many learned games there are, and from where (to see at once when none were found)
					File ownFile = org.dbgl.util.OwnKnownGames.file();
					display_.asyncExec(() -> scanInfo_.append(
						text_.get("dialog.importdir.notice.ownknown", new Object[] {own.size(), ownFile.getPath()}).concat(scanInfo_.getLineDelimiter())));
					if (!community.isEmpty())
						display_.asyncExec(() -> scanInfo_.append(text_.get("dialog.importdir.notice.communityknown", new Object[] {community.size()}).concat(scanInfo_.getLineDelimiter())));
					display_.asyncExec(() -> scanInfo_.append(text_.get("dialog.importdir.notice.scandirforknownfiles", new Object[] {dir_.getPath(), knownFilenames.size()}).concat("  ")));

					List<ImmutablePair<File, byte[]>> fileMd5s = new ArrayList<>();
					for (File file: FileUtils.listFiles(dir_, new NameFileFilter(knownFilenames), TrueFileFilter.INSTANCE))
						fileMd5s.add(new ImmutablePair<>(file, FilesUtils.md5(file)));

					display_.asyncExec(() -> {
						scanInfo_.append(text_.get("dialog.importdir.notice.foundknownfiles", new Object[] {fileMd5s.size()}).concat(scanInfo_.getLineDelimiter()));
						scanInfo_.append(text_.get("dialog.importdir.notice.scoringfilesets").concat("  "));
					});

					Map<Integer, GameData> games = repo.getGamesWithMd5Ids(fileMd5s);

					games_ = new ArrayList<>();
					for (Map.Entry<File, List<ImmutablePair<File, byte[]>>> dirFile: fileMd5s.stream().collect(Collectors.groupingBy(x -> x.getKey().getParentFile())).entrySet()) {
						// alpha 53: a game learned from a profile first (its details were checked by the user), then the database of DBGL
						// TEST29: each learned game in a folder (Wing Commander II and its Special Operations 1 and 2, all in one folder)
						List<GameDirEntry> learned = ownGameDirEntries(dirFile.getKey(), dirFile.getValue(), known, sourceOf);
						if (!learned.isEmpty()) {
							games_.addAll(learned);
							continue;
						}
						GameDirEntry gameDirEntry = constructGameDirEntry(dirFile.getKey(), dirFile.getValue(), games);
						if (gameDirEntry != null)
							games_.add(gameDirEntry);
					}
					games_ = nestedOnce(games_); // TEST26: the same start program in a folder and one below it: one game, the upper one
					// TEST27: a game found in the chosen folder itself (loose files there): told, not ticked; TEST a55-6: unless the
					// chosen folder is the one game (made of all found in it, below)
					if (!single_)
						games_ = markRoot(games_, dir_);
					// alpha 53 (TEST24): one import from a folder: also the game folders not recognized by their files (as "Games without
					// profile from folder" had them), the title from their text files or CD images if the database of MobyGames has it,
					// else from the name of the folder
					display_.asyncExec(() -> scanInfo_.append(text_.get("dialog.importdir.notice.folders").concat("  ")));
					List<File> dosboxDirs = new ArrayList<>();
					for (DosboxVersion db: new DosboxVersionRepository().listAll())
						dosboxDirs.add(db.getCanonicalPath());
					int recognized = games_.size();
					List<GameDirEntry> extra;
					try {
						extra = unrecognizedFolders(dir_, single_ ? List.of(): games_, existingProfiles_, dosboxDirs, cached(org.dbgl.util.ProfileCompletion.databaseLookup()),
							(n, of, name) -> display_.asyncExec(() -> {
								if (!scanStatus_.isDisposed())
									scanStatus_.setText(text_.get("dialog.importdir.notice.folderat", new Object[] {n, of, name}));
							}), known, sourceOf, single_);
					} catch (RuntimeException e) { // TEST26: told, not lost in the thread; the games recognized stay
						e.printStackTrace();
						extra = List.of();
						display_.asyncExec(() -> scanInfo_.append(text_.get("dialog.importdir.notice.foldersfailed", new Object[] {String.valueOf(e)}).concat(scanInfo_.getLineDelimiter())));
					}
					display_.asyncExec(() -> {
						if (!scanStatus_.isDisposed())
							scanStatus_.setText("");
					});
					games_.addAll(extra);
					if (single_) // TEST a55-6: the chosen folder is the one game: the best of what was found in it
						games_ = asOneGame(games_, dir_);
					long fromText = extra.stream().filter(g -> g.score_ > 0).count();
					int extras = extra.size();
					display_.asyncExec(() -> scanInfo_.append(text_.get("dialog.importdir.notice.foldersfound", new Object[] {extras, fromText, recognized}).concat(
						scanInfo_.getLineDelimiter())));
					games_ = sameTitles(games_, dir_); // TEST28: the same title in several folders: one ticked, the others told
					Collections.sort(games_);

					// alpha 53 (TEST24): what became of the learned games, to see why one was not recognized
					String fullReport = ownReport(own, fileMd5s, games_);
					// TEST a55-7: for one game only the line with the numbers, in the log (not the lists of all learned games not in it)
					String ownReport = (!single_ || (fullReport == null)) ? fullReport
							: "\u0000" + StringUtils.substringBefore(fullReport.startsWith("\u0000") ? fullReport.substring(1): fullReport, "\n\n");

					display_.syncExec(() -> {
						scanInfo_.append(text_.get("dialog.importdir.notice.foundgames", new Object[] {games_.size()}).concat(scanInfo_.getLineDelimiter()));
						if (ownReport != null) {
							boolean all = ownReport.startsWith("\u0000");
							String said = all ? ownReport.substring(1): ownReport;
							scanInfo_.append(said.concat(scanInfo_.getLineDelimiter()));
							if (!all)
								Mess_.on(shell_).txt(said).display();
						}
						progress_.setVisible(false);
						((GridData)progress_.getLayoutData()).exclude = true;
						finished_.setVisible(true);
						((GridData)finished_.getLayoutData()).exclude = false;
						finished_.getParent().layout();
						if (!games_.isEmpty()) {
							constructGameList();
							nextButton_.setEnabled(true);
							goForward();
						}
					});
				} catch (SQLException | NoSuchAlgorithmException | IOException | RuntimeException e) { // TEST26: also a fault of the program, not lost
					display_.syncExec(() -> Mess_.on(shell_).exception(e).warning());
				}
			}
		}.start();
	}

	/**
	 * alpha 53 (TEST24): the game folders in the chosen folder (each folder in it a game, see UnlinkedGames) that no profile uses
	 * and that are not one of the games recognized (nor in one, nor one in them): with the start program guessed, the title from
	 * the text files if the database has it (score 10), else from the name of the folder (score 0)
	 * @param lookup the games of the database for a title, or null for none
	 */
	public static List<GameDirEntry> unrecognizedFolders(File dir, List<GameDirEntry> recognized, List<Profile> existing, List<File> dosboxDirs,
			java.util.function.Function<String, List<org.dbgl.model.WebProfile>> lookup) {
		return unrecognizedFolders(dir, recognized, existing, dosboxDirs, lookup, null);
	}

	/**
	 * TEST26: games found in a folder and in one below it with a start program of the same name (a copy of the game, or the
	 * program twice): one game, the one higher up, with a note on the other (the same file, or one of that name)
	 */
	public static List<GameDirEntry> nestedOnce(List<GameDirEntry> games) {
		var text = org.dbgl.service.TextService.getInstance();
		List<GameDirEntry> result = new ArrayList<>(games);
		java.util.Set<GameDirEntry> gone = new java.util.HashSet<>();
		Map<GameDirEntry, List<String>> notes = new java.util.HashMap<>();
		for (GameDirEntry lower: games) {
			if (lower.getOptMain().isEmpty())
				continue;
			java.nio.file.Path lp = canonical(lower.dir_).toPath();
			GameDirEntry upper = games.stream().filter(u -> (u != lower) && !gone.contains(u) && u.getOptMain().isPresent()
					&& u.getMain().getName().equalsIgnoreCase(lower.getMain().getName()) && lp.startsWith(canonical(u.dir_).toPath()) && !lp.equals(canonical(u.dir_).toPath()))
					.min(java.util.Comparator.comparingInt(u -> canonical(u.dir_).toPath().getNameCount())).orElse(null);
			if (upper == null)
				continue;
			gone.add(lower);
			String where = canonical(upper.dir_).toPath().relativize(canonical(lower.getMain()).toPath()).toString();
			notes.computeIfAbsent(upper, k -> new ArrayList<>()).add(text.get(sameFile(upper.getMain(), lower.getMain()) ? "dialog.importdir.nested.same": "dialog.importdir.nested.name",
				new Object[] {where}));
		}
		result.removeAll(gone);
		for (int i = 0; i < result.size(); i++) {
			GameDirEntry g = result.get(i);
			List<String> n = notes.get(g);
			if (n == null)
				continue;
			g.notes_.addAll(n);
		}
		return result;
	}

	/**
	 * TEST27: a game recognized in the chosen folder itself: most likely loose files there (its profile would have the whole
	 * folder as its drive). It gets a note and is not ticked (see populate).
	 */
	public static List<GameDirEntry> markRoot(List<GameDirEntry> games, File root) {
		File r = canonical(root);
		List<GameDirEntry> result = new ArrayList<>();
		for (GameDirEntry g: games) {
			if (!canonical(g.dir_).equals(r)) {
				result.add(g);
				continue;
			}
			g.notes_.add(org.dbgl.service.TextService.getInstance().get("dialog.importdir.rootfolder"));
			g.untick_ = true;
			result.add(g);
		}
		return result;
	}

	/**
	 * TEST a55-6: the chosen folder is the one game: of what was recognized in it (by its files), the best one (score, then the
	 * shortest path), for the chosen folder (mounted as C:, so a Windows next to it is found); the others are parts of it
	 */
	public static List<GameDirEntry> asOneGame(List<GameDirEntry> games, File root) {
		if (games.isEmpty())
			return games;
		// a learned game first (it was checked by someone), then by score, then the shortest path
		GameDirEntry best = games.stream().sorted(java.util.Comparator.comparing((GameDirEntry g) -> !g.learned_).thenComparingInt(g -> -g.score_).thenComparingInt(
			g -> g.dir_.getPath().length())).findFirst().get();
		GameDirEntry one = new GameDirEntry(root, best.getOptMain(), best.getOptSetup(), best.executables_, best.webProfile_, best.score_, best.explanation_);
		one.params_ = best.params_;
		one.cdImage_ = best.cdImage_;
		one.learned_ = best.learned_;
		one.notes_.addAll(best.notes_);
		return new ArrayList<>(List.of(one));
	}

	/**
	 * TEST28: games found with the same title in several folders (copies of a game, an installer folder next to the game): each
	 * gets a note on the other folders; only one stays ticked: the one with the highest score, then the shortest folder path
	 * (the copy with the plainer name: "PRINCE" before "PRINCE - Kopie")
	 */
	public static List<GameDirEntry> sameTitles(List<GameDirEntry> games, File root) {
		var text = org.dbgl.service.TextService.getInstance();
		java.nio.file.Path r = canonical(root).toPath();
		Map<String, List<GameDirEntry>> byTitle = new java.util.LinkedHashMap<>();
		for (GameDirEntry g: games)
			byTitle.computeIfAbsent(org.dbgl.util.searchengine.WebSearchEngine.comparable(g.webProfile_.getTitle()), k -> new ArrayList<>()).add(g);
		for (Map.Entry<String, List<GameDirEntry>> e: byTitle.entrySet()) {
			List<GameDirEntry> same = e.getValue();
			if (e.getKey().isEmpty() || (same.size() < 2))
				continue;
			// TEST30: the highest score, then a folder with this game alone (not the folder of a collection that has its program too:
			// SimCity 2000 in SIM2000, not in SC2000 of the CD Collection), then a folder named like the title ("PRINCE" for Prince of
			// Persia, not "ARGER"), then the shortest path
			Map<File, Long> perDir = games.stream().collect(Collectors.groupingBy(g -> canonical(g.dir_), Collectors.counting()));
			GameDirEntry keep = same.stream().min(java.util.Comparator.comparingInt((GameDirEntry g) -> -g.score_)
					.thenComparingLong(g -> perDir.getOrDefault(canonical(g.dir_), 1L))
					.thenComparingInt(g -> namedLike(g) ? 0: 1)
					.thenComparingInt(g -> g.dir_.getPath().length()).thenComparing(g -> g.dir_.getPath())).get();
			for (GameDirEntry g: same) {
				List<String> others = same.stream().filter(o -> o != g).map(o -> shortPath(r, o.dir_)).toList();
				String note = text.get("dialog.importdir.sametitle", new Object[] {String.join(", ", others)});
				g.notes_.add(note);
				g.untick_ |= (g != keep);
			}
		}
		return new ArrayList<>(games);
	}

	/** the name of the folder begins as the title does ("PRINCE" for "Prince of Persia", "DOOM2" for "DOOM II": the first letters) */
	static boolean namedLike(GameDirEntry g) {
		String folder = org.dbgl.util.searchengine.WebSearchEngine.comparable(g.dir_.getName());
		String title = org.dbgl.util.searchengine.WebSearchEngine.comparable(g.webProfile_.getTitle());
		int n = Math.min(4, Math.min(folder.length(), title.length()));
		return (n >= 2) && title.startsWith(folder.substring(0, n));
	}

	private static String shortPath(java.nio.file.Path root, File dir) {
		java.nio.file.Path d = canonical(dir).toPath();
		return d.startsWith(root) && !d.equals(root) ? root.relativize(d).toString(): dir.getPath();
	}

	private static boolean sameFile(File a, File b) {
		try {
			return (a.length() == b.length()) && Arrays.equals(FilesUtils.md5(a), FilesUtils.md5(b));
		} catch (IOException | NoSuchAlgorithmException | RuntimeException e) {
			return false;
		}
	}

	/**
	 * alpha 55: a learned game of Windows whose program is on its CD: WIN.COM of the Windows in the folder as the program, the
	 * image mounted as D:, and (unless Windows starts a program itself) "D:\\CONGO.EXE" for WIN; null without Windows
	 */
	static GameDirEntry cdWindowsGame(File dir, org.dbgl.util.OwnKnownGames.OnCd onCd, List<File> exes, String source) {
		String[] win = org.dbgl.util.UnlinkedGames.windowsStartingFromCd(dir, onCd.path());
		if (win == null)
			return null;
		org.dbgl.util.OwnKnownGames.Entry e = onCd.entry();
		org.dbgl.model.WebProfile web = new org.dbgl.model.WebProfile();
		web.setTitle(e.title());
		web.setDeveloperName(e.developer());
		web.setPublisherName(e.publisher());
		web.setYear(e.year());
		web.setGenre(e.genre());
		web.setUrl(StringUtils.EMPTY);
		web.setNotes(StringUtils.EMPTY);
		File winCom = new File(win[0]);
		GameDirEntry entry = new GameDirEntry(dir, Optional.of(winCom), Optional.empty(), exes, web, 35, e.main().name() + " (35, " + onCd.image().getName() + ") - " + source);
		entry.params_ = win[1];
		entry.cdImage_ = onCd.image();
		entry.learned_ = true;
		entry.notes_.add(entry.explanation_);
		entry.notes_.add(org.dbgl.service.TextService.getInstance().get("dialog.importdir.windowsgame", new Object[] {StringUtils.defaultIfBlank(win[1], "-")}));
		return entry;
	}

	/** told for each folder looked at: the how manieth of how many, and its name */
	public interface Progress {
		void at(int n, int of, String name);
	}

	public static List<GameDirEntry> unrecognizedFolders(File dir, List<GameDirEntry> recognized, List<Profile> existing, List<File> dosboxDirs,
			java.util.function.Function<String, List<org.dbgl.model.WebProfile>> lookup, Progress progress) {
		return unrecognizedFolders(dir, recognized, existing, dosboxDirs, lookup, progress, List.of(), e -> "");
	}

	/** alpha 55: with the learned games: a folder with Windows whose CD (an image in it) holds a learned game of Windows */
	public static List<GameDirEntry> unrecognizedFolders(File dir, List<GameDirEntry> recognized, List<Profile> existing, List<File> dosboxDirs,
			java.util.function.Function<String, List<org.dbgl.model.WebProfile>> lookup, Progress progress, List<org.dbgl.util.OwnKnownGames.Entry> known,
			java.util.function.Function<org.dbgl.util.OwnKnownGames.Entry, String> sourceOf) {
		return unrecognizedFolders(dir, recognized, existing, dosboxDirs, lookup, progress, known, sourceOf, false);
	}

	/** TEST a55-6: single, the chosen folder is the one game folder */
	public static List<GameDirEntry> unrecognizedFolders(File dir, List<GameDirEntry> recognized, List<Profile> existing, List<File> dosboxDirs,
			java.util.function.Function<String, List<org.dbgl.model.WebProfile>> lookup, Progress progress, List<org.dbgl.util.OwnKnownGames.Entry> known,
			java.util.function.Function<org.dbgl.util.OwnKnownGames.Entry, String> sourceOf, boolean single) {
		List<GameDirEntry> result = new ArrayList<>();
		File[] top = dir.listFiles(File::isDirectory);
		int of = top == null ? 0: top.length;
		int[] n = {0};
		org.dbgl.util.UnlinkedGames.Result found = single ? org.dbgl.util.UnlinkedGames.findSingle(dir, org.dbgl.util.UnlinkedGames.usedBy(existing), dosboxDirs)
				: org.dbgl.util.UnlinkedGames.find(dir, org.dbgl.util.UnlinkedGames.usedBy(existing), dosboxDirs, progress == null ? null: f -> progress.at(++n[0], of, f.getName()), null);
		var text = org.dbgl.service.TextService.getInstance();
		int at = 0;
		for (org.dbgl.util.UnlinkedGames.Game g: found.games()) {
			if (progress != null)
				progress.at(++at, found.games().size(), g.dir().getName());
			java.nio.file.Path gp = canonical(g.dir()).toPath();
			if (recognized.stream().map(r -> canonical(r.dir_).toPath()).anyMatch(r -> r.startsWith(gp) || gp.startsWith(r)))
				continue;
			if ((g.main() != null) && org.dbgl.util.DuplicateProfiles.startsWindows(g.main().getName()) && !known.isEmpty()) {
				// alpha 55: Windows in the folder and a learned game of Windows on its CD (e.g. "WIN D:\\CONGO.EXE", D: congo.iso)
				org.dbgl.util.OwnKnownGames.OnCd onCd = org.dbgl.util.OwnKnownGames.findOnCd(g.dir(), known);
				GameDirEntry fromCd = onCd == null ? null: cdWindowsGame(g.dir(), onCd, new ArrayList<>(g.programs()), sourceOf.apply(onCd.entry()));
				if (fromCd != null) {
					result.add(fromCd);
					continue;
				}
			}
			org.dbgl.model.WebProfile web = new org.dbgl.model.WebProfile();
			web.setTitle(org.dbgl.util.UnlinkedGames.titleOf(g.dir()));
			web.setDeveloperName(StringUtils.EMPTY);
			web.setPublisherName(StringUtils.EMPTY);
			web.setYear(StringUtils.EMPTY);
			web.setGenre(StringUtils.EMPTY);
			web.setUrl(StringUtils.EMPTY);
			web.setNotes(StringUtils.EMPTY);
			int score = 0;
			String explanation = text.get("dialog.importdir.fromfolder");
			org.dbgl.util.TextTitles.Found t = lookup == null ? null: org.dbgl.util.TextTitles.match(g.dir(), lookup);
			if (t != null) {
				org.dbgl.model.WebProfile w = t.game();
				try {
					w = MetropolisSearchEngine.getInstance().getEntryDetailedInformation(w);
				} catch (IOException | RuntimeException e) {
					// the title only
				}
				web = w;
				score = 10;
				explanation = text.get("dialog.importdir.fromtext", new Object[] {t.source()});
			}
			GameDirEntry entry = new GameDirEntry(g.dir(), Optional.ofNullable(g.main()), Optional.ofNullable(g.setup()), new ArrayList<>(g.programs()), web, score, explanation);
			entry.params_ = g.params();
			entry.notes_.add(explanation); // TEST29: where the title comes from, in the list as well
			if ((g.main() != null) && org.dbgl.util.DuplicateProfiles.startsWindows(g.main().getName()))
				entry.notes_.add(text.get("dialog.importdir.windowsgame", new Object[] {StringUtils.defaultIfBlank(g.params(), "-")}));
			result.add(entry);
		}
		return result;
	}

	/** the answers of the database kept for the search terms asked once (the same title comes in many folders) */
	static java.util.function.Function<String, List<org.dbgl.model.WebProfile>> cached(java.util.function.Function<String, List<org.dbgl.model.WebProfile>> lookup) {
		if (lookup == null)
			return null;
		Map<String, List<org.dbgl.model.WebProfile>> answers = new java.util.HashMap<>();
		return t -> answers.computeIfAbsent(t.toUpperCase(java.util.Locale.ROOT), k -> lookup.apply(t));
	}

	private static File canonical(File f) {
		try {
			return f.getCanonicalFile();
		} catch (IOException e) {
			return f.getAbsoluteFile();
		}
	}

	/** alpha 53 (TEST24): of the learned games, how many were recognized, and which not and why; null if all or none learned */
	static String ownReport(List<org.dbgl.util.OwnKnownGames.Entry> own, List<ImmutablePair<File, byte[]>> files, List<GameDirEntry> found) {
		if (own.isEmpty())
			return null;
		Map<String, java.util.Set<String>> md5s = new java.util.HashMap<>();
		for (ImmutablePair<File, byte[]> f: files)
			md5s.computeIfAbsent(f.getKey().getName(), k -> new java.util.TreeSet<>()).add(java.util.HexFormat.of().formatHex(f.getValue()));
		java.util.Set<String> titles = found.stream().map(g -> g.webProfile_.getTitle()).collect(Collectors.toSet());
		org.dbgl.util.OwnKnownGames.Report r = org.dbgl.util.OwnKnownGames.report(own, md5s, titles);
		var text = org.dbgl.service.TextService.getInstance();
		if (r.changed().isEmpty() && r.missing().isEmpty()) // TEST30: said in the log too (no window for it)
			return "\u0000" + text.get("dialog.importdir.ownreport.all", new Object[] {r.learned()});
		StringBuilder sb = new StringBuilder(text.get("dialog.importdir.ownreport", new Object[] {r.learned(), r.recognized().size(), r.changed().size(), r.missing().size()}));
		if (!r.changed().isEmpty())
			sb.append("\n\n").append(text.get("dialog.importdir.ownreport.changed")).append("\n  ").append(shortList(r.changed()));
		if (!r.missing().isEmpty())
			sb.append("\n\n").append(text.get("dialog.importdir.ownreport.missing")).append("\n  ").append(shortList(r.missing()));
		return sb.toString();
	}

	private static String shortList(List<String> items) {
		return String.join("\n  ", items.subList(0, Math.min(25, items.size()))) + (items.size() > 25 ? "\n  ... (+" + (items.size() - 25) + ")": "");
	}

	/**
	 * TEST29: all games learned from profiles in a folder, one entry each (several programs of a folder learned as games of their
	 * own, e.g. Wing Commander II and its two Special Operations): by checksum of their start program; if none, as
	 * ownGameDirEntry by the setup program
	 */
	public static List<GameDirEntry> ownGameDirEntries(File dir, List<ImmutablePair<File, byte[]>> files, List<org.dbgl.util.OwnKnownGames.Entry> own, String source) {
		return ownGameDirEntries(dir, files, own, e -> source);
	}

	/** alpha 54: where each game is known from: the own list or the list of the community (the same object, not only equal) */
	public static java.util.function.Function<org.dbgl.util.OwnKnownGames.Entry, String> sourceOf(List<org.dbgl.util.OwnKnownGames.Entry> community, String ownSource,
			String communitySource) {
		java.util.Set<org.dbgl.util.OwnKnownGames.Entry> fromCommunity = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
		fromCommunity.addAll(community);
		return e -> fromCommunity.contains(e) ? communitySource: ownSource;
	}

	public static List<GameDirEntry> ownGameDirEntries(File dir, List<ImmutablePair<File, byte[]>> files, List<org.dbgl.util.OwnKnownGames.Entry> own,
			java.util.function.Function<org.dbgl.util.OwnKnownGames.Entry, String> source) {
		List<GameDirEntry> result = new ArrayList<>();
		Map<String, String> md5s = new java.util.LinkedHashMap<>();
		for (ImmutablePair<File, byte[]> file: files)
			md5s.put(file.getKey().getName().toUpperCase(java.util.Locale.ROOT), java.util.HexFormat.of().formatHex(file.getValue()));
		java.util.Set<String> mains = new java.util.HashSet<>();
		for (org.dbgl.util.OwnKnownGames.Entry e: org.dbgl.util.OwnKnownGames.matchAll(own, md5s)) {
			if (!mains.add(e.main().name().toUpperCase(java.util.Locale.ROOT)))
				continue; // the same program learned twice (two profiles): once
			GameDirEntry g = ownGameDirEntry(dir, files, List.of(e), source);
			if (g != null)
				result.add(g);
		}
		if (result.isEmpty()) {
			GameDirEntry g = ownGameDirEntry(dir, files, own, source);
			if (g != null)
				result.add(g);
		}
		return result;
	}

	/**
	 * alpha 53: a folder whose start program is among the games learned from profiles: the details from there, the start program
	 * and (if it is there with the same checksum) the setup program; scored as the database of DBGL would (35 and 15)
	 */
	public static GameDirEntry ownGameDirEntry(File dir, List<ImmutablePair<File, byte[]>> files, List<org.dbgl.util.OwnKnownGames.Entry> own, String source) {
		return ownGameDirEntry(dir, files, own, e -> source);
	}

	public static GameDirEntry ownGameDirEntry(File dir, List<ImmutablePair<File, byte[]>> files, List<org.dbgl.util.OwnKnownGames.Entry> own,
			java.util.function.Function<org.dbgl.util.OwnKnownGames.Entry, String> sourceOf) {
		if (own.isEmpty())
			return null;
		Map<String, String> md5s = new java.util.LinkedHashMap<>();
		for (ImmutablePair<File, byte[]> file: files)
			md5s.put(file.getKey().getName(), java.util.HexFormat.of().formatHex(file.getValue()));
		org.dbgl.util.OwnKnownGames.Entry strict = org.dbgl.util.OwnKnownGames.match(own, md5s);
		// alpha 53 (TEST24): the start program changed since it was learned, the setup program the same: still that game
		org.dbgl.util.OwnKnownGames.Entry entry = strict != null ? strict: org.dbgl.util.OwnKnownGames.matchBySetup(own, md5s);
		if (entry == null)
			return null;
		String source = sourceOf.apply(entry);
		List<File> exes = FilesUtils.listExecutablesInDirRecursive(dir);
		Optional<File> main = files.stream().map(ImmutablePair::getKey).filter(f -> f.getName().equalsIgnoreCase(entry.main().name())).findFirst();
		if (main.isEmpty())
			return null;
		org.dbgl.util.OwnKnownGames.KnownFile setupKnown = entry.setupFile();
		Optional<File> setup = setupKnown == null ? Optional.empty()
				: files.stream().filter(f -> f.getKey().getName().equalsIgnoreCase(setupKnown.name()) && setupKnown.md5().equals(java.util.HexFormat.of().formatHex(f.getValue()))).map(
					ImmutablePair::getKey).findFirst();
		if (!exes.contains(main.get()))
			exes = new ArrayList<>(Stream.concat(Stream.of(main.get()), exes.stream()).toList()); // e.g. a .BAT the list of programs leaves out
		org.dbgl.model.WebProfile web = new org.dbgl.model.WebProfile();
		web.setTitle(entry.title());
		web.setDeveloperName(entry.developer());
		web.setPublisherName(entry.publisher());
		web.setYear(entry.year());
		web.setGenre(entry.genre());
		web.setUrl(StringUtils.EMPTY);
		web.setNotes(StringUtils.EMPTY);
		if (strict == null) // recognized by the setup program alone, the start program another one than learned
			return new GameDirEntry(dir, main, setup, exes, web, 30, setup.get().getName() + " (15), " + main.get().getName() + " (15) - " + source + ", "
					+ org.dbgl.service.TextService.getInstance().get("dialog.importdir.ownchanged"));
		String explanation = main.get().getName() + " (35)" + (setup.isPresent() ? ", " + setup.get().getName() + " (15)": StringUtils.EMPTY) + " - "
				+ source;
		GameDirEntry learned = entry.main().windows() ? windowsGame(dir, main.get(), setup, exes, web, setup.isPresent() ? 50: 35, explanation)
				: new GameDirEntry(dir, main, setup, exes, web, setup.isPresent() ? 50: 35, explanation);
		learned.learned_ = true; // TEST a55-6
		return learned;
	}

	/**
	 * alpha 55: a learned game of Windows 3.x: started by the Windows in its folder ("WIN C:\\GAME\\SPIEL.EXE"), as the profile
	 * it was learned from. Without a Windows in the folder its program is taken as it is, not ticked, with a note
	 */
	static GameDirEntry windowsGame(File dir, File program, Optional<File> setup, List<File> exes, org.dbgl.model.WebProfile web, int score, String explanation) {
		String[] win = org.dbgl.util.UnlinkedGames.windowsStarting(dir, program);
		org.dbgl.service.ITextService text = org.dbgl.service.TextService.getInstance();
		if (win == null) {
			GameDirEntry entry = new GameDirEntry(dir, Optional.of(program), setup, exes, web, score, explanation);
			entry.untick_ = true;
			entry.notes_.add(text.get("dialog.importdir.ownwindowsmissing"));
			return entry;
		}
		File winCom = new File(win[0]);
		GameDirEntry entry = new GameDirEntry(dir, Optional.of(winCom), setup.filter(s -> !s.equals(winCom)), exes, web, score, explanation);
		entry.params_ = win[1];
		entry.notes_.add(text.get("dialog.importdir.windowsgame", new Object[] {StringUtils.defaultIfBlank(win[1], "-")}));
		return entry;
	}

	private static GameDirEntry constructGameDirEntry(File dir, List<ImmutablePair<File, byte[]>> files, Map<Integer, GameData> games) throws IOException {
		// alpha 53: the scores are reset whatever comes out: before, a folder given up on (e.g. one without programs, such as a
		// folder of data files) left its scores behind, and the next folder could get that game
		try {
			return scoreGameDirEntry(dir, files, games);
		} finally {
			games.values().forEach(x -> x.fileSets_.forEach(y -> y.set_.values().forEach(FileData::resetScore)));
		}
	}

	private static GameDirEntry scoreGameDirEntry(File dir, List<ImmutablePair<File, byte[]>> files, Map<Integer, GameData> games) throws IOException {
		// alpha 53: a file that several games have (the same name and checksum, e.g. SIERRA.COM of the games of Sierra, or the
		// SETUP.EXE of the games with the Build engine) says nothing about which game it is: it does not count. The map has a
		// release per key: the releases of one game (its game id) are one owner
		Map<String, java.util.Set<Integer>> owners = new java.util.HashMap<>();
		for (GameData gameData: games.values())
			for (FileSet set: gameData.fileSets_)
				for (Map.Entry<String, FileData> fd: set.set_.entrySet())
					if (fd.getValue().md5_ != null)
						owners.computeIfAbsent(fd.getKey() + "|" + java.util.HexFormat.of().formatHex(fd.getValue().md5_), k -> new java.util.HashSet<>()).add(
							gameData.webProfile_.getGameId());
		for (Map.Entry<Integer, GameData> gameData: games.entrySet()) {
			for (FileSet set: gameData.getValue().fileSets_) {
				for (ImmutablePair<File, byte[]> file: files) {
					String filename = file.getKey().getName();
					if (set.set_.containsKey(filename)) {
						FileData fileData = set.set_.get(filename);
						if ((fileData.md5_ != null) && Arrays.equals(fileData.md5_, file.getValue())
								&& (owners.getOrDefault(filename + "|" + java.util.HexFormat.of().formatHex(fileData.md5_), java.util.Set.of()).size() == 1))
							fileData.scoreByType();
					}
				}
			}
		}

		FileSet set = games.values().stream().flatMap(x -> x.fileSets_.stream()).max(Comparator.comparing(FileSet::getScore)).orElse(null);

		if (set == null || set.getScore() <= 0)
			return null;
		// alpha 53: without the start program it takes more than the setup program or two further files alone (the setup program
		// and one further file, or three further files): such a match was often another game of the same maker
		boolean main = set.set_.values().stream().anyMatch(x -> x.getScore() > 0 && x.type_ == FileType.MAIN);
		if (!main && set.getScore() < 25)
			return null;

		List<File> exes = FilesUtils.listExecutablesInDirRecursive(dir);
		if (exes.isEmpty())
			return null;

		Map.Entry<Integer, GameData> game = games.entrySet().stream().filter(x -> x.getValue().fileSets_.contains(set)).findFirst().orElse(null);
		if (game == null)
			return null;

		// alpha 53: the program found itself (nearest to the game folder), not one of that name in the game folder: since alpha 53 the
		// files can be in folders below as well (the import from a folder looks at a whole game folder)
		Comparator<File> nearest = Comparator.comparingInt((File f) -> f.toPath().getNameCount()).thenComparing(File::getPath);
		Optional<File> mainFile = set.set_.entrySet().stream().filter(x -> x.getValue().type_ == FileType.MAIN && x.getValue().getScore() > 0).flatMap(
			x -> exes.stream().filter(y -> y.getName().equals(x.getKey()))).sorted(nearest).findFirst();
		if (mainFile.isEmpty()) // alpha 53: recognized by other files: the start program guessed
			mainFile = guessMain(dir, exes, set.set_.entrySet().stream().filter(x -> x.getValue().type_ == FileType.MAIN).map(Map.Entry::getKey).toList());
		GameDirEntry result = new GameDirEntry(dir, mainFile,
				// alpha 53: no program for Windows as the setup program (the database gives the SETUP.EXE of Ultima VII Part Two, which
				// sets up a screen saver of Windows 3.x)
				set.set_.entrySet().stream().filter(x -> x.getValue().type_ == FileType.SETUP && x.getValue().getScore() > 0).flatMap(
					x -> exes.stream().filter(y -> y.getName().equals(x.getKey()))).filter(ImportDirDialog::forDos).sorted(nearest).findFirst(),
				exes, MetropolisSearchEngine.getInstance().getEntryDetailedInformation(game.getValue().webProfile_), set.getScore(), set.set_.entrySet().stream().sorted((o1, o2) -> {
					int comp = Integer.compare(o2.getValue().getScore(), o1.getValue().getScore());
					return comp == 0 ? o1.getKey().compareTo(o2.getKey()): comp;
				}).map(x -> x.getKey() + " (" + x.getValue().getScore() + ")").collect(Collectors.joining(", "))

		);
		return result;
	}

	/**
	 * alpha 53: for the import from a folder: which of these game folders are known games, each looked at as a whole (with its
	 * folders below): learned from a profile first, then the database of DBGL. Folders not known are not in the result; a folder
	 * whose files cannot be read is left out as well.
	 */
	public static Map<File, GameDirEntry> recognize(List<File> gameDirs, String ownSource) {
		// alpha 54: with the list of the community, if it was loaded
		List<org.dbgl.util.OwnKnownGames.Entry> community = org.dbgl.util.OwnKnownGames.load(org.dbgl.util.OwnKnownGames.communityFile());
		return recognize(gameDirs, org.dbgl.util.OwnKnownGames.withCommunity(org.dbgl.util.OwnKnownGames.load(org.dbgl.util.OwnKnownGames.file()), community), true,
			sourceOf(community, ownSource, org.dbgl.service.TextService.getInstance().get("dialog.importdir.communityrecognition")));
	}

	public static Map<File, GameDirEntry> recognize(List<File> gameDirs, List<org.dbgl.util.OwnKnownGames.Entry> own, boolean database, String ownSource) {
		return recognize(gameDirs, own, database, e -> ownSource);
	}

	public static Map<File, GameDirEntry> recognize(List<File> gameDirs, List<org.dbgl.util.OwnKnownGames.Entry> own, boolean database,
			java.util.function.Function<org.dbgl.util.OwnKnownGames.Entry, String> ownSource) {
		Map<File, GameDirEntry> result = new java.util.LinkedHashMap<>();
		GameFilesRepository repo = new GameFilesRepository();
		List<String> names = new ArrayList<>();
		try {
			if (database)
				names.addAll(repo.listAllFilenames());
		} catch (SQLException | RuntimeException e) {
			database = false; // without the database: only the games learned from profiles
		}
		names.addAll(org.dbgl.util.OwnKnownGames.filenames(own));
		if (names.isEmpty())
			return result;
		NameFileFilter filter = new NameFileFilter(names);
		Map<File, List<ImmutablePair<File, byte[]>>> perDir = new java.util.LinkedHashMap<>();
		List<ImmutablePair<File, byte[]>> all = new ArrayList<>();
		for (File dir: gameDirs) {
			List<ImmutablePair<File, byte[]>> files = new ArrayList<>();
			try {
				for (File file: FileUtils.listFiles(dir, filter, TrueFileFilter.INSTANCE))
					files.add(new ImmutablePair<>(file, FilesUtils.md5(file)));
			} catch (IOException | NoSuchAlgorithmException | RuntimeException e) {
				continue;
			}
			if (!files.isEmpty()) {
				perDir.put(dir, files);
				all.addAll(files);
			}
		}
		Map<Integer, GameData> games = new java.util.HashMap<>();
		try {
			if (database && !all.isEmpty())
				games = repo.getGamesWithMd5Ids(all);
		} catch (SQLException | RuntimeException e) {
			// as above
		}
		for (Map.Entry<File, List<ImmutablePair<File, byte[]>>> e: perDir.entrySet()) {
			GameDirEntry entry = ownGameDirEntry(e.getKey(), e.getValue(), own, ownSource);
			try {
				if (entry == null && !games.isEmpty())
					entry = constructGameDirEntry(e.getKey(), e.getValue(), games);
			} catch (IOException | RuntimeException x) {
				entry = null;
			}
			if (entry != null)
				result.put(e.getKey(), entry);
		}
		return result;
	}

	/** alpha 53: no program for Windows (DOSBox cannot run one) */
	static boolean forDos(File f) {
		String kind = f.isFile() ? org.dbgl.util.ProfileChecks.programKind(f): null;
		return !"pe".equals(kind) && !"ne".equals(kind);
	}

	/** helpers that are no game: setup and install programs, DOS extenders, packers, drivers */
	private static final java.util.regex.Pattern HELPER = java.util.regex.Pattern.compile(
		"(?i)(setup|install|instal|inst|uninst.*|config|cfg|setsound|setmain|sndsetup|soundset|sound|setblast|dos4gw|dos32a|pmodew|cwsdpmi|dpmi.*|go32.*|readme|read|"
				+ "unzip|pkunzip|pkzip|lha|lharc|arj|catalog|order|patch|univbe|vesa.*|mouse|keyb|loadfix|commit|tl|vbe.*|"
				+ "smartdrv|himem|emm386|mscdex|share|doskey|setver|ramdrive|scandisk|defrag)"); // TEST26: tools of DOS

	/**
	 * alpha 53: the start program of a game recognized by other files: (1) the start program of the database by its name, even with
	 * another checksum (e.g. patched), in the game folder itself before one below; (2) a program in the game folder named like the
	 * folder; (3) the only program in the game folder that is no helper (setup, install, DOS extender ...); else none
	 */
	public static Optional<File> guessMain(File dir, List<File> exes, List<String> mainNames) {
		Comparator<File> nearest = Comparator.comparingInt((File f) -> f.toPath().getNameCount()).thenComparing(File::getPath);
		Optional<File> byName = exes.stream().filter(f -> mainNames.stream().anyMatch(n -> n.equalsIgnoreCase(f.getName()))).sorted(nearest).findFirst();
		if (byName.isPresent())
			return byName;
		List<File> top = exes.stream().filter(f -> dir.equals(f.getParentFile()) && !HELPER.matcher(org.apache.commons.io.FilenameUtils.getBaseName(f.getName())).matches()).toList();
		Optional<File> likeFolder = top.stream().filter(f -> org.apache.commons.io.FilenameUtils.getBaseName(f.getName()).equalsIgnoreCase(dir.getName())).findFirst();
		if (likeFolder.isPresent())
			return likeFolder;
		return top.size() == 1 ? Optional.of(top.get(0)): Optional.empty();
	}

	/** a program as shown in the list: with the folder below the game folder, if it is in one */
	static String relative(File dir, File f) {
		try {
			return dir.toPath().relativize(f.toPath()).toString();
		} catch (IllegalArgumentException e) {
			return f.getName();
		}
	}

	@Override
	protected boolean onNext(int step) {
		if (step == 1) {
			return conditionsForStep2Ok();
		} else if (step == 2) {
			// no conditions
		} else if (step == 3) {
			if (mapper_.getSelectionIndex() == 1)
				profile_.setValue("sdl", "mapperfile", settings_.getValue("profile", "uniquemapperfile"));
			updateProfileByControls();
			List<GameDirEntry> games = IntStream.range(0, games_.size()).filter(x -> table_.getItem(x).getChecked()).mapToObj(x -> games_.get(x)).toList();
			// TEST27: what the search found (also what became of the learned games) at the top of the log, to be saved with it
			log_.setText(scanInfo_.getText().strip() + log_.getLineDelimiter() + "----" + log_.getLineDelimiter());
			job_ = new ImportDirThread(log_, progressBar_, status_, games, profile_, consultConf_.getSelection());
		} else if (step == 4) {
			if (job_.isEverythingOk()) {
				Mess_.on(shell_).key("dialog.import.notice.importok").display();
			} else {
				Mess_.on(shell_).key("dialog.import.error.problem").warning();
			}
			setReviewStatus("dialog.export.reviewlog");
			status_.pack();

			result_ = Boolean.valueOf(job_ != null);
		}
		return true;
	}

	private void populate(Table table) {
		for (GameDirEntry game: games_) {
			TableItem newItemTableItem = new TableItem(table, SWT.NONE);
			newItemTableItem.setChecked(game.getOptMain().isPresent() && !game.untick_ && !canonical(game.dir_).equals(canonical(dir_))
					&& existingProfiles_.stream().noneMatch(x -> game.dir_.equals(x.getCombinedConfiguration().getAutoexec().getCanonicalGameDir())));
			newItemTableItem.setText(1, game.dir_.getPath());
			newItemTableItem.setText(2, game.webProfile_.getTitle());
			newItemTableItem.setText(3, game.getOptMain().isPresent() ? relative(game.dir_, game.getMain()) + (game.executables_.size() > 1 ? ' ' + TRIANGLE_DOWN: StringUtils.EMPTY): TRIANGLE_DOWN);
			newItemTableItem.setText(4, game.getOptSetup().isPresent() ? relative(game.dir_, game.getSetup()) + (game.executables_.size() > 1 ? ' ' + TRIANGLE_DOWN: StringUtils.EMPTY)
					: game.executables_.size() > 1 ? TRIANGLE_DOWN: StringUtils.EMPTY);
			newItemTableItem.setText(5, StringUtils.defaultString(game.webProfile_.getPublisherName()));
			newItemTableItem.setText(6, game.webProfile_.getYear());
			newItemTableItem.setText(7, Integer.toString(game.score_));
			newItemTableItem.setText(8, String.join("; ", game.notes_));
			newItemTableItem.setData(game.explanation_);
		}
	}

	private void constructGameList() {
		populate(table_);

		// alpha 53: the folder of a game opened in the file manager, from its context menu or with a double click on the folder
		if (table_.getMenu() == null) {
			org.eclipse.swt.widgets.Menu menu = new org.eclipse.swt.widgets.Menu(table_);
			org.eclipse.swt.widgets.MenuItem open = new org.eclipse.swt.widgets.MenuItem(menu, SWT.PUSH);
			open.setText(text_.get("dialog.main.profile.openfolder"));
			open.addListener(SWT.Selection, e -> openSelectedFolder());
			menu.addListener(SWT.Show, e -> open.setEnabled(table_.getSelectionIndex() >= 0));
			table_.setMenu(menu);
			table_.addListener(SWT.MouseDoubleClick, e -> {
				int i = table_.getSelectionIndex();
				if (i >= 0 && table_.getItem(i).getBounds(1).contains(e.x, e.y))
					openSelectedFolder();
			});
		}

		final TableEditor editor = new TableEditor(table_);
		editor.horizontalAlignment = SWT.LEFT;
		editor.grabHorizontal = true;

		table_.addListener(SWT.MouseDown, event -> {

			Control existingEditorControl = editor.getEditor();
			if (existingEditorControl != null)
				existingEditorControl.dispose();

			Rectangle clientArea = table_.getClientArea();
			Point pt = new Point(event.x, event.y);
			int index = table_.getTopIndex();

			while (index < table_.getItemCount()) {

				boolean visible = false;
				final TableItem item = table_.getItem(index);
				final GameDirEntry game = games_.get(index);

				for (int i = 0; i < table_.getColumnCount(); i++) {

					Rectangle rect = item.getBounds(i);

					if (rect.contains(pt)) {
						final int column = i;

						if (column == 2) {
							final Text title = new Text(table_, SWT.NONE);
							title.setText(item.getText(i));
							title.selectAll();
							title.setFocus();
							editor.setEditor(title, item, i);
							Listener textListener = e -> {
								if (e.type == SWT.FocusOut) {
									game.webProfile_.setTitle(title.getText());
									title.dispose();
								} else if (e.type == SWT.Traverse) {
									if (e.detail == SWT.TRAVERSE_RETURN) {
										game.webProfile_.setTitle(title.getText());
									}
									if (e.detail == SWT.TRAVERSE_RETURN || e.detail == SWT.TRAVERSE_ESCAPE) {
										title.dispose();
										e.doit = false;
									}
								}
								item.setText(column, game.webProfile_.getTitle());
							};
							title.addListener(SWT.FocusOut, textListener);
							title.addListener(SWT.Traverse, textListener);
							return;
						} else if (column == 3 || column == 4) {
							if ((column == 3 && game.getOptMain().isPresent() && (game.executables_.size() <= 1)) || (column == 4 && (game.executables_.size() <= 1)))
								return;

							final Combo combo = new Combo(table_, SWT.READ_ONLY);
							// alpha 53: with the folder below the game folder (a program of the same name can be in several), chosen by its place
							// in the list: before, only the name was kept, and a program in a folder below became one that was not there
							combo.setItems(game.executables_.stream().map(f -> relative(game.dir_, f)).toArray(String[]::new));
							combo.add("-", 0);
							int chosen = column == 3 ? game.executables_.indexOf(game.getOptMain().orElse(null)): game.executables_.indexOf(game.getOptSetup().orElse(null));
							combo.select(chosen + 1);
							editor.setEditor(combo, item, i);
							combo.setFocus();

							Listener comboListener = e -> {
								Optional<File> optFile = combo.getSelectionIndex() <= 0 ? Optional.empty(): Optional.of(game.executables_.get(combo.getSelectionIndex() - 1));
								if (e.type == SWT.Selection) {
									if (column == 3)
										game.setOptMain(optFile);
									else
										game.setOptSetup(optFile);
									combo.dispose();
								} else if (e.type == SWT.Traverse) {
									if (e.detail == SWT.TRAVERSE_RETURN) {
										if (column == 3)
											game.setOptMain(optFile);
										else
											game.setOptSetup(optFile);
									}
									if (e.detail == SWT.TRAVERSE_RETURN || e.detail == SWT.TRAVERSE_ESCAPE) {
										combo.dispose();
										e.doit = false;
									}
								}
								if (column == 3)
									item.setText(column,
										game.getOptMain().isPresent() ? relative(game.dir_, game.getMain()) + (game.executables_.size() > 1 ? ' ' + TRIANGLE_DOWN: StringUtils.EMPTY): TRIANGLE_DOWN);
								else
									item.setText(column, game.getOptSetup().isPresent() ? relative(game.dir_, game.getSetup()) + (game.executables_.size() > 1 ? ' ' + TRIANGLE_DOWN: StringUtils.EMPTY)
											: game.executables_.size() > 1 ? TRIANGLE_DOWN: StringUtils.EMPTY);
							};
							combo.addListener(SWT.Selection, comboListener);
							combo.addListener(SWT.Traverse, comboListener);
							return;
						}
					}
					if (!visible && rect.intersects(clientArea)) {
						visible = true;
					}
				}
				if (!visible)
					return;
				index++;
			}
		});

		// Implement a "fake" tooltip
		final Listener labelListener = event -> {
			Label label = (Label)event.widget;
			Shell labelShell = label.getShell();
			if (event.type == SWT.MouseDown) {
				Event e = new Event();
				e.item = (TableItem)label.getData("_TABLEITEM");
				// Assuming table is single select, set the selection as if the mouse down event went through to the table
				table_.setSelection(new TableItem[] {(TableItem)e.item});
				table_.notifyListeners(SWT.Selection, e);
				labelShell.dispose();
				table_.setFocus();
			} else if (event.type == SWT.MouseExit) {
				labelShell.dispose();
			}
		};

		Listener tableListener = new Listener() {
			Shell tip = null;
			Label label = null;

			@Override
			public void handleEvent(Event event) {
				switch (event.type) {
					case SWT.Dispose:
					case SWT.KeyDown:
					case SWT.MouseMove: {
						if (tip == null)
							break;
						tip.dispose();
						tip = null;
						label = null;
						break;
					}
					case SWT.MouseHover: {
						Point pt = new Point(event.x, event.y);
						TableItem item = table_.getItem(pt);
						if (item != null) {
							if (tip != null && !tip.isDisposed())
								tip.dispose();

							Rectangle rectColumnScore = item.getBounds(7);
							if (rectColumnScore.contains(pt)) {
								tip = new Shell(shell_, SWT.ON_TOP | SWT.NO_FOCUS | SWT.TOOL);
								tip.setBackground(display_.getSystemColor(SWT.COLOR_INFO_BACKGROUND));
								FillLayout layout = new FillLayout();
								layout.marginWidth = 2;
								tip.setLayout(layout);
								label = new Label(tip, SWT.NONE);
								label.setForeground(display_.getSystemColor(SWT.COLOR_INFO_FOREGROUND));
								label.setBackground(display_.getSystemColor(SWT.COLOR_INFO_BACKGROUND));
								label.setData("_TABLEITEM", item);
								label.setText((String)item.getData());
								label.addListener(SWT.MouseExit, labelListener);
								label.addListener(SWT.MouseDown, labelListener);
								Point size = tip.computeSize(SWT.DEFAULT, SWT.DEFAULT);
								Point p = table_.toDisplay(rectColumnScore.x, rectColumnScore.y);
								tip.setBounds(p.x - size.x - 5, p.y - 1, size.x, size.y);
								tip.setVisible(true);
							}
						}
						break;
					}
					default:
				}
			}
		};
		table_.addListener(SWT.Dispose, tableListener);
		table_.addListener(SWT.KeyDown, tableListener);
		table_.addListener(SWT.MouseMove, tableListener);
		table_.addListener(SWT.MouseHover, tableListener);
	}

	private void openSelectedFolder() {
		int i = table_.getSelectionIndex();
		if (i >= 0 && i < games_.size())
			org.dbgl.util.SystemUtils.openForBrowsing(games_.get(i).dir_.getPath(), shell_);
	}

	private boolean conditionsForStep2Ok() {
		Mess_.Builder mess = Mess_.on(shell_);
		if (Stream.of(table_.getItems()).noneMatch(TableItem::getChecked))
			mess.key("dialog.importdir.required.onegametoimport").bind(table_);

		// alpha 53: each message once, with the games without a start program named (before: the same line once per game)
		List<String> withoutMain = new ArrayList<>();
		boolean withoutTitle = false;
		for (int i = 0; i < games_.size(); i++) {
			if (table_.getItem(i).getChecked()) {
				GameDirEntry game = games_.get(i);
				if (!game.getOptMain().isPresent() || StringUtils.isBlank(game.getMain().getName()))
					withoutMain.add(StringUtils.defaultIfBlank(game.webProfile_.getTitle(), game.dir_.getName()));
				withoutTitle |= StringUtils.isBlank(game.webProfile_.getTitle());
			}
		}
		if (!withoutMain.isEmpty())
			mess.key("dialog.importdir.required.mainfor", new Object[] {withoutMain.size(), String.join(", ", withoutMain)}).bind(table_);
		if (withoutTitle)
			mess.key("dialog.importdir.required.title").bind(table_);

		return mess.valid();
	}

	private void doReloadTemplate(Template template) {
		try {
			StringBuilder warningsLog = new StringBuilder();

			warningsLog.append(template.resetAndLoadConfiguration());
			warningsLog.append(profile_.reloadTemplate(profile_.getDosboxVersion(), template));

			updateControlsByProfile();

			if (StringUtils.isNotEmpty(warningsLog))
				Mess_.on(getParent()).txt(warningsLog.toString()).warning();
		} catch (IOException e) {
			Mess_.on(getParent()).exception(e).warning();
		}
	}

	/** TEST a55-5: DOSBox Staging 0.82 and newer have "cpu_cycles" instead of "cycles" (the import window did not open) */
	private String cyclesItem_ = "cycles";

	private void updateControlsByProfile() {
		Configuration combinedConf = profile_.getCombinedConfiguration();
		cyclesItem_ = !combinedConf.hasValue("cpu", "cycles") && combinedConf.hasValue("cpu", "cpu_cycles") ? "cpu_cycles": "cycles";
		machine_.setText(StringUtils.defaultString(combinedConf.getValue("dosbox", "machine"))); // a value missing: empty, not an error
		core_.setText(StringUtils.defaultString(combinedConf.getValue("cpu", "core")));
		cycles_.setText(StringUtils.defaultString(combinedConf.getValue("cpu", cyclesItem_)));
	}

	private void updateProfileByControls() {
		if (StringUtils.isNotBlank(machine_.getText())) // TEST a55-5: an empty field (the DOSBox has no such setting) is not written
			profile_.setValue("dosbox", "machine", machine_.getText());
		if (StringUtils.isNotBlank(core_.getText()))
			profile_.setValue("cpu", "core", core_.getText());
		if (StringUtils.isNotBlank(cycles_.getText()))
			profile_.setValue("cpu", cyclesItem_, cycles_.getText());
	}
}