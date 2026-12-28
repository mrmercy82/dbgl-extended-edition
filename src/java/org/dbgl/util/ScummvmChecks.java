/*
 *  Copyright (C) 2026  mrmercy82 (DBGL Extended Edition, written with the help of AI)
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

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.dbgl.model.aggregate.Profile;
import org.dbgl.util.ProfileChecks.Problem;


/** alpha 60: "Check profiles" for profiles of ScummVM (none of the checks for DOSBox apply to them): do they start the right game? */
final class ScummvmChecks {

	/** a profile as far as it matters here: what it starts, and the games in its scummvm.ini (null: not readable) */
	record Entry(String title, String target, File ini, List<Scummvm.Game> games) {
	}

	private ScummvmChecks() {
	}

	/** @param all all profiles: two of them that start the same game are told only then */
	static Map<Profile, List<Problem>> problems(List<Profile> all) {
		Map<File, List<Scummvm.Game>> read = new HashMap<>();
		Map<Profile, Entry> entries = new LinkedHashMap<>();
		for (Profile p: all) {
			if (!Scummvm.is(p.getDosboxVersion()))
				continue;
			String target = Scummvm.targetOf(p);
			if (target == null)
				continue;
			File ini = Scummvm.configFile(p); // as it is started: without that file ScummVM takes its own
			if ((ini == null) || !ini.isFile())
				ini = Scummvm.iniOf(p.getDosboxVersion());
			if ((ini != null) && !read.containsKey(ini)) {
				List<Scummvm.Game> games = null;
				try {
					games = Scummvm.readIni(ini);
				} catch (IOException | RuntimeException e) {
					// not known then
				}
				read.put(ini, games);
			}
			entries.put(p, new Entry(p.getTitle(), target, ini, ini == null ? null: read.get(ini)));
		}
		Map<Profile, List<Problem>> result = new LinkedHashMap<>();
		List<Entry> list = new ArrayList<>(entries.values());
		for (Map.Entry<Profile, Entry> e: entries.entrySet()) {
			List<Problem> found = check(e.getValue(), list);
			if (!found.isEmpty())
				result.put(e.getKey(), found);
		}
		return result;
	}

	static List<Problem> check(Entry entry, List<Entry> all) {
		List<Problem> result = new ArrayList<>();
		if ((entry.games() == null) || entry.games().isEmpty())
			return result;
		Scummvm.Game game = entry.games().stream().filter(g -> g.target().equalsIgnoreCase(entry.target())).findFirst().orElse(null);
		if (game == null) {
			result.add(new Problem("scummvmnotarget", entry.target(), entry.ini().getPath()));
			return result;
		}
		// (a path ScummVM has written in its own code for other characters: "xn--...", not looked for)
		if ((game.path() != null) && !game.path().getPath().contains("xn--") && !game.path().exists())
			result.add(new Problem("scummvmpath", game.description(), game.path().getPath()));

		String title = GameHints.titleKey(entry.title());
		if (title.isEmpty() || title.equals(GameHints.titleKey(game.title())))
			return result;
		// another game there has the very title of the profile (not another version of the same game: its name may be the user's)
		List<Scummvm.Game> same = entry.games().stream().filter(g -> GameHints.titleKey(g.title()).equals(title)).toList();
		if (same.stream().anyMatch(g -> g.gameId().equalsIgnoreCase(game.gameId())))
			return result;
		if (!same.isEmpty()) {
			result.add(same.size() == 1 ? new Problem("scummvmother", game.description(), game.target(), same.get(0).target()): new Problem("scummvmother", game.description(), game.target(),
				String.join(", ", same.stream().map(Scummvm.Game::target).toList()), ""));
			return result;
		}
		// the same game as another profile with another title: told where the title fits less to what ScummVM calls the game
		// (titles in another language fit neither: then for both)
		for (Entry other: all) {
			String otherTitle = GameHints.titleKey(other.title());
			if ((other == entry) || !other.target().equalsIgnoreCase(entry.target()) || !java.util.Objects.equals(other.ini(), entry.ini()) || otherTitle.isEmpty()
					|| otherTitle.contains(title) || title.contains(otherTitle))
				continue;
			if (common(title, game) <= common(otherTitle, game)) {
				result.add(new Problem("scummvmsame", game.description(), game.target(), other.title()));
				break;
			}
		}
		return result;
	}

	private static int common(String title, Scummvm.Game game) {
		Set<String> words = new HashSet<>(Arrays.asList(GameHints.titleKey(game.description()).toLowerCase(Locale.ROOT).split(" ")));
		return (int)Arrays.stream(title.split(" ")).distinct().filter(words::contains).count();
	}
}
