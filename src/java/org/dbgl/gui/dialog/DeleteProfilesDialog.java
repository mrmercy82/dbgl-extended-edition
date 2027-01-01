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
package org.dbgl.gui.dialog;

import java.sql.SQLException;
import java.util.List;

import org.dbgl.gui.abstractdialog.SizeControlledButtonDialog;
import org.dbgl.gui.controls.Chain;
import org.dbgl.gui.controls.Mess_;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.repository.ProfileRepository;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Shell;


public class DeleteProfilesDialog extends SizeControlledButtonDialog<List<Profile>> {

	private final List<Profile> profilesToBeDeleted_;

	public DeleteProfilesDialog(Shell parent, List<Profile> profs) {
		super(parent, "profiledeletedialog");
		profilesToBeDeleted_ = profs;
	}

	@Override
	protected String getDialogTitle() {
		return text_.get("dialog.deleteprofiles.title", new Object[] {profilesToBeDeleted_.size()});
	}

	@Override
	protected void onShellCreated() {
		// EE alpha 58: the choices in the window itself; its single tab ("Options") said nothing
		Composite composite = contents_;
		composite.setLayout(new org.eclipse.swt.layout.GridLayout(2, false));

		Chain.on(composite).lbl(l -> l.key("dialog.deleteprofiles.confirm.removedatabaseentry")).but(b -> b.enable(false).select(true)).build();
		Button deleteConfs = Chain.on(composite).lbl(l -> l.key("dialog.deleteprofiles.confirm.removeprofileconf")).but(b -> b.select(true)).button();
		Button deleteMapperfiles = Chain.on(composite).lbl(l -> l.key("dialog.deleteprofiles.confirm.removemapperfile")).but(b -> b.select(true)).button();
		Button deleteCaptures = Chain.on(composite).lbl(l -> l.key("dialog.deleteprofiles.confirm.removeprofilecaptures")).but(b -> b.select(true)).button();
		// alpha 52: the backups of the saved games a choice of their own, not ticked: they stay (in savegames\deleted)
		Button deleteSavegames = Chain.on(composite).lbl(l -> l.key("dialog.deleteprofiles.confirm.removesavegames")).but(b -> b.select(false)).button();
		deleteSavegames.setToolTipText(text_.get("dialog.deleteprofiles.confirm.removesavegames.tooltip"));
		org.eclipse.swt.widgets.Control[] siblings = composite.getChildren(); // its label: the one before it
		int at = java.util.Arrays.asList(siblings).indexOf(deleteSavegames);
		if (at > 0)
			siblings[at - 1].setToolTipText(deleteSavegames.getToolTipText());
		org.eclipse.swt.widgets.Label keptHint = new org.eclipse.swt.widgets.Label(composite, org.eclipse.swt.SWT.WRAP);
		keptHint.setText(text_.get("dialog.deleteprofiles.savegames.kept"));
		org.eclipse.swt.layout.GridData hintData = new org.eclipse.swt.layout.GridData(org.eclipse.swt.SWT.FILL, org.eclipse.swt.SWT.BEGINNING, true, false, 2, 1);
		hintData.widthHint = 520;
		keptHint.setLayoutData(hintData);
		deleteSavegames.addListener(org.eclipse.swt.SWT.Selection, e -> {
			keptHint.setVisible(!deleteSavegames.getSelection());
			hintData.exclude = deleteSavegames.getSelection();
			composite.layout(true, true);
		});

		// alpha 55: the save states of DOSBox-X a choice of their own, not ticked, only there if a profile has some. Alpha 56:
		// they are in savestates\<number> now (or still in the folder of the screenshots): not ticked they are kept in
		// savestates\deleted, whatever happens to the screenshots
		java.util.Map<Profile, Long> withStates = new java.util.LinkedHashMap<>();
		// alpha 56: a folder of screenshots another profile has too (e.g. from an import): its save states are left alone
		java.util.Map<String, Integer> users = new java.util.HashMap<>();
		try {
			for (Profile p: new org.dbgl.model.repository.ProfileRepository().list("", "", new org.dbgl.model.repository.DosboxVersionRepository().listAll()))
				users.merge(org.dbgl.util.Savestates.oldDir(p).getAbsolutePath(), 1, Integer::sum);
		} catch (SQLException e) {
			// not known: as before
		}
		for (Profile prof: profilesToBeDeleted_)
			if (!org.dbgl.service.FileLocationService.getInstance().isCapturesDir(prof.getCanonicalCaptures())
					&& (users.getOrDefault(org.dbgl.util.Savestates.oldDir(prof).getAbsolutePath(), 1) <= 1)) {
				List<java.io.File> states = org.dbgl.util.Savestates.files(prof);
				if (!states.isEmpty())
					withStates.put(prof, states.stream().mapToLong(java.io.File::length).sum());
			}
		Button deleteSavestates = withStates.isEmpty() ? null: Chain.on(composite).lbl(l -> l.key("dialog.deleteprofiles.confirm.removesavestates")).but(b -> b.select(false)).button();
		if (deleteSavestates != null) {
			long size = withStates.values().stream().mapToLong(Long::longValue).sum();
			deleteSavestates.setToolTipText(text_.get("dialog.deleteprofiles.confirm.removesavestates.tooltip", new Object[] {org.dbgl.util.DiskUsage.format(size, java.util.Locale.getDefault())}));
			org.eclipse.swt.widgets.Control[] all = composite.getChildren();
			int pos = java.util.Arrays.asList(all).indexOf(deleteSavestates);
			if (pos > 0)
				all[pos - 1].setToolTipText(deleteSavestates.getToolTipText());
			org.eclipse.swt.widgets.Label statesHint = new org.eclipse.swt.widgets.Label(composite, org.eclipse.swt.SWT.WRAP);
			statesHint.setText(text_.get("dialog.deleteprofiles.savestates.kept"));
			org.eclipse.swt.layout.GridData statesData = new org.eclipse.swt.layout.GridData(org.eclipse.swt.SWT.FILL, org.eclipse.swt.SWT.BEGINNING, true, false, 2, 1);
			statesData.widthHint = 520;
			statesHint.setLayoutData(statesData);
			deleteSavestates.addListener(org.eclipse.swt.SWT.Selection, e -> {
				statesHint.setVisible(!deleteSavestates.getSelection());
				statesData.exclude = deleteSavestates.getSelection();
				composite.layout(true, true);
			});
		}

		// alpha 55: the folders for changes of a shared Windows 3.x (WIN3OVL in the DOSroot), a choice of its own, not ticked;
		// only there if a profile has one
		// alpha 58: what a profile that stays uses as well (a copy of the profile: "duplicate" gives it the same folder and
		// the same hard disk file) is not offered for deleting - it would be gone for that profile too
		java.util.Map<java.io.File, String> shared = sharedWithOthers();
		List<String> kept = new java.util.ArrayList<>();
		java.util.Map<Profile, List<java.io.File>> overlays = new java.util.LinkedHashMap<>();
		for (Profile prof: profilesToBeDeleted_) {
			List<java.io.File> own = new java.util.ArrayList<>(org.dbgl.util.Win3Shared.ownOverlays(prof, org.dbgl.util.Win3Shared.overlaysDir()));
			own.removeIf(dir -> keep(shared, dir, kept));
			if (!own.isEmpty())
				overlays.put(prof, own);
		}
		Button deleteOverlays = overlays.isEmpty() ? null: Chain.on(composite).lbl(l -> l.key("dialog.deleteprofiles.confirm.removewin3overlay")).but(b -> b.select(false)).button();
		if (deleteOverlays != null) {
			String paths = overlays.values().stream().flatMap(List::stream).limit(8).map(java.io.File::getPath).collect(java.util.stream.Collectors.joining("\n"));
			deleteOverlays.setToolTipText(text_.get("dialog.deleteprofiles.confirm.removewin3overlay.tooltip", new Object[] {paths}));
			org.eclipse.swt.widgets.Control[] all = composite.getChildren();
			int pos = java.util.Arrays.asList(all).indexOf(deleteOverlays);
			if (pos > 0)
				all[pos - 1].setToolTipText(deleteOverlays.getToolTipText());
		}

		// alpha 58: the hard disk file of a game on a Windows 95/98 (dosroot/WIN9X/<Windows>/<game>.vhd), a choice of its own,
		// not ticked; only there if a profile has one. The Windows itself (base.vhd) is never deleted from here
		java.util.Map<Profile, java.io.File> win9xGames = new java.util.LinkedHashMap<>();
		for (Profile prof: profilesToBeDeleted_) {
			java.io.File own = org.dbgl.util.Win9xSetup.gameOf(prof);
			if ((own != null) && !keep(shared, own, kept))
				win9xGames.put(prof, own);
		}
		Button deleteWin9xGames = win9xGames.isEmpty() ? null: Chain.on(composite).lbl(l -> l.key("dialog.deleteprofiles.confirm.removewin9xgame")).but(b -> b.select(false)).button();
		if (deleteWin9xGames != null) {
			String paths = win9xGames.values().stream().limit(8).map(java.io.File::getPath).collect(java.util.stream.Collectors.joining("\n"));
			deleteWin9xGames.setToolTipText(text_.get("dialog.deleteprofiles.confirm.removewin9xgame.tooltip", new Object[] {paths}));
			org.eclipse.swt.widgets.Control[] all = composite.getChildren();
			int pos = java.util.Arrays.asList(all).indexOf(deleteWin9xGames);
			if (pos > 0)
				all[pos - 1].setToolTipText(deleteWin9xGames.getToolTipText());
		}

		// and a Windows 95/98 itself (its base.vhd), where the profile of one is deleted: a choice of its own, not ticked. Asked
		// about once more when games are still built on it (other than those deleted here with their files)
		java.util.Map<Profile, java.io.File> win9xBases = new java.util.LinkedHashMap<>();
		for (Profile prof: profilesToBeDeleted_) {
			java.io.File base = org.dbgl.util.Win9xSetup.baseOf(prof);
			if ((base != null) && !keep(shared, base, kept))
				win9xBases.put(prof, base);
		}
		Button deleteWin9xBases = win9xBases.isEmpty() ? null: Chain.on(composite).lbl(l -> l.key("dialog.deleteprofiles.confirm.removewin9xbase")).but(b -> b.select(false)).button();
		if (deleteWin9xBases != null) {
			String paths = win9xBases.values().stream().limit(8).map(java.io.File::getPath).collect(java.util.stream.Collectors.joining("\n"));
			deleteWin9xBases.setToolTipText(text_.get("dialog.deleteprofiles.confirm.removewin9xbase.tooltip", new Object[] {paths}));
			org.eclipse.swt.widgets.Control[] all = composite.getChildren();
			int pos = java.util.Arrays.asList(all).indexOf(deleteWin9xBases);
			if (pos > 0)
				all[pos - 1].setToolTipText(deleteWin9xBases.getToolTipText());
		}

		// alpha 58: after each choice that gives room back, how much (the screenshots, the backups, the save states, the
		// folders for changes and the hard disk files, each with what goes with it)
		java.util.Set<String> captureDirs = new java.util.TreeSet<>();
		for (Profile prof: profilesToBeDeleted_)
			if (!org.dbgl.service.FileLocationService.getInstance().isCapturesDir(prof.getCanonicalCaptures()))
				captureDirs.add(prof.getCanonicalCaptures().getPath());
		room(composite, deleteCaptures, captureDirs.stream().mapToLong(d -> sizeOf(new java.io.File(d))).sum());
		// alpha 58: a choice for which none of the profiles has anything is greyed out - no folder of screenshots, no mapper
		// file of its own (the backups of savegames: below)
		if (captureDirs.stream().noneMatch(d -> new java.io.File(d).isDirectory()))
			none(composite, deleteCaptures);
		if (profilesToBeDeleted_.stream().noneMatch(prof -> prof.getCustomMapperFile() != null))
			none(composite, deleteMapperfiles);
		org.dbgl.util.SavegameBackup.WithBackups backups = org.dbgl.util.SavegameBackup.withBackups(profilesToBeDeleted_);
		room(composite, deleteSavegames, backups.size());
		if (backups.count() == 0) {
			// none of the profiles has a backup of savegames: nothing to choose, and nothing that would be kept
			deleteSavegames.setEnabled(false);
			if (at > 0)
				siblings[at - 1].setEnabled(false);
			keptHint.setVisible(false);
			hintData.exclude = true;
		}
		room(composite, deleteSavestates, withStates.values().stream().mapToLong(Long::longValue).sum());
		room(composite, deleteOverlays, overlays.values().stream().flatMap(List::stream).mapToLong(DeleteProfilesDialog::sizeOf).sum());
		room(composite, deleteWin9xGames, win9xGames.values().stream().filter(g -> !g.getName().equalsIgnoreCase(org.dbgl.util.Win9xSetup.BASE))
			.mapToLong(g -> sizeOf(g) + sizeOf(org.dbgl.util.Win9xStart.floppyOf(g)) + sizeOf(org.dbgl.util.Win9xStart.notesOf(g)) + sizeOf(org.dbgl.util.Win9xExchange.of(g))
					+ sizeOf(org.dbgl.util.Win9xFiles.mirrorOf(g)))
			.sum());
		room(composite, deleteWin9xBases, win9xBases.values().stream().mapToLong(b -> sizeOf(b) + sizeOf(new java.io.File(b.getParentFile(), org.dbgl.util.Win9xSetup.CHECKSUM))
				+ sizeOf(new java.io.File(b.getParentFile(), org.dbgl.util.Win9xSetup.INFO)) + sizeOf(org.dbgl.util.Win9xStart.floppyOf(b)) + sizeOf(org.dbgl.util.Win9xExchange.of(b))).sum());

		if (!kept.isEmpty()) { // told, so that nobody looks for the choice
			org.eclipse.swt.custom.StyledText keptShared = org.dbgl.gui.controls.ListText.create(composite,
				text_.get("dialog.deleteprofiles.sharedkept", new Object[] {String.join("\n", kept.stream().distinct().limit(8).toList())}));
			org.eclipse.swt.layout.GridData keptData = new org.eclipse.swt.layout.GridData(org.eclipse.swt.SWT.FILL, org.eclipse.swt.SWT.BEGINNING, true, false, 2, 1);
			keptData.widthHint = 520;
			keptShared.setLayoutData(keptData);
		}

		createOkCancelButtons(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent event) {
				if ((deleteWin9xBases != null) && deleteWin9xBases.getSelection()) {
					boolean gamesGo = (deleteWin9xGames != null) && deleteWin9xGames.getSelection();
					java.util.List<String> left = new java.util.ArrayList<>();
					for (java.io.File base: win9xBases.values())
						left.addAll(gamesLeft(base, gamesGo ? win9xGames.values(): List.of()));
					if (!left.isEmpty() && !Mess_.on(shell_).key("dialog.deleteprofiles.win9xbase.games", new Object[] {String.join("\n", left)}).confirm())
						return;
				}
				if (deleteSavegames.getSelection() && !savegamesFirst())
					return; // alpha 52: cancelled, or the ZIP file could not be made: nothing deleted, the dialog stays open
				if (Mess_.on(shell_).key("dialog.deleteprofiles.confirm.removal", new Object[] {profilesToBeDeleted_.size()}).confirm()) {
					for (Profile prof: profilesToBeDeleted_) {
						// alpha 55: the save states first (the screenshot folder is only removed with no folder in it). Alpha 56: always
						// copied into savestates\deleted first (checked) and taken from both places; once the profile is gone the copy
						// goes too if they were to be deleted, else (the database refused) they come back
						boolean statesGo = (deleteSavestates != null) && deleteSavestates.getSelection();
						java.io.File keptStates = null;
						if (withStates.containsKey(prof)) {
							try {
								keptStates = org.dbgl.util.Savestates.keepOfDeleted(prof);
							} catch (java.io.IOException | RuntimeException e) {
								Mess_.on(shell_).key("dialog.deleteprofiles.savestates.notkept", new Object[] {prof.getTitle(), e.getMessage()}).warning();
								continue; // this profile is not deleted then, nothing changed
							}
							org.dbgl.util.Savestates.deleteAll(prof); // safe in the copy
						}
						try {
							new ProfileRepository().remove(prof, deleteConfs.getSelection(), deleteMapperfiles.getSelection(), deleteCaptures.getSelection(), deleteSavegames.getSelection());
							if (statesGo && (keptStates != null))
								org.apache.commons.io.FileUtils.deleteQuietly(keptStates); // asked for: the profile is gone now
							// alpha 55: an installation of this profile under a shared Windows 3.x that was not finished: the shared
							// Windows is put back (what the setup wrote there goes), else it stayed half installed with no profile to
							// finish it from
							for (org.dbgl.util.Win3Shared.Pending pending: org.dbgl.util.Win3Shared.pendingIn(org.dbgl.util.Win3Shared.overlaysDir()))
								if (pending.profileId() == prof.getId())
									try {
										org.dbgl.util.Win3Shared.abortInstall(pending, null);
									} catch (java.io.IOException | RuntimeException e) {
										Mess_.on(shell_).exception(e).warning();
									}
							if ((deleteOverlays != null) && deleteOverlays.getSelection())
								for (java.io.File dir: overlays.getOrDefault(prof, List.of()))
									try {
										org.apache.commons.io.FileUtils.deleteDirectory(dir);
									} catch (java.io.IOException e) {
										Mess_.on(shell_).exception(e).warning();
									}
							if ((deleteWin9xBases != null) && deleteWin9xBases.getSelection() && (win9xBases.get(prof) != null)) {
								java.io.File base = win9xBases.get(prof), folder = base.getParentFile();
								base.setWritable(true); // it is write-protected while frozen
								if (!base.delete())
									Mess_.on(shell_).exception(new java.io.IOException(base.getPath())).warning();
								else { // with it what belongs to it alone; the folder too if nothing else is in it
									new java.io.File(folder, org.dbgl.util.Win9xSetup.CHECKSUM).delete();
									new java.io.File(folder, org.dbgl.util.Win9xSetup.INFO).delete();
									org.dbgl.util.Win9xStart.floppyOf(base).delete();
									org.dbgl.util.Win9xExchange.of(base).delete();
									folder.delete();
								}
							}
							if ((deleteWin9xGames != null) && deleteWin9xGames.getSelection()) {
								java.io.File own = win9xGames.get(prof);
								if ((own != null) && !own.getName().equalsIgnoreCase(org.dbgl.util.Win9xSetup.BASE)) {
									if (!own.delete())
										Mess_.on(shell_).exception(new java.io.IOException(own.getPath())).warning();
									else { // with it its floppy disk and what DBGL noted for it
										org.dbgl.util.Win9xStart.floppyOf(own).delete();
										org.dbgl.util.Win9xStart.notesOf(own).delete();
										org.dbgl.util.Win9xExchange.of(own).delete();
										java.io.File copies = org.dbgl.util.Win9xFiles.mirrorOf(own);
										if (copies.isDirectory())
											try (java.util.stream.Stream<java.nio.file.Path> walk = java.nio.file.Files.walk(copies.toPath())) {
												walk.sorted(java.util.Comparator.reverseOrder()).forEach(f -> f.toFile().delete());
											} catch (java.io.IOException ex) {
												// stays then
											}
									}
								}
							}
						} catch (SQLException e) {
							java.io.File statesDir = org.dbgl.util.Savestates.dir(prof);
							if ((keptStates != null) && !statesDir.exists()) // the profile is still there: its save states back to it
								try {
									java.nio.file.Files.createDirectories(statesDir.getParentFile().toPath());
									java.nio.file.Files.move(keptStates.toPath(), statesDir.toPath());
								} catch (java.io.IOException | RuntimeException e2) {
									// they stay in savestates\deleted then, nothing lost
								}
							Mess_.on(shell_).exception(e).warning();
						}
					}
					result_ = profilesToBeDeleted_;
				}
				shell_.close();
			}
		});
		// alpha 58: the window opens with OK in focus - the first choice has no text of its own, so its focus
		// showed as an empty dotted frame beside the check mark
		okButton_.setFocus();

		// alpha 52: wide and high enough for its texts (550 cut off the check boxes in German, also the one for the screenshots)
		org.eclipse.swt.graphics.Point need = shell_.computeSize(org.eclipse.swt.SWT.DEFAULT, org.eclipse.swt.SWT.DEFAULT), now = shell_.getSize();
		org.eclipse.swt.graphics.Rectangle screen = shell_.getDisplay().getPrimaryMonitor().getClientArea();
		if ((need.x > now.x) || (need.y > now.y))
			shell_.setSize(Math.min(screen.width, Math.max(now.x, need.x)), Math.min(screen.height, Math.max(now.y, need.y)));
	}

	/** alpha 58: the size of a file, or of all files in a folder; 0 if it is not there or cannot be read */
	private static long sizeOf(java.io.File file) {
		if ((file == null) || !file.exists())
			return 0;
		if (file.isFile())
			return file.length();
		try (java.util.stream.Stream<java.nio.file.Path> walk = java.nio.file.Files.walk(file.toPath())) {
			return walk.map(java.nio.file.Path::toFile).filter(java.io.File::isFile).mapToLong(java.io.File::length).sum();
		} catch (java.io.IOException | RuntimeException e) {
			return 0;
		}
	}

	/** alpha 58: the room on the disk a choice gives back, behind its label ("... (1,2 GB)"); nothing where there is nothing to delete */
	/**
	 * the folders for changes of a Windows 3.x and the hard disk files of Windows 95/98 that profiles which stay use as well,
	 * each with the title of one such profile; looked up only if a profile to be deleted has something of that kind
	 */
	private java.util.Map<java.io.File, String> sharedWithOthers() {
		java.util.Map<java.io.File, String> result = new java.util.HashMap<>();
		java.io.File overlaysDir = org.dbgl.util.Win3Shared.overlaysDir();
		java.util.Set<Integer> going = new java.util.HashSet<>();
		boolean any = false;
		for (Profile prof: profilesToBeDeleted_) {
			going.add(prof.getId());
			any |= (org.dbgl.util.Win9xSetup.driveC(prof) != null) || !org.dbgl.util.Win3Shared.ownOverlays(prof, overlaysDir).isEmpty();
		}
		if (!any)
			return result;
		try {
			return org.dbgl.util.Win9xSetup.usedBy(staying(going), overlaysDir);
		} catch (SQLException | RuntimeException e) {
			// not to be told: then as before
		}
		return result;
	}

	private static List<Profile> staying(java.util.Set<Integer> going) throws SQLException {
		return new ProfileRepository().list(org.apache.commons.lang3.StringUtils.EMPTY, org.apache.commons.lang3.StringUtils.EMPTY,
			new org.dbgl.model.repository.DosboxVersionRepository().listAll()).stream().filter(other -> !going.contains(other.getId())).toList();
	}

	/** alpha 59: the games that stay on a Windows to be deleted, by their titles (also of disabled profiles), files without a profile by their names */
	private List<String> gamesLeft(java.io.File base, java.util.Collection<java.io.File> goingFiles) {
		java.util.Set<java.io.File> gone = new java.util.HashSet<>();
		goingFiles.forEach(f -> gone.add(org.dbgl.util.Win9xSetup.canonical(f)));
		if (org.dbgl.util.Win9xSetup.games(base).stream().allMatch(g -> gone.contains(org.dbgl.util.Win9xSetup.canonical(g))))
			return List.of();
		try {
			java.util.Set<Integer> going = new java.util.HashSet<>();
			profilesToBeDeleted_.forEach(p -> going.add(p.getId()));
			return org.dbgl.util.Win9xSetup.gamesOn(base, staying(going), text_, gone);
		} catch (SQLException | RuntimeException e) {
			return org.dbgl.util.Win9xSetup.games(base).stream().filter(g -> !gone.contains(org.dbgl.util.Win9xSetup.canonical(g))).map(g -> "- " + g.getName()).toList();
		}
	}

	/** whether a profile that stays uses the file or folder too; noted then with the title of that profile */
	private static boolean keep(java.util.Map<java.io.File, String> shared, java.io.File f, List<String> kept) {
		String by = shared.get(org.dbgl.util.Win9xSetup.canonical(f));
		if (by == null)
			return false;
		kept.add("- " + f.getName() + "  (" + by + ")");
		return true;
	}

	/** nothing of that kind is there: the choice is greyed out and not made */
	private static void none(Composite composite, Button choice) {
		if (choice == null)
			return;
		choice.setSelection(false);
		choice.setEnabled(false);
		org.eclipse.swt.widgets.Control[] all = composite.getChildren();
		int at = java.util.Arrays.asList(all).indexOf(choice);
		if ((at > 0) && (all[at - 1] instanceof org.eclipse.swt.widgets.Label label))
			label.setEnabled(false);
	}

	private static void room(Composite composite, Button choice, long bytes) {
		if ((choice == null) || (bytes <= 0))
			return;
		org.eclipse.swt.widgets.Control[] all = composite.getChildren();
		int at = java.util.Arrays.asList(all).indexOf(choice);
		if ((at > 0) && (all[at - 1] instanceof org.eclipse.swt.widgets.Label label))
			label.setText(label.getText() + "  (" + org.dbgl.util.DiskUsage.format(bytes, org.dbgl.util.DiskUsage.uiLocale()) + ")");
	}

	/**
	 * alpha 52: the backups of saved games are to be deleted too; if any of the profiles has some, a warning
	 * and the chance to keep them in a locked ZIP file in the folder of the backups first
	 *
	 * @return whether to go on deleting
	 */
	private boolean savegamesFirst() {
		org.dbgl.util.SavegameBackup.WithBackups with = org.dbgl.util.SavegameBackup.withBackups(profilesToBeDeleted_);
		if (with.profiles().isEmpty())
			return true;
		org.dbgl.service.SettingsService settings = org.dbgl.service.SettingsService.getInstance();
		java.util.Locale locale = java.util.Locale.of(settings.getValue("locale", "language"), settings.getValue("locale", "country"));
		String titles = with.profiles().stream().limit(8).map(p -> "\u2022 " + p.getTitle()).collect(java.util.stream.Collectors.joining("\n"))
				+ (with.profiles().size() > 8 ? "\n\u2022 ...": "");
		int answer = org.dbgl.gui.controls.Choice.ask(shell_, text_.get("dialog.deleteprofiles.savegames.title"),
			text_.get("dialog.deleteprofiles.savegames.message", new Object[] {with.profiles().size(), with.count(), org.dbgl.util.DiskUsage.format(with.size(), locale), titles}),
			org.eclipse.swt.SWT.ICON_WARNING, text_.get("dialog.deleteprofiles.savegames.backup"), text_.get("dialog.deleteprofiles.savegames.nobackup"),
			text_.get("button.cancel"));
		if (answer == 1)
			return true;
		if (answer != 0)
			return false;
		try {
			java.io.File zip = org.dbgl.gui.controls.BusyTask.runToEnd(shell_, text_.get("dialog.deleteprofiles.savegames.packing"),
				() -> org.dbgl.util.SavegameBackup.packBeforeDelete(with.profiles(), org.dbgl.service.BackupService.backupDir()));
			if (zip != null)
				Mess_.on(shell_).key("dialog.deleteprofiles.savegames.packed", new Object[] {zip.getPath()}).display();
			return true;
		} catch (Exception e) {
			Mess_.on(shell_).exception(e).warning();
			return false;
		}
	}
}
