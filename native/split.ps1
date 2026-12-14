$ErrorActionPreference="Stop"
$PSNativeCommandUseErrorActionPreference=$true
Set-Location $PSScriptRoot
$env:JAVA_HOME="D:\android-studio\jbr"
$b="$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0"
$sign="$b\apksigner.bat"
$src=(Resolve-Path ../MeiYun-0.10.apk).Path
$cert=(& $sign verify --print-certs $src | Select-String 'certificate SHA-256 digest').Line
$zip=[IO.Compression.ZipFile]::OpenRead($src)
try {
    $libs=$zip.Entries | Where-Object FullName -like 'lib/*/*.so'
    $libs | Format-Table FullName,CompressedLength
    $abis=$libs | ForEach-Object {$_.FullName.Split('/')[1]} | Sort-Object -Unique
    if('arm64-v8a' -notin $abis){throw 'Missing ARM64'}
} finally {$zip.Dispose()}
foreach($abi in $abis){
    $name=switch($abi){'arm64-v8a'{'ARM64'} 'armeabi-v7a'{'ARM32'} default{$abi}}
    $files=@($libs | Where-Object FullName -like "lib/$abi/*" | ForEach-Object Name)
    if(Compare-Object ($libs.Name | Sort-Object -Unique) $files){Write-Warning "Incomplete ABI $abi";continue}
    $apk="../MeiYun-0.10-$name.apk"
    Copy-Item $src out/split.zip -Force
    $archive=[IO.Compression.ZipFile]::Open((Resolve-Path out/split.zip).Path,'Update')
    try {
        foreach($entry in @($archive.Entries)){
            if(($entry.FullName -like 'lib/*' -and $entry.FullName -notlike "lib/$abi/*") -or $entry.FullName -match '^META-INF/([^/]+\.(RSA|DSA|EC|SF)|MANIFEST.MF)$'){$entry.Delete()}
        }
    } finally {$archive.Dispose()}
    & "$b/zipalign.exe" -f -P 16 4 out/split.zip out/split-aligned.apk
    & $sign sign --ks "$HOME/.android/debug.keystore" --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android --out $apk out/split-aligned.apk
    $actual=(& $sign verify --print-certs $apk | Select-String 'certificate SHA-256 digest').Line
    if(!$cert -or $actual -ne $cert){throw 'Signature mismatch'}
    & "$b/aapt.exe" dump badging $apk | Select-String 'native-code'
    Get-Item $apk | Select-Object Name,Length
}
Copy-Item $src ../MeiYun-0.10-Universal.apk -Force
Get-Item ../MeiYun-0.10-Universal.apk | Select-Object Name,Length
