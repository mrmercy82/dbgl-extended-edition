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
import org.dbgl.gui.abstractdialog.SizeControlledButtonDialog;
import org.dbgl.util.Win9xSetup.Fit;
import org.dbgl.util.Win9xSetup.Linked;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.TableItem;


/**
 * Alpha 59: the profiles that belong to one Windows 95/98 (or 3.x, see {@link #ofWindows3}): its own, those of the games on it, and the hard disk files there no
 * profile uses. The result: the ID of a profile to be shown in the list, null for none.
 */
public class Win9xLinkedDialog extends SizeControlledButtonDialog<Integer> {

	private final File base_;
	private final List<Linked> linked_;
	private final int current_;
	private Table table_;
	private Button show_;

	private final boolean win3_; // the Windows is a 3.x: base_ is its folder, the files are folders

	public Win9xLinkedDialog(Shell parent, File base, List<Linked> linked, int current) {
		this(parent, base, linked, current, false);
	}

	/** the same for a Windows 3.x: its folder, and the profiles with the folders they write to */
	public static Win9xLinkedDialog ofWindows3(Shell parent, File windows, List<Linked> linked, int current) {
		return new Win9xLinkedDialog(parent, windows, linked, current, true);
	}

	private Win9xLinkedDialog(Shell parent, File base, List<Linked> linked, int current, boolean win3) {
		super(parent, win3 ? "win3linkeddialog": "win9xlinkeddialog");
		win3_ = win3;
		base_ = base;
		linked_ = linked;
		current_ = current;
	}

	@Override
	protected org.eclipse.swt.graphics.Point firstSize() {
		return new org.eclipse.swt.graphics.Point(1130, 600);
	}

	@Override
	protected String getDialogTitle() {
		return text_.get("dialog.win9xlinked.title");
	}

