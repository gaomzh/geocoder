# 路径规划WPS进程测试指南

## 问题分析

之前WPS进程没有正确显示的原因是：
1. `PathResult`是一个自定义类，GeoServer无法正确序列化
2. WPS进程返回类型必须是GeoServer能够识别的标准类型

## 修复方案

已将所有返回`PathResult`的WPS进程方法修改为返回`String`类型，并添加了`formatPathResult`方法来格式化结果。

## 可用的WPS进程

### 1. 测试进程
- **进程名称**: `tdyt-pathplanning:Test Path Planning`
- **描述**: 测试路径规划WPS进程注册
- **参数**: 
  - `message`: 测试消息（可选，默认值："Hello WPS"）
- **返回**: 字符串格式的测试结果

### 2. 分析图层几何类型
- **进程名称**: `tdyt-pathplanning:Analyze Layer Geometry`
- **描述**: 分析图层几何类型分布
- **参数**:
  - `layerName`: 图层名称
  - `sampleSize`: 采样数量（可选，默认值：1000）
- **返回**: 几何类型分析结果字符串

### 3. 调试网络图
- **进程名称**: `tdyt-pathplanning:Debug Network Graph`
- **描述**: 调试网络图详细信息
- **参数**:
  - `layerName`: 网络图层名称
- **返回**: 网络图调试信息字符串

### 4. 构建网络图
- **进程名称**: `tdyt-pathplanning:Build Network Graph`
- **描述**: 从SHP文件构建网络图
- **参数**:
  - `layerName`: 网络图层名称
  - `nodeIdField`: 节点ID字段
  - `clearCache`: 是否清除缓存（可选，默认值：false）
  - `saveToFile`: 是否保存到文件（可选，默认值：true）
- **返回**: 构建结果字符串

### 5. 基础路径规划
- **进程名称**: `tdyt-pathplanning:Find Path`
- **描述**: 在网络上查找最短路径
- **参数**:
  - `layerName`: 网络图层名称
  - `startX`: 起点X坐标
  - `startY`: 起点Y坐标
  - `endX`: 终点X坐标
  - `endY`: 终点Y坐标
- **返回**: 路径规划结果字符串

### 6. 基础路径规划（返回要素集合）
- **进程名称**: `tdyt-pathplanning:Find Path Feature`
- **描述**: 在网络上查找最短路径并返回要素集合
- **参数**:
  - `layerName`: 网络图层名称
  - `startX`: 起点X坐标
  - `startY`: 起点Y坐标
  - `endX`: 终点X坐标
  - `endY`: 终点Y坐标
- **返回**: 路径规划结果要素集合（SimpleFeatureCollection）

### 7. 带途径点的路径规划
- **进程名称**: `tdyt-pathplanning:Find Path with Waypoints`
- **描述**: 在网络上查找带途径点的最短路径
- **参数**:
  - `layerName`: 网络图层名称
  - `startX`: 起点X坐标
  - `startY`: 起点Y坐标
  - `endX`: 终点X坐标
  - `endY`: 终点Y坐标
  - `waypoints`: 途径点坐标，格式：x1,y1;x2,y2;x3,y3（可选）
- **返回**: 路径规划结果字符串

### 8. 带途径点的路径规划（返回要素集合）
- **进程名称**: `tdyt-pathplanning:Find Path with Waypoints Feature`
- **描述**: 在网络上查找带途径点的最短路径并返回要素集合
- **参数**:
  - `layerName`: 网络图层名称
  - `startX`: 起点X坐标
  - `startY`: 起点Y坐标
  - `endX`: 终点X坐标
  - `endY`: 终点Y坐标
  - `waypoints`: 途径点坐标，格式：x1,y1;x2,y2;x3,y3（可选）
- **返回**: 路径规划结果要素集合（SimpleFeatureCollection）

### 9. 优化的路径规划
- **进程名称**: `tdyt-pathplanning:Find Path Optimized`
- **描述**: 优化的路径规划功能，所有坐标合并到一个参数
- **参数**:
  - `layerName`: 网络图层名称
  - `coordinates`: 所有坐标，格式：起点坐标,途径点坐标,终点坐标
- **返回**: 路径规划结果字符串

### 10. 优化的路径规划（返回要素集合）
- **进程名称**: `tdyt-pathplanning:Find Path Optimized Feature`
- **描述**: 优化的路径规划功能，返回要素集合
- **参数**:
  - `layerName`: 网络图层名称
  - `coordinates`: 所有坐标，格式：起点坐标,途径点坐标,终点坐标
- **返回**: 路径规划结果要素集合（SimpleFeatureCollection）

### 11. 网络图管理
- **进程名称**: `tdyt-pathplanning:Get Network Stats`
- **描述**: 获取网络图统计信息
- **参数**:
  - `layerName`: 网络图层名称
- **返回**: 网络图统计信息字符串

- **进程名称**: `tdyt-pathplanning:Load Network Graph`
- **描述**: 从文件加载网络图
- **参数**:
  - `layerName`: 网络图层名称
- **返回**: 加载结果字符串

- **进程名称**: `tdyt-pathplanning:List Network Graph Files`
- **描述**: 列出所有网络图文件
- **参数**: 无
- **返回**: 文件列表字符串

## 测试步骤

1. **重新编译和部署**
   ```bash
   mvn clean package
   # 将生成的jar文件复制到GeoServer的WEB-INF/lib目录
   ```

2. **重启GeoServer**

3. **验证WPS进程注册**
   - 访问GeoServer管理界面
   - 进入"服务" -> "WPS"
   - 查看"进程"标签页
   - 应该能看到以"tdyt-pathplanning:"开头的进程

4. **测试简单进程**
   - 使用"Test Path Planning"进程进行简单测试
   - 输入任意消息，验证返回结果

5. **分析图层几何类型**
   - 使用"Analyze Layer Geometry"进程分析图层几何类型分布
   - 确认图层是否包含LineString或MultiLineString要素

6. **调试网络图**
   - 使用"Debug Network Graph"进程查看网络图详细信息
   - 确认节点数量和坐标范围

7. **测试路径规划功能**
   - 先使用"Build Network Graph"构建网络图
   - 然后使用"Find Path"进行路径规划测试
   - 使用"Find Path Feature"测试返回要素集合的路径规划功能

8. **测试要素集合返回功能**
   - 使用"Find Path Feature"、"Find Path with Waypoints Feature"或"Find Path Optimized Feature"
   - 这些方法返回SimpleFeatureCollection，可以直接在GIS应用中显示路径

## 要素集合结构

返回的SimpleFeatureCollection包含以下字段：
- **geometry**: LineString几何对象，表示路径
- **path_id**: 路径ID（字符串）
- **total_distance**: 总距离（双精度浮点数）
- **node_count**: 节点数量（整数）
- **description**: 描述信息（字符串）

## 预期结果

修复后，WPS进程应该能够：
1. 正确显示在GeoServer的WPS进程列表中
2. 接受参数并返回格式化的字符串结果
3. 提供完整的路径规划功能
4. 返回SimpleFeatureCollection对象，可直接在GIS应用中显示

## 故障排除

如果WPS进程仍然不显示：
1. 检查jar文件是否正确部署到WEB-INF/lib
2. 检查GeoServer日志中是否有错误信息
3. 确认META-INF/services/org.geotools.process.ProcessFactory文件包含正确的工厂类
4. 重启GeoServer并清除缓存 