package me.vincent.visual.plot;

import javafx.scene.*;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.Cylinder;
import javafx.scene.shape.DrawMode;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.Sphere;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Translate;
import javafx.util.Duration;
import me.vincent.visual.model.AxisConfig;
import me.vincent.visual.model.Scale;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.ToDoubleFunction;

import static java.lang.Math.clamp;

/**
 * 3D plotting with GPU-backed SubScene, side rulers/labels, and horizontal drag orbit.
 */
public final class Plot3D extends Plottable {
    private static final List<Color> PALETTE = List.of(
            Color.web("#2563eb"),
            Color.web("#10b981"),
            Color.web("#f59e0b"),
            Color.web("#ef4444"),
            Color.web("#7c3aed"),
            Color.web("#14b8a6")
    );

    private Node node;
    private SubScene subScene;
    private Group world;
    private Group worldPivot;
    private final Map<String, Color> datasetColors = new LinkedHashMap<>();
//    private final Rotate worldYaw = new Rotate(35, Rotate.Z_AXIS); // rotate world around vertical Z
//    private final Rotate pitch = new Rotate(-55, Rotate.X_AXIS);   // tilt world so camera looks from above
//    private final Translate cameraTranslate = new Translate();
//    private double cameraDistance = 1400;
//    private double cameraHeight = 0;
//    private double anchorX;
//    private double anchorWorldYaw;
//    private boolean userZoomed = false;

    public Plot3D(String title, LinkedHashMap<String, AxisConfig> axes, Map<String, Number[][]> datasets) {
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
        StackPane root = new StackPane();
        root.setStyle("-fx-background-color: white;");

        world = new Group();

        world.getTransforms().addAll(
                new Rotate(-90, Rotate.X_AXIS),
                new javafx.scene.transform.Scale(1, -1, 1)
        );
//        worldPivot = new Group(world);
//        worldPivot.getTransforms().addAll(pitch, worldYaw);

        subScene = new SubScene(world, 800, 600, true, SceneAntialiasing.BALANCED);
        subScene.setCamera(createCamera());
        subScene.widthProperty().addListener((obs, o, n) -> rerender());
        subScene.heightProperty().addListener((obs, o, n) -> rerender());
        attachMouseControls(subScene);
        root.getChildren().add(subScene);

        rerender();
        return root;
    }

    private javafx.scene.PerspectiveCamera createCamera() {
        var camera = new javafx.scene.PerspectiveCamera(true);
        camera.setNearClip(0.1);
        camera.setFarClip(8000);

//        camera.setTranslateZ(-800);
//        camera.setTranslateY(-400);
//        camera.setTranslateX(300);
//
//        camera.getTransforms().addAll(
//                new Rotate(-35, Rotate.X_AXIS), // 俯视
//                new Rotate(-45, Rotate.Y_AXIS)  // 侧面
//        );
//        positionCamera();
        return camera;
    }

    private void attachMouseControls(SubScene scene) {
        scene.setOnMousePressed(e -> {
//            anchorX = e.getSceneX();
//            anchorWorldYaw = worldYaw.getAngle();
        });
        scene.setOnMouseDragged(e -> {
//            double dx = e.getSceneX() - anchorX;
//            worldYaw.setAngle(anchorWorldYaw - dx * 0.4);
        });
        scene.setOnScroll(e -> {
            double delta = e.getDeltaY();
//            cameraDistance = clamp(cameraDistance - delta * 0.8, 200, 3000);
//            userZoomed = true;
            positionCamera();
        });
    }

    private void positionCamera() {
//        cameraTranslate.setX(0);
//        cameraTranslate.setY(cameraHeight);
//        cameraTranslate.setZ(cameraDistance); // move camera back along -Z; world is tilted to view from above
    }

