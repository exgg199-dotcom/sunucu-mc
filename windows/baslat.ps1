# =====================================================================
#  SUNUCU - Windows tek tık başlatıcı
#  Java'yı, Paper sunucusunu, eklentileri ve playit.gg tünelini kendisi
#  indirir. Sunucu çökerse/kapanırsa otomatik yeniden başlatır.
#  Çalıştırmak için: SUNUCUYU-BASLAT.bat dosyasına çift tıkla.
# =====================================================================
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'   # Invoke-WebRequest'i çok hızlandırır
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$Version  = '26.3'
$RepoRoot = Split-Path -Parent $PSScriptRoot
$Server   = Join-Path $RepoRoot 'sunucu'
$Plugins  = Join-Path $Server 'plugins'
New-Item -ItemType Directory -Force -Path $Plugins | Out-Null
Set-Location $Server

function Info($msg) { Write-Host ">> $msg" -ForegroundColor Cyan }

# ---------- 1) Java 25 (taşınabilir, yönetici izni gerekmez) ----------
$JavaDir = Join-Path $Server 'java'
$Java = Get-ChildItem -Path $JavaDir -Recurse -Filter java.exe -ErrorAction SilentlyContinue |
        Where-Object { $_.FullName -match '\\bin\\java\.exe$' } | Select-Object -First 1
if (-not $Java) {
    Info 'Java 25 indiriliyor (bir kere, ~50 MB)...'
    $zip = Join-Path $Server 'java.zip'
    Invoke-WebRequest -UseBasicParsing -OutFile $zip `
        'https://api.adoptium.net/v3/binary/latest/25/ga/windows/x64/jre/hotspot/normal/eclipse?project=jdk'
    Expand-Archive -Force $zip $JavaDir
    Remove-Item $zip
    $Java = Get-ChildItem -Path $JavaDir -Recurse -Filter java.exe |
            Where-Object { $_.FullName -match '\\bin\\java\.exe$' } | Select-Object -First 1
}
$Java = $Java.FullName

# ---------- 2) Paper sunucusu ----------
if (-not (Test-Path 'paper.jar')) {
    Info "Paper $Version indiriliyor..."
    $build = Invoke-RestMethod "https://fill.papermc.io/v3/projects/paper/versions/$Version/builds/latest"
    Invoke-WebRequest -UseBasicParsing -OutFile 'paper.jar' $build.downloads.'server:default'.url
}

# ---------- 3) Eklentiler ----------
$Modrinth = @('viaversion','viabackwards','viarewind','authmereloaded','packetevents','luckperms',
              'bentobox','bskyblock','worldedit','worldguard','chunky')
foreach ($slug in $Modrinth) {
    $target = Join-Path $Plugins "$slug.jar"
    if (Test-Path $target) { continue }
    $q = [uri]::EscapeDataString('["paper"]')
    $g = [uri]::EscapeDataString("[`"$Version`"]")
    $versions = Invoke-RestMethod "https://api.modrinth.com/v2/project/$slug/version?loaders=$q&game_versions=$g"
    if ($versions.Count -gt 0) {
        Invoke-WebRequest -UseBasicParsing -OutFile $target $versions[0].files[0].url
        Info "$slug indirildi"
    } else {
        Write-Host "!! $slug için $Version sürümü bulunamadı, atlandı" -ForegroundColor Yellow
    }
}
$ess = Join-Path $Plugins 'essentialsx.jar'
if (-not (Test-Path $ess)) {
    Invoke-WebRequest -UseBasicParsing -OutFile $ess 'https://cdn.modrinth.com/data/hXiIvTyT/versions/nY6VN1XH/EssentialsX-2.22.0.jar'
    Info 'essentialsx indirildi'
}
# Kendi eklentilerimiz (KalkanAC + SunucuCore) - repodaki hazır jar'lar
Copy-Item -Force (Join-Path $RepoRoot 'hazir-eklentiler\*.jar') $Plugins

