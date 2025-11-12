# 优化路径规划功能使用说明

## 概述

优化路径规划功能是路径规划WPS进程的新增功能，它将所有坐标参数合并到一个字符串中，大大简化了API调用，提高了用户体验。

## 功能特点

### ⭐ 主要优势
- **参数简化**: 从6个参数减少到2个参数（减少67%）
- **格式统一**: 所有坐标使用统一的逗号分隔格式
- **易于解析**: 简单的字符串解析，支持任意数量的途径点
- **向后兼容**: 保留原有的多参数方法，不影响现有代码

### 📋 坐标格式
```
格式: x1,y1,x2,y2,x3,y3,x4,y4
含义: 起点坐标,途径点坐标,终点坐标
```

## WPS进程

### Find Path Optimized
优化的路径规划功能，所有坐标合并到一个参数中。

**参数：**
- `layerName`: 网络图层名称（必需）
- `coordinates`: 所有坐标，格式：起点坐标,途径点坐标,终点坐标（必需）

**返回：** PathResult对象

## 使用示例

### 1. 基本路径规划（起点到终点）
```java
// 格式：起点坐标,终点坐标
PathResult result = PathPlanningProcess.findPathOptimized(
    "workspace:road_network",
    "116.3974,116.3974,116.4074,116.4074"
);
```

### 2. 单途径点路径规划
```java
// 格式：起点坐标,途径点坐标,终点坐标
PathResult result = PathPlanningProcess.findPathOptimized(
    "workspace:road_network",
    "116.3974,116.3974,116.4074,116.4074,116.4174,116.4174"
);
```

### 3. 多途径点路径规划
```java
// 格式：起点坐标,途径点1坐标,途径点2坐标,终点坐标
PathResult result = PathPlanningProcess.findPathOptimized(
    "workspace:road_network",
    "116.3974,116.3974,116.4074,116.4074,116.4174,116.4074,116.4274,116.4274"
);
```

### 4. WPS调用示例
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

## 坐标解析规则

### 解析逻辑
1. **起点坐标**: 前两个值 `coordinates[0], coordinates[1]`
2. **终点坐标**: 最后两个值 `coordinates[length-2], coordinates[length-1]`
3. **途径点坐标**: 中间的所有值，按顺序解析

### 示例解析
```
输入: "116.3974,116.3974,116.4074,116.4074,116.4174,116.4074,116.4274,116.4274"
解析:
  起点: (116.3974, 116.3974)
  途径点1: (116.4074, 116.4074)
  途径点2: (116.4174, 116.4074)
  终点: (116.4274, 116.4274)
```

## 参数对比

### 传统方式 vs 优化方式

| 特性 | 传统方式 | 优化方式 |
|------|----------|----------|
| 参数数量 | 6个 | 2个 |
| 参数列表 | layerName, startX, startY, endX, endY, waypoints | layerName, coordinates |
| 调用复杂度 | 高 | 低 |
| 格式统一性 | 否 | 是 |
| 途径点数量限制 | 有限 | 无限制 |

### 代码对比
```java
// 传统方式
PathResult result = PathPlanningProcess.findPathWithWaypointsComma(
    "workspace:road_network",
    116.3974, 116.3974,  // 起点
    116.4274, 116.4274,  // 终点
    "116.4074,116.4074,116.4174,116.4074"  // 途径点
);

// 优化方式
PathResult result = PathPlanningProcess.findPathOptimized(
    "workspace:road_network",
    "116.3974,116.3974,116.4074,116.4074,116.4174,116.4074,116.4274,116.4274"
);
```

## 错误处理

### 常见错误及解决方案

1. **坐标参数为空**
   ```
   错误: 坐标参数不能为空
   解决: 确保提供有效的坐标字符串
   ```

2. **坐标数量不足**
   ```
   错误: 坐标参数格式错误，至少需要起点和终点坐标（4个值）
   解决: 确保至少提供起点和终点坐标
   ```

3. **坐标数量不匹配**
   ```
   错误: 坐标参数格式错误，坐标值必须是成对的（x,y）
   解决: 确保坐标值是成对的，不能有奇数个值
   ```

4. **无效数字**
   ```
   错误: 坐标参数包含无效的数字
   解决: 确保所有坐标值都是有效的数字
   ```

## 最佳实践

### 1. 坐标格式建议
- 使用逗号分隔坐标值
- 确保坐标值成对出现
- 避免在坐标值中使用空格（会自动去除）

### 2. 性能优化
- 先构建网络图，再进行路径规划
- 利用网络图缓存机制
- 对于重复的路径规划，考虑缓存结果

### 3. 错误处理
- 始终使用try-catch包装调用
- 检查返回的PathResult是否为空
- 验证坐标值的有效性

## 测试

运行测试类验证功能：
```java
OptimizedPathPlanningTest.main(args);
```

测试内容包括：
- 基本路径规划测试
- 单途径点测试
- 多途径点测试
- 错误参数测试
- 参数数量对比

## 总结

优化路径规划功能通过简化参数结构，显著提高了API的易用性：

✅ **参数数量减少67%**  
✅ **调用更简洁**  
✅ **格式统一，易于解析**  
✅ **支持任意数量的途径点**  
✅ **向后兼容，不影响现有代码**  

这个优化功能使得路径规划API更加用户友好，特别适合需要频繁调用路径规划功能的场景。 