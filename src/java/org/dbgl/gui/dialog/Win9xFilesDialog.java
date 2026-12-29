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
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.gui.abstractdialog.SizeControlledButtonDialog;
import org.dbgl.gui.controls.DarkTheme;
import org.dbgl.gui.controls.ListText;
import org.dbgl.gui.controls.Mess_;
import org.dbgl.util.Win9xFiles;
import org.dbgl.util.Win9xStart;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.BusyIndicator;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.DirectoryDialog;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;
import org.eclipse.swt.widgets.Tree;
import org.eclipse.swt.widgets.TreeColumn;
import org.eclipse.swt.widgets.TreeItem;


/**
 * alpha 58: gets files of a Windows 95/98 game out of its hard disk file: the files the game created or changed in its
 * Windows (Win9xFiles), as a tree of their folders to tick, copied into a folder of the host. The folder is noted for the
 * game. Nothing is written to the hard disk file.
 */
public class Win9xFilesDialog extends SizeControlledButtonDialog<Boolean> {

	private static final String NOTE = "files";

	private final String title_;
	private final File game_;
	private final List<Win9xFiles.Entry> files_;
	private Tree tree_;
	private Button windows_;
	private Text target_;

	private org.dbgl.model.aggregate.Profile profile_;
	private Button keep_;

	/** @param profile of the game, for its savegame backup; null: no such offer */
	public Win9xFilesDialog(Shell parent, org.dbgl.model.aggregate.Profile profile, File game, List<Win9xFiles.Entry> files) {
		this(parent, profile.getTitle(), game, files);
		profile_ = profile;
	}

	public Win9xFilesDialog(Shell parent, String profileTitle, File game, List<Win9xFiles.Entry> files) {
		super(parent, "win9xfilesdialog");
		title_ = profileTitle;
		game_ = game;
		files_ = files;
	}

	@Override
	protected String getDialogTitle() {
		return text_.get("dialog.win9xfiles.title") + " - " + title_;
	}

	private static String size(long bytes) {
		return bytes < 1024 ? bytes + " B": String.format("%,d KB", (bytes + 1023) / 1024);
	}

