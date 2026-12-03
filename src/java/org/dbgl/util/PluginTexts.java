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
package org.dbgl.util;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;


/**
 * alpha 55: the language files in plugins/i18n go before the ones in dbgl.jar (so that texts can be adapted). Left there from
 * an earlier version they show old texts, without anyone noticing why. This tells whether the files there differ from the
 * ones that came with this version, and puts them aside on request.
 */
public final class PluginTexts {

	public static final String DIR = "plugins/i18n", BUNDLE = "MessagesBundle";

	private PluginTexts() {
	}

	/**
	 * @param changed texts of the language in use that read differently in plugins/i18n
	 * @param missing texts of the language in use that are not in plugins/i18n (the ones of dbgl.jar are shown)
	 * @param files   all files there that dbgl.jar has too, of any language and also the ones that do not differ: put aside
	 *                together. With only the differing ones moved, a German file gone and the general one (the same as in
	 *                dbgl.jar) left, DBGL read the general one from the folder - English for everything.
	 */
	public record Difference(int changed, int missing, List<File> files) {
	}

	/** the names of the files a locale reads, the general one first */
	public static List<String> chain(Locale locale) {
		List<String> names = new ArrayList<>(List.of(BUNDLE + ".properties"));
		String l = locale.getLanguage(), c = locale.getCountry(), v = locale.getVariant();
		if (!l.isEmpty()) {
			names.add(BUNDLE + "_" + l + ".properties");
			if (!c.isEmpty() || !v.isEmpty())
				names.add(BUNDLE + "_" + l + "_" + c + ".properties");
			if (!v.isEmpty())
				names.add(BUNDLE + "_" + l + "_" + c + "_" + v + ".properties");
		}
		return names;
	}

	private static Properties load(Reader reader) throws IOException {
		Properties p = new Properties();
		p.load(reader);
		return p;
	}

	/** @return how the files of a folder differ from the ones in dbgl.jar; null if the ones the locale reads are the same */
	public static Difference check(File dir, Locale locale) {
		File[] list = dir.listFiles((d, name) -> name.startsWith(BUNDLE) && name.endsWith(".properties"));
		if ((list == null) || (list.length == 0))
			return null;
		java.util.Arrays.sort(list);
		Set<String> inUse = new HashSet<>(chain(locale));
		int changed = 0, missing = 0;
		List<File> files = new ArrayList<>();
		for (File f: list) {
			try (InputStream in = PluginTexts.class.getClassLoader().getResourceAsStream("i18n/" + f.getName())) {
				if (in == null)
					continue; // a language of the user's own: nothing to compare it with
				Properties shipped = load(new InputStreamReader(in, StandardCharsets.UTF_8)), there;
				try (Reader r = Files.newBufferedReader(f.toPath(), StandardCharsets.UTF_8)) {
					there = load(r);
				}
				int c = 0, m = 0;
				for (String key: shipped.stringPropertyNames()) {
					String value = there.getProperty(key);
					if (value == null)
						m++;
					else if (!value.strip().equals(shipped.getProperty(key).strip()))
						c++; // (blanks at the end of a text do not count: the build takes them off the files in dbgl.jar - with them
								// counted, the very files of this version were told as differing, test 39)
				}
				files.add(f);
				if (inUse.contains(f.getName())) {
					changed += c;
					missing += m;
				}
			} catch (IOException | RuntimeException e) {
				// not readable: left alone
			}
		}
		return changed + missing == 0 ? null: new Difference(changed, missing, files);
	}

	/** where the files are put aside: next to the folder, "i18n-old-STAMP" */
	public static File asideDir(File dir, String stamp) {
		return new File(dir.getAbsoluteFile().getParentFile(), dir.getName() + "-old-" + stamp);
	}

	/** the files dbgl.jar has too moved aside (nothing is deleted; files of languages dbgl.jar does not have stay) */
	public static File setAside(File dir, Difference difference, String stamp) throws IOException {
		File aside = asideDir(dir, stamp);
		Files.createDirectories(aside.toPath());
		for (File f: difference.files())
			Files.move(f.toPath(), new File(aside, f.getName()).toPath());
		return aside;
	}
}
