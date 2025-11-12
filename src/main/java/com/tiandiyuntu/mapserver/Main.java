package com.tiandiyuntu.mapserver;

import com.tiandiyuntu.mapserver.standalone.StandaloneShapefileGeocoder;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Point;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/**
 * 地理编码器示例程序
 * 演示如何使用StandaloneShapefileGeocoder进行地理编码和逆地理编码
 */
public class Main {

    public static void main(String[] args) {
        try {
            // 创建地理编码器实例
            StandaloneShapefileGeocoder geocoder = new StandaloneShapefileGeocoder();
            
            // 读取用户输入
            BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
            
            System.out.println("欢迎使用Shapefile地理编码器!");
            System.out.println("请输入Shapefile文件的完整路径:");
            String shapefilePath = reader.readLine().trim();
            
            System.out.println("请输入包含名称/地址的属性字段名(例如'NAME'):");
            String nameField = reader.readLine().trim();
            
            boolean running = true;
            while (running) {
                System.out.println("\n请选择操作:");
                System.out.println("1. 地理编码(名称->坐标)");
                System.out.println("2. 逆地理编码(坐标->名称)");
                System.out.println("3. 批量地理编码(多个名称)");
                System.out.println("4. 空间查询(查找区域内的POI)");
                System.out.println("0. 退出");
                
                String choice = reader.readLine().trim();
                
                switch (choice) {
                    case "1":
                        performGeocode(reader, geocoder, shapefilePath, nameField);
                        break;
                    case "2":
                        performReverseGeocode(reader, geocoder, shapefilePath, nameField);
                        break;
                    case "3":
                        performBatchGeocode(reader, geocoder, shapefilePath, nameField);
                        break;
                    case "4":
                        System.out.println("空间查询功能需要定义查询区域几何，在此示例中暂未实现。");
                        break;
                    case "0":
                        running = false;
                        System.out.println("感谢使用，再见!");
                        break;
                    default:
                        System.out.println("无效的选择，请重试。");
                }
            }
            
        } catch (Exception e) {
            System.err.println("发生错误: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * 执行地理编码操作
     */
    private static void performGeocode(BufferedReader reader, StandaloneShapefileGeocoder geocoder, 
                                      String shapefilePath, String nameField) throws Exception {
        System.out.println("\n===== 地理编码 =====");
        System.out.println("请输入要查找的地点名称:");
        String keyword = reader.readLine().trim();
        
        System.out.println("是否使用模糊匹配? (y/n):");
        boolean fuzzyMatch = reader.readLine().trim().equalsIgnoreCase("y");
        
        System.out.println("最大返回结果数量:");
        int maxResults = Integer.parseInt(reader.readLine().trim());
        
        System.out.println("正在查找 '" + keyword + "'...");
        Geometry result = geocoder.geocode(keyword, shapefilePath, nameField, fuzzyMatch, maxResults);
        
        if (result != null) {
            System.out.println("找到结果: " + result);
            System.out.println("WKT格式: " + result.toText());
        } else {
            System.out.println("未找到匹配的地点。");
        }
    }
    
    /**
     * 执行逆地理编码操作
     */
    private static void performReverseGeocode(BufferedReader reader, StandaloneShapefileGeocoder geocoder, 
                                            String shapefilePath, String nameField) throws Exception {
        System.out.println("\n===== 逆地理编码 =====");
        System.out.println("请输入X坐标:");
        double x = Double.parseDouble(reader.readLine().trim());
        
        System.out.println("请输入Y坐标:");
        double y = Double.parseDouble(reader.readLine().trim());
        
        System.out.println("请输入搜索半径:");
        double tolerance = Double.parseDouble(reader.readLine().trim());
        
        System.out.println("是否返回额外属性信息? (y/n):");
        boolean additionalAttributes = reader.readLine().trim().equalsIgnoreCase("y");
        
        Point point = geocoder.createPoint(x, y);
        System.out.println("正在查找坐标 (" + x + ", " + y + ") 附近的地点...");
        
        String result = geocoder.reverseGeocode(point, shapefilePath, nameField, tolerance, additionalAttributes);
        System.out.println("结果: " + result);
    }
    
    /**
     * 执行批量地理编码操作
     */
    private static void performBatchGeocode(BufferedReader reader, StandaloneShapefileGeocoder geocoder, 
                                          String shapefilePath, String nameField) throws Exception {
        System.out.println("\n===== 批量地理编码 =====");
        System.out.println("请输入要查找的地点名称列表(以逗号分隔):");
        String keywords = reader.readLine().trim();
        
        System.out.println("正在批量查找地点...");
        Geometry result = geocoder.batchGeocode(keywords, shapefilePath, nameField);
        
        if (result != null) {
            System.out.println("找到 " + (result.getNumGeometries() > 1 ? result.getNumGeometries() + " 个结果" : "1 个结果"));
            System.out.println("WKT格式: " + result.toText());
        } else {
            System.out.println("未找到匹配的地点。");
        }
    }
}