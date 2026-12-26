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

import java.sql.SQLException;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.dbgl.gui.abstractdialog.SizeControlledButtonDialog;
import org.dbgl.gui.controls.Mess_;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.repository.ProfileRepository;
import org.dbgl.model.repository.ProfileRepository.Disabled;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.TableEditor;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.Text;


/**
 * Alpha 59: the disabled profiles: ID, title, since when, whether they count in the statistics, and a remark to write to each.
 * Each change is saved at once. The result: the IDs of the profiles enabled again.
 */
public class DisabledProfilesDialog extends SizeControlledButtonDialog<Set<Integer>> {

	private static final int ID = 0, TITLE = 1, SINCE = 2, STATISTICS = 3, REMARK = 4;

	private static final class Row {
		private final Profile profile;
		private Disabled info;

		private Row(Profile profile, Disabled info) {
			this.profile = profile;
			this.info = info;
		}
	}

	private final List<DosboxVersion> versions_;
	private final Set<Integer> chosen_;
	private final List<Row> rows_ = new ArrayList<>();
	private final Set<Integer> enabled_ = new HashSet<>();
	private Table table_;
	private TableEditor editor_;
	private Label info_;
	private Button enable_, statistics_, remark_;
	private int sortColumn_ = TITLE;

	public DisabledProfilesDialog(Shell parent, List<DosboxVersion> versions, Set<Integer> chosen) {
		super(parent, "disabledprofilesdialog");
		versions_ = versions;
		chosen_ = chosen;
	}

	@Override
	protected org.eclipse.swt.graphics.Point firstSize() {
		return new org.eclipse.swt.graphics.Point(900, 600);
	}

	@Override
	protected String getDialogTitle() {
		return text_.get("dialog.disabledprofiles.title");
	}

	@Override
	protected boolean prepare() {
		try {
			ProfileRepository repo = new ProfileRepository();
			Map<Integer, Disabled> disabled = repo.listDisabled();
			for (Profile p: repo.list("", null, versions_))
				if (disabled.containsKey(p.getId()))
					rows_.add(new Row(p, disabled.get(p.getId())));
			return true;
		} catch (SQLException e) {
			Mess_.on(getParent()).exception(e).warning();
			return false;
		}
	}

