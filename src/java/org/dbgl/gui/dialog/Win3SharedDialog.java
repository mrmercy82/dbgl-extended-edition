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
import java.nio.file.Files;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.gui.abstractdialog.SizeControlledButtonDialog;
import org.dbgl.gui.controls.Button_;
import org.dbgl.gui.controls.DarkTheme;
import org.dbgl.gui.controls.Mess_;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.aggregate.Template;
import org.dbgl.model.factory.ProfileFactory;
import org.dbgl.model.repository.ProfileRepository;
import org.dbgl.service.FileLocationService;
import org.dbgl.util.Presets;
import org.dbgl.util.Win3Shared;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.DirectoryDialog;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;


/**
 * alpha 55 (W3-1): a profile for a game of Windows 3.x with a Windows shared by many games: the folder with Windows as drive
 * C:, an overlay of the profile's own on it for what Windows and the game write, the game as drive D: (see Win3Shared). The
 * Windows chosen is remembered for the next game.
 */
public class Win3SharedDialog extends SizeControlledButtonDialog<Profile> {

	private static final String SETTING = "win3shared";

	private final List<DosboxVersion> versions_;
	private Text windows_, program_, title_;
	private Combo dosbox_;
	private Label overlay_, state_;
	private Button create_;

	public Win3SharedDialog(Shell parent, List<DosboxVersion> versions) {
		super(parent, "win3shareddialog");
		versions_ = versions.stream().filter(Win3Shared::supportsOverlay).toList();
	}

	@Override
	protected String getDialogTitle() {
		return text_.get("dialog.win3shared.title");
	}

	@Override
	protected boolean prepare() {
		if (versions_.isEmpty()) {
			Mess_.on(getParent()).key("dialog.win3shared.noversion").display();
			return false;
		}
		return true;
	}

	@Override
	protected void onShellCreated() {
		contents_.setLayout(new GridLayout(3, false));
		Label info = new Label(contents_, SWT.WRAP);
		info.setText(text_.get("dialog.win3shared.info"));
		GridData infoData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 3, 1);
		infoData.widthHint = 640;
		info.setLayoutData(infoData);

