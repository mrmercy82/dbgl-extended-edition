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

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.conf.Autoexec;
import org.dbgl.model.conf.ConfValueOptions;
import org.dbgl.model.conf.Configuration;
import org.dbgl.model.entity.GenerationAwareConfigurable.Generation;
import org.dbgl.service.SettingsService;


/**
 * Alpha 61: settings that proved themselves for about a hundred DOS games (gamesettings.txt: speed, memory, sound...), tried with
 * DOSBox Staging 0.83.1. Suggested after an import and by "Check profiles", taken over only when the user says so. A speed is a
 * fixed number: the same on each computer that is fast enough. A speed the profile itself sets is left alone; anything else that
 * differs is told, also if it was set by hand (a user switched the mixer on and waited for the note). Not suggested is what its
 * DOSBox version does not know, and a MIDI device only where its ROMs are.
 */
public final class GameSettings {

	/** a game of the list; the settings as "section.item" (or cycles, cycles_protected, loadfix) to value */
	public record Game(String name, Pattern title, Set<String> flags, Map<String, String> settings) {
	}

	/** one setting for a profile: its value now and the one suggested, both as its DOSBox version writes them */
	public record Value(String section, String item, String current, String advised) {
	}

	/** what is suggested for a profile; loadfix 0: none */
	public record Proposal(Game game, List<Value> values, int loadfix) {

		/** the setup of the game has to know of it, too */
		public boolean sound() {
			return values.stream().anyMatch(v -> Set.of("gus", "midi", "speaker").contains(v.section()) || v.item().matches("sbtype|irq|oplmode"));
		}
	}

	private static final Pattern CD = Pattern.compile("(?i)\\bcd(rom)?\\b"), CD_AT_END = Pattern.compile(" (the )?(cd rom|cdrom|cd)( version| edition| fassung)?$"),
			CD_MOUNTED = Pattern.compile("(?i) -t (iso|cdrom)\\b|\\.(cue|iso|chd|ccd|mds)\\b");

	private static List<Game> games_;

	private GameSettings() {
	}

	/** the games of the list */
	public static synchronized List<Game> games() {
		if (games_ == null) {
			List<Game> result = new ArrayList<>();
			try (InputStream in = GameSettings.class.getResourceAsStream("/gamesettings.txt")) {
				if (in != null) {
					BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
					for (String line = lines.readLine(); line != null; line = lines.readLine())
						if (!line.isBlank() && !line.startsWith("#"))
							result.add(parse(line));
				}
			} catch (IOException e) {
				System.err.println("gamesettings.txt could not be read: " + e.getMessage());
			}
			games_ = List.copyOf(result);
		}
		return games_;
	}

	static Game parse(String line) {
		// (the title is a pattern and has "|" itself, but without spaces around it)
		String[] parts = line.split(" \\| ", -1);
		if (parts.length != 4)
			throw new IllegalArgumentException(line);
		Map<String, String> settings = new LinkedHashMap<>();
		for (String s: parts[3].split(";")) {
			String[] kv = s.strip().split("=", 2);
			settings.put(kv[0], kv[1]);
		}
		return new Game(parts[0].strip(), Pattern.compile(parts[1].strip()), Set.copyOf(List.of(parts[2].strip().split(","))), settings);
	}

	/** the game of this title, null if it is not in the list */
	public static Game find(String title) {
		return find(title, false);
	}

	/** the game of this profile: the CD version is known by its title ("(CD-ROM)", "CDROM"...) or by the CD the profile mounts */
	public static Game find(Profile prof) {
		return find(prof.getTitle(), prof.getNettoMountingPoints().stream().anyMatch(m -> CD_MOUNTED.matcher(m.toString()).find()));
	}

	/** @param cdMounted the profile has a CD */
	public static Game find(String title, boolean cdMounted) {
		boolean cd = cdMounted || CD.matcher(StringUtils.defaultString(title)).find();
		// "Might & Magic" is "Might and Magic", and "Command and Conquer" is "Command & Conquer"
		String given = StringUtils.defaultString(title), plain = CD_AT_END.matcher(GameHints.titleKey(given)).replaceFirst("");
		Set<String> keys = new java.util.LinkedHashSet<>(List.of(plain, CD_AT_END.matcher(GameHints.titleKey(given.replace("&", " and "))).replaceFirst(""), plain.replace(" and ", " ")));
		for (Game g: games())
			if (!(g.flags().contains("cd") && !cd) && !(g.flags().contains("nocd") && cd) && keys.stream().anyMatch(k -> g.title().matcher(k).matches()))
				return g;
		return null;
	}

