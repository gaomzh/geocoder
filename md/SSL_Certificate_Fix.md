# Maven SSL证书问题解决方案

## 问题描述

在使用IDEA打包时遇到SSL证书验证失败的错误：

```
Failed to execute goal on project geocoder: Could not resolve dependencies for project com.tiandiyuntu.mapserver:geocoder:jar:1.0-SNAPSHOT: Failed to collect dependencies at org.geotools:gt-wfs:jar:28.6: Failed to read artifact descriptor for org.geotools:gt-wfs:jar:28.6: The following artifacts could not be resolved: org.geotools:gt-wfs:pom:28.6 (absent): Could not transfer artifact org.geotools:gt-wfs:pom:28.6 from/to osgeo (https://repo.osgeo.org/repository/release/): sun.security.validator.ValidatorException: PKIX path building failed: sun.security.provider.certpath.SunCertPathBuilderException: unable to find valid certification path to requested target
```

## 解决方案

### 方案1：使用修复后的pom.xml（推荐）

1. **备份原始pom.xml**：
   ```bash
   cp pom.xml pom.xml.backup
   ```

2. **使用修复后的pom.xml**：
   ```bash
   cp pom_fixed.xml pom.xml
   ```

3. **清理Maven缓存**：
   ```bash
   mvn clean
   rm -rf ~/.m2/repository/org/geotools
   ```

4. **重新编译**：
   ```bash
   mvn clean compile
   ```

### 方案2：使用Maven设置文件

1. **复制settings.xml到Maven配置目录**：
   ```bash
   # Windows
   copy settings.xml %USERPROFILE%\.m2\settings.xml
   
   # Linux/Mac
   cp settings.xml ~/.m2/settings.xml
   ```

2. **在IDEA中配置Maven设置**：
   - 打开IDEA设置 (File → Settings)
   - 导航到 Build, Execution, Deployment → Build Tools → Maven
   - 在 "User settings file" 中选择 `settings.xml` 文件
   - 点击 "Override" 复选框

3. **重新导入项目**：
   - 右键点击项目根目录
   - 选择 "Maven → Reload project"

### 方案3：临时禁用SSL验证（不推荐用于生产环境）

1. **在IDEA的VM选项中添加**：
   ```
   -Dmaven.wagon.http.ssl.insecure=true
   -Dmaven.wagon.http.ssl.allowall=true
   -Dmaven.wagon.http.ssl.ignore.validity.dates=true
   ```

2. **或者在命令行中使用**：
   ```bash
   mvn clean compile -Dmaven.wagon.http.ssl.insecure=true
   ```

## 主要修改内容

### 1. 仓库URL修改
- 将 `https://` 改为 `http://` 来避免SSL问题
- 添加了阿里云镜像作为备用

### 2. 仓库顺序优化
- 将中央仓库放在最前面
- 使用HTTP协议访问OSGeo仓库

### 3. 添加备用仓库
- 添加了JitPack作为备用仓库
- 配置了多个镜像源

## 验证解决方案

### 1. 检查依赖下载
```bash
mvn dependency:resolve
```

### 2. 测试编译
```bash
mvn clean compile
```

### 3. 测试打包
```bash
mvn clean package
```

## 常见问题

### Q1: 仍然出现SSL错误
**A1**: 尝试以下步骤：
1. 清理Maven本地仓库：`rm -rf ~/.m2/repository`
2. 重新下载依赖：`mvn dependency:purge-local-repository`
3. 使用离线模式：`mvn -o clean compile`

### Q2: 某些依赖仍然无法下载
**A2**: 尝试以下方法：
1. 检查网络连接
2. 使用VPN或代理
3. 手动下载JAR文件到本地仓库

### Q3: IDEA仍然报错
**A3**: 尝试以下步骤：
1. 重启IDEA
2. 清理IDEA缓存：File → Invalidate Caches
3. 重新导入项目

## 预防措施

### 1. 定期更新Maven版本
```bash
# 检查Maven版本
mvn -version

# 建议使用Maven 3.8+版本
```

### 2. 配置稳定的镜像源
在 `settings.xml` 中配置阿里云镜像：
```xml
<mirrors>
    <mirror>
        <id>aliyun</id>
        <name>Aliyun Maven Repository</name>
        <url>https://maven.aliyun.com/repository/public</url>
        <mirrorOf>central</mirrorOf>
    </mirror>
</mirrors>
```

### 3. 使用本地仓库缓存
```bash
# 创建本地仓库备份
tar -czf maven-repo-backup.tar.gz ~/.m2/repository

# 恢复本地仓库
tar -xzf maven-repo-backup.tar.gz -C ~/.m2/
```

## 性能优化建议

### 1. 并行下载
在 `settings.xml` 中添加：
```xml
<settings>
    <servers>
        <server>
            <id>central</id>
            <configuration>
                <httpConfiguration>
                    <all>
                        <connectionTimeout>120000</connectionTimeout>
                        <readTimeout>120000</readTimeout>
                    </all>
                </httpConfiguration>
            </configuration>
        </server>
    </servers>
</settings>
```

### 2. 使用本地缓存
```bash
# 启用本地缓存
mvn dependency:go-offline

# 预下载所有依赖
mvn dependency:resolve-plugins
```

## 联系支持

如果问题仍然存在，请：
1. 检查网络连接
2. 尝试使用不同的Maven版本
3. 联系网络管理员检查防火墙设置
4. 考虑使用Docker容器进行开发

## 相关链接

- [Maven官方文档](https://maven.apache.org/guides/)
- [OSGeo Maven仓库](https://repo.osgeo.org/)
- [阿里云Maven镜像](https://maven.aliyun.com/) 