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
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import org.dbgl.gui.abstractdialog.SizeControlledButtonDialog;
import org.dbgl.gui.controls.Button_;
import org.dbgl.gui.controls.Mess_;
import org.dbgl.util.Win3x;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;


/**
 * Alpha 54: the INI files of the Windows 3.x a profile starts (SYSTEM.INI, WIN.INI, ...) to edit in DBGL. They are read and
 * written byte for byte as Windows wrote them (ISO-8859-1, its line ends); before saving, the file as it was goes next to it
 * as NAME.INI.dbgl-bak.
 */
public class Win3IniDialog extends SizeControlledButtonDialog<Boolean> {

	/** the files offered, in this order, if there */
	static final String[] FILES = {"WIN.INI", "SYSTEM.INI", "PROGMAN.INI", "CONTROL.INI"};
	static final String BACKUP = ".dbgl-bak";
	/** alpha 55: the file as it was before the first change by DBGL, never replaced */
	public static final String ORIGINAL = ".dbgl-orig";

	private final String profileTitle_;
	private final File windowsDir_;
	private final List<File> files_ = new ArrayList<>();
	private Combo choice_;
	private Text text_ini_;
	private Label status_;
	private int shown_ = -1;
	private String loaded_ = "";

	/** alpha 55: the folder over the Windows folder in the overlay of the profile (a shared Windows), or null */
	private final File over_;

	public Win3IniDialog(Shell parent, String profileTitle, File windowsDir) {
		this(parent, profileTitle, windowsDir, null);
	}

	/**
	 * alpha 55: with the overlay of the profile over the Windows folder: a file is shown as Windows sees it (the one of the
	 * overlay if there), and saved into the overlay - the shared Windows stays as it is
	 */
	public Win3IniDialog(Shell parent, String profileTitle, File windowsDir, File over) {
		super(parent, "win3inidialog");
		profileTitle_ = profileTitle;
		windowsDir_ = windowsDir;
		over_ = over;
		for (String name: FILES) {
			File own = over == null ? null: Win3x.file(over, name);
			File f = (own != null) && own.isFile() ? own: Win3x.file(windowsDir, name);
			if ((f != null) && f.isFile())
				files_.add(f);
		}
	}

	/**
	 * alpha 55: the file to change for a file of Windows: itself, or with an overlay its copy there (made now if it is not
	 * there yet: the folder of Windows is shared and stays as it is)
	 */
	public static File forWriting(File f, File over) throws IOException {
		if ((over == null) || org.dbgl.util.FilesUtils.samePath(f.getAbsoluteFile().getParentFile(), over))
			return f;
		Files.createDirectories(over.toPath());
		File copy = new File(over, f.getName().toUpperCase(java.util.Locale.ROOT));
		if (!copy.exists())
			Files.copy(f.toPath(), copy.toPath());
		return copy;
	}

	/** the INI files of Windows there are in that folder */
	public static List<String> filesIn(File windowsDir) {
		List<String> result = new ArrayList<>();
		for (String name: FILES) {
			File f = Win3x.file(windowsDir, name);
			if ((f != null) && f.isFile())
				result.add(f.getName());
		}
		return result;
	}

	@Override
	protected String getDialogTitle() {
		return text_.get("dialog.win3ini.title");
	}

	@Override
	protected String helpTopic() {
		return "win3ini";
	}

	@Override
	protected void onShellCreated() {
		contents_.setLayout(new GridLayout(2, false));
		Label info = new Label(contents_, SWT.WRAP);
		info.setText(text_.get("dialog.win3ini.info", new Object[] {profileTitle_, windowsDir_.getPath()})
				+ (over_ == null ? "": "\n" + text_.get("dialog.win3drivers.sharedshort")));
		GridData infoData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 2, 1);
		infoData.widthHint = 640;
		info.setLayoutData(infoData);

		new Label(contents_, SWT.NONE).setText(text_.get("dialog.win3ini.file"));
		choice_ = new Combo(contents_, SWT.READ_ONLY);
		for (File f: files_)
			choice_.add(f.getName());

