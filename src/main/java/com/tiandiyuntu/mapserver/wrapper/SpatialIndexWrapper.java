package com.tiandiyuntu.mapserver.wrapper;

import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.index.strtree.STRtree;
import org.opengis.feature.simple.SimpleFeature;

import java.util.List;

public class SpatialIndexWrapper {
    private final STRtree index;

    public SpatialIndexWrapper() {
        this.index = new STRtree();
    }

    public void insert(Envelope envelope, SimpleFeature feature) {
        index.insert(envelope, feature);
    }

    @SuppressWarnings("unchecked")
    public List<SimpleFeature> query(Envelope envelope) {
        return index.query(envelope);
    }
}
