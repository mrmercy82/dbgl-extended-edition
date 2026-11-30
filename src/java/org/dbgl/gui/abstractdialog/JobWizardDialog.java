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
package org.dbgl.gui.abstractdialog;

import java.lang.Thread.State;
import org.dbgl.gui.controls.Chain;
import org.dbgl.gui.controls.Group_;
import org.dbgl.gui.controls.ProgressBar_;
import org.dbgl.gui.thread.UIThread;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.ProgressBar;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;


public abstract class JobWizardDialog<T> extends WizardDialog<T> {

	protected ProgressBar progressBar_;
	protected Label status_;
	protected Text log_;
	protected UIThread<?> job_;
	/** TEST a55-9: copying and saving the log only once the report is there (at the end of the job) */
	private org.eclipse.swt.widgets.Button copyLog_, saveLog_;

	protected JobWizardDialog(Shell parent, String dialogName) {
		super(parent, dialogName);
	}

	@Override
	protected void shellDispatchCallback() {
		if (hasJobFinished() && !nextButton_.getEnabled())
			goForward();
	}

	@Override
	protected void activateCurrentStep() {
		super.activateCurrentStep();

		if (job_ != null) {
			backButton_.setEnabled(false);
			nextButton_.setEnabled(hasJobFinished());
			cancelButton_.setEnabled(false);

			if (job_.getState() == State.NEW)
				job_.start();
		}
	}

	@Override
	protected int totalSteps() {
		return super.totalSteps() + 2;
	}

	private boolean hasJobFinished() {
		return job_ != null && job_.getState() == State.TERMINATED;
	}

	protected void addFinalStep(String groupTitle, String statusText) {
		Group progressGroup = Group_.on(shell_).layout(new GridLayout()).key(groupTitle).build();
		progressBar_ = ProgressBar_.on(progressGroup).build();
		Chain chain = Chain.on(progressGroup).lbl(l -> l.key(statusText)).txt(t -> t.multi().readOnly()).build();
		status_ = chain.getLabel();
		log_ = chain.getText();
		logButtons(progressGroup);
		addStep(progressGroup);
	}

	/** EE TEST26: the log copied or saved, as in the window of DOSBox (the selection, else all of it) */
	private void logButtons(Group parent) {
		org.eclipse.swt.widgets.Composite row = new org.eclipse.swt.widgets.Composite(parent, org.eclipse.swt.SWT.NONE);
		row.setLayout(new GridLayout(2, false));
		row.setLayoutData(new org.eclipse.swt.layout.GridData(org.eclipse.swt.SWT.END, org.eclipse.swt.SWT.CENTER, true, false));
		org.eclipse.swt.widgets.Button copy = new org.eclipse.swt.widgets.Button(row, org.eclipse.swt.SWT.PUSH);
		copy.setText(text_.get("dialog.statuswindow.copy"));
		org.eclipse.swt.widgets.Button save = new org.eclipse.swt.widgets.Button(row, org.eclipse.swt.SWT.PUSH);
		save.setText(text_.get("dialog.statuswindow.save"));
		copy.setEnabled(false); // TEST a55-9: until the report is there, see setReviewStatus
		save.setEnabled(false);
		copyLog_ = copy;
		saveLog_ = save;
		copy.addListener(org.eclipse.swt.SWT.Selection, e -> {
			String chosen = log_.getSelectionCount() > 0 ? log_.getSelectionText(): log_.getText();
			if (chosen.isEmpty())
				return;
			org.eclipse.swt.dnd.Clipboard clipboard = new org.eclipse.swt.dnd.Clipboard(shell_.getDisplay());
			try {
				clipboard.setContents(new Object[] {chosen}, new org.eclipse.swt.dnd.Transfer[] {org.eclipse.swt.dnd.TextTransfer.getInstance()});
			} finally {
				clipboard.dispose();
			}
		});
		// TEST a55-8: in the folder export at first, then shown marked in its folder
		save.addListener(org.eclipse.swt.SWT.Selection, e -> org.dbgl.gui.controls.ReportSave.saveLog(shell_, "dbgl-log", log_.getText()));
	}
	/**
	 * The status line at the end: "please review the log" only when the log says something. When everything went fine the
	 * log stays empty, and the hint pointed to an empty box; now it says so.
	 */
	protected void setReviewStatus(String reviewKey) {
		for (org.eclipse.swt.widgets.Button b: new org.eclipse.swt.widgets.Button[] {copyLog_, saveLog_}) // TEST a55-9: the report is there
			if ((b != null) && !b.isDisposed())
				b.setEnabled(true);
		if ((log_ != null) && !log_.isDisposed() && log_.getText().isBlank()) {
			String ok = text_.get("dialog.job.nothingtoreport");
			log_.setText(ok);
			status_.setText(ok);
		} else {
			status_.setText(text_.get(reviewKey));
		}
	}
}