	@Override
	protected void onShellCreated() {
		contents_.setLayout(new GridLayout(1, false));
		Label info = new Label(contents_, SWT.WRAP);
		// the folder, and below it which Windows that is: as noted when it was set up, else as its profile says
		String[] noted = win3_ ? new String[] {"", ""}: org.dbgl.util.Win9xSetup.info(base_);
		String name = noted[0], language = noted[1];
		for (Linked l: linked_)
			if (l.windows() && name.isEmpty()) {
				name = l.profile().getTitle();
				language = l.profile().getLanguagesText();
			}
		String windows = String.join(", ", java.util.stream.Stream.of(name, Win9xGameDialog.language(language)).filter(s -> (s != null) && !s.isBlank()).toList());
		info.setText((text_.get(win3_ ? "dialog.win3linked.info": "dialog.win9xlinked.info") + "\n\n" + (win3_ ? base_.getPath(): base_.getParent()) + (windows.isEmpty() ? "": "\n" + windows)).replace("&", "&&"));
		GridData infoData = new GridData(SWT.FILL, SWT.BEGINNING, true, false);
		infoData.widthHint = 640;
		info.setLayoutData(infoData);

		table_ = new Table(contents_, SWT.BORDER | SWT.FULL_SELECTION);
		table_.setHeaderVisible(true);
		table_.setLinesVisible(true);
		GridData tableData = new GridData(SWT.FILL, SWT.FILL, true, true);
		tableData.heightHint = 260;
		tableData.widthHint = 1080;
		table_.setLayoutData(tableData);
		String[] heads = {"ID", text_.get("dialog.complete.column.title"), text_.get("dialog.win9xlinked.kind"), text_.get(win3_ ? "dialog.win3linked.writes": "dialog.win9xlinked.usable"), text_.get("dialog.win9xlinked.size"),
				text_.get(win3_ ? "dialog.win3linked.folder": "dialog.win9xlinked.file")};
		int[] widths = {50, 230, 150, 170, 90, 360};
		for (int i = 0; i < heads.length; i++) {
			TableColumn c = new TableColumn(table_, i == 4 ? SWT.RIGHT: SWT.NONE);
			c.setText(heads[i]);
			c.setWidth(widths[i]);
		}
		java.util.Map<File, Long> sizes = new java.util.HashMap<>(); // a copied profile uses the same file: counted once
		boolean broken = false, unsure = false, games = linked_.stream().anyMatch(l -> !l.windows());
		for (Linked l: linked_) {
			long bytes = sizes.computeIfAbsent(l.file(), f -> win3_ ? org.dbgl.util.DiskUsage.folderSize(f, () -> false): org.dbgl.util.Win9xSetup.bytesOf(f));
			String size = org.dbgl.util.DiskUsage.format(bytes, org.dbgl.util.DiskUsage.uiLocale());
			String kind = l.windows() ? win3_ ? "Windows 3.x": "Windows 95/98": text_.get(l.profile() == null ? "dialog.win9xlinked.noprofile": "dialog.win9xlinked.game");
			if ((l.profile() != null) && l.profile().isDisabled())
				kind += " (" + text_.get("dialog.win9xlinked.disabled") + ")";
			Fit fit = l.windows() || win3_ ? null: org.dbgl.util.Win9xSetup.fits(base_, l.file());
			// of the Windows itself: whether it is open for changes, as its games would no longer fit then
			String usable = win3_ ? l.windows() ? "": text_.get(l.file().equals(org.dbgl.util.Win9xSetup.canonical(base_)) ? "dialog.win3linked.writes.windows": "dialog.win3linked.writes.own")
					: fit != null ? text_.get("dialog.win9xlinked.usable." + fit.name().toLowerCase(java.util.Locale.ROOT))
					: games && !org.dbgl.util.Win9xSetup.isFrozen(base_) ? text_.get("dialog.win9xlinked.unlocked"): "";
			TableItem item = new TableItem(table_, SWT.NONE);
			item.setText(l.profile() == null ? new String[] {"", "-", kind, usable, size, l.file().getPath()}
					: new String[] {String.valueOf(l.profile().getId()), l.profile().getTitle(), kind, usable, size, l.file().getPath()});
			if (fit == Fit.NO) {
				item.setForeground(3, new org.eclipse.swt.graphics.Color(226, 58, 52));
				broken = true;
			}
			unsure |= fit == Fit.UNSURE;
			if ((l.profile() != null) && (l.profile().getId() == current_))
				table_.setSelection(table_.getItemCount() - 1);
		}
		table_.addListener(SWT.Selection, e -> enableButton());
		table_.addListener(SWT.DefaultSelection, e -> show());

		Label total = new Label(contents_, SWT.WRAP);
		total.setText(text_.get(win3_ ? "dialog.win3linked.total": "dialog.win9xlinked.total", new Object[] {org.dbgl.util.DiskUsage.format(sizes.values().stream().mapToLong(Long::longValue).sum(), org.dbgl.util.DiskUsage.uiLocale())}));
		total.setLayoutData(new GridData(SWT.FILL, SWT.BEGINNING, true, false));

		if (broken || unsure) {
			String reset = text_.get("dialog.main.profile.win9xreset").replaceFirst("^Windows 95/98\\s*[:\uFF1A]\\s*", "").replaceFirst("\\.\\.\\.$", "");
			reset = reset.isEmpty() ? reset: reset.substring(0, 1).toUpperCase() + reset.substring(1); // as in the menu
			Label why = new Label(contents_, SWT.WRAP);
			why.setText(((broken ? text_.get("dialog.win9xlinked.broken", new Object[] {reset}): "") + (broken && unsure ? "\n": "") + (unsure ? text_.get("dialog.win9xlinked.unsure"): "")).replace("&", "&&"));
			GridData whyData = new GridData(SWT.FILL, SWT.BEGINNING, true, false);
			whyData.widthHint = 640;
			why.setLayoutData(whyData);
		}

		show_ = new Button(contents_, SWT.PUSH);
		show_.setText(text_.get("dialog.win9xlinked.show"));
		show_.addListener(SWT.Selection, e -> show());
		enableButton();

		createOkButton(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				shell_.close();
			}
		});
		okButton_.setText(text_.get("dialog.statuswindow.close"));
	}

	private Linked selected() {
		return table_.getSelectionIndex() < 0 ? null: linked_.get(table_.getSelectionIndex());
	}

	private void enableButton() {
		show_.setEnabled((selected() != null) && (selected().profile() != null));
	}

	private void show() {
		if ((selected() == null) || (selected().profile() == null))
			return;
		result_ = selected().profile().getId();
		shell_.close();
	}
}
