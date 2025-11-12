package com.tiandiyuntu.mapserver.plane;

import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;

import java.io.Serializable;

public class SerializableLineString implements Serializable {
    private static final long serialVersionUID = 1L;
    private final double[] coordinates;
    GeometryFactory geometryFactory = new GeometryFactory();

    public SerializableLineString(LineString lineString) {
        Coordinate[] coords = lineString.getCoordinates();
        this.coordinates = new double[coords.length * 2];
        for (int i = 0; i < coords.length; i++) {
            coordinates[i * 2] = coords[i].x;
            coordinates[i * 2 + 1] = coords[i].y;
        }
    }

    public LineString toLineString() {
        Coordinate[] coords = new Coordinate[coordinates.length / 2];
        for (int i = 0; i < coords.length; i++) {
            coords[i] = new Coordinate(coordinates[i * 2], coordinates[i * 2 + 1]);
        }
        return geometryFactory.createLineString(coords);
    }
}