    private void rerender() {
        if (world == null) {
            return;
        }
        world.getChildren().clear();
        validateAxes();

        var axisEntries = axes().entrySet().stream().toList();
        var xAxisEntry = axisEntries.get(0);
        var yAxisEntry = axisEntries.get(1);
        var zAxisEntry = axisEntries.get(2);

        List<Point> allPoints = datasets().values().stream()
                .flatMap(arr -> java.util.Arrays.stream(arr).map(p -> new Point(p[0].doubleValue(), p[1].doubleValue(), p[2].doubleValue())))
                .toList();

        Bounds xBounds = computeBounds(allPoints, Point::x, xAxisEntry.getValue());
        Bounds yBounds = computeBounds(allPoints, Point::y, yAxisEntry.getValue());
        Bounds zBounds = computeBounds(allPoints, Point::z, zAxisEntry.getValue());

        double width = subScene != null && subScene.getWidth() > 0 ? subScene.getWidth() : 800;
        double height = subScene != null && subScene.getHeight() > 0 ? subScene.getHeight() : 600;
        double size = Math.max(320, Math.min(width, height) * 0.7);
        double half = size / 2d;

//        if (!userZoomed) {
//            cameraDistance = size * 1.8;
//            cameraHeight = size * 0.45;
//            positionCamera();
//        }

        drawAxes(world, size, half, xAxisEntry, yAxisEntry, zAxisEntry, xBounds, yBounds, zBounds);
        drawDatasets(world, size, half, xBounds, yBounds, zBounds,
                xAxisEntry.getKey(), yAxisEntry.getKey(), zAxisEntry.getKey());

        world.getChildren().add(createLights());
    }

    private void validateAxes() {
        if (axes().size() != 3) {
            throw new IllegalStateException("Plot3D expects exactly three axis definitions");
        }
    }

    private void drawAxes(Group root,
                          double size,
                          double half,
                          Map.Entry<String, AxisConfig> xAxisEntry,
                          Map.Entry<String, AxisConfig> yAxisEntry,
                          Map.Entry<String, AxisConfig> zAxisEntry,
                          Bounds xBounds,
                          Bounds yBounds,
                          Bounds zBounds) {
        // frame box for reference
        Box frame = new Box(size, size, size);
        frame.setDrawMode(DrawMode.LINE);
        frame.setCullFace(CullFace.NONE);
        frame.setMaterial(material(Color.web("#d1d5db", 0.45)));

        // axes along edges
        Cylinder xAxis = axisCylinder(size, Color.web("#111827"));
        xAxis.getTransforms().add(new Rotate(90, Rotate.Z_AXIS));
        xAxis.setTranslateY(half);
        xAxis.setTranslateZ(-half);

        Cylinder yAxis = axisCylinder(size, Color.web("#111827"));
        yAxis.setTranslateX(-half);
        yAxis.setTranslateZ(-half);

        Cylinder zAxis = axisCylinder(size, Color.web("#111827"));
        zAxis.getTransforms().add(new Rotate(90, Rotate.X_AXIS));
        zAxis.setTranslateX(-half);
        zAxis.setTranslateY(half);

        root.getChildren().addAll(frame, xAxis, yAxis, zAxis);

        addTicks(root, xBounds, AxisOrientation.X, size, half);
        addTicks(root, yBounds, AxisOrientation.Y, size, half);
        addTicks(root, zBounds, AxisOrientation.Z, size, half);

        addAxisLabel(root, xAxisEntry.getValue().label().or(() -> Optional.of(xAxisEntry.getKey())), half + 24, half + 18, -half);
        addAxisLabel(root, yAxisEntry.getValue().label().or(() -> Optional.of(yAxisEntry.getKey())), -half - 36, -half - 18, -half);
        addAxisLabel(root, zAxisEntry.getValue().label().or(() -> Optional.of(zAxisEntry.getKey())), -half - 28, half + 14, half + 12);
    }

    private Cylinder axisCylinder(double size, Color color) {
        Cylinder cylinder = new Cylinder(2.2, size);
        cylinder.setMaterial(material(color));
        cylinder.setCullFace(CullFace.NONE);
        return cylinder;
    }

