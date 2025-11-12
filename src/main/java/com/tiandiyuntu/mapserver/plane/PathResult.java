package com.tiandiyuntu.mapserver.plane;

import com.tiandiyuntu.mapserver.wps.PathPlanningProcess;
import org.locationtech.jts.geom.Point;

import java.util.List;

public class PathResult {
    private final List<Point> path;
    private final double totalWeight; // 代价（如秒）
    private final int nodeCount;
    private final List<RoadSegment> roadSegments;
    private final double realDistance; // 新增：真实距离
    private String start;
    private String end;
    private String waypoints;
    public PathResult(List<Point> path, double totalWeight, int nodeCount, List<RoadSegment> roadSegments, double realDistance, String start, String end, String waypoints) {
        this.path = path;
        this.totalWeight = totalWeight;
        this.nodeCount = nodeCount;
        this.roadSegments = roadSegments;
        this.realDistance = realDistance;
        this.start = start;
        this.end = end;
        this.waypoints = waypoints;
    }
    public PathResult(List<Point> path, double totalWeight, int nodeCount, List<RoadSegment> roadSegments, double realDistance) {
        this.path = path;
        this.totalWeight = totalWeight;
        this.nodeCount = nodeCount;
        this.roadSegments = roadSegments;
        this.realDistance = realDistance;
    }
    public List<Point> getPath() { return path; }
    public double getTotalWeight() { return totalWeight; }
    public int getNodeCount() { return nodeCount; }
    public List<RoadSegment> getRoadSegments() { return roadSegments; }
    public double getRealDistance() { return realDistance; }

    public String getWaypoints() {
        return waypoints;
    }

    public String getEnd() {
        return end;
    }

    public String getStart() {
        return start;
    }
}