/*
 *  Copyright (C) 2006-2025  Ronald Blankendaal
 *  Modified for the DBGL Extended Edition by mrmercy82 (with the help of AI)
 *  since 2026-11-07. Changes and their dates: CHANGELOG-en.txt, CHANGELOG-de.txt.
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

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.dbgl.service.TextService;
import org.dbgl.util.StringRelatedUtils;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CTabItem;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.MessageBox;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.TreeItem;


public class Mess_ {

	private Mess_() {
	}

	public static Builder on(Shell shell) {
		return new Builder(shell);
	}

	public static final class Builder {
		private Shell shell_;
		private int style_ = SWT.APPLICATION_MODAL | SWT.ICON_INFORMATION | SWT.OK;
		private PrintStream printStream_ = System.out;
		private String title_ = TextService.getInstance().get("general.information");
		private List<String> messages_ = new ArrayList<>();
		private Exception exception_;
		private Control control_;
		private CTabItem tabItem_;
		private TreeItem treeItem_;

		public Builder(Shell shell) {
			shell_ = shell;
		}

		public Builder txt(String txt) {
			messages_.add(spaced(txt)); // alpha 55: every message in paragraphs, see spaced
			return this;
		}

		public Builder key(String key) {
			return txt(TextService.getInstance().get(key));
		}

		private static final String SENTENCE_END = ".:?!\u3002\uff1a\uff1f\uff01\u061f", QUESTION_END = "?\uff1f\u061f", CLOSING = ")\"\u201d\u201c\u00bb\u2019\u300d\u300f";

		private static boolean listItem(String line) {
			return line.strip().matches("([-+*\u2022\u2013]|\\d{1,2}[.)]) .*");
		}

		private static boolean endsSentence(String line) {
			String l = line.stripTrailing();
			while (!l.isEmpty() && (CLOSING.indexOf(l.charAt(l.length() - 1)) >= 0))
				l = l.substring(0, l.length() - 1);
			return !l.isEmpty() && (SENTENCE_END.indexOf(l.charAt(l.length() - 1)) >= 0);
		}

		private static boolean question(String text) {
			String t = text.strip();
			if (t.isEmpty())
				return false;
			char last = t.charAt(t.length() - 1);
			// the Greek question mark is the semicolon
			return (QUESTION_END.indexOf(last) >= 0) || ((last == ';') && t.codePoints().anyMatch(c -> (c >= 0x370) && (c <= 0x3ff)));
		}

		/**
		 * alpha 55, asked for: the texts of the message boxes read cramped - one block, the path or the question in the middle
		 * of it. Instead of rewriting some hundred texts in 19 languages, every message is set in paragraphs here, by two rules:
		 * <ol>
		 * <li>a line break after a line that ends a sentence or announces something ("...:" before a path or a list) becomes a
		 * blank line. The lines of a list stay together.</li>
		 * <li>the question a longer text ends with gets a paragraph of its own.</li>
		 * </ol>
		 * A text that has its paragraphs already comes out as it is; short texts are not touched.
		 */
		public static String spaced(String text) {
			if ((text == null) || text.isEmpty())
				return text;
			String[] lines = text.split("\n", -1);
			StringBuilder result = new StringBuilder(text.length() + 16);
			for (int i = 0; i < lines.length; i++) {
				result.append(lines[i]);
				if (i == lines.length - 1)
					break;
				result.append('\n');
				String next = lines[i + 1];
				if (!lines[i].isBlank() && !next.isBlank() && endsSentence(lines[i]) && !(listItem(lines[i]) && listItem(next)))
					result.append('\n');
			}
			// the closing question of the last paragraph
			int para = result.lastIndexOf("\n\n");
			String last = result.substring(para < 0 ? 0: para + 2);
			if (question(last) && (last.indexOf('\n') < 0)) {
				String ends = ".!:\u3002\uff01\uff1a";
				for (int i = last.length() - 2; i > 0; i--) {
					char c = last.charAt(i);
					if (ends.indexOf(c) < 0)
						continue;
					boolean wide = c >= 0x3000; // no blank follows a full stop in Chinese
					if (!wide && !Character.isWhitespace(last.charAt(i + 1)))
						continue; // "3.x", "D:\\", "file.txt"
					if ((c == '.') && Character.isLetter(last.charAt(i - 1)) && ((i == 1) || !Character.isLetterOrDigit(last.charAt(i - 2))))
						continue; // an abbreviation: "z. B.", "e. g."
					String before = last.substring(0, i + 1), after = last.substring(i + 1).strip();
					if ((before.length() >= 60) && (after.length() >= 3)) {
						result.setLength(para < 0 ? 0: para + 2);
						result.append(before).append("\n\n").append(after);
					}
					break; // the last end of a sentence decides
				}
			}
			return result.toString();
		}

		public Builder key(String key, String param) {
			return txt(TextService.getInstance().get(key, param));
		}

		public Builder key(String key, Object[] objs) {
			return txt(TextService.getInstance().get(key, objs));
		}

		public Builder exception(Exception e) {
			exception_ = e;
			return this;
		}

		public Builder bind(Control control) {
			if (control_ == null)
				control_ = control;
			return this;
		}

		public Builder bind(Control control, CTabItem tabItem) {
			if (control_ == null) {
				control_ = control;
				tabItem_ = tabItem;
			}
			return this;
		}
		
		public Builder bind(Control control, TreeItem treeItem) {
			if (control_ == null) {
				control_ = control;
				treeItem_ = treeItem;
			}
			return this;
		}

		public int display() {
			String msg = StringRelatedUtils.stringArrayToString(messages_.toArray(new String[messages_.size()]), StringUtils.LF);
			if (StringUtils.isBlank(msg) && exception_ != null)
				msg += StringRelatedUtils.toString(exception_);

			printStream_.println(title_ + ": " + msg);
			if (exception_ != null)
				exception_.printStackTrace(printStream_);

			// alpha 48: the message box of the system stays light. Alpha 58: nor can it keep a list in shape (a line that wraps
			// continues below its dash), so a message with a list is shown in the dialog of DBGL's own in the light mode too
			if (shell_ != null && (DarkTheme.forced() || ListText.hasList(msg)))
				return darkBox(msg);
			if (shell_ != null) {
				// alpha 51: with no window of DBGL showing (e.g. a fatal error at startup), the message stays in front: else it could
				// go behind other windows, without a button in the taskbar, and DBGL kept running unseen
				int style = shell_.isVisible() ? style_: (style_ & ~SWT.APPLICATION_MODAL) | SWT.SYSTEM_MODAL;
				MessageBox messageBox = new MessageBox(shell_, style);
				messageBox.setText(title_);
				messageBox.setMessage(msg);
				return messageBox.open();
			}
			return SWT.NO;
		}

		public void warning() {
			style_ = SWT.APPLICATION_MODAL | SWT.ICON_WARNING | SWT.OK;
			title_ = TextService.getInstance().get("general.warning");
			printStream_ = System.err;
			display();
		}

		public void fatal() {
			style_ = SWT.APPLICATION_MODAL | SWT.ICON_ERROR | SWT.OK;
			title_ = TextService.getInstance().get("general.fatalerror");
			printStream_ = System.err;
			display();
		}

		public boolean confirm() {
			style_ = SWT.APPLICATION_MODAL | SWT.ICON_WARNING | SWT.YES | SWT.NO;
			title_ = TextService.getInstance().get("general.confirmation");
			return display() == SWT.YES;
		}

		/**
		 * alpha 49: a question with the buttons and the symbol of style (as for MessageBox: SWT.YES | SWT.NO | SWT.CANCEL ...) and a
		 * title of its own; dark in the dark mode, which the message box of the system is not
		 *
		 * @return the button chosen: SWT.YES, SWT.NO, SWT.OK or SWT.CANCEL
		 */
		public int choose(int style, String title) {
			style_ = SWT.APPLICATION_MODAL | style;
			title_ = title;
			return display();
		}

		private java.util.Map<Integer, String> labels_;
		private final java.util.Map<Integer, String> tips_ = new java.util.HashMap<>();

		/**
		 * alpha 55: tooltips for the buttons of {@link #choose(String, String, String, String)} - what each one does, where the
		 * text on the button is too short for it (e.g. how "Cancel and undo" differs from "Later"); one that is null has none
		 */
		public Builder tooltips(String yes, String no, String cancel) {
			if (yes != null)
				tips_.put(SWT.YES, yes);
			if (no != null)
				tips_.put(SWT.NO, no);
			if (cancel != null)
				tips_.put(SWT.CANCEL, cancel);
			return this;
		}

		/**
		 * alpha 55: a question whose buttons say what they do ("Finish now", "Cancel and undo", "Later") instead of Yes, No and
		 * Cancel; always in the dialog of DBGL's own (the message box of the system cannot name its buttons)
		 *
		 * @param yes, no, cancel the texts of the buttons; one that is null is left out
		 * @return SWT.YES, SWT.NO or SWT.CANCEL (also when the window is closed)
		 */
		public int choose(String title, String yes, String no, String cancel) {
			labels_ = new java.util.HashMap<>();
			style_ = SWT.APPLICATION_MODAL | SWT.ICON_QUESTION;
			if (yes != null) {
				labels_.put(SWT.YES, yes);
				style_ |= SWT.YES;
			}
			if (no != null) {
				labels_.put(SWT.NO, no);
				style_ |= SWT.NO;
			}
			if (third_ != null) {
				labels_.put(SWT.OK, third_);
				style_ |= SWT.OK;
			}
			if (cancel != null) {
				labels_.put(SWT.CANCEL, cancel);
				style_ |= SWT.CANCEL;
			}
			title_ = title;
			String msg = StringRelatedUtils.stringArrayToString(messages_.toArray(new String[messages_.size()]), StringUtils.LF);
			printStream_.println(title_ + ": " + msg);
			return shell_ == null ? SWT.CANCEL: darkBox(msg);
		}

		/** alpha 61: the same with a third choice before Cancel, @return SWT.OK for that one */
		public int choose(String title, String yes, String no, String third, String cancel) {
			third_ = third;
			return choose(title, yes, no, cancel);
		}

		private String third_;

		/** alpha 48: a question to be answered with OK (go on) or Cancel, e.g. after doing something outside DBGL */
		public boolean okCancel() {
			style_ = SWT.APPLICATION_MODAL | SWT.ICON_INFORMATION | SWT.OK | SWT.CANCEL;
			title_ = TextService.getInstance().get("general.confirmation");
			return display() == SWT.OK;
		}

		/** alpha 48: the message in a dialog of our own, in the colours of the dark mode; the buttons and their result as with MessageBox */
		private int darkBox(String msg) {
			org.eclipse.swt.widgets.Display display = shell_.getDisplay();
			// alpha 51: with no window of DBGL showing (e.g. a fatal error at startup), a window of its own, with a button in the taskbar
			// and in front of the others: as a dialog of the hidden window it could go behind them and could not be found again
			boolean alone = !shell_.isVisible();
			Shell dlg = alone ? new Shell(display, SWT.DIALOG_TRIM | SWT.ON_TOP): new Shell(shell_, SWT.DIALOG_TRIM | SWT.APPLICATION_MODAL);
			dlg.setText(title_);
			org.dbgl.gui.abstractdialog.BaseDialog.inheritWindowImage(dlg, shell_);
			boolean dark = DarkTheme.forced(); // alpha 55: this dialog is also used in the light mode (buttons with texts of their own)
			if (dark)
				dlg.setBackground(DarkTheme.dialogBackground);
			org.eclipse.swt.layout.GridLayout layout = new org.eclipse.swt.layout.GridLayout(2, false);
			layout.marginWidth = 16;
			layout.marginHeight = 14;
			layout.horizontalSpacing = 14;
			layout.verticalSpacing = 16;
			dlg.setLayout(layout);
			int iconStyle = style_ & (SWT.ICON_ERROR | SWT.ICON_WARNING | SWT.ICON_INFORMATION | SWT.ICON_QUESTION | SWT.ICON_WORKING);
			org.eclipse.swt.widgets.Label icon = new org.eclipse.swt.widgets.Label(dlg, SWT.NONE);
			icon.setImage(display.getSystemImage(iconStyle == 0 ? SWT.ICON_INFORMATION: iconStyle));
			icon.setLayoutData(new org.eclipse.swt.layout.GridData(SWT.BEGINNING, SWT.BEGINNING, false, false));
			org.eclipse.swt.layout.GridData textData = new org.eclipse.swt.layout.GridData(SWT.FILL, SWT.CENTER, true, false);
			if (ListText.hasList(msg)) { // alpha 58: a list keeps its shape when a line wraps
				org.eclipse.swt.custom.StyledText text = ListText.create(dlg, msg);
				textData.widthHint = Math.min(640, Math.max(260, ListText.widestLine(text)));
				text.setLayoutData(textData);
			} else {
				org.eclipse.swt.widgets.Label text = new org.eclipse.swt.widgets.Label(dlg, SWT.WRAP);
				text.setText(msg.replace("&", "&&"));
				textData.widthHint = Math.min(640, Math.max(260, text.computeSize(SWT.DEFAULT, SWT.DEFAULT).x)); // a usual sentence on one line
				text.setLayoutData(textData);
			}

			List<int[]> buttons = new ArrayList<>(); // result, text key index
			if ((style_ & SWT.YES) != 0)
				buttons.add(new int[] {SWT.YES});
			if ((style_ & SWT.NO) != 0)
				buttons.add(new int[] {SWT.NO});
			if ((style_ & SWT.OK) != 0)
				buttons.add(new int[] {SWT.OK});
			if ((style_ & SWT.CANCEL) != 0)
				buttons.add(new int[] {SWT.CANCEL});
			if (buttons.isEmpty())
				buttons.add(new int[] {SWT.OK});
			org.eclipse.swt.widgets.Composite row = new org.eclipse.swt.widgets.Composite(dlg, SWT.NONE);
			if (dark)
				row.setBackground(DarkTheme.dialogBackground);
			row.setLayoutData(new org.eclipse.swt.layout.GridData(SWT.END, SWT.END, true, false, 2, 1));
			org.eclipse.swt.layout.GridLayout rowLayout = new org.eclipse.swt.layout.GridLayout(buttons.size(), true);
			rowLayout.marginWidth = 0;
			rowLayout.marginHeight = 0;
			row.setLayout(rowLayout);
			int[] result = {(style_ & SWT.CANCEL) != 0 ? SWT.CANCEL: (style_ & SWT.NO) != 0 ? SWT.NO: SWT.OK}; // closing the window
			for (int[] b: buttons) {
				org.eclipse.swt.widgets.Button button = new org.eclipse.swt.widgets.Button(row, SWT.PUSH);
				String key = switch (b[0]) {
					case SWT.YES -> "button.yes";
					case SWT.NO -> "button.no";
					case SWT.CANCEL -> "button.cancel";
					default -> "button.ok";
				};
				button.setText((labels_ != null) && labels_.containsKey(b[0]) ? labels_.get(b[0]): TextService.getInstance().get(key));
				if (tips_.containsKey(b[0]))
					button.setToolTipText(tips_.get(b[0]));
				org.eclipse.swt.layout.GridData bd = new org.eclipse.swt.layout.GridData(SWT.FILL, SWT.CENTER, true, false);
				bd.widthHint = Math.max(90, button.computeSize(SWT.DEFAULT, SWT.DEFAULT).x + 16);
				button.setLayoutData(bd);
				button.addListener(SWT.Selection, e -> {
					result[0] = b[0];
					dlg.close();
				});
				if (b == buttons.get(0)) {
					dlg.setDefaultButton(button);
					button.setFocus(); // alpha 57: on Linux (GTK) the default button alone did not take Enter
				}
			}
			if (dark)
				DarkTheme.apply(dlg);
			dlg.pack();
			org.eclipse.swt.graphics.Rectangle area = alone ? display.getPrimaryMonitor().getClientArea(): shell_.getMonitor().getClientArea();
			org.eclipse.swt.graphics.Rectangle parent = alone ? area: shell_.getBounds();
			org.eclipse.swt.graphics.Point size = dlg.getSize();
			dlg.setLocation(Math.max(area.x, Math.min(parent.x + (parent.width - size.x) / 2, area.x + area.width - size.x)),
				Math.max(area.y, Math.min(parent.y + (parent.height - size.y) / 2, area.y + area.height - size.y)));
			dlg.open();
			if (alone)
				dlg.forceActive();
			while (!dlg.isDisposed())
				if (!display.readAndDispatch())
					display.sleep();
			return result[0];
		}

		/**
		 * Like {@link #confirm()}, but in a small dialog of its own that never wraps lines: the system message box (on Windows
		 * in particular) breaks long lines, which makes lists such as "title: old -> new" hard to read.
		 */
		public boolean confirmUnwrapped() {
			return confirmUnwrapped(null);
		}

		/** @param log shown below the question like a log (scrollable, can be selected and copied), e.g. what an undo changes */
		public boolean confirmUnwrapped(String log) {
			title_ = TextService.getInstance().get("general.confirmation");
			String msg = StringRelatedUtils.stringArrayToString(messages_.toArray(new String[messages_.size()]), StringUtils.LF);
			printStream_.println(title_ + ": " + msg);
			if (shell_ == null)
				return false;
			org.eclipse.swt.widgets.Display display = shell_.getDisplay();
			Shell dlg = new Shell(shell_, SWT.DIALOG_TRIM | SWT.APPLICATION_MODAL | (log != null ? SWT.RESIZE: SWT.NONE));
			dlg.setText(title_);
			org.dbgl.gui.abstractdialog.BaseDialog.inheritWindowImage(dlg, shell_);
			dlg.setLayout(new org.eclipse.swt.layout.GridLayout(2, false));
			org.eclipse.swt.widgets.Label icon = new org.eclipse.swt.widgets.Label(dlg, SWT.NONE);
			icon.setImage(display.getSystemImage(SWT.ICON_WARNING));
			icon.setLayoutData(new org.eclipse.swt.layout.GridData(SWT.BEGINNING, SWT.BEGINNING, false, false));
			org.eclipse.swt.widgets.Label text = new org.eclipse.swt.widgets.Label(dlg, SWT.NONE);
			text.setText(msg.replace("&", "&&"));
			org.eclipse.swt.layout.GridData textData = new org.eclipse.swt.layout.GridData(SWT.FILL, SWT.FILL, true, true);
			textData.horizontalIndent = 8;
			text.setLayoutData(textData);
			if (log != null) {
				textData.grabExcessVerticalSpace = false;
				org.eclipse.swt.widgets.Text logText = new org.eclipse.swt.widgets.Text(dlg, SWT.MULTI | SWT.READ_ONLY | SWT.BORDER | SWT.V_SCROLL | SWT.H_SCROLL);
				logText.setText(log.replace("\n", logText.getLineDelimiter()));
				org.eclipse.swt.layout.GridData logData = new org.eclipse.swt.layout.GridData(SWT.FILL, SWT.FILL, true, true, 2, 1);
				logData.widthHint = 720;
				logData.heightHint = 320;
				logText.setLayoutData(logData);
			}
			org.eclipse.swt.widgets.Composite buttons = new org.eclipse.swt.widgets.Composite(dlg, SWT.NONE);
			buttons.setLayoutData(new org.eclipse.swt.layout.GridData(SWT.END, SWT.END, true, false, 2, 1));
			buttons.setLayout(new org.eclipse.swt.layout.GridLayout(2, true));
			boolean[] yes = {false};
			for (boolean b: new boolean[] {true, false}) {
				org.eclipse.swt.widgets.Button button = new org.eclipse.swt.widgets.Button(buttons, SWT.PUSH);
				button.setText(TextService.getInstance().get(b ? "button.yes": "button.no"));
				org.eclipse.swt.layout.GridData bd = new org.eclipse.swt.layout.GridData(SWT.FILL, SWT.CENTER, true, false);
				bd.widthHint = Math.max(80, button.computeSize(SWT.DEFAULT, SWT.DEFAULT).x);
				button.setLayoutData(bd);
				button.addListener(SWT.Selection, e -> {
					yes[0] = b;
					dlg.close();
				});
				if (b)
					dlg.setDefaultButton(button);
			}
			if (DarkTheme.forced()) { // alpha 48
				dlg.setBackground(DarkTheme.dialogBackground);
				DarkTheme.apply(dlg);
			}
			dlg.pack();
			org.eclipse.swt.graphics.Rectangle area = shell_.getMonitor().getClientArea();
			org.eclipse.swt.graphics.Point size = dlg.getSize();
			size.x = Math.min(size.x, area.width);
			size.y = Math.min(size.y, area.height);
			dlg.setSize(size);
			org.eclipse.swt.graphics.Rectangle parent = shell_.getBounds();
			dlg.setLocation(Math.max(area.x, Math.min(parent.x + (parent.width - size.x) / 2, area.x + area.width - size.x)),
				Math.max(area.y, Math.min(parent.y + (parent.height - size.y) / 2, area.y + area.height - size.y)));
			dlg.open();
			while (!dlg.isDisposed())
				if (!display.readAndDispatch())
					display.sleep();
			return yes[0];
		}

		public boolean noErrors() {
			return messages_.isEmpty();
		}

		public boolean valid() {
			if (noErrors())
				return true;

			display();
			if (tabItem_ != null) {
				tabItem_.getParent().setSelection(tabItem_);
			} else if (treeItem_ != null) {
				Event evt = new Event();
				evt.item = treeItem_;
				treeItem_.getParent().setSelection(treeItem_);
				treeItem_.getParent().notifyListeners(SWT.Selection, evt);
			}
			control_.setFocus();
			return false;
		}
	}
}
