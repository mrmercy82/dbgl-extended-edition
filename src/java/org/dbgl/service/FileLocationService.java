/*
 *  Copyright (C) 2006-2025  Ronald Blankendaal
 *  Modified for the DBGL Extended Edition by mrmercy82 (with the help of AI)
 *  since 2026-11-01. Changes and their dates: CHANGELOG-en.txt, CHANGELOG-de.txt.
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
package org.dbgl.service;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.model.FileLocation;
import org.dbgl.model.ICanonicalize;
import org.dbgl.model.SearchResult;
import org.dbgl.model.SearchResult.ResultType;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.model.factory.DosboxVersionFactory;
import org.dbgl.util.FilesUtils;
import org.dbgl.util.SystemUtils;


public class FileLocationService {

	public static final String PROFILES_DIR_STRING = "profiles" + File.separatorChar;
	public static final String TEMPLATES_DIR_STRING = "templates" + File.separatorChar;
	public static final String CAPTURES_DIR_STRING = "captures" + File.separatorChar;
	public static final String DOSROOT_DIR_STRING = "dosroot" + File.separatorChar;
	public static final String EXPORT_DIR_STRING = "export" + File.separatorChar;
	public static final String XSL_DIR_STRING = "xsl" + File.separatorChar;
	public static final String MAPPER_DIR_STRING = "mapper" + File.separatorChar;
	public static final String DATABASE_DIR_STRING = "db" + File.separatorChar;

	public static final String MOBYGAMES_DATABASE_DATA = "mobygames.data";
	public static final String MOBYGAMES_DATABASE_SCRIPT = "mobygames.script";
	public static final String MOBYGAMES_DATABASE_PROPERTIES = "mobygames.properties";

	public static final String SHADERS_DIR_STRING = "shaders" + File.separatorChar;

	public static final String DOSBOX_EXE_STRING = SystemUtils.IS_WINDOWS ? "DOSBox.exe": SystemUtils.IS_OSX ? "DOSBox": "dosbox";
	public static final String DB_APP_EXT = ".app";
	public static final String DB_APP = "DOSBox" + DB_APP_EXT;
	public static final String DB_APP_EXE = "/Contents/MacOS/" + DOSBOX_EXE_STRING;

	public static final String DOSBOX_CONF_STRING = "dosbox.conf";
	public static final String SETUP_CONF = "setup.conf";
	public static final String TEMPLATE_CONF = "template.conf";

	public static final String PROGRAM_FILES = SystemUtils.IS_WINDOWS ? System.getenv("ProgramFiles"): null;
	public static final String DFEND_PATH_STRING = StringUtils.isNotBlank(PROGRAM_FILES) ? FilesUtils.concat(PROGRAM_FILES, "D-Fend"): "D-Fend";
	public static final String DFEND_PROFILES_STRING = "Profiles.dat";
	public static final String DFEND_STRING = FilesUtils.concat(DFEND_PATH_STRING, DFEND_PROFILES_STRING);
	public static final String DFEND_RELOADED_PATH_STRING = FilesUtils.concat(SystemUtils.USER_HOME, "D-Fend Reloaded");

	private static final String DEFAULT_TEMPLATES_XML_STRING = "default.xml";

	private static final String[] SHADER_EXTS = {"fx"};
	private static final String XSL_EXT = "xsl";

	/** alpha 49: the folder with the screenshots of all profiles */
	public File getCapturesDir() {
		return capturesDir_;
	}

	/** alpha 49: the folder exported lists go to by default */
	public File getExportDir() {
		return exportDir_;
	}

	private final File dataDir_, profilesDir_, templatesDir_, capturesDir_, dosrootDir_, exportDir_, xslDir_, dosboxDir_, tmpInstDir_, shadersDir_;

	private FileLocationService() {
		SettingsService settings = SettingsService.getInstance();

		File data = replaceTildeInPath(settings.getValue("directory", "data"));
		boolean dataInUserDir = !SystemUtils.PORTABLE && (SystemUtils.USE_USER_HOME_DIR || !FilesUtils.isWritableDirectory(data)); // alpha 48: portable
		dataDir_ = canonicalTo(new File("."), dataInUserDir ? new File(FilesUtils.concat(SystemUtils.USER_DATA_DIR, data)): data);

		profilesDir_ = new File(dataDir_, PROFILES_DIR_STRING);
		templatesDir_ = new File(dataDir_, TEMPLATES_DIR_STRING);
		capturesDir_ = new File(dataDir_, CAPTURES_DIR_STRING);
		dosrootDir_ = new File(dataDir_, DOSROOT_DIR_STRING);
		exportDir_ = new File(dataDir_, EXPORT_DIR_STRING);
		xslDir_ = new File(dataDir_, XSL_DIR_STRING);
		dosboxDir_ = canonicalTo(new File("."), replaceTildeInPath(settings.getValue("directory", "dosbox")));
		tmpInstDir_ = new File(dosrootDir_, settings.getValue("directory", "tmpinstall"));
		shadersDir_ = new File(dosrootDir_, SHADERS_DIR_STRING);

		if (dataInUserDir) {
			FilesUtils.copyDirIfDestinationDoesNotExist(new File(data, PROFILES_DIR_STRING), profilesDir_);
			FilesUtils.copyDirIfDestinationDoesNotExist(new File(data, TEMPLATES_DIR_STRING), templatesDir_);
			FilesUtils.copyDirIfDestinationDoesNotExist(new File(data, CAPTURES_DIR_STRING), capturesDir_);
			FilesUtils.copyDirIfDestinationDoesNotExist(new File(data, DOSROOT_DIR_STRING), dosrootDir_);
			FilesUtils.copyDirIfDestinationDoesNotExist(new File(data, EXPORT_DIR_STRING), exportDir_);
			FilesUtils.copyDirIfDestinationDoesNotExist(new File(data, XSL_DIR_STRING), xslDir_);

			File databaseFile = getFileFromConnectionString(settings.getValue("database", "connectionstring"));
			if (databaseFile != null)
				FilesUtils.copyDirIfDestinationDoesNotExist(new File(data, databaseFile.getParent()), new File(dataDir_, databaseFile.getParent()));

			File mobygamesDbFile = getFileFromConnectionString(settings.getValue("mobygames_database", "connectionstring"));
			if (mobygamesDbFile != null) {
				FilesUtils.copyFileIfDestinationDoesNotExist(new File(mobygamesDbFile.getParentFile(), MOBYGAMES_DATABASE_DATA), new File(dataDir_, mobygamesDbFile.getParent()));
				FilesUtils.copyFileIfDestinationDoesNotExist(new File(mobygamesDbFile.getParentFile(), MOBYGAMES_DATABASE_SCRIPT), new File(dataDir_, mobygamesDbFile.getParent()));
				FilesUtils.copyFileIfDestinationDoesNotExist(new File(mobygamesDbFile.getParentFile(), MOBYGAMES_DATABASE_PROPERTIES), new File(dataDir_, mobygamesDbFile.getParent()));
			}
			// alpha 53: the database of DBConf (DBGL 0.100 beta 18) as the one of MobyGames
			File dbconfFile = getFileFromConnectionString(settings.getValue("dbconf_database", "connectionstring"));
			if (dbconfFile != null)
				for (String name: new String[] {DBConfDatabaseService.DATA, DBConfDatabaseService.SCRIPT, DBConfDatabaseService.PROPERTIES})
					FilesUtils.copyFileIfDestinationDoesNotExist(new File(dbconfFile.getParentFile(), name), new File(dataDir_, dbconfFile.getParent()));
		}

		FilesUtils.createDirIfNonExisting(profilesDir_);
		FilesUtils.createDirIfNonExisting(templatesDir_);
		FilesUtils.createDirIfNonExisting(capturesDir_);
		FilesUtils.createDirIfNonExisting(dosrootDir_);
		FilesUtils.createDirIfNonExisting(exportDir_);
		FilesUtils.createDirIfNonExisting(xslDir_);
		FilesUtils.createDirIfNonExisting(dosboxDir_);
	}

	private static class FileLocationServiceHolder {
		private static final FileLocationService instance_ = new FileLocationService();
	}

	public static FileLocationService getInstance() {
		return FileLocationServiceHolder.instance_;
	}

	private static File canonicalTo(File base, File file) {
		if (base.isAbsolute() || file.isAbsolute()) {
			return new File(FilesUtils.concat(base, file));
		}
		try {
			return new File(base, file.getPath()).getCanonicalFile();
		} catch (IOException e) {
			return new File(base, file.getPath()).getAbsoluteFile();
		}
	}

	public ICanonicalize dataRelative() {
		return new ICanonicalize() {
			@Override
			public File initialize(String location) {
				return FilesUtils.makeRelativeTo(dataDir_, new File(location));
			}

			@Override
			public File canonicalize(File file) {
				return canonicalTo(dataDir_, file);
			}
		};
	}

	public ICanonicalize dosrootRelative() {
		return new ICanonicalize() {
			@Override
			public File initialize(String location) {
				return FilesUtils.makeRelativeTo(dosrootDir_, new File(location));
			}

			@Override
			public File canonicalize(File file) {
				return canonicalTo(dosrootDir_, file);
			}
		};
	}

	public ICanonicalize dosboxRelative() {
		return new ICanonicalize() {
			@Override
			public File initialize(String location) {
				return FilesUtils.makeRelativeTo(dosboxDir_, new File(location));
			}

			@Override
			public File canonicalize(File file) {
				return canonicalTo(dosboxDir_, file);
			}
		};
	}

	public static ICanonicalize standard() {
		return new ICanonicalize() {
			@Override
			public File initialize(String location) {
				return new File(location);
			}

			@Override
			public File canonicalize(File file) {
				return file;
			}
		};
	}

	/** the folder for DOSBox installations, relative paths of DOSBox versions are resolved against it */
	public File getDosboxDir() {
		return dosboxDir_;
	}

	public File getDataDir() {
		return dataDir_;
	}
	
	public File getDosroot() {
		return dosrootDir_;
	}

	public File getTemplatesDir() {
		return templatesDir_;
	}

	public File getProfilesDir() {
		return profilesDir_;
	}

	public File getTmpInstallDir() {
		return tmpInstDir_;
	}

	public FileLocation getDosrootLocation() {
		return new FileLocation(".", dosrootRelative());
	}

	public FileLocation getTmpInstallLocation() {
		return new FileLocation(tmpInstDir_.getPath(), dosrootRelative());
	}

	public String getCanonicalConnectionString(String connString) {
		File file = getFileFromConnectionString(connString);
		if (file != null) {
			// Some magic on the connection string
			int start = connString.indexOf("file:") + 5; // skip 'file:'
			int end = connString.indexOf(';', start);
			if (end == -1)
				end = connString.length();
			return connString.substring(0, start) + new FileLocation(file.getPath(), dataRelative()).getCanonicalFile() + connString.substring(end);
		}
		return connString;
	}

	public static File getFileFromConnectionString(String connString) {
		if (connString.contains("file:")) {
			// Some magic on the connection string
			int start = connString.indexOf("file:") + 5; // skip 'file:'
			int end = connString.indexOf(';', start);
			if (end == -1)
				end = connString.length();
			return replaceTildeInPath(connString.substring(start, end));
		}
		return null;
	}

	private static File replaceTildeInPath(String path) {
		// Linux and OSX have ~/ for the user's home-directory. Allow single ~ as well
		if ((SystemUtils.IS_LINUX || SystemUtils.IS_OSX) && (path.equals("~") || path.startsWith("~/")))
			return new File(path.replaceAll("^~", SystemUtils.USER_HOME));
		return new File(path);
	}

	public FileLocation getUniqueTemplateConfigFileLocation(int templateId) {
		return new FileLocation(TEMPLATES_DIR_STRING + templateId + FilesUtils.CONF_EXT, dataRelative());
	}

	public FileLocation getUniqueProfileConfigFileLocation(int profileId, String profileTitle, File mainDir) {
		SettingsService settings = SettingsService.getInstance();
		File path = (settings.getIntValue("profiledefaults", "confpath") == 0) || (mainDir == null) ? profilesDir_: mainDir;
		String prefix = settings.getIntValue("profiledefaults", "conffile") == 0 ? String.valueOf(profileId): profileTitle;
		File candidate = null;
		int nr = 1;
		do {
			candidate = new File(path, FilesUtils.toSafeFilename(prefix + ((nr > 1) ? "(" + nr + ")": "")) + FilesUtils.CONF_EXT);
			nr++;
		} while (FilesUtils.isExistingFile(dataRelative().canonicalize(candidate)));
		return new FileLocation(candidate.getPath(), dataRelative());
	}

	public FileLocation getProfileCapturesFileLocation(int profileId) {
		SettingsService settings = SettingsService.getInstance();
		String s = FileLocationService.CAPTURES_DIR_STRING;
		if (settings.getIntValue("profiledefaults", "capturespath") == 1)
			s += String.valueOf(profileId);
		return new FileLocation(s, dataRelative());
	}

	public boolean isCapturesDir(File location) {
		return location.equals(capturesDir_);
	}

	public FileLocation getTmpConfLocation() {
		return new FileLocation(PROFILES_DIR_STRING + SETUP_CONF, dataRelative());
	}

	public File getDefaultTemplatesXmlFile() {
		return new File(templatesDir_, DEFAULT_TEMPLATES_XML_STRING);
	}

	public static String getGpaExportFile(String fullPath, String title) {
		if (StringUtils.isBlank(title))
			return title;
		File base = new File(fullPath).getParentFile();
		if (base == null)
			base = new File(EXPORT_DIR_STRING);
		return new File(base, FilesUtils.toSafeFilename(title) + FilesUtils.GAMEPACKARCHIVE_EXT).getPath();
	}

	public String[] listGlShaderFilenames() {
		return new String[0];
	}

	public String[] listShaderFilenames() {
		if (shadersDir_.exists() && shadersDir_.isDirectory())
			return FileUtils.listFiles(shadersDir_, SHADER_EXTS, false).stream().sorted().map(File::getName).toArray(String[]::new);
		return new String[0];
	}

	public boolean hasXslDir() {
		return xslDir_.exists() && xslDir_.isDirectory();
	}

	public String[] listXslBaseNames() {
		if (hasXslDir())
			return FileUtils.listFiles(xslDir_, new String[] {XSL_EXT}, false).stream().sorted().map(x -> FilenameUtils.getBaseName(x.getName())).toArray(String[]::new);
		return new String[0];
	}

	public File xslBaseNameToFile(String baseName) {
		return new File(xslDir_, baseName + FilenameUtils.EXTENSION_SEPARATOR + XSL_EXT);
	}

	public SearchResult findDosbox() {
		// alpha 54: on a Mac first the DOSBox SVN that comes with DBGL (universal: also on Apple Silicon without Rosetta, and
		// without the crash of 0.74-3 in full screen on newer macOS); the DOSBox 0.74-3 that comes with it too stays a choice
		SearchResult svn = findSvnMac();
		return svn != null ? svn: findOfficialDosbox();
	}

	/** the official DOSBox (above all the 0.74-3 that comes with DBGL), as before alpha 54 */
	public SearchResult findOfficialDosbox() {
		List<String> allVersions = new ArrayList<>(SettingsService.SUPPORTED_DOSBOX_RELEASES);
		Collections.reverse(allVersions);
		return allVersions.stream().map(this::findDosbox).filter(x -> x.result_ != ResultType.NOTFOUND).findFirst().orElse(new SearchResult(ResultType.NOTFOUND, null));
	}

	/** alpha 54: DOSBox SVN for macOS as the packages of DBGL bring it: DOSBoxSVN.app of Dominus, reached through DOSBox-SVN */
	public static final String SVN_MAC_DIR = "DOSBox-SVN";
	public static final String SVN_MAC_EXE = "dosbox";
	public static final String SVN_MAC_CONF = "dosbox-SVN.conf";

	public static boolean isAppleSilicon() {
		return SystemUtils.IS_OSX && "aarch64".equals(System.getProperty("os.arch"));
	}

	/**
	 * alpha 54: that DOSBox SVN, or null when it is not there (not a Mac, or a package without it). Its configuration file is
	 * next to the folder, not in the app: a file added to the signed app would break its seal. DOSBox writes it the first time
	 * (the caller does that when it is missing)
	 */
	public SearchResult findSvnMac() {
		return SystemUtils.IS_OSX ? svnMacIn(dosboxDir_): null;
	}

	/**
	 * alpha 54 (TEST21): the configuration file of that DOSBox SVN on a Mac, in the data folder ("config"), not next to it in
	 * DBGL.app: there it was lost with each update of DBGL.app, and could not be written at all when macOS started DBGL from a
	 * copy that cannot be written (App Translocation, after a download)
	 */
	public File svnMacConf() {
		return new File(new File(dataDir_, org.dbgl.util.Scummvm.CONF_DIR), SVN_MAC_CONF);
	}

	/**
	 * alpha 54 (TEST21): macOS starts DBGL from a hidden copy that cannot be written ("App Translocation"), because the package
	 * came from the internet and DBGL.app was not moved since: DBGL cannot write into its program folder then (DOSBox files,
	 * updates), and the place changes with each start
	 */
	public static boolean isTranslocated() {
		return SystemUtils.IS_OSX && new File(".").getAbsolutePath().contains("/AppTranslocation/");
	}

	/** the same for a folder of DOSBox versions given (for tests on any system) */
	public SearchResult svnMacIn(File dosboxDir) {
		if (dosboxDir == null)
			return null;
		File dir = new File(dosboxDir, SVN_MAC_DIR);
		File exe = new File(dir, SVN_MAC_EXE);
		if (!FilesUtils.isExistingFile(exe))
			return null;
		String last = SettingsService.SVN_DOSBOX_FAM.versions_.get(SettingsService.SVN_DOSBOX_FAM.versions_.size() - 1);
		DosboxVersion db = DosboxVersionFactory.create("DOSBox SVN r4484", SettingsService.SVN_DOSBOX_FAM.title_, last, true, true, false, null,
			new FileLocation(dir.getPath(), dosboxRelative()).getFile().getPath(), new FileLocation(exe.getPath(), dosboxRelative()).getFile().getPath(), StringUtils.EMPTY,
			SystemUtils.IS_OSX ? svnMacConf().getPath(): new FileLocation(new File(dosboxDir, SVN_MAC_CONF).getPath(), dosboxRelative()).getFile().getPath());
		return new SearchResult(ResultType.COMPLETE, db);
	}

	/** alpha 57: where programs are on Linux: the usual folders (Debian has games in /usr/games), then the PATH */
	public static List<String> linuxProgramDirs() {
		List<String> dirs = new ArrayList<>(List.of("/usr/bin", "/usr/games", "/usr/local/bin", "/usr/local/games"));
		String path = System.getenv("PATH");
		if (path != null)
			for (String dir: path.split(File.pathSeparator))
				if (!dir.isBlank() && !dirs.contains(dir))
					dirs.add(dir);
		return dirs;
	}

	/**
	 * alpha 57: the DOSBox Staging and DOSBox-X installed on Linux (e.g. with the package manager), as "Locate DOSBox" does not
	 * know them (it looks for the official DOSBox): one program of each at most, Staging first
	 */
	public static List<File> findLinuxForks() {
		return SystemUtils.IS_LINUX ? findForksIn(linuxProgramDirs()): List.of();
	}

	/**
	 * alpha 57: the same on Windows: where the setups of DOSBox Staging and DOSBox-X install them (the program folders, for
	 * DOSBox-X also C:\\DOSBox-X), one of each at most, Staging first. macOS: see findMacForksIn
	 */
	public static List<File> findSystemForks() {
		if (SystemUtils.IS_LINUX)
			return findLinuxForks();
		if (SystemUtils.IS_OSX) {
			// the folders of applications, then wherever else Spotlight knows an app with DOSBox in its name
			List<File> folders = new ArrayList<>(List.of(new File("/Applications"), new File(SystemUtils.USER_HOME, "Applications")));
			for (File app: spotlightApps("dosbox"))
				if ((app.getParentFile() != null) && !folders.contains(app.getParentFile()))
					folders.add(app.getParentFile());
			return findMacForksIn(folders, List.of("/opt/homebrew/bin", "/usr/local/bin", "/opt/local/bin"));
		}
		if (!SystemUtils.IS_WINDOWS)
			return List.of();
		List<String> roots = new ArrayList<>();
		for (String env: List.of("ProgramFiles", "ProgramFiles(x86)", "ProgramW6432"))
			if ((System.getenv(env) != null) && !roots.contains(System.getenv(env)))
				roots.add(System.getenv(env));
		if (System.getenv("LOCALAPPDATA") != null)
			roots.add(System.getenv("LOCALAPPDATA") + "\\Programs");
		List<String> staging = new ArrayList<>(), x = new ArrayList<>();
		for (String root: roots) {
			staging.add(root + "\\DOSBox Staging\\dosbox.exe");
			x.add(root + "\\DOSBox-X\\dosbox-x.exe");
		}
		x.add((System.getenv("SystemDrive") != null ? System.getenv("SystemDrive"): "C:") + "\\DOSBox-X\\dosbox-x.exe");
		List<File> found = new ArrayList<>();
		for (List<String> candidates: List.of(staging, x))
			candidates.stream().map(File::new).filter(File::isFile).findFirst().ifPresent(found::add);
		return found;
	}

	/**
	 * alpha 57: the same on macOS: the app of DOSBox Staging and of DOSBox-X in the folders of applications (the program in
	 * Contents/MacOS of the app, whatever its exact name), else the programs a package manager installed (Homebrew, MacPorts);
	 * one of each at most, Staging first
	 */
	public static List<File> findMacForksIn(List<File> appFolders, List<String> binDirs) {
		List<File> found = new ArrayList<>(), bin = findForksIn(binDirs);
		for (boolean x: new boolean[] {false, true}) {
			File program = null;
			for (File folder: appFolders) {
				File[] apps = folder.listFiles(a -> a.isDirectory() && a.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".app") && (isDosboxX(a.getName()) == x)
						&& (x || a.getName().toLowerCase(java.util.Locale.ROOT).contains("staging")));
				if (apps == null)
					continue;
				java.util.Arrays.sort(apps);
				for (File app: apps) {
					File[] programs = new File(app, "Contents/MacOS").listFiles(p -> p.isFile() && p.canExecute() && p.getName().toLowerCase(java.util.Locale.ROOT).startsWith("dosbox"));
					if ((programs == null) || (programs.length == 0) || (program != null))
						continue;
					java.util.Arrays.sort(programs);
					program = programs[0];
				}
				if (program != null)
					break;
			}
			if (program == null)
				program = bin.stream().filter(b -> isDosboxX(b.getName()) == x).findFirst().orElse(null);
			if (program != null)
				found.add(program);
		}
		return found;
	}

	/** whether both name the same file, also where one is reached through a link; false if either is not there */
	public static boolean sameFile(File a, File b) {
		try {
			return (a != null) && (b != null) && a.exists() && b.exists() && a.toPath().toRealPath().equals(b.toPath().toRealPath());
		} catch (IOException | RuntimeException e) {
			return false;
		}
	}

	/**
	 * alpha 57, macOS: the apps whose file name has the word, as Spotlight knows them (mdfind, a program of macOS; the idea of a
	 * tester) - for apps kept outside the folders of applications. Empty on other systems, if Spotlight is off or takes longer
	 * than five seconds.
	 */
	public static List<File> spotlightApps(String word) {
		if (!SystemUtils.IS_OSX || !word.matches("[a-z]{3,20}") || !new File("/usr/bin/mdfind").canExecute())
			return List.of();
		Process process = null;
		try {
			process = new ProcessBuilder("/usr/bin/mdfind", "kMDItemContentType == \"com.apple.application-bundle\" && kMDItemFSName == \"*" + word + "*\"c")
					.redirectErrorStream(true).start();
			Process running = process;
			byte[] out = java.util.concurrent.CompletableFuture.supplyAsync(() -> {
				try {
					return running.getInputStream().readNBytes(64 * 1024);
				} catch (IOException e) {
					return new byte[0];
				}
			}).get(5, java.util.concurrent.TimeUnit.SECONDS);
			List<File> apps = new ArrayList<>();
			for (String line: new String(out, java.nio.charset.StandardCharsets.UTF_8).split("\\R")) {
				File app = new File(line.strip());
				if (line.strip().startsWith("/") && line.strip().toLowerCase(java.util.Locale.ROOT).endsWith(".app") && app.isDirectory() && (apps.size() < 20))
					apps.add(app);
			}
			return apps;
		} catch (Exception e) {
			return List.of();
		} finally {
			if (process != null)
				process.destroyForcibly();
		}
	}

	/** DOSBox-X by the name of its program or app ("dosbox-x", "DOSBox-X.app", "DosBox X") */
	public static boolean isDosboxX(String name) {
		return name.toLowerCase(java.util.Locale.ROOT).matches(".*dosbox[-_ ]?x(\\b.*|$)");
	}

	/** the same for the folders given (for tests on any system) */
	public static List<File> findForksIn(List<String> dirs) {
		List<File> found = new ArrayList<>();
		for (String name: List.of("dosbox-staging", "dosbox-x"))
			for (String dir: dirs) {
				File exe = new File(dir, name);
				if (exe.isFile() && exe.canExecute()) {
					found.add(exe);
					break;
				}
			}
		return found;
	}

	private SearchResult findDosbox(String versionToSearch) {
		File canExePath = null;
		File canConf = null;
		File canConfSuggestion = null;
		String version = null;

		String dosboxDirectoryString = "DOSBox-" + versionToSearch;
		File dosboxDirectory = new File(dosboxDir_, dosboxDirectoryString);

		if (FilesUtils.isExistingDirectory(dosboxDirectory)) {
			File exe = new File(dosboxDirectory, DOSBOX_EXE_STRING);

			if (FilesUtils.isExistingFile(exe)) {
				canExePath = exe.getParentFile();
				version = versionToSearch;
			}
		}

		if (canExePath == null) {
			if (SystemUtils.IS_WINDOWS) {
				String programFiles = System.getenv("ProgramFiles(x86)");
				if (programFiles == null)
					programFiles = System.getenv("ProgramFiles");

				File exePF = new File(new File(programFiles, dosboxDirectoryString), DOSBOX_EXE_STRING);
				if (FilesUtils.isExistingFile(exePF)) {
					canExePath = exePF.getParentFile();
					version = versionToSearch;
				}
			} else if (SystemUtils.IS_LINUX) {
				// alpha 57: not only /usr/bin: also where games and programs of one's own are (Debian: /usr/games), then the PATH
				for (String dir: linuxProgramDirs()) {
					File exePF = new File(dir, DOSBOX_EXE_STRING);
					if (FilesUtils.isExistingFile(exePF)) {
						canExePath = exePF.getParentFile();
						break;
					}
				}
			} else if (SystemUtils.IS_OSX) {
				File exePF = new File("/Applications/DOSBox.app/Contents/MacOS", DOSBOX_EXE_STRING);
				if (FilesUtils.isExistingFile(exePF)) {
					canExePath = exePF.getParentFile();
				}
			}
		}

		if (canExePath != null) {
			File conf = new File(canExePath, DOSBOX_CONF_STRING);
			if (FilesUtils.isExistingFile(conf)) {
				canConf = conf;
			} else {
				if (SystemUtils.IS_WINDOWS) {
					File confLAD = new File(new File(System.getenv("LOCALAPPDATA"), "DOSBox"), "dosbox-" + versionToSearch + ".conf");
					if (FilesUtils.isExistingFile(confLAD)) {
						canConf = confLAD;
						version = versionToSearch;
					} else {
						canConfSuggestion = confLAD;
					}
				} else if (SystemUtils.IS_LINUX) {
					File confLAD = new File(new File(SystemUtils.USER_HOME, ".dosbox"), "dosbox-" + versionToSearch + ".conf");
					if (FilesUtils.isExistingFile(confLAD)) {
						canConf = confLAD;
						version = versionToSearch;
					} else {
						canConfSuggestion = confLAD;
					}
				} else if (SystemUtils.IS_OSX) {
					File confLAD = new File(new File(SystemUtils.USER_HOME, "Library/Preferences"), "DOSBox " + versionToSearch + " Preferences");
					if (FilesUtils.isExistingFile(confLAD)) {
						canConf = confLAD;
						version = versionToSearch;
					} else {
						canConfSuggestion = confLAD;
					}
				}
			}
		}

		FileLocation exePath = null;
		if (canExePath != null)
			exePath = new FileLocation(canExePath.getPath(), dosboxRelative());
		FileLocation confPath = null;
		if (canConf != null)
			confPath = new FileLocation(canConf.getPath(), dosboxRelative());
		else if (canConfSuggestion != null)
			confPath = new FileLocation(canConfSuggestion.getPath(), dosboxRelative());

		DosboxVersion db = DosboxVersionFactory.create("DOSBox " + (version != null ? version: SettingsService.LATEST_SUPPORTED_DOSBOX_RELEASE),
			SettingsService.OFFICIAL_DOSBOX_FAM.title_, version != null ? version: SettingsService.LATEST_SUPPORTED_DOSBOX_RELEASE, true, true, false, null, exePath != null ? exePath.getFile().getPath(): StringUtils.EMPTY, StringUtils.EMPTY,
			StringUtils.EMPTY, confPath != null ? confPath.getFile().getPath(): StringUtils.EMPTY);

		ResultType res = ResultType.NOTFOUND;
		if (canExePath != null) {
			res = ResultType.EXEONLY;

			if (canConf != null && version != null) {
				res = ResultType.COMPLETE;
			}
		}

		return new SearchResult(res, db);
	}
}