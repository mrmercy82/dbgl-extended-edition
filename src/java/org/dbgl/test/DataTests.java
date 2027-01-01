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
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipFile;
import org.dbgl.gui.thread.ExportThread;
import org.dbgl.gui.thread.ImportThread;
import org.dbgl.model.GamePack;
import org.dbgl.model.Link;
import org.dbgl.model.NativeCommand;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.entity.GamePackEntry;
import org.dbgl.model.factory.DosboxVersionFactory;
import org.dbgl.model.factory.ProfileFactory;
import org.dbgl.model.repository.DosboxVersionRepository;
import org.dbgl.model.repository.ProfileRepository;
import org.dbgl.service.FileLocationService;
import org.dbgl.service.ImportExportProfilesService;
import org.dbgl.service.SettingsService;
import org.dbgl.util.BulkUndo;
import org.dbgl.util.XmlUtils;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.ProgressBar;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;


/**
 * alpha 59: checks of what changes or carries the data of the user, with a database and files of its own: undoing a change
 * of many profiles (BulkUndo), and profiles exported to a package and imported again (the export and import threads the
 * windows use). Started in an empty folder, which becomes a DBGL of its own, like {@link WindowTests}; prints a line per
 * check and ends with 0 if all are right.
 */
public final class DataTests {

	private static final List<String> failed_ = new ArrayList<>();
	private static final String CONF = "[sdl]\noutput=surface\nmapperfile=mapper.map\n[dosbox]\nmemsize=16\n[cpu]\ncore=auto\ncycles=auto\n[autoexec]\n";
	private static int checks_;
	private static List<DosboxVersion> versions_;

	private DataTests() {
	}

	private static void check(String what, boolean right) {
		checks_++;
		System.out.println((right ? "  ok      ": "  WRONG   ") + what);
		if (!right)
			failed_.add(what);
	}

	private static void same(String what, Object expected, Object actual) {
		boolean right = java.util.Objects.equals(expected, actual);
		check(right ? what: what + ": expected <" + expected + ">, is <" + actual + ">", right);
	}

	private static DosboxVersion dosbox(String title, String family, String version, String folder, String conf) throws Exception {
		File dir = new File(folder).getCanonicalFile();
		Files.createDirectories(dir.toPath());
		Files.writeString(new File(dir, conf).toPath(), CONF);
		Files.write(new File(dir, "dosbox").toPath(), new byte[] {1});
		DosboxVersion v = new DosboxVersionRepository().add(
			DosboxVersionFactory.create(title, family, version, title.equals("One"), true, false, new java.util.LinkedHashMap<>(), folder, "", "", folder + "/" + conf));
		v.resetAndLoadConfiguration();
		return v;
	}

	/** a profile with something in every field, its game in dosroot/&lt;folder&gt; */
	private static Profile profile(DosboxVersion v, String title, String folder, NativeCommand... commands) throws Exception {
		File game = new File(FileLocationService.getInstance().getDosroot(), folder);
		Files.createDirectories(new File(game, "DATA").toPath());
		Files.write(new File(game, "GAME.EXE").toPath(), (title + " program").getBytes(StandardCharsets.UTF_8));
		Files.write(new File(game, "SETUP.EXE").toPath(), new byte[] {2});
		Files.write(new File(game, "DATA/LEVEL.DAT").toPath(), new byte[] {0, 1, (byte)0xFF, 13, 10});
		Profile p = ProfileFactory.create(v, (org.dbgl.model.aggregate.Template)null);
		p.setTitle(title);
		p.setDeveloper("Entwickler & Söhne");
		p.setPublisher("Verlag <1>");
		p.setGenre("Action");
		p.setYear("1994");
		p.setStatus("Done");
		p.setFavorite(true);
		p.setNotes("First line\nSecond line: ä ö ü ß é\n\nEnd ]]> of " + title);
		p.setSetupFileLocation(folder + File.separator + "SETUP.EXE");
		p.setSetupParams("/s");
		p.setAltExeFileLocations(new String[] {folder + File.separator + "GAME.EXE", ""});
		p.setAltExeParams(new String[] {"/alt", ""});
		Link[] links = p.getLinks().clone();
		links[0] = new Link("Manual", "https://example.org/a?b=1&c=2");
		p.setLinks(links);
		String[] custom = p.getCustomStrings().clone();
		for (int i = 0; i < custom.length; i++)
			custom[i] = "own " + i;
		p.setCustomStrings(custom);
		p.setCustomInts(new int[] {42, 7});
		p.setSeries("A series", 3);
		p.setStartHint("Hint at the start");
		p.setGameVersion("1.2b");
		p.setLanguages("de,en");
		p.getConfiguration().getAutoexec().load(List.of("mount c \"" + folder + "\"", "c:", "GAME.EXE /go"), null, null);
		p.setValue("cpu", "cycles", "12000");
		List<NativeCommand> list = new ArrayList<>(Arrays.asList(commands));
		NativeCommand.insertDosboxCommand(list);
		p.setNativeCommands(list);
		return new ProfileRepository().add(p);
	}

	private static Profile now(Profile p) throws Exception {
		Profile found = new ProfileRepository().list("", "", versions_).stream().filter(x -> x.getId() == p.getId()).findFirst().orElseThrow();
		found.resetAndLoadConfiguration();
		return found;
	}

	private static byte[] conf(Profile p) throws Exception {
		return Files.readAllBytes(p.getConfigurationCanonicalFile().toPath());
	}

	private static String commands(Profile p) {
		return p.getNativeCommands().stream().map(c -> c.isDosboxCommand() ? "DOSBOX": c.getCommand().getPath() + "|" + c.getParameters() + "|" + c.isWaitFor() + "|" + c.getOrderNr()).toList().toString();
	}

	/** runs a thread of a window to its end, as the window does: the display goes on meanwhile */
	private static void run(Thread t, Display display) {
		t.start();
		while (t.isAlive())
			if (!display.readAndDispatch())
				try {
					Thread.sleep(5);
				} catch (InterruptedException e) {
					return;
				}
		while (display.readAndDispatch()) {
			// what the thread left to do
		}
	}

