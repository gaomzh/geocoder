package com.tiandiyuntu.mapserver.standalone;

import org.geotools.data.DataStore;
import org.geotools.data.DataStoreFinder;
import org.geotools.data.simple.SimpleFeatureCollection;
import org.geotools.data.simple.SimpleFeatureIterator;
import org.geotools.data.simple.SimpleFeatureSource;
import org.geotools.factory.CommonFactoryFinder;
import org.geotools.filter.text.cql2.CQL;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.index.strtree.STRtree;
import org.opengis.feature.simple.SimpleFeature;
import org.opengis.feature.simple.SimpleFeatureType;
import org.opengis.filter.Filter;
import org.opengis.filter.FilterFactory2;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 独立版本的GeoServer图层地理编码器，不依赖于GeoServer环境
 * 通过WFS服务直接读取GeoServer发布的图层进行地理编码和逆地理编码
 */
public class GeoServerLayerGeocoder {

    // 缓存已加载的空间索引，避免重复构建
    private static final Map<String, SpatialIndexWrapper> spatialIndexCache = new ConcurrentHashMap<>();
    
    // 几何工厂，用于创建几何对象
    private final GeometryFactory geometryFactory = new GeometryFactory();
    
    /**
     * 根据关键词在GeoServer图层中查找匹配的POI，并返回其几何位置
     * @param keyword 要搜索的关键词（名称/地址）
     * @param wfsUrl WFS服务URL（例如 "http://localhost:8080/geoserver/wfs"）
     * @param layerName 图层名称（例如 "workspace:layer"）
     * @param attributeName 用于搜索的属性列名（例如 "NAME"）
     * @param fuzzyMatch 是否使用模糊匹配（包含关系）
     * @param maxResults 最大返回结果数量
     * @return 匹配的POI的几何对象
     * @throws Exception 如果图层未找到或处理出错
     */
    public Geometry geocodeFromWFS(String keyword, String wfsUrl, String layerName, String attributeName, 
                                  boolean fuzzyMatch, int maxResults) throws Exception {
        
        // 构建WFS连接参数
        Map<String, Serializable> connect = new HashMap<>();
        connect.put("url", wfsUrl);
        connect.put("typeName", layerName);

        DataStore dataStore = null;
        try {
            dataStore = DataStoreFinder.getDataStore(connect);
            if (dataStore == null) {
                throw new Exception("Cannot connect to WFS service: " + wfsUrl);
            }
            
            String typeName = dataStore.getTypeNames()[0];
            SimpleFeatureSource featureSource = dataStore.getFeatureSource(typeName);

            FilterFactory2 ff = CommonFactoryFinder.getFilterFactory2();
            Filter filter;
            
            // 构建查询条件
            if (fuzzyMatch) {
                // 使用LIKE和通配符'%'进行模糊匹配，ILIKE为不区分大小写
                filter = CQL.toFilter(attributeName + " ILIKE '%" + keyword + "%'");
            } else {
                // 精确匹配
                filter = CQL.toFilter(attributeName + " = '" + keyword + "'");
            }

            SimpleFeatureCollection features = featureSource.getFeatures(filter);

            if (!features.isEmpty()) {
                if (maxResults == 1) {
                    // 返回第一个匹配项的几何
                    SimpleFeatureIterator iterator = null;
                    try {
                        iterator = features.features();
                        if (iterator.hasNext()) {
                            SimpleFeature feature = iterator.next();
                            return (Geometry) feature.getDefaultGeometry();
                        }
                    } finally {
                        if (iterator != null) {
                            iterator.close();
                        }
                    }
                } else {
                    // 返回多个结果的合并几何
                    List<Geometry> geometries = new ArrayList<>();
                    SimpleFeatureIterator iterator = null;
                    try {
                        iterator = features.features();
                        int count = 0;
                        while (iterator.hasNext() && count < maxResults) {
                            SimpleFeature feature = iterator.next();
                            Geometry geom = (Geometry) feature.getDefaultGeometry();
                            if (geom != null) {
                                geometries.add(geom);
                                count++;
                            }
                        }
                    } finally {
                        if (iterator != null) {
                            iterator.close();
                        }
                    }
                    
                    if (!geometries.isEmpty()) {
                        if (geometries.size() == 1) {
                            return geometries.get(0);
                        } else {
                            // 创建几何集合
                            return geometryFactory.createGeometryCollection(
                                    geometries.toArray(new Geometry[0]));
                        }
                    }
                }
            }
            return null; // 未找到
        } finally {
            if (dataStore != null) {
                dataStore.dispose();
            }
        }
    }

