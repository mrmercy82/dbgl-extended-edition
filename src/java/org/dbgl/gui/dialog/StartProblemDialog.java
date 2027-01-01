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

import java.sql.SQLException;
import java.util.List;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.gui.controls.Button_;
import org.dbgl.gui.controls.DarkTheme;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.repository.DosboxVersionRepository;
import org.dbgl.model.repository.ProfileRepository;
import org.dbgl.service.ITextService;
import org.dbgl.service.ImageService;
import org.dbgl.util.ProfileFindings;
import org.dbgl.util.ProfileFindings.Finding;
import org.dbgl.util.Scummvm;
import org.dbgl.util.StartProblems;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.BusyIndicator;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;


/**
 * Alpha 60: "Why does my game not start?": how DOSBox ended at the last start and what that means, what the check of the profile
 * finds with its solutions, and the striking lines of the DOSBox log, in one window with the ways out of it. The result: what
 * to do once it is closed, or null.
 */
public class StartProblemDialog extends DocumentDialog {

	private static final int MAX_LINES = 12;

	private final int profileId_;
	private final StartProblems.Start start_;
	private Profile profile_;
	private Button log_;
	private boolean solvable_;

	/** the ways out: a start without the game's program, and the profile editor */
	public enum Next {
		MANUAL, EDIT
	}

	public StartProblemDialog(Shell parent, Profile profile) {
		super(parent, SWT.DIALOG_TRIM | SWT.RESIZE | SWT.MAX | SWT.APPLICATION_MODAL, "startproblemdialog",
				org.dbgl.service.TextService.getInstance().get("dialog.startproblem.title", new Object[] {profile.getTitle()}), ImageService.IMG_WARNING);
		profile_ = profile;
		profileId_ = profile.getId();
		start_ = StartProblems.last(profileId_);
	}

	@Override
	protected boolean prepare() {
		try {
			profile_.resetAndLoadConfiguration(); // its program decides on a button
		} catch (java.io.IOException e) {
			// told by the check
		}
		return true;
	}

	@Override
	protected String helpTopic() {
		return "startproblem";
	}

	@Override
	protected org.eclipse.swt.graphics.Point firstSize() {
		return new org.eclipse.swt.graphics.Point(980, 560);
	}

