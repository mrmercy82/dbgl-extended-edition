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
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.gui.abstractdialog.SizeControlledButtonDialog;
import org.dbgl.gui.controls.DarkTheme;
import org.dbgl.gui.controls.ListText;
import org.dbgl.gui.controls.Mess_;
import org.dbgl.util.Win9x;
import org.dbgl.util.Win9xStart;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;


/**
 * alpha 58: which program DBGL starts in the Windows of a Windows 95/98 game when its profile is started. The choices are
 * the shortcuts the game added to the start menu and the desktop of its Windows (read from its hard disk file), or none:
 * Windows then comes up to its desktop. The choice is noted next to the hard disk file; at each start DBGL writes it onto
 * the floppy disk of the game (Win9xStart).
 */
public class Win9xStartDialog extends SizeControlledButtonDialog<Boolean> {

	private final String title_;
	private final File game_;
	private final Win9xStart.Inside inside_;
	private final List<String> links_ = new ArrayList<>(); // "" for none
	private org.eclipse.swt.widgets.List list_;

	public Win9xStartDialog(Shell parent, String profileTitle, File game, Win9xStart.Inside inside) {
		super(parent, "win9xstartdialog");
		title_ = profileTitle;
		game_ = game;
		inside_ = inside;
	}

	@Override
	protected String getDialogTitle() {
		return text_.get("dialog.win9xstart.title") + " - " + title_;
	}

	@Override
	protected void onShellCreated() {
		contents_.setLayout(new GridLayout(1, false));
		String setup = text_.get("dialog.main.runprofilesetup").replace("&", "");
		org.eclipse.swt.custom.StyledText info = ListText.create(contents_, text_.get("dialog.win9xstart.info", new Object[] {text_.get("dialog.win9xstart.shutdown"), setup}));
		GridData infoData = new GridData(SWT.FILL, SWT.BEGINNING, true, false);
		infoData.widthHint = 600;
		info.setLayoutData(infoData);

		list_ = new org.eclipse.swt.widgets.List(contents_, SWT.BORDER | SWT.SINGLE | SWT.V_SCROLL);
		GridData listData = new GridData(SWT.FILL, SWT.FILL, true, true);
		listData.heightHint = 200;
		list_.setLayoutData(listData);
		list_.add(text_.get("dialog.win9xstart.none"));
		links_.add(StringUtils.EMPTY);
		String chosen = StringUtils.defaultString(Win9xStart.autostart(game_));
		int select = 0;
		if (inside_ != null)
			for (Win9x.Shortcut s: inside_.shortcuts()) {
				String link = inside_.link(s);
				list_.add(s.name() + "   (" + (s.folder().isEmpty() ? s.target(): s.folder()) + ")");
				links_.add(link);
				if (link.equalsIgnoreCase(chosen))
					select = links_.size() - 1;
			}
		if (!chosen.isEmpty() && (select == 0)) { // chosen before and no longer among the shortcuts: kept as it is
			list_.add(chosen);
			links_.add(chosen);
			select = links_.size() - 1;
		}
		list_.select(select);

		Label state = new Label(contents_, SWT.WRAP);
		state.setText(((inside_ != null) && inside_.setUp()) ? text_.get("dialog.win9xstart.hooked"): text_.get("dialog.win9xstart.nothooked", new Object[] {setup}));
		GridData stateData = new GridData(SWT.FILL, SWT.BEGINNING, true, false);
		stateData.widthHint = 600;
		state.setLayoutData(stateData);

		createOkCancelButtons(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				try {
					Win9xStart.setAutostart(game_, links_.get(Math.max(0, list_.getSelectionIndex())));
					result_ = Boolean.TRUE;
					shell_.close();
				} catch (IOException e) {
					Mess_.on(shell_).exception(e).warning();
				}
			}
		});
		list_.addListener(SWT.DefaultSelection, e -> {
			try {
				Win9xStart.setAutostart(game_, links_.get(Math.max(0, list_.getSelectionIndex())));
				result_ = Boolean.TRUE;
				shell_.close();
			} catch (IOException ex) {
				Mess_.on(shell_).exception(ex).warning();
			}
		});
		DarkTheme.apply(shell_);
	}
}
