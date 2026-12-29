/*
 *  Copyright (C) 2006-2025  Ronald Blankendaal
 *  Modified for the DBGL Extended Edition by mrmercy82 (with the help of AI)
 *  since 2026-11-01. Changes and their dates: CHANGELOG-en.txt, CHANGELOG-de.txt.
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
package org.dbgl.gui.abstractdialog;

import org.dbgl.gui.controls.Button_;
import org.dbgl.gui.controls.Composite_;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionListener;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Shell;


public abstract class SizeControlledButtonDialog<T> extends SizeControlledDialog<T> {

	protected Composite contents_;
	protected Composite buttons_;
	protected Composite okCancelButtons_;
	protected Composite otherButtons_;

	protected Button okButton_;
	protected Button cancelButton_;

	protected SizeControlledButtonDialog(Shell parent, String dialogName) {
		super(parent, dialogName);
	}

	/** alpha 55: with a style of its own (a window that does not block the others of DBGL: no SWT.APPLICATION_MODAL) */
	protected SizeControlledButtonDialog(Shell parent, int shellStyle, String dialogName) {
		super(parent, shellStyle, dialogName);
	}

	@Override
	protected void onShellInit() {
		super.onShellInit();

		shell_.setLayout(new GridLayout());

		contents_ = Composite_.on(shell_).layoutData(new GridData(SWT.FILL, SWT.FILL, true, true)).layout(null).build();

		buttons_ = Composite_.on(shell_).layoutData(new GridData(SWT.FILL, SWT.FILL, true, false)).innerLayout(2).build();
		okCancelButtons_ = Composite_.on(buttons_).layoutData(new GridData(SWT.BEGINNING, SWT.FILL, true, false)).innerLayout(2).build();
		otherButtons_ = Composite_.on(buttons_).layoutData(new GridData(SWT.BEGINNING, SWT.FILL, false, false)).innerLayout(2).build();
		if (helpTopic() != null)
			createHelp(helpTopic());
	}

	/** alpha 60: the topic of the help this window is about (see HelpDialog); null: none, the window has no help button */
	protected String helpTopic() {
		return null;
	}

	private void createHelp(String topic) {
		Button button = Button_.on(otherButtons_).text().txt(org.dbgl.gui.dialog.HelpDialog.label()).ctrl();
		org.dbgl.gui.dialog.HelpDialog.attach(button, topic);
		setLayoutDataButtons(button);
		// a window with buttons of its own there: they come first, all in one row
		shell_.addListener(SWT.Show, e -> {
			int buttons = otherButtons_.getChildren().length;
			if (!button.isDisposed() && (buttons > 1)) {
				button.moveBelow(null);
				((org.eclipse.swt.layout.GridLayout)otherButtons_.getLayout()).numColumns = buttons;
				shell_.layout(true, true);
			}
			fitButtons(button);
		});
		shell_.addListener(SWT.Resize, e -> fitButtons(button));
	}

	/**
	 * where the window is too narrow for all buttons in one row (OK would vanish), the others get a row of their own above, and
	 * the help stays at the right end below
	 */
	private void fitButtons(Button help) {
		if (!buttons_.isVisible() || help.isDisposed() || !help.isReparentable())
			return;
		int spacing = 16 + (help.getParent() == otherButtons_ ? 0: 5); // counted with the row it is in
		int width = okCancelButtons_.computeSize(SWT.DEFAULT, SWT.DEFAULT).x + otherButtons_.computeSize(SWT.DEFAULT, SWT.DEFAULT).x + spacing;
		org.eclipse.swt.layout.GridLayout layout = (org.eclipse.swt.layout.GridLayout)buttons_.getLayout();
		int columns = width > shell_.getClientArea().width ? 1: 2;
		if (layout.numColumns == columns)
			return;
		layout.numColumns = columns;
		boolean narrow = columns == 1;
		org.eclipse.swt.layout.GridLayout ok = (org.eclipse.swt.layout.GridLayout)okCancelButtons_.getLayout(), other = (org.eclipse.swt.layout.GridLayout)otherButtons_.getLayout();
		if (narrow)
			otherButtons_.moveAbove(okCancelButtons_);
		else
			otherButtons_.moveBelow(okCancelButtons_);
		help.setParent(narrow ? okCancelButtons_: otherButtons_);
		help.moveBelow(null);
		if (narrow)
			for (org.eclipse.swt.widgets.Control c: okCancelButtons_.getChildren())
				if (c.getLayoutData() instanceof GridData data) // side by side at the left, the space is before the help
					data.grabExcessHorizontalSpace = false;
		((GridData)help.getLayoutData()).horizontalAlignment = narrow ? SWT.END: SWT.FILL;
		((GridData)help.getLayoutData()).grabExcessHorizontalSpace = narrow;
		((GridData)okCancelButtons_.getLayoutData()).horizontalAlignment = narrow ? SWT.FILL: SWT.BEGINNING;
		ok.numColumns = Math.max(1, ok.numColumns + (narrow ? 1: -1));
		other.numColumns = Math.max(1, other.numColumns + (narrow ? -1: 1));
		shell_.layout(true, true);
	}

	protected void createGoButton(String title, SelectionListener listener) {
		okButton_ = Button_.on(okCancelButtons_).text().key(title).listen(listener).ctrl();
		setLayoutDataButtons(okButton_); // a single OK was hardly wider than high

		shell_.setDefaultButton(okButton_);
	}

	protected void createOkButton(SelectionListener listener) {
		createGoButton("button.ok", listener);
	}

	protected void createGoCancelButtons(String title, SelectionListener listener) {
		createGoButton(title, listener);
		cancelButton_ = Button_.on(okCancelButtons_).text().key("button.cancel").listen(closeShellAdapter).ctrl();
		setLayoutDataButtons(okButton_, cancelButton_);
	}

	protected void createOkCancelButtons(SelectionListener listener) {
		createGoCancelButtons("button.ok", listener);
	}
}