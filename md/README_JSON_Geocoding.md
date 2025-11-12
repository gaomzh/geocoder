# JSON地理编码和GeoJSON输出功能

本项目现在支持JSON输入和GeoJSON输出格式的地理编码和逆地理编码功能。

## 功能概述

### 新增功能
- **JSON输入**: 支持简单的JSON格式输入请求
- **GeoJSON输出**: 返回标准的GeoJSON格式数据
- **多种操作类型**: 地理编码、逆地理编码、批量地理编码、空间查询
- **WPS集成**: 可在GeoServer WPS中使用
- **独立版本**: 可在非GeoServer环境中使用

## 核心组件

### 1. 数据模型类
- `JsonGeocodeRequest`: JSON请求数据模型
- `GeoJsonResponse`: GeoJSON响应数据模型
- `GeoJsonFeature`: GeoJSON要素数据模型
- `GeoJsonGeometry`: GeoJSON几何数据模型

### 2. WPS进程
- `JsonGeoServerLayerGeocodeProcess`: 支持JSON输入的WPS进程
- `JsonGeoServerLayerGeocodeProcessFactory`: WPS进程工厂类

### 3. 独立版本
- `JsonGeoServerLayerGeocoder`: 独立版本的地理编码器

## 使用方法

### 1. JSON输入格式

#### 地理编码
```json
{
    "operation": "geocode",
    "keyword": "天安门",
    "layerName": "workspace:poi_layer",
    "attributeName": "NAME",
    "fuzzyMatch": true,
    "maxResults": 3
}
```

#### 逆地理编码
```json
{
    "operation": "reverse",
    "x": 116.3974,
    "y": 39.9093,
    "layerName": "workspace:poi_layer",
    "resultAttributeName": "NAME",
    "tolerance": 0.01,
    "additionalAttributes": true
}
```

#### 批量地理编码
```json
{
    "operation": "batch",
    "keywords": "天安门,故宫,颐和园",
    "layerName": "workspace:poi_layer",
    "attributeName": "NAME"
}
```

#### 空间查询
```json
{
    "operation": "spatial",
    "searchArea": {
        "type": "Polygon",
        "coordinates": [[
            [116.39, 39.90],
            [116.40, 39.90],
            [116.40, 39.91],
            [116.39, 39.91],
            [116.39, 39.90]
        ]]
    },
    "layerName": "workspace:poi_layer",
    "attributeName": "NAME"
}
```

### 2. GeoJSON输出格式

#### 成功响应
```json
{
    "type": "FeatureCollection",
    "features": [
        {
            "type": "Feature",
            "geometry": {
                "type": "Point",
                "coordinates": [116.3974, 39.9093]
            },
            "properties": {
                "keyword": "天安门",
                "type": "Point"
            }
        }
    ],
    "success": true
}
```

#### 错误响应
```json
{
    "type": "FeatureCollection",
    "message": "未找到匹配的结果",
    "success": false
}
```

## 参数说明

### 通用参数
- `operation`: 操作类型 (`geocode`, `reverse`, `batch`, `spatial`)
- `layerName`: GeoServer图层名称 (例如: `workspace:poi_layer`)
- `attributeName`: 用于搜索的属性列名

### 地理编码参数
- `keyword`: 搜索关键词
- `fuzzyMatch`: 是否模糊匹配 (默认: `true`)
- `maxResults`: 最大返回结果数 (默认: `1`)

### 逆地理编码参数
- `x`, `y`: 坐标点
- `resultAttributeName`: 要返回的属性列名
- `tolerance`: 搜索半径 (默认: `0.01`)
- `additionalAttributes`: 是否返回额外属性 (默认: `false`)

### 批量地理编码参数
- `keywords`: 批量关键词 (逗号分隔)

### 空间查询参数
- `searchArea`: 搜索区域 (GeoJSON几何对象)

## WPS使用示例