		text_ini_ = new Text(contents_, SWT.MULTI | SWT.BORDER | SWT.V_SCROLL | SWT.H_SCROLL);
		GridData textData = new GridData(SWT.FILL, SWT.FILL, true, true, 2, 1);
		textData.heightHint = 420;
		textData.widthHint = 640;
		text_ini_.setLayoutData(textData);
		FontData[] fd = shell_.getDisplay().getSystemFont().getFontData();
		Font mono = new Font(shell_.getDisplay(), "Monospace", fd.length > 0 ? fd[0].getHeight(): 10, SWT.NORMAL);
		if (org.apache.commons.lang3.SystemUtils.IS_OS_WINDOWS)
			mono = replace(mono, new Font(shell_.getDisplay(), "Consolas", fd.length > 0 ? fd[0].getHeight(): 10, SWT.NORMAL));
		else if (org.apache.commons.lang3.SystemUtils.IS_OS_MAC)
			mono = replace(mono, new Font(shell_.getDisplay(), "Menlo", fd.length > 0 ? fd[0].getHeight(): 12, SWT.NORMAL));
		Font font = mono;
		text_ini_.setFont(font);
		text_ini_.addDisposeListener(e -> font.dispose());

		status_ = new Label(contents_, SWT.WRAP);
		status_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));

		choice_.addListener(SWT.Selection, e -> {
			int want = choice_.getSelectionIndex();
			if (want == shown_)
				return;
			if (!mayLeave()) {
				choice_.select(shown_);
				return;
			}
			show(want);
		});

		createGoButton("dialog.win3ini.save", new org.eclipse.swt.events.SelectionAdapter() {
			@Override
			public void widgetSelected(org.eclipse.swt.events.SelectionEvent event) {
				save();
			}
		});
		Button close = Button_.on(okCancelButtons_).text().key("button.close").listen(new org.eclipse.swt.events.SelectionAdapter() {
			@Override
			public void widgetSelected(org.eclipse.swt.events.SelectionEvent event) {
				if (mayLeave())
					shell_.close();
			}
		}).ctrl();
		setLayoutDataButtons(okButton_, close);
		shell_.addListener(SWT.Close, e -> {
			if (!text_ini_.isDisposed() && changed() && !mayLeave())
				e.doit = false;
		});

		if (!files_.isEmpty()) {
			choice_.select(0);
			show(0);
		}
	}

	private static Font replace(Font old, Font now) {
		old.dispose();
		return now;
	}

	private boolean changed() {
		return (shown_ >= 0) && !text_ini_.getText().equals(loaded_);
	}

	/** true when nothing is changed, or the changes may go */
	private boolean mayLeave() {
		if (!changed())
			return true;
		return Mess_.on(shell_).key("dialog.win3ini.discard", new Object[] {files_.get(shown_).getName()}).confirm();
	}

	private void show(int index) {
		try {
			loaded_ = read(files_.get(index));
			text_ini_.setText(loaded_);
			loaded_ = text_ini_.getText(); // as the field holds it (line ends)
			shown_ = index;
			status_.setText("");
		} catch (IOException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	private void save() {
		if (shown_ < 0)
			return;
		try {
			File f = forWriting(files_.get(shown_), over_);
			files_.set(shown_, f);
			File backup = write(f, text_ini_.getText());
			loaded_ = text_ini_.getText();
			status_.setText(text_.get("dialog.win3ini.saved", new Object[] {f.getName(), backup.getName()}));
			status_.getParent().layout(true);
			result_ = Boolean.TRUE;
		} catch (IOException e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}

	/** the text of an INI file of Windows 3.x, each byte one character */
	public static String read(File f) throws IOException {
		return new String(Files.readAllBytes(f.toPath()), StandardCharsets.ISO_8859_1);
	}

	/**
	 * the text written as Windows does: the line ends of the file as it was (CR LF if it had them, or if it had no lines yet),
	 * each character one byte; the file before goes next to it first
	 *
	 * @return the copy of the file as it was
	 */
	public static File write(File f, String text) throws IOException {
		String before = read(f);
		boolean crlf = before.contains("\r\n") || !before.contains("\n");
		String lines = text.replace("\r\n", "\n").replace("\r", "\n");
		if (crlf)
			lines = lines.replace("\n", "\r\n");
		File backup = new File(f.getParentFile(), f.getName() + BACKUP);
		// alpha 55: the file as it was before the first change by DBGL stays too (.dbgl-orig): after two changes in a row the
		// backup has the first of them, not the file Windows last ran with for sure
		File first = new File(f.getParentFile(), f.getName() + ORIGINAL);
		if (!first.exists())
			Files.copy(f.toPath(), first.toPath());
		Files.copy(f.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
		Files.write(f.toPath(), lines.getBytes(StandardCharsets.ISO_8859_1));
		return backup;
	}
}
