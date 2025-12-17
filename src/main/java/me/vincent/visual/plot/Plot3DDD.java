package me.vincent.visual.plot;

import javafx.scene.*;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.*;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.transform.Rotate;
import me.vincent.visual.model.AxisConfig;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 3D plotting with GPU-backed SubScene, side rulers/labels, and horizontal drag orbit.
 */
public final class Plot3DDD extends Plottable {
    private static final List<Color> PALETTE = List.of(
            Color.web("#2563eb"),
            Color.web("#10b981"),
            Color.web("#f59e0b"),
            Color.web("#ef4444"),
            Color.web("#7c3aed"),
            Color.web("#14b8a6")
    );

    private final Map<String, Color> datasetColors = new LinkedHashMap<>();

    private Node root;
    private Group world;
    private Group surfaces = new Group();

    public Plot3DDD(String title, LinkedHashMap<String, AxisConfig> axes, Map<String, Number[][]> datasets) {
        super(title, axes, datasets);
        ensureColors(datasets);
    }

    @Override
    public void applyDatasets(Map<String, Number[][]> datasets) {
        this.datasets.putAll(datasets);
        ensureColors(datasets);
        rerender();
    }

    private void ensureColors(Map<String, Number[][]> datasets) {
        datasets.keySet().forEach(key ->
                datasetColors.computeIfAbsent(key,
                        k -> PALETTE.get(datasetColors.size() % PALETTE.size()))
        );
    }

    @Override
    public Node plottingNode() {
        if (root == null) {
            root = buildNode();
        }
        return root;
    }

    float GRID_SIZE = 400f;
    float HEIGHT_SCALE = 80f;

    double anchorX, anchorY;
    double anchorAngleX = 35;
    double anchorAngleY = -45;

    Rotate rotateX = new Rotate(anchorAngleX, Rotate.X_AXIS);
    Rotate rotateY = new Rotate(anchorAngleY, Rotate.Y_AXIS);
    double cameraZ = -900;

    double cx = GRID_SIZE / 2.0;
    double cz = GRID_SIZE / 2.0;
    double cy = -HEIGHT_SCALE / 2.0;

    private Node buildNode() {
        world = new Group();
        world.getTransforms().addAll(rotateX, rotateY);
        rotateX.setPivotX(cx);
        rotateX.setPivotY(cy);
        rotateX.setPivotZ(cz);

        rotateY.setPivotX(cx);
        rotateY.setPivotY(cy);
        rotateY.setPivotZ(cz);

        world.getChildren().add(createAxesWithLabels(GRID_SIZE, HEIGHT_SCALE));
        world.getChildren().add(createBaseGrid(GRID_SIZE, 20));
        world.getChildren().add(surfaces);
        rerenderWorld();

        AmbientLight ambient = new AmbientLight(Color.color(0.6, 0.6, 0.6));
        PointLight light = new PointLight(Color.WHITE);
        light.setTranslateX(-300);
        light.setTranslateY(-300);
        light.setTranslateZ(-700);
        world.getChildren().addAll(ambient, light);

        PerspectiveCamera camera = new PerspectiveCamera(true);
        camera.setNearClip(0.1);
        camera.setFarClip(5000);
        camera.setFieldOfView(30);

        double cyCam = -GRID_SIZE * 0.3;
        camera.setTranslateX(cx);
        camera.setTranslateY(cyCam);
        camera.setTranslateZ(cameraZ);

        SubScene subScene = new SubScene(world, 960, 720, true, SceneAntialiasing.BALANCED);
        subScene.setFill(Color.WHITE); // 背景白色
        subScene.setCamera(camera);

        enableMouseControl(subScene, camera);

        root = new Group(subScene);
        return root;
    }

    private void rerenderWorld() {
        surfaces.getChildren().clear();
        datasets.forEach((dsName, points) -> surfaces.getChildren().add(drawSurface(points)));
    }

