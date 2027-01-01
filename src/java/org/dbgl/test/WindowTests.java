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
package org.dbgl.test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.zip.ZipFile;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.factory.DosboxVersionFactory;
import org.dbgl.model.factory.ProfileFactory;
import org.dbgl.model.repository.DosboxVersionRepository;
import org.dbgl.model.repository.ProfileRepository;
import org.dbgl.service.FileLocationService;
import org.dbgl.service.SettingsService;
import org.dbgl.service.TextService;
import org.dbgl.util.PortableExport;
import org.dbgl.util.Win9xExchange;
import org.dbgl.util.Win9xSetup;
import org.dbgl.util.Win9xStart;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.StyledText;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Menu;
import org.eclipse.swt.widgets.MenuItem;
import org.eclipse.swt.widgets.Shell;


/**
 * alpha 58: checks that need all of DBGL - its database, its folders, its windows - and so are no unit tests: the export
 * for a USB stick from the first profile to the ZIP file, and windows opened and read (which controls they have, what
 * they say). Started in an empty folder, which becomes a DBGL of its own ("tools/battery.py" does that, with a screen
 * of xvfb where there is none). Prints a line per check and ends with 0 if all are right.
 */
public final class WindowTests {

	private static final List<String> failed_ = new ArrayList<>();
	private static int checks_;

	private WindowTests() {
	}

	private static void check(String what, boolean right) {
		checks_++;
		System.out.println((right ? "  ok      ": "  WRONG   ") + what);
		if (!right)
			failed_.add(what);
	}

	private static String text(String key) {
		return TextService.getInstance().get(key);
	}

	/** a file with the footer of a VHD of that type (2: fixed, 4: differences) */
	private static void vhd(File file, int type) throws java.io.IOException {
		byte[] image = new byte[4096 + 512];
		System.arraycopy("conectix".getBytes(StandardCharsets.US_ASCII), 0, image, 4096, 8);
		image[4096 + 63] = (byte)type;
		Files.createDirectories(file.getParentFile().toPath());
		Files.write(file.toPath(), image);
	}

	private static void all(Control c, List<Control> into) {
		into.add(c);
		if (c instanceof Composite p)
			for (Control k: p.getChildren())
				all(k, into);
	}

	/** every text a window shows: of its labels, its texts with lists and its buttons */
	private static List<String> texts(Shell shell) {
		List<Control> controls = new ArrayList<>();
		all(shell, controls);
		List<String> result = new ArrayList<>();
		for (Control c: controls) {
			if (!c.isVisible())
				continue;
			if (c instanceof Label l)
				result.add(l.getText());
			else if (c instanceof StyledText s)
				result.add(s.getText());
			else if (c instanceof Button b)
				result.add(b.getText());
		}
		return result;
	}

	/** opens a window (the call does not come back before it is closed), has it looked at once it is there, and closes it */
	private static void window(String name, Shell parent, Runnable open, Consumer<Shell> look) {
		Display display = parent.getDisplay();
		boolean[] seen = {false}, over = {false};
		Runnable[] poll = new Runnable[1];
		int[] tries = {0};
		poll[0] = () -> {
			if (over[0]) // the window did not open, and the next one is on its way: not that one
				return;
			Shell found = null;
			for (Shell s: display.getShells())
				if ((s != parent) && !s.isDisposed() && s.isVisible())
					found = s;
			if ((found == null) && (tries[0]++ < 40)) {
				display.timerExec(250, poll[0]);
				return;
			}
			if (found != null) {
				seen[0] = true;
				try {
					look.accept(found);
				} catch (RuntimeException e) {
					check(name + ": " + e, false);
				}
				for (Shell s: display.getShells())
					if ((s != parent) && !s.isDisposed())
						s.close();
			}
		};
		display.timerExec(1500, poll[0]);
		try {
			open.run();
		} catch (RuntimeException e) {
			check(name + ": " + e, false);
		}
		over[0] = true;
		check(name + ": the window opened", seen[0]);
	}

