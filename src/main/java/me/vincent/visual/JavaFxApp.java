package me.vincent.visual;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import me.vincent.visual.model.AxisConfig;
import me.vincent.visual.model.PlotRequest;
import me.vincent.visual.model.Scale;
import me.vincent.visual.plot.Plot3D;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class JavaFxApp extends Application {
    public static void main(String[] args) {
        launch(args);
    }


    @Override
    public void start(Stage primaryStage) throws Exception {
        StackPane root = new StackPane();

        PlotRequest pr = get3DPlotRequest();

        Plot3D plot3D = new Plot3D(pr.title(), pr.axes(), pr.datasets());

        root.getChildren().setAll(List.of(plot3D.plottingNode()));

        root.setStyle("-fx-background-color: #f4f4f5;");
        Scene scene = new Scene(root, 800, 600, true);

//        Thread t = new Thread(() -> {
//            try {
//                Thread.sleep(3000);
//                Platform.runLater(() -> {
//                    plot1D.applyDatasets(Map.of("dataset", new Number[][]{
//                            {2},
//                            {4},
//                            {30},
//                            {40}
//                    },
//                            "dataset2", new Number[][]{
//                                    {50},
//                                    {60},
//                                    {70},
//                                    {80}
//                            }));
//                });
//            } catch (Exception e) {
//                throw new RuntimeException(e);
//            }
//        });
//        t.start();

        primaryStage.setTitle("demo");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    public PlotRequest get1DPlotRequest() {
        AxisConfig x = new AxisConfig(
                Optional.of("x axis"),
                Optional.of(1),
                Optional.of(1024),
                Optional.of(Scale.LOG_2)
        );

        LinkedHashMap axes = new LinkedHashMap<>();
        axes.put("x", x);

        PlotRequest pr = new PlotRequest(
                "demo axis",
                axes,
                Map.of("dataset", new Number[][]{
                        {2},
                        {16},
                        {256},
                        {512}
                })
        );
        return pr;
    }

    public PlotRequest get3DPlotRequest() {
        AxisConfig x = new AxisConfig(
                Optional.of("x axis"),
                Optional.of(0),
                Optional.of(100),
                Optional.of(Scale.LINEAR)
        );
        AxisConfig y = new AxisConfig(
                Optional.of("y axis"),
                Optional.of(0),
                Optional.of(100),
                Optional.of(Scale.LINEAR)
        );

        AxisConfig z = new AxisConfig(
                Optional.of("z axis"),
                Optional.of(0),
                Optional.of(100),
                Optional.of(Scale.LINEAR)
        );

        LinkedHashMap axes = new LinkedHashMap<>();
        axes.put("x", x);
        axes.put("y", y);
        axes.put("z", z);


        PlotRequest pr = new PlotRequest(
                "demo plot",
                axes,
                Map.of("dataset", new Number[][]{
                        {10, 20, 40},
                        {40, 50, 60},
                        {70, 80, 90}
                })
        );
        return pr;
    }

    public PlotRequest get2DPlotRequest() {
        AxisConfig x = new AxisConfig(
                Optional.of("x axis"),
                Optional.of(0.000001),
                Optional.of(1024),
                Optional.of(Scale.LOG_2)
        );
        AxisConfig y = new AxisConfig(
                Optional.of("y axis"),
                Optional.of(1),
                Optional.of(100000000),
                Optional.of(Scale.LOG_10)
        );



        LinkedHashMap axes = new LinkedHashMap<>();
        axes.put("x", x);
        axes.put("y", y);

        PlotRequest pr = new PlotRequest(
                "demo plot",
                axes,
                Map.of("dataset", new Number[][]{
                        {3, 200000},
                        {600, 300000},
                        {900, 600000000}
                })
        );
        return pr;
    }
}