	private static void undo(DosboxVersion one, DosboxVersion two) throws Exception {
		System.out.println("1 undo a change of several profiles");
		ProfileRepository repo = new ProfileRepository();
		Profile a = profile(one, "Undo A", "UNDOA"), b = profile(one, "Undo B", "UNDOB"), c = profile(one, "Undo C", "UNDOC");
		BulkUndo.clearAll();
		byte[] confA = conf(a), confB = conf(b), confC = conf(c);
		java.util.Properties fieldsA = BulkUndo.fieldsOf(now(a)), fieldsB = BulkUndo.fieldsOf(now(b));
		int[] told = {0};
		BulkUndo.onChange(() -> told[0]++);

		// a change of everything the undo keeps: settings, the DOSBox version, the fields of the database
		BulkUndo.remember("Change\nof three", List.of(now(a), now(b), now(c)));
		for (Profile p: List.of(now(a), now(b))) {
			p.setTitle("changed " + p.getTitle());
			p.setNotes("other notes");
			p.setYear("2001");
			p.setSeries("", 0);
			p.setFavorite(false);
			p.setGameVersion("");
			p.setLinks(Arrays.stream(p.getLinks()).map(l -> new Link("", "")).toArray(Link[]::new));
			p.setCustomInts(new int[] {0, 0});
			p.setValue("cpu", "cycles", "max");
			p.setDosboxVersion(two);
			repo.update(p);
		}
		check("the change is in the files", !Arrays.equals(confA, conf(a)) && !Arrays.equals(confB, conf(b)));
		same("one change remembered", 1, BulkUndo.count());
		same("its name in one line, for three profiles", "Change of three/3", BulkUndo.last() == null ? null: BulkUndo.last().label() + "/" + BulkUndo.last().profiles());
		String preview = BulkUndo.preview(versions_, 100);
		check("the look before names the setting, the DOSBox version and the title", preview.contains("[cpu] cycles: max -> 12000") && preview.contains("DOSBox: Two -> One") && preview.contains("title: "));

		// one of them first, the others stay remembered
		same("only one of them brought back", List.of(a.getId()), BulkUndo.undo(versions_, Set.of(a.getId())));
		check("its file is byte for byte as before", Arrays.equals(confA, conf(a)));
		same("its fields are as before", fieldsA, BulkUndo.fieldsOf(now(a)));
		same("its DOSBox version is as before", one.getId(), now(a).getDosboxVersion().getId());
		check("the other one is still changed", !Arrays.equals(confB, conf(b)));
		same("the others are still remembered", 2, BulkUndo.last() == null ? 0: BulkUndo.last().profiles());

		// a profile that is gone does not stop the others
		repo.remove(now(c), true, false, false);
		same("the rest brought back, without the removed profile", List.of(b.getId()), BulkUndo.undo(versions_));
		check("the second file is byte for byte as before", Arrays.equals(confB, conf(b)));
		same("the second fields are as before", fieldsB, BulkUndo.fieldsOf(now(b)));
		same("nothing left to undo", 0, BulkUndo.count());
		check("the button was told of each step", told[0] >= 3);
		check("the third was not touched before it was removed", confC.length > 0);

		// several changes, the newest first; more than are kept
		for (int i = 1; i <= BulkUndo.STEPS + 2; i++) {
			BulkUndo.remember("step " + i, List.of(now(a)));
			Profile p = now(a);
			p.setValue("cpu", "cycles", String.valueOf(1000 * i));
			repo.update(p);
		}
		same("as many changes kept as promised", BulkUndo.STEPS, BulkUndo.count());
		same("the newest is the first to be undone", "step " + (BulkUndo.STEPS + 2), BulkUndo.last().label());
		BulkUndo.undo(versions_);
		same("one step back", String.valueOf(1000 * (BulkUndo.STEPS + 1)), now(a).getConfiguration().getValue("cpu", "cycles"));
		BulkUndo.undo(versions_);
		same("two steps back", String.valueOf(1000 * BulkUndo.STEPS), now(a).getConfiguration().getValue("cpu", "cycles"));

		// a file in the old code page of Windows: as it was after the undo, and the look before shows it
		BulkUndo.clearAll();
		File file = b.getConfigurationCanonicalFile();
		byte[] old = "[cpu]\r\ncycles=5000\r\n[autoexec]\r\nrem Größe\r\nmount c UNDOB\r\nc:\r\nGAME.EXE\r\n".getBytes(Charset.forName("windows-1252"));
		Files.write(file.toPath(), old);
		BulkUndo.remember("old code page", List.of(now(b)));
		Files.write(file.toPath(), new String(old, Charset.forName("windows-1252")).replace("5000", "6000").getBytes(Charset.forName("windows-1252")));
		String oldPreview = BulkUndo.preview(versions_, 100);
		check("the look before works with a file in the code page of Windows: " + oldPreview.replace('\n', ' '), oldPreview.contains("[cpu] cycles: 6000 -> 5000"));
		BulkUndo.undo(versions_);
		check("that file is byte for byte as before", Arrays.equals(old, Files.readAllBytes(file.toPath())));
		BulkUndo.onChange(null);
	}

	private static void exportAndImport(DosboxVersion one, Shell shell) throws Exception {
		System.out.println("2 export profiles to a package and import them again");
		Text log = new Text(shell, SWT.MULTI);
		ProgressBar bar = new ProgressBar(shell, SWT.NONE);
		Label status = new Label(shell, SWT.NONE);
		Profile a = profile(one, "Export A", "EXPA", new NativeCommand("tools/before.bat", "/a", "tools", true, 0), new NativeCommand("tools/after.bat", "/b x", "tools", false, 2));
		Profile b = profile(one, "Export B", "EXPB", new NativeCommand("tools/onlyb.bat", "", "tools", true, 0));
		for (Profile p: List.of(a, b)) {
			Files.createDirectories(p.getCanonicalCaptures().toPath());
			Files.write(new File(p.getCanonicalCaptures(), "shot.png").toPath(), new byte[] {9, 8, 7});
		}
		// a mapper file of its own for the first
		File mapper = new File(a.getConfigurationCanonicalFile().getPath().replace(".conf", ".map"));
		Files.writeString(mapper.toPath(), "key_a \"key 4\"\n");
		Profile withMapper = now(a);
		withMapper.setValue("sdl", "mapperfile", mapper.getName());
		new ProfileRepository().update(withMapper);
		a = now(a);
		b = now(b);
		check("the mapper file is one of the profile", a.getCustomMapperFile() != null);
		String commandsA = commands(a), commandsB = commands(b);
		// as in the window right after they were added there: without a number yet, only the place in the list counts
		for (Profile p: List.of(a, b))
			p.setNativeCommands(new ArrayList<>(p.getNativeCommands().stream()
					.map(c -> c.isDosboxCommand() ? c: new NativeCommand(c.getCommand().getPath(), c.getParameters(), c.getCwd().getPath(), c.isWaitFor(), -1)).toList()));

		GamePack out = new GamePack();
		out.getEntries().add(new GamePackEntry(0, a, out));
		out.getEntries().add(new GamePackEntry(1, b, out));
		out.setTitle("Package");
		out.setAuthor("Tester");
		out.setNotes("Notes ]]> of the package");
		out.setCapturesAvailable(true);
		out.setMapperfilesAvailable(true);
		out.setNativecommandsAvailable(true);
		out.setGamedataAvailable(true);
		File zip = new File(new File(".").getCanonicalFile().getParentFile(), "package.dbgl.zip");
		ExportThread export = new ExportThread(log, bar, status, out, zip);
		run(export, shell.getDisplay());
		check("the export went without an error", export.isEverythingOk());

		GamePack in = new GamePack(zip);
		try (ZipFile z = new ZipFile(zip)) {
			ImportExportProfilesService.doImport(XmlUtils.getDocumentBuilder().parse(z.getInputStream(z.getEntry(ImportExportProfilesService.PROFILES_XML))), in);
		}
		same("title, author and notes of the package", "Package/Tester/Notes ]]> of the package", in.getTitle() + "/" + in.getAuthor() + "/" + in.getNotes());
		same("two profiles", 2, in.getEntries().size());
		same("one DOSBox version for both", 1, in.getDosboxVersions().size());
		for (GamePackEntry e: in.getEntries()) {
			e.getProfile().setDosboxVersion(one); // as the window does it with the version chosen
			e.setBaseDir("IMPORTED");
		}
		int before = new ProfileRepository().list("", "", versions_).size();
		ImportThread imp = new ImportThread(log, bar, status, in, false, false, true, true);
		run(imp, shell.getDisplay());
		check("the import went without an error", imp.isEverythingOk());
		List<Profile> all = new ProfileRepository().list("", "", versions_);
		same("two profiles more", before + 2, all.size());
		Map<Profile, String> expected = new java.util.LinkedHashMap<>();
		expected.put(a, commandsA);
		expected.put(b, commandsB);
		for (Map.Entry<Profile, String> e: expected.entrySet()) {
			Profile from = e.getKey();
			String folder = from == a ? "EXPA": "EXPB";
			Profile to = now(all.stream().filter(p -> p.getTitle().equals(from.getTitle()) && (p.getId() != from.getId())).findFirst().orElseThrow());
			java.util.Properties f = BulkUndo.fieldsOf(from), t = BulkUndo.fieldsOf(to);
			for (String k: new java.util.TreeSet<>(f.stringPropertyNames()))
				if (!k.equals("setup") && !k.matches("alt\\d")) // those two are paths: in the new folder now
					same(from.getTitle() + ", " + k, f.getProperty(k), t.getProperty(k));
			same(from.getTitle() + ", setup in the new folder", new File(new File("IMPORTED", folder), "SETUP.EXE").getPath(), to.getSetupString());
			same(from.getTitle() + ", other program in the new folder", new File(new File("IMPORTED", folder), "GAME.EXE").getPath(), to.getAltExeStrings()[0]);
			same(from.getTitle() + ", its commands before and after the game", e.getValue(), commands(to));
			same(from.getTitle() + ", a setting of its own", "12000", to.getConfiguration().getValue("cpu", "cycles"));
			same(from.getTitle() + ", its program", "GAME.EXE", new File(to.getConfiguration().getAutoexec().getMain()).getName());
			File target = new File(FileLocationService.getInstance().getDosroot(), "IMPORTED/" + folder), source = new File(FileLocationService.getInstance().getDosroot(), folder);
			for (String name: List.of("GAME.EXE", "SETUP.EXE", "DATA/LEVEL.DAT"))
				check(from.getTitle() + ", the file " + name + " byte for byte", new File(target, name).isFile()
						&& Arrays.equals(Files.readAllBytes(new File(source, name).toPath()), Files.readAllBytes(new File(target, name).toPath())));
			check(from.getTitle() + ", its screenshot", new File(to.getCanonicalCaptures(), "shot.png").isFile());
			check(from.getTitle() + ", a folder for screenshots of its own", !to.getCanonicalCaptures().equals(from.getCanonicalCaptures()));
			if (from == a)
				check("its mapper file", (to.getCustomMapperFile() != null) && !to.getCustomMapperFile().equals(from.getCustomMapperFile())
						&& Files.readString(to.getCustomMapperFile().toPath()).startsWith("key_a"));
		}
		same("the profiles exported are as they were", commandsA + commandsB, commands(now(a)) + commands(now(b)));

		// the list as an XML file (no package): written without an error, and well-formed
		File xml = new File(zip.getParentFile(), "list.xml");
		ImportExportProfilesService.export(List.of(now(a), now(b)), null, null, xml);
		same("the list as XML has both profiles", 2, XmlUtils.getDocumentBuilder().parse(xml).getElementsByTagName("profile").getLength());
	}

