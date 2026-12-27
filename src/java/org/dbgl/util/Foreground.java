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


/**
 * Alpha 59, Windows: only the program the user works with may bring a window to the front. A shortcut starts "dbgl --run", which
 * hands the start over to the DBGL that is open: the DOSBox started by that one came up behind other windows. The "--run" is the
 * program just started by the user, so it can pass this right on.
 */
public final class Foreground {

	private static final int ASFW_ANY = -1;

	private Foreground() {
	}

	/** until the next key or click any program may come to the front; nothing happens on other systems */
	public static void passOn() {
		if (!SystemUtils.IS_WINDOWS)
			return;
		try {
			Class.forName("org.eclipse.swt.internal.win32.OS").getMethod("AllowSetForegroundWindow", int.class).invoke(null, ASFW_ANY);
		} catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
			// then as before
		}
	}
}