# ---------- 4) Sunucu ayarları ----------
Set-Content -Encoding ascii 'eula.txt' 'eula=true'
if (-not (Test-Path 'server.properties')) {
    @(
        'online-mode=false',            # crack + premium herkes girer (AuthMe şifre ister)
        'white-list=false',             # 26.x varsayılanı açık - herkes girebilsin
        'enforce-secure-profile=false', # eski sürüm oyuncular sohbet edebilsin
        'motd=\u00a76\u00a7lSUNUCU \u00a78\u00bb \u00a7aSMP \u00a77| \u00a7bSkyblock \u00a78\u00bb \u00a7e1.8 - 1.21+',
        'max-players=100',
        'spawn-protection=0',
        'difficulty=normal',
        'view-distance=10',
        'simulation-distance=8'
    ) | Set-Content -Encoding ascii 'server.properties'
}

# Eski kurulumlarda kalan whitelist'i kapat
(Get-Content 'server.properties') -replace '^white-list=true','white-list=false' | Set-Content -Encoding ascii 'server.properties'

# ---------- 5) playit.gg tüneli (farklı internetlerden bağlanmak için) ----------
$Playit = Join-Path $Server 'playit.exe'
if (-not (Test-Path $Playit)) {
    Info 'playit.gg tüneli indiriliyor...'
    Invoke-WebRequest -UseBasicParsing -OutFile $Playit `
        'https://github.com/playit-cloud/playit-agent/releases/latest/download/playit-windows-x86_64-signed.exe'
}
if (-not (Get-Process -Name 'playit' -ErrorAction SilentlyContinue)) {
    Info 'playit.gg ayrı pencerede açılıyor - ilk seferde oradaki linke tıklayıp tüneli onayla.'
    Start-Process -FilePath $Playit -WorkingDirectory $Server
}

# ---------- 6) RAM ve başlatma döngüsü ----------
$totalGb = [math]::Floor((Get-CimInstance Win32_ComputerSystem).TotalPhysicalMemory / 1GB)
$ramGb = [math]::Max(2, [math]::Min(6, [math]::Floor($totalGb / 2)))
Info "Sunucuya $ramGb GB RAM ayrıldı."

$flags = @("-Xms${ramGb}G", "-Xmx${ramGb}G", '-XX:+UseG1GC', '-XX:+ParallelRefProcEnabled',
           '-XX:MaxGCPauseMillis=200', '-XX:+UnlockExperimentalVMOptions', '-XX:+DisableExplicitGC',
           '-XX:G1NewSizePercent=30', '-XX:G1MaxNewSizePercent=40', '-XX:G1HeapRegionSize=8M',
           '-XX:G1ReservePercent=20', '-XX:InitiatingHeapOccupancyPercent=15',
           '-Dstdout.encoding=UTF-8', '-jar', 'paper.jar', '--nogui')

while ($true) {
    Write-Host ''
    Write-Host '=================================================================' -ForegroundColor Green
    Write-Host '  Sunucu açılıyor. Aynı bilgisayardan girmek için:  localhost' -ForegroundColor Green
    Write-Host '  Arkadaşların için playit penceresindeki adresi ver.' -ForegroundColor Green
    Write-Host '  ILK GIREN OYUNCU OTOMATIK OP OLUR - ilk sen gir!' -ForegroundColor Yellow
    Write-Host '  Kapatmak için bu pencereye "stop" yaz.' -ForegroundColor Green
    Write-Host '=================================================================' -ForegroundColor Green
    & $Java @flags
    if (Test-Path (Join-Path $Server 'KAPAT')) { Remove-Item (Join-Path $Server 'KAPAT'); break }
    Write-Host '>> Sunucu kapandı, 10 sn içinde yeniden başlıyor (tamamen kapatmak için pencereyi kapat)...' -ForegroundColor Yellow
    Start-Sleep -Seconds 10
}