    private void addAxisLabel(Group root, Optional<String> label, double x, double y, double z) {
        label.ifPresent(text -> {
            Text t = new Text(text);
            t.setFont(Font.font("Helvetica", 14));
            t.setFill(Color.web("#111827"));
            t.getTransforms().addAll(new Translate(x, -y, z), new Rotate(180, Rotate.Y_AXIS));
            root.getChildren().add(t);
        });
    }

    private void addTicks(Group root, Bounds bounds, AxisOrientation orientation, double size, double half) {
        int tickCount = 5;
        for (int i = 0; i < tickCount; i++) {
            double fraction = tickCount == 1 ? 0 : (double) i / (tickCount - 1);
            double scaledValue = bounds.scaledFloor + fraction * bounds.scaledRange;
            double value = inverseScaleValue(scaledValue, bounds.scale);
            String label = formatTickLabel(value, scaledValue, bounds.scale, bounds.floor, bounds.ceiling);

            Point tickPoint = switch (orientation) {
                case X -> new Point(-half + fraction * size, half + 6, -half - 4);
                case Y -> new Point(-half - 6, half - fraction * size, -half - 4);
                case Z -> new Point(-half - 6, half + 6, -half + fraction * size);
            };
            Box tick = new Box(orientation == AxisOrientation.Y ? 6 : 2,
                    orientation == AxisOrientation.X ? 6 : 2,
                    orientation == AxisOrientation.Z ? 6 : 2);
            tick.setMaterial(material(Color.web("#374151")));
            tick.setTranslateX(tickPoint.x());
            tick.setTranslateY(-tickPoint.y());
            tick.setTranslateZ(tickPoint.z());
            root.getChildren().add(tick);

            Text tickLabel = new Text(label);
            tickLabel.setFont(Font.font("Helvetica", 11));
            tickLabel.setFill(Color.web("#111827"));
            tickLabel.getTransforms().add(new Translate(
                    tickPoint.x() + (orientation == AxisOrientation.X ? 0 : -24),
                    -tickPoint.y() + (orientation == AxisOrientation.Y ? 0 : 14),
                    tickPoint.z() + (orientation == AxisOrientation.Z ? 0 : 0)));
            tickLabel.getTransforms().add(new Rotate(180, Rotate.Y_AXIS));
            root.getChildren().add(tickLabel);
        }
    }

    private void drawDatasets(Group root,
                              double size,
                              double half,
                              Bounds xBounds,
                              Bounds yBounds,
                              Bounds zBounds,
                              String xName,
                              String yName,
                              String zName) {
        datasets().forEach((name, points) -> {
            Color color = datasetColors.getOrDefault(name, PALETTE.getFirst());
            Node surface = buildSurface(points, xBounds, yBounds, zBounds, size, half, color);
            if (surface != null) {
                root.getChildren().add(surface);
            }

            PhongMaterial mat = material(color);
            for (Number[] raw : points) {
                Point mapped = mapToSpace(new Point(raw[0].doubleValue(), raw[1].doubleValue(), raw[2].doubleValue()),
                        xBounds, yBounds, zBounds, size, half);
                Sphere sphere = new Sphere(5);
                sphere.setMaterial(mat);
                sphere.setTranslateX(mapped.x());
                sphere.setTranslateY(-mapped.y());
                sphere.setTranslateZ(mapped.z());
                sphere.setPickOnBounds(true);
                installTooltip(sphere, name + " | " + xName + ": " + formatValue(raw[0].doubleValue())
                        + ", " + yName + ": " + formatValue(raw[1].doubleValue())
                        + ", " + zName + ": " + formatValue(raw[2].doubleValue()));
                root.getChildren().add(sphere);
            }
        });
    }

