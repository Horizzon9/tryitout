## TryItOut 0.2.0-beta (NeoForge 1.21.1)

**⚠ Artık hem sunucuda hem istemcide zorunlu.** TryItOut'u olmayan oyuncular modlu sunucuya giremez; istemci modsuz sunuculardan çıkar. 0.1.0'daki kayıtlı test dünyaları açılmayabilir.

### Yeni
- Simgeli, piksel tarzında yeni arayüz; daha az tuş. `?` düğmesi kontrolleri gösterir.
- Better Combat desteği: silah modunda silahın menzili ve kombo hasar çarpanları.
- Vanilla sınıflarını genişletmeyen modlu yay, arbalet ve mızraklar da tanınıyor ("tahmini" olarak işaretli).
- Silahların hedefe göre kendi ek hasarı hesaba katılıyor.
- Test dünyası: Sıfırla düğmesi, çıkışta otomatik kayıt, `/tryitout join <oyuncu>`, davette çevrimiçi oyuncu listesi.
- Kayıtlar artık sınır dışında yapılanları ve dünya ayarlarını (saat, hava, kurallar) da içeriyor.
- Sunucu ayarları: `restrictCommands` (kapalıyken bütün komutlar normal çalışır), `invulnerable` (varsayılan açık).

### Düzeltmeler
- Cep sahnesinde kızıltaş artık komşularını güncelliyor (toz, lamba vb.).
- Bloklar kameraya göre değil, tıklanan yüze göre yerleşiyor.
- Sıfırla/çıkış, alanda değişen her şeyi (sınır dışı dahil) temizliyor.
- Misafirler, sahibin sonradan değiştirdiği ayarları (boyut, sınırsız alan) alıyor.
- Antrenman kuklaları "tek vuruşta öldüren" silahlarla ölmüyor; katı ve hitbox'ı doğru.
- Test karakterinde Curios yuvaları boş başlıyor.
- LAN'da güvensiz çıkıştan sonra oyuncular arasında envanter karışabilmesi düzeltildi.
- Modlu yataklar artık hayalet vanilla yatak çizmiyor.
- FTB Quests ilerlemesi ve ödülleri test dünyasında sayılmıyor.

### Performans
- Büyük cep sahneleri (51x51, 101x101) yalnızca değişen kısmı yeniden kuruyor; cam/su varken kamerayı döndürmek sahneyi yeniden kurmuyor.
- Sunucuda çarpışma, patlama, sıvı ve kukla kontrolleri hafifledi; oturum kaydından kaynaklanan takılma giderildi.
