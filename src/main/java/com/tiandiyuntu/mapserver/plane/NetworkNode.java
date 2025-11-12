package com.tiandiyuntu.mapserver.plane;

import com.tiandiyuntu.mapserver.wps.PathPlanningProcess;
import org.locationtech.jts.geom.Point;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

public class NetworkNode implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id;
    private final Point geometry;
    private final Map<String, EdgeInfo> neighbors; // 邻居节点ID -> 边信息

    public NetworkNode(String id, Point geometry) {
        this.id = id;
        this.geometry = geometry;
        this.neighbors = new HashMap<>();
    }

    public String getId() { return id; }
    public Point getGeometry() { return geometry; }
    public Map<String, EdgeInfo> getNeighbors() { return neighbors; }

    public void addNeighbor(String neighborId, double distance, Integer speedClass) {
        neighbors.put(neighborId, new EdgeInfo(distance, speedClass));
    }
}
