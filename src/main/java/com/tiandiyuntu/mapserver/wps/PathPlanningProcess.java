package com.tiandiyuntu.mapserver.wps;

import com.tiandiyuntu.mapserver.plane.*;
import org.geoserver.catalog.Catalog;
import org.geoserver.catalog.FeatureTypeInfo;
import org.geoserver.catalog.LayerInfo;
import org.geoserver.catalog.ResourceInfo;
import org.geoserver.wps.gs.GeoServerProcess;
import org.geotools.data.simple.SimpleFeatureCollection;
import org.geotools.data.simple.SimpleFeatureIterator;
import org.geotools.data.simple.SimpleFeatureSource;
import org.geotools.feature.DefaultFeatureCollection;
import org.geotools.feature.simple.SimpleFeatureBuilder;
import org.geotools.feature.simple.SimpleFeatureTypeBuilder;
import org.geotools.process.factory.DescribeParameter;
import org.geotools.process.factory.DescribeProcess;
import org.geotools.process.factory.DescribeResult;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.MultiLineString;
import org.opengis.feature.simple.SimpleFeature;
import org.opengis.feature.simple.SimpleFeatureType;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.stream.Collectors;

/**
 * 路径规划WPS进程
 * 支持从SHP文件读取网络数据并进行路径规划
 */
@DescribeProcess(title = "Path Planning", description = "路径规划功能")
public class PathPlanningProcess implements GeoServerProcess {

    private static final GeometryFactory geometryFactory = new GeometryFactory();
    private static Catalog catalog = null;

    private static String dataPath = null;
    
    /**
     * 带参数的构造函数，用于依赖注入
     */
    public PathPlanningProcess(Catalog catalog) {
        PathPlanningProcess.catalog = catalog;
        dataPath = catalog.getResourceLoader().getBaseDirectory().getAbsolutePath();
        System.out.println("初始化路径规划进程成功！");
    }
    
    // 网络图缓存
    private static final Map<String, NetworkGraph> networkCache = new ConcurrentHashMap<>();
    
    // 网络图存储目录
    private static final String NETWORK_GRAPH_DIR = "network_graphs";

    /**
     * 格式化距离为米或千米
     */
    private static String formatDistance(double distanceInMeters) {
        if (distanceInMeters >= 1000) {
            return String.format("%.2f 千米", distanceInMeters / 1000.0);
        } else {
            return String.format("%.2f 米", distanceInMeters);
        }
    }
    
    /**
     * 格式化路径规划结果为字符串
     */
    private static String formatPathResult(PathResult pathResult, List<Point> inputPoints) {
        if (pathResult == null) {
            return "路径规划失败";
        }
        StringBuilder result = new StringBuilder();
        result.append("路径规划成功\n");
        if (inputPoints != null && !inputPoints.isEmpty()) {
            result.append("起点: ").append(String.format("(%.6f, %.6f)", inputPoints.get(0).getX(), inputPoints.get(0).getY())).append("\n");
            if (inputPoints.size() > 2) {
                for (int i = 1; i < inputPoints.size() - 1; i++) {
                    result.append("途径点").append(i).append(": ")
                        .append(String.format("(%.6f, %.6f)", inputPoints.get(i).getX(), inputPoints.get(i).getY())).append("\n");
                }
            }
            if (inputPoints.size() > 1) {
                result.append("终点: ").append(String.format("(%.6f, %.6f)", inputPoints.get(inputPoints.size()-1).getX(), inputPoints.get(inputPoints.size()-1).getY())).append("\n");
            }
        }
        result.append("总距离: ").append(formatDistance(pathResult.getRealDistance())).append("\n");
        result.append("总代价(秒): ").append(String.format("%.2f", pathResult.getTotalWeight())).append("\n");
        result.append("节点数量: ").append(pathResult.getNodeCount()).append("\n");
        result.append("路径坐标:\n");
        List<Point> path = pathResult.getPath();
        for (int i = 0; i < path.size(); i++) {
            Point point = path.get(i);
            result.append(String.format("  节点%d: (%.6f, %.6f)\n", i + 1, point.getX(), point.getY()));
        }
        // 添加道路段信息
        List<RoadSegment> roadSegments = pathResult.getRoadSegments();
        if (!roadSegments.isEmpty()) {
            result.append("道路段信息:\n");
            for (int i = 0; i < roadSegments.size(); i++) {
                RoadSegment segment = roadSegments.get(i);
                result.append(String.format("  段%d: %s -> %s, 距离: %s, 方向: %s, 速度等级: %s\n", 
                    i + 1, 
                    String.format("(%.6f, %.6f)", segment.getStartPoint().getX(), segment.getStartPoint().getY()),
                    String.format("(%.6f, %.6f)", segment.getEndPoint().getX(), segment.getEndPoint().getY()),
                    formatDistance(segment.getDistance()),
                    segment.getDirectionText(),
                    segment.getSpeedClassText()));
            }
        }
        return result.toString();
    }

    /**
     * 保存网络图到文件
     */
    private static void saveNetworkGraph(String layerName, NetworkGraph networkGraph) throws Exception {
        try {
            // 获取GeoServer数据目录
            Path networkDir = Paths.get(dataPath, NETWORK_GRAPH_DIR);
            
            // 创建目录
            if (!Files.exists(networkDir)) {
                Files.createDirectories(networkDir);
            }
            
            // 生成文件名
            String fileName = layerName.replace(":", "_") + ".network";
            Path filePath = networkDir.resolve(fileName);
            
            // 序列化保存
            try (ObjectOutputStream oos = new ObjectOutputStream(Files.newOutputStream(filePath.toFile().toPath()))) {
                oos.writeObject(networkGraph);
            }
            
            //System.out.println("网络图已保存到: " + filePath);
            
        } catch (Exception e) {
            System.err.println("保存网络图失败: " + e.getMessage());
            throw e;
        }
    }
    