    public Node drawSurface(Number[][] points) {
        // Accept arbitrary point sets. Build a grid from unique x/y values where possible; skip missing cells.
        Map<Key, Number[]> byCoord = new LinkedHashMap<>();
        List<Double> xs = new java.util.ArrayList<>();
        List<Double> ys = new java.util.ArrayList<>();
        for (Number[] p : points) {
            double x = p[0].doubleValue();
            double y = p[1].doubleValue();
            Key k = new Key(x, y);
            if (!byCoord.containsKey(k)) {
                byCoord.put(k, p);
                xs.add(x);
                ys.add(y);
            }
        }
        xs = xs.stream().sorted().distinct().toList();
        ys = ys.stream().sorted().distinct().toList();

        // z-range for color mapping
        double minZ = Double.POSITIVE_INFINITY;
        double maxZ = Double.NEGATIVE_INFINITY;
        for (Number[] p : byCoord.values()) {
            double z = p[2].doubleValue();
            if (z < minZ) minZ = z;
            if (z > maxZ) maxZ = z;
        }
        if (minZ == Double.POSITIVE_INFINITY) {
            minZ = 0;
            maxZ = 1;
        }
        boolean flat = (maxZ == minZ);

        TriangleMesh mesh = new TriangleMesh();
        Map<Key, Integer> vertexIndex = new LinkedHashMap<>();

        // Add vertices for existing grid points
        for (double y : ys) {
            for (double x : xs) {
                Key k = new Key(x, y);
                Number[] p = byCoord.get(k);
                if (p == null) {
                    continue;
                }
                double zVal = p[2].doubleValue();
                float vx = (float) x;
                float vz = (float) y;
                float vy = (float) (-zVal);
                mesh.getPoints().addAll(vx, vy, vz);

                double norm = flat ? 0.5 : (zVal - minZ) / (maxZ - minZ);
                norm = Math.max(0.0, Math.min(1.0, norm));
                float u = 0.5f;
                float v = (float) (1.0 - norm);
                mesh.getTexCoords().addAll(u, v);

                vertexIndex.put(k, (mesh.getPoints().size() / 3) - 1);
            }
        }

        // Faces: build quads only where all four vertices exist
        for (int yi = 0; yi < ys.size() - 1; yi++) {
            for (int xi = 0; xi < xs.size() - 1; xi++) {
                double x0 = xs.get(xi);
                double x1 = xs.get(xi + 1);
                double y0 = ys.get(yi);
                double y1 = ys.get(yi + 1);
                Key k00 = new Key(x0, y0);
                Key k10 = new Key(x1, y0);
                Key k01 = new Key(x0, y1);
                Key k11 = new Key(x1, y1);
                if (!vertexIndex.containsKey(k00) || !vertexIndex.containsKey(k10)
                        || !vertexIndex.containsKey(k01) || !vertexIndex.containsKey(k11)) {
                    continue;
                }
                int p0 = vertexIndex.get(k00);
                int p1 = vertexIndex.get(k10);
                int p2 = vertexIndex.get(k01);
                int p3 = vertexIndex.get(k11);
                mesh.getFaces().addAll(p0, p0, p1, p1, p2, p2);
                mesh.getFaces().addAll(p2, p2, p1, p1, p3, p3);
            }
        }

        WritableImage gradient = createVerticalGradientTexture(256);
        PhongMaterial mat = new PhongMaterial();
        mat.setDiffuseMap(gradient);
        mat.setSpecularColor(Color.WHITE);

        MeshView surface = new MeshView(mesh);
        surface.setCullFace(CullFace.BACK);
        surface.setDrawMode(DrawMode.FILL);
        surface.setMaterial(mat);

        MeshView wire = new MeshView(mesh);
        wire.setCullFace(CullFace.NONE);
        wire.setDrawMode(DrawMode.LINE);
        wire.setMaterial(new PhongMaterial(Color.rgb(220, 220, 220, 0.8)));

        return new Group(surface, wire);
    }

    private record Key(double x, double y) { }

