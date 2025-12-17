package me.vincent.visual.plot;

import javafx.beans.binding.Bindings;
import javafx.scene.Node;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.Line;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.util.Duration;
import me.vincent.visual.model.AxisConfig;
import me.vincent.visual.model.Scale;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.ToDoubleFunction;

/**
 * Class for 2D plotting with smooth cubic spline connections.
 */
public final class Plot2D extends Plottable {
    private static final List<Color> PALETTE = List.of(
            Color.web("#2563eb"),
            Color.web("#10b981"),
            Color.web("#f59e0b"),
            Color.web("#ef4444"),
            Color.web("#7c3aed"),
            Color.web("#14b8a6")
    );

    private Node node;
    private Pane plotPane;
    private Text titleText;
    private final Map<String, Color> datasetColors = new LinkedHashMap<>();

    public Plot2D(String title, LinkedHashMap<String, AxisConfig> axes, Map<String, Number[][]> datasets) {
        super(title, axes, datasets);
        ensureColors(datasets);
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
        root.setStyle("-fx-padding: 12;");

        titleText = new Text(title());
        titleText.setFont(Font.font("Helvetica", FontWeight.BOLD, 14));

        plotPane = new Pane();
        plotPane.setMinSize(220, 220);
        plotPane.setPrefSize(480, 360);
        plotPane.prefWidthProperty().bind(root.widthProperty());
        plotPane.prefHeightProperty().bind(Bindings.max(220, root.heightProperty().subtract(32)));

        root.getChildren().setAll(titleText, plotPane);
        root.widthProperty().addListener((obs, o, n) -> rerender());
        root.heightProperty().addListener((obs, o, n) -> rerender());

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
        if (plotPane == null) {
            plotPane = new Pane();
            root.getChildren().add(plotPane);
        }
        plotPane.getChildren().clear();
        if (titleText != null) {
            titleText.setText(title());
        }

        List<Map.Entry<String, AxisConfig>> axisEntries = axes().entrySet().stream().toList();
        Map.Entry<String, AxisConfig> xAxisEntry = axisEntries.getFirst();
        Map.Entry<String, AxisConfig> yAxisEntry = axisEntries.get(1);

        List<Point> allPoints = datasets().values().stream()
                .flatMap(arr -> Arrays.stream(arr).map(p -> new Point(p[0].doubleValue(), p[1].doubleValue())))
                .toList();

        Bounds xBounds = computeBounds(allPoints, Point::x, xAxisEntry.getValue());
        Bounds yBounds = computeBounds(allPoints, Point::y, yAxisEntry.getValue());

        double width = plotPane.getWidth() > 0 ? plotPane.getWidth() : plotPane.prefWidth(-1);
        double height = plotPane.getHeight() > 0 ? plotPane.getHeight() : plotPane.prefHeight(-1);

        double leftPadding = 52;
        double rightPadding = 24;
        double bottomPadding = 36;
        double topPadding = 16;

        double plotWidth = Math.max(80, width - leftPadding - rightPadding);
        double plotHeight = Math.max(80, height - topPadding - bottomPadding);

        double originX = leftPadding;
        double originY = topPadding + plotHeight;

        drawAxes(plotPane, originX, originY, plotWidth, plotHeight, xBounds, yBounds, xAxisEntry, yAxisEntry);
        drawDatasets(plotPane, originX, originY, plotWidth, plotHeight, xBounds, yBounds, xAxisEntry.getKey(), yAxisEntry.getKey());
    }

    private void validateAxes() {
        if (axes().size() != 2) {
            throw new IllegalStateException("Plot2D expects exactly two axis definitions");
        }
    }

    private void drawAxes(Pane pane,
                          double originX,
                          double originY,
                          double plotWidth,
                          double plotHeight,
                          Bounds xBounds,
                          Bounds yBounds,
                          Map.Entry<String, AxisConfig> xAxisEntry,
                          Map.Entry<String, AxisConfig> yAxisEntry) {
        Line xAxis = new Line(originX, originY, originX + plotWidth, originY);
        Line yAxis = new Line(originX, originY, originX, originY - plotHeight);
        xAxis.setStroke(Color.web("#1f2937"));
        yAxis.setStroke(Color.web("#1f2937"));
        xAxis.setStrokeWidth(1.4);
        yAxis.setStrokeWidth(1.4);
        pane.getChildren().addAll(xAxis, yAxis);

        drawXTicks(pane, originX, originY, plotWidth, xBounds);
        drawYTicks(pane, originX, originY, plotHeight, yBounds);

        xAxisEntry.getValue().label().or(() -> Optional.of(xAxisEntry.getKey())).ifPresent(label -> {
            Text text = new Text(label);
            text.setFont(Font.font("Helvetica", FontWeight.NORMAL, 12));
            text.setX(originX + plotWidth - text.prefWidth(-1));
            text.setY(originY + 24);
            text.setFill(Color.web("#374151"));
            pane.getChildren().add(text);
        });

        yAxisEntry.getValue().label().or(() -> Optional.of(yAxisEntry.getKey())).ifPresent(label -> {
            Text text = new Text(label);
            text.setFont(Font.font("Helvetica", FontWeight.NORMAL, 12));
            text.setX(originX - text.prefWidth(-1) - 8);
            text.setY(originY - plotHeight + 14);
            text.setFill(Color.web("#374151"));
            pane.getChildren().add(text);
        });
    }

