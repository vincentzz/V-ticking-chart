package me.vincent.visual;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import me.vincent.visual.model.AxisConfig;
import me.vincent.visual.model.PlotRequest;
import me.vincent.visual.model.Scale;
import me.vincent.visual.plot.Plot3DDD;
import me.vincent.visual.plot.PlotND;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class Plot5DDDemo extends Application {
    public static void main(String[] args) {
        launch(args);
    }

    Number[][] surface = new Number[][]{
            {0, 0, 52.1}, {0, 10, 54.3}, {0, 20, 57.8}, {0, 30, 61.2}, {0, 40, 63.0}, {0, 50, 61.4}, {0, 60, 58.2}, {0, 70, 54.9}, {0, 80, 52.6}, {0, 90, 51.0}, {0, 100, 50.4},

            {10, 0, 53.4}, {10, 10, 56.8}, {10, 20, 61.0}, {10, 30, 65.2}, {10, 40, 67.5}, {10, 50, 65.9}, {10, 60, 61.8}, {10, 70, 57.9}, {10, 80, 54.8}, {10, 90, 53.0}, {10, 100, 52.2},

            {20, 0, 55.9}, {20, 10, 60.1}, {20, 20, 65.4}, {20, 30, 70.3}, {20, 40, 73.1}, {20, 50, 71.0}, {20, 60, 66.2}, {20, 70, 61.0}, {20, 80, 57.3}, {20, 90, 55.1}, {20, 100, 54.0},

            {30, 0, 58.1}, {30, 10, 63.0}, {30, 20, 69.1}, {30, 30, 74.6}, {30, 40, 77.8}, {30, 50, 75.4}, {30, 60, 70.0}, {30, 70, 64.1}, {30, 80, 59.8}, {30, 90, 57.3}, {30, 100, 56.0},

            {40, 0, 59.0}, {40, 10, 64.4}, {40, 20, 70.6}, {40, 30, 76.0}, {40, 40, 79.1}, {40, 50, 76.8}, {40, 60, 71.6}, {40, 70, 65.8}, {40, 80, 61.5}, {40, 90, 59.0}, {40, 100, 57.8},

            {50, 0, 57.2}, {50, 10, 61.8}, {50, 20, 67.1}, {50, 30, 71.6}, {50, 40, 74.0}, {50, 50, 72.1}, {50, 60, 68.0}, {50, 70, 63.5}, {50, 80, 59.9}, {50, 90, 57.6}, {50, 100, 56.3},

            {60, 0, 54.1}, {60, 10, 57.9}, {60, 20, 62.4}, {60, 30, 66.1}, {60, 40, 68.0}, {60, 50, 66.5}, {60, 60, 63.1}, {60, 70, 59.4}, {60, 80, 56.7}, {60, 90, 54.9}, {60, 100, 53.8},

            {70, 0, 51.2}, {70, 10, 54.1}, {70, 20, 57.6}, {70, 30, 60.6}, {70, 40, 62.1}, {70, 50, 61.0}, {70, 60, 58.4}, {70, 70, 55.5}, {70, 80, 53.4}, {70, 90, 51.9}, {70, 100, 51.0},

            {80, 0, 49.0}, {80, 10, 51.5}, {80, 20, 54.6}, {80, 30, 57.2}, {80, 40, 58.6}, {80, 50, 57.8}, {80, 60, 55.7}, {80, 70, 53.3}, {80, 80, 51.6}, {80, 90, 50.4}, {80, 100, 49.8},

            {90, 0, 47.6}, {90, 10, 49.8}, {90, 20, 52.4}, {90, 30, 54.7}, {90, 40, 56.0}, {90, 50, 55.4}, {90, 60, 53.7}, {90, 70, 51.7}, {90, 80, 50.2}, {90, 90, 49.2}, {90, 100, 48.7},

            {100, 0, 46.9}, {100, 10, 48.8}, {100, 20, 51.0}, {100, 30, 53.1}, {100, 40, 54.3}, {100, 50, 53.8}, {100, 60, 52.3}, {100, 70, 50.6}, {100, 80, 49.4}, {100, 90, 48.6}, {100, 100, 48.2}
    };

    @Override
    public void start(Stage primaryStage) throws Exception {
        StackPane root = new StackPane();
        PlotRequest pr = get5DPlotRequest();

        PlotND plotND = new PlotND(pr.title(), pr.axes(), pr.datasets());
        root.getChildren().setAll(List.of(plotND.plottingNode()));

        root.setStyle("-fx-background-color: #f4f4f5;");
        Scene scene = new Scene(root, 960, 720, true);

        Number[][] scaledSurface = new Number[surface.length][5];
        for (int i = 0; i < surface.length; i++) {
            for (int j = 0; j<3; j++) {
                scaledSurface[i][j] = surface[i][j].doubleValue() * 4D;
            }

            scaledSurface[i][3] = 1.0;
            scaledSurface[i][4] = 1.0;
        }

        plotND.applyDatasets(Map.of("surface", scaledSurface));
//        plot3D.applyDatasets(Map.of("dataset", demoDataSet, "ds2", demoDataSet2));

        Thread t = new Thread(() -> {
            try {
                while(true) {
                    Thread.sleep(8L);
                    for (Number[] point : scaledSurface) {
                        point[2] = ((double)point[2]) + ThreadLocalRandom.current().nextDouble(-1.0, 1.0);
                    }
                    Platform.runLater(() -> plotND.applyDatasets(Map.of("surface", scaledSurface)));
                }
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });

        t.setDaemon(true);
        t.start();

//        Thread t2 = new Thread(() -> {
//            try {
//                Thread.sleep(5000L);
//                Platform.runLater(() -> plotND.dimensionDeduct("y"));
//                Thread.sleep(5000L);
//                Platform.runLater(() -> plotND.dimensionPromote("y"));
//            } catch (Exception e) {
//                throw new RuntimeException(e);
//            }
//        });
//
//        t2.setDaemon(true);
//        t2.start();


        primaryStage.setTitle("demo");
        primaryStage.setScene(scene);
        primaryStage.show();

    }

    public PlotRequest get5DPlotRequest() {
        AxisConfig x = new AxisConfig(
                Optional.of("x axis"),
                Optional.of(0),
                Optional.of(400),
                Optional.of(Scale.LINEAR)
        );
        AxisConfig y = new AxisConfig(
                Optional.of("y axis"),
                Optional.of(0),
                Optional.of(400),
                Optional.of(Scale.LINEAR)
        );

        AxisConfig z = new AxisConfig(
                Optional.of("z axis"),
                Optional.of(0),
                Optional.of(400),
                Optional.of(Scale.LINEAR)
        );

        AxisConfig w = new AxisConfig(
                Optional.of("w axis"),
                Optional.of(0),
                Optional.of(400),
                Optional.of(Scale.LINEAR)
        );

        AxisConfig u = new AxisConfig(
                Optional.of("u axis"),
                Optional.of(0),
                Optional.of(400),
                Optional.of(Scale.LINEAR)
        );

        LinkedHashMap axes = new LinkedHashMap<>();
        axes.put("x", x);
        axes.put("y", y);
        axes.put("z", z);
        axes.put("w", w);
        axes.put("u", u);


        PlotRequest pr = new PlotRequest(
                "demo plot",
                axes,
                Map.of()
        );
        return pr;
    }

}