	/** @param prof with its configuration read, @return null if there is nothing to suggest */
	public static Proposal proposal(Profile prof) {
		DosboxVersion db = prof.getDosboxVersion();
		Autoexec autoexec = prof.getConfiguration().getAutoexec();
		Game game = (db == null) || Scummvm.is(db) ? null: find(prof);
		if ((game == null) || !Boolean.TRUE.equals(autoexec.isDos()) || StringUtils.defaultString(autoexec.getMain()).toLowerCase(Locale.ROOT).matches("(.*[\\\\/])?win\\.com"))
			return null;
		Configuration own = prof.getConfiguration(), applies = prof.getCombinedConfigurationForReading();
		List<Value> values = new ArrayList<>();
		for (Map.Entry<String, String> e: game.settings().entrySet()) {
			if (e.getKey().equals("loadfix"))
				continue;
			Value v = e.getKey().startsWith("cycles") ? cycles(e.getKey(), e.getValue(), own, applies): value(e.getKey(), e.getValue(), prof, applies);
			if (v != null)
				values.add(v);
		}
		int loadfix = Integer.parseInt(game.settings().getOrDefault("loadfix", "0"));
		if (Boolean.TRUE.equals(autoexec.isLoadfix()) || prof.getConfiguration().getAutoexec().toString().toLowerCase(Locale.ROOT).contains("loadfix"))
			loadfix = 0;
		return values.isEmpty() && (loadfix == 0) ? null: new Proposal(game, values, loadfix);
	}

	private static Value cycles(String key, String number, Configuration own, Configuration applies) {
		if (own.hasValue("cpu", "cycles") || own.hasValue("cpu", "cpu_cycles") || own.hasValue("cpu", "cpu_cycles_protected"))
			return null; // the user chose a speed
		boolean staging = applies.hasValue("cpu", "cpu_cycles"); // DOSBox Staging 0.82 and later
		String item = !staging ? "cycles": key.equals("cycles") ? "cpu_cycles": "cpu_cycles_protected";
		if (!applies.hasValue("cpu", item))
			return null;
		String now = StringUtils.trimToEmpty(applies.getValue("cpu", item)), advised = staging ? number: "fixed " + number;
		return now.equals(number) || now.equalsIgnoreCase(advised) ? null: new Value("cpu", item, now, advised);
	}

	private static Value value(String key, String wanted, Profile prof, Configuration applies) {
		String section = StringUtils.substringBefore(key, "."), item = StringUtils.substringAfter(key, ".");
		if (!applies.hasValue(section, item))
			return null;
		DosboxVersion db = prof.getDosboxVersion();
		String now = StringUtils.trimToEmpty(applies.getValue(section, item)), lower = now.toLowerCase(Locale.ROOT);
		if (item.equals("memsize") || item.equals("vmemsize")) { // at least so much; DOSBox 0.74 and the ones close to it take 63 MB at most
			if (item.equals("memsize") && !Set.of(SettingsService.STAGING_DOSBOX_FAM.title_, SettingsService.DOSBOX_X_DOSBOX_FAM.title_).contains(StringUtils.defaultString(db.getFamily())))
				wanted = String.valueOf(Math.min(63, Integer.parseInt(wanted)));
			if (lower.matches("\\d+") && (Integer.parseInt(lower) >= Integer.parseInt(wanted)))
				return null;
			return new Value(section, item, now, wanted);
		}
		if (item.equals("mididevice") && !wanted.equals("none") && !midiThere(wanted, prof, applies))
			return null;
		ConfValueOptions.Options options = db.getConfValueOptions().get(section, item);
		List<String> allowed = (options == null) || options.isFreeForm() ? List.of(): options.getValues();
		// (the words of the version, not of the profile: a "true" of its own where the version says "on")
		String version = StringUtils.trimToEmpty(db.getConfiguration().getValue(section, item)).toLowerCase(Locale.ROOT);
		List<String> names = candidates(wanted, version, SettingsService.STAGING_DOSBOX_FAM.title_.equals(db.getFamily()));
		if (names.contains(lower) && (wanted.equals("true") || wanted.equals("false")))
			return null; // so it is, in whatever words
		for (String v: names) // (not so "386": in DOSBox 0.74 that is another one than "386_slow")
			if (allowed.isEmpty() || allowed.contains(v))
				return lower.equals(v) ? null: new Value(section, item, now, v);
		if (names.contains(lower))
			return null;
		// a number, and off for a device, DOSBox takes also where its list of values does not name them (DOSBox Staging 0.83:
		// dos_rate "default, host", pcspeaker "impulse, discrete")
		return wanted.matches("\\d+") || wanted.equals("false") ? new Value(section, item, now, names.get(0)): null;
	}

