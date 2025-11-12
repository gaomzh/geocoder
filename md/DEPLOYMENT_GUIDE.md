# GeoServer WPS进程部署指南

## 概述

本指南详细说明了如何在GeoServer中部署和测试修改后的WPS进程。通过正确的部署步骤，可以确保WPS进程能够正确获取GeoServer的`Catalog`对象，从而访问GeoServer中的资源。

## 前提条件

- 已安装GeoServer（推荐版本2.19.x或更高）
- 已安装GeoServer WPS扩展
- Maven 3.6.x或更高版本
- JDK 8或更高版本

## 构建项目

1. 使用Maven构建项目：

```bash
mvn clean package
```

2. 构建成功后，将生成的JAR文件（`target/geocoder-1.0-SNAPSHOT.jar`）复制到GeoServer的`WEB-INF/lib`目录下：

```bash
cp target/geocoder-1.0-SNAPSHOT.jar /path/to/geoserver/webapps/geoserver/WEB-INF/lib/
```

## 部署步骤

### 1. 使用Spring配置文件（推荐）

我们已经在项目中添加了Spring配置文件`applicationContext-wps.xml`，它会自动注册WPS进程并注入`Catalog`对象。确保该文件包含在JAR包中：

```xml
<!-- src/main/resources/applicationContext.xml -->
<?xml version="1.0" encoding="UTF-8"?>
<beans xmlns="http://www.springframework.org/schema/beans"
       xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
       xsi:schemaLocation="http://www.springframework.org/schema/beans
       http://www.springframework.org/schema/beans/spring-beans.xsd">

    <!-- 手动注册WPS进程 -->
    <bean id="simpleGeocodeProcess" class="com.tiandiyuntu.mapserver.wps.SimpleGeocodeProcess">
        <property name="catalog" ref="catalog"/>
    </bean>

</beans>
```

### 2. 使用SPI机制（已配置）

我们已经在`META-INF/services/org.geotools.process.ProcessFactory`文件中注册了进程工厂：

```
com.tiandiyuntu.mapserver.wps.ShapefileGeocodeProcessFactory
com.tiandiyuntu.mapserver.wps.MinimalGeocodeProcessFactory
com.tiandiyuntu.mapserver.wps.SimpleGeocodeProcessFactory
```

## 重启GeoServer

部署JAR文件后，重启GeoServer服务：

```bash
# Linux/Mac
/path/to/geoserver/bin/shutdown.sh
/path/to/geoserver/bin/startup.sh

# Windows
/path/to/geoserver/bin/shutdown.bat
/path/to/geoserver/bin/startup.bat
```

## 验证部署

### 1. 检查WPS进程是否注册成功

访问GeoServer WPS GetCapabilities请求：

```
http://localhost:8080/geoserver/wps?request=GetCapabilities
```

在返回的XML中搜索`Simple Geocoder`，确认进程已注册。

### 2. 测试WPS进程

使用以下XML请求测试`simpleGeocode`进程：

```xml
<wps:Execute xmlns:wps="http://www.opengis.net/wps/1.0.0" xmlns:ows="http://www.opengis.net/ows/1.1" xmlns:xlink="http://www.w3.org/1999/xlink" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" service="WPS" version="1.0.0" xsi:schemaLocation="http://www.opengis.net/wps/1.0.0 http://schemas.opengis.net/wps/1.0.0/wpsExecute_request.xsd">
  <ows:Identifier>gs:simpleGeocode</ows:Identifier>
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
        <wps:LiteralData>cities</wps:LiteralData>
      </wps:Data>
    </wps:Input>
    <wps:Input>
      <ows:Identifier>attributeName</ows:Identifier>
      <wps:Data>
        <wps:LiteralData>name</wps:LiteralData>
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

可以使用curl发送请求：

```bash
curl -X POST -H "Content-Type: text/xml" -d @request.xml http://localhost:8080/geoserver/wps
```

## 故障排除

### 1. 日志检查

如果WPS进程无法正常工作，检查GeoServer日志文件（`logs/geoserver.log`）中的错误信息。

### 2. 常见问题

#### Catalog为null

如果日志中显示"未获取到catalog"，可能的原因：

- Spring配置文件未正确加载
- WPS进程类没有正确实现依赖注入

解决方案：

- 确认`applicationContext-wps.xml`文件在JAR包中
- 确认WPS进程类有正确的setter方法和构造函数

#### 进程未注册

如果在GetCapabilities响应中找不到进程，可能的原因：

- SPI配置文件未正确加载
- 进程工厂类有错误

解决方案：

- 确认`META-INF/services/org.geotools.process.ProcessFactory`文件在JAR包中
- 检查进程工厂类的实现

## 参考资料

- [GeoServer WPS开发指南](https://docs.geoserver.org/latest/en/user/services/wps/index.html)
- [GeoServer应用开发指南](https://docs.geoserver.org/latest/en/developer/)
- [Spring Framework文档](https://docs.spring.io/spring-framework/docs/current/reference/html/)