		windows_ = row("dialog.win3shared.windows", () -> {
			DirectoryDialog d = new DirectoryDialog(shell_);
			d.setFilterPath(windows_.getText());
			String dir = d.open();
			if (dir != null)
				windows_.setText(dir);
		});
		windows_.setText(StringUtils.defaultString(settings_.getValue("gui", SETTING)));
		program_ = row("dialog.win3shared.program", () -> {
			FileDialog d = new FileDialog(shell_, SWT.OPEN);
			d.setFilterExtensions(new String[] {"*.exe;*.EXE;*.com;*.COM;*.bat;*.BAT", "*"});
			if (StringUtils.isNotBlank(program_.getText()))
				d.setFilterPath(new File(program_.getText()).getParent());
			String f = d.open();
			if (f != null) {
				program_.setText(f);
				if (StringUtils.isBlank(title_.getText()))
					title_.setText(new File(f).getAbsoluteFile().getParentFile().getName());
			}
		});
		title_ = row("dialog.win3shared.gametitle", null);
		new Label(contents_, SWT.NONE).setText(text_.get("dialog.win3shared.dosbox"));
		dosbox_ = new Combo(contents_, SWT.READ_ONLY);
		dosbox_.setItems(versions_.stream().map(DosboxVersion::getTitle).toArray(String[]::new));
		int def = 0;
		for (int i = 0; i < versions_.size(); i++)
			if (versions_.get(i).isDefault())
				def = i;
		dosbox_.select(def);
		dosbox_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		new Label(contents_, SWT.NONE).setText(text_.get("dialog.win3shared.overlay"));
		overlay_ = new Label(contents_, SWT.WRAP);
		overlay_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		state_ = new Label(contents_, SWT.WRAP);
		GridData stateData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 3, 1);
		stateData.widthHint = 640;
		state_.setLayoutData(stateData);

		create_ = Button_.on(okCancelButtons_).text().key("dialog.win3shared.create").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				create();
			}
		}).ctrl();
		Button cancel = Button_.on(okCancelButtons_).text().key("button.cancel").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				shell_.close();
			}
		}).ctrl();
		setLayoutDataButtons(create_, cancel);
		windows_.addModifyListener(e -> update());
		program_.addModifyListener(e -> update());
		title_.addModifyListener(e -> update());
		update();
		DarkTheme.apply(shell_);
	}

	private Text row(String key, Runnable browse) {
		new Label(contents_, SWT.NONE).setText(text_.get(key));
		Text t = new Text(contents_, SWT.BORDER);
		GridData d = new GridData(SWT.FILL, SWT.CENTER, true, false, browse == null ? 2: 1, 1);
		d.widthHint = 420;
		t.setLayoutData(d);
		if (browse != null) {
			Button b = new Button(contents_, SWT.PUSH);
			b.setText(text_.get("button.browse"));
			b.addListener(SWT.Selection, e -> browse.run());
		}
		return t;
	}

	private File overlays() {
		return new File(FileLocationService.getInstance().getDosroot(), Win3Shared.OVERLAYS);
	}

	private Win3Shared.Plan plan() {
		File overlay = Win3Shared.newOverlayDir(overlays(), title_.getText());
		return Win3Shared.plan(StringUtils.isBlank(windows_.getText()) ? null: new File(windows_.getText()),
			StringUtils.isBlank(program_.getText()) ? null: new File(program_.getText()), overlay);
	}

	/** what the profile gets, or what is missing for it */
	private void update() {
		Win3Shared.Plan plan = plan();
		overlay_.setText(Win3Shared.newOverlayDir(overlays(), title_.getText()).getPath());
		String state;
		if (Win3Shared.windowsDir(StringUtils.isBlank(windows_.getText()) ? null: new File(windows_.getText())) == null)
			state = text_.get("dialog.win3shared.nowindows");
		else if (plan == null)
			state = text_.get("dialog.win3shared.noprogram");
		else if (StringUtils.isBlank(title_.getText()))
			state = text_.get("dialog.win3shared.notitle");
		else
			state = text_.get(plan.gameOnC() ? "dialog.win3shared.plan.onc": "dialog.win3shared.plan",
				new Object[] {plan.drive().getPath(), plan.overlay().getPath(), plan.gameOnC() ? "": plan.gameDir().getPath(), Win3Shared.dosPath(plan, new File(program_.getText()))});
		state_.setText(state);
		create_.setEnabled((plan != null) && StringUtils.isNotBlank(title_.getText()));
		contents_.layout(true, true);
	}

	/** the profile with the settings of the preset Windows 3.1, saved; the overlay folder made */
	private void create() {
		Win3Shared.Plan plan = plan();
		if ((plan == null) || StringUtils.isBlank(title_.getText()))
			return;
		try {
			DosboxVersion dv = versions_.get(Math.max(0, dosbox_.getSelectionIndex()));
			dv.resetAndLoadConfiguration();
			Files.createDirectories(plan.overlay().toPath());
			Profile p = ProfileFactory.create(dv, (Template)null);
			p.setTitle(title_.getText().strip());
			p.getConfiguration().getAutoexec().setMountingpoints(new java.util.ArrayList<>(Win3Shared.mounts(plan)));
			p.setAutoexecSettings(org.dbgl.util.Win3x.file(plan.windows(), "WIN.COM").getPath(), Win3Shared.dosPath(plan, new File(program_.getText())));
			Presets.BUILT_IN.stream().filter(x -> x.key().equals("dialog.preset.win31")).findFirst().ifPresent(x -> Presets.apply(p, x));
			result_ = new ProfileRepository().add(p);
			settings_.setValue("gui", SETTING, windows_.getText());
			shell_.close();
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning();
		}
	}
}
