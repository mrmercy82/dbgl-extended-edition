/*
 *  Copyright (C) 2006-2025  Ronald Blankendaal
 *  Modified for the DBGL Extended Edition by mrmercy82 (with the help of AI)
 *  since 2026-10-31. Changes and their dates: CHANGELOG-en.txt, CHANGELOG-de.txt.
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
package org.dbgl.gui.abstractdialog;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.dbgl.gui.controls.Button_;
import org.dbgl.gui.controls.Chain;
import org.dbgl.gui.controls.Composite_;
import org.dbgl.gui.controls.Mess_;
import org.dbgl.gui.controls.SearchEngineSelector;
import org.dbgl.gui.controls.TextControl_;
import org.dbgl.model.SearchEngineImageInformation;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.aggregate.Template;
import org.dbgl.model.conf.Autoexec;
import org.dbgl.model.entity.TemplateProfileBase;
import org.dbgl.model.repository.BaseRepository;
import org.dbgl.model.repository.TemplateRepository;
import org.dbgl.model.repository.TitledEntityRepository;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Scale;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;
import org.eclipse.swt.widgets.ToolBar;


public abstract class EditProfileDialog<T> extends EditConfigurableDialog<T> {

	protected String[] developersList_, publishersList_, genresList_, yearsList_, statusList_;
	protected List<String[]> customList_;
	protected List<Template> templatesList_;

	protected Text title_, notes_;
	protected SearchEngineSelector engineSelector_;
	protected Text[] link_, linkTitle_;
	protected Button[] linkBrowseButton_;
	protected Combo developer_, publisher_, genre_, year_;
	protected Scale custom9_;
	protected Combo templateCombo_;
	protected Button loadfix_;
	protected Combo loadfixValue_;
	protected Text img_[], main_, setup_;
	protected Composite webImagesSpaceHolder_;
	protected SearchEngineImageInformation[] imageInformation_;
	protected Button[] imgButtons_;

	protected int templateIndex_;

	protected EditProfileDialog(Shell parent) {
		super(parent, "profiledialog");
	}

	@Override
	protected boolean prepare() {
		if (!super.prepare())
			return false;

		try {
			TemplateRepository templRepo = new TemplateRepository();
			TitledEntityRepository titledRepo = new TitledEntityRepository();

			templatesList_ = templRepo.listAll(dbversionsList_);
			developersList_ = titledRepo.developers();
			publishersList_ = titledRepo.publishers();
			genresList_ = titledRepo.genres();
			yearsList_ = titledRepo.years();
			statusList_ = titledRepo.statuses();

			customList_ = new ArrayList<>();
			for (int i = 0; i < Profile.NR_OF_CUSTOM_STRING_DROPDOWNS; i++) {
				customList_.add(titledRepo.customValues(i));
			}

			templateIndex_ = BaseRepository.indexOfDefault(templatesList_);

			return true;
		} catch (Exception e) {
			Mess_.on(getParent()).exception(e).warning();
			return false;
		}
	}

	/** alpha 49: series and part on the Info page (filled from an online source if empty) */
	protected org.eclipse.swt.widgets.Combo series_;
	protected org.eclipse.swt.widgets.Spinner seriesPart_;

	/** alpha 54: the hint shown when the game starts */
	protected Text startHint_;

	/** alpha 54 (TEST32): DOSBox-X changes the CD with Host+D, the others with Ctrl+F4 */
	static String cdChangeKey(TemplateProfileBase configurable) {
		String family = (configurable == null) || (configurable.getDosboxVersion() == null) ? "": org.apache.commons.lang3.StringUtils.defaultString(configurable.getDosboxVersion().getFamily());
		return family.toLowerCase(java.util.Locale.ROOT).contains("dosbox-x") ? "dialog.profile.starthint.cdchange.x": "dialog.profile.starthint.cdchange";
	}

	/** alpha 54: a drive with more than one image (CDs changed with Ctrl+F4) */
	public static boolean severalImagesOnADrive(TemplateProfileBase configurable) {
		if ((configurable == null) || (configurable.getConfiguration() == null))
			return false;
		return configurable.getConfiguration().getAutoexec().getMountingpoints().stream().anyMatch(
			m -> (m instanceof org.dbgl.model.conf.mount.ImageMount im) && (im.getImgPaths() != null) && (im.getImgPaths().length > 1));
	}

	/** alpha 49: the names of the game series there are */
	private static List<String> seriesNames() {
		try {
			return new org.dbgl.model.repository.ProfileRepository().listSeriesNames();
		} catch (java.sql.SQLException e) {
			return new java.util.ArrayList<>();
		}
	}

	protected Composite createInfoPage(TemplateProfileBase configurable, Composite parent, boolean focusOnTitle) {
		Composite composite = createPage("dialog.template.tab.info", parent, 6);

		title_ = Chain.on(composite).lbl(l -> l.key("dialog.profile.title")).txt(t -> t.horSpan(4)).profile(Profile::getTitle, Profile::setTitle).build(metaControls_).init(configurable).getText();

		ToolBar toolBar = createToolBar(composite);

		engineSelector_ = new SearchEngineSelector(toolBar, false);

		developer_ = Chain.on(composite).lbl(l -> l.key("dialog.profile.developer")).cmb(c -> c.horSpan(2).autoSelect(developersList_)).profile(Profile::getDeveloper, Profile::setDeveloper).build(
			metaControls_).init(configurable).getCombo();
		publisher_ = Chain.on(composite).lbl(l -> l.key("dialog.profile.publisher")).cmb(c -> c.horSpan(2).autoSelect(publishersList_)).profile(Profile::getPublisher, Profile::setPublisher).build(
			metaControls_).init(configurable).getCombo();
		genre_ = Chain.on(composite).lbl(l -> l.key("dialog.profile.genre")).cmb(c -> c.horSpan(2).autoSelect(genresList_)).profile(Profile::getGenre, Profile::setGenre).build(
			metaControls_).init(configurable).getCombo();
		year_ = Chain.on(composite).lbl(l -> l.key("dialog.profile.year")).cmb(c -> c.horSpan(2).autoSelect(yearsList_)).profile(Profile::getYear, Profile::setYear).build(metaControls_).init(configurable).getCombo();

		// alpha 49: the game series ("Commander Keen") with the names there are, and the part in it (0: none)
		org.eclipse.swt.widgets.Combo series = series_ = Chain.on(composite).lbl(l -> l.key("dialog.profile.series")).cmb(c -> c.horSpan(2).editable().items(seriesNames())).profile(Profile::getSeriesName,
			Profile::setSeriesName).build(metaControls_).init(configurable).getCombo();
		series.setToolTipText(text_.get("dialog.profile.series.tooltip"));
		seriesPart_ = Chain.on(composite).lbl(l -> l.key("dialog.profile.seriespart")).spn(s -> s.min(0).max(999)).profile(Profile::getSeriesPartString, Profile::setSeriesPartString).build(metaControls_).init(
			configurable).getSpinner();
		new org.eclipse.swt.widgets.Label(composite, SWT.NONE); // the part is narrow: the third cell of its half stays empty

		// alpha 55: the version of the game ("1.2", "CD", "patched 1.07") and its languages ("De" or "De,En,Fr"), both free text
		Chain.on(composite).lbl(l -> l.key("dialog.profile.gameversion")).txt(t -> t.horSpan(2).tooltip("dialog.profile.gameversion.tooltip")).profile(Profile::getGameVersionText,
			Profile::setGameVersionText).build(metaControls_).init(configurable);
		Chain.on(composite).lbl(l -> l.key("dialog.profile.languages")).txt(t -> t.tooltip("dialog.profile.languages.tooltip")).profile(Profile::getLanguagesText, Profile::setLanguagesText).build(
			metaControls_).init(configurable);
		// codes of ISO 639-1 only, none twice, in one order for all profiles: typed (put into that form on leaving the field,
		// what is no code is taken out and told) or ticked in a list
		org.eclipse.swt.widgets.Control[] soFar = composite.getChildren();
		final Text languages = (Text)soFar[soFar.length - 1];
		languages.addListener(SWT.FocusOut, e -> {
			String typed = languages.getText();
			if (typed.isBlank() || typed.equals(Profile.normalizeLanguages(typed)))
				return;
			java.util.List<String> not = Profile.invalidLanguages(typed);
			languages.setText(Profile.normalizeLanguages(typed));
			if (!not.isEmpty())
				languages.getDisplay().asyncExec(() -> {
					if (!languages.isDisposed())
						Mess_.on(shell_).key("dialog.profile.languages.invalid", new Object[] {String.join(", ", not)}).display();
				});
		});
		org.eclipse.swt.widgets.Button chooseLanguages = new org.eclipse.swt.widgets.Button(composite, SWT.PUSH);
		chooseLanguages.setText(text_.get("dialog.profile.languages") + "...");
		chooseLanguages.setLayoutData(new GridData(SWT.BEGINNING, SWT.CENTER, false, false)); // right next to the field
		chooseLanguages.setToolTipText(text_.get("dialog.profile.languages.choose"));
		chooseLanguages.addListener(SWT.Selection, e -> {
			String chosen = new org.dbgl.gui.dialog.LanguagesDialog(shell_, languages.getText()).open();
			if (chosen != null)
				languages.setText(chosen);
		});

		// alpha 48: as wide as the page allows, not as wide as the longest name in the list (the page had to be scrolled sideways)
		for (org.eclipse.swt.widgets.Combo combo: new org.eclipse.swt.widgets.Combo[] {developer_, publisher_, genre_, year_, series})
			if (combo.getLayoutData() instanceof GridData data) {
				data.widthHint = 100;
				data.horizontalAlignment = SWT.FILL;
				data.grabExcessHorizontalSpace = true;
			}
		link_ = new Text[Profile.NR_OF_LINK_DESTINATIONS];
		linkBrowseButton_ = new Button[Profile.NR_OF_LINK_TITLES];
		linkTitle_ = new Text[Profile.NR_OF_LINK_TITLES];

		for (int i = 0; i < Profile.NR_OF_LINK_TITLES; i++) {
			int j = i + 1;
			Chain chnLink = Chain.on(composite).lbl(l -> l.key("dialog.profile.link", new Object[] {j})).txt(t -> t).profile(i, Profile::getLinkDestination, Profile::setLinkDestination).but(
				b -> b.browse(false, Button_.BrowseType.FILE, Button_.CanonicalType.DOC, false)).build(metaControls_).init(configurable);
			link_[i] = chnLink.getText();
			linkBrowseButton_[i] = chnLink.getButton();
			linkTitle_[i] = Chain.on(composite).lbl(l -> l.key("dialog.profile.linktitle")).txt(t -> t).profile(i, Profile::getLinkTitle, Profile::setLinkTitle).build(
				metaControls_).init(configurable).getText();
			GridData titleData = new GridData(SWT.FILL, SWT.CENTER, true, false); // alpha 48: up to "Remove"
			titleData.widthHint = 100;
			linkTitle_[i].setLayoutData(titleData);
			linkTitle_[i].setData(org.dbgl.gui.controls.GridCompactor.KEEP_WIDTH, Boolean.TRUE);
			// empty link and title at once, e.g. to make room for more manuals and extras (8 links per profile)
			final int index = i;
			org.eclipse.swt.widgets.Button remove = new org.eclipse.swt.widgets.Button(composite, SWT.PUSH);
			remove.setText(text_.get("dialog.profile.link.remove"));
			remove.setToolTipText(text_.get("dialog.profile.link.remove.tooltip"));
			remove.setLayoutData(new org.eclipse.swt.layout.GridData(SWT.FILL, SWT.CENTER, false, false));
			remove.addListener(SWT.Selection, e -> {
				link_[index].setText("");
				linkTitle_[index].setText("");
			});
		}
		
		Chain.on(composite).lbl(l -> l.key("dialog.profile.status")).cmb(c -> c.horSpan(2).autoSelect(statusList_)).profile(Profile::getStatus, Profile::setStatus).build(metaControls_).init(configurable);
		// alpha 48: "Favorite" only, the long text made its column and so the page wider than the window (as tooltip)
		Chain favorite = Chain.on(composite).lbl(l -> l.key("dialog.profile.favorite.short")).but(b -> b.layoutData(new GridData(SWT.FILL, SWT.CENTER, true, false))).lbl(l -> l).profile(Profile::getFavorite,
			Profile::setFavorite).build(metaControls_).init(configurable);
		favorite.getLabel().setToolTipText(text_.get("dialog.profile.favorite"));

		// alpha 54: a hint shown when the game starts (e.g. how to change the CD), proposed for a game with several images on a drive
		startHint_ = Chain.on(composite).lbl(l -> l.key("dialog.profile.starthint")).txt(t -> t.horSpan(4)).profile(Profile::getStartHintText, Profile::setStartHintText).build(metaControls_)
				.init(configurable).getText();
		startHint_.setToolTipText(text_.get("dialog.profile.starthint.tooltip"));
		org.eclipse.swt.widgets.Button propose = new org.eclipse.swt.widgets.Button(composite, SWT.PUSH);
		propose.setText(text_.get("dialog.profile.starthint.propose"));
		propose.setToolTipText(text_.get("dialog.profile.starthint.propose.tooltip"));
		propose.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, false, false));
		propose.addListener(SWT.Selection, e -> startHint_.setText(text_.get(cdChangeKey(configurable))));
		if (severalImagesOnADrive(configurable))
			startHint_.setMessage(text_.get(cdChangeKey(configurable)));
		
		// alpha 56: "Notes" at the top of its row (as in the editor of ScummVM games), below it the front cover of the game if it
		// has one, its bottom on the bottom of the notes (setting "showcoverininfo")
		Composite notesCell = new Composite(composite, SWT.NONE);
		org.eclipse.swt.layout.GridLayout notesCellLayout = new org.eclipse.swt.layout.GridLayout(1, false);
		notesCellLayout.marginWidth = 0;
		notesCellLayout.marginHeight = 0;
		notesCell.setLayout(notesCellLayout);
		notesCell.setLayoutData(new GridData(SWT.FILL, SWT.FILL, false, true));
		org.eclipse.swt.widgets.Label notesLabel = new org.eclipse.swt.widgets.Label(notesCell, SWT.NONE);
		notesLabel.setText(text_.get("dialog.profile.notes"));
		notesLabel.setLayoutData(new GridData(SWT.BEGINNING, SWT.BEGINNING, false, false));
		java.io.File cover = (configurable instanceof Profile coverOf) && (coverOf.getId() >= 0) && settings_.getBooleanValue("gui", "showcoverininfo")
			? org.dbgl.util.FrontCover.of(coverOf.getCanonicalCaptures()): null;
		org.eclipse.swt.graphics.Image coverImage = null;
		if (cover != null)
			try {
				// at most 400 pixels high (smoothly made smaller): a large scan is not kept whole while the editor is open
				org.eclipse.swt.graphics.Image full = new org.eclipse.swt.graphics.Image(display_, cover.getPath());
				org.eclipse.swt.graphics.Rectangle fb = full.getBounds();
				if (fb.height > 400) {
					coverImage = new org.eclipse.swt.graphics.Image(display_, Math.max(1, fb.width * 400 / fb.height), 400);
					org.eclipse.swt.graphics.GC gc = new org.eclipse.swt.graphics.GC(coverImage);
					gc.setAntialias(SWT.ON);
					gc.setInterpolation(SWT.HIGH);
					gc.drawImage(full, 0, 0, fb.width, fb.height, 0, 0, coverImage.getBounds().width, 400);
					gc.dispose();
					full.dispose();
				} else
					coverImage = full;
			} catch (org.eclipse.swt.SWTException | IllegalArgumentException e) {
				coverImage = null; // a picture SWT cannot read: no cover
			}
		if (coverImage != null) {
			final org.eclipse.swt.graphics.Image img = coverImage;
			org.eclipse.swt.widgets.Canvas coverCanvas = new org.eclipse.swt.widgets.Canvas(notesCell, SWT.DOUBLE_BUFFERED);
			GridData coverData = new GridData(SWT.FILL, SWT.FILL, true, true);
			coverData.widthHint = 1; // as wide as the column of the labels, which it does not widen
			coverData.heightHint = 1;
			coverCanvas.setLayoutData(coverData);
			coverCanvas.setToolTipText(cover.getName());
			coverCanvas.addPaintListener(e -> {
				org.eclipse.swt.graphics.Rectangle area = coverCanvas.getClientArea(), size = img.getBounds();
				if ((area.width <= 0) || (area.height <= 0))
					return;
				double f = Math.min(1.0, Math.min((double)area.width / size.width, (double)area.height / size.height));
				int w = Math.max(1, (int)(size.width * f)), h = Math.max(1, (int)(size.height * f));
				e.gc.setAntialias(SWT.ON);
				e.gc.setInterpolation(SWT.HIGH);
				e.gc.drawImage(img, 0, 0, size.width, size.height, 0, area.height - h, w, h);
			});
			coverCanvas.addDisposeListener(e -> img.dispose());
		}
		notes_ = Chain.on(composite).txt(t -> t.horSpan(5).multi().wrap()).profile(Profile::getNotes, Profile::setNotes).build(metaControls_).init(configurable).getText();
		notes_.setFont(stringToFont(display_, settings_.getValues("gui", "notesfont"), notes_.getFont()));
		notes_.addDisposeListener(e -> notes_.getFont().dispose());
		// below the notes: play time, sessions and the last one (of a profile that exists already)
		// alpha 49: before it the disk space of the game folder; each can be turned off in the settings
		String infoLines = "";
		if ((configurable instanceof Profile prof) && (prof.getId() >= 0)) {
			if (settings_.getBooleanValue("gui", "showdiskspaceininfo"))
				infoLines = org.dbgl.util.DiskUsage.line(prof, text_);
			if ((prof.getProfileStats() != null) && settings_.getBooleanValue("gui", "showplaytimeininfo")) {
				String play = org.dbgl.util.ProfileReports.playInfo(prof, text_);
				infoLines = infoLines.isEmpty() || play.isBlank() ? infoLines + play: infoLines + "\n" + play;
			}
		}
		if (!infoLines.isBlank()) {
			new org.eclipse.swt.widgets.Label(composite, SWT.NONE);
			org.eclipse.swt.widgets.Label playInfo = new org.eclipse.swt.widgets.Label(composite, SWT.WRAP);
			GridData playInfoData = new GridData(SWT.FILL, SWT.CENTER, true, false, 5, 1);
			playInfoData.widthHint = 200; // wraps if needed, does not make the page wider
			playInfo.setLayoutData(playInfoData);
			playInfo.setText(infoLines);
		}
		
		limitTextFields(composite);
		if (focusOnTitle) {
			title_.selectAll();
			title_.setFocus();
		}

		return composite;
	}

	/** at most as long as the database keeps (256, links 2048), so that saving does not fail with a long text (e.g. pasted) */
	protected void limitTextFields(Composite composite) {
		java.util.Set<Text> links = link_ == null ? java.util.Set.of(): new java.util.HashSet<>(java.util.Arrays.asList(link_));
		for (org.eclipse.swt.widgets.Control c: composite.getChildren()) {
			if ((c instanceof Text t) && ((t.getStyle() & SWT.MULTI) == 0))
				t.setTextLimit(links.contains(t) ? 2048: 256);
			else if (c instanceof org.eclipse.swt.widgets.Combo combo)
				combo.setTextLimit(256);
			else if (c instanceof Composite inner)
				limitTextFields(inner);
		}
	}
	
	protected Composite createCustomInfoPage(TemplateProfileBase configurable, Composite parent) {
		Composite composite = createPage("dialog.template.tab.info", "dialog.profile.tab.custominfo", parent, 2);
		
		for (int i = 0; i < Profile.NR_OF_CUSTOM_STRING_DROPDOWNS; i++) {
			int j = i + 1;
			Chain.on(composite).lbl(l -> l.txt(settings_.getValue("gui", "custom" + j))).cmb(c -> c.autoSelect(customList_.get(j - 1))).profile(i, Profile::getCustomString,
				Profile::setCustomString).build(metaControls_).init(configurable);
		}

		for (int i = 0; i < Profile.NR_OF_CUSTOM_STRING_FIELDS_1; i++) {
			int j = i + 1;
			Chain.on(composite).lbl(l -> l.txt(settings_.getValue("gui", "custom" + (j + Profile.NR_OF_CUSTOM_STRING_DROPDOWNS)))).txt(t -> t).profile(
				i + Profile.NR_OF_CUSTOM_STRING_DROPDOWNS, Profile::getCustomString, Profile::setCustomString).build(metaControls_).init(configurable);
		}
		for (int i = 0; i < Profile.NR_OF_CUSTOM_STRING_FIELDS_2; i++) {
			int j = i + 1;
			Chain.on(composite).lbl(
				l -> l.txt(settings_.getValue("gui", "custom" + (j + Profile.NR_OF_CUSTOM_STRING_DROPDOWNS + Profile.NR_OF_CUSTOM_INTS + Profile.NR_OF_CUSTOM_STRING_FIELDS_1)))).txt(
					t -> t).profile(i + Profile.NR_OF_CUSTOM_STRING_DROPDOWNS + Profile.NR_OF_CUSTOM_STRING_FIELDS_1, Profile::getCustomString, Profile::setCustomString).build(
						metaControls_).init(configurable);
		}
		
		// alpha 48: all fields twice as long as before, and all equally long (right edges in a line: a text field gets less as it
		// has more border than a drop-down)
		int comboWidth = -1;
		for (org.eclipse.swt.widgets.Control c: composite.getChildren())
			if (c instanceof org.eclipse.swt.widgets.Combo combo) {
				comboWidth = combo.computeSize(400, SWT.DEFAULT).x;
				break;
			}
		for (org.eclipse.swt.widgets.Control c: composite.getChildren())
			if ((c instanceof org.eclipse.swt.widgets.Combo) || (c instanceof Text)) {
				GridData d = new GridData(SWT.BEGINNING, SWT.CENTER, false, false);
				d.widthHint = 400;
				if ((c instanceof Text t) && comboWidth > 0)
					d.widthHint = Math.max(100, 400 - (t.computeSize(400, SWT.DEFAULT).x - comboWidth));
				c.setLayoutData(d);
				c.setData(org.dbgl.gui.controls.GridCompactor.KEEP_WIDTH, Boolean.TRUE);
			}

		custom9_ = Chain.on(composite).lbl(l -> l.txt(settings_.getValue("gui", "custom9"))).scl(s -> s).profile(0, Profile::getCustomInt, Profile::setCustomInt).build(
				metaControls_).init(configurable).getScale();
		Chain.on(composite).lbl(l -> l.txt(settings_.getValue("gui", "custom10"))).spn(s -> s).profile(1, Profile::getCustomInt,
				Profile::setCustomInt).build(metaControls_).init(configurable);
		
		limitTextFields(composite);
		return composite;
	}

	protected Composite createDosboxPage(TemplateProfileBase configurable, Composite parent, String capturesText, String configFileText) {
		Composite composite = super.createDosboxPage(configurable, parent, capturesText, configFileText);
		Group associationGroup = (Group) composite.getChildren()[2];

		templateCombo_ = Chain.on(associationGroup).lbl(l -> l.key("dialog.profile.template")).cmb(
			c -> c.wide().items(templatesList_.stream().map(Template::getTitle).toArray(String[]::new)).select(templateIndex_).visibleItemCount(20)).combo();
		// alpha 48: as long as the drop-down of the DOSBox version above it
		if (dbversionCombo_ != null && dbversionCombo_.getLayoutData() instanceof GridData v) {
			GridData t = new GridData(v.horizontalAlignment, SWT.CENTER, v.grabExcessHorizontalSpace, false);
			t.widthHint = v.widthHint;
			templateCombo_.setLayoutData(t);
		}

		Button_.on(associationGroup).text().key("dialog.profile.loadsettings").tooltip("dialog.profile.loadsettings.tooltip").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				if (templateCombo_.getSelectionIndex() != -1) {
					if (setButton_.isEnabled()) {
						Mess_.on(shell_).key("dialog.template.required.dosboxassociation").bind(setButton_, getTreeItemByControl(setButton_)).valid();
						return;
					}
					doPerformDosboxConfAction(DosboxConfAction.LOAD_TEMPLATE, dbversionsList_.get(dbversionCombo_.getSelectionIndex()));
				}
			}
		}).ctrl();
		new org.eclipse.swt.widgets.Label(associationGroup, SWT.NONE); // "Reset" stays below "To default"

		Button_.on(associationGroup).text().key("dialog.profile.reloadsettings").tooltip("dialog.profile.reloadsettings.tooltip").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				if (templateCombo_.getSelectionIndex() != -1) {
					if (setButton_.isEnabled()) {
						Mess_.on(shell_).key("dialog.template.required.dosboxassociation").bind(setButton_, getTreeItemByControl(setButton_)).valid();
						return;
					}
					doPerformDosboxConfAction(DosboxConfAction.RELOAD_TEMPLATE, dbversionsList_.get(dbversionCombo_.getSelectionIndex()));
				}
			}
		}).ctrl().setEnabled(dbversionIndex_ != -1);

		return composite;
	}

	@Override
	protected void createMemoryPageAdditions(TemplateProfileBase configurable, Composite composite) {
		loadfix_ = Chain.on(composite).lbl(l -> l.key("dialog.profile.loadfix")).but(b -> b.tooltip("dialog.profile.loadfix.tooltip")).autoexec(Autoexec::getLoadfix, Autoexec::setLoadfix).build(metaControls_).init(configurable).getButton();
		loadfixValue_ = Chain.on(composite).cmb(c -> c.tooltip("dialog.profile.loadfixvalue.tooltip").editable().items("profile", "loadfix_value")).lbl(l -> l.key("dialog.profile.kb")).autoexec(Autoexec::getLoadfixValueAsString,
			Autoexec::setLoadfixValue).build(metaControls_).init(configurable).getCombo();
		loadfix_.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				loadfixValue_.setEnabled(loadfix_.getSelection());
			}
		});
		loadfixValue_.setEnabled(loadfix_.getSelection());

		Chain.on(composite).lbl(l -> l.key("dialog.profile.loadhigh")).but(b -> b.tooltip("dialog.profile.loadhigh.tooltip").horSpan(3)).autoexec(Autoexec::getLoadhigh, Autoexec::setLoadhigh).build(metaControls_).init(configurable);
	}

	@Override
	protected Composite createMountingPage(TemplateProfileBase configurable, Composite parent, boolean multiEdit) {
		Composite composite = super.createMountingPage(configurable, parent, multiEdit);
		Group executeGroup = (Group) composite.getChildren()[composite.getChildren().length - 1];
		
		Composite dosComposite = Composite_.on(executeGroup).horSpan(2).grabHorSpace().innerLayout(7).build();
		main_ = Chain.on(dosComposite).lbl(l -> l.key("dialog.profile.mainexe")).txt(t -> t.horSpan(4)).autoexec(Autoexec::getMain, Autoexec::setMain).but(
			b -> b.browse(false, Button_.BrowseType.FILE, Button_.CanonicalType.EXE, false)).but(b -> b.grab(mountingpointsList_, false)).build(metaControls_).init(configurable).getText();
		Chain.on(dosComposite).lbl(l -> l).lbl(l -> l.key("dialog.profile.mainparameters")).txt(t -> t.horSpan(5)).autoexec(Autoexec::getParameters,
			Autoexec::setParameters).build(metaControls_).init(configurable);
		Chain setupChain = Chain.on(dosComposite).lbl(l -> l.key("dialog.profile.setupexe")).txt(t -> t.horSpan(4)).but(
			b -> b.browse(false, Button_.BrowseType.FILE, Button_.CanonicalType.EXE, false)).profile(Profile::getSetupString, Profile::setSetupFileLocation).but(
				b -> b.grab(mountingpointsList_, false)).build(metaControls_).init(configurable);
		setup_ = setupChain.getText();
		Chain.on(dosComposite).lbl(l -> l).lbl(l -> l.key("dialog.profile.setupparameters")).txt(t -> t.horSpan(5)).profile(Profile::getSetupParams,
			Profile::setSetupParams).build(metaControls_).init(configurable);
		Text alt1 = Chain.on(dosComposite).lbl(l -> l.key("dialog.profile.altexe", new Object[] {1})).txt(t -> t.horSpan(2)).profile(0, Profile::getAltExeString, Profile::setAltExeFileLocation).build(
			metaControls_).init(configurable).getText();
		Chain alt1Chain = Chain.on(dosComposite).lbl(l -> l).txt(t -> t).but(b -> b.browse(false, Button_.BrowseType.FILE, Button_.CanonicalType.EXE, false)).profile(0, Profile::getAltExeParam,
			Profile::setAltExeParam).but(b -> b.grab(mountingpointsList_, false)).build(metaControls_).init(configurable);
		Text alt2 = Chain.on(dosComposite).lbl(l -> l.key("dialog.profile.altexe", new Object[] {2})).txt(t -> t.horSpan(2)).profile(1, Profile::getAltExeString, Profile::setAltExeFileLocation).build(
			metaControls_).init(configurable).getText();
		Chain alt2Chain = Chain.on(dosComposite).lbl(l -> l).txt(t -> t).but(b -> b.browse(false, Button_.BrowseType.FILE, Button_.CanonicalType.EXE, false)).profile(1, Profile::getAltExeParam,
			Profile::setAltExeParam).but(b -> b.grab(mountingpointsList_, false)).build(metaControls_).init(configurable);

		Composite booterComposite = Composite_.on(executeGroup).horSpan(2).grabHorSpace().innerLayout(4).build();
		Chain img1Chain = Chain.on(booterComposite).lbl(l -> l.key("dialog.profile.booterimage1")).txt(t -> t).autoexec(0, Autoexec::getImg, Autoexec::setImg).but(
			b -> b.browse(false, Button_.BrowseType.FILE, Button_.CanonicalType.BOOTER, false)).but(b -> b.grab(mountingpointsList_, true)).build(metaControls_).init(configurable);
		img_ = new Text[Autoexec.BOOTER_IMAGES];
		img_[0] = img1Chain.getText();
		img1Chain.getButton().setData(Button_.DATA_ALT_CONTROL, main_);
		
		for (int i = 1; i < Autoexec.BOOTER_IMAGES; i++) {
			final int nr = i + 1;
			Chain imgChain = Chain.on(booterComposite).lbl(l -> l.key("dialog.profile.booterimage" + nr)).txt(t -> t).autoexec(i, Autoexec::getImg, Autoexec::setImg).but(
				b -> b.browse(false, Button_.BrowseType.FILE, Button_.CanonicalType.BOOTER, false)).but(b -> b.grab(mountingpointsList_, true)).build(metaControls_).init(configurable);
			img_[i] = imgChain.getText();
			imgChain.getButton().setData(Button_.DATA_ALT_CONTROL, img_[0]);
		}
		
		Chain.on(booterComposite).lbl(l -> l.key("dialog.profile.booterdriveletter")).cmb(c -> c.horSpan(3).items(new String[] {"", "A", "C", "D"}).visibleItemCount(4)).autoexec(
			Autoexec::getImgDriveletter, Autoexec::setImgDriveletter).build(metaControls_).init(configurable);
		new org.eclipse.swt.widgets.Label(booterComposite, SWT.NONE);
		Button win9xSettings = Button_.on(booterComposite).text().key("dialog.profile.win9xsettings").tooltip("dialog.profile.win9xsettings.tooltip").listen(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				applyWindows9xSettings();
			}
		}).ctrl();
		win9xSettings.setLayoutData(new GridData(SWT.BEGINNING, SWT.CENTER, false, false, 3, 1));
		// alpha 55: with DOSBox Staging the dynamic core (Presets.forVersion)
		win9xSettings.setToolTipText(text_.get("dialog.profile.win9xsettings.tooltip") + "\n" + text_.get("dialog.profile.win9xsettings.tooltip.staging"));

		for (int i = 0; i < Profile.NR_OF_LINK_DESTINATIONS; i++) {
			linkBrowseButton_[i].setData(Button_.DATA_ALT_CONTROL, main_);
		}

		setupChain.getButton().setData(Button_.DATA_ALT_CONTROL, main_);
		alt1Chain.getButtons().get(0).setData(Button_.DATA_CONTROL, new TextControl_(alt1));
		alt1Chain.getButtons().get(1).setData(Button_.DATA_CONTROL, new TextControl_(alt1));
		alt1Chain.getButton().setData(Button_.DATA_ALT_CONTROL, main_);
		alt2Chain.getButtons().get(0).setData(Button_.DATA_CONTROL, new TextControl_(alt2));
		alt2Chain.getButtons().get(1).setData(Button_.DATA_CONTROL, new TextControl_(alt2));
		alt2Chain.getButton().setData(Button_.DATA_ALT_CONTROL, main_);

		dosRadio_.addSelectionListener(new SelectionAdapter() {
			public void widgetSelected(SelectionEvent e) {
				showAndHide(executeGroup, dosComposite, booterComposite, true);
			}
		});
		booterRadio_.addSelectionListener(new SelectionAdapter() {
			public void widgetSelected(SelectionEvent arg0) {
				showAndHide(executeGroup, dosComposite, booterComposite, false);
			}
		});
		
		showAndHide(executeGroup, dosComposite, booterComposite, configurable.getCombinedConfiguration().getAutoexec().isDos());
		
		if (multiEdit) {
			dosRadio_.setEnabled(false);
			booterRadio_.setEnabled(false);
			Stream.of(booterComposite.getChildren()).forEach(x -> x.setEnabled(false));
			Stream.of(dosComposite.getChildren()).forEach(x -> x.setEnabled(false));
		}
		
		createMountingPageAdditions(configurable, composite);
		
		return composite;
	}
	
	private void showAndHide(Group executeGroup, Composite dosComposite, Composite booterComposite, boolean dos) {
		dosComposite.setVisible(dos);
		((GridData)dosComposite.getLayoutData()).exclude = !dos;
		booterComposite.setVisible(!dos);
		((GridData)booterComposite.getLayoutData()).exclude = dos;
		executeGroup.layout(true, true);
	};
}
