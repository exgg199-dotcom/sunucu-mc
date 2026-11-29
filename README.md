# SUNUCU — Minecraft Java Sunucusu (SMP + Skyblock + KalkanAC)

Paper **26.3** tabanlı, 7/24 açık kalacak şekilde ayarlanmış bir Minecraft Java sunucusu.

- **SMP**: ana dünya (`world`) survival SMP. `/smp` ile gidilir.
- **Skyblock**: BentoBox + BSkyBlock. `/skyblock` (veya `/is`) ile ada kurulur.
- **Mod menüsü**: `/menu` ile SMP / Skyblock arasında seçim.
- **KalkanAC**: bu repoda yazılmış, sunucuya özel anticheat.
- **Sürüm desteği**: ViaVersion + ViaBackwards + ViaRewind sayesinde **1.7.10 / 1.8'den 1.21.x'e kadar
  tüm sürümler** (ve daha yeni 26.x istemcileri) aynı sunucuya girebilir.

## Klasör yapısı

```
docker-compose.yml        Sunucu + otomatik yedekleme (Docker)
.env.example              RAM, port, OP, RCON şifresi ayarları
scripts/
  start.sh                Eklentileri derler ve sunucuyu başlatır
  stop.sh                 Sunucuyu güvenli kapatır
  update.sh               git pull + yeniden derle + yeniden başlat
  build-plugins.sh        KalkanAC ve SunucuCore'u derler -> build/plugins/
  run-without-docker.sh   Docker olmadan çalıştırma (çökünce kendini yeniden başlatır)
deploy/minecraft.service  VPS açılışında otomatik başlatma (systemd)
config/                   Buraya konan dosyalar sunucu klasörüne kopyalanır
plugins/
  kalkan-ac/              Anticheat eklentisinin kaynak kodu
  sunucu-core/            /smp, /skyblock, /menu ve hoş geldin mesajı
```

## Kurulum (VPS, Ubuntu)

Sunucunun **7/24 açık** kalması için 7/24 açık bir makinede çalışması gerekir (VPS / dedicated).
Önerilen: en az 4 GB RAM, 2 çekirdek. (Ücretsiz seçenek: Oracle Cloud "Always Free" ARM VPS.)

```bash
# 1) Docker kur
curl -fsSL https://get.docker.com | sh

# 2) Repoyu indir
git clone https://github.com/exgg199-dotcom/sunucu-mc.git /opt/sunucu-mc
cd /opt/sunucu-mc

# 3) Başlat (ilk açılışta .env otomatik oluşur, rastgele RCON şifresi atanır)
./scripts/start.sh

# 4) VPS yeniden başlayınca da otomatik açılsın
sudo cp deploy/minecraft.service /etc/systemd/system/
sudo systemctl daemon-reload && sudo systemctl enable minecraft
```

Güvenlik duvarında **25565/TCP** portunu açın (`sudo ufw allow 25565/tcp`, bulut sağlayıcının
panelinde de açmayı unutmayın). Oyuncular `VPS_IP:25565` ile bağlanır.

### 7/24 açık kalma nasıl sağlanıyor?

| Durum | Ne olur |
|---|---|
| Sunucu çöker | Docker `restart: unless-stopped` ile anında yeniden başlatır |
| VPS yeniden başlar | Docker + `minecraft.service` sunucuyu otomatik açar |
| Sunucu boş | `ENABLE_AUTOPAUSE=false` — duraklamaz, kapanmaz |
| Dünya bozulur | `mc-backup` her 6 saatte bir `backups/` klasörüne yedek alır (7 gün saklanır) |

### Günlük kullanım

```bash
docker compose logs -f mc          # canlı log
docker attach mc                   # konsol (çıkış: Ctrl+P sonra Ctrl+Q)
docker exec mc rcon-cli "op Oyuncu" # tek komut
./scripts/stop.sh                  # kapat
./scripts/update.sh                # güncelle
```

## Eklentiler

| Eklenti | Görev |
|---|---|
| **KalkanAC** (bizim) | Anticheat |
| **SunucuCore** (bizim) | `/smp`, `/skyblock`, `/menu`, hoş geldin mesajı |
| BentoBox + BSkyBlock | Skyblock adaları (`/is`, `/is team`, `/is settings`...) |
| ViaVersion / ViaBackwards / ViaRewind | 1.7.10 – 1.21.x ve üstü istemci desteği |
| EssentialsX | `/home`, `/tpa`, `/warp`, `/msg`, kitler, ekonomi |
| LuckPerms | Yetki / rütbe sistemi (`/lp editor`) |
| WorldEdit + WorldGuard | Spawn koruma, bölge koruma |
| Chunky | Dünya ön-oluşturma (`/chunky radius 5000` → `/chunky start`) — lagı azaltır |

