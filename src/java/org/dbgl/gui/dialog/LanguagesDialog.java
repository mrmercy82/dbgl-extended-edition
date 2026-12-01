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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import org.dbgl.gui.abstractdialog.SizeControlledButtonDialog;
import org.dbgl.gui.controls.Button_;
import org.dbgl.gui.controls.DarkTheme;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.service.SettingsService;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.Text;


/**
 * alpha 55: the languages of a game chosen from a list to tick: the codes of ISO 639-1 with their names in the language of
 * DBGL, the ticked ones first, then the common ones, a field to find one by its code or name. Gives them as the profile keeps them ("De,En,Fr").
 */
public class LanguagesDialog extends SizeControlledButtonDialog<String> {

	private record Language(String code, String name) {
	}

	/** the languages games of DOS mostly have: after the ticked ones, before all others */
	private static final List<String> COMMON = List.of("En", "De", "Fr", "Es", "It", "Nl", "Pt", "Pl", "Ru", "Cs", "Hu", "Sv", "Da", "Fi", "No", "Ja", "Ko", "Zh");

	private final Set<String> chosen_ = new TreeSet<>();
	private final List<Language> all_ = new ArrayList<>();
	private Table table_;
	private Text find_;

	public LanguagesDialog(Shell parent, String languages) {
		super(parent, "languagesdialog");
		for (String s: Profile.normalizeLanguages(languages == null ? "": languages).split(","))
			if (!s.isBlank())
				chosen_.add(s);
		Locale ui = uiLocale();
		for (String code: Profile.ISO_LANGUAGES) {
			String name = Locale.of(code).getDisplayLanguage(ui);
			all_.add(new Language(code.substring(0, 1).toUpperCase(Locale.ROOT) + code.substring(1), name.equalsIgnoreCase(code) ? "": name));
		}
		all_.sort(Comparator.comparing((Language l) -> l.name().isEmpty()).thenComparing(l -> l.name().isEmpty() ? l.code(): l.name(), String.CASE_INSENSITIVE_ORDER));
	}

	private static Locale uiLocale() {
		try {
			return Locale.of(SettingsService.getInstance().getValue("locale", "language"), SettingsService.getInstance().getValue("locale", "country"));
		} catch (RuntimeException e) {
			return Locale.getDefault();
		}
	}

	@Override
	protected String getDialogTitle() {
		return text_.get("dialog.languages.title");
	}

	@Override
	protected void onShellCreated() {
		contents_.setLayout(new GridLayout(1, false));
		find_ = new Text(contents_, SWT.BORDER | SWT.SEARCH | SWT.ICON_SEARCH);
		find_.setMessage(text_.get("dialog.languages.find"));
		find_.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		table_ = new Table(contents_, SWT.CHECK | SWT.BORDER | SWT.V_SCROLL | SWT.FULL_SELECTION);
		GridData data = new GridData(SWT.FILL, SWT.FILL, true, true);
		data.heightHint = 360;
		data.widthHint = 320;
		table_.setLayoutData(data);
		table_.addListener(SWT.Selection, e -> {
			if ((e.detail == SWT.CHECK) && (e.item instanceof TableItem item)) {
				String code = (String)item.getData();
				if (item.getChecked())
					chosen_.add(code);
				else
					chosen_.remove(code);
			}
		});
		find_.addModifyListener(e -> fill());
		fill();

		Button ok = Button_.on(okCancelButtons_).text().key("button.ok").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				result_ = String.join(",", chosen_);
				shell_.close();
			}
		}).ctrl();
		Button cancel = Button_.on(okCancelButtons_).text().key("button.cancel").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				shell_.close();
			}
		}).ctrl();
		setLayoutDataButtons(ok, cancel);
		shell_.setDefaultButton(ok);
		DarkTheme.apply(shell_);
	}

	/** the languages that fit what is typed (code or name), the ticked ones first */
	private void fill() {
		String find = find_.getText().strip().toLowerCase(Locale.ROOT);
		table_.setRedraw(false);
		table_.removeAll();
		// the ticked ones, then the languages games of DOS mostly have, then the others by name
		for (int part = 0; part < 3; part++)
			for (Language l: part == 1 ? COMMON.stream().flatMap(c -> all_.stream().filter(x -> x.code().equals(c))).toList(): all_) {
				boolean ticked = chosen_.contains(l.code());
				if ((ticked != (part == 0)) || ((part == 2) && COMMON.contains(l.code())))
					continue;
				if (!find.isEmpty() && !l.code().toLowerCase(Locale.ROOT).startsWith(find) && !l.name().toLowerCase(Locale.ROOT).contains(find))
					continue;
				TableItem item = new TableItem(table_, SWT.NONE);
				item.setText(l.name().isEmpty() ? l.code(): l.code() + "   " + l.name());
				item.setData(l.code());
				item.setChecked(ticked);
			}
		table_.setRedraw(true);
	}
}
