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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;
import org.dbgl.util.GameHints.Sound;


/**
 * alpha 60: more files the setup of a game writes about sound, besides those in {@link GameHints}. Only formats that say
 * themselves what they mean (names of cards, lists of numbers that come with the games), or that several games have in the
 * same way with a port, an IRQ and a DMA channel where they belong; anything else is not read.
 */
final class SoundFormats {

	private SoundFormats() {
	}

	/** the files that are looked at here, in addition to .CFG and .INI */
	private static final Set<String> NAMES = Set.of("CONFIG", "SOUND.ROT", "SNDSETUP.INF", "SNDSTUP.DAT");

	static boolean isCandidate(String upperName) {
		return NAMES.contains(upperName) || upperName.endsWith(".CFG") || upperName.endsWith(".INI");
	}

	/** @param content the bytes of the file as characters (ISO-8859-1) */
	static List<Sound> read(String upperName, String shown, String content) {
		List<Sound> result = new ArrayList<>();
		if (upperName.equals("DIG.INI") || upperName.equals("MDI.INI"))
			return result;
		if (content.indexOf('\0') >= 0)
			binary(upperName, shown, content, result);
		else
			text(upperName, shown, content, result);
		result.removeIf(java.util.Objects::isNull);
		return result;
	}

	// ---- files of text

	/** the values of each section ("" before the first one), names in small letters without "_" */
	private static Map<String, Map<String, String>> sections(String text) {
		Map<String, Map<String, String>> result = new LinkedHashMap<>();
		Map<String, String> in = result.computeIfAbsent("", k -> new LinkedHashMap<>());
		for (String raw: text.split("\\R")) {
			String line = raw.trim();
			if (line.startsWith("[") && line.endsWith("]"))
				in = result.computeIfAbsent(line.substring(1, line.length() - 1).trim().toLowerCase(Locale.ROOT), k -> new LinkedHashMap<>());
			else if (!line.startsWith("#") && !line.startsWith(";") && line.contains("=")) {
				String[] kv = line.split("=", 2);
				in.putIfAbsent(kv[0].trim().toLowerCase(Locale.ROOT).replace("_", ""), kv[1].trim());
			}
		}
		return result;
	}

	private static final Pattern DOOM_NONE = Pattern.compile("(?im)^\\s*(snd_musicdevice|snd_sfxdevice)\\s+0\\s*$");
	private static final Set<String> HMI_NONE = Set.of("-1", "ffff", "ffffffff");

	/** no card for the effects and none for the music: only where the numbers for it are known; one of them alone is a choice */
	private static boolean nothingChosen(String name, String text, Map<String, Map<String, String>> sections) {
		if (Set.of("DEFAULT.CFG", "HERETIC.CFG", "HEXEN.CFG", "STRIFE.CFG").contains(name))
			return DOOM_NONE.matcher(text).results().map(r -> r.group(1).toLowerCase(Locale.ROOT)).distinct().count() == 2;
		Map<String, String> build = sections.get("sound setup"); // Duke Nukem 3D and its kin: 13 is none
		if ((build != null) && "13".equals(build.get("fxdevice")) && "13".equals(build.get("musicdevice")))
			return true;
		Map<String, String> digital = sections.get("digital"), midi = sections.get("midi"), all = sections.get("");
		return ((digital != null) && (midi != null) && HMI_NONE.contains(hmiId(digital.get("deviceid"))) && HMI_NONE.contains(hmiId(midi.get("deviceid"))))
				|| (HMI_NONE.contains(hmiId(all.get("digideviceid"))) && HMI_NONE.contains(hmiId(all.get("midideviceid"))));
	}