Hazır eklentiler Modrinth'ten otomatik indirilir. Yeni eklenti eklemek için
`docker-compose.yml` içindeki `MODRINTH_PROJECTS` listesine Modrinth adını yazmanız yeterli.

> EssentialsX'in 26.3 için resmi sürümü henüz çıkmadığından açılışta "unsupported server version"
> uyarısı verir; test sunucusunda sorunsuz çalıştı. Yeni sürüm çıkınca `PLUGINS` satırındaki linki güncelleyin.

## KalkanAC — kendi anticheatimiz

Sunucu tarafında, istemciye güvenmeden çalışır. Her kontrol bir **VL (ihlal seviyesi)** biriktirir,
VL zamanla azalır; sınır aşılırsa ayarlanan ceza komutu (varsayılan: kick) çalışır.

| Kontrol | Yakaladığı hile | Nasıl |
|---|---|---|
| **Speed** | Hız hilesi, bhop | Yatay hız; koşma, iksir, Soul Speed (hareket hızı niteliği), buz, tavan-zıplama toleranslı |
| **Fly** | Fly, glide, spider, high-jump | Yükselme süresi, havada süzülme, vanilla yerçekimi formülü tahmini |
| **NoFall** | Düşme hasarı iptali | İstemci "yerdeyim" der ama altında blok yoksa yakalar, hasarı sunucu uygular |
| **Reach** | Uzun menzil | Gözden hedef hitbox'ına gerçek mesafe + ping telafisi |
| **KillAura** | Aura, multi-aura | Bakış açısı dışındaki vuruşlar, aynı tikte çok hedef |
| **AutoClicker** | Otomatik tıklama | CPS sınırı + tıklama aralıklarının robotik düzgünlüğü |
| **FastPlace** | Scaffold, hızlı blok koyma | Saniyedeki blok sayısı |
| **FastBreak** | FastBreak, Nuker | Kazma süresi vs. sunucunun hesapladığı kırma süresi |

Yanlış alarmı önlemek için ışınlanma, giriş, yeniden doğma, knockback/patlama, elytra, sıvı,
merdiven, örümcek ağı, slime/bal/yatak, araç ve yüksek ping durumları otomatik muaf tutulur.

**Komutlar** (`kalkan.admin`, varsayılan OP):

```
/kalkan alerts          uyarıları aç/kapat
/kalkan info <oyuncu>   oyuncunun ihlal seviyeleri ve pingi
/kalkan reset <oyuncu>  ihlalleri sıfırla
/kalkan checks          kontrol listesi
/kalkan reload          config'i yeniden yükle
```

**Yetkiler:** `kalkan.alerts` (uyarıları görme), `kalkan.bypass` (tüm kontrollerden muaf).

Ayarlar: `data/plugins/KalkanAC/config.yml` — her kontrol ayrı açılıp kapatılabilir, toleranslar ve
ceza komutları değiştirilebilir (ör. `punish-command: "ban %player% Hile"`). İhlal geçmişi:
`data/plugins/KalkanAC/violations.log`. Ayar yaparken `debug: true` ayrıntılı log yazar.

### Test edildi

Paper 26.3 üzerinde tüm eklentilerle açılıp bot istemcilerle denendi:

- Normal koşma / zıplama / vuruş → **hiç uyarı yok**
- Speed, Fly, süzülme, NoFall, Reach, KillAura, AutoClicker → **hepsi yakalandı**
- 1.8.8, 1.12.2, 1.16.5, 1.20.4, 1.21.4 istemcileri → **bağlandı**

## Eklentileri derleme

Java 25 + Maven ile: `cd plugins && mvn package`
(veya sadece `./scripts/build-plugins.sh` — Java yoksa Docker ile derler).
GitHub Actions her push'ta otomatik derler, jar'lar "Actions → eklentiler" altında indirilebilir.

## Önemli: premium / crack

`.env` içinde `ONLINE_MODE=true` sadece orijinal hesapların girmesine izin verir (önerilen).
Crack oyuncuları da almak isterseniz `ONLINE_MODE=false` yapın **ve mutlaka** bir giriş eklentisi
(ör. AuthMe / nLogin) ekleyin; yoksa herkes başkasının adıyla (OP dahil) girebilir.
