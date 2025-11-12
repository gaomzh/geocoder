package com.tiandiyuntu.mapserver.wps;

import org.geoserver.catalog.Catalog;
import org.geoserver.catalog.FeatureTypeInfo;
import org.geoserver.catalog.LayerInfo;
import org.geoserver.catalog.ResourceInfo;
import org.geoserver.wps.gs.GeoServerProcess;
import org.geotools.data.simple.SimpleFeatureCollection;
import org.geotools.data.simple.SimpleFeatureIterator;
import org.geotools.data.simple.SimpleFeatureSource;
import org.geotools.factory.CommonFactoryFinder;
import org.geotools.filter.text.cql2.CQL;
import org.geotools.process.factory.DescribeParameter;
import org.geotools.process.factory.DescribeProcess;
import org.geotools.process.factory.DescribeResult;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * GeoServer图层地理编码处理器
 * 提供直接读取GeoServer发布图层的地理编码和逆地理编码功能
 */
@DescribeProcess(title = "GeoServer Layer Geocoder", description = "提供基于GeoServer发布图层的地理编码和逆地理编码功能")
public class GeoServerLayerGeocodeProcess implements GeoServerProcess {

    // 缓存已加载的空间索引，避免重复构建
    private static final Map<String, SpatialIndexWrapper> spatialIndexCache = new ConcurrentHashMap<>();
    
    private static final GeometryFactory geometryFactory = new GeometryFactory();
    private static Catalog catalog = null;
    
    /**
     * 构造函数
     * @param catalog GeoServer目录
     */
    public GeoServerLayerGeocodeProcess(Catalog catalog) {
        this.catalog = catalog;
    }
    
    /**
     * 根据关键词在GeoServer图层中查找匹配的POI，并返回其几何位置
     * @param keyword 要搜索的关键词（名称/地址）
     * @param layerName GeoServer图层名称（例如 "workspace:layer"）
     * @param attributeName 用于搜索的属性列名（例如 "NAME"）
     * @param maxResults 最大返回结果数量
     * @return 匹配的POI的几何对象
     * @throws Exception 如果图层未找到或处理出错
     */
    @DescribeProcess(title = "Geocode from Layer", description = "根据关键词在GeoServer图层中查找匹配的POI，并返回其几何位置")
    @DescribeResult(name = "result", description = "匹配的POI的几何对象")
    public static Geometry geocode(
            @DescribeParameter(name = "keyword", description = "要搜索的关键词（名称/地址）") String keyword,
            @DescribeParameter(name = "layerName", description = "GeoServer图层名称（例如 \"workspace:layer\"）") String layerName,
            @DescribeParameter(name = "attributeName", description = "用于搜索的属性列名（例如 \"NAME\"）") String attributeName, 
            @DescribeParameter(name = "maxResults", description = "最大返回结果数量") int maxResults) throws Exception {
        // 获取图层信息
        LayerInfo layerInfo = catalog.getLayerByName(layerName);
        if (layerInfo == null) {
            throw new Exception("Layer not found: " + layerName);
        }

        ResourceInfo resourceInfo = layerInfo.getResource();
        if (!(resourceInfo instanceof FeatureTypeInfo)) {
            throw new Exception("Layer is not a feature type: " + layerName);
        }

        FeatureTypeInfo featureTypeInfo = (FeatureTypeInfo) resourceInfo;
        SimpleFeatureSource featureSource = (SimpleFeatureSource) featureTypeInfo.getFeatureSource(null, null);

        FilterFactory2 ff = CommonFactoryFinder.getFilterFactory2();
        Filter  filter = CQL.toFilter(attributeName + " LIKE '%" + keyword + "%'");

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
    }

    /**
     * 根据给定的坐标点，在GeoServer图层中查找最近的POI
     * @param point 输入的坐标点
     * @param layerName GeoServer图层名称（例如 "workspace:layer"）
     * @param resultAttributeName 要返回的属性列名（例如 "NAME"）
     * @param tolerance 搜索半径（单位与图层坐标系一致）
     * @param additionalAttributes 是否返回额外的属性信息
     * @return 最近的POI的属性值
     * @throws Exception 如果图层未找到或处理出错
     */
    @DescribeProcess(title = "Reverse Geocode from Layer", description = "根据给定的坐标点，在GeoServer图层中查找最近的POI")
    @DescribeResult(name = "result", description = "最近的POI的属性值")
    public static String reverseGeocode(
            @DescribeParameter(name = "point", description = "输入的坐标点") Point point,
            @DescribeParameter(name = "layerName", description = "GeoServer图层名称（例如 \"workspace:layer\"）") String layerName,
            @DescribeParameter(name = "resultAttributeName", description = "要返回的属性列名（例如 \"NAME\"）") String resultAttributeName,
            @DescribeParameter(name = "tolerance", description = "搜索半径（单位与图层坐标系一致）", defaultValue = "0.01") double tolerance,
            @DescribeParameter(name = "additionalAttributes", description = "是否返回额外的属性信息", defaultValue = "true") boolean additionalAttributes) throws Exception {

        // 获取图层信息
        LayerInfo layerInfo = catalog.getLayerByName(layerName);
        if (layerInfo == null) {
            throw new Exception("Layer not found: " + layerName);
        }
        
        ResourceInfo resourceInfo = layerInfo.getResource();
        if (!(resourceInfo instanceof FeatureTypeInfo)) {
            throw new Exception("Layer is not a feature type: " + layerName);
        }
        
        FeatureTypeInfo featureTypeInfo = (FeatureTypeInfo) resourceInfo;
        SimpleFeatureSource featureSource = (SimpleFeatureSource) featureTypeInfo.getFeatureSource(null, null);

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
    }
    
    /**
     * 批量地理编码，处理多个关键词
     * @param keywords 要搜索的关键词列表，以逗号分隔
     * @param layerName GeoServer图层名称
     * @param attributeName 用于搜索的属性列名
     * @return 匹配的POI的几何对象集合
     * @throws Exception 如果图层未找到或处理出错
     */
    public Geometry batchGeocodeFromLayer(String keywords, String layerName, String attributeName) throws Exception {

        if (keywords == null || keywords.trim().isEmpty()) {
            throw new Exception("Keywords cannot be empty");
        }
        
        String[] keywordArray = keywords.split(",");
        List<Geometry> results = new ArrayList<>();
        
        for (String keyword : keywordArray) {
            Geometry geom = geocode(keyword.trim(), layerName, attributeName,  1);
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
     * @param layerName GeoServer图层名称
     * @param attributeName 要返回的属性列名
     * @return 区域内POI的几何对象集合
     * @throws Exception 如果图层未找到或处理出错
     */
    public Geometry spatialQueryFromLayer(Geometry searchArea, String layerName, String attributeName) throws Exception {

        // 获取图层信息
        LayerInfo layerInfo = catalog.getLayerByName(layerName);
        if (layerInfo == null) {
            throw new Exception("Layer not found: " + layerName);
        }
        
        ResourceInfo resourceInfo = layerInfo.getResource();
        if (!(resourceInfo instanceof FeatureTypeInfo)) {
            throw new Exception("Layer is not a feature type: " + layerName);
        }
        
        FeatureTypeInfo featureTypeInfo = (FeatureTypeInfo) resourceInfo;
        SimpleFeatureSource featureSource = (SimpleFeatureSource) featureTypeInfo.getFeatureSource(null, null);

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
    private static SpatialIndexWrapper getSpatialIndex(String layerName, SimpleFeatureSource featureSource) throws Exception {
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