	/** the names different DOSBox versions have for a value, the best one first */
	static List<String> candidates(String wanted, String now, boolean staging) {
		return switch (wanted) {
			case "true" -> "on".equals(now) || "off".equals(now) ? List.of("on", "true"): List.of("true", "on");
			case "false" -> "on".equals(now) || "off".equals(now) || (staging && !"true".equals(now) && !"false".equals(now)) ? List.of("off", "none", "false"): List.of("false", "off", "none");
			// "386" of DOSBox Staging 0.83 is the "386_slow" of DOSBox 0.74, whose "386" is a fast one
			case "386" -> staging ? List.of("386"): List.of("386_slow", "386");
			case "pentium" -> List.of("pentium", "pentium_slow");
			default -> List.of(wanted);
		};
	}

	/** an emulated MIDI device plays only with its ROMs */
	private static boolean midiThere(String device, Profile prof, Configuration applies) {
		DosboxVersion db = prof.getDosboxVersion();
		MidiRoms.Found roms;
		if (device.equals("soundcanvas")) {
			if ((prof.getGeneration() != Generation.staging_0830) || !MidiRoms.soundCanvasPlugin(db))
				return false;
			roms = MidiRoms.soundCanvas(db, applies);
		} else {
			boolean x = SettingsService.DOSBOX_X_DOSBOX_FAM.title_.equals(db.getFamily());
			if (!x && !SettingsService.STAGING_DOSBOX_FAM.title_.equals(db.getFamily()))
				return false;
			roms = MidiRoms.mt32(db, applies, x);
		}
		return (roms.dir() != null) && !roms.incomplete();
	}

	/** the values into the profile, which is then written as a whole */
	public static void apply(Proposal proposal, Profile prof) {
		proposal.values().forEach(v -> prof.getConfiguration().setValue(v.section(), v.item(), v.advised()));
		if (proposal.loadfix() > 0) {
			prof.getConfiguration().getAutoexec().setLoadfix(true);
			prof.getConfiguration().getAutoexec().setLoadfixValue(String.valueOf(proposal.loadfix()));
		}
	}

	public static final String JEMMEX = "JEMMEX.EXE", JEMMEX_LINE = JEMMEX + " FRAME=E000 LOAD";

	/** 1942: The Pacific Air War: is the memory manager in the folder of the game, where its line looks for it? */
	public static boolean jemmexThere(Profile prof) {
		String main = prof.getConfiguration().getAutoexec().getMain();
		if (StringUtils.isBlank(main))
			return false;
		File dir = new org.dbgl.model.FileLocation(main, org.dbgl.service.FileLocationService.getInstance().dosrootRelative()).getCanonicalFile().getParentFile();
		String[] found = dir == null ? null: dir.list((d, n) -> n.equalsIgnoreCase(JEMMEX));
		return (found != null) && (found.length > 0);
	}

	/** its line right before the game, and the memory of DOSBox itself off */
	public static void applyJemmex(Profile prof) {
		Configuration applies = prof.getCombinedConfigurationForReading();
		for (String item: new String[] {"xms", "ems", "umb"})
			if (applies.hasValue("dos", item))
				prof.getConfiguration().setValue("dos", item, GameHints.switchFor(StringUtils.trimToEmpty(applies.getValue("dos", item)).toLowerCase(Locale.ROOT), "false"));
		Autoexec autoexec = prof.getConfiguration().getAutoexec();
		String before = StringUtils.chomp(StringUtils.defaultString(autoexec.getCustomSection(1)));
		autoexec.setCustomSection(1, (before.isBlank() ? "": before + SystemUtils.EOLN) + JEMMEX_LINE);
	}

	/** the settings of the list as "section item", told by another advice already */
	static Proposal without(Proposal proposal, List<String> told) {
		if (proposal == null)
			return null;
		List<Value> left = proposal.values().stream().filter(v -> !told.contains("[" + v.section() + "] " + v.item())).collect(Collectors.toList());
		return left.isEmpty() && (proposal.loadfix() == 0) ? null: new Proposal(proposal.game(), left, proposal.loadfix());
	}
}
