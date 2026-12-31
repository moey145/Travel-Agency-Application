package travelagency.ui;

import java.util.ArrayList;
import java.util.List;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.util.Duration;

/**
 * A small column chart of one measure. The highest and the latest value are written above their
 * columns; pointing at a column shows its value.
 */
public final class BarChart extends Pane {

    private static final double MAX_BAR_WIDTH = 24;
    private static final double LABEL_HEIGHT = 20;

    /**
     * One column.
     *
     * @param description the full value, for example "3 trips in January 2027"
     */
    record Bar(String label, double value, String valueText, String description) {
    }

    /** The column drawn for a bar, and the area that responds to the pointer. */
    private record Column(Bar bar, Region area, Region mark, Label label, Label value) {
    }

    private final List<Column> columns = new ArrayList<>();
    private final Region baseline = new Region();

    public BarChart() {
        baseline.getStyleClass().add("chart-baseline");
        setMinHeight(110);
        setPrefHeight(150);
    }

    void setBars(List<Bar> bars) {
        columns.clear();
        getChildren().setAll(baseline);
        double highest = bars.stream().mapToDouble(Bar::value).max().orElse(0);
        boolean labelledHighest = false;
        for (int i = 0; i < bars.size(); i++) {
            Bar bar = bars.get(i);
            boolean isHighest = !labelledHighest && bar.value() == highest;
            labelledHighest |= isHighest;
            boolean isLatest = i == bars.size() - 1;

            Region area = new Region();
            area.getStyleClass().add("chart-area");
            area.setAccessibleText(bar.description());
            Tooltip tooltip = new Tooltip(bar.description());
            tooltip.setShowDelay(Duration.millis(100));
            Tooltip.install(area, tooltip);
            Region mark = new Region();
            mark.getStyleClass().add("chart-bar");
            mark.setMouseTransparent(true);
            Label label = Ui.label(bar.label(), "chart-label");
            label.setMouseTransparent(true);
            Label value = Ui.label(bar.valueText(), "chart-value");
            value.setMouseTransparent(true);
            value.setVisible(bar.value() > 0 && (isHighest || isLatest));

            columns.add(new Column(bar, area, mark, label, value));
            getChildren().addAll(area, mark, label, value);
        }
        requestLayout();
    }

    @Override
    protected void layoutChildren() {
        if (columns.isEmpty()) {
            return;
        }
        double slot = getWidth() / columns.size();
        double bottom = getHeight() - LABEL_HEIGHT;
        double tallest = bottom - LABEL_HEIGHT;
        double highest = Math.max(1, columns.stream().mapToDouble(column -> column.bar().value()).max().orElse(1));
        double barWidth = Math.min(MAX_BAR_WIDTH, slot * 0.6);
        for (int i = 0; i < columns.size(); i++) {
            Column column = columns.get(i);
            double left = i * slot;
            double height = column.bar().value() == 0 ? 0 : Math.max(2, column.bar().value() / highest * tallest);
            column.area().resizeRelocate(left, 0, slot, getHeight());
            column.mark().resizeRelocate(left + (slot - barWidth) / 2, bottom - height, barWidth, height);
            centre(column.label(), left, slot, bottom + 2);
            centre(column.value(), left, slot, bottom - height - LABEL_HEIGHT + 1);
        }
        baseline.resizeRelocate(0, bottom, getWidth(), 1);
    }

    private static void centre(Label label, double left, double slot, double top) {
        double width = label.prefWidth(-1);
        label.resizeRelocate(left + (slot - width) / 2, top, width, label.prefHeight(-1));
    }
}
