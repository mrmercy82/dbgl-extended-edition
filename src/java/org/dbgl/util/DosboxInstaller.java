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

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;


/**
 * Downloads a release of DOSBox Staging or DOSBox-X from GitHub and unpacks it into the DOSBox folder of DBGL, so it can be
 * added as a new DOSBox version. Windows and Linux builds are supported; for macOS (disk images) the download page is opened
 * instead.
 */
public final class DosboxInstaller {

	private static final List<String> EXECUTABLES = List.of("dosbox.exe", "dosbox-x.exe", "dosbox", "dosbox-x");

	private DosboxInstaller() {
	}

	/**
	 * @return the downloadable file (name, URL) that fits this computer best, or null if there is none (e.g. only a macOS disk
	 *         image, or only an installer)
	 */
	public static String[] chooseAsset(List<String[]> assets, boolean windows, boolean linux, boolean arm) {
		String[] best = null;
		int bestScore = 0;
		for (String[] asset: assets) {
			int score = score(asset[0].toLowerCase(Locale.ROOT), windows, linux, arm);
			if (score > bestScore) {
				best = asset;
				bestScore = score;
			}
		}
		return best;
	}

	/** @return the downloadable files that fit this computer, the best (recommended) one first */
	public static List<String[]> candidates(List<String[]> assets, boolean windows, boolean linux, boolean arm) {
		return assets.stream().filter(a -> score(a[0].toLowerCase(Locale.ROOT), windows, linux, arm) > 0)
				.sorted((a, b) -> Integer.compare(score(b[0].toLowerCase(Locale.ROOT), windows, linux, arm), score(a[0].toLowerCase(Locale.ROOT), windows, linux, arm))).toList();
	}

	/** thrown when the user cancelled a download */
	public static class CancelledException extends IOException {
		private static final long serialVersionUID = 1L;

		public CancelledException() {
			super("cancelled");
		}
	}

	/**
	 * Check a downloaded file against the digest GitHub publishes for it ("sha256:&lt;hex&gt;").
	 *
	 * @return true if it matches, false if there is no digest to compare with
	 * @throws IOException if the file does not match: it is incomplete or was changed
	 */
	public static boolean verify(File file, String digest) throws IOException {
		if ((digest == null) || !digest.toLowerCase(Locale.ROOT).startsWith("sha256:"))
			return false;
		String expected = digest.substring(7).trim().toLowerCase(Locale.ROOT);
		try (InputStream in = Files.newInputStream(file.toPath())) {
			java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
			byte[] buffer = new byte[64 * 1024];
			for (int n; (n = in.read(buffer)) > 0;)
				md.update(buffer, 0, n);
			String actual = java.util.HexFormat.of().formatHex(md.digest());
			if (!actual.equals(expected))
				throw new IOException("SHA-256 mismatch for " + file.getName() + ": expected " + expected + ", got " + actual);
			return true;
		} catch (java.security.NoSuchAlgorithmException e) {
			throw new IOException(e);
		}
	}

	/** alpha 61: is this the build of DOSBox-X its project recommends for Windows today: Visual Studio, 64 bits, not for old computers */
	static boolean recommendedForWindows(String name) {
		String n = name.toLowerCase(Locale.ROOT);
		return n.contains("vsbuild") && (n.contains("win64") || n.contains("arm64")) && !n.contains("lowend");
	}

