package me.vincent.visual;
import javafx.application.Application;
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
import javafx.stage.Stage;

import java.util.LinkedHashMap;
import java.util.Map;

public class Test extends Application {

    private static final int GRID_N = 40;          // 网格密度
    private static final float GRID_SIZE = 400f;   // X/Y 平面尺寸
    private static final float HEIGHT_SCALE = 80f; // Z 高度

    private double anchorX, anchorY;
    private double anchorAngleX = 35;   // 初始角度：类似 matplotlib 视角
    private double anchorAngleY = -45;

    private final Rotate rotateX = new Rotate(anchorAngleX, Rotate.X_AXIS);
    private final Rotate rotateY = new Rotate(anchorAngleY, Rotate.Y_AXIS);

    private double cameraZ = -900;

    static Map<String, Number[][]> datasets = new LinkedHashMap<>();

    static void applyNewDs(Map<String, Number[][]> newDatasets) {
        datasets.putAll(newDatasets);
        rerenderWorld(world);
    }

    static Group world = new Group();

    @Override
    public void start(Stage stage) {
        world.getTransforms().addAll(rotateX, rotateY);
        double cx = GRID_SIZE / 2.0;
        double cz = GRID_SIZE / 2.0;
        double cy = -HEIGHT_SCALE / 2.0;

        rotateX.setPivotX(cx);
        rotateX.setPivotY(cy);
        rotateX.setPivotZ(cz);

        rotateY.setPivotX(cx);
        rotateY.setPivotY(cy);
        rotateY.setPivotZ(cz);

        // 坐标轴（在平面一侧）
        world.getChildren().add(createAxesWithLabels(GRID_SIZE, HEIGHT_SCALE));

        // 基础网格 (x-y 平面)
        world.getChildren().add(createBaseGrid(GRID_SIZE, 20));

        // 柏林噪声曲面（含渐变颜色 + wireframe）
//        Number[][] surfaceData = createPerlinDemoSurfaceData(GRID_N, GRID_N);
//        Node surface = drawSurface(surfaceData);
        rerenderWorld(world);
//        world.getChildren().add(surface);

        // 灯光
        AmbientLight ambient = new AmbientLight(Color.color(0.6, 0.6, 0.6));
        PointLight light = new PointLight(Color.WHITE);
        light.setTranslateX(-300);
        light.setTranslateY(-300);
        light.setTranslateZ(-700);
        world.getChildren().addAll(ambient, light);

        // 相机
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

        Group root = new Group(subScene);
        Scene scene = new Scene(root);
        stage.setTitle("Perlin Noise Surface (Styled Like Matplotlib)");
        stage.setScene(scene);
        stage.show();
    }

    private static void rerenderWorld(Group world) {
//        world.getChildren().clear();
        datasets.entrySet().stream().forEach(e -> {
            String dsName = e.getKey();
            Number[][] points = e.getValue();
            Node surface = drawSurface(points);
            world.getChildren().add(surface);
        });
    }

    // 只在正方向上的三个轴，贴着平面边缘；标签在侧面
    private Node createAxesWithLabels(double baseLength, double height) {
        Group g = new Group();

        PhongMaterial axisMaterial = new PhongMaterial(Color.GRAY);

        // X 轴：沿 X 正方向
        Box xAxis = new Box(baseLength, 1, 1);
        xAxis.setTranslateX(baseLength / 2.0);
        xAxis.setMaterial(axisMaterial);

        // Y 轴（数学 y，对应 JavaFX Z）
        Box yAxis = new Box(1, 1, baseLength);
        yAxis.setTranslateZ(baseLength / 2.0);
        yAxis.setMaterial(axisMaterial);

        // Z 轴（高度，竖直向上）沿 JavaFX 负 Y
        Box zAxis = new Box(1, height, 1);
        zAxis.setTranslateY(-height / 2.0);
        zAxis.setMaterial(axisMaterial);

        Text xLabel = new Text("Age (years)");
        xLabel.setFont(Font.font(18));
        xLabel.setFill(Color.BLACK);
        xLabel.setTranslateX(baseLength + 25);
        xLabel.setTranslateY(0);
        xLabel.setTranslateZ(0);

        Text yLabel = new Text("Weight (kg)");
        yLabel.setFont(Font.font(18));
        yLabel.setFill(Color.BLACK);
        yLabel.setTranslateX(0);
        yLabel.setTranslateY(0);
        yLabel.setTranslateZ(baseLength + 25);

        Text zLabel = new Text("Probability of Hypertension");
        zLabel.setFont(Font.font(18));
        zLabel.setFill(Color.BLACK);
        zLabel.setRotate(-90);
        zLabel.setTranslateX(-35);
        zLabel.setTranslateY(-height - 20);
        zLabel.setTranslateZ(0);

        g.getChildren().addAll(xAxis, yAxis, zAxis, xLabel, yLabel, zLabel);
        return g;
    }

    // 0..baseSize 的平面网格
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

