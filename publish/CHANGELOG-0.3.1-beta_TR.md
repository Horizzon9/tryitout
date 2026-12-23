## TryItOut 0.3.1-beta (NeoForge 1.21.1)

Sunucuyu ve bütün oyuncuları güncelleyin: TryItOut iki tarafta da zorunlu.

### Değişiklikler
- Test dünyasında artık varsayılan olarak hiçbir blok ya da eşya yasak değil. Ender sandıkları, quantum bağlantıları, QIO, Flux Networks ve benzerleri konup kullanılabilir, ama yalnızca test dünyasının içinde birbirine ulaşır. Eski varsayılan yasaklar mevcut sunucu ayar dosyalarından bir kez silinir; kendi eklediğiniz yasaklar kalır.
- Modların bütün sunucu için tuttuğu verilerin (ortak depo, frekans, ağ, banka hesabı) test dünyasında ayrı bir kopyası var. Orada yaptıklarınız gerçeğini değiştirmez.
- Deposunu kendine özel yolla paylaşan modlar için ek koruma: Mekanism, Applied Energistics 2, Ender Storage, Flux Networks, Create, Create: Numismatics, Powah, Refurbished Furniture, Ender Drives, You're in Grave Danger ve başkaları.
- Test dünyası için çalışan kod artık gerçek dünyadaki blokları, varlıkları, envanterleri ve deneyimi değiştiremez.
- Karakter ve dünya dosyaları arka planda yazılıyor; cep sahnesi ışık sayıları ve menzil gösterimi için daha az tekrar hesap yapıyor.

### Düzeltmeler
- 20'nin üstündeki can ve altın kalpler test dünyasına girip çıkınca artık kaybolmuyor.
- Test dünyasındayken bağlantı kopup geri girince Curios bonusları yeniden çalışıyor.
- Test dünyasındayken oyundan çıkınca oyun "Dünya kaydediliyor" ekranında takılabiliyordu.
- Ölüm ekranında bekleyen oyuncular test dünyasından düzgün çıkamıyordu.
- Test dünyasındaki bir şeyin yol açtığı sunucu çökmesi, gerçek dünyadaki sandıkların boş kaydedilmesine neden olabiliyordu.
- Modlu bir blok silinirken hata verirse test alanının temizliği artık yarıda kalmıyor.
- Cep sahnesinde bir bloğun menüsündeyken Esc ya da E her şeyi kapatmak yerine sahneye dönüyor.
- Cep sahnesinden JEI'yi ya da test dünyaları listesini açmak artık sahneyi kaybettirmiyor.
- Test dünyası ayarları, silah paneli ve kontroller paneli küçük pencerelere sığıyor.

### Bilinen sınırlar
- Deposunu kendine özel yolla paylaşan ve henüz kapsanmayan modlar yalnızca genel korumayı alır. Öbür tarafa geçen bir şey görürseniz modun adıyla bildirin.
- /give gibi yönetici komutları kısıtlanmaz.
- Bu bir beta: güncellemeden önce dünyanızı yedekleyin.
