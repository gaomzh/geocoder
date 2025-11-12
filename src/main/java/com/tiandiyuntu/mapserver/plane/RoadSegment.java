package com.tiandiyuntu.mapserver.plane;

import org.locationtech.jts.geom.Point;

public class RoadSegment {
    private final Point startPoint;
    private final Point endPoint;
    private final double distance;
    private final Integer direction;
    private final Integer speedClass;

    public RoadSegment(Point startPoint, Point endPoint, double distance, Integer direction, Integer speedClass) {
        this.startPoint = startPoint;
        this.endPoint = endPoint;
        this.distance = distance;
        this.direction = direction;
        this.speedClass = speedClass;
    }

    public Point getStartPoint() { return startPoint; }
    public Point getEndPoint() { return endPoint; }
    public double getDistance() { return distance; }
    public Integer getDirection() { return direction; }
    public Integer getSpeedClass() { return speedClass; }

    public String getDirectionText() {
        if (direction == null) return "未知";
        switch (direction) {
            case 1: return "双向";
            case 2: return "顺向";
            case 3: return "逆向";
            default: return "未知";
        }
    }

    public String getSpeedClassText() {
        if (speedClass == null) return "未知";
        switch (speedClass) {
            case 1: return ">130km/h";
            case 2: return "100-130km/h";
            case 3: return "90-100km/h";
            case 4: return "70-90km/h";
            case 5: return "50-70km/h";
            case 6: return "30-50km/h";
            case 7: return "11-30km/h";
            case 8: return "<11km/h";
            default: return "未知";
        }
    }
}
