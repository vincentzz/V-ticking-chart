package me.vincent.visual.plot;

import javafx.scene.Node;
import me.vincent.visual.model.AxisConfig;

import java.util.LinkedHashMap;
import java.util.Map;

public sealed abstract class Plottable permits Plot1D, Plot2D, Plot3D, PlotND, Plot3DD,Plot3DDD {
    private String title;
    private LinkedHashMap<String, AxisConfig> axes;
    protected Map<String, Number[][]> datasets = new LinkedHashMap<>();

    protected Plottable(String title, LinkedHashMap<String, AxisConfig> axes, Map<String, Number[][]> datasets) {
        this.title = title;
        this.axes = axes;
        this.datasets.putAll(datasets);
    }

    public String title() {
        return title;
    }

    public LinkedHashMap<String, AxisConfig> axes() {
        return axes;
    }

    public Map<String, Number[][]> datasets() {
        return datasets;
    }

    public abstract void applyDatasets(Map<String, Number[][]> datasets);

    public abstract Node plottingNode();
}