	private void fill() {
		tree_.setRedraw(false);
		tree_.removeAll();
		DateTimeFormatter when = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT);
		java.util.Set<String> picked = (profile_ != null) ? Win9xFiles.picked(game_): java.util.Set.of();
		Map<String, TreeItem> folders = new java.util.LinkedHashMap<>(); // in this order: a folder before the folders in it
		for (Win9xFiles.Entry e: files_) {
			if (e.inWindows() && !windows_.getSelection())
				continue;
			TreeItem parent = null;
			String path = "";
			for (String part: StringUtils.split(e.folder(), '\\')) {
				path = path.isEmpty() ? part: path + '\\' + part;
				TreeItem folder = folders.get(path.toLowerCase());
				if (folder == null) {
					folder = (parent == null) ? new TreeItem(tree_, SWT.NONE): new TreeItem(parent, SWT.NONE);
					folder.setText(0, part);
					folders.put(path.toLowerCase(), folder);
				}
				parent = folder;
			}
			TreeItem item = (parent == null) ? new TreeItem(tree_, SWT.NONE): new TreeItem(parent, SWT.NONE);
			item.setText(new String[] {e.name(), size(e.size()), e.time() == null ? "": when.format(e.time()), ""});
			item.setData(e);
			item.setChecked(picked.contains(e.path().toLowerCase())); // those backed up before each start already
		}
		for (TreeItem folder: folders.values())
			folder.setExpanded(true);
		for (TreeColumn c: tree_.getColumns())
			c.pack();
		tree_.getColumn(0).setWidth(Math.max(260, tree_.getColumn(0).getWidth() + 16));
		states(tree_.getItems());
		tree_.getColumn(3).pack();
		tree_.setRedraw(true);
	}

	/**
	 * Each file against the target folder: "new" if it is not there, "changed" if the one there is of another size or time,
	 * nothing if it is there as it is in the game. Without a target folder nothing.
	 */
	private void states(TreeItem[] items) {
		String dir = (target_ == null) ? "": target_.getText().trim();
		for (TreeItem item: items) {
			if (item.getData() instanceof Win9xFiles.Entry e)
				item.setText(3, dir.isEmpty() ? "": switch (Win9xFiles.state(new File(dir), e)) {
					case 0 -> text_.get("dialog.win9xfiles.added");
					case 1 -> text_.get("dialog.win9xfiles.changed");
					default -> "";
				});
			states(item.getItems());
		}
	}

	private static void check(TreeItem item, boolean checked) {
		item.setChecked(checked);
		item.setGrayed(false);
		for (TreeItem child: item.getItems())
			check(child, checked);
	}

	private static void collect(TreeItem[] items, List<Win9xFiles.Entry> result) {
		for (TreeItem item: items) {
			if (item.getChecked() && (item.getData() instanceof Win9xFiles.Entry e))
				result.add(e);
			collect(item.getItems(), result);
		}
	}

	@Override
	protected String helpTopic() {
		return "win9xguide";
	}

	@Override
	protected void onShellCreated() {
		contents_.setLayout(new GridLayout(1, false));
		org.eclipse.swt.custom.StyledText info = ListText.create(contents_, text_.get("dialog.win9xfiles.info") + "\n- " + text_.get("dialog.win9xfiles.state"));
		GridData infoData = new GridData(SWT.FILL, SWT.BEGINNING, true, false);
		infoData.widthHint = 640;
		info.setLayoutData(infoData);

		tree_ = new Tree(contents_, SWT.BORDER | SWT.CHECK | SWT.FULL_SELECTION | SWT.V_SCROLL | SWT.H_SCROLL);
		tree_.setHeaderVisible(true);
		GridData treeData = new GridData(SWT.FILL, SWT.FILL, true, true);
		treeData.heightHint = 280;
		tree_.setLayoutData(treeData);
		for (String key: new String[] {"file", "size", "date", null}) {
			TreeColumn c = new TreeColumn(tree_, "size".equals(key) ? SWT.RIGHT: SWT.LEFT);
			c.setText(key == null ? "": text_.get("dialog.win9xfiles." + key));
		}
		tree_.addListener(SWT.Selection, e -> {
			if ((e.detail == SWT.CHECK) && (e.item instanceof TreeItem item))
				check(item, item.getChecked());
		});

		windows_ = new Button(contents_, SWT.CHECK);
		windows_.setText(text_.get("dialog.win9xfiles.windows"));
		windows_.addListener(SWT.Selection, e -> fill());

		Composite row = new Composite(contents_, SWT.NONE);
		GridLayout rowLayout = new GridLayout(3, false);
		rowLayout.marginWidth = 0;
		rowLayout.marginHeight = 0;
		row.setLayout(rowLayout);
		row.setLayoutData(new GridData(SWT.FILL, SWT.BEGINNING, true, false));
		new Label(row, SWT.NONE).setText(text_.get("dialog.win9xfiles.target"));
		target_ = new Text(row, SWT.BORDER);
		target_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		target_.setText(StringUtils.defaultString(Win9xStart.note(game_, NOTE)));
		Button browse = new Button(row, SWT.PUSH);
		browse.setText("...");
		browse.addListener(SWT.Selection, e -> {
			DirectoryDialog d = new DirectoryDialog(shell_);
			d.setFilterPath(target_.getText().trim());
			String dir = d.open();
			if (dir != null)
				target_.setText(dir);
		});
		if (profile_ != null) {
			// the ticked files as the savegames of the profile: copied out and backed up before each start from now on
			keep_ = new Button(contents_, SWT.CHECK);
			keep_.setText(text_.get("dialog.win9xfiles.keep"));
			keep_.setSelection(Win9xFiles.mirror(game_) != null);
		}
		fill();
		target_.addModifyListener(e -> {
			states(tree_.getItems());
			org.dbgl.gui.controls.ColumnWidths.pack(tree_, 3);
		});

		createOkCancelButtons(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				List<Win9xFiles.Entry> chosen = new ArrayList<>();
				collect(tree_.getItems(), chosen);
				String dir = target_.getText().trim();
				boolean keep = (keep_ != null) && keep_.getSelection();
				// ticked, with files: these from now on; not ticked where it was: none any more; ticked without files: as it was
				if ((keep_ != null) && ((keep && !chosen.isEmpty()) || (!keep && (Win9xFiles.mirror(game_) != null))))
					try {
						Win9xFiles.pick(game_, keep ? chosen: List.of());
						if (keep && !chosen.isEmpty()) {
							org.dbgl.util.SavegameBackup.Config c = org.dbgl.util.SavegameBackup.load(profile_);
							org.dbgl.util.SavegameBackup.save(profile_, new org.dbgl.util.SavegameBackup.Config(true, "**", c.keep()));
						}
					} catch (IOException e) {
						Mess_.on(shell_).exception(e).warning();
						return;
					}
				if (keep && !chosen.isEmpty() && dir.isEmpty()) { // only the backup was wanted: done
					result_ = Boolean.TRUE;
					shell_.close();
					return;
				}
				if (chosen.isEmpty() || dir.isEmpty()) {
					Mess_.on(shell_).key("dialog.win9xfiles.notarget").display();
					return;
				}
				File to = new File(dir);
				long there = chosen.stream().filter(e -> Win9xFiles.target(to, e.path()).exists()).count();
				if ((there > 0) && !Mess_.on(shell_).key("dialog.win9xfiles.overwrite", new Object[] {there}).confirm())
					return;
				int[] done = {0};
				IOException[] failed = {null};
				BusyIndicator.showWhile(shell_.getDisplay(), () -> {
					try {
						done[0] = Win9xFiles.copy(game_, chosen, to);
						Win9xStart.setNote(game_, NOTE, to.getPath());
					} catch (IOException e) {
						failed[0] = e;
					}
				});
				if (failed[0] instanceof Win9xFiles.PartlyCopied partly) { // alpha 59: the window stays, with the files as they are there now
					Mess_.on(shell_).key("dialog.win9xfiles.partly", new Object[] {partly.copied(), to.getPath(), "- " + String.join("\n- ", partly.failed().stream().limit(15).toList())}).warning();
					states(tree_.getItems());
					return;
				}
				if (failed[0] != null) {
					Mess_.on(shell_).exception(failed[0]).warning();
					return;
				}
				Mess_.on(shell_).key("dialog.win9xfiles.done", new Object[] {done[0], to.getPath()}).display();
				result_ = Boolean.TRUE;
				shell_.close();
			}
		});
		DarkTheme.apply(shell_);
	}
}