	/** alpha 59: games outside of the DOSroot, as a package and back */
	private static void outsideGames(DosboxVersion one, Shell shell) throws Exception {
		System.out.println("3 games outside of the DOSroot");
		File top = new File(new File(".").getCanonicalFile().getParentFile(), "my games").getCanonicalFile(), dos = new File(top, "DOS");
		String[] names = {"OWNMOUNT", "INMOUNT", "BYDOSBOX"};
		for (String n: names) {
			Files.createDirectories(new File(dos, n + "/DATA").toPath());
			Files.writeString(new File(dos, n + "/GAME.EXE").toPath(), n);
			Files.writeString(new File(dos, n + "/DATA/LEVEL.DAT").toPath(), "level of " + n);
		}
		Files.writeString(new File(dos, "OWNMOUNT/CD.ISO").toPath(), "cd in the game");
		Files.writeString(new File(top, "ELSEWHERE.ISO").toPath(), "cd elsewhere");
		// the third game is on a drive of the DOSBox version only
		DosboxVersion mounting = dosbox("Mounting", SettingsService.OFFICIAL_DOSBOX_FAM.title_, "0.74-2", "DOSBox-3", "dosbox.conf");
		Files.writeString(new File("DOSBox-3/dosbox.conf").toPath(), CONF + "mount c \"" + dos + "\"\n");
		mounting.resetAndLoadConfiguration();
		versions_ = java.util.stream.Stream.concat(versions_.stream(), java.util.stream.Stream.of(mounting)).toList();
		String[][] lines = {
				{"mount c \"" + new File(dos, names[0]) + "\"", "imgmount d \"" + new File(dos, "OWNMOUNT/CD.ISO") + "\" -t iso", "imgmount e \"" + new File(top, "ELSEWHERE.ISO") + "\" -t iso", "c:", "GAME.EXE"},
				{"mount c \"" + dos + "\"", "c:", "cd \\INMOUNT", "GAME.EXE /x"}, {"c:", "cd \\BYDOSBOX", "GAME.EXE"}};
		List<Profile> profiles = new ArrayList<>();
		for (int i = 0; i < names.length; i++) {
			DosboxVersion v = i == 2 ? mounting: one;
			Profile p = ProfileFactory.create(v, (org.dbgl.model.aggregate.Template)null);
			p.setTitle("Outside " + names[i]);
			p.setSetupFileLocation(new File(dos, names[i] + "/GAME.EXE").getPath());
			Link[] links = p.getLinks().clone();
			links[0] = new Link("Data", new File(dos, names[i] + "/DATA/LEVEL.DAT").getPath());
			links[1] = new Link("Page", "https://example.org/");
			p.setLinks(links);
			p.getConfiguration().getAutoexec().load(List.of(lines[i]), v.getConfiguration().getAutoexec().getMountingpoints(), null);
			profiles.add(now(new ProfileRepository().add(p)));
			Files.createDirectories(profiles.get(i).getCanonicalCaptures().toPath());
		}
		List<byte[]> before = new ArrayList<>();
		List<java.util.Properties> fields = new ArrayList<>();
		for (Profile p: profiles) {
			before.add(conf(p));
			fields.add(BulkUndo.fieldsOf(p));
		}
		// one folder in the DOSroot has the name of one outside
		Profile inside = profile(one, "Inside", "OWNMOUNT");
		GamePack out = new GamePack();
		for (Profile p: profiles)
			out.getEntries().add(new GamePackEntry(out.getEntries().size(), p, out));
		out.getEntries().add(new GamePackEntry(out.getEntries().size(), now(inside), out));
		Files.createDirectories(inside.getCanonicalCaptures().toPath());
		for (String s: List.of("Title", "Author", "Notes")) {
			out.setTitle(s);
			out.setAuthor(s);
			out.setNotes(s);
		}
		out.setGamedataAvailable(true);
		Text log = new Text(shell, SWT.MULTI);
		ProgressBar bar = new ProgressBar(shell, SWT.NONE);
		Label status = new Label(shell, SWT.NONE);
		File zip = new File(top.getParentFile(), "outside.dbgl.zip");
		ExportThread export = new ExportThread(log, bar, status, out, zip);
		run(export, shell.getDisplay());
		check("the export went without an error", export.isEverythingOk());
		check("told what is not in it: " + log.getText().replace('\n', ' '), log.getText().contains("ELSEWHERE.ISO") && !log.getText().contains("CD.ISO: "));
		same("the places in the package", "[OWNMOUNT_2, DOS\\INMOUNT, DOS\\BYDOSBOX, OWNMOUNT]", out.getEntries().stream().map(GamePackEntry::getGameDirAsDosString).toList().toString());
		for (int i = 0; i < names.length; i++) {
			check(names[i] + ": the file of the profile here is as it was", Arrays.equals(before.get(i), conf(profiles.get(i))));
			same(names[i] + ": the profile here is as it was", fields.get(i), BulkUndo.fieldsOf(now(profiles.get(i))));
			same(names[i] + ": and as it is loaded, too", fields.get(i), BulkUndo.fieldsOf(profiles.get(i)));
		}
		GamePack in = new GamePack(zip);
		try (ZipFile z = new ZipFile(zip)) {
			String xml = new String(z.getInputStream(z.getEntry(ImportExportProfilesService.PROFILES_XML)).readAllBytes(), StandardCharsets.UTF_8);
			same("the only path of this computer in the package is that of the image elsewhere", "", String.join("|", xml.lines().filter(l -> l.contains(top.getPath()) && !l.contains("ELSEWHERE.ISO") && !l.trim().equals("mount C \"" + dos + "\"")
					&& !l.trim().equals("mount c \"" + dos + "\"")).toList()));
			ImportExportProfilesService.doImport(XmlUtils.getDocumentBuilder().parse(z.getInputStream(z.getEntry(ImportExportProfilesService.PROFILES_XML))), in);
		}
		for (GamePackEntry e: in.getEntries()) {
			e.getProfile().setDosboxVersion(e.getProfile().getTitle().endsWith("BYDOSBOX") ? mounting: one);
			e.setBaseDir("BACK");
		}
		ImportThread imp = new ImportThread(log, bar, status, in, false, false, true, true);
		run(imp, shell.getDisplay());
		check("the import went without an error", imp.isEverythingOk());
		File back = new File(FileLocationService.getInstance().getDosroot(), "BACK").getCanonicalFile();
		String[] places = {"OWNMOUNT_2", "DOS/INMOUNT", "DOS/BYDOSBOX"};
		List<Profile> all = new ProfileRepository().list("", "", versions_);
		for (int i = 0; i < names.length; i++) {
			int id = profiles.get(i).getId();
			String title = profiles.get(i).getTitle();
			Profile to = now(all.stream().filter(p -> p.getTitle().equals(title) && (p.getId() != id)).findFirst().orElseThrow());
			File game = new File(back, places[i]);
			same(names[i] + ": its program is the one of the package", new File(game, "GAME.EXE"), new File(FileLocationService.getInstance().getDosroot(), to.getConfiguration().getAutoexec().getGameMain()).getCanonicalFile());
			same(names[i] + ": with its files", names[i] + "/level of " + names[i], Files.readString(new File(game, "GAME.EXE").toPath()) + "/" + Files.readString(new File(game, "DATA/LEVEL.DAT").toPath()));
			check(names[i] + ": DOSBox reaches the program: " + to.getConfigurationString().replaceAll("\\s+", " "), !to.getConfiguration().getAutoexec().isIncomplete(to.getNettoMountingPoints()));
			same(names[i] + ": started in the folder it was", i == 0 ? "cd \\": "cd \\" + names[i], to.getConfigurationString().lines().filter(l -> l.startsWith("cd ")).findFirst().orElse("-"));
			same(names[i] + ": its setup", new File(game, "GAME.EXE"), new File(FileLocationService.getInstance().getDosroot(), to.getSetupString()).getCanonicalFile());
			same(names[i] + ": its link", new File(game, "DATA/LEVEL.DAT"), new org.dbgl.model.FileLocation(to.getLinks()[0].getDestination(), FileLocationService.getInstance().dataRelative()).getCanonicalFile());
			same(names[i] + ": the link to a page", "https://example.org/", to.getLinks()[1].getDestination());
		}
		String conf = now(all.stream().filter(p -> p.getTitle().endsWith("OWNMOUNT") && (p.getId() != profiles.get(0).getId())).findFirst().orElseThrow()).getConfigurationString();
		check("the image in the game folder went along, the other one is still found here: " + conf, conf.contains("BACK" + File.separator + "OWNMOUNT_2" + File.separator + "CD.ISO") && conf.contains(new File(top, "ELSEWHERE.ISO").getPath()));

		// without the games all paths stay as they are
		out.setGamedataAvailable(false);
		File only = new File(top.getParentFile(), "settings.dbgl.zip");
		run(new ExportThread(log, bar, status, out, only), shell.getDisplay());
		try (ZipFile z = new ZipFile(only)) {
			check("only the settings: the paths stay", new String(z.getInputStream(z.getEntry(ImportExportProfilesService.PROFILES_XML)).readAllBytes(), StandardCharsets.UTF_8).contains(new File(dos, "OWNMOUNT").getPath()));
		}
	}