    /**
     * 从文件加载网络图
     */
    private static NetworkGraph loadNetworkGraph(String layerName) {
        try {
            // 获取GeoServer数据目录
            Path networkDir = Paths.get(dataPath, NETWORK_GRAPH_DIR);
            
            // 生成文件名
            String fileName = layerName.replace(":", "_") + ".network";
            Path filePath = networkDir.resolve(fileName);
            
            // 检查文件是否存在
            if (!Files.exists(filePath)) {
                return null;
            }
            
            // 反序列化加载
            try (ObjectInputStream ois = new ObjectInputStream(Files.newInputStream(filePath.toFile().toPath()))) {
                //System.out.println("网络图已从文件加载: " + filePath);
                return (NetworkGraph) ois.readObject();
            }
            
        } catch (Exception e) {
            System.err.println("加载网络图失败: " + e.getMessage());
            return null;
        }
    }

    /**
     * 构建网络图
     */
    @DescribeProcess(title = "Build Network Graph", description = "从SHP文件构建网络图")
    @DescribeResult(name = "result", description = "网络图构建结果")
    public static String buildNetworkGraph(
            @DescribeParameter(name = "layerName", description = "网络图层名称") String layerName,
            @DescribeParameter(name = "clearCache", description = "是否清除缓存") boolean clearCache,
            @DescribeParameter(name = "saveToFile", description = "是否保存到文件") boolean saveToFile,
            @DescribeParameter(name = "samplingDistance", description = "采样间隔（米）") double samplingDistance
    ) throws Exception {

        try {
            if (clearCache) {
                networkCache.clear();
            }
            
            // 获取GeoServer目录
            if (catalog == null) {
                throw new Exception("无法获取GeoServer目录");
            }

            System.out.println("开始构建网络图，图层名称: " + layerName);
            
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
            
            // 构建网络图
            NetworkGraph networkGraph = new NetworkGraph(layerName);
            Map<String, Point> nodeMap = new HashMap<>();
            
            // 读取所有要素
            SimpleFeatureCollection features = featureSource.getFeatures();

            try (SimpleFeatureIterator iterator = features.features()) {
                int edgeCount = 0;
                int totalFeatures = 0;
                int lineStringFeatures = 0;


                while (iterator.hasNext()) {
                    SimpleFeature feature = iterator.next();
                    totalFeatures++;
                    Geometry geom = (Geometry) feature.getDefaultGeometry();

                    if (geom == null) {
                        continue;
                    }

                    if (geom instanceof LineString) {
                        lineStringFeatures++;
                        LineString line = (LineString) geom;
                        processLineString(feature, line, networkGraph, nodeMap, edgeCount, samplingDistance);
                        edgeCount++;
                    } else if (geom instanceof MultiLineString) {
                        MultiLineString multiLine = (MultiLineString) geom;
                        for (int i = 0; i < multiLine.getNumGeometries(); i++) {
                            Geometry subGeom = multiLine.getGeometryN(i);
                            if (subGeom instanceof LineString) {
                                lineStringFeatures++;
                                LineString line = (LineString) subGeom;
                                processLineString(feature, line, networkGraph, nodeMap, edgeCount, samplingDistance);
                                edgeCount++;
                            }
                        }
                    }
                }

                //System.out.println("要素读取完成:");
                //System.out.println("  总要素数: " + totalFeatures);
                //.out.println("  LineString要素数: " + lineStringFeatures);
                //System.out.println("  最终节点数: " + networkGraph.getNodes().size());
                //System.out.println("  最终边数: " + edgeCount);

                // 缓存网络图
                networkCache.put(layerName, networkGraph);
                System.out.println("网络图已缓存");

                // 保存到文件
                if (saveToFile) {
                    try {
                        saveNetworkGraph(layerName, networkGraph);
                    } catch (Exception e) {
                        System.err.println("保存网络图到文件失败: " + e.getMessage());
                        //e.printStackTrace();
                    }
                }

                return String.format("网络图构建成功: %d 个节点, %d 条边 (总要素: %d, LineString: %d)",
                        networkGraph.getNodes().size(), edgeCount, totalFeatures, lineStringFeatures);

            }
            
        } catch (Exception e) {
            System.err.println("构建网络图失败: " + e.getMessage());
            //e.printStackTrace();
            throw new Exception("构建网络图失败: " + e.getMessage(), e);
        }
    }
    