	static int score(String name, boolean windows, boolean linux, boolean arm) {
		boolean archive = name.endsWith(".zip") || name.endsWith(".tar.xz") || name.endsWith(".tar.gz") || name.endsWith(".tar.bz2");
		if (!archive || name.contains("source") || name.contains("src") || name.contains("debug") || name.contains("pdb") || name.contains("symbols") || name.contains("installer"))
			return 0;
		// TEST32: the MinGW builds of DOSBox-X are called "dosbox-x-mingw64-2026.08.31-portable.zip" (no "win" in the name)
		// alpha 55: so are the Visual Studio builds for ARM ("dosbox-x-vsbuild-arm64-2026.12.01-portable.zip"): Windows on ARM
		// was offered no download of DOSBox-X, only its page
		boolean forWindows = name.contains("win") || name.contains("mingw") || name.contains("vsbuild");
		boolean forLinux = name.contains("linux") || name.contains("appimage"); // alpha 61: DOSBox-X ("dosbox-x_2027.01.01_amd64.AppImage.zip")
		if ((windows && !forWindows) || (linux && !forLinux) || (!windows && !linux))
			return 0;
		boolean nameArm = name.contains("arm64") || name.contains("aarch64") || name.contains("arm32"); // arm32: after arm64 (not 64 bits)
		boolean name64 = name.contains("x86_64") || name.contains("x64") || name.contains("win64") || name.contains("amd64") || name.contains("mingw64");
		if (arm != nameArm)
			return 0;
		int score = 10;
		if (name64 || (nameArm && !name.contains("arm32")))
			score += 5;
		if (name.contains("win32") || name.contains("x86-") || name.contains("i686") || name.contains("mingw32"))
			score -= 6; // 32-bit builds only when there is nothing else
		if (name.contains("vsbuild")) // DOSBox-X: the Visual Studio build is the recommended one for Windows
			score += 3;
		if (name.contains("lowend")) // DOSBox-X: for old computers (lowend, lowend9x for Windows 9x)
			score -= 4;
		if (name.contains("sdl1"))
			score -= 2;
		if (name.endsWith(".zip"))
			score += 1;
		return Math.max(score, 1);
	}

	/**
	 * Alpha 53: the kind of a DOSBox-X build for Windows, to say what tells them apart: "vsbuild" (Visual Studio, recommended by
	 * the DOSBox-X project), "mingw", or null for other files.
	 */
	public static String buildKind(String name) {
		String n = name.toLowerCase(Locale.ROOT);
		if (n.contains("vsbuild"))
			return "vsbuild";
		if (n.contains("mingw"))
			return "mingw";
		return null;
	}

	/** download a file, reporting the progress in percent (or -1 when the size is unknown) */
	public static File download(String url, File target, IntConsumer progress) throws IOException, InterruptedException {
		return download(url, target, progress, () -> false);
	}

