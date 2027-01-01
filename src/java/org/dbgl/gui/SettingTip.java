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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;


/**
 * alpha 60: the tooltip of a DOSBox setting in parts, so that it can be shown with some formatting: the name the setting has in
 * the configuration of DOSBox (never translated) with its section and the English name DBGL has for it, the explanation, and a
 * last line (the default value).
 *
 * @param section the section in the configuration, without brackets
 * @param item the name of the setting in the configuration
 * @param english the English name in DBGL, null if the shown one already is, or says nothing more than the name of the setting
 * @param body the explanation, may be null
 * @param footer the last line, may be null
 */
public record SettingTip(String section, String item, String english, String body, String footer) {

	/** a line of the explanation: the first "bold" characters are a value one can set; indented: belongs to a value */
	public record Line(String text, int bold, boolean indented) {
	}

	private static final String TOKEN = "(?:<[^<>\\n]{1,30}>|-[0-9]+|[A-Za-z0-9_][A-Za-z0-9_.+%/-]*)";
	private static final String QUOTED = "(?:'[^'\\n]{1,30}'|\"[^\"\\n]{1,30}\"|" + TOKEN + ")";
	/** "auto: ...", "sc55, sc55mk2: ...", "'auto': ...", "<value>: ..." */
	private static final Pattern VALUE_COLON = Pattern.compile("(?:- )?(" + QUOTED + "(?:, ?" + QUOTED + "){0,5}) ?:(?= |$)");
	/** "Coarse = 1, ...", "animation=<value>: ..."; "none=Do nothing" (only what is in front of it is the value) */
	private static final Pattern VALUE_IS = Pattern.compile("(?:- )?(" + TOKEN + " ?= ?(?:-?[0-9][0-9.]*|<[^<>\\n]{1,30}>))(?=[ ,.:]|$)");
	private static final Pattern VALUE_BEFORE_IS = Pattern.compile("(?:- )?([a-z0-9_][a-z0-9_.+-]*) ?= ?(?=[A-Za-z])");
	/** a table of DOSBox-X: "std33.3   33.333MHz ..." */
	private static final Pattern VALUE_COLUMN = Pattern.compile("(<[^<>\\n]{1,30}>|[a-z0-9][A-Za-z0-9_.+/-]*[A-Za-z0-9]|[0-9])(?:\\t| {2,})\\s*\\S");
	/** "Possible values: ...", "WARNING: ...": always a line of its own */
	private static final Pattern LABEL = Pattern.compile("\\p{Lu}[^:.,]{1,24}: ");
	private static final int WRAPPED_FROM = 60;

	/** a tooltip of anything else in DBGL laid out the same way: what it is about, and the explanation */
	public static SettingTip titled(String title, String body) {
		return new SettingTip(null, clean(title.replaceAll("(?:\\.\\.\\.|\u2026)$", "")), null, body, null);
	}

	/** the settings that work differently since DOSBox Staging 0.83, and the text of DBGL for them there */
	private static final java.util.Map<String, String> STAGING_083_TEXTS = java.util.Map.of("window_size", "dialog.template.windowsize.tooltip", "fullscreen_mode", "dialog.template.fullscreenmode.tooltip",
		"vsync", "dialog.template.vsync83.tooltip", "presentation_mode", "dialog.template.presentation83.tooltip");

	/** the key of DBGL's text for this setting in DOSBox Staging 0.83 and later, null: the usual text is right there, too */
	public static String staging083Text(String item) {
		return STAGING_083_TEXTS.get(item);
	}

	/**
	 * the explanation as it is right for the DOSBox version chosen: "on" and "off" where that version has these instead of "true"
	 * and "false" (and the other way round), the name of the DOSBox it is, and the explanation of that DOSBox itself where the
	 * one of DBGL is about values that version does not have.
	 *
	 * @param values the only values the version allows, null: not known, or others are possible, too
	 * @param value what the version has for this setting in its configuration
	 * @param help what the version says about the setting in its configuration, null: not known, or not to be used
	 * @param family how the DOSBox is called, as far as DBGL's texts name it: "DOSBox-X", "DOSBox Staging" or "DOSBox"
	 */
	public static String forVersion(String body, java.util.Collection<String> values, String value, String help, String family) {
		if (StringUtils.isBlank(body))
			return body;
		boolean onOff = "on".equals(value) || "off".equals(value) || ((values != null) && values.contains("on") && !values.contains("true"));
		boolean trueFalse = "true".equals(value) || "false".equals(value) || ((values != null) && values.contains("true") && !values.contains("on"));
		String result = body;
		if (onOff && !trueFalse)
			result = result.replaceAll("(?<![\\w.-])true(?![\\w-])", "on").replaceAll("(?<![\\w.-])false(?![\\w-])", "off");
		else if (trueFalse && !onOff)
			result = result.replaceAll("(?<=['\"=])on(?=['\"])|(?m)(?<=^)on(?=: )", "true").replaceAll("(?<=['\"=])off(?=['\"])|(?m)(?<=^)off(?=: )", "false");
		if ((values != null) && StringUtils.isNotBlank(help)) {
			for (Line line: lines(result)) {
				String named = line.text().substring(0, line.bold()).replaceAll("^- ", "");
				if (named.isEmpty() || named.contains("=") || named.contains("<"))
					continue;
				for (String v: named.replaceAll("['\"]", "").split("[,/] ?"))
					if (!values.contains(v))
						return help;
			}
		}
		if (!"DOSBox-X".equals(family))
			result = result.replace("DOSBox-X", "DOSBox");
		if (!"DOSBox Staging".equals(family))
			result = result.replace("DOSBox Staging", "DOSBox");
		return result;
	}