    private WritableImage createVerticalGradientTexture(int size) {
        WritableImage img = new WritableImage(1, size);
        PixelWriter pw = img.getPixelWriter();
        for (int y = 0; y < size; y++) {
            double t = (double) y / (size - 1);        // 0..1
            Color c = Color.hsb(240 - 240 * t, 1.0, 1.0);
            pw.setColor(0, size - 1 - y, c);           // 上红下蓝
        }
        return img;
    }


    private Node createBaseGrid(double size, int step) {
        Group grid = new Group();
        PhongMaterial mat = new PhongMaterial(Color.rgb(200, 200, 200, 0.7));

        for (int i = 0; i <= size; i += step) {
            Box lineY = new Box(size, 0.5, 0.5);
            lineY.setTranslateX(size / 2.0);
            lineY.setTranslateZ(i);
            lineY.setMaterial(mat);

            Box lineX = new Box(0.5, 0.5, size);
            lineX.setTranslateX(i);
            lineX.setTranslateZ(size/ 2.0);
            lineX.setMaterial(mat);

            grid.getChildren().addAll(lineY, lineX);
        }
        return grid;
    }

    private Node createAxesWithLabels(double baseLength, double height) {
        Group g = new Group();

        PhongMaterial axisMaterial = new PhongMaterial(Color.GRAY);

        // logical X-axis, which is X-axis in JavaFX
        Box xAxis = new Box(baseLength, 1, 1);
        xAxis.setTranslateX(baseLength / 2.0);
        xAxis.setMaterial(axisMaterial);

        // logical Y-axis, which is Z-axis in JavaFX
        Box yAxis = new Box(1, 1, baseLength);
        yAxis.setTranslateZ(baseLength / 2.0);
        yAxis.setMaterial(axisMaterial);

        // logical Z-axis, which is Y-axis in reverse direction in JavaFX
        Box zAxis = new Box(1, height, 1);
        zAxis.setTranslateY(-height / 2.0);
        zAxis.setMaterial(axisMaterial);


        List<String> axesNames = axes().keySet().stream().toList();
        Text xLabel = new Text(axes().get(axesNames.get(0)).label().orElse(axesNames.get(0)));
        xLabel.setFont(Font.font(18));
        xLabel.setFill(Color.BLACK);
        xLabel.setTranslateX(baseLength + 25);
        xLabel.setTranslateY(0);
        xLabel.setTranslateZ(0);

        Text yLabel = new Text(axes().get(axesNames.get(1)).label().orElse(axesNames.get(1)));
        yLabel.setFont(Font.font(18));
        yLabel.setFill(Color.BLACK);
        yLabel.setTranslateX(0);
        yLabel.setTranslateY(0);
        yLabel.setTranslateZ(baseLength + 25);

        Text zLabel = new Text(axes().get(axesNames.get(2)).label().orElse(axesNames.get(2)));
        zLabel.setFont(Font.font(18));
        zLabel.setFill(Color.BLACK);
        zLabel.setRotate(-90);
        zLabel.setTranslateX(-35);
        zLabel.setTranslateY(-height - 20);
        zLabel.setTranslateZ(0);

        g.getChildren().addAll(xAxis, yAxis, zAxis, xLabel, yLabel, zLabel);
        return g;
    }

    private void rerender() {
        if (world != null) {
            rerenderWorld();
        }
    }

    private void enableMouseControl(SubScene scene, Camera camera) {
        scene.addEventHandler(MouseEvent.MOUSE_PRESSED, e -> {
            anchorX = e.getSceneX();
            anchorY = e.getSceneY();
            anchorAngleX = rotateX.getAngle();
            anchorAngleY = rotateY.getAngle();
        });

        scene.addEventHandler(MouseEvent.MOUSE_DRAGGED, e -> {
            double dx = e.getSceneX() - anchorX;
            double dy = e.getSceneY() - anchorY;
            rotateY.setAngle(anchorAngleY - dx * 0.4);
            rotateX.setAngle(anchorAngleX + dy * 0.4);
        });

        scene.addEventHandler(ScrollEvent.SCROLL, e -> {
            cameraZ += e.getDeltaY();
            camera.setTranslateZ(cameraZ);
        });
    }

}
