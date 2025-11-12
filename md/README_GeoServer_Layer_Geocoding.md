# GeoServer图层地理编码功能

本项目提供了基于GeoServer发布图层的地理编码和逆地理编码功能，支持直接读取GeoServer发布的图层进行地理编码操作。

## 功能特性

### 1. WPS进程版本
- **GeoServerLayerGeocodeProcess**: 在GeoServer中作为WPS服务运行
- 直接访问GeoServer目录中的图层
- 支持地理编码、逆地理编码、批量地理编码和空间查询

### 2. 独立版本
- **GeoServerLayerGeocoder**: 不依赖GeoServer环境
- 通过WFS服务访问GeoServer发布的图层
- 可以在任何Java应用中使用

## 主要功能

### 地理编码 (Geocoding)
根据关键词在GeoServer图层中查找匹配的POI，并返回其几何位置。

### 逆地理编码 (Reverse Geocoding)
根据给定的坐标点，在GeoServer图层中查找最近的POI。

### 批量地理编码
处理多个关键词，一次性返回多个地理编码结果。

### 空间查询
查找指定区域内的所有POI。

## 使用方法

### 1. WPS进程使用

#### 地理编码
```xml
POST /geoserver/ows
Content-Type: application/xml

<wps:Execute service="WPS" version="1.0.0"
  xmlns:wps="http://www.opengis.net/wps/1.0.0"
  xmlns:ows="http://www.opengis.net/ows/1.1">
  <ows:Identifier>gs-layer-geocode:geocodeFromLayer</ows:Identifier>
  <wps:DataInputs>
    <wps:Input>
      <ows:Identifier>keyword</ows:Identifier>
      <wps:Data>
        <wps:LiteralData>北京</wps:LiteralData>
      </wps:Data>
    </wps:Input>
    <wps:Input>
      <ows:Identifier>layerName</ows:Identifier>
      <wps:Data>
        <wps:LiteralData>workspace:poi_layer</wps:LiteralData>
      </wps:Data>
    </wps:Input>
    <wps:Input>
      <ows:Identifier>attributeName</ows:Identifier>
      <wps:Data>
        <wps:LiteralData>NAME</wps:LiteralData>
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

#### 逆地理编码
```xml
POST /geoserver/ows
Content-Type: application/xml

<wps:Execute service="WPS" version="1.0.0"
  xmlns:wps="http://www.opengis.net/wps/1.0.0"
  xmlns:ows="http://www.opengis.net/ows/1.1">
  <ows:Identifier>gs-layer-geocode:reverseGeocodeFromLayer</ows:Identifier>
  <wps:DataInputs>
    <wps:Input>
      <ows:Identifier>point</ows:Identifier>
      <wps:Data>
        <wps:ComplexData mimeType="application/wkt">
          <![CDATA[POINT(116.3974 39.9093)]]>
        </wps:ComplexData>
      </wps:Data>
    </wps:Input>
    <wps:Input>
      <ows:Identifier>layerName</ows:Identifier>
      <wps:Data>
        <wps:LiteralData>workspace:poi_layer</wps:LiteralData>
      </wps:Data>
    </wps:Input>
    <wps:Input>
      <ows:Identifier>resultAttributeName</ows:Identifier>
      <wps:Data>
        <wps:LiteralData>NAME</wps:LiteralData>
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

### 2. 独立版本使用

```java
// 创建地理编码器实例
GeoServerLayerGeocoder geocoder = new GeoServerLayerGeocoder();

// 配置参数
String wfsUrl = "http://localhost:8080/geoserver/wfs";
String layerName = "workspace:poi_layer";
String attributeName = "NAME";

// 地理编码
Geometry result = geocoder.geocodeFromWFS("北京", wfsUrl, layerName, attributeName, true, 1);

// 逆地理编码
Point searchPoint = geocoder.createPoint(116.3974, 39.9093);
String poiName = geocoder.reverseGeocodeFromWFS(searchPoint, wfsUrl, layerName, attributeName, 0.01, true);

// 批量地理编码
Geometry batchResult = geocoder.batchGeocodeFromWFS("北京,上海,广州", wfsUrl, layerName, attributeName);

// 空间查询
Point centerPoint = geocoder.createPoint(116.3974, 39.9093);
Geometry searchArea = centerPoint.buffer(0.1);
Geometry spatialResult = geocoder.spatialQueryFromWFS(searchArea, wfsUrl, layerName, attributeName);
```

## 参数说明

### 地理编码参数
- `keyword`: 要搜索的关键词（名称/地址）
- `layerName`: GeoServer图层名称（例如 "workspace:layer"）
- `attributeName`: 用于搜索的属性列名（例如 "NAME"）
- `fuzzyMatch`: 是否使用模糊匹配（包含关系），默认true
- `maxResults`: 最大返回结果数量，默认1

### 逆地理编码参数
- `point`: 输入的坐标点
- `layerName`: GeoServer图层名称
- `resultAttributeName`: 要返回的属性列名
- `tolerance`: 搜索半径（单位与图层坐标系一致），默认0.01
- `additionalAttributes`: 是否返回额外的属性信息，默认false

## 部署说明

### 1. 编译项目
```bash
mvn clean compile
```

### 2. 打包JAR文件
```bash
mvn clean package
```

### 3. 部署到GeoServer
将生成的JAR文件复制到GeoServer的`WEB-INF/lib`目录下，然后重启GeoServer。

### 4. 验证部署
访问GeoServer的WPS服务页面，应该能看到新的地理编码进程：
- `gs-layer-geocode:geocodeFromLayer`
- `gs-layer-geocode:reverseGeocodeFromLayer`

## 注意事项

1. **图层要求**: 确保GeoServer中已发布相应的图层，且图层包含几何信息和属性信息。

2. **坐标系**: 注意图层的坐标系，确保查询参数与图层坐标系一致。

3. **性能优化**: 对于大型图层，建议在数据库层面创建空间索引以提高查询性能。

4. **错误处理**: 代码包含完善的错误处理机制，会抛出详细的异常信息。

5. **缓存机制**: 空间索引会被缓存以提高重复查询的性能。

## 示例程序

项目包含完整的示例程序 `GeoServerLayerGeocoderExample.java`，演示了各种功能的使用方法。

## 技术支持

如有问题，请检查：
1. GeoServer服务是否正常运行
2. 图层是否正确发布
3. 网络连接是否正常
4. 参数配置是否正确 