	private static final Pattern ORIGIN_MUSIC = Pattern.compile("(?m)^-m([gaw])([0-9a-f]{3})?\\s*$");
	private static final Pattern BULLFROG_FX = Pattern.compile("(?im)^\\s*SOUNDFX\\s*=\\s*(SB\\w*)\\s+([0-9a-f]{3})\\s+(\\d+)\\s+(\\d+)\\s*$"),
			BULLFROG_MUSIC = Pattern.compile("(?im)^\\s*MUSIC\\s*=\\s*GENERAL\\s+([0-9a-f]{3})\\b");
	private static final Pattern PLAIN_LINE = Pattern.compile("(?m)^\\s*(2[24680]0) (\\d{1,2}) (\\d)\\b"), UNDERWORLD = Pattern.compile("(?m)^\\s*\\d+ (\\d{1,2}) (2[24680]0) (\\d) speech\\b");
	private static final Pattern WAVE_DRIVER = Pattern.compile("(?im)^\\s*SBWAVE\\s+([0-9a-f]{3})\\s+(\\d{1,2})\\s+(\\d)\\s*$");
	private static final Pattern ROTT_MUSIC = Pattern.compile("(?im)^\\s*MusicMode\\s+(\\d+)\\s*$"), ROTT_PORT = Pattern.compile("(?im)^\\s*MidiAddress\\s+\\$([0-9a-f]{3})\\s*$");

