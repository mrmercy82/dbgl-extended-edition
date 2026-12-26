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
 * Alpha 59: the profiles that belong to one Windows 95/98: its own, those of the games on it, and the hard disk files there no
 * profile uses. The result: the ID of a profile to be shown in the list, null for none.
 */
public class Win9xLinkedDialog extends SizeControlledButtonDialog<Integer> {

	private final File base_;
	private final List<Linked> linked_;
	private final int current_;
	private Table table_;
	private Button show_;

	public Win9xLinkedDialog(Shell parent, File base, List<Linked> linked, int current) {
		super(parent, "win9xlinkeddialog");
		base_ = base;
		linked_ = linked;
		current_ = current;
	}

	@Override
	protected String getDialogTitle() {
		return text_.get("dialog.win9xlinked.title");
	}

	@Override
	protected void onShellCreated() {
		contents_.setLayout(new GridLayout(1, false));
		Label info = new Label(contents_, SWT.WRAP);
		info.setText(text_.get("dialog.win9xlinked.info") + "\n\n" + base_.getParent());
		GridData infoData = new GridData(SWT.FILL, SWT.BEGINNING, true, false);
		infoData.widthHint = 640;
		info.setLayoutData(infoData);

		table_ = new Table(contents_, SWT.BORDER | SWT.FULL_SELECTION);
		table_.setHeaderVisible(true);
		table_.setLinesVisible(true);
		GridData tableData = new GridData(SWT.FILL, SWT.FILL, true, true);
		tableData.heightHint = 260;
		table_.setLayoutData(tableData);
		String[] heads = {"ID", text_.get("dialog.complete.column.title"), text_.get("dialog.win9xlinked.kind"), text_.get("dialog.win9xlinked.file")};
		int[] widths = {50, 260, 170, 200};
		for (int i = 0; i < heads.length; i++) {
			TableColumn c = new TableColumn(table_, SWT.NONE);
			c.setText(heads[i]);
			c.setWidth(widths[i]);
		}
		for (Linked l: linked_) {
			String kind = l.windows() ? "Windows 95/98": text_.get(l.profile() == null ? "dialog.win9xlinked.noprofile": "dialog.win9xlinked.game");
			if ((l.profile() != null) && l.profile().isDisabled())
				kind += " (" + text_.get("dialog.win9xlinked.disabled") + ")";
			new TableItem(table_, SWT.NONE).setText(l.profile() == null ? new String[] {"", "-", kind, l.file().getName()}
					: new String[] {String.valueOf(l.profile().getId()), l.profile().getTitle(), kind, l.file().getName()});
			if ((l.profile() != null) && (l.profile().getId() == current_))
				table_.setSelection(table_.getItemCount() - 1);
		}
		table_.addListener(SWT.Selection, e -> enableButton());
		table_.addListener(SWT.DefaultSelection, e -> show());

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
