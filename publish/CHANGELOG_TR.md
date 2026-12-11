## TryItOut 0.1.0-beta (NeoForge 1.21.1)

İlk herkese açık beta. Architectury API gerekir. Test Dünyası'nı kullanmadan önce dünyalarının yedeğini al.

### İçinde ne var

**Cep Sahnesi** (yalnızca istemci, modsuz sunucuda da çalışır)
- Envanterde, JEI'de ya da EMI'de bir blok/eşyanın üstünde `W`'yi basılı tut, küçük etkileşimli bir oda açılır.
- Blok koy, kır, çevir (`T`), kullan. Kapı, yatak ve çift bitkiler doğru yerleşir, bağlı dokular birleşir.
- Blok seçici (`+` yuvası ya da `B`) arama ile; palette bir yuvaya sağ tık = kaldır. 1. yuva (odayı açtığın eşya) kalır.
- Zemin boyutu 5x5'ten 101x101'e, zemin türleri, her yöne duvar, tavan.
- Gündüz / alacakaranlık / gece, 0-15 ışık katmanı, sanal kızıltaş gücü (`V`, `Ctrl` + tekerlek).
- Silah modu: antrenman kuklası, menzil halkası, hasar sayıları, DPS, kritik, ok yörüngesi ve iniş mesafesi.
- Serbest kamera: döndür, kaydır, yakınlaştır. Bir bloğa orta tık = etrafında dön. `R` sıfırlar.

**Test Dünyası** (mod sunucuda da varsa; tek oyunculuda hep vardır)
- İkinci bir karakterle ayrı boyut: kendi envanteri, ender sandığı, canı, açlığı, XP'si, etkileri ve oyun modu. Ondan gerçek karakterine hiçbir şey geçmez.
- Gerçek bedenin gerçek dünyada kalır; hasar alırsa uyarılırsın, ölürse test biter.
- Oda ayarları, antrenman kuklaları (ad, can 1-10 000, öldürülebilir), kaydet/yükle, malzeme listesi, arkadaş daveti, sınırsız alan (sunucu izin verirse), görünmez sınır.
- Sunucu koruması: çöken blok/varlık kaldırılır, test dünyası aşırı gecikirse herkes geri gönderilir.

### Entegrasyonlar (hepsi isteğe bağlı, hiçbiri zorunlu bağımlılık değil)

**Create ve Ponder**
- Ponder sahnesi olan eşyalarda `W` Ponder'da kalır (TryItOut onu ele geçirmez).
- Ponder ekranının sol alt köşesinde iki düğme çıkar:
  - **Test dünyası** (`B`): baktığın sahneyi şu anki hâliyle gerçek bir test dünyasında açar. Yalnızca mod sunucuda varsa ve zaten test dünyasında değilsen görünür.
  - **Cep sahnesi** (`G`): aynı sahneyi Cep Sahnesi'nde açar.
- Kopyalananlar: sahnenin görünen bütün bölümleri o anki kaymalarıyla, Ponder taban plakası zemin olarak. Blok varlık verisi ve varlıklar kopyalanmaz. Varsayılan zemin Ponder damasıdır (kar bloğu + beyaz beton).
- Ponder kütüphanesi üzerinden çalıştığı için Ponder kullanan Create eklentileri de kapsanır. Yalnızca Create ile denendi.

**Create Aeronautics (Sable fiziği)**
- Gemiler Test Dünyası'nda normal Sable fiziğiyle çalışır; fizikte hiçbir şey değiştirilmez.
- Merkezi bütün aktif test alanlarının dışına (sınır + 24 blok) çıkan gemi durdurulur ve kendi alanının merkezine geri konur. Ayrılınca ya da alan temizlenince gemiler silinir.
- Alan içindeki bir gemideki bloklar yapı kutusunun içi sayılır, yani gemilere blok koyabilirsin.
- Kayıtlı test dünyaları gemi içermez (mesaj verir).
- Denendi: gemiler Test Dünyası'nda uçtu ve alandan çıkınca geri döndürüldü. Gemiye blok koyma sonradan düzeltildi, oyunda yeniden denenmedi.

**Immersive Engineering**
- JEI (ve Just Enough Immersive Multiblocks) bir IE multiblock'unu bitmiş bloğuyla gösterir; tek başına bu sadece garip görünen bir parçadır.
- Üstünde `W` tut, oda **oluşmamış yapının tamamıyla** açılır (zemin boyutu yapıya göre seçilir; paletin 1. yuvası yapıdan bir bloktur).
- Multiblock'u oluşturmak sunucu gerektirir, bu yüzden Cep Sahnesi'nde mümkün değil. Mühendis Çekici ile oluşturmak için Test Dünyası'nı kullan (oyunda henüz kontrol edilmedi).
- Denendi: köprü açıldı ve sahneler açıldı (logda 53 ve 38 bloklu sahneler).

**Mekanism**
- Özel bir köprü yok. Mekanism multiblock'ları normal bloklardan oluştuğu için Cep Sahnesi'nde kurabilirsin.
- Oluşturmak ve mekanikleri sunucu gerektirir: Test Dünyası'nı kullan. Oyunda henüz kontrol edilmedi; Mekanism'in TryItOut ile birlikte yüklendiği doğrulandı.
- Not: Test Dünyası'nın varsayılan yasak listesi (`config/tryitout-server.json`) Mekanism'in quantum entangloporter'ını ve birkaç depolama modu bloğunu (Ender Storage, AE2, Refined Storage kablosuz) içerir. Bu varsayılan listedeki blok kimlikleri doğrulanmadı.

**JEI ve EMI**
- Üstüne gelme desteği: ikisinde de herhangi bir eşyanın üstünde `W` tut.

**Sodium ve Iris**
- Sodium 0.6.13 ve Iris 1.8.12 ile shader dahil denendi (shader açıkken oda küçük bir uyarı gösterir).

### Bilinen sorunlar
- Sunucu mantığı Cep Sahnesi'nde çalışmaz: pişirme, karşılaştırıcı gibi tick'e bağlı kızıltaş, multiblock oluşturma, Create kinetiği. Bunlar için Test Dünyası'nı kullan.
- Sınırsız Test Dünyası alanında yalnızca sınırlı kısım kaydedilir.
- Arazi sahiplenme modları (FTB Chunks gibi) test dünyasında engellenmez.
- 101x101 Cep Sahnesi her değişimde kısa süre takılabilir.
- Fabric sürümü planlanıyor; bu sürüm yalnızca NeoForge.
