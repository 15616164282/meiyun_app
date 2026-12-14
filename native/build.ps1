$ErrorActionPreference="Stop"
$PSNativeCommandUseErrorActionPreference=$true
Set-Location $PSScriptRoot
$env:JAVA_HOME="D:\android-studio\jbr"
$env:Path="$env:JAVA_HOME\bin;$env:Path"
$sdk="$env:LOCALAPPDATA\Android\Sdk"
$b="$sdk\build-tools\36.0.0"
$j="$sdk\platforms\android-37.0\android.jar"
New-Item -Type Directory -Force out/v5classes | Out-Null
& "$b/aapt2.exe" compile --dir ../app/src/main/res -o out/res.zip
& "$b/aapt2.exe" link -A assets -I $j --manifest AndroidManifest.xml -o out/base.apk out/res.zip
javac --release 11 -encoding UTF-8 -classpath "$j;hev/classes.jar" -d out/v5classes MainActivity.java Tunnel.java Engine.java
jar cf out/app.jar -C out/v5classes .
& "$b/d8.bat" --min-api 26 --lib $j --output out out/app.jar hev/classes.jar
Copy-Item hev/jni/* mihomo/lib -Recurse -Force
jar uf out/base.apk -C out classes.dex -C mihomo lib
& "$b/zipalign.exe" -f 4 out/base.apk out/aligned.apk
$key="$HOME/.android/debug.keystore"
if (!(Test-Path $key)) {
 keytool -genkeypair -keystore $key -storetype JKS -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US" -storepass android -keypass android
}
& "$b/apksigner.bat" sign --ks $key --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android --out ../MeiYun-0.10.apk out/aligned.apk
& "$b/apksigner.bat" verify --verbose ../MeiYun-0.10.apk