    /**
     * 根据给定的坐标点，在GeoServer图层中查找最近的POI
     * @param point 输入的坐标点
     * @param wfsUrl WFS服务URL
     * @param layerName 图层名称
     * @param resultAttributeName 要返回的属性列名（例如 "NAME"）
     * @param tolerance 搜索半径（单位与图层坐标系一致）
     * @param additionalAttributes 是否返回额外的属性信息
     * @return 最近的POI的属性值
     * @throws Exception 如果图层未找到或处理出错
     */
    public String reverseGeocodeFromWFS(Point point, String wfsUrl, String layerName, String resultAttributeName,
                                       double tolerance, boolean additionalAttributes) throws Exception {

        // 构建WFS连接参数
        Map<String, Serializable> connect = new HashMap<>();
        connect.put("url", wfsUrl);
        connect.put("typeName", layerName);

        DataStore dataStore = null;
        try {
            dataStore = DataStoreFinder.getDataStore(connect);
            if (dataStore == null) {
                throw new Exception("Cannot connect to WFS service: " + wfsUrl);
            }
            
            String typeName = dataStore.getTypeNames()[0];
            SimpleFeatureSource featureSource = dataStore.getFeatureSource(typeName);

            // 获取或创建空间索引
            SpatialIndexWrapper indexWrapper = getSpatialIndex(layerName, featureSource);
            
            // 创建搜索范围
            Envelope searchEnvelope = new Envelope(point.getCoordinate());
            searchEnvelope.expandBy(tolerance);
            
            // 使用空间索引查询
            List<SimpleFeature> candidateFeatures = indexWrapper.query(searchEnvelope);
            
            SimpleFeature closestFeature = null;
            double minDistance = Double.MAX_VALUE;

            // 找出最近的要素
            for (SimpleFeature feature : candidateFeatures) {
                Geometry geom = (Geometry) feature.getDefaultGeometry();
                if (geom != null) {
                    double distance = geom.distance(point);
                    if (distance < minDistance && distance <= tolerance) {
                        minDistance = distance;
                        closestFeature = feature;
                    }
                }
            }

            if (closestFeature != null) {
                Object attributeValue = closestFeature.getAttribute(resultAttributeName);
                if (additionalAttributes) {
                    // 返回包含多个属性的结果
                    StringBuilder result = new StringBuilder();
                    result.append(attributeValue != null ? attributeValue.toString() : "Attribute not found");
                    
                    // 添加距离信息
                    result.append(" (距离: ").append(String.format("%.2f", minDistance)).append(")");
                    
                    // 添加其他属性
                    SimpleFeatureType featureType = closestFeature.getFeatureType();
                    for (int i = 0; i < featureType.getAttributeCount(); i++) {
                        String attrName = featureType.getDescriptor(i).getLocalName();
                        if (!attrName.equals(resultAttributeName) && 
                            !attrName.equalsIgnoreCase("the_geom") && 
                            !attrName.equalsIgnoreCase("geometry")) {
                            Object attrValue = closestFeature.getAttribute(i);
                            if (attrValue != null) {
                                result.append("\n").append(attrName).append(": ").append(attrValue);
                            }
                        }
                    }
                    
                    return result.toString();
                } else {
                    // 只返回指定的属性值
                    return attributeValue != null ? attributeValue.toString() : "Attribute not found";
                }
            }
            
            return "No feature found within the specified tolerance.";
        } finally {
            if (dataStore != null) {
                dataStore.dispose();
            }
        }
    }
    
