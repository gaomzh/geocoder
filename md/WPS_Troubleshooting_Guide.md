# WPS故障排除详细指南

## 问题描述

持续遇到WPS进程注册错误：
```
Cannot invoke "java.lang.Class.getDeclaredField(String)" because "holder" is null
```

## 根本原因分析

这个错误通常由以下原因造成：

1. **WPS进程注册机制问题**: GeoServer无法正确实例化WPS进程
2. **依赖注入失败**: Catalog对象无法正确注入
3. **类加载器问题**: 类路径或类加载器配置问题
4. **GeoServer版本兼容性**: WPS进程与GeoServer版本不兼容

## 解决方案

### 方案1：使用简化的WPS进程（推荐）

我们已经创建了一个简化的WPS进程，避免复杂的依赖注入问题：

#### 1.1 简化进程特点
- ✅ 无复杂构造函数
- ✅ 最小化依赖
- ✅ 清晰的错误处理
- ✅ 标准WPS接口

#### 1.2 使用简化进程

**地理编码请求示例：**
```xml
<?xml version="1.0" encoding="UTF-8"?>
<wps:Execute version="1.0.0" service="WPS"
    xmlns:wps="http://www.opengis.net/wps/1.0.0"
    xmlns:ows="http://www.opengis.net/ows/1.1">
    <ows:Identifier>gs-simple-geocode:simpleGeocode</ows:Identifier>
    <wps:DataInputs>
        <wps:Input>
            <ows:Identifier>keyword</ows:Identifier>
            <wps:Data>
                <wps:LiteralData>天安门</wps:LiteralData>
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

**逆地理编码请求示例：**
```xml
<?xml version="1.0" encoding="UTF-8"?>
<wps:Execute version="1.0.0" service="WPS"
    xmlns:wps="http://www.opengis.net/wps/1.0.0"
    xmlns:ows="http://www.opengis.net/ows/1.1">
    <ows:Identifier>gs-simple-geocode:simpleReverseGeocode</ows:Identifier>
    <wps:DataInputs>
        <wps:Input>
            <ows:Identifier>x</ows:Identifier>
            <wps:Data>
                <wps:LiteralData>116.3974</wps:LiteralData>
            </wps:Data>
        </wps:Input>
        <wps:Input>
            <ows:Identifier>y</ows:Identifier>
            <wps:Data>
                <wps:LiteralData>39.9093</wps:LiteralData>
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
        <wps:RawDataOutput mimeType="text/plain">
            <ows:Identifier>result</ows:Identifier>
        </wps:RawDataOutput>
    </wps:ResponseForm>
</wps:Execute>
```

### 方案2：手动注册WPS进程

如果简化进程仍然有问题，可以尝试手动注册：

#### 2.1 创建Spring配置文件
创建文件：`src/main/resources/applicationContext-wps.xml`

```xml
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

#### 2.2 修改WPS进程类
```java
public class SimpleGeocodeProcess implements GeoServerProcess {
    
    private Catalog catalog;
    
    public void setCatalog(Catalog catalog) {
        this.catalog = catalog;
    }
    
    protected Catalog getCatalog() {
        return this.catalog;
    }
    
    // ... 其他方法
}
```

### 方案3：使用WPS扩展点

#### 3.1 创建WPS扩展
```java
@Component
public class GeocodeWPSProcessProvider implements WPSProcessProvider {
    
    @Override
    public List<WPSProcess> getProcesses() {
        List<WPSProcess> processes = new ArrayList<>();
        processes.add(new SimpleGeocodeProcess());
        return processes;
    }
}
```

#### 3.2 注册扩展
在 `src/main/resources/META-INF/services/` 目录下创建：
`org.geoserver.wps.process.WPSProcessProvider`

内容：
```
com.tiandiyuntu.mapserver.wps.GeocodeWPSProcessProvider
```

## 部署和测试步骤

### 1. 清理和重新编译
```bash
# 清理项目
mvn clean

# 重新编译
mvn compile

# 打包
mvn package
```

### 2. 部署到GeoServer
```bash
# 停止GeoServer
$GEOSERVER_HOME/bin/shutdown.sh

# 清理旧的JAR文件
rm -f $GEOSERVER_HOME/webapps/geoserver/WEB-INF/lib/geocoder-*.jar

# 复制新的JAR文件
cp target/geocoder-1.0-SNAPSHOT.jar $GEOSERVER_HOME/webapps/geoserver/WEB-INF/lib/

# 启动GeoServer
$GEOSERVER_HOME/bin/startup.sh
```

### 3. 验证WPS进程注册
```bash
# 检查WPS服务描述
curl "http://localhost:8080/geoserver/ows?service=wps&version=1.0.0&request=GetCapabilities"
```

### 4. 测试WPS进程
```bash
# 测试简化地理编码
curl -X POST "http://localhost:8080/geoserver/ows" \
  -H "Content-Type: application/xml" \
  -d @simple_geocode_request.xml
```

## 故障排除检查清单

### ✅ 检查项目配置
- [ ] Maven依赖正确
- [ ] Java版本兼容（Java 8）
- [ ] 编译无错误
- [ ] JAR文件完整

### ✅ 检查GeoServer配置
- [ ] GeoServer版本兼容（2.22.x）
- [ ] WPS扩展已启用
- [ ] 日志无错误
- [ ] 服务描述正常

### ✅ 检查部署
- [ ] JAR文件正确复制
- [ ] 类路径正确
- [ ] 服务重启完成
- [ ] 进程注册成功

### ✅ 检查数据
- [ ] 图层存在且可访问
- [ ] 属性字段正确
- [ ] 坐标系匹配
- [ ] 权限设置正确

## 常见错误和解决方案

### 错误1：ClassNotFoundException
**解决方案：**
1. 检查JAR文件是否完整
2. 验证类路径配置
3. 重启GeoServer

### 错误2：NoSuchMethodError
**解决方案：**
1. 检查GeoServer版本兼容性
2. 更新依赖版本
3. 清理并重新编译

### 错误3：NullPointerException
**解决方案：**
1. 检查Catalog注入
2. 验证图层配置
3. 使用简化进程

### 错误4：ProcessNotAvailableException
**解决方案：**
1. 检查进程注册
2. 验证工厂类配置
3. 查看GeoServer日志

## 性能优化建议

### 1. 缓存优化
```java
// 使用静态缓存
private static final Map<String, SimpleFeatureSource> sourceCache = new ConcurrentHashMap<>();
```

### 2. 查询优化
```java
// 使用空间索引
private static final Map<String, STRtree> spatialIndexCache = new ConcurrentHashMap<>();
```

### 3. 错误处理优化
```java
// 详细的错误日志
logger.error("WPS process failed", e);
```

## 监控和维护

### 1. 日志监控
```bash
# 监控GeoServer日志
tail -f $GEOSERVER_HOME/logs/geoserver.log | grep -i wps
```

### 2. 性能监控
```bash
# 检查WPS进程响应时间
curl -w "@curl-format.txt" -o /dev/null -s "http://localhost:8080/geoserver/ows"
```

### 3. 定期维护
- 清理过期缓存
- 更新WPS进程版本
- 优化性能配置

## 联系支持

如果问题仍然存在，请提供以下信息：

1. **GeoServer版本和配置**
2. **完整的错误日志**
3. **WPS请求示例**
4. **项目依赖配置**
5. **部署环境信息**

## 相关资源

- [GeoServer WPS文档](https://docs.geoserver.org/stable/en/user/services/wps/index.html)
- [WPS规范](https://www.ogc.org/standards/wps)
- [GeoServer开发指南](https://docs.geoserver.org/stable/en/developer/) 