	@Override
	protected void onShellCreated() {
		result_ = enabled_; // also if the window is closed with the X: everything is saved already
		contents_.setLayout(new GridLayout(1, false));
		info_ = new Label(contents_, SWT.WRAP);
		GridData infoData = new GridData(SWT.FILL, SWT.BEGINNING, true, false);
		infoData.widthHint = 760;
		info_.setLayoutData(infoData);

		table_ = new Table(contents_, SWT.BORDER | SWT.FULL_SELECTION | SWT.MULTI);
		table_.setHeaderVisible(true);
		table_.setLinesVisible(true);
		GridData tableData = new GridData(SWT.FILL, SWT.FILL, true, true);
		tableData.heightHint = 300;
		table_.setLayoutData(tableData);
		String[] heads = {"ID", text_.get("dialog.complete.column.title"), text_.get("dialog.disabledprofiles.column.since"), text_.get("dialog.disabledprofiles.column.statistics"),
				text_.get("dialog.disabledprofiles.column.remark")};
		int[] widths = {50, 260, 130, 110, 280};
		for (int i = 0; i < heads.length; i++) {
			TableColumn c = new TableColumn(table_, i == STATISTICS ? SWT.CENTER: SWT.NONE);
			c.setText(heads[i]);
			c.setWidth(widths[i]);
			int column = i;
			c.addListener(SWT.Selection, e -> { // a click on a column sorts by it, a second one the other way
				endEdit(true);
				if (table_.getSortColumn() == c) {
					table_.setSortDirection(table_.getSortDirection() == SWT.UP ? SWT.DOWN: SWT.UP);
				} else {
					table_.setSortColumn(c);
					table_.setSortDirection(SWT.UP);
				}
				sortColumn_ = column;
				fill(selected());
			});
			if (i == sortColumn_) {
				table_.setSortColumn(c);
				table_.setSortDirection(SWT.UP);
			}
		}
		editor_ = new TableEditor(table_);
		editor_.horizontalAlignment = SWT.LEFT;
		editor_.grabHorizontal = true;
		table_.addListener(SWT.Selection, e -> enableButtons());
		table_.addListener(SWT.MouseDown, e -> {
			TableItem item = table_.getItem(new Point(e.x, e.y));
			if ((item == null) || (e.button != 1) || ((e.stateMask & (SWT.MOD1 | SWT.MOD2)) != 0))
				return;
			int index = table_.indexOf(item);
			if (item.getBounds(STATISTICS).contains(e.x, e.y))
				toggleStatistics(List.of(rows_.get(index)));
			else if (item.getBounds(REMARK).contains(e.x, e.y))
				getDisplayLater(() -> editRemark(index)); // once the click is done with: it would take the focus away again
		});

		Composite row = new Composite(contents_, SWT.NONE);
		org.eclipse.swt.layout.RowLayout layout = new org.eclipse.swt.layout.RowLayout(SWT.HORIZONTAL);
		layout.marginLeft = layout.marginRight = layout.marginTop = layout.marginBottom = 0;
		layout.spacing = 6;
		layout.wrap = true;
		row.setLayout(layout);
		row.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		enable_ = button(row, "dialog.main.profile.enable", this::enableProfiles);
		org.eclipse.swt.graphics.Image check = org.dbgl.service.ImageService.getResourceImage(shell_.getDisplay(), org.dbgl.service.ImageService.IMG_ENABLE);
		enable_.setImage(check);
		enable_.addListener(SWT.Dispose, e -> check.dispose());
		statistics_ = button(row, "dialog.disabledprofiles.statistics", () -> toggleStatistics(selected()));
		remark_ = button(row, "dialog.disabledprofiles.remark", () -> editRemark(table_.getSelectionIndex()));

		createOkButton(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				endEdit(true);
				shell_.close();
			}
		});
		okButton_.setText(text_.get("dialog.statuswindow.close"));
		shell_.addListener(SWT.Close, e -> endEdit(true));
		fill(rows_.stream().filter(r -> chosen_.contains(r.profile.getId())).toList());
	}

	private void getDisplayLater(Runnable what) {
		shell_.getDisplay().asyncExec(() -> {
			if (!shell_.isDisposed())
				what.run();
		});
	}

	private Button button(Composite row, String key, Runnable action) {
		Button b = new Button(row, SWT.PUSH);
		b.setText(text_.get(key));
		b.addListener(SWT.Selection, e -> {
			endEdit(true);
			action.run();
		});
		return b;
	}

	private List<Row> selected() {
		return java.util.stream.IntStream.of(table_.getSelectionIndices()).mapToObj(rows_::get).toList();
	}

	private void enableButtons() {
		int n = table_.getSelectionCount();
		enable_.setEnabled(n > 0);
		statistics_.setEnabled(n > 0);
		remark_.setEnabled(n == 1);
	}

	private void fill(List<Row> selected) {
		Comparator<Row> by = switch (sortColumn_) {
			case ID -> Comparator.comparingInt(r -> r.profile.getId());
			case SINCE -> Comparator.comparing(r -> r.info.since() == null ? new Date(0): r.info.since(), Comparator.comparingLong(Date::getTime));
			case STATISTICS -> Comparator.comparing(r -> r.info.noStatistics());
			case REMARK -> Comparator.comparing(r -> r.info.remark(), String.CASE_INSENSITIVE_ORDER);
			default -> Comparator.comparing(r -> r.profile.getTitle(), String.CASE_INSENSITIVE_ORDER);
		};
		rows_.sort(table_.getSortDirection() == SWT.DOWN ? by.reversed(): by);
		table_.removeAll();
		for (Row r: rows_)
			show(new TableItem(table_, SWT.NONE), r);
		table_.setSelection(java.util.stream.IntStream.range(0, rows_.size()).filter(i -> selected.contains(rows_.get(i))).toArray());
		info_.setText(text_.get(rows_.isEmpty() ? "dialog.disabledprofiles.none": "dialog.disabledprofiles.info"));
		contents_.layout(true);
		enableButtons();
	}

	private void show(TableItem item, Row r) {
		item.setText(new String[] {String.valueOf(r.profile.getId()), r.profile.getTitle(), r.info.since() == null ? "-": text_.toString(r.info.since(), DateFormat.SHORT),
				r.info.noStatistics() ? "": "\u2713", r.info.remark()});
	}

	/** for several: all are left out, unless all are already */
	private void toggleStatistics(List<Row> rows) {
		boolean leaveOut = rows.stream().anyMatch(r -> !r.info.noStatistics());
		for (Row r: rows)
			save(r, new Disabled(r.info.profileId(), r.info.since(), r.info.remark(), leaveOut));
	}

	private void save(Row r, Disabled info) {
		try {
			new ProfileRepository().updateDisabled(info);
			r.info = info;
			show(table_.getItem(rows_.indexOf(r)), r);
		} catch (SQLException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	private void editRemark(int index) {
		endEdit(true);
		if ((index < 0) || (index >= rows_.size()))
			return;
		Row r = rows_.get(index);
		Text text = new Text(table_, SWT.NONE);
		text.setTextLimit(1024);
		text.setText(r.info.remark());
		text.setData(r);
		org.dbgl.gui.controls.DarkTheme.apply(text);
		text.selectAll();
		text.addListener(SWT.FocusOut, e -> endEdit(true));
		text.addListener(SWT.Traverse, e -> {
			if ((e.detail == SWT.TRAVERSE_RETURN) || (e.detail == SWT.TRAVERSE_ESCAPE)) {
				e.doit = false; // neither closes the window
				endEdit(e.detail == SWT.TRAVERSE_RETURN);
				table_.setFocus();
			}
		});
		table_.showColumn(table_.getColumn(REMARK));
		editor_.setEditor(text, table_.getItem(index), REMARK);
		text.setFocus();
	}

	/** the remark being written is saved (or, with Esc, given up) */
	private void endEdit(boolean save) {
		if (!(editor_.getEditor() instanceof Text text) || text.isDisposed())
			return;
		editor_.setEditor(null);
		Row r = (Row)text.getData();
		String remark = text.getText().strip();
		text.dispose();
		if (save && !remark.equals(r.info.remark()))
			save(r, new Disabled(r.info.profileId(), r.info.since(), remark, r.info.noStatistics()));
	}

	private void enableProfiles() {
		List<Row> rows = selected();
		if (rows.isEmpty())
			return;
		if (rows.stream().anyMatch(r -> !r.info.remark().isEmpty()) && !Mess_.on(shell_).key("dialog.disabledprofiles.confirm").confirm())
			return;
		try {
			new ProfileRepository().setDisabled(rows.stream().map(r -> r.profile).toList(), false);
		} catch (SQLException e) {
			Mess_.on(shell_).exception(e).warning();
			return;
		}
		rows.forEach(r -> enabled_.add(r.profile.getId()));
		rows_.removeAll(rows);
		fill(List.of());
	}
}
