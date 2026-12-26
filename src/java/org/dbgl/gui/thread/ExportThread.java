/*
 *  Copyright (C) 2006-2025  Ronald Blankendaal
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
package org.dbgl.gui.thread;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.zip.ZipOutputStream;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.TransformerException;
import org.apache.commons.io.FileUtils;
import org.dbgl.model.GamePack;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.entity.GamePackEntry;
import org.dbgl.service.ImportExportProfilesService;
import org.dbgl.util.StringRelatedUtils;
import org.dbgl.util.archive.ZipUtils;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.ProgressBar;
import org.eclipse.swt.widgets.Text;


public class ExportThread extends UIThread<GamePackEntry> {

	private GamePack gamePack_;
	private ZipOutputStream zipOutputStream_;

	public ExportThread(Text log, ProgressBar progressBar, Label status, GamePack gamePack, File target) throws IOException, ParserConfigurationException, TransformerException {
		super(log, progressBar, status, false);

		gamePack_ = gamePack;

		long bytes = 0;
		for (GamePackEntry entry: gamePack.getEntries()) {
			if (gamePack_.isCapturesAvailable()) {
				bytes += FileUtils.sizeOfDirectory(entry.getProfile().getCanonicalCaptures());
				if (org.dbgl.util.Savestates.dir(entry.getProfile()).isDirectory()) // alpha 56: their own folder now
					bytes += FileUtils.sizeOfDirectory(org.dbgl.util.Savestates.dir(entry.getProfile()));
			}
			if (gamePack_.isMapperfilesAvailable() && entry.getProfile().getCustomMapperFile() != null)
				bytes += entry.getProfile().getCustomMapperFile().length();
			if (gamePack_.isGamedataAvailable() && gamePack.getEntries().stream().noneMatch(x -> entry != x && entry.getGameDir().equals(x.getGameDir()) && (entry.getId() > x.getId())))
				bytes += FileUtils.sizeOfDirectory(entry.getCanonicalGameDir());
			bytes++;
		}

		setObjects(gamePack.getEntries());
		setTotal(bytes);

		zipOutputStream_ = new ZipOutputStream(new FileOutputStream(target));

		ImportExportProfilesService.export(gamePack, zipOutputStream_);
	}

	@Override
	public String work(GamePackEntry entry) throws IOException {
		displayTitle(text_.get("dialog.export.exporting", new Object[] {getTitle(entry)}));

		Profile prof = entry.getProfile();

		if (gamePack_.isGamedataAvailable() && (entry.getOutside() != null))
			for (File missing: entry.getOutside().missing())
				messageLog_.append(PREFIX_OK).append(text_.get("dialog.export.notice.notincluded", new Object[] {missing})).append(org.apache.commons.lang3.StringUtils.LF);

		if (gamePack_.isCapturesAvailable()) {
			try {
				// alpha 56: the save states of DOSBox-X are in their own folder now; in the package they go where they were before
				// (captures/savestates), so that earlier versions import them, and the import here puts them back in their own
				// folder. Those at the new place come first; one still at the earlier place only if there is none of its name there
				File captures = prof.getCanonicalCaptures();
				File states = org.dbgl.util.Savestates.dir(prof), statesOld = org.dbgl.util.Savestates.oldDir(prof);
				boolean apart = !states.equals(statesOld);
				String[] children = captures.list();
				if (children == null)
					throw new IOException(text_.get("general.error.opendir", new Object[] {captures}));
				for (String child: children) {
					File src = new File(captures, child);
					if (apart && child.equals(org.dbgl.util.Savestates.DIR) && src.isDirectory())
						continue; // below
					ZipUtils.zipEntry(zipOutputStream_, src, new File(entry.getArchiveCapturesDir(), child), this);
					if (src.isDirectory())
						ZipUtils.zipDir(zipOutputStream_, src, entry.getArchiveCapturesDir(), captures, this);
				}
				// alpha 52: the backups of the saved games are in a folder of their own now; in the package where they were
				// before (captures/savegames), so that earlier versions import them as well; none that is there already
				File savegames = org.dbgl.util.SavegameBackup.dir(prof), old = org.dbgl.util.SavegameBackup.oldDir(prof);
				File[] own = savegames.listFiles(File::isFile);
				if ((own != null) && (own.length > 0)) {
					File inZip = new File(entry.getArchiveCapturesDir(), org.dbgl.util.SavegameBackup.DIR);
					if (!old.isDirectory())
						ZipUtils.zipEntry(zipOutputStream_, savegames, inZip, this);
					for (File f: own)
						if (!new File(old, f.getName()).exists())
							ZipUtils.zipEntry(zipOutputStream_, f, new File(inZip, f.getName()), this);
				}
				if (apart) {
					File inZip = new File(entry.getArchiveCapturesDir(), org.dbgl.util.Savestates.DIR);
					java.util.Map<String, File> files = new java.util.TreeMap<>();
					for (File base: new File[] {statesOld, states}) { // the new place last: it wins
						java.util.List<File> found = new java.util.ArrayList<>();
						org.dbgl.util.Savestates.collect(base, found);
						for (File f: found)
							files.put(base.toPath().relativize(f.toPath()).toString().replace(File.separatorChar, '/'), f);
					}
					java.util.Set<String> folders = new java.util.HashSet<>();
					for (java.util.Map.Entry<String, File> f: files.entrySet()) {
						String[] parts = ("" + f.getKey()).split("/");
						StringBuilder path = new StringBuilder();
						for (int i = -1; i < parts.length - 1; i++) { // the folder savestates itself, then the ones below
							if (i >= 0)
								path.append(path.length() > 0 ? "/": "").append(parts[i]);
							if (folders.add(path.toString()))
								ZipUtils.zipEntry(zipOutputStream_, states.isDirectory() ? states: statesOld, path.length() == 0 ? inZip: new File(inZip, path.toString()), this);
						}
						ZipUtils.zipEntry(zipOutputStream_, f.getValue(), new File(inZip, f.getKey()), this);
					}
				}
			} catch (IOException e) {
				throw new IOException(text_.get("dialog.export.error.exportcaptures", new Object[] {prof.getTitle(), StringRelatedUtils.toString(e)}), e);
			}
		}

		if (gamePack_.isMapperfilesAvailable() && entry.getProfile().getCustomMapperFile() != null) {
			try {
				ZipUtils.zipEntry(zipOutputStream_, entry.getProfile().getCustomMapperFile(), entry.getArchiveMapper(), this);
			} catch (IOException e) {
				throw new IOException(text_.get("dialog.export.error.exportmapper", new Object[] {prof.getTitle(), StringRelatedUtils.toString(e)}), e);
			}
		}

		if (gamePack_.isGamedataAvailable() && getObjects().stream().noneMatch(x -> entry != x && entry.getGameDir().equals(x.getGameDir()) && (entry.getId() > x.getId()))) {
			try {
				ZipUtils.zipDir(zipOutputStream_, entry.getCanonicalGameDir(), entry.getArchiveGameDir(), entry.getCanonicalGameDir(), this);
			} catch (IOException e) {
				throw new IOException(text_.get("dialog.export.error.exportgamedata", new Object[] {prof.getTitle(), StringRelatedUtils.toString(e)}), e);
			}
		}

		return null;
	}

	@Override
	public String getTitle(GamePackEntry entry) {
		return entry.getProfile().getTitle();
	}

	@Override
	public void preFinish() throws IOException {
		zipOutputStream_.close();
	}
}