    /**
     * 计算两点间球面距离（米，适用于EPSG:4490）
     */
    private static double calculateDistanceInMeters(Coordinate c1, Coordinate c2) {
        double R = 6371000; // 地球半径，单位：米
        double lat1 = Math.toRadians(c1.y);
        double lat2 = Math.toRadians(c2.y);
        double deltaLat = lat2 - lat1;
        double deltaLon = Math.toRadians(c2.x - c1.x);
        double a = Math.sin(deltaLat/2) * Math.sin(deltaLat/2) +
                   Math.cos(lat1) * Math.cos(lat2) *
                   Math.sin(deltaLon/2) * Math.sin(deltaLon/2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1-a));
        return R * c;
    }
    
    /**
     * 处理LineString几何要素，支持方向和速度等级，距离用米
     */
    private static void processLineString(SimpleFeature feature, LineString line, NetworkGraph networkGraph, Map<String, Point> nodeMap, int edgeCount, double samplingDistance) {
        Coordinate[] coords = line.getCoordinates();
        Integer direction = null;
        Integer speedClass = null;
        try {
            Object dirObj = feature.getAttribute("direction");
            if (dirObj != null) direction = Integer.parseInt(dirObj.toString());
        } catch (Exception ignore) {}
        try {
            Object speedObj = feature.getAttribute("speedclass");
            if (speedObj != null) speedClass = Integer.parseInt(speedObj.toString());
        } catch (Exception ignore) {}
        // 采样点列表
        List<Coordinate> sampled = new ArrayList<>();
        sampled.add(coords[0]); // 首点
        double accDist = 0.0;
        for (int i = 1; i < coords.length; i++) {
            double segDist = calculateDistanceInMeters(coords[i-1], coords[i]);
            accDist += segDist;
            if (accDist >= samplingDistance) {
                sampled.add(coords[i]);
                accDist = 0.0;
            }
        }
        if (!sampled.get(sampled.size()-1).equals2D(coords[coords.length-1])) {
            sampled.add(coords[coords.length-1]); // 保证尾点
        }
        // 采样点之间加边
        for (int i = 0; i < sampled.size() - 1; i++) {
            Coordinate c1 = sampled.get(i);
            Coordinate c2 = sampled.get(i+1);
            String id1 = String.format("%.6f_%.6f", c1.x, c1.y);
            String id2 = String.format("%.6f_%.6f", c2.x, c2.y);
            Point p1 = geometryFactory.createPoint(c1);
            Point p2 = geometryFactory.createPoint(c2);
            if (!nodeMap.containsKey(id1)) {
                nodeMap.put(id1, p1);
                networkGraph.addNode(new NetworkNode(id1, p1));
            }
            if (!nodeMap.containsKey(id2)) {
                nodeMap.put(id2, p2);
                networkGraph.addNode(new NetworkNode(id2, p2));
            }
            NetworkNode n1 = networkGraph.getNode(id1);
            NetworkNode n2 = networkGraph.getNode(id2);
            double distance = calculateDistanceInMeters(c1, c2);
            if (direction == null || direction == 1) {
                n1.addNeighbor(id2, distance, speedClass);
                n2.addNeighbor(id1, distance, speedClass);
            } else if (direction == 2) {
                n1.addNeighbor(id2, distance, speedClass);
            } else if (direction == 3) {
                n2.addNeighbor(id1, distance, speedClass);
            } else {
                n1.addNeighbor(id2, distance, speedClass);
                n2.addNeighbor(id1, distance, speedClass);
            }
            networkGraph.addEdge(geometryFactory.createLineString(new Coordinate[]{c1, c2}));
        }
    }
    
    // 兼容老接口，默认采样间隔20米
    private static void processLineString(SimpleFeature feature, LineString line, NetworkGraph networkGraph, Map<String, Point> nodeMap, int edgeCount) {
        processLineString(feature, line, networkGraph, nodeMap, edgeCount, 20.0);
    }
    
    /**
     * 路径规划功能
     */
    @DescribeProcess(title = "Find Path", description = "在网络上查找最短路径")
    @DescribeResult(name = "result", description = "路径规划结果")
    private static String findPath(
            @DescribeParameter(name = "layerName", description = "网络图层名称") String layerName,
            @DescribeParameter(name = "startX", description = "起点X坐标") double startX,
            @DescribeParameter(name = "startY", description = "起点Y坐标") double startY,
            @DescribeParameter(name = "endX", description = "终点X坐标") double endX,
            @DescribeParameter(name = "endY", description = "终点Y坐标") double endY) throws Exception {
        
        PathResult pathResult = findPathWithWaypointsSimple(layerName, startX, startY, endX, endY, null, ";");
        return formatPathResult(pathResult, null);
    }
    
    /**
     * 路径规划功能 - 返回SimpleFeatureCollection
     */
    @DescribeProcess(title = "Find Path Feature", description = "在网络上查找最短路径并返回要素集合")
    @DescribeResult(name = "result", description = "路径规划结果要素集合")
    public static SimpleFeatureCollection findPathFeature(
            @DescribeParameter(name = "layerName", description = "网络图层名称") String layerName,
            @DescribeParameter(name = "startX", description = "起点X坐标") double startX,
            @DescribeParameter(name = "startY", description = "起点Y坐标") double startY,
            @DescribeParameter(name = "endX", description = "终点X坐标") double endX,
            @DescribeParameter(name = "endY", description = "终点Y坐标") double endY) throws Exception {
        
        PathResult pathResult = findPathWithWaypointsSimple(layerName, startX, startY, endX, endY, null, ";");
        return createPathFeatureCollection(pathResult, null, null);
    }
    
    /**
     * 带途径点的路径规划功能
     */
    @DescribeProcess(title = "Find Path with Waypoints", description = "在网络上查找带途径点的最短路径")
    @DescribeResult(name = "result", description = "路径规划结果")
    private static String findPathWithWaypoints(
            @DescribeParameter(name = "layerName", description = "网络图层名称") String layerName,
            @DescribeParameter(name = "startX", description = "起点X坐标") double startX,
            @DescribeParameter(name = "startY", description = "起点Y坐标") double startY,
            @DescribeParameter(name = "endX", description = "终点X坐标") double endX,
            @DescribeParameter(name = "endY", description = "终点Y坐标") double endY,
            @DescribeParameter(name = "waypoints", description = "途径点坐标，格式：x1,y1;x2,y2;x3,y3", defaultValue = "") String waypoints) throws Exception {
        
        PathResult pathResult = findPathWithWaypointsSimple(layerName, startX, startY, endX, endY, waypoints, ";");
        return formatPathResult(pathResult, null);
    }
    
    /**
     * 带途径点的路径规划功能 - 返回SimpleFeatureCollection
     */
    @DescribeProcess(title = "Find Path with Waypoints Feature", description = "在网络上查找带途径点的最短路径并返回要素集合")
    @DescribeResult(name = "result", description = "路径规划结果要素集合")
    public static SimpleFeatureCollection findPathWithWaypointsFeature(
            @DescribeParameter(name = "layerName", description = "网络图层名称") String layerName,
            @DescribeParameter(name = "startX", description = "起点X坐标") double startX,
            @DescribeParameter(name = "startY", description = "起点Y坐标") double startY,
            @DescribeParameter(name = "endX", description = "终点X坐标") double endX,
            @DescribeParameter(name = "endY", description = "终点Y坐标") double endY,
            @DescribeParameter(name = "waypoints", description = "途径点坐标，格式：x1,y1;x2,y2;x3,y3", defaultValue = "") String waypoints) throws Exception {
        
        PathResult pathResult = findPathWithWaypointsSimple(layerName, startX, startY, endX, endY, waypoints, ";");

        return createPathFeatureCollection(pathResult, null, extractWaypoints2(waypoints));
    }
    
    /**
     * 带途径点的路径规划功能（逗号分隔格式）
     */
    @DescribeProcess(title = "Find Path with Waypoints Comma", description = "在网络上查找带途径点的最短路径（逗号分隔格式）")
    @DescribeResult(name = "result", description = "路径规划结果")
    private static String findPathWithWaypointsComma(
            @DescribeParameter(name = "layerName", description = "网络图层名称") String layerName,
            @DescribeParameter(name = "startX", description = "起点X坐标") double startX,
            @DescribeParameter(name = "startY", description = "起点Y坐标") double startY,
            @DescribeParameter(name = "endX", description = "终点X坐标") double endX,
            @DescribeParameter(name = "endY", description = "终点Y坐标") double endY,
            @DescribeParameter(name = "waypoints", description = "途径点坐标，格式：x1,y1,x2,y2,x3,y3", defaultValue = "") String waypoints) throws Exception {
        
        PathResult pathResult = findPathWithWaypointsSimple(layerName, startX, startY, endX, endY, waypoints, ",");
        return formatPathResult(pathResult, null);
    }
    
    /**
     * 优化的路径规划功能 - 所有坐标合并到一个参数
     * 格式：起点坐标,途径点坐标,终点坐标
     * 例如：x1,y1,x2,y2,x3,y3 表示起点(x1,y1)，途径点(x2,y2)，终点(x3,y3)
     */
    @DescribeProcess(title = "Find Path Optimized", description = "优化的路径规划功能，所有坐标合并到一个参数")
    @DescribeResult(name = "result", description = "路径规划结果")
    private static String findPathOptimized(
            @DescribeParameter(name = "layerName", description = "网络图层名称") String layerName,
            @DescribeParameter(name = "coordinates", description = "所有坐标，格式：起点坐标,途径点坐标,终点坐标，例如：x1,y1,x2,y2,x3,y3") String coordinates) throws Exception {
        
        PathResult pathResult = findPathWithCoordinates(layerName, coordinates);
        return formatPathResult(pathResult, null);
    }
    
    /**
     * 优化的路径规划功能 - 返回SimpleFeatureCollection
     * 格式：起点坐标,途径点坐标,终点坐标
     * 例如：x1,y1,x2,y2,x3,y3 表示起点(x1,y1)，途径点(x2,y2)，终点(x3,y3)
     */
    @DescribeProcess(title = "Find Path Optimized Feature", description = "优化的路径规划功能，返回要素集合")
    @DescribeResult(name = "result", description = "路径规划结果要素集合")
    public static SimpleFeatureCollection findPathOptimizedFeature(
            @DescribeParameter(name = "layerName", description = "网络图层名称") String layerName,
            @DescribeParameter(name = "coordinates", description = "所有坐标，格式：起点坐标,途径点坐标,终点坐标，例如：x1,y1,x2,y2,x3,y3") String coordinates) throws Exception {
        
        PathResult pathResult = findPathWithCoordinates(layerName, coordinates);
        return createPathFeatureCollection(pathResult, null, extractWaypoints(coordinates));
    }

    /**
     * 删除前2个数和后两个数，提取途径点
     * @param coordsStr
     * @return
     */
    private static List<Point> extractWaypoints(String coordsStr) {
        // 按逗号分割字符串
        String[] coords = coordsStr.split(",");
        List<Point> waypoints = new ArrayList<>();

        // 从第2个元素开始（跳过起点x1,y1），到倒数第2个元素（跳过终点x3,y3）
        for (int i = 2; i < coords.length - 2; i += 2) {
            double x = Double.parseDouble(coords[i]);
            double y = Double.parseDouble(coords[i + 1]);
            waypoints.add(geometryFactory.createPoint(new Coordinate(x, y)));
        }

        return waypoints;
    }
    /**
     * 将途径点转换成point
     * @param coordsStr
     * @return
     */
    private static List<Point> extractWaypoints2(String coordsStr) {
        // 按逗号分割字符串
        String[] coords = coordsStr.split(",");
        List<Point> waypoints = new ArrayList<>();

        for (int i = 0; i < coords.length; i += 2) {
            double x = Double.parseDouble(coords[i]);
            double y = Double.parseDouble(coords[i + 1]);
            waypoints.add(geometryFactory.createPoint(new Coordinate(x, y)));
        }

        return waypoints;
    }
    
    /**
     * 通用的带途径点路径规划功能
     */
    private static PathResult findPathWithWaypointsSimple(
            String layerName, double startX, double startY, double endX, double endY, 
            String waypoints, String separator) throws Exception {
        
        try {
            // 获取网络图
            NetworkGraph networkGraph = networkCache.get(layerName);
            if (networkGraph == null) {
                // 尝试从文件加载
                //System.out.println("缓存中未找到网络图，尝试从文件加载...");
                networkGraph = loadNetworkGraph(layerName);
                if (networkGraph != null) {
                    networkCache.put(layerName, networkGraph);
                    //System.out.println("网络图已从文件加载到缓存");
                } else {
                    throw new Exception("网络图未构建，请先调用buildNetworkGraph");
                }
            }
            
            // 创建起点和终点
            Point startPoint = geometryFactory.createPoint(new Coordinate(startX, startY));
            Point endPoint = geometryFactory.createPoint(new Coordinate(endX, endY));
            
            // 解析途径点
            List<Point> waypointList = new ArrayList<>();
            if (waypoints != null && !waypoints.trim().isEmpty()) {
                if (separator.equals(",")) {
                    // 逗号分隔格式：x1,y1,x2,y2,x3,y3
                    String[] coords = waypoints.split(",");
                    for (int i = 0; i < coords.length - 1; i += 2) {
                        try {
                            double x = Double.parseDouble(coords[i].trim());
                            double y = Double.parseDouble(coords[i + 1].trim());
                            waypointList.add(geometryFactory.createPoint(new Coordinate(x, y)));
                        } catch (NumberFormatException e) {
                            System.out.println("警告：跳过无效的途径点坐标: " + coords[i] + "," + coords[i + 1]);
                        } catch (ArrayIndexOutOfBoundsException e) {
                            System.out.println("警告：途径点坐标数量不匹配，跳过最后一个不完整的坐标");
                            break;
                        }
                    }
                } else {
                    // 分号分隔格式：x1,y1;x2,y2;x3,y3
                    String[] waypointStrings = waypoints.split(";");
                    for (String waypointStr : waypointStrings) {
                        String[] coords = waypointStr.trim().split(",");
                        if (coords.length == 2) {
                            try {
                                double x = Double.parseDouble(coords[0].trim());
                                double y = Double.parseDouble(coords[1].trim());
                                waypointList.add(geometryFactory.createPoint(new Coordinate(x, y)));
                            } catch (NumberFormatException e) {
                                System.out.println("警告：跳过无效的途径点坐标: " + waypointStr);
                            }
                        }
                    }
                }
            }
            
            // 构建完整的路径点列表
            List<Point> allPoints = new ArrayList<>();
            allPoints.add(startPoint);
            allPoints.addAll(waypointList);
            allPoints.add(endPoint);
            
            // 计算多段路径
            List<Point> completePath = new ArrayList<>();
            double totalDistance = 0.0;
            int totalNodes = 0;
            List<RoadSegment> roadSegments = new ArrayList<>(); // 存储道路段信息
            
            for (int i = 0; i < allPoints.size() - 1; i++) {
                Point currentPoint = allPoints.get(i);
                Point nextPoint = allPoints.get(i + 1);
                
                // 找到最近的网络节点
                String currentNodeId = findNearestNode(networkGraph, currentPoint);
                String nextNodeId = findNearestNode(networkGraph, nextPoint);
                
                if (currentNodeId == null || nextNodeId == null) {
                    throw new Exception("无法找到有效的网络节点");
                }
                
                // 计算当前段的最短路径
                PathResult segmentResult = dijkstraShortestPath(networkGraph, currentNodeId, nextNodeId);
                
                if (segmentResult.getPath().isEmpty()) {
                    throw new Exception("无法找到从点 " + i + " 到点 " + (i + 1) + " 的路径");
                }
                
                // 添加路径段（避免重复添加中间点）
                if (i == 0) {
                    completePath.addAll(segmentResult.getPath());
                } else {
                    // 跳过第一个点，避免重复
                    completePath.addAll(segmentResult.getPath().subList(1, segmentResult.getPath().size()));
                }
                
                totalDistance += segmentResult.getRealDistance();
                totalNodes += segmentResult.getNodeCount();
                
                // 暂时使用默认道路属性（后续可扩展为从网络图中获取）
                roadSegments.add(new RoadSegment(currentPoint, nextPoint, segmentResult.getRealDistance(), null, null));
            }
            
            return new PathResult(completePath, 0.0, totalNodes, roadSegments, totalDistance,startX+","+startY,endX+","+endY,waypoints);
            
        } catch (Exception e) {
            throw new Exception("路径规划失败: " + e.getMessage(), e);
        }
    }
    
    /**
     * 找到最近的网络节点
     */
    private static String findNearestNode(NetworkGraph networkGraph, Point point) {
        String nearestNodeId = null;
        double minDistance = Double.MAX_VALUE;

        if (networkGraph.getNodes().isEmpty()) {
            System.err.println("警告: 网络图没有节点!");
            return null;
        }
        
        for (NetworkNode node : networkGraph.getNodes().values()) {
            // 使用米制距离计算
            double distance = calculateDistanceInMeters(point.getCoordinate(), node.getGeometry().getCoordinate());
            if (distance < minDistance) {
                minDistance = distance;
                nearestNodeId = node.getId();
            }
        }

        return nearestNodeId;
    }
    
    /**
     * Dijkstra最短路径算法
     */
    private static PathResult dijkstraShortestPath(NetworkGraph networkGraph, String startId, String endId) {
        Map<String, Double> weights = new HashMap<>();
        Map<String, Double> distances = new HashMap<>();
        Map<String, String> previous = new HashMap<>();
        PriorityQueue<String> queue = new PriorityQueue<>((a, b) ->
            Double.compare(weights.getOrDefault(a, Double.MAX_VALUE),
                         weights.getOrDefault(b, Double.MAX_VALUE)));
        for (String nodeId : networkGraph.getNodes().keySet()) {
            weights.put(nodeId, Double.MAX_VALUE);
            distances.put(nodeId, 0.0);
        }
        weights.put(startId, 0.0);
        queue.add(startId);
        while (!queue.isEmpty()) {
            String currentId = queue.poll();
            if (currentId.equals(endId)) {
                break;
            }
            NetworkNode currentNode = networkGraph.getNode(currentId);
            if (currentNode == null) continue;
            for (Map.Entry<String, EdgeInfo> neighbor : currentNode.getNeighbors().entrySet()) {
                String neighborId = neighbor.getKey();
                EdgeInfo edge = neighbor.getValue();
                double speed = speedClassToSpeed(edge.speedClass); // km/h
                if (speed <= 0) speed = 10;
                double weight = edge.distance / (speed * 1000.0 / 3600.0); // 秒
                double newWeight = weights.get(currentId) + weight;
                double newDistance = distances.get(currentId) + edge.distance;
                if (newWeight < weights.getOrDefault(neighborId, Double.MAX_VALUE)) {
                    weights.put(neighborId, newWeight);
                    distances.put(neighborId, newDistance);
                    previous.put(neighborId, currentId);
                    queue.add(neighborId);
                }
            }
        }
        // 构建路径
        List<Point> path = new ArrayList<>();
        String currentId = endId;
        double totalWeight = weights.get(endId);
        double realDistance = distances.get(endId);
        while (currentId != null) {
            NetworkNode node = networkGraph.getNode(currentId);
            if (node != null) {
                path.add(0, node.getGeometry());
            }
            currentId = previous.get(currentId);
        }
        return new PathResult(path, totalWeight, path.size(), new ArrayList<>(), realDistance);
    }
    // A*最短路径算法，启发式为球面直线距离/最大速度
    private static PathResult aStarShortestPath(NetworkGraph networkGraph, String startId, String endId) {
        Map<String, Double> gScore = new HashMap<>(); // 已走总代价
        Map<String, Double> fScore = new HashMap<>(); // 估价函数
        Map<String, Double> realDist = new HashMap<>(); // 真实距离
        Map<String, String> previous = new HashMap<>();
        PriorityQueue<String> open = new PriorityQueue<>(Comparator.comparingDouble(fScore::get));
        for (String nodeId : networkGraph.getNodes().keySet()) {
            gScore.put(nodeId, Double.MAX_VALUE);
            fScore.put(nodeId, Double.MAX_VALUE);
            realDist.put(nodeId, 0.0);
        }
        gScore.put(startId, 0.0);
        realDist.put(startId, 0.0);
        double maxSpeed = 130.0; // km/h
        // 启发式函数：球面距离/最大速度
        NetworkNode endNode = networkGraph.getNode(endId);
        open.add(startId);
        fScore.put(startId, heuristic(networkGraph.getNode(startId), endNode, maxSpeed));
        while (!open.isEmpty()) {
            String currentId = open.poll();
            if (currentId.equals(endId)) break;
            NetworkNode currentNode = networkGraph.getNode(currentId);
            if (currentNode == null) continue;
            for (Map.Entry<String, EdgeInfo> neighbor : currentNode.getNeighbors().entrySet()) {
                String neighborId = neighbor.getKey();
                EdgeInfo edge = neighbor.getValue();
                double speed = speedClassToSpeed(edge.speedClass);
                if (speed <= 0) speed = 10;
                double weight = edge.distance / (speed * 1000.0 / 3600.0); // 秒
                double tentativeG = gScore.get(currentId) + weight;
                double tentativeDist = realDist.get(currentId) + edge.distance;
                if (tentativeG < gScore.getOrDefault(neighborId, Double.MAX_VALUE)) {
                    previous.put(neighborId, currentId);
                    gScore.put(neighborId, tentativeG);
                    realDist.put(neighborId, tentativeDist);
                    double h = heuristic(networkGraph.getNode(neighborId), endNode, maxSpeed);
                    fScore.put(neighborId, tentativeG + h);
                    if (!open.contains(neighborId)) open.add(neighborId);
                }
            }
        }
        // 构建路径
        List<Point> path = new ArrayList<>();
        String currentId = endId;
        double totalWeight = gScore.get(endId);
        double totalDistance = realDist.get(endId);
        while (currentId != null) {
            NetworkNode node = networkGraph.getNode(currentId);
            if (node != null) {
                path.add(0, node.getGeometry());
            }
            currentId = previous.get(currentId);
        }
        return new PathResult(path, totalWeight, path.size(), new ArrayList<>(), totalDistance);
    }
    // 启发式函数：球面距离/最大速度
    private static double heuristic(NetworkNode n1, NetworkNode n2, double maxSpeed) {
        if (n1 == null || n2 == null) return 0.0;
        double dist = calculateDistanceInMeters(n1.getGeometry().getCoordinate(), n2.getGeometry().getCoordinate());
        return dist / (maxSpeed * 1000.0 / 3600.0); // 秒
    }
    // 速度等级转实际速度（单位：km/h）
    private static double speedClassToSpeed(Integer speedClass) {
        if (speedClass == null) return 10;
        switch (speedClass) {
            case 1: return 130;
            case 2: return 115;
            case 3: return 95;
            case 4: return 80;
            case 5: return 60;
            case 6: return 40;
            case 7: return 20;
            case 8:
            default: return 10;
        }
    }
    
    /**
     * 获取网络图统计信息
     */
    @DescribeProcess(title = "Get Network Stats", description = "获取网络图统计信息")
    @DescribeResult(name = "result", description = "网络图统计信息")
    private static String getNetworkStats(
            @DescribeParameter(name = "layerName", description = "网络图层名称") String layerName) throws Exception {
        
        NetworkGraph networkGraph = networkCache.get(layerName);
        if (networkGraph == null) {
            // 尝试从文件加载
            networkGraph = loadNetworkGraph(layerName);
            if (networkGraph != null) {
                networkCache.put(layerName, networkGraph);
            }
        }
        
        if (networkGraph == null) {
            return "网络图未构建";
        }
        
        int nodeCount = networkGraph.getNodes().size();
        int edgeCount = networkGraph.getEdges().size();
        long buildTime = networkGraph.getBuildTime();
        String buildTimeStr = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(buildTime));
        
        return String.format("网络图统计: %d 个节点, %d 条边, 构建时间: %s", nodeCount, edgeCount, buildTimeStr);
    }
    
    /**
     * 加载网络图从文件
     */
    @DescribeProcess(title = "Load Network Graph", description = "从文件加载网络图")
    @DescribeResult(name = "result", description = "加载结果")
    private static String loadNetworkGraphFromFile(
            @DescribeParameter(name = "layerName", description = "网络图层名称") String layerName) throws Exception {
        
        try {
            NetworkGraph networkGraph = loadNetworkGraph(layerName);
            if (networkGraph != null) {
                networkCache.put(layerName, networkGraph);
                return "网络图已从文件加载到缓存";
            } else {
                return "网络图文件不存在";
            }
        } catch (Exception e) {
            throw new Exception("加载网络图失败: " + e.getMessage(), e);
        }
    }
    
    /**
     * 删除网络图文件
     */
    @DescribeProcess(title = "Delete Network Graph File", description = "删除网络图文件")
    @DescribeResult(name = "result", description = "删除结果")
    private static String deleteNetworkGraphFile(
            @DescribeParameter(name = "layerName", description = "网络图层名称") String layerName) throws Exception {
        
        try {
            // 从缓存中移除
            networkCache.remove(layerName);
            
            // 删除文件
            Path networkDir = Paths.get(dataPath, NETWORK_GRAPH_DIR);
            String fileName = layerName.replace(":", "_") + ".network";
            Path filePath = networkDir.resolve(fileName);
            
            if (Files.exists(filePath)) {
                Files.delete(filePath);
                return "网络图文件已删除: " + filePath;
            } else {
                return "网络图文件不存在: " + filePath;
            }
        } catch (Exception e) {
            throw new Exception("删除网络图文件失败: " + e.getMessage(), e);
        }
    }
    
    /**
     * 列出所有网络图文件
     */
    @DescribeProcess(title = "List Network Graph Files", description = "列出所有网络图文件")
    @DescribeResult(name = "result", description = "文件列表")
    private static String listNetworkGraphFiles() throws Exception {
        
        try {
            Path networkDir = Paths.get(dataPath, NETWORK_GRAPH_DIR);
            
            if (!Files.exists(networkDir)) {
                return "网络图目录不存在: " + networkDir;
            }
            
            StringBuilder result = new StringBuilder();
            result.append("网络图文件列表:\n");
            
            try (java.util.stream.Stream<java.nio.file.Path> stream = Files.list(networkDir)) {
                stream.filter(path -> path.toString().endsWith(".network"))
                      .forEach(path -> {
                          try {
                              long size = Files.size(path);
                              long lastModified = Files.getLastModifiedTime(path).toMillis();
                              String lastModifiedStr = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(lastModified));
                              result.append(String.format("- %s (大小: %d 字节, 修改时间: %s)\n", 
                                  path.getFileName(), size, lastModifiedStr));
                          } catch (IOException e) {
                              result.append(String.format("- %s (无法获取文件信息)\n", path.getFileName()));
                          }
                      });
            }
            
            return result.toString();
        } catch (Exception e) {
            throw new Exception("列出网络图文件失败: " + e.getMessage(), e);
        }
    }
    
    /**
     * 解析坐标字符串并执行路径规划
     * 格式：起点坐标,途径点坐标,终点坐标
     * 例如：x1,y1,x2,y2,x3,y3 表示起点(x1,y1)，途径点(x2,y2)，终点(x3,y3)
     */
    private static PathResult findPathWithCoordinates(String layerName, String coordinates) throws Exception {
        if (coordinates == null || coordinates.trim().isEmpty()) {
            throw new Exception("坐标参数不能为空");
        }
        
        // 解析坐标字符串
        String[] coordArray = coordinates.split(",");
        if (coordArray.length < 4) {
            throw new Exception("坐标参数格式错误，至少需要起点和终点坐标（4个值）");
        }
        
        if (coordArray.length % 2 != 0) {
            throw new Exception("坐标参数格式错误，坐标值必须是成对的（x,y）");
        }
        
        try {
            // 解析起点坐标（前两个值）
            double startX = Double.parseDouble(coordArray[0].trim());
            double startY = Double.parseDouble(coordArray[1].trim());
            
            // 解析终点坐标（最后两个值）
            double endX = Double.parseDouble(coordArray[coordArray.length - 2].trim());
            double endY = Double.parseDouble(coordArray[coordArray.length - 1].trim());
            
            // 解析途径点坐标（中间的值）
            StringBuilder waypointsBuilder = new StringBuilder();
            for (int i = 2; i < coordArray.length - 2; i += 2) {
                if (waypointsBuilder.length() > 0) {
                    waypointsBuilder.append(",");
                }
                waypointsBuilder.append(coordArray[i].trim()).append(",").append(coordArray[i + 1].trim());
            }
            
            String waypoints = waypointsBuilder.toString();

            
            // 调用现有的路径规划方法
            return findPathWithWaypointsSimple(layerName, startX, startY, endX, endY, waypoints, ",");
            
        } catch (NumberFormatException e) {
            throw new Exception("坐标参数包含无效的数字: " + e.getMessage());
        }
    }

    /**
     * 调试网络图信息
     */
    @DescribeProcess(title = "Debug Network Graph", description = "调试网络图详细信息")
    @DescribeResult(name = "result", description = "调试信息")
    private static String debugNetworkGraph(
            @DescribeParameter(name = "layerName", description = "网络图层名称") String layerName) {
        
        NetworkGraph networkGraph = networkCache.get(layerName);
        if (networkGraph == null) {
            // 尝试从文件加载
            networkGraph = loadNetworkGraph(layerName);
            if (networkGraph != null) {
                networkCache.put(layerName, networkGraph);
            }
        }
        
        if (networkGraph == null) {
            return "网络图未找到，请先构建网络图";
        }
        
        StringBuilder result = new StringBuilder();
        result.append("=== 网络图调试信息 ===\n");
        result.append("图层名称: ").append(networkGraph.getLayerName()).append("\n");
        result.append("节点数量: ").append(networkGraph.getNodes().size()).append("\n");
        result.append("边数量: ").append(networkGraph.getEdges().size()).append("\n");
        result.append("构建时间: ").append(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(networkGraph.getBuildTime()))).append("\n\n");
        
        // 显示前10个节点的详细信息
        result.append("=== 前10个节点信息 ===\n");
        int count = 0;
        for (NetworkNode node : networkGraph.getNodes().values()) {
            if (count >= 10) break;
            result.append("节点").append(count + 1).append(": ID=").append(node.getId())
                  .append(", 坐标=(").append(node.getGeometry().getX()).append(", ").append(node.getGeometry().getY()).append(")")
                  .append(", 邻居数=").append(node.getNeighbors().size()).append("\n");
            count++;
        }
        
        if (networkGraph.getNodes().size() > 10) {
            result.append("... 还有 ").append(networkGraph.getNodes().size() - 10).append(" 个节点\n");
        }
        
        return result.toString();
    }
    
    /**
     * 创建路径要素集合
     */
    private static SimpleFeatureCollection createPathFeatureCollection(PathResult pathResult, String description, List<Point> inputPoints) throws Exception {
        // 返回空的要素集合
        SimpleFeatureTypeBuilder builder = new SimpleFeatureTypeBuilder();
        builder.setName("PathResult");
        builder.setCRS(null); // 使用默认坐标系
        builder.add("geometry", LineString.class);
        //builder.add("path_id", String.class);
        builder.add("total_distance", String.class); // 改为String以支持格式化
        //builder.add("node_count", Integer.class);
        //builder.add("description", String.class);
        //builder.add("direction", String.class); // 新增：方向
        //builder.add("speed_class", String.class); // 新增：速度等级
        builder.add("start_point", String.class);
        builder.add("end_point", String.class);
        builder.add("waypoints", String.class);
        SimpleFeatureType featureType = builder.buildFeatureType();
        if (pathResult == null || pathResult.getPath().isEmpty()) {

            return new DefaultFeatureCollection("path_result", featureType);
        }

        SimpleFeatureBuilder featureBuilder = new SimpleFeatureBuilder(featureType);
        
        // 创建要素集合
        DefaultFeatureCollection featureCollection = new DefaultFeatureCollection("path_result", featureType);
        
        // 将路径点转换为LineString
        List<Point> path = pathResult.getPath();
        if (path.size() >= 2) {
            Coordinate[] coordinates = new Coordinate[path.size()];
            for (int i = 0; i < path.size(); i++) {
                Point point = path.get(i);
                coordinates[i] = new Coordinate(point.getX(), point.getY());
            }
            
            LineString lineString = geometryFactory.createLineString(coordinates);
            
            // 获取道路属性信息
            String directionText = "未知";
            String speedClassText = "未知";
            List<RoadSegment> roadSegments = pathResult.getRoadSegments();
            if (!roadSegments.isEmpty()) {
                // 使用第一个道路段的信息作为整体路径的属性
                RoadSegment firstSegment = roadSegments.get(0);
                directionText = firstSegment.getDirectionText();
                speedClassText = firstSegment.getSpeedClassText();
            }
            
            // 创建要素
            featureBuilder.add(lineString);
            //featureBuilder.add("1");
            featureBuilder.add(formatDistance(pathResult.getRealDistance())); // 格式化真实距离
            //featureBuilder.add(pathResult.getNodeCount());
            //featureBuilder.add(description);
            //featureBuilder.add(directionText);
            //featureBuilder.add(speedClassText);

            String startStr = !path.isEmpty() ? String.format("%.8f,%.8f", path.get(0).getX(), path.get(0).getY()) : "";
            String endStr = path.size() > 1 ? String.format("%.8f,%.8f", path.get(path.size()-1).getX(), path.get(path.size()-1).getY()) : "";
            StringBuilder waypointsStr = new StringBuilder();
            if (inputPoints != null && !inputPoints.isEmpty()) {
                for (Point inputPoint : inputPoints) {
                    if (waypointsStr.length() > 0) waypointsStr.append(";");
                    waypointsStr.append(String.format("%.8f,%.8f", inputPoint.getX(), inputPoint.getY()));
                }
            }
            featureBuilder.add(startStr);
            featureBuilder.add(endStr);
            featureBuilder.add(waypointsStr.toString());
            
            SimpleFeature feature = featureBuilder.buildFeature("1");
            featureCollection.add(feature);
        }
        
        return featureCollection;
    }
    
    /**
     * 分析图层几何类型
     */
    @DescribeProcess(title = "Analyze Layer Geometry", description = "分析图层几何类型分布")
    @DescribeResult(name = "result", description = "几何类型分析结果")
    private static String analyzeLayerGeometry(
            @DescribeParameter(name = "layerName", description = "图层名称") String layerName,
            @DescribeParameter(name = "sampleSize", description = "采样数量", defaultValue = "1000") int sampleSize) throws Exception {
        
        try {
            // 获取GeoServer目录
            if (catalog == null) {
                throw new Exception("无法获取GeoServer目录");
            }
            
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
            
            // 统计几何类型
            Map<String, Integer> geometryTypeCount = new HashMap<>();
            int totalFeatures = 0;
            int nullGeometryCount = 0;
            
            SimpleFeatureCollection features = featureSource.getFeatures();
            SimpleFeatureIterator iterator = null;
            
            try {
                iterator = features.features();
                
                while (iterator.hasNext() && totalFeatures < sampleSize) {
                    SimpleFeature feature = iterator.next();
                    totalFeatures++;
                    Geometry geom = (Geometry) feature.getDefaultGeometry();
                    
                    if (geom == null) {
                        nullGeometryCount++;
                    } else {
                        String geomType = geom.getGeometryType();
                        geometryTypeCount.put(geomType, geometryTypeCount.getOrDefault(geomType, 0) + 1);
                    }
                }
                
                StringBuilder result = new StringBuilder();
                result.append("=== 图层几何类型分析 ===\n");
                result.append("图层名称: ").append(layerName).append("\n");
                result.append("采样数量: ").append(totalFeatures).append("\n");
                result.append("总要素数: ").append(features.size()).append("\n\n");
                
                result.append("几何类型分布:\n");
                for (Map.Entry<String, Integer> entry : geometryTypeCount.entrySet()) {
                    result.append("  ").append(entry.getKey()).append(": ").append(entry.getValue()).append(" 个\n");
                }
                
                if (nullGeometryCount > 0) {
                    result.append("  无几何信息: ").append(nullGeometryCount).append(" 个\n");
                }
                
                result.append("\n建议:\n");
                if (geometryTypeCount.containsKey("LineString")) {
                    result.append("✓ 包含LineString要素，可以用于路径规划\n");
                } else if (geometryTypeCount.containsKey("MultiLineString")) {
                    result.append("✓ 包含MultiLineString要素，可以用于路径规划（已支持）\n");
                } else {
                    result.append("✗ 不包含线要素，无法用于路径规划\n");
                    result.append("  请使用包含LineString或MultiLineString的图层\n");
                }
                
                return result.toString();
                
            } finally {
                if (iterator != null) {
                    iterator.close();
                }
            }
            
        } catch (Exception e) {
            throw new Exception("分析图层几何类型失败: " + e.getMessage(), e);
        }
    }
} 