    private Node buildSurface(Number[][] rawPoints,
                              Bounds xBounds,
                              Bounds yBounds,
                              Bounds zBounds,
                              double size,
                              double half,
                              Color color) {
        Grid grid = toGrid(rawPoints);
        if (grid == null) {
            return buildFanSurface(rawPoints, xBounds, yBounds, zBounds, size, half, color);
        }

        TriangleMesh mesh = new TriangleMesh();

        for (double yVal : grid.yValues) {
            for (double xVal : grid.xValues) {
                double zVal = grid.zMap.get(new Key(xVal, yVal));
                Point mapped = mapToSpace(new Point(xVal, yVal, zVal), xBounds, yBounds, zBounds, size, half);
                mesh.getPoints().addAll((float) mapped.x(), (float) -mapped.y(), (float) mapped.z());
            }
        }

        mesh.getTexCoords().addAll(0, 0);

        int xCount = grid.xValues.size();
        int yCount = grid.yValues.size();
        for (int yi = 0; yi < yCount - 1; yi++) {
            for (int xi = 0; xi < xCount - 1; xi++) {
                int p0 = yi * xCount + xi;
                int p1 = p0 + 1;
                int p2 = p0 + xCount;
                int p3 = p2 + 1;
                mesh.getFaces().addAll(p0, 0, p2, 0, p1, 0);
                mesh.getFaces().addAll(p1, 0, p2, 0, p3, 0);
            }
        }

        MeshView surface = new MeshView(mesh);
        surface.setDrawMode(DrawMode.FILL);
        surface.setCullFace(CullFace.NONE);
        PhongMaterial mat = material(color.deriveColor(0, 1, 1, 0.9));
        mat.setSpecularColor(Color.WHITE);
        surface.setMaterial(mat);

        MeshView wire = new MeshView(mesh);
        wire.setDrawMode(DrawMode.LINE);
        wire.setCullFace(CullFace.NONE);
        wire.setMaterial(material(Color.rgb(255, 255, 255, 0.35)));

        return new Group(surface, wire);
    }

    private Node buildFanSurface(Number[][] rawPoints,
                                 Bounds xBounds,
                                 Bounds yBounds,
                                 Bounds zBounds,
                                 double size,
                                 double half,
                                 Color color) {
        if (rawPoints.length < 3) {
            return null;
        }
        List<Point> mapped = new ArrayList<>(rawPoints.length);
        for (Number[] p : rawPoints) {
            Point mappedPoint = mapToSpace(
                    new Point(p[0].doubleValue(), p[1].doubleValue(), p[2].doubleValue()),
                    xBounds, yBounds, zBounds, size, half);
            mapped.add(mappedPoint);
        }

        // order points around centroid in XZ plane to create a fan
        double cx = mapped.stream().mapToDouble(Point::x).average().orElse(0);
        double cy = mapped.stream().mapToDouble(Point::y).average().orElse(0);
        double cz = mapped.stream().mapToDouble(Point::z).average().orElse(0);

        mapped.sort((a, b) -> {
            double angleA = Math.atan2(a.z() - cz, a.x() - cx);
            double angleB = Math.atan2(b.z() - cz, b.x() - cx);
            return Double.compare(angleA, angleB);
        });

        TriangleMesh mesh = new TriangleMesh();
        for (Point p : mapped) {
            mesh.getPoints().addAll((float) p.x(), (float) -p.y(), (float) p.z());
        }
        mesh.getPoints().addAll((float) cx, (float) -cy, (float) cz); // centroid

        mesh.getTexCoords().addAll(0, 0);

        int centroidIndex = mapped.size();
        for (int i = 0; i < mapped.size(); i++) {
            int next = (i + 1) % mapped.size();
            mesh.getFaces().addAll(centroidIndex, 0, i, 0, next, 0);
        }

        MeshView surface = new MeshView(mesh);
        surface.setDrawMode(DrawMode.FILL);
        surface.setCullFace(CullFace.NONE);
        surface.setMaterial(material(color.deriveColor(0, 1, 1, 0.9)));

        MeshView wire = new MeshView(mesh);
        wire.setDrawMode(DrawMode.LINE);
        wire.setCullFace(CullFace.NONE);
        wire.setMaterial(material(Color.rgb(255, 255, 255, 0.35)));

        return new Group(surface, wire);
    }