	private static void text(String name, String shown, String text, List<Sound> result) {
		Map<String, Map<String, String>> sections = sections(text);
		Map<String, String> all = sections.get("");
		if (nothingChosen(name, text, sections))
			result.add(sound(shown, GameHints.NONE));

		// the sound system of HMI: the music next to the sound effects GameHints reads
		for (String section: List.of("midi", "music")) {
			Map<String, String> s = sections.get(section);
			if (s != null)
				result.add(hmiMusic(shown, first(s, "deviceid", "driver#"), first(s, "deviceport", "portaddress")));
		}
		result.add(hmiMusic(shown, first(all, "musiccard", "midideviceid"), first(all, "musicport", "midiport")));
		// Descent: "DigiDeviceID=0xe016", "DigiPort=0x220", "DigiIrq=7", "DigiDma=1"
		result.add(hmiDigital(shown, all.get("digideviceid"), all.get("digiport"), all.get("digiirq"), all.get("digidma")));
		// Command & Conquer: "[Sound]", "Card=e017", "Port=220", "IRQ=7", "DMA=5"
		Map<String, String> sound = sections.get("sound");
		if (sound != null)
			result.add(hmiDigital(shown, sound.get("card"), sound.get("port"), sound.get("irq"), sound.get("dma")));
		// Stonekeep: "sound=E016", "music=A001", "soundio=220", "musicio=330", "dma=1", "irq=7"
		if (name.equals("CONFIG")) {
			result.add(hmiDigital(shown, all.get("sound"), all.get("soundio"), all.get("irq"), all.get("dma")));
			result.add(hmiMusic(shown, all.get("music"), all.get("musicio")));
		}

		// Duke Nukem 3D and the others made with Build, Terminal Velocity: 0 is the Sound Blaster (its FM chip for music), 4
		// General MIDI, 6 the Sound Blaster AWE32
		Map<String, String> build = sections.get("sound setup");
		if (build != null) {
			if ("6".equals(build.get("fxdevice")))
				result.add(sound(shown, GameHints.SB));
			if ("4".equals(build.get("musicdevice")))
				result.add(midi(shown, GameHints.number(build.get("midiport"), 16)));
			else if ("0".equals(build.get("musicdevice")))
				result.add(sound(shown, GameHints.ADLIB));
		}

		// Chronicles of the Sword: "[midi]", "port=816", "driver=D:\AUDIO\MT32.MDV"; "[digital]", "port=544", "driver=...\SB16.SDV"
		Map<String, String> digital = sections.get("digital"), midi = sections.get("midi");
		if ((digital != null) && fileName(digital.get("driver")).matches("SB.*\\.SDV"))
			result.add(new Sound(shown, GameHints.SB, GameHints.number(digital.get("port"), 10), GameHints.number(digital.get("irq"), 10), GameHints.number(digital.get("dma"), 10),
				GameHints.number(digital.get("hdma"), 10), null, null, fileName(digital.get("driver")).startsWith("SB16")));
		if ((midi != null) && fileName(midi.get("driver")).equals("MT32.MDV")) // the driver for all at an MPU-401
			result.add(midi(shown, GameHints.number(midi.get("port"), 10)));

		// SimCity 2000: "MUSICNAME=MPU-401 General MIDI"
		for (Map<String, String> s: sections.values())
			if (StringUtils.defaultString(s.get("musicname")).toLowerCase(Locale.ROOT).contains("general midi"))
				result.add(midi(shown, GameHints.number(s.get("musicaddress"), 16)));

		if (name.equals("LEGEND.INI")) { // Death Gate: "MUSIC=MPU401.MDI GM", "SOUND=SB16.DIG"
			result.add(miles(shown, StringUtils.substringBefore(all.get("music"), " "), null, null, null));
			result.add(miles(shown, StringUtils.substringBefore(all.get("sound"), " "), null, null, null));
		}
		Matcher m;
		if (name.equals("SNDSETUP.INF")) { // Theme Park: "SOUNDFX = SB16 220 7 1", "MUSIC = GENERAL 330 0 0"
			if ((m = BULLFROG_FX.matcher(text)).find())
				result.add(new Sound(shown, GameHints.SB, GameHints.number(m.group(2), 16), GameHints.number(m.group(3), 10), GameHints.number(m.group(4), 10), null, null, null,
					m.group(1).equalsIgnoreCase("SB16")));
			if ((m = BULLFROG_MUSIC.matcher(text)).find())
				result.add(midi(shown, GameHints.number(m.group(1), 16)));
		}
		// Ultima VII: "220 7 1"; Ultima Underworld: "2 7 220 1 speech"
		if (Set.of("U7.CFG", "SERPENT.CFG").contains(name) && (m = PLAIN_LINE.matcher(text)).find())
			result.add(blaster(shown, m.group(1), m.group(2), m.group(3)));
		if (name.equals("UW.CFG") && (m = UNDERWORLD.matcher(text)).find())
			result.add(blaster(shown, m.group(2), m.group(1), m.group(3)));
		if (sections.containsKey("wavedrv") && (m = WAVE_DRIVER.matcher(text)).find()) // ranTrainer: "SBWAVE 220 07 1"
			result.add(blaster(shown, m.group(1), m.group(2), m.group(3)));
		// Origin: "-mg330" ("?=g for General MIDI, ?=a for Adlib, ?=w for WaveBlaster", the file of Wings of Glory)
		if (name.endsWith(".CFG") && (m = ORIGIN_MUSIC.matcher(text)).find())
			result.add(m.group(1).equals("a") ? sound(shown, GameHints.ADLIB): midi(shown, GameHints.number(m.group(2), 16)));
		// Rise of the Triad, whose file lists its numbers: 1 UltraSound, 2 Sound Blaster, 7 Wave Blaster, 8 General MIDI, 9 Sound
		// Canvas, 10 AdLib
		if (name.equals("SOUND.ROT") && (m = ROTT_MUSIC.matcher(text)).find()) {
			Matcher p = ROTT_PORT.matcher(text);
			switch (m.group(1)) {
				case "1" -> result.add(sound(shown, GameHints.GUS));
				case "2", "10" -> result.add(sound(shown, GameHints.ADLIB));
				case "7", "8", "9" -> result.add(midi(shown, p.find() ? GameHints.number(p.group(1), 16): null));
				default -> {
					// none, or a card DOSBox does not have
				}
			}
		}
	}

	private static final Pattern SYNDICATE_PORT = Pattern.compile("(?i)\\s/iio\\$([0-9a-f]{3})\\b"), SYNDICATE_IRQ = Pattern.compile("(?i)\\s/iirq(\\d{1,2})\\b"), SYNDICATE_DMA = Pattern.compile("(?i)\\s/idma(\\d)\\b");
	private static final Pattern ARENA_MUSIC = Pattern.compile("(?i)\\s-m(?:genmidi|mt32mpu)\\.adv\\b"), ARENA_PORT = Pattern.compile("(?i)\\s-ma:([0-9a-f]{3})\\b");

