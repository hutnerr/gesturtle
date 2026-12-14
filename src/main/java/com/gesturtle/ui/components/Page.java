package com.gesturtle.ui.components;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * The scaffold every top-level screen sits in: a header (title, optional
 * subtitle, right-aligned actions) over a body, with the same margins
 * everywhere. Two body modes:
 * <ul>
 *   <li>{@link #setBody(Node)}: the node fills the remaining space (tables,
 *       trees, image grids that scroll themselves).</li>
 *   <li>{@link #setScrollingBody(Node...)}: stacked content in a vertically
 *       scrolling column, capped at a readable width (forms, card lists).</li>
 * </ul>
 */
public class Page extends BorderPane {
    public static final double GUTTER = 40;
    private static final double READABLE_WIDTH = 960;

    private final Label title = new Label();
    private final Label subtitle = new Label();
    private final HBox actions = new HBox(10);

    public Page(String titleText) {
        getStyleClass().add("page");
        Topography.behind(this, "page");

        title.setText(titleText);
        title.getStyleClass().add("page-title");
        subtitle.getStyleClass().add("page-subtitle");
        subtitle.setWrapText(true);
        setSubtitle(null);

        VBox titles = new VBox(4, title, subtitle);
        actions.setAlignment(Pos.CENTER_RIGHT);
        Header header = new Header(titles, actions);
        header.getStyleClass().add("page-header");
        header.setPadding(new Insets(36, GUTTER, 24, GUTTER));
        setTop(header);
    }

    public void setTitle(String text) {
        title.setText(text);
    }

    /** Null or blank hides the subtitle line entirely. */
    public void setSubtitle(String text) {
        boolean show = text != null && !text.isBlank();
        subtitle.setText(show ? text : "");
        subtitle.setVisible(show);
        subtitle.setManaged(show);
    }

    public void setActions(Node... nodes) {
        actions.getChildren().setAll(nodes);
    }

    /** Body that fills the remaining space, inset by the page gutter. */
    public void setBody(Node body) {
        BorderPane.setMargin(body, new Insets(0, GUTTER, GUTTER, GUTTER));
        setCenter(body);
    }

    /** Body as a scrolling column of stacked sections. Returns the column so callers can add to it later. */
    public VBox setScrollingBody(Node... sections) {
        return setScrollingBody(true, sections);
    }

    /**
     * capWidth false lets the column fill the page, for forms with wide
     * rows (the Practice setup's condition builder) that would otherwise sit
     * in the left part of a large window.
     */
    public VBox setScrollingBody(boolean capWidth, Node... sections) {
        VBox column = new VBox(20, sections);
        column.setMaxWidth(capWidth ? READABLE_WIDTH : Double.MAX_VALUE);
        column.setPadding(new Insets(0, GUTTER, GUTTER, GUTTER));
        ScrollPane scroll = new ScrollPane(column);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("page-scroll");
        com.gesturtle.ui.common.SmoothScroll.install(scroll, 2);
        setCenter(scroll);
        return column;
    }

    /**
     * Title on the left and actions on the right, or the actions on a line
     * of their own under the title when the page is too narrow for both.
     * Side by side in an HBox, a narrow window squeezed the title into a
     * column a word or two wide (and its text into "…") rather than give up
     * any of the buttons' width.
     */
    private static final class Header extends Region {
        private static final double GAP = 16;
        private static final double ROW_GAP = 14;
        /** The least width the subtitle should keep beside the actions before they move under it. */
        private static final double MIN_SUBTITLE_WIDTH = 320;

        private final VBox titles;
        private final HBox actions;

        Header(VBox titles, HBox actions) {
            this.titles = titles;
            this.actions = actions;
            getChildren().addAll(titles, actions);
        }

        @Override
        public javafx.geometry.Orientation getContentBias() {
            return javafx.geometry.Orientation.HORIZONTAL;
        }

        /** Whether the title and actions fit side by side in this much content width. */
        private boolean sideBySide(double contentWidth) {
            if (actions.getChildren().isEmpty()) return true;
            double titleNeeded = titles.getChildren().get(0).prefWidth(-1);
            javafx.scene.Node subtitle = titles.getChildren().get(1);
            if (subtitle.isManaged()) titleNeeded = Math.max(titleNeeded, Math.min(subtitle.prefWidth(-1), MIN_SUBTITLE_WIDTH));
            return titleNeeded + GAP + actions.prefWidth(-1) <= contentWidth;
        }

        @Override
        protected double computePrefWidth(double height) {
            Insets in = getInsets();
            return in.getLeft() + titles.prefWidth(-1) + GAP + actions.prefWidth(-1) + in.getRight();
        }

        @Override
        protected double computeMinWidth(double height) {
            Insets in = getInsets();
            return in.getLeft() + Math.max(titles.minWidth(-1), actions.minWidth(-1)) + in.getRight();
        }

        @Override
        protected double computePrefHeight(double width) {
            Insets in = getInsets();
            double content = (width < 0 ? computePrefWidth(-1) : width) - in.getLeft() - in.getRight();
            double actionsHeight = actions.getChildren().isEmpty() ? 0 : actions.prefHeight(-1);
            if (sideBySide(content)) {
                double titleWidth = Math.max(0, content - (actions.getChildren().isEmpty() ? 0 : GAP + actions.prefWidth(-1)));
                return in.getTop() + Math.max(titles.prefHeight(titleWidth), actionsHeight) + in.getBottom();
            }
            return in.getTop() + titles.prefHeight(content) + ROW_GAP + actionsHeight + in.getBottom();
        }

        @Override
        protected void layoutChildren() {
            Insets in = getInsets();
            double x = in.getLeft();
            double y = in.getTop();
            double content = getWidth() - in.getLeft() - in.getRight();
            double actionsWidth = Math.min(actions.prefWidth(-1), content);
            double actionsHeight = actions.prefHeight(-1);
            if (sideBySide(content)) {
                double titleWidth = Math.max(0, content - (actions.getChildren().isEmpty() ? 0 : GAP + actionsWidth));
                double titleHeight = titles.prefHeight(titleWidth);
                double rowHeight = Math.max(titleHeight, actionsHeight);
                titles.resizeRelocate(x, y + (rowHeight - titleHeight) / 2, titleWidth, titleHeight);
                actions.resizeRelocate(x + content - actionsWidth, y + (rowHeight - actionsHeight) / 2, actionsWidth, actionsHeight);
            } else {
                double titleHeight = titles.prefHeight(content);
                titles.resizeRelocate(x, y, content, titleHeight);
                actions.resizeRelocate(x, y + titleHeight + ROW_GAP, actionsWidth, actionsHeight);
            }
        }
    }
}
