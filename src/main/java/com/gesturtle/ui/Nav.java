package com.gesturtle.ui;

import com.gesturtle.ui.common.Motion;
import com.gesturtle.ui.components.Icon;
import com.gesturtle.ui.components.Logo;
import com.gesturtle.ui.components.SlidingHighlight;
import com.gesturtle.ui.components.Topography;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The app's left-hand navigation sidebar: one toggle button per top-level
 * section, with footer pages (Settings, Help) pinned to the bottom below a
 * growing spacer.
 *
 * It can collapse to a narrow icon-only rail. Reference images are mostly
 * portrait and screens mostly wide, so width is the dimension pages can spare
 * least; the rail gives most of the sidebar's width back without spending any
 * height the way a top bar would.
 *
 * Collapsing changes nothing about the buttons themselves: no padding, content
 * display or font change, since any of those shifts them by a pixel or two and
 * the list visibly twitches. The rail is just exactly wide enough that the
 * buttons' usual padding centers their icons, and the clip hides the labels.
 *
 * The page follows the width every frame rather than jumping at either end, so
 * grids have to take a continuous resize well (TileGrid glides its tiles when
 * the column count changes).
 */
public class Nav extends VBox {
    private static final double EXPANDED_WIDTH = 248;
    /**
     * Twice the icon's center (14 sidebar padding + 16 button padding + half the 20px icon), so the
     * icons sit centered without the buttons changing.
     */
    private static final double COLLAPSED_WIDTH = 80;
    /** The logo is 56px wide; centered on the rail it starts 2px left of the sidebar's 14px padding. */
    private static final double COLLAPSED_BRAND_X = -2;
    private static final double EXPANDED_BRAND_X = 16;
    private static final Duration RESIZE = Duration.millis(220);

    private final ToggleGroup group = new ToggleGroup();
    private final Map<String, ToggleButton> buttons = new LinkedHashMap<>();
    /** Every labeled button, for switching labels and tooltips together. */
    private final List<Labeled> items = new ArrayList<>();
    private final Region spacer = new Region();
    private final SlidingHighlight highlight;
    private final HBox brand;
    private final Button collapseButton;
    private final DoubleProperty width = new SimpleDoubleProperty(EXPANDED_WIDTH);
    private Timeline resize;
    private boolean collapsed;
    private Consumer<Boolean> onCollapsedChanged = c -> { };

    public Nav() {
        getStyleClass().add("nav");
        setSpacing(4);
        setPadding(new Insets(28, 14, 20, 14));
        highlight = new SlidingHighlight(this, "nav-indicator");
        Topography.behind(this, "nav");

        Logo mark = new Logo(2);
        Label title = new Label("Gesturtle");
        title.getStyleClass().add("nav-title");
        title.setMinWidth(0);
        title.setTextOverrun(OverrunStyle.CLIP);
        brand = new HBox(12, mark, title);
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.setPadding(new Insets(0, 16, 28, 0));
        getChildren().add(brand);

        VBox.setVgrow(spacer, Priority.ALWAYS);
        getChildren().add(spacer);

        collapseButton = new Button("Collapse", navIcon("chevron-left"));
        collapseButton.getStyleClass().addAll("nav-item", "nav-collapse");
        collapseButton.setMaxWidth(Double.MAX_VALUE);
        collapseButton.setFocusTraversable(false);
        Motion.pressFeedback(collapseButton);
        collapseButton.setOnAction(e -> {
            setCollapsed(!collapsed, true);
            onCollapsedChanged.accept(collapsed);
        });
        prepare(collapseButton);
        getChildren().add(collapseButton);

        // Everything that depends on the width follows this one property, so the animation only drives it.
        Rectangle clip = new Rectangle();
        clip.heightProperty().bind(heightProperty());
        clip.widthProperty().bind(widthProperty());
        setClip(clip);
        width.subscribe(w -> {
            double value = w.doubleValue();
            setMinWidth(value);
            setPrefWidth(value);
            setMaxWidth(value);
            // The logo slides from its expanded inset to the rail's center along with the width.
            // A translate rather than padding, since the centered position is left of the padding.
            double t = Math.max(0, Math.min(1, (value - COLLAPSED_WIDTH) / (EXPANDED_WIDTH - COLLAPSED_WIDTH)));
            brand.setTranslateX(COLLAPSED_BRAND_X + t * (EXPANDED_BRAND_X - COLLAPSED_BRAND_X));
        });
    }

    public void addItem(String key, String label, String icon, Consumer<String> onSelect) {
        getChildren().add(getChildren().indexOf(spacer), toggle(key, label, icon, onSelect));
    }

    /** Adds a page, same as addItem, but pinned below the spacer (e.g. Settings, grouped with Help). */
    public void addFooterItem(String key, String label, String icon, Consumer<String> onSelect) {
        getChildren().add(getChildren().indexOf(collapseButton), toggle(key, label, icon, onSelect));
    }

    private ToggleButton toggle(String key, String label, String icon, Consumer<String> onSelect) {
        ToggleButton button = new ToggleButton(label, navIcon(icon));
        button.setToggleGroup(group);
        button.setMaxWidth(Double.MAX_VALUE);
        button.getStyleClass().add("nav-item");
        Motion.pressFeedback(button);
        button.setOnAction(e -> onSelect.accept(key));
        buttons.put(key, button);
        prepare(button);
        return button;
    }

    /** Lets the VBox squeeze a button below its label's width, clipping the label instead of eliding it. */
    private void prepare(Labeled button) {
        button.setMinWidth(0);
        button.setTextOverrun(OverrunStyle.CLIP);
        items.add(button);
        applyTooltip(button, collapsed);
    }

    /** Called with the new state when the user collapses or expands the sidebar (not for setCollapsed calls). */
    public void setOnCollapsedChanged(Consumer<Boolean> listener) {
        onCollapsedChanged = listener;
    }

    public boolean isCollapsed() {
        return collapsed;
    }

    public void setCollapsed(boolean collapse, boolean animate) {
        if (collapse == collapsed && resize == null) return;
        collapsed = collapse;
        if (resize != null) resize.stop();
        resize = null;
        collapseButton.setGraphic(navIcon(collapse ? "chevron-right" : "chevron-left"));
        // Change the label only while it's clipped away: at once when expanding, afterwards when collapsing.
        if (!collapse || !animate || getScene() == null) collapseButton.setText(collapse ? "Expand" : "Collapse");

        for (Labeled item : items) applyTooltip(item, collapse);

        double target = collapse ? COLLAPSED_WIDTH : EXPANDED_WIDTH;
        if (!animate || getScene() == null) {
            width.set(target);
            return;
        }
        resize = new Timeline(new KeyFrame(RESIZE, new KeyValue(width, target, Motion.EASE_OUT)));
        resize.setOnFinished(e -> {
            resize = null;
            if (collapsed) {
                collapseButton.setText("Expand");
                collapseButton.setTooltip(new Tooltip("Expand"));
            }
        });
        resize.play();
    }

    /** On the rail the labels are clipped away, so tooltips stand in for them. */
    private static void applyTooltip(Labeled item, boolean rail) {
        item.setTooltip(rail ? new Tooltip(item.getText()) : null);
    }

    @Override
    protected void layoutChildren() {
        super.layoutChildren();
        highlight.layout();
    }

    private static Icon navIcon(String name) {
        return new Icon(name, 20);
    }

    public void select(String key) {
        ToggleButton button = buttons.get(key);
        if (button != null) {
            group.selectToggle(button);
            highlight.moveTo(button);
        }
    }
}