	/** a line of the batch file: "@gmain /iirq7 /idma1 /iio$220" (Syndicate); "A ... -ma:330 -mgenmidi.adv" (Arena) */
	static Sound batchLine(String shown, String line) {
		String t = line.trim();
		if (t.toLowerCase(Locale.ROOT).startsWith("rem") || t.startsWith("::"))
			return null;
		Matcher p = SYNDICATE_PORT.matcher(t), i = SYNDICATE_IRQ.matcher(t), d = SYNDICATE_DMA.matcher(t);
		if (p.find() && i.find() && d.find())
			return blaster(shown, p.group(1), i.group(1), d.group(1));
		Matcher port = ARENA_PORT.matcher(t);
		return ARENA_MUSIC.matcher(t).find() && port.find() ? midi(shown, GameHints.number(port.group(1), 16)): null;
	}

	// ---- files of numbers

	private static void binary(String name, String shown, String b, List<Sound> result) {
		int n = b.length();
		boolean soundCfg = name.equals("SOUND.CFG");
		if (soundCfg && (n == 59)) {
			// Eye of the Beholder III, Menzoberranzan, both Ravenloft: music port at 0, effects port, IRQ, DMA at 10, the names of
			// the drivers at 22 and 36
			result.add(ail(shown, string(b, 22, 14), b, 0));
			result.add(ail(shown, string(b, 36, 14), b, 10));
		} else if (name.equals("SNDSTUP.DAT") && (n >= 44)) { // Battle Isle II: name (14), port, IRQ, DMA; twice
			result.add(ail(shown, string(b, 0, 14), b, 14));
			result.add(ail(shown, string(b, 22, 14), b, 36));
		} else if (soundCfg && (n == 82)) { // Jagged Alliance: port, IRQ, DMA, the driver of Miles at 26; the music 40 bytes on
			result.add(miles(shown, string(b, 26, 14), word(b, 0), word(b, 2), word(b, 4)));
			result.add(miles(shown, string(b, 66, 14), word(b, 40), null, null));
		} else if (soundCfg && ((n == 10) || (n == 14)) && (b.charAt(1) == 0xE0)) {
			// the numbers of HMI: IndyCar Racing II, NASCAR Racing (IRQ and DMA in a byte each, then the music); Grand Prix 2
			String id = Integer.toHexString(word16(b, 0));
			if (b.charAt(5) != 0) {
				result.add(hmiDigital(shown, id, hex(word(b, 2)), String.valueOf((int)b.charAt(4)), String.valueOf((int)b.charAt(5))));
				result.add(hmiMusic(shown, Integer.toHexString(word16(b, 6)), hex(word(b, 8))));
			} else {
				result.add(hmiDigital(shown, id, hex(word(b, 2)), String.valueOf(word(b, 4)), String.valueOf(word(b, 6))));
			}
		} else if (soundCfg && (n == 18)) { // both X-COM games: 0 Sound Blaster with port, IRQ, DMA; 2 Gravis Ultrasound; the music at 8
			if (word16(b, 0) == 0)
				result.add(blaster(shown, word(b, 2), word(b, 4), word(b, 6)));
			else if (word16(b, 0) == 2)
				result.add(sound(shown, GameHints.GUS));
			if (Integer.valueOf(0x330).equals(word(b, 10)) || Integer.valueOf(0x300).equals(word(b, 10)))
				result.add(midi(shown, word(b, 10)));
		} else if (soundCfg && (n == 20)) { // Realms of Arkania 1 and 2: port and IRQ at 4
			result.add(blaster(shown, word(b, 4), word(b, 6), null));
		} else if (soundCfg && b.startsWith("GUS.SDR\0")) { // Pinball Dreams
			result.add(sound(shown, GameHints.GUS));
		}
	}

	private static int word16(String b, int at) {
		return b.charAt(at) | (b.charAt(at + 1) << 8);
	}

	/** a number of two bytes; null for FFFF and 0 (not set) */
	private static Integer word(String b, int at) {
		int v = word16(b, at);
		return (v == 0xFFFF) || (v == 0) ? null: Integer.valueOf(v);
	}

