package me.vincent.visual.model;

import java.util.LinkedHashMap;
import java.util.Map;

public record PlotRequest(
        String title,
        LinkedHashMap<String, AxisConfig> axes,
        Map<String, Number[][]> datasets
) {
    public PlotRequest {
        int dimension = axes.size();
        if (dimension == 0) {
            throw new RuntimeException("can not visualize zero dimension chart...");
        }
        datasets.values().forEach(points -> {
            for (Number[] point : points) {
                if (point.length != axes.size()) {
                    throw new RuntimeException("data dimension is violating axes definitions");
                }
            }
        });
    }
}
