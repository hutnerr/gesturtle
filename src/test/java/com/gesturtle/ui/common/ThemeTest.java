package com.gesturtle.ui.common;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A theme overlay that forgets a token silently keeps Gruvbox's value for it,
 * which shows up only as one odd-colored widget. So every overlay must define
 * exactly the color tokens style.css's .root block declares.
 */
class ThemeTest {
    private static final Pattern TOKEN = Pattern.compile("^\\s*(-[a-z][a-z0-9-]*)\\s*:", Pattern.MULTILINE);

    @Test
    void everyOverlayDefinesEveryToken() throws IOException {
        Set<String> base = tokens("/style.css");
        assertTrue(base.contains("-accent"), "parsed base tokens");
        for (Theme.Option option : Theme.ALL) {
            if (option.overlay() == null) continue;
            assertEquals(base, tokens(option.overlay()), option.id());
        }
    }

    @Test
    void stylesheetStacks() {
        assertEquals(java.util.List.of("/style.css"), Theme.stylesheetPaths(Theme.LIGHT));
        assertEquals(java.util.List.of("/style.css", "/style-dark.css"), Theme.stylesheetPaths(Theme.DARK));
        assertEquals(java.util.List.of("/style.css", "/style-dark.css", "/themes/dracula.css"),
                Theme.stylesheetPaths("dracula"));
        assertEquals(java.util.List.of("/style.css", "/themes/catppuccin-latte.css"),
                Theme.stylesheetPaths("catppuccin-latte"));
        assertEquals(Theme.DARK, Theme.find("no-such-theme").id());
        assertEquals(Theme.DARK, Theme.find(null).id());
    }

    /** The -token names declared in a stylesheet's first .root block, which is the only place tokens are defined. */
    private static Set<String> tokens(String resource) throws IOException {
        String css;
        try (InputStream in = Theme.class.getResourceAsStream(resource)) {
            assertNotNull(in, resource);
            css = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        int start = css.indexOf(".root {");
        String block = css.substring(start, css.indexOf('}', start));
        Set<String> names = new TreeSet<>();
        Matcher m = TOKEN.matcher(block);
        while (m.find()) {
            if (!m.group(1).startsWith("-fx-")) names.add(m.group(1));
        }
        return names;
    }
}
