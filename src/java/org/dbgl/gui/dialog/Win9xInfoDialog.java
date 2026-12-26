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

import java.util.Locale;
import org.dbgl.gui.abstractdialog.SizeControlledButtonDialog;
import org.dbgl.util.DiskUsage;
import org.dbgl.util.Win9xEquipment;
import org.dbgl.util.Win9xEquipment.Hint;
import org.dbgl.util.Win9xEquipment.Report;
import org.dbgl.util.Win9xEquipment.What;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.TableItem;


/** Alpha 59: what a Windows 95/98 has (see {@link Win9xEquipment}), for a game next to the Windows it is built on, and what to note. */
public class Win9xInfoDialog extends SizeControlledButtonDialog<Object> {

	private final String title_;
	private final Report own_, below_;

	public Win9xInfoDialog(Shell parent, String title, Report own, Report below) {
		super(parent, "win9xinfodialog");
		title_ = title;
		own_ = own;
		below_ = below;
	}

	@Override
	protected org.eclipse.swt.graphics.Point firstSize() {
		return new org.eclipse.swt.graphics.Point(below_ == null ? 780: 960, 640);
	}

	@Override
	protected String getDialogTitle() {
		return text_.get("dialog.win9xinfo.title") + " - " + title_;
	}

	@Override
	protected void onShellCreated() {
		contents_.setLayout(new GridLayout(1, false));
		Table table = new Table(contents_, SWT.BORDER | SWT.FULL_SELECTION);
		table.setHeaderVisible(true);
		table.setLinesVisible(true);
		GridData tableData = new GridData(SWT.FILL, SWT.FILL, true, true);
		tableData.heightHint = 330;
		tableData.widthHint = below_ == null ? 720: 900;
		table.setLayoutData(tableData);
		String[] heads = below_ == null ? new String[] {"", text_.get("dialog.win9xinfo.own")}: new String[] {"", text_.get("dialog.win9xinfo.own"), text_.get("dialog.win9xinfo.shared")};
		int[] widths = {190, below_ == null ? 520: 380, 320};
		for (int i = 0; i < heads.length; i++) {
			TableColumn c = new TableColumn(table, SWT.NONE);
			c.setText(heads[i]);
			c.setWidth(widths[i]);
		}
		for (What w: What.values()) {
			String own = show(w, own_), below = below_ == null ? "": show(w, below_);
			TableItem item = new TableItem(table, SWT.NONE);
			item.setText(new String[] {name(w), own, own.equals(below) ? "=": below});
		}

		StringBuilder notes = new StringBuilder();
		for (Hint h: own_.hints())
			notes.append("\n- ").append(text_.get("dialog.win9xinfo.hint." + h.name().toLowerCase(Locale.ROOT)));
		org.eclipse.swt.custom.StyledText hints = org.dbgl.gui.controls.ListText.create(contents_,
			(notes.isEmpty() ? text_.get("dialog.win9xinfo.nohints"): text_.get("dialog.win9xinfo.hints") + notes) + "\n\n" + text_.get("dialog.win9xinfo.note"));
		GridData hintsData = new GridData(SWT.FILL, SWT.BEGINNING, true, false);
		hintsData.widthHint = 700;
		hints.setLayoutData(hintsData);
		new Label(contents_, SWT.NONE);

		createOkButton(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				shell_.close();
			}
		});
		okButton_.setText(text_.get("dialog.statuswindow.close"));
	}

	private String name(What w) {
		return switch (w) {
			case VERSION -> "Windows";
			case EXPLORER -> "Internet Explorer";
			case VOODOO -> "3dfx Voodoo";
			case GLIDE -> "Glide";
			case OPENGL -> "OpenGL";
			case DIRECTX -> "DirectX";
			case SCRIPTINGHOST -> "Windows Scripting Host";
			case DBGLSET -> "DBGLSET";
			default -> text_.get("dialog.win9xinfo." + w.name().toLowerCase(Locale.ROOT));
		};
	}

	private String show(What w, Report r) {
		String v = r.values().get(w);
		if (w == What.FREE) {
			String[] parts = v.split("/");
			return DiskUsage.format(Long.parseLong(parts[0]), DiskUsage.uiLocale()) + " / " + DiskUsage.format(Long.parseLong(parts[1]), DiskUsage.uiLocale());
		}
		if (v.isEmpty())
			return "-";
		return v.equals(Win9xEquipment.YES) ? "\u2713": w == What.RESOLUTION && v.contains(", ") ? v + " bit": v;
	}
}