	public static void main(String[] args) throws Exception {
		// a window that asks something nobody answers must not keep the run from ending
		Thread watch = new Thread(() -> {
			try {
				Thread.sleep(400000);
			} catch (InterruptedException e) {
				return;
			}
			System.out.println("WINDOW TESTS FAILED (no end after 6 minutes; so far wrong: " + failed_ + ")");
			Runtime.getRuntime().halt(3);
		});
		watch.setDaemon(true);
		watch.start();
		File here = new File(".").getCanonicalFile();
		String[] there = here.list();
		if ((there != null) && (there.length > 0) && !Set.of(args).contains("--here")) {
			System.out.println("WindowTests: start in an empty folder (it becomes a DBGL of its own); this one is not empty: " + here);
			System.exit(2);
		}
		// what makes the folder a DBGL: its program (as far as the stick takes it along)
		Files.write(new File(here, "dbgl.jar").toPath(), new byte[] {1});
		Files.createDirectories(new File(here, "lib").toPath());
		Files.write(new File(here, "lib/program.jar").toPath(), new byte[] {1});
		File dbx = new File(here, "DOSBox-X");
		Files.createDirectories(dbx.toPath());
		Files.writeString(new File(dbx, "dosbox-x.conf").toPath(), "[sdl]\noutput=surface\n[dosbox]\nmemsize=16\n[cpu]\ncore=auto\n[autoexec]\n");
		Files.write(new File(dbx, "dosbox-x").toPath(), new byte[] {1});

		Display display = Display.getDefault();
		Shell parent = new Shell(display);
		parent.setSize(300, 200);
		parent.open();
		File dosroot = FileLocationService.getInstance().getDosroot();
		Files.createDirectories(dosroot.toPath());
		DosboxVersion x = new DosboxVersionRepository().add(DosboxVersionFactory.create("DOSBox-X", SettingsService.DOSBOX_X_DOSBOX_FAM.title_, "2026.12.01", true, true, false,
			new java.util.LinkedHashMap<>(), "DOSBox-X", "", "", "DOSBox-X/dosbox-x.conf"));
		x.resetAndLoadConfiguration();
		List<DosboxVersion> versions = List.of(x);

		// a Windows 98 with two games; the second one has a CD image that lies in the folder above this DBGL
		File windows = new File(new File(dosroot, Win9xSetup.FOLDER), "WIN98"), base = new File(windows, Win9xSetup.BASE);
		File game = new File(windows, "game.vhd"), second = new File(windows, "second.vhd");
		vhd(base, 2);
		vhd(game, 4);
		vhd(second, 4);
		Files.writeString(new File(windows, Win9xSetup.CHECKSUM).toPath(), "0  base.vhd\n");
		Win9xExchange.createEmpty(Win9xExchange.of(game));
		File above = new File(here.getParentFile(), "above.iso");
		Files.write(above.toPath(), new byte[2048 * 20]);
		Profile ofGame = profile(x, "A game", game, null), ofSecond = profile(x, "A second game", second, above);

		System.out.println("1 stick");
		File zip = new File(here.getParentFile(), "stick.zip");
		List<Profile> allProfiles = new ProfileRepository().list("", "", versions);
		PortableExport.Result result = new PortableExport(new PortableExport.Options(List.of(profileOf(allProfiles, ofGame)), allProfiles, zip, false), (done, total, what) -> {
		}, () -> false).run();
		Set<String> names = new TreeSet<>();
		try (ZipFile z = new ZipFile(zip)) {
			z.stream().forEach(e -> names.add(e.getName()));
		}
		String root = "DBGL/", w = root + "dosroot/" + Win9xSetup.FOLDER + "/WIN98/";
		check("the program goes along, also with an image in the folder above DBGL", names.contains(root + "dbgl.jar") && names.contains(root + "lib/program.jar"));
		check("the DOSBox version of the game goes along", names.stream().anyMatch(n -> n.endsWith("/dosbox-x.conf")));
		check("the hard disk file of the game", names.contains(w + "game.vhd"));
		check("the Windows it is built on, with its checksum", names.contains(w + Win9xSetup.BASE) && names.contains(w + Win9xSetup.CHECKSUM));
		check("its exchange drive and its floppy disk", names.contains(w + Win9xExchange.of(game).getName()) && names.contains(w + Win9xStart.floppyOf(game).getName()));
		check("not the other game, not its CD image", names.stream().noneMatch(n -> n.endsWith("second.vhd") || n.endsWith("above.iso")));
		check("nothing of the game noted as not taken: " + result.notes(), result.notes().stream().noneMatch(n -> n.contains("WIN98")));
		check("the database and the mark of a portable DBGL", names.contains(root + "portable") && names.stream().anyMatch(n -> n.startsWith(root + "db/")));

		System.out.println("2 delete a profile");
		Profile original = profileOf(new ProfileRepository().list("", "", versions), ofGame);
		original.resetAndLoadConfiguration(); // as "Duplicate" of the main window does
		Profile copy = new ProfileRepository().duplicate(original);
		check("the copy uses the same hard disk file", game.getCanonicalFile().equals(Win9xSetup.canonical(Win9xSetup.gameOf(profileOf(new ProfileRepository().list("", "", versions), copy)))));
		String gameChoice = text("dialog.deleteprofiles.confirm.removewin9xgame"), keptLine = text("dialog.deleteprofiles.sharedkept");
		String keptStart = keptLine.substring(0, keptLine.indexOf('\n') < 0 ? keptLine.indexOf("{0}"): keptLine.indexOf('\n')).strip();
		Supplier<List<Profile>> now = () -> {
			try {
				return new ProfileRepository().list("", "", versions);
			} catch (java.sql.SQLException e) {
				throw new IllegalStateException(e);
			}
		};
		window("delete the original of a copied profile", parent, () -> new org.dbgl.gui.dialog.DeleteProfilesDialog(parent, List.of(profileOf(now.get(), ofGame))).open(), shell -> {
			List<String> shown = texts(shell);
			check("its hard disk file is not offered (the copy uses it)", shown.stream().noneMatch(t -> t.startsWith(gameChoice)));
			check("the window says what is kept, with the file and the profile", shown.stream().anyMatch(t -> t.startsWith(keptStart) && t.contains("game.vhd") && t.contains(copy.getTitle())));
			Control focus = shell.getDisplay().getFocusControl();
			if (focus != null) // (a screen without a window manager gives no focus)
				check("OK has the focus", (focus instanceof Button b) && b.getText().equals(text("button.ok")));
		});
		window("delete the original and its copy", parent, () -> new org.dbgl.gui.dialog.DeleteProfilesDialog(parent, List.of(profileOf(now.get(), ofGame), profileOf(now.get(), copy))).open(),
			shell -> {
				List<String> shown = texts(shell);
				check("the hard disk file is offered: nobody else uses it", shown.stream().anyMatch(t -> t.startsWith(gameChoice)));
				check("nothing is said to be kept", shown.stream().noneMatch(t -> t.startsWith(keptStart)));
			});
		window("delete a profile without files of its own kind", parent, () -> new org.dbgl.gui.dialog.DeleteProfilesDialog(parent, List.of(profileOf(now.get(), ofSecond))).open(), shell -> {
			List<Control> controls = new ArrayList<>();
			all(shell, controls);
			String mapper = text("dialog.deleteprofiles.confirm.removemapperfile");
			for (int i = 1; i < controls.size(); i++)
				if ((controls.get(i - 1) instanceof Label l) && l.getText().startsWith(mapper) && (controls.get(i) instanceof Button b))
					check("the mapper file is greyed out and not ticked", !b.getEnabled() && !b.getSelection());
		});

		System.out.println("2a linked profiles");
		File orphan = new File(windows, "orphan.vhd");
		vhd(orphan, 4);
		Profile ofWindows = profile(x, "Z the Windows itself", base, null), elsewhere = profile(x, "Elsewhere", above, null);
		new ProfileRepository().setDisabled(List.of(ofSecond), true);
		List<Win9xSetup.Linked> linked = Win9xSetup.linked(base, now.get());
		check("the Windows first, its games by title, a file without a profile last: " + linked.stream().map(l -> (l.profile() == null ? "-": l.profile().getTitle()) + "=" + l.file().getName()).toList(),
			linked.stream().map(l -> (l.profile() == null ? "-": String.valueOf(l.profile().getId())) + "=" + l.file().getName()).toList().equals(List.of(ofWindows.getId() + "=base.vhd",
				ofGame.getId() + "=game.vhd", copy.getId() + "=game.vhd", ofSecond.getId() + "=second.vhd", "-=orphan.vhd"))
					|| linked.stream().map(l -> (l.profile() == null ? "-": String.valueOf(l.profile().getId())) + "=" + l.file().getName()).toList().equals(List.of(ofWindows.getId() + "=base.vhd",
						ofGame.getId() + "=game.vhd", ofSecond.getId() + "=second.vhd", copy.getId() + "=game.vhd", "-=orphan.vhd")));
		check("only the Windows starts it itself", linked.stream().filter(Win9xSetup.Linked::windows).count() == 1);
		Integer[] chosen = new Integer[1];
		int[][] widths = new int[1][];
		String sum = "ab".repeat(32);
		Files.writeString(new File(windows, Win9xSetup.CHECKSUM).toPath(), sum + " *base.vhd\n");
		Win9xStart.noteWindows(game, base);
		Files.writeString(new File(windows, Win9xSetup.CHECKSUM).toPath(), "cd".repeat(32) + " *base.vhd\n");
		Win9xStart.noteWindows(second, base);
		Files.writeString(new File(windows, Win9xSetup.CHECKSUM).toPath(), sum + " *base.vhd\n");
		window("linked profiles", parent, () -> chosen[0] = new org.dbgl.gui.dialog.Win9xLinkedDialog(parent, base, linked, ofGame.getId()).open(), shell -> {
			List<Control> controls = new ArrayList<>();
			all(shell, controls);
			org.eclipse.swt.widgets.Table t = (org.eclipse.swt.widgets.Table)controls.stream().filter(c -> c instanceof org.eclipse.swt.widgets.Table).findFirst().orElseThrow();
			Button show = (Button)controls.stream().filter(c -> (c instanceof Button b) && b.getText().equals(text("dialog.win9xlinked.show"))).findFirst().orElseThrow();
			check("the profile it was opened from is marked", t.getSelectionCount() == 1 && t.getSelection()[0].getText(0).equals(String.valueOf(ofGame.getId())));
			check("a disabled one is told", java.util.Arrays.stream(t.getItems()).anyMatch(i -> i.getText(5).endsWith("second.vhd") && i.getText(2).contains(text("dialog.win9xlinked.disabled"))));
			check("a game made on a Windows since changed is marked, the other one is not", java.util.Arrays.stream(t.getItems())
					.filter(i -> !i.getText(5).endsWith("base.vhd") && !i.getText(5).endsWith("orphan.vhd"))
					.allMatch(i -> i.getText(3).equals(text(i.getText(5).endsWith("second.vhd") ? "dialog.win9xlinked.usable.no": "dialog.win9xlinked.usable.yes"))));
			check("and what to do is said", texts(shell).stream().anyMatch(s -> s.startsWith(text("dialog.win9xlinked.broken").substring(0, 20))));
			// one column made wider by the user, the others left as they are
			widths[0] = java.util.stream.IntStream.range(0, t.getColumnCount()).map(i -> t.getColumn(i).getWidth()).toArray();
			t.getColumn(1).setWidth(widths[0][1] + 77);
			t.setSelection(4);
			t.notifyListeners(SWT.Selection, new org.eclipse.swt.widgets.Event());
			check("a file without a profile cannot be gone to", !show.isEnabled());
			t.setSelection(0);
			t.notifyListeners(SWT.Selection, new org.eclipse.swt.widgets.Event());
			show.notifyListeners(SWT.Selection, new org.eclipse.swt.widgets.Event());
		});
		window("linked profiles again", parent, () -> new org.dbgl.gui.dialog.Win9xLinkedDialog(parent, base, linked, ofGame.getId()).open(), shell -> {
			List<Control> controls = new ArrayList<>();
			all(shell, controls);
			org.eclipse.swt.widgets.Table t = (org.eclipse.swt.widgets.Table)controls.stream().filter(c -> c instanceof org.eclipse.swt.widgets.Table).findFirst().orElseThrow();
			int[] now2 = java.util.stream.IntStream.range(0, t.getColumnCount()).map(i -> t.getColumn(i).getWidth()).toArray(), expected = widths[0].clone();
			expected[1] += 77;
			check("the columns are as wide as they were left: " + java.util.Arrays.toString(now2), java.util.Arrays.equals(expected, now2));
			org.dbgl.gui.controls.ColumnWidths.set(t.getColumn(1), 60);
			org.dbgl.gui.controls.ColumnWidths.set(t.getColumn(2), 60);
			check("a window that fits its columns leaves that of the user alone", (t.getColumn(1).getWidth() == expected[1]) && (t.getColumn(2).getWidth() == 60));
			t.getColumn(1).setWidth(widths[0][1]);
		});
		String keptWidths = SettingsService.getInstance().getValue("gui", "win9xlinkeddialog_0_columns6");
		check("only a column the user changed is kept: " + keptWidths, "0 0 0 0 0 0".equals(keptWidths));
		check("the profile chosen there is told", Integer.valueOf(ofWindows.getId()).equals(chosen[0]));
		java.util.Map<org.dbgl.util.Win9xEquipment.What, String> has = new java.util.LinkedHashMap<>();
		for (org.dbgl.util.Win9xEquipment.What what: org.dbgl.util.Win9xEquipment.What.values())
			has.put(what, what == org.dbgl.util.Win9xEquipment.What.FREE ? "1000000/2000000": what == org.dbgl.util.Win9xEquipment.What.SOUND ? "": "X");
		org.dbgl.util.Win9xEquipment.Report report = new org.dbgl.util.Win9xEquipment.Report(has, List.of(org.dbgl.util.Win9xEquipment.Hint.SOUND));
		window("equipment of a Windows", parent, () -> new org.dbgl.gui.dialog.Win9xInfoDialog(parent, "A game", report, report).open(), shell -> {
			List<Control> controls = new ArrayList<>();
			all(shell, controls);
			org.eclipse.swt.widgets.Table t = (org.eclipse.swt.widgets.Table)controls.stream().filter(c -> c instanceof org.eclipse.swt.widgets.Table).findFirst().orElseThrow();
			check("a line for each thing, the same in the shared Windows told", (t.getItemCount() == has.size()) && java.util.Arrays.stream(t.getItems()).allMatch(i -> i.getText(2).equals("=") && !i.getText(0).startsWith("dialog.")));
			check("with its note", texts(shell).stream().anyMatch(s -> s.contains(text("dialog.win9xinfo.hint.sound"))));
		});
		// the empty CD drive for a game without a CD, none for one with a CD
		Profile loaded = profileOf(now.get(), ofGame), withCd = profileOf(now.get(), ofSecond);
		loaded.resetAndLoadConfiguration();
		withCd.resetAndLoadConfiguration();
		check("an empty CD drive only without a CD", "imgmount d empty -t iso -ide 2m".equals(Win9xStart.emptyCdLine(loaded)) && (Win9xStart.emptyCdLine(withCd) == null));
		new ProfileRepository().setDisabled(List.of(ofSecond), false);
		new ProfileRepository().remove(elsewhere, false, false, false);
		Files.delete(orphan.toPath());

		System.out.println("2c a start by a shortcut");
		java.lang.reflect.Method allows = org.dbgl.gui.RunProfile.class.getDeclaredMethod("win9xAllows", Profile.class, Display.class);
		allows.setAccessible(true);
		Profile locked = new ProfileRepository().list("", "GAM.ID = " + ofWindows.getId(), versions).get(0), changedGame = profileOf(now.get(), ofSecond);
		locked.resetAndLoadConfiguration();
		check("a shortcut to the Windows goes by DBGL", org.dbgl.util.ExecuteUtils.shortcutNeedsDbgl(locked)); // (its message is a box of the system: not to be read here)
		for (Profile p: List.of(changedGame)) {
			p.resetAndLoadConfiguration();
			boolean[] went = {true};
			window("a shortcut to " + p.getTitle(), parent, () -> {
				try {
					went[0] = (Boolean)allows.invoke(null, p, parent.getDisplay());
				} catch (ReflectiveOperationException e) {
					throw new IllegalStateException(e);
				}
			}, shell -> check("its message is there", shell.isVisible() && ((shell.getStyle() & SWT.ON_TOP) != 0)));
			check("and it does not start", !went[0]);
			check("a shortcut goes by DBGL", org.dbgl.util.ExecuteUtils.shortcutNeedsDbgl(p));
		}
		org.dbgl.util.ExecuteUtils.fromOutside(parent.getDisplay(), () -> window("the program to start, from outside", parent,
			() -> new org.dbgl.gui.dialog.Win9xStartDialog(org.dbgl.util.ExecuteUtils.askingShell(parent.getDisplay()), "A game", game,
					new Win9xStart.Inside(true, "WINDOWS", List.of(), List.of("C:\\GAME\\GAME.EXE"))).open(),
			shell -> check("it stands for itself, in front", (shell.getParent() == null) && ((shell.getStyle() & SWT.ON_TOP) != 0))));
		window("the program to start", parent,
			() -> new org.dbgl.gui.dialog.Win9xStartDialog(parent, "A game", new File(dosroot, "NEW/none.vhd"), new Win9xStart.Inside(true, "WINDOWS", List.of(), List.of("C:\\GAME\\GAME.EXE"))).open(), shell -> {
				List<Control> controls = new ArrayList<>();
				all(shell, controls);
				List<Button> checks = controls.stream().filter(c -> (c instanceof Button b) && ((b.getStyle() & SWT.CHECK) != 0)).map(c -> (Button)c).toList();
				check("MS-DOS mode is on by default", (checks.size() == 1) && checks.get(0).getSelection());
				check("a program for Windows has none", !checks.get(0).getEnabled());
			});
		check("afterwards questions belong to a window that is shown", org.dbgl.util.ExecuteUtils.askingShell(parent.getDisplay()) == parent);
		new ProfileRepository().remove(ofWindows, false, false, false);

		System.out.println("2b profiles on one Windows 3.x");
		File w31 = new File(dosroot, "W31"), win31 = new File(w31, "WINDOWS"), changes = new File(dosroot, "WIN3OVL/GAME1");
		Files.createDirectories(win31.toPath());
		Files.createDirectories(changes.toPath());
		Files.write(new File(win31, "WIN.COM").toPath(), new byte[100]);
		Files.writeString(new File(win31, "SYSTEM.INI").toPath(), "[boot]\r\nshell=progman.exe\r\n");
		Files.write(new File(changes, "GAME.INI").toPath(), new byte[10]);
		String mountC = "mount C \"" + w31.getPath() + "\"";
		List<Profile> three = new ArrayList<>();
		for (String[] line: new String[][] {{"Z Windows 3.11", "", null}, {"Shared game", "D:\\GAME.EXE", "mount C \"" + changes.getPath() + "\" -t overlay"}, {"Direct game", "C:\\GAME.EXE", null}}) {
			Profile p = ProfileFactory.create(x, (org.dbgl.model.aggregate.Template)null);
			p.setTitle(line[0]);
			p.getConfiguration().getAutoexec().addMount(mountC);
			if (line[2] != null)
				p.getConfiguration().getAutoexec().addMount(line[2]);
			p.setAutoexecSettings(new File(win31, "WIN.COM").getPath(), line[1]);
			three.add(new ProfileRepository().add(p));
		}
		List<Win9xSetup.Linked> linked3 = org.dbgl.util.Win3Shared.linked(win31, now.get());
		check("the Windows first, then its games by title: " + linked3.stream().map(l -> l.profile().getTitle()).toList(),
			linked3.stream().map(l -> l.profile().getTitle()).toList().equals(List.of("Z Windows 3.11", "Direct game", "Shared game")) && linked3.get(0).windows() && !linked3.get(1).windows());
		window("linked profiles of a Windows 3.x", parent, () -> org.dbgl.gui.dialog.Win9xLinkedDialog.ofWindows3(parent, win31, linked3, three.get(1).getId()).open(), shell -> {
			List<Control> controls = new ArrayList<>();
			all(shell, controls);
			org.eclipse.swt.widgets.Table t = (org.eclipse.swt.widgets.Table)controls.stream().filter(k -> k instanceof org.eclipse.swt.widgets.Table).findFirst().orElseThrow();
			check("the game with a folder of its own, the one that writes to the Windows", t.getItem(2).getText(3).equals(text("dialog.win3linked.writes.own")) && t.getItem(2).getText(5).endsWith("GAME1")
					&& t.getItem(1).getText(3).equals(text("dialog.win3linked.writes.windows")) && t.getItem(0).getText(2).equals("Windows 3.x"));
			check("the profile it was opened from is marked there", t.getSelectionIndex() == 2);
		});
		for (Profile p: three)
			new ProfileRepository().remove(p, false, false, false);

		System.out.println("the tooltips of the DOSBox settings");
		window("template", parent, () -> new org.dbgl.gui.dialog.EditTemplateDialog(parent, null).open(), shell -> {
			List<Control> controls = new ArrayList<>();
			// the editor builds its pages one after the other: on a slow computer (Windows on GitHub) that one is not there yet
			for (long end = System.currentTimeMillis() + 60000; System.currentTimeMillis() < end;) {
				controls.clear();
				all(shell, controls);
				if (controls.stream().anyMatch(k -> (org.dbgl.gui.SettingTips.of(k) != null) && "memsize".equals(org.dbgl.gui.SettingTips.of(k).item())))
					break;
				for (int i = 0; (i < 500) && shell.getDisplay().readAndDispatch(); i++) {
					// go on building
				}
				try {
					Thread.sleep(20);
				} catch (InterruptedException e) {
					break;
				}
			}
			for (boolean label: new boolean[] {true, false}) {
				Control c = controls.stream().filter(k -> (k instanceof Label) == label).filter(k -> (org.dbgl.gui.SettingTips.of(k) != null) && "memsize".equals(org.dbgl.gui.SettingTips.of(k).item()))
					.findFirst().orElse(null);
				String tip = c == null ? "": String.valueOf(org.dbgl.gui.LongToolTips.textOf(c));
				check("the " + (label ? "label": "field") + " of memsize says so, with its explanation: " + tip.lines().findFirst().orElse(""),
					tip.startsWith("memsize   [dosbox]") && tip.contains(text("dialog.template.memorysize.tooltip")) && tip.contains(text("dialog.template.moresettings.default") + ": "));
			}
		});

		System.out.println("3 set up Windows 95/98");
		File cd = new File(here.getParentFile(), "cd"), setup = new File(cd, "WIN98");
		Files.createDirectories(setup.toPath());
		for (String name: new String[] {"PRECOPY1.CAB", "WIN98_21.CAB", "SETUP.EXE"})
			Files.write(new File(setup, name).toPath(), new byte[] {1});
		SettingsService.getInstance().setValue("gui", "win9xsetup", cd.getPath());
		String found = text("dialog.win3setup.foundwindowsonly");
		String foundStart = found.substring(0, found.indexOf("{0}"));
		window("set up Windows 95/98 with a source in its field", parent, () -> new org.dbgl.gui.dialog.Win9xSetupDialog(parent, versions).open(), shell -> {
			List<String> shown = texts(shell);
			check("what was found shows at once: " + shown.stream().filter(t -> t.startsWith(foundStart)).findFirst().orElse("-"),
				shown.stream().anyMatch(t -> t.startsWith(foundStart) && t.contains("Windows 98")));
			List<Control> controls = new ArrayList<>();
			all(shell, controls);
			int title = -1, floppy = -1;
			for (int i = 0; i < controls.size(); i++)
				if (controls.get(i) instanceof Label l) {
					if (l.getText().equals(text("dialog.win3shared.gametitle")))
						title = i;
					else if (l.getText().equals(text("dialog.win9xsetup.bootfloppy")))
						floppy = i;
				}
			check("the title stands above the boot floppy", (title >= 0) && (floppy > title));
		});

		// a CD that does not start the computer: the boot floppy, and what the window says of it
		java.util.Map<String, byte[]> onCd = new java.util.LinkedHashMap<>();
		for (String name: List.of("SETUP.EXE", "PRECOPY1.CAB", "PRECOPY2.CAB", "W98SETUP.BIN", "WIN98_21.CAB", "WIN98_22.CAB"))
			onCd.put(name, new byte[] {1});
		File iso = new File(here.getParentFile(), "w98.iso"), boot = new File(here.getParentFile(), "a boot floppy.img"), plain = new File(here.getParentFile(), "data.img");
		Files.write(iso.toPath(), Dbgl0102Tests.smallCd(null, onCd, false));
		java.util.Map<String, byte[]> onFloppy = new java.util.LinkedHashMap<>();
		onFloppy.put("IO.SYS", "Starting Windows 98...".getBytes(StandardCharsets.ISO_8859_1));
		onFloppy.put("COMMAND.COM", "Befehl oder Dateiname nicht gefunden".getBytes(StandardCharsets.ISO_8859_1));
		Files.write(boot.toPath(), org.dbgl.util.FloppyWriter.fat12(onFloppy, "BOOT"));
		Files.write(plain.toPath(), org.dbgl.util.FloppyWriter.fat12(java.util.Map.of("README.TXT", new byte[] {1}), "DATA"));
		String floppyOf = TextService.getInstance().get("dialog.win9xsetup.floppyof", new Object[] {"Windows 98"});
		SettingsService.getInstance().setValue("gui", "win9xsetup", iso.getPath());
		SettingsService.getInstance().setValue("gui", "win9xsetupfloppy", boot.getPath());
		window("set up Windows 95/98 from a CD that does not start, with a boot floppy", parent, () -> new org.dbgl.gui.dialog.Win9xSetupDialog(parent, versions).open(), shell -> {
			List<String> shown = texts(shell);
			check("the boot floppy is named as one, with its Windows and language: " + shown.stream().filter(t -> t.contains(floppyOf)).findFirst().orElse("-"),
				shown.stream().anyMatch(t -> t.startsWith(foundStart) && t.contains(floppyOf) && t.contains(java.util.Locale.GERMAN.getDisplayName(java.util.Locale.ENGLISH))));
			check("CD and floppy are kept for the next time", iso.getPath().equals(SettingsService.getInstance().getValue("gui", "win9xsetup"))
					&& boot.getPath().equals(SettingsService.getInstance().getValue("gui", "win9xsetupfloppy")));
		});
		SettingsService.getInstance().setValue("gui", "win9xsetupfloppy", plain.getPath());
		window("set up Windows 95/98 with a floppy that has no system", parent, () -> new org.dbgl.gui.dialog.Win9xSetupDialog(parent, versions).open(), shell -> {
			List<String> shown = texts(shell);
			check("\"" + text("dialog.win9xsetup.floppyinvalid") + "\" below its field", shown.contains(text("dialog.win9xsetup.floppyinvalid")));
			List<Control> controls = new ArrayList<>();
			all(shell, controls);
			check("the setup cannot be started", controls.stream().anyMatch(c -> (c instanceof Button b) && b.getText().equals(text("dialog.win3setup.start")) && !b.getEnabled()));
		});

		System.out.println("4 add a Windows 95/98 game, add a Windows 3.x game");
		window("add a Windows 95/98 game", parent, () -> new org.dbgl.gui.dialog.Win9xGameDialog(parent, versions, null).open(), shell -> {
			check("its title is that of its entry", (shell.getText() + "...").equals(text("dialog.main.menu.win9xgame")));
			List<Control> controls = new ArrayList<>();
			all(shell, controls);
			check("the Windows that is there can be chosen",
				controls.stream().anyMatch(c -> (c instanceof org.eclipse.swt.widgets.Combo combo) && java.util.Arrays.stream(combo.getItems()).anyMatch(i -> i.contains("WIN98"))));
		});

		window("add a Windows 3.x game", parent, () -> new org.dbgl.gui.dialog.Win3SharedDialog(parent, versions).open(),
			shell -> check("its title is that of its entry", (shell.getText() + "...").equals(text("dialog.main.menu.win3shared"))));

		org.dbgl.gui.DosboxStatusWindow[] status = {null};
		Shell[] front = {null};
		status[0] = org.dbgl.gui.DosboxStatusWindow.open("dosbox", true);
		front[0] = parent.getDisplay().getActiveShell();
		check("the status window of a game started by a shortcut is not the active window", (status[0] != null) && ((front[0] == null) || !front[0].getText().startsWith(org.dbgl.gui.DosboxStatusWindow.TITLE)));
		for (Shell s: parent.getDisplay().getShells())
			if (!s.isDisposed() && s.getText().startsWith(org.dbgl.gui.DosboxStatusWindow.TITLE))
				s.close();

		System.out.println("5 the help beside a window");
		// alpha 60: the window says briefly what it does, the rest is in the help: its button, F1, the topic of the window
		Consumer<Shell> help = shell -> {
			List<Control> controls = new ArrayList<>();
			all(shell, controls);
			Button button = (Button)controls.stream().filter(c -> (c instanceof Button b) && b.getText().equals(text("dialog.main.menu.help").replace("&", ""))).findFirst().orElse(null);
			check("it has a help button", button != null);
			if (button == null)
				return;
			boolean[] done = {false};
			shell.getDisplay().timerExec(1200, () -> {
				done[0] = true;
				Shell beside = java.util.Arrays.stream(shell.getDisplay().getShells()).filter(s -> !s.isDisposed() && s.isVisible() && (s.getParent() == shell)).findFirst().orElse(null);
				check("the help opens beside it", beside != null);
				if (beside == null)
					return;
				check("both can be used", (beside.getStyle() & SWT.APPLICATION_MODAL) == 0);
				List<Control> inHelp = new ArrayList<>();
				all(beside, inHelp);
				org.eclipse.swt.widgets.List topics = (org.eclipse.swt.widgets.List)inHelp.stream().filter(c -> c instanceof org.eclipse.swt.widgets.List).findFirst().orElseThrow();
				String title = topics.getSelection()[0];
				check("at a topic with its text: " + title, texts(beside).contains(title) && (texts(beside).size() > 8));
				button.notifyListeners(SWT.Selection, new org.eclipse.swt.widgets.Event());
				check("not a second time", java.util.Arrays.stream(shell.getDisplay().getShells()).filter(s -> !s.isDisposed() && (s.getParent() == shell)).count() == 1);
				topics.select(topics.getItemCount() - 1);
				topics.notifyListeners(SWT.Selection, new org.eclipse.swt.widgets.Event());
				check("another topic: " + topics.getSelection()[0], texts(beside).contains(topics.getSelection()[0]) && !texts(beside).contains(title));
				beside.close();
			});
			org.eclipse.swt.widgets.Event f1 = new org.eclipse.swt.widgets.Event();
			f1.keyCode = SWT.F1;
			button.notifyListeners(SWT.KeyDown, f1); // opened with the key, asked for again with the button
			while (!done[0] && !shell.isDisposed()) // the window is closed when this is done
				if (!shell.getDisplay().readAndDispatch())
					shell.getDisplay().sleep();
		};
		window("clean up the database", parent, () -> new org.dbgl.gui.dialog.DatabaseCleanupDialog(parent, here).open(), help);
		window("import from LaunchBox", parent, () -> org.dbgl.gui.dialog.StoreImportDialog.forLaunchBox(parent, List.of(), versions, x, Set.of(), "info").open(), help);
		File win3 = new File(dosroot, "WIN3/WINDOWS");
		Files.createDirectories(new File(win3, "SYSTEM").toPath());
		Files.write(new File(win3, "WIN.COM").toPath(), new byte[] {'M', 'Z'});
		Files.writeString(new File(win3, "SYSTEM.INI").toPath(), "[boot]\r\ndisplay.drv=vga.drv\r\n[drivers]\r\nwave=sndblst2.drv\r\n[sndblst.drv]\r\nport=240\r\nint=5\r\ndmachannel=1\r\n");
		window("drivers of Windows 3.x", parent, () -> new org.dbgl.gui.dialog.Win3DriversDialog(parent, ofGame, new File(win3, "WIN.COM")).open(), help);

		window("mount a drive", parent, () -> new org.dbgl.gui.dialog.EditMountDialog(parent, "", 'C').open(), help);
		window("add a game step by step", parent, () -> new org.dbgl.gui.dialog.wizard.AddGameWizardDialog(parent).open(), help);
		window("edit a DOSBox version", parent, () -> new org.dbgl.gui.dialog.EditDosboxVersionDialog(parent, false, versions.get(0)).open(), help);
		window("edit a template", parent, () -> new org.dbgl.gui.dialog.EditTemplateDialog(parent, null).open(), help);
		window("edit a profile", parent, () -> new org.dbgl.gui.dialog.EditSingleProfileDialog(parent, null, null, false).open(), help);

		System.out.println("6 a game that does not start, and what is new");
		Object[] next = {null};
		window("why a game on a Windows does not start", parent, () -> new org.dbgl.gui.dialog.StartProblemDialog(parent, profileOf(now.get(), ofGame)).open(),
			shell -> check("nothing to start by hand there", !texts(shell).contains(text("dialog.startproblem.manual")) && texts(shell).contains(text("dialog.startproblem.nostart"))));
		Files.createDirectories(new File(dosroot, "DOSGAME").toPath());
		Files.write(new File(dosroot, "DOSGAME/GAME.EXE").toPath(), new byte[] {'M', 'Z'});
		Profile dos = ProfileFactory.create(x, (org.dbgl.model.aggregate.Template)null);
		dos.setTitle("Z game");
		dos.getConfiguration().getAutoexec().load(List.of("mount C \"DOSGAME\"", "C:", "cd \\", "GAME.EXE", "exit"), null, null);
		Profile ofDos = new ProfileRepository().add(dos);
		// alpha 61: what a new DOSBox takes over from the one before it: its profiles first, then settings and files
		File older = new File(here, "DOSBox-X-old");
		Files.createDirectories(new File(older, "roms").toPath());
		Files.writeString(new File(older, "dosbox-x.conf").toPath(), "[sdl]\noutput=ttf\n[dosbox]\nmemsize=16\n[cpu]\ncore=auto\n[autoexec]\n");
		Files.write(new File(older, "dosbox-x").toPath(), new byte[] {1});
		Files.writeString(new File(older, "roms/MT32_CONTROL.ROM").toPath(), "rom");
		DosboxVersion previous = new DosboxVersionRepository().add(DosboxVersionFactory.create("DOSBox-X old", SettingsService.DOSBOX_X_DOSBOX_FAM.title_, "2026.10.01", false, true, false,
			new java.util.LinkedHashMap<>(), "DOSBox-X-old", "", "", "DOSBox-X-old/dosbox-x.conf"));
		previous.resetAndLoadConfiguration();
		org.dbgl.gui.controls.DosboxHandoverDialog.Result[] handed = {null};
		byte[] confOfX = Files.readAllBytes(x.getConfigurationCanonicalFile().toPath());
		window("take over from an older DOSBox", parent, () -> handed[0] = org.dbgl.gui.controls.DosboxHandoverDialog.open(parent, x, null, List.of(x, previous), v -> v == previous ? 3: 0, v -> 0), shell -> {
			List<Control> controls = new ArrayList<>();
			all(shell, controls);
			org.eclipse.swt.widgets.Table table = (org.eclipse.swt.widgets.Table)controls.stream().filter(c -> c instanceof org.eclipse.swt.widgets.Table).findFirst().orElseThrow();
			List<String> ticked = java.util.Arrays.stream(table.getItems()).filter(org.dbgl.gui.controls.CheckColumn::checked).map(i -> i.getText(0) + " " + i.getText(1)).toList();
			check("profiles, settings and files are ticked: " + ticked, (ticked.size() == 3) && ticked.get(0).equals(text("dialog.dosboxhandover.profiles") + " 3") && ticked.get(1).equals("[sdl] output ttf") && ticked.get(2).startsWith("roms/"));
			((Button)controls.stream().filter(c -> (c instanceof Button b) && b.getText().equals(text("dialog.gamesettings.apply"))).findFirst().orElseThrow()).notifyListeners(org.eclipse.swt.SWT.Selection, new org.eclipse.swt.widgets.Event());
		});
		check("taken over: the file is there, the setting too, the profiles are left to the main window", new File(dbx, "roms/MT32_CONTROL.ROM").isFile() && new File(older, "roms/MT32_CONTROL.ROM").isFile()
				&& Files.readString(x.getConfigurationCanonicalFile().toPath()).contains("output=ttf") && (handed[0] != null) && handed[0].profiles() && !handed[0].asDefault());
		Files.write(x.getConfigurationCanonicalFile().toPath(), confOfX);
		new DosboxVersionRepository().remove(previous);
		org.dbgl.util.DosboxUpdateChecker.Release next84 = new org.dbgl.util.DosboxUpdateChecker.Release(SettingsService.DOSBOX_X_DOSBOX_FAM.title_, "2027.02.01", "u",
			List.<String[]>of(new String[] {"dosbox-x_2027.02.01_amd64.AppImage.zip", "u", ""}));
		window("download a DOSBox", parent, () -> org.dbgl.gui.controls.DosboxDownload.open(parent, List.of(next84), r -> false, here, versions), shell -> {
			List<Control> controls = new ArrayList<>();
			all(shell, controls);
			check("the version before it is chosen to take over from", controls.stream().anyMatch(c -> (c instanceof org.eclipse.swt.widgets.Combo b) && b.getText().equals("DOSBox-X") && (b.getItemCount() == 2)));
		});

		// alpha 61: the tried settings, a line with a box for each: own values are not ticked, and any can be declined
		Profile reunion = ProfileFactory.create(x, (org.dbgl.model.aggregate.Template)null);
		reunion.setTitle("DOOM");
		reunion.getConfiguration().getAutoexec().load(List.of("mount C \"DOSGAME\"", "C:", "cd \\", "GAME.EXE", "exit"), null, null);
		Profile ofTried = new ProfileRepository().add(reunion);
		java.util.function.BiFunction<String, String, org.dbgl.util.ProfileFindings.Finding> line = (setting, own) -> new org.dbgl.util.ProfileFindings.Finding(ofTried, x, org.dbgl.util.ProfileFindings.GAME_SETTINGS,
			new Object[] {setting, "220", "240", "DOOM", own}, setting, true, "setgamesettings", new org.dbgl.util.ProfileFindings.Fix() {
				@Override
				public void apply(Profile prof, List<DosboxVersion> all) {
					// only chosen here
				}

				@Override
				public void edit(Profile prof, org.dbgl.util.ProfileFindings.ConfText file) {
					// only chosen here
				}
			}, false);
		List<org.dbgl.util.ProfileFindings.Finding> lines = List.of(line.apply("[cpu] cycles", ""), line.apply("[dosbox] memsize", "own"), line.apply("[dos] xms", ""), line.apply("[sblaster] sbtype", ""));
		java.util.Map<Profile, List<org.dbgl.util.ProfileFindings.Finding>> taken = new java.util.HashMap<>();
		window("tried settings", parent, () -> taken.putAll(org.dbgl.gui.controls.GameSettingsDialog.open(parent, java.util.Map.of(ofTried, lines))), shell -> {
			List<Control> controls = new ArrayList<>();
			all(shell, controls);
			org.eclipse.swt.widgets.Table table = (org.eclipse.swt.widgets.Table)controls.stream().filter(c -> c instanceof org.eclipse.swt.widgets.Table).findFirst().orElseThrow();
			java.util.function.Supplier<String> ticks = () -> java.util.Arrays.stream(table.getItems()).map(i -> org.dbgl.gui.controls.CheckColumn.checked(i) ? "x": "-").collect(java.util.stream.Collectors.joining());
			Consumer<Integer> press = row -> {
				table.setSelection(row);
				org.eclipse.swt.widgets.Event space = new org.eclipse.swt.widgets.Event();
				space.character = ' ';
				table.notifyListeners(org.eclipse.swt.SWT.KeyDown, space);
			};
			// the heading of the game, its three settings, the heading of its sound card with one
			check("the own value and the sound card not ticked, and said so: " + ticks.get(), ticks.get().equals("-x-x--") && table.getItem(2).getText(3).equals(text("dialog.gamesettings.own"))
					&& table.getItem(4).getText(3).equals(text("dialog.checkprofiles.gamesettings.sound")));
			press.accept(0); // the box of the heading: all of its lines, not those of the next one
			check("all of a heading: " + ticks.get(), ticks.get().equals("-xxx--"));
			press.accept(0);
			press.accept(4);
			check("none, and the other heading: " + ticks.get(), ticks.get().equals("-----x"));
			table.selectAll(); // a heading and its lines at once: on, not on and off again
			org.eclipse.swt.widgets.Event both = new org.eclipse.swt.widgets.Event();
			both.character = ' ';
			table.notifyListeners(org.eclipse.swt.SWT.KeyDown, both);
			check("everything selected: " + ticks.get(), ticks.get().equals("-xxx--")); // (the sound card was on: off)
			press.accept(0);
			press.accept(1);
			((Button)controls.stream().filter(c -> (c instanceof Button b) && b.getText().equals(text("dialog.gamesettings.apply"))).findFirst().orElseThrow()).notifyListeners(org.eclipse.swt.SWT.Selection, new org.eclipse.swt.widgets.Event());
		});
		check("only the one ticked is taken over", List.of(lines.get(0)).equals(taken.get(ofTried)));
		org.dbgl.util.StartProblems.remember(ofDos.getId(), new org.dbgl.util.StartProblems.Start("dosbox -conf x", List.of("LOG: fine", "WARNING: something not found"), 0, 1200));
		window("why a game does not start", parent, () -> next[0] = new org.dbgl.gui.dialog.StartProblemDialog(parent, ofDos).open(), shell -> {
			List<String> said = texts(shell);
			check("the last start with its meaning", said.contains(text("dialog.startproblem.start")) && said.contains(text("dialog.startproblem.endedatonce"))
					&& said.stream().anyMatch(t -> t.contains("GAME.EXE")));
			check("the check of the profile", said.contains(text("dialog.startproblem.found")));
			String note = text("dialog.checkprofiles.runpcap").split("(?<=:)", 2)[0];
			check("a note not called one twice", said.stream().noneMatch(t -> t.startsWith(note)));
			check("the striking line of the log, not the other", said.contains("WARNING: something not found") && !said.contains("LOG: fine"));
			List<Control> controls = new ArrayList<>();
			all(shell, controls);
			controls.stream().filter(c -> (c instanceof Button b) && b.getText().equals(text("dialog.startproblem.manual"))).findFirst().orElseThrow().notifyListeners(SWT.Selection, new org.eclipse.swt.widgets.Event());
		});
		check("a start by hand is chosen", next[0] == org.dbgl.gui.dialog.StartProblemDialog.Next.MANUAL);
		int[] asked = {-1};
		org.dbgl.gui.DosboxStatusWindow.setWhyHandler(id -> asked[0] = id);
		org.dbgl.gui.DosboxStatusWindow.showAfterQuickExit("dosbox", List.of("LOG: fine"), 1, 900, 4711);
		while (parent.getDisplay().readAndDispatch()) {
			// until its lines are shown
		}
		for (Shell s: parent.getDisplay().getShells())
			if (!s.isDisposed() && s.getText().startsWith(org.dbgl.gui.DosboxStatusWindow.TITLE)) {
				List<Control> controls = new ArrayList<>();
				all(s, controls);
				controls.stream().filter(c -> (c instanceof Button b) && b.getText().equals(text("dialog.main.profile.startproblem"))).findFirst()
						.ifPresent(b -> b.notifyListeners(SWT.Selection, new org.eclipse.swt.widgets.Event()));
			}
		check("the status window of a failed start asks why, for its profile", asked[0] == 4711);
		org.dbgl.gui.DosboxStatusWindow.setWhyHandler(null);
		List<String> shown = new ArrayList<>();
		window("what is new", parent, () -> new org.dbgl.gui.dialog.WhatsNewDialog(parent, "New", List.of("a notice"), shown::add, shown::add).open(), shell -> {
			List<Control> controls = new ArrayList<>();
			all(shell, controls);
			List<Control> buttons = controls.stream().filter(c -> (c instanceof Button b) && b.getText().equals(text("dialog.whatsnew.show"))).toList();
			check("a button for each point", buttons.size() == org.dbgl.gui.dialog.WhatsNewDialog.items().size());
			buttons.get(1).notifyListeners(SWT.Selection, new org.eclipse.swt.widgets.Event());
			check("it opens its novelty, the window stays", shown.equals(List.of(org.dbgl.gui.dialog.WhatsNewDialog.TARGETS.get(1))) && !shell.isDisposed());
			check("the notice of the start", texts(shell).contains("a notice"));
		});

		window("switch the DOSBox version: all buttons there, however narrow", parent, () -> new org.dbgl.gui.dialog.SwitchDosboxVersionDialog(parent, List.of(profileOf(now.get(), ofGame))).open(), shell -> {
			for (int width: new int[] {1300, 620, 1300}) {
				shell.setSize(width, 680);
				long until = System.currentTimeMillis() + 600;
				while (System.currentTimeMillis() < until)
					shell.getDisplay().readAndDispatch();
				List<Control> controls = new ArrayList<>();
				all(shell, controls);
				for (String key: new String[] {"button.cancel", "dialog.switchdosbox.savereport", "dialog.main.menu.help"}) {
					Control c = controls.stream().filter(o -> (o instanceof Button b) && b.getText().equals(text(key).replace("&", ""))).findFirst().orElse(null);
					org.eclipse.swt.graphics.Rectangle at = c == null ? null: shell.getDisplay().map(c.getParent(), shell, c.getBounds());
					check(width + ": " + key + " " + at, (at != null) && (at.width > 30) && (at.x >= 0) && (at.x + at.width <= shell.getClientArea().width));
				}
			}
		});

		System.out.println("7 the menus of the main window");
		// not online: a newer DOSBox-X than the one entered here was asked about in the middle of this (2027-01-01, on GitHub)
		SettingsService.getInstance().setBooleanValue("dosbox", "checkforupdates", false);
		Profile itself = profile(x, "ZZ the Windows itself", base, null);
		// alpha 61: copied: a folder, a hard disk file and a profile of its own, not write-protected, the original as it was
		System.out.println("a copy of a Windows");
		Win9xSetup.noteInfo(base, "Windows 98", "de");
		base.setReadOnly();
		itself.resetAndLoadConfiguration();
		File copyFolder = org.dbgl.util.Win9xCopy.freeFolder(base);
		check("its folder: " + copyFolder.getName(), copyFolder.getName().equals("WIN982") && !copyFolder.exists());
		try {
			org.dbgl.util.Win9xCopy.copy(base, copyFolder, new java.util.concurrent.atomic.AtomicInteger(), () -> true);
			check("stopped", false);
		} catch (java.io.IOException e) {
			check("stopped: nothing stays", !copyFolder.exists() && base.isFile());
		}
		File copied = org.dbgl.util.Win9xCopy.copy(base, copyFolder, new java.util.concurrent.atomic.AtomicInteger(), () -> false);
		check("the same content", java.util.Arrays.equals(Files.readAllBytes(base.toPath()), Files.readAllBytes(copied.toPath())));
		check("only the disk and what was noted of it", Set.of(copyFolder.list()).equals(Set.of(Win9xSetup.BASE, Win9xSetup.INFO)) && Win9xSetup.info(copied)[1].equals("de"));
		check("not write-protected, the original is", !Win9xSetup.isFrozen(copied) && Win9xSetup.isFrozen(base));
		String copyTitle = org.dbgl.util.Win9xCopy.freeTitle(itself.getTitle(), List.of(itself.getTitle()));
		Profile ofCopy = org.dbgl.util.Win9xCopy.profile(itself, base, copied, copyTitle);
		List<Profile> withCopy = new ProfileRepository().list("", "", versions);
		check("its profile starts the copy", copied.getCanonicalFile().equals(Win9xSetup.baseOf(profileOf(withCopy, ofCopy)).getCanonicalFile())
				&& profileOf(withCopy, ofCopy).getTitle().equals("ZZ the Windows itself (2)"));
		check("the other one the original", base.getCanonicalFile().equals(Win9xSetup.baseOf(profileOf(withCopy, itself)).getCanonicalFile()));
		check("the games are those of the original", game.getCanonicalFile().equals(Win9xSetup.gameOf(profileOf(withCopy, ofGame)).getCanonicalFile()) && Win9xSetup.games(copied).isEmpty());
		// on another drive, say: in a folder outside of dosroot
		File otherDrive = new File(here.getParentFile(), "other drive");
		File far = org.dbgl.util.Win9xCopy.copy(base, org.dbgl.util.Win9xCopy.freeFolder(base, otherDrive), new java.util.concurrent.atomic.AtomicInteger(), () -> false);
		Profile ofFar = org.dbgl.util.Win9xCopy.profile(itself, base, far, "ZY elsewhere");
		check("a copy elsewhere: " + far.getParentFile().getName(), far.getParentFile().equals(new File(otherDrive, "WIN982"))
				&& far.getCanonicalFile().equals(Win9xSetup.baseOf(profileOf(new ProfileRepository().list("", "", versions), ofFar)).getCanonicalFile()));
		check("games can be added to that too", Win9xSetup.allBases(dosroot).stream().anyMatch(b -> b.getAbsoluteFile().equals(far.getAbsoluteFile())));
		check("games can be added to it", Win9xSetup.allBases(dosroot).stream().anyMatch(b -> b.getAbsoluteFile().equals(copied.getAbsoluteFile())));
		org.dbgl.gui.dialog.MainWindow[] main = {null};
		window("main window", parent, () -> (main[0] = new org.dbgl.gui.dialog.MainWindow()).open(), shell -> {
			Menu bar = shell.getMenuBar();
			MenuItem integration = null;
			if (bar != null)
				for (MenuItem top: bar.getItems())
					if (top.getMenu() != null)
						for (MenuItem item: top.getMenu().getItems())
							if (item.getText().equals(text("dialog.main.menu.windowssub")))
								integration = item;
			check("the profiles menu has \"" + text("dialog.main.menu.windowssub") + "\"", (integration != null) && (integration.getMenu() != null));
			if ((integration != null) && (integration.getMenu() != null)) {
				List<String> entries = new ArrayList<>();
				for (MenuItem item: integration.getMenu().getItems())
					entries.add((item.getStyle() & SWT.SEPARATOR) != 0 ? "-": item.getText());
				check("its entries in their order: " + entries, entries.equals(List.of(text("dialog.main.menu.win3shared"), text("dialog.main.menu.win9xgame"), "-",
					text("dialog.main.menu.win3setup"), text("dialog.main.menu.win9xsetup"))));
			}
			// the context menu of a game on a Windows 95/98: its entry between the series and "check profile", lines around it
			List<Control> controls = new ArrayList<>();
			all(shell, controls);
			org.eclipse.swt.widgets.Table table = (org.eclipse.swt.widgets.Table)controls.stream()
				.filter(c -> (c instanceof org.eclipse.swt.widgets.Table t) && (t.getMenu() != null) && (t.getItemCount() >= 3)).findFirst().orElse(null);
			check("the list of profiles with its three profiles", table != null);
			if (table != null) {
				table.setSelection(0);
				table.notifyListeners(SWT.Selection, new org.eclipse.swt.widgets.Event());
				table.getMenu().notifyListeners(SWT.Show, new org.eclipse.swt.widgets.Event());
				List<String> entries = new ArrayList<>();
				for (MenuItem item: table.getMenu().getItems())
					entries.add((item.getStyle() & SWT.SEPARATOR) != 0 ? "-": item.getText());
				for (MenuItem item: table.getMenu().getItems())
					if (item.getText().equals(text("dialog.main.profile.win9xoptions")) && (item.getMenu() != null)) { // alpha 61: in three blocks
						List<String> options = new ArrayList<>();
						for (MenuItem i: item.getMenu().getItems())
							options.add((i.getStyle() & SWT.SEPARATOR) != 0 ? "-": i.getText());
						List<String> wanted = new ArrayList<>();
						for (String key: new String[] {"dialog.main.profile.win9xstart", "dialog.win9xlinked.title", "dialog.win9xinfo.title", "-", "dialog.main.profile.win9xexchange",
								"dialog.main.profile.win9xfiles", "-", "dialog.main.profile.win9xverify", "dialog.main.profile.win9xreset"})
							wanted.add(key.equals("-") ? "-": key.endsWith(".title") ? text(key) + "...": Win9xSetup.menuLabel(TextService.getInstance(), key));
						check("the options of the game: " + options, options.equals(wanted));
					}
				int at = entries.indexOf(text("dialog.main.profile.win9xoptions"));
				check("the context menu has \"" + text("dialog.main.profile.win9xoptions") + "\"", at > 0);
				if (at > 0)
					check("between lines, after the series and before \"check profile\": " + entries.subList(Math.max(0, at - 2), Math.min(entries.size(), at + 3)),
						"-".equals(entries.get(at - 1)) && "-".equals(entries.get(at + 1)) && (entries.indexOf(text("dialog.main.profile.seriesparts")) == at - 2)
								&& (entries.indexOf(text("dialog.main.profile.checkprofile")) > at));
				// alpha 61: the exchange drive of the Windows itself: not while it is write-protected; taken away only where there is one
				String drive = Win9xSetup.menuLabel(TextService.getInstance(), "dialog.main.profile.win9xexchange"), gone = text("dialog.main.profile.win9xexchangeremove");
				for (boolean frozen: new boolean[] {true, false}) {
					if (!frozen) {
						new File(windows, Win9xSetup.CHECKSUM).delete();
						base.setWritable(true);
						try {
							Win9xExchange.createEmpty(Win9xExchange.of(base));
						} catch (java.io.IOException e) {
							check("an exchange drive for the Windows: " + e, false);
						}
					}
					table.setSelection(table.getItemCount() - 2); // (the last one is its copy)
					table.notifyListeners(SWT.Selection, new org.eclipse.swt.widgets.Event());
					table.getMenu().notifyListeners(SWT.Show, new org.eclipse.swt.widgets.Event());
					MenuItem create = null, remove = null;
					for (MenuItem item: table.getMenu().getItems())
						if (item.getText().equals(text("dialog.main.profile.win9xoptions")) && (item.getMenu() != null))
							for (MenuItem i: item.getMenu().getItems()) {
								if (frozen && i.getText().equals(text("dialog.main.profile.win9xcopy")))
									check("copying right above write-protecting, below a line", item.getMenu().getItem(item.getMenu().indexOf(i) + 1).getText()
											.equals(Win9xSetup.menuLabel(TextService.getInstance(), "dialog.main.profile.win9xfreeze"))
											&& ((item.getMenu().getItem(item.getMenu().indexOf(i) - 1).getStyle() & SWT.SEPARATOR) != 0));
								if (frozen && i.getText().equals(Win9xSetup.menuLabel(TextService.getInstance(), "dialog.main.profile.win9xverify")))
									check("write-protecting right above checking it", item.getMenu().getItem(item.getMenu().indexOf(i) - 1).getText()
											.equals(Win9xSetup.menuLabel(TextService.getInstance(), "dialog.main.profile.win9xfreeze")));
								create = i.getText().equals(drive) ? i: create;
								remove = i.getText().equals(gone) ? i: remove;
							}
					check("the Windows itself, " + (frozen ? "write-protected: no": "unlocked: an") + " exchange drive to create", (create != null) && (create.isEnabled() == !frozen));
					check("and " + (frozen ? "none": "one") + " to take away", (remove != null) && (remove.isEnabled() == !frozen));
				}
				table.setSelection(0);
				table.notifyListeners(SWT.Selection, new org.eclipse.swt.widgets.Event());
				// alpha 61: what the main window offers after a game was added, taken over into its file
				Runnable[] accept = new Runnable[1];
				int[] waited = {0};
				accept[0] = () -> {
					Shell offer = java.util.Arrays.stream(shell.getDisplay().getShells()).filter(s -> !s.isDisposed() && s.isVisible() && s.getText().equals(text("dialog.gamesettings.title"))).findFirst().orElse(null);
					if (offer == null) {
						if (waited[0]++ < 40)
							shell.getDisplay().timerExec(250, accept[0]);
						return;
					}
					List<Control> inOffer = new ArrayList<>();
					all(offer, inOffer);
					((Button)inOffer.stream().filter(c -> (c instanceof Button b) && b.getText().equals(text("dialog.gamesettings.apply"))).findFirst().orElseThrow()).notifyListeners(SWT.Selection, new org.eclipse.swt.widgets.Event());
				};
				shell.getDisplay().timerExec(500, accept[0]);
				try {
					Profile added = new ProfileRepository().list("", null, versions).stream().filter(p -> p.getTitle().equals("DOOM")).findFirst().orElseThrow();
					added.resetAndLoadConfiguration();
					added.setTitle("Command & Conquer");
					new ProfileRepository().update(added);
					List<String> before = Files.readAllLines(added.getConfigurationCanonicalFile().toPath());
					java.lang.reflect.Method offer = org.dbgl.gui.dialog.MainWindow.class.getDeclaredMethod("offerGameSettings", Set.class);
					offer.setAccessible(true);
					offer.invoke(main[0], Set.of(added.getId()));
					List<String> after = new ArrayList<>(Files.readAllLines(added.getConfigurationCanonicalFile().toPath()));
					check("the tried setting offered by the main window is in the file, and nothing else changed: " + after, after.remove("memsize=32") && after.equals(before) && after.contains("GAME.EXE"));
				} catch (ReflectiveOperationException | java.io.IOException | java.sql.SQLException e) {
					check("the tried settings offered by the main window: " + (e.getCause() == null ? e: e.getCause()), false);
				}
				// alpha 60: "Show" of each novelty opens a window, with a profile chosen its own one and not the help
				for (String targets: org.dbgl.gui.dialog.WhatsNewDialog.TARGETS) {
					String[] title = {null};
					Runnable[] look = new Runnable[1];
					int[] tries = {0};
					look[0] = () -> {
						Shell opened = java.util.Arrays.stream(shell.getDisplay().getShells()).filter(s -> !s.isDisposed() && s.isVisible() && (s.getParent() == shell)).reduce((a, b) -> b).orElse(null);
						if ((opened == null) && (tries[0]++ < 40)) {
							shell.getDisplay().timerExec(250, look[0]);
							return;
						}
						if (opened != null) {
							title[0] = opened.getText();
							opened.close();
						}
					};
					shell.getDisplay().timerExec(800, look[0]);
					try {
						java.lang.reflect.Method show = org.dbgl.gui.dialog.MainWindow.class.getDeclaredMethod("showNovelty", String.class);
						show.setAccessible(true);
						show.invoke(main[0], targets);
					} catch (ReflectiveOperationException e) {
						check("novelty " + targets + ": " + e.getCause(), false);
					}
					boolean inHelp = text("dialog.main.menu.helptopics").replace("&", "").replace("...", "").equals(title[0]);
					check("the novelty " + targets + " opens \"" + title[0] + "\"", (title[0] != null) && (inHelp == targets.startsWith("help:")));
				}
			}
		});

		System.out.println(failed_.isEmpty() ? "WINDOW TESTS OK (" + checks_ + " checks)": "WINDOW TESTS FAILED (" + failed_.size() + " of " + checks_ + "): " + failed_);
		System.exit(failed_.isEmpty() ? 0: 1);
	}

	private static Profile profileOf(List<Profile> all, Profile wanted) {
		return all.stream().filter(p -> p.getId() == wanted.getId()).findFirst().orElseThrow();
	}

	/** the profile of a game on a Windows 95/98 as "Add Windows 95/98 game" makes it */
	private static Profile profile(DosboxVersion x, String title, File game, File cd) throws Exception {
		File dosroot = FileLocationService.getInstance().getDosroot();
		Profile p = ProfileFactory.create(x, (org.dbgl.model.aggregate.Template)null);
		p.setTitle(title);
		p.getConfiguration().getAutoexec().load(
			Win9xSetup.profileLines(org.dbgl.util.FilesUtils.makeRelativeTo(dosroot, game).getPath(), cd == null ? List.of(): List.of(cd.getAbsolutePath())), null, null);
		Win9xStart.writeFloppy(game, null, "en", Win9xStart.texts("en"));
		p.getConfiguration().getAutoexec().addMount(Win9xStart.mountLine(org.dbgl.util.FilesUtils.makeRelativeTo(dosroot, Win9xStart.floppyOf(game)).getPath()));
		return new ProfileRepository().add(p);
	}
}