	/** download a file; cancelled is asked regularly and stops the download with a CancelledException */
	public static File download(String url, File target, IntConsumer progress, java.util.function.BooleanSupplier cancelled) throws IOException, InterruptedException {
		HttpClient client = HttpClient.newBuilder().proxy(ProxySelector.getDefault()).connectTimeout(Duration.ofSeconds(15)).followRedirects(HttpClient.Redirect.ALWAYS).build();
		HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(10)).header("User-Agent", "DBGL").GET().build();
		HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
		if (response.statusCode() != 200)
			throw new IOException("HTTP " + response.statusCode() + ": " + url);
		long total = response.headers().firstValueAsLong("Content-Length").orElse(-1);
		try (InputStream in = response.body(); var out = Files.newOutputStream(target.toPath())) {
			byte[] buffer = new byte[64 * 1024];
			long done = 0;
			int lastPercent = -2;
			for (int n; (n = in.read(buffer)) > 0;) {
				if (cancelled.getAsBoolean())
					throw new CancelledException();
				out.write(buffer, 0, n);
				done += n;
				int percent = total > 0 ? (int)(done * 100 / total): -1;
				if (percent != lastPercent) {
					progress.accept(percent);
					lastPercent = percent;
				}
			}
		}
		return target;
	}

	/**
	 * Unpack a .zip (in Java) or a .tar.xz/.tar.gz (with the tar of the system) into dir. Existing files are only replaced when
	 * overwrite is true, and configuration files (*.conf) never: they may hold the user's settings. Alpha 49: an archive that has
	 * everything in one folder ("dosbox-staging-v0.83.0/...") is unpacked without that folder, so that DOSBox does not end up in
	 * "dosbox-staging-0.83.0/dosbox-staging-v0.83.0".
	 *
	 * @return the number of existing files that were kept
	 */
	public static int unpack(File archive, File dir, boolean overwrite) throws IOException, InterruptedException {
		File tmp = Files.createTempDirectory("dbgl-unpack").toFile();
		try {
			extract(archive, tmp);
			int kept = copyTree(contentRoot(tmp).toPath(), dir.toPath(), overwrite);
			try {
				DosboxPackage.write(contentRoot(tmp).toPath(), dir); // alpha 61: to tell the user's own files from these later
			} catch (IOException e) {
				System.err.println("The files of the package could not be noted: " + e);
			}
			return kept;
		} finally {
			try (Stream<Path> files = Files.walk(tmp.toPath())) {
				files.sorted(java.util.Comparator.reverseOrder()).map(Path::toFile).forEach(File::delete);
			}
		}
	}

	/** the folder the files of an unpacked archive are in: dir itself, or the one folder that is all it contains (also nested) */
	static File contentRoot(File dir) {
		File root = dir;
		for (int depth = 0; depth < 3; depth++) {
			File[] entries = root.listFiles();
			if ((entries == null) || (entries.length != 1) || !entries[0].isDirectory())
				break;
			root = entries[0];
		}
		return root;
	}

	/** @return true if dir exists and contains anything */
	public static boolean hasContent(File dir) {
		String[] names = dir.list();
		return (names != null) && (names.length > 0);
	}

	private static int copyTree(Path from, Path to, boolean overwrite) throws IOException {
		int kept = 0;
		try (Stream<Path> files = Files.walk(from)) {
			for (Path src: (Iterable<Path>)files::iterator) {
				Path dst = to.resolve(from.relativize(src).toString());
				if (Files.isDirectory(src)) {
					Files.createDirectories(dst);
				} else if (Files.exists(dst) && (!overwrite || dst.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".conf"))) {
					kept++;
				} else {
					Files.copy(src, dst, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
				}
			}
		}
		return kept;
	}

	static void extract(File archive, File dir) throws IOException, InterruptedException {
		Files.createDirectories(dir.toPath());
		String name = archive.getName().toLowerCase(Locale.ROOT);
		if (name.endsWith(".zip")) {
			Path base = dir.toPath().toAbsolutePath().normalize();
			try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(archive.toPath()))) {
				for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
					Path target = base.resolve(entry.getName()).normalize();
					if (!target.startsWith(base))
						throw new IOException("Invalid entry in archive: " + entry.getName());
					if (entry.isDirectory()) {
						Files.createDirectories(target);
					} else {
						Files.createDirectories(target.getParent());
						Files.copy(zip, target, StandardCopyOption.REPLACE_EXISTING);
					}
				}
			}
		} else {
			Process p = new ProcessBuilder("tar", "-xf", archive.getAbsolutePath(), "-C", dir.getAbsolutePath()).redirectErrorStream(true).start();
			String output = new String(p.getInputStream().readAllBytes());
			if (!p.waitFor(5, TimeUnit.MINUTES) || (p.exitValue() != 0))
				throw new IOException("tar failed: " + output);
		}
	}

	/** @return the executable names of a DOSBox family, e.g. dosbox-x.exe for DOSBox-X */
	public static List<String> executableNames(String family) {
		if (family.toLowerCase(Locale.ROOT).contains("scummvm")) // alpha 54 (TEST16): its portable ZIP for Windows
			return List.of("scummvm.exe", "scummvm");
		return family.toLowerCase(Locale.ROOT).contains("dosbox-x") ? List.of("dosbox-x.exe", "dosbox-x"): List.of("dosbox.exe", "dosbox");
	}

	/** @return the configuration file name DOSBox itself uses: dosbox-x.conf for DOSBox-X, dosbox.conf for the others */
	public static String configurationName(String family) {
		return family.toLowerCase(Locale.ROOT).contains("dosbox-x") ? "dosbox-x.conf": "dosbox.conf";
	}

	/** @return the DOSBox executable in the unpacked folder (searched a few levels deep), or null */
	public static File findExecutable(File dir) throws IOException {
		return findExecutable(dir, EXECUTABLES);
	}

	/** @return the executable with one of the names in the unpacked folder, the least deep one; null if there is none */
	public static File findExecutable(File dir, List<String> names) throws IOException {
		boolean x = names.contains("dosbox-x"); // alpha 61: also as an AppImage
		try (Stream<Path> files = Files.walk(dir.toPath(), 5)) {
			return files.filter(Files::isRegularFile).filter(p -> names.contains(p.getFileName().toString().toLowerCase(Locale.ROOT)) || (x && AppImages.isDosboxX(p.getFileName().toString())))
					.sorted((a, b) -> Integer.compare(a.getNameCount(), b.getNameCount())).map(Path::toFile).findFirst().map(f -> {
						if (!f.getName().endsWith(".exe"))
							f.setExecutable(true);
						return f;
					}).orElse(null);
		}
	}

	/** @return a folder name for the installation, e.g. "DOSBox Staging 0.83.0" -> "dosbox-staging-0.83.0" */
	public static String folderName(String family, String version) {
		return (family + '-' + version).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9.\\-]+", "-");
	}
}
