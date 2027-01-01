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
package org.dbgl.gui.controls;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.dbgl.gui.abstractdialog.BaseDialog;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.service.FileLocationService;
import org.dbgl.service.ITextService;
import org.dbgl.service.TextService;
import org.dbgl.util.ConfTakeover;
import org.dbgl.util.DiskUsage;
import org.dbgl.util.DosboxHandover;
import org.dbgl.util.DosboxHandover.Item;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.TableItem;


/**
 * Alpha 61: one window for what a new DOSBox version takes over from the one before it: the settings the user changed, the files
 * of the user in its folder, its profiles and being the default. What is clear is ticked; the old version stays as it is.
 */
public final class DosboxHandoverDialog {

	/** what is left to do for the main window; said: what was done already, for the message at the end */
	public record Result(DosboxVersion from, boolean profiles, boolean templates, boolean asDefault, String said) {
	}

	private enum Extra {
		PROFILES, TEMPLATES, DEFAULT
	}

	private DosboxHandoverDialog() {
	}

	/**
	 * @param target  the new version, as it is in DBGL
	 * @param source  the one to take over from, chosen from the start; null: the likely one
	 * @param all     all DOSBox versions
	 * @param profiles how many profiles a DOSBox version has
	 * @param templates how many templates
	 * @return null if nothing was taken over
	 */
	public static Result open(Shell shell, DosboxVersion target, DosboxVersion source, List<DosboxVersion> all, java.util.function.ToLongFunction<DosboxVersion> profiles,
			java.util.function.ToLongFunction<DosboxVersion> templates) {
		ITextService text = TextService.getInstance();
		Display display = shell.getDisplay();
		java.util.Locale locale = DiskUsage.uiLocale();
		List<DosboxVersion> sources = DosboxHandover.sources(target.getFamily(), target.getVersion(), target.getId(), all);
		if (sources.isEmpty()) {
			Mess_.on(shell).key("dialog.dosboxhandover.nosource").display();
			return null;
		}
		Shell dlg = new Shell(shell, SWT.DIALOG_TRIM | SWT.APPLICATION_MODAL | SWT.RESIZE);
		dlg.setText(text.get("dialog.dosboxhandover.title", new Object[] {target.getTitle()}));
		BaseDialog.inheritWindowImage(dlg, shell);
		dlg.setLayout(new GridLayout(2, false));
		DarkTheme.window(dlg);

		Label intro = new Label(dlg, SWT.WRAP);
		intro.setText(text.get("dialog.dosboxhandover.intro"));
		GridData introData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 2, 1);
		introData.widthHint = 1000;
		intro.setLayoutData(introData);
		new Label(dlg, SWT.NONE).setText(text.get("dialog.dosboxdownload.from"));
		Combo from = new Combo(dlg, SWT.READ_ONLY);
		from.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		sources.forEach(v -> from.add(v.getTitle()));
		int first = 0;
		for (int i = 0; i < sources.size(); i++)
			if ((source != null) && (sources.get(i).getId() == source.getId()))
				first = i;
		from.select(first);

		Table table = new Table(dlg, SWT.BORDER | SWT.FULL_SELECTION | SWT.MULTI);
		GridData tableData = new GridData(SWT.FILL, SWT.FILL, true, true, 2, 1);
		tableData.heightHint = 420;
		tableData.widthHint = 1000;
		table.setLayoutData(tableData);
		table.setHeaderVisible(true);
		table.setLinesVisible(!DarkTheme.forced());
		if (DarkTheme.forced()) {
			table.setBackground(DarkTheme.inputBackground);
			table.setForeground(DarkTheme.defaultForeground);
			table.setHeaderBackground(DarkTheme.tableHeaderBackground);
			table.setHeaderForeground(DarkTheme.tableHeaderForeground);
		}
		String[] heads = {"dialog.dosboxhandover.col.what", "dialog.dosboxhandover.col.old", "dialog.dosboxhandover.col.new", "dialog.conftakeover.col.note"};
		int[] widths = {300, 150, 140, 390};
		for (int i = 0; i < heads.length; i++) {
			TableColumn column = new TableColumn(table, SWT.NONE);
			column.setText(text.get(heads[i]));
			column.setWidth(widths[i]);
		}
		FontData[] bold = table.getFont().getFontData();
		for (FontData d: bold)
			d.setStyle(SWT.BOLD);
		Font headFont = new Font(display, bold);
		dlg.addDisposeListener(e -> headFont.dispose());

