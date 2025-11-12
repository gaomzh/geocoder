package com.tiandiyuntu.mapserver.wps;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import com.graphhopper.ResponsePath;
import com.graphhopper.config.CHProfile;
import com.graphhopper.config.LMProfile;
import com.graphhopper.config.Profile;
import com.graphhopper.util.*;
import com.graphhopper.util.shapes.GHPoint;
import org.geoserver.catalog.Catalog;
import org.geoserver.catalog.FeatureTypeInfo;
import org.geoserver.catalog.LayerInfo;
import org.geoserver.catalog.ResourceInfo;
import org.geotools.data.DataStore;
import org.geotools.data.simple.SimpleFeatureCollection;
import org.geotools.data.simple.SimpleFeatureIterator;
import org.geotools.data.simple.SimpleFeatureSource;
import org.geotools.data.wfs.WFSDataStore;
import org.geotools.data.wfs.WFSDataStoreFactory;
import org.geotools.feature.DefaultFeatureCollection;
import org.geotools.feature.simple.SimpleFeatureBuilder;
import org.geotools.feature.simple.SimpleFeatureTypeBuilder;
import org.geotools.process.factory.DescribeParameter;
import org.geotools.process.factory.DescribeProcess;
import org.geotools.process.factory.DescribeResult;
import org.geoserver.wps.gs.GeoServerProcess;
import org.geotools.referencing.crs.DefaultCompoundCRS;
import org.geotools.referencing.crs.DefaultGeocentricCRS;
import org.geotools.referencing.crs.DefaultGeographicCRS;
import org.locationtech.jts.geom.*;

import com.graphhopper.GHRequest;
import com.graphhopper.GHResponse;
import com.graphhopper.GraphHopper;
import com.graphhopper.routing.util.EncodingManager;
import com.graphhopper.routing.weighting.FastestWeighting;
import com.graphhopper.storage.RAMDirectory;
import com.graphhopper.storage.index.LocationIndexTree;
import org.opengis.feature.simple.SimpleFeature;
import org.opengis.feature.simple.SimpleFeatureType;
import org.opengis.referencing.crs.CoordinateReferenceSystem;


@DescribeProcess(title = "Routing", description = "导航")
public class RoutingProcess implements GeoServerProcess {
    private static final Logger logger = Logger.getLogger(RoutingProcess.class.getName());
    private static GraphHopper hopper = null;
    private static final DistanceCalc distCalc = new DistanceCalcEarth();

    private static Catalog catalog = null;
    private static String dataPath = null;
    // 网络图存储目录
    private static final String OSM_Path = "osm";

    public RoutingProcess(Catalog catalog){
        this.catalog = catalog;
        dataPath = catalog.getResourceLoader().getBaseDirectory().getAbsolutePath();
        System.out.println("初始化导航进程成功！");
    }

    private static void build(String osmFileString) throws Exception {
        Path osm_path = Paths.get(dataPath, OSM_Path);
        //String fileName = osmFile.replace(":", "_") + ".network";

        Path osmFilePath = osm_path.resolve(osmFileString+".osm.pbf");
        // 检查文件是否存在
        if (!Files.exists(osmFilePath)) {
            throw new IllegalArgumentException("输入的OSM文件不存在");
        }

        hopper = new GraphHopper();
        hopper.setOSMFile(osmFilePath.toFile().getAbsolutePath());
        hopper.setGraphHopperLocation(osm_path.toFile().getAbsolutePath()+"osmFileString_graph_cache");
        // see docs/core/profiles.md to learn more about profiles
        hopper.setProfiles(new Profile("car").setVehicle("car").setTurnCosts(false));

        // this enables speed mode for the profile we called car
        hopper.getCHPreparationHandler().setCHProfiles(new CHProfile("car"));

        // now this can take minutes if it imports or a few seconds for loading of course this is dependent on the area you import
        hopper.importOrLoad();

    }