    // 返回一个 Group：彩色面 + 灰色 wireframe
    private Node createPerlinSurface() {
        TriangleMesh mesh = new TriangleMesh();

        int n = GRID_N;
        float dx = GRID_SIZE / (n - 1f);
        float dz = GRID_SIZE / (n - 1f);

        Perlin2D perlin = new Perlin2D(1337);

        // 顶点 + 纹理坐标（一一对应）
        for (int iy = 0; iy < n; iy++) {
            for (int ix = 0; ix < n; ix++) {
                float x = ix * dx;
                float z = iy * dz;

                double noise = perlin.noise(ix / 10.0, iy / 10.0);
                double norm = (noise + 1.0) / 2.0;        // [0,1]
                norm = Math.max(0.0, Math.min(1.0, norm));

                float y = (float) (-norm * HEIGHT_SCALE); // Z↑ → Y-

                mesh.getPoints().addAll(x, y, z);

                float u = 0.5f;
                float v = (float) (1.0 - norm);
                mesh.getTexCoords().addAll(u, v);
            }
        }

        for (int iy = 0; iy < n - 1; iy++) {
            for (int ix = 0; ix < n - 1; ix++) {
                int p0 = iy * n + ix;
                int p1 = p0 + 1;
                int p2 = p0 + n;
                int p3 = p2 + 1;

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

    // 垂直渐变纹理：下蓝上红，类似 matplotlib 的 jet
    private  static WritableImage createVerticalGradientTexture(int size) {
        WritableImage img = new WritableImage(1, size);
        PixelWriter pw = img.getPixelWriter();
        for (int y = 0; y < size; y++) {
            double t = (double) y / (size - 1);        // 0..1
            Color c = Color.hsb(240 - 240 * t, 1.0, 1.0);
            pw.setColor(0, size - 1 - y, c);           // 上红下蓝
        }
        return img;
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

    // 简单 2D Perlin 噪声
    public static class Perlin2D {
        private final int[] p = new int[512];

        public Perlin2D(int seed) {
            int[] perm = new int[256];
            java.util.Random rnd = new java.util.Random(seed);
            for (int i = 0; i < 256; i++) perm[i] = i;
            for (int i = 255; i > 0; i--) {
                int j = rnd.nextInt(i + 1);
                int tmp = perm[i];
                perm[i] = perm[j];
                perm[j] = tmp;
            }
            for (int i = 0; i < 256; i++) {
                p[i] = perm[i];
                p[256 + i] = perm[i];
            }
        }

        public double noise(double x, double y) {
            int xi = fastFloor(x) & 255;
            int yi = fastFloor(y) & 255;

            double xf = x - fastFloor(x);
            double yf = y - fastFloor(y);

            double u = fade(xf);
            double v = fade(yf);

            int aa = p[p[xi] + yi];
            int ab = p[p[xi] + yi + 1];
            int ba = p[p[xi + 1] + yi];
            int bb = p[p[xi + 1] + yi + 1];

            double x1 = lerp(grad(aa, xf, yf),     grad(ba, xf - 1, yf),     u);
            double x2 = lerp(grad(ab, xf, yf - 1), grad(bb, xf - 1, yf - 1), u);

            return lerp(x1, x2, v); // [-1,1]
        }

        private static int fastFloor(double x) {
            int xi = (int) x;
            return x < xi ? xi - 1 : xi;
        }

        private static double fade(double t) {
            return t * t * t * (t * (t * 6 - 15) + 10);
        }

        private static double lerp(double a, double b, double t) {
            return a + t * (b - a);
        }

        private static double grad(int hash, double x, double y) {
            int h = hash & 3;
            double u = (h & 1) == 0 ? x : -x;
            double v = (h & 2) == 0 ? y : -y;
            return u + v;
        }
    }

    // 方便用：假设 points.length 是平方数，自动算 nx, ny
    public static Node drawSurface(Number[][] points) {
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
    public static Node drawSurface(Number[][] points, int nx, int ny) {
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

    private Number[][] createPerlinDemoSurfaceData(int nx, int ny) {
        Number[][] data = new Number[nx * ny][3];

        double xMin = 0.0;
        double xMax = GRID_SIZE;
        double yMin = 0.0;
        double yMax = GRID_SIZE;

        double stepX = (xMax - xMin) / (nx - 1);
        double stepY = (yMax - yMin) / (ny - 1);

        Perlin2D perlin = new Perlin2D(1337);

        // 先算噪声并记录 min/max，方便归一化
        double[][] noiseArr = new double[ny][nx];
        double minNoise = Double.POSITIVE_INFINITY;
        double maxNoise = Double.NEGATIVE_INFINITY;

        for (int iy = 0; iy < ny; iy++) {
            for (int ix = 0; ix < nx; ix++) {
                // 这里用缩放后的坐标去采样噪声，控制“波纹”密度
                double nxNorm = ix / 10.0;
                double nyNorm = iy / 10.0;

                double noise = perlin.noise(nxNorm, nyNorm); // 大约在 [-1,1]
                noiseArr[iy][ix] = noise;

                if (noise < minNoise) minNoise = noise;
                if (noise > maxNoise) maxNoise = noise;
            }
        }

        boolean flat = (maxNoise == minNoise);

        // 填充 Number[][]: {x, y, z}
        int idx = 0;
        for (int iy = 0; iy < ny; iy++) {
            double yVal = yMin + iy * stepY;
            for (int ix = 0; ix < nx; ix++) {
                double xVal = xMin + ix * stepX;

                double noise = noiseArr[iy][ix];
                double norm = flat ? 0.5 : (noise - minNoise) / (maxNoise - minNoise); // 0..1
                norm = Math.max(0.0, Math.min(1.0, norm));

                double zVal = norm * HEIGHT_SCALE; // 高度 0..HEIGHT_SCALE

                data[idx][0] = xVal;
                data[idx][1] = yVal;
                data[idx][2] = zVal;
                idx++;
            }
        }

        return data;
    }



    public static void main(String[] args) {
        launch(args);
    }
}
