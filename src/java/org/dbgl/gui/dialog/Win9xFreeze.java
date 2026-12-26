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

import java.io.File;
import java.util.List;
import org.dbgl.gui.controls.BusyTask;
import org.dbgl.gui.controls.Mess_;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.service.ITextService;
import org.dbgl.service.TextService;
import org.dbgl.util.ExecuteUtils;
import org.dbgl.util.Win9xSetup;
import org.eclipse.swt.widgets.Shell;


/**
 * Alpha 59: a Windows 95/98 is write-protected, with the questions before: from its own menu, for its first game, and before a
 * game is made anew on an unlocked one.
 */
final class Win9xFreeze {

	private Win9xFreeze() {
	}

	/** whether no DOSBox runs, or the user goes on all the same: a Windows that runs is not finished with its hard disk */
	static boolean notRunning(Shell shell, List<DosboxVersion> versions) {
		return !ExecuteUtils.anyDosboxRunning(versions.stream().map(DosboxVersion::getCanonicalExecutable).toList()) || Mess_.on(shell).key("dialog.win9xfreeze.running").confirm();
	}

	/** @return whether the Windows is write-protected now; not if the user did not want it, or it failed (said then) */
	static boolean freeze(Shell shell, File base) {
		ITextService text = TextService.getInstance();
		if (!Mess_.on(shell).key("dialog.win9xgame.freeze").confirm())
			return false;
		// not shut down: every game would begin with ScanDisk, and what Windows had not written yet would be missing in all of them
		if (!Win9xSetup.wasShutDown(base) && !Mess_.on(shell).key("dialog.win9xfreeze.notshutdown").confirm())
			return false;
		try {
			BusyTask.runToEnd(shell, text.get("dialog.win9xgame.freezing"), () -> Win9xSetup.freeze(base));
			return true;
		} catch (Exception e) {
			Mess_.on(shell).exception(e).warning();
			return false;
		}
	}
}