		Label state = new Label(dlg, SWT.WRAP);
		GridData stateData = new GridData(SWT.FILL, SWT.BEGINNING, true, false, 2, 1);
		stateData.widthHint = 1000;
		state.setLayoutData(stateData);

		Composite buttons = new Composite(dlg, SWT.NONE);
		buttons.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		GridLayout layout = new GridLayout(4, false);
		layout.marginWidth = layout.marginHeight = 0;
		buttons.setLayout(layout);
		Label space = new Label(buttons, SWT.NONE);
		space.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		Button apply = new Button(buttons, SWT.PUSH), later = new Button(buttons, SWT.PUSH);
		apply.setText(text.get("dialog.gamesettings.apply"));
		later.setText(text.get("dialog.gamesettings.later"));
		for (Button b: new Button[] {apply, later}) {
			GridData data = new GridData(SWT.END, SWT.CENTER, false, false);
			data.widthHint = Math.max(110, b.computeSize(SWT.DEFAULT, SWT.DEFAULT).x + 16);
			b.setLayoutData(data);
		}
		org.dbgl.gui.dialog.HelpDialog.button(buttons, "dosboxversions");

		File newDir = DosboxHandover.folder(target), newConf = target.getConfigurationCanonicalFile(), dosroot = FileLocationService.getInstance().getDosroot();
		String[] newText = {null};
		Runnable changed = () -> {
			List<Item> chosen = chosen(table, Item.class);
			long bytes = chosen.stream().mapToLong(Item::bytes).sum(), free = newDir == null ? 0: newDir.getUsableSpace();
			boolean room = bytes + (10L << 20) < free;
			state.setText(room || (bytes == 0) ? text.get("dialog.dosboxhandover.chosen", new Object[] {chosen(table, ConfTakeover.Row.class).size(), chosen.stream().mapToInt(i -> i.files().size()).sum(), DiskUsage.format(bytes, locale)}): text.get("dialog.dosboxhandover.space", new Object[] {DiskUsage.format(bytes, locale), DiskUsage.format(free, locale)}));
			apply.setEnabled((room || (bytes == 0)) && java.util.Arrays.stream(table.getItems()).anyMatch(CheckColumn::checked));
			apply.redraw();
			dlg.layout(true, true);
		};
		CheckColumn boxes = CheckColumn.on(table, changed);
		Runnable fill = () -> {
			table.removeAll();
			DosboxVersion old = sources.get(from.getSelectionIndex());
			File oldConf = old.getConfigurationCanonicalFile();
			String oldText = null;
			try {
				newText[0] = (newConf != null) && newConf.isFile() ? ConfTakeover.read(newConf): null;
				oldText = (oldConf != null) && oldConf.isFile() && !oldConf.equals(newConf) ? ConfTakeover.read(oldConf): null;
			} catch (IOException e) {
				Mess_.on(dlg).exception(e).warning();
			}
			long count = profiles.applyAsLong(old);
			long ofTemplates = templates.applyAsLong(old);
			boolean isDefault = old.isDefault() && !target.isDefault();
			boolean successor = DosboxHandover.successor(old, target); // (from a newer one or one of another kind only if the user says so)
			boolean sameKind = String.valueOf(old.getFamily()).equalsIgnoreCase(target.getFamily());
			if ((count > 0) || (ofTemplates > 0) || isDefault)
				heading(table, boxes, headFont, text.get("dialog.dosboxhandover.use"), "");
			if (count > 0) {
				TableItem item = new TableItem(table, SWT.NONE);
				item.setText(new String[] {text.get("dialog.dosboxhandover.profiles"), String.valueOf(count), "", text.get("dialog.dosboxhandover.profiles.note")});
				item.setData(Extra.PROFILES);
				boxes.add(item, successor, false);
			}
			if (ofTemplates > 0) {
				TableItem item = new TableItem(table, SWT.NONE);
				item.setText(new String[] {text.get("dialog.dosboxhandover.templates"), String.valueOf(ofTemplates), "", ""});
				item.setData(Extra.TEMPLATES);
				boxes.add(item, successor, false);
			}
			if (isDefault) {
				TableItem item = new TableItem(table, SWT.NONE);
				item.setText(new String[] {text.get("dialog.dosboxhandover.default"), "", "", ""});
				item.setData(Extra.DEFAULT);
				boxes.add(item, successor, false);
			}
			// what the user changed; not what only has another default now
			List<ConfTakeover.Row> rows = (oldText == null) || (newText[0] == null) ? List.of()
					: ConfTakeover.compare(oldText, newText[0]).stream().filter(r -> r.state() != ConfTakeover.State.OLD_DEFAULT)
						.sorted(java.util.Comparator.comparing(r -> !r.selectable())).toList(); // those to be set by hand last
			heading(table, boxes, headFont, text.get("dialog.dosboxhandover.settings"), rows.isEmpty() ? text.get(((oldText == null) && !java.util.Objects.equals(oldConf, newConf)) || (newText[0] == null) ? "dialog.dosboxhandover.noconf": "dialog.dosboxhandover.nothing"): "");
			for (ConfTakeover.Row row: rows) {
				TableItem item = new TableItem(table, SWT.NONE);
				item.setText(new String[] {row.state() == ConfTakeover.State.AUTOEXEC ? "[autoexec]": "[" + row.section() + "] " + row.item(), ConfTakeoverDialog.shown(row, row.oldValue(), text),
						ConfTakeoverDialog.shown(row, row.newValue(), text), ConfTakeoverDialog.note(row, text)});
				item.setData(row);
				boxes.add(item, row.selectable() && row.preselected(), !row.selectable());
			}

			List<Item> files = new ArrayList<>();
			File oldDir = DosboxHandover.folder(old);
			if ((oldDir != null) && (newDir != null)) {
				List<File> without = new ArrayList<>(List.of(dosroot, FileLocationService.getInstance().getDataDir(), FileLocationService.getInstance().getProfilesDir()));
				for (DosboxVersion v: all)
					if ((v.getId() != old.getId()) && (DosboxHandover.folder(v) != null))
						without.add(DosboxHandover.folder(v));
				String[] mappers = {old.getConfiguration().getValue("sdl", "mapperfile"), target.getConfiguration().getValue("sdl", "mapperfile")};
				IOException[] failure = {null};
				org.eclipse.swt.custom.BusyIndicator.showWhile(display, () -> {
					try {
						files.addAll(DosboxHandover.files(oldDir, newDir, DosboxHandover.isStaging(old) && DosboxHandover.isStaging(target), without, mappers));
					} catch (IOException e) {
						failure[0] = e;
					}
				});
				if (failure[0] != null)
					Mess_.on(dlg).exception(failure[0]).warning();
			}
			// the clear ones first; the others under a heading of their own
			files.sort(java.util.Comparator.comparing(f -> f.state() == DosboxHandover.State.UNCLEAR));
			heading(table, boxes, headFont, text.get("dialog.dosboxhandover.files"), files.stream().allMatch(f -> f.state() == DosboxHandover.State.UNCLEAR) ? text.get("dialog.dosboxhandover.nothing"): "");
			boolean unclear = false;
			for (Item f: files) {
				if (!unclear && (f.state() == DosboxHandover.State.UNCLEAR)) {
					unclear = true;
					heading(table, boxes, headFont, text.get("dialog.dosboxhandover.unclear"), "");
				}
				TableItem item = new TableItem(table, SWT.NONE);
				String size = f.state() == DosboxHandover.State.PORTABLE ? "": f.files().size() == 1 ? DiskUsage.format(f.bytes(), locale)
						: text.get("dialog.dosboxhandover.count", new Object[] {f.files().size(), DiskUsage.format(f.bytes(), locale)});
				boolean folder = f.files().size() > 1 || !f.files().get(0).equals(f.name());
				item.setText(new String[] {f.name() + (folder ? "/": ""), size, f.target() == null ? "": f.target(), text.get("dialog.dosboxhandover.state." + f.state().name().toLowerCase(java.util.Locale.ROOT))});
				item.setData(f);
				boxes.add(item, f.preselected() && (sameKind || f.forAnyDosbox()), false);
			}

			boxes.refreshHeadings();
			changed.run();
		};
		TableTips.install(table, (row, column) -> {
			TableItem item = table.getItem(row);
			if (item.getData() instanceof Item f) // which files they are
				return String.join("\n", f.files().subList(0, Math.min(25, f.files().size()))) + (f.files().size() > 25 ? "\n...": "") + "\n\n" + item.getText(3);
			return column < 0 ? null: item.getText(column);
		});
		from.addListener(SWT.Selection, e -> fill.run());

