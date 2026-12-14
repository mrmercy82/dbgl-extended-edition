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
import java.nio.charset.Charset;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.dbgl.constants.Constants;


/**
 * alpha 57: the entry of the Windows installer (src/installer/dbgl-ee.iss) under "Apps" in the Windows settings. After an update
 * with one click its version would stay the one of the setup, and winget would go on offering that update; so DBGL, installed by
 * the setup, sets it to its own version when started. Only for the user (HKCU, as the setup installs), only if the entry belongs
 * to this installation (its folder is the folder of this DBGL), in the background; nothing happens if anything is not as expected.
 */
public final class WindowsSetupEntry {

	/** as AppId in dbgl-ee.iss (and APP_ID in tools/mkinstaller.py), with the "_is1" Inno Setup adds */
	static final String KEY = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\{DD5E3EB1-B99A-45C1-B2E7-6DE716B93917}_is1";

	private WindowsSetupEntry() {
	}

	public static void refreshInBackground() {
		if (!SystemUtils.IS_WINDOWS)
			return;
		Thread t = new Thread(() -> {
			try {
				refresh();
			} catch (Exception | LinkageError e) {
				// not installed by the setup, or no reg.exe: nothing to do
			}
		}, "setup-entry");
		t.setDaemon(true);
		t.start();
	}

	static void refresh() throws Exception {
		String location = query("InstallLocation");
		if (location == null)
			return;
		File here = new File(WindowsSetupEntry.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getParentFile();
		if (!new File(location).getCanonicalFile().equals(here.getCanonicalFile()))
			return;
		String version = numericVersion(Constants.PROGRAM_VERSION);
		if (version != null && !version.equals(query("DisplayVersion")))
			run(List.of("reg", "add", KEY, "/v", "DisplayVersion", "/t", "REG_SZ", "/d", version, "/f"));
	}

	/** "0.101alpha57" -> "0.101.57" as tools/mkinstaller.py numbers it (beta +200, rc +400, the release .999); null if unknown */
	public static String numericVersion(String v) {
		Matcher m = Pattern.compile("(\\d+\\.\\d+)(?:(alpha|beta|rc)(\\d+))?").matcher(v == null ? "": v.trim());
		if (!m.matches())
			return null;
		if (m.group(2) == null)
			return m.group(1) + ".999";
		int base = switch (m.group(2)) {
			case "beta" -> 200;
			case "rc" -> 400;
			default -> 0;
		};
		return m.group(1) + '.' + (base + Integer.parseInt(m.group(3)));
	}

	/** the value of a REG_SZ in KEY from the output of "reg query", or null */
	public static String value(String regOutput, String name) {
		Matcher m = Pattern.compile("^\\s+" + Pattern.quote(name) + "\\s+REG_\\w+\\s+(.*?)\\s*$", Pattern.MULTILINE).matcher(regOutput);
		return m.find() ? m.group(1): null;
	}

	private static String query(String name) throws Exception {
		String out = run(List.of("reg", "query", KEY, "/v", name));
		return out == null ? null: value(out, name);
	}

	private static String run(List<String> cmd) throws Exception {
		Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
		byte[] out = p.getInputStream().readAllBytes();
		if (!p.waitFor(10, TimeUnit.SECONDS) || p.exitValue() != 0)
			return null;
		return new String(out, Charset.defaultCharset());
	}
}
