package com.tiandiyuntu.mapserver.wps;

import com.hankcs.hanlp.HanLP;
import com.tiandiyuntu.mapserver.wrapper.AttributeIndexWrapper;
import com.tiandiyuntu.mapserver.wrapper.SpatialIndexWrapper;
import org.geoserver.catalog.Catalog;
import org.geoserver.catalog.FeatureTypeInfo;
import org.geoserver.catalog.LayerInfo;
import org.geoserver.catalog.ResourceInfo;
import org.geoserver.wps.gs.GeoServerProcess;
import org.geotools.data.DataStore;
import org.geotools.data.Query;
import org.geotools.data.collection.ListFeatureCollection;
import org.geotools.data.memory.MemoryDataStore;
import org.geotools.data.simple.SimpleFeatureCollection;
import org.geotools.data.simple.SimpleFeatureIterator;
import org.geotools.data.simple.SimpleFeatureSource;
import org.geotools.feature.DefaultFeatureCollection;
import org.geotools.feature.FeatureIterator;
import org.geotools.feature.collection.SortedSimpleFeatureCollection;
import org.geotools.filter.text.cql2.CQL;
import org.geotools.process.factory.DescribeParameter;
import org.geotools.process.factory.DescribeProcess;
import org.geotools.process.factory.DescribeResult;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.opengis.feature.simple.SimpleFeature;
import org.opengis.filter.Filter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 简化的地理编码WPS进程
 * 避免复杂的依赖注入问题
 */
@DescribeProcess(title = "Tiandiyuntu Geocoder", description = "简化的地理编码功能")
public class SimpleGeocodeProcess implements GeoServerProcess {

    // 缓存已构建的索引
    private static final Map<String, AttributeIndexWrapper> attributeIndexCache = new ConcurrentHashMap<>();
    private static final Map<String, SpatialIndexWrapper> spatialIndexCache = new ConcurrentHashMap<>();
    //private static final Map<String,SimpleFeatureCollection> featuresMap = new ConcurrentHashMap<>();
    private static final Map<String,MemoryDataStore>dataStoreMap = new ConcurrentHashMap();

    private static final GeometryFactory geometryFactory = new GeometryFactory();
    private static Catalog catalog;

    /**
     * 带参数的构造函数，用于依赖注入
     */
    public SimpleGeocodeProcess(Catalog catalog) {
        System.out.println("初始化地理编码进程成功。" );
        this.catalog = catalog;
    }
    /**
     * 简化的地理编码功能
     */
    @DescribeProcess(title = "Tiandiyuntu Geocode", description = "地理编码功能")
    @DescribeResult(name = "result", description = "地理编码结果")
    public static SimpleFeatureCollection geocode(
            @DescribeParameter(name = "keyword", description = "搜索关键词") String keyword,
            @DescribeParameter(name = "layerName", description = "图层名称") String layerName,
            @DescribeParameter(name = "attributeName", description = "属性名称(多个属性名用英文逗号隔开)") String attributeName,
            @DescribeParameter(name = "maxResults", description = "最大返回结果数量") String maxResults) throws Exception {
        try {

            MemoryDataStore dataStore = dataStoreMap.get(layerName);
            //SimpleFeatureCollection allFeaturesCollection = featuresMap.get(layerName);
            if(dataStore == null) {
                // 获取图层信息
                LayerInfo layerInfo = catalog.getLayerByName(layerName);
                if (layerInfo == null) {
                    throw new Exception("图层未找到: " + layerName);
                }
                ResourceInfo resourceInfo = layerInfo.getResource();
                if (!(resourceInfo instanceof FeatureTypeInfo)) {
                    throw new Exception("图层不是要素类型: " + layerName);
                }
                FeatureTypeInfo featureTypeInfo = (FeatureTypeInfo) resourceInfo;
                SimpleFeatureSource featureSource = (SimpleFeatureSource) featureTypeInfo.getFeatureSource(null, null);

                SimpleFeatureCollection allFeaturesCollection = featureSource.getFeatures();
                //featuresMap.put(layerName, allFeaturesCollection);
                dataStore = new MemoryDataStore();
                dataStore.addFeatures(allFeaturesCollection);
                dataStoreMap.put(layerName, dataStore);
            }
            String typeName = layerName.split(":")[layerName.split(":").length - 1];
            SimpleFeatureSource featureSource = dataStore.getFeatureSource(typeName);
//            System.out.println("完成转换并获取到featureSource");
//
            Filter filter = CQL.toFilter(buildCqlFilter(keyword,attributeName));
//
            Query query = new Query();
            query.setFilter(filter);
            int max = 5;
            if(maxResults !=null && maxResults.matches("\\d+")) {
                max = Integer.parseInt(maxResults);
            }
            query.setMaxFeatures(max);

            //SimpleFeatureCollection currentFeatures = featureSource.getFeatures();

//            DefaultFeatureCollection resultFeatures = new DefaultFeatureCollection();
//
//            List<String> keywords = segment(keyword);
//
//            try (SimpleFeatureIterator iterator = allFeaturesCollection.features()) {
//                while (iterator.hasNext()) {
//                    SimpleFeature feature = iterator.next();
//                    String[] fields = attributeName.split(",");
//                    String attributeStr = "";
//                    for (String field : fields) {
//                        attributeStr+=feature.getAttribute(field)+";;;;";
//                    }
//                    int score = 0;
//                    for(String key : keywords) {
//                        score += attributeStr.contains(key) ? 1 : 0;
//                    }
//                    if(score == keywords.size()) {
//                        resultFeatures.add(feature);
//                    }
//                }
//            }

            return featureSource.getFeatures(query);

        } catch (Exception e) {
            throw new Exception("地理编码失败: " + e.getMessage(), e);
        }
    }


