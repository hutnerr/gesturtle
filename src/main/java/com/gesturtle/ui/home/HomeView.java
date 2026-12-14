package com.gesturtle.ui.home;

import com.gesturtle.filter.Filter;
import com.gesturtle.filter.FilterSummary;
import com.gesturtle.library.LibraryService;
import com.gesturtle.model.ImageRecord;
import com.gesturtle.model.OrderMode;
import com.gesturtle.model.Playlist;
import com.gesturtle.model.Preset;
import com.gesturtle.model.Segment;
import com.gesturtle.model.SessionSpec;
import com.gesturtle.model.SortOrder;
import com.gesturtle.model.Tag;
import com.gesturtle.model.TickBehavior;
import com.gesturtle.practice.SessionSnapshot;
import com.gesturtle.practice.SessionSpecCodec;
import com.gesturtle.ui.common.AsyncTask;
import com.gesturtle.ui.common.Dialogs;
import com.gesturtle.ui.common.Motion;
import com.gesturtle.ui.common.PlainText;
import com.gesturtle.ui.common.Refreshable;
import com.gesturtle.ui.components.AppButton;
import com.gesturtle.ui.components.Card;
import com.gesturtle.ui.components.EmptyState;
import com.gesturtle.ui.components.Icon;
import com.gesturtle.ui.components.Page;
import com.gesturtle.ui.components.SegmentedControl;
import com.gesturtle.ui.components.Spacer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * The launcher screen: a "Resume" card when a session was cut short, a "Same
 * as last time" card, and one-click preset cards (pinned first, then
 * most-recently-used), then a quick picker for everything else: a subject
 * card, a time button, a count, and Start.
 *
 * The picker is the short way to a session that hasn't been saved as a
 * preset. The Practice form can do far more, but for the everyday "hands, one
 * minute each" it means building a filter out of conditions, where here it's
 * three clicks on things you can see: each subject card shows its newest
 * picture, and time and count are one row of buttons each. The
 * choice is spelled out next to Start before it runs, and it's remembered for
 * next time.
 *
 * Which tags and playlists get a subject card is up to the user ("Choose
 * subjects…"); by default every one with pictures does. That choice, and the
 * last picks, are local settings: they're about this person's habits on this
 * machine, not part of the library.
 */
public class HomeView extends Page implements Refreshable {
    private static final String LAST_SESSION_SPEC_KEY = "last_session_spec";
    /** Comma-separated subject keys hidden from the picker (hidden rather than shown, so new tags appear). */
    private static final String HIDDEN_SUBJECTS_KEY = "home_hidden_subjects";
    /** subjectKey|seconds|count of the last session started from the picker, so Home opens on the same picks. */
    private static final String PICKS_KEY = "home_last_picks";
    private static final double TILE_W = 168;
    private static final double TILE_IMAGE_H = 118;

    /** Seconds per image; 0 is no timer. */
    private static final List<Integer> SPEEDS = List.of(30, 60, 120, 300, 600, 0);

    /** Something to draw: the whole library, favorites, a tag, or a playlist. phrase follows "10 pictures". */
    private record Subject(String key, String name, String phrase, int count, ImageRecord cover,
                           Filter filter, Integer playlistId) {
        Segment segment(Integer itemCount, int seconds) {
            return playlistId != null
                    ? Segment.playlistSegment(playlistId, itemCount, OrderMode.RANDOM, seconds, TickBehavior.ADVANCE_IMMEDIATELY, 0)
                    : Segment.filterSegment(filter, itemCount, OrderMode.RANDOM, seconds, TickBehavior.ADVANCE_IMMEDIATELY, 0);
        }
    }

    /** subjects are the visible ones; choosable lists every tag and playlist for the Choose subjects panel. */
    private record HomeData(int imageCount, int tagCount, int seenThisWeek, List<Subject> subjects,
                            List<HomeSubjectsDialog.Item> choosable, Set<String> hidden,
                            List<Preset> presets, Map<Integer, SessionSpec> specs, String lastSessionJson,
                            SessionSnapshot interrupted, String picks) {
    }

    private final LibraryService library;
    private final Consumer<SessionSpec> onStartSession;
    private final Consumer<Integer> onEditPreset;
    private final Consumer<SessionSnapshot> onResume;

    private final VBox column;
    private final FlowPane cardsPane = new FlowPane(20, 20);
    private final ToggleGroup subjectGroup = new ToggleGroup();
    private final SegmentedControl<Integer> speedChoice = new SegmentedControl<>();
    private final SegmentedControl<Integer> countChoice = new SegmentedControl<Integer>()
            .option(5, "5").option(10, "10").option(20, "20").option(40, "40").option(0, "All of them");
    private final Label summary = new Label();
    private final AppButton startButton;
    private final HBox startBar;
    private HomeData data;
    private final Consumer<Filter> onShowInGallery;
    private final Consumer<Integer> onOpenPlaylist;

    public HomeView(LibraryService library, Consumer<SessionSpec> onStartSession, Consumer<Integer> onEditPreset,
                    Consumer<SessionSnapshot> onResume, Consumer<Filter> onShowInGallery, Consumer<Integer> onOpenPlaylist) {
        super("Home");
        this.library = library;
        this.onShowInGallery = onShowInGallery;
        this.onOpenPlaylist = onOpenPlaylist;
        this.onStartSession = onStartSession;
        this.onEditPreset = onEditPreset;
        this.onResume = onResume;
        getStyleClass().add("home-view");

        AppButton chooseButton = AppButton.ghost("Choose subjects…", this::chooseSubjects).icon("sliders");
        chooseButton.setTooltip(new javafx.scene.control.Tooltip("Pick which tags and playlists appear under \"What do you want to draw?\""));
        setActions(chooseButton);
        column = setScrollingBody(false);
        column.setSpacing(28);
        // Room for a hover-lifted card at the edges.
        cardsPane.setPadding(new Insets(6));

        keepOneSelected(subjectGroup);
        for (int seconds : SPEEDS) speedChoice.option(seconds, seconds == 0 ? "No timer" : PlainText.duration(seconds));
        speedChoice.setValue(60);
        subjectGroup.selectedToggleProperty().addListener((o, a, b) -> updateSummary());
        speedChoice.onChange(v -> updateSummary());
        countChoice.setValue(10);
        countChoice.onChange(v -> updateSummary());

        startButton = AppButton.primary("Start practice", this::start).trailingIcon("arrow-right");
        startButton.getStyleClass().add("home-start");
        summary.getStyleClass().add("home-summary");
        summary.setWrapText(true);
        startBar = new HBox(20, summary, new Spacer(), startButton);
        startBar.setAlignment(Pos.CENTER_LEFT);
        startBar.getStyleClass().add("home-start-bar");
        startBar.setPadding(new Insets(18, Page.GUTTER, 18, Page.GUTTER));
        setBottom(startBar);

        refresh();
    }

    @Override
    public void onShown() {
        refresh();
    }

    /** A ToggleGroup lets you click the selected button off; here something must always be picked. */
    private static void keepOneSelected(ToggleGroup group) {
        group.selectedToggleProperty().addListener((o, previous, now) -> {
            if (now == null && previous != null) group.selectToggle(previous);
        });
    }

    private void refresh() {
        AsyncTask.runDb(this::load, this::render,
                err -> Dialogs.error("Could not load home screen", err.getMessage()));
    }

    private HomeData load() {
        Set<String> hidden = new TreeSet<>(Arrays.asList(
                library.settings().get(HIDDEN_SUBJECTS_KEY).orElse("").split(",")));
        hidden.remove("");
        List<Subject> subjects = new ArrayList<>();
        // Covers already on an earlier card: a sub-tag's newest picture is usually its parent's too.
        Set<Integer> usedCovers = new java.util.HashSet<>();
        List<HomeSubjectsDialog.Item> choosable = new ArrayList<>();
        int imageCount = library.images().count(new Filter.All());
        List<Tag> tags = library.tags().listAll();
        if (imageCount > 0) {
            subjects.add(subject("all", "Everything", "from your whole library", new Filter.All(), imageCount, usedCovers));
            int favorites = library.images().count(new Filter.FavoritePredicate());
            if (favorites > 0) {
                choosable.add(new HomeSubjectsDialog.Item("favorites", "Favorites (" + favorites + ")", "General"));
                if (!hidden.contains("favorites")) {
                    subjects.add(subject("favorites", "Favorites", "from your favorites", new Filter.FavoritePredicate(), favorites, usedCovers));
                }
            }
            record Counted(Tag tag, int count) {
            }
            List<Counted> counted = new ArrayList<>();
            for (Tag tag : tags) {
                int count = library.tags().countIncludingDescendants(tag.id());
                if (count > 0) counted.add(new Counted(tag, count));
            }
            // Biggest subjects first: they're the broad ones ("figure") people reach for most.
            counted.sort(Comparator.comparingInt(Counted::count).reversed());
            for (Counted c : counted) {
                String key = "tag:" + c.tag().id();
                choosable.add(new HomeSubjectsDialog.Item(key, library.tags().fullPath(c.tag().id()) + " (" + c.count() + ")", "Tags"));
                if (hidden.contains(key)) continue;
                subjects.add(subject(key, c.tag().name(), "of " + c.tag().name(),
                        new Filter.TagPredicate(c.tag().id(), true), c.count(), usedCovers));
            }
            for (Playlist playlist : library.playlists().listAll()) {
                List<Integer> ids = library.playlists().listImageIds(playlist.id(), false);
                if (ids.isEmpty()) continue;
                String key = "playlist:" + playlist.id();
                choosable.add(new HomeSubjectsDialog.Item(key, playlist.name() + " (" + ids.size() + ")", "Playlists"));
                if (hidden.contains(key)) continue;
                // Its cover, as on the Playlists page (chosen by hand, so kept even if another card shows it),
                // or else its first picture no other card shows.
                int coverId = playlist.coverImageId() != null ? playlist.coverImageId()
                        : ids.stream().filter(id -> !usedCovers.contains(id)).findFirst().orElse(ids.get(0));
                usedCovers.add(coverId);
                subjects.add(new Subject(key, playlist.name(), "from the playlist " + playlist.name(), ids.size(),
                        library.images().findById(coverId).orElse(null), null, playlist.id()));
            }
        }
        List<Preset> presets = library.presets().listAll();
        // Specs are read here, off the FX thread, rather than as each card is built.
        Map<Integer, SessionSpec> specs = new HashMap<>();
        for (Preset preset : presets) specs.put(preset.id(), library.presets().loadSpec(preset.id()));
        return new HomeData(imageCount, tags.size(),
                library.images().countSeenSince(System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000),
                subjects, choosable, hidden, presets, specs,
                library.settings().get(LAST_SESSION_SPEC_KEY).orElse(null), loadInterrupted(),
                library.settings().get(PICKS_KEY).orElse(""));
    }

    /**
     * The newest picture no earlier card shows, not a random one, so the card looks the same each visit until
     * something is added. If every picture is already on an earlier card (a tag with one image, say), it repeats.
     */
    private Subject subject(String key, String name, String phrase, Filter filter, int count, Set<Integer> usedCovers) {
        List<ImageRecord> newest = library.images().query(filter, SortOrder.NEWEST, usedCovers.size() + 1);
        ImageRecord cover = newest.stream().filter(image -> !usedCovers.contains(image.id())).findFirst()
                .orElse(newest.isEmpty() ? null : newest.get(0));
        if (cover != null) usedCovers.add(cover.id());
        return new Subject(key, name, phrase, count, cover, filter, null);
    }

    /** The saved snapshot, minus images deleted since; null if there's none, it's unreadable, or nothing is left to show. */
    private SessionSnapshot loadInterrupted() {
        String json = library.settings().get(SessionSnapshot.SETTING_KEY).orElse("");
        if (json.isBlank()) return null;
        try {
            SessionSnapshot snapshot = SessionSnapshot.decode(json).withoutImages(id ->
                    library.images().findById(id).map(r -> !r.isDeleted()).orElse(false));
            return snapshot.cursor() < snapshot.total() ? snapshot : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private void render(HomeData data) {
        this.data = data;
        setSubtitle(PlainText.count(data.imageCount(), "picture") + "  ·  " + PlainText.count(data.tagCount(), "tag")
                + "  ·  " + data.seenThisWeek() + " practiced this week");

        // Keep what's picked across refreshes; otherwise start from the last session started here.
        String[] saved = data.picks().split("\\|");
        boolean hasSaved = saved.length == 3;
        // Nothing picked yet means the first render, the one time the saved picks apply.
        boolean first = selectedSubject() == null;
        String subjectKey = !first ? selectedSubject().key() : hasSaved ? saved[0] : "all";
        if (first && hasSaved) {
            Integer seconds = parse(saved[1]);
            if (seconds != null && SPEEDS.contains(seconds)) speedChoice.setValue(seconds);
            Integer count = parse(saved[2]);
            if (count != null) countChoice.setValue(count);
        }

        column.getChildren().clear();

        cardsPane.getChildren().clear();
        if (data.interrupted() != null) cardsPane.getChildren().add(buildResumeCard(data.interrupted()));
        if (data.lastSessionJson() != null) cardsPane.getChildren().add(buildQuickStartCard(data.lastSessionJson()));
        for (Preset preset : data.presets()) {
            cardsPane.getChildren().add(buildPresetCard(preset, data.specs().get(preset.id())));
        }
        if (!cardsPane.getChildren().isEmpty()) column.getChildren().add(cardsPane);

        boolean empty = data.subjects().isEmpty();
        startBar.setVisible(!empty);
        startBar.setManaged(!empty);
        if (empty) {
            column.getChildren().add(new EmptyState("No images yet",
                    "Import some reference images, then pick what to draw here, or set up a session on the Practice page."));
            return;
        }

        FlowPane subjectTiles = new FlowPane(14, 14);
        subjectGroup.getToggles().clear();
        for (Subject subject : data.subjects()) subjectTiles.getChildren().add(subjectTile(subject));
        selectWhere(subjectGroup, s -> ((Subject) s).key().equals(subjectKey));
        if (subjectGroup.getSelectedToggle() == null) subjectGroup.selectToggle(subjectGroup.getToggles().get(0));

        // Side by side, the same compact size; they stack only when the window is too narrow for both.
        FlowPane timing = new FlowPane(40, 24,
                section("How long for each picture?", speedChoice),
                section("How many pictures?", countChoice));
        column.getChildren().addAll(section("What do you want to draw?", subjectTiles), timing);
        updateSummary();
    }

    private void chooseSubjects() {
        if (data == null) return;
        HomeSubjectsDialog.show(data.choosable(), data.hidden()).ifPresent(hidden ->
                AsyncTask.runDb(() -> library.settings().set(HIDDEN_SUBJECTS_KEY, String.join(",", hidden)),
                        this::refresh, err -> Dialogs.error("Could not save subjects", err.getMessage())));
    }

    private static Integer parse(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static void selectWhere(ToggleGroup group, Predicate<Object> matches) {
        for (Toggle toggle : group.getToggles()) {
            if (matches.test(toggle.getUserData())) {
                group.selectToggle(toggle);
                return;
            }
        }
    }

    private static Node section(String title, Node content) {
        Label heading = new Label(title);
        heading.getStyleClass().add("home-section-title");
        return new VBox(14, heading, content);
    }

    private ToggleButton subjectTile(Subject subject) {
        StackPane picture = new StackPane();
        picture.getStyleClass().add("subject-tile-picture");
        picture.setPrefSize(TILE_W, TILE_IMAGE_H);
        picture.setMinSize(TILE_W, TILE_IMAGE_H);
        picture.setMaxSize(TILE_W, TILE_IMAGE_H);
        Image thumb = subject.cover() == null ? null : library.thumbnails().load(library.ref(), subject.cover());
        if (thumb != null) {
            picture.getChildren().add(coverView(thumb, TILE_W, TILE_IMAGE_H));
        } else {
            picture.getChildren().add(new Icon(subject.playlistId() != null ? "queue" : "gallery", 28));
        }
        Rectangle clip = new Rectangle(TILE_W, TILE_IMAGE_H);
        clip.setArcWidth(com.gesturtle.ui.components.Radius.arc(com.gesturtle.ui.components.Radius.INNER));
        clip.setArcHeight(com.gesturtle.ui.components.Radius.arc(com.gesturtle.ui.components.Radius.INNER));
        picture.setClip(clip);

        Label name = new Label(subject.name());
        name.getStyleClass().add("subject-tile-name");
        name.setMaxWidth(TILE_W);
        Label count = new Label(subject.playlistId() != null
                ? "Playlist · " + PlainText.count(subject.count(), "image")
                : PlainText.count(subject.count(), "image"));
        count.getStyleClass().add("subject-tile-count");

        ToggleButton tile = tile(new VBox(8, picture, new VBox(1, name, count)), subject);
        tile.setToggleGroup(subjectGroup);
        tile.setContextMenu(subjectMenu(subject));
        return tile;
    }

    /**
     * Right-click: the subject where it lives, a playlist on the Playlists page and anything else as a Gallery
     * filter, and a shortcut for hiding it that would otherwise take the Choose subjects dialog.
     */
    private ContextMenu subjectMenu(Subject subject) {
        ContextMenu menu = new ContextMenu();
        if (subject.playlistId() != null) {
            MenuItem open = new MenuItem("Open in Playlists");
            open.setOnAction(e -> onOpenPlaylist.accept(subject.playlistId()));
            menu.getItems().add(open);
        } else {
            MenuItem show = new MenuItem("Show in Gallery");
            show.setOnAction(e -> onShowInGallery.accept(subject.filter()));
            menu.getItems().add(show);
        }
        // Everything is always offered (Choose subjects doesn't list it either), so it can't be hidden.
        if (!subject.key().equals("all")) {
            MenuItem hide = new MenuItem("Hide from Home");
            hide.setOnAction(e -> hideSubject(subject.key()));
            menu.getItems().addAll(new SeparatorMenuItem(), hide);
        }
        return menu;
    }

    private void hideSubject(String key) {
        if (data == null) return;
        Set<String> hidden = new TreeSet<>(data.hidden());
        hidden.add(key);
        AsyncTask.runDb(() -> library.settings().set(HIDDEN_SUBJECTS_KEY, String.join(",", hidden)),
                this::refresh, err -> Dialogs.error("Could not hide subject", err.getMessage()));
    }

    private static ToggleButton tile(Node graphic, Object userData) {
        ToggleButton tile = new ToggleButton(null, graphic);
        // Only our own class: modena's toggle-button look would draw a second button around the tile.
        tile.getStyleClass().setAll("pick-tile");
        tile.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        tile.setUserData(userData);
        Motion.pressFeedback(tile);
        return tile;
    }

    /** Center-crops the thumbnail to fill the tile, once its size is known (it decodes in the background). */
    private static ImageView coverView(Image image, double width, double height) {
        ImageView view = new ImageView(image);
        view.setFitWidth(width);
        view.setFitHeight(height);
        Runnable crop = () -> {
            double w = image.getWidth();
            double h = image.getHeight();
            if (w <= 0 || h <= 0) return;
            double target = width / height;
            if (w / h > target) {
                double cw = h * target;
                view.setViewport(new Rectangle2D((w - cw) / 2, 0, cw, h));
            } else {
                double ch = w / target;
                view.setViewport(new Rectangle2D(0, (h - ch) / 2, w, ch));
            }
        };
        image.widthProperty().addListener((o, a, b) -> crop.run());
        crop.run();
        return view;
    }

    private Subject selectedSubject() {
        Toggle toggle = subjectGroup.getSelectedToggle();
        return toggle == null ? null : (Subject) toggle.getUserData();
    }

    private Integer selectedSpeed() {
        return speedChoice.getValue();
    }

    private void updateSummary() {
        Subject subject = selectedSubject();
        Integer speed = selectedSpeed();
        startButton.setDisable(subject == null || speed == null);
        if (subject == null || speed == null) {
            summary.setText("");
            return;
        }
        // Never more than the subject has, which is also what the session will really show.
        int wanted = countChoice.getValue() == null ? 0 : countChoice.getValue();
        int count = wanted == 0 ? subject.count() : Math.min(wanted, subject.count());
        String text = PlainText.count(count, "picture") + " " + subject.phrase() + "\n";
        if (speed == 0) {
            text += "No timer, take as long as you like";
        } else {
            int minutes = Math.max(1, Math.round(count * speed / 60f));
            text += PlainText.duration(speed) + " each  ·  about " + PlainText.count(minutes, "minute") + " in all";
        }
        summary.setText(text);
    }

    private void start() {
        Subject subject = selectedSubject();
        Integer speed = selectedSpeed();
        if (subject == null || speed == null) return;
        int wanted = countChoice.getValue() == null ? 0 : countChoice.getValue();
        SessionSpec spec = SessionSpec.single(subject.segment(wanted == 0 ? null : wanted, speed));
        String picks = subject.key() + "|" + speed + "|" + wanted;
        AsyncTask.runDb(() -> library.settings().set(PICKS_KEY, picks), () -> { },
                err -> { /* Only a convenience for next time; AsyncTask logs it. */ });
        onStartSession.accept(spec);
    }

    private PresetCard buildPresetCard(Preset preset, SessionSpec spec) {
        return new PresetCard(preset.name(), summarize(spec), preset.pinned(),
                () -> onStartSession.accept(spec),
                () -> {
                    library.presets().setPinned(preset.id(), !preset.pinned());
                    refresh();
                },
                () -> onEditPreset.accept(preset.id()),
                () -> {
                    if (Dialogs.confirmDanger("Delete preset", "Delete \"" + preset.name() + "\"?", "Delete")) {
                        library.presets().delete(preset.id());
                        refresh();
                    }
                });
    }

    private PresetCard buildQuickStartCard(String lastSessionJson) {
        SessionSpec spec = SessionSpecCodec.decode(lastSessionJson);
        PresetCard card = new PresetCard("Same as last time", summarize(spec), false,
                () -> onStartSession.accept(spec), null, null, null);
        card.accent();
        return card;
    }

    private Card buildResumeCard(SessionSnapshot snapshot) {
        String when = new SimpleDateFormat("EEE, MMM d 'at' h:mm a").format(new Date(snapshot.savedAt()));
        Label text = new Label("Image " + (snapshot.cursor() + 1) + " of " + snapshot.total() + " · "
                + summarize(snapshot.spec()) + "\nStopped " + when);
        text.getStyleClass().add("card-description");
        text.setWrapText(true);
        text.setMaxHeight(Double.MAX_VALUE);
        text.setAlignment(Pos.TOP_LEFT);
        VBox.setVgrow(text, Priority.ALWAYS);
        AppButton resume = AppButton.primary("Resume", () -> onResume.accept(snapshot)).fill().trailingIcon("arrow-right");
        AppButton discard = AppButton.icon("close", "Discard this session", () -> {
            if (!Dialogs.confirm("Discard session", "Forget this interrupted session? The practice you did is still counted.", "Discard")) return;
            AsyncTask.runDb(() -> library.settings().set(SessionSnapshot.SETTING_KEY, ""), this::refresh,
                    err -> Dialogs.error("Could not discard session", err.getMessage()));
        });
        HBox actions = new HBox(new Spacer(), discard);
        Card card = new Card("Pick up where you left off").add(text, resume, actions);
        card.accent();
        card.setSpacing(10);
        card.setPrefWidth(PresetCard.CARD_WIDTH);
        card.setMinWidth(PresetCard.CARD_WIDTH);
        card.setMaxWidth(PresetCard.CARD_WIDTH);
        card.setPrefHeight(PresetCard.CARD_HEIGHT);
        card.setMinHeight(PresetCard.CARD_HEIGHT);
        return card;
    }

    private String summarize(SessionSpec spec) {
        if (spec.segments().size() != 1) return "A session in " + spec.segments().size() + " parts";
        Segment segment = spec.segments().get(0);
        String source = switch (segment.sourceKind()) {
            case FILTER -> FilterSummary.describe(segment.filter(), id -> library.tags().get(id).map(Tag::name).orElse("?"));
            case PLAYLIST -> "from a playlist";
            case VIEW -> "from a saved view";
        };
        source = source.isEmpty() ? source : Character.toUpperCase(source.charAt(0)) + source.substring(1);
        return source + "\n" + PlainText.countAndTiming(segment);
    }
}