		Result[] result = {null};
		apply.addListener(SWT.Selection, e -> {
			DosboxVersion old = sources.get(from.getSelectionIndex());
			File oldDir = DosboxHandover.folder(old);
			List<Item> files = chosen(table, Item.class);
			List<ConfTakeover.Row> rows = chosen(table, ConfTakeover.Row.class);
			List<Extra> extras = chosen(table, Extra.class);
			StringBuilder said = new StringBuilder();
			AtomicBoolean cancelled = new AtomicBoolean();
			try {
				// the file as it is now: it may have been changed while the window was open
				if (!rows.isEmpty() && !ConfTakeover.read(newConf).equals(newText[0])) {
					Mess_.on(dlg).key("dialog.conftakeover.changed").warning();
					fill.run();
					return;
				}
				if (!files.isEmpty()) {
					AtomicInteger kilobytes = new AtomicInteger();
					DosboxHandover.Copied copied = BusyTask.run(dlg, text.get("dialog.dosboxhandover.copying", new Object[] {newDir.getPath()}), kilobytes,
						(int)Math.max(1, Math.min(Integer.MAX_VALUE, files.stream().mapToLong(Item::bytes).sum() >> 10)), () -> DosboxHandover.copy(oldDir, newDir, files, kilobytes, cancelled::get));
					said.append("\n- ").append(text.get("dialog.dosboxhandover.done.files", new Object[] {copied.files(), DiskUsage.format(copied.bytes(), locale)}));
					if (!copied.failed().isEmpty())
						said.append("\n- ").append(text.get("dialog.dosboxhandover.done.failed", new Object[] {String.join(", ", copied.failed().subList(0, Math.min(10, copied.failed().size())))}));
				}
				if (!rows.isEmpty()) { // (after the files: a path into the old folder is moved where its file is there now)
					List<ConfTakeover.Row> moved = rows.stream().map(r -> (oldDir == null) || (newDir == null) ? r
							: new ConfTakeover.Row(r.section(), r.item(), DosboxHandover.movePaths(r.oldValue(), oldDir, newDir, dosroot), r.newValue(), r.state(), r.from())).toList();
					File backup = ConfTakeover.write(newConf, ConfTakeover.apply(newText[0], moved));
					said.append("\n- ").append(text.get("dialog.dosboxhandover.done.settings", new Object[] {rows.size(), backup.getName()}));
				}
				result[0] = new Result(old, extras.contains(Extra.PROFILES), extras.contains(Extra.TEMPLATES), extras.contains(Extra.DEFAULT), said.toString());
				dlg.close();
			} catch (BusyTask.Cancelled ex) {
				cancelled.set(true); // (what was copied so far stays: it does no harm, and is not copied again)
				fill.run();
			} catch (Exception ex) {
				Mess_.on(dlg).exception(ex).warning();
				fill.run();
			}
		});
		later.addListener(SWT.Selection, e -> dlg.close());

		fill.run();
		DarkTheme.apply(dlg);
		dlg.pack();
		Rectangle area = shell.getMonitor().getClientArea(), parent = shell.getBounds();
		Point size = dlg.getSize();
		dlg.setLocation(Math.max(area.x, Math.min(parent.x + (parent.width - size.x) / 2, area.x + area.width - size.x)),
			Math.max(area.y, Math.min(parent.y + (parent.height - size.y) / 2, area.y + area.height - size.y)));
		ColumnWidths.remember(dlg, "dosboxhandover");
		dlg.open();
		while (!dlg.isDisposed())
			if (!display.readAndDispatch())
				display.sleep();
		return result[0];
	}

	private static void heading(Table table, CheckColumn boxes, Font font, String title, String note) {
		TableItem item = new TableItem(table, SWT.NONE);
		item.setText(new String[] {title, "", "", note});
		item.setFont(0, font);
		boxes.addHeading(item);
	}

	private static <T> List<T> chosen(Table table, Class<T> kind) {
		return java.util.Arrays.stream(table.getItems()).filter(CheckColumn::checked).map(TableItem::getData).filter(kind::isInstance).map(kind::cast).toList();
	}
}
