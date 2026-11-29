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

import org.apache.commons.lang3.StringUtils;
import org.dbgl.model.aggregate.Profile;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;


/**
 * alpha 54: the hint of a profile ("CD change with Ctrl+F4") when it starts: a small window at the bottom right of the screen,
 * above the window of DOSBox, without taking the keyboard from it; it goes after a while or with a click.
 */
public final class StartHint {

	/** how long the hint stays */
	static final int SHOWN_MILLIS = 5000;

	private StartHint() {
	}

	/** the hint of the profile, if it has one; from any thread (shown in the thread of the windows) */
	public static void show(Display display, Profile prof) {
		if ((display == null) || display.isDisposed() || (prof == null) || StringUtils.isBlank(prof.getStartHint()))
			return;
		if (!org.dbgl.service.SettingsService.getInstance().getBooleanValue("gui", "showstarthint")) // turned off in the settings
			return;
		String title = StringUtils.defaultString(prof.getTitle()), hint = prof.getStartHint().strip();
		if (Display.getCurrent() == display)
			open(display, title, hint);
		else
			display.asyncExec(() -> {
				if (!display.isDisposed())
					open(display, title, hint);
			});
	}

	private static void open(Display display, String title, String hint) {
		Shell shell = new Shell(display, SWT.ON_TOP | SWT.TOOL | SWT.NO_FOCUS | SWT.BORDER);
		GridLayout layout = new GridLayout(1, false);
		layout.marginWidth = 14;
		layout.marginHeight = 10;
		shell.setLayout(layout);
		Label head = new Label(shell, SWT.NONE);
		head.setText(title);
		FontData[] fd = head.getFont().getFontData();
		for (FontData d: fd)
			d.setStyle(SWT.BOLD);
		Font bold = new Font(display, fd);
		head.setFont(bold);
		shell.addDisposeListener(e -> bold.dispose());
		Label text = new Label(shell, SWT.WRAP);
		text.setText(hint);
		GridData data = new GridData(SWT.FILL, SWT.CENTER, true, false);
		data.widthHint = 320;
		text.setLayoutData(data);
		DarkTheme.apply(shell);
		Point size = shell.computeSize(SWT.DEFAULT, SWT.DEFAULT);
		Rectangle area = display.getPrimaryMonitor().getClientArea();
		shell.setBounds(area.x + area.width - size.x - 24, area.y + area.height - size.y - 24, size.x, size.y);
		org.eclipse.swt.widgets.Listener close = e -> {
			if (!shell.isDisposed())
				shell.dispose();
		};
		shell.addListener(SWT.MouseDown, close);
		head.addListener(SWT.MouseDown, close);
		text.addListener(SWT.MouseDown, close);
		shell.setVisible(true); // not open(): DOSBox keeps the keyboard
		display.timerExec(SHOWN_MILLIS, () -> close.handleEvent(null));
	}
}
