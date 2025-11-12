# 网络图文件存储说明

## 概述

路径规划WPS进程支持将构建的网络图保存到GeoServer的data目录中，实现网络图的持久化存储。这样可以在服务重启后自动加载网络图，避免重复构建，提高系统性能。

## 存储位置

### 默认存储目录
网络图文件默认保存在GeoServer数据目录下的`network_graphs`文件夹中：
```
{GEOSERVER_DATA_DIR}/network_graphs/
```

### 目录结构
```
data_dir/
├── network_graphs/
│   ├── workspace_layer.network
│   ├── workspace_road_network.network
│   └── ...
├── workspaces/
├── styles/
└── ...
```

## 文件命名规则

网络图文件的命名规则为：
- 将图层名称中的冒号(`:`)替换为下划线(`_`)
- 添加`.network`扩展名

**示例：**
- 图层名称：`workspace:road_network`
- 文件名：`workspace_road_network.network`

## 数据目录配置

### 1. 系统属性配置
在GeoServer启动时设置系统属性：
```bash
-DGEOSERVER_DATA_DIR=/path/to/geoserver/data
```

### 2. 环境变量配置
设置环境变量：
```bash
export GEOSERVER_DATA_DIR=/path/to/geoserver/data
```

### 3. 默认目录
如果未配置，默认使用`data_dir`作为数据目录。

## 文件格式

网络图文件使用Java序列化格式存储，包含以下信息：
- 网络节点信息（ID、几何坐标、邻居关系）
- 网络边信息（LineString几何）
- 图层名称
- 构建时间戳

## 文件管理功能

### 1. 自动保存
构建网络图时，如果设置`saveToFile=true`（默认值），会自动保存到文件：
```java
PathPlanningProcess.buildNetworkGraph("workspace:road_network", "id", true, true);
```

### 2. 自动加载
当缓存中找不到网络图时，会自动尝试从文件加载：
```java
// 自动从文件加载
PathResult result = PathPlanningProcess.findPath("workspace:road_network", startX, startY, endX, endY);
```

### 3. 手动加载
可以手动从文件加载网络图：
```java
String result = PathPlanningProcess.loadNetworkGraphFromFile("workspace:road_network");
```

### 4. 文件列表
查看所有保存的网络图文件：
```java
String fileList = PathPlanningProcess.listNetworkGraphFiles();
```

### 5. 删除文件
删除指定的网络图文件：
```java
String result = PathPlanningProcess.deleteNetworkGraphFile("workspace:road_network");
```

## 使用场景

### 1. 首次构建
```java
// 构建并保存网络图
String result = PathPlanningProcess.buildNetworkGraph(
    "workspace:road_network", "id", true, true);
```

### 2. 服务重启后
```java
// 自动从文件加载，无需重新构建
PathResult pathResult = PathPlanningProcess.findPath(
    "workspace:road_network", startX, startY, endX, endY);
```

### 3. 数据更新后
```java
// 清除缓存并重新构建
String result = PathPlanningProcess.buildNetworkGraph(
    "workspace:road_network", "id", true, true);
```

## 性能优势

### 1. 启动时间优化
- 避免每次启动都重新构建网络图
- 大型网络图可以节省大量启动时间

### 2. 内存使用优化
- 网络图按需加载
- 避免同时加载所有网络图占用过多内存

### 3. 响应时间优化
- 从文件加载比重新构建快得多
- 提高路径规划响应速度

## 注意事项

### 1. 文件权限
确保GeoServer有读写网络图目录的权限：
```bash
chmod 755 {GEOSERVER_DATA_DIR}/network_graphs
```

### 2. 磁盘空间
网络图文件可能较大，确保有足够的磁盘空间：
- 小型网络：几MB
- 中型网络：几十MB
- 大型网络：几百MB

### 3. 数据一致性
- 当SHP文件更新时，需要重新构建网络图
- 建议定期清理过期的网络图文件

### 4. 备份策略
建议将网络图文件纳入备份计划：
```bash
# 备份网络图文件
cp -r {GEOSERVER_DATA_DIR}/network_graphs /backup/
```

## 故障排除

### 1. 文件无法保存
**问题：** 网络图无法保存到文件
**解决方案：**
- 检查目录权限
- 检查磁盘空间
- 检查数据目录配置

### 2. 文件无法加载
**问题：** 网络图文件无法加载
**解决方案：**
- 检查文件是否存在
- 检查文件是否损坏
- 检查序列化版本兼容性

### 3. 文件路径错误
**问题：** 找不到正确的数据目录
**解决方案：**
- 检查GEOSERVER_DATA_DIR配置
- 使用绝对路径
- 检查目录结构

## 监控和维护

### 1. 文件大小监控
定期检查网络图文件大小：
```bash
du -sh {GEOSERVER_DATA_DIR}/network_graphs/*
```

### 2. 文件数量监控
检查网络图文件数量：
```java
String fileList = PathPlanningProcess.listNetworkGraphFiles();
System.out.println(fileList);
```

### 3. 清理策略
定期清理不需要的网络图文件：
```java
// 删除过期的网络图文件
PathPlanningProcess.deleteNetworkGraphFile("old_layer");
```

## 最佳实践

1. **定期备份**：将网络图文件纳入备份计划
2. **版本管理**：为不同版本的网络图使用不同的文件名
3. **监控告警**：监控网络图文件的大小和数量
4. **清理策略**：定期清理过期的网络图文件
5. **权限管理**：确保适当的文件权限设置 