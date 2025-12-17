package me.vincent.visual.plot;

import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import me.vincent.visual.model.AxisConfig;
import me.vincent.visual.util.ArrayUtils;

import java.security.InvalidParameterException;
import java.util.*;
import java.util.stream.Stream;

public final class PlotND extends Plottable {
    private Plottable plottable;
    private Integer[] plottingIndex;
    private VBox root;
    private Map<String, Integer> axisIndex = new HashMap<>();

    private final Map<Integer, Slider> axisSliders = new LinkedHashMap<>();
    private final Map<Integer, Double> sliceTargets = new LinkedHashMap<>();

    public PlotND(String title, LinkedHashMap<String, AxisConfig> axes, Map<String, Number[][]> datasets) {
        super(title, axes, datasets);
        this.datasets.putAll(datasets);
        int axisIndexNum = 0;
        for (Map.Entry<String, AxisConfig> axisEntry : axes.entrySet()) {
            axisIndex.put(axisEntry.getKey(), axisIndexNum++);
        }
        List<String> plottingAxisNames = axes.keySet().stream().limit(3).toList();
        updatePlottable(plottingAxisNames);
    }


    private void updatePlottable(List<String> axisNames) {
        Integer[] indexes = axisNames.stream().map(n -> Objects.requireNonNull(axisIndex.get(n))).toArray(s -> new Integer[s]);

        LinkedHashMap<String, AxisConfig> plottingAxes = new LinkedHashMap<>();
        for (String axisName : axisNames) {
            plottingAxes.put(axisName, axes().get(axisName));
        }

        LinkedHashMap<String, Number[][]> plottingDataSets = new LinkedHashMap<>();
        for (Map.Entry<String, Number[][]> dataset : datasets.entrySet()) {
            Number[][] reducedDataset = ArrayUtils.dimensionReduction(dataset.getValue(), indexes);
            plottingDataSets.put(dataset.getKey(), reducedDataset);
        }

        plottable = switch (indexes.length) {
            case 1 -> new Plot1D(title(), plottingAxes, plottingDataSets);
            case 2 -> new Plot2D(title(), plottingAxes, plottingDataSets);
            case 3 -> new Plot3DDD(title(), plottingAxes, plottingDataSets);
            default -> throw new InvalidParameterException("cannot plot more than 3D dimensions. axes: " + axisNames);
        };
        plottingIndex = indexes;
    }


    @Override
    public void applyDatasets(Map<String, Number[][]> newDatasets) {
        this.datasets.putAll(newDatasets);
        rerender();
    }

    @Override
    public Node plottingNode() {
        if (root == null) {
            root = buildVBox();
        }
        return root;
    }

    private VBox buildVBox() {
        VBox vbox = new VBox(8);
        vbox.setPadding(new Insets(8));
        vbox.setFillWidth(true);
        vbox.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        HBox controls = new HBox(6);
        Button deductButton = new Button("-");
        Button promoteButton = new Button("+");
        controls.getChildren().addAll(deductButton, promoteButton);
        vbox.getChildren().add(controls);

        deductButton.setOnAction(evt -> {
            List<String> choices = new ArrayList<>(plottable.axes().keySet());
            if (choices.isEmpty()) {
                return;
            }
            showChoice("Select axis to remove", choices).ifPresent(this::dimensionDeduct);
        });

        promoteButton.setOnAction(evt -> {
            List<String> choices = axes().keySet().stream()
                    .filter(a -> !plottable.axes().containsKey(a))
                    .toList();
            if (choices.isEmpty()) {
                return;
            }
            showChoice("Select axis to add", choices).ifPresent(this::dimensionPromote);
        });

        Node plotNode = plottable.plottingNode();
        StackPane plotWrapper = new StackPane(plotNode);
        plotWrapper.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        VBox.setVgrow(plotWrapper, Priority.ALWAYS);

        vbox.getChildren().add(plotWrapper);
        axisSliders.clear();
        sliceTargets.clear();

        if (axes().size() > plottable.axes().size()) {
            List<String> slidingAxisNames = axes().keySet().stream().filter(axisName -> !plottable.axes().containsKey(axisName)).toList();
            for (String axisName : slidingAxisNames) {
                int axisIdx = axisIndex.get(axisName);
                AxisConfig axisConfig = axes().get(axisName);
                Range range = resolveRange(axisIdx, axisConfig);
                Slider slider = buildSlider(range);
                axisSliders.put(axisIdx, slider);
                sliceTargets.put(axisIdx, slider.getValue());
                slider.valueProperty().addListener((obs, ov, nv) -> {
                    sliceTargets.put(axisIdx, nv.doubleValue());
                    rerender();
                });
                Label label = new Label();
                label.textProperty().bind(Bindings.format("%s: %.2f", axisName, slider.valueProperty()));
                vbox.getChildren().add(new VBox(2, label, slider));
            }
        }
        return vbox;
    }