    private Grid toGrid(Number[][] points) {
        TreeMap<Double, TreeMap<Double, Double>> grid = new TreeMap<>();
        for (Number[] p : points) {
            if (p.length != 3) {
                return null;
            }
            double x = p[0].doubleValue();
            double y = p[1].doubleValue();
            double z = p[2].doubleValue();
            grid.computeIfAbsent(y, k -> new TreeMap<>()).put(x, z);
        }
        List<Double> yValues = new ArrayList<>(grid.keySet());
        if (yValues.isEmpty()) {
            return null;
        }
        List<Double> xValues = new ArrayList<>(grid.values().iterator().next().keySet());
        int expected = xValues.size() * yValues.size();
        if (expected != points.length) {
            return null;
        }
        Map<Key, Double> zMap = new LinkedHashMap<>();
        for (double y : yValues) {
            TreeMap<Double, Double> row = grid.get(y);
            if (!row.keySet().equals(new LinkedHashSet<>(xValues))) {
                return null;
            }
            for (double x : xValues) {
                zMap.put(new Key(x, y), row.get(x));
            }
        }
        return new Grid(xValues, yValues, zMap);
    }

    private Group createLights() {
        Group lights = new Group();

        AmbientLight m = new AmbientLight(Color.WHITE);
        m.setTranslateX(400);
        m.setTranslateY(400);
        m.setTranslateZ(600);

        PointLight key = new PointLight(Color.WHITE);
        key.setTranslateX(400);
        key.setTranslateY(400);
        key.setTranslateZ(600);

//        PointLight key2 = new PointLight(Color.WHITE);
//        key.setTranslateX(400);
//        key.setTranslateY(400);
//        key.setTranslateZ(-600);
//
//
        PointLight fill = new PointLight(Color.web("#e5e7eb"));
        fill.setTranslateX(400);
        fill.setTranslateY(400);
        fill.setTranslateZ(-400);

//        lights.getChildren().addAll(key, key2, fill);
                lights.getChildren().addAll(m, key, fill);
        return lights;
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

    private Point mapToSpace(Point point,
                             Bounds xBounds,
                             Bounds yBounds,
                             Bounds zBounds,
                             double size,
                             double half) {
        double x = map(point.x(), xBounds, size, half);
        double y = map(point.y(), yBounds, size, half);
        double z = map(point.z(), zBounds, size, half);
        return new Point(x, y, z);
    }

    private double map(double value, Bounds bounds, double size, double half) {
        double scaled = scaleValue(value, bounds.scale);
        double fraction = (scaled - bounds.scaledFloor) / bounds.scaledRange;
        double clamped = Math.max(0d, Math.min(1d, fraction));
        return -half + clamped * size;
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

    private PhongMaterial material(Color color) {
        PhongMaterial material = new PhongMaterial(color);
        material.setSpecularColor(color.brighter());
        return material;
    }

    private void ensureColors(Map<String, Number[][]> datasets) {
        datasets.keySet().forEach(key ->
                datasetColors.computeIfAbsent(key,
                        k -> PALETTE.get(datasetColors.size() % PALETTE.size()))
        );
    }

    private void installTooltip(Node node, String text) {
        Tooltip tooltip = new Tooltip(text);
        tooltip.setShowDelay(Duration.millis(80));
        tooltip.setHideDelay(Duration.millis(80));
        tooltip.setShowDuration(Duration.seconds(10));
        Tooltip.install(node, tooltip);
    }

    private enum AxisOrientation {X, Y, Z}

    private record Point(double x, double y, double z) {
    }

    private record Bounds(double floor,
                          double ceiling,
                          Scale scale,
                          double scaledFloor,
                          double scaledCeiling,
                          double scaledRange) {
    }

    private record Key(double x, double y) {
    }

    private record Grid(List<Double> xValues,
                        List<Double> yValues,
                        Map<Key, Double> zMap) {
    }
}
