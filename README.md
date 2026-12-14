# 美云 Android

当前测试版本为 0.10。客户端入口在 `native/MainActivity.java`，Android 资源在 `app/src/main/res`。当前 APK 由原生 Java 脚本构建。

## Windows 构建

使用 PowerShell 7、Android SDK 37.0 和 Build Tools 36.0.0。检查 `native/build.ps1` 和 `native/split.ps1` 中的 JDK 路径，默认使用 Android Studio 的 JBR。

```powershell
pwsh -NoProfile -File native/build.ps1
pwsh -NoProfile -File native/split.ps1
```

通用包和各架构 APK 输出到项目根目录。脚本使用本机调试签名。不同机器生成的签名可能不同，覆盖安装需要相同签名。