    /**
     * 优化的路径规划功能 - 返回SimpleFeatureCollection
     * 格式：起点坐标,途径点坐标,终点坐标
     * 例如：x1,y1,x2,y2,x3,y3 表示起点(x1,y1)，途径点(x2,y2)，终点(x3,y3)
     */
    @DescribeProcess(title = "Routing", description = "导航规划功能，返回要素集合")
    @DescribeResult(name = "result", description = "导航结果要素集合")
    public static SimpleFeatureCollection route(@DescribeParameter(name = "layerName", description = "网络图层名称") String layerName,
                      @DescribeParameter(name = "coordinates", description = "所有坐标，格式：起点坐标,途径点坐标,终点坐标，例如：x1,y1,x2,y2,x3,y3") String coordinates) throws Exception {
        if(hopper==null){
            build(layerName);
        }
        GHRequest request = new GHRequest();
        if(coordinates==null || coordinates.split(",").length<4){
            throw new IllegalArgumentException("至少需要提供起点和终点（两个点）");
        }
        for(int i=0; i<coordinates.split(",").length; i+=2){
            double lon = Double.parseDouble(coordinates.split(",")[i]);
            double lat = Double.parseDouble(coordinates.split(",")[i+1]);
            request.addPoint(new GHPoint(lat,lon));
        }

        request.setProfile("car").setLocale("zh").setAlgorithm(Parameters.Algorithms.DIJKSTRA_BI);
        GHResponse response = hopper.route(request);
        if (response.hasErrors()) {
            throw new RuntimeException("路径规划错误: " + response.getErrors());
        }
        ResponsePath path = response.getBest();
        // 构建LineString几何
        PointList pointList = path.getPoints();
        List<Coordinate> coordinateList = new ArrayList<>();
        for (int i = 0; i < pointList.size(); i++) {
            coordinateList.add(new Coordinate(pointList.getLon(i), pointList.getLat(i)));
        }
        GeometryFactory geometryFactory = new GeometryFactory();
        LineString routeGeometry = geometryFactory.createLineString(coordinateList.toArray(new Coordinate[0]));

        // 生成导航指令
        InstructionList instructions = path.getInstructions();
        TranslationMap translationMap = new TranslationMap().doImport();
        Translation translation = translationMap.get("zh");
        StringBuilder instructionsText = new StringBuilder();
        for (Instruction instruction : instructions) {
            instructionsText.append(instruction.getTurnDescription(translation))
                    .append(" (").append(Math.round(instruction.getDistance())).append(" 米)\n");
        }

        // 返回空的要素集合
        SimpleFeatureTypeBuilder builder = new SimpleFeatureTypeBuilder();
        builder.setName("routingResult");
        builder.setCRS(DefaultGeographicCRS.WGS84); // 使用默认WGS84坐标系
        builder.add("geometry", LineString.class);
        builder.add("navigationInstructions", String.class); // 改为String以支持格式化
        builder.add("distance", String.class); // 改为String以支持格式化
        builder.add("time", String.class);
        SimpleFeatureType featureType = builder.buildFeatureType();
        if (routeGeometry == null || routeGeometry.getCoordinates().length==0) {
            return new DefaultFeatureCollection("routingResult", featureType);
        }
        // 创建要素集合
        DefaultFeatureCollection featureCollection = new DefaultFeatureCollection("routingResult", featureType);
        SimpleFeatureBuilder featureBuilder = new SimpleFeatureBuilder(featureType);
        featureBuilder.add(routeGeometry);
        featureBuilder.set("navigationInstructions",instructionsText.toString());
        featureBuilder.set("distance",path.getDistance());
        featureBuilder.set("time",path.getTime());
        SimpleFeature feature = featureBuilder.buildFeature("1");
        featureCollection.add(feature);
        return featureCollection;
    }



    private static int getSpeedFromFclass(String fclass) {
        if (fclass == null) return 50;
        switch (fclass.toLowerCase()) {
            case "motorway":
            case "motorway_link":
                return 120;
            case "trunk":
            case "trunk_link":
                return 100;
            case "primary":
            case "primary_link":
                return 80;
            case "secondary":
            case "secondary_link":
                return 60;
            case "tertiary":
            case "tertiary_link":
                return 50;
            case "residential":
                return 30;
            case "service":
                return 20;
            case "living_street":
                return 15;
            case "unclassified":
            case "road":
                return 50;
            default:
                return 40; // 默认速度
        }
    }
    // 自定义坐标键以处理浮点精度问题
    private static class CoordinateKey {
        private final double x;
        private final double y;
        private final int hash;

        public CoordinateKey(double x, double y) {
            this.x = Math.round(x * 1_000_000.0) / 1_000_000.0; // 保留6位小数
            this.y = Math.round(y * 1_000_000.0) / 1_000_000.0;
            this.hash = Double.hashCode(this.x) * 31 + Double.hashCode(this.y);
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (obj == null || getClass() != obj.getClass()) return false;
            CoordinateKey other = (CoordinateKey) obj;
            return Double.compare(this.x, other.x) == 0 && Double.compare(this.y, other.y) == 0;
        }
    }
}
