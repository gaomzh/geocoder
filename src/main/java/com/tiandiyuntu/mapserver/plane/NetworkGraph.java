package com.tiandiyuntu.mapserver.plane;

import com.tiandiyuntu.mapserver.wps.PathPlanningProcess;
import org.locationtech.jts.geom.LineString;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class NetworkGraph implements Serializable {
    private static final long serialVersionUID = 1L;
    private final Map<String, NetworkNode> nodes = new HashMap<>();
    private final List<SerializableLineString> edges = new ArrayList<>();
    private final String layerName;
    private final long buildTime;

    public NetworkGraph(String layerName) {
        this.layerName = layerName;
        this.buildTime = System.currentTimeMillis();
    }

    public void addNode(NetworkNode node) {
        nodes.put(node.getId(), node);
    }

    public NetworkNode getNode(String id) {
        return nodes.get(id);
    }

    public void addEdge(LineString edge) {
        edges.add(new SerializableLineString(edge));
    }

    public Map<String, NetworkNode> getNodes() {
        return nodes;
    }

    public List<LineString> getEdges() {
        List<LineString> result = new ArrayList<>();
        for (SerializableLineString sEdge : edges) {
            result.add(sEdge.toLineString());
        }
        return result;
    }

    public String getLayerName() { return layerName; }
    public long getBuildTime() { return buildTime; }
}