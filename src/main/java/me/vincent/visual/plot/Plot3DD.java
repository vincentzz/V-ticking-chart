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

import java.util.*;

/**
 * 3D plotting with GPU-backed SubScene, side rulers/labels, and horizontal drag orbit.
 */
public final class Plot3DD extends Plottable {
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


    public Plot3DD(String title, LinkedHashMap<String, AxisConfig> axes, Map<String, Number[][]> datasets) {
        super(title, axes, datasets);
        ensureColors(datasets);
    }

    @Override
    public void applyDatasets(Map<String, Number[][]> datasets) {
        world.getChildren().remove(world.getChildren().size() - datasets.size(), world.getChildren().size());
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
        rerenderWorld(world);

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

    private void rerenderWorld(Group world) {
        datasets.entrySet().stream().forEach(e -> {
            String dsName = e.getKey();
            Number[][] points = e.getValue();
            Node surface = drawSurface(points);
            world.getChildren().add(surface);
        });
    }

    public Node drawSurface(Number[][] points) {
        int total = points.length;
        int n = (int) Math.round(Math.sqrt(total));
        if (n * n != total) {
            throw new IllegalArgumentException("points.length 必须是平方数，才能自动推成 n x n 网格");
        }
        return drawSurface(points, n, n);
    }

    /**
     * 用任意 Number[][] { {x,y,z}, {x,y,z}, ... } 绘制曲面
     * points 以行优先组成 nx * ny 网格：
     *   行 iy = 0..ny-1，列 ix = 0..nx-1
     *   index = iy * nx + ix
     */
    public Node drawSurface(Number[][] points, int nx, int ny) {
        if (points.length != nx * ny) {
            throw new IllegalArgumentException("points.length 必须等于 nx * ny");
        }

        // 先扫描 z 范围，用来做颜色映射
        double minZ = Double.POSITIVE_INFINITY;
        double maxZ = Double.NEGATIVE_INFINITY;
        for (Number[] p : points) {
            double z = p[2].doubleValue();
            if (z < minZ) minZ = z;
            if (z > maxZ) maxZ = z;
        }
        boolean flat = (maxZ == minZ);

        TriangleMesh mesh = new TriangleMesh();

        // 顶点 & 纹理坐标
        for (int i = 0; i < points.length; i++) {
            Number[] p = points[i];
            double xVal = p[0].doubleValue(); // 数学 x
            double yVal = p[1].doubleValue(); // 数学 y（平面）
            double zVal = p[2].doubleValue(); // 数学 z（高度）

            // 映射到 JavaFX 3D:
            //   X = x
            //   Z = y （平面上的另一个轴）
            //   Y = -z （z 向上 → Y 负方向）
            float x = (float) xVal;
            float z = (float) yVal;
            float y = (float) (-zVal);

            mesh.getPoints().addAll(x, y, z);

            double norm = flat ? 0.5 : (zVal - minZ) / (maxZ - minZ); // 0..1
            norm = Math.max(0.0, Math.min(1.0, norm));
            float u = 0.5f;
            float v = (float) (1.0 - norm);                            // 上红下蓝
            mesh.getTexCoords().addAll(u, v);
        }

        // faces：网格剖分成两个三角形
        for (int iy = 0; iy < ny - 1; iy++) {
            for (int ix = 0; ix < nx - 1; ix++) {
                int p0 = iy * nx + ix;
                int p1 = p0 + 1;
                int p2 = p0 + nx;
                int p3 = p2 + 1;

                mesh.getFaces().addAll(p0, p0, p1, p1, p2, p2);
                mesh.getFaces().addAll(p2, p2, p1, p1, p3, p3);
            }
        }

        // 渐变材质（复用你原来的 createVerticalGradientTexture）
        WritableImage gradient = createVerticalGradientTexture(256);
        PhongMaterial mat = new PhongMaterial();
        mat.setDiffuseMap(gradient);
        mat.setSpecularColor(Color.WHITE);

        MeshView surface = new MeshView(mesh);
        surface.setCullFace(CullFace.BACK);
        surface.setDrawMode(DrawMode.FILL);
        surface.setMaterial(mat);

        // wireframe
        MeshView wire = new MeshView(mesh);
        wire.setCullFace(CullFace.NONE);
        wire.setDrawMode(DrawMode.LINE);
        wire.setMaterial(new PhongMaterial(Color.rgb(220, 220, 220, 0.8)));

        return new Group(surface, wire);
    }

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
            rerenderWorld(world);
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
