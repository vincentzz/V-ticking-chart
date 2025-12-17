package me.vincent.visual.model;

import org.junit.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class PlotRequestTest {

    @Test
    public void plotRequestTest() {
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
                Map.of("dataset", new Number[][] {
                        {1,1,1},
                        {2,2,2},
                        {3,3,3}
                })
        );

        System.out.println(pr);
    }
}