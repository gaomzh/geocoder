# GeoServer WPS进程中获取Catalog对象的解决方案

## 问题描述

在GeoServer WPS进程中，`Catalog`对象是访问GeoServer资源（如图层、样式等）的核心接口。然而，在WPS进程中获取`Catalog`对象可能会遇到困难，特别是当使用标准的WPS注册方式时。

## 解决方案

本项目提供了以下几种获取GeoServer `Catalog`对象的方法：

### 1. 使用Spring依赖注入（推荐）

这是最可靠的方法，通过Spring配置文件手动注册WPS进程并注入`Catalog`对象：

#### 1.1 修改WPS进程类

```java
public class SimpleGeocodeProcess implements GeoServerProcess {
    
    private Catalog catalog = null;
    
    // 默认构造函数，用于WPS进程注册
    public SimpleGeocodeProcess() {
        // 空构造函数
    }
    
    // 带参数的构造函数，用于依赖注入
    public SimpleGeocodeProcess(Catalog catalog) {
        this.catalog = catalog;
    }
    
    // 设置Catalog，用于Spring依赖注入
    public void setCatalog(Catalog catalog) {
        this.catalog = catalog;
    }
    
    // 获取Catalog对象
    protected Catalog getCatalog() {
        return this.catalog;
    }
    
    // WPS进程方法
    @DescribeProcess(...)
    public Geometry someProcess(...) {
        Catalog catalog = getCatalog();
        if (catalog == null) {
            throw new Exception("无法获取GeoServer目录");
        }
        // 使用catalog...
    }
}
```

#### 1.2 创建Spring配置文件

在`src/main/resources`目录下创建`applicationContext-wps.xml`文件：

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

### 2. 使用ApplicationContext获取Catalog

如果无法使用Spring配置文件，可以通过实现`ApplicationContextAware`接口来获取Spring上下文，然后从中获取`Catalog`对象：

```java
public class SimpleGeocodeProcess implements GeoServerProcess, ApplicationContextAware {
    
    private static ApplicationContext applicationContext;
    private Catalog catalog = null;
    
    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        SimpleGeocodeProcess.applicationContext = applicationContext;
    }
    
    protected Catalog getCatalog() {
        if (catalog != null) {
            return catalog;
        }
        
        if (applicationContext != null) {
            return applicationContext.getBean(Catalog.class);
        }
        
        return null;
    }
}
```

### 3. 使用GeoServerExtensions获取Catalog

另一种方法是使用GeoServer提供的`GeoServerExtensions`类：

```java
import org.geoserver.platform.GeoServerExtensions;

public class SimpleGeocodeProcess implements GeoServerProcess {
    
    protected Catalog getCatalog() {
        return GeoServerExtensions.bean(Catalog.class);
    }
}
```

## 部署注意事项

1. 确保WPS扩展已正确安装在GeoServer中
2. 将包含WPS进程的JAR文件放置在GeoServer的`WEB-INF/lib`目录下
3. 重启GeoServer服务
4. 验证WPS进程是否正确注册（通过访问`http://localhost:8080/geoserver/wps?request=GetCapabilities`）

## 故障排除

如果在获取`Catalog`时仍然遇到问题：

1. 检查GeoServer日志中是否有相关错误信息
2. 确认Spring配置文件已正确加载
3. 尝试使用简化的WPS进程进行测试
4. 确保WPS进程类有一个无参构造函数