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

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.StyledText;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.widgets.Composite;


/**
 * alpha 58: a text that wraps like a Label, but whose lists keep their shape: a line that begins with "- " or "1. " and
 * does not fit continues below its text, not below the dash or the number. (A Label cannot do that.) For the windows of
 * DBGL and for its messages, which show such a text in a dialog of DBGL's own.
 */
public final class ListText {

	/** marks the control for the dark mode: coloured like a label, not like an input field */
	public static final String AS_LABEL = "dbgl.listtext";

	private static final Pattern ITEM = Pattern.compile("^(\\s*(?:[-\u2022\u2013*]|\\d{1,2}[.)])\\s+)\\S");

	private ListText() {
	}

	/** whether a text has lines of a list */
	public static boolean hasList(String text) {
		if (text != null)
			for (String line: text.split("\\R"))
				if (ITEM.matcher(line).find())
					return true;
		return false;
	}

	public static StyledText create(Composite parent, String text) {
		StyledText st = new StyledText(parent, SWT.WRAP | SWT.READ_ONLY | SWT.MULTI);
		st.setData(AS_LABEL, Boolean.TRUE);
		st.setEditable(false);
		st.setCaret(null);
		st.setBackground(parent.getBackground());
		st.setForeground(parent.getForeground());
		st.addListener(SWT.Traverse, e -> e.doit = true); // Tab goes on to the next control
		setText(st, text);
		return st;
	}

	/** the text, and for each line of a list how far its further lines are indented: as wide as its dash or number */
	public static void setText(StyledText st, String text) {
		st.setText(text == null ? "": text);
		GC gc = new GC(st);
		try {
			for (int i = 0; i < st.getLineCount(); i++) {
				Matcher m = ITEM.matcher(st.getLine(i));
				st.setLineWrapIndent(i, 1, m.find() ? gc.textExtent(m.group(1)).x: 0);
			}
		} finally {
			gc.dispose();
		}
	}

	/** the width of the longest line, for a window that is to be as wide as its text where that fits */
	public static int widestLine(StyledText st) {
		GC gc = new GC(st);
		try {
			int widest = 0;
			for (int i = 0; i < st.getLineCount(); i++)
				widest = Math.max(widest, gc.textExtent(st.getLine(i)).x);
			return widest + 8;
		} finally {
			gc.dispose();
		}
	}
}
