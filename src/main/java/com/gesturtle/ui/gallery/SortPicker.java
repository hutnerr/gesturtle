package com.gesturtle.ui.gallery;

import com.gesturtle.model.SortOrder;
import com.gesturtle.ui.components.ChoiceButtons;
import com.gesturtle.ui.components.SegmentedControl;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

/**
 * The Gallery's sort control: what to sort by, as buttons, plus which way, as
 * a two-option switch beside them.
 *
 * Every sort order but Random comes in a pair (newest/oldest, A–Z/Z–A), and
 * a button for each of them made the row twice as long as the real choice
 * ("by what?"). The direction's two options are named for the field, like
 * "Newest first" or "Most first", rather than "ascending", which only
 * people who write queries think in.
 */
class SortPicker extends HBox {
    /** A thing to sort by: its first order is the default direction, second the reverse (null for Random). */
    private enum Field {
        ADDED("Date added", SortOrder.NEWEST, "Newest first", SortOrder.OLDEST, "Oldest first"),
        NAME("Name", SortOrder.NAME, "A–Z", SortOrder.NAME_DESC, "Z–A"),
        LAST_PRACTICED("Last practiced", SortOrder.RECENTLY_PRACTICED, "Most recent first",
                SortOrder.LEAST_RECENTLY_PRACTICED, "Longest ago first"),
        TIMES_PRACTICED("Times practiced", SortOrder.MOST_PRACTICED, "Most first", SortOrder.LEAST_PRACTICED, "Least first"),
        SIZE("File size", SortOrder.LARGEST, "Largest first", SortOrder.SMALLEST, "Smallest first"),
        RANDOM("Random", SortOrder.RANDOM, null, null, null);

        final String label;
        final SortOrder first;
        final String firstLabel;
        final SortOrder second;
        final String secondLabel;

        Field(String label, SortOrder first, String firstLabel, SortOrder second, String secondLabel) {
            this.label = label;
            this.first = first;
            this.firstLabel = firstLabel;
            this.second = second;
            this.secondLabel = secondLabel;
        }

        static Field of(SortOrder order) {
            for (Field field : values()) {
                if (field.first == order || field.second == order) return field;
            }
            return ADDED;
        }
    }

    private final ChoiceButtons<Field> fieldChoice = new ChoiceButtons<>();
    /** Rebuilt for each field, since its two labels depend on the field. */
    private SegmentedControl<SortOrder> directionChoice;
    private final HBox directionSlot = new HBox();
    private SortOrder value;
    private Consumer<SortOrder> onChange = order -> { };

    SortPicker(SortOrder initial) {
        super(12);
        setAlignment(Pos.TOP_LEFT);
        value = initial;
        for (Field field : Field.values()) fieldChoice.option(field, field.label);
        fieldChoice.setValue(Field.of(initial));
        fieldChoice.onChange(field -> {
            if (field == null || Field.of(value) == field) return;
            // A new field starts in its natural direction (newest, A–Z, most).
            set(field.first);
            showDirection(field);
        });
        showDirection(Field.of(initial));

        Label label = new Label("Sort by");
        label.getStyleClass().add("muted-label");
        label.setMinWidth(USE_PREF_SIZE);
        // Direction on its own line under the field buttons: beside them it took the width they need to
        // sit in one row, and for Random (no direction) the line simply goes away.
        directionSlot.setAlignment(Pos.CENTER_LEFT);
        directionSlot.managedProperty().bind(directionSlot.visibleProperty());
        VBox stack = new VBox(10, fieldChoice, directionSlot);
        HBox.setHgrow(stack, Priority.ALWAYS);
        label.setPadding(new javafx.geometry.Insets(6, 0, 0, 0));
        getChildren().addAll(label, stack);
    }

    private void showDirection(Field field) {
        if (field.second == null) {
            directionChoice = null;
            directionSlot.getChildren().clear();
            directionSlot.setVisible(false);
            return;
        }
        directionChoice = new SegmentedControl<SortOrder>()
                .option(field.first, field.firstLabel, "arrow-down")
                .option(field.second, field.secondLabel, "arrow-up");
        directionChoice.setValue(value == field.second ? field.second : field.first);
        directionChoice.onChange(this::set);
        directionSlot.getChildren().setAll(directionChoice);
        directionSlot.setVisible(true);
    }

    private void set(SortOrder order) {
        if (order == null || order == value) return;
        value = order;
        onChange.accept(order);
    }

    void setOnChange(Consumer<SortOrder> listener) {
        onChange = listener;
    }
}
