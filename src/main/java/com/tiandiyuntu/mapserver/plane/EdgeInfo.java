package com.tiandiyuntu.mapserver.plane;

import java.io.Serializable;

public class EdgeInfo implements Serializable {
    private static final long serialVersionUID = 1L;
    public final double distance;
    public final Integer speedClass;
    public EdgeInfo(double distance, Integer speedClass) {
        this.distance = distance;
        this.speedClass = speedClass;
    }
}