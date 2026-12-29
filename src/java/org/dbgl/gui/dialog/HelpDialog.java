/*
 *  Copyright (C) 2026  mrmercy82 (DBGL Extended Edition, written with the help of AI)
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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.dbgl.service.ImageService;
import org.dbgl.service.SettingsService;
import org.dbgl.service.TextService;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.SashForm;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Shell;


/**
 * alpha 60: the help: what a window is about, with what does not belong in the window itself (how things go together, examples).
 * The topics are in doc/help_en.txt, help_de.txt and so on, each below a line with its name in brackets, which a window gives
 * (see SizeControlledButtonDialog.helpTopic); the guides for Windows 3.x and 95/98 follow. Opened from a window it stays
 * beside it, and both can be used.
 */
public class HelpDialog extends DocumentDialog {

	/** a topic: its name in the file, its title, its text (with the title) */
	public record Topic(String id, String title, String text) {
	}

	private static final String OPEN = "dbgl.help";
	private static final Pattern ID = Pattern.compile("(?m)^\\[([a-z0-9]+)\\][ \\t]*\\r?\\n");

	private final List<Topic> topics_;
	private final String first_;
	private org.eclipse.swt.widgets.List list_;
	private Composite right_;

	private HelpDialog(Shell parent, String topic, boolean modal) {
		super(parent, SWT.TITLE | SWT.CLOSE | SWT.BORDER | SWT.RESIZE | (modal ? SWT.APPLICATION_MODAL: 0), "helpdialog",
				TextService.getInstance().get("dialog.main.menu.helptopics").replace("...", "").replace("\u2026", "").replace("&", ""), ImageService.IMG_ABOUT);
		topics_ = topics();
		first_ = topic;
	}

	/** the help of a window beside it, at its topic; one window of it only */
	public static void show(Shell parent, String topic) {
		if ((parent.getData(OPEN) instanceof HelpDialog there) && (there.shell_ != null) && !there.shell_.isDisposed()) {
			there.select(topic);
			there.shell_.setActive();
			return;
		}
		HelpDialog dialog = new HelpDialog(parent, topic, false);
		parent.setData(OPEN, dialog);
		dialog.open();
	}

	/** a help button for a window built by hand, as the last one in its row of buttons (a grid): one more column of it */
	public static org.eclipse.swt.widgets.Button button(Composite row, String topic) {
		((GridLayout)row.getLayout()).numColumns++;
		org.eclipse.swt.widgets.Button button = new org.eclipse.swt.widgets.Button(row, SWT.PUSH);
		button.setText(label());
		GridData data = new GridData(SWT.FILL, SWT.CENTER, false, false);
		data.widthHint = Math.max(90, button.computeSize(SWT.DEFAULT, SWT.DEFAULT).x);
		button.setLayoutData(data);
		attach(button, topic);
		return button;
	}

	/** what a help button says */
	public static String label() {
		return TextService.getInstance().get("dialog.main.menu.help").replace("&", "");
	}

	/** the button, and F1 anywhere in its window, open the help at the topic */
	public static void attach(org.eclipse.swt.widgets.Button button, String topic) {
		Shell shell = button.getShell();
		org.eclipse.swt.widgets.Display display = shell.getDisplay();
		button.setToolTipText("F1");
		button.addListener(SWT.Selection, e -> show(shell, topic));
		org.eclipse.swt.widgets.Listener f1 = e -> {
			if ((e.keyCode == SWT.F1) && (e.stateMask == 0) && (e.widget instanceof org.eclipse.swt.widgets.Control c) && !c.isDisposed() && (c.getShell() == shell)) {
				e.doit = false;
				display.asyncExec(() -> {
					if (!shell.isDisposed())
						show(shell, topic);
				});
			}
		};
		display.addFilter(SWT.KeyDown, f1);
		shell.addDisposeListener(e -> display.removeFilter(SWT.KeyDown, f1));
	}

	/** all topics, from the help menu */
	public static void showAll(Shell parent, String topic) {
		new HelpDialog(parent, topic, true).open();
	}

	/** the topics in the language of DBGL, in English where there is no help in that language */
	public static List<Topic> topics() {
		SettingsService settings = SettingsService.getInstance();
		return topics(org.apache.commons.lang3.StringUtils.defaultIfBlank(settings.getValue("locale", "language"), "en"), settings.getValue("locale", "country"));
	}

