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
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;


import org.apache.commons.lang3.StringUtils;
import org.dbgl.constants.Constants;
import org.dbgl.model.Link;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.entity.SharedConf;
import org.dbgl.service.DBConfDatabaseService;
import org.dbgl.model.factory.ProfileFactory;
import org.dbgl.model.repository.GameFilesRepository.GameDirEntry;
import org.dbgl.model.repository.ProfileRepository;
import org.dbgl.service.SettingsService;
import org.dbgl.util.searchengine.MetropolisSearchEngine;
import org.dbgl.util.searchengine.WebSearchEngine;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.ProgressBar;
import org.eclipse.swt.widgets.Text;


public class ImportDirThread extends UIThread<GameDirEntry> {

	private static final SettingsService settings_ = SettingsService.getInstance();
	private static final WebSearchEngine engine_ = MetropolisSearchEngine.getInstance();

	private final List<GameDirEntry> games_;
	private final Profile profile_;
	private final boolean consultConf_;
	/** TEST a55-8: the profiles made, to select them in the list afterwards */
	private final List<Integer> imported_ = java.util.Collections.synchronizedList(new java.util.ArrayList<>());

	public ImportDirThread(Text log, ProgressBar progressBar, Label status, List<GameDirEntry> games, Profile profile, boolean consultConf) {
		super(log, progressBar, status, true);

		games_ = games;
		profile_ = profile;
		consultConf_ = consultConf;

		setObjects(games_);
		setTotal(games_.size());
	}

	@Override
	public String work(GameDirEntry entry) throws IOException, SQLException {
		displayTitle(text_.get("dialog.import.importing", new Object[] {getTitle(entry)}));

		Profile prof = ProfileFactory.createCopy(profile_);
		prof.loadConfigurationData(text_, profile_.getConfigurationString(), new File(""));

		prof.setTitle(entry.webProfile_.getTitle());
		if (settings_.getBooleanValue(engine_.getSimpleName(), "set_developer"))
			prof.setDeveloper(entry.webProfile_.getDeveloperName());
		if (settings_.getBooleanValue(engine_.getSimpleName(), "set_publisher"))
			prof.setPublisher(entry.webProfile_.getPublisherName());
		if (settings_.getBooleanValue(engine_.getSimpleName(), "set_year"))
			prof.setYear(entry.webProfile_.getYear());
		if (settings_.getBooleanValue(engine_.getSimpleName(), "set_genre"))
			prof.setGenre(entry.webProfile_.getGenre());
		prof.adoptSeries(entry.webProfile_.getSeries(), entry.webProfile_.getTitle()); // alpha 49
		if (settings_.getBooleanValue(engine_.getSimpleName(), "set_link")) {
			Link[] links = new Link[Profile.NR_OF_LINK_TITLES];
			for (int i = 0; i < Profile.NR_OF_LINK_TITLES; i++) {
				links[i] = new Link(StringUtils.EMPTY, StringUtils.EMPTY);
			}
			links[0] = new Link(text_.get("dialog.profile.searchengine.link.maininfo", new String[] {engine_.getName()}), entry.webProfile_.getUrl());
			prof.setLinks(links);
		}
		if (settings_.getBooleanValue(engine_.getSimpleName(), "set_description"))
			prof.setNotes(entry.webProfile_.getNotes());
		if (settings_.getBooleanValue(engine_.getSimpleName(), "set_rank"))
			prof.setCustomInts(new int[] {entry.webProfile_.getRank(), 0});
		prof.setSetupFileLocation(entry.getOptSetup().isPresent() ? entry.getSetup().getPath(): StringUtils.EMPTY);

		// alpha 53 (TEST24): a start program in a folder below the game folder (a game folder of the import from a folder): the game
		// folder as the drive, as "Games without profile from folder" had it, so that the game finds its other folders
		if (!entry.getMain().getParentFile().equals(entry.dir_) && entry.getMain().toPath().startsWith(entry.dir_.toPath()))
			prof.addRequiredMount(false, new File(entry.dir_, entry.getMain().getName()).getPath(), false);
		prof.addRequiredMount(false, entry.getMain().getPath(), false);
		prof.setAutoexecSettings(entry.getMain().getPath(), StringUtils.defaultString(entry.params_)); // TEST26: e.g. the program for Windows
		if (entry.cdImage_ != null) { // alpha 55: the CD of a learned game of Windows, the game started from there ("WIN D:\\CONGO.EXE")
			prof.getConfiguration().getAutoexec().addMount("imgmount D \"" + entry.cdImage_.getPath() + "\" -t iso");
			prof.adaptImageMountsToDosbox(); // TEST a55-2: DOSBox Staging 0.83 and newer: "mount D ... -t cdrom"
		}

		if (consultConf_ && org.dbgl.util.DBConfAdvice.suggestedFor(prof.getDosboxVersion())) { // alpha 61: only for the DOSBox it was made with
			// alpha 53: from the database next to DBGL (DBGL 0.100 beta 18), and only for exactly this title: share.dbgl.org also
			// gave "Doom II" for "Doom", so that a game with a longer namesake got no configuration
			List<SharedConf> confs = DBConfDatabaseService.exact(prof.getTitle());

			if (confs.isEmpty()) {
				messageLog_.append(PREFIX_ERR).append(text_.get("general.notice.searchenginenoresults", new String[] {Constants.DBCONFWS, prof.getTitle()})).append(StringUtils.LF);
			} else if (confs.size() == 1) {
				prof.getConfiguration().clearSections();
				// alpha 53: for DOSBox 0.74 also the settings about the game from the full configuration
				prof.loadConfigurationData(text_, org.dbgl.util.DBConfAdvice.toLoad(confs.get(0), prof.getDosboxVersion()), new File(confs.get(0).getGameTitle()));
				messageLog_.append(PREFIX_OK).append(text_.get("dialog.importdir.notice.conffound", prof.getTitle())).append(StringUtils.LF);
			} else {
				messageLog_.append(PREFIX_ERR).append(text_.get("dialog.multiprofile.notice.titlenotunique", new String[] {Constants.DBCONFWS, prof.getTitle()})).append(StringUtils.LF);
			}
		}

		ProfileRepository pRepo = new ProfileRepository();
		prof = pRepo.add(prof);
		imported_.add(prof.getId());

		messageLog_.append(PREFIX_OK).append(
			text_.get("dialog.import.notice.createddbentry", new Object[] {prof.getId(), prof.getConfigurationFile(), prof.getCapturesString(), prof.getDosboxVersion().getTitle()})).append(
				StringUtils.LF);

		return null;
	}

	/** TEST a55-8: the IDs of the profiles made */
	public List<Integer> importedIds() {
		synchronized (imported_) {
			return List.copyOf(imported_);
		}
	}

	@Override
	public String getTitle(GameDirEntry obj) {
		return obj.webProfile_.getTitle() + " (" + obj.dir_.getPath() + ")";
	}

}