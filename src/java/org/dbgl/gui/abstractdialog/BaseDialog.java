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
package org.dbgl.gui.abstractdialog;

import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Stream;
import org.dbgl.gui.controls.Composite_;
import org.dbgl.gui.controls.DarkTheme;
import org.dbgl.gui.controls.GridData_;
import org.dbgl.gui.controls.MenuItem_;
import org.dbgl.service.ITextService;
import org.dbgl.service.ImageService;
import org.dbgl.service.SettingsService;
import org.dbgl.service.TextService;
import org.dbgl.util.SystemUtils;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.SashForm;
import org.eclipse.swt.custom.ScrolledComposite;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.events.SelectionListener;
import org.eclipse.swt.graphics.Device;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.RowLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Dialog;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Link;
import org.eclipse.swt.widgets.Menu;
import org.eclipse.swt.widgets.MenuItem;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.ToolBar;
import org.eclipse.swt.widgets.ToolItem;
import org.eclipse.swt.widgets.Tree;


public abstract class BaseDialog<T> extends Dialog {

	/** alpha 59: set (as data) on a hidden shell whose windows are to stand for themselves */
	public static final String ALONE = "dbgl.alone";

	private static final int MIN_BUTTON_WIDTH = 80;
	private static Integer averageCharacterWidth_;

	protected final SelectionAdapter closeShellAdapter = new SelectionAdapter() {
		@Override
		public void widgetSelected(SelectionEvent event) {
			shell_.close();
		}
	};

	protected final SelectionAdapter browseAdapter = new SelectionAdapter() {
		@Override
		public void widgetSelected(SelectionEvent event) {
			SystemUtils.openForBrowsing(event.text, getParent());
		}
	};

	protected final Display display_;
	protected final int shellStyle_;
	protected Shell shell_;

	protected final ITextService text_;

	protected T result_;

	protected BaseDialog(Shell parent, int shellStyle) {
		super(parent, SWT.NONE);
		display_ = parent.getDisplay();
		shellStyle_ = shellStyle;
		text_ = TextService.getInstance();
	}

	protected BaseDialog(Shell parent) {
		this(parent, SWT.TITLE | SWT.CLOSE | SWT.BORDER | SWT.RESIZE | SWT.APPLICATION_MODAL);
	}

	public T open() {
		if (!prepare())
			return null;

		// alpha 59: a window that belongs to a hidden one (a start from outside) would have no button in the taskbar and could open
		// behind the other programs: it stands for itself then, in front
		boolean alone = (shellStyle_ != SWT.PRIMARY_MODAL) && (getParent().getData(ALONE) != null);
		shell_ = shellStyle_ == SWT.PRIMARY_MODAL ? getParent(): alone ? new Shell(display_, shellStyle_ | SWT.ON_TOP): new Shell(getParent(), shellStyle_);
		if (DarkTheme.forced()) {
			shell_.setBackground(DarkTheme.dialogBackground);
		}
		shell_.setText(getDialogTitle());
		if (shellStyle_ != SWT.PRIMARY_MODAL)
			setWindowImage(shell_, windowImage_ != null ? windowImage_: menuImage_ != null ? menuImage_: WINDOW_IMAGES.get(getClass().getSimpleName()));
		org.dbgl.gui.LongToolTips.install(shell_.getDisplay()); // tooltips stay while the mouse is over the control

		onShellInit();

		onShellCreated();
		DarkTheme.apply(shell_); // alpha 48: also controls made without the builders (e.g. pages that scroll)

		placeShell();

		shell_.open();
		if (alone)
			shell_.forceActive();

		onShellOpened();

		while (!shell_.isDisposed() && !closedAhead_) {
			shellDispatchCallback();
			if (!display_.readAndDispatch()) {
				display_.sleep();
			}
		}

		onClose();

		return result_;
	}

	protected boolean prepare() {
		return true;
	}

	/** alpha 55: built by createHidden, never shown */
	protected boolean hidden_;