	/** @param country for the languages DBGL has in two forms (pt_BR, zh_TW), may be blank */
	public static List<Topic> topics(String language, String country) {
		List<Topic> result = new ArrayList<>(topics(read("help", language, country)));
		java.text.Collator collator = java.text.Collator.getInstance(java.util.Locale.of(language, org.apache.commons.lang3.StringUtils.defaultString(country)));
		result.sort((a, b) -> collator.compare(a.title(), b.title()));
		for (String guide: new String[] {"win3guide", "win9xguide"}) {
			String text = read(guide, language, country);
			result.add(new Topic(guide, titleOf(text), text));
		}
		return result;
	}

	public static List<Topic> topics(String help) {
		List<Topic> result = new ArrayList<>();
		Matcher m = ID.matcher(help);
		String id = null;
		int from = 0;
		while (m.find()) {
			if (id != null)
				result.add(topic(id, help.substring(from, m.start())));
			id = m.group(1);
			from = m.end();
		}
		if (id != null)
			result.add(topic(id, help.substring(from)));
		return result;
	}

	private static Topic topic(String id, String text) {
		return new Topic(id, titleOf(text), text.strip());
	}

	private static String titleOf(String text) {
		return text.strip().split("\\R", 2)[0].strip();
	}

	private static String read(String name, String language, String country) {
		for (String l: new String[] {language + '_' + country, language, "en"}) {
			String text = readIn(name, l);
			if (!text.isEmpty())
				return text;
		}
		return "";
	}

	private static String readIn(String name, String language) {
		String path = "doc/" + name + "_" + language + ".txt";
		try (java.io.InputStream in = HelpDialog.class.getClassLoader().getResourceAsStream(path)) {
			return in == null ? "": new String(in.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			return "";
		}
	}

	@Override
	protected org.eclipse.swt.graphics.Point firstSize() {
		return new org.eclipse.swt.graphics.Point(820, 560);
	}

	/** beside the window it is about, where the screen has room for it: right, else left, else as far to the right as it goes */
	@Override
	protected void placeShell() {
		super.placeShell();
		if (((shellStyle_ & SWT.APPLICATION_MODAL) != 0) || (settings_.hasValue("gui", "helpdialog_left") && settings_.hasValue("gui", "helpdialog_top")))
			return;
		org.eclipse.swt.graphics.Rectangle about = getParent().getBounds(), area = getParent().getMonitor().getClientArea();
		org.eclipse.swt.graphics.Point size = shell_.getSize();
		shell_.setLocation(beside(about, size, area), Math.max(area.y, Math.min(about.y, area.y + area.height - size.y)));
	}

	static int beside(org.eclipse.swt.graphics.Rectangle about, org.eclipse.swt.graphics.Point size, org.eclipse.swt.graphics.Rectangle area) {
		int right = about.x + about.width + 4, left = about.x - size.x - 4, last = area.x + area.width - size.x;
		return right <= last ? right: left >= area.x ? left: Math.max(area.x, last);
	}

	@Override
	protected void onShellCreated() {
		contents_.setLayout(new GridLayout(1, false));
		SashForm sash = createSashForm(contents_, 1);
		list_ = new org.eclipse.swt.widgets.List(sash, SWT.SINGLE | SWT.BORDER | SWT.V_SCROLL | SWT.H_SCROLL);
		for (Topic t: topics_)
			list_.add(directed(t.title()));
		right_ = new Composite(sash, SWT.NONE);
		GridLayout layout = new GridLayout(1, false);
		layout.marginWidth = layout.marginHeight = 0;
		right_.setLayout(layout);
		sash.setWeights(30, 70);
		list_.addListener(SWT.Selection, e -> showSelected());
		createOkButton(closeShellAdapter);
		okButton_.setText(text_.get("button.close"));
		okCancelButtons_.setLayoutData(new GridData(SWT.END, SWT.FILL, true, false));
		select(first_);
	}

	private void select(String topic) {
		int at = 0;
		for (int i = 0; i < topics_.size(); i++)
			if (topics_.get(i).id().equals(topic))
				at = i;
		list_.select(at);
		showSelected();
		// where it is out of sight in the list, once the list has its size
		shell_.getDisplay().asyncExec(() -> {
			if (!list_.isDisposed())
				list_.showSelection();
		});
	}

	private void showSelected() {
		int i = list_.getSelectionIndex();
		if (i < 0)
			return;
		for (org.eclipse.swt.widgets.Control c: right_.getChildren())
			c.dispose();
		createDocument(right_, topics_.get(i).text());
		org.dbgl.gui.controls.DarkTheme.apply(right_);
		right_.layout(true, true);
	}
}