    // 构造 CQL 过滤器，支持逗号分隔的字段名字符串
    public static String buildCqlFilter(String keywords, String fields) throws Exception {
        if (fields == null || fields.trim().isEmpty()) return "1=0";
        List<String> fieldList = Arrays.asList(fields.split("\\s*,\\s*")); // 按逗号分割，忽略前后空格
        List<String> keywordList = segment(keywords);
        if (keywordList.isEmpty()) return "1=0";

        return keywordList.stream()
                .map(keyword -> fieldList.stream()
                        .map(field -> field + " LIKE '%" + keyword + "%'")
                        .collect(Collectors.joining(" OR ", "(", ")")))
                .collect(Collectors.joining(" AND "));
    }

    /**
     * 分词
     * @param text
     * @return
     */
    public static List<String> segment(String text) {
        return HanLP.segment(text).stream()
                .map(term -> term.word)
                .collect(Collectors.toList());
    }

    /**
     * 简化的逆地理编码功能
     */
    @DescribeProcess(title = "Tiandiyuntu Reverse Geocode", description = "逆地理编码功能")
    @DescribeResult(name = "result", description = "逆地理编码结果")
    public static SimpleFeatureCollection reverseGeocode(
            @DescribeParameter(name = "x", description = "X坐标") double x,
            @DescribeParameter(name = "y", description = "Y坐标") double y,
            @DescribeParameter(name = "layerName", description = "图层名称") String layerName,
            @DescribeParameter(name = "distance", description = "搜索半径") double distance,
            @DescribeParameter(name = "maxResults", description = "最大返回结果数量") String maxResults) throws Exception {
        
        try {
            // 创建点几何
            Point point = geometryFactory.createPoint(new Coordinate(x, y));

            // 获取图层信息
            LayerInfo layerInfo = catalog.getLayerByName(layerName);
            if (layerInfo == null) {
                throw new Exception("图层未找到: " + layerName);
            }

            ResourceInfo resourceInfo = layerInfo.getResource();
            if (!(resourceInfo instanceof FeatureTypeInfo)) {
                throw new Exception("图层不是要素类型: " + layerName);
            }

            FeatureTypeInfo featureTypeInfo = (FeatureTypeInfo) resourceInfo;
            SimpleFeatureSource featureSource = (SimpleFeatureSource) featureTypeInfo.getFeatureSource(null, null);


            // 构建 CQL 过滤器
            String cqlFilter = String.format("DWITHIN(the_geom, POINT(%f %f), %f, meters)", x, y, distance);
            Filter filter = CQL.toFilter(cqlFilter);

            // 创建查询
            Query query = new Query();
            query.setFilter(filter);
            int max = 5;
            if(maxResults !=null && maxResults.matches("\\d+")) {
                max = Integer.parseInt(maxResults);
            }
            query.setMaxFeatures(max);

            // 获取特征集合
            SimpleFeatureCollection features = featureSource.getFeatures(query);

            if(features.size()<1){
                return features;
            }
            // 手动按距离排序
            List<SimpleFeature> sortedFeatures = new ArrayList<>();
            try (FeatureIterator<SimpleFeature> iterator = features.features()) {
                while (iterator.hasNext()) {
                    sortedFeatures.add(iterator.next());
                }
            }

            // 按距离排序
            sortedFeatures.sort(Comparator.comparingDouble(feature -> {
                Geometry geom = (Geometry) feature.getDefaultGeometry();
                return geom.distance(point);
            }));

            // 返回排序后的特征集合
            DefaultFeatureCollection defaultFeatureCollection = new DefaultFeatureCollection();
            defaultFeatureCollection.addAll(sortedFeatures);
            return defaultFeatureCollection;

        } catch (Exception e) {
            throw new Exception("逆地理编码失败: " + e.getMessage(), e);
        }
    }
}