    private void drawXTicks(Pane pane, double originX, double originY, double plotWidth, Bounds bounds) {
        int tickCount = 5;
        for (int i = 0; i < tickCount; i++) {
            double fraction = tickCount == 1 ? 0 : (double) i / (tickCount - 1);
            double x = originX + fraction * plotWidth;
            Line tick = new Line(x, originY - 4, x, originY + 4);
            tick.setStroke(Color.web("#4b5563"));
            pane.getChildren().add(tick);

            double scaledValue = bounds.scaledFloor + fraction * bounds.scaledRange();
            double value = inverseScaleValue(scaledValue, bounds.scale);
            String label = formatTickLabel(value, scaledValue, bounds.scale, bounds.floor, bounds.ceiling);
            Text tickLabel = new Text(label);
            tickLabel.setFont(Font.font("Helvetica", FontWeight.NORMAL, 10));
            tickLabel.setX(x - tickLabel.prefWidth(-1) / 2);
            tickLabel.setY(originY + 18);
            tickLabel.setFill(Color.web("#4b5563"));
            pane.getChildren().add(tickLabel);
        }
    }

    private void drawYTicks(Pane pane, double originX, double originY, double plotHeight, Bounds bounds) {
        int tickCount = 5;
        for (int i = 0; i < tickCount; i++) {
            double fraction = tickCount == 1 ? 0 : (double) i / (tickCount - 1);
            double y = originY - fraction * plotHeight;
            Line tick = new Line(originX - 4, y, originX + 4, y);
            tick.setStroke(Color.web("#4b5563"));
            pane.getChildren().add(tick);

            double scaledValue = bounds.scaledFloor + fraction * bounds.scaledRange();
            double value = inverseScaleValue(scaledValue, bounds.scale);
            String label = formatTickLabel(value, scaledValue, bounds.scale, bounds.floor, bounds.ceiling);
            Text tickLabel = new Text(label);
            tickLabel.setFont(Font.font("Helvetica", FontWeight.NORMAL, 10));
            tickLabel.setX(originX - tickLabel.prefWidth(-1) - 8);
            tickLabel.setY(y + 3);
            tickLabel.setFill(Color.web("#4b5563"));
            pane.getChildren().add(tickLabel);
        }
    }

    private void drawDatasets(Pane pane,
                              double originX,
                              double originY,
                              double plotWidth,
                              double plotHeight,
                              Bounds xBounds,
                              Bounds yBounds,
                              String xAxisName,
                              String yAxisName) {
        datasets().forEach((name, rawPoints) -> {
            Color color = datasetColors.getOrDefault(name, PALETTE.getFirst());
            List<Point> points = Arrays.stream(rawPoints)
                    .map(p -> new Point(p[0].doubleValue(), p[1].doubleValue()))
                    .sorted(Comparator.comparingDouble(Point::x))
                    .toList();

            List<Point> screenPoints = points.stream()
                    .map(p -> new Point(
                            mapToPixel(p.x(), xBounds, plotWidth, originX),
                            mapToPixelY(p.y(), yBounds, plotHeight, originY)
                    ))
                    .toList();

            if (screenPoints.size() >= 2) {
                Path path = buildSplinePath(screenPoints, color);
                pane.getChildren().add(path);
            }

            for (int i = 0; i < screenPoints.size(); i++) {
                Point p = screenPoints.get(i);
                Point dataPoint = points.get(i);
                Circle dot = new Circle(p.x(), p.y(), 4, color);
                dot.setPickOnBounds(true);
                dot.setStroke(Color.WHITE);
                dot.setStrokeWidth(1);
                pane.getChildren().add(dot);
                installTooltip(dot, name + " | " + xAxisName + ": " + formatValue(dataPoint.x()) + ", " + yAxisName + ": " + formatValue(dataPoint.y()));
            }

            if (!screenPoints.isEmpty()) {
                Point anchor = screenPoints.getLast();
                Text label = new Text(name);
                label.setFont(Font.font("Helvetica", FontWeight.SEMI_BOLD, 11));
                label.setFill(color.darker());
                label.setX(anchor.x() + 6);
                label.setY(anchor.y() - 8);
                pane.getChildren().add(label);
            }
        });
    }

