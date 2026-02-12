# 隐私同意记录存储说明

## 存储位置

同意记录保存在应用的私有 SharedPreferences 文件中：

```
/data/data/<package_name>/shared_prefs/consent_prefs.xml
```

实际路径示例：
```
/data/data/org.wedevs.gomokurainstorm/shared_prefs/consent_prefs.xml
```

## 查看方法

### 使用 ADB 命令（需要 root 或开发者权限）
```bash
adb shell run-as org.wedevs.gomokurainstorm cat shared_prefs/consent_prefs.xml
```

## 保存的数据内容

| 字段 | 说明 |
|------|------|
| timestamp | 用户同意时间戳（毫秒） |
| deviceId | 设备 Android ID |
| privacyPolicyVersion | 隐私政策版本号 |
| termsOfServiceVersion | 用户须知版本号 |
| permissionsVersion | 权限说明版本号 |
| privacyPolicyAgreed | 隐私政策是否同意 |
| termsOfServiceAgreed | 用户须知是否同意 |
| permissionsAgreed | 权限说明是否同意 |
| appVersion | 应用版本名称 |
| osVersion | 操作系统版本 |
| sdkVersion | SDK 版本 |

## 版本检查逻辑

应用启动时会检查本地存储的版本与当前配置文件 (`assets/consent_config.json`) 中的版本：

- 如果本地没有记录 → 强制弹出同意页面
- 如果本地版本与当前版本不一致 → 强制弹出同意页面（让用户重新同意）
- 如果版本一致且已同意 → 直接进入应用

## 相关文件

- ConsentPreferencesManager.kt - 管理同意记录的读写
- ConsentRecord.kt - 同意记录的数据模型
- ConsentVersions.kt - 版本配置数据模型
- consent_config.json - 版本配置文件（位于 assets 目录）

## 权限说明

本应用使用了以下权限：

- **android.permission.INTERNET** - 用于连接游戏服务器
- **android.permission.ACCESS_NETWORK_STATE** - 检查网络连接状态
- **android.permission.USE_BIOMETRIC** - 用于生物识别验证，保护用户的加密密钥

生物识别权限仅用于在本地验证用户身份，不会收集或传输用户的生物特征数据。所有生物识别数据都存储在设备的安全区域（Android Keystore）。