	private static Object field(Object o, Class<?> c, String name) throws Exception {
		java.lang.reflect.Field f = c.getDeclaredField(name);
		f.setAccessible(true);
		return f.get(o);
	}

	private static void controls(org.eclipse.swt.widgets.Control c, List<org.eclipse.swt.widgets.Control> into) {
		into.add(c);
		if (c instanceof org.eclipse.swt.widgets.Composite p)
			for (org.eclipse.swt.widgets.Control k: p.getChildren())
				controls(k, into);
	}

	/** alpha 59: the tabs above the list in the real main window: the choice comes back; and the disabled profiles */
	/** alpha 59: games started from outside: the database is free while they run, their play time comes in later */
	private static void playTimes(DosboxVersion one) throws Exception {
		System.out.println("3b play times of games started from outside");
		ProfileRepository repo = new ProfileRepository();
		Profile a = profile(one, "Played A", "PLAYEDA"), b = profile(one, "Played B", "PLAYEDB");
		int sessions = repo.listPlaySessions().size();
		File pending = new File(FileLocationService.getInstance().getDataDir(), "db/playtime-pending.txt"), work = new File(pending.getPath() + ".work");
		check("nothing noted", !org.dbgl.util.PendingPlayTime.isAny() && org.dbgl.util.PendingPlayTime.takeOver().isEmpty());
		long began = System.currentTimeMillis() - 7200000;
		org.dbgl.util.PendingPlayTime.note(a.getId(), began, 600);
		Files.move(pending.toPath(), work.toPath()); // a DBGL that ended before it was done
		org.dbgl.util.PendingPlayTime.note(b.getId(), began, 60);
		org.dbgl.util.PendingPlayTime.note(a.getId(), began + 900000, 30);
		org.dbgl.util.PendingPlayTime.note(999999, began, 30); // deleted meanwhile
		Files.writeString(pending.toPath(), "12 3", java.nio.file.StandardOpenOption.APPEND); // cut off
		java.util.Set<Integer> played = org.dbgl.util.PendingPlayTime.takeOver();
		check("those played: " + played, played.containsAll(List.of(a.getId(), b.getId())));
		same("the time of the first", 630, (int)now(a).getProfileStats().getPlayTime());
		same("the time of the second", 60, (int)now(b).getProfileStats().getPlayTime());
		same("a session for each, none for a profile that is gone", sessions + 3, repo.listPlaySessions().size());
		check("the files are gone", !pending.exists() && !work.exists());
		org.dbgl.util.PendingPlayTime.takeOver();
		same("nothing counts twice", 630, (int)now(a).getProfileStats().getPlayTime());

		check("no game from outside runs", !org.dbgl.util.PendingPlayTime.isGameRunning());
		try (java.io.Closeable running = org.dbgl.util.PendingPlayTime.gameRuns()) {
			check("one runs: no update meanwhile", org.dbgl.util.PendingPlayTime.isGameRunning());
		}
		check("it ended", !org.dbgl.util.PendingPlayTime.isGameRunning());

		org.dbgl.service.DatabaseService.getInstance().shutdown();
		File[] locks = pending.getParentFile().listFiles((d, n) -> n.endsWith(".lck"));
		check("the database is free while the game runs", (locks == null) || (locks.length == 0));
		same("and can be opened again after it", "Played A", now(a).getTitle());

		if (org.dbgl.util.SystemUtils.IS_LINUX) {
			File desktop = new File(System.getProperty("user.home"), "Desktop"); // (a home of its own here; not made if there is none)
			if (desktop.isDirectory() && (desktop.list().length == 0)) {
				org.dbgl.util.ExecuteUtils.createShortcut(now(a));
				String shortcut = Files.readString(desktop.listFiles()[0].toPath());
				check("a shortcut starts the game by DBGL: " + shortcut, shortcut.contains("--run") && shortcut.contains(String.valueOf(a.getId())) && !shortcut.contains("-conf"));
			}
		}
		repo.remove(a, false, false, false);
		repo.remove(b, false, false, false);
	}

	private static void mainWindow() throws Exception {
		System.out.println("4 the tabs of the main window");
		java.lang.reflect.Field fresh = null;
		for (java.lang.reflect.Field f: org.dbgl.service.DatabaseService.class.getDeclaredFields())
			if (f.getName().toLowerCase().contains("initializednew"))
				fresh = f;
		fresh.setAccessible(true);
		fresh.set(org.dbgl.service.DatabaseService.getInstance(), false); // else DBGL looks for a DOSBox
		SettingsService settings = SettingsService.getInstance();
		settings.setValue("gui", "whatsnewversion", org.dbgl.constants.Constants.PROGRAM_VERSION);
		settings.setBooleanValue(org.dbgl.gui.dialog.WelcomeWizard.SECTION, org.dbgl.gui.dialog.WelcomeWizard.SHOWN, true);
		settings.setIntValue("gui", "noimagestab", 1);
		settings.setBooleanValue("gui", "profilewarnings", true);
		settings.setBooleanValue("dosbox", "checkforupdates", false);
		settings.setBooleanValue("dosbox", "checkversionsatstartup", false);
		settings.setIntValue("gui", "filtertab", 0);
		new org.dbgl.model.repository.FilterRepository().add(new org.dbgl.model.entity.Filter("Mine", "GAM.TITLE LIKE 'Undo%'"));

		org.dbgl.gui.dialog.MainWindow window = new org.dbgl.gui.dialog.MainWindow();
		Display display = Display.getDefault();
		boolean[] ran = {false};
		display.timerExec(4000, () -> {
			Shell shell = null;
			try {
				Class<?> c = org.dbgl.gui.dialog.MainWindow.class;
				org.eclipse.swt.custom.CTabFolder tabs = (org.eclipse.swt.custom.CTabFolder)field(window, c, "filterFolder_");
				shell = tabs.getShell();
				org.dbgl.gui.controls.ProfilesList table = (org.dbgl.gui.controls.ProfilesList)field(window, c, "profileTable_");
				java.util.function.Supplier<List<Profile>> rows = () -> {
					try {
						@SuppressWarnings("unchecked")
						List<Profile> l = (List<Profile>)field(window, c, "profilesList_");
						return l;
					} catch (Exception e) {
						throw new IllegalStateException(e);
					}
				};
				java.util.function.Supplier<String> chosen = () -> Arrays.stream(table.getSelectionIndices()).mapToObj(i -> rows.get().get(i).getTitle() + "#" + rows.get().get(i).getId()).toList().toString();
				java.util.function.Consumer<String> tab = name -> {
					for (int i = 0; i < tabs.getItemCount(); i++)
						if (tabs.getItem(i).getText().trim().equals(name)) {
							tabs.setSelection(i);
							org.eclipse.swt.widgets.Event e = new org.eclipse.swt.widgets.Event();
							e.item = tabs.getItem(i);
							tabs.notifyListeners(SWT.Selection, e);
							return;
						}
					throw new IllegalStateException("no tab " + name);
				};
				java.util.function.Supplier<String> names = () -> Arrays.stream(tabs.getItems()).map(i -> i.getText().trim()).toList().toString();
				org.dbgl.service.ITextService text = org.dbgl.service.TextService.getInstance();
				String all = text.get("dialog.main.allprofiles"), problems = text.get("dialog.main.problemprofiles"), noImages = text.get("dialog.main.noimageprofiles");
				same("the tabs", List.of(all, "Mine", problems, noImages).toString(), names.get());
				int count = rows.get().size(), at = -1;
				for (int i = 0; i < count; i++)
					if (rows.get().get(i).getTitle().equals("Export A") && (new org.dbgl.model.ThumbInfo(rows.get().get(i).getCapturesString()).getAllThumbs().length > 0))
						at = i;
				table.setSelection(at);
				String mine = chosen.get();
				Profile p = rows.get().get(at);
				tab.accept(noImages);
				same("the profile with a picture is not in that tab, and none is chosen there", "[]", chosen.get());
				tab.accept("Mine");
				same("nor in that of the user", "[]", chosen.get());
				tab.accept(all);
				same("back in the first tab it is chosen again", mine, chosen.get());
				tab.accept(problems);
				tab.accept(all);
				same("the same after the tab with problems", mine, chosen.get());
				tab.accept("Mine");
				table.setSelection(1);
				String other = chosen.get();
				tab.accept(all);
				same("one chosen in another tab stays chosen", other, chosen.get());

				table.setSelection(at);
				byte[] conf = conf(p);
				java.util.Properties fields = BulkUndo.fieldsOf(now(p));
				java.lang.reflect.Method disable = c.getDeclaredMethod("disableProfiles", int[].class);
				disable.setAccessible(true);
				disable.invoke(window, (Object)table.getSelectionIndices());
				same("disabled: one less", count - 1, rows.get().size());
				check("it is not in the list", rows.get().stream().noneMatch(x -> x.getId() == p.getId()));
				same("another one is chosen", 1, table.getSelectionCount());
				same("no other tab", List.of(all, "Mine", problems, noImages).toString(), names.get());
				for (String t: List.of("Mine", problems, noImages)) {
					tab.accept(t);
					check("nor in the tab " + t, rows.get().stream().noneMatch(x -> x.getId() == p.getId()));
				}
				tab.accept(all);
				Profile stored = now(p);
				check("known in the database", stored.isDisabled());
				new ProfileRepository().update(stored);
				check("still disabled after it was edited", now(p).isDisabled());
				Profile copy = new ProfileRepository().duplicate(now(p));
				check("a copy of it is not disabled", !now(copy).isDisabled());
				new ProfileRepository().remove(now(copy), true, true, true);

				// the window with the disabled ones
				Runnable look = () -> {
					Shell dialog = Arrays.stream(display.getShells()).filter(x -> x.getText().equals(text.get("dialog.disabledprofiles.title"))).findFirst().orElseThrow();
					List<org.eclipse.swt.widgets.Control> controls = new ArrayList<>();
					controls(dialog, controls);
					org.eclipse.swt.widgets.Table list = (org.eclipse.swt.widgets.Table)controls.stream().filter(x -> x instanceof org.eclipse.swt.widgets.Table).findFirst().orElseThrow();
					java.util.function.Consumer<String> press = key -> controls.stream().filter(x -> (x instanceof org.eclipse.swt.widgets.Button b) && b.getText().equals(text.get(key))).findFirst().orElseThrow()
							.notifyListeners(SWT.Selection, new org.eclipse.swt.widgets.Event());
					try {
						same("the window has it", "1 " + p.getId() + " " + p.getTitle(), list.getItemCount() + " " + list.getItem(0).getText(0) + " " + list.getItem(0).getText(1));
						java.util.Date since = new ProfileRepository().listDisabled().get(p.getId()).since();
						check("with the day: " + since, (Math.abs(System.currentTimeMillis() - since.getTime()) < 600_000) && list.getItem(0).getText(2).equals(text.toString(since, java.text.DateFormat.SHORT)));
						same("in the statistics, no remark", "\u2713/", list.getItem(0).getText(3) + "/" + list.getItem(0).getText(4));
						list.setSelection(0);
						list.notifyListeners(SWT.Selection, new org.eclipse.swt.widgets.Event());
						press.accept("dialog.disabledprofiles.remark");
						Text remark = (Text)Arrays.stream(list.getChildren()).filter(x -> x instanceof Text).findFirst().orElseThrow();
						remark.setText("waits for a patch, \u00e4\u00f6\u00fc");
						press.accept("dialog.disabledprofiles.statistics");
						ProfileRepository.Disabled d = new ProfileRepository().listDisabled().get(p.getId());
						same("remark and statistics are saved", "waits for a patch, \u00e4\u00f6\u00fc|true", d.remark() + "|" + d.noStatistics());
						same("and shown", "/" + d.remark(), list.getItem(0).getText(3) + "/" + list.getItem(0).getText(4));
						press.accept("dialog.disabledprofiles.remark");
						((Text)Arrays.stream(list.getChildren()).filter(x -> x instanceof Text).findFirst().orElseThrow()).setText("");
						press.accept("dialog.main.profile.enable");
						same("enabled: gone from the window", 0, list.getItemCount());
					} catch (Exception e) {
						e.printStackTrace();
						check("disabled profiles: " + e, false);
					} finally {
						dialog.close();
					}
				};
				java.lang.reflect.Method open = c.getDeclaredMethod("doDisabledProfiles", java.util.Set.class);
				open.setAccessible(true);
				display.timerExec(1500, look);
				open.invoke(window, java.util.Set.of());
				same("enabled again: all as before", count, rows.get().size());
				same("and it is chosen", mine, chosen.get());
				check("its file was not touched", Arrays.equals(conf, conf(p)));
				same("nor its fields", fields, BulkUndo.fieldsOf(now(p)));

				// removed while disabled: nothing is left of it
				disable.invoke(window, (Object)table.getSelectionIndices());
				new ProfileRepository().remove(now(p), true, false, false);
				same("a removed profile leaves nothing", java.util.Set.of(), new ProfileRepository().disabledIds());
				ran[0] = true;
			} catch (Throwable e) {
				e.printStackTrace();
				check("main window: " + e, false);
			} finally {
				if (shell != null)
					shell.close();
			}
		});
		window.open();
		check("the main window was opened and closed", ran[0]);
	}


	/** what "Check profiles" says of a kind about the profile as its file is now, and the file after its solution ("-": none) */
	private static String[] found(Profile p, String kind) throws Exception {
		Profile read = now(p);
		List<org.dbgl.util.ProfileFindings.Finding> all = org.dbgl.util.ProfileFindings.collect(List.of(read), versions_, org.dbgl.service.TextService.getInstance()).profiles().getOrDefault(read, List.of());
		List<org.dbgl.util.ProfileFindings.Finding> of = all.stream().filter(f -> f.kind().equals(kind)).toList();
		if (of.isEmpty())
			return new String[] {"nothing of " + all.stream().map(org.dbgl.util.ProfileFindings.Finding::kind).toList(), "-"};
		return new String[] {of.get(0).text(), of.get(0).fixable() ? org.dbgl.util.ProfileFindings.readable(org.dbgl.util.ProfileFindings.preview(read, of, versions_)[1], read): "-"};
	}

	/** the tried settings told, a line each, and the file after all of them */
	private static String[] tried(Profile p) throws Exception {
		Profile read = now(p);
		List<org.dbgl.util.ProfileFindings.Finding> of = org.dbgl.util.ProfileFindings.collect(List.of(read), versions_, org.dbgl.service.TextService.getInstance()).profiles().getOrDefault(read, List.of()).stream()
				.filter(f -> f.kind().equals("gamesettings")).toList();
		if (of.isEmpty())
			return new String[] {"nothing", "-"};
		return new String[] {String.join("\n", of.stream().map(org.dbgl.util.ProfileFindings.Finding::text).toList()), org.dbgl.util.ProfileFindings.readable(org.dbgl.util.ProfileFindings.preview(read, of, versions_)[1], read)};
	}

