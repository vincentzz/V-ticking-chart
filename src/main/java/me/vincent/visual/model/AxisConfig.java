package me.vincent.visual.model;

import java.util.Optional;

public record AxisConfig(
        Optional<String> label,
        Optional<Number> floor,
        Optional<Number> ceiling,
        Optional<Scale> scale
        ) {
}