	private static String hex(Integer v) {
		return v == null ? null: Integer.toHexString(v);
	}

	private static String string(String b, int at, int length) {
		return StringUtils.substringBefore(b.substring(at, Math.min(b.length(), at + length)), "\0");
	}

	// ---- what they mean

	/** the drivers of AIL 2: MT32MPU.ADV, A32MT32.DLL (all at an MPU-401, also General MIDI), SBDIG.ADV, SBPDIG.ADV, A32SBPDG.DLL */
	private static Sound ail(String shown, String driver, String b, int at) {
		String d = driver.toUpperCase(Locale.ROOT);
		if (!d.endsWith(".ADV") && !d.endsWith(".DLL"))
			return null;
		if (d.startsWith("MT32MPU") || d.startsWith("A32MT32") || d.startsWith("GENMIDI"))
			return midi(shown, word(b, at));
		if (d.startsWith("SBDIG") || d.startsWith("SBPDIG") || d.startsWith("A32SB"))
			return blaster(shown, word(b, at), word(b, at + 2), word(b, at + 4));
		return null;
	}

	private static Sound miles(String shown, String driver, Integer port, Integer irq, Integer dma) {
		if (StringUtils.isBlank(driver))
			return null;
		Sound s = GameHints.milesIni(shown, "DRIVER " + driver.trim());
		return s == null ? null: new Sound(shown, s.device(), port, irq, dma, null, null, null, s.sb16());
	}

	/** the lists that come with Aces of the Deep (SOUNDDRV.INI) and Dungeon Master II (SETUP.INI) */
	private static Sound hmiMusic(String shown, String id, String port) {
		return switch (hmiId(id)) {
			case "a001" -> midi(shown, GameHints.number(port, 16));
			case "a004" -> new Sound(shown, GameHints.MT32, GameHints.number(port, 16), null, null, null);
			case "a002", "a009" -> sound(shown, GameHints.ADLIB); // the FM chip
			case "a00a" -> sound(shown, GameHints.GUS);
			default -> null;
		};
	}

	private static Sound hmiDigital(String shown, String id, String port, String irq, String dma) {
		String i = hmiId(id);
		if (i.matches("e02[3-9a]"))
			return sound(shown, GameHints.GUS);
		if (!GameHints.HMI_SB.contains(i))
			return null;
		Integer d = GameHints.number(dma, 10);
		boolean high = i.equals("e017") || i.equals("e018");
		return new Sound(shown, GameHints.SB, GameHints.number(port, 16), GameHints.number(irq, 10), high ? null: d, high ? d: null, null, null, GameHints.isHmiSb16(i));
	}

	private static String hmiId(String id) {
		return org.apache.commons.lang3.Strings.CS.removeStart(StringUtils.defaultString(id).trim().toLowerCase(Locale.ROOT), "0x");
	}

	private static Sound sound(String shown, String device) {
		return new Sound(shown, device, null, null, null, null);
	}

	private static Sound midi(String shown, Integer port) {
		return new Sound(shown, GameHints.MIDI, port, null, null, null);
	}

	private static Sound blaster(String shown, String port, String irq, String dma) {
		return blaster(shown, GameHints.number(port, 16), GameHints.number(irq, 10), GameHints.number(dma, 10));
	}

	/** only with values a Sound Blaster can have: else the file is something else */
	private static Sound blaster(String shown, Integer port, Integer irq, Integer dma) {
		if ((port == null) || (port < 0x210) || (port > 0x300) || ((port & 0x0F) != 0) || ((irq != null) && (irq > 15)) || ((dma != null) && (dma > 7)))
			return null;
		return new Sound(shown, GameHints.SB, port, irq, dma, null);
	}

	private static String first(Map<String, String> values, String... keys) {
		for (String k: keys)
			if (values.get(k) != null)
				return values.get(k);
		return null;
	}

	private static String fileName(String path) {
		String p = StringUtils.defaultString(path).trim().toUpperCase(Locale.ROOT);
		return p.substring(Math.max(p.lastIndexOf('\\'), p.lastIndexOf('/')) + 1);
	}
}