	/** alpha 61: the tried settings for a game, as its DOSBox version writes them, and JEMMEX for 1942 */
	private static void gameSettings(DosboxVersion one) throws Exception {
		System.out.println("Tried settings");
		DosboxVersion staging = dosbox("Tried", "DOSBox Staging", "0.83.1", "DOSBox-tried", "dosbox-staging.conf");
		// (the versions here have only a few settings in their files: those of the lists of DBGL for them)
		Files.writeString(staging.getConfigurationCanonicalFile().toPath(), "[dosbox]\nmemsize=16\ndos_rate=default\n[cpu]\ncore=auto\ncputype=auto\ncpu_cycles=3000\ncpu_cycles_protected=60000\n"
				+ "[midi]\nmididevice=port\nmpu401=intelligent\n[sblaster]\nsbtype=sb16\nirq=7\nsbmixer=on\noplmode=auto\n[gus]\ngus=off\ngusbase=240\n[speaker]\npcspeaker=impulse\ntandy=auto\n"
				+ "[dos]\nxms=on\nems=on\numb=on\n[autoexec]\n");
		staging.resetAndLoadConfiguration();
		versions_ = new DosboxVersionRepository().listAll();
		for (DosboxVersion v: versions_)
			v.resetAndLoadConfiguration();
		String start = "[autoexec]\nmount c \"TRIED\"\nc:\ncd \\\nGAME.EXE\n";
		Profile p = profile(staging, "Reunion", "TRIED");
		Files.writeString(p.getConfigurationCanonicalFile().toPath(), start);
		String[] r = tried(p);
		for (String w: new String[] {"[cpu] cpu_cycles = 3500", "[gus] gus = on", "[gus] gusbase = 220", "[sblaster] sbtype = none", "[sblaster] oplmode = none", "[midi] mpu401 = none", "[midi] mididevice = none", "[speaker] pcspeaker = off", "[speaker] tandy = off"})
			check("told: " + w, r[0].contains(w + " ("));
		check("nine lines, the sound card with what to do in the setup: " + r[0], (r[0].lines().count() == 9) && r[0].contains(org.dbgl.service.TextService.getInstance().get("dialog.checkprofiles.gamesettings.sound")));
		check("its solution has them all", r[1].contains("cpu_cycles=3500") && r[1].contains("gus=on") && r[1].contains("gusbase=220") && r[1].contains("sbtype=none") && r[1].endsWith(start));
		Files.writeString(p.getConfigurationCanonicalFile().toPath(), r[1]);
		check("taken over: nothing more", tried(p)[0].startsWith("nothing"));
		Files.writeString(p.getConfigurationCanonicalFile().toPath(), "[cpu]\ncpu_cycles=9000\n[gus]\ngusbase=260\n\n" + start);
		r = tried(p);
		check("a speed of its own is left alone, other values are told: " + r[0], !r[0].contains("cpu_cycles") && r[0].contains("gusbase = 220") && r[0].contains("sbtype = none"));
		check("the own one is told as such, the others not: " + r[0], r[0].lines().filter(l -> l.contains(" 260;")).count() == 1);
		List<org.dbgl.util.ProfileFindings.Finding> all = org.dbgl.util.ProfileFindings.collect(List.of(now(p)), versions_, org.dbgl.service.TextService.getInstance()).profiles().values().iterator().next();
		check("only a note, chosen by hand", all.stream().filter(f -> f.kind().equals("gamesettings")).allMatch(f -> f.hint() && org.dbgl.util.ProfileFindings.onlyByHand(f)));
		List<org.dbgl.util.ProfileFindings.Finding> lines = all.stream().filter(f -> f.kind().equals("gamesettings")).toList();
		check("one value of its own", lines.stream().filter(org.dbgl.util.ProfileFindings::ownValue).map(f -> String.valueOf(f.args()[0])).toList().equals(List.of("[gus] gusbase")));
		List<org.dbgl.util.ProfileFindings.Finding> two = lines.stream().filter(f -> f.args()[0].equals("[gus] gus") || f.args()[0].equals("[sblaster] sbtype")).toList();
		org.dbgl.util.ProfileFindings.apply(now(p), two, versions_);
		String after = Files.readString(p.getConfigurationCanonicalFile().toPath());
		check("only the ones chosen are written: " + after.replaceAll("\\R", " | "), after.contains("gus=on") && after.contains("sbtype=none") && after.contains("gusbase=260") && after.contains("cpu_cycles=9000") && !after.contains("oplmode") && !after.contains("mpu401"));
		check("the others are still told", !tried(p)[0].contains("gus = on") && tried(p)[0].contains("oplmode = none"));

		Profile other = now(p);
		other.setTitle("Jurassic Park (CD-ROM)");
		new ProfileRepository().update(other);
		Files.writeString(p.getConfigurationCanonicalFile().toPath(), start);
		r = tried(p);
		check("the CD version, and why: " + r[0], r[0].contains("sbmixer = off") && r[0].contains(org.dbgl.service.TextService.getInstance().get("dialog.checkprofiles.gamesettings.cdmusic")));
		for (String on: new String[] {"on", "true"}) { // switched on by hand, in the words of either
			Files.writeString(p.getConfigurationCanonicalFile().toPath(), "[cpu]\ncpu_cycles=23000\n[sblaster]\nsbmixer=" + on + "\n\n" + start);
			r = tried(p);
			check("the mixer " + on + " by hand: told", r[0].contains("sbmixer = off") && !r[0].contains("cpu_cycles") && r[1].contains("sbmixer=off"));
		}
		Files.writeString(p.getConfigurationCanonicalFile().toPath(), "[cpu]\ncpu_cycles=23000\n[sblaster]\nsbmixer=false\n\n" + start);
		check("off as false: nothing", tried(p)[0].startsWith("nothing"));
		Files.writeString(p.getConfigurationCanonicalFile().toPath(), start);
		other = now(p);
		other.setTitle("Jurassic Park");
		new ProfileRepository().update(other);
		check("without the ROMs no Sound Canvas", tried(p)[0].startsWith("nothing"));
		for (String cd: new String[] {"imgmount d \"TRIED/JP.CUE\" -t iso", "mount d \"TRIED\" -t cdrom", "imgmount d \"TRIED/JP.ISO\" -t cdrom"}) { // the title says nothing of a CD, the profile has one
			Files.writeString(p.getConfigurationCanonicalFile().toPath(), "[sblaster]\nsbmixer=true\n\n" + start.replace("c:\n", cd + "\nc:\n"));
			r = tried(p);
			check("the CD version by its CD, " + cd + ": " + r[0], r[0].contains("sbmixer = off"));
		}

		other = now(p);
		other.setTitle("Might and Magic II: Gates to Another World");
		new ProfileRepository().update(other);
		r = tried(p);
		check("loadfix before the game", r[1].replace("\r", "").contains("loadfix -4\nGAME.EXE"));

		other = now(p);
		other.setTitle("1942: The Pacific Air War");
		new ProfileRepository().update(other);
		check("1942 without the memory manager: told only", found(p, "paw1942jemmex")[0].contains("JEMMEX.EXE FRAME=E000 LOAD") && found(p, "paw1942jemmex")[1].equals("-"));
		Files.write(new File(FileLocationService.getInstance().getDosroot(), "TRIED/jemmex.exe").toPath(), new byte[] {1});
		r = found(p, "paw1942jemmex");
		check("with it: its line right before the game, the memory of DOSBox off: " + r[1].replaceAll("\\R", " | "), r[1].replaceAll("\r|@REM [^\n]*\n", "").contains("JEMMEX.EXE FRAME=E000 LOAD\nGAME.EXE") && r[1].contains("xms=off") && r[1].contains("ems=off") && r[1].contains("umb=off"));
		Files.writeString(p.getConfigurationCanonicalFile().toPath(), r[1]);
		check("then no note", found(p, "paw1942jemmex")[0].startsWith("nothing"));

		Profile old = profile(one, "Stunts", "TRIED2");
		Files.writeString(old.getConfigurationCanonicalFile().toPath(), start.replace("TRIED", "TRIED2"));
		r = tried(old);
		check("for DOSBox 0.74: " + r[0], r[0].contains("[cpu] cycles = fixed 7000") && r[1].contains("cycles=fixed 7000"));
	}