	/** the first line without the English name: what somebody would look for in the configuration */
	public String name() {
		return section == null ? item: item + "   [" + section + "]";
	}

	public String heading() {
		return name() + (StringUtils.isBlank(english) ? "": "   " + english);
	}

	/** the whole tooltip without formatting, as the operating system shows it */
	public String plain() {
		return heading() + (StringUtils.isBlank(body) ? "": "\n\n" + body.strip()) + (StringUtils.isBlank(footer) ? "": "\n\n" + footer);
	}

	/** the English name if it tells something: not in an English DBGL, not where it is the same as what is shown anyway */
	public static String english(String english, String shown, String item) {
		String e = clean(english);
		return e.isEmpty() || e.equalsIgnoreCase(clean(shown)) || letters(e).equals(letters(item)) ? null: e;
	}

	private static String clean(String s) {
		return org.apache.commons.lang3.Strings.CS.removeEnd(StringUtils.defaultString(s).replace("&", "").strip(), ":").strip();
	}

	private static String letters(String s) {
		return StringUtils.defaultString(s).toLowerCase(java.util.Locale.ROOT).replaceAll("[ _.-]", "");
	}

	/** the explanation, one entry for each paragraph; lines that were only broken for their length are put together again */
	public List<Line> lines() {
		return lines(body);
	}

	public static List<Line> lines(String body) {
		List<Line> result = new ArrayList<>();
		if (StringUtils.isBlank(body))
			return result;
		String before = null; // the line before this one, as it was written
		for (String raw: body.strip().split("\\R")) {
			String text = raw.strip().replaceAll("\\s{2,}", " ");
			if (text.isEmpty()) {
				before = null;
				continue;
			}
			int bold = valueLength(text);
			if (bold == 0) {
				Matcher column = VALUE_COLUMN.matcher(raw.strip());
				if (column.lookingAt())
					bold = column.end(1);
			}
			if ((bold > 0) && (before != null) && text.endsWith(":") && (bold + 1 >= text.length()) && (".:!?".indexOf(before.charAt(before.length() - 1)) < 0))
				bold = 0; // the last word of a sentence that went on in this line ("... Possible" / "values:")
			Line last = result.isEmpty() ? null: result.get(result.size() - 1);
			boolean inValue = (last != null) && ((last.bold() > 0) || last.indented());
			boolean deep = raw.startsWith("   ") || raw.startsWith("\t");
			if ((bold == 0) && (before != null) && !text.startsWith("- ") && !text.startsWith("* ") && continues(before, text, deep && inValue)) {
				result.set(result.size() - 1, new Line(last.text() + ' ' + text, last.bold(), last.indented()));
			} else {
				result.add(new Line(text, bold, (bold == 0) && inValue && deep));
			}
			before = text;
		}
		return result;
	}

	private static boolean continues(String before, String text, boolean deepInValue) {
		if (deepInValue)
			return true;
		char end = before.charAt(before.length() - 1);
		if (".:!?".indexOf(end) >= 0)
			return false;
		if (LABEL.matcher(text).lookingAt())
			return false;
		return Character.isLowerCase(text.codePointAt(0)) || (before.length() >= WRAPPED_FROM);
	}

	/** how many characters at the start of a line are a value (0: none; when in doubt none) */
	static int valueLength(String text) {
		Matcher is = VALUE_IS.matcher(text);
		if (is.lookingAt())
			return is.end(1);
		Matcher before = VALUE_BEFORE_IS.matcher(text);
		if (before.lookingAt())
			return before.end(1);
		Matcher m = VALUE_COLON.matcher(text);
		if (!m.lookingAt())
			return 0;
		// a word with a capital letter is the start of a sentence ("Note: ...", "Hinweis: ..."), not a value
		for (String t: m.group(1).split(", ?"))
			if (Character.isUpperCase(t.charAt(0)))
				return 0;
		return m.end(1);
	}
}
