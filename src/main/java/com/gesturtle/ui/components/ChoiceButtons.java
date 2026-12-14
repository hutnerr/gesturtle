package com.gesturtle.ui.components;

import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * A wrapping set of buttons for picking one value from a fixed list, with an
 * optional "Custom…" button that asks for any other value.
 *
 * This takes the place of dropdowns for built-in choices like a picture count
 * or a time. A dropdown hides the options until it's opened and shows only one
 * afterwards, so comparing "30 sec" with "2 min" takes two clicks. Buttons put
 * every option and the current one on screen at once. Unlike
 * SegmentedControl, the buttons wrap onto a second line, so a list of eight
 * or nine options still fits a narrow card. A custom value gets a button of
 * its own just before "Custom…", so what's selected is always visible as a
 * button.
 */
public class ChoiceButtons<T> extends FlowPane {
    private final ToggleGroup group = new ToggleGroup();
    private final Map<T, ToggleButton> buttons = new LinkedHashMap<>();
    private final ObjectProperty<T> value = new SimpleObjectProperty<>();
    private ToggleButton customButton;
    private ToggleButton customValueButton;
    private Function<T, String> customLabel;

    public ChoiceButtons() {
        super(8, 8);
        getStyleClass().add("choice-buttons");
        group.selectedToggleProperty().addListener((o, previous, now) -> {
            if (now == null) {
                // Exactly one is always selected; clicking the selected one again keeps it.
                if (previous != null) group.selectToggle(previous);
                return;
            }
            if (now == customButton) return;
            @SuppressWarnings("unchecked")
            T picked = (T) now.getUserData();
            value.set(picked);
        });
        value.addListener((o, a, b) -> select(b));
    }

    public ChoiceButtons<T> option(T optionValue, String label) {
        ToggleButton button = button(label);
        button.setUserData(optionValue);
        buttons.put(optionValue, button);
        getChildren().add(customButton == null ? getChildren().size() : getChildren().indexOf(customButton), button);
        if (value.get() == null) value.set(optionValue);
        return this;
    }

    /**
     * Adds a last "Custom…" button. Clicking it runs ask (typically a prompt
     * dialog); an answer becomes the value and gets its own button labelled
     * by labelFor, and no answer leaves the previous choice selected.
     */
    public ChoiceButtons<T> custom(Supplier<Optional<T>> ask, Function<T, String> labelFor) {
        customLabel = labelFor;
        customButton = button("Custom…");
        // Quiet: it opens a dialog a moment later, which has its own sound; a click first made two.
        customButton.getStyleClass().add(com.gesturtle.ui.common.UiSounds.QUIET);
        customButton.setOnAction(e -> {
            T before = value.get();
            // Later, so the dialog doesn't open in the middle of the click.
            Platform.runLater(() -> {
                Optional<T> answer = ask.get();
                if (answer.isPresent()) value.set(answer.get());
                select(answer.orElse(before));
            });
        });
        getChildren().add(customButton);
        return this;
    }

    private ToggleButton button(String label) {
        ToggleButton button = new ToggleButton(label);
        // Only our own class: modena's toggle-button look would fight the chip style.
        button.getStyleClass().setAll("choice-chip");
        button.setToggleGroup(group);
        button.setMinWidth(USE_PREF_SIZE);
        com.gesturtle.ui.common.Motion.pressFeedback(button);
        return button;
    }

    /** Selects the value's button, first making a custom one for a value that isn't in the list. */
    private void select(T target) {
        if (target == null) return;
        ToggleButton button = buttons.get(target);
        if (button == null && customLabel != null) {
            if (customValueButton == null) {
                customValueButton = button("");
                getChildren().add(getChildren().indexOf(customButton), customValueButton);
            }
            customValueButton.setText(customLabel.apply(target));
            customValueButton.setUserData(target);
            button = customValueButton;
        }
        if (button != null && group.getSelectedToggle() != button) group.selectToggle(button);
    }

    public T getValue() {
        return value.get();
    }

    public void setValue(T newValue) {
        value.set(newValue);
        select(newValue);
    }

    /** Runs whenever the value changes. */
    public ChoiceButtons<T> onChange(Consumer<T> listener) {
        value.addListener((o, a, b) -> listener.accept(b));
        return this;
    }
}