	/** alpha 60: CD images without their music, the Sound Canvas without ROMs, quotation marks without a counterpart */
	private static void profileChecks(DosboxVersion one) throws Exception {
		System.out.println("Check profiles");
		DosboxVersion staging = dosbox("Three", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.1", "DOSBox-3", "dosbox-staging.conf");
		versions_ = List.of(one, staging);
		Profile p = profile(one, "Checked", "CHECKED"), s = profile(staging, "Checked too", "CHECKED2");
		File game = new File(FileLocationService.getInstance().getDosroot(), "CHECKED"), cds = new File(game, "CD Disc");
		Files.createDirectories(cds.toPath());
		byte[] iso = new byte[40000];
		System.arraycopy("CD001".getBytes(StandardCharsets.US_ASCII), 0, iso, 16 * 2048 + 1, 5);
		Files.write(new File(cds, "Disc 1.iso").toPath(), iso);
		File cue = new File(cds, "Disc 1.cue");
		String data = "FILE \"Disc 1.iso\" BINARY\n  TRACK 01 MODE1/2048\n    INDEX 01 00:00:00\n", music = "FILE \"02.ogg\" OGG\n  TRACK 02 AUDIO\n    INDEX 01 00:00:00\n";
		String line = "imgmount d \"CHECKED/CD Disc/Disc 1.iso\" -t iso", head = "[autoexec]\nmount c \"CHECKED\"\n", tail = "\nc:\nGAME.EXE\n";
		Files.writeString(p.getConfigurationCanonicalFile().toPath(), head + "@" + line + tail);
		Files.writeString(cue.toPath(), data);
		check("a cue sheet without music: nothing", found(p, "cdnomusic")[0].startsWith("nothing"));
		Files.writeString(cue.toPath(), data + music);
		check("a track that is missing: nothing", found(p, "cdnomusic")[0].startsWith("nothing"));
		Files.write(new File(cds, "02.ogg").toPath(), new byte[] {1});
		String[] r = found(p, "cdnomusic");
		check("the image without its music: " + r[0], r[0].contains("Disc 1.iso") && r[0].contains("Disc 1.cue"));
		same("its solution: only the name in the line", head + "@" + line.replace(".iso\"", ".cue\"") + tail, r[1]);
		Files.writeString(p.getConfigurationCanonicalFile().toPath(), head + line.replace(".iso\"", ".cue\"") + tail);
		check("the cue sheet mounted: nothing", found(p, "cdnomusic")[0].startsWith("nothing"));

		for (String[] l: new String[][] {
				{"imgmount d \"CHECKED/CD Disc/Disc 1.cue -t iso", "imgmount d \"CHECKED/CD Disc/Disc 1.cue\" -t iso"},
				{"imgmount d CHECKED/A.ISO\" -t cdrom", "imgmount d \"CHECKED/A.ISO\" -t cdrom"},
				{"mount d \"CHECKED/DATA", "mount d \"CHECKED/DATA\""},
				{"imgmount d \"CHECKED/A.ISO CHECKED/B.ISO -t iso", "-"}}) {
			Files.writeString(p.getConfigurationCanonicalFile().toPath(), head + l[0] + tail);
			r = found(p, "mountquote");
			check("a quotation mark alone in " + l[0] + ": " + r[0], r[0].contains("CHECKED") && !r[0].startsWith("nothing"));
			same("its solution", l[1].equals("-") ? "-": head + l[1] + tail, r[1]);
			check("told once", found(p, "mountunreadable")[0].startsWith("nothing") && found(p, "mountnoquotes")[0].startsWith("nothing"));
		}
		// alpha 61: the floppy disk a CD starts from, a line DBGL itself writes to set up a Windows 95/98
		for (String l: new String[] {"imgmount a -bootcd d", "imgmount a"}) {
			Files.writeString(p.getConfigurationCanonicalFile().toPath(), head + l + tail);
			check(l + (l.endsWith("d d") ? ": nothing": ": told"), found(p, "mountunreadable")[0].startsWith("nothing") == l.endsWith("d d"));
		}
		Files.writeString(p.getConfigurationCanonicalFile().toPath(), "[sdl]\nmapperfile=\"my.map\n\n" + head + line + tail);
		r = found(p, "valuequote");
		check("a quotation mark alone in a value: " + r[0], r[0].contains("[sdl] mapperfile"));
		same("its solution", "[sdl]\nmapperfile=my.map\n\n" + head + line + tail, r[1]);
		check("quotation marks in pairs: nothing", found(p, "mountquote")[0].startsWith("nothing"));
		Files.writeString(p.getConfigurationCanonicalFile().toPath(), "[sdl]\nmapperfile=\"my.map\"\n\n" + head + line + tail);
		check("a value in quotation marks: nothing", found(p, "valuequote")[0].startsWith("nothing"));

		Files.writeString(s.getConfigurationCanonicalFile().toPath(), "[midi]\nmididevice=soundcanvas\n\n[autoexec]\nmount c \"CHECKED2\"\nc:\nGAME.EXE\n");
		check("the Sound Canvas without its plugin", !found(s, "scnoplugin")[0].startsWith("nothing"));
		check("the Sound Canvas without ROMs: " + found(s, "scnorom")[0], found(s, "scnorom")[0].contains("[soundcanvas] soundcanvas_rom_dir"));
		File plugins = new File("DOSBox-3/plugins");
		Files.createDirectories(plugins.toPath());
		Files.write(new File(plugins, "Nuked.clap").toPath(), new byte[] {1});
		check("with the plugin only the ROMs are missing", found(s, "scnoplugin")[0].startsWith("nothing") && !found(s, "scnorom")[0].startsWith("nothing"));
		Files.writeString(s.getConfigurationCanonicalFile().toPath(), "[autoexec]\nmount c \"CHECKED2\"\nc:\nGAME.EXE\n");
		check("another MIDI device: nothing", found(s, "scnorom")[0].startsWith("nothing"));
	}

	public static void main(String[] args) throws Exception {
		Thread watch = new Thread(() -> {
			try {
				Thread.sleep(300000);
			} catch (InterruptedException e) {
				return;
			}
			System.out.println("DATA TESTS FAILED (no end after 5 minutes; so far wrong: " + failed_ + ")");
			Runtime.getRuntime().halt(3);
		});
		watch.setDaemon(true);
		watch.start();
		String[] there = new File(".").getCanonicalFile().list();
		if ((there != null) && (there.length > 0)) {
			System.out.println("DataTests: start in an empty folder (it becomes a DBGL of its own)");
			System.exit(2);
		}
		Files.createDirectories(FileLocationService.getInstance().getDosroot().toPath());
		DosboxVersion one = dosbox("One", SettingsService.OFFICIAL_DOSBOX_FAM.title_, "0.74-3", "DOSBox-1", "dosbox.conf");
		DosboxVersion two = dosbox("Two", SettingsService.DOSBOX_X_DOSBOX_FAM.title_, "2026.12.01", "DOSBox-2", "dosbox-x.conf");
		versions_ = List.of(one, two);
		Shell shell = new Shell(Display.getDefault());
		try {
			undo(one, two);
		} catch (Exception e) {
			e.printStackTrace();
			check("undo: " + e, false);
		}
		try {
			exportAndImport(one, shell);
		} catch (Exception e) {
			e.printStackTrace();
			check("export and import: " + e, false);
		}
		try {
			outsideGames(one, shell);
		} catch (Exception e) {
			e.printStackTrace();
			check("games outside of the DOSroot: " + e, false);
		}
		try {
			playTimes(one);
		} catch (Exception e) {
			e.printStackTrace();
			check("play times: " + e, false);
		}
		try {
			mainWindow();
		} catch (Exception e) {
			e.printStackTrace();
			check("main window: " + e, false);
		}
		try {
			profileChecks(one);
			
		} catch (Exception e) {
			e.printStackTrace();
			check("check profiles: " + e, false);
		}
		try {
			gameSettings(one);
		} catch (Exception e) {
			e.printStackTrace();
			check("tried settings: " + e, false);
		}
		System.out.println(failed_.isEmpty() ? "DATA TESTS OK (" + checks_ + " checks)": "DATA TESTS FAILED (" + failed_.size() + " of " + checks_ + "): " + failed_);
		System.exit(failed_.isEmpty() ? 0: 1);
	}
}
