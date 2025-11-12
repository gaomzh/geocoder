# WPS高级故障排除指南

## 问题描述

持续遇到WPS进程注册错误：
```
Cannot invoke "Object.getClass()" because "obj" is null
```

## 根本原因分析

这个错误表明：
1. **WPS进程注册机制完全失败**
2. **GeoServer无法正确处理我们的WPS进程**
3. **可能需要使用不同的注册方式或简化进程**

## 解决方案

### 方案1：使用最小化WPS进程（推荐）

我们已经创建了一个最小化的WPS进程，避免所有复杂的依赖：

#### 1.1 最小化进程特点
- ✅ 无GeoServer依赖
- ✅ 无复杂构造函数
- ✅ 最小化依赖
- ✅ 纯测试功能

#### 1.2 测试最小化进程

**测试功能请求：**
```xml
<?xml version="1.0" encoding="UTF-8"?>
<wps:Execute version="1.0.0" service="WPS"
    xmlns:wps="http://www.opengis.net/wps/1.0.0"
    xmlns:ows="http://www.opengis.net/ows/1.1">
    <ows:Identifier>gs-minimal-geocode:testFunction</ows:Identifier>
    <wps:DataInputs>
        <wps:Input>
            <ows:Identifier>input</ows:Identifier>
            <wps:Data>
                <wps:LiteralData>测试参数</wps:LiteralData>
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

**最小化地理编码请求：**
```xml
<?xml version="1.0" encoding="UTF-8"?>
<wps:Execute version="1.0.0" service="WPS"
    xmlns:wps="http://www.opengis.net/wps/1.0.0"
    xmlns:ows="http://www.opengis.net/ows/1.1">
    <ows:Identifier>gs-minimal-geocode:minimalGeocode</ows:Identifier>
    <wps:DataInputs>
        <wps:Input>
            <ows:Identifier>keyword</ows:Identifier>
            <wps:Data>
                <wps:LiteralData>天安门</wps:LiteralData>
            </wps:Data>
        </wps:Input>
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
    </wps:DataInputs>
    <wps:ResponseForm>
        <wps:RawDataOutput mimeType="application/json">
            <ows:Identifier>result</ows:Identifier>
        </wps:RawDataOutput>
    </wps:ResponseForm>
</wps:Execute>
```

### 方案2：检查GeoServer配置

#### 2.1 检查WPS扩展是否启用
1. 登录GeoServer管理界面
2. 导航到 "Services" → "WPS"
3. 确保WPS服务已启用
4. 检查服务设置是否正确

#### 2.2 检查GeoServer日志
```bash
# 查看GeoServer日志
tail -f $GEOSERVER_HOME/logs/geoserver.log | grep -i wps

# 查看启动日志
tail -f $GEOSERVER_HOME/logs/geoserver.log | grep -i "process\|factory"
```

### 方案3：使用不同的注册方式

#### 3.1 创建Spring Bean注册
创建文件：`src/main/resources/applicationContext-wps.xml`

```xml
<?xml version="1.0" encoding="UTF-8"?>
<beans xmlns="http://www.springframework.org/schema/beans"
       xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
       xsi:schemaLocation="http://www.springframework.org/schema/beans
       http://www.springframework.org/schema/beans/spring-beans.xsd">

    <!-- 注册最小化WPS进程 -->
    <bean id="minimalGeocodeProcess" class="com.tiandiyuntu.mapserver.wps.MinimalGeocodeProcess">
    </bean>

</beans>
```

#### 3.2 使用WPS扩展点
创建文件：`src/main/resources/META-INF/services/org.geoserver.wps.process.WPSProcessProvider`

内容：
```
com.tiandiyuntu.mapserver.wps.MinimalGeocodeProcessProvider
```

### 方案4：手动注册WPS进程

#### 4.1 创建WPS进程提供者
```java
@Component
public class MinimalGeocodeProcessProvider implements WPSProcessProvider {
    
    @Override
    public List<WPSProcess> getProcesses() {
        List<WPSProcess> processes = new ArrayList<>();
        processes.add(new MinimalGeocodeProcess());
        return processes;
    }
}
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

### 4. 测试最小化进程
```bash
# 测试最小化地理编码
curl -X POST "http://localhost:8080/geoserver/ows" \
  -H "Content-Type: application/xml" \
  -d @minimal_geocode_request.xml
```

## 故障排除检查清单

### ✅ 检查项目配置
- [ ] Maven依赖正确
- [ ] Java版本兼容（Java 8）
- [ ] 编译无错误
- [ ] JAR文件完整
- [ ] 服务注册文件正确

### ✅ 检查GeoServer配置
- [ ] GeoServer版本兼容（2.22.x）
- [ ] WPS扩展已启用
- [ ] 日志无错误
- [ ] 服务描述正常
- [ ] 类路径正确

### ✅ 检查部署
- [ ] JAR文件正确复制
- [ ] 类路径正确
- [ ] 服务重启完成
- [ ] 进程注册成功
- [ ] 无类加载错误

### ✅ 检查WPS进程
- [ ] 进程类正确
- [ ] 工厂类正确
- [ ] 注解正确
- [ ] 方法签名正确
- [ ] 依赖注入正确

## 常见错误和解决方案

### 错误1：ClassNotFoundException
**解决方案：**
1. 检查JAR文件是否完整
2. 验证类路径配置
3. 重启GeoServer
4. 检查包名是否正确

### 错误2：NoSuchMethodError
**解决方案：**
1. 检查GeoServer版本兼容性
2. 更新依赖版本
3. 清理并重新编译
4. 检查方法签名

### 错误3：NullPointerException
**解决方案：**
1. 检查依赖注入
2. 验证配置
3. 使用最小化进程
4. 检查构造函数

### 错误4：ProcessNotAvailableException
**解决方案：**
1. 检查进程注册
2. 验证工厂类配置
3. 查看GeoServer日志
4. 检查服务描述

## 性能优化建议

### 1. 简化进程设计
```java
// 使用最小化依赖
public class MinimalGeocodeProcess {
    // 避免复杂的依赖注入
}
```

### 2. 错误处理优化
```java
// 详细的错误日志
try {
    // 业务逻辑
} catch (Exception e) {
    logger.error("WPS process failed", e);
    throw new Exception("Process failed: " + e.getMessage(), e);
}
```

### 3. 测试驱动开发
```java
// 先测试基本功能
public String testFunction(String input) {
    return "测试成功！输入参数: " + input;
}
```

## 监控和维护

### 1. 日志监控
```bash
# 监控GeoServer日志
tail -f $GEOSERVER_HOME/logs/geoserver.log | grep -i wps

# 监控WPS进程
tail -f $GEOSERVER_HOME/logs/geoserver.log | grep -i "minimal\|geocode"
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
- 检查错误日志

## 联系支持

如果问题仍然存在，请提供以下信息：

1. **GeoServer版本和配置**
2. **完整的错误日志**
3. **WPS请求示例**
4. **项目依赖配置**
5. **部署环境信息**
6. **测试结果**

## 相关资源

- [GeoServer WPS文档](https://docs.geoserver.org/stable/en/user/services/wps/index.html)
- [WPS规范](https://www.ogc.org/standards/wps)
- [GeoServer开发指南](https://docs.geoserver.org/stable/en/developer/)
- [WPS进程开发](https://docs.geoserver.org/stable/en/developer/processes/index.html) 