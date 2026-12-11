<img src="https://cdn.modrinth.com/data/J1gNPZfd/images/8418b296259177fc7e1375226e84aed7bd3fd5a2.png" alt="TryItOut" width="100%">

![NeoForge 1.21.1](https://img.shields.io/badge/NEOFORGE-1.21.1-e8742a?style=for-the-badge) ![Durum: Beta](https://img.shields.io/badge/DURUM-BETA-d4a017?style=for-the-badge) ![Lisans: MPL-2.0](https://img.shields.io/badge/LISANS-MPL--2.0-4fa3ff?style=for-the-badge)

**TryItOut, herhangi bir blok ya da eşyayı dünyandan çıkmadan denemeni sağlar.** Envanterde, JEI'de ya da EMI'de üstüne gel, **`W`'yi basılı tut**; oyununun üstünde küçük, etkileşimli bir oda açılır. Koy, aydınlat, güç ver, bir kukla üstünde kılıç salla. Creative dünya yok, yükleme ekranı yok, dağınıklık yok.

Gerçeğini mi istiyorsun? **Test Dünyası**'na gir: kendi envanteri ve gerçek oyun mekaniği olan ayrı bir boyut; gerçek karakterin ve gerçek dünyan ise dokunulmadan kalır.

*[Architectury API](https://modrinth.com/mod/architectury-api) gerekir · Minecraft 1.21.1 (NeoForge 21.1+). Fabric planlanıyor.*

<img src="https://cdn.modrinth.com/data/J1gNPZfd/images/d1302b0f990e02157604c97aed1a3ff48de4bae3.png" alt="Cep Sahnesi" width="100%">

- **W'yi tut, bu kadar.** Tuşu basılı tutarken bir çubuk dolar, sonra oda açılır. Envanterde, JEI'de ve EMI'de çalışır.
- **Özgürce kur.** Blok koy, kır, çevir (`T`), kullan. Kapı, yatak ve çift bitkiler doğru yerleşir, bağlı dokular birleşir.
- **Herhangi bir bloğu seç.** `+` yuvası (ya da `B`) arama ile bütün blokları listeler. Bir yuvaya sağ tıkla = kaldır.
- **Büyük ya da küçük.** 5×5'ten **101×101**'e zemin, istediğin yöne duvar, tablo, sarmaşık ve asılı bloklar için tavan.
- **Işık ve gece/gündüz.** Gündüz, alacakaranlık ve gece arasında geç, her bloğun 0-15 ışık seviyesini gör (kırmızı = mob doğabilir).
- **Kızıltaş gücü.** Herhangi bir bloğa sanal güç ver (`V`, `Ctrl` + tekerlek 0-15). Lamba, meşale, tekrarlayıcı, partikül ve animasyonlar 20 TPS çalışır.
- **Silah modu.** Kılıç, yay, arbalet, trident ve fırlatılanlar için korkuluk, menzil halkası, hasar sayıları, DPS, kritik ve ok yörüngesi. Modlu hasar ve menzil dahil.
- **Serbest kamera.** Döndür, kaydır, yakınlaştır; bir bloğa orta tıkla, etrafında dön.
- **Tasarımı güvenli.** Hiç blok, eşya ya da varlık kaydetmez ve açıkken sunucuya bir şey göndermez; mod olmayan sunucuda da çalışır. Bozuk bir modlu blok oyunu çökertmez, ⚠ rozeti gösterir.

<img src="https://cdn.modrinth.com/data/J1gNPZfd/images/0f72ff072d263cdb6db1208b72a26b20329dd6da.png" alt="Test Dünyası" width="100%">

*Modun sunucuda da olması gerekir (tek oyunculuda hep vardır).* Sahnede **Test dünyası**'na bas, yaptığın şey gerçek bir boyuta kopyalanır.

- **İkinci karakter.** Ayrı envanter, ender sandığı, can, açlık, XP, etkiler ve oyun modu. Test dünyasından gerçek karakterine hiçbir şey geçmez.
- **Gerçek bedenin bekler.** Gerçek dünyada kalır; hasar alırsa uyarılırsın, ölürse test biter.
- **Oda ayarları.** Boyut 5-101 ya da **sınırsız** (sunucu izin verirse), pusulalı duvarlar, tavan, zemin/duvar/tavan blokları, odayı kilitle, oyun modu, saat, hava, mob doğması, ateş, rastgele tick, ölünce envanter, komutlar.
- **Antrenman kuklaları.** Ekle, adlandır, canını ayarla (1-10 000) ya da öldürülebilir yap. Vuruş sayacı, hasar, DPS ve menzil göstergesi.
- **Kaydet, paylaş, say.** Test dünyalarını kaydet ve yükle, yapının maliyetini gösteren **malzeme listesi** al, bir arkadaşını testine davet et.
- **Kapalı alan.** Bariyer bloksuz görünmez sınır, sıvılar taşmaz, patlamalar odayı kıramaz. Sınırsız alanlarda bir işaret seni merkeze yönlendirir.
- **Sunucu koruması.** Hata veren blok ya da varlık sunucuyu çökertmek yerine kaldırılır, test dünyası aşırı gecikirse herkes geri gönderilir, yasaklı blok/eşya listesi `config/tryitout-server.json` içindedir.

<img src="https://cdn.modrinth.com/data/J1gNPZfd/images/fe98500aabf4abd1c07cbc03079774de0847dad6.png" alt="Kontroller" width="100%">

| Tuş | Nerede | Ne yapar |
|---|---|---|
| `W` basılı tut | Envanter / JEI / EMI | Cep Sahnesi'ni aç |
| `B` | Cep Sahnesi | Blok seçici |
| `T` | Cep Sahnesi | İmlecin altındaki bloğu çevir |
| `1`-`9` | Cep Sahnesi | Palet yuvası |
| `L` / `N` / `V` | Cep Sahnesi | Işık katmanı / gece-gündüz / sanal güç |
| `R` | Cep Sahnesi | Kamerayı sıfırla |
| `Y` | Test Dünyası | Çık |

Bütün tuşlar Kontroller'den değiştirilebilir. Test ayarları, test dünyaları ve hızlı kayıt için varsayılan tuş yoktur.

<img src="https://cdn.modrinth.com/data/J1gNPZfd/images/66c1e0e6dac735d81eddc91a60ed4c4db6a1bb18.png" alt="Uyumluluk" width="100%">

| | Gerekli mi | Sürüm |
|---|---|---|
| Minecraft | evet | 1.21.1 |
| NeoForge | evet | 21.1+ |
| Architectury API | evet | 13+ |
| Create Aeronautics | hayır | Test Dünyası'nda gemiler |
| Immersive Engineering | hayır | Multiblock yerleşimi |
| Mekanism | hayır | Cep Sahnesi'nde multiblock'lar |
| JEI / EMI | hayır | Üstüne gelme desteği |

Shader'larla (oda küçük bir uyarı gösterir) ve Sodium ile çalışır.

<img src="https://cdn.modrinth.com/data/J1gNPZfd/images/83b8f5fa6d987ea61fcf19c9653a9e0aba28a394.png" alt="SSS" width="100%">

**Envanterim güvende mi?** Test Dünyası ayrı bir profil kullanır; gerçek profilin girmeden önce diske yazılır ve çıkınca geri yüklenir, çökme olsa bile. Bu bir **beta**: denemeden önce dünyanın yedeğini al.

**Modsuz sunucuda çalışır mı?** Cep Sahnesi çalışır, çünkü yalnızca istemcidedir. Test Dünyası için modun sunucuda da olması gerekir.

**Makinem neden Cep Sahnesi'nde çalışmıyor?** Sunucunun mantığına ihtiyaç duyan şeyler (pişirme, karşılaştırıcı, multiblock oluşturma) orada çalışmaz. Bunun için Test Dünyası'nı kullan.

**Fabric ya da Forge sürümü var mı?** Henüz yok. TryItOut şimdilik NeoForge 1.21.1, Fabric sürümü planlanıyor.

**Bilinen sınırlar.** Sınırsız alanda yalnızca sınırlı kısım kaydedilir. Arazi sahiplenme modları (FTB Chunks gibi) test dünyasında engellenmez. 101×101 oda her değişimde kısa süre takılabilir.

**Hata mı buldun?** `latest.log` ile birlikte bildir. Mod kimliği: `tryitout`.

*Mozilla Public License 2.0 ile lisanslıdır.*
