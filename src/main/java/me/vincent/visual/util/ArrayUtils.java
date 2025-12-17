package me.vincent.visual.util;

public class ArrayUtils {

    public static Number[][] dimensionReduction(Number[][] original, Integer[] selection) {
        Number[][] newArray = new Number[original.length][selection.length];
        for (int i = 0 ; i < original.length; i++) {
            for (int j = 0; j< selection.length; j++) {
                newArray[i][j] = original[i][selection[j]];
            }
        }
        return newArray;
    }
}
