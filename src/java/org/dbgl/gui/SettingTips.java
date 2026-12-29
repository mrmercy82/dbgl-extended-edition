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
package org.dbgl.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.apache.commons.lang3.StringUtils;
import org.dbgl.gui.controls.Label_;
import org.dbgl.service.ITextService;
import org.dbgl.service.SettingsService;
import org.dbgl.service.TextService;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.StyleRange;
import org.eclipse.swt.custom.StyledText;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;


/** alpha 60: the tooltips of the DOSBox settings (see {@link SettingTip}) on the controls, and how they look */
public final class SettingTips {

	private static final String TIP = "dbgl.settingtip";
	private static final String OWN = "dbgl.settingtip.own";
	private static final int INDENT = 14, GAP = 6, SMALL_GAP = 2;

	private static ITextService english_;

	private SettingTips() {
	}

	public static void set(Control control, SettingTip tip) {
		control.setData(TIP, tip);
		control.setToolTipText(tip.plain());
	}

	/** alpha 60: the explanation of a button or a box laid out like that of a setting, below its own text */
	public static void set(org.eclipse.swt.widgets.Button button, String body) {
		set(button, SettingTip.titled(button.getText(), body));
	}

	public static SettingTip of(Control control) {
		return control.getData(TIP) instanceof SettingTip t ? t: null;
	}

	/** the tooltip a control had before it got the one with the name of the setting */
	public static String ownText(Control control) {
		if (!(control.getData(OWN) instanceof String)) {
			String own = StringUtils.defaultString(LongToolTips.textOf(control));
			control.setData(OWN, own);
		}
		return (String)control.getData(OWN);
	}

	/**
	 * the English name of a setting, from the English texts of DBGL; null if DBGL is in English, or if it says no more than the
	 * name in the configuration
	 */
	public static String english(Label label, String otherKey, String item) {
		String key = otherKey != null ? otherKey: label.getData(Label_.TEXT_KEY) instanceof String s ? s: null;
		if ((key == null) || "en".equals(SettingsService.getInstance().getValue("locale", "language")))
			return null;
		if (english_ == null)
			english_ = TextService.of(Locale.ENGLISH);
		return SettingTip.english(english_.get(key), otherKey != null ? null: label.getText(), item);
	}

	/** what DBGL's texts call the DOSBox of this version */
	public static String family(org.dbgl.model.aggregate.DosboxVersion version) {
		String family = version.getFamily();
		return "DOSBox Staging".equalsIgnoreCase(family) ? "DOSBox Staging": "DOSBox-X".equalsIgnoreCase(family) ? "DOSBox-X": "DOSBox";
	}

	static StyledText show(Shell shell, SettingTip tip) {
		Display display = shell.getDisplay();
		Color back = display.getSystemColor(SWT.COLOR_INFO_BACKGROUND), fore = display.getSystemColor(SWT.COLOR_INFO_FOREGROUND);
		Color dim = new Color(mix(fore.getRGB(), back.getRGB()));

		StringBuilder text = new StringBuilder(tip.heading());
		List<StyleRange> styles = new ArrayList<>();
		styles.add(new StyleRange(0, tip.item().length(), null, null, SWT.BOLD));
		styles.add(new StyleRange(tip.item().length(), text.length() - tip.item().length(), dim, null));
		List<SettingTip.Line> lines = tip.lines();
		for (SettingTip.Line line: lines) {
			text.append('\n');
			if (line.bold() > 0)
				styles.add(new StyleRange(text.length(), line.bold(), null, null, SWT.BOLD));
			text.append(line.text());
		}
		if (StringUtils.isNotBlank(tip.footer())) {
			text.append('\n');
			styles.add(new StyleRange(text.length(), tip.footer().length(), dim, null));
			text.append(tip.footer());
		}

		StyledText widget = new StyledText(shell, SWT.WRAP | SWT.READ_ONLY);
		widget.setBackground(back);
		widget.setForeground(fore);
		widget.setCaret(null);
		widget.setText(text.toString());
		widget.setStyleRanges(styles.toArray(StyleRange[]::new));
		for (int i = 0; i < lines.size(); i++) {
			boolean value = lines.get(i).bold() > 0, indented = value || lines.get(i).indented() || item(lines.get(i));
			if (indented) {
				widget.setLineIndent(i + 1, 1, INDENT);
				widget.setLineWrapIndent(i + 1, 1, 2 * INDENT);
			}
			boolean before = (i > 0) && ((lines.get(i - 1).bold() > 0) || lines.get(i - 1).indented() || item(lines.get(i - 1)));
			widget.setLineVerticalIndent(i + 1, (i == 0) || (before != indented) ? GAP: SMALL_GAP);
		}
		if (StringUtils.isNotBlank(tip.footer()))
			widget.setLineVerticalIndent(lines.size() + 1, GAP);
		return widget;
	}

	/** a line of a list */
	private static boolean item(SettingTip.Line line) {
		return line.text().startsWith("- ");
	}

	/** how high the text is at that width; computeSize leaves out the gaps between the lines */
	static int height(StyledText widget, int width) {
		widget.setSize(width, widget.computeSize(width, SWT.DEFAULT).y);
		return widget.getLinePixel(widget.getLineCount()) - widget.getLinePixel(0);
	}

	/** readable, but less than the text: two parts of its colour, one of the background */
	private static RGB mix(RGB fore, RGB back) {
		return new RGB(((2 * fore.red) + back.red) / 3, ((2 * fore.green) + back.green) / 3, ((2 * fore.blue) + back.blue) / 3);
	}
}
