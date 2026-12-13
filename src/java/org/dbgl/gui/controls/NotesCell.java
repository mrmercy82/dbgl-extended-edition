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

import java.io.File;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Canvas;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;


/**
 * alpha 56: the cell left of the notes on the page "Info" of the profile editors (DOS and ScummVM): the word "Notes" at the
 * top, below it the front cover of the game if there is one (see FrontCover), its bottom on the bottom of the notes, as
 * wide as the column of the labels (which it does not widen).
 */
public final class NotesCell {

	/** at most this high: a large scan is not kept whole while the editor is open */
	private static final int MAX_HEIGHT = 400;

	private NotesCell() {
	}

	/** @param cover the picture, or null for none */
	public static Composite create(Composite parent, String label, File cover) {
		Composite cell = new Composite(parent, SWT.NONE);
		GridLayout layout = new GridLayout(1, false);
		layout.marginWidth = 0;
		layout.marginHeight = 0;
		cell.setLayout(layout);
		cell.setLayoutData(new GridData(SWT.FILL, SWT.FILL, false, true));
		Label text = new Label(cell, SWT.NONE);
		text.setText(label);
		text.setLayoutData(new GridData(SWT.BEGINNING, SWT.BEGINNING, false, false));
		Image img = cover == null ? null: load(cell, cover);
		if (img == null)
			return cell;
		Canvas canvas = new Canvas(cell, SWT.DOUBLE_BUFFERED);
		GridData data = new GridData(SWT.FILL, SWT.FILL, true, true);
		data.widthHint = 1;
		data.heightHint = 1;
		canvas.setLayoutData(data);
		canvas.setToolTipText(cover.getName());
		canvas.addPaintListener(e -> {
			Rectangle area = canvas.getClientArea(), size = img.getBounds();
			if ((area.width <= 0) || (area.height <= 0))
				return;
			double f = Math.min(1.0, Math.min((double)area.width / size.width, (double)area.height / size.height));
			int w = Math.max(1, (int)(size.width * f)), h = Math.max(1, (int)(size.height * f));
			e.gc.setAntialias(SWT.ON);
			e.gc.setInterpolation(SWT.HIGH);
			e.gc.drawImage(img, 0, 0, size.width, size.height, 0, area.height - h, w, h);
		});
		canvas.addDisposeListener(e -> img.dispose());
		return cell;
	}

	private static Image load(Composite cell, File cover) {
		try {
			Image full = new Image(cell.getDisplay(), cover.getPath());
			Rectangle fb = full.getBounds();
			if (fb.height <= MAX_HEIGHT)
				return full;
			Image small = new Image(cell.getDisplay(), Math.max(1, fb.width * MAX_HEIGHT / fb.height), MAX_HEIGHT);
			GC gc = new GC(small);
			gc.setAntialias(SWT.ON);
			gc.setInterpolation(SWT.HIGH);
			gc.drawImage(full, 0, 0, fb.width, fb.height, 0, 0, small.getBounds().width, MAX_HEIGHT);
			gc.dispose();
			full.dispose();
			return small;
		} catch (org.eclipse.swt.SWTException | IllegalArgumentException e) {
			return null; // a picture SWT cannot read: no cover
		}
	}
}