### XML请求格式
```xml
<?xml version="1.0" encoding="UTF-8"?>
<wps:Execute version="1.0.0" service="WPS"
    xmlns:wps="http://www.opengis.net/wps/1.0.0"
    xmlns:ows="http://www.opengis.net/ows/1.1"
    xmlns:xlink="http://www.w3.org/1999/xlink">
    <ows:Identifier>gs-json-layer-geocode:processJsonRequest</ows:Identifier>
    <wps:DataInputs>
        <wps:Input>
            <ows:Identifier>jsonInput</ows:Identifier>
            <wps:Data>
                <wps:LiteralData>{"operation":"geocode","keyword":"天安门","layerName":"workspace:poi_layer","attributeName":"NAME","fuzzyMatch":true,"maxResults":3}</wps:LiteralData>
            </wps:Data>
        </wps:Input>
    </wps:DataInputs>
    <wps:ResponseForm>
        <wps:RawDataOutput mimeType="application/json">
            <ows:Identifier>result</ows:Identifier>
        </wps:RawDataOutput>
    </wps:ResponseForm>
</wps:Execute>
```

### REST请求
```
POST http://localhost:8080/geoserver/ows
Content-Type: application/xml
```

## 独立版本使用

```java


public class Example {
    public static void main(String[] args) {
        JsonGeoServerLayerGeocoder geocoder = new JsonGeoServerLayerGeocoder();

        String jsonInput = "{\"operation\":\"geocode\",\"keyword\":\"天安门\",\"layerName\":\"workspace:poi_layer\",\"attributeName\":\"NAME\"}";
        String result = geocoder.processJsonRequest(jsonInput);
        System.out.println(result);
    }
}
```

## 部署说明

### 1. 编译项目
```bash
mvn clean compile
```

### 2. 打包JAR
```bash
mvn package
```

### 3. 部署到GeoServer
1. 将生成的JAR文件复制到GeoServer的`WEB-INF/lib`目录
2. 重启GeoServer
3. 在GeoServer管理界面中验证WPS进程是否可用

### 4. 验证部署
访问GeoServer WPS服务描述:
```
http://localhost:8080/geoserver/ows?service=wps&version=1.0.0&request=GetCapabilities
```

## 依赖项

### Maven依赖
```xml
<!-- JSON处理依赖 -->
<dependency>
    <groupId>com.fasterxml.jackson.core</groupId>
    <artifactId>jackson-core</artifactId>
    <version>2.15.2</version>
</dependency>
<dependency>
    <groupId>com.fasterxml.jackson.core</groupId>
    <artifactId>jackson-databind</artifactId>
    <version>2.15.2</version>
</dependency>
<dependency>
    <groupId>com.fasterxml.jackson.core</groupId>
    <artifactId>jackson-annotations</artifactId>
    <version>2.15.2</version>
</dependency>
```

## 示例程序

运行示例程序:
```bash
mvn exec:java -Dexec.mainClass="com.tiandiyuntu.mapserver.example.JsonGeoServerLayerGeocoderExample"
```

## 注意事项

1. **图层名称格式**: 使用`workspace:layer`格式
2. **坐标系**: 确保输入坐标与图层坐标系一致
3. **WFS连接**: 独立版本需要GeoServer WFS服务可访问
4. **性能优化**: 使用空间索引提高查询性能
5. **错误处理**: 所有错误都会返回JSON格式的错误信息

## 扩展功能

### 支持的几何类型
- Point (点)
- LineString (线)
- Polygon (面)
- MultiPoint (多点)
- MultiLineString (多线)
- MultiPolygon (多面)

### 自定义扩展
可以通过继承和重写相关类来扩展功能:
- 自定义JSON输入格式
- 自定义GeoJSON输出格式
- 添加新的操作类型
- 集成其他数据源

## 技术支持

如有问题，请检查:
1. GeoServer日志文件
2. 网络连接状态
3. 图层权限设置
4. 坐标系配置 