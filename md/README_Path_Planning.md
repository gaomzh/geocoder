# 路径规划WPS进程使用说明

## 概述

路径规划WPS进程提供了基于SHP文件的网络路径规划功能，支持多个途径点的路径计算。该进程使用Dijkstra算法计算最短路径，并支持网络图的预构建和缓存。

## 功能特性

- ✅ 从SHP文件读取网络数据
- ✅ 预构建网络图并缓存
- ✅ 网络图持久化保存到文件
- ✅ 支持多个途径点
- ✅ 两种途径点参数格式
- ✅ 优化的单参数坐标输入 ⭐ 新增
- ✅ Dijkstra最短路径算法
- ✅ 网络图统计信息
- ✅ 网络图文件管理

## WPS进程列表

### 1. Build Network Graph
构建网络图，从SHP文件读取网络数据并构建内存中的网络图。

**参数：**
- `layerName`: 网络图层名称（必需）
- `nodeIdField`: 节点ID字段（必需）
- `clearCache`: 是否清除缓存（可选，默认false）
- `saveToFile`: 是否保存到文件（可选，默认true）

**返回：** 构建结果字符串

### 2. Find Path
基本路径规划，计算从起点到终点的最短路径。

**参数：**
- `layerName`: 网络图层名称（必需）
- `startX`: 起点X坐标（必需）
- `startY`: 起点Y坐标（必需）
- `endX`: 终点X坐标（必需）
- `endY`: 终点Y坐标（必需）

**返回：** PathResult对象

### 3. Find Path with Waypoints
带途径点的路径规划（分号分隔格式）。

**参数：**
- `layerName`: 网络图层名称（必需）
- `startX`: 起点X坐标（必需）
- `startY`: 起点Y坐标（必需）
- `endX`: 终点X坐标（必需）
- `endY`: 终点Y坐标（必需）
- `waypoints`: 途径点坐标，格式：x1,y1;x2,y2;x3,y3（可选）

**返回：** PathResult对象

### 4. Find Path with Waypoints Comma
带途径点的路径规划（逗号分隔格式）。

**参数：**
- `layerName`: 网络图层名称（必需）
- `startX`: 起点X坐标（必需）
- `startY`: 起点Y坐标（必需）
- `endX`: 终点X坐标（必需）
- `endY`: 终点Y坐标（必需）
- `waypoints`: 途径点坐标，格式：x1,y1,x2,y2,x3,y3（可选）

**返回：** PathResult对象

### 5. Find Path Optimized ⭐ 新增
优化的路径规划功能，所有坐标合并到一个参数中。

**参数：**
- `layerName`: 网络图层名称（必需）
- `coordinates`: 所有坐标，格式：起点坐标,途径点坐标,终点坐标（必需）

**坐标格式说明：**
- 格式：`x1,y1,x2,y2,x3,y3,x4,y4`
- 含义：起点(x1,y1)，途径点(x2,y2)，终点(x3,y3)
- 支持多个途径点：`x1,y1,x2,y2,x3,y3,x4,y4,x5,y5` 表示起点、途径点1、途径点2、终点

**返回：** PathResult对象

**优势：**
- 参数更简洁，只需一个坐标字符串
- 支持任意数量的途径点
- 格式统一，易于解析
- 减少参数数量，提高调用效率

### 6. Get Network Stats
获取网络图统计信息。

**参数：**
- `layerName`: 网络图层名称（必需）

**返回：** 统计信息字符串

### 7. Load Network Graph
从文件加载网络图到缓存。

**参数：**
- `layerName`: 网络图层名称（必需）

**返回：** 加载结果字符串

### 8. Delete Network Graph File
删除网络图文件。

**参数：**
- `layerName`: 网络图层名称（必需）

**返回：** 删除结果字符串

### 9. List Network Graph Files
列出所有网络图文件。

**参数：** 无

**返回：** 文件列表字符串

## 途径点参数格式

### 格式1：分号分隔（推荐用于少量途径点）
```
x1,y1;x2,y2;x3,y3
```

**示例：**
```
116.4074,116.4074;116.4174,116.4074;116.4274,116.4074
```

### 格式2：逗号分隔（推荐用于大量途径点）
```
x1,y1,x2,y2,x3,y3
```

**示例：**
```
116.4074,116.4074,116.4174,116.4074,116.4274,116.4074
```

## 使用步骤

### 1. 准备网络数据
确保您的SHP文件包含线要素（LineString），这些线要素将作为网络的边。

### 2. 发布图层到GeoServer
将网络SHP文件发布为GeoServer图层，例如：`workspace:road_network`

### 3. 构建网络图
首先调用`Build Network Graph`进程构建网络图（会自动保存到文件）：

