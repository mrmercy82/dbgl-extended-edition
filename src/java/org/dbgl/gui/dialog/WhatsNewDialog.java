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

import java.util.List;
import java.util.function.Consumer;
import org.dbgl.gui.abstractdialog.BaseDialog;
import org.dbgl.gui.controls.Button_;
import org.dbgl.service.ImageService;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;


/**
 * Alpha 60: what is new in this version, at its first start and from the help menu: a few points, each with a button that opens
 * it right away; this window stays open beside it. Before, a message with the points only.
 */
public class WhatsNewDialog extends BaseDialog<Object> {

	/**
	 * what the points of "dialog.whatsnew.items" show, in their order, to be changed with them at each release: "menu:" and the
	 * key of a menu entry, or "help:" and a topic; several, split by "|": the first one that can be opened; "" for none
	 */
	public static final List<String> TARGETS = List.of(
		"menu:dialog.main.profile.edit|help:profileeditor",
		"help:profileeditor",
		"menu:dialog.main.profile.startproblem|help:startproblem",
		"menu:dialog.main.menu.checkprofiles|help:checkprofiles");

	private static final int TEXT_WIDTH = 460;

	private final String title_;
	private final List<String> notices_;
	private final Consumer<String> show_, document_;

	/**
	 * @param notices what was done at this start (none from the menu)
	 * @param show opens one of {@link #TARGETS}
	 * @param document shows "whatsnew" or "changelog"
	 */
	public WhatsNewDialog(Shell parent, String title, List<String> notices, Consumer<String> show, Consumer<String> document) {
		super(parent, SWT.DIALOG_TRIM);
		title_ = title;
		notices_ = notices;
		show_ = show;
		document_ = document;
		windowImage_ = ImageService.IMG_WHATSNEW;
	}

	/** the points of this version */
	public static List<String> items() {
		return org.dbgl.service.TextService.getInstance().get("dialog.whatsnew.items").lines().map(String::strip).filter(s -> !s.isEmpty()).toList();
	}

	@Override
	protected String getDialogTitle() {
		return title_;
	}

	@Override
	protected void onShellCreated() {
		GridLayout layout = new GridLayout(3, false);
		layout.marginWidth = 14;
		layout.marginHeight = 12;
		layout.horizontalSpacing = 8;
		layout.verticalSpacing = 8;
		shell_.setLayout(layout);
		paragraph(text_.get("dialog.whatsnew.intro"));
		List<String> items = items();
		for (int i = 0; i < items.size(); i++) {
			String target = i < TARGETS.size() ? TARGETS.get(i): "";
			point(items.get(i), target.isEmpty() ? 2: 1);
			if (target.isEmpty())
				continue;
			Button show = Button_.on(shell_).text().key("dialog.whatsnew.show").listen(new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent event) {
					show_.accept(target);
				}
			}).ctrl();
			GridData data = new GridData(SWT.FILL, SWT.CENTER, false, false);
			data.widthHint = Math.max(80, show.computeSize(SWT.DEFAULT, SWT.DEFAULT).x + 8);
			show.setLayoutData(data);
		}
		if (!notices_.isEmpty()) {
			paragraph(text_.get("dialog.whatsnew.atstart"));
			notices_.forEach(n -> point(n.strip(), 2));
		}
		Composite row = new Composite(shell_, SWT.NONE);
		row.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 3, 1));
		GridLayout rowLayout = new GridLayout(3, false);
		rowLayout.marginWidth = 0;
		row.setLayout(rowLayout);
		// all of it, of the versions before, too; the names as in the menu
		document(row, SettingsDialog.placeText(text_.get("dialog.main.menu.newfeatures")).replaceAll("\\s*\\([A-Z]\\)", ""), "whatsnew"); // (Korean, Chinese: the key at the end)
		document(row, text_.get("dialog.whatsnew.changelog"), "changelog");
		Button close = Button_.on(row).text().key("button.close").listen(closeShellAdapter).ctrl();
		GridData closeData = new GridData(SWT.END, SWT.CENTER, true, false);
		closeData.widthHint = Math.max(90, close.computeSize(SWT.DEFAULT, SWT.DEFAULT).x + 16);
		close.setLayoutData(closeData);
		shell_.setDefaultButton(close);
		shell_.pack();
	}

	private void document(Composite row, String name, String document) {
		Button_.on(row).text().txt(name).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				document_.accept(document);
			}
		}).ctrl();
	}

	private void paragraph(String text) {
		Label label = new Label(shell_, SWT.WRAP);
		label.setText(DocumentDialog.directed(text).replace("&", "&&"));
		label.setLayoutData(new GridData(SWT.FILL, SWT.BEGINNING, true, false, 3, 1));
	}

	private void point(String text, int columns) {
		Label dot = new Label(shell_, SWT.NONE);
		dot.setText("\u2022");
		dot.setLayoutData(new GridData(SWT.BEGINNING, columns == 1 ? SWT.CENTER: SWT.BEGINNING, false, false));
		Label label = new Label(shell_, SWT.WRAP);
		label.setText(DocumentDialog.directed(text).replace("&", "&&"));
		GridData data = new GridData(SWT.FILL, SWT.CENTER, true, false, columns, 1);
		data.widthHint = TEXT_WIDTH;
		label.setLayoutData(data);
	}
}