    private Optional<String> showChoice(String title, List<String> options) {
        ChoiceDialog<String> dialog = new ChoiceDialog<>(options.getFirst(), options);
        dialog.setTitle(title);
        dialog.setHeaderText(null);
        dialog.setContentText(null);
        return dialog.showAndWait();
    }


    public void dimensionDeduct(String axisName) {
        if (!plottable.axes().containsKey(axisName)) {
            throw new InvalidParameterException(axisName + " axis name is not plotting...");
        }
        List<String> newAxisNames = plottable.axes().keySet().stream().filter(n -> !n.equals(axisName)).toList();
        updatePlottable(newAxisNames);
        root.getChildren().setAll(buildVBox().getChildren());
        plottable.applyDatasets(Map.of());
    }

    public void dimensionPromote(String axisName) {
        if (plottable.axes().containsKey(axisName)) {
            throw new InvalidParameterException(axisName + " axis name is already plotting...");
        }
        if (!axes().containsKey(axisName)) {
            throw new InvalidParameterException(axisName + " axis name is not valid...");
        }

        List<String> newAxisNames = axes().keySet().stream().filter(n -> plottable.axes().containsKey(n) || axisName.equals(n)).toList();
        updatePlottable(newAxisNames);
        root.getChildren().setAll(buildVBox().getChildren());
        plottable.applyDatasets(Map.of());
    }


    private void rerender() {
        if (datasets == null) {
            return;
        }
        if (axes().size() <= 3) {
            plottable.applyDatasets(datasets);
            return;
        }
        LinkedHashMap<String, Number[][]> reduced = new LinkedHashMap<>();
        for (Map.Entry<String, Number[][]> entry : datasets.entrySet()) {
            reduced.put(entry.getKey(), reduceDataset(entry.getValue()));
        }
        plottable.applyDatasets(reduced);
        if (root != null && !root.getChildren().contains(plottable.plottingNode())) {
            root.getChildren().add(0, plottable.plottingNode());
        }
    }

    private Number[][] reduceDataset(Number[][] original) {
        if (sliceTargets.isEmpty()) {
            return ArrayUtils.dimensionReduction(original, plottingIndex);
        }
        double bestScore = Double.MAX_VALUE;
        List<Number[]> kept = new ArrayList<>();
        for (Number[] point : original) {
            double score = 0d;
            for (Map.Entry<Integer, Double> slice : sliceTargets.entrySet()) {
                double diff = Math.abs(point[slice.getKey()].doubleValue() - slice.getValue());
                score += diff;
            }
            if (score < bestScore - 1e-9) {
                bestScore = score;
                kept.clear();
                kept.add(point);
            } else if (Math.abs(score - bestScore) < 1e-9) {
                kept.add(point);
            }
        }
        Number[][] selected = kept.isEmpty() ? original : kept.toArray(Number[][]::new);
        return ArrayUtils.dimensionReduction(selected, plottingIndex);
    }

    private Slider buildSlider(Range range) {
        Slider slider = new Slider(range.min(), range.max(), (range.min() + range.max()) / 2d);
        slider.setShowTickLabels(true);
        slider.setShowTickMarks(true);
        slider.setMajorTickUnit((range.max() - range.min()) / 4d);
        return slider;
    }

    private Range resolveRange(int axisIdx, AxisConfig axisConfig) {
        double dataMin = Double.POSITIVE_INFINITY;
        double dataMax = Double.NEGATIVE_INFINITY;
        if (datasets != null) {
            for (Number[][] data : datasets.values()) {
                for (Number[] row : data) {
                    double v = row[axisIdx].doubleValue();
                    dataMin = Math.min(dataMin, v);
                    dataMax = Math.max(dataMax, v);
                }
            }
        }
        if (dataMin == Double.POSITIVE_INFINITY) {
            dataMin = 0d;
            dataMax = 1d;
        }
        double floor = axisConfig.floor().map(Number::doubleValue).orElse(dataMin);
        double ceil = axisConfig.ceiling().map(Number::doubleValue).orElse(dataMax);
        if (floor == ceil) {
            ceil = floor + 1d;
        }
        return new Range(floor, ceil);
    }

    private record Range(double min, double max) {
    }
}
