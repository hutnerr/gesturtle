package com.gesturtle.ui.home;

import com.gesturtle.ui.common.Dialogs;
import com.gesturtle.ui.components.AppButton;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Home's "Choose subjects" panel: a checkbox per tag and playlist, saying
 * which ones get a card in "What do you want to draw?".
 *
 * It stores what's hidden, not what's shown, so a tag or playlist made later
 * shows up on Home without a trip here. A library with dozens of tags would
 * otherwise fill Home with subjects nobody draws from (group tags, one-off
 * sorting tags), and this lets each person trim it to the handful they use.
 */
public final class HomeSubjectsDialog {
    /** One checkbox: key is the subject's id on Home, group the heading it sits under. */
    public record Item(String key, String label, String group) {
    }

    private HomeSubjectsDialog() {
    }

    /** The new set of hidden keys, or empty if cancelled. */
    public static Optional<Set<String>> show(List<Item> items, Set<String> hidden) {
        ButtonType save = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Choose subjects");
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, save);

        Map<String, CheckBox> boxes = new LinkedHashMap<>();
        VBox list = new VBox(6);
        String group = null;
        for (Item item : items) {
            if (!item.group().equals(group)) {
                group = item.group();
                Label heading = new Label(group);
                heading.getStyleClass().add("form-label");
                VBox.setMargin(heading, new Insets(list.getChildren().isEmpty() ? 0 : 12, 0, 2, 0));
                list.getChildren().add(heading);
            }
            CheckBox box = new CheckBox(item.label());
            box.setSelected(!hidden.contains(item.key()));
            boxes.put(item.key(), box);
            list.getChildren().add(box);
        }
        if (items.isEmpty()) list.getChildren().add(new Label("No tags or playlists with pictures yet."));

        ScrollPane scroll = new ScrollPane(list);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(Math.min(420, 30 * (items.size() + 3)));
        scroll.getStyleClass().add("page-scroll");

        Label intro = new Label("Pick which tags and playlists appear on Home. Everything stays in your library either way.");
        intro.getStyleClass().add("body-text");
        intro.setWrapText(true);
        HBox bulk = new HBox(8,
                AppButton.ghost("Show all", () -> boxes.values().forEach(b -> b.setSelected(true))).small(),
                AppButton.ghost("Hide all", () -> boxes.values().forEach(b -> b.setSelected(false))).small());
        VBox content = new VBox(14, intro, bulk, scroll);
        content.setPrefWidth(440);
        dialog.getDialogPane().setContent(content);
        Dialogs.prepare(dialog);

        if (dialog.showAndWait().orElse(ButtonType.CANCEL) != save) return Optional.empty();
        return Optional.of(boxes.entrySet().stream()
                .filter(e -> !e.getValue().isSelected())
                .map(Map.Entry::getKey)
                .collect(Collectors.toCollection(java.util.TreeSet::new)));
    }
}
