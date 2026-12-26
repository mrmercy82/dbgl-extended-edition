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

import java.util.List;
import org.dbgl.service.SettingsService;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Item;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.Tree;
import org.eclipse.swt.widgets.TreeColumn;


/**
 * Alpha 59: the widths of the columns of a table or tree as the user left them, in every window. Only a column the user made
 * wider or narrower is kept: the others go on being as wide as DBGL makes them (some fit their content). For that the width
 * DBGL gave a column is noted with it; whatever differs from that when the table goes comes from the user.
 *
 * A table that fits its columns while it is shown does so with {@link #pack(Composite)} or {@link #set(Item, int)}, which leave
 * the columns of the user alone.
 */
public final class ColumnWidths {

	private static final String GIVEN = "dbgl.columnwidth", KEPT = "dbgl.columnwidths";

	private ColumnWidths() {
	}

	private static List<? extends Item> columns(Composite table) {
		return table instanceof Table t ? List.of(t.getColumns()): table instanceof Tree t ? List.of(t.getColumns()): List.of();
	}

	private static int width(Item column) {
		return column instanceof TableColumn c ? c.getWidth(): ((TreeColumn)column).getWidth();
	}

	private static void width(Item column, int width) {
		if (column instanceof TableColumn c)
			c.setWidth(width);
		else
			((TreeColumn)column).setWidth(width);
	}

	private static boolean resizable(Item column) {
		return column instanceof TableColumn c ? c.getResizable(): ((TreeColumn)column).getResizable();
	}

	/** whether the user gave this column its width */
	static boolean isKept(Item column) {
		return changedByUser(column);
	}

	private static boolean changedByUser(Item column) {
		return (column.getData(GIVEN) instanceof Integer given) && (given != width(column));
	}

	/** the width the column has now is one DBGL gave it */
	static void given(Item column) {
		column.setData(GIVEN, width(column));
	}

	/** a width DBGL gives a column; one the user changed keeps his */
	public static void set(Item column, int width) {
		if (changedByUser(column))
			return;
		width(column, width);
		given(column);
	}

	/** the columns as wide as their content, but for those the user changed */
	public static void pack(Composite table) {
		for (int i = 0; i < columns(table).size(); i++)
			pack(table, i);
	}

	public static void pack(Composite table, int index) {
		Item column = columns(table).get(index);
		if (changedByUser(column))
			return;
		if (column instanceof TableColumn c)
			c.pack();
		else
			((TreeColumn)column).pack();
		given(column);
	}

	/** this table keeps its widths itself */
	public static void leaveAlone(Composite table) {
		table.setData(KEPT, Boolean.TRUE);
	}

	/** all tables and trees of a window; called when its columns are there */
	public static void remember(Composite window, String name) {
		remember(window, name, new int[1]);
	}

	private static void remember(Composite parent, String name, int[] count) {
		for (Control c: parent.getChildren()) {
			if ((c instanceof Table) || (c instanceof Tree))
				rememberTable((Composite)c, name + (count[0]++));
			else if (c instanceof Composite inner)
				remember(inner, name, count);
		}
	}

	/** the widths the user gave the columns of this table the last time; those he leaves now are kept for the next time */
	public static void rememberTable(Composite table, String name) {
		if (table.getData(KEPT) != null)
			return;
		table.setData(KEPT, Boolean.TRUE);
		List<? extends Item> columns = columns(table);
		if (columns.isEmpty())
			return;
		SettingsService settings = SettingsService.getInstance();
		String key = name + "_columns" + columns.size(); // (a window can have another number of them, depending on what it shows)
		int[] kept = kept(settings, key, columns.size());
		for (int i = 0; i < columns.size(); i++) {
			Item column = columns.get(i);
			given(column);
			if ((kept[i] > 0) && resizable(column))
				width(column, kept[i]);
		}
		if (java.util.Arrays.stream(kept).anyMatch(w -> w > 0))
			table.notifyListeners(SWT.Resize, new org.eclipse.swt.widgets.Event()); // a column that takes what is left
		table.addListener(SWT.Dispose, e -> {
			if (columns.stream().anyMatch(Item::isDisposed))
				return;
			int[] now = new int[columns.size()];
			boolean any = false;
			for (int i = 0; i < now.length; i++) {
				Item column = columns.get(i);
				now[i] = resizable(column) && changedByUser(column) ? width(column): 0;
				any |= now[i] > 0;
			}
			if (any || settings.hasValue("gui", key))
				settings.setIntValues("gui", key, now);
		});
	}

	private static int[] kept(SettingsService settings, String key, int columns) {
		try {
			if (settings.hasValue("gui", key)) {
				int[] kept = settings.getIntValues("gui", key);
				if ((kept != null) && (kept.length == columns))
					return kept;
			}
		} catch (RuntimeException e) {
			// not to be read: as DBGL makes them
		}
		return new int[columns];
	}
}
