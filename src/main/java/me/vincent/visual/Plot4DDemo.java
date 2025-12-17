package me.vincent.visual;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import me.vincent.visual.model.AxisConfig;
import me.vincent.visual.model.PlotRequest;
import me.vincent.visual.model.Scale;
import me.vincent.visual.plot.Plot3D;
import me.vincent.visual.plot.PlotND;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class Plot4DDemo extends Application {
    public static void main(String[] args) {
        launch(args);
    }

    Number[][] demoDataSet = new Number[][] {
            {1, 2.6, 3.2, 4.9},
            {1, 3.1, 4.9, 5.1},
            {2, 3.3, 5.1, 6.2},
            {2, 4.9, 6.2, 7.4},
            {3, 4.2, 7.4, 8.1},
            {3, 5.0, 8.1, 9.5},
    };

    Number[][] demoDataSet2 = new Number[][] {
            {2, 2.6, 2.2, 5.9},
            {2, 2.1, 5.9, 3.1},
            {3, 4.3, 3.1, 3.2},
            {4, 6.9, 3.2, 6.4},
            {8, 9.2, 6.4, 9.1},
            {9, 9.0, 9.1, 9.1},
    };

    @Override
    public void start(Stage primaryStage) throws Exception {
        StackPane root = new StackPane();
        PlotRequest pr = get4DPlotRequest();

        PlotND plotND = new PlotND(pr.title(), pr.axes(), pr.datasets());
        root.getChildren().setAll(List.of(plotND.plottingNode()));

        root.setStyle("-fx-background-color: #f4f4f5;");
        Scene scene = new Scene(root, 800, 800, true);

        plotND.applyDatasets(Map.of("dataset",  demoDataSet, "ds2", demoDataSet2));

        Thread t = new Thread(() -> {
            try {
                Thread.sleep(3000);
                Number[][] demoDataSet = new Number[][] {
                        {1, 3.6, 3.2, 2},
                        {1, 4.1, 4.9,2},
                        {2, 5.3, 5.1, 2},
                        {2, 6.9, 6.2, 5},
                        {3, 7.2, 7.4, 5},
                        {3, 8.0, 8.1, 5},
                };

                Number[][] demoDataSet2 = new Number[][] {
                        {2, 2.6, 4.2, 3},
                        {2, 2.1, 6.9, 3},
                        {3, 4.3, 5.1, 3},
                        {4, 6.9, 5.2,6},
                        {8, 9.2, 9.4, 6},
                        {9, 9.0, 9.1, 6},
                };

                Platform.runLater(() -> plotND.applyDatasets(Map.of("dataset",  demoDataSet, "ds2", demoDataSet2)));
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        t.start();

        primaryStage.setTitle("demo");
        primaryStage.setScene(scene);
        primaryStage.show();

    }

    public PlotRequest get4DPlotRequest() {
        AxisConfig x = new AxisConfig(
                Optional.of("x axis"),
                Optional.of(0),
                Optional.of(10),
                Optional.of(Scale.LINEAR)
        );
        AxisConfig y = new AxisConfig(
                Optional.of("y axis"),
                Optional.of(0),
                Optional.of(10),
                Optional.of(Scale.LINEAR)
        );

        AxisConfig z = new AxisConfig(
                Optional.of("z axis"),
                Optional.of(0),
                Optional.of(10),
                Optional.of(Scale.LINEAR)
        );

        AxisConfig w = new AxisConfig(
                Optional.of("w axis"),
                Optional.of(0),
                Optional.of(10),
                Optional.of(Scale.LINEAR)
        );

        LinkedHashMap axes = new LinkedHashMap<>();
        axes.put("x", x);
        axes.put("y", y);
        axes.put("z", z);
        axes.put("w", w);


        PlotRequest pr = new PlotRequest(
                "demo plot",
                axes,
                Map.of()
        );
        return pr;
    }

}
