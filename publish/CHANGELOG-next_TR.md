## TryItOut (sonraki sürüm, NeoForge 1.21.1)

### Yeni
- Borular, kablolar ve makineler için test dünyası sınırı: test dünyası çalışırken içindeki hiçbir şey eşya, sıvı ya da enerji bağlantılarıyla gerçek dünyadaki depolara, tanklara ya da enerjiye ulaşamaz; gerçek dünya da test dünyasına ulaşamaz. Test dünyasının kendi içindeki bağlantılar eskisi gibi çalışır.

### Düzeltmeler
- Test dünyasına giren uzaktan kumandalar, kablosuz terminaller ve bağlama aletleri gerçek dünyadaki (ya da başka boyuttaki) bloğa olan bağlarını kaybeder; test dünyasının içinde kurulan bağlar kalır. Mıknatıs taşı pusulaları hedeflerini korur.
- Tüm sunucuyla depo, eşya ya da enerji paylaşan başka bloklar da artık test dünyasında varsayılan olarak yasak: Mekanism QIO, AE2 spatial IO port, Flux Networks, Tesseract, Functional Storage ender drawer, XNet anten çanağı, Powah ender hücreleri, ender kapıları ve oyuncu vericileri ile Refined Storage'ın renkli ağ vericileri ve alıcıları (ayrıca Mekanism taşınabilir QIO panosu ve RS yaratıcı kablosuz grid). Mevcut ayar dosyalarına bunlar bir kez eklenir; sonradan sildikleriniz silinmiş kalır.
- Entangled blokları, Just Dire Things blok değiştiricileri ve Advanced Peripherals envanter yöneticileri artık test dünyası sınırının öbür yanına bağlanamaz: bağlama reddedilir, değiştirici öbür yandaki eşini görmez, envanter yöneticisi oradaki oyuncuya ulaşamaz.
