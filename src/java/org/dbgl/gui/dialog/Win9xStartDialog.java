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
	private final boolean cd_;
	private final List<String> links_ = new ArrayList<>(); // "" for none
	private org.eclipse.swt.widgets.Table list_;
	private org.eclipse.swt.widgets.Button dosMode_;
	private Label noCd_;
	private final java.util.Map<String, Boolean> dos_ = new java.util.HashMap<>();

	public Win9xStartDialog(Shell parent, String profileTitle, File game, Win9xStart.Inside inside, boolean cd) {
		super(parent, "win9xstartdialog");
		title_ = profileTitle;
		game_ = game;
		inside_ = inside;
		cd_ = cd;
	}

	/**
	 * Before a game on a Windows 95/98 starts to play: once the game has shortcuts or programs in its Windows, the user is asked
	 * once which of them DBGL is to start ("none" is an answer too). Alpha 59: by every way to start it, also a shortcut on the
	 * desktop: there it was not asked, and the game never started by itself.
	 *
	 * @param prof with its configuration read
	 */
	public static void askFirst(Shell parent, org.dbgl.model.aggregate.Profile prof) {
		Win9xStart.Inside inside = parent == null ? null: Win9xStart.toChooseFrom(prof);
		if (inside != null)
			new Win9xStartDialog(parent, prof.getTitle(), org.dbgl.util.Win9xSetup.gameOf(prof), inside, Win9xStart.hasCd(prof)).open();
	}

	@Override
	protected String getDialogTitle() {
		return text_.get("dialog.win9xstart.title") + " - " + title_;
	}

	private void store() throws IOException {
		String link = links_.get(Math.max(0, list_.getSelectionIndex()));
		Win9xStart.setAutostart(game_, link);
		if (dosMode_.isEnabled())
			Win9xStart.setDosMode(game_, dosMode_.getSelection(), cd_);
		// a program for DOS goes another way in Windows: said once, when it is chosen
		if (isDos(link)) {
			if (dosMode_.getSelection())
				tell(text_.get("dialog.win9xstart.dosmode.done", new Object[] {Win9xStart.dosModeName(title_, link, Win9xStart.language(game_))}));
			else
				tell(text_.get("dialog.win9xstart.dos"));
		}
	}

	/** with where to find DBGLSET, if it was not run in this Windows yet: without it there is no shortcut and no mouse */
	private void tell(String text) {
		Mess_.on(shell_).txt(isSetUp() ? text: text + "\n\n" + notSetUp()).display();
	}

	private boolean isSetUp() {
		return (inside_ != null) && inside_.setUp();
	}

	private String notSetUp() {
		return text_.get("dialog.win9xstart.nothooked",
			new Object[] {text_.get("dialog.main.profile.startwindows", new Object[] {"9x"}), text_.get("dialog.win9xstart.where"), text_.get("dialog.win9xstart.floppypath")});
	}

	/** read once from the hard disk file */
	private boolean isDos(String link) {
		return !link.isEmpty() && dos_.computeIfAbsent(link, l -> Win9xStart.isDos(game_, l));
	}

	private void showDosMode() {
		boolean dos = isDos(links_.get(Math.max(0, list_.getSelectionIndex())));
		dosMode_.setEnabled(dos);
		if ((noCd_ != null) && (noCd_.getVisible() != dos)) { // only where there is something to decide
			noCd_.setVisible(dos);
			((GridData)noCd_.getLayoutData()).exclude = !dos;
			contents_.layout(true, true);
		}
	}

	@Override
	protected void onShellCreated() {
		contents_.setLayout(new GridLayout(1, false));
		String setup = text_.get("dialog.main.profile.startwindows", new Object[] {"9x"});
		String where = text_.get("dialog.win9xstart.where");
		org.eclipse.swt.custom.StyledText info = ListText.create(contents_, text_.get("dialog.win9xstart.info", new Object[] {text_.get("dialog.win9xstart.shutdown"), setup, where}));
		GridData infoData = new GridData(SWT.FILL, SWT.BEGINNING, true, false);
		infoData.widthHint = 600;
		info.setLayoutData(infoData);

		// two columns, so that the places of the shortcuts stand under each other
		list_ = new org.eclipse.swt.widgets.Table(contents_, SWT.BORDER | SWT.SINGLE | SWT.FULL_SELECTION | SWT.V_SCROLL);
		org.eclipse.swt.widgets.TableColumn nameColumn = new org.eclipse.swt.widgets.TableColumn(list_, SWT.LEFT);
		org.eclipse.swt.widgets.TableColumn placeColumn = new org.eclipse.swt.widgets.TableColumn(list_, SWT.LEFT);
		GridData listData = new GridData(SWT.FILL, SWT.FILL, true, true);
		listData.heightHint = 200;
		list_.setLayoutData(listData);
		new org.eclipse.swt.widgets.TableItem(list_, SWT.NONE).setText(0, text_.get("dialog.win9xstart.none"));
		links_.add(StringUtils.EMPTY);
		String chosen = StringUtils.defaultString(Win9xStart.autostart(game_));
		int select = 0;
		if (inside_ != null)
			for (Win9x.Shortcut s: inside_.shortcuts()) {
				String link = inside_.link(s);
				new org.eclipse.swt.widgets.TableItem(list_, SWT.NONE).setText(new String[] {s.name(), s.folder().isEmpty() ? s.target(): s.folder()});
				links_.add(link);
				if (link.equalsIgnoreCase(chosen))
					select = links_.size() - 1;
			}
		if (inside_ != null)
			for (String program: inside_.programs()) { // the programs the game brought, for a game without shortcuts
				int cut = program.lastIndexOf('\\');
				new org.eclipse.swt.widgets.TableItem(list_, SWT.NONE).setText(new String[] {program.substring(cut + 1), program.substring(0, Math.max(cut, 3))});
				links_.add(program);
				if (program.equalsIgnoreCase(chosen))
					select = links_.size() - 1;
			}
		if (!chosen.isEmpty() && (select == 0)) { // chosen before and no longer among the shortcuts: kept as it is
			new org.eclipse.swt.widgets.TableItem(list_, SWT.NONE).setText(0, chosen);
			links_.add(chosen);
			select = links_.size() - 1;
		}
		if ((select == 0) && (links_.size() == 2) && (Win9xStart.autostart(game_) == null))
			select = 1; // alpha 59: never answered, and there is just one: most likely that one is meant
		list_.select(select);
		nameColumn.pack();
		nameColumn.setWidth(nameColumn.getWidth() + 24);
		placeColumn.pack();

		// alpha 59: a program for DOS in the MS-DOS mode, without its question: there the mouse DBGLSET set up works
		dosMode_ = new org.eclipse.swt.widgets.Button(contents_, SWT.CHECK);
		dosMode_.setText(text_.get("dialog.win9xstart.dosmode"));
		dosMode_.setToolTipText(text_.get("dialog.win9xstart.dosmode.tooltip") + (cd_ ? "": "\n" + text_.get("dialog.win9xstart.dosmode.nocd")));
		dosMode_.setSelection(Win9xStart.isDosMode(game_, cd_));
		if (cd_) { // said where it is decided: the game would not find its CD
			noCd_ = new Label(contents_, SWT.WRAP);
			noCd_.setText(text_.get("dialog.win9xstart.dosmode.nocd"));
			GridData noCdData = new GridData(SWT.FILL, SWT.BEGINNING, true, false);
			noCdData.widthHint = 600;
			noCd_.setLayoutData(noCdData);
		}
		list_.addListener(SWT.Selection, e -> showDosMode());
		showDosMode();

		Label state = new Label(contents_, SWT.WRAP);
		state.setText(isSetUp() ? text_.get("dialog.win9xstart.hooked"): notSetUp());
		GridData stateData = new GridData(SWT.FILL, SWT.BEGINNING, true, false);
		stateData.widthHint = 600;
		state.setLayoutData(stateData);

		createOkCancelButtons(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				try {
					store();
					result_ = Boolean.TRUE;
					shell_.close();
				} catch (IOException e) {
					Mess_.on(shell_).exception(e).warning();
				}
			}
		});
		list_.addListener(SWT.DefaultSelection, e -> {
			try {
				store();
				result_ = Boolean.TRUE;
				shell_.close();
			} catch (IOException ex) {
				Mess_.on(shell_).exception(ex).warning();
			}
		});
		DarkTheme.apply(shell_);
	}
}
