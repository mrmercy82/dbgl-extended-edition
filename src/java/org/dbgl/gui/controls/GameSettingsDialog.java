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
package org.dbgl.gui.controls;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.dbgl.gui.abstractdialog.BaseDialog;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.service.ITextService;
import org.dbgl.service.TextService;
import org.dbgl.util.GameSettings;
import org.dbgl.util.ProfileFindings;
import org.dbgl.util.ProfileFindings.Finding;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.TableItem;


/**
 * Alpha 61: the tried settings (GameSettings) for games just added, one line with a box for each, so that each can be declined.
 * Values a profile has of its own are not ticked at first and say so; nor are those of the sound card, as the setup of the game has
 * to know of it.
 */
public final class GameSettingsDialog {

	private GameSettingsDialog() {
	}

	/** @return the findings ticked, per profile; empty if none are to be taken over */
	public static Map<Profile, List<Finding>> open(Shell shell, Map<Profile, List<Finding>> found) {
		ITextService text = TextService.getInstance();
		Display display = shell.getDisplay();
		Shell dlg = new Shell(shell, SWT.DIALOG_TRIM | SWT.APPLICATION_MODAL | SWT.RESIZE);
		dlg.setText(text.get("dialog.gamesettings.title"));
		BaseDialog.inheritWindowImage(dlg, shell);
		dlg.setLayout(new GridLayout());
		DarkTheme.window(dlg);

		Label intro = new Label(dlg, SWT.WRAP);
		intro.setText(text.get("dialog.gamesettings.offer"));
		intro.setLayoutData(wide());

		Table table = new Table(dlg, SWT.BORDER | SWT.FULL_SELECTION | SWT.MULTI);
		GridData tableData = new GridData(SWT.FILL, SWT.FILL, true, true);
		tableData.heightHint = 300;
		tableData.widthHint = 980;
		table.setLayoutData(tableData);
		table.setHeaderVisible(true);
		table.setLinesVisible(!DarkTheme.forced());
		if (DarkTheme.forced()) {
			table.setBackground(DarkTheme.inputBackground);
			table.setForeground(DarkTheme.defaultForeground);
			table.setHeaderBackground(DarkTheme.tableHeaderBackground);
			table.setHeaderForeground(DarkTheme.tableHeaderForeground);
		}
		String[] heads = {"dialog.conftakeover.col.setting", "dialog.gamesettings.now", "dialog.gamesettings.tried", "dialog.conftakeover.col.note"};
		int[] widths = {290, 150, 150, 380};
		for (int i = 0; i < heads.length; i++) {
			TableColumn column = new TableColumn(table, SWT.NONE);
			column.setText(text.get(heads[i]));
			column.setWidth(widths[i]);
		}

		Composite buttons = new Composite(dlg, SWT.NONE);
		Button apply = new Button(buttons, SWT.PUSH);
		Runnable changed = () -> {
			apply.setEnabled(java.util.Arrays.stream(table.getItems()).anyMatch(CheckColumn::checked));
			apply.redraw();
		};
		CheckColumn boxes = CheckColumn.on(table, changed);
		String setup = text.get("dialog.checkprofiles.gamesettings.sound"), cdMusic = text.get("dialog.checkprofiles.gamesettings.cdmusic");
		List<String> more = new ArrayList<>(); // what DBGL cannot do itself (1942 without its memory manager)
		org.eclipse.swt.graphics.FontData[] bold = table.getFont().getFontData();
		for (org.eclipse.swt.graphics.FontData d: bold)
			d.setStyle(SWT.BOLD);
		org.eclipse.swt.graphics.Font headFont = new org.eclipse.swt.graphics.Font(display, bold);
		dlg.addDisposeListener(e -> headFont.dispose());
		for (Map.Entry<Profile, List<Finding>> e: found.entrySet()) {
			// a heading for the game and one for its sound card, whose settings belong together: each with a box for all of its lines
			for (boolean sound: new boolean[] {false, true}) {
				List<Finding> lines = e.getValue().stream().filter(f -> f.fixable() && (ProfileFindings.needsSetup(f) == sound)).toList();
				if (lines.isEmpty())
					continue;
				TableItem heading = new TableItem(table, SWT.NONE);
				heading.setText(new String[] {e.getKey().getTitle() + (sound ? " - " + text.get("dialog.gamesettings.soundcard"): ""), "", "", sound ? setup: ""});
				heading.setFont(0, headFont);
				boxes.addHeading(heading);
				for (Finding f: lines) {
					TableItem item = new TableItem(table, SWT.NONE);
					item.setData(f);
					boolean tried = ProfileFindings.GAME_SETTINGS.equals(f.kind()), own = tried ? ProfileFindings.ownValue(f): ownMemory(e.getKey());
					item.setText(new String[] {tried ? String.valueOf(f.args()[0]): "[autoexec]", tried ? String.valueOf(f.args()[2]): "", tried ? String.valueOf(f.args()[1]): GameSettings.JEMMEX_LINE,
							own ? text.get("dialog.gamesettings.own"): !sound && f.text().endsWith(cdMusic) ? cdMusic: ""});
					boxes.add(item, !own && !sound, false);
				}
			}
			// what DBGL cannot do itself
			e.getValue().stream().filter(f -> !f.fixable()).map(Finding::text).forEach(more::add);
		}
		boxes.refreshHeadings();
		// the whole text of a line, also where a column is too narrow for it (and what JEMMEX needs)
		TableTips.install(table, (row, column) -> table.getItem(row).getData() instanceof Finding f ? f.text(): null);
		if (!more.isEmpty()) {
			Label besides = new Label(dlg, SWT.WRAP);
			besides.setText(String.join("\n\n", more));
			besides.setLayoutData(wide());
			besides.moveAbove(buttons);
		}

		buttons.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		GridLayout layout = new GridLayout(5, false);
		layout.marginWidth = layout.marginHeight = 0;
		buttons.setLayout(layout);
		Button all = new Button(buttons, SWT.PUSH), none = new Button(buttons, SWT.PUSH);
		all.setText(text.get("button.all"));
		none.setText(text.get("button.none"));
		Label space = new Label(buttons, SWT.NONE);
		space.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		Button later = new Button(buttons, SWT.PUSH);
		apply.setText(text.get("dialog.gamesettings.apply"));
		later.setText(text.get("dialog.gamesettings.later"));
		apply.moveAbove(later);
		for (Button b: new Button[] {all, none, apply, later}) {
			GridData data = new GridData((b == all) || (b == none) ? SWT.BEGINNING: SWT.END, SWT.CENTER, false, false);
			data.widthHint = Math.max(110, b.computeSize(SWT.DEFAULT, SWT.DEFAULT).x + 16);
			b.setLayoutData(data);
		}
		Consumer<Boolean> tick = on -> {
			for (TableItem item: table.getItems())
				if (item.getData() instanceof Finding)
					boxes.set(item, on, false);
			boxes.refreshHeadings();
			changed.run();
		};
		all.addListener(SWT.Selection, e -> tick.accept(true));
		none.addListener(SWT.Selection, e -> tick.accept(false));
		Map<Profile, List<Finding>> result = new LinkedHashMap<>();
		apply.addListener(SWT.Selection, e -> {
			for (Map.Entry<Profile, List<Finding>> of: found.entrySet()) {
				List<Finding> chosen = of.getValue().stream().filter(f -> java.util.Arrays.stream(table.getItems()).anyMatch(i -> (i.getData() == f) && CheckColumn.checked(i))).toList();
				if (!chosen.isEmpty())
					result.put(of.getKey(), chosen);
			}
			dlg.close();
		});
		later.addListener(SWT.Selection, e -> dlg.close());
		changed.run();
		DarkTheme.apply(dlg);
		dlg.pack();
		Rectangle area = shell.getMonitor().getClientArea(), parent = shell.getBounds();
		Point size = dlg.getSize();
		dlg.setLocation(Math.max(area.x, Math.min(parent.x + (parent.width - size.x) / 2, area.x + area.width - size.x)),
			Math.max(area.y, Math.min(parent.y + (parent.height - size.y) / 2, area.y + area.height - size.y)));
		ColumnWidths.remember(dlg, "gamesettings");
		dlg.open();
		while (!dlg.isDisposed())
			if (!display.readAndDispatch())
				display.sleep();
		return result;
	}

	/** does the profile set the memory itself, which the solution for 1942 (JEMMEX) switches off? */
	private static boolean ownMemory(Profile prof) {
		return List.of("xms", "ems", "umb").stream().anyMatch(i -> prof.getConfiguration().hasValue("dos", i));
	}

	private static GridData wide() {
		GridData data = new GridData(SWT.FILL, SWT.BEGINNING, true, false);
		data.widthHint = 980;
		return data;
	}
}
