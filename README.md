# Shapefile 地理编码器

## 项目概述

这是一个基于 GeoTools 的 Shapefile 地理编码和逆地理编码工具，可以用于：

1. **地理编码**：根据名称或属性值查找地理位置（坐标）
2. **逆地理编码**：根据坐标查找最近的地理实体及其属性
3. **批量地理编码**：一次处理多个关键词
4. **空间查询**：查找指定区域内的所有地理实体

本项目提供了两种使用方式：

- **GeoServer WPS 进程**：作为 GeoServer 的扩展，通过 WPS 服务提供地理编码功能
- **独立应用程序**：不依赖 GeoServer，可以在任何 Java 应用中使用

## 功能特性

- 使用 Shapefile 作为数据源，无需数据库
- 支持模糊匹配和精确匹配
- 使用空间索引（STRtree）提高查询效率
- 支持返回多个结果
- 支持返回额外的属性信息
- 缓存空间索引，避免重复构建

## 环境要求

- Java 8 或更高版本
- Maven 3.6 或更高版本
- GeoTools 库（已在 pom.xml 中配置）
- 如作为 WPS 进程使用，需要 GeoServer 环境

## 使用方法

### 1. 作为 GeoServer WPS 进程使用

1. 编译项目生成 JAR 文件：

```bash
mvn clean install
```

2. 将生成的 JAR 文件复制到 GeoServer 的 WEB-INF/lib 目录下

3. 重启 GeoServer

4. 在 GeoServer 的 WPS 请求构建器中，可以找到名为 "Shapefile Geocoder" 的进程

### 2. 作为独立应用程序使用

项目提供了 `StandaloneShapefileGeocoder` 类，可以在任何 Java 应用中使用：

```java
// 创建地理编码器实例
StandaloneShapefileGeocoder geocoder = new StandaloneShapefileGeocoder();

// 地理编码（根据名称查找位置）
Geometry location = geocoder.geocode("北京大学", "/path/to/pois.shp", "NAME", true, 1);

// 逆地理编码（根据坐标查找名称）
Point point = geocoder.createPoint(116.3, 39.9);
String poiName = geocoder.reverseGeocode(point, "/path/to/pois.shp", "NAME", 1000.0, true);

// 批量地理编码
Geometry locations = geocoder.batchGeocode("北京大学,清华大学,人民大会堂", "/path/to/pois.shp", "NAME");

// 空间查询
// 首先创建一个多边形区域
GeometryFactory geometryFactory = JTSFactoryFinder.getGeometryFactory();
WKTReader reader = new WKTReader(geometryFactory);
Geometry searchArea = reader.read("POLYGON((116.3 39.9, 116.4 39.9, 116.4 40.0, 116.3 40.0, 116.3 39.9))");

// 查询区域内的所有 POI
Geometry features = geocoder.spatialQuery(searchArea, "/path/to/pois.shp", "NAME");
```

## 示例程序

项目包含一个交互式示例程序 `Main.java`，可以用来测试地理编码和逆地理编码功能：

```bash
# 编译并运行示例程序
mvn compile exec:java -Dexec.mainClass="com.tiandiyuntu.mapserver.example.Main"
```

## 项目结构

- `src/main/java/com/tiandiyuntu/mapserver/wps/` - GeoServer WPS 进程实现
  - `ShapefileGeocodeProcess.java` - WPS 进程实现类
  - `ShapefileGeocodeProcessFactory.java` - WPS 进程工厂类

- `src/main/java/com/tiandiyuntu/mapserver/standalone/` - 独立应用程序实现
  - `StandaloneShapefileGeocoder.java` - 独立版本的地理编码器

- `src/main/java/com/tiandiyuntu/mapserver/example/` - 示例程序
  - `Main.java` - 交互式示例程序

## 注意事项

1. Shapefile 文件应包含几何字段和用于搜索的属性字段
2. 坐标系应与输入的坐标点一致
3. DataStore 资源需要手动关闭，代码中使用 try-finally 块确保资源正确释放
4. GeoServer WPS 进程使用 GeoServerDataDirectory 访问数据目录，而不是直接使用 GeoServer.getDataDirectory()
5. 对于大型 Shapefile，首次加载可能较慢，因为需要构建空间索引
6. 空间索引会缓存在内存中，请确保有足够的内存空间

## 扩展和优化

- 可以添加更多的空间分析功能
- 可以支持更多的数据源格式（GeoJSON, PostGIS 等）
- 可以实现更高级的模糊匹配算法
- 可以添加缓存机制，提高查询效率