	/**
	 * alpha 55: the window built as open() builds it, but neither shown nor waited for: to prepare something while DBGL has
	 * nothing else to do (see EditConfigurableDialog.prepareHidden). Not modal, so it is never in the way.
	 *
	 * @return false if it could not be built
	 */
	protected boolean createHidden() {
		if (!prepare())
			return false;
		hidden_ = true;
		shell_ = new Shell(getParent(), SWT.TITLE | SWT.RESIZE);
		shell_.setText(getDialogTitle());
		onShellInit();
		onShellCreated();
		return true;
	}

	/** where the window opens: in the middle of the window it belongs to (the main window: where it was) */
	protected void placeShell() {
		if (shellStyle_ != SWT.PRIMARY_MODAL)
			centerOn(shell_, getParent());
	}

	/** put a window in the middle of another one (if that is shown), else of the screen, and fully on that screen */
	public static void centerOn(Shell shell, Shell parent) {
		org.eclipse.swt.graphics.Rectangle area = ((parent != null) && !parent.isDisposed() ? parent.getMonitor(): shell.getDisplay().getPrimaryMonitor()).getClientArea();
		org.eclipse.swt.graphics.Rectangle around = (parent != null) && !parent.isDisposed() && parent.isVisible() && !parent.getMinimized() ? parent.getBounds(): area;
		org.eclipse.swt.graphics.Point size = shell.getSize();
		int x = around.x + (around.width - size.x) / 2;
		int y = around.y + (around.height - size.y) / 2;
		x = Math.max(area.x, Math.min(x, area.x + area.width - size.x));
		y = Math.max(area.y, Math.min(y, area.y + area.height - size.y));
		shell.setLocation(x, y);
	}

	/** the small symbol in the title bar of a window: that of the menu item that opens it */
	private static final java.util.Map<String, String> WINDOW_IMAGES = java.util.Map.ofEntries(java.util.Map.entry("SettingsDialog", ImageService.IMG_TB_SETTINGS),
		java.util.Map.entry("LogDialog", ImageService.IMG_LOG), java.util.Map.entry("AboutDialog", ImageService.IMG_ABOUT),
		java.util.Map.entry("DifferencesDialog", ImageService.IMG_LOG), java.util.Map.entry("ImportDialog", ImageService.IMG_IMPORT),
		java.util.Map.entry("ImportDirDialog", ImageService.IMG_IMPORT), java.util.Map.entry("StoreImportDialog", ImageService.IMG_IMPORT),
		java.util.Map.entry("DFendImportDialog", ImageService.IMG_DFEND), java.util.Map.entry("ExportDialog", ImageService.IMG_TABLEEXPORT),
		java.util.Map.entry("ExportListDialog", ImageService.IMG_TABLEEXPORT), java.util.Map.entry("MigrateDialog", ImageService.IMG_MIGRATE),
		java.util.Map.entry("SwitchDosboxVersionDialog", ImageService.IMG_MIGRATE), java.util.Map.entry("DuplicatesDialog", ImageService.IMG_DUPLICATE),
		java.util.Map.entry("CheckProfilesDialog", ImageService.IMG_CHECKPROFILES), java.util.Map.entry("EditFilterDialog", ImageService.IMG_FILTER),
		java.util.Map.entry("ProfileHistoryDialog", ImageService.IMG_REFRESH), java.util.Map.entry("EditSingleProfileDialog", ImageService.IMG_EDIT),
		java.util.Map.entry("EditMultiProfileDialog", ImageService.IMG_EDIT), java.util.Map.entry("UpdateMultiProfileDialog", ImageService.IMG_EDIT),
		java.util.Map.entry("EditDosboxVersionDialog", ImageService.IMG_EDIT), java.util.Map.entry("EditTemplateDialog", ImageService.IMG_EDIT),
		java.util.Map.entry("ReplaceValuesDialog", ImageService.IMG_EDIT), java.util.Map.entry("ExtrasDialog", ImageService.IMG_ZOOM),
		java.util.Map.entry("DeleteProfilesDialog", ImageService.IMG_DELETE), java.util.Map.entry("AddGameWizardDialog", ImageService.IMG_TB_ADDGAMEWIZARD),
		java.util.Map.entry("LoadSharedConfDialog", ImageService.IMG_SHARE),
		java.util.Map.entry("BrowseSearchEngineDialog", ImageService.IMG_GLOBE), java.util.Map.entry("CoverBatchDialog", ImageService.IMG_GLOBE), java.util.Map.entry("Win3ProgramsDialog", ImageService.IMG_DUPLICATE),
		java.util.Map.entry("SimilarEntriesDialog", ImageService.IMG_CLEAN));

	/** the symbol of this window instead of the one found by its kind (e.g. for a report) */
	protected String windowImage_;

	/** a small symbol in the title bar; without one, that of DBGL */
	public static void setWindowImage(Shell shell, String img) {
		try {
			if (img != null) {
				Image image = ImageService.getResourceImage(shell.getDisplay(), img);
				org.eclipse.swt.graphics.ImageData data = image.getImageData();
				// without transparency (e.g. log.png, plain RGB), Windows shows an empty symbol in the title bar: make it opaque
				if ((data.alphaData == null) && (data.transparentPixel == -1) && (data.getTransparencyType() == SWT.TRANSPARENCY_NONE)) {
					data.alphaData = new byte[data.width * data.height];
					java.util.Arrays.fill(data.alphaData, (byte)255);
					Image opaque = new Image(shell.getDisplay(), data);
					shell.addDisposeListener(e -> opaque.dispose());
					image = opaque;
				}
				shell.setImage(image);
			} else
				shell.setImages(ImageService.getResourceImages(shell.getDisplay(), new String[] {"ico/016.png", "ico/032.png"}));
		} catch (RuntimeException e) {
			// without a symbol then
		}
	}

	private static String menuImage_;

	/**
	 * Test 18: a window opened from a menu has the symbol of its menu entry in its title bar ("Download DOSBox" had the one of
	 * DBGL). Set while the entry is carried out, so every window it opens gets it, whatever kind of window it is.
	 *
	 * @param image the picture of the menu entry, null for none
	 * @return what was set before (to be set again when the entry is done)
	 */
	public static String windowImageFromMenu(String image) {
		String before = menuImage_;
		menuImage_ = image;
		return before;
	}

	/**
	 * Test 18: one picture per window, however it was opened. Eleven buttons of the toolbar have drawings of their own
	 * ("tb_new.png"); the window gets the picture of the menu entry of the same function ("new.png"), where there is one. The
	 * settings have the drawing of the toolbar in the menu too.
	 *
	 * @return the picture a window gets that was opened with a toolbar button of this picture
	 */
	public static String menuPicture(String toolbarPicture) {
		if ((toolbarPicture == null) || !toolbarPicture.startsWith("tb_") || toolbarPicture.equals(ImageService.IMG_TB_SETTINGS))
			return toolbarPicture;
		String candidate = toolbarPicture.substring(3);
		return ImageService.class.getResource("/img/" + candidate) != null ? candidate: toolbarPicture;
	}

	/**
	 * @param image the picture of a menu entry or a toolbar button
	 * @return the listener, carried out with that picture as the symbol of the windows it opens; the listener itself if there is
	 *         no picture
	 */
	public static SelectionListener withWindowImage(String image, SelectionListener listener) {
		if ((image == null) || (listener == null))
			return listener;
		return new SelectionListener() {
			@Override
			public void widgetSelected(org.eclipse.swt.events.SelectionEvent e) {
				String before = windowImageFromMenu(image);
				try {
					listener.widgetSelected(e);
				} finally {
					windowImageFromMenu(before);
				}
			}

			@Override
			public void widgetDefaultSelected(org.eclipse.swt.events.SelectionEvent e) {
				listener.widgetDefaultSelected(e);
			}
		};
	}