	@Override
	protected void onShellCreated() {
		contents_.setLayout(new GridLayout(1, false));
		createGoCancelButtons("dialog.startproblem.solve", new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				new CheckProfilesDialog(shell_, List.of(profile_)).open();
				org.dbgl.util.ProfileWarnings.forget(profileId_);
				if (!shell_.isDisposed())
					fill();
			}
		});
		cancelButton_.setText(text_.get("button.close"));
		if (programOf(profile_) != null) // a game that is booted or in ScummVM has no program to type
			way("dialog.startproblem.manual", Next.MANUAL).setToolTipText(text_.get("dialog.startproblem.manual.tooltip"));
		way("dialog.main.profile.edit", Next.EDIT);
		if (start_ != null) {
			log_ = Button_.on(otherButtons_).text().key("dialog.startproblem.fulllog").listen(new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent event) {
					new DifferencesDialog(shell_, text_.get("dialog.statuswindow.last"), start_.commandLine() + Text.DELIMITER + Text.DELIMITER + String.join(Text.DELIMITER, start_.lines()), "dosbox-log.log", "lastlogdialog")
							.withImage(ImageService.IMG_LOG).open();
				}
			}).ctrl();
			setLayoutDataButtons(log_);
		}
		((GridLayout)otherButtons_.getLayout()).numColumns = otherButtons_.getChildren().length;
		fill();
	}

	private Button way(String key, Next next) {
		Button button = Button_.on(otherButtons_).text().key(key).listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				result_ = next;
				shell_.close();
			}
		}).ctrl();
		setLayoutDataButtons(button);
		return button;
	}

	/** the text, also after solutions were applied: the profile as it is now */
	private void fill() {
		String[] content = {""};
		BusyIndicator.showWhile(shell_.getDisplay(), () -> content[0] = check());
		for (Control c: contents_.getChildren())
			c.dispose();
		createDocument(contents_, content[0]);
		DarkTheme.apply(contents_);
		contents_.layout(true, true);
		okButton_.setEnabled(solvable_);
		shell_.setDefaultButton(solvable_ ? okButton_: cancelButton_);
	}

	private String check() {
		List<Finding> found = new java.util.ArrayList<>();
		try {
			List<DosboxVersion> versions = new DosboxVersionRepository().listAll();
			profile_ = new ProfileRepository().list(StringUtils.EMPTY, StringUtils.EMPTY, versions).stream().filter(p -> p.getId() == profileId_).findFirst().orElse(profile_);
			ProfileFindings.Result result = ProfileFindings.collect(List.of(profile_), versions, text_);
			found.addAll(result.versions());
			result.profiles().values().forEach(found::addAll);
			Set<String> keys = ProfileFindings.dismissedKeys(), kinds = ProfileFindings.dismissedKinds();
			found.removeIf(f -> ProfileFindings.isDismissed(f.profile(), f.version(), f.kind(), f.args(), keys, kinds));
		} catch (SQLException | RuntimeException e) {
			e.printStackTrace(); // what DOSBox told is still shown
		}
		solvable_ = found.stream().anyMatch(Finding::fixable);
		return text(text_, Scummvm.is(profile_.getDosboxVersion()), start_, programOf(profile_), found);
	}

	/** the program of the game as typed in its folder ("" if DOS cannot take its name), or null (one that is booted or in ScummVM) */
	private static String programOf(Profile prof) {
		if (Scummvm.is(prof.getDosboxVersion()))
			return null;
		String main = prof.getConfiguration().getAutoexec().getMain();
		if (StringUtils.isBlank(main))
			return null;
		String name = main.substring(Math.max(main.lastIndexOf('/'), main.lastIndexOf('\\')) + 1);
		return name.contains(" ") ? "": StringUtils.trim(name + " " + StringUtils.defaultString(prof.getConfiguration().getAutoexec().getParameters()));
	}

	/** what the window shows, laid out as the help texts are */
	public static String text(ITextService text, boolean scummvm, StartProblems.Start start, String program, List<Finding> found) {
		StringBuilder sb = new StringBuilder();
		if (!scummvm) {
			heading(sb, text.get("dialog.startproblem.start"));
			if (start == null) {
				sb.append(text.get("dialog.startproblem.nostart")).append("\n");
			} else {
				long seconds = Math.max(1, start.millis() / 1000);
				String time = seconds < 120 ? seconds + " s": seconds / 60 + " min";
				sb.append(start.exitCode() == 0 ? text.get("dialog.startproblem.ended", new Object[] {time})
						: text.get("dialog.startproblem.endedcode", new Object[] {time, StartProblems.readable(start.exitCode())})).append("\n\n");
				for (StartProblems.Cause c: StartProblems.causes(start, program))
					entry(sb, text.get("dialog.startproblem." + c.key(), c.args().toArray()));
			}
		}
		heading(sb, text.get("dialog.startproblem.found"));
		List<Finding> problems = found.stream().filter(f -> !f.hint()).toList(), hints = found.stream().filter(f -> f.hint() && !org.dbgl.util.ProfileFindings.needsSetup(f)).toList();
		if (problems.isEmpty())
			sb.append(text.get("dialog.startproblem.nothing")).append("\n");
		problems.forEach(f -> finding(sb, text, f));
		if (!hints.isEmpty()) {
			heading(sb, text.get("dialog.startproblem.hints"));
			hints.forEach(f -> finding(sb, text, f));
		}
		List<String> lines = start == null ? List.of(): StartProblems.strikingLines(start.lines(), MAX_LINES);
		if (!lines.isEmpty()) {
			heading(sb, text.get("dialog.startproblem.log"));
			lines.forEach(l -> entry(sb, l));
		}
		return sb.toString();
	}

	private static void heading(StringBuilder sb, String title) {
		sb.append(sb.length() > 0 ? "\n": "").append(title).append("\n---\n");
	}

	private static void entry(StringBuilder sb, String what) {
		sb.append("- ").append(what.replaceAll("\\s+", " ")).append("\n");
	}

	private static void finding(StringBuilder sb, ITextService text, Finding f) {
		// a note says so itself ("Note: ..."), not once more below that heading
		String kind = text.get("dialog.checkprofiles.runpcap", new Object[0]).split("(?<=[:\uFF1A])", 2)[0];
		entry(sb, f.hint() && (kind.length() < 20) && f.text().startsWith(kind) ? StringUtils.capitalize(f.text().substring(kind.length()).strip()): f.text());
		if (f.solution() != null)
			sb.append("    - ").append(text.get("dialog.startproblem.solution", new Object[] {text.get("dialog.checkprofiles.fix." + f.solution())})).append("\n");
	}
}
