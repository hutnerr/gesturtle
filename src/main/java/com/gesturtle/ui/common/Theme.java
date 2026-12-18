package com.gesturtle.ui.common;

import javafx.scene.Scene;
import javafx.scene.control.DialogPane;
import javafx.scene.text.Font;

/**
 * Applies a color theme's stylesheets to a Scene. Every theme is a stack of
 * color-only overlays on the base stylesheet: layout, padding, and font rules
 * live once in style.css (which is also Gruvbox Light), style-dark.css
 * repaints them for Gruvbox Dark and adds the few rules every dark theme
 * needs, and a file in themes/ then redefines the full token block for one
 * of the other palettes. So a new theme is one token file and one entry in
 * {@link #ALL}; it never touches layout.
 *
 * The Gruvbox ids stay "light" and "dark" because that is what configs
 * written before there were other themes hold.
 *
 * Alert/Dialog/TextInputDialog/ChoiceDialog each open their own top-level
 * window with their own Scene, so they never automatically inherit the main
 * window's stylesheets. {@link #style(DialogPane)} must be called on every
 * one of those so they stay visually consistent with the rest of the app.
 */
public final class Theme {
    public static final String LIGHT = "light";
    public static final String DARK = "dark";

    private static final String BASE_CSS = "/style.css";
    private static final String DARK_CSS = "/style-dark.css";

    /** One choice in Settings: dark themes sit on style-dark.css, and overlay is null for Gruvbox itself. */
    public record Option(String id, String label, boolean dark, String overlay) {
    }

    /** In the order Settings lists them. */
    public static final java.util.List<Option> ALL = java.util.List.of(
            new Option(LIGHT, "Gruvbox Light", false, null),
            new Option(DARK, "Gruvbox Dark", true, null),
            new Option("catppuccin-latte", "Catppuccin Latte", false, "/themes/catppuccin-latte.css"),
            new Option("catppuccin-mocha", "Catppuccin Mocha", true, "/themes/catppuccin-mocha.css"),
            new Option("dracula", "Dracula", true, "/themes/dracula.css"),
            new Option("nord", "Nord", true, "/themes/nord.css"));

    /** The theme with this id, or Gruvbox Dark (the default) for an unknown or missing one. */
    public static Option find(String id) {
        for (Option option : ALL) {
            if (option.id().equals(id)) return option;
        }
        return ALL.get(1);
    }

    /** Bundled so the UI looks the same on every OS, instead of falling back to whatever sans-serif is installed. */
    private static final String[] FONTS = {
            "/fonts/JetBrainsMono-Regular.ttf", "/fonts/JetBrainsMono-Medium.ttf",
            "/fonts/JetBrainsMono-SemiBold.ttf", "/fonts/JetBrainsMono-Bold.ttf"};

    /**
     * On Windows, text renders with LCD (ClearType-style) smoothing instead of
     * JavaFX's default grayscale, which looks soft and blocky there next to
     * native apps. A style class on each root, so style.css can scope it.
     */
    private static final String WINDOWS_CLASS = "os-windows";
    private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase().startsWith("windows");

    /** True on Windows, where text uses LCD smoothing (see WINDOWS_CLASS). */
    public static boolean usesLcdText() {
        return WINDOWS;
    }

    /** Dark until apply() runs, so dialogs shown before the main window (first-run welcome, startup errors) match the default theme. */
    private static String current = DARK;
    private static boolean fontsLoaded = false;

    private Theme() {
    }

    /** Registers the bundled JetBrains Mono weights with JavaFX; style.css then refers to them by family name. */
    private static void loadFonts() {
        if (fontsLoaded) return;
        fontsLoaded = true;
        for (String path : FONTS) {
            try (var in = Theme.class.getResourceAsStream(path)) {
                if (in != null) Font.loadFont(in, 16);
            } catch (java.io.IOException ignored) {
                // falls back to the next family in style.css's -fx-font-family list
            }
        }
    }

    public static void apply(Scene scene, String theme) {
        loadFonts();
        current = theme;
        scene.getStylesheets().setAll(stylesheets(theme));
        if (WINDOWS && scene.getRoot() != null && !scene.getRoot().getStyleClass().contains(WINDOWS_CLASS)) {
            scene.getRoot().getStyleClass().add(WINDOWS_CLASS);
        }
    }

    /** Styles a dialog/alert's pane to match the app's current theme (see class doc). */
    public static void style(DialogPane pane) {
        loadFonts();
        pane.getStylesheets().setAll(stylesheets(current));
        if (WINDOWS && !pane.getStyleClass().contains(WINDOWS_CLASS)) pane.getStyleClass().add(WINDOWS_CLASS);
    }

    /** Resource paths of a theme's stylesheets, base first; package-private so tests can check them. */
    static java.util.List<String> stylesheetPaths(String theme) {
        Option option = find(theme);
        java.util.List<String> paths = new java.util.ArrayList<>();
        paths.add(BASE_CSS);
        if (option.dark()) paths.add(DARK_CSS);
        if (option.overlay() != null) paths.add(option.overlay());
        return paths;
    }

    private static java.util.List<String> stylesheets(String theme) {
        java.util.List<String> sheets = new java.util.ArrayList<>();
        for (String path : stylesheetPaths(theme)) {
            var url = Theme.class.getResource(path);
            if (url != null) sheets.add(url.toExternalForm());
        }
        return sheets;
    }
}