	/** alpha 49: like {@link #withWindowImage(String, SelectionListener)} for what is carried out later (when a download is done) */
	public static Runnable withWindowImage(String image, Runnable task) {
		if ((image == null) || (task == null))
			return task;
		return () -> {
			String before = windowImageFromMenu(image);
			try {
				task.run();
			} finally {
				windowImageFromMenu(before);
			}
		};
	}

	/** the symbol of the window a small window (progress, message) belongs to */
	public static void inheritWindowImage(Shell shell, Shell parent) {
		if ((menuImage_ != null) && ((parent == null) || parent.isDisposed() || (parent.getParent() == null))) {
			setWindowImage(shell, menuImage_); // opened from the main window by a menu entry: its symbol
			return;
		}
		Image[] images = parent != null && !parent.isDisposed() ? parent.getImages(): null;
		if (images != null && images.length > 0)
			shell.setImages(images);
		else if (parent != null && !parent.isDisposed() && parent.getImage() != null)
			shell.setImage(parent.getImage());
		else
			setWindowImage(shell, null);
	}

	protected void onShellInit() {
	}

	/**
	 * EE alpha 47: the window is closed (hidden), open() returns, its widgets are taken down afterwards (see
	 * EditConfigurableDialog: thousands of them took one or two seconds, while DBGL did not answer).
	 */
	protected boolean closedAhead_;

	protected abstract String getDialogTitle();

	protected abstract void onShellCreated();

	protected void onShellOpened() {
	}

	protected void shellDispatchCallback() {
	}

	protected void onClose() {
	}

	/* Font */
	protected static Font stringToFont(Device device, String[] font, Font defaultFont) {
		try {
			return new Font(device, font[0], Integer.parseInt(font[1]), Integer.parseInt(font[2]));
		} catch (Exception e) {
			e.printStackTrace();
			return defaultFont;
		}
	}

	protected static String fontToString(Font font) {
		FontData data = font.getFontData()[0];
		return data.getName() + '|' + data.getHeight() + '|' + data.getStyle();
	}

	protected static void setLayoutDataButtons(Button... buttons) {
		Optional<Integer> maxWidth = Stream.of(buttons).map(x -> x.computeSize(SWT.DEFAULT, SWT.DEFAULT).x).max(Comparator.naturalOrder());
		if (maxWidth.isPresent()) {
			if (averageCharacterWidth_ == null) {
				GC gc = new GC(buttons[0]);
				averageCharacterWidth_ = (int)gc.getFontMetrics().getAverageCharacterWidth();
				gc.dispose();
			}
			int width = (4 * averageCharacterWidth_) + Math.max(maxWidth.get(), MIN_BUTTON_WIDTH);

			for (Button button: buttons) {
				button.setLayoutData(new GridData_(SWT.BEGINNING, SWT.FILL, true, false).widthHint(width).build());
			}
		}
	}

	/* ScrolledComposite */
	protected static ScrolledComposite createScrolledComposite(Composite composite, int style) {
		ScrolledComposite sComposite = new ScrolledComposite(composite, style);
		if (DarkTheme.forced()) {
			sComposite.setBackground(composite.getBackground());
		}
		return sComposite;
	}

	/** alpha 48: a push button with a short text (All, None) as wide as the OK and Cancel buttons at least */
	public static Button wideButton(Button button) {
		GridData data = (button.getLayoutData() instanceof GridData gd) ? gd: new GridData();
		data.widthHint = Math.max(90, button.computeSize(SWT.DEFAULT, SWT.DEFAULT).x + 16);
		button.setLayoutData(data);
		return button;
	}

	/* Link */
	protected static Link createLink(Composite composite, String text, SelectionListener listener) {
		Link link = new Link(composite, SWT.NONE);
		if (DarkTheme.forced()) {
			link.setBackground(composite.getBackground());
			link.setLinkForeground(DarkTheme.linkForeground);
		}
		link.setText(text);
		link.addSelectionListener(listener);
		return link;
	}

	/* ToolItem */
	protected static ToolItem createImageToolItem(ToolBar toolBar, int style, Image image, String tooltip, SelectionListener listener) {
		ToolItem toolItem = new ToolItem(toolBar, style);
		toolItem.setImage(image);
		toolItem.setToolTipText(tooltip);
		if (listener != null)
			toolItem.addSelectionListener(listener);
		return toolItem;
	}

	protected static ToolItem createImageToolItem(ToolBar toolBar, String title, String img, SelectionListener listener) {
		ToolItem toolItem = new ToolItem(toolBar, SWT.PUSH | SWT.BORDER);
		int displaySelection = SettingsService.getInstance().getIntValue("gui", "buttondisplay");
		if (displaySelection != 1)
			toolItem.setImage(ImageService.getResourceImage(toolBar.getDisplay(), img));
		if (displaySelection == 2)
			toolItem.setToolTipText(TextService.getInstance().get(title));
		else
			toolItem.setText(TextService.getInstance().get(title));
		toolItem.addSelectionListener(withWindowImage(menuPicture(img), listener)); // alpha 49: the symbol of the window it opens
		toolItem.setData("dbgl.tb", title); // alpha 48: which button it is (the user can hide it)
		return toolItem;
	}

	protected static ToolItem createSeparatorToolItem(ToolBar toolBar, int width) {
		ToolItem toolItem = new ToolItem(toolBar, SWT.SEPARATOR | SWT.BORDER);
		toolItem.setWidth(width);
		return toolItem;
	}

	/* Menu */
	protected static Menu createMenu(Menu parentMenu, String text, String img) {
		MenuItem menuItem = MenuItem_.on(parentMenu).key(text).image(img).build();
		Menu menu = new Menu(menuItem);
		menuItem.setMenu(menu);
		return menu;
	}

	protected static Menu createMenu(Menu parentMenu, String text) {
		MenuItem menuItem = MenuItem_.on(parentMenu).key(text).build();
		Menu menu = new Menu(menuItem);
		menuItem.setMenu(menu);
		return menu;
	}

	/* TableColumn */
	protected static TableColumn createTableColumn(Table table, int width, String text) {
		TableColumn column = new TableColumn(table, SWT.NONE);
		column.setWidth(width);
		column.setText(TextService.getInstance().get(text));
		return column;
	}

	/* SashForm */
	protected static SashForm createSashForm(Composite composite) {
		SashForm sashForm = new SashForm(composite, SWT.HORIZONTAL);
		if (DarkTheme.forced()) {
			sashForm.setBackground(composite.getBackground());
		}
		return sashForm;
	}
	
	protected static SashForm createSashForm(Composite composite, int horSpan) {
		SashForm sashForm = createSashForm(composite);
		sashForm.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true, horSpan, 1));
		return sashForm;
	}

	/* Tree */
	protected static Tree createTree(Composite composite, int style) {
		Tree tree = new Tree(composite, style);
		tree.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
		if (DarkTheme.forced()) {
			tree.setBackground(DarkTheme.inputBackground);
			tree.setForeground(DarkTheme.defaultForeground);
		}
		return tree;
	}

	/* Row */
	protected static Composite createRow(Composite composite) {
		RowLayout rowLayout = new RowLayout();
		rowLayout.spacing = 20;
		rowLayout.marginBottom = rowLayout.marginLeft = 0;
		rowLayout.marginTop = rowLayout.marginBottom = 4;
		return Composite_.on(composite).layoutData(new GridData(SWT.LEFT, SWT.TOP, false, false)).layout(rowLayout).build();
	}

	/* ToolBar */
	protected static ToolBar createToolBar(Composite composite) {
		ToolBar toolBar = new ToolBar(composite, SWT.FLAT);
		if (DarkTheme.forced()) {
			toolBar.setBackground(DarkTheme.toolbarBackground);
			toolBar.setForeground(DarkTheme.defaultForeground);
		}
		return toolBar;
	}
}