    private Path buildSplinePath(List<Point> points, Color color) {
        List<PathElement> elements = new ArrayList<>();
        elements.add(new MoveTo(points.getFirst().x(), points.getFirst().y()));

        for (int i = 0; i < points.size() - 1; i++) {
            Point p0 = i > 0 ? points.get(i - 1) : points.get(i);
            Point p1 = points.get(i);
            Point p2 = points.get(i + 1);
            Point p3 = (i + 2 < points.size()) ? points.get(i + 2) : points.get(i + 1);

            double control1X = p1.x() + (p2.x() - p0.x()) / 6;
            double control1Y = p1.y() + (p2.y() - p0.y()) / 6;
            double control2X = p2.x() - (p3.x() - p1.x()) / 6;
            double control2Y = p2.y() - (p3.y() - p1.y()) / 6;

            elements.add(new CubicCurveTo(control1X, control1Y, control2X, control2Y, p2.x(), p2.y()));
        }

        Path path = new Path(elements.toArray(PathElement[]::new));
        path.setStroke(color);
        path.setStrokeWidth(2);
        path.setFill(Color.TRANSPARENT);
        return path;
    }

    private double mapToPixel(double value, Bounds bounds, double plotWidth, double originX) {
        double scaled = scaleValue(value, bounds.scale);
        double fraction = (scaled - bounds.scaledFloor) / bounds.scaledRange();
        double clamped = Math.max(0d, Math.min(1d, fraction));
        return originX + clamped * plotWidth;
    }

    private double mapToPixelY(double value, Bounds bounds, double plotHeight, double originY) {
        double scaled = scaleValue(value, bounds.scale);
        double fraction = (scaled - bounds.scaledFloor) / bounds.scaledRange();
        double clamped = Math.max(0d, Math.min(1d, fraction));
        return originY - clamped * plotHeight;
    }

    private Bounds computeBounds(List<Point> points,
                                 ToDoubleFunction<Point> extractor,
                                 AxisConfig axis) {
        double dataMin = points.stream().mapToDouble(extractor).min().orElse(0d);
        double dataMax = points.stream().mapToDouble(extractor).max().orElse(1d);
        Scale scale = axis.scale().orElse(Scale.LINEAR);

        double floor;
        double ceiling;
        if (scale == Scale.LOG_2 || scale == Scale.LOG_10) {
            double minPositive = points.stream().mapToDouble(extractor).filter(v -> v > 0).min()
                    .orElseThrow(() -> new IllegalStateException("Log scale requires positive data points"));
            double maxPositive = points.stream().mapToDouble(extractor).filter(v -> v > 0).max()
                    .orElseThrow(() -> new IllegalStateException("Log scale requires positive data points"));
            floor = axis.floor().map(Number::doubleValue).orElse(minPositive);
            ceiling = axis.ceiling().map(Number::doubleValue).orElse(maxPositive);
            if (floor <= 0 || ceiling <= 0) {
                throw new IllegalStateException("Log scale requires positive axis bounds");
            }
        } else {
            floor = axis.floor().map(Number::doubleValue).orElse(dataMin);
            ceiling = axis.ceiling().map(Number::doubleValue).orElse(dataMax);
        }
        if (Double.compare(floor, ceiling) == 0) {
            ceiling = floor + 1d;
        }
        double scaledFloor = scaleValue(floor, scale);
        double scaledCeiling = scaleValue(ceiling, scale);
        double scaledRange = scaledCeiling - scaledFloor;
        if (scaledRange == 0) {
            scaledRange = 1d;
        }
        return new Bounds(floor, ceiling, scale, scaledFloor, scaledCeiling, scaledRange);
    }

    private void ensureColors(Map<String, Number[][]> datasets) {
        datasets.keySet().forEach(key ->
                datasetColors.computeIfAbsent(key,
                        k -> PALETTE.get(datasetColors.size() % PALETTE.size()))
        );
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

    private record Point(double x, double y) {
    }

    private record Bounds(double floor,
                          double ceiling,
                          Scale scale,
                          double scaledFloor,
                          double scaledCeiling,
                          double scaledRange) {
        public double scaledRange() {
            return scaledRange;
        }
    }
}