    /**
     * 批量地理编码，处理多个关键词
     * @param keywords 要搜索的关键词列表，以逗号分隔
     * @param wfsUrl WFS服务URL
     * @param layerName 图层名称
     * @param attributeName 用于搜索的属性列名
     * @return 匹配的POI的几何对象集合
     * @throws Exception 如果图层未找到或处理出错
     */
    public Geometry batchGeocodeFromWFS(String keywords, String wfsUrl, String layerName, String attributeName) throws Exception {

        if (keywords == null || keywords.trim().isEmpty()) {
            throw new Exception("Keywords cannot be empty");
        }
        
        String[] keywordArray = keywords.split(",");
        List<Geometry> results = new ArrayList<>();
        
        for (String keyword : keywordArray) {
            Geometry geom = geocodeFromWFS(keyword.trim(), wfsUrl, layerName, attributeName, true, 1);
            if (geom != null) {
                results.add(geom);
            }
        }
        
        if (results.isEmpty()) {
            return null;
        } else if (results.size() == 1) {
            return results.get(0);
        } else {
            return geometryFactory.createGeometryCollection(results.toArray(new Geometry[0]));
        }
    }
    
    /**
     * 空间查询，查找指定区域内的所有POI
     * @param searchArea 搜索区域几何
     * @param wfsUrl WFS服务URL
     * @param layerName 图层名称
     * @param attributeName 要返回的属性列名
     * @return 区域内POI的几何对象集合
     * @throws Exception 如果图层未找到或处理出错
     */
    public Geometry spatialQueryFromWFS(Geometry searchArea, String wfsUrl, String layerName, String attributeName) throws Exception {

        // 构建WFS连接参数
        Map<String, Serializable> connect = new HashMap<>();
        connect.put("url", wfsUrl);
        connect.put("typeName", layerName);

        DataStore dataStore = null;
        try {
            dataStore = DataStoreFinder.getDataStore(connect);
            if (dataStore == null) {
                throw new Exception("Cannot connect to WFS service: " + wfsUrl);
            }
            
            String typeName = dataStore.getTypeNames()[0];
            SimpleFeatureSource featureSource = dataStore.getFeatureSource(typeName);

            // 构建空间查询
            FilterFactory2 ff = CommonFactoryFinder.getFilterFactory2();
            Filter filter = ff.intersects(ff.property(featureSource.getSchema().getGeometryDescriptor().getLocalName()), 
                                         ff.literal(searchArea));

            SimpleFeatureCollection features = featureSource.getFeatures(filter);
            List<Geometry> results = new ArrayList<>();

            SimpleFeatureIterator iterator = null;
            try {
                iterator = features.features();
                while (iterator.hasNext()) {
                    SimpleFeature feature = iterator.next();
                    Geometry geom = (Geometry) feature.getDefaultGeometry();
                    if (geom != null) {
                        results.add(geom);
                    }
                }
            } finally {
                if (iterator != null) {
                    iterator.close();
                }
            }

            if (results.isEmpty()) {
                return null;
            } else if (results.size() == 1) {
                return results.get(0);
            } else {
                return geometryFactory.createGeometryCollection(results.toArray(new Geometry[0]));
            }
        } finally {
            if (dataStore != null) {
                dataStore.dispose();
            }
        }
    }
    
    /**
     * 创建点几何对象
     * @param x X坐标
     * @param y Y坐标
     * @return 点几何对象
     */
    public Point createPoint(double x, double y) {
        return geometryFactory.createPoint(new Coordinate(x, y));
    }
    
    /**
     * 获取或创建图层的空间索引
     * @param layerName 图层名称
     * @param featureSource 要素源
     * @return 空间索引包装器
     * @throws Exception 如果创建索引失败
     */
    private SpatialIndexWrapper getSpatialIndex(String layerName, SimpleFeatureSource featureSource) throws Exception {
        String cacheKey = layerName;
        
        // 检查缓存中是否已有索引
        SpatialIndexWrapper indexWrapper = spatialIndexCache.get(cacheKey);
        if (indexWrapper != null) {
            return indexWrapper;
        }
        
        // 创建新索引
        indexWrapper = new SpatialIndexWrapper();
        
        // 构建索引
        SimpleFeatureIterator iterator = null;
        try {
            iterator = featureSource.getFeatures().features();
            while (iterator.hasNext()) {
                SimpleFeature feature = iterator.next();
                Geometry geom = (Geometry) feature.getDefaultGeometry();
                if (geom != null) {
                    indexWrapper.insert(geom.getEnvelopeInternal(), feature);
                }
            }
        } finally {
            if (iterator != null) {
                iterator.close();
            }
        }
        
        // 将索引添加到缓存
        spatialIndexCache.put(cacheKey, indexWrapper);
        return indexWrapper;
    }
    
    /**
     * 空间索引包装类，封装STRtree
     */
    private static class SpatialIndexWrapper {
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
} 