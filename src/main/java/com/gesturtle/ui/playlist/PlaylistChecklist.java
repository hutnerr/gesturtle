package com.gesturtle.ui.playlist;

import com.gesturtle.library.LibraryService;
import com.gesturtle.model.Playlist;
import com.gesturtle.ui.common.Dialogs;
import com.gesturtle.ui.components.AppButton;
import com.gesturtle.ui.components.Card;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Pos;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Every playlist with a checkbox, for the side panels that tag one image at a
 * time: the import preview (the playlists the file will be added to on
 * import) and the Gallery viewer's edit mode (the playlists the image is in).
 * Like TagPicker's setOnChange, it reports each tick as it happens rather
 * than on OK, and a playlist created from its field starts ticked.
 *
 * Each playlist's tick is a property the row's box binds to, like the tag
 * tree's CheckBoxTreeItems, so setting the state (once per image as the
 * viewer steps through) updates the boxes in place. It used to call
 * ListView.refresh(), which rebuilds every cell: the box just clicked was
 * swapped out from under the mouse and focus, and could linger as a stale
 * "ghost" tick on the next image.
 */
public final class PlaylistChecklist extends VBox {
    private final LibraryService library;
    private final ListView<Playlist> list = new ListView<>();
    private final TextField newPlaylistField = new TextField();
    private final Map<Integer, BooleanProperty> ticks = new HashMap<>();
    private Runnable onChange;

    public PlaylistChecklist(LibraryService library, String headingText) {
        this.library = library;
        setSpacing(12);

        Label heading = new Label(headingText);
        heading.getStyleClass().add("muted-label");

        list.setCellFactory(lv -> new CheckCell());
        list.setPlaceholder(new Label("No playlists yet"));
        list.setPrefHeight(160);
        Card listCard = new Card().flush().add(list);
        VBox.setVgrow(listCard, Priority.ALWAYS);
        VBox.setVgrow(list, Priority.ALWAYS);

        newPlaylistField.setPromptText("New playlist");
        newPlaylistField.setOnAction(e -> createPlaylist());
        HBox.setHgrow(newPlaylistField, Priority.ALWAYS);
        HBox addRow = new HBox(8, newPlaylistField, AppButton.secondary("Add", this::createPlaylist).icon("plus"));
        addRow.setAlignment(Pos.CENTER_LEFT);

        getChildren().addAll(heading, listCard, addRow);
        reload();
    }

    public void setOnChange(Runnable onChange) {
        this.onChange = onChange;
    }

    /** Picks up playlists created or renamed elsewhere since this was built. */
    public void reload() {
        list.getItems().setAll(library.playlists().listAll());
        // Forget deleted playlists so checked() never reports one.
        Set<Integer> live = new java.util.HashSet<>();
        for (Playlist p : list.getItems()) live.add(p.id());
        ticks.keySet().retainAll(live);
    }

    private BooleanProperty tick(int playlistId) {
        return ticks.computeIfAbsent(playlistId, id -> new SimpleBooleanProperty(false));
    }

    /** The caller setting the state, so onChange isn't called. */
    public void setChecked(Set<Integer> playlistIds) {
        ticks.forEach((id, tick) -> tick.set(playlistIds.contains(id)));
        for (int id : playlistIds) tick(id).set(true);
    }

    public Set<Integer> checked() {
        Set<Integer> ids = new LinkedHashSet<>();
        ticks.forEach((id, tick) -> {
            if (tick.get()) ids.add(id);
        });
        return Set.copyOf(ids);
    }

    private void createPlaylist() {
        String name = newPlaylistField.getText() == null ? "" : newPlaylistField.getText().trim();
        if (name.isEmpty()) return;
        try {
            int id = library.playlists().create(name);
            newPlaylistField.clear();
            reload();
            tick(id).set(true);
            if (onChange != null) onChange.run();
        } catch (RuntimeException ex) {
            Dialogs.error("Could not create playlist", ex.getMessage());
        }
    }

    /** The whole row toggles, not just the box, like the tag tree's rows. */
    private final class CheckCell extends ListCell<Playlist> {
        private final CheckBox box = new CheckBox();
        private BooleanProperty bound;

        CheckCell() {
            // The binding has already stored the tick by the time the action fires.
            box.setOnAction(e -> {
                if (getItem() != null && onChange != null) onChange.run();
            });
            setOnMouseClicked(e -> {
                if (getItem() == null || e.getButton() != javafx.scene.input.MouseButton.PRIMARY
                        || e.getTarget() == box || box.isHover()) return;
                // fire() rather than setting it, so it's a click like one on the box: it makes the interface sound.
                box.fire();
            });
        }

        @Override
        protected void updateItem(Playlist playlist, boolean empty) {
            super.updateItem(playlist, empty);
            // Cells are recycled across rows; drop the old row's binding or one box drives two playlists.
            if (bound != null) {
                box.selectedProperty().unbindBidirectional(bound);
                bound = null;
            }
            if (empty || playlist == null) {
                setGraphic(null);
                setText(null);
                return;
            }
            box.setText(playlist.name());
            bound = tick(playlist.id());
            box.selectedProperty().bindBidirectional(bound);
            setText(null);
            setGraphic(box);
        }
    }
}