```xml
<wps:Execute service="WPS" version="1.0.0">
  <ows:Identifier>pathplanning:Build Network Graph</ows:Identifier>
  <wps:DataInputs>
    <wps:Input>
      <ows:Identifier>layerName</ows:Identifier>
      <wps:Data>
        <wps:LiteralData>workspace:road_network</wps:LiteralData>
      </wps:Data>
    </wps:Input>
    <wps:Input>
      <ows:Identifier>nodeIdField</ows:Identifier>
      <wps:Data>
        <wps:LiteralData>id</wps:LiteralData>
      </wps:Data>
    </wps:Input>
    <wps:Input>
      <ows:Identifier>clearCache</ows:Identifier>
      <wps:Data>
        <wps:LiteralData>true</wps:LiteralData>
      </wps:Data>
    </wps:Input>
    <wps:Input>
      <ows:Identifier>saveToFile</ows:Identifier>
      <wps:Data>
        <wps:LiteralData>true</wps:LiteralData>
      </wps:Data>
    </wps:Input>
  </wps:DataInputs>
</wps:Execute>
```

### 4. 执行路径规划

#### 4.1 传统方式（多参数）
调用路径规划进程：

```xml
<wps:Execute service="WPS" version="1.0.0">
  <ows:Identifier>pathplanning:Find Path with Waypoints Comma</ows:Identifier>
  <wps:DataInputs>
    <wps:Input>
      <ows:Identifier>layerName</ows:Identifier>
      <wps:Data>
        <wps:LiteralData>workspace:road_network</wps:LiteralData>
      </wps:Data>
    </wps:Input>
    <wps:Input>
      <ows:Identifier>startX</ows:Identifier>
      <wps:Data>
        <wps:LiteralData>116.3974</wps:LiteralData>
      </wps:Data>
    </wps:Input>
    <wps:Input>
      <ows:Identifier>startY</ows:Identifier>
      <wps:Data>
        <wps:LiteralData>116.3974</wps:LiteralData>
      </wps:Data>
    </wps:Input>
    <wps:Input>
      <ows:Identifier>endX</ows:Identifier>
      <wps:Data>
        <wps:LiteralData>116.4274</wps:LiteralData>
      </wps:Data>
    </wps:Input>
    <wps:Input>
      <ows:Identifier>endY</ows:Identifier>
      <wps:Data>
        <wps:LiteralData>116.4274</wps:LiteralData>
      </wps:Data>
    </wps:Input>
    <wps:Input>
      <ows:Identifier>waypoints</ows:Identifier>
      <wps:Data>
        <wps:LiteralData>116.4074,116.4074,116.4174,116.4074</wps:LiteralData>
      </wps:Data>
    </wps:Input>
  </wps:DataInputs>
</wps:Execute>
```

#### 4.2 优化方式（单参数）⭐ 推荐
使用优化的路径规划进程，所有坐标合并到一个参数：

```xml
<wps:Execute service="WPS" version="1.0.0">
  <ows:Identifier>pathplanning:Find Path Optimized</ows:Identifier>
  <wps:DataInputs>
    <wps:Input>
      <ows:Identifier>layerName</ows:Identifier>
      <wps:Data>
        <wps:LiteralData>workspace:road_network</wps:LiteralData>
      </wps:Data>
    </wps:Input>
    <wps:Input>
      <ows:Identifier>coordinates</ows:Identifier>
      <wps:Data>
        <wps:LiteralData>116.3974,116.3974,116.4074,116.4074,116.4174,116.4074,116.4274,116.4274</wps:LiteralData>
      </wps:Data>
    </wps:Input>
  </wps:DataInputs>
</wps:Execute>
```

**坐标格式说明：**
- `116.3974,116.3974` - 起点坐标
- `116.4074,116.4074` - 途径点1坐标
- `116.4174,116.4074` - 途径点2坐标
- `116.4274,116.4274` - 终点坐标

**优势对比：**
- 传统方式：6个参数（layerName, startX, startY, endX, endY, waypoints）
- 优化方式：2个参数（layerName, coordinates）
- 参数减少67%，调用更简洁

## 返回结果

路径规划进程返回`PathResult`对象，包含以下信息：

- `path`: 路径点列表（List<Point>）
- `totalDistance`: 总距离
- `nodeCount`: 节点数量

## 注意事项

1. **网络图缓存**：网络图会缓存在内存中，避免重复构建。如果网络数据发生变化，请设置`clearCache=true`重新构建。

2. **网络图持久化**：网络图会自动保存到GeoServer的data目录下的`network_graphs`文件夹中，重启服务后会自动加载。

3. **坐标系统**：确保所有坐标使用相同的坐标系统。

4. **网络连通性**：确保网络数据是连通的，否则可能无法找到路径。

5. **性能考虑**：对于大型网络，建议在服务启动时预构建网络图。

6. **错误处理**：如果无法找到路径，进程会抛出异常。

7. **文件管理**：可以使用`List Network Graph Files`查看所有保存的网络图文件，使用`Delete Network Graph File`删除不需要的文件。

## 故障排除

### 常见问题

1. **"网络图未构建"错误**
   - 解决方案：先调用`Build Network Graph`进程

2. **"无法找到有效的网络节点"错误**
   - 检查坐标是否在网络范围内
   - 检查网络数据是否连通

3. **"无法找到路径"错误**
   - 检查起点和终点是否在网络连通区域内
   - 检查网络数据质量

### 调试建议

1. 使用`Get Network Stats`检查网络图是否正确构建
2. 检查坐标系统是否一致
3. 验证SHP文件中的线要素质量

## 示例代码

参考`PathPlanningExample.java`文件中的完整使用示例。 