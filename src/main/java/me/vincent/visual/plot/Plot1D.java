package me.vincent.visual.plot;

import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.util.Duration;
import me.vincent.visual.model.AxisConfig;
import me.vincent.visual.model.Scale;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Class for 1D plotting of a horizonal number axis.
 */
public final class Plot1D extends Plottable {
    private static final List<Color> PALETTE = List.of(
            Color.web("#2563eb"),
            Color.web("#10b981"),
            Color.web("#f59e0b"),
            Color.web("#ef4444"),
            Color.web("#7c3aed"),
            Color.web("#14b8a6")
    );
    private Node node = null;
    private final Map<String, Color> datasetColors = new LinkedHashMap<>();
    private Pane axisPane;
    private Text titleText;

    public Plot1D(String title, LinkedHashMap<String, AxisConfig> axes, Map<String, Number[][]> datasets) {
        super(title, axes, datasets);
        ensureColors(datasets);
    }


    public static Plot1D of(String title, LinkedHashMap<String, AxisConfig> axes, Map<String, Number[][]> datasets) {
        return new Plot1D(title, axes, datasets);
    }


    @Override
    public void applyDatasets(Map<String, Number[][]> datasets) {
        this.datasets = Map.copyOf(datasets);
        ensureColors(datasets);
        rerender();
    }

    @Override
    public Node plottingNode() {
        if (node == null) {
            node = buildNode();
        }
        return node;
    }

    private Node buildNode() {
        VBox root = new VBox(8);
        root.setAlignment(Pos.TOP_LEFT);
        root.setPadding(new Insets(12));

        titleText = new Text(title());
        titleText.setFont(Font.font("Helvetica", FontWeight.BOLD, 14));

        axisPane = new Pane();
        axisPane.setMinHeight(120);
        axisPane.setPrefHeight(160);
        axisPane.setPrefWidth(420);
        axisPane.prefWidthProperty().bind(root.widthProperty());
        axisPane.prefHeightProperty().bind(Bindings.max(120, root.heightProperty().subtract(32)));

        root.getChildren().setAll(titleText, axisPane);

        root.widthProperty().addListener((obs, oldV, newV) -> rerender());
        root.heightProperty().addListener((obs, oldV, newV) -> rerender());

        rerender(root);
        return root;
    }

    private void rerender() {
        if (node instanceof VBox root) {
            rerender(root);
        }
    }

    private void rerender(VBox root) {
        validateAxes();
        if (axisPane == null) {
            axisPane = new Pane();
            root.getChildren().add(axisPane);
        }
        axisPane.getChildren().clear();
        if (titleText != null) {
            titleText.setText(title());
        }

        Map.Entry<String, AxisConfig> axisEntry = axes().entrySet().iterator().next();
        String axisName = axisEntry.getKey();
        AxisConfig axisConfig = axisEntry.getValue();

        List<Double> values = datasets().values().stream()
                .flatMap(points -> Arrays.stream(points).map(p -> p[0].doubleValue()))
                .toList();

        double dataMin = values.stream().mapToDouble(Double::doubleValue).min().orElse(0d);
        double dataMax = values.stream().mapToDouble(Double::doubleValue).max().orElse(1d);

        Scale preferredScale = axisConfig.scale().orElse(Scale.LINEAR);

        double floor;
        double ceiling;
        if (preferredScale == Scale.LOG_2 || preferredScale == Scale.LOG_10) {
            double minPositive = values.stream().filter(v -> v > 0).mapToDouble(Double::doubleValue).min()
                    .orElseThrow(() -> new IllegalStateException("Log scale requires positive data points"));
            double maxPositive = values.stream().filter(v -> v > 0).mapToDouble(Double::doubleValue).max()
                    .orElseThrow(() -> new IllegalStateException("Log scale requires positive data points"));
            floor = axisConfig.floor().map(Number::doubleValue).orElse(minPositive);
            ceiling = axisConfig.ceiling().map(Number::doubleValue).orElse(maxPositive);
            if (floor <= 0 || ceiling <= 0) {
                throw new IllegalStateException("Log scale requires positive axis bounds");
            }
        } else {
            floor = axisConfig.floor().map(Number::doubleValue).orElse(dataMin);
            ceiling = axisConfig.ceiling().map(Number::doubleValue).orElse(dataMax);
        }

        if (Double.compare(floor, ceiling) == 0) {
            ceiling = floor + 1d;
        }
        Scale scale = preferredScale;

        double scaledFloor = scaleValue(floor, scale);
        double scaledCeiling = scaleValue(ceiling, scale);
        double scaledRange = scaledCeiling - scaledFloor;
        if (scaledRange == 0) {
            scaledRange = 1d;
        }

        double fallbackWidth = Math.max(axisPane.prefWidth(-1), 420);
        double width = axisPane.getWidth() > 0 ? axisPane.getWidth() : Math.max(root.getWidth(), fallbackWidth);
        double height = axisPane.getHeight() > 0 ? axisPane.getHeight() : axisPane.prefHeight(-1);
        double paddingStart = 36;
        double paddingEnd = 16;
        double axisLength = Math.max(60, width - paddingStart - paddingEnd);
        double axisY = Math.max(30, height / 2d);

        Line axisLine = new Line(paddingStart, axisY, paddingStart + axisLength, axisY);
        axisLine.setStroke(Color.web("#1f2937"));
        axisLine.setStrokeWidth(1.5);
        axisPane.getChildren().add(axisLine);

        drawTicks(axisPane, paddingStart, axisLength, axisY, scaledFloor, scaledRange, scale, floor, ceiling);
        drawDatasets(axisPane, paddingStart, axisLength, axisY, scaledFloor, scaledRange, scale, axisName);

        axisConfig.label().or(() -> Optional.of(axisName)).ifPresent(label -> {
            Text axisLabel = new Text(label);
            axisLabel.setFont(Font.font("Helvetica", FontWeight.NORMAL, 12));
            axisLabel.setY(axisY - 16);
            axisLabel.setX(paddingStart + axisLength + 6);
            axisLabel.setFill(Color.web("#374151"));
            axisPane.getChildren().add(axisLabel);
        });

    }

    private void ensureColors(Map<String, Number[][]> datasets) {
        datasets.keySet().forEach(key ->
                datasetColors.computeIfAbsent(key,
                        k -> PALETTE.get(datasetColors.size() % PALETTE.size()))
        );
    }

    private void validateAxes() {
        if (axes().size() != 1) {
            throw new IllegalStateException("Plot1D expects exactly one axis definition");
        }
    }

    private void drawTicks(Pane axisPane,
                           double paddingStart,
                           double axisLength,
                           double axisY,
                           double scaledFloor,
                           double scaledRange,
                           Scale scale,
                           double floor,
                           double ceiling) {
        int tickCount = 5;
        for (int i = 0; i < tickCount; i++) {
            double fraction = tickCount == 1 ? 0 : (double) i / (tickCount - 1);
            double x = paddingStart + fraction * axisLength;
            Line tick = new Line(x, axisY - 6, x, axisY + 6);
            tick.setStroke(Color.web("#4b5563"));
            axisPane.getChildren().add(tick);

            double scaledValue = scaledFloor + fraction * scaledRange;
            double value = inverseScaleValue(scaledValue, scale);
            String label = formatTickLabel(value, scaledValue, scale, floor, ceiling);
            Text tickLabel = new Text(label);
            tickLabel.setFont(Font.font("Helvetica", FontWeight.NORMAL, 10));
            tickLabel.setX(x - tickLabel.prefWidth(-1) / 2);
            tickLabel.setY(axisY + 20);
            tickLabel.setFill(Color.web("#4b5563"));
            axisPane.getChildren().add(tickLabel);
        }
    }

    private void drawDatasets(Pane axisPane,
                              double paddingStart,
                              double axisLength,
                              double axisY,
                              double scaledFloor,
                              double scaledRange,
                              Scale scale,
                              String axisName) {
        for (Map.Entry<String, Number[][]> entry : datasets().entrySet()) {
            Color color = datasetColors.getOrDefault(entry.getKey(), PALETTE.getFirst());
            List<Circle> marks = new ArrayList<>();
            for (Number[] point : entry.getValue()) {
                double scaledValue = scaleValue(point[0].doubleValue(), scale);
                double fraction = (scaledValue - scaledFloor) / scaledRange;
                double clampedFraction = Math.max(0d, Math.min(1d, fraction));
                double x = paddingStart + clampedFraction * axisLength;
                Circle dot = new Circle(x, axisY, 4, color);
                dot.setPickOnBounds(true);
                dot.setStroke(Color.WHITE);
                dot.setStrokeWidth(1);
                marks.add(dot);
                axisPane.getChildren().add(dot);
                installTooltip(dot, entry.getKey() + " | " + axisName + ": " + formatValue(point[0].doubleValue()));
            }
            if (!marks.isEmpty()) {
                double labelX = marks.getFirst().getCenterX();
                Text label = new Text(entry.getKey());
                label.setFont(Font.font("Helvetica", FontWeight.SEMI_BOLD, 11));
                label.setFill(color.darker());
                label.setX(labelX + 6);
                label.setY(axisY - 10);
                axisPane.getChildren().add(label);
            }
        }
    }

    private double scaleValue(double value, Scale scale) {
        return switch (scale) {
            case LINEAR -> value;
            case LOG_2 -> Math.log(value) / Math.log(2);
            case LOG_10 -> Math.log10(value);
        };
    }

    private double inverseScaleValue(double scaledValue, Scale scale) {
        return switch (scale) {
            case LINEAR -> scaledValue;
            case LOG_2 -> Math.pow(2, scaledValue);
            case LOG_10 -> Math.pow(10, scaledValue);
        };
    }

    private String formatTickLabel(double value, double scaledValue, Scale scale, double floor, double ceiling) {
        return switch (scale) {
            case LINEAR -> formatLinearTick(value, floor, ceiling);
            case LOG_2 -> formatLogTick(scaledValue, 2);
            case LOG_10 -> formatLogTick(scaledValue, 10);
        };
    }

    private String formatLinearTick(double value, double floor, double ceiling) {
        double range = Math.abs(ceiling - floor);
        if (range >= 1000) {
            return String.format("%.0f", value);
        }
        if (range >= 1) {
            return String.format("%.1f", value);
        }
        return String.format("%.3f", value);
    }

    private String formatLogTick(double exponent, int base) {
        double rounded = Math.rint(exponent);
        String expText = Math.abs(exponent - rounded) < 1e-6
                ? String.format("%.0f", rounded)
                : String.format("%.1f", exponent);
        return base + "^" + expText;
    }

    private String formatValue(double value) {
        double abs = Math.abs(value);
        if (abs >= 1000) {
            return String.format("%.0f", value);
        }
        if (abs >= 1) {
            return String.format("%.2f", value);
        }
        return String.format("%.4f", value);
    }

    private void installTooltip(Node node, String text) {
        Tooltip tooltip = new Tooltip(text);
        tooltip.setShowDelay(Duration.millis(80));
        tooltip.setHideDelay(Duration.millis(80));
        tooltip.setShowDuration(Duration.seconds(10));
        Tooltip.install(node, tooltip);
    }
}
