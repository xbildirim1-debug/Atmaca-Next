Atmaca Next 28.39 · Ortak görev akışı ve kuyruk kurtarması

- 28.38 ana dalı 6465e3d üzerinden fix/task-flow-2839 dalında hazırlandı. app/build.gradle.kts sürümü 28.39 (287).
- AutomationRuntime.kt, AutomationStallPolicy.kt ve TaskFlowPolicy.kt hesap seçiminin kendi zamanını kullanır. Seçici takılırsa tek kapatma talebi gönderilir. Kimlik ve işlem limiti uyarıları korunur. Tıklama ve ara doğrulama ilerlemeye sayılır. Sonuç beklerken yükleme ekranında otomatik geri çıkış ve süreyi yeniden başlatma kaldırıldı.
- AtmacaAccessibilityService.kt, NonFollowerFollowingInspector.kt, XUiActions.kt ve XListTransfer.kt her kararda taze ekranı okur, aynı karar içinde gereksiz taramaları azaltır. Yeni üye onayı için yalnız geciken durumlarda dört saniyeye kadar beklenir. Doğrulanmış takip geçmişi listede ve kaynak takiplerinde de dikkate alınır.
- Tekil beğeni, yeniden gönderme, kaydetme ve takip kontrollerinde düğme yokken süreli yeniden okuma yapılıyor. Doğrudan takipte profil adresi ve başlığı eşleştiriliyor. Alıntı menüsünde tekrar tıklama önleniyor. Görselli ve alıntılı gönderide yeni gönderim bildirimi veya yazar ve yeni metin eşleşmesi gerekiyor.
- TaskOrchestrator.kt ve BatchQueueContinuityGuard.kt geçiş takılırsa aynı sırayı sürdürür. Atlanan, başarısız ve tamamlanan satırlar yeniden başlatılmaz. Bekleyen turlar korunur. LinkedPostEngagement.kt ile diğer görevlerde aynı çoklu hesap kontrolü kullanılır. Açık hesap engeli ve doğrulanan geri dönüş yalnız ilgili görevi etkiler. İşlem sonucu belirsizse kullanıcı kontrolü istenebilir.
- Liste takip ve takipten çıkma görevlerinde adaylar hedeften önce tükenirse eksik iş tamamlandı sayılmaz. PilotDuty.kt ve AutomationForegroundService.kt sonuç belirsizse, işlem limiti varsa veya kullanıcı görevi durdurduysa görevi otomatik başlatmaz. Profil sayaçları takip düğmesi olarak değerlendirilmez.
- UnfollowRecoveryPolicy.kt onay açılmazken 10 saniye sonra hâlâ takip edildiği doğrulanan satır için kurtarma yolunu korur. Satır kaybolur veya kararsız kalırsa 12 saniye sonra yeniden basmadan kullanıcı kontrolü bekler. Liste ve profil takibinde de aynı kişinin düğmesinin geri dönüşü en az 500 ms gözlenir. İnternet döndüğünde bekleyen işlem kendiliğinden tekrarlanmaz.
- TaskFlow28_39Test.kt içinde 15 görev türü için 10 hesaplı sıra benzetimi, geçici pencereler, son işlem süresi, geçmiş sonuçların korunması ve profil kimliği sınanır. Fiziksel cihazda gerçek X testi ve hız ölçümü yapılmadı.
- 28.39 kaynak ve testleri PR #82 ile main dalına alındı. Çalışma dalı fix/task-flow-2839, son kod 56a41c42644482cd9a9fc7f9e65ebbb7217b80c3. Ana dal kodu 2e62d21a1a8259b95024d8fef8c3a3ad54e9c347. Android derlemesinin kaynak commit'i 4bde41f50153d18a0b78cf3502d1f80c705e4ba2. Kaynak arşivindeki 586 dosyanın tamamı ana daldaki sürümle birebir karşılaştırıldı.
- Android doğrulaması https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/48937882979 üzerinden tamamlandı. 1216 test geçti. Başarısız, atlanan ya da hatalı test yok. 28.38'deki tüm 1195 test korundu. 21 yeni test eklendi. Lint hata sayısı 0, uyarı sayısı 86. Veritabanı geçiş testi geçti. Kullanıcı tarafından durdurulan işler korunuyor. Gerçek X cihazında gecikme veya 10 hesaplı çalışma henüz ölçülmedi.
- AtmacaNext-28.39.apk debug derlemesi (com.atmacanext.v258, 287) önceki 28.38 sürümüyle aynı sertifikayla imzalandı. İmzadan sonra içerik, hizalama ve sertifika doğrulandı. APK SHA-256 4da988bacdc7833f97c09ad7e4ddd9f88cba91ff543b54885e7d89204963f3f6. AtmacaNext-28.39-TAM-PAKET.zip imzalı APK, kaynak, testler, manifest, doğrulama raporu ve notları içeriyor. GitHub Releases'e yükleme yetkisi bulunmadığı için ayrı yayın oluşturulmadı. İmza anahtarı arşivde veya depoda yok. Kalıcı anahtar yedeği doğrulanmadı.

Atmaca Next 28.38 · Alıntılı gönderi, beklemeler ve hesap sırası

- 12 Aralık 07.50–07.57 kayıtlarında tek gönderide alıntılanan ikinci yazar sonucu belirsiz bırakıyordu. LinkedFeedCard.kt artık içe girintili alıntıyı ayrı satırdan ayırır. Ana metin seçilir. Tam hesap adı ve ana gönderi zamanı eşleşmeden alıntı düzenine dayanarak işlem yapılmaz.
- LinkedPostSearch.kt ve LinkedPostEngagement.kt aynı pencere, tam sorgu ve aynı metinle sınırlı tek kart açma tekrarı yapar. Sonuç ekranında kalınırsa 6 saniye sonra bırakır. Ana gönderi doğrulanamazken ikon taraması 2,3 saniyelik süreyi sıfırlamaz. Bekleyen eylem, hesap uyuşmazlığı ve genel uyarılarda otomatik geçiş yapılmaz.
- AutomationRuntime.kt, AutomationStallPolicy.kt ve AtmacaAccessibilityService.kt arama adımlarını ve kabul edilen dokunuşları ilerlemeye dahil eder. Düzenleyici doğrulanırsa arama aynı turda gönderilir. Onaylı ikonlar birlikte okunur. Yeni tıklamanın sonucu sonraki görüntüden beklenir. Hesap devrinde aynı ağaç ikinci kez okunmaz.
- app/build.gradle.kts sürümü 28.38 (286). LinkedPostBatch28_38Test.kt alıntı, bekleme sayacı, yanlış hedef, gecikmiş ekran, çift dokunma ve 10 hesaplık benzetimi kapsar. Çalışma dalı fix/linked-card-2838. 28.37 ana dalı 983fea8 üzerinden hazırlanmıştır. Gerçek cihazda 10 hesap ve hız ölçümü yapılmadı.
- İlk CI çalışmasında Robolectric için Android 13 indirilirken repo1.maven.org HTTP 429 döndürdü. Testlerde Gradle ile aynı Maven Central adresi seçildi.
- [Android doğrulaması](https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/48934968765) başarıyla tamamlandı. 1195 test geçti, başarısız veya atlanan test yok. Lint 0 hata ve 86 uyarı bildirdi. Yeni 9 testten birinde 10 hesaplık sıranın altıncısında hedef doğrulanamadı. Yalnız altıncı satır atlandı, 7–10 işlendi ve sonuç PARTIAL oldu. Canlı X testi ve cihazda süre ölçümü bekliyor.
- Çalışma dalının 6eb4b4e18d139295736a0d45658a809aa1e4cfdf sürümü #81 ile main dalına 00147b904513462c43ffbf2c3fe513ef7b36124e olarak birleştirildi. Test edilen 7588b7198ee4f72931fead191f3c7a10bf9915b0 ağacının 584 dosyası ana daldaki bu sürümle aynı. Teslim edilen APK, CI debug derlemesinin 28.37 ile aynı sertifikayla yerel olarak yeniden imzalanmış halidir. v2 ve v3, imza dışındaki APK girdileri, ZIP ve özetler doğrulandı. APK SHA-256 değeri `db532b3981e8665a4f0e9df80020d9396ba82703de4222b85634370fccc834fe`. APK ve tam paket doğrudan teslim için hazırlandı. GitHub Releases yayını yapılmadı.

Atmaca Next 28.37 · Etkileşimde geçici hesap penceresi ve gönderi başlığı

- 00:53 testinde iki hesap tamamlandı. Hesap seçiminden sonra kendiliğinden kaybolan tanımsız X penceresi iki sonraki hesabı duraklattı. Yalnız bağlantıyla etkileşimin hesap seçimi sonrasında kısa süre taze ekran beklenir. Hesap kimliği doğrulanmadan görev başlatılmaz.
- 00:55 kayıtlarında gönderi doğrulandıktan sonra yazar başlığı için aynı sayfada tekrar tekrar yukarı kaydırıldı. Başlık iki kaydırmada gelmezse hedef bağlantı bir kez yeniden açılır ve kimlik yeniden doğrulanır. Eksik sonuç başarısız sayılır.
- Tüm görevlerde X açıkça hesabın kilitli, askıda veya salt okunur olduğunu bildirirse sadece çalışmakta olan görev kaydı atlanır. Takip listesinde işlem sonrası Takip ediliyor durumunun Takip et'e geri dönmesi de aynı yolu kullanır. Önceden doğrulanan ilerleme ve diğer görevler korunur.
- Hesap taramasının sonraki denemesi 9/9 tamamlandığı için bu akış değiştirilmedi. Cihaz doğrulaması bekliyor.

- CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/48885167570: 1186 test geçti. Lint 0 hata, 86 uyarı. Derlenen kaynak 64b7acf76f5650f67bd014a3a5d199131dc9d068 ile ana dal 230899c58fad8b52f76074d3294783d10ecb5795 aynı 583 dosyayı içerir. APK SHA-256 `cb309d70ab6cd0b2709ec6ce672277969bf04b121e31c62e590593dec0b3c959`. 28.36 ile aynı imza doğrulandı.

Atmaca Next 28.36 · Gönderi bağlantısıyla etkileşim beklemeleri

- Ekran görüntüsünde görev TWEET_DETAIL / OPEN_TARGET_LINK aşamasında genel ekran bekleme mesajını gösteriyordu. Bağlantı akışının salt okuma adımı artık yeni ekran kanıtını sabit bekleme penceresiyle engellemiyor.
- Arama adımları bir sonraki farklı kontrol hazır olduğunda ilerliyor. Aynı düğmenin yeniden deneme aralığı korunuyor. Gönderi açma, takip, kaydetme, beğeni ve yeniden gönderme sonrası yeniden okuma aralıkları kısaltıldı. Yazar, gönderi ve sonuç doğrulamaları sürüyor.
- Cihazda etkileşim süresi ölçülmedi.

- CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/48877993370: 1186 test geçti. Lint 0 hata, 86 uyarı. Derlenen kaynak e756c1b43dc5e5f79674a22c94b12b86f6a40815 ile ana dal ca17281bc5a6bc31345589f586cd8d1f74f25b8b aynı 583 dosyayı içerir. APK SHA-256 `a4da552b385e7e6fb3ba70065866322fb08526b1ee07e39cbd2d1ce1ae5f709a`. 28.35 ile aynı yayın sertifikası doğrulandı.

Atmaca Next 28.35 · Keşfet profil kartı ve daha hızlı takip

- Belirli profilden takip hesabı doğrulanırken Keşfet ayrı ekran olarak tanınır. Hesap menüsü mevcut Keşfet araç çubuğu algılayıcısıyla bulunur ve profil simgesine doğrudan dokunulur.
- Bu görevde başarısız menü dokunuşunun yeniden değerlendirilmesi 3 saniyeden 1,8 saniyeye, aramadan çıkış sonrası bekleme 450 ms'den 300 ms'ye, stabil Takip ediliyor doğrulaması 2 saniyeden 1,4 saniyeye indi. Seçili X hesabı ve takip sonucu doğrulanır.
- Paylaşılan günlük önceki denemeyi gösteriyor. Son manuel dokunuş bilgisi kullanıcı bildirimine dayalı. Yeni APK fiziksel telefonda denenmedi.

- CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/48756638279: 1185 test geçti. Lint 0 hata, 86 uyarı. Derlenen kaynak bb11dce832210b2024b9602907dd304f64ee7966 ile ana dal 3d4c4706a36de7c6f8101ee3312d68c72a1392fb aynı 583 dosyayı içerir. APK SHA-256 `2ba46dc89541ace06fc8a44fee68f477eff24c168dfb5ec4def8f39ac76239a1`. 28.34 ile aynı yayın sertifikası doğrulandı.

Atmaca Next 28.34 · Profil takibinden sonraki hesaba geçiş

- 11 Aralık günlüğünde ilk hesap 5/5 tamamlandı ve kuyruk ikinci hesaba geçti. Takipçiler ve profilden geri çıkınca video arama önerileri, klavye ve İptal et kontrolünü gösteriyor.
- Hesap doğrulaması, açık X arama editörünün yanındaki İptal et kontrolünü kullanır ve sonraki karede hesap menüsüne ilerler. Profil takip sırası X ön plandaysa Ana Sayfa intenti tekrar gönderilmez.
- Fiziksel cihaz testi bekliyor. Takip sonucu doğrulama kuralı değiştirilmedi.

- CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/48753596693: 1184 test geçti. Lint 0 hata, 86 uyarı. Derlenen kaynak 1cd6b9493a2dcec6dd1875e1331fc494e541a33f ile ana dal 45997eff2c8f16dc781efa99cb653bba4b04d9bd aynı 583 dosyayı içerir. APK SHA-256 `88a5a1538e236ed67b76a7b569a3cdbc78c7fe8b42f38e287f368dbdf6539da9`. 28.33 ile aynı yayın sertifikası doğrulandı.

Atmaca Next 28.33 · Belirli profilden takip araması

- 11 Aralık videosunda sorgu @beril323222, ilk öneri @Beril324222 idi. Günlük üç profil bağlantısı denemesi ve ardından uzun öneri beklemesi gösterdi.
- Belirli profilden takip, mevcut X içi arama akışını doğrudan kullanır. Sorgu yazıldıktan sonra 3 saniye içinde önerilerde tam eşleşme gelmezse Kişiler sonuçlarına geçilir. Seçili Kişiler sekmesi, arama kutusu düzenlenebilir görünmese de sonuç konumunu doğrular. Benzer kullanıcı adları seçilmez.
- Arama 16 saniyede doğrulanamazsa görev açıklamayla duraklar. Canlı X cihaz testi bekliyor.

- CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/48734923016: 1183 test geçti. Lint 0 hata, 86 uyarı. Derlenen kaynak f41544fc589347eed2b38f7d80e223b4609eb78b ile ana dal 6a6d1f5cda6f8826df1ccb7f53ad3d08207cd796 aynı 583 dosyayı içerir. APK SHA-256 `ea16da7ccc828acddb453b7a7f79c23b00d1146b2fc4a54ea03e6dc0b084efcb`. 28.32 ile aynı yayın sertifikası doğrulandı.

Atmaca Next 28.32 · Belirli profilden takip

- Görevler > Takip > Belirli profilden takip seçeneği, hedef X kullanıcı adını ve hesabın görev limitini kaydeder.
- Motor kaynak profili ve normal Takipçiler sekmesini doğrular. Mevcut takip satırı doğrulaması, kaydırma ve günlük hesap bütçesi kullanılır. Kaynak liste bitince başka profile geçilmez. Kullanıcı adı değiştirilince önceki görevin ilerlemesi sıfırlanır.
- Veritabanı şeması değişmedi. Fiziksel X cihaz testi bekliyor.

- CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/48716849045: 1181 test geçti. Lint 0 hata, 86 uyarı. Derlenen kaynak a365a569ff103e79b6be9efd60b7db2179f0fa7b ile ana dal 2a64788ab7678b125648916dc0ab0bd8ab90860c aynı 583 dosyayı içerir. APK SHA-256 `762def5cfd41d1f49ce982d13fd393928b561c400fce650d5e75483404219f7e`. 28.31 ile aynı yayın sertifikası doğrulandı.

Atmaca Next 28.31 · Renkli kayan istatistik şeridi

- Ana ekranın kayan istatistik şeridi koyu petrol yeşili dolgu, açık metin ve mint ayraçlarla çevresindeki kartlardan ayrılıyor.

- CI 48608622909: 1181 test geçti. Lint 0 hata, 86 uyarı. Fiziksel cihazda görünüm denenmedi. Derlenen kaynak 0ef939ac7ed939bd8370c4d52565158232838cb5 ile ana dal 9642be16f509597e5acaa6178c58aa8915a4cce0 aynı 582 dosyayı içerir. APK SHA-256 `678df19734edc0a17b6a02fb2aa61f37b1a79be1722326c3f68912d8110f293d`. 28.30 ile aynı yayın sertifikası doğrulandı.

Atmaca Next 28.30 · Ana ekran kayan istatistik şeridi ve PDF özeti

- Aktif X Hesabı kartının altına tek satırda kayan özet eklendi. Toplam takipçi, takip edilen, seçili dönemde net kazanım, yapılan takip, çıkış, tweet, yorum ve net kazanım oranı gösterilir.
- Yuvarlak analiz ve dönem filtreleri korunur. Grafiğin altındaki özet şeride taşındı.
- Hesap PDF’inin ilk sayfası 12 özet kutusu, üç dönemlik takip ve net kazanım grafiği, ardından avatarlarla hesap karşılaştırması sunar.
- CI 48586229935: 1181 test geçti, lint başarılı. Derlenen kaynak ee24f4690f47e3a5ddf59e0839db8e40cf371b53 ve ana dal uygulama commit’i 233b5ce29db3ed0e5301ce23c99c0ad298bc89cd aynı 582 dosyayı içeriyor. Teslim APK SHA-256 `834fb7fc72ae3ca620290f48f763604a948302ba6f55364ceb89149c4c81df07`. 28.29 ile aynı imza doğrulandı. Fiziksel cihazda şerit ve PDF görünümü denenmedi.

Atmaca Next 28.29 · Hesap taraması ve takip istatistikleri

- Hesap taraması kayıtlı profil fotoğrafını korur ve o hesap için profil ziyaretini atlar. Fotoğrafı olmayan hesaplar için profil doğrulanarak görsel alınır.
- Ana ekran, hesap istatistikleri ve PDF, genel takip işlemlerini net takipçi değişimiyle karşılaştırır. Hesap ve PDF, dönemsel takip edilen değişimini de gösterir. Listeye özel geri dönüş metriği kaldırıldı.
- CI 48564905467: 1181 test geçti, lint başarılı. Derlenen kaynak 649bc7713de3894ace00435d5c104cba113d9933 ve ana dal uygulama commit’i f03d4bec23917a9c565c3d7edbf3302e695e7579 aynı 582 dosyayı içeriyor. Teslim APK SHA-256 `4c6dacf5e1f599986287ed114cfaef455784e09f250d1c165b861c5be9b9bf78`. 28.28 ile aynı imza doğrulandı. Fiziksel cihaz testi yapılmadı.

Atmaca Next 28.28 · Havuz başlangıç noktasını sıfırlama

- Seçilen hesapların doğrulanmış güncel takipçi listesi başlangıç noktası olarak kaydedilebilir. Eski ara konum temizlenir, havuz adayları korunur.
- Başlangıç noktasına ek olarak X takipçi sayısı kaydedilir. Sonuçta önceki ve güncel sayılar gösterilir. Kısaltılmış değerlerin yuvarlama aralığı ve beş kişilik fark hesaba katılır.
- CI 48555085131: 1181 test geçti, lint başarılı. Derlenen kaynak fed88b11c1a36a0b1efd2c473832f30c2b69e9a3 ve ana dal uygulama commit’i 5e92ceb82bfc3c68cdc81c86e62720a8d00a727b aynı 582 dosyayı içeriyor. Teslim APK SHA-256 `f88ba2104f1937dbfe3bd669a747d7d64bc8c7afd1dfd017bad731224369ed64`. 28.27 ile aynı imza doğrulandı. Fiziksel cihaz testi yapılmadı.

Atmaca Next 28.27 · Havuzda tarama konumunu saklama

- Her hesap için son okunan sayfanın son kullanıcıları, kontrol noktasından ayrı kaydedilir. X listeyi baştan açarsa uygulama kayıtlı satırları yeniden arar. Bu aramada eski konum erken bir sayfayla ezilmez. Normal tarama tamamlandığında ara kayıt temizlenir.
- CI 48519061482: 1180 test geçti, lint başarılı. Derlenen kaynak fa67b92f09266e67ae4d83c1c45d7552fbfd1cfc ve ana dal uygulama commit’i 881c7beeabae75cf04269f1b7f011fb36310ae48 aynı 582 dosyayı içeriyor. Teslim APK SHA-256 `0e1964da89ef1551207501f0e6efd8908f8f2cdae8e61df0f9ac665ce96c8ecf`. 28.26 ile aynı imza doğrulandı. Fiziksel cihaz testi yapılmadı.

Atmaca Next 28.26 · Havuzdan aday silme

- Bekleyen adayların üç nokta menüsüne Sil eklendi. İşlem seçilen havuz satırını kalıcı olarak kaldırır ve bekleyen sayısı güncellenir. X üyeliği ve doğrulanmış aktarım kayıtları korunur. Aynı kullanıcı sonradan yeniden içe aktarılabilir.
- CI 48515420870: 1180 test geçti, lint başarılı. Derlenen kaynak 1e883cdc170e332cd39d7d0f48e5990ec9bfe95b ve ana dal uygulama commit’i 067693c3e145206980235e187120605aac8fccde aynı 582 dosyayı içeriyor. Teslim APK SHA-256 `0b14827dca6de99866b34791d4facf12c50410006911dc00749bace5651f24d1`. 28.25 ile aynı imza doğrulandı. Fiziksel cihaz testi yapılmadı.

Atmaca Next 28.25 · Havuz taramasında sayfa sayfa kayıt

- Normal tarama, önceki tarama noktasından önce okunan kesintisiz adayları sayfa sayfa Havuz’a kaydeder. Zaman aşımı, kaydırma hatası ve iptal daha önce kaydedilen adayları silmez. Önceki kontrol noktası tam doğrulamaya kadar korunur.
- Uzun listeler için süre artırıldı. Sabit ekranda sınırlı kaydırma denemesi yapılır. Ekran tarama sırasında okunan ve eklenen aday sayılarını gösterir.
- X listesinde sağ tik ile üyeliği doğrulanan mevcut aday, bekleyen havuzdan çıkarılır ve aktarım sıradaki adaya geçer. Mevcut üyeliğe dokunulmaz.
- CI 48491470701: 1180 test geçti, lint başarılı. Derlenen kaynak 2764754a2626a8b0353e8ef83f60044c849ffa5a ve ana dal uygulama commit’i cf6da42049b0de24f5c5129c8e2d17cb4a70cdf7 aynı 582 dosyayı içeriyor. Teslim APK SHA-256 `c01ac194b1bf636f83c1426bec4e26a0dceb39dcbbadd9dc466e6660f6580109`. 28.24 ile aynı imza doğrulandı. Fiziksel X cihaz testi yapılmadı.

Atmaca Next 28.24 · Havuz takipçi taraması

- Takipçi kullanıcı adı okumak için takip düğmesi aranmaz. Yanlış ilişki sekmesinden normal Takipçiler sekmesine geçiş sınırlı olarak yeniden denenir.
- Havuz, hesap bazında sıfır ekleme, başlangıç kaydı ve eklenen aday sayısını gösterir. İlk ekrandaki takipçileri doğrudan ekleme seçeneği mevcut kontrol noktasını korur ve geçmiş takipçileri geri dönüş saymaz.
- CI 48385268942: 1179 test geçti, lint başarılı. Derlenen kaynak 1c2b955169f66f5baf930cbd5b13714ad8744f39 ve ana dal uygulama commit’i 3c7242f84a17b5759f8547dbd7b50fa78495652d aynı 582 dosyayı içeriyor. Teslim APK SHA-256 `8b823ed7b847bc0624b983190aaa2afcbbbd92661c1fca915f4a8d5043337f56`. 28.23 ile aynı imza doğrulandı. Fiziksel X cihaz testi yapılmadı.

Atmaca Next 28.23 · Onaylı listede takılma düzeltmesi

- 21:28:04 kaydında okunabilen 6 satırın yanında eşleşmeyen bir düğme tüm sayfayı durduruyordu. Okunabilir kullanıcı satırları varken belirsiz düğmeler atlanır ve liste kaydırılır; iki sabit kaydırmadan sonra yeni kaynak aranır.
- Kendi Takipçiler ekranında satır sırası esas alınır. Geçişte görülen UNKNOWN ekranlarında sekmeye dokunma veya yatay kaydırma yapılmadan liste beklenir.
- Düz Takip et filtresi ve doğrulanan işlem sayacı korunur.
- CI 48374930843: 1178 test geçti, lint başarılı. Derlenen kaynak c812cf6a96de0ecfda25936df06379b3604d2b48 ve ana dal uygulama commit’i ec39f38284bcbd9d9444342eda140a3bc533a1c8 aynı 582 dosyayı içeriyor. Teslim APK SHA-256 `955dc4c2b01c115a8b002f70a37c39c598de10229243784c11db5271b8d268da`. 28.22 ile aynı imza doğrulandı. Fiziksel X cihaz testi yapılmadı.

Atmaca Next 28.22 · Onaylı takipte düz Takip et filtresi

- Onaylı kullanıcı takibinde yalnız Takip et / Follow işlenir. Geri takip et seçenekleri atlanır.
- Önceki doğrulanmış takip kayıtları yeni hedef olarak seçilmez. Başka bir satırdaki eski durum, hesabın görevini durdurmaz. Yeni dokunulan hedefin aynı işlem içinde geri dönmesi doğrulanırsa koruma sürer.
- Takip ediliyor durumunun gözlem süresi bu görevde 2 saniyeden 900 ms’ye düşürüldü.
- CI 48298764001: 1177 test geçti, lint başarılı. Derlenen kaynak fb6bccf223851288e08b205cfd7b57e17d4b6273 ve ana dal uygulama commit’i 180c3f5fe45b1442e9139ae9aab1f069b2573118 aynı 582 dosyayı içeriyor. Teslim APK SHA-256 `ddbb1458ad6f72501d1fef10a1f7769c870c465b28192d451501d89a6c359348`. 28.21 ile aynı imza doğrulandı. Fiziksel X cihaz testi yapılmadı.

Atmaca Next 28.21 · Normal Takipçiler sekmesi

- Cihaz videosunda 25. saniyeden önce X, Onaylanmış takipçiler sekmesinde kaldı. Hesaplar arası takip artık normal Takipçiler sekmesini açar. Görünmüyorsa üst sekme şeridini sola kaydırarak görünür hâle getirir ve seçimi doğrular.
- Yanlış sekmede takip düğmesine dokunulmaz. CI 48153176266 (e492088cb288ca495fbb07fc1609768a53008588): 1177 test geçti, lint 0 hata. 582 kaynak dosyası ana dal 9c7a207ed3bbb156702afe3a377f522d62e2bd5f ile eşleşti. APK SHA-256 `081362d102753f083ae7edda88f7a3b714a3f277428a1507219b32ee45e932a9`. 28.20 imzasıyla eşleşti. Canlı X akışı fiziksel cihazda denenmedi.

Atmaca Next 28.20 · Hesaplar arası takip başlatma düzeltmesi

- 28.19 görev türü kuyruk planlayıcısının desteklenen türler listesine eklenmediği için Başlat düğmesi boş kuyruk alıyordu. Tür listeye eklendi ve iki hesapla kuyruk giriş testi yazıldı.
- Profil bağlantısı açılmaz ve X araması devreye girerse, doğrulanan sonuç Takipçiler adımına döner.
- CI 48150415443 (84ce21cb866053670e3f6c0d644340a958333bde): 1176 test geçti, lint 0 hata. 581 kaynak dosyası ana dal 1ebb77ef4eb1e177791cd0e8b08ce2f40237c800 ile eşleşti. APK SHA-256 `283766ef1c61bd3187dc79302cecd7a8dffa93cfe5f9629cc4d93a9e37fccec7`. 28.19 imzasıyla eşleşti. Canlı X akışı fiziksel cihazda denenmedi.

Atmaca Next 28.19 · Hesaplar arası takip

- Görevler > Takip > Hesaplar arası takip. En az iki aktif hesap seçilir. Her hesap sırayla diğer seçili hesapların doğrulanan Takipçiler ekranında takip yapar. Bir kaynak biterse limit dolana kadar diğer kaynağa geçilir.
- Takip sonucu ve günlük kullanım hesap bazında tutulur. Kaynakların tümü biterse doğrulanmış ilerleme korunur. Ortak Havuz akışında değişiklik yok.
- CI 48148116531 (a11f359e1b30cb10cde470058afe055a7aa14092): 1175 test geçti, lint 0 hata. 581 kaynak dosyası ana dal 9c52cce36987f16fb26e108f1e3f17c5d35c8eea ile eşleşti. APK SHA-256 `0ac5d9a4563526e27de9fc828592baa26a123c6e6f6a30be9a059a2cde3c18ae`. 28.18 imzasıyla eşleşti. Canlı hesaplar arası takip fiziksel telefonda denenmedi.

Atmaca Next 28.18 · Renk paleti

- Ayarlar > Sistem > Görünüm altında varsayılan görünüm ve yedi vurgu rengi bulunur. Renk ayarı açık, koyu ve gri temadan ayrı saklanır ve anında uygulanır.
- CI 48144110517 (71deb1cefe916b98780eb0a7eaf9717991f0f637): 1175 test geçti, lint 0 hata. 581 kaynak dosyası ana dal 99010e01cd1c0deb16a730b0412da377be83ff41 ile eşleşti. APK SHA-256 `ce46e785c2c28b55c85f00fce704c85e08b38395fc1a4ef38ad35cb368cdbde1`. 28.17 imzasıyla eşleşti. Renk seçici fiziksel telefonda denenmedi.

Atmaca Next 28.17 · Hesap taramasında profil fotoğrafı kırpması

- X erişilebilirlik ağacından alınan fotoğraf sınırları ekran koordinatlarıdır. Profil yakalaması, bu sınırları ekran çubuğu farkıyla yeniden ölçeklemeden kullanır.
- Fotoğraf düğümü bulunamazsa profil başlığında görsel arama devam eder. Kaydedilen fotoğrafın kenarları beyaz alan aramasıyla ikinci kez kırpılmaz.
- CI 48139713596 (b62a280e23aa5f222f2bd7aa324be1b7727145a4): 1175 test geçti, lint 0 hata. 581 kaynak dosyası ana dal 46481e5691c920f2aad3376dbb922ab649520ea9 ile eşleşti. APK SHA-256 `cef827beddfc071e114e27dbcc4fde65692e50121336045c74a629e181ee4cfb`. 28.16 imzasıyla eşleşti. Canlı X fotoğraf taraması fiziksel cihazda denenmedi.

Atmaca Next 28.16 · Üye sayacı ve TXT indirme

- Liste seçicisinde dokunmadan önce üye sayısı okunur. Aynı satırda tik ve tam bir kişilik artış görülürse aday kaydedilir. 1,5 saniye içinde doğrulama olmazsa Atmaca’ya dönüş yapılır; aday havuzda kalır. Üyeler ekranına gidilmez.
- Havuzun bekleyen ve doğrulanan TXT dosyaları Android 10 ve üzeri cihazlarda İndirilenler’e yazılır. Doğrudan yazım başarısızsa kaydetme konumu seçilebilir. Doğrulanmış kayıt yoksa düğme bunu bildirir.
- CI 48077208878 (267381fb489b25b62449f2f50b9c8521003293ac): 1174 test geçti, lint 0 hata. Kaynak arşivindeki 580 dosya ana dal 53027f35ce3c0bfb769a5b25dd7c97c0312254d0 ile eşleşti. APK SHA-256 `7e64bc35c61bd5dbd6d035e323c168ecee56d8dff2eb668763604275dbba6047`. 28.15 ile aynı imza doğrulandı. Sayaç ve TXT kaydı fiziksel cihazda denenmedi.

Atmaca Next 28.15 · Liste üyeliğini doğrula ve doğrulananları indir

- Liste seçicisindeki tikten sonra hedef liste, yetkili hesabın Listelerin bölümünden yeniden açılır. Üyeler ekranında tam kullanıcı adı okununca aday doğrulananlara kaydedilir ve havuzdan çıkarılır. Üyelik doğrulanmazsa aktarım durur; aday havuzda kalır.
- Havuz dosya menüsünde Doğrulananları indir, yalnızca Üyeler ekranında doğrulanan kullanıcıları TXT olarak verir. Eski tik kayıtları rapora girmez. Orijinal aday dosyası tekrar içe aktarılırsa eski kayıtlar yeniden doğrulanabilir.
- CI 48073214354 (288b8f5164e4d25a069d25445736a66737d70dc3): 1173 test geçti, lint 0 hata. Kaynak arşivindeki 580 dosya ana dal 538776ab738ae87dffa1fccf9c1c01b51520255d ile eşleşti. APK SHA-256 `6817fff75ce2662628bb492903fe9d39a0bb59446c44ba76910d9d754e2e357e`. 28.14 ile aynı imza doğrulandı. Üyeler ekranı ve TXT kaydı fiziksel cihazda denenmedi.

Atmaca Next 28.14 · Profil fotoğraflı hesap raporu

- PDF özetinde her hesabın kayıtlı X profil fotoğrafı, görünen adı ve kullanıcı adı yer alır. Hesap ayrıntılarında büyük fotoğraf, hesap durumu ve güncellenen başlık düzeni bulunur.
- Fotoğraf kaydı yoksa hesap baş harfi kullanılır. Rapor hesabın taramada alınmış görselini kullanır. Haftalık net değişim özet tablosunda artı ve eksi olarak renkli gösterilir.
- CI 48065843815 (111fef86fedc6bbdbe5e0aefa8663782a19887d5): 1172 test geçti, lint 0 hata. Kaynak arşivindeki 580 dosya ana dal 14739ac16219d81ddfe375452233b6db7c598cdf ile eşleşti. APK SHA-256 `68d1ca269b3d8538a49f29e21e0548b4ce1926c724cf4efc6562514a36243f58`. 28.13 ile aynı imza doğrulandı. PDF görünümü fiziksel cihazda denenmedi.

Atmaca Next 28.13 · Dosyadan aday ekleme ve hesap PDF raporu

- Havuz, TXT kullanıcı adları ve X profil bağlantıları ile CSV ve TSV dosyalarındaki kullanıcı adı sütunlarını okur. Adaylar dosya sırasıyla bekleyenler listesine eklenir. Tekrarlar ve önceden doğrulanan aktarımlar mevcut kurallarla elenir.
- Hesaplar > PDF indir: Kaydetme konumu seçildiğinde mevcut uygulama kayıtları yeniden okunur. Özet sayfa ve her hesap için ayrı PDF sayfası oluşturulur. X sayaçları son tarama kayıtlarından alınır.
- CI 48063630767 (d4899e3b782ca77a8800a2f1366d3f7ff1857de0): 1172 test geçti, lint 0 hata. Kaynak arşivindeki 580 dosya ana dal a99bd56ce7720671ed893112b6e067de69bd505b ile eşleşti. APK SHA-256 `5e47ce11da3ee14c4c5928fdf873dfd91ee1cb73a3ed8da8f7e7b08dec427c53`. 28.12 ile aynı imza doğrulandı. PDF kaydetme ve X aktarımı fiziksel cihazda denenmedi.

Atmaca Next 28.12 · Üye listesi kaydırması ve liste adı

- Liste adındaki boşluklar yazarken korunur. Alan başındaki ve sonundaki boşluklar kayıtta temizlenir.
- Üyeler ekranında başlığın altında kontrollü dikey hareket uygulanır. Aynı ekran görülürse farklı konumda ikinci dikey hareket denenir; hareket gönderilemezse satır kapsayıcısının kaydırma eylemi kullanılır. Düğmesi eşleştirilemeyen görünür satırlar varsa kontrollü tarama sürer; yükleme sırasında beklenir.
- CI 48048799982 (b63024917dbde58acf3290d71babcf60366e06c5): 1171 test geçti, lint 0 hata. APK kaynak arşivindeki 579 dosya ana dal e53d5aeb7dca958e69398b361e3296d8197f6789 ile eşleşti. APK SHA-256 `7c1c68db45657a69e59e5febc8bbfb0632bb31688521f3fd3c6f0919c452bc5f`. 28.11 ile aynı APK imzası doğrulandı. Fiziksel Android/X testi yapılmadı.

Atmaca Next 28.11 · Yetkili hesap ve liste adı

- 13:54 videosundaki X yolu: hesap menüsü → Listeler → Listelerin → X Premium → Üyeler. Yeni görev liste adı saklar, aynı adlı görünür birden çok satır varsa işlem yapmaz. 28.10 bağlantılı görevler düzenlenip liste adı girilerek dönüştürülebilir; eski profil takipleri korunur.
- Havuz aktarımında yetkili hesap doğrudan aktarım penceresinden seçilir. X hesabı değiştirdikten sonra erişilebilirlik ağacında yeni etkin kullanıcı adı doğrulanır.
- CI 48045290368 (a1e9d4016dc2c90e5cd466422f5e112b1ec7d73c): 1170 test geçti, lint 0 hata. APK kaynak arşivindeki 579 dosya ana dal c96926f52288cd44333c2838306df70621aa12ea ile eşleşti. APK SHA-256 `9a4fa0f1b8499fa830ba57c6e9823993f036e52af437d7caf1d43df3b916154e`. 28.10 ile aynı APK imzası doğrulandı. Fiziksel Android/X testi yapılmadı.

Atmaca Next 28.10 · Sade Ortak Havuz ve liste takibi

- Teslim doğrulaması: PR #53 ana dalda 2ca2ca7955b2c9be2de11d2bfdb31ab15d3c314d olarak birleştirildi. CI 48040722127 (d04e5dfe06806581133a85e81bbd43788fd75bb7): 1168 test geçti, lint hata sayısı 0. Kaynak arşivindeki 578 dosya ana dal ile birebir eşleşti. APK SHA-256 `275d0bc8d26e57d0348d0b534c886acb559e877c1b98386bcb27036088f95a95`; 28.09 sertifikası eşleşti. Fiziksel Android/X denemesi yapılmadı.


- Görevler > Takip > Listeden takip et: X liste bağlantısı, seçili hesap ve limit ile Üyeler ekranından doğrulanmış takipleri kaydeder. Fiziksel X testi bekliyor.
- Onaylı takipte görünür kullanıcı adları düğmesiz de sayfa ilerlemesini kanıtlar. Satır tabanlı kaydırma gönderilemezse dikey hareket kullanılır. Ekran doğrulaması kaybolduğunda denemeler sınırlıdır. Fiziksel X testi bekliyor.

X üyelik tiki doğrulanan kullanıcı artık ortak havuzdan atomik şekilde çıkarılır. Önceki sürümlerde kaydedilmiş liste üyelikleri ilk okumada taşınır. Doğrulanan kullanıcılar tarama ve içe aktarmada tekrar kuyruğa girmez. Havuz ekranı bekleyen aday sayısı, doğrulanan üyelik, liste sahibi, aktarım, tarama ve aday aramasına odaklanır. Cihaz testi bekliyor.

Atmaca Next 28.09 · Bekleyen arama ve mevcut liste tiki

12:45 videosunda hedef X Premium satırı zaten tikliydi. Atmaca, tik alanını tam ekran piksel koordinatlarıyla okur, doğrulanmış üyelikte yeniden tıklamadan aramaya döner. Arama önerilerine yedi saniye tanınır; profil geçişi gecikirse aynı arama sonucuna en fazla bir kez daha dokunulur. Canlı cihaz doğrulaması bekliyor.

Android CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/48033441481. APK kaynak commit’i 4279667507633b56699e1aa409cb2d1d954c127a. 1166 test geçti, lint 0 hata. APK SHA-256: 046671764792435fa6910d324c2ad87b756e9f75d7514f26fc7a25ccb361f79e. 28.08 ile aynı imza doğrulandı. APK ve tam paket sohbetten teslim edilir. Kaynak ve testler PR #52’de.

Atmaca Next 28.08 · X listesi seçicisinde üyelik tiki

12:32 cihaz kaydında arama ve aday profili geçti; liste seçicisindeki üyelik durumu okunamadı. Aynı satırdaki erişilebilirlik kanıtı önceliklidir. X tik durumunu sunmazsa yalnız doğrulanmış satırın sağındaki tik alanı, güncel X penceresinde okunur. Boş alanla işaretli daire ayırt edilir; dokunma sonrası tik yeniden doğrulanmadan aday ilerlemez. Fiziksel Android/X testi bekliyor.

Android CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/48031039394. APK kaynak commit’i 90bb60a8280cb68f504e9f7850f4e9c002b27c1a. 1165 test geçti, lint 0 hata. APK SHA-256: 764d31b53799d2a58da8fe5dea76351ac536fa9e43c739a6ba64acb9bd73e323. 28.07 ile aynı imza doğrulandı. APK ve tam paket sohbetten teslim edilir. Kaynak ve testler PR #51’de.

Atmaca Next 28.07 · Liste aktarımında doğrudan aday arama

12:07 cihaz günlüğünde hesap doğrulandıktan sonra liste bağlantısı açıldı ve arama başlamadan Atmaca’ya dönüldü. Başlangıçtaki liste sayfası ve üye sayısı kontrolü kaldırıldı. Hesap menüsü kapatılınca aday araması başlar. Tek eşleşen hedef satırı ve üyelik tiki seçicide doğrulanır. Birden çok aynı adlı satır görünürse X açık bırakılır. Canlı cihaz testi bekliyor.

Android CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/48026615103. APK kaynak commit’i cbeb4741cbfc34cf2f3497d6d0d5a0ed5df75cdb. 1164 test geçti, lint 0 hata. APK SHA-256: f13d38d7f680ff2b73e3e2ce44c5ebd041f5a41d33d0c0ff12f10d7934a90b4e. 28.06 ile aynı imza doğrulandı. APK ve tam paket sohbetten teslim edilir. Kaynak ve testler PR #50’de.

Atmaca Next 28.06 · Aynı adlı X listeleri

Cihaz videosunda iki X Premium satırı görülüyor. Aktarım hedef bağlantıdan listeyi açar, düzenleme yetkisini ve üye sayısını okur. Aynı adlı satırlarda ancak üye sayısı tek bir satırla eşleşiyorsa işlem yapar. Belirsiz listede veya doğrulanamayan tikte X ekranı açık kalır. Cihazda yeniden doğrulama bekliyor.

Android CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/48024528532. APK kaynak commit’i 316ba302cc5d32c85f5001c22c86f4e60e2307dd. 1164 test geçti, lint 0 hata. APK SHA-256: def782517a1b8acedc94121776483ec3bd044338da6ed76f1db8098068b812e6. 28.05 ile aynı imza doğrulandı. APK ve tam paket sohbetten teslim edilir. Kaynak ve testler PR #49’da.

Atmaca Next 28.05 · Liste sahibi hesabıyla X listesine aktarım

Ortak Havuz > X listesine aktar. Liste sahibi açık oturumdan, aday ise X aramasındaki tam kullanıcı adı ve açılan profil üzerinden doğrulanır. Profil menüsündeki Listelere ekle / listelerden kaldır seçilir. Yalnız benzersiz liste adıyla eşleşen, açıkça işaretsiz satıra dokunulur. Tik doğrulanınca kayıt alınır, seçiciden ve profilden çıkılır ve aramadan sıradaki adaya geçilir. Başarısız aramalar yeniden aktarılabilir. Önceki havuzdan takip görevleri listelenmez ve çalıştırılmaz. SQLite geçiş kontrolü geçti. Fiziksel X testi yapılmadı.

Android CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/47917191895. APK kaynak commit’i a9a2ea7012487a863d4d0b3b7b5b63b0ffb845b4. 1163 test geçti, lint 0 hata. APK SHA-256: 0e92eefcf0fc6afa3122ebb4e38fe1722e17e06a6bacedfd53a163fe0584d1fc. 28.04 ile aynı yayın sertifikası doğrulandı. APK ve tam paket sohbetten teslim edilir. Kaynak ve testler PR #48’de.

Atmaca Next 28.03 · Görevlerden listeden takip

Görevler > Listeden takip et ekranı hesap seçimi ve hesap başına limit alır. Ortak Havuzdan hesap bazında işlem görmemiş adaylar mevcut görev kuyruğuna ayrı profil görevleri olarak yazılır. Hesap başına günlük kalan kapasiteyle sınırlandırılır. Profil kimliği doğrulanır ve sonuç kaydedilince aday işlendi olarak işaretlenir. Yerel SQLite geçişi geçti; Android CI ve fiziksel deneme bekliyor. Dal feat/pool-follow-tasks.

Atmaca Next 28.02 · İmzalı teslim

APK kaynağı d8ae08eefb5ae9407c772784d09180de0b8c1d1f. CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/47891804609 . 1160 birim testi geçti, lint 0 hata, 81 uyarı. APK SHA-256 dfb4be58bdb834d343e32e88a94f86460373dffb00e9acef34f379d6d3ee93ff. 28.01 ile aynı yayın sertifikası kullanıldı. APK girdileri imzalama dışında CI ile eşleşti. Fiziksel X ve Android dosya yöneticisi denemesi yapılmadı. Ana dal PR #46. APK ve tam paket sohbetten verilir.

Atmaca Next 28.02 · Yerel Ortak Havuzdan profil takibi

Ortak Havuz, mevcut kayıtlarıyla Atmaca içinde kullanılır. X liste aktarımı kaldırıldı. Kullanıcının onayladığı tek adayda aktif hesabın kendi profili, adayın profil kimliği ve takip durumu doğrulanır. Doğrulama sonrasında aday hesap bazında işlendi olarak yazılır ve Atmaca’ya dönülür. TXT indir, Android 10 ve üzeri İndirilenler klasörüne UTF-8 kullanıcı adı listesi yazar. Dosya seçici diğer Android sürümlerinde ve gerekirse yedek yol olarak kullanılır. CSV yedeği hesap bilgileriyle devam eder. Yerel SQLite geçiş kontrolü geçti. Android ve fiziki X doğrulaması bekleniyor. Dal fix/local-pool-follow.

Atmaca Next 28.01 · İmzalı teslim

APK kaynağı 838829347ac71bfa7287a342bb6427ce56e73205. CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/47886013639 . 1160 birim testi geçti, lint 0 hata ve 86 uyarı. APK SHA-256 7febec5c482d92b6bf1c82b8b6bc3199b27661d7f3a5e35af6e623e98278cb97. 28.00 ile aynı yayın sertifikası kullanıldı. İmzalama dışında APK girdileri CI ile eşleşir. Fiziksel cihazda liste aktarımı tekrar test edilmedi. Ana dal PR #45. APK ve ZIP sohbetten sunulur.

Atmaca Next 28.01 · X listesi aday profil geçişi

Cihaz videosunda @XHesaplar1 yönetici profili doğrulandıktan sonra ilk aday açılmıyor; yaklaşık 12 saniye sonra PROFILE aşaması sona eriyor. Mevcut native kullanıcı, twitter.com ve x.com profil yolları sırayla kullanılır. Profil kimliği doğrulanırsa liste menüsüne geçilir; aday erişilemezse havuzda bırakılır ve sıradaki açılır. Üyelik tiki sonrası Üyeler ekranına gidilmez. Fiziksel X doğrulaması bekleniyor. Dal fix/x-list-profile-route.

Atmaca Next 28.00 · İmzalı teslim

APK kaynağı 0f2ee90c380c1ed036a6e8f8daadc717363d2251. CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/47882162563 . 1160 birim testi geçti, lint 0 hata ve 86 uyarı. APK SHA-256 2988c4a636b85c71e47a8a2c091af11fd81cd0a3dba561e6fae1599e60a17335. 27.99 ile aynı yayın sertifikası kullanıldı. APK içeriği imzalama dışındaki girdiler için CI ile eşleşir. Cihazda yeniden ayar açma ve canlı X kaydırması denenmedi. APK ve ZIP doğrudan sohbetten sunulur. Ana dal PR #44.

Atmaca Next 28.00 · Çalışma ayarları ve onaylı liste kaydırma

Çalışma ayarları DataStore üzerinden tek yazımda kaydedilir. Kaydet işlemi bitene kadar pencere açık kalır, varsayılanlar yüklenmiş gibi gösterilmeden önce kayıt okunur ve hata olursa taslak korunur. Log temizliği kayıt onayından sonra çalışır. Onaylı takipte yatay sekmeler atlanır, dikey kapsayıcı açılma anında yoksa kısa aralıkla yeni kare okunur. Dikey hareket gerektiğinde doğrulanmış kullanıcı satırlarından ikinci yol denenir. Geçici eşleşmeme ve reddedilen kaydırma hemen duraklatmaz. X takip sonucunun kararlılık kontrolü devam eder. Yerel SQLite geçiş kontrolü geçti. Android CI ve fiziksel ekran doğrulaması bekliyor. Dal fix/work-settings-scroll.

Atmaca Next 27.99 · İmzalı deneme

APK kaynağı dc04747beab7cc24ce92284fc69cf82ff18ba7fb. CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/47873501255 . 1160 birim testi geçti, lint 0 hata ve 86 uyarı. APK SHA-256 d6fdfeea567105ba805389ed1a6248fdcb1a5169d6d4bdd61f420d37ec79b149. 27.98 ile aynı sertifika kullanıldı. Fiziksel tablette canlı X taraması ve profil geçişleri denenmedi. GitHub ana dalı PR #43. APK ve ZIP sohbetten sunulur.

Atmaca Next 27.99 · Ortak Havuz takipçi taraması

Ortak Havuz sekmesinde Tara, seçim penceresinde Tümünü seç ve Taramayı başlat, çalışma sırasında Durdur var. Mevcut AccountSyncController hesap geçişi ve aktif hesap doğrulamasını kullanır. İlk başarılı tarama hesap başına başlangıç noktası saklar. Sonraki taramada sıralı, kesintisiz takipçi sayfaları ve önceki isimler karşılaştırılır. Adaylar ve yeni tarama noktası tek yazımda kaydedilir. Listesi doğrulanamayan hesap atlanır ve önceki noktası korunur. Aday birden fazla hesabı takip ederse tek kayıt ve birden fazla kaynak hesap tutulur. CSV bu alanı da taşır ve eski CSV kabul edilir. X listesine aktarım ayrı düğmedir. Yerel SQLite geçiş kontrolü geçti. Fiziksel X/tablet ve CI sonucu bekliyor. Dal feat/pool-follower-scan.

Atmaca Next 27.98 · İmzalı deneme

APK kaynağı b36bcb79e5eadffed0ff522b2774d2d3d125d15a. CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/47867311892 . 1157 birim testi geçti; lint 0 hata, 84 uyarı. APK SHA-256 5aa2b48f85745ce2ce202d4567b81069cb9cb749464222c63d4c2389914e9443. 27.97 ile aynı sertifika; paket girdileri CI ile eşleşti. Fiziksel cihazda X üyelik tiki ve gerçek liste aktarımı henüz denenmedi. APK ve paket sohbetten verilir. Ana dal PR #42.

Atmaca Next 27.98 · X listesine aday aktarımı

Ortak havuzdaki hazır adaylar, açık olan liste sahibi oturumu doğrulandıktan sonra profil menüsünden benzersiz adlı X listesine aktarılır. Tiğin erişilebilirlik durumu doğrulanınca ilerleme kaydedilir, seçiciden geri çıkılıp sonraki profil açılır. Onay için Üyeler ekranına gidilmez. Belirsiz durum veya aynı adlı görünür listeler aktarımı durdurur. Liste bağlantısı Üyeler kısayolunda ve yerel ilerleme anahtarında kullanılır; X'in liste seçicisi hedefi görünen adla eşler. Çoklu takipçi taraması bu kapsamda henüz yok. Yerel SQLite geçiş kontrolü geçti. Android CI ve fiziksel X testi bekliyor. Dal feat/x-list-transfer.

Atmaca Next 27.97 · Doğrulanan teslim

Kaynak a52a060c6c7aa0ba12002efce3d50e5840f61953. CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/47859661236 . 1157 birim testi geçti, lint 0 hata. İki eski SQLite düzeni geçti. APK SHA-256 d8f6611aee01e884eb51329c470670da5a468259ae6a740edd31e60d7e06b4ed. 27.96 ile aynı sertifika kullanıldı. XLSX desteklenmiyor; çoklu TXT/CSV tek bir içe alma işlemi ve tek CSV çıktısı oluşturur. Fiziksel tablet/X testi yapılmadı. GitHub ana dal aktarımı PR #41 üzerinden izlenir.

Atmaca Next 27.97 · Ortak Takip Havuzu

Hesaplar altında ortak aday listesi kullanılır. Birden fazla TXT veya CSV aynı seçimden tek işlemle içe alınır, normalleştirilmiş kullanıcı adları birleştirilir ve Atmaca CSV yedeğinde hesaba ait işleme ve bildirilen geri takip kayıtları korunur. Havuzdan Takip Et, profili açar ve hesap bazlı manuel inceleme işaretlerini saklar. X’te takip işlemi kullanıcının tekil kararıyla yapılır. Geri takip bilgisi manuel bildirimdir. Yerel SQLite geçiş denetimi geçti; Android CI, Android fiziksel cihaz testi ve imza henüz doğrulanmadı. Dal feat/shared-follow-pool.

Atmaca Next 27.96 · Doğrulanan teslim

APK kaynak commit'i 9f520990e642131799e53ce7de1b2d93a1e3b3f6. CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/47852921119 . 1156 birim testi geçti, lint 0 hata ve 78 uyarı. Eski SQLite düzenleri için geçiş kontrolü geçti. APK SHA-256 9aca366721d1d1cc4729fc07a393fcc855b3a5d1ee6b164cf7ac17a6bf4108f7. 27.95 ile aynı sertifika kullanıldı; APK içeriği imzalama dışındaki girdilerde CI ile birebir eşleşti. Fiziksel tablette denenmedi. Kaynak aktarımı PR #40.

Atmaca Next 27.96 · Hesap istatistiklerinde ölçülen artış ve azalış

Dönemin karşılaştırılabilir takipçi sayımı kayıtları hesap bazında kronolojik karşılaştırılır. Pozitif ve negatif farklar ayrı hesaplanır; farkları net değişimdir. Bunlar kişi bazlı takip ve takipten çıkma sayıları değildir; aynı aralıkta eşzamanlı hareketler netleşir. Karşılaştırma yoksa ekranda çizgi gösterilir. Hesap detayında renkli yön kartları, net değişim, dönemlik tweet ve yorum ve ölçüm adedi gösterilir. Yeni X taraması veya API çağrısı eklenmedi. Yerel SQLite geçiş kontrolü geçti; Android CI ve cihaz denemesi bekleniyor. Dal: fix/27.96-statistics.

Atmaca Next 27.95 · Doğrulanan teslim

APK kaynak commit'i 7963c65e6eb76270e0aecaa18ed273eeaf79c0a5. CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/47794652739 . 1155 birim testi geçti. Lint 0 hata, 78 uyarı. İki eski SQLite düzeni için geçiş kontrolü geçti. APK SHA-256 1707ba4aa865a5880c9eafaf036e26123dda0023680c20adf5f9669e63d1742c. İmza sertifikası 0415acb3bd5f8df11c25c5e5dbca28bd98ca2aec8709782ff96656fb6bb98765, 27.94 ile aynı; imzalama dışındaki APK girdileri CI ile eşleşti. Fiziksel tablette X ve kullanıcının gerçek Gemini anahtarıyla test yapılmadı. Önceki sürümde GitHub Releases için oturum gerekti; paket ve APK sohbetten verilir. Ana dal aktarımı PR #39.

27.95 ek kapsam · Hesap kartındaki İstatistikler, seçili hesabın takipçi ölçümlerini, dönemlik net değişim ve tweetlerini, ardından en yeni 50 kayıtlı görev tamamlanmasını gösterir. Pilot kayıtlı her hesabı ayrı Gemini isteğiyle analiz eder. Kategori, dil, yayın türü ve detaylı yayın rehberi hesap bazında kaydedilir. Elle seçilmiş konsept toplu analizde korunur. Yetersiz veya hatalı yanıt diğer hesapların geçmiş verisini silmez. Kota veya API hatasında tamamlanan hesaplar kayıtta kalır. Canlı Gemini ve cihaz doğrulaması bekliyor.

Atmaca Next 27.95 · Hesap taramasında Mesajlar ekranından dönüş

7 Aralık 2026 logunda onaylı takip 35/35 tamamlandı. Sonraki bağımsız tarama VERIFIED_FOLLOWERS_LIST ekranından başladı. Kullanıcı X Mesajlar ekranında takıldığını bildirdi; logun devamı kesik. Tarama için Mesajlar ve Sohbetler başlığı veya seçili sekme saptanır. X alt menüsündeki Ana Sayfa etiketi doğrulanır, hesap menüsüne ilerlemeden önce ekran değişimi beklenir. Takip listelerinde sistem geri hareketi korunur. Yerel SQLite geçiş denetimi geçti. CI ve fiziksel cihaz testi bekliyor. Dal: fix/27.95-scan-home.

Atmaca Next 27.94 · Doğrulanan teslim

APK kaynağı c31decb2e09c98cb45ee93b7427d4cce5b59586a. GitHub Actions https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/47786236040 . 1.153 birim testi geçti. Lint 0 hata ve 78 uyarı bildirdi. İki eski SQLite düzenindeki geçiş kontrolü geçti. APK imzalama dışındaki girdiler CI ile eşleşti. APK SHA-256 0c1f932b6df936fd923d5495b4c2092ae32ecf8f721dd5991e4cdafe35c1ec28. Yayın sertifikası 0415acb3bd5f8df11c25c5e5dbca28bd98ca2aec8709782ff96656fb6bb98765, 27.93 ile aynı. APK ve tam paket sohbetten teslim edildi. GitHub Releases yüklemesi oturum gerektiriyor. Fiziksel tablet, canlı X ve gece boyunca MIUI bağlantı testi yapılmadı. Ana dal aktarımı PR #37 üzerinden izlenir.

7 Aralık 2026 · CI düzeltmesi. İlk 27.94 çalıştırmasında 1.153 testin biri, test içi SharedPreferences taklidinde getAll() eksik olduğu için başarısız oldu. Hesaba ait tarihsel kayıtların temizliği gerçek Android API’sini kullanır. Taklit getAll() sonucunu destekleyecek şekilde güncellendi. Yeni CI sonucu ve cihaz doğrulaması bekleniyor.

Atmaca Next 27.94 · Tablet ve hesap yönetimi · 7 Aralık 2026

27.93 ana dalı e6a07bfd2c17212d11f12556f9ef10009d4475b3 temel alındı. Paket com.atmacanext.v258, sürüm kodu 242. Hesap > Ayarlar üzerinden hesap havuzu veya hesap karakteri ayrı onayla temizlenir. Hesaplar ekranındaki eski hedef düzenleyicisi kaldırıldı. Ayarlar dört sekmeye ayrıldı. Tarama takip listesinde sistem geri hareketinden sonra ekranı tekrar okur. Tarama ve kuyruk 10 hesap sınırını kullanır. Tanıtım ve geçici hata ekranında X görevi yeniden açılır, doğrulanmış görev sayısı korunur. Sonucu belirsiz dokunuş tekrar gönderilmez. İzin açıkken bağlantı beklenir. Ön plan bildirim servisi boşta ekranı açık tutmaz.

Çalışma dalı fix/27.94-tablet. Yerel SQLite geçiş kontrolü geçti. Birim testleri ve lint sonuçları teslim paketindeki BUILD_VERIFICATION.json ile raporlanır. Fiziksel tablet, gece boyunca MIUI ve canlı X testi yapılmadı.

Atmaca Next 27.93 · 6 Aralık 2026

Pilot ve hesap ayarlarında seçili hesabın “Hesap konsepti” ekranını aç. Metni yazıp “Konsepti kaydet” düğmesine dokunduğunda tercih hemen kaydedilir. “Gemini ile yeniden değerlendir” seçeneği, cihazdaki son hesap taramasından okunan biyografi ve hesaba ait gönderilerle ayrı bir değerlendirme başlatır. Başarılı yanıt seçili hesap için geçerli olur. Model aynı sonuca ulaştığında Pilot bunu belirtir. Bu iki işlem havuza kayıt eklemez. Mevcut havuzdan bağımsız olarak yalnız yeni üretimler seçilen konsepte göre hazırlanır. Üretim için Pilot’ta “Havuza tweet hazırla” seçilir. Sohbetten örnek kullanım “@NotifNews1 için konsepti bilim tarihi olarak değiştir” veya “Konsepti tekrar değerlendir”.

Başlangıç ana dalı 62ddc23f71e385bd023b19423bd83c5a37490667. 27.92 tam paketindeki kaynak dosyaları bu dal ile bayt bayt eşleştirildi. Paketteki ve bağımsız önceki APK aynı SHA-256 özetine sahipti. 27.92’de ayar elle yazılan konsepti saklıyor, yayın sırasında aiConcept önce okunuyordu. Model yanıtı da kullanıcının seçtiği konunun önüne geçebiliyordu. Ayarlar ekranı eski üretimin konseptini gösterebiliyordu. Ayrı değerlendirme komutu bulunmuyordu.

TweetTextPool ve PublicationProfile elle seçilen konsepti öncelikli okur. AccountTweetWriter geçerli hesap profili varsa onu kullanır. Açık yeniden değerlendirme eski konsepti, kişiliği, havuz taslaklarını ve havuzla eşleşen profil örneklerini model girdisinden çıkarır. Geçerli Gemini yanıtı alınırsa konu, dil ve tür birlikte kaydedilir. Bozuk, başarısız veya daha yeni bir değişiklikle çakışan yanıt mevcut seçimi ezemez. PilotChatCoordinator ve PilotConceptRequest hesap kapsamını, havuz üretimiyle eşzamanlı istekleri ve sohbet komutlarını yönetir. PilotScreen ile AccountPublishingSettings aynı düzenleme ekranını kullanır. Haber hesaplarındaki tarihsel yayın biçimi ve NotifNews1'in İngilizce yayın kuralı devam eder.

PilotConcept27_93Test altı senaryoda elle düzenlemeyi, üretim girdisini, temiz değerlendirme girdisini, aynı sonucun tekrar gelmesini, hesap ayrımını ve hata/çakışma yollarını kapsar. PilotAccountPool27_91Test içindeki eski model önceliği beklentisi güncellendi. Otomatik testlerde Gemini yanıtları kontrol altında verildi. Toplam 1149 test geçti. Android lint 0 hata ve 76 uyarı bildirdi. İki eski veritabanı düzeni için geçiş kontrolü geçti. Fiziksel telefonda canlı Gemini anahtarı ile çalıştırılmadı.

Paket com.atmacanext.v258, sürüm kodu 241. 27.92 ile aynı yayın anahtarı kullanıldı. Android 13 imzası ve APK hizalaması doğrulandı.
APK kaynak commit'i d5c488576fa39d6ad4a8cc62913f20eac18fee64
Çalışma dalı fix/27.93-pilot-konsept
Ana dal aktarım kaydı https://github.com/xbildirim1-debug/Atmaca-Next/pull/36
APK SHA-256 a5c5baa070628efa1e05b3e434546ab26e263aa18ce1ec69e44a0f593e068b4a
Yayın sertifikası SHA-256 0415acb3bd5f8df11c25c5e5dbca28bd98ca2aec8709782ff96656fb6bb98765
APK ve tam paket sohbetten teslim edilir. GitHub Releases varlıkları için yetkili yükleme oturumu bulunmadı.

Atmaca Next 27.92 · 6 Aralık 2026

Kullanıcı haber hesaplarının yayın dilinde tarihe yön veren büyük olayları anlatmasını istedi. NotifNews1 ekranında Türkçe bir gündem tanıtımı, Haber17483 ekranında tarih ve kaynak belirtilmeden verilmiş bir faiz oranı vardı. Ekran görüntüleri bu metinlerin hangi işlemle üretildiğini tek başına göstermiyor. 27.91’de AccountTweetWriter, konsept belirlendikten sonra üretime hesabın varsayılan tr dilini veriyordu. Havuzdan paylaşım her metni yayın için uygun sayıyordu. 27.91 tam paketindeki APK ve 561 kaynak dosyası başlangıç sürümüyle karşılaştırıldı. Başlangıç ana dalı fe19c6938d0ef443f7c4358542649eea44a0078c.

Pilot’ta hesabı ve adedi seçerek üretimi başlat. Örnek komut “@NotifNews1 için 10 tweet hazırla”. Gemini, haber hesabına geçmişteki bir olayı, tarihini ve etkisini anlatan kısa tweetler üretir. Kullanıcının belirttiği NotifNews1 yayını İngilizcedir. Diğer hesaplarda dil ve tür için doğrulanmış profilden okunabilen örnekler, biyografi ve hesap adından yararlanılır. Havuzdan kopyalandığı saptanan gönderiler bağımsız dil örneği sayılmaz. Ayarlar’daki hesap dilinin açıkça kaydedilmesi otomatik seçime göre önceliklidir. Eski sürümlerde varsayılan tr ile özellikle seçilmiş tr ayırt edilemediğinden 27.92’den önceki tr kaydı otomatik analiz edilir.

HistoricalTweets ve GeminiContentService, üretim sırasında aday olaylar için İngilizce Wikipedia girişlerini okur. Gemini, hesabın yayın dilinde taslağı ve kaynak pasajını verir. Uygulama madde kimliğini, pasajın ilgili maddede bulunduğunu, sayısal yıl ve diğer sayıların pasajda yer aldığını ve MÖ ayrımını denetler. İkinci Gemini okuması olayı, gün ve ayı, kişileri, sonucu ve dili maddeye göre değerlendirir. Kaynağı okunamayan, soruyla yazılan veya bu denetimlerden geçmeyen taslak kaydedilmez. Kaynak aynı olay için tekrar kullanılmazken takılı kalan üretim başarısızlığı ve gerçek adet Pilot’ta görünür. Bir haber akışına bağlanılmaz. Paylaşım sırasında Gemini veya ansiklopedi isteği yapılmaz. Kaynak denetimi bir model değerlendirmesi de içerdiği için bilimsel bir doğruluk garantisi vermez.

PublicationProfile, AccountTweetWriter, PilotChatCoordinator ve TweetTextPool hesap bazında yayın türünü ve dili yönetir. ContentPoolStore bir tarihsel metnin kaynak madde kimliğini ve dilini metinle aynı disk yazımında kaydeder. Pilot’un havuz gösteriminde kaynağın bağlantısı görülebilir. TaskOrchestrator ile AutomationRuntime, havuz kullanan haber hesabında yalnız uygun kaynak ve dil kaydı olan taslakları seçer. Eski metinler saklanır. Bu nedenle 27.91’den geçişte, tarihsel kayıt yoksa haber görevi için önce Pilot’ta istenen sayıda yeni tweet üretmek gerekir. Göreve özel elle girilmiş metin ayrı çalışır. Haber hesaplarının tarihsel tweetleri soru içermez. Diğer hesaplardaki havuz üretiminde ve paylaşımında bir sorunun ardından en az dört bildirme cümlesi gerekir. PilotScreen, AccountPublishingSettings ve hesap dili ayarları bu davranışı açıklar.

Uygulamadaki parametrelerle ansiklopediye yapılan bağlantı denemesinde Apollo 11 ve Berlin Duvarı’nın yıkılışı maddelerinin ikisi de HTTP 200 ile okundu. Otomatik testler kontrollü Gemini yanıtları kullandı. HistoricalTweets27_92Test içindeki sekiz test; ekran görüntülerine karşılık gelen eski metinleri, farklı hesap ve dilleri, kaynağa dayanmayan iddiaları, milat öncesi tarihleri ve soru sıklığını kapsar. Toplam 1143 test geçti. Lint 0 hata ve 74 uyarı bildirdi. İki eski v5 veritabanı şeması için geçiş kontrolü geçti. Fiziksel telefonda kullanıcının Gemini anahtarıyla üretim ve X paylaşımı denenmedi. Kullanıcı hesabına tweet eklenmedi.

Paket com.atmacanext.v258, sürüm kodu 240. APK önceki 27.91 sürümünün yayın anahtarıyla imzalandı. Android 13 imzası, APK girdileri ve ZIP hizalaması kontrol edildi.
APK kaynak commit'i ff6930fb206a2c33aa6a75cef3403aec12687b03
Çalışma dalı feat/27.92-haber-yayin
Ana dala aktarım kaydı https://github.com/xbildirim1-debug/Atmaca-Next/pull/35
APK SHA-256 23c1738d60d420ba033cb4dd08472d63f9481aa4ed0c753b76280d57bf9a0828
Yayın sertifikası SHA-256 0415acb3bd5f8df11c25c5e5dbca28bd98ca2aec8709782ff96656fb6bb98765
APK ve tam paket sohbetten teslim edilir. GitHub Releases’e varlık yükleyecek oturum bu ortamda bulunmuyor.

Atmaca Next 27.91 · 6 Aralık 2026

Başlangıç sürümü, kullanıcının telefonda başarılı bulduğu 27.90. Ana dalın başlangıç commit'i 0b8bd644aa6347d117c0df6f7e503d0436754e6f.

Pilot ekranındaki “Havuza tweet hazırla” ile bir veya daha çok kayıtlı hesap seçilir ve hesap başına 1–1000 yeni tweet istenir. Örneğin iki hesaba 10'ar tweet için hedef 20 yeni kayıttır. Sohbette “Her hesaba 10’ar tweet hazırla” bütün kayıtlı hesapları, “@hesap için 10 tweet hazırla” ilgili hesabı hedefler. “Havuzuma 10 tweet ekle” seçili hesap için çalışır. Hesap ayarlarında da isteğe bağlı bir konsept tercihi kaydedilebilir.

AccountSyncController, doğrulanan kendi profilinde PilotProfileContent ile okunabilen biyografiyi ve yalnız hesap yazarının görünen gönderi metinlerini alır. TweetTextPool bu bilgileri ve belirlenen konsepti hesap kimliğine göre saklar. GeminiContentService, cihazda kayıtlı anahtar ve modelle konsepti ve taslakları üretir. AccountTweetWriter, hesap için en fazla 8 profil gönderisi ve son 12 havuz örneğiyle birlikte profil bilgisini, kayıtlı tercihleri, dili ve üslubu kullanır. İçerik örneği veya tercih bulunmadığında Pilot seçtiği fikri öneri olarak gösterir. Eski kurulumlarda profil örnekleri bir sonraki normal hesap taramasında edinilebilir.

PilotChatCoordinator her seçili hesabı kendi kimliğiyle işler ve gerçek eklenen adedi gösterir. Üretim mevcut kayıtların sonuna eklenir. Tekrarlar ve uzun metinler elenir, eksik adetler yeni partilerle tamamlanır. Kesinti ve kota hatasında tamamlanan kayıtlar ve hesaplara ait sayaçlar korunur. PilotScreen, AccountPublishingSettings ve PilotIntentPolicy ekran ve sohbet girişlerini bu hesap seçimine bağlar. Uygulamada tweet yayımlamak ayrı bir görevdir.

Android 13 birim testindeki iki farklı konseptli hesaba, tekrar ve uzun metin içeren örnek API yanıtlarından hesap başına 53 yeni tweet kaydedildi. Testler boş profili, eksik konsept yanıtını, seçim ve adet ayrımını, iptali, kota sonrasında saklanan ilk 50 kaydı ve profilde başka bir yazarın metninin elenmesini kapsıyor. PilotAccountPool27_91Test içinde 8 test, tüm projede 1135 test geçti. Lint 0 hata ve 71 uyarı bildirdi. Her iki eski v5 şema geçişi de doğrulandı. Fiziksel telefonda kişisel Gemini anahtarıyla üretim bu ortamda denenmedi.

Paket com.atmacanext.v258, sürüm kodu 239. APK önceki 27.90 ile aynı yayın sertifikasıyla imzalandı. Android 13 imzası ve ZIP hizalaması denetlendi.
APK kaynak commit'i 36591023de95ea6fe4d1afd652ce0a18bd460179
Çalışma dalı feat/27.91-pilot-hesap-havuzu
Ana dala aktarım kaydı https://github.com/xbildirim1-debug/Atmaca-Next/pull/34
APK SHA-256 f5276302e261015e2d54f4fade259016969922a110f650115d0258f3827dd70f
Yayın sertifikası SHA-256 0415acb3bd5f8df11c25c5e5dbca28bd98ca2aec8709782ff96656fb6bb98765
APK ve kaynakları içeren tam paket sohbetten teslim edilir. GitHub Releases'e dosya yükleme oturumu bulunmuyor.

Atmaca Next 27.90 · 6 Aralık 2026

19.28 denemesinde hedef gönderi bulundu. Kaydet 19:28:58.236'da, Beğen 19:28:59.895'te kabul edildi. Videoda kalp pembe oldu. 19:29:00.738'den itibaren LIKE sonucunu bekleyen görev 0 ikon okudu. 19:29:07.887'de durakladı. Bu oturumda çift oka dokunma veya yeniden gönderme menüsünü açma kaydı yok. Kullanıcının ayrı ekran görüntüsü alttaki iki seçeneğin adını ve sırasını gösteriyor.

27.89 tam paketindeki APK önceki teslim ile birebir eşleşti. SHA-256 özeti 65b1c695717022c0ab103504807b997366285b618f0848c56e590e76d2bebc83. Kaynak ZIP'teki 555 dosya başlangıç commit'i 695a67d58241df6bb9d4cdc58eb608e78f810dcf ile karşılaştırıldı. 27.89'un kodu cihaz videosundaki 31 ve 33. saniyelerde beş ikon okudu. Kalp dolduktan sonra 35, 38, 43 ve 48. saniyelerin dördünde de sıfır ikon döndürdü. Günlük telefonun kurulu sürüm numarasını yazmıyor.

LinkedToolbarIcons, arka plan rengini seçerken uygun piksel satırının tamamındaki baskın ton grubunu kullanıyor. Eski 15 sütunlu örnekleme, pembe kalp ve mavi kaydetme sayacı görünürken beyaz satırın ortasında mavi arka plan seçebiliyordu. Dolu kalp kalıbının üst lobları, küçük çizimde de kalp ile yer işaretini ayırt edecek şekilde güncellendi. TweetEngagementEvidence üstteki yeniden gönderme eylemini ve hemen altındaki Alıntı seçeneğini, seçeneklerin biri geniş satır diğeri dar metin olarak göründüğünde de eşleştiriyor. Düğme rolü içeren etiketler ve geri alma seçeneği ayrı ele alınıyor. Görev beğenilmiş durumu okuduktan sonra ana gönderinin çift okuna dokunuyor, açılan menüde Yeniden gönder seçeneğini bir kez seçiyor ve seçili durumu yeniden okuyor.

LinkedRepost27_90Test için videodan yalnızca işlem satırının iki küçük kırpımı alındı. Aynı altı Android 13 regresyonunun dördü 27.89'da başarısız oldu. 27.90'da altısı da geçti. Altı video karesinin üç ölçek ve iki zeminle oluşturulan 36 örneğinde çift ok okundu. Testte menüde metin düğmesinin merkezine gönderilen Android dokunma hareketi, ekran görüntüsündeki Yeniden gönder satırının sınırlarıyla kontrol edildi. Kaydet ve Beğen seçili durumları cihaz videosundan okundu. Onaydan sonra yeşil çift okla tamamlanma, kontrollü bir test görseliyle sınandı. Cihaz videosu bu son durumu göstermiyor. Fiziksel telefondaki X uygulamasıyla uçtan uca deneme bu ortamda yapılmadı.

Tam doğrulamada 1127 test geçti. Lint 0 hata ve 68 uyarı verdi. Her iki eski v5 şeması için veri geçişi doğrulandı. Sürüm yapılandırması, teslim doğrulayıcısı ve derleme iş akışındaki dosya adları güncellendi. Uygulama kimliği com.atmacanext.v258, sürüm 27.90, kod 238. APK önceki sürümün yayın anahtarı ile imzalandı. Android 13 imza denetimi, APK içeriği ve 16 KiB hizalama kontrol edildi.

APK kaynak commit'i 71613f41301ca14234c993116048233e0658957e
Çalışma dalı fix/27.90-yeniden-gonder
Ana dala aktarım kaydı https://github.com/xbildirim1-debug/Atmaca-Next/pull/33
APK SHA-256 9bcae7b345981d5aa4670663810f5ec0d3141e178669a2797a376bf3604222d8
Yayın sertifikası SHA-256 0415acb3bd5f8df11c25c5e5dbca28bd98ca2aec8709782ff96656fb6bb98765
APK ve tam paket sohbetten indirilebilir. GitHub Releases sayfasında yayın yapacak bir oturum bulunmuyor.

Atmaca Next 27.89 · 6 Aralık 2026

18.28 cihaz denemesinde Keşfet açıldı, sorgu gönderildi ve 18:28:27.100'de arama sonucu seçildi. 18:28:29.681'de kısa kaydırma bitti. 18:28:30.023'te ana gönderinin yayın dakikası eşleşti. Görev hâlâ OPEN_TARGET_LINK aşamasındaydı. Yazar okunamadı, metin UNREADABLE kaldı. Sonrasında bir LINK_POST kaydı yok. Videoda Kaydet, Beğen ve Yeniden gönder, ana gönderinin tarih satırı ile sabit yanıt alanı arasında görünür. Günlükte tam erişilebilirlik ağacı veya ekran yakalama sonucu yer almıyor.

Başlangıç olarak 27.88 (236) APK'sı ve tam paket karşılaştırıldı. Paket içindeki APK aynı SHA-256 özetini taşıyor (7d68661158be85f89b3c6d8f97b7e09b7e1e4d3251234b8ca3da6e95435cb33f). Paketteki 553 kaynak dosyası başlangıç commit'i ae1f6c60c389b46dc27125b1cf8067616be6f84b ile eşleşti. Cihaz günlüğündeki EXPLORE ekranı 27.88'de eklenen davranıştır. Kaydın içinde telefonun yüklü sürüm numarası gösterilmiyor.

27.88'de arama sonucunun tekliği ve metni, ayrıntıda yazar düğümünün yeniden okunmasına bağlıydı. Yazar okunamayınca görev tek bir sonuç seçmiş olsa da tekSonuç=false yazabiliyordu. 27.89, kartta okunan yazarı ve tek gönderi numarasına daraltılmış sorguyu, açılan ayrıntının ana yayın tarihi ve dakikasıyla birleştirir. Görünen metin parçalarını başlık ayrı bir düğüm olarak okunamadığında da karşılaştırır. Farklı bir yazar, gönderi numarası, açıkça farklı metin veya uyuşmayan tarih bu yoldan işlem başlatamaz. Yanıtların altındaki saat ve simgeler ana gönderiye ait sayılmaz.

Ana gönderinin satırı görüldüğünde Kaydet, Beğen ve Yeniden gönder simgelerinin o anda okunan merkezlerine dokunulur. Açılan yeniden gönderme menüsünde onay seçilir. Bir işlemin seçili durumu doğrulanmadan sonraki işleme geçilmez. Satırın yüksekliği sabit değildir. İlk kaydırma gerekli olabilir. Satır iki işlem arasında yer değiştirirse tekrar okunur. Yalnızca üç orta simge görünür olduğunda biçimleri, sıraları ve aralarındaki mesafe doğrulanır. Görsel okuma, geciken ilk erişilebilirlik kontrolü için aynı pencere ve aynı sınırlardaki görüntüyü kısa süre saklar. LINK_DECISION kimlik ve fotoğraf okuma kararını, LINK_POST dokunma kaynağını ve o dokunuşun merkezini kaydeder.

Değişen dosyalar LinkedFeedCard, LinkedPostEngagement, LinkedToolbarIcons, LinkedToolbarCapture, AutomationRuntime ve AtmacaAccessibilityService ile sürüm ve teslim yapılandırmalarıdır. Yeni regresyonlar LinkedPostIcons27_89Test ve post-toolbar-27-89.png içindedir. Bu görsel test kaynağı videonun 37. saniyesinden kırpılmıştır. Telefonda çalışma sırasında kullanıcının ekran görüntüsüne veya kayıttaki koordinatlara başvurulmaz.

Başlangıçtaki beş regresyonun üçü 27.88'de başarısız oldu. Uzun gönderide görünür Kaydet düğmesi yerine yeniden kaydırma, kısa gönderide görünür düğme yerine bekleme, gecikmeli ilk okumada hazır ekran görüntüsünün düşmesi yeniden üretildi. 27.89'da 10 yeni test dahil 1121 test geçti. Android 13 Robolectric ortamında servis üç gerçek Android dokunma isteği oluşturdu ve yolların koordinatları seçilen simgelerin merkeziyle karşılaştırıldı. Görüntü okuyucu videonun 29, 32, 37, 43, 48 ve 54. saniyelerinde üç hedefi ayırt etti. Ölçeklenen dokunma merkezlerinden yalnızca bu üçü kullanıcının kırmızı çizgisinin içinde kaldı. Lint 0 hata, 68 uyarı bildirdi. İki eski v5 şeması için geçiş doğrulandı. Fiziksel Android cihazı bağlı değildi. Canlı X üzerinde üç işlemin sunucuya yansıması bu ortamda denenemedi.

Android paketi com.atmacanext.v258, sürüm 27.89, kod 237. Yayın imzası 27.88 ile aynı. Android 13 için doğrulama, v2/v3, 16 KiB hizalama, manifest ve imzalı APK'nın release içerikleri denetlendi. APK kaynak commit'i 87058739987d318174bdb93b1c4a3cce8fa90e11. Çalışma dalı fix/27.89-ana-gonderi-ikonlari. Ana dal aktarım kaydı https://github.com/xbildirim1-debug/Atmaca-Next/pull/32
APK ve tam paket sohbetten indirilebilir. GitHub Releases yayını için yetkili oturum bekleniyor.
APK SHA-256 65b1c695717022c0ab103504807b997366285b618f0848c56e590e76d2bebc83
Yayın sertifikası SHA-256 0415acb3bd5f8df11c25c5e5dbca28bd98ca2aec8709782ff96656fb6bb98765

Atmaca Next 27.88 · 6 Aralık 2026

Başlangıç 27.87 (235). Teslim edilen APK, tam paketteki APK ile aynı SHA-256 özetini taşıyor (b0aaf2c0b1ed9f8905ba712a5bea642af5317e4e548a930e76e592d383018e9b). ZIP içindeki 551 kaynak dosyası başlangıç commit'i 9a0dccc0de07faacc4b14a79a3642a2a6f0a6811 ile karşılaştırıldı. 17.45 günlüğü telefonun kurulu sürüm numarasını yazmıyor.

17:45:44'te görev X'i açtı. Video, alt gezinme çubuğu gizli olan Keşfet sayfasını, üstte hesap avatarı ile Ara alanını ve bunların altında konu sekmelerini gösteriyor. Günlükte 17:45:46'da ekran UNKNOWN kaldı. Hesap menüsüne dokunulduğuna ilişkin kayıt yok. 17:45:58 ve 17:46:10'da doğrulama kurtarması çalıştı. 17:46:13'te ön plan değişti. Ön planı değiştiren ilk hareket günlükte belirtilmiyor. Önceki sürümde ScreenDetector bu sayfayı ayırt edemiyordu. verifyTargetAccount, UNKNOWN ve görünür Geri düğmesi bulunmayan ekranı AccountVerificationReturnPolicy'ye gönderiyordu. Politika 12 saniye sonra kurtarma çağırıyordu.

Bağlantı görevinde üst arama alanı ve aynı hizada iki ayrı konu sekmesi Keşfet sayfasını tanımlar. Hesap menüsü üst çubuktaki avatardan açılır. Avatarın erişilebilirlik düğümü yoksa dikey ekranda ayarlar düğmesinin konumu arama çubuğuyla birlikte kontrol edilir. Çekmecedeki etkin kullanıcı adı hedefle eşleşince çekmece kapatılır ve aynı sayfanın Ara alanına geçilir. Dokunmanın kaynağı ve kabul bilgisi ACCOUNT_RETURN kaydına yazılır. Diğer görevler önceki ekran sınıflandırmasını kullanır. Önceki sürümün gönderi doğrulama ve işlem satırı kodu bu sürümün temelindedir.

Değişen üretim dosyaları ExploreSurface, ScreenDetector, XScreen, XNavigator, AtmacaAccessibilityService, AutomationRuntime, DiscoveryHandoffPolicy, LinkedPostEngagement ve LinkedPostSearch. Regresyonlar ExploreAccount27_88Test içinde, sürüm ve paket kontrolleri app/build.gradle.kts, android-build.yml ve verify_delivery.py içinde.

27.87 üzerinde kayıttaki yerleşimden oluşturulan ilk dört testin ikisi başarısızdı. Keşfet UNKNOWN döndü ve doğrulanmış hesap çekmecesinden çıkınca arama WAIT verdi. 27.88'de 11 yeni test dahil 1111 test geçti. Android 13 Robolectric testinde gerçek servis gezinme metodu yalnızca avatar düğümüne ACTION_CLICK gönderdi. Ayrıca arama alanına geçiş, sorgu yazma, gizli avatar, İngilizce düzen, yanlış hesap, farklı pencere ve diğer görevlerin ana sayfa sınıflandırması kontrol edildi. Lint 0 hata ve 68 uyarı bildirdi. İki eski v5 veritabanı şemasının geçişi doğrulandı. Fiziksel cihaz bağlı değildi. Testlerdeki erişilebilirlik düğümleri videodaki yerleşimden oluşturuldu. Gerçek cihazda X'in gönderdiği düğümler ve dokunmaların uçtan uca sonucu ayrıca doğrulanmalı.

Paket com.atmacanext.v258, sürüm 27.88 (236). Release APK 27.87 ile aynı yayın sertifikasıyla imzalandı. Android 13 için imza, v2/v3, manifest ve 16 KiB hizalama doğrulandı. İmzalı APK içeriği release derlemesi ile karşılaştırıldı. APK kaynak commit'i 659a98cef1241645457c2575b7c110b2c0bbbd0d. Çalışma dalı fix/27.88-kesfet. Ana dal aktarım kaydı https://github.com/xbildirim1-debug/Atmaca-Next/pull/31
APK ve kaynak, imzalı APK, test raporları ve doğrulama sonuçlarını içeren tam paket sohbetten indirilebilir. GitHub Releases yüklemesi için yetkili yayın oturumu bekleniyor.
APK SHA-256 7d68661158be85f89b3c6d8f97b7e09b7e1e4d3251234b8ca3da6e95435cb33f
Yayın sertifikası SHA-256 0415acb3bd5f8df11c25c5e5dbca28bd98ca2aec8709782ff96656fb6bb98765

Atmaca Next 27.87 · 6 Aralık 2026

Başlangıç 27.86 (234), ana dal 557d866ce4a6d5de7cf9201a54131b5c11bfdcbb. Teslim edilmiş APK ve tam ZIP içindeki APK bayt bayt aynıydı. Paket içindeki 549 kaynak dosyası 27.86 çalışma ağacıyla eşleşti. Video telefonun paket sürümü ekranını göstermiyor. Son cihaz günlüğündeki kimlik durdurma mesajı 27.86 koduyla eşleşiyor.

17.27 denemesinde 17:27:53'te arama sonucu açıldı. 17:27:55'te kısa kaydırma yapıldı. Kaydırma 17:27:56.367'de tamamlandı. Videoda 23:49, 05 Ara 26 ve işlem ikonları görülüyor. LinkedPostEngagement.inspectDetail, 17:27:56.975'te ana gönderiyi doğrulayamayarak durdu. 17:27:59'da genel devam yolu hesap doğrulamayı sıfırladı ve X'te Geri işlemi kaydedildi. Kodda kendiliğinden devam eden Pilot bu tür bir duraklamayı iki saniye sonra açabiliyordu. 17.23 denemesi hedefi doğruladı ve PERFORM_LINK_ACTION aşamasında bekledi. Dokunmayı bildiren LINK_POST satırı yok. Eski günlük tek tek düğümlerin konumlarını, metin karşılaştırmasını ve ekran yakalamanın sonucunu kaydetmediği için o cihaz okumasında eksik olan alan kesin olarak belirlenemiyor.

Kimlik doğrulama tek numaralık, yazarla sınırlı X aramasından açılan kartın tam yazarını ve ana gönderinin tarih/dakikasını önceki ekranla ilişkilendirir. Bu gönderinin numarası İstanbul saatinde 05 Ara 26 23:49'a karşılık geliyor. Okunabilir, çelişkili bir gönderi metni, yazar, gönderi numarası veya zaman varsa görev durur. Kaydırma sırasında kısmen okunan metin ve geç yüklenen satır kimlik bilgisini silmez. Kimlik beklemesi, işlem satırının gerçekten göründüğü anda başlar. İçeriği görünür alanda yer tutmayan yorum düğümü, işlem satırını perdeleyemez. Ana gönderinin işleminde Kaydet, Beğen, Yeniden gönder ve kendi onayı izlenir. Paylaş'a dokunulmaz.

Kimlik veya işlem aşamasındaki bağlantı görevi durduğunda genel Pilot otomatik olarak X ana sayfasına dönmez. Native düğme varsa ekran görüntüsü alınırken de okunur. Görsel okuyucu bölümün konumunu doğrulanmış gönderideki video yüzeyi ve sabit yanıt alanından da hesaplayabilir. LINK_DECISION satırları kimlik veya düğme kararında kullanılan bilgileri ve bekleme nedenini yazar. Karar değişmedikçe aynı kayıt tekrarlanmaz.

LinkedPostEngagement, LinkedFeedCard, LinkedPostViewport, CommentDetailEvidence, AutomationRuntime, PilotDuty ve AutomationForegroundService güncellendi. Yeni regresyon dosyası LinkedPostDecision27_87Test'tir. Cihaz videosunun 22,0–24,5 saniyeleri arasındaki altı karede simge okuyucu Kaydet merkezini x=760, Paylaş merkezini x=1010 olarak ayırdı. 22,5 saniyedeki kırpım, okuyucuyla birlikte ana görev akışının seçtiği ilk dokunmayı doğrulayan teste de eklendi. 27.86 kodunda ilk beş senaryonun üçü başarısız oldu. Düzeltilen sürümde 10 sürüme özel test dahil 1100 test geçti. Lint 0 hata, 68 uyarı verdi. Her iki v5 düzeni için geçiş kontrolü geçti. Canlı Android/X telefon testi bekliyor.

APK com.atmacanext.v258, sürüm 27.87, kod 235. Release çıktısı 27.86 ile aynı sertifikayla imzalandı. Android 13 için v2/v3 imzası, paket kimliği, 16 KiB hizalama ve APK içeriği kontrol edildi. Kaynak commit'i 645e1ff5f131d02969b7cf119635c3e3cbdaf523, dal fix/27.87-islem-satiri. Ana dal aktarım kaydı https://github.com/xbildirim1-debug/Atmaca-Next/pull/30
Sohbet teslimi imzalı APK ve kaynak, test raporları ve doğrulama bilgilerini içeren tam pakettir. GitHub Releases yüklemesi için yetkili oturum bekleniyor.
APK SHA-256 b0aaf2c0b1ed9f8905ba712a5bea642af5317e4e548a930e76e592d383018e9b
Sertifika SHA-256 0415acb3bd5f8df11c25c5e5dbca28bd98ca2aec8709782ff96656fb6bb98765

Atmaca Next 27.86 · 6 Aralık 2026

16.51 cihaz kaydında ana gönderinin işlem satırına ulaşıldı. Sürüm 27.85 gönderi numarasını doğrulamak için Paylaş simgesine dokundu. X alıcı seçme ekranını açtı. Bağlantı okunamayınca görev Kaydet aşamasından önce durdu.

27.86'da bağlantı görevi X'in veya Android'in paylaşım ekranını açmaz. Tek gönderi numarasına karşılık gelen X aramasının sonucunu açar. Sonucun yazarı ile metnini ana gönderide karşılaştırır. Karttaki kısaltılmış kullanıcı adı ayrıntıda tam olarak okunur. Metin farklı satırlarda veya düğümlerde gösterilebilir. Okunabilen bir tarih ve saat hedefle çelişirse görev durur. X doğrudan ana gönderinin kalıcı bağlantısını gösterdiğinde o bağlantı da kullanılabilir. Kimliği belirsiz gönderinin veya altındaki yanıtın etkileşim düğmesine dokunulmaz.

İşlem satırı görünüyorsa görev Kaydet, Beğen ve Yeniden gönder sırasıyla ilerler. Her işlemden sonra düğmenin durumunu kontrol eder. Yeniden gönder için X'in kendi onay menüsünü kullanır. Uzun gönderide işlem satırına ulaşmak için kısa kaydırma yapabilir. Paylaş simgesi görsel satırın yerini saptamaya yardım eder. Erişilebilirlik ve görsel dokunma yolları bu simgeyi işlem hedefi olarak reddeder.

Değişiklikler LinkedFeedCard, LinkedPostEngagement, LinkedPostViewport, TweetEngagementEvidence, AutomationRuntime ve AtmacaAccessibilityService içindedir. 27.81–27.85 arasındaki bağlantı testleri yeni davranışa uyarlandı. LinkedPostIdentity27_86Test, sürüm yapılandırması ve teslim doğrulama betiği güncellendi.

Toplam 1090 birim testi geçti. 9 yeni test arasında kayıttaki @sabri… / @sabriamcaparodi geçişi, uzun video, bölünmüş başlık, yanlış gönderi, alıcı listesi ve üç işlemin onayı var. Lint 0 hata ve 68 uyarı bildirdi. Eski iki v5 veritabanı için geçiş doğrulandı. Simge okuyucu kullanıcının son videosundan alınan dört karede beş simgeyi ayırt etti. Canlı X üzerinde fiziksel telefon testi bekliyor.

Paket com.atmacanext.v258, sürüm 27.86, sürüm kodu 234. Dağıtılan APK doğrulanan release çıktısından imzalandı. Android 13 imzası, v2/v3, manifest ve 16 KiB hizalama kontrol edildi. Yayın sertifikası 27.85 ile aynıdır. Tam ZIP kaynak kodunu, imzalı APK'yı, test raporlarını, sürüm notlarını ve dosya özetlerini içerir.

APK kaynak commit'i 01efeaf05814dd98e89dd358090d380dfc15c03b. Çalışma dalı fix/27.86-paylasimsiz-dogrulama. Ana dal aktarım kaydı https://github.com/xbildirim1-debug/Atmaca-Next/pull/29
APK ve tam paket sohbetten indirilebilir. GitHub Releases için yetkili oturum bekleniyor.
APK SHA-256 3c1dbfed41094be3a9a215492b13fd34ad283e4a9035bb7d098ef51ceaa199bc
Yayın sertifikası SHA-256 0415acb3bd5f8df11c25c5e5dbca28bd98ca2aec8709782ff96656fb6bb98765

Atmaca Next 27.85 · 6 Aralık 2026

16.05 cihaz günlüğünde hedef gönderi açıldı ve aşağı kaydırma tamamlandı. Kaydın devamında ana gönderinin paylaşım düğmesi okunamadığı için görev durakladı. Videoda zaman ve görüntüleme metninin altında yanıt, yeniden gönder, beğeni, kaydet ve paylaş ikonları görünüyor. Telefonun o andaki erişilebilirlik ağacı kayıtta yok.

Bağlantı görevi X’in düğme etiketlerini, tıklama açıklamalarını ve seçili durumlarını okur. Android 11 ve üzerinde ana gönderinin süre, yorum ayırıcıları veya medya sınırlarıyla belirlenen bölümündeki beş ikonun görüntüsü de okunabilir. Tıklama yeri o an görülen ikonun merkezidir. Pencere veya satır konumu değişince eski görüntü geçersizleşir. Kısmen örtülü, eksik veya sırası farklı ikonlar görsel tıklama üretmez. Satır görünüyorsa işlem yerinde yapılır. Uzun içerik görünür işlem alanına kadar kaydırılabilir.

ID ile sınırlandırılmış X aramasındaki tek sonuç, ayrıntıdaki yazar/metin ve numarayla tutarlı tarih/dakika ile karşılaştırılır. Bu eşleşme kurulamadığında ana gönderinin kalıcı bağlantısı veya paylaşım önizlemesinde ID doğrulaması kullanılır. Açıkça farklı bir bağlantı bulunursa etkileşim başlamaz. İşlem sırası kaydetme, beğeni ve yeniden göndermedir. Seçili duruma geçen işlem tekrar tıklanmaz. Yeniden gönderme menüsünde “Yeniden gönder” seçilir ve sonuç satırdan doğrulanır.

Değişen akış LinkedPostEngagement, LinkedPostViewport, LinkedFeedCard, TweetEngagementEvidence, NodeSnapshot, AutomationRuntime ve AtmacaAccessibilityService içindedir. LinkedToolbarIcons ve LinkedToolbarCapture görsel okumayı ve güncelliğini yönetir. Test için videodan yalnızca ikon satırı kırpıldı. Derlenen simge okuyucu, kaydın 24,9 ile 30,0 saniyeleri arasındaki altı ayrı karede beş simgeyi de tanıdı. Bu kontrol ekrandaki dokunmaların cihazda gerçekleştiğini göstermez. Regresyonlar farklı çözünürlükleri, açık/koyu renkleri, dolu ve seçili ikonları, kaydırmadan işlem yapmayı, yorum sınırını ve yanlış paylaşılan bağlantıyı kapsar.

Uygulamanın kaynak commit’i 72199bc7e3690c19363e5cbe1440fcec21914a4f. Dal fix/27.85-gonderi-ikonlari. Ana dala aktarım kaydı https://github.com/xbildirim1-debug/Atmaca-Next/pull/28
1081 test geçti. Bunların 10 tanesi bu sürümün yeni testleridir. Lint 0 hata ve 68 uyarı bildirdi. Her iki eski v5 şeması için geçiş testi başarılı. Fiziksel telefon bağlı değildi. Yeni sürümün canlı X üzerinde dokunma sonuçları doğrulanmadı.

Kurulum dosyası com.atmacanext.v258, sürüm 27.85 (233). Android 13 için imza, v2 ve v3 imza şemaları, sıkıştırılmış dosyaların bütünlüğü, manifest ve 16 KiB hizalama doğrulandı. APK 27.84 ile aynı yayın sertifikasını taşıyor. APK ve kaynak kodunu, test raporlarını ve bu notları içeren tam paket sohbetten indirilebilir. GitHub Releases yüklemesi bekliyor.

APK SHA-256 577ccdff876838fadc3488a173f4ea517d3929ffabe80397e3dd7ccfb3c94718
Yayın sertifikası SHA-256 0415acb3bd5f8df11c25c5e5dbca28bd98ca2aec8709782ff96656fb6bb98765

Atmaca Next 27.84 · 6 Aralık 2026

13.33 cihaz günlüğünde hesap doğrulandı, HTTPS ve yerel bağlantı istekleri iletildi. İlk deneme X ana akışında durakladı. İkinci denemenin kaydı MIUI ana ekranı ve Atmaca görüldüğünde bitiyor. Gönderilen videoda “Sana özel” akışındaki video ve alıntı kartı görünüyor. Bu kayıtta hedef gönderinin açıldığına dair kanıt yok.

Doğrulanmış hesap ana akıştayken bağlantı görevi X’in arama sekmesine dokunur. Aramayı gönderilen bağlantının numarasına sınırlar. Sonuç kartını açtıktan sonra gönderi ayrıntısındaki kalıcı bağlantıyı veya ana gönderinin paylaşım önizlemesindeki numarayı kontrol eder. Uzun videoda ana işlem satırına kadar aşağı kaydırabilir. Hedef numara doğrulandıktan sonra seçilen göreve devam eder. Arama sonuç vermediğinde bağlantıyı doğrudan X’e ileten yedek yol sınırlı olarak denenir. Son uygulamalar ekranını çağırmaz. LINK_LOOKUP arama adımını ve isteğin kabul durumunu, LINK_SCROLL kaydırma yönünü kaydeder.

Değişiklikler LinkedPostSearch, LinkedPostEngagement, LinkedFeedCard, AutomationRuntime ve AtmacaAccessibilityService dosyalarında. Android 13 testleri ana akışta kalan videoyu, aramayı, eski sorgunun ekranda kalmasını, kaydırmayı, yanlış hedefi ve MIUI geçişini kapsıyor. Toplam 1071 test geçti. Yeni sınıfta 11 test var. Lint 0 hata ve 68 uyarı bildirdi. İki eski v5 veri şeması geçiş testini geçti. Fiziksel telefon bağlı değildi. Canlı X arama sonuçları ve cihazdaki gerçek kaydırma doğrulanmadı.

Uygulama kaynak commit’i 4472fffd378ffcc8bf6d403a1fe7171db2e55a71. Çalışma dalı fix/27.84-x-gonderi-arama. Ana dala aktarım kaydı https://github.com/xbildirim1-debug/Atmaca-Next/pull/27
Kurulum dosyası com.atmacanext.v258, sürüm 27.84 (232). Android 13 için APK imzası, APK içeriği, manifest ve 16 KiB hizalama doğrulandı. 27.83 ile aynı yayın sertifikası kullanıldı. İmzalı APK ve kaynak kodu, test raporları ve notları içeren ZIP sohbetten indirilebilir. GitHub Releases yayını bekliyor.

APK SHA-256 b23e9feef9247b1ece3fbe4db6ad42eeb5e81bbdcbbe47d5e19e74dd08d99057
Yayın sertifikası SHA-256 0415acb3bd5f8df11c25c5e5dbca28bd98ca2aec8709782ff96656fb6bb98765

Atmaca Next 27.83 · 6 Aralık 2026

12.17 cihaz kaydında HTTPS ve yerel bağlantı ayrı ayrı son uygulamalar üzerinden Atmaca'yı açtı. 12.17.52'de X gönderi ayrıntısına geçti. Hedef doğrulanmadan 12.18.31'de görev durakladı. Kayıtta kaydırma isteği yok. Cihazın o andaki erişilebilirlik düğümleri kaydedilmedi.

Bağlantı görevi her iki yolu doğrudan X paketine gönderir. Gönderi ayrıntısı açılınca yazar veya kart metni eksik olsa bile ana gönderinin paylaşım satırına kadar kısa kaydırma yapılabilir. İlk hareket ekranı yerinden oynatmazsa dokunma yeri değişir. Karttan açılan gönderinin numarası doğrulanmadan etkileşim başlamaz. Yorumlar, başka pencere, ana akış ve yanlış paylaşım numarası için kontroller vardır. LINK_SCROLL, hareketin yönünü ve X pencere numarasını kaydeder.

Sürüm kodu 231. Çalışma dalı fix/27.83-x-gonderi-kaydirma. Değişiklikler MainActivity, erişilebilirlik hizmeti, AutomationRuntime, LinkedPostEngagement, LinkedFeedCard, LinkedPostViewport, ListGesture ve ilgili testlerdedir. Eski Atmaca pencere aracısı kaldırıldı. Dokuz yeni Android 13 testi dahil toplam 1060 test geçti. Lint 0 hata ve 68 uyarı bildirdi. Eski iki v5 veritabanı şemasında geçiş kontrolü başarılı. Fiziksel Android telefon, MIUI ve canlı X ile beş hesaplı çalışma doğrulanmadı.

Uygulama kaynak commit'i f1019c66911fcfd502809b3dd53db9078625be37. PR 26, https://github.com/xbildirim1-debug/Atmaca-Next/pull/26 . İmzalanan dosya bu kaynakla oluşturulan küçültülmüş release APK'dır. İmza öncesi ve sonrası APK içerikleri karşılaştırıldı. Paket com.atmacanext.v258, sürüm 27.83 (231). Android 13 imza doğrulaması, v2/v3 imzası, 16 KiB hizalama ve 27.82 sertifikasıyla eşleşme kontrol edildi. 27.82 üzerine yerinde güncelleme için aynı paket ve imza kullanılır.

APK SHA-256 c3597ff351a0decff710c67485c496835fabb43c52f1436345c8f81b5d2055b5
Yayın sertifikası SHA-256 0415acb3bd5f8df11c25c5e5dbca28bd98ca2aec8709782ff96656fb6bb98765
Yerel teslimdeki APK ile GitHub Actions test APK'sı farklı imzalar taşır. Kurulum için yayın imzalı APK'yı kullanın. APK, tam kaynak ve test raporları sohbet teslimi için hazırlandı. GitHub Releases varlıkları ayrıca yayımlanır.

# Atmaca Next 27.82 · 6 Aralık 2026

Android 13 cihaz kaydında uzun videonun altında işlem çubuğu gizli. Yaklaşık 53. saniyedeki kısa kaydırma üst başlığı ekran dışına taşıyor. Görünen sıra gönderinin saat ve görüntülenme satırı, eylem düğmeleri, Alakalı ve Alıntıları görüntüle, sabit yanıt alanı. Videoda erişilebilirlik ağacı ve çalışma günlüğü bulunmadığından önceki bekleyişin tek bir nedeni doğrulanamıyor.

Bağlantıyla açılmış gönderide üst başlık gizlenince motor aynı X penceresini ve sabit yanıt alanını kontrol eder. Uzun medyada kısa dikey sürüklemeler kullanır. Parmağı kaldırmadan kısa bir süre tutar ve sonraki adımı güncel ekrandan belirler. Gönderi zamanı görünüyorsa kaydırma mesafesi küçülür. Ayrı metin öğelerine bölünmüş saat ve tarih aynı satırda okunabilir. İşlemler ana gönderinin zaman bilgisinin hemen altına, yanıt alanının ve ilk yorumun üstüne sınırlandırılır. Başlıkta Abone ol görülen akış kartında paylaşım bağlantısı doğrulandıktan sonra tekrar başa kaydırmak gerekmez. Uygulama gerçek görünür Takip et düğmesini önceki sırayla işler. Bağlantı görevinde ekran ağacı tıklanacak düğmeyi bulmak için ikinci kez dolaşılmaz.

Kaynak commit'i 9902a6066fc4b9e80e39028271249492b91bd361. Kaynak dalı fix/27.82-gonderi-kaydirma. Değişen akış LinkedPostEngagement, LinkedPostViewport, ListGesture ve ilgili erişilebilirlik çağrıları. Yeni regresyonlar uzun video, başlığın gizlenmesi, kaydırma bitişi, kısmen örtülü düğmeler, bölünmüş zaman satırı ve yorum sınırını kapsar.

Uygulama com.atmacanext.v258 sürüm 27.82 (230). 1058 birim testi geçti, 11 yeni test. Lint hata sayısı 0, uyarı sayısı 63. İki tarihi v5 şeması için geçiş testi başarılı. APK 27.81 ile aynı yayın sertifikasına sahiptir. Android 13 için APK imzası, v2/v3 şemaları, manifest ve 16 KiB hizalama doğrulandı. Bu sürüm fiziksel telefonda canlı X ile denenmedi. Telefonda işlem süresi ölçülmedi. İmzalı dosyalar sohbet teslimi için hazırlandı.

APK SHA-256 ed7b574edf6468b0c0608c8a1da5b83eb7d6540430a8989a39ab7535fc7c7822
Yayın sertifikası SHA-256 0415acb3bd5f8df11c25c5e5dbca28bd98ca2aec8709782ff96656fb6bb98765

# Atmaca Next 27.81 · Yeni imza · 6 Aralık 2026

Kullanıcının isteğiyle sürüm 27.81 için yeni bir Android uygulama imza anahtarı oluşturuldu. Mevcut 27.80 ve kullanıcı tarafından sağlanan 27.73 APK aynı eski sertifikaya sahip. Yeni APK'nın paket adı com.atmacanext.v258 ve sürüm kodu 229. Kurulu 27.80 bu APK'yı yerinde güncelleme olarak kabul etmez. Eski kurulum kaldırılırsa Atmaca'nın yerel görevleri ve ayarları silinir.

APK SHA-256: 8ccfd7a8810b987ad0eac0bc55d5ad1f47330f9c039090799d76341dd01c4938
Yeni yayın sertifikasının SHA-256 değeri: 0415acb3bd5f8df11c25c5e5dbca28bd98ca2aec8709782ff96656fb6bb98765
Önceki yayın sertifikasının SHA-256 değeri: b52d8a15d0dbeb9e16ee7629aa44c026a991c4b8374eaf61134d1556f0da21fa

APK, fd1fe9812406908a606651ddc63db94828fde32e uygulama kodunun test edilmiş release çıktısının imzalanmasıyla hazırlandı. İmzalamadan önce mevcut olan bütün APK girdileri bayt düzeyinde karşılaştırıldı. Android 13 için imza, v2/v3 şemaları, paket kimliği ve 16 KiB hizalama doğrulandı. 1.047 testin sonuçları pakette yer alıyor. Fiziksel telefon ve canlı X testi bekliyor. Gönderi kartını açma ve numarasını doğrulama düzeltmesi bu sürümdedir.

Sonraki sürümlerde aynı sertifika için özel imza yedeği ve parolası ayrı saklanır. İmza deposu türü PKCS12, anahtar takma adı atmaca-next-2026. Bu iki özel dosya kullanıcıya ayrı teslim edilir.

# Atmaca Next 27.81 · 5 Aralık 2026

Android 13 kaydında Atmaca 23.21.47'de HTTPS, 23.21.55'te yerel gönderi bağlantısını ön plandaki penceresinden açtı. X iki isteğin ardından ana akış gösterdi. Ekran görüntüsünde gönderi numarası görünmüyor. 23.22.05'te ekran kapandı ve görev durakladı.

27.81, X bağlantıyı ana akışta açarsa görünür kartın metnine dokunarak ayrıntıya geçer. Yazarlı bağlantılarda görünür kullanıcı adı veya kısaltılmış kullanıcı adı dikkate alınır. Yazarsız bağlantılarda açık gönderi numarası veya tek aday aranır. Karttan gelindiğinde gönderi numarası, kart veya ayrıntıdaki kalıcı bağlantıdan ya da ana gönderinin paylaşım önizlemesinden doğrulanır. Kart metni ayrıntıyla karşılaştırılır. Aynı yazardan farklı gönderi, belirsiz kart veya okunamayan numara üzerinde etkileşim başlatılmaz. Uzun medyada ana gönderinin araç çubuğu için sınırlı kaydırma yapılır. Paylaşım önizlemesindeki bağlantı yalnızca okunur. İkinci bağlantı isteği kart açılırken bekler. Takip, kaydetme, beğeni ve yeniden gönderme akışı doğrulamadan sonra devam eder.

Kaynak ve test commit'i fd1fe9812406908a606651ddc63db94828fde32e. Dal fix/27.81-akis-gonderisi, [PR 23](https://github.com/xbildirim1-debug/Atmaca-Next/pull/23). Değişen ana sınıflar LinkedPostEngagement, LinkedFeedCard, FeedRowEvidence, AutomationRuntime, AtmacaAccessibilityService ve ListGesture.

Paket com.atmacanext.v258, sürüm kodu 229. 1047 birim testi geçti. Bunlardan 10'u yeni kart akışını kapsıyor. Lint hata sayısı sıfır, uyarı sayısı 63. Her iki eski v5 şeması için geçiş kontrolü geçti. Fiziksel telefonda canlı X testi bekliyor.

Kaynak, raporlar ve imzaya hazır release APK sohbet teslim paketindedir. APK SHA-256 56a8d2fc6381b97f3a588d2a45a87bac0fccd511af27c1d4ab14cb4393eb6b7c. ZIP bütünlüğü, manifest ve 16 KiB hizalama doğrulandı. Bu APK imzasızdır. Telefonda 27.80 üzerine güncelleme kurulabilmesi için orijinal imza anahtarı gerekir. Erişilebilen 27.80 APK ve kaynak paketi bu özel anahtarı içermiyor. GitHub Actions debug APK'sı ayrı test imzası kullanır. İmzalı güncelleme ve GitHub Releases yayını bekliyor.

# Atmaca Next 27.80 · 5 Aralık 2026

22.56 ve 22.57 günlüklerinde hesap menüsü kapanıp ana akış doğrulandığı halde iki bağlantı isteğinden sonra gönderiye varış kaydı bulunmuyor. 13 saniyelik ikinci deneme videosunda menü kapandıktan sonra son kareye kadar aynı X ana akışı görünüyor. Günlükte X ön plandan çıktığında henüz gönderi eylemi başlamamışken motor işlem sonucunu kaybettiğini bildiriyordu. Telefonda Android'in önceki iki isteği neden göstermediği belirlenemedi.

27.80'de görev hesabı doğrulanıp menü kapandığında Atmaca'nın odaklanmış ana penceresi, X paketine standart Android ACTION_VIEW isteğiyle paylaşılan HTTPS bağlantısını gönderir. Bu istek etkinlik bağlamından, görev yığınını yeniden düzenleyen bayraklar eklenmeden gönderilir. Önceki uygulama çağrılarıyla karışmaması için eski dönüş denemeleri istek gönderilince durur. Aynı odak veya yaşam döngüsü olayı ikinci kez bağlantı açmaz. Oturum iptal edilir veya değiştirilirse bekleyen istek geçersizleşir.

Açılış süresi gerçek ön plan çağrısından sonra başlar. X ana akışta kalırsa ya da Atmaca hâlâ öndeyse aynı gönderi için en fazla bir yerel bağlantı denemesi yapılır. Başka bir uygulamadaki geçiş ekranına dokunulmaz. İstek kabulü, hedefe ulaşma ve gönderideki etkileşim ayrı izlenir. Takip, kaydet, beğen ve yeniden gönder akışına hedefin gönderi başlığı ve yazar bilgisi okununca geçilir. X görünür gönderi numarası sunduğunda o da kontrol edilir. LINK_OPEN günlüğünde çağrının odaklanmış pencereden yapıldığı, bağlantı yolu ve X dışındaki ön plan paketi görülebilir. Yeni izin veya sürekli çalışan servis eklenmedi.

Kaynak ve test commit'i 5f3d796ccdc5fc16c0792c3b5f340b1a66dd2fa4. Dal fix/27.80-gonderi-acilisi, PR 22 (https://github.com/xbildirim1-debug/Atmaca-Next/pull/22). Değişen uygulama kodu MainActivity, ForegroundPostOpener, LinkedPostEngagement, AutomationRuntime ve AtmacaAccessibilityService. Android 13 için Robolectric testleri, gönderi regresyonları ve teslim işlemindeki sürüm bilgileri güncellendi.

Paket com.atmacanext.v258, sürüm kodu 228. 1037 test geçti. Lint hata sayısı sıfır, 58 uyarı. İki eski v5 şemasının geçişi doğrulandı. İmza önceki sürümle aynı. v2 doğrulaması ve 16 KiB hizalama testi geçti. APK SHA-256 a3df0c7b9d22ec592f0f17313bcf92338921e038bea9cf5f7f803fab0551d7ae. Android 13 açılış testleri benzetim ortamında yapıldı. 27.80 henüz fiziksel telefonda, canlı X uygulaması ve beş hesapla denenmedi. İmzalı paket sohbet teslimi içindir. GitHub Releases varlık yayını için önceki yayın kısıtı sürüyor.

# Atmaca Next 27.79 · 5 Aralık 2026

5 Aralık 19.49 çalıştırmasının 33 saniyelik Android kaydında, yaklaşık yedinci saniyede açılan X hesap menüsü kaydın sonuna kadar görünür. Günlükte menüden hem yerel hem de HTTPS bağlantısı için Android'in başlatma isteğini kabul ettiği görülür. Gönderi açılmadan görev zaman aşımına uğramıştır.

27.79, doğrulanan hesabın açık menüsünü Android geri eylemiyle kapatır. Her kapatma öncesi açık X penceresindeki hesap adı ve menü tekrar okunur. Bağlantı gönderilmeden önce ana sayfanın veya aynı hesabın doğrulanmış kendi profilinin aynı pencerede en az 300 milisaniye arayla iki okumada görünmesi gerekir. Menü açık kalırsa en fazla iki kapatma denemesi yapılır. Gönderi açma için ayrılan süre ilk bağlantı isteğiyle başlar. Menü kapanırken HTTPS denemesi tüketilmez. Hesap değişirse veya kısıtlama görünürse etkileşim durur. LINK_OPEN günlüğünde menüyü kapatma isteği, doğrulanan çıkış ekranı ve kullanılan gönderi bağlantısı ayrı izlenebilir.

AutomationRuntime, LinkedPostEngagement ve AtmacaAccessibilityService güncellendi. Gönderi bağlantısı X uygulamasına yönlendirilirken projedeki profil açılışında kullanılan Android etkinlik bayrakları uygulanır. LinkedPostDrawer27_79Test ile menüde kalma, yanlış hesap, pencere geçişi, yeniden açılan menü, gönderiye erken dokunma, doğru profil ve sıralı açılış davranışları sınandı. Önceki gönderi işlem testleri yeni açılış aşamasıyla birlikte çalıştırıldı.

Kaynak ve test commit'i 9fd5827646d09e57552ee3b61908c1fe842d5963. Çalışma dalı fix/27.79-gonderi-gecisi. GitHub PR 21 (https://github.com/xbildirim1-debug/Atmaca-Next/pull/21). CI paket adı ve teslim doğrulaması yeni sürüme uyarlandı.

Android paketi com.atmacanext.v258, sürüm kodu 227. 1030 birim testi geçti. Hata, başarısız veya atlanan test yok. Lint hata sayısı sıfır, uyarı sayısı 62. İki eski v5 veritabanı şemasının geçişi doğrulandı. APK önceki sürümle aynı sertifikayla imzalandı. v2 imzası ve 16 KiB hizalama doğrulandı. APK SHA-256 2b8ef906c2fe87904bddb9e48eb5de58e943655fb13053eb2c616532720f6b50. Fiziksel Android cihazda 27.79 ile canlı X testi ve GitHub Releases yayını bekliyor. İmzalı APK ve kaynakları içeren tam ZIP sohbetten teslim edilir.


# Atmaca Next 27.78 · 5 Aralık 2026

Kullanıcının 50 saniyelik Android ekran kaydında yeni gönderi görevi beş hesap için doğru bağlantıyla kaydediliyor. Yaklaşık 27. saniyede seçilen hesap menüde görünüyor. 28. saniyede açılan kendi profili kaydın sonuna kadar ekranda kalıyor. Kullanıcının gönderdiği metin log 17.13 ve 17.39'daki VERIFIED_FOLLOW oturumlarını gösteriyor. Videodaki 19.30 çalıştırmasına ait LINK_OPEN kaydı elimizde yok. Android'in ilk isteği alıp almadığı videodan belirlenemiyor.

27.77, gönderi görevi için menüde eşleşen hesabın kendi profilini ayrıca açıyor ve tek HTTPS isteği gönderiyordu. 27.78'de Profil satırının üstündeki görünür, tek @kullanıcı adı görev hesabıyla eşleştiğinde X'in hesap menüsünden gönderiye geçilir. Menü başlığı okunamıyorsa mevcut hesap doğrulaması sürer. Gönderi numarasını taşıyan Android bağlantısı com.twitter.android paketine ACTION_VIEW ile iletilir. Ekranda hedefin başlığı ve yazar bilgisi izlenir. X sunarsa gönderinin erişilebilir bağlantısındaki numara da karşılaştırılır. Android ilk isteği reddederse hemen, kabul ettikten sonra hedef yaklaşık dört saniye içinde görünmezse uygun X yüzeyinde bir kez HTTPS yolu denenir. Hedefteki işlem başladıktan sonra link tekrar açılmaz. Giriş engeli veya X limit uyarısında işlem durur. LINK_OPEN ve FLOW kayıtları seçilen hesap, gönderi numarası, yöntem, son ekran ve hedefe varışın ayırt edilmesini sağlar.

GitHub'da incelenen Android kaynak örnekleri
Connect-Android ActionAlertRouter.java — https://github.com/Bernie-2016/Connect-Android/blob/53e318f6b5b56863c579d019685a06245c508d4e/app/src/main/java/com/berniesanders/connect/route/ActionAlertRouter.java
Hromadske GcmIntentService.java — https://github.com/chebTS/hromadske/blob/e9ada3c22a751425b6cd6dc41225b83cfee2dc10/Android/App/src/tv/hromadske/app/gcm/GcmIntentService.java

Kaynak ve test commit'i cd8e9a54a744bad85e0a3c5bcb71c2bdedc92e64. Ana dala aktarım fix/27.78-hedef-gonderi dalı ve PR 20 aracılığıyla izlenir (https://github.com/xbildirim1-debug/Atmaca-Next/pull/20). Değişen kaynaklar PostLink, AccountSwitcherInspector, AtmacaAccessibilityService, AutomationRuntime ve LinkedPostEngagement. LinkedPostLaunch27_78Test, Android sürüm bilgileri, CI paket adları ve teslim denetimi güncellendi.

Android paketi com.atmacanext.v258, sürüm kodu 226. 1021 birim testi geçti. Yeni sekiz test Android URL'sini, menüdeki hesap kimliğini, açık kalan profili, iki açılış yolunu, işlem sonrası yinelenmeyi ve hata durumlarını sınar. Lint hata sayısı sıfır, uyarı sayısı 62. İki eski v5 veritabanı şemasının geçişi doğrulandı. APK imzası 27.77 ile aynı. v2 imzası ve 16 KiB hizalama doğrulandı. APK SHA-256 6af5ba35565a578b6c1ec518a0d3daba06cb5cdf6483c462845d518c55579f64. Fiziksel telefonda 27.78 ile canlı X denemesi bekliyor. İmzalı APK ve tam paket sohbetten teslim edilir. GitHub Releases üzerinde ayrıca yayımlama yetkisi bekliyor.


# Atmaca Next 27.77 · 5 Aralık 2026

Yeni görev oluştururken Takip, Etkileşim ve Tweet kategorileri sunulur. Eski kayıtlar görev listesinden yönetilebilir. Etkileşim için hesapları seçip bir X gönderi bağlantısı girmek yeterlidir. Her hesap aynı gönderiyi bir kez açar. Yeni etkileşim görevinde limit, tekrar ve dakika aralığı girişi kaldırıldı.

X’in Android paylaşım menüsünde kopyalanan x.com ve twitter.com gönderi URL’leri desteklenir. Paylaşım parametreleri kaldırılır ve gönderi numarası korunur. Doğrulanan hesapta Android ACTION_VIEW ile X paketi açılır. Başlıktaki Takip et varsa seçilir. Ardından ana gönderi için kaydetme, beğenme ve yeniden gönderme sırasıyla değerlendirilir. Açılan alt menüde Yeniden gönder seçilir. İşlem satırı görünmezse yaklaşık ekranın beşte biri kadar, 490 ms süren kaydırmalar yapılır. Ekran değişmezse, hedef veya işlem sonucu doğrulanamazsa görev duraklar. Zaten etkin bir işlemin geri alınmasını önlemek için erişilebilirlik durumları kontrol edilir.

Kaynak ve test commit’i 4defcc1e714def9504ead0d31127da6fba5635d7. Ana dala aktarım fix/27.77-link-etkilesim dalı ve PR 19 ile izlenir (https://github.com/xbildirim1-debug/Atmaca-Next/pull/19). Görev kataloğu ve formu TasksScreen, görev türü ve sıra desteği Models ve TaskQueuePlanner içinde güncellendi. PostLink, LinkedPostEngagement, AutomationRuntime, TweetEngagementEvidence ve ListGesture hedef bağlantısını, işlem sırasını ve kaydırmayı yönetir. LinkedPost27_77Test, görev türü regresyon testleri, Android sürüm bilgisi, CI paket adları ve teslim denetimi güncellendi.

Android paketi com.atmacanext.v258, sürüm kodu 225. 1013 birim testi geçti. Yeni gönderi akışına özgü 10 test var. Lint hata sayısı sıfır, uyarı sayısı 61. İki eski v5 veritabanı şemasının geçişi doğrulandı. APK imzası 27.76 ile aynı. v2 imzası ve 16 KiB hizalama doğrulandı. APK SHA-256 85b395c3a3ed6732ec5e23bf1335b4d73c2e676b21f7d259e184f89d32410732. Fiziksel telefonda canlı X denemesi bekliyor. X sürümünün erişilebilirlik ağacında gönderi başlığı, düğmeler veya tarih/görüntüleme satırı okunamazsa işlem doğrulanamaz. GitHub Releases dağıtımı için ayrı yayın oturumu gerekiyor.


# Atmaca Next 27.76 · 5 Aralık 2026

Kullanıcı 27.75’te onaylı takip akışının çalıştığını doğruladı. Bu sürümde ana sayfadaki hedef kartı yuvarlak istatistiklerin hemen altında. Varsayılan kapsam tüm kayıtlı hesaplar. Karttaki seçim yalnız hedef görünümünü filtreler. Hesap başına ayarlanan hedefler her dönem için toplanır. Beş hesabın her birinin günlük hedefi 300 olduğunda toplam hedef günlük 1.500, haftalık 10.500 ve Aralık ayında 46.500 olur. Sıfıra ayarlanan hedef ilgili dönemde hesaba katılmaz.

Günlük, haftalık ve aylık satırlar net kazanımı, hedefi, doluluk yüzdesini ve kalan adedi gösterir. Hedefe ulaşıldığında yeşil tik görünür. Takipçi kaybı hedefe kalan mesafeyi artırır. Eksik taramada yalnız ölçülen kısmın yüzdesi ve ölçülen hesap sayısı gösterilir. Kesin kalan değer ve tamamlanma işareti tüm katılan hesaplar ölçülünce gösterilir. Tweet hedefleri kendi yerel tweet sayaçlarını kullanır.

Ekran okuma için ilk başarılı sistem onayı hatırlanır. Hesap taraması sonraki geçici bağlantı kesilmelerinde Android izin ekranına yönlendirmez. Android ayarındaki hizmet durumu ve çalışan bağlantı ayrı izlenir. Uygulama ön plandayken ayar değişiklikleri dinlenir. Önceki yarım saniyelik izin sorgulama döngüsü kaldırıldı. Yeni bir görevde izin açıksa bağlantı beklenir. Bu bekleme ekranı açık tutmaz. Android bağlandığında ekran ve kilit durumu yeniden kontrol edilir. Kullanıcının durdurduğu veya atladığı bekleyen görev bağlantı gelince başlatılmaz. İzin sistem ayarlarından kaldırılırsa yeniden açma kullanıcıya aittir.

Kaynak ve test commit’i 93099d9b3d661b647bca3f02665679bccb66c5d9. Ana dala aktarım fix/27.76-hedef-erisim dalından PR 18 üzerinden izlenir (https://github.com/xbildirim1-debug/Atmaca-Next/pull/18). Kart ve toplam hesaplama AccountGoalChart, AccountGoals ve DashboardScreen26_42 içinde. İlk izin ve bağlantı durumu MainActivity, AccessibilityServiceState, DeviceReadiness, AtmacaAccessibilityService, TaskOrchestrator ve hesap/ayar ekranlarında ele alındı. Derleme sürümü, CI dosya adları ve teslim denetimi güncellendi.

Android paketi com.atmacanext.v258, sürüm kodu 224. 1.003 birim testi geçti, sekiz yeni test dahil. Başarısız, hatalı veya atlanan test yok. Lint kritik hata ve hata sayısı sıfır, uyarı sayısı 61. İki eski SQLite v5 şemasının geçişi doğrulandı. APK, 27.75 ile aynı sertifikayı taşıyor. v2 imzası, 16 KiB hizalama ve APK içeriği doğrulandı. APK SHA-256 6ce5b4f97d058eba276685e967cc7a4cf3f94320bccbecbebf626c7ecca5c7bd. Yeni arayüz ve Android’in hizmete yeniden bağlanması fiziksel telefonda doğrulanmadı. GitHub Releases varlık yüklemesi ayrı yayın oturumu bekliyor.

# Atmaca Next 27.75 · 5 Aralık 2026

Beş hesaplı toplu görevde, dördüncü hesap açık onaylanmış takipçiler listesinde görünür Takip et düğmelerini kaydırarak geçti ve başka profiller açtı. Video davranışı gösteriyor. Paylaşılan 13.44–13.48 kayıtları hesap taraması ve tek görevli farklı bir başlatmayı içeriyor. Dördüncü hesabın erişilebilirlik ağacı kaydedilmemiş.

Onaylı takip artık düğme ile kullanıcıyı aynı görünür satırda eşleştiriyor. Düğme sağda ve kullanıcı adı alt satırdaysa da tanınabiliyor. Satırın tamamı profil açabileceği için yalnız düğmenin kendi sınırına dokunuluyor. Bekleyen istek, geri takip ve zaten takip edilen durumlar ayrı okunuyor. Görev ancak karşılık gelen kişinin sonucu doğrulandığında sayacı artırıyor. Bilinen bir takip geri alınırsa önceki hesap sağlığı denetimi çalışıyor.

Görünür bir düğmenin sahibi belirsizse motor aynı sayfayı tekrar okuyor. Dört saniye boyunca çözülemeyen satır veya yedi saniyede doğrulanamayan dokunma sonrasında ilerleme korunarak görev duraklatılıyor. Kaynak değişimi için açıkça boş bir liste veya uygun hedef görülmeden ardışık iki yerinde kalan kaydırma gerekiyor. Android’in kabul ettiği her kaydırmadan sonra en az 750 ms bekleniyor. Başka profil seçmeden önce liste bir kez daha okunuyor. Doğrulanamayan sekme geçişi liste sonu sayılmıyor. Ek ağ servisi veya arka plan taraması eklenmedi.

Uygulama ve test kaynağı 820959e5fbb694d643c2a0b05a70bd61814ac87d. Çalışma dalı fix/27.75-onayli-liste. Ana dala aktarım PR 17 üzerinden izlenir (https://github.com/xbildirim1-debug/Atmaca-Next/pull/17). AutomationRuntime, NonFollowerFollowingInspector ve yeni VerifiedListFrame takip akışını yürütür. VerifiedList27_75Test satır eşleştirme, hesap sağlığı, kararsız ekran ve kaynak değişim kararlarını kapsar. Derleme sürümü, CI paket isimleri ve teslim kontrolü güncellendi.

Android paketi com.atmacanext.v258, sürüm kodu 223. 995 birim testi geçti, 13 yeni test dahil. Başarısız, hatalı veya atlanan test yok. Lint kritik hata ve hata sayısı sıfır, uyarı sayısı 59. SQLite v5 için iki şema geçişi doğrulandı. APK önceki 27.74 ile aynı sertifikayı taşıyor, v2 imzası ve 16 KiB hizalaması doğrulandı. APK SHA-256 d25d63d897201f73f0b3d66467b17e26e5d60e8a165da61e78d9ea8f115c5bf9. Güncelleme APK’sı ve tam paket sohbet teslimi için hazırlandı. GitHub Releases dosya yüklemesi ayrı yayın oturumu bekliyor. 27.75 fiziksel Android cihazda ve beş canlı X hesabında test edilmedi.

# Atmaca Next 27.74 · 5 Aralık 2026

Paket com.atmacanext.v258, versionCode 222. Kaynak ve test commit’i 2cc922bc0d760404c4df88aaf0e8133c57614590. Çalışma dalı feature/27.74-takipci-hedefleri. Ana dal için PR 16 https://github.com/xbildirim1-debug/Atmaca-Next/pull/16

Onaylı takip. Bir kişinin Takip ediliyor düğmesi aynı hesapta yeniden Takip et veya Geri takip et olarak görünürse motor yeni takip göndermeyi bekletir. Aynı kişinin erişilebilir düğmesi ikinci okumada, en az yarım saniye sonra hâlâ o durumdaysa o hesap için kuyruktaki onaylı takip işleri atlanır. Diğer işlemler ve hesaplar sırada kalır. Bildirimler ekranına hesap ve hedef kullanıcı adıyla kayıt eklenir. Android izni ve kanal açıksa telefonda da bildirim gösterilir. Kalan işler Atmaca’ya dönüş doğrulandıktan sonra sürer. Dönüş doğrulanamazsa kuyruk duraklatılır. Görevde görülen önceki takipler ve her hesabın Atmaca ile doğrulanan son 512 takibi yerel olarak kontrol edilir. Atmaca ile takipten çıkılan kayıt silinir. 220 ms sonunda koşulsuz başarı sayan yol kaldırıldı. Bekleyen istek ayrı ele alınır. Bu denetim ek X sayfası açmaz.

Hedefler. Mevcut ve yeni her hesap günlük 300 net takipçiyle başlar. Ayarlar’da günlük değer hesap bazında değiştirilebilir veya sıfırla kapatılabilir. Hafta pazartesi başlar ve yedi gün üzerinden hesaplanır. Ay hedefi günlük değer çarpı takvimdeki ay uzunluğudur. Aralık 2026 için 9.300, haftalık 2.100. Ana sayfada tamamlanan dönemin yanında ve günlük takipçi hedefine ulaşan hesabın yanında yeşil tik gösterilir. X’in üç aylık görüntülenme ve etkileşim oranı kartı, veri okuyucusu ve tarama adımı kaldırıldı. Hedefler mevcut takipçi ölçümlerini ve yerel etkinlik kayıtlarını kullanıyor.

AccountSyncController, AccountGoals, ActivityStats ve ana sayfa ile hedef ayarları güncellendi. Takip doğrulaması AutomationRuntime, VerifiedFollowHealth, NonFollowerFollowingInspector ve VerifiedFollowPolicy içinde. TaskOrchestrator ve TaskQueuePlanner atlanan işlerin kapsamını ve uygulamaya dönüşü yürütür. AutomationNotification Android uyarısını gösterir. Testler aynı kimlik, komşu satır, geciken geri dönüş, kararsız düğme, hesaplar arası ayrım, takipten çıkış, kuyruk kapsamı, ay uzunluğu ve hedef eşiklerini kapsar.

Kullanıcı 27.73 hesap geçişinin cihazda çalıştığını bildirdi. 27.74 fiziksel Android/X üzerinde denenmedi. Birim testlerinin 982 adedi geçti, başarısız, hatalı veya atlanan test yok. Lint hata ve kritik hata sayısı sıfır. İki eski SQLite şemasının geçiş denetimi geçti. APK imzası 27.73 ile aynı. APK SHA-256 45c1fe311b686d84dc404a1ad4f14ed6e2217adc04766e4f2653de74ab7f85ea. GitHub Releases varlık yüklemesi için ayrı oturum gerekir.

# Atmaca Next 27.73 · 5 Aralık 2026

Paket com.atmacanext.v258, versionCode 221. Uygulama ve test kaynağı d496302efd6b797e1aef92e33cf66fc811d522de. Çalışma dalı fix/27.73-hesap-secici. Ana dal için PR 15 https://github.com/xbildirim1-debug/Atmaca-Next/pull/15

5 Aralık 13.05 kaydında X, beş satırlı Hesaplar penceresini açtı. 27.72 pencereyi UNKNOWN_DIALOG olarak işledi. İki kapatma girişiminden sonra tarama hesap kaydetmeden sona erdi.

ScreenDetector, PopupClassifier ve XUiVocabulary artık hesap listesini başlık, hesap satırları ve alt eylemle tanıyor. AccountSheetEvidence, AccountSwitcherInspector, AccountRowSelectionEvidence ve XNavigator aynı kullanıcı adı kurallarını kullanıyor. Tarama ile hedef seçimi görünür pencere içindeki satırlara bakıyor. Kullanıcı adı bir satırda adla birlikte sunulabiliyor. Çekmecedeki aynı kullanıcı adı seçim hedefi sayılmıyor. AccountSyncController tanımlanamayan hesap penceresinde satırların yüklenmesini sınırlı süre bekliyor ve doğrulayamadığında nedeni bildiriyor. Üstte gerçek bir uyarı olduğunda Türkçe “İptal” düğmesi tanınıyor. Tarama mevcut erişilebilirlik verisini kullanıyor.

AccountSheet27_73Test içinde altı regresyon testi eklendi. build.gradle.kts ve android-build.yml sürümü güncellendi. verify_delivery.py yeni test grubunu teslim koşuluna ekledi. Birim testleri 975 geçti. Hata, başarısız veya atlanan test yok. Lint kritik hata ve hata sayısı sıfır. İki eski SQLite şemasından geçiş kontrolü geçti. APK imzası 27.72 ile eşleşti. SHA-256 64b75d18b61d96301f27b51731ac79899f6c9bd9cb49d66f098d4bb79409a8d8. Android/X üzerinde yeni sürümle fiziksel cihaz testi yapılmadı. Yerel derlemeden alınan APK ve tam paketin GitHub Releases yayını doğrulanmadı.

# Atmaca Next 27.72 · 5 Aralık 2026

Paket com.atmacanext.v258, versionCode 220. Temel 27.71’in son GitHub kaydı 1050256af8ffad7141f8360b1c5f2a86a8210ee6. Uygulama ve test kaynağı bf1b8966f9651a33148d03580c34c427e54b4184. Çalışma dalı feature/27.72-account-pools-analytics. Ana dal için PR 14: https://github.com/xbildirim1-debug/Atmaca-Next/pull/14

- Hesaplar > Tara, X oturumunu doğruladıktan sonra o hesabın takipçi/takip edilen sayılarını kaydeder. X analiz ekranında üç ay veya 90 gün seçilebiliyorsa görüntülenme ve etkileşim oranını alır. Uygulama dönem seçimini ve iki değeri doğrulamadan kaydetmez. Analiz adımı hesap başına en çok dokuz saniye sürer. Okuma başarısızsa tarama devam eder ve ana sayfa son başarılı ölçümün tarihini gösterir.
- Ayarlar > Hesap ayarları bölümünde her hesabın konsepti, Gemini üretimi, elle ekleme ve TXT içe aktarma ayrı çalışır. Eski ortak havuz açık bir seçimle istenen hesaba kopyalanabilir. Aynı tweetler aynı hesaba ikinci kez eklenmez. Gemini için kayıtlı API anahtarı gerekir. Üretim kullanıcı isteğiyle başlar, tamamlanan her parti ilgili hesaba yazılır.
- Tweet görevi manuel metin veya seçilen hesabın havuzunu kullanır. Gönderim onayı ya da yeni, aynı hesap ve metinle eşleşen gönderi görüldüğünde sıra ilerler. X doğrulaması alınamazsa görev bunu belirtir ve sıra korunur.
- Ayarlar > Hedefler bölümünde net takipçi kazanımı ve Atmaca ile atılan tweet için ayrı değerler kaydedilir. Hafta pazartesi, ay ayın birinde başlar. Boş hafta/ay alanı, günlük hedef çarpı dönemin takvim günü sayısını kullanır. Ayrı değer verilirse o geçerlidir. İlk takipçi ölçümü başlangıçtır. Hedefler ve ilerleme hesabı telefonda tutulur. Grafik ve analiz seçimi X oturumunu değiştirmez.
- Yorum, Yorum Alıntısı, Yorumcu takip etme ve Retweetçi takip etme yeni görevlerden ve yürütmeden çıkarıldı. Önceki kurulumların bu türdeki kayıtları kuyrukta başlatılmaz. Onaylı kullanıcı takibi ve gönderi paylaşımı kullanılabilir.
- Hedefler ve grafikler ek ağ isteği üretmez. Boştaki çoklu görev denetimi kuyruk olayını bekler. Bir tweet gönderildiğinde havuz sırası ayrı küçük kayda yazılır. Uygulama geçmişi eklemeli yazılır ve okuma sonucu veri değişene kadar tekrar kullanılır.

Yerel derleme ve teslim denetimi: 969 birim testi geçti. İki tarihsel SQLite 5→6 geçişi doğrulandı. APK önceki 27.71 ile aynı sertifikayı kullanır (SHA-256 b52d8a15d0dbeb9e16ee7629aa44c026a991c4b8374eaf61134d1556f0da21fa). Fiziksel Android/X, canlı Gemini ve pil tüketimi ölçümü yapılmadı. APK SHA-256 7f65db52e4eb26880543821891c740fe720a8416f35233a66da8ac4be452f9c9. Test raporları, imza ve manifest tam pakette yer alır.

27.71 TESLİM VE GERÇEK DOĞRULAMA — 16 Ekim2026
Yeni görev: Hesaplar Arası Etkileşim. Kullanım: Görevler > + > Hesaplar Arası Etkileşim > en az2hesap seç > döngü/aralık > Oluştur > Görevi Başlat.
Her hesap seçili diğer hesapların en yeni özgün tweetinde beğeni + yeniden gönder + kaydet durumlarını kontrol eder. Kendi hesabı atlanır.5hesapta20hedef/60işlem kontrolü/tur.
RT düğmesinden sonra ekrandaki Yeniden gönder/Alıntı alt menüsünde yalnız Yeniden gönder seçilir. Yapılmış işlem tekrar tıklanıp geri alınmaz. Her hedef ancak üç durum da X üzerinde doğrulanınca ilerler.
Seçili tweet görevlerinin tüm hesaplarda paylaşımı, hesaplar arası etkileşimden önce yapılır. Hesaplar tek kuyrukta sırayla doğrulanır. Döngü1–100,aralık1–1440dk; varsayılan1tur/5dk.
Eski beğeni/RT/kaydet görevlerinde görünür ana tweet düğme satırı ve hedef yazar kontrolü kullanılır. Alıntı etiketi menü tanımaya eklendi. Yanıtların düğmeleri ana gönderinin başarısı sayılmaz.
Bu program görevi Gemini gerektirmez. Önceki Pilot yerel/Gemini ayrımı, kota kuralları ve X sınırında duraklatma korunur.
Hız ayarı yeni akışın profil/kaydırma oturma beklemesini yeniden kısaltmaz; gerçek zaman son tarihiyle ekran hareketi beklenir.
Room6 ve uygulama kimliği korundu; hesaplar/havuzlar silinmedi.
Doğrulanamayan yazar/zaman/metin, salt medya gönderisi veya tarama sınırında özgün gönderi bulunamaması başarı sayılmaz; görev duraklatılır. Ekran görüntüleri erişilebilirlik düğüm dökümü değildir.

Uygulama kaynağı: f328e866695ff77080756df703ef059861c168f4
Dal: fix/27.71-account-engagement; aynı kaynak mevcut taslak PR13 dalında.
PR: https://github.com/xbildirim1-debug/Atmaca-Next/pull/13
Başarılı CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/38855256496
CI checkout: 279dbd13b901c58d85fa1ba9980048dc3a74796e; kaynak ZIP'indeki 514 dosya Git blob düzeyinde eşleşti.
964test geçti;55yeni regresyon;0başarısız/hata/atlanan.
Lint: {"Fatal": 0, "Error": 0, "Warning": 61, "Information": 0, "Hint": 8}
İki tarihsel SQLite5→6 veri koruma kontrolü geçti.
Paket com.atmacanext.v258,27.71/219,min26/target36,Room6.
APK SHA256: 267b03aa2123d612dd13dcb56daa11321027eab1aec8bc3f7d41f7ca75e0c2b9
İmza SHA256: b52d8a15d0dbeb9e16ee7629aa44c026a991c4b8374eaf61134d1556f0da21fa
Eski b52d8a15… anahtarıyla güncelleme APK'sı. Mevcut uygulama kaldırılmadan kurulabilir.
v2/v3,CRC,16KiB hizalama ve imza dışındaki tüm APK girdilerinin CI ile eşleşmesi doğrulandı.
BUILD_VERIFICATION.json ham CI APK'sını, UPDATE_VERIFICATION.json kurulum APK'sını açıklar.
Yeni sürüm fiziksel Android/X/tablette ve canlı Gemini anahtarıyla denenmedi; otomatik etkileşimler gerçek hesaplarda çalıştırılmadı.
Kaynak/test/raporlar çalışma dalı ve taslak PR'de. Önceki otomatik onay reddi nedeniyle main ve Releases değiştirilmedi; main f5a96f973170cad6933a50be2bf772fd5218d762 üzerinde.
Özel anahtarlar kaynak/pakette yoktur. İç kaynak ZIP'i test edilen checkout'un değiştirilmemiş arşividir; bu dış son teslim kaydı içerideki derleme öncesi hazırlık notlarından daha günceldir.

--- Uygulama değişiklikleri ve tarihsel notlar ---

# Atmaca Next 27.71 — Hesaplar arası etkileşim

16 Ekim2026. Temel:27.70 son teslim dalı039daa0ff6c07facd4c4fd5fb39d9f57e2a627b4.
Paket com.atmacanext.v258,27.71/versionCode219,Room6.

Kullanıcı Etkileşim bölümünün çalışmadığını bildirdi; seçilen hesapların birbirlerinin son tweetine sırayla beğeni,RT ve kaydet işlemleri yapmasını istedi. Gönderilen iki ekran: Gönderi ayrıntısında yanıt/RT/beğeni/kaydet/paylaş satırı ve RT sonrasında “Yeniden gönder / Alıntı” alt menüsü. Görseller erişilebilirlik düğüm dökümü veya yeni APK cihaz testi değildir.

- Yeni “Hesaplar Arası Etkileşim” kategorisinde2–10 aktif hesap seçilir. Her aktör için diğer seçili hesaplar hedef olur; kendi hesabına işlem yapılmaz. Limit hedef sayısından hesaplanır; döngü1–100 ve aralık1–1440dk kullanıcı tarafından seçilir. Varsayılan1tur,5dk.5hesap için turda20hedef/60işlem kontrolü vardır.
- Tek seri kuyruk/aktif hesap doğrulaması korunur. Aynı seçimde tweet görevleri de varsa tüm hesapların paylaşımları etkileşimden önce yürür. Sonraki turda hesaplar yine aynı sırada çalışır; duraklat/devam/durdur mevcut kuyruktadır.
- Hedefin Gönderiler sekmesi ve profil üst bölümü doğrulanır; kendi yazdığı en yeni görünen gönderinin tarihi karşılaştırılır. Başka yazarların RT'leri seçilmez; sabitlenmiş eski gönderi yeni özgün gönderiyi geçmez. Yeni atılan tweetin şimdi/saniye/dakika zamanları okunur. Bu görevde yorumcu/retweetçi takibinin2saat kuralı uygulanmaz; o modüllerin kuralı değişmedi.
- Açılan gönderinin yazarı ve metni eşleşmeden beğeni/RT/kaydet yapılmaz. Her hedefte üç postcondition okunur. Yapılmış işlem yeniden tıklanıp geri alınmaz. Hedef ancak üçü de doğrulanırsa1birim ilerler. Bilinmeyen hedef veya okunamayan düğme başarı sayılmaz, görev duraklatılır.
- Mevcut RT menü tespitinde “Alıntı” etiketi eksikti; eklendi. RT beklenirken doğrulanmış alt menü genel bilinmeyen pencere yolundan önce ele alınır. Yalnız “Yeniden gönder” seçilir; geri alma menüsünde pozitif onay yoktur.
- Mevcut beğeni/RT/kaydet düğmelerinin bütün ekranı kapsayan araması yerine görünür birincil tweet düğme satırı kullanılır; yanıtların seçili düğmeleri ana gönderi başarısı sayılmaz. Gizli/etkisiz düğmeler ve istatistik sayaçları seçilmez. Doğrudan görevler için gerçek durum bağlantısı ve açılan yazar kontrolü eklendi. Görev oluşturma ekranları da gönderi bağlantısı ister; toplu beğeni/RT tek bağlantı için1hedef oluşturur.
- Yerel Pilot “hesaplar arası etkileşim görevini başlat” ile kayıtlı görevi seçebilir. Gemini bu görevleri oluşturmaz/yürütmez; içerik üretimi ve program komutu ayrımı korunur. X sınırı gösterirse mevcut duraklatma davranışı korunur.
- Yeni hedefler mevcut contentPrompt metin alanında, yalnız yeni görev türüne ait satır listesi olarak saklanır. Room şeması/migrasyon ve mevcut hesap/havuz verileri değişmedi. Hedef seçimi değiştirilirse bu görevin ilerlemesi sıfırlanır; aynı hedeflerle düzenlemede gerçek ilerleme korunur.

Sınırlamalar: Erişilebilirlikte yazar/zaman/metni doğrulanamayan, salt medyadan oluşan veya tarama sınırında özgün gönderisi bulunamayan profil güvenle duraklatılır. Ekran resmi düğüm adlarını kanıtlamaz; fiziksel X cihaz testi hâlâ gereklidir.
55 yeni regresyon testi eklendi; toplam en az964test bekleniyor. Derleme/test/lint sonucu bu hazırlık kaydı yazılırken henüz yok. Fiziksel Android/X/tablet veya canlı Gemini testi yapılmadı. Aynı eski b52d8a15… anahtarıyla teslim imzası CI sonrasında doğrulanacak.
Kaynak yeni fix/27.71-account-engagement dalına ve mevcut taslak PR13 dalına kaydedilir. Main ve Releases, önceki otomatik onay reddi nedeniyle değiştirilmez. APK, tam kaynak/test/not paketi ve devir ayrı teslim edilir. Özel anahtarlar kaynak/pakette yoktur.

--- Önceki doğrulanmış teslim ---

27.70 TESLİM VE GERÇEK DOĞRULAMA — 15 Ekim 2026
Kullanıcı ekranı: “örnek göster” sonrası “1000 tane yap onları.” reddediliyordu.
Artık referans önceki gerçekten kaydedilmiş yorum üretiminin havuz ve konusuna bağlanır.
Adet belirsizse Pilot yerelde toplam1000/yeni1000 sorar. “Toplam” veya “yeni ekle” yanıtlanabilir.
100 kayıt varken “Onları toplam1000 yap”900 yeni üretir; “Onlardan1000 yeni üret”1000 ekler.
Hedef zaten dolu veya aşılmışsa silme/yeni üretim yoktur.1000 üretim/10000 havuz sınırı korunur.
Son konu yalnız gerçek kayıtla güncellenir. Yükseltmede eski gerçek kayıt makbuzu ve kullanıcı isteği eşleştirilir.
Yerel görev kontrolü/örnek okuma/rapor/havuz düzenleme Gemini sohbetinden ayrı kalır.
Bağlamlı yol yalnız GENERATE yapabilir; önceki mesajlar görev veya silme/taşıma yetkisi vermez.
Google kotası değişmez; yeni metin üretimi kullanılabilir Gemini bağlantısı/anahtarı/kotası gerektirir.

Uygulama kaynağı: 89df15b5f6abe352d9bb6588b9e4b6bf14aa8f34
Çalışma dalı: fix/27.70-pilot-followups; aynı kaynak mevcut taslak PR13 dalında.
PR: https://github.com/xbildirim1-debug/Atmaca-Next/pull/13
Başarılı CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/38751552589
Test edilen CI checkout: 865bfebf562e7f3c44ce38fdf0bf1e843f72bff9
Kaynak ZIP'indeki 503 dosya çalışma dalıyla Git blob düzeyinde aynı.
909 test geçti;42 yeni PilotFollowup27_70Test;0 başarısız/hata/atlanan.
Lint: {"Fatal": 0, "Error": 0, "Warning": 61, "Information": 0, "Hint": 8}
İki tarihsel SQLite5→6 veri koruma kontrolü geçti.
Paket com.atmacanext.v258,27.70/218,Room6,min26/target36.
APK SHA256: 329ae7cfd2544a4f22121c037e57f7ae15591b9c4ccb10c42b70074b53de7684
İmza SHA256: b52d8a15d0dbeb9e16ee7629aa44c026a991c4b8374eaf61134d1556f0da21fa
Mevcut b52d8a15… anahtarıyla güncelleme APK'sı; uygulama kaldırılmadan kurulabilir.
v2/v3 imza,CRC,16KiB hizalama geçti. İmza dışındaki tüm APK girdileri test edilen CI APK'sıyla aynı.
BUILD_VERIFICATION.json ham CI APK'sını, UPDATE_VERIFICATION.json kurulum için verilen aynı imzalı APK'yı açıklar.
Yeni sürüm fiziksel Android/X/tablette ve canlı Gemini anahtarıyla denenmedi.
Kullanıcı ekranı önceki sürümdeki hatanın kanıtıdır;27.70 cihaz testi sayılmaz.
Özel anahtarlar depoya/pakete eklenmedi.
Main f5a96f973170cad6933a50be2bf772fd5218d762 üzerinde. Önceki otomatik onay reddi nedeniyle main'e birleştirme ve Releases yayını yapılmadı.
Kaynak/testler/raporlar çalışma dalı ve taslak PR'de tutulur.
Tam pakette kaynak ZIP'i test edilen CI checkout'unun değiştirilmemiş arşividir; bu dış teslim kaydı ZIP içindeki hazırlık notlarından daha günceldir.

--- Uygulama değişiklikleri ve tarihsel notlar ---

# Atmaca Next 27.70 — Pilot devam cümleleri ve gerçek adet

15 Ekim 2026. Temel: 27.69 teslim dalı 40f846af9a89642075282a4beca0f5292a1e370f.
Paket com.atmacanext.v258, versionName27.70, versionCode218, Room6.

Kullanıcının 13:11 ekranında örnekler gerçek Hazır yorum havuzundan gösterildi; ardından “1000 tane yap onları.” cümlesi yetki kontrolünde reddedildi. Kullanıcının program görevleri/Gemini içerik işleri ayrımı talimatı korunur.

- Devam cümlesi cihazda çözülür. Önceki gerçekten kaydedilmiş üretimin havuzu ve konusu kullanılır; bunun için sohbet planlama API çağrısı yapılmaz. Yeni metinlerin kendisi yine Gemini anahtarı ve kullanılabilir kota gerektirir.
- “1000 tane yap onları” toplam/adet ekleme yönünden belirsizdir. Pilot yerelde “toplam1000 mi,1000 yeni mi?” sorar; kullanıcı “toplam” veya “yeni ekle” diye yanıtlayabilir. “Onları toplam1000 yap/tamamla” ve “onlardan1000 yeni üret/1000 tane daha üret” doğrudan ayrılır.
- Toplama tamamlama anındaki gerçek havuz adedini okur:100→1000 için900 üretir. Zaten hedefe ulaşılmışsa veya aşılmışsa metin silmez, üretim başlatmaz. Tek üretim1000, havuz10000 sınırı korunur; adet sessizce düşürülmez.
- Konu her havuz için yalnız gerçekten en az bir metin kaydedilince kalıcı tutulur. Kısmi sonuçlar korunur.27.69'dan yükseltmede eski kullanıcı isteği ile gerçek başarılı/kısmi kayıt makbuzu eşleşirse konu kurtarılır; vaat,0 kayıt veya örnek gösterimi başarı sayılmaz.
- Görev komutları, havuz silme/taşıma/kopyalama eski konuşmadan yetki almaz. Bağlamlı yol yalnız GENERATE üretebilir. İlgisiz mesajda bekleyen adet sorusu ve etkin konu odağı temizlenir. Ekli resim talimatı önceki konunun kaynağı yapılmaz.
- Yerel örnek gösterme, rapor, kuyruk kontrolü ile Gemini yeni içerik/sohbet ayrımı değişmedi. Google kotası yükseltilmez, anahtar/model otomatik değiştirilmez. Veritabanı, X gezinmesi ve kullanıcı havuzları yerinde kalır.

Değişenler: yeni PilotGenerationFollowup.kt ve PilotFollowup27_70Test.kt; PilotChatCoordinator.kt; sürüm ve CI paket/test doğrulaması.
42 yeni test, toplam en az909 test bekleniyor. Bu hazırlık kaydı yazılırken yeni CI sonucu henüz yok. Fiziksel Android/X/tablet ve canlı Gemini anahtarıyla test yapılmadı. Eski imzayla APK teslimi derleme sonrasında ayrıca doğrulanacak. Özel anahtarlar kaynak/pakette yoktur.

Kaynak yeni fix/27.70-pilot-followups dalına ve mevcut taslak PR13 dalına kaydedilir. Main f5a96f973170cad6933a50be2bf772fd5218d762 üzerinde kalır. Önceki otomatik onay reddi nedeniyle ana dala birleştirme veya Releases yayını yapılmaz. APK, tam kaynak/test/not paketi ve güncel devir ayrı teslim edilir.

--- Önceki sürümün doğrulanmış kayıtları ---

27.69 TESLİM VE GERÇEK DOĞRULAMA — 15 Ekim2026
Kullanıcı talimatı: program içi görevler ile Gemini işleri birbirine karıştırılmayacak.
Uygulama kaynağı: fix/27.69-pilot-local-tools / e5a7bddeaa58b1ba6c88267938451ce0d152a68d.
Aynı uygulama değişikliği mevcut taslak PR13 dalında da var: https://github.com/xbildirim1-debug/Atmaca-Next/pull/13
Başarılı PR CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/38712143606
Test edilen checkout: 47d86590e2cfc46bc2bbec838b6ceca0114c9507. Kaynak ZIP'indeki496 dosya çalışma dalıyla Git blob düzeyinde aynı.
867 test geçti;30 yeni PilotProgram27_69Test;0 başarısız/hata/atlanan.
Lint0 Error/Fatal,58 Warning,8 Hint. İki tarihsel SQLite5→6 veri koruma kontrolü geçti.
Paket com.atmacanext.v258,27.69/217,Room6,min26/target36.
Aynı b52d8a15… sertifikasıyla güncelleme APK'sı; mevcut27.64–27.68 üzerine uygulama kaldırılmadan kurulabilir.
APK SHA256: 68ecf2dc2b48aa399f884768f5d63cc452dfc484bbbf98b4c8aa0bdfc17c8318
İmza SHA256: b52d8a15d0dbeb9e16ee7629aa44c026a991c4b8374eaf61134d1556f0da21fa
v2/v3 imza,CRC,16 KiB hizalama geçti. İmza dışındaki151 APK girdisi CI ile aynı; yeni PilotProgramPolicy bytecode'da mevcut,3 DEX dosyası27.68'e göre değişti.
BUILD_VERIFICATION.json ham CI APK'sını; UPDATE_VERIFICATION.json kullanıcının kuracağı aynı imzalı APK'yı açıklar.
Yeni APK fiziksel telefon/X/tablette ve canlı Gemini anahtarıyla denenmedi. Kullanıcının100/100 kaydı önceki27.68 ekranının kanıtıdır;27.69 cihaz testi sayılmaz.
Google kotası değiştirilmez. Yerel okuma/komutlar kotaya bağlanmaz; yeni metin üretimi ve sohbet kullanılabilir API bağlantısı/kotası gerektirir.
Program komutları ve raporlar otomatik sohbet isteği göndermez. API sohbet şeması yalnız GENERATE sunar; program kuyruğu veya havuz düzenleme eylemleri içeren API planı tümüyle reddedilir.
Okunan örnekler mevcut kayıtların kendisidir; okuma içeriği veya yayın sırasını değiştirmez ve örnek metinlerini teşhis loguna kopyalamaz.
Özel anahtarlar depoya/pakete konmadı. Main ve Releases güncellenmedi: önceki otomatik onay reddi geçerli, kullanıcı ana dala birleştirmeye açık onay vermedi.
Main f5a96f973170cad6933a50be2bf772fd5218d762 üzerinde. Kaynak ve gerçek raporlar ayrı çalışma dalı ve taslak PR13'te tutulur.
Tam paketteki kaynak ZIP'i test edilen CI checkout'unun değiştirilmemiş arşividir. Bu dış son teslim kaydı ZIP içindeki derleme öncesi notlardan daha günceldir.

--- 27.69 uygulama değişiklikleri ve tarihsel notlar ---

# Atmaca Next27.69 — program araçları ve Gemini içerik işlerinin ayrılması

15 Ekim2026. Temel:27.68 teslim dalı e78792f4213c22b5144e63738f1afd7759979472; main27.67 üzerinde kaldı.
Paket com.atmacanext.v258,27.69/versionCode217,Room6.

12:07 kullanıcı ekranında Hazır yorum100/100 kaydı başarılı, ardından “örnek neler var” mesajına Gemini limit0 hatası görüldü. Kullanıcı program içi görevlerle Gemini işlerinin karıştırılmamasını istedi.

- Program araçları (görev yönetimi/listesi, sayaçlar, gerçek log raporu, mevcut metinleri görme/taşıma/silme) yerel komut yolunda çalışır ve sohbet API'sine gönderilmez. Yerel rapor sonrasında otomatik Gemini açıklaması da kaldırıldı. Eksik görev/havuz adı cihazda sorulur.
- API sohbet şemasında yalnız yeni içerik GENERATE eylemi bulunur. API yanıtı programı başlatma/durdurma veya havuz düzenleme eylemi önerirse tüm bu plan reddedilir. Mevcut metni okuma yeni üretime dönüşmez. Metin üretimini durdurmak program kuyruğunu durdurmaz; programı durdurmak da üretim iptali değildir.
- “örnek neler var”, “hazır yorumları göster”, “son5 yorumdan örnek göster” mevcut havuzdan en fazla20 gerçek kayıt gösterir. Son havuz ayrı tercihte tutulur;27.68'in son gerçek üretim makbuzundan da bulunur. Hangi havuz olduğu belirsizse sorulur; boş havuza örnek uydurulmaz. Okuma havuzu ve yayın cursor'unu değiştirmez; metin içeriği teşhis loguna kopyalanmaz.
- Sohbetin orderedCandidates, üretimin pilotCandidates kullanması bulundu. Her iki yol aynı pilotCandidates seçim kuralına alındı; katalogda görünmek kullanılabilir kota kanıtı sayılmaz. Kullanıcının açık model tercihi ve429 bekleme kuralları korunur. Google kotası yükseltilmez,429 üzerine otomatik anahtar/model değişimi yapılmaz.
- Yeni içerik/görsel inceleme ve genel sohbet Gemini bağlantısındadır. useGemini içeriği gerektiren kayıtlı görev yine içerik üretimi için kota gerektirebilir; yerel kontrol/kayıt okuma bu kotaya bağlanmaz.

Değişenler: PilotProgramPolicy.kt (yeni), PilotIntentPolicy.kt, PilotChatCoordinator.kt, PilotIntentSchema.kt, GeminiContentService.kt, GeminiModelResolver.kt; sürüm/paketleme, test doğrulama ve devir notları. X gezinme/hesap senkronu/veritabanı değişmedi.

30 yeni PilotProgram27_69Test; toplam en az867 bekleniyor. Yeni CI sonucu henüz yok. Fiziksel telefon/X ve canlı Gemini testi yapılmadı. Aynı b52d8a15… anahtarıyla APK teslimi derleme sonrasında doğrulanacak. Özel anahtar depoya/pakete eklenmez.

Kaynak ayrı27.69 çalışma dalı ve mevcut taslak PR13'te tutulacak. Ana dal için önceki otomatik onay reddi geçerli; kullanıcı ana dala birleştirmeye henüz açık onay vermedi. Main'e veya Releases'e yayın yapılmayacak. APK, tam paket ve devir dosyası ayrı teslim edilecek.

--- Önceki teslim kayıtları ---

27.68 TESLİM VE GERÇEK DOĞRULAMA — 15 Ekim 2026
Uygulama kaynağı: fix/27.68-pilot-quota / 16b3bb23432dd314264a83de7b4caa1d17ae079b.
Taslak PR: https://github.com/xbildirim1-debug/Atmaca-Next/pull/13 (birleştirilmedi).
Başarılı PR CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/38708544183
Test edilen CI checkout: 51a6674ded2a282cc0fa30ca032cdfdf97ef0a8b; kaynak ZIP'indeki489 dosya çalışma dalıyla Git blob düzeyinde eşleşti.
837 test geçti; 20 yeni Gemini kota/komut regresyonu; 0 başarısız/hata/atlanan.
Lint0 Error/Fatal,57 Warning,8 Hint. İki tarihsel SQLite5→6 kontrolü geçti.
Paket com.atmacanext.v258,27.68/216,Room6,min26/target36.
APK eski b52d8a15… sertifikasıyla imzalandı. Mevcut27.64–27.67 üzerine uygulama kaldırılmadan güncellenebilir.
APK SHA256: a3c69ec7d790772b05d57d39787a5f96ebd2ec1897b126726adcb50d12773aa8
İmza SHA256: b52d8a15d0dbeb9e16ee7629aa44c026a991c4b8374eaf61134d1556f0da21fa
APK imza v2/v3, CRC ve16 KiB hizalama geçti. İmza dışındaki151 APK girdisi CI ile aynı.
BUILD_VERIFICATION.json ham CI derlemesini; UPDATE_VERIFICATION.json kullanıcının kuracağı aynı imzalı APK'yı açıklar.
Google kotası değiştirilmedi; ücretsiz/sınırsız API veya başarılı canlı üretim garantisi verilmez.
Yeni APK fiziksel Android/X/tablette ve canlı Gemini anahtarıyla denenmedi.
Otomatik onay denetimi ana dala doğrudan gönderimi, kullanıcı bu yayını açıkça istemediği gerekçesiyle reddetti.
Bu nedenle main f5a96f973170cad6933a50be2bf772fd5218d762 üzerinde kaldı; kaynak/testler taslak PR13 dalında.
Ana dala birleştirme ve Releases yayını yapılmadı. Özel anahtarlar depoya/pakete eklenmedi.
Tam paketteki kaynak ZIP'i test edilen CI checkout'unun değiştirilmemiş489 dosyalık arşividir; bu dış teslim kaydı derleme öncesi hazırlık notlarından daha günceldir.

--- 27.68 değişiklik açıklaması ve önceki kayıtlar ---

# Atmaca Next 27.68 — Pilot Gemini kota hatası

15 Ekim 2026. Temel f5a96f973170cad6933a50be2bf772fd5218d762 (27.67).
Paket com.atmacanext.v258, versionCode216, Room6.

Kullanıcının 11:40 ekranında Gemini 429 kota yanıtı ve “100 tane hazır yorum metni hazırla ekle. şaşırma ve merak içerikli kısa” komutu görüldü. Ekranda kota ayrıntıları kesildiği için dakikalık/günlük/limit0 ayrımı kesin yapılamaz. Google kotası uygulama tarafından yükseltilmez; ücretsiz veya sınırsız API garantisi verilmez.

Düzeltmeler:
- Hazır yorumdan önceki sayı/tane/adet doğrudan yerel planda REPLY havuzuna bağlanır. Gereksiz sohbet planlama API çağrısı yapılmaz; gerçek metin üretimi yine kullanıcının Gemini anahtarını ve kullanılabilir kotayı gerektirir.
- Tam 429 JSON ayrıntıları görüntü kısaltmasından önce okunur. Günlük kota, limit0, belirtilen kısa bekleme ve süresi bilinmeyen kota ayrı Türkçe açıklanır. Yalnız kesin günlük kota için America/Los_Angeles gece yarısı sıfırlaması hesaplanır. RetryInfo ve Retry-After içindeki en uzun bekleme korunur.
- Aynı servis oturumundaki sohbet, üretim, bağlantı testi ve arka plan danışma çağrıları anahtar parmak izi/model bazında ortak bekleme kapısını kullanır. Kota aşılınca başka modele/anahtara otomatik kaçış yapılmaz. Bu bekleme uygulama işlemi yeniden başlatılırsa sıfırlanır; sunucu kotası sıfırlanmış sayılmaz.
- Günlük, limit0 veya süresi bilinmeyen kotada otomatik üretim denemesi yapılmaz. Geçici 429/503 için en fazla iki kontrollü tekrar; sunucu 60 saniyeden uzun süre verdiyse erken tekrar yerine durum açıklanır. İptal ve daha önce kaydedilmiş kısmi sonuçlar korunur.
- “neden?” son kota açıklamasını yeni API çağrısı olmadan gösterir. Yerel durdur/duraklat/devam ve havuz işlemleri API'den bağımsızdır. Ayarlar'a resmi Gemini kullanım sınırları bağlantısı eklendi.

Değişen dosyalar: GeminiApiErrors.kt (yeni), GeminiContentService.kt, PilotChatCoordinator.kt, PilotIntentPolicy.kt, SettingsScreen.kt, app/build.gradle.kts, salt contents:read derlemenin paket adları ve verify_delivery.py. Hesap senkronu, yorumcu/retweetçi X gezinmesi veya veritabanı şeması değiştirilmedi.

20 yeni GeminiQuota27_68Test regresyonu eklendi. Toplam en az837 test bekleniyor; yeni derleme/test/lint sonucu henüz yok. Fiziksel Android/X veya canlı Gemini anahtarıyla test yapılmadı. Ekran görüntüsü önceki 27.67'nin hata kanıtıdır. İmza yeni derleme tamamlanınca mevcut b52d8a15… anahtarıyla doğrulanacak; özel anahtar depoya/pakete eklenmez.

Kaynak/testler fix/27.68-pilot-quota dalında hazırlanıyor; main'e kaydedilip mevcut salt-okuma CI çalıştırılacak. Releases yayın workflow'u önceki contents:write otomatik onay reddi nedeniyle etkinleştirilmeyecek. APK ve kaynak/test/not paketi ayrı kalıcı teslim edilecek.

Resmi kaynaklar: https://ai.google.dev/gemini-api/docs/rate-limits ve https://ai.google.dev/gemini-api/docs/troubleshooting (15 Ekim 2026 kontrolü).


--- Önceki sürüm kayıtları ---

27.67 TESLİM VE GERÇEK DOĞRULAMA — 15 Ekim 2026
Kaynak/testler: main ve feature/27.67-engagement-pilot.
APK uygulama kaynak commit: a64ed332febffd333705fe031d6d1c0f1113f97d.
Başarılı main CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/38688139343
817 test geçti (47 yeni regresyon); 0 başarısız/hata/atlanan.
Lint: 0 Error/Fatal, 56 Warning, 8 Hint. APK ve CI paket kontrolü geçti.
Son APK asıl b52d8a15… anahtarıyla imzalandı; test edilen CI APK'sının
imza dışındaki tüm girdileriyle byte olarak eşit olduğu karşılaştırıldı.
Paket com.atmacanext.v258, 27.67 / 215, min26/target36, Room6.
APK SHA256: 63216fac9173043f125138533f335cce7474ac8c59078a19a0df8604b5e39ae4
İmza SHA256: b52d8a15d0dbeb9e16ee7629aa44c026a991c4b8374eaf61134d1556f0da21fa
Mevcut 27.64–27.66 üzerine uygulama kaldırılmadan kurulabilir.
APK CRC, v2/v3 imza, 16 KiB hizalama ve iki tarihsel SQLite5→6 kontrolü geçti.
Yeni APK fiziksel Android/X/tablette çalıştırılmadı. Canlı API anahtarıyla
resim anlama veya 500 metin üretimi denenmedi; gerçek API için ayarlardaki
kullanıcı anahtarı gerekir. Havuz taşıma kuralları, yanlış adet/yetki reddi,
iptal/kısmi üretim ve JSON görüntü gövdesi birim testlerde kontrol edildi.
Hesap ekleme ve takip etmeyenleri çıkarma akışları bu sürümde değiştirilmedi.
Kaynakta başlangıç eşiği en az iki saatlik ilk uygun tweet olarak korundu.
Video yeni APK'nın fiziksel cihaz doğrulaması sayılmaz.
Releases workflow'u önceki contents:write otomatik onay reddi nedeniyle
etkinleştirilmedi. APK, tam kaynak/test/not paketi kalıcı dosya teslimidir.
Özel anahtarlar depoya veya pakete eklenmedi. CI debug imzası teslim APK'sı değildir.

--- 27.67 değişiklik açıklaması ve tarihsel kayıtlar ---

# Atmaca Next 27.67 — yorumcu/retweetçi ve Pilot güncellemesi

15 Ekim 2026. Güncel temel: 27.66 / 329e937f69ceccec844158f6cafb5cca3e644de8. Kullanıcının tamam dediği hesap ekleme ve takip etmeyenleri çıkarma akışları korunur. Sürüm 27.67 / 215, paket com.atmacanext.v258, Room6.

Gönderilen 63 saniyelik video ve Pilot ekran görüntüsü yerel dosyalardan incelendi. Videoda profil 8–16 saatlik gönderilere hızla kayıyor; son bölümde “Daha fazlasını keşfet” önerilerinde bekliyor. Bu görüntüler erişilebilirlik düğüm dökümü değildir. Kaynakta 180 ms hareketin tekrar 5'e bölünmesi ve başlığı kaybolan retweetçi listesinin tanınmaması düzeltildi.

Yorumcu ve retweetçi görevinde: kısa, sonu tutularak bırakılan kaydırma; parmak bırakılıp geometri sabitlenmeden işlem yapılmaz. Değişen video süreleri liste ilerlemesi sayılmaz. Yorum önerileri okunmaz; yorum sonu veya tükenen retweetçi listesinde aynı hedefin sonraki uygun gönderisine geri dönülür. Bekleme taramaları kısaltıldı. Kaynaktaki en az iki saatlik ilk uygun tweet kuralı korunur; “son iki tweeti atla” şeklinde değiştirilmedi.

Pilot: üç temaya uygun farklı Sen/Pilot balonları; boş giriş kutusu, resim ekleme ve önizleme. Resim gerçek içerikle API'ye iletilir. Geçmiş sohbet ve gerçek görev/kuyruk/havuz/log bağlamı yapılandırılmış planlayıcıya verilir. Başlat/durdur/duraklat/devam/atla, havuz sayımı, gerçek log raporu ve havuz işlemleri yerel uygulama araçlarıyla yapılır. Modelin yaptım demesi işlem sonucu sayılmaz; gerçek araç sonucu gösterilir.

Tweet ve hazır yorum havuzları ayrı kalır. Son 56 metni diğer havuza taşı komutu 6 yeni üretim açmaz. Taşı/kopyala/sil/geri al işlemleri adet ve hedef doğrular; iki havuz tek kalıcı yazmada değişir. Eski havuzlar ilk erişimde satırlar ve kullanım sırası korunarak alınır. Kısmi kapasitede kaynaktan silme yapılmaz. Üretim 1–1000 metin, 50'lik partiler ve gerçek kaydedilen adetle sürer.

Doğrulama hazırlığı: 47 yeni regresyon, toplam en az817 test bekleniyor; henüz bu sürüm CI sonucu değildir. SQLite tarihsel5→6 iki veri koruma kontrolü yerelde geçti. Derleme/test/lint, aynı anahtarla güncelleme imzası ve paket kontrolü sonuçları tamamlandığında bu dosyaların başına gerçek teslim kaydı eklenecek. Yeni fiziksel Android/X/tablet veya canlı anahtarla resim/500 metin üretim testi yapılmadı.

Kaynak/testler main ve feature/27.67-engagement-pilot dalına kaydedilecek. Özel anahtar kaynak veya pakete eklenmez. Önceki contents:write otomatik onay reddi nedeniyle Releases yayın workflow'u etkinleştirilmez; APK ve tam kaynak/test/not paketi ayrı kalıcı dosya teslim edilir.


--- Önceki sürüm kaydı ---

27.66 TESLİM VE GERÇEK DOĞRULAMA — 14 Ekim 2026
Kaynak/testler: main ve feature/27.66-pilot.
APK uygulama kaynak commit: e805c5d041d2d6b49137118bb68d50bb8e63d219.
Başarılı main CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/38634197777
770 test geçti (44 yeni regresyon); 0 başarısız/hata/atlanan.
Lint 0 Error/Fatal, 58 Warning, 8 Hint. APK ve CI paket kontrolü geçti.
Son APK asıl anahtarla yeniden imzalandı; dex, kaynaklar ve manifestin tamamı
test edilen CI APK'sıyla aynı baytlarda olduğu tek tek karşılaştırıldı.
Paket com.atmacanext.v258, 27.66 / 214, min26/target36, Room6.
APK SHA256: c243a988b96c17d5780915b57735c8c3ff86a5132e9a93e5640d04649fd05bfa
İmza SHA256: b52d8a15d0dbeb9e16ee7629aa44c026a991c4b8374eaf61134d1556f0da21fa
27.64/27.65 üzerindeki imzayla aynı; uygulamayı kaldırmadan güncellenebilir.
APK CRC, imza v2/v3 ve 16 KiB hizalama geçti. Özel anahtar pakete konmadı.
İki tarihsel SQLite 5→6 düzeni veri/ilerleme koruma kontrolü yerelde geçti.
Yeni APK fiziksel Android/X/tablette çalıştırılmadı; canlı API anahtarıyla
500 metin üretimi yapılmadı. Toplu üretim gerçek JSON ve denetlenen
üretim/saklama portlarıyla, iptal ve kısmi sonuçlar dahil birim test edildi.
Kullanıcının hesap ekleme tamam geri bildirimi korundu; AccountSync aynı.
İlk CI'da eksik AccessibilityNodeInfo importu, ikinci CI'da Türkçe İ
nedeniyle iki tekrar sayımı bulundu ve düzeltildi; yukarıdaki son CI geçti.
Releases workflow'u önceki contents:write otomatik onay reddi nedeniyle
etkinleştirilmedi. APK, kaynak, gerçek raporlar ve notlar ayrı dosya teslimidir.

# Atmaca Next 27.66 — takip etmeyenleri çıkarma ve Pilot

Temel: güncel 27.65 / a270b7380952f22f0525fd9424a3783456cc2ec0. Hesap ekleme kullanıcı tarafından tamam olarak bildirildi; AccountSync değiştirilmedi. Yalnız ilgili liste kaydırması, Pilot, API ayarları ve tweet havuzu değişti.

Yerel video `1000036184.mp4` izlendi: yaklaşık 19–27 sn aynı liste, ardından profil ve 37 sn listenin başına dönüş; son bölümde tekrar aynı kişilerde bekleme. Video gerçek erişilebilirlik düğüm dökümü değildir. Kaynak incelemesinde hareketli parmağı bırakmanın kişi aralığı atlatması ve eski Pilot hata hafızasının listeyi terk etmesi olası nedenler olarak ele alındı.

- Kaydırma: içerik ve kişi satırlarından ölçülen dikey sürükleme sonunda 140 ms sabit tutma; hareket+bekletme tamamlanmadan sonraki eylem açılmaz. Kişi aralığı atlanırsa kısa liste içi düzeltme; ilk 100 farklı kişi korunur. Liste hareketi gerçek ilerleme sayılır. İki yerinde kurtarma ardından kalıcı hareketsizlik sınırlı yeniden başlatılır; bekleyen takipten çıkma tekrar basılmaz.
- Hızlı Pilot: görev sırasında saniyede yerel kontrol; API yanıtı ayrı çalışır. Görev/hesap/oturum/ilerleme ve taze ekran yeniden doğrulanır. İsteğe bağlı pencereleri kapatabilir, kendi profilindeki Takip ediliyor sayacını açabilir, yanlışlıkla açılan gönderiden dönebilir. Takip edilenler listesinden körlemesine geri çıkmaz; kullanıcı duraklatması, döngü beklemesi, kota, gönderim veya hareket halindeki parmak kesilmez. Ayarlar'daki Hızlı Pilot anahtarı bunu kapatır.
- Ayarlar > Pilot API Anahtarı: mevcut Android Keystore ile şifreli Gemini anahtar alanı, bağlantı testi ve anahtar alma bağlantısı. Anahtar URL'ye konmaz veya loglanmaz. Model yalnız sınırlı gezinme önerir; yeni hesap/işlem sayacı üretemez.
- Pilot sohbeti ve toplu üretim: `futbol konseptinde 500 twit metni ekle`. 50'lik partiler, 1–1000 istek, 10.000 havuz kapasitesi; Unicode 280 karakter, tekrar ayıklama, gerçek kaydedilen adet ve iptal. Her parti saklanır; hata/iptalde önceki metinler korunur. Görev durdur/devam komutu ağ veya üretim arkasında beklemez. Sekme değişimi üretimi iptal etmez. Süreç öldürülürse üretim otomatik devam etmez. Gerçek API kullanım limiti veya yanıt süresi için saniyelik garanti verilmez.

Sürüm: 27.66 / versionCode 214; com.atmacanext.v258, Room6, min26/target36/compile37.1. Veritabanı değişikliği yok. 44 yeni regresyon eklendi; 770 testin tamamı geçti. SQLite iki tarihsel v5→v6 düzeni yerelde geçti. Gerçek derleme/test/lint ve imza sonucu üstte kaydedildi. Kullanıcı API anahtarıyla canlı 500 metin üretme, yeni APK'nın fiziksel X/tablet testi yapılmadı. Video eski sürümün belirtisini doğrular; yeni sürüm cihaz onayı sayılmaz.

Güncelleme APK'sı eski b52d8a15… sertifikasıyla yeniden imzalandı ve doğrulandı. CI debug APK güncelleme diye teslim edilmez. Özel anahtarlar kaynak/test/tam pakete konmaz. Releases otomasyonu önceki otomatik onay reddi nedeniyle etkinleştirilmedi; kaynak main ve çalışma dalına, APK/test/not paketi ayrı kalıcı dosya teslimidir.


--- Önceki sürüm notları ---

# 27.65 teslim tamamlandı

Kaynak/testler **main** ve **fix/27.65-profile-return-gesture** üzerinde. [Başarılı main CI](https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/38580353744), kaynak `8631c5e96faa4ad2009449425d299b1a03ccd20a`: **726 test**, lint **0 hata/fatal** (55 uyarı, 8 hint), APK ve tam paket kontrolü geçti. İlk CI metaspace hatası için yalnız derleme sınırı 384→1024 MiB artırıldı. [Doğrulama ayrıntısı](validation/27.65-ci/RESULT.md).

Kullanıcıya verilen APK yerel aynı imzalı 27.65/213 derlemesidir; 27.64 üzerine kurulur. CI debug APK farklı anahtarlıdır ve güncelleme diye verilmez. Yerel lint: 0 hata, 50 uyarı/8 hint. Yeni fiziksel Android/X/tablet testi yapılmadı. [Uygulama devir notu](DEVIR.txt) günceldir. Releases yayın workflow'u önceki `contents:write` otomatik onay reddi nedeniyle etkinleştirilmedi; APK ve kaynak/test/not paketi ayrı teslim edilir.

---

# Atmaca Next 27.65 — hesap tarama ve liste kaydırma düzeltmesi

14 Ekim 2026. Güncel temel kullanıcının **27.64** kaynak ZIP'idir; eski GitHub 26.63 kodundan devam edilmedi. Uygulama kimliği **com.atmacanext.v258**, sürüm kodu **213**, Room **6**.

Profil fotoğrafından sonra gerçek menü/ana akış görülmeden sıradaki hesaba geçilmez. Profil geri oku yalnız beklenen kendi profilinin toolbar kanıtıyla seçilir; geç kalan fotoğraf/kayıt callback'i başka hesabı değiştiremez. Takip etmeyenler listesindeki sürükleme tamamlanmadan eski kare hazır ekran veya liste sonu sayılamaz. Pilotun yanlış 3 saniyelik eşiği ortak 10 saniyeye bağlandı; ilk 100 kişiyi koruma devam eder.

**Yerel doğrulama: 726 test geçti; 19 yeni regresyon; lint 0 hata/fatal (50 uyarı, 8 hint); APK derlemesi, imza, manifest ve SQLite 5→6 veri koruma geçti.** Yeni fiziksel Android/X veya tablet testi yapılmadı. APK kullanıcının 27.64 APK'sıyla aynı b52d8a15… sertifikasıyla derlendi; uygulama kaldırılmadan üzerine kurulabilir. Genel CI debug APK'sı bu imzalı teslimle karıştırılmamalıdır.

[Uygulama devri ve açık kontroller](DEVIR.txt), [gerçek teslim doğrulaması](validation/27.65-local/BUILD_VERIFICATION.json). Özel anahtarlar ve yerel SDK yolları kaynaklara/pakete eklenmez. 26.63'ün yüklenen 27.64'te bulunmayan iki yorum regresyonu tarihsel metin olarak korunur; bu yamada yeniden uygulanmış veya cihazda doğrulanmış sayılmaz.

Kaynak/testler main'e kaydedilir. Güncel commit dış teslim KAYNAK_COMMIT.txt dosyasında bulunur. Releases için önceki `contents:write` otomatik onay reddi nedeniyle yayın workflow'u etkinleştirilmedi; aynı imzalı yerel APK ayrı teslim edilir. Aşağıdaki 26.x kayıtlar tarihsel açıklamalardır.

---

# Atmaca Next 26.62 — boş kalan alt yorum alanı

6 Ekim 2026. Kullanıcı26.61'i telefonda denedi: @pushholder gönderisi açıkken alt “Yanıtını gönder” alanı boş kaldı. 1000033708.jpg görseli incelendi. Paylaşılan log @xhesaplar1 / limit5 /20:03 hesabı seçme sırasında kesiliyor; yorum aşamasının kesin cihaz ağacı/logu yok.26.61'in622 test başarısı cihazda yorumun çalıştığı kanıtı değildi; bu gerçek başarısızlık düzeltme kapsamıdır.

Temel main de920ec56a3d2052fb2d214cd66153bc77331c69;280 dosyanın Git blob SHA'sı yerelle eşleştirildi. Çalışma dalı fix/26.62-inline-reply. com.atmacanext.v258 / versionCode110 /26.62-inline-reply-input /Room6. Buse ve diğer görevler korunur.

Alt yanıt alanı önce seçilir; tıklama/odak erişilebilirlik eyleminin kabul edilmesi gerçek klavye odağı sayılmaz. Alanın ölçülen metin bölgesine fiziksel dokunuş yapılır. Odak beklenirken üç yazma hakkı tüketilmez. İkinci alternatif, ana gönderinin Yanıt toolbar'ıdır; alt yorumun toolbar'ı değildir. Yerel TR/EN alan rolü ekleri ve aynı kutunun çakışan semantik kopyaları desteklenir. Büyük yazar üst düğümü tüm gönderiyi kaplıyorsa onun küçük gerçek @handle çocuğu metin bandı için seçilir.

Android13+ erişilebilirlik FLAG_INPUT_METHOD_EDITOR etkinleştirilir; kullanıcının klavyesi değiştirilmez. Sadece odaklı, görünür, etkin X yorum kutusu ve X metin EditorInfo'suna bağlanılır; diğer paketler, sayısal/şifre alanları reddedilir. Tam giriş metni offset0 ve4096'dan kısa doğrulanır; eski taslak tümü seçilip commitText ile değiştirilir. Eski/sınırlı bağlantı yazma veya gönderim kanıtı değildir. Native yol yoksa SET_TEXT ve PASTE kullanılır; X'in PASTE işlem listesinde reklam vermemesi artık yapıştırmayı engellemez. SET_TEXT true döndüğü halde yeni karede metin boşsa ikinci deneme PASTE yolunu kullanır. Tam metin, yeni erişilebilirlik karesi veya aynı odaklı alanın canlı giriş bağlantısından okunmadan Yanıtla'ya basılmaz. Gönderim ve pozitif sonuç kanıtı, kalıcı pending/tek gönderim koruması26.61'den korunur.

QUOTE_REPLY_TARGET, QUOTE_REPLY_WRITE ve REPLY_INPUT tanı kayıtları hedef kanıtını, gerçek giriş yolunu ve odağı kaydeder; yorum metni loga basılmaz. Metin/odak/seçim olayları da taze okumayı tetikler. Görselden kurulan test düzeni gerçek cihaz ağacı dökümü diye sunulmaz.

21 yeni ReplyTextInput26_62Test regresyonu: gerçek odak öncesi yazmama; native boş alan/taslak değiştirme/Türkçe-emoji; etkisiz true SET_TEXT sonrası PASTE; eksik native okuma; çift eklememe; paket/şifre guard'ları; görselin alt alanı/medya/GIF ayrımı; büyük yazar bounds; alan rolü/kopyaları; yeni metin kanıtı ile gönderim. Önceki toolbar öncelik testi yeni alt-alan önceliğine güncellendi. Beklenen toplam643. git diff --check ve iki tarihsel SQLite5→6 veri koruma kontrolü geçti. Yeni CI/test/lint/APK sonucu henüz yok. Yeni26.62 fiziksel cihaz testi yapılmadı. Aynı9bb1488d50538b0b69427f7b49f5cc809b6b715eeb81a1867e33fe930074b7a5 sertifikalı güncelleme CI geçince hazırlanacak; özel anahtar depoya/pakete eklenmez. contents:read CI korunur; önceki otomatik onay reddi olan Releases workflow'u etkinleştirilmez.

Android resmi API referansları: https://developer.android.com/reference/android/accessibilityservice/AccessibilityService#getInputMethod() ; https://developer.android.com/reference/android/accessibilityservice/InputMethod.AccessibilityInputConnection .

## Önceki26.61 hazırlık/teslim ve daha eski kayıtlar

## 26.61 — Yorum Alıntısı tamamlandı, aynı imzalı APK hazır (6 Ekim 2026)

Yorum Alıntısı, Yeni Görev Akışı'nın üçüncü kategorisinde ve toplu görevlerde çalışacak şekilde motora bağlandı. Her hesap kendi aktif Alıntı Hedeflerini kullanır; görevde yazılacak yorum ve hedef başına 1–20 gönderi limiti seçilir. Hedefi olmayan hesap için görev oluşturulamaz. Görev düzenlemesinde ilerleme ve gönderilmiş yorum anahtarları korunur; yeni eklenen hesap başka hesabın kayıtlarını devralmaz. Bu özellik hedef profillerin son gönderilerine belirlenen yorum metnini yazar.

Hedef gönderiyi açıp orada kalma nedeni, yanıt alanı/etiket seçiminin dar olması ve gönderinin daha yorum gönderilmeden işlenmiş sayılmasıydı. Motor aynı taze ağaçta hedef yazar/metnini doğrular, yanıt alanını açar, metni aktarır ve tam metni yeniden okuduktan sonra bir kez gönderir. Eski bildirim, eski yorum veya yalnız alanın boşalması başarı sayılmaz. Gönderim öncesi gezinme 10 saniyede aynı hedef/ilerlemeyle Atmaca üzerinden kurtarılır. Gönderim sonucu belirsizse ilerleme ve bekleyen anahtar korunur; yorum ikinci kez körlemesine gönderilmez. Yeni kendi yorumunun veya yeni gönderildi bildiriminin kanıtı aranır.

PR #10 main'e alındı: `0041a460175396944ceddda1de35d714c3215e25`. PR CI 37498333393 ve main CI 37498898230 başarılı: 622 test, 0 başarısız/hata/atlanan; 29 yorum akışı + 13 görev bağlantısı yeni regresyonu geçti. Lint 0 hata/fatal, 21 uyarı. İki tarihsel SQLite 5→6 veri koruma kontrolü geçti. PR checkout/feature/main aynı `99c3be11424b4791f6bd141eec81703c2b6afae6` ağacını taşır. Test edilen kaynak ZIP'in 274 dosyası main Git blob SHA'larıyla eşleşti. [Gerçek main iş logu](validation/26.61-ci/main-job-log.txt) ve [teslim doğrulaması](validation/26.61-signing/summary.json) kaydedildi.

`AtmacaNext-26.61-Yorum-Alintisi.apk` önceki yerel26.59 ve teslim26.60-Guncelleme ile aynı `9bb1488d50538b0b69427f7b49f5cc809b6b715eeb81a1867e33fe930074b7a5` sertifikasıyla imzalandı. Mevcut Atmaca kaldırılmadan üzerine kurulabilir. com.atmacanext.v258 / versionCode109 / 26.61-quote-task-flow / Room6 korunur. APK 20903522 bayt, SHA256 `1e93ca711c439dc61a3bb56eaa8196e6df43c3c24e77ee45492b6fb65f0fb4d5`. Tam paket `AtmacaNext-26.61-Yorum-Alintisi-TAM-PAKET.zip`; doğru imzalı tek APK, tam test edilmiş kaynak, JUnit/lint raporları, gerçek CI logu, güncel notlar, kurulum/cihaz protokolü, manifest, imza ve checksum içerir. Tarihsel hazırlık notları kaynak ZIP'te kalır; bu dış son teslim kaydı esas alınır.

Derleme GitHub CI'da yapıldı; APK yerelde mevcut özel yedekle yeniden imzalandı. İmza dışındaki 151 APK ZIP girdisi CI APK'sıyla byte olarak aynı. v2/v3 imza, önceki26.60 sertifika eşleşmesi, manifest109, 16KB ZIP hizalaması, APK/tam paket CRC ve iç/dış APK eşitliği doğrulandı. Özel anahtar depoya veya teslim paketine eklenmedi. Buse değiştirilmedi. Fiziksel yeni Android/X testi yapılmadı; cihaz kabul adımları DEVICE_TEST_PROTOCOL.md'de. Hatasızlık veya her X sürümünde garanti iddia edilmez.

GitHub Releases yayını yapılmadı; AGENTS.md'deki önceki otomatik onay reddi nedeniyle contents:write yayın workflow'u etkinleştirilmedi. contents:read derleme CI'sı korunur. APK ve tam paket ayrı 26.61 adlarıyla kaydedildi ve bu sohbette teslim edilir; eski sürüm dosyaları değiştirilmez. Tam paket SHA256 `19faef4a3c924746131328bfe1c6c5c467028ca7e61da5b968b62156483722e2`; 21298942 bayt. İki dosyanın kayıt sonucu ve yerel kimlik aktarımı başarılıdır.

## 26.61 hazırlık kaydı ve önceki sürümler

# Atmaca Next 26.61 — Yorum Alıntısı görevi ve yanıt akışı

6 Ekim 2026. Temel main: 2d09fa76fdc3e8e3d181432add8c64d7fcc476af. Yerel çalışma dalı fix/26.61-quote-comment. com.atmacanext.v258 / versionCode109 / 26.61-quote-task-flow / Room6; Buse ve takipten çıkma özellikleri korunur.

Yorum Alıntısı, genel Yeni Görev Akışı ekranına üçüncü kategori olarak eklendi. Üstteki üç sekme telefonda yatay kaydırma gerektirmeden görünür. Toplu hesap seçiminde her hesabın kendi aktif Alıntı Hedefleri, normal hedeflerden ve diğer hesaplardan ayrılarak en fazla 5 farklı geçerli handle ile kaydedilir. Limit hedef başına 1–20 gönderidir; toplam limit hedef sayısı × limit × tekrar. Hedefi olmayan seçili hesap için görev oluşturulamaz. Ortak editörde yorum metni, hedef sayısı, Limit/Tekrar/Aralık görünür. Düzenlemede mevcut ilerleme ve gönderim anahtarları korunur; yeni eklenen hesap başka hesabın hedef/gönderim anahtarlarını devralmaz. Yeni kayıt topluca transaction içinde kaydedilir.

Motor düzeltmeleri: hedef gönderi, yorum gönderilmeden işlenmiş sayılmaz. Açılmayan veya geç yüklenen gönderi yeniden başlatmada atlanmaz. 2000 düğümlük aynı taze ağaç üzerinde yanıt alanı/düğmeleri seçilir; farklı UNKNOWN/inline/Compose yüzeylerinde hedef yazar + gerçek metin kanıtı korunur. Uzun gönderinin ayrı paragraf düğümleri yalnız ana gönderinin bandında birleştirilir; alt yorum metni hedef kanıtı olamaz. Kısa açık tweet_text içeriği okunur. Yanıt alanı önce odaklanır; ACTION_SET_TEXT çalışmazsa desteklenen ACTION_PASTE ile metin aktarılır. Taze ekranda tam metin okunmadan gönderilmez. Compose düğmesinin tıklanabilir olmayan etiket alt düğümü ve TR/EN düğme rolü ekleri desteklenir; alt yorumdaki Yanıtla gönderim düğmesi sayılmaz.

Gönderim öncesi ilerleme kalıcı kaydedilir; callback aynı görev/session üzerinde otomasyon iş parçacığına alınır. Tek gönderim dokunuşundan önce pending kaydedilir; dokunuş kabulü belirsizse yalnız sonuç okunur. Gönderilmiş bir yorum loading ekranında Back ile terk edilmez. Yanıt alanının boşalması tek başına başarı değildir: taze gönderildi bildirimi veya aynı yorum akışındaki yeni kendi yorumunun metni gerekir. Eski bildirim/önceden var olan yorum yeni başarı değildir. Aynı akışta en fazla üç sonuç okuma kaydırması vardır. Gönderimden önce takılma 10 saniyede Atmaca üzerinden aynı hedef ve ilerlemeyle kurtarılır; sonuç belirsiz bir gönderim yeniden uygulanmaz. Gönderilmemiş ama kaydı tamamlanmış manuel duraklatma sürdürülebilir; gerçekten gönderilmiş yorumun kaybolan pending durumu tekrar göndermeyi açmaz.

Değişen davranış dosyaları: TasksScreen.kt, TasksScreen26_43.kt, QuoteTaskSetupPolicy.kt, QuoteReplyFlowPolicy.kt, AutomationRuntime.kt, ReplyComposerEvidence.kt, XUiActions.kt, TweetContentEvidence.kt. app/build.gradle.kts sürümü, contents:read CI dosya adları ve verify_delivery.py yeni 42 regresyonun dahil edilmesine güncellendi. İmza özel anahtarı depoya eklenmez.

Doğrulama: git diff --check ve iki tarihsel SQLite5→6 koruma kontrolü yerelde geçti. QuoteTaskSetup26_61Test13 + QuoteReply26_61Test29 yeni regresyon; beklenen toplam622. Yeni CI/test/lint/APK sonucu henüz yok; önceki580 başarı26.60'a aittir. Fiziksel yeni Android/X testi yapılmadı. CI geçince önceki yerel26.59 ve teslim26.60 ile aynı 9bb1488d50538b0b69427f7b49f5cc809b6b715eeb81a1867e33fe930074b7a5 sertifikasıyla APK hazırlanacak; bu anahtar özel yedekte kalır. GitHub Releases workflow'u AGENTS.md'deki eski otomatik onay reddi nedeniyle etkinleştirilmez; eski sürümler değiştirilmez.

## Önceki 26.60 ve daha eski sürüm kayıtları

## 26.60 — aynı imzalı güncelleme APK'sı hazır (6 Ekim 2026)

İmza engeli çözüldü. Başarılı main CI 37450117619 çıktısı, önceki yerel 26.59'un özel yedekteki anahtarıyla yeniden imzalandı; uygulama kodu yeniden derlenmedi veya değiştirilmedi. Sertifika SHA256 `9bb1488d50538b0b69427f7b49f5cc809b6b715eeb81a1867e33fe930074b7a5` iki sürümde aynıdır. `AtmacaNext-26.60-Guncelleme.apk` önceki `AtmacaNext-26.59-Yerel-Test.apk` üzerine güncelleme olarak kurulabilir. Eski CI APK'ların farklı sertifikalarıyla uyum iddia edilmez. Buse değiştirilmedi. Uygulama kimliği com.atmacanext.v258, versionCode108, Room6 korunur.

APK: 20883042 bayt; SHA256 `e1722e6b0e042a32d0dcce7a301d13fa6e59512e1d400f4b158726a782ef1211`. Tam paket: `AtmacaNext-26.60-Guncelleme-TAM-PAKET.zip`. Paket, doğru imzalı tek APK, test edilen kaynak ZIP, 580 testin JUnit/lint raporları, gerçek main CI logu, güncel notlar, cihaz protokolü, manifest, imza ve checksumları içerir. Kaynak ZIP doğrudan test edilen `6aaa71ab25886a7e06c432c90203be9ca17b3490` commit'inden gelir; içindeki tarihsel hazırlık notlarından sonra bu dış güncel teslim kaydı esas alınır. Son doğrulama [validation/26.60-signing/summary.json](validation/26.60-signing/summary.json) içindedir.

580 test / 0 başarısız-hata-atlanan, lint 0 hata / 21 uyarı main CI sonucudur; yerelde XML toplamı yeniden doğrulandı. 264 kaynak dosyasının Git blob SHA'ları eşleşti. İmzalama sonrasında APK'nın imza dışındaki 151 ZIP girdisi main CI ile birebir aynı; v2/v3 imza, sertifika eşleşmesi, manifest, 16KB zip hizalaması ve ZIP CRC geçti. Fiziksel yeni Atmaca/X testi yapılmadı. Takip Etmeyenleri Çık toplu görevi, ilk 100 kişiyi koruma ve 10 saniyede aynı ilerlemeyle Atmaca'ya dönüp yeniden başlatma bu APK'dadır.

Kaynak/testler main ve feature/26.60-nonfollowers-recovery dalında; bu son kayıt sadece doğrulama/not dosyalarını günceller. İki teslim dosyası ayrı Guncelleme adıyla saklanır; eski CI/yerel APK'lar değiştirilmez. GitHub Releases yayını hâlâ yapılmadı; AGENTS.md'deki önceki otomatik onay reddi nedeniyle contents:write yayın workflow'u etkinleştirilmedi. Özel anahtar depo veya teslim paketine eklenmedi.

## 26.60 CI doğrulaması ve imza çözümünden önceki hazırlık kaydı

# Atmaca Next — 26.60: takip etmeyenleri çık ve ortak kurtarma

6 Ekim 2026. Temel GitHub main: 8b467a3baaa991abaa3202dca78ff9299ad1c2c0 (26.59). Uygulama kimliği com.atmacanext.v258; versionCode 108; versionName 26.60-nonfollowers-recovery; Room şeması 6.

Kullanıcı Buse 1.3'ün cihazda güzel çalıştığını doğruladı ve aynı görevi Atmaca'nın toplu görev ekranında Takipten çık'ın hemen altında istedi. Yeni UNFOLLOW_NON_FOLLOWERS görevi hesap seçimi, Limit, Tekrar, Aralık, tek/toplu başlatma ve hesap bazlı ortak döngüye bağlandı. İlk 100 farklı kişi korunur; 101. kişiden daha eskilere gidilir. Yalnız kişinin kendi Seni takip ediyor/Follows you etiketi olmayan, tam ve kimliği doğrulanan satırlar işlenir. Buse 1.3'ün örtüşen hızlı kaydırma, tek taze ağaç okuması, 16 ms/32 ms kararlı görünüm, 22 ms hareket + 120 ms sabit bırakma ve üç gerçek değişmeyen kaydırma ile liste sınırı mantığı taşındı. Yeni görev Buse'nin /70 zamanlamasını kullanır; diğer görevlerde Atmaca'nın mevcut kullanıcı hız ayarı korunur. Normal ve yeni takipten çıkma limiti tamamlanmadan COMPLETED olmaz.

Yorumcu takip günlük kanıtı: 6 Ekim 07:59:56, @saresirinnn, 4/35, cycle 1/1, screen HOME, stage RETURN_ENGAGEMENT, lastTarget kirmizituborg48. Kodda ana yorumlara dönüş 6 saniyede PAUSED yapılıyordu; AutomationStallPolicy PAUSED'ı izlemiyordu ve mevcut 10 saniyelik yol sadece aynı aşamayı tekrar okuyordu. Ayrıca her TWEET_DETAIL ekranı çocuk yorum sayıldığından geç yüklenen ana yorum yüzeyine fazladan Back basılabilirdi. Günlük tek başına HOME'a hangi dokunuşla gidildiğini kanıtlamaz; bu sınıflandırma kaynakta bulunan olası fazladan Back nedenidir.

Artık Back için çocuk başlık kimliği gerekir. Geçici gezinme hataları RECOVERING olarak 10 saniye denetiminde kalır; düzelmezse Atmaca'ya dönüş, aynı görev/session/ilerleme ve döngüyle aktif hesabın yeniden doğrulanması ve X'te yeniden başlatma yapılır. İşlenen kişiler, atlanan yorumlar, mevcut hedef indeksi, döngü başlangıç ilerlemesi ve kuyruk sahipliği korunur. 4/35 sıfırlanmaz. Genel watchdog tüm görev türlerinde bu yolu kullanır. Bekleyen gönderim/eylem tekrar uygulanmaz; yalnız sonucu doğrulanır. Kullanıcının pause/stop'u, cihaz duraklaması, X limiti, belirsiz gönderim ve planlı döngü beklemesi otomatik devam ettirilmez. Aynı ilerlemede en fazla üç gezinme yeniden başlatması vardır; yeni doğrulanmış başarı bütçeyi sıfırlar. Eski callback başka görev/session veya manuel pause/stop sonrası çalışamaz.

**26.60 CI doğrulaması tamamlandı: 580 test geçti; 0 başarısız/hata/atlanan.** Yeni 98 regresyonun (23 ortak kurtarma + 75 yeni görev/tarama/kuyruk/zamanlama) tamamı geçti. Lint 0 hata / 0 fatal / 21 uyarı. SQLite 5→6 koruma kontrolü, APK imza geçerliliği, uygulama kimliği/version108, manifest INTERNET/Startup sağlayıcısı yokluğu, APK/tam paket CRC ve paket içindeki APK byte eşitliği geçti. Fiziksel yeni Atmaca/X testi yapılmadı.

Uygulama kaynağı main'e alındı: 6aaa71ab25886a7e06c432c90203be9ca17b3490; çalışma dalı feature/26.60-nonfollowers-recovery aynı uygulama kaynağını taşır. PR #9 kapandı ve merged=true. Başarılı PR CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/37449294716 ; gerçek test checkout'u 6c04b2b86a32e6f35b1d0466c9bd4596d4824125. Her iki commit'in ağaç SHA'sı aynı: f1e55fd4840e55f392aad4c86322546666b9113c. Main'deki aynı kaynak için CI 37450117619 da başarılı tamamlandı: yine 580 test / 0 başarısız-hata-atlanan, lint 0 hata / 21 uyarı; APK/manifest/sertifika/ZIP CRC/byte eşitliği kontrolleri geçti. Gerçek main job logu validation/26.60-ci/main-job-log.txt içindedir. Main CI APK SHA256 7dba9deba91cc4384ab3ae5ad0f39dff22cebb6ee7d86848b8c96decc2ea66d4; main tam paket SHA256 7e797daa7767cceb4372f96270b3bbc8a4127d9d5ccb0fc0f7dffc19e858dad4. Main CI sertifikası bbbe7bcb56a580e24221a3370cdb413bdc39e0c0fe64001099ac346579be541a de yerel 26.59'dan farklıdır; aynı imzalı kurulum APK'sı engeli sürer. İlk PR derlemesinin eksik nodes parametreli iki çağrısı 6aaa71a'da düzeltildi; başarılı sonuç düzeltilmiş kaynağındır.

CI APK: AtmacaNext-26.60.apk, 20868832 byte, SHA256 537292be5a42fb5008e48e529c2b47b911cd6f9dd614bd585b15df138b9d847e. CI tam paket: AtmacaNext-26.60-TAM-PAKET.zip, 20939558 byte, SHA256 3d154a7110a207a1eae37782eb0c15cb47ee5bb797b8a52728fee1247aa5396a. APK ve kaynak/test/not/manifest/sertifika/doğrulama JSON'lu tam paket artifact 11405601510 içindedir; gerçek lint/JUnit raporları artifact 11406955173 içindedir. Özet ve gerçek iş logu validation/26.60-ci altında depoya kaydedildi.

**Üzerine kurulum engeli açık:** bu CI APK'nın sertifikası 57d25d1f1d3549efcaa39f8e629c490ff7ea99842c4d201ffb15e7fbceefb4ca; önceki yerel 26.59/Buse imzası 9bb1488d50538b0b69427f7b49f5cc809b6b715eeb81a1867e33fe930074b7a5 ile farklı. CI paketi mevcut yerel 26.59'a güncelleme olarak teslim edilmiş sayılmaz. Uygulamayı kaldırmak yerel kayıtları siler; kaldırma önerilmez. Özel anahtar ayrı özel yedekte kaldı, CI/depo/pakete konmadı. Yerel ortam unavailable ve download_file da 'requires a ready execution workspace' ile engellendi; aynı imzalı yerel APK'nın tamamlanması ve kalıcı APK/ZIP teslimi bu nedenle açık. Çalışma ortamı geri geldiğinde mevcut 26.59 anahtarıyla aynı main kaynağını derle, gerçek sertifikayı karşılaştır, APK ve tam paketi kalıcı kaydet.

Buse değiştirilmedi. contents:read CI korundu; contents:write Releases otomasyonu etkinleştirilmedi. GitHub Releases kalıcı yayını yapılmadı; süreli Actions artifacti kalıcı teslim olarak gösterilmedi.

## Önceki sürümlerin ayrıntılı kayıtları

## 26.59 tarihsel devir notu

Güncelleme: 5 Ekim 2026. Bu belge başka sohbet veya hesap üzerinden çalışmaya devam edecek kişinin **uygulamayı ve son değişiklikleri** devralması içindir. Anlık Actions durumu ve yeniden deneme kayıtları [BUILD_STATUS.md](BUILD_STATUS.md) içindedir.

## Güncel temel ve çalışma kuralı

- Güncel kaynak sürümü **26.59-unfollow-recovery**, versionCode **107**, uygulama kimliği **com.atmacanext.v258**, Room şeması **6**; minSdk 26 / targetSdk 36. Kaynak yama commit'i: `fec95b5b8dacd12f5ba0dc2745eb21121319d708`.
- En son **CI doğrulanmış** APK **26.58-batch-cycles**; kaynak `8af17d7a51e9565d5bf403bfde42698836c370ed`. **26.59 yerelde doğrulandı:** 482 test / 10 yeni regresyon geçti, lint 0 hata / 16 uyarı, APK ve tam paket kontrolü başarılı. Test edilen kaynak `21f162ea33490dc3fd22584459605ab41f9c2f4d`; uygulama yaması aynı `fec95b5`. GitHub CI üç denemede çalıştırıcı atayamadı; yerel başarı CI başarısı değildir. Fiziksel X testi henüz yok. Yerel APK imzası 26.58 CI APK ile farklıdır. Kanıt ve teslim bilgileri [BUILD_STATUS.md](BUILD_STATUS.md) / [doğrulama özeti](validation/26.59-local/summary.json) içindedir.
- Kaynak ve testler GitHub **main** üzerindedir. Son doğrulama güncel main'in ayrı klonunda **main** dalında yapıldı; önceki yama çalışma dalı **fix/26.59-unfollow-recovery** tarihsel kayıttır. Devralırken önce uzak main'i doğrula: daha önce çalışma alanı eski 26.55 kopyasına dönmüştü. Eski kopyaya yeni düzeltmeleri yeniden uygulamak güncel özellikleri kaybettirebilir.
- Kullanıcı yalnız sorunlu alanın düzeltilmesini istiyor. Uygulamayı baştan yazma, çalışan modülleri gereksiz değiştirme; tablet, hız, hesap doğrulaması, işlem sayacı ve önceki düzeltmeleri koru.

## Uygulamanın yapısı ve görev akışları

Android AccessibilityService, cihazdaki X uygulamasının ekranlarını okuyup eylemleri yürütür. Hesap senkronizasyonu açık X oturumlarını seçerek kimlik ve sayaçları doğrular; sonuçları Atmaca'ya kaydeder. Görev başlamadan seçilen X hesabı doğrulanır; yalnız hesap adına tıklanmış olması yeterli değildir.

Takip görevleri onaylı kullanıcı, yorumcu ve retweetçi takibi ile takibi bırakmayı kapsar. Etkileşim ve tweet/alıntı işlemlerinin önceki akışları da korunur. Görev ilerlemesi yalnız doğrulanan sonuçlardan hesaplanır; tıklama başarısı işlem başarısı değildir. Görev/oturum, kişi kimliği, döngü ve toplam ilerleme birbirine karıştırılmamalıdır.

- **AutomationRuntime.kt:** görev aşamaları, bekleyen işlem sonucu, sayaç, hesap doğrulaması ve kurtarma.
- **TaskOrchestrator.kt:** seçili hesapların görev kuyruğu, tur sırası, ortak bekleme, otomatik sonraki tur ve Atmaca'ya dönüş.
- **AccountSyncController.kt:** hesap ekleme/senkronizasyon aşamaları.
- **XNavigator.kt / ScreenDetector.kt:** ekran tanıma ve gezinme; telefonun alt menüsü ile tabletin yan menüsü desteklenmelidir.
- **BatchCyclePolicy.kt:** sonraki tura girecek görevler ve dakika/saniye geri sayımı.
- **UnfollowRecoveryPolicy.kt:** uygulanmamış takibi bırak denemesinin yeniden başlatılabileceği koşullar.

Dosyalar `app/src/main/java/com/atmacanext/app/` altındadır; BatchCyclePolicy `domain/engine/`, diğer motor dosyaları `automation/` içindedir. Kullanıcıya görünen durumlar `ui/screens/` altında gösterilir.

## Korunacak güncel davranışlar

| Alan | Kaynaktaki davranış / korunacak düzeltme |
| --- | --- |
| Toplu görev ve döngü (26.58) | 4 hesap × 2 döngüde önce 1→2→3→4 hesaplarının ilk turu yapılır. Ardından ortak aralık beklenir, kalan görevler aynı sırayla ikinci tura girer. İlk hesap tek başına beklemeye alınmaz. Son turdan sonra ek döngü beklemesi yoktur. |
| Geri sayım (26.58) | “Sonraki döngüye N dakika M saniye kaldı” her saniye güncellenir. Ortak bekleme son hesabın turu bitince başlar; farklı aralıklarda kalan görevlerin en uzun aralığı kullanılır. Süre bitince kuyruk otomatik tetiklenir. |
| Planlı bekleme ve kullanıcı kontrolü | WAITING_INTERVAL, 10 saniyelik hareketsizlik değildir. Manuel duraklatma/durdurma ve oturum değişikliği gecikmiş otomatik başlatmayı engeller. Duraklatılan döngü aynı bitiş zamanı üzerinden sürdürülür. |
| Onaylı kaynak değiştirme (26.54/26.57) | Listede uygun aday biterse aynı onaylı listeden ziyaret edilmemiş başka profil denenir. Liste boşsa veya yalnız kendi hesap satırı varsa önceki kaynak profile dönülür; normal takipçilerinde ziyaret edilmiş ilk kişi dışlanarak ikinci, sonra üçüncü kişi ekran sırasıyla denenir. Eksik kota tamamlandı sayılmaz. |
| Takip düğmeleri (26.53/26.56) | “Geri takip et” uygun takip eylemi olarak ele alınır. “İstek gönderildi/Beklemede” kalıcı duraksamaya yol açmamalıdır. Sonucu belirsiz bir eylem başarı sayılmaz veya körlemesine tekrar tıklanmaz. |
| Yorumcu/retweetçi gezinmesi (26.52/26.53) | Gereksiz hedef profilden çıkıp tekrar açma azaltılmıştır. İç içe yorum, takip düğmesi bulunmayan profil ve mesaj gibi farklı düğmeler için geri dönüş akışı korunur. Medya atlama kararları ilgili satıra ait olmalıdır; komşu satırın görseli nedeniyle uygun kişi atlanmamalıdır. |
| Yorum alıntısı (26.51) | Hedef gönderi doğrulanır, yorum metni doğru alanda yeniden okunur; gönderim tek kez yapılır. Belirsiz gönderim aynı yorumu yeniden yayımlamamalıdır. |
| Cihaz ve hız (26.54/26.55) | Tabletin soldaki menüsü ve farklı ekran sınırları dikkate alınır. 7× hız seçeneği korunur; hız artırımı ekran/hesap/sonuç doğrulamasını kaldırmaz. Her cihazda kusursuz çalıştığı henüz fiziksel olarak doğrulanmış değildir. |

## Son yama: 26.59 takibi bırak kurtarması

Kullanıcının ekran görüntüsünde `@atmaca2025` hesabı, `@azizsisman_` için onay penceresi açılmayınca **16/20, döngü 2/2** durumunda PAUSED'a geçiyordu. PAUSED hareketsizlik denetimine girmediğinden Atmaca'ya dönüp yeniden tetikleme yapılmıyordu.

Yama, bu özel durumda hemen PAUSED'a geçmek yerine sonucu okumaya devam eder. **Onay verilmemiş**, aynı kişi hâlâ **Takip ediliyor** halinde **en az 1 saniye kararlı** görülmüş ve denemeden itibaren **10 saniye geçmişse**, Atmaca'ya dönüş denenir ve X hesabı yeniden doğrulanarak aynı görev sürdürülür. Doğrulanmış 16/20 ilerleme, ikinci döngü, döngü başlangıç ilerlemesi ve işlenen/atlanan kişiler korunur. Sorunlu kişi tekrar işlenmez; yalnız uygulanmadığı kanıtlanan denemenin bütçesi geri verilir.

Onay verilmiş, kişi satırı kaybolmuş, düğmeler çelişkili veya sonuç belirsizse bu kural ilave işlem üretmez. Manuel pause/stop veya farklı session, dönüş callback'ini iptal eder. Atmaca dönüşü doğrulanamazsa log doğru sonucu yazar; dönüş başarılıymış gibi gösterilmez.

Davranış değişikliği **AutomationRuntime.kt** ve yeni **UnfollowRecoveryPolicy.kt** ile sınırlıdır; **UnfollowRecovery26_59Test.kt** içinde 10 regresyon eklendi. 26.58 tur/döngü ve diğer modüller yeniden yazılmadı.

## Doğrulama, kalan işler ve teslim

- 26.58: **472 test geçti**, lint 0 hata / 21 uyarı; APK ve paket kontrolü tamamlandı. Bu sonuç 26.59'un geçtiği anlamına gelmez.
- 26.59: **482 test / 10 yeni regresyon yerelde geçti**, 0 başarısız/hata/atlanan; lint 0 hata / 16 uyarı. Yerel APK/tam paket, imza/manifest/CRC/checksum ve SQLite 5→6 doğrulandı. GitHub CI çalıştırıcı atanamadığından başarısız; CI APK yok. Yerel APK ayrı Yerel-Test adıyla teslim edildi. Yeni yamayla fiziksel X testi yapılmadı.
- Öncelikli cihaz kontrolleri: 4 hesap/2 turda sıra ve sayaç; bekleme sonunda otomatik tetikleme; 16/20 takibi bırak takılmasında Atmaca dönüşü ve aynı ilerlemeden devam; manuel durdurmanın sonradan bozulmaması.
- Sonraki kontroller: ilk hesap senkronizasyonu; “Geri takip et/Beklemede”; boş onaylı listeden ikinci/üçüncü takipçiye geçiş; tablet yan menüsü; iç içe yorumdan doğru listeye dönüş. Geçmiş kullanıcı sorunları kod düzeltmesi bulunduğu için cihazda kesin çözülmüş sayılmamalıdır.
- Yeni çalışma: önce güncel kaynak ve gerçek hata kanıtını karşılaştır, yalnız ilgili alanı değiştir, anlamlı regresyonu çalıştır. Başarılı derlemede APK + kaynak/test/notlar içeren tam ZIP doğrulanıp teslim edilir.
- Kalıcı imza sorunu açıktır: CI debug sertifikası sürümler arasında değişmiştir. Sertifika eşleşmeden “üzerine güncelleme olur” denmez; uygulamayı kaldırmak yerel kayıtları silebilir. Önceki özel anahtar mevcut değildir.
- Releases yayın otomasyonu için AGENTS.md'deki otomatik onay reddi devam eder; taslak etkin değildir. Yayın izni ve gerçek yayın sonucu olmadan GitHub Releases teslimi tamamlandı denmez.

## Önceki sürümlerin ayrıntılı uygulama kayıtları

Aşağıdaki kayıtlar tarihseldir. Güncel uygulama özeti yukarıdadır; anlık derleme sonucu BUILD_STATUS.md üzerinden izlenir.

## 26.59 — yalnız açılmayan takibi bırak onayında kurtarma (5 Ekim 2026)

Güncel temel main10bbd57 /26.58; yerel eski26.55 temiz dal bırakılarak güncel main ayrıfix/26.59-unfollow-recovery dalına alındı.22:05 görselindeki22:00:42 hata @azizsisman_ onayı açılmadan16/20 cycle2/2 PAUSED; eski yol watchdog dışına çıkıyordu. Artık onay verilmemiş ve aynı satır Following halinde en az1 saniye stabil,10 saniye geçmişse Atmaca dönüşü ardından aynı task/session/toplam sayaç/döngü ile aktif hesap baştan doğrulanır. Başarısız kişi görevde dışlanır; yalnız uygulanmadığı kanıtlanan bu denemenin bütçesi geri verilir. Tamamlanan/atlanan kişiler ve döngü başlangıç ilerlemesi korunur. Onay verilmiş/belirsiz/kayıp/çelişkili satır veya gerçek geri dönüş bu kurtarma ile ek işlem üretmez. Manuel pause/stop/session değişimi dönüş callback'ini geçersiz kılar.26.58 ortak döngü ve saniyelik geri sayım/tablet/7× korunur.10 yeni test; toplam482 bekleniyor. CI bekleniyor, fiziksel yeni cihaz testi yapılmadı. versionCode107 /26.59-unfollow-recovery. İmza/Releases otomatik onay reddi kısıtları sürer.

## 26.58 — doğrulanmış döngü ve geri sayım teslimi (5 Ekim 2026)

- Başarılı APK kaynağı main8af17d7a51e9565d5bf403bfde42698836c370ed; CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/37356306942 .472 test/13 yeni BatchCycles26_58Test;0 başarısız/hata/atlanan. Önceki459 test de geçti. Lint0 hata/fatal,21 uyarı; SQLite5→6, APK imzası/manifest/paketleme geçti. İndirilen dış artifact digest/ZIP CRC/SHA256 listeleri/kaynak commit/paket içi-dışı APK eşitliği doğrulandı. Yeni fiziksel4 hesap/2 döngü cihaz testi yapılmadı.
- Yalnız görev döngüsü ve geri sayım değişti. Runtime kuyruk yönetiminde kendi başına Atmaca'ya dönüp beklemez; tur sonucu önce veritabanına kaydedilir, sıra X içinde sonraki hesaba geçer. Dört hesap için sıra1→2→3→4, ardından ortak tam dakika beklemesi, sonra kalan görevlerde aynı sıra1→2→3→4. Bekleme tüm turun sonundan başlar; farklı aralıklı seçimlerde kalan görevlerin en uzun aralığı kullanılır. Son tur bitince ek bekleme yok. Atlanan/başarısız/tüm tekrarları tamamlanan hesaplar diriltilmez; doğrulanmış toplam ilerleme korunur.
- Görev ekranı Sonraki döngüye N dakika M saniye kaldı mesajını her saniye gösterir. Görsel tick her saniye DB yazmaz. WAITING_INTERVAL aktif kuyruk durumudur ve10 saniye hareketsizlik kontrolü tarafından planlı bekleme sayılır. Duraklatma timer'ı iptal eder, Devam et aynı deadline ile sürdürür; durdurma/session değişimi gecikmiş tur callback'inin başlamasını engeller. Doğrudan runtime çağrısının eski tek görev beklemesi korunur. Aynı7× hız/tablet/takip sonucu/üst kaynak ikinci-üçüncü takipçi düzeltmeleri korunur.
- Değişen davranış dosyaları AutomationRuntime.kt,TaskOrchestrator.kt,BatchCyclePolicy.kt,OrchestrationModels.kt ve iki görev ekranındaki döngü durum etiketi.13 yeni test:4 hesap tur sınırı/aynı sıra/final tur/skip-fail/manualpause/single account/aktif bekleme/kalan toplam ilerleme/doğrudan runtime beklemesi/geri sayım dakika-saniye/erken sıfır ve negatif sınırı. versionCode106 /26.58-batch-cycles, com.atmacanext.v258 ve Room6 aynı. Kaynak main; çalışma dalı fix/26.58-batch-cycles yerel.
- AtmacaNext-26.58.apk: 20852444 bayt; SHA256 7194873fa015fa1dc5e0ebaa35f1fbed35252986e4019125ef9ed06e5478fadb. Başarılı CI dosyası aynen, yeniden imzalanmadan teslim edilir.
- AtmacaNext-26.58-TAM-PAKET.zip: 20806283 bayt; SHA256 70580153d9a8667feb8f0dd49a27a62de6ebff5b80b1102d5952c2be1d0d0801. Başarılı CI dosyası aynen, yeniden imzalanmadan teslim edilir.
- APK artifact11365415395,rapor11365161475;3 Ocak2027 süre sonu. Paket APK/kaynak/testXML/notlar/manifest/checksum içerir; paket notu sonunda gerçek472 test sonucu vardır.
- Sertifika26.57=b6e5169a959835eb8e10d137a01e6e72cf1712e75ae3dfcfbd558e78552b989e;26.58=bb89917d2046f37d76ad6113e208349f0409764d32c04b543710492d7cfecde4. Farklı:26.57 üzerine doğrudan kurulum uyumsuz. Önceki özel anahtar yok; uygulamayı kaldırmak yerel kayıtları siler.
- AGENTS.md otomatik onay reddi sürer:contents:write Releases workflow etkinleştirilmedi, kullanıcı somut yayın yetkisini onaylamadı. docs/archive-release.proposed.yml başarılı son koşuya güncellendi, etkin DEĞİL. Releases yayını tamamlanmadı. Eski sürüm APK/ZIP/yayınlar değiştirilmedi.

## 26.58 — yalnız toplu görev döngüsü (5 Ekim 2026)

Güncel26.57 üzerine dar yama. Kullanıcı4 hesap/2 döngüde ilk hesap turundan sonra Atmaca beklemesini bildirdi. Artık runtime kuyrukta yalnız tur sınırını bildirir; ilerleme veritabanına kaydedilip sıradaki hesap X içinde başlatılır. Tüm hesaplar ilk turu bitirince ortak tam dakika beklemesi başlar; kalan görevler aynı hesap sırasıyla ikinci tura alınır. Farklı aralıklarla seçilen görevlerde ortak bekleme kalan görevlerin en uzun aralığıdır. Tekrarı biten/atlanan/başarısız görev yeniden alınmaz. Manuel pause/deadline/stop korunur; planlı WAITING_INTERVAL kuyruk watchdog tarafından hareketsizlik sayılmaz. Yalnız döngü sahipliği/kuyruk tur geçişi ve ilgili durum etiketi değişti;26.57 takip/tablet/7×/sonuç düzeltmeleri korunur.Geri sayım her saniye dakika/saniye gösterir, ekran güncellemesi her saniye DB yazmaz.13 yeni test; CI bekleniyor, fiziksel yeni APK testi yapılmadı. versionCode106 /26.58-batch-cycles; com.atmacanext.v258/Room6 aynı. İmza/Releases otomatik onay reddi kısıtları sürer.

## 26.57 — doğrulanmış teslim sonucu (5 Ekim 2026)

- Başarılı APK kaynağı main366306183003f24228c299c37b22f8c11e6804dc; CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/37352233580 .459 test/4 yeni regresyon;0 başarısız/hata/atlanan. Lint0 hata/fatal,21 uyarı. SQLite5→6, APK imzası/manifest/paketleme ve indirilen arşivlerin CRC/digest/checksum/kaynak commit/paket içi-dışı APK eşitliği geçti. Fiziksel yeni X cihaz testi yapılmadı.
- Boş çocuk onaylı listesi: önceki kaynak profil kimliği hatırlanır; kontrollü Back ile bu profile dönülür, normal takipçileri açılır ve ziyaret edilmiş ilk kaynak dışlanarak ikinci, sonra üçüncü ekran sırasıyla seçilir. Uygun onaylı kaynak varsa önceki rastgele zincir sürer. Manuel dönüşte üst profil veya normal takipçi listesi görülünce aynı dönüş aşamasına geçilir; boş listede pull-to-refresh tekrarı yapılmaz. Eksik kota tamamlandı sayılmaz. Önceki10 saniye watchdog/7× hız/tablet/sayaç/session/bekleyen işlem korunur. Kaynak/navigasyon alanları görev sıfırlamasında temizlenir.
- versionCode105 /26.57-source-fallback, uygulama com.atmacanext.v258 ve Room6 aynı. Çalışma dalı fix/26.57-source-fallback yerel, kaynak/test main. İlk ara koşular37351792645/37351918494 başarılı olsa da teslim yalnız son kaynak/koşudan yapılır.
- APK20836060 bayt SHA2563545e2d983dee126927f2f5fc7dcfa71a3749568a5d5eed725d2272a3cdc6571. Tam paket20792045 bayt SHA256276d5f76908bbf4fc84dc28b48b6492033158abbee12113ad13050360ce0d1ad. Başarılı CI dosyaları yeniden imzalanmadan aynen verilir. APK artifact11363306378/rapor11362329739;3 Ocak2027 süre sonu.
- Sertifika26.57=b6e5169a959835eb8e10d137a01e6e72cf1712e75ae3dfcfbd558e78552b989e;26.56=565d5ddb623753e1e91b583b4abac88f1505695f148cc085241108052f82850e. Farklı imza:26.56 üzerine doğrudan kurulum uyumsuz. Önceki özel anahtar yok; kaldırmak yerel kayıtları siler.
- AGENTS.md otomatik onay reddi nedeniyle contents:write Releases workflow etkinleştirilmedi; somut kullanıcı yayın yetkisi onayı yok. Taslak docs/archive-release.proposed.yml başarılı son koşuya güncellendi, etkin değil. Releases yayını tamamlanmadı. Eski sürümler değiştirilmedi.

## 26.57 — boş onaylı listeden sıralı takipçi geçişi (5 Ekim 2026)

Güncel 26.56 temeli korunur. 1000033428.mp4 sonunda Gökçe Yalın onaylı listesinde yalnız kendi hesap satırı vardır. Yeni kaynak yoksa iki saniyelik taze liste beklemesinden sonra bir önceki kaynak profile kimliği doğrulanarak geri dönülür ve normal takipçilerindeki ziyaret edilmemiş kişiler ekran sırasıyla denenir. Aynı onaylı listede uygun kaynak varsa önceki rastgele zincir korunur. Eksik kota kaynak tükenince tamamlanmış sayılmaz. Sayaç/session/bekleyen işlem, tablet ve 7× hız korunur. Yeni alanlar görev sıfırlamasında temizlenir. versionCode105. CI bekleniyor; fiziksel yeni APK testi yapılmadı. Kalıcı imza ve AGENTS.md yayın onayı kısıtları sürer.

## 26.56 — doğrulanmış yama teslimi (5 Ekim 2026)

- Başarılı kaynak main commit63461e8a24e0a9d55bfbd08f73a09c403de5dc6d; CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/37348618113 .455 test/20 yeni regresyon;0 başarısız/hata/atlanan. Önceki435 test de geçti. Lint0 hata/fatal,21 uyarı; SQLite5→6/test/lint/assemble/APK imzası/manifest/paketleme geçti. Yeni fiziksel X testi yapılmadı.
- İlk kaynak e329343b8553a36525e82cf8889273bf96ff8314 /CI37348479767:455 testte1 başarısız. Eski SyncChainSpeed26_54Test reflection yolu8 alanlı pending constructor arıyordu; yeni unchangedFollowSince ile9 alan oldu. Regresyonun aynı pending nesnesini/ilerlemeyi koruma amacı değiştirilmeden constructor adaptasyonu yapıldı. Bu başarısız koşudan APK teslim edilmedi. Son başarılı koşu tüm455 testi kapsar.
- versionCode104 /26.56-follow-result-recovery; applicationIdcom.atmacanext.v258,Room6,minSdk26/targetSdk36; INTERNET ve Startup InitializationProvider yok. Kaynak/testler main'de; fix/26.56-follow-result-recovery yerel. Bu sonuçlar ayrı [skip ci] commit'i olarak yazılır; APK kaynağı63461e8a olarak kalır.
- AtmacaNext-26.56.apk20836064 bayt; SHA2565d855629868a4b6e33d9304429f0300890b27ba38313fc6bd46457aec085b61f. Tam paket20784801 bayt; SHA25620ced13bd808f64d809775798d14102e7258606299b7071bb2171c2161ccb5f4. Dış artifact digestleri/tüm ZIP CRC'leri/SHA256 listeleri/kaynak commit/manifest ve paket içi-dışı APK eşitliği doğrulandı; başarılı CI dosyaları yeniden derlenip imzalanmadan aynen teslim edilir. Pakette APK/kaynak/testXML/manifest/notlar/checksum var; CI notu sonunda gerçek455 test sonucu vardır.
- CI APK artifact11361247598; rapor11361417252;3 Ocak2027'de sona erer. docs/archive-release.proposed.yml son başarılı37348618113 koşusuna güncellendi; taslak etkin DEĞİL. Releases yayını tamamlanmadı: AGENTS.md'de kayıtlı otomatik onay incelemesi contents:write yayın workflow'unu reddetmiştir; somut kullanıcı yetki onayı yok. Eski yayın/APK/ZIP değiştirilmedi.
- Doğrudan güncelleme imza uyumu ayrıca karşılaştırıldı: APKv2 imza bloğundaki sertifika SHA256,26.55=151647105dcc01d423040745e254c598971ed36c34276370a403d00d1b39c4db;26.56=565d5ddb623753e1e91b583b4abac88f1505695f148cc085241108052f82850e. Sertifikalar farklıdır; önce teslim edilen26.55 APK üzerine doğrudan26.56 kurulumu uyumlu değildir. Önceki özel imza anahtarı elimizde yok; aynı imzayla update yapıldığı söylenmez. Uygulamayı kaldırmak yerel kayıtları siler; kullanıcıya açıklandı. Bu kaynak yaması uygulama/veritabanı yeniden yazımı değildir, fakat imza kısıtı yerinde APK güncellemesini engeller.
- Yeni fiziksel telefon/tablet/X testi YAPILMADI. Kullanıcı logu/video önceki cihaz davranışını kanıtlar;26.56 kabul senaryoları DEVICE_TEST_PROTOCOL.md içinde. Önceki tablet/7× hız/görev akışları korunur; sadece ilgili sonuç/ara geçiş/hareketsizlik yolları değişir. Manual pause/stop ve gerçek limit korumaları korunur.

## 26.56 — yalnız takip sonucu ve 10 saniyelik hareketsizlik güncellemesi (5 Ekim 2026)

- Güncel temel main2a8b15047ca0d97c461762068a9f3223aa162e75 /26.55; önceki tablet,7× hız ve görev değişiklikleri korunur. Kullanıcı yalnız ilgili alanların düzeltilmesini,10 saniye gereksiz hareketsizlikte motorun yeniden başlatılmasını istedi. Uygulama yeniden yazılmadı; mevcut ekran/veritabanı/hesap/görev yapısı değişmedi.
-20:04–20:12:54 logu:4 hesap sayaçları okunup20:06:16 Atmaca dönüşü doğrulanmış. @xhesaplar1 kaynak listesinde3/10 sonrası başka görünür kaynağa geçip5/10 olmuş; @neerajc111 sonucu7 saniyede UNKNOWN→PAUSED. Kullanıcı durdur/başlat yaptıktan sonra kalan5 tamamlandı. @ezeldestan ve @atmaca2025 tam10/10; sonraki hesap tam kimlikle doğrulandı. @bildirimhaber1 son doğrulanmış sayaç6/10; @rizuu015 sonucu kesinleşmedi ve PAUSED. Kullanıcının7 kişi bildirimiyle logdaki6 doğrulanmış ayrımı korunur. Yeniden başlatmadan sonra kalan4 tamamlandı;20:12:54 QUEUE_RETURN başarılı. Bunlar mevcut cihaz akışı kanıtıdır; yeni26.56 APK başarı iddiası değildir.
-1000033425.mp4 yerel eki incelendi:73,359sn/1080×2400.55sn Aira onaylı listesinde @meliscinm35 Geri Takip Et, @NeerajC111 Takip et.65sn Neeraj hâlâ Takip et;70sn Melis Takip ediliyor, Neeraj hâlâ Takip et. Kullanıcı manuel müdahaleyi bildirdi; hangi geçişin otomatik/manual olduğu video/logdan kesin ayrılmaz. Görselin hamnode/sürüm kanıtı olduğu iddia edilmez; Library üzerinden okunmadı.
- Onaylı takip seçicisi yeni availableFollowLabels ile Takip et/Geri Takip Et/Sen de takip et/Follow back eylemlerini kabul eder; Following/Requested içeren çelişkili kontrol yeni eylem sayılmaz. Genel plainFollowLabels değiştirilmedi; diğer görevlerin davranışı korunur. Kullanıcı adı, görünür gerçek kontrol ve mevcut satır/kimlik doğrulama şartları sürer.
- Takip sonucu: yeni Requested hemen başarı; Following stabil pencere sonrası başarı; önce gözlenen Following→Follow gerçek revert ve üç ardışık revert durdurma kuralı korunur. Hiç Following görülmemiş,7 saniye sonrası aynı kişinin görünür Follow/FollowBack durumunun en az1 saniye kesintisiz kaldığı no-effect sonucu başarı veya günlük limit sayılmadan kişiyi o görevde atlar ve sıradaki kişiye geçer. Gizli/kayıp/çelişkili satır no-effect veya sahte başarı değildir. UNKNOWN pendingAction artık atılmaz/PAUSED yapılmaz; taze okumayla sonucu bekler, yeniden takip tıklamaz.
- Ortak görev watchdog ve kuyruk geçiş eşiği10 saniye. Gerçek ilerleme yoksa accessibility actor motor adımını aynı task/session/sayaç/aşama/pendingAction ile yeniden başlatır; kabul edilmiş takip/yorum tekrar gönderilmez. Kullanıcı istediği üzere üç kurtarma sonrası otomatik duraklatma sınırı kaldırıldı; ilerleme yoksa her10 saniye kontrol yeniden başlatılır. Manuel Durdur/Duraklat, planlı aralık ve gerçek X limit/hata korumaları otomatik yeniden başlatılmaz. Pending sonucu görünmez kaldığında sayaç uydurulmadan tekrar okunur; eksik limit tamamlanmış sayılmaz.
- Hesap seçicisi açılışında ara PROFILE/FOLLOWERS_LIST frame'i beklenen switcher görülmeden Back üretmesin: AccountNavigationGate isteğe bağlı beklenen ekranı3 saniye kadar bekler; gerçek hedef ekran görülünce hemen kalkar. Hesap taraması ve runtime menü/seçici/profil geçişleri bu kapıyı kullanır. Süre sınırı ve tam hesap kimliği doğrulaması korunur.
-20 yeni FollowResultRecovery26_56Test; FollowBack/Following/Requested ayrımı, no-effect eşik/stabilite, kayıp/çelişkili sonuç, gerçek revert,10 saniye watchdog, pending watch, manuel pause/planlıwait ve ara hesap geçiş yüzeyleri. Beklenen toplam455; yeni gerçek CI sonucu bekleniyor. Yerel diff ve SQLite5→6 PASS. versionCode104 /26.56-follow-result-recovery; applicationIdcom.atmacanext.v258/Room6 aynı. Fiziksel yeni APK testi yapılmadı. Çalışma dalıfix/26.56-follow-result-recovery yerel; kaynak/notlar main'e kaydedilecek.
- Kalıcı debug imza sorunu ve AGENTS.md'deki otomatik onay reddi sürer. Releases contents:write taslağı etkinleştirilmez; yeni APK/tam paket CI'dan aynen doğrulanıp teslim edilir. Güncelleme uyumu garanti değildir; kaldırmak yerel kayıtları siler. Eski APK/ZIP/yayınlar değiştirilmez.

## 26.55 — doğrulanmış teslim sonucu (5 Ekim 2026)

- Test edilen kaynak main commit: efde2b84dc211c515bbbfc5c83f41f80f989b785. Başarılı CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/37341767741 . 435 test; 0 başarısız/hata/atlanan. AdaptiveNavigation26_55Test içindeki18 yeni regresyon geçti; önceki417 test de geçti. Test/lint/assemble/APK imzası/manifest/paketleme ve gerçek SQLite 5→6 kontrolü başarılı. Lint0 hata/fatal,21 uyarı.
- APK manifesti com.atmacanext.v258, versionCode103 / 26.55-adaptive-navigation, minSdk26/targetSdk36; INTERNET izni ve Startup InitializationProvider yok. Bu güncel APK, 26.51–26.54 düzeltmeleri ve 7× hızın üzerine tablet uyarlamasını içerir; eski sürüm temel alınmadı.
- AtmacaNext-26.55.apk:20836060 bayt; SHA256 edafe9d542f1965356566b59f6a8e3d4ec00cbc7eb0345a5ec76c182697b75e8. AtmacaNext-26.55-TAM-PAKET.zip:20771717 bayt; SHA256 13d1030af69565aba7c0929b9555266e62c9dedb4de70fc2d367436c8bcdf2b8. Başarılı CI dosyaları aynen teslim edilir; yeniden derleme/imzalama yapılmadı.
- Dış artifact digest, tüm ZIP CRC'leri, SHA256 listeleri, kaynak arşivi commit'i, manifest sürümü ve paket içi/dışı APK eşitliği indirilen dosyalarda doğrulandı. Tam paket APK, kaynak ZIP,435 testin JUnit XML ZIP'i, manifest, NOT_DEFTERI.txt ve checksum listesini içerir. Paket notunun sonunda gerçek CI kaynağı/435 test sonucu var; hazırlık sırasında yazılmış bekleme ifadeleri tarihsel aşamadır.
- CI artifact11359141890; doğrulama raporu11358567767;3 Ocak2027'de sona erer. Kaynak/testler main'de; çalışma dalı fix/26.55-adaptive-navigation yerel. Bu sonuç notları ayrı [skip ci] commit'idir; APK kaynak commit'i efde2b84 olarak kalır. 26.54 ayrıca yeniden incelendi: kaynak b6297ce, CI37303366905 başarılı; indirilen gerçek raporda417 test/33 yeni test ve0 başarısız/hata/atlanan, digest/CRC doğrulandı.
- docs/archive-release.proposed.yml varsayılanı bu başarılı koşuya güncellendi; taslak etkin DEĞİL. GitHub Releases yayını tamamlanmadı. AGENTS.md'de kayıtlı otomatik onay incelemesi contents:write yetkili yayın workflow'unu reddetmiştir; kullanıcı bu somut kapsamı onaylamadı. Güncel sürüm/tablet talebi yayın yetkisi onayı sayılmadı; eski yayın/APK/ZIP'ler değiştirilmedi.
- Yeni APK ile fiziksel telefon/tablet/X testi YAPILMADI. Soldaki çubuğa ait görsel kaynak inceleme kanıtıdır; sentetik testler fiziksel cihaz sonucu değildir. DEVICE_TEST_PROTOCOL.md sol/sağ/dip çubuk, yatay/split pencere, dar drawer ve önceki görevler için kabul adımlarını içerir.
- Kalıcı debug imza uyumluluğu çözülmedi; CI imza kontrolü eski yüklü APK ile aynı sertifikayı kanıtlamaz. Güncelleme reddedilebilir; uygulamayı kaldırmak yerel hesap/hedef/görev kayıtlarını siler.

## 26.55 — güncel kaynak doğrulaması ve tablet gezinmesi (5 Ekim 2026)

- Kullanıcı başka ChatGPT hesabında eski sürümden devam edilmiş olabileceğini bildirdi. GitHub main API ve yerel HEAD karşılaştırıldı: b6297ceab6056ce8d140b1ee3698d1d94ad2b16e / 26.54 aynı; yerel kullanıcı değişikliği yoktu. Bu güncel temel korunmuştur. 26.54 CI 37303366905 başarılı; önceki iki derleme aynı processSnapshot değişken adı çakışması nedeniyle başarısızdı, sessionReadKey düzeltmesi son başarılı commit'tedir. Önceki kaynak hazırlama notlarındaki bekleme ifadeleri tarihsel aşamadır; 26.55 yeni CI sonucu ayrıca kaydedilecek.
- 1000033423.png konuşmada görüldü: 960×1536 tablet, solda Home/Arama/Grok/Bildirim/Mesaj çubuğu, içerik x≈130 sonrası. Görselde uygulama sürümü ve ham erişilebilirlik düğümleri görünmez. Kullanıcının isteğiyle görsel Library üzerinden okunmadı. DiscoverySearchSelector etiketli aramayı alt %35 bölgede arıyordu; Discovery kaydırmasının kökün %6/%12 x noktası sol çubuğa denk geliyordu. Cihaz adı veya sabit piksel yerine canlı erişilebilirlik semantiği/geometrisi kullanılır.
- Yeni AdaptiveNavigationEvidence: görünür/enabled/editable olmayan Home ve en az iki farklı gezinme rolü, hizalanma ve anlamlı dağılımla sol/sağ/dip çubuğunu kanıtlar. Arama önce bu çubuk içinde seçilir; etiket yoksa yalnız kanıtlanmış dikey çubukta Home altındaki tek boş ikon yuvası kullanılabilir. Belirsiz çoklu adayda tahmin yapılmaz. Mevcut resource-id ve kanıtlı alt gezinme yedeği korunur. Profilin üst arama büyüteci global arama sayılmaz.
- ListGesture tüm fallback kaydırmalarında gerçek display ile kırpılmış alanı, kanıtlı gezinme çubuğunu dışarıda bırakarak kullanır. Böylece yorum/profil sol medya-güvenli şeridi artık içerik alanının soluna bağlıdır. Telefonun alt gezinmesi de kaydırma alanından ayrılır; sağ çubuk ve offset/split-window kenarları desteklenir. Çubuk kanıtı yoksa alan icat edilmez.
- Hesap menüsü avatar bölgesi içerik paneline göre bulunur; semantik menü ilk tercihtir. Hesap seçici konum yedeği, tam @handle ve en az iki drawer menü etiketi içeren en küçük gerçek üst kapsayıcıya bağlanır; tablette tam pencerenin sağındaki arka plana dokunulmaz. Sonraki ekran ve hesap kimliği doğrulaması hâlâ zorunludur.
- Önceki 26.51–26.54 yorum alıntısı, yalnız yorumla eşleşen medya atlama, ana yorumlara dönüş, no-follow/Mesaj gönder atlama, Requested/Beklemede sonucu, hedefte fazladan Back yasağı, tam hesap doğrulaması, toplu final Atmaca dönüşü, aynı listeden yeni kaynak, bounded hata kurtarma ve ortak hareketsizlik korumaları korunur. En hızlı · 7× ve kaydedilmiş manuel hız tercihleri korunur; gerçek X yüklenme süresi 7× garanti edilmez.
- AdaptiveNavigation26_55Test: 18 sentetik regresyon; görsele benzeyen sol çubuk, sağ çubuk, dört ölçek, yatay pencere, içerik şeridi, dip çubuğu, etiketsiz/çoklu/gizli/disabled/editable aday, profil büyüteci, yetersiz çubuk kanıtı, gönderi metni, offset pencere, bilinmeyen düzen ve yinelenen semantik. Bunlar gerçek cihaz dökümü değildir. Önceki 417 test ile beklenen toplam435; gerçek sonuç bekleniyor. Tarihsel 26.53 test sayısının 33 yazılması düzeltildi: gerçek yeni regresyon32, toplam384.
- versionCode103 / 26.55-adaptive-navigation, applicationId com.atmacanext.v258 ve Room6 aynı. Çalışma dalı fix/26.55-adaptive-navigation yerel. Yerel diff ve SQLite 5→6 kontrolü PASS. Fiziksel telefon/tablet/X testi yapılmadı; her X erişilebilirlik sürümünde başarı iddiası yok. Cihaz protokolüne sol/sağ/dip ve hesap paneli senaryoları eklendi.
- Kaynak/test/notlar main'e kaydedilecek; CI APK ve tam paket ayrıca doğrulanıp teslim edilecek. Kalıcı debug imza sorunu sürer; güncelleme reddedilebilir, kaldırmak yerel kayıtları siler. AGENTS.md contents:write otomatik yayın engeli sürer; taslak etkinleştirilmez, eski APK/ZIP/yayınlar değiştirilmez.

## 26.54 — hesap seçicisi, aynı listeden kaynak zinciri, hata kurtarma ve 7× hız (5 Ekim 2026)

- Temel main: 2a4976816cf22f26ab9d1acee9a1707b372c193c (26.53 teslim notları). Kullanıcı 14:04–14:09:51 logunu verdi. Hesap taramasında ilk @atmaca2025 seçimi sonrası VERIFY_DRAWER/ACCOUNT_SWITCHER aşamasında yaklaşık 19–26 saniye arasında tekrar tekrar home bağlantısı çağrılıyor. Kullanıcı manuel müdahaleden sonra taramanın ilerlediğini bildirdi; müdahalenin tam zamanı logdan ayrı belirlenemez. Sonra beş hesap başarıyla kaydediliyor ve 14:06:22 Atmaca dönüşü doğrulanıyor.
- Aynı logdaki ilk görev @xhesaplar1 15/15 tamamlanıyor; QUEUE_HANDOFF ile @ezeldestan seçilip tam kimlik doğrulanıyor. İkinci görev 14:09:51.057'de 10/15; ardından dikey liste eylemi reddediliyor, SNAPSHOT_ERROR IllegalArgumentException ve PAUSED oluşuyor. Bu durma kuyrukta ikinci hesaba geçilememesi değildir; kaydırma/ekran hatası sonrası kurtarma yolunun motoru durdurmasıdır. Eski log hata yığını/mesajı içermediğinden IllegalArgumentException'ın tam kaynağı kesin kanıtlanamaz.
- Kaynakta ListGesture ve GestureClick StrokeDescription oluşturmayı try dışında yapıyor; sanal/off-screen satırların negatif merkezleri de harekete taşınabiliyor. Android'in resmi StrokeDescription belgesinde hareket sınırlarının negatif olmaması şartı var: https://developer.android.com/reference/android/accessibilityservice/GestureDescription.StrokeDescription . ListGestureGeometry, gerçek ekran/display sınırlarını ve kullanıcı satırlarını kırpar; negatif/tamamı ekran dışı/boş/NaN/sonsuz koordinat engellenir. Constructor da hata yakalama içine alındı. Stale liste node eylemi ACTION_REJECTED olur, görünür alan hareketi veya taze okuma denenir. Bunlar gözlenen hatayı üretebilen kaynak yollarıdır; yeni telefonda başarı kanıtı olarak sunulmaz.
- Hesap ekleme ve görev hesabı değiştirmede closeAccountSwitcher kullanılır: cache yenilenir, yalnız güncel X hesabı seçici yüzeyi iki kez doğrulanınca görünür Geri veya sheet kapatma uygulanır. Güncel ekran HOME ise Geri yok; home deep-link tekrar döngüsü kaldırıldı. SETTLE, hesap kimliği/sayaçlarını menüden doğrulama ve toplam/aşama sınırları korunur. Ayar hızının hesap taramasında etkisiz kalmasına yol açan nextActionAt sabit süresi düzeltildi; bekleme deadline ve tick aynı ölçeklenmiş süreyi kullanır, tekrar ölçeklenmez. AccountNavigationGate, hızlı polling aynı ekranı görürken kabul edilmiş menü/seçici tıklamasını 1,5 saniyeye kadar tekrar göndermez; gerçek ekran değiştiğinde gate hemen kalkar. Menü açılıp ikinci dokunuşla kapanma riski böyle engellenir.
- Onaylı listede yeni Takip et kalmadığında aynı açık liste LOCATE_SOURCE_ROW aşamasına geçer; Geri, own-profile restart veya hesap değişimi yapılmaz. Öncelik o anki görünür kullanıcı adlarından rastgele başka profil; yeni profil tam kimlikle doğrulanır → takipçileri → Onaylı sekmesi → kalan limit. Takip ediliyor/Beklemede/no-button kişiler kaynak olabilir, takip düğmesi kullanıcı adı kanıtı değildir. Kendi hesap/ziyaret edilmiş/kapalı/disabled/ekran dışı satır dışlanır. Görünür kaynak yoksa yalnız aynı liste içinde yukarı kaydırılır. Sonsuz profil döngüsü ziyaret kümesiyle engellenir; gerçekten yeni kaynak yoksa eksik sayaç başarı yazılmadan korunur.
- SnapshotRetryPolicy tüm görevler ve hesap taramasında geçici RuntimeException için üç taze okuma denemesi yapar; dördüncü kesintisiz hata açık duraklama/iptal verir. onSnapshotReadFailure mevcut stage/account/session/verified counter ve pendingAction'ı korur; belirsiz takip/yorum/beğeni yeniden gönderilmez, yalnız sonuç tekrar okunur. SNAPHOT_ERROR artık en fazla altı stack frame içerir; kullanıcı metni/özel veri/credential loglanmaz. Her görev türü ve tarama cache/refresh taze root yolunu kullanır. Kısa SystemUI/klavye kökü 2,5 saniye beklenir; Android izin ekranı veya gerçekten başka uygulamaya geçiş bu grace kapsamına alınmaz.
- Ortak 20 saniye watchdog, ekran UNKNOWN/known gürültüsünü veya değişmeyen görüntüye gönderilen kaydırmayı ilerleme saymaz. listScrolls yalnız yeni viewport gözleminde artar. Kurtarma aynı accessibility actor üzerinde aynı task/session kontrolüyle yapılır; stop/resume, Atmaca'ya dönüş ve hesap baştan seçimi yok. Pending işlem korunur. Onaylı liste işleminde hareketsizlik varsa aynı listeden kaynak zinciri aranır. Değişmeyen ilerlemede üç yerinde kurtarma sonrası açık duraklama vardır. Kullanıcının duraklat/durdur, ekran kilidi, gerçek belirsiz sonuç ve rate-limit kuralları korunur. Toplu kuyruk geçiş koruması ve final Atmaca dönüşü 26.53'ten korunur.
- Kullanıcı ek isteği: hesap ekleme ve tüm görevler 7× hızlı, ayarlarda en hızlı seçenek. AutomationSpeedPreset: işlem 71 ms (nominal beklemeler tam /7), hesap 257 ms, görevler arası 214 ms. Yeni sürümde eski hız tercihi etkin 7× presetine geçer; kullanıcı bu sürümde çalışma süresini yeniden kaydederse yeni tercihi kalıcı korunur. Ayarlarda En hızlı · 7× düğmesi üç alanı birlikte doldurur; Kaydet ile uygulanır. Yeni kurulum/upgrade varsayılanı zaten 7×. Hız; takip, unfollow, yorumcu/retweetçi, alıntı/etkileşim, hesap tarama/değiştirme için ortak kullanılır. Takip başarı sonucu en az iki güncel gözlem ve hızla ölçekli 250–2000 ms kararlı pencere ister. X yüklenme/ağ süresi /7 hızlanmış kabul edilmez; tüm görevin gerçek elapsed süresine yedi kat garanti verilmez. Görev/döngü limiti, per-account günlük limit ve 120 dk hedef yaş kuralları değiştirilmedi.
- Yeni SyncChainSpeed26_54Test: 33 regresyon; seçili ilk hesap sheet'i, HOME Back engeli, hesap settle, negatif/sanal/kısmi satırlar ve display/yatay/dikey geometri, stale native scroll fallback, görünür/rastgele/ziyaret/kendi/ilişki kontrolü kaynak ayrımı, gerçek controller'da ikinci hesap 10/15 korunması, bounded retry, tüm desteklenen görevlerde gerçek controller read recovery ve yeni hesap state temizliği, pending takip nesnesinin aynen korunması, kullanıcı pause, kısa sistem kökü, watchdog noise, upgrade/sonraki manuel hız tercihi, tam /7 timing ve hızlı sonuçta revert ayrımı. Sentetik node örnekleri gerçek cihaz ağacı diye sunulmaz. Mevcut watchdog regresyonu ekran gürültüsünün ilerleme sayılmaması şartına güncellendi.
- Değişen dosyalar: AccountSyncController, AtmacaAccessibilityService, AutomationRuntime, ListGesture/GestureClick/ListViewportController, AutomationStallPolicy/AutomationForegroundService, AutomationTuning/TaskOrchestrator/VerifiedFollowPolicy, SettingsStore ve üç ayar yüzeyi. Yeni yardımcılar AccountNavigationGate, AccountSelectionReturnPolicy, ListGestureGeometry, SnapshotRetryPolicy, ForegroundReadPolicy, VerifiedSourcePolicy, AutomationSpeedPreset ve yeni test dosyası. versionCode102 / 26.54-sync-chain-speed; applicationId com.atmacanext.v258, Room6 ve toolchain korunur. Çalışma dalı fix/26.54-sync-chain-speed yereldir; kaynak/testler main'e kaydedilecek.
- Yerel git diff --check ve gerçek SQLite 5→6 kontrolü PASS. Android SDK/Gradle yerelde yok; gerçek test/lint/APK sonucu GitHub Actions'tan alınacak, henüz bekleniyor. 26.54 yeni APK ile fiziksel Android/X testi YAPILMADI. Kabul: manuel müdahale olmadan beş hesabı tara; beş hesaplı onaylı takipte ikinci hesabın 10/15 az listesinden aynı listede başka kaynak → 15/15 → üçüncü hesap; tüm görevlerde gerçek hareketsizlik ve geçici ekran hatası; 7× Kaydet ve tekrar açılışta korunma.
- Kalıcı debug imza çözülmedi; eski APK üzerine kurulum reddedilebilir, uygulamayı kaldırmak yerel kayıtları siler. AGENTS.md'deki contents:write workflow etkinleştirmesi açık onay engeli hâlâ geçerli; bu hata/hız talebi yayın yetkisi onayı değildir. Etkin build workflow yalnız contents:read; arşiv yayın taslağı etkinleştirilmez. Eski sürümler silinmez/değiştirilmez.

## 26.53 — doğrulanmış teslim sonucu (5 Ekim 2026)

- Test edilen kaynak main commit: bb7f9e4ffcf5071be632e6b5df0e827d8b6cf6f2. Başarılı CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/37299334945 . İndirilen JUnit XML'lerinde 384 test; 0 başarısız, hata veya atlanan. BatchCommentReturn26_53Test içindeki 32 yeni regresyonun tamamı geçti. Paket içindeki JUnit sonuçları aynı 384 testtir. Önceki 352 test de geçti. İlk 378-test koşusunun tek başarısız controller bağlantı testi ve düzeltmesi aşağıdaki kaynak notunda kayıtlıdır.
- SQLite 5→6 kontrolü, test/lint/assemble, APK imzası, manifest ve paketleme başarılı. Lint 0 hata/fatal, 21 uyarı. Manifest com.atmacanext.v258 / versionCode101 / 26.53-batch-comment-return / minSdk26 / targetSdk36; INTERNET izni ve Startup InitializationProvider yok. Yeni APK ile fiziksel Android/X test sonucu değildir.
- AtmacaNext-26.53.apk: 20819680 bayt; SHA256 bf740883e9fb1000efbb66719b7f3e7ab4c5e3a6c0950289bd558c35d15d0e0c. AtmacaNext-26.53-TAM-PAKET.zip: 20715949 bayt; SHA256 07530966f7697aa3557eb0b319428d443dc06269f7ad09a3663fb51f6a4b7cfd. Başarılı CI dosyaları aynen teslim edilir; yeniden derleme veya imzalama yapılmadı.
- Dış artifact hash'leri GitHub metadata digest'iyle eşleşir. Dış/ iç ZIP ve APK CRC'leri, tüm iç/dış SHA256 listeleri ve paket içi/dışı APK eşitliği doğrulandı. Kaynak ZIP git comment'i test edilen commit ile eşleşir; altı ana değişen kaynak/test dosyası ayrıca git show ile byte byte karşılaştırıldı. Tam paket kaynak ZIP, APK, test XML ZIP, manifest, NOT_DEFTERI.txt ve iç checksum içerir. Paket notunun sonunda gerçek kaynak commit'i ve 384-test CI sonucu vardır; baştaki CI bekleme notu kaynak hazırlama aşamasıdır. Repo SHA256SUMS.txt CI dist dosyalarını tanımlar; repo kökündeki daha güncel not metnini değil, paket içindeki CI footer'lı NOT_DEFTERI.txt dosyasını hash'ler. Tam ZIP'in kendi hash'i dış listededir.
- APK/tam paket artifact 11341930167; rapor artifact 11341835247; son kullanma 3 Ocak 2027. Actions kayıtları sürelidir. Kaynak/testler main'de; çalışma dalı fix/26.53-batch-comment-return yerelde. Sonuç notları ve checksum'lar daha sonraki yalnız teslim [skip ci] commit'inde main'e kaydedilir; APK'nın kaynağı yukarıdaki bb7f9e4ffcf5071be632e6b5df0e827d8b6cf6f2 olarak kalır.
- docs/archive-release.proposed.yml, başarılı 37299334945 koşusunu varsayılan kullanacak şekilde güncellendi. Taslak etkin DEĞİL; GitHub Releases yayını tamamlanmadı. AGENTS.md'deki contents:write iş akışı etkinleştirmesi için somut onay beklenir. Bu hata düzeltme talebi yayın yetkisi onayı sayılmadı; eski APK/ZIP/yayınlar değiştirilmedi.
- Fiziksel yeni 26.53 testi YAPILMADI. Kullanıcının 1000033391.mp4 videosu önceki çalışmanın kanıtıdır; sürüm numarası görünmez. İlk kabul: iki hesap/Limit1/Tekrar1; ilk işin Gönderi/listesinden ACCOUNT_RETURN ile hesap menüsüne, ikinci tam @handle ve iş, final QUEUE_RETURN ve Atmaca görünürlüğü. Mesaj gönder/no-follow yorumunda COMMENT_SKIP_NO_FOLLOW→COMMENT_RETURN PARENT; alt yanıt aksiyonu yok ve ana listedeki sonraki metin yorumundan devam. Onaylı listede yeni Beklemede sonucu FOLLOW_REQUEST ile bir sayılır ve sonraki kişi/hesap. Ayrıntılı protokol DEVICE_TEST_PROTOCOL.md içinde.
- Kalıcı debug imza uyumluluğu çözülmedi. CI apksigner APK'nın kendi imzasını doğrular; eski kurulumla eşit sertifika kanıtlamaz. Güncelleme reddedilebilir; uygulamayı kaldırmak yerel hesap/hedef/görev kayıtlarını siler. Anahtar/kimlik bilgisi eklenmedi.

## 26.53 — toplu hesap geçişi, alt yorum koruması ve Beklemede sonucu (5 Ekim 2026)

- Kullanıcı 1000033391.mp4 (228,66 sn, 1080×2400) videosunu gönderdi. İlk hesap görevi bittikten sonra X'te kalındığını, yaklaşık 2:45–2:50 arasında kendisinin Atmaca'ya döndüğünü bildirdi. Tüm görevlerde hesap geçişi ve final Atmaca dönüşünün kontrolünü; açılan yorumun alt yanıtlarına girilmemesini; Takip et yoksa/Mesaj gönder vb. varsa geri dönüp aynı ana yorumlarda devam edilmesini istedi. Onaylı kullanıcı takipte yeni isteğin Beklemede durumunda durulmamasını istedi. Bu talep, 26.52'deki düğme yoksa PAUSED davranışını değiştirir; açılmayan metin yorumu, belirsiz gönderim ve doğrulanmamış takip sonucu için mevcut korumalar devam eder.
- Video incelemesi: yaklaşık 146 sn yorumcu başlığında Takip et, 148–160 sn Takip ediliyor ve aynı Gönderi ekranı. 162 sn son uygulamalar, 164–168 sn ana yorum listesi, 170–174 sn Atmaca görev ekranı. 171 sn ekranı: toplu görev 2 hesap/2 alt iş, toplam 1/2; @xhesaplar1 tamamlanmış, @bildirimhaber1 sırada, VERIFY_ACCOUNT ve X ön plandan çıktı mesajı. 178–190 sn HOME→çekmece→hesap seçici→ikinci hesabın kendi profili; 218 sn Sessiz İstila @sessizistila58 başlığında Mesaj gönder ve aşağıda üç farklı alt yanıt. Videoda sürüm numarası veya yeni ham erişilebilirlik ağacı yok; onaylı takip/Beklemede çalışması bu videoda görünmez, kullanıcı bildirimidir. Kullanıcının müdahale zamanı kendi beyanıyla ayrıca kaydedildi; kare incelemesinin yaklaşık zamanı farklı olabilir.
- Kaynak nedeni: verifyTargetAccount, önceki görevin Gönderi/listesinden ve doğrulanmayan profilden X home bağlantısını her okumada yeniden çağırıyordu. Bağlantı kabul edildiği hâlde görünür ekran değişmezse bu dalda ne gerçek Back ne de süre/deneme sınırı vardı. İkinci alt işin seçilmiş olması, X hesabının değişmiş olduğunu kanıtlamaz. Yeni ortak AccountVerificationReturnPolicy: eski Gönderi/etkileşim/takipçi/takip edilen/onaylı liste/profil/oluşturucu yüzeyinden X içindeki Geri ile menüye dönüş; adımlar arası en az 1 sn yerleşme, en fazla 6 Back veya 12 sn ardından sınırlı hesap kurtarma. HOME/çekmece/hesap seçicide fazladan Back yok; UNKNOWN ancak gerçek Back kontrolüyle geri döner. Aktif tam @handle çekmecede ve kendi profilde doğrulanmadan görev aksiyonu yapılmaz. Aynı yol bütün desteklenen görev türlerinin başlangıç, tekrar ve hesap geçişinde çalışır.
- TaskOrchestrator: tamamlanan runtime'ın son doğrulanmış sayacı ve durumu, sonraki start/stop öncesinde doğrudan kaydedilir; bağımsız StateFlow kayıt okuyucusunun anlık tamamlanmayı atlamasına bırakılmaz. Terminal kuyruk satırına ait gecikmiş runtime okumaları geçişi iptal edemez. İlk hesabın işi tamamlanınca sıradaki seçili alt iş X içinde başlatılır; sadece finalde Atmaca dönüşü yapılır. Final dönüşün callback sonucu QUEUE_RETURN ile kaydedilir; eski kuyruğun dönüş callback'i yeni aktif kuyruğu etkileyemez. Mevcut ana iş parçacığı/son uygulama kartı/dönüş bildirimi yolları korunur; X'i zorla kapatma eklenmedi.
- Alt yorum koruması: CommentDetailEvidence, birleşik veya ayrı @handle+süre biçimindeki ilk alt yanıt başlığını ve Alakalı/Relevant gibi ayırıcıyı gerçek sınır kabul eder. Üst sağ fallback bu sınırı aşamaz. Üst yazar başka kişiyse fallback ile o kişi takip edilemez. Aynı bağlı seçici hem dokunmada hem takip sonucu okumada kullanılır; alt yanıtın Takip et/Takip ediliyor düğmesi açılan yorumcunun sonucu olamaz.
- Takip et yoksa, Mesaj gönder/Abone ol vb. varsa veya uygun başlık kontrolü bulunmuyorsa, açık yorumun yerleşmesine 1,2 sn pay verilip yalnız seçilmiş yorum anahtarı işlenmiş/atlanan olarak kaydedilir; başarı sayacı artmaz. Yeni CommenterReturnPolicy ile ana yorumlara geri dönülür; önceki görünür diğer metin yorumları kaydırmadan tüketilir. Ana yorum/ hedef profil zaten görülüyorsa fazladan Back yok. En fazla üç aralıklı Back, belirsiz dönüşte korunmuş ilerleme ve açık PAUSED nedeni vardır. Seçilen yorumun anahtarı tek başına, onun alt yanıt ekranından ana yorumlara dönüş kanıtı olamaz; kaydedilmiş gerçek ana yazar ve eski satır kanıtları kullanılır.
- Beklemede: VerifiedFollowPolicy bu sonucu zaten SUCCESS sayıyordu, fakat XUiActions.isRelationshipActionNode yalnız Follow/Following etiketlerini kabul ederek Requested/Beklemede düğümünü okumadan eliyordu. Yeni RelationshipActionEvidence ve gerçek rowHasAny/relaxed seçicisi, Requested etiketlerini ve görünür disabled/nonclickable ilişki durumlarını yalnız sonuç okumada kabul eder; yeni Follow eyleminde enabled/gerçek kontrol şartı kalır. Sekme/gizli satır/başka kişinin düğmesi sonuç değildir. Yeni isteğin Beklemede sonucu bir doğrulanmış işlem sayılır; onay beklemeden sıradaki uygun kişi, limitte sıradaki görev/hesap. Önceden Beklemede olan kişi tekrar takip edilmez. Üç gerçek Following→Follow geri dönüşündeki mevcut hesap durdurma kuralı değiştirilmedi. Link bazlı doğrudan takipte Requested sonucu da aynı biçimde kabul edilir.
- Son gözden geçirme: AtmacaRepository, düşük sayaçlı eski okumaları zaten engelliyordu fakat aynı sayaçta eski PAUSED/RUNNING okuması COMPLETED kaydını geri çevirebiliyordu. TaskProgressWritePolicy, tamamlanmış satıra yalnız tamamlanmış ve düşmeyen ilerleme kabul eder; kullanıcı görevi açıkça sıfırladığında yeni QUEUED kayıt yeniden çalışabilir. İlk CI 37298782697 (9ddf03686176cc593ba81f4a01fd16eeab8482fe) 378 testte 1 başarısız verdi: gerçek controller ile tüm görev türü testi FOLLOW başlatırken Android stub Uri.parse sonucu null olduğu için durdu. Üretim bağlantı kontrolü standart java.net.URI ile aynı izinli http/https X/Twitter hostlarına taşındı; JVM/Android aynı doğrulama kodunu kullanır. Altı yeni bağlantı ve kalıcı sonuç testi eklendi. Bu başarısız koşudan APK teslim edilmedi.
- Yeni BatchCommentReturn26_53Test: 32 regresyon; Mesaj gönder/no-button/diğer kontroller ve yakın alt yanıtlar, ayrı süre başlığı, yanlış üst yazar, doğru üst takip, disabled Requested/Following, Requested açıklaması, gizli/sekme/disabled Follow olumsuz örnekleri, isteğin revert zincirini kesmesi, eski görevin tüm X yüzeylerinden menüye dönüşü ve sınırları, ana yorum/ hedefte ekstra Back yasağı, alt yorumun tek anahtarıyla sahte dönüşün engellenmesi, tüm mevcut görev türleri için iki hesaplı sıra/final ve controller'ın iki dönüş yığınını temizlemesi, tüm link görevlerinin gerçek başlangıcı, doğru/bozuk/yabancı URL'ler ve gecikmiş kayıt/kalıcı tamamlanma/sıfırlama. Video düzenine benzeyen node örnekleri sentezdir; gerçek cihaz node dökümü olarak sunulmaz.
- versionCode101 / 26.53-batch-comment-return; applicationId com.atmacanext.v258 ve Room v6 korunur. Temel main 70e8004cf009915a861c926aee145e1af9202735 (26.52 teslim notları). Çalışma dalı fix/26.53-batch-comment-return yerelde. Değişen kaynaklar AutomationRuntime, TaskOrchestrator, CommentDetailEvidence, DiscoveryViewportEvidence, XUiActions, XUiVocabulary; yeni AccountVerificationReturnPolicy, CommenterReturnPolicy, RelationshipActionEvidence, TaskProgressWritePolicy ve regresyon dosyası; AtmacaRepository kayıt kapısı. Sürüm, salt-okuma build workflow ve ayrıntılı notlar güncellenir.
- Yerel git diff --check ve gerçek SQLite 5→6 kontrolü geçti. 26.53 test/lint/APK/imza/manifest başarılı; 384 testin gerçek sonuçları yukarıdaki doğrulanmış teslim başlığındadır. Yeni APK ile fiziksel Android/X testi YAPILMADI. DEVICE_TEST_PROTOCOL.md içinde yeni kabul senaryoları var.
- Kalıcı debug imza uyumluluğu çözülmedi; eski APK üzerine kurulum reddedilebilir, kaldırmak yerel hesap/hedef/görev kayıtlarını siler. Kaynak/testler main'e kaydedildi. Releases contents:write workflow için AGENTS.md'deki somut onay koşulu devam eder; bu yeni düzeltme talebi yetki onayı değildir. Taslak etkinleştirilmez ve eski APK/ZIP'ler değiştirilmez.

## 26.52 — doğrulanmış teslim sonucu (5 Ekim 2026)

- Test edilen kaynak main commit: 7e5b34890d78b7d8dd272014543ba74beb5b1660. Başarılı CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/37293523368 . İndirilen JUnit XML'lerinde 352 birim test; 0 başarısız, hata veya atlanan. CommentMediaReturn26_52Test içindeki 18 yeni regresyonun tamamı geçti. Paket içindeki test XML'leri aynı 352 sonucu içerir. İlk 26.52 koşusu 37293145203 de başarılıydı; son koşu, aynı yazarın medya ve metin yorumlarını seçilmiş yorum anahtarıyla ayıran ek düzeltmeyi de kapsar.
- SQLite 5→6 geçiş kontrolü, test/lint/assemble, APK imzası, manifest ve paketleme adımları başarılı. Lint 0 hata/0 fatal, 21 uyarı. APK manifesti com.atmacanext.v258, versionCode100 / 26.52-comment-media-return, minSdk26/targetSdk36; INTERNET izni ve Startup InitializationProvider yok. Bu sonuç fiziksel X cihaz testi değildir.
- AtmacaNext-26.52.apk: 20803296 bayt; SHA256 58d7d97b3b03085a6ab1ad3c5826806693220f5f0e4da9e6acaf69ca5c43cdbf. AtmacaNext-26.52-TAM-PAKET.zip: 20686235 bayt; SHA256 f0ea0760f2c42ca1c1086908e648bba708273ca0cbe72563627fe2536de1ff11. APK yeniden derlenmedi veya imzalanmadı; başarılı CI dosyaları aynen teslim edilir.
- Tam paket APK, kaynak ZIP, test XML ZIP, manifest, NOT_DEFTERI.txt ve iç SHA256 listesini içerir. Kaynak ZIP git comment'i test edilen commit ile eşleşir. Dış artifact, APK ve tüm iç ZIP CRC'leri, SHA256 listeleri ve paket içi/dışı APK eşitliği indirilen dosyalarda doğrulandı. Paket notunun sonunda gerçek CI commit'i ve 352 test sonucu bulunur; kaynak hazırlanırken yazılmış bekleme notları tarihsel aşamayı anlatır. Repo kökündeki SHA256SUMS.txt gerçek CI dist dosyalarının hash'lerini içerir; paketin kendi hash'i dış listededir.
- APK/tam paket artifact 11337423963; doğrulama raporu artifact 11338060227; son kullanma 3 Ocak 2027. Bunlar süreli Actions kayıtlarıdır. GitHub Releases yayını bu oturumda tamamlanmadı. Kaynak ve testler main'de; çalışma dalı fix/26.52-comment-media-return yerelde. Bu doğrulanmış sonuç notları daha sonraki yalnız teslim commit'inde [skip ci] ile main'e kaydedilir; APK'nın kaynak commit'i yukarıdaki 7e5b34890d78b7d8dd272014543ba74beb5b1660 olarak kalır.
- docs/archive-release.proposed.yml, başarılı 37293523368 koşusunu varsayılan kullanacak şekilde güncellendi; taslak etkin DEĞİL. AGENTS.md'deki contents:write workflow etkinleştirmesi için somut kullanıcı onayı hâlâ beklenir. Yeni hata bildirimi ve bu düzeltmeye devam talebi yayın yetkisi onayı sayılmaz; eski Releases veya APK'lar değiştirilmedi.
- Yeni 26.52 APK ile fiziksel Android/X testi YAPILMADI. 1000033389.mp4 önceki çalışmanın kanıtıdır; sürüm numarası görünmez. İlk kabul: metin/resim/metin/GIF/metin sırası ve Limit5; yalnız medya satırlarının atlanması, aynı yazarın ayrı metin yorumunun işlenmesi, eksik limitte aynı hedef profilinde sonraki gönderi, retweetçi liste→gönderi→hedef profil dönüşü ve ikinci hesaba temiz geçiş. DEVICE_TEST_PROTOCOL.md senaryoları korunur.
- Kalıcı debug imza uyumluluğu çözülmedi. CI apksigner yeni APK'nın kendi imzasını doğrular; eski yüklü APK ile aynı sertifikayı kanıtlamaz. Güncelleme reddedilebilir; uygulamayı kaldırmak yerel hesap/hedef/görev kayıtlarını siler. Anahtar veya kimlik bilgisi eklenmedi.

## 26.52 — yorumcu medya atlaması ve hedef profilinde devam (5 Ekim 2026)

- Kullanıcı 1000033389.mp4 (93,96 sn, 1080×2400) videosunu gönderdi. Yorumcu takipte yalnız resim/GIF/video paylaşan yorumların atlanmasını, limit dolmadığında hedef profilinden tamamen çıkılıp yeniden hedef aranmamasını istedi. Retweetçi takipte de gereksiz hedef çıkışı olduğunu bildirdi. Bu yönlendirme 26.51'in Yorum Alıntısı çalışmasının ardından ek düzeltmedir; önceki değişiklikler korunur.
- Video: yaklaşık 30–35 sn AVG yorum detayı; 37–50 sn aynı ana yorum görünümü; 53 sn Saye, Ender, Leao1905, Sessiz İstila ve Egeliyik gibi metin yorumcuları görünür. Sonraki kaydırmada bu metin satırlarının çoğunun açılmadan geçildiği görülür; 70–75 sn Murat, 90–94 sn YusufHerki detayı açılır. Videoda Atmaca sürüm numarası/görev sayacı ve retweetçi çalışması görünmez; yeni APK cihaz başarısı veya tam skip nedeninin erişilebilirlik kanıtı diye sunulmaz. Retweetçi belirtisi kullanıcı bildirimidir. Yeni ham node raporu verilmedi.
- Kaynak incelemesi: ReplyMediaEvidence, satırla yalnız kesişen önceki görseli, geniş medya atasını, küçük ve genel Fotoğraf etiketli avatarı veya metinde geçen video/fotoğraf/GIF sözcüğünü medya sanabiliyordu. Medya düğümünün başlangıcı gerçek yorum başlıkları arasındaki banda ait olmalı; avatar ve küçük composer kontrolleri ayrı tutulur, gövde metni medya değildir. Son yorum bandı inline giriş/end işaretinden önce biter. Yalnız medyalı yorumun anahtarı atlanır; aynı kişinin başka metin yorumunu medya satırı yüzünden engellemez. Açma/alternatif dokunuşlar yalnız seçilmiş yorum anahtarına bağlanır; aynı yazarın önceki medyalı satırına yanlışlıkla yeniden dokunulmaz.
- Görünür uygun metin yorumcuları kaydırmadan önce sırayla tüketilir. Yorumcuya tıklama başarısızlığı artık skippedHandles kaydı yapmaz: üç sınırlı dokunuş, ardından PAUSED ve korunmuş ilerleme. Kabul edilmiş dokunuş ana yorum ekranında kalırsa aynı yorumun metin alanına iki alternatif dokunuş denenir. Açılmış alt ekran doğrulanmadan ana hedefin Takip et düğmesine basılmaz. Takip düğmesi/kimlik/yükleme doğrulanamazsa kullanıcı sessizce atlanmaz; duraklama nedeni gösterilir. Zaten Takip ediliyor/Beklemede, kendi hesap/hedef ve işlenmiş kişiler doğal olarak yeni takip değildir. Kısaltılmış ve tam kimliği okunamayan metin yorumu başka hesaba tahminle dokunmadan PAUSED olur.
- Back sonrası CommenterViewportPolicy bekleyişi artık runtime'da gerçek kaydırmadan önce uygulanır. Bir bekleme, başarısız kaydırma/liste sonu diye üçe sayılıp gönderinin erken terk edilmesine yol açmaz. ListGesture içindeki ikinci guard sayımı kaldırıldı; yorum sonu ve güvenli sol şerit davranışı korunur.
- nextDiscoveryTweet, mevcut taze ekranı okumadan Geri'ye basıyordu. RETURN_DISCOVERY_TARGET da altı saniye/iki denemede yeniden hedef aramasına dönüyordu. Yeni DiscoveryReturnPolicy: hedef görünüyorsa doğrudan SCAN; yalnız Gönderi/Etkileşim alt ekranında aralıklı Geri; profil/Home/UNKNOWN'da kör Geri yok. Hedefe varıldıktan sonra fazladan Geri yok, mevcut profil konumu/ilerleme korunur. Belirsiz dönüşte hedef yeniden aranmaz; PAUSED. Yorumcu ve retweetçi aynı düzeltmeyi kullanır. NavigationSurfaceEvidence, eski TWEET_DETAIL sınıflandırması kalmış olsa da gerçek profil yüzeyinde Geri'yi engeller.
- Ana yorumlara dönüş doğrulanamadı diye gönderi otomatik terk edilmez. Hedef profil zaten açılmışsa doğrudan aynı hedefte sonraki uygun gönderi taranır. Orijinal hedef gönderisi için en az 120 dakika kuralı, görev limiti ve yalnız doğrulanmış takip sayımı korunur.
- Yeni CommentMediaReturn26_52Test: gerçek medya/metin/komşu görsel/atasal alan/avatar/composer ayrımı, videodaki altı metin başlığının okunması, aynı yazarın medya/metin yorum anahtarları, retweetçi liste→gönderi→profil geri yığını, profil/home/belirsiz ekranlarda kör Geri yasağı, eski ekran etiketiyle gerçek profil korunması, 120 dk kuralı ve ikinci hesapta retry/skip/return state temizliği. 18 yeni test ve toplam 352 test geçti; gerçek sonuçlar yukarıdaki doğrulanmış teslim başlığındadır.
- versionCode100 / 26.52-comment-media-return; applicationId com.atmacanext.v258 ve Room v6 korunur. Çalışma dalı fix/26.52-comment-media-return yereldir; kaynak/testler main'e kaydedildi. Değişen dosyalar AutomationRuntime, XTweetInspector, ReplyMediaEvidence, ListGesture, NavigationSurfaceEvidence; yeni DiscoveryReturnPolicy ve regresyon dosyası; sürüm/workflow/notlar.
- Yerel git diff --check ve gerçek SQLite 5→6 kontrolü geçti. Derleme/birim test fiziksel X testinden farklıdır. 26.52 ile yeni fiziksel cihaz testi YAPILMADI. İlk cihaz kontrolü: metin/görsel/metin/GIF/metin sıralı yorumlar ve Limit5; yalnız medya satırları atlanmalı. Bir gönderide limit dolmazsa ana hedefte sonraki gönderi; retweetçi listesi→gönderi→hedef profili ve burada durulması; ikinci hesaba geçiş ayrıca denenmeli.
- Kalıcı debug imza sorunu değişmedi; önceki kurulumla güncelleme uyumu garanti değildir, kaldırmak yerel kayıtları siler. 26.51 Releases workflow onay sorusuna yanıt henüz verilmedi; yeni hata bildirimi yayın yetkisi onayı sayılmaz. contents:write workflow etkinleştirilmeyecek; APK ve tam ZIP hazırlanıp kaynak/notlar GitHub'a kaydedilecek, süreli artifact kalıcı Releases diye sunulmayacak.

## 26.51 — doğrulanmış teslim sonucu (5 Ekim 2026)

- Test edilen kaynak main commit: 7df763bcbe58fc79878d391b641ebdcf757b11aa. Başarılı CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/37289341028 . 334 birim test; 0 başarısız, hata veya atlanan. Bunların 23'ü yeni Yorum Alıntısı/form/hedef/kuyruk/kayıt regresyonudur. Gerçek SQLite üzerinde iki eski v5 tablo biçiminin geçiş kontrolü geçti. Test/lint/assemble/imza/manifest/paketleme adımları başarılı; lint 0 hata/0 fatal ve 21 uyarı bildirir. Fiziksel cihaz başarı kanıtı değildir.
- AtmacaNext-26.51.apk: 20803300 bayt; applicationId com.atmacanext.v258; versionCode99 / 26.51-reply-flow-recovery; SHA256 13871547313f28ce434689d3faeb2f18d3099a3617cc237d16453f15503cc51b.
- AtmacaNext-26.51-TAM-PAKET.zip: 20667282 bayt; SHA256 a5bb6595aa23a83c855b7d1dfa96e8442a68d8d2b49144c5bf6c8f0075772f9d. Kaynak ZIP, APK, birim test XML'leri, manifest, NOT_DEFTERI ve paket içi checksum içerir. Kaynak ZIP git comment'i yukarıdaki commit ile eşleşir. Dış artifact, APK, kaynak/test/tam ZIP CRC ve bütün SHA256 değerleri ile paket içi/dışı APK eşitliği indirilen dosyalarda doğrulandı. Repo kökündeki SHA256SUMS.txt bu CI'nin dist dosyalarını tanımlar; kaynak depodaki notun CI footer eklenmiş sürümü dist içinde bulunur.
- APK/tam paket artifact 11336061712; tam doğrulama raporu artifact 11335608249; son kullanma 3 Ocak 2027. Actions artifact süreli kayıttır; GitHub Releases yayını bu oturumda tamamlanmadı. Kaynak/testler main'de, çalışma dalı fix/26.51-reply-flow yerelde. Sonuç notları ve yayın taslağı daha sonraki yalnız teslim commit'inde [skip ci] ile kaydedilir; APK kaynağı bu başlıktaki 7df763bcbe58fc79878d391b641ebdcf757b11aa olarak kalır.
- Release taslağı docs/archive-release.proposed.yml, bu başarılı run ID'sini kullanacak şekilde güncellendi; elle başka başarılı main run seçmek de mümkün. scripts/archive_release.py yalnız başarılı main APK'sını yeniden derlemeden/imzalamadan arşivler; tekil build etiketi kullanır, mevcut yayımlanmış APK'yı değiştirmez; dış SHA256 listesine tam paket hash'i de eklenir. Taslak etkin DEĞİL. AGENTS.md'deki somut contents:write workflow etkinleştirme onayı beklenir.
- Fiziksel Android/X testi YAPILMADI. İlk kontrol: tek hesap/tek hedef/Limit1/Tekrar1. Yorum alanı açılmalı, yazılan metin taze okumada doğrulanmalı, yalnız bir gönderim ve doğrulanmış 1/1 olmalı. Sonra iki hedef ve iki hesap. Gönderim belirsizse PAUSED; otomatik yeniden gönderim yapılmaz. Telefon geri bildirimi ve Hata Raporu ZIP olmadan X üzerinde kesin çözüm iddiası yok.
- Kalıcı release/debug imza uyumluluğu çözülmedi; CI apksigner doğrulaması yeni APK'nın kendi imzasını doğrular, eski yüklü APK'nın imzasıyla eşitliği kanıtlamaz. Güncelleme eski debug imza nedeniyle reddedilebilir; uygulamayı kaldırmak yerel hesap/hedef/görev kayıtlarını siler. Anahtar/kimlik bilgileri eklenmedi.

## 26.51 — Yorum Alıntısı gönderi üzerinde kalma düzeltmesi (5 Ekim 2026)

- Temel GitHub main: b9022ab0b02a268e9dd8a4ba1e0353dbcbe863dd (26.50). Kullanıcı son cihazda Yorum Alıntısı görevinin hedef gönderiyi açıp orada kaldığını bildirdi. Bu oturumda yeni cihaz videosu veya ham erişilebilirlik ağacı verilmedi; aşağıdaki nedenler kaynak incelemesidir, cihazdaki kesin neden/başarı olarak sunulmaz.
- Son main CI 34571512499 derlenemedi: AccountSettingsScreen.kt ve AccountSettingsScreen26_42.kt içindeki StatusLabel overload çakışması. Yeni yardımcıya benzersiz, private ad verildi; Ayarlar sürümü BuildConfig'ten okunur.
- COMMENT_QUOTE_TARGETS, TaskQueuePlanner'ın desteklediği türlere hiç eklenmemişti. Eklendi. TargetAccount mapper QUOTE kind değerini hem kayıtta hem okumada kaybediyordu; iki yönde düzeltildi. Room 5→6 geçişi, yalnız owner:QUOTE:handle UUID'si ile kanıtlanan eski yanlış STANDARD kayıtlarını onarır; normal hedefleri dönüştürmez.
- Yeni ReplyComposerEvidence + XUiActions yolları: yalnız görünür/etkin gerçek düğüm; geniş reply/container ID'si veya tıklanabilir ataya çıkma yok. Üst gönderinin Yanıtla kontrolü ve alttaki Yanıtını gönder girişi ayrı seçilir; kabul edilmiş tıklama 1,5 saniyede form açmazsa alternatif kontrol bir kez denenir. Hem ayrı COMPOSER hem gönderi içindeki TWEET_DETAIL editörü desteklenir.
- Hedef gönderinin yazar ve metni doğrulanmadan yorum yazılmaz. ACTION_SET_TEXT'in kabulü yazma başarısı değildir: sonraki taze erişilebilirlik okumada tam metin eşleşmelidir. Görünür etkin Yanıtla/Gönder kontrolüne bir kez basılır. Yalnız gönderi ekranının görünmesi gönderim başarısı sayılmaz: gönderim bildirimi, yeni kendi yorum satırı veya aynı hedefte 650 ms kararlı form kapanması/temizlenmesi aranır. 10 saniyede sonuç belirsizse tekrar gönderim yerine PAUSED.
- COMMENT_QUOTE_TARGETS taze root/cache yenileme yoluna eklendi. QUOTE_REPLY, QUOTE_REPLY_OPEN, QUOTE_REPLY_WRITE, QUOTE_REPLY_SUBMIT kayıtları form, seçici, deneme ve doğrulama aşamasını gösterir; yorum metni tanılama kaydına yazılmaz.
- Gönderim öncesi quotePendingKey Room'a kaydedilmeden tıklama yapılmaz. Yeni süreçte belirsiz gönderim varsa aynı yorum yeniden gönderilmez; X'teki sonuç kullanıcı tarafından kontrol edilmelidir. quotePostedKeys ile doğrulanan gönderiler duraklatma/yeniden başlatma/tekrar döngüsünde yeniden işlenmez. Eski asenkron kayıt bu gönderim kilidini veya daha yüksek ilerlemeyi geri alamaz.
- Görev başına quoteTargets hedef listesi kaydedilir; çalışma sırasında hedef düzenlemesi yarım görevin hesabını/limitini değiştirmez. Limit her hedef için uygulanır: 5 hedef, Limit 1, Tekrar 1 = toplam 5 doğrulanmış yorum. Eksik hedef/gönderi başarı sayılmaz, eksik limitte ilerleme korunarak duraklar. Yeni gönderi yeniden açma kurtarması bu görevde 120 dakika filtresi uygulamaz; yorumcu/retweetçi takip yaş kuralı korunur.
- Yorum Alıntısı ekranı seçili hesapları tek grup olarak seri başlatır; tarama/görev kilidi, duraklat/devam/durdur, Türkçe durum, ilerleme ve telefon için kaydırılabilir form/listeler eklendi. Çoklu hesap görevi tek transaction ile kaydedilir; hedefi eksik hesap için oluşturma kapalıdır. Takip/Etkileşim dış sekmeleri doğru başlangıç filtresine bağlandı.
- Ara hesap sonunda Atmaca'ya erken dönüş kaldırıldı. Son kuyrukta QUEUE_DECISION → QUEUE_HANDOFF / QUEUE_DONE kayıtları yazılır. finishQueue kendi geçiş coroutine'ini iptal edip kayıt/dönüşü yarıda kesmez. Kullanıcının mevcut kuyruğu ikinci bir start çağrısıyla iptal edilemez; start kilidi ve session/index kontrolü eklendi. X zorla kapatılmaz; son seçili görevde Atmaca öne gelir.
- Kimlik: versionCode 99 / 26.51-reply-flow-recovery; applicationId com.atmacanext.v258; Room v6. Android araç zinciri ve imzalama ayarları korunur.
- Değişen ana dosyalar: AutomationRuntime, AtmacaAccessibilityService, XUiActions, DiscoveryTweetOpenRecovery, TaskOrchestrator, TaskQueuePlanner, Models, Entities, Dao, Mappers, AtmacaRepository, AtmacaDatabase, TasksScreen/26_42/26_43, AccountSettingsScreen26_42; yeni ReplyComposerEvidence ve QuoteTargetProgressPolicy. Yeni regresyon dosyaları QuoteReplyRegressionTest, QuotePersistenceRegressionTest, QuoteQueueRegressionTest.
- İlk 26.51 CI 37287905394 (a323307916458496cc454c56491704533f01caa9), uygulama derlenmeden setup-android@v3 varsayılan eski tools paketinde durdu: Failed to find package tools. Resmi setup-android README ile doğrulandı; v4, cmdline-tools 15859902, yalnız platform-tools ve sessiz lisans kaydı kullanıldı. Bu başarısız koşu birim test/derleme sonucu değildir. Düzeltilmiş araç zinciri ile CI 37288168240 (8de43244bdb760aa12738448caec3773bc742b96) test/lint/APK/imza/manifest/paketleme adımlarını başarıyla tamamladı; son veritabanı düzenlemesiyle CI 37289341028 de başarılı oldu.
- Son teslim kontrolünde Room v5 taze kurulumunun DEFAULT STANDARD ile 4→5 geçişinin DEFAULT 'STANDARD' biçimleri tek v6 tablo biçiminde birleştirildi; hedef satırları aynen kopyalanır. scripts/verify_quote_migration.py, kaynakta kullanılan gerçek geçiş SQL'ini her iki eski biçimde SQLite üzerinde çalıştırdı: kimlikler/hesap/hedef/aktiflik/zaman ve görev ilerlemesi korundu; yalnız kanıtlanan QUOTE satırı onarıldı. CI öncesi bu geçiş kontrolü zorunludur. Yerel geçiş ve git diff --check geçti; son CI 37289341028 ile test/lint/assemble de geçti.
- Çalışma dalı: fix/26.51-reply-flow (yerel). Kaynak/testler main'e kaydedildi; paket kaynak commit'ini ve CI sonuçlarını NOT_DEFTERI.txt içine otomatik ekler. 26.51 APK/tam ZIP/SHA256SUMS salt-okuma yetkili mevcut build workflow tarafından üretilecek.
- Fiziksel Android/X testi YAPILMADI. İlk kabul: tek hesap + tek hedef + Limit 1 ile gönderi → yorum alanı → taze tam metin → bir gönderim → bir doğrulanmış sonuç. Ardından iki hedef ve iki hesap. Yeni telefon kanıtı olmadan tüm X arayüzleri için kesin çözüm iddia edilmez.
- Kalıcı imza çözülmedi: CI debug anahtarı önceki APK'dan farklı olabilir; kaldırma kayıtları siler. GitHub Releases yetkisi değiştirilmedi. AGENTS.md içindeki önceki contents:write onay engeli nedeniyle archive-release.yml etkinleştirilmedi; başarılı APK ve ZIP hazır olduktan sonra bu somut yayın adımı için kullanıcı onayı gerekir. Actions artifact kalıcı Releases teslimi diye sunulmaz.

## 26.33 — Boşuna Tıklama profilinde yanlış bildirim penceresi

- 1000027181.mp4 (35. saniye) normal profil gösteriyor; açık pencere yok. 23:41:42 PROFILE / NOTIFICATION_PROMPT ardından 23:41:43 PAUSED kaydı, taramadan önce durulduğunu kanıtlıyor. Bio içindeki “bildirimleri açın” eski contains("bildirimleri aç") koşulunu tetikliyordu. 26.31/26.32 için ileri sürülen medya kaydırması bu durmanın nedeni değildi; önceki kesin teşhis geri çekildi.
- PopupClassifier bildirim/rehber/izin/promosyon metnine ek olarak gerçek dialog veya görünür, etkin kapatma kontrolü arar. Profil ve gönderi metni tek başına görev durdurmaz. Gerçek pencerelerin güvenli işlenmesi korunur; hesaba özel istisna eklenmedi.
- Beş regresyon testi: cihazdaki bio, TR/EN metinler, gerçek Compose bildirim istemi, kapatma düğmesiz native dialog, gizli/tıklanmaz kapatma metni. Hız ve kaydırma davranışlarına bu sürümde dokunulmadı.
- versionCode81 / 26.33-popup-surface-evidence. Yeni APK için CI sonucu bekleniyor; fiziksel cihaz testi yapılmadı. Releases yetkisi ve imza ayarları değiştirilmedi.

## 26.32 — doğrulanmış teslim sonucu

- Kaynak main commit `f273facc153586cf411dc09c416c414db24e870f`; başarılı CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34400761367 . 269 test; 0 başarısız, hata veya atlanan. Test/lint/assemble, APK imzası, manifest ve paketleme adımları geçti.
- `AtmacaNext-26.32.apk`: 20.623.076 bayt; versionCode80 / 26.32-progressive-discovery-scroll; SHA256 `4795b56b2b62c4a2f93d23ab4806d44247d3dab1df715613eb1310a341ff7deb`.
- `AtmacaNext-26.32-TAM-PAKET.zip`: 20.408.750 bayt; SHA256 `8df46797c6f795140bfa63faf8b98e29c2e2646114989221787d19537025f7e0`. ZIP CRC ve paket içi/dışı APK eşitliği doğrulandı. APK artifact `10123472499`; rapor artifact `10123473367`; son kullanma 8 Aralık 2026.
- Fiziksel X cihaz testi bu yeni APK ile YAPILMADI. 26.31 cihaz geri bildirimi önceki sürümde kalan profil/yorum kaydırma sorunlarının kanıtıdır. 26.32 için beklenen yeni kanıtlar `COMMENT_SCROLL` kaydı, değişen `DISCOVERY_SCAN` yaşları ve Ayarlar'daki hız değerine göre kısalan adım süreleridir.
- Kalıcı debug imza ve Releases `contents:write` sınırlaması değişmedi. APK ile tam paket sohbet teslimindedir.


## 26.32 — profil kaydırma tekrarı ve yorum sonrası zorunlu ilerleme

- Kullanıcının 26.31 fiziksel geri bildirimi: yorumcu takip düğmesi artık çalışıyor; ancak `@bosunatiklama` gibi büyük medya taşıyan hedef profilde tarama yine ilerlemeyebiliyor. Ayrıca bir üst yorumcu işlendiğinde yorum listesinin aşağı kaydırılması bazı denemelerde gerçekleşmiyor. Yeni cihaz logu verilmediği için bu iki belirti kullanıcı gözlemi olarak kaydedildi.
- Hedef profil kaydırması güçlendirildi: hareket %88'den %20'ye uzatıldı, süre 620 ms yapıldı ve X hareketi kabul edip listeyi değiştirmezse medya alanının dışında kalan %6/%12 sol şeritler arasında dönüşümlü tekrarlandı. Profil sonu kararı iki değişmeyen okumadan altıya çıkarıldı; gerçek erişilebilirlik imzası değişince sayaç yine sıfırlanır.
- Yorumcu gönderisine girilip takip edildikten veya takip düğmesi olmadığı için atlandıktan sonra ana yorumlara dönüldüğünde, yeni aday seçilmeden önce bir zorunlu dikey kaydırma yapılır. `COMMENT_SCROLL accepted=... scroll=...` kaydı cihazdaki hareket isteğini açıkça gösterir. İlk görünür yorumun işlenmesi korunur; sonraki işlem alt yorumlardan sürer.
- Kullanıcının ek isteğiyle Ayarlar > Çalışma/Görev Güvenliği içindeki işlem aralığı gerçek küresel hız kontrolüne çevrildi. `Tüm işlemlerin hızı` 100–15000 ms: 500 normal, 250 yaklaşık 2 kat, 100 yaklaşık 5 kat hızlıdır. Runtime'ın sabit tıklama, kaydırma, bekleme ve doğrulama yoklamaları aynı oranda ölçeklenir; 60 ms erişilebilirlik tabanı korunur. Takipten çıkma sonuç sabitlemesi ve kaydırması, onaylı takip, yorumcu, retweetçi ve diğer görevler kapsamdadır. Hesap geçişi 500–15000 ms, toplu görevler arası 250–60000 ms ayrıca kullanıcı denetimindedir.
- Yeni kaydırma şeridi dönüşüm testi eklendi. versionCode80 / 26.32-progressive-discovery-scroll. CI ve bu APK ile fiziksel cihaz testi henüz yapılmadı.

## 26.31 — doğrulanmış teslim sonucu

- Kaynak main commit `e01a49e99550a82168ce307c03cfc40b4479d5bd`; başarılı CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34394873143 . 266 test; 0 başarısız, hata veya atlanan. Test/lint/assemble, APK imzası, manifest ve paketleme adımları geçti.
- `AtmacaNext-26.31.apk`: 20.623.076 bayt; versionCode79 / 26.31-discovery-media-scroll; SHA256 `986eec67a0d34e330d92a32b4fe8cb7d582b1c22bb6a33da268b4ee749d9372`.
- `AtmacaNext-26.31-TAM-PAKET.zip`: 20.401.991 bayt; SHA256 `9d97a2b4165b85f619483870d6fca7dc1dac7f7e25c4febfa22e97b0e7144bc6`. ZIP CRC ve paket içi/dışı APK eşitliği doğrulandı. APK artifact `10121220178`; rapor artifact `10121220723`; son kullanma 8 Aralık 2026.
- Fiziksel X cihaz testi bu yeni APK ile YAPILMADI. 22:17 ekran görüntüsü 26.30'daki profil üzerinde kalma sorununun kanıtıdır. 26.31'de beklenen sonuç, büyük video/GIF/fotoğraf olsa da sol güvenli kenardan profil listesinin ilerlemesi ve en az 120 dakikalık gönderinin açılmasıdır.
- Kalıcı debug imza ve Releases `contents:write` sınırlaması değişmedi. APK ile tam paket sohbet teslimindedir.

## 26.31 — medya içeren hedef profilde ve toplu görevde ilerleme

- 9 Eylül 2026 22:17 Boşuna Tıklama ekran görüntüsü incelendi. Profil doğru açılıyor; ilk görünür gönderi 6 dakikalık ve büyük inline video içeriyor. Yorumcu/retweetçi için en az 120 dakikalık gönderiye ulaşmak üzere kaydırma gerekir. Mevcut ListGesture ekranın merkezinde başladığı için video oynatıcı dikey hareketi tüketebiliyor; Android gesture tamamlandı cevabı gerçek liste hareketini kanıtlamıyor. Bu aynı hedefte tek ve toplu görevlerin profil üzerinde kalmasını açıklayan kod boşluğudur; yeni görev state sıfırlaması mevcut testlerle zaten doğrulanmıştır.
- Discovery takip kaydırması artık ekran merkezini kullanmaz: x=%6 sol güvenli kenar, y=%82'den %28'e dikey yol. Böylece inline video/GIF/fotoğraf ve sağ-alt oluştur düğmesi dışında kalır. Geri kaydırma aynı yolun tersidir. Profilin yatay Gönderiler/Yanıtlar/Medya pager'ına ACTION_SCROLL_FORWARD gönderilmez.
- Bu hareket yalnız COMMENTER_FOLLOW/RETWEETER_FOLLOW/QUOTER_FOLLOW taramasına uygulanır. Takipten çıkma, onaylı takip ve diğer görevlerin kaydırması değiştirilmedi. İki yeni politika testi sol şerit ve tam ters yönü doğrular; önceki ardışık iki hesap/görev sıfırlama regresyonu korunur.
- versionCode79 / 26.31-discovery-media-scroll. CI ve yeni fiziksel cihaz testi henüz yapılmadı.

## 26.30 — doğrulanmış teslim sonucu

- Kaynak main commit 18b96d0643795e0d4fe6caf403b91ad722f49f7e; başarılı CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34389850082 . 264 test; 0 başarısız, hata veya atlanan. Test/lint/assemble, imza, manifest ve paketleme başarılı.
- AtmacaNext-26.30.apk: 20.623.072 bayt; versionCode78 / 26.30-comment-header-follow; SHA256 284bd2634f7391cb52af9183de72e25c2e9946465924b15017c0d21835371b52.
- AtmacaNext-26.30-TAM-PAKET.zip: 20.395.722 bayt; SHA256 1e67333ff4237ebafca81b7f7a278dce7465371e0476bca7cb1ea73ea88c17a8. ZIP CRC ve paket içi/dışı APK eşitliği doğrulandı. APK/tam paket artifact10119288714; rapor artifact10119289638; son kullanma 8 Aralık 2026.
- Fiziksel X cihaz testi bu yeni APK ile YAPILMADI. 21:22 cihaz kaydı önceki 26.29 hatasının kanıtıdır. 26.30'da beklenen kanıt `COMMENT_FOLLOW ... author=@null ... available=true` ardından `COMMENT_CLICK ... mode=top-right`; düğme yoksa sıradaki yoruma dönüş.
- Kalıcı debug imza ve Releases contents:write sınırlaması değişmedi. APK ile tam paket sohbet teslimindedir.

## 26.30 — görünür üst-sağ yorumcu Takip et düğmesi

- 9 Eylül 2026 21:22–21:25 fiziksel cihaz logu ve 1000027144.jpg/1000027142.mp4 incelendi. Hedef gönderi ve yorumcular açılıyor. Her açılan yorumda üst-sağ `Takip et` erişilebilirlik ağacında `Rect(813,334–959,380)` olarak görünmesine rağmen `detailAuthor=@null`; `COMMENT_CLICK` hiç oluşmuyor ve runtime 5–6 saniye sonra başka yoruma dönüyor. Kesin neden tıklama değil, X'in açılan yorum sahibinin ad/@handle düğümlerini bu ekranda yayımlamaması nedeniyle kimlik önkoşulunun geçilememesidir.
- OPEN_ENGAGER_PROFILE artık açılmış Gönderi ekranında üst başlığın hemen altındaki, ekranın sağ %40'ında kalan tek düz `Takip et` eylemini kimlik düğümü olmasa da kabul eder ve doğrudan bu düğüm sınırına basar. `Takip et` yoksa 1,5 saniyelik yerleşmeden sonra sıradaki yoruma döner. Alt yorumlardaki takip düğmeleri üst başlık bandı dışında bırakılır.
- Takip sonucu aynı üst-sağ bölgede `Takip ediliyor` veya `Beklemede` görülerek doğrulanır; düz `Takip et` hâlâ görünüyorsa başarı sayılmaz. Exact kullanıcı adı bulunan eski güvenli yol öncelikli olarak korunur.
- İki yeni fiziksel-ekran regresyonu: kimliksiz üst-sağ takip düğmesini seçme ve aşağıdaki yorum takip düğmesini reddetme. versionCode78 / 26.30-comment-header-follow. CI ve yeni fiziksel cihaz testi henüz yapılmadı.

## 26.29 — doğrulanmış teslim sonucu

- Kaynak main commit cee20e7d3e23ce06c473bedbf4032c11e473b563; başarılı CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34387120893 . 262 test; 0 başarısız, hata veya atlanan. Test/lint/assemble, APK imzası, manifest ve paketleme adımları geçti.
- AtmacaNext-26.29.apk: 20.623.080 bayt; versionCode77 / 26.29-engagement-click-recovery; SHA256 c97ef28090542a9a688ba617598f9caff74c749b2a2e8e63721acdaf210b9052.
- AtmacaNext-26.29-TAM-PAKET.zip: 20.391.088 bayt; SHA256 b830d8ec2a78ad84d7b483ff7eb6812330389ebf07d77448eacae35d911137a9. ZIP CRC ve paket içi/dışı APK eşitliği doğrulandı. APK/tam paket artifact10118231520; rapor artifact10118232084; son kullanma 8 Aralık 2026.
- Fiziksel X cihaz testi YAPILMADI. 262 test sentetik/birim doğrulamasıdır; yorumcu Takip et ve ikinci hesap retweetçi gönderi açma sonucu telefonda ayrıca denenmelidir. Yeni kanıtlar COMMENT_CLICK ile sağ aksiyon dokunuşu ve DISCOVERY_CLICK retry=1/2 kayıtlarıdır.
- Debug imza kalıcı olmayabilir; eski APK üzerine kurulum reddedilebilir ve kaldırmak yerel verileri siler. Releases contents:write iş akışı etkinleştirilmedi; APK ve tam paket Actions ile sohbet teslimindedir.

## 26.29 — yorumcu takip ve ikinci hesap retweetçi gönderi açma düzeltmesi

- 9 Eylül 2026 20:43 logu ile 26.28 cihaz geri bildirimi incelendi. Hesap senkronizasyonu dört hesabı tamamlıyor; yorumcu görevinde hedef araması başlıyor. Kullanıcı, açılan yorumcu gönderisinde görünür Takip et düğmesine basılmadığını ve retweetçi akışının ilk hesapta çalışıp ikinci hesapta hedef profilde kaldığını bildirdi. Paylaşılan kayıt DISCOVERY_CLICK/COMMENT_CLICK satırlarından önce kesildiği için cihazdaki dokunma sonucu doğrudan kanıtlanmış sayılmaz.
- Yorumcu başlığında exact kişi ve düz Takip et doğrulaması korunur. Compose düğmeyi satır genişliğinde semantik alan olarak yayımlarsa ACTION_CLICK sonrası fallback artık alanın ortasına değil sağdaki gerçek ilişki aksiyonu bölgesine dokunur. Kart/üst ata tıklanmaz; Takip ediliyor/Beklemede hâlâ aday değildir ve sonuç aynı kullanıcı başlığında doğrulanmadan başarı sayılmaz.
- Retweetçi keşfinde ilk dokunuş metni yalnız genişletip hedef profilde bırakırsa aynı yazar, en az 120 dakika ve aynı anahtar/uzun metin başlangıcı doğrulaması korunur. İki tekrar artık aynı üst noktaya değil, genişlemiş metnin merkez ve alt-sol gövde noktalarına gider. Toplam üç dokunuş sınırı, farklı/genç/belirsiz gönderi reddi ve açılmayan gönderide geri basmadan sonraki gönderiye geçiş korunur.
- Yeni regresyon testi iki tekrarın farklı gövde noktaları kullandığını doğrular. Önceki gerçek runtime iki hesap sıfırlama testi korunur. versionCode77 / 26.29-engagement-click-recovery. Yerel test/lint/APK sonucu henüz aşağıda güncellenecek; fiziksel X cihaz testi YAPILMADI.
- Kalıcı debug imza ve GitHub Releases contents:write sınırlaması değişmedi. Kaynak/test/notlar main'e kaydedilecek; başarılı CI sonrası APK ve tam paket sonucu ayrıca yazılacak.

## 26.28 — doğrulanmış teslim sonucu

- Kaynak main commit b6c4d8dae6f76868bc92878fe42cbc06dc2677b2; başarılı CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34376974840 . 261 test; 0 başarısız, hata veya atlanan. Sekiz yeni gönderi açma regresyon testi dahil XML toplamları indirilen paketten doğrulandı. Test/lint/assemble, imza ve manifest kontrolleri geçti.
- AtmacaNext-26.28.apk: 20623072 bayt; versionCode76 / 26.28-tweet-open-recovery; SHA256 c8d3997baf343e5bc933b5de9f1a9d9a32f2009a787da0038bb132809d384043.
- AtmacaNext-26.28-TAM-PAKET.zip: 20387252 bayt; SHA256 53eda5b9c26fd1a1e2a1868148c202f21fc08e18e4ed2e55a9e905822f9a096c. ZIP CRC, paket içi/dışı APK eşitliği, sürüm ve CI SHA256 kaydı doğrulandı. APK/tam paket artifact10114398135; rapor artifact10114399107.
- Kod/testler main'de; yerel fix/26-28-tweet-open aynı kaynak ağacına sahiptir (1343af9c8e4e1b7fa14b37708b1541041acc9e56). Sonuç notu [skip ci] belge commit'idir; APK yeniden derlenmedi. Eski yerel 26.23 değişiklikleri korunmuştur.
- Fiziksel X cihaz testi YAPILMADI. Videoda profil içi metin genişlemesi görülür; yeni sürümün telefonda gerçekten ayrıntıyı açması henüz doğrulanmadı. Birim test başarısı cihaz başarısı diye sunulmaz. İlk cihaz kontrolü: aynı 2 saatlik gönderi -> metin genişlerse sınırlı aynı gönderi tekrarı -> Gönderi ayrıntısı; açılmazsa geri basmadan sonraki gönderi. DISCOVERY_CLICK / DISCOVERY_OPEN_RETRY / DISCOVERY_OPEN_SKIP kayıtları yeni kanıttır.
- Debug imza farklı olabilir; uygulamayı kaldırmak yerel verileri siler. AGENTS.md'de kayıtlı önceki yayın yetki reddi korunur; contents:write Releases workflow'u etkinleştirilmedi, kalıcı Releases yayını yapılamadı. Dosyalar sohbet üzerinden ayrıca teslim edilir.

## 26.28 — 14:34 gönderi açılmama incelemesi

- Temel main f35924e7cccd5a6117caf75a44c5c2bff15e6619 (26.27). 1000027080.mp4 ve 1000027081.mp4 incelendi. Pusholder akışındaki 2 saatlik Bakan Akın Gürlek gönderisinin metni profilde genişliyor; detay ekranı açılmıyor. 14:34:44 OPEN_ENGAGEMENT sonrasında PROFILE kalıyor. Bu kayıt yorumcuya ulaşmadan önceki arızayı gösterir; yorum takip başarısı kanıtı değildir.
- XTweetInspector yalnız metnin merkezine gesture gönderiyordu. Artık tam metin düğümünün ACTION_CLICK eylemi denenir; gesture metnin üst bölümüne gider, altındaki Daha fazlasını göster alanından uzak tutulur. Kart atası veya medya açılmaz.
- DiscoveryTweetOpenRecovery: ilk dokunuştan sonra hedef PROFILE olarak kaldıysa 1,5 saniye yerleşme; aynı yazar/yaş ve metin anahtarı ya da uzun değişmemiş başlangıçla genişleyen gönderiyi yeniden bulma. Başka yazarlı/genç gönderi, kısa ortak başlangıç ve farklı alıntı reddedilir; birden fazla eşleşmede dokunulmaz. Toplam en fazla üç dokunuş, ardından geri basmadan taramaya devam. Eski/yeni metin anahtarları sonuçta birlikte saklanır. Açılma doğrulanmadan başarı/takip sayılmaz.
- DISCOVERY_CLICK / DISCOVERY_OPEN_RETRY / DISCOVERY_OPEN_SKIP kayıtları gerçek düğme sınırlarını, dokunuş sonucunu ve tekrar sayısını verir. Kullanıcı metni ham olarak yeni kayıtlara eklenmez. Diğer takip, saat ve hesap geçiş düzeltmeleri korunmuştur.
- 8 yeni regresyon testi: videodaki metin genişlemesi, aynı yazarlı farklı alıntı, yanlış yazar/119 dk, eksik/kısa metin, satır sonları, yerleşme süresi, üç deneme sınırı, kaybolan/belirsiz aday. CI sonucu bekleniyor; fiziksel X testi YAPILMADI. Önceki 253 test başarısı bu cihaz vakasının çözüldüğünü kanıtlamamıştır.
- Sürüm code76 / 26.28-tweet-open-recovery. Değişenler AutomationRuntime, XTweetInspector, GestureClick; yeni DiscoveryTweetOpenRecovery ve testi; sürüm/paket adları, README ve notlar. Çalışma dalı fix/26-28-tweet-open; kaynak/testler main'e kaydedilecek.
- Kalıcı debug imza sorunu sürer; kaldırma yerel kayıtları siler. AGENTS.md'deki önceden reddedilmiş Releases yayın otomasyonu etkinleştirilmedi. Kalıcı GitHub Releases teslimi henüz yapılamadı.

## 26.27 — doğrulanmış derleme sonucu

- Kaynak main commit e491fdaca0dd394a630826588a552d63128c4e59. Başarılı CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34343654939 . 253 test; 0 başarısız, hata veya atlanan. Yeni 8 video regresyon testi dahil test XML toplamları paket içinden doğrulandı. Test/lint/assemble ve imza/manifest kontrolleri geçti.
- AtmacaNext-26.27.apk: 20.606.684 bayt; versionCode75 / 26.27-video-recovery; SHA256 44a549466dd2a66e31ae4ea33d20a3e8bc4c16c6b0707b738a7f3a0d9c7fae97.
- AtmacaNext-26.27-TAM-PAKET.zip: 20.375.884 bayt; SHA256 a83b089aeef063d1fad914a67d03eca1e1b9f7b9eb559d4005f81c8ad8c27ff9. ZIP CRC, paket içi/dışı APK eşitliği ve CI hash kaydı doğrulandı. Paket kaynak, test raporları, manifest ve notları içerir.
- APK/tam paket artifact10100871276; rapor artifact10100871898. Actions son kullanımı 8 Aralık 2026. Kaynak/testler main'de; yerel fix/video-review-26-27 aynı kaynak ağacına sahiptir (96fd8b155a674dc24c9e7f78cef4067f620c2c42). Bu sonuç kaydı yalnız [skip ci] belgedir; APK yeniden derlenmedi.
- Fiziksel X cihaz testi YAPILMADI. 26.26 başlık/kimlik düzeltmeleri korunmuştur; yeni testler sentetik erişilebilirlik düzenleri ve tarih sınırlarını doğrular. Cihazda kesin çözüm iddia edilmez.
- Debug imza kalıcı değildir; eski APK üzerine kurulum reddedilebilir, kaldırma yerel verileri siler. AGENTS.md'deki önceden reddedilmiş contents:write Releases otomasyonu etkinleştirilmedi; kalıcı GitHub Releases teslimi tamamlanmadı. APK ve tam paket sohbet dosyaları olarak ayrıca teslim edilir.

## 26.27 — video ve retweetçi liste kurtarma

- Temel main ff1728542d6336f20124049acf3e4b6475b7048f (26.26). 1000027075.mp4 hedef Boşuna Tıklama profilinde beklemeyi; 1000027074.mp4 ise 1 saatlik gönderi görünse de sonunda 2 saatlik gönderinin açılmasını gösteriyor. 09:04 logunda 420/480 dakikalık gönderiler açılıyor, seçili retweetçi listesi FOLLOWING_LIST olarak değişince terk ediliyor. 1 saatlik gönderiye takip uygulandığı bu kanıtla doğrulanmadı.
- 26.26 yorum başlığı, kişiselleştirilmiş takip etiketi, hedef profil ve hesap sıfırlama düzeltmeleri korundu. Takip düğmesi olmayan doğrulanmış yorumcu 1,5 saniyelik yerleşmeden sonra atlanır. Profil takip alanı sayaçların altındaki düğmeyi de Gönderiler sekmesine kadar kabul eder; gönderilerin içindeki düğmeler hariçtir.
- Seçili yeniden gönderenler sekmesi ilişki listesi sınıflamasından önce gelir. Başlık kaybolursa en fazla iki yukarı kaydırmayla yeniden doğrulanır. Hedefe dönüş görünür Geri düğmesiyle sınırlıdır; iki deneme/6 saniye sonrası aramaya dönülür. Çift Atmaca dönüş isteği kaldırıldı, görev kuyruğu dönüşü yönetir.
- Ortak görev döngüsü yalnız görünür Geri ve yükleme etiketlerinden oluşan boş ekranı 1,8 saniye sonra kapatır; en fazla iki deneme. Normal gönderi, profil, izin ve yazma ekranları bu kurala girmez. Doğrulanmamış işlem sonucu korunur, yeniden işlem gönderilmez. Yüklenmeyen yorum/gönderi atlanır; ilerleme korunur.
- Gönderi dokunuşundan önce aynı aday ikinci taze okumada doğrulanır. Çelişkili aynı satır yaşında genç olan kullanılır. Açılan ayrıntının okunabilir tam tarihi de 120 dakika sınırına göre denetlenir.
- Değişenler: AutomationRuntime, XUiActions, ScreenDetector, EngagementListEvidence, FeedRowEvidence; yeni NavigationSurfaceEvidence, TweetAgeEvidence, DiscoveryVideo27Test; sürüm/paket adları ve notlar. versionCode75 / 26.27-video-recovery.
- CI test/lint/assemble sonucu bekleniyor. Fiziksel X testi YAPILMADI; ekran videosu erişilebilirlik düğüm ağacının yerine geçmez. Kesin cihaz başarısı iddia edilmez. Kaynak/testler main'e kaydedilecek.
- Eski yerel 26.23 çalışması korunmuştur; son ana dalın üstüne yazılmamıştır. Güncel çalışma dalı fix/video-review-26-27. Debug imza farklı olabilir; uygulamayı kaldırmak yerel verileri siler. Önceden reddedilmiş Releases workflow'u etkinleştirilmedi.

## 26.26 — doğrulanmış derleme ve teslim sonucu

- Kaynak main commit: 1c79622383b371426ee6ebe7c4b857afc9af4696. Başarılı GitHub Actions: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34334622307 . 245 test; 0 başarısız, hata veya atlanan. Yeni DiscoveryHandoff26_26Test sınıfındaki 11 testin tamamı geçti. Test XML toplamları indirilen raporlardan doğrulandı. Test/lint/assemble, imza ve manifest kontrolleri başarılı.
- AtmacaNext-26.26.apk: 20.606.684 bayt; versionCode74 / 26.26-discovery-screen-handoff; SHA256 b28c06e2c98aa419c1dd36d34df66e279584db9571b793410a19d04e1c182602.
- AtmacaNext-26.26-TAM-PAKET.zip: 20.360.292 bayt; SHA256 424e49cc99af4d48e6b41748620dfb7c134f974d87c06fc60394e7e1a5e53ae0. ZIP CRC, paket içi/dışı APK eşitliği, manifest sürümü ve CI SHA256 kaydı doğrulandı. APK/tam paket artifact10097288867; rapor artifact10097289747. Son kullanma 8 Aralık 2026.
- Kaynak ve testler GitHub main'de. Yerel inceleme dalı fix/26.26-discovery-validation aynı kaynak commit'inden açıldı. İlk yerel 8f2eead commit'i ile GitHub 1c796223 kaynak ağacı aynıdır (45cb724c71a688b775650761b4489c7e4d298efa). Bu sonuç kaydı [skip ci] belge güncellemesidir; APK yeniden derlenmedi.
- Fiziksel X cihaz testi YAPILMADI. Yeni testler, gerçek runtime hesap sıfırlaması ile sentetik ekran/başlık düzenlerini sınar. Kullanıcının telefonunda iki hatanın kesin çözüldüğü iddia edilmez. İlk cihaz doğrulaması: yorumcu görevinde açılan kişinin sağ üst Takip et -> Takip ediliyor/Beklemede -> ana yorumlara dönüş; iki hesaplı retweetçi görevinde ikinci hesap doğrulaması -> kendi hedefi -> en az iki saatlik gönderi -> seçili yeniden gönderenler -> limitte durma.
- Yeni hata raporunda FLOW / DISCOVERY_STATE / COMMENT_FOLLOW / COMMENT_CLICK / COMMENT_EVIDENCE / SNAPSHOT_ERROR kayıtları ile uygulamanın hata raporu ZIP'i kullanılmalı; yalnız ACCOUNT_SYNC çıktısı görev aşamasını kanıtlamaz. Verilen logdaki Atmaca'ya dönüş doğrulama hatası ayrı açık sorun olarak korunuyor.
- Kalıcı debug imza sorunu çözülmedi. Üzerine güncelleme reddedilebilir; kaldırmak yerel verileri siler. Reddedilmiş contents:write yayın workflow'u etkinleştirilmedi. Mevcut GitHub bağlantısında Release oluşturma/varlık yükleme eylemi bulunmadığından kalıcı GitHub Releases yayını tamamlanmadı. APK/tam paket başarılı Actions çıktısındadır; sohbet dosyaları ayrıca teslim ediliyor.

## 26.26 — 9 Eylül yorum takip / ikinci hesap incelemesi

- Temel main 8ca695385a3409017cf8a79d291ecbebee9aed58; kaynak sürüm 26.25 / code73. Kullanıcı yorumun ayrı Gönderi ekranında Takip et görünmesine rağmen basılmadığını; çoklu retweetçi görevinde ikinci hesabın hedef profilde kaldığını bildirdi. Ekran görüntüsü görüldü. Verilen log 11:18–11:19 başarılı 4 hesap senkronizasyonu ve Atmaca dönüş doğrulama hatası içeriyor; aktif yorum/retweet görevine ait aşama veya ham düğüm kaydı içermiyor. Cihazdaki kesin kök neden bu kanıtla saptanmış değildir. Önceki notlardaki kesin cihaz nedeni iddiaları bu çalışma için kanıt sayılmadı.
- Kodda doğrulanan boşluklar: görünmez eski composer/sayfa düğümleri ScreenDetector kararını etkiliyor; tüm ekranı kaplayan yinelenmiş Gönderi başlığı gerçek başlık yerine seçilebiliyor; profil Gönderiler sekmesi varken satır/sayaç yüklenmediyse profil tanınmıyor; arama sonucu gesture kabulü sonrası step3 yalnız bekliyor; snapshot RuntimeException worker HandlerThread'i sonlandırabiliyor.
- Düzeltmeler: yalnız görünür ekran sınıflaması ve kimlik adayları; başlıkta en küçük gerçek semantik alan, TR/EN heading eki; takip düğmesinin sağ başlık bandı, boyutu ve sonraki yorum sınırı; profil sekmeleri + üstte tam kullanıcı adı ile yüklenen hedefin doğrulanması; yanlış açık profil hedefin repostuyla doğrulanamaz; aramada 2,5 saniye yerleşme sonrası yalnız aynı sorgu duruyorsa en fazla üç sonuç dokunuşu; hesap/döngü başlangıcında arama/gecikme/kaydırma alanlarının tam sıfırlanması; snapshot hatası açık kayıt ve duraklama, worker korunur.
- FLOW, DISCOVERY_STATE, COMMENT_FOLLOW, COMMENT_CLICK ve sansürlenmiş COMMENT_EVIDENCE kayıtları hangi aşama/kimlik/düğme kontrolünün başarısız olduğunu gösterecek. UI düğüm sayısı artık 50'ye kesilmez. Hesap senkronizasyonu/Atmaca dönüş tasarımı değiştirilmedi; logdaki dönüş sorunu açık kalır.
- 11 yeni regresyon testi: yinelenen başlık, TR/EN başlık rolü, büyük ortak kapsayıcı, yakındaki alt yorum, yanlış yazar, yüklenen profil, gizli eski hesap/composer, başka profil repostu, sorgu/bio reddi, sınırlı arama tekrarı, gerçek runtime'da ardışık iki hesap başlangıcı. Testler sentetik erişilebilirlik kanıtlarıdır; fiziksel X testi değildir.
- Değişen kaynaklar: CommentDetailEvidence, ScreenDetector, FeedRowEvidence, DiscoveryProfileEvidence, DiscoverySearchRecovery (yeni), AutomationRuntime, XIdentityDetector, XUiActions, AtmacaAccessibilityService; test DiscoveryHandoff26_26Test; sürüm/paket adları ve notlar.
- versionCode74 / 26.26-discovery-screen-handoff. Yerelde Gradle/Android SDK yok. CI test/lint/APK henüz çalıştırılmadı. Fiziksel telefon/X testi YAPILMADI. Kaynaklar main'e kaydedilecek; sonuç ve gerçek commit sonradan bu bölüme eklenecek.
- Kalıcı debug imza sorunu sürer; önceki APK üzerine kurulum reddedilebilir, uygulamayı kaldırmak yerel verileri siler. Reddedilmiş contents:write yayın workflow'u etkinleştirilmedi. GitHub Releases teslimi henüz yapılmadı.

## 26.25 — yorum takip düğmesi ve hedef geçişi; doğrulanmış teslim

- 1000027063.mp4 incelendi. Yorumcu akışı yorum sahibinin ayrı Gönderi ekranını açıyor ve sağ üstte görünür `Takip et` bulunmasına rağmen işlem yapmadan bekliyordu. Kaynak neden: ilişki seçicisi yalnız tam `Takip et`/`Follow` etiketini kabul ediyor, X'in kişi adını içeren erişilebilirlik etiketini reddediyordu; düğüm tıklaması da yalnız koordinat hareketine dayanıyordu.
- Güvenli eşleştirme `Fth adlı kullanıcıyı takip et` ve `Follow Fth` gibi kişiselleştirilmiş düz takip etiketlerini kapsıyor; `Takip ediliyor`, `Beklemede` ve geri-takip biçimleri hâlâ reddediliyor. Yorum detayındaki tam sağ üst düğmede önce doğrudan ACTION_CLICK, gerekirse aynı düğüm sınırında gesture uygulanıyor; kart üst atasına tıklanmıyor.
- Retweetçi hedef geçişinde X profil başlığındaki @kullanıcı adını geçici olarak yayımlamazsa ikinci hedefte bekleme oluşuyordu. Artık tam header handle öncelikli; eksikse yalnız açık Gönderiler yüzeyi ile beklenen hedefin yazdığı görünür gönderi birlikte kanıt sayılıyor. Yeni hedefe geçerken etkileşim denemeleri, yorumcu dönüş durumu, liste imzası ve kaydırma sayaçları sıfırlanıyor.
- Kaynak main commit: 3b6b573e144a6106eb6efbc9f99b829053dce7ad. Başarılı CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34327358272 . 234 test; 0 başarısız, hata veya atlanan. Test/lint/assemble, imza, manifest ve paketleme tamamlandı.
- AtmacaNext-26.25.apk: 20.606.700 bayt; versionCode73 / 26.25-comment-follow-click-target-handoff; SHA256 cd99f0431485ad6c0eb50e2dca8fdf36e824233176af96389d56c2ef756e4e0e. TAM-PAKET SHA256 80baa715e8b94a694f237eba79a6c94726ebbc862b7609354b5a15f20bd7e89f; ZIP CRC ve kayıtlı APK hash eşitliği doğrulandı.
- APK/tam paket artifact 10094418153; test/lint rapor artifact 10094418769. Actions çıktılarının son kullanımı 8 Aralık 2026. Fiziksel telefonda 26.25 henüz çalıştırılmadı; düzeltmenin cihaz sonucu kullanıcı testiyle doğrulanmalıdır.
- Kalıcı debug imza sorunu çözülmedi. Önceki APK üzerine kurulum reddedilebilir; uygulamayı kaldırmak yerel verileri siler.

## 26.22 — doğrulanmış APK ve teslim sonucu

- Nihai APK kaynak main commit: ee92236b46712409db247d57b4677276c9ffe5fc. Başarılı CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34316308189 . Bu sonuç kaydı [skip ci] belge güncellemesidir; APK tekrar derlenmedi.
- 227 test; 0 başarısız, hata veya atlanan. Test/lint/assemble, apksigner, manifest ve paketleme başarılı. İndirilen test XML toplamları, ZIP CRC, manifest code70 / 26.22-comment-detail-return ve paket içi/dışı APK eşitliği ayrıca doğrulandı.
- AtmacaNext-26.22.apk: 20.590.304 bayt; SHA256 14b2caa756a8d793913044510e40a2f19332633ea54d95b518296592d4e76061. TAM-PAKET SHA256 93679ed455d5b075efe88ce6d1d4ab9e9cc73ec6395dd955530621568792d605.
- APK/tam paket artifact 10090265481; test/lint rapor artifact 10090266053. Önceki 26.22 ara derlemeleri teslim sürümü değildir; yalnız bu commit/run APK'sı teslim edildi.
- Son inceleme: alıntı girişini arama ve yeniden gönderenler sekmesi deneme bütçeleri ayrıldı; takip düğmesi yokken performStep döngüsüne girip hesap kurtarmasını tetikleme engellendi.
- Kod/test/notlar main'de. Yeni çalışma dalı oluşturulmadı. Yerel kaynak ağacı ve yayınlanan kaynak ağacı 57bf9cc8a949ef081e2448a1d32311b7e774d225 ile eşleşti (sonuç belgesi öncesi).
- Fiziksel X cihaz testi YAPILMADI. 26.20 retweetçi çalışması kullanıcı bildirimi; yeni 26.22 için gerçek cihaz doğrulaması beklenir. Birim testler ekran uyumluluğunun garantisi değildir.
- Kalıcı debug imza çözülmedi; eski sürüme güncelleme reddedilebilir, kaldırma yerel verileri siler. Önceden reddedilen contents:write Releases otomasyonu etkinleştirilmedi; kalıcı Releases yayını yapılmadı. Mevcut Actions dosyaları 8 Aralık 2026'da sona erer.

## 26.22 — yorum gönderisinden takip ve doğrulanmış geri dönüş

- Temel main: 0701d87f1bf591c111434025b3e6930298e038e5 (26.21); 26.20 eab9b0e ile fark incelendi. Kullanıcı 26.20 retweetçi akışını başarılı, 26.21'i başarısız bildirdi.
- 1000027022.mp4 (56,53 sn) ve 1000027023.jpg incelendi. Yorum dokunuşu profil değil yorumun ayrı Gönderi ekranını açıyor; Erol Emin/Arya başlığındaki Takip et kullanılmadan bekleniyor, ardından Bom Report alt yorumuna giriliyor. Runtime yalnız PROFILE kabul ediyor, timeout sonrası herhangi TWEET_DETAIL'i ana liste sanıyordu.
- CommentDetailEvidence yeni saf seçici: açılmış gönderinin başlığındaki tam yorumcu kullanıcı adı ve aynı başlık bandındaki sağ takip düğmesi; yanlış kullanıcı, alt yorum düğmesi, gizli/devre dışı düğme reddi. Başlıktaki yeni Takip ediliyor/Beklemede sonucu doğrulanır; önceden takip edilen/beklemedeki kişi sayılmadan atlanır. Profil yolu korunur.
- Runtime ana yorum görünümünün imzasını/gönderi anahtarlarını saklar. Geri sonrası aynı parent doğrulanmadan başka yorum işlenmez; alt yorum zinciri engellenir. Belirsiz takip sonucu duraklar ve yerine başka kişiye takip yapılmaz. Tek hedef, en az 120 dk, toplam/döngü limitleri korunur.
- Retweetçi: 26.21'in 8 tarama/2 kararlı okuma eşiği yerine 26.20'nin 12 tarama payı ve 3 kararlı okuma; görünür medya geometrisi ilerleme kanıtına dahil, gizli eski sayfalar hariç. Açık Gönderi Etkileşimleri başlığı arkada kalan inline reply kanıtından önce gelir. Seçili yeniden gönderenler sekmesi kontrolü korunur. Yeni retweetçi cihaz videosu yok; bu bölüm kaynak incelemesine dayalıdır, kesin cihaz nedeni iddia edilmez.
- Değişenler: AutomationRuntime, XUiActions, ScreenDetector, yeni CommentDetailEvidence/DiscoveryViewportEvidence ve 15 regresyon testi; versionCode70 / 26.22-comment-detail-return; mevcut contents:read CI paket adları. Hesap ekleme/onaylı takip/takipten çıkma akışları yeniden tasarlanmadı.
- Yerelde Gradle/Android SDK yok; derleme ve test CI'da yapılacak, sonuç henüz bekleniyor. Fiziksel yeni APK/X testi YAPILMADI. Kaynak/testler/notlar main'e kaydedilecek.
- Kalıcı imza ve önceden reddedilmiş Releases workflow yetkisi değiştirilmedi. Debug imza farklı olabilir; uygulamayı kaldırmak yerel verileri siler. Kalıcı Releases teslimi mevcut yetki engeli nedeniyle tamamlanmış sayılmaz.

## 26.19 — doğrulanmış derleme ve doğrudan APK teslimi

- Kaynak main commit: 17c54a5e4100b36ac6be11776e6d883123279894; CI 34276417091 başarıyla tamamlandı. 208 test; 0 hata, başarısız, atlanan. Lint, assemble, imza ve manifest kontrolü geçti.
- APK: AtmacaNext-26.19.apk, code67 / 26.19-compose-feed-recovery. SHA256 c240b01c4eb8a5957e492098a1f2552b14f768cc68d5a97f616d61d9299cf4ad. TAM-PAKET SHA256 f8512a6913a0a1b70e3771fe077f039557e36d482b645eefc2f2fab61ecfe605. ZIP CRC ve paket içi/dışı APK eşitliği doğrulandı.
- APK/tam paket artifact 10075981654; rapor artifact 10075982546. Kullanıcı APK'yı GitHub bağlantısı yerine doğrudan sohbet dosyası olarak istiyor.
- Fiziksel X cihaz testi yapılmadı. 14 yeni test sentetik düğüm düzenidir; gerçek node ağacı olmadan her X varyantının uyumluluğu garanti edilmez. 26.18 cihaz başarısızlığı geçerlidir.
- Git komut satırında kimlik yoktu; kaynak mevcut yetkili GitHub bağlantısıyla main'e kaydedildi. Yerel 128d245 commit'i ile yayınlanan 17c54a5 kaynak ağacı aynıdır; bu kayıt yalnız belgelerdir.
- Kalıcı imza ve Releases workflow yetki engeli devam ediyor; yetki değişikliği veya kalıcı Releases yayını yapılmadı. APK imzası önceki sürümle uyumsuz olabilir; kaldırma kayıtları siler.

## 26.19 — 23:28 cihaz hatası ve ortak keşif akışı

- 1000026994.mp4 (66,88 sn) ve 8 Eylül 23:27–23:28 logu: hedef açılıyor, 4 sa gönderi atlanıyor, her taramada rows=0. Son ekran BaBaLa TV / Kimi takip etmeli kartıyla hâlâ Gönderiler; FOLLOWING_LIST bir sınıflama hatasıdır. 0/5 COMPLETED hatalıdır. 26.18 cihaz testini geçmedi.
- FeedRowEvidence: ortak parent/etkileşim düğmesi şartı olmadan birleşik veya aynı satırda ayrı yazar+saat alanı; ayrı metin/contentDescription. Yeni gönderi, medya ve öneri sınırını aşmadan metin seçimi. Sabitlenmiş/reklam işaretlerini atlama. SHA256 gönderi anahtarı yazar+metindir; yaş/sayaç/kaydırma değişimi aynı gönderiyi yeniden işlemeye neden olmaz. Ham cihaz node ağacı yok; bu yol sentetik düzen testleriyle sınanır.
- ScreenDetector: Gönderiler + gönderi sayısı/yazar-saat kanıtı öneri takip etiketlerinden önce gelir. Yorum yazma/alıntıları görüntüle kanıtı yorumları ilişki listesi sanmayı önler.
- Runtime: eksik keşif limiti artık COMPLETED olamaz; ilerleme korunarak PAUSED. Gönderi ancak detay açılınca işlenmiş sayılır. Başarısız yorumcu dokunuşunda kör Geri yok. Daralmış hedef profil başlığında feed/yazar kanıtıyla dönüş kabul edilir. Sonucu belirsiz takip yerine başka kullanıcı işlenmez; Follow ile Following/Requested çelişkisi başarı değildir. Yeni DISCOVERY_READ sınırlı, parola/girdi dışı ekran kanıtı kaydeder; tarama 180 sn bütçelidir.
- 14 yeni birim testi: ayrı/birleşik başlık, eksik aksiyonlar, açıklama metni, yanlış satır yaşı, body mention, medya, öneri, komşu gönderi sınırı, sabit anahtar, gizli/sabitlenmiş içerik, ekran sınıflama, ölçek.
- versionCode67 / 26.19-compose-feed-recovery. Derleme ve test sonuçları henüz bekleniyor; gerçek X cihaz testi yapılmadı. Kaynak/testler main'e gönderilecek. Kullanıcı doğrudan sohbetten APK teslimi istiyor.
- Kalıcı imza ve önceden reddedilen Releases workflow yetkisi değiştirilmedi. Yeni debug imza önceki APK üzerine kurulumla uyumsuz olabilir; kaldırma veri kaybıdır.

## 26.18 — Gönderiler listesinde dikey kaydırma ve metinden gönderi açma

- Kullanıcı 26.17 hedef aramasının fiziksel cihazda çalıştığını doğruladı. 1000026954.mp4 ve 8 Eylül 19:15 logu incelendi: hedeften sonra Yanıtlar, ardından Videolar sekmesine kayılıyor. Kodun genel ACTION_SCROLL_FORWARD seçimi profilin yatay pager'ını ilerletiyordu; istenen aşağı kaydırma gerçekleşmiyordu.
- Yorumcu/retweetçi keşif kaydırmaları artık yalnız dikey ListGesture kullanır. Profilde açık Gönderiler sekmesine ekstra giriş yok. 850 ms yerleşme süresiyle okunur. Çalışmayan üç deep-link denemesi başlangıçtan çıkarıldı; doğrudan cihazda doğrulanan X içi arama kullanılır.
- XTweetInspector tek satırdaki isim/@handle/2 sa başlığını okur. Kartın genel tıklaması kaldırıldı: gönderinin metin düğümüne gesture tap yapılır, video/medya/aksiyon düğmeleri seçilmez. Uygun gönderi metni bulunamazsa yanlış yere basmak yerine açık nedenle duraklar. Yorumcu yazarının birleşik başlığı da tıklanabilir. Birden fazla yazar başlığı içeren liste kapsayıcısı gönderi sayılmaz.
- Kaydırılmış yorum ekranı Yanıtını gönder + Alıntıları görüntüle kanıtıyla tanınır. Retweetçi akışı Alıntıları görüntüle görünene kadar aşağı ilerler, sonra seçili ve sayısı değişken yeniden gönderenler sekmesini doğrular.
- Görev toplam limiti dolunca durur; gönderinin adayları yetmezse aynı hedefte alttaki en az 120 dakikalık gönderiye geçer. Tek hedef, işlem/kimlik doğrulaması ve Beklemede sayımı korunur.
- DISCOVERY_SCAN görünür gönderi/saat/kaydırma; DISCOVERY_TWEET seçilen gönderi/metin kanıtını kaydeder.
- Yeni 9 regresyon testi: TR/EN birleşik başlık, yaş sınırı, gövde bahsetmesi reddi, metin/medya seçimi, gizli düğüm, kaydırılmış yorum ekranı ve 66 değişken sekme etiketi.
- code66 / 26.18-vertical-discovery-feed. CI sonucu henüz bekleniyor; fiziksel yeni sürüm testi yapılmadı. Kullanıcının main gönderimi ve APK derleme onayı geçerlidir. Kalıcı imza ve GitHub Releases workflow yetkisi değiştirilmedi.

## 26.17 — başarılı derleme ve teslim

- Kullanıcı main gönderimini açıkça onayladı. Kaynak main commit: 4865258e0d6f4de5fd9b8f240f5165ff32e241ca. CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34245948585 . Önceki gönderim engeli bu açık onayla aşılmıştır.
- 185 test geçti; 0 hata, başarısız ve atlanan. Test/lint/assemble/apksigner/manifest/paketleme başarılı. Yedi yeni test sorgu alanının sonuç sayılmamasını, tam kullanıcı adı eşleşmesini, profil içi arama simgesinin reddini, TR/EN ve farklı ekran ölçeklerini kapsar.
- APK: AtmacaNext-26.17.apk, code65 / 26.17-search-profile-navigation, 20.573.920 bayt. SHA256 64b4841567f214ff071f904ea846e2e52a018f564b448d6c6f3429c0e05303d8.
- TAM-PAKET.zip SHA256 146e22829d68a4d728fda494e04e2e34b8fa8f63a001bd2c8c3f5f9c3deff7d9. ZIP CRC, paket içi/dışı APK eşitliği, manifest sürümü/INTERNET izni yokluğu ve test XML toplamları doğrulandı.
- APK/tam paket artifact 10064098624; rapor artifact 10064099463. Actions çıktıları 7 Aralık 2026'da sona erer. Kalıcı Releases workflow'unun yetkilendirilmesi bu onayın kapsamına dahil edilmedi; kalıcı GitHub Releases yayını yapılmadı.
- Fiziksel X cihaz testi yapılmadı. Beklenen yeni kayıt: DISCOVERY_SEARCH target=@... action=open-search-tab/set-query/open-exact-result ve ardından hedef profil doğrulaması. Hedef bulunamazsa 45 saniyede duraklar, başarı yazmaz.
- Kalıcı imza çözülmedi; farklı debug sertifikası nedeniyle önceki APK üzerine kurulum reddedilebilir. Kaldırma yerel verileri siler.

## 26.17 — gönderim engeli ve doğrulama durumu

- Yerel değişiklik hazırlandı; GitHub main 6eb4b6fadd8de6f3094e68ce03c247321d3762bf üzerinde kaldı.
- Otomatik onay incelemesi git push HEAD:main işlemini, herkese açık main dalına kod/not yayını için açık kullanıcı onayı bulunmadığı gerekçesiyle reddetti. Alternatif yayın yolu denenmedi. Bu hazır 26.17 düzeltmesini gönderip mevcut CI derlemesini başlatmak için kullanıcıdan açık onay bekleniyor.
- Yedi yeni seçici regresyon testi yazıldı. Yerelde Gradle/Android SDK bulunmadığından testler ve APK derlemesi çalıştırılamadı; başarı iddia edilmez. Git diff biçim kontrolü yapıldı. Fiziksel cihaz testi yapılmadı.
- Yeni APK üretilmedi. main ile yerel fark, arama gezinmesi + sürüm/paket adları + testler + devam notlarıdır. Mevcut workflow contents:read olarak korunur; Releases otomasyon yetkisi eklenmedi.

## 26.17 — X içi hedef profil araması

- 8 Eylül 14:46 logu ve 1000026873.mp4: görev hesabı bildirimhaber1 doğrulanıyor; pusholder hedefi doğru okunmasına rağmen 26.16 native-user/twitter-web/x-web yollarının üçünde de kendi profilinde kalıyor. startActivity kabulü hedefin açılması değildir; Android/X seviyesindeki kesin neden bu kanıtla belirlenemez.
- Üç bağlantı sonucu hedef doğrulanmazsa veya bağlantı başlatılamazsa SEARCH_DISCOVERY_TARGET başlar. Kendi profilinden Geri ile alt gezinmeye, genel Ara sekmesine, arama alanına ve tam @hedef önerisine gider. Profilin üstteki kendi gönderilerinde arama simgesi kullanılmaz. Öneri gelmezse desteklenen cihazlarda IME araması bir kez gönderilir ve yalnız seçili Kişiler sekmesinde sonuç seçilir.
- Hedef profil başlığı doğrulanmadan gönderi taraması başlamaz. Sorgu alanı, kısmi kullanıcı adı, metin içi bahsetme ve takip düğmeleri sonuç sayılmaz. 45 saniyede hedef doğrulanmazsa görev tamamlanmış sayılmadan duraklar. DISCOVERY_SEARCH adım/eylem/kabul/ekran kayıtları eklendi.
- Değişiklikler: AutomationRuntime.kt, yeni DiscoverySearchSelector.kt ve DiscoverySearchSelectorTest.kt, sürüm code65 / 26.17-search-profile-navigation, mevcut salt-okuma build workflow paket adları.
- Tek hedef, en az 120 dakikalık hedef gönderileri, takip limitleri, Beklemede sayımı ve hesap senkronizasyonu korunur.
- Derleme/test sonucu henüz bekleniyor. Gerçek telefonda yeni arama yolu test edilmedi; video 26.16 hatasının kanıtıdır.
- Kalıcı imza çözülmedi. GitHub Releases contents:write workflow için önceki otomatik onay reddi nedeniyle yetki değişikliği yapılmadı; teslim arşivi durumu ayrıca kaydedilecek.

## 26.15 — doğrulanmış derleme sonucu

- Kaynak commit 90751a59ef7bae35dd24d392a2620218c787479f; başarılı CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34215844253 . APK/tam paket artifact 10051836401, rapor artifact 10051837267.
- 177 test; 0 başarısız/hata/atlanan. Lint, assemble, apksigner, manifest ve paketleme başarılı. APK code63 / 26.15-discovery-target-start, 20.557.536 bayt, SHA256 `3ab983c9ab97d253e7a1e851f3202ec395d7e3933f021c1a018eaa2c76b9338d`.
- Actions tam ZIP SHA256 `f361fb551b2d2f497468ae9eb5e6cdc95a38bcb3f8b3f0e975fcbd7c4e9e57b9`; ZIP CRC ve paket içi APK eşitliği doğrulandı. Manifestte INTERNET/Startup provider yok.
- Fiziksel cihaz testi yapılmadı. Kullanıcının videosu eski 26.14 başlangıç hatasının kanıtıdır; 26.15 hedef yönlendirme tekrarı telefonda ayrıca doğrulanmalıdır. Başarılı başlangıçta logda `DISCOVERY_TARGET ... target=@... attempt=...` ve ardından hedef profil görünmelidir.
- Actions dosyaları 7 Aralık 2026'da sona erer. Releases workflow'u onay engeli nedeniyle açılmadı; kalıcı imza sorunu sürer ve kaldırarak kurulum yerel verileri silebilir.

## 26.15 — yorumcu/retweetçi hedef başlangıcı ve hız

1000026864.mp4 cihaz videosu 26.14'ün retweetçi görevinde doğru görev hesabını doğruladığını, fakat kayıtlı hedefe gitmeden görev hesabının kendi profilinde kaldığını kanıtladı. Neden: `beginOperation`, hedef ACTION_VIEW isteğini kendi profil doğrulama callback'i içinde hemen gönderiyordu; X bu geçişi yuttuğunda OPEN_DISCOVERY_TARGET yalnız altı saniyelik zaman aşımını bekliyordu.

- 26.15 hedef yönlendirmesini ayrı aşamaya aldı: 450 ms sonra tek kayıtlı hedef açılır, tam hedef `@handle` görünene kadar en fazla üç kontrollü deneme yapılır. Denemeler farklı anahtarla gerçekten gönderilir ve `DISCOVERY_TARGET target/attempt/screen` olarak loglanır. Tam hedef kanıtı olmadan tweet veya kullanıcı üzerinde işlem yoktur.
- Varsayılan hızlar: işlemler arası 500 ms, hesap geçişi 1800 ms, görevler arası 1500 ms; runtime tick 250 ms. Kullanıcı ayarındaki işlem alt sınırı 500 ms. Kimlik/sonuç doğrulamaları korunmuştur.
- Yeni `DiscoveryTargetLaunchPolicy` ve üç regresyon testi eklendi. Sürüm code63 / 26.15-discovery-target-start. CI ve cihaz testi henüz yapılmadı; sonuç kaydı sonradan eklenecek.
- 26.14 fiziksel cihazda onaylı kullanıcı takibi çalıştı; yorumcu/retweetçi hedef başlangıcı çalışmadı. Bu yeni düzeltme fiziksel cihazda henüz kanıtlanmadı.
- GitHub Releases `contents:write` workflow'u önceki otomatik onay engeli nedeniyle etkinleştirilmedi. Kaynak main'e ve APK/tam ZIP başarılı Actions çıktısına eklenecek. Kalıcı imza hâlâ açık sorundur.

## 26.14 — doğrulanmış derleme ve teslim sonucu

- APK kaynak commit: cf753f84eb60567cf5ee4e06f94b0848f03023cb. Son üç düzeltme Compose gönderi ayrıntısı tanıma, erişilebilirlik açıklaması dönüşümü ve gövde tarihlerinin gönderi yaşı sayılmamasıdır.
- Başarılı CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34210727302 . APK/tam paket artifact 10049890216; rapor artifact 10049891213. 174 test geçti; 0 başarısız, hata veya atlanan. Test, lint, assemble, apksigner ve manifest kontrolleri başarılı.
- AtmacaNext-26.14.apk: versionCode62 / 26.14-engagement-follow, 20557532 bayt. SHA256 4fbba8da1c25feb43b96e44f990cd9a3e6ea85642b27ed3d50aad1c91e14e0da.
- Tam ZIP SHA256 42404ac7286798f5a89533c9fa206361d3d55c1f72c7003b886e031ce68f9c5a. ZIP CRC, paket içi/dışı APK eşitliği, sürüm manifesti, INTERNET izni yokluğu ve test XML toplamları ayrıca doğrulandı.
- Sertifika SHA256 b6786a2083b288229609c1185a5f5532f4499d7f6b72b9441a7102aac9ee32f9; 26.13 imzasından farklı. Üzerine kurulum reddedilebilir; kaldırmak kayıtlı hesap/görev/ayar/bildirimleri siler. Kalıcı imza sorunu sürüyor.
- 26.13 onaylı kullanıcı takibi kullanıcı tarafından fiziksel telefonda başarılı doğrulandı. 26.14'ün Beklemede sayımı, boş kaynak geçişi ve yorumcu/retweetçi akışları fiziksel telefonda henüz doğrulanmadı. 174 test sentetik erişilebilirlik/birim testidir; gerçek X cihaz uyumluluğunu tek başına kanıtlamaz.
- Hesap başına tek hedef nihai kullanıcı talimatıdır. Hedefin yalnız kendi gönderileri arasından yaşı en az 120 dakika olanlar işlenir; yeni, belirsiz yaşlı, sabitlenmiş ve reklam gönderileri atlanır. Değişken yeniden gönderim sayısı yalnız seçili etkileşim sekmesi kanıtı olarak okunur.
- Yeni takip sonrası Beklemede/Requested görülürse işlem bir kez sayılır; önceden Beklemede olan kullanıcı tekrar hedeflenmez. Onaylı kaynakta aday yoksa ilerleme korunarak önceki listeye dönülür ve ziyaret edilmemiş başka kullanıcı açılır.
- Kod/test/notlar main'dedir. APK ve tam ZIP Actions çıktısında ve sohbet teslimindedir. Actions artifact 7 Aralık 2026'da sona erer. Kalıcı Releases yayını önceki contents:write otomatik onay engeli nedeniyle yapılmadı; workflow yetkisi değiştirilmedi.

## 26.14 — Beklemede, boş kaynak, tek hedefli yorumcu/retweetçi takip

Kullanıcı 26.13 onaylı takibin fiziksel telefonda başarılı çalıştığını doğruladı. Bu cihaz doğrulaması önceki test edilmedi kayıtlarından daha günceldir; 26.13 taze erişilebilirlik okuma yolu korunur. Yeni istek: yeni takip sonrası Beklemede/Requested işlem sayılacak, boş onaylı kaynakta başka kullanıcı aranacak; hesap başına tek hedef ve en az 120 dakikalık gönderilerden eskiye ilerleyen yorumcu/retweetçi takip.

- VerifiedFollowPolicy istek gönderildi sonucunu başarı sayar; aynı anda Follow varsa çelişkili sonuç sayılmaz. Önceden Beklemede olan düğme takip adayı olmaz. Başarı processedHandles'a girer, sayaç bir kere artar; sonraki tick tekrar saymaz. İstek gönderme, karşı tarafın onayladığı anlamına gelmez. FOLLOW_REQUEST kaydı bunu belirtir.
- Onaylı kaynak aday havuzu boşsa RETURN_VERIFIED_SOURCE ile önceki profile/listelere geri gidilir. Görünür ziyaret edilmemiş kullanıcı kaynak seçilir; sayaç/işlenmiş kullanıcılar korunur. Onaylı sekmesi olmayan kaynak da atlanır. Ziyaret edilmiş kaynak yeniden seçilmez; 30 saniye içinde erişilebilir aday bulunamazsa kısmi ilerleme korunarak duraklar.
- Tek hedef: yeni hedef politikası en fazla 1. Hedef düzenleme tek alan; Kaydet eski çoklu kaydı bu hedefle değiştirir. Eski çoklu kayıtlar kullanıcı kaydedene kadar silinmez, runtime ilk aktif hedefi kullanır.
- Son beş gönderi sınırı kaldırıldı. Hedef yazar kimliği eşleşen, yaşı en az 120 dakika olan gönderiler işlenir; yaşı bilinmeyen/yeni/sabitlenmiş/reklam gönderileri atlanır. Kaynak biterse Geri ile aynı hedefin daha eski gönderilerine devam edilir, ilerleme sıfırlanmaz. Tarih-only kayıtlar saat bilinmediğinden gün sonuna göre muhafazakâr hesaplanır.
- Retweetçi akışı videodaki Alıntıları görüntüle → Gönderi Etkileşimleri → sayısı değişken '... tarafından yeniden gönderildi' seçili sekmesi. Retweet/Repost eylem düğmesi seçici değildir; seçili sekme doğrulanmadan takip yok. Türkçe/İngilizce adlar ve değişken sayılar için EngagementListEvidence.
- Yorumcu profil geçişi gerçek satırdaki tam kullanıcı adına dokunur; biyografi bahsetmesi kullanılmaz. Gönderinin yazarı ve kendi hesap dışlanır. Profilde header üstündeki düz Follow seçilir; öneri kullanıcılarının düğmesi seçilmez. Following/Beklemede sonucu aynı kimlikte doğrulanır, yorumlara Geri ile dönülür. Yorum ekranında genel Follow düğmelerine doğrudan basılmaz.
- Keşif başlangıcı hedef profile ACTION_VIEW/NEW_TASK ile yönlenir; eski REORDER_TO_FRONT bayrağı kullanılmaz. Sonraki dönüşler profil URL tekrarı yerine Geri kullanır. 26.13 fresh-root okuma yorumcu/retweetçi görevlerinde de etkin; import ve unfollow yolu korunur.
- 9 ek regresyon: değişken yeniden gönderim sayısı, yanlış sekme/eylem reddi, seçili sekme zorunluluğu, Requested sonucu/çelişki/seri sıfırlama, 119-120 dk sınırı ve belirsiz yaş, değişen zaman/etkileşim sayısıyla gönderi anahtarı, etkileşim giriş etiketi. Tek hedef testi yeni kurala güncellendi. CI sonucu bekleniyor.
- Sürüm 26.14-engagement-follow / code62. Bu yeni akışlar fiziksel cihazda çalıştırılmadı; birim testler X'in tüm cihaz varyantlarında uyumluluğu kanıtlamaz. Kalıcı imza ve Releases contents:write önceki otomatik onay engeli devam ediyor.

## 26.13 — doğrulanmış derleme ve teslim

- APK kaynak commit: 79ee50f3be170db16e497ee5193255d9e732a049. Main kaynak kodu korunarak bu sonuç kaydı yalnız belgelere eklenir; APK tekrar derlenmez.
- Başarılı CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34189529216 ; APK/tam ZIP artifact 10041766953, rapor artifact 10041767453. 163 test; 0 başarısız, hata, atlanan. Lint/assemble/apksigner/manifest kontrolleri geçti.
- AtmacaNext-26.13.apk versionCode61 / 26.13-fresh-accessibility-tree, 20557536 bayt, SHA256 0c4635e8a33453229ca70dd97e46925eb5a58c87f953636cc5684f60ff40a888.
- Tam ZIP SHA256 e8a9207d312f7e8ce8d3f912ed358f96aa82067f6f3348f2ddd03c42835920fb. ZIP CRC, paket içi APK eşitliği, gerçek manifest sürümü, INTERNET/Startup provider yokluğu ve test XML toplamları ayrıca doğrulandı.
- Sertifika SHA256 c0549c123cf09a09180b1f9e0939154ecc8f5916a3ec6ece7efc21da82bc079a; 26.12'den farklı. Üzerine kurulum reddedilebilir. Kaldırmak kayıtlı hesap, görev, ayar ve bildirimleri siler. Kalıcı imza açık sorundur.
- Cihazda yeni sürüm test edilmedi. 26.12 cihazda takip başlatamamıştır. Yeni sürümün Android cache temizlemesi bu cihazda kanıtlanmadı; UI_FRESH ve VERIFIED_TAB kayıtları kontrol edilmelidir. Ham X ağacı tazelendikten sonra da yanlış sekme veriyorsa başka erişilebilirlik/katman sorunu vardır; seçili sekme doğrulamasını kaldırarak geçilmemeli.
- Taze root yoksa eski paket olayıyla X yeniden açılmaz; 15 saniye sınırla beklenir, sonra duraklar. Ekran yenileme hareketi yok. Başlangıç ve takip sonuçları aynı taze okuma yolunu kullanır.
- Kaynak/test/notlar main'de; APK ve tam ZIP Actions çıktılarında ve sohbet tesliminde. Tam ZIP kaynak, APK, test raporları ve CI sonuçlu not defterini içerir. Actions dosyaları sürelidir. Önceki otomatik onay reddi nedeniyle kalıcı Releases yayını yapılmadı, contents:write yetkisi etkinleştirilmedi.

## 26.13 — ekranda onaylı sekme açıkken eski Followers ağacının okunması

8 Eylül 08:03 logu ve 1000026808.mp4 incelendi. 26.12 kaynak profiline giriyor; yenileme tekrarı azalıyor. Ancak videoda Onaylanmış takipçiler açıkken VERIFIED_TAB logu selected=2/FOLLOWERS_LIST, eski Tanıdığın takipçiler/Takipçiler/Takip ediliyor başlıkları ve arkadaki profil sayacını içeriyor. Onaylı başlık logda yok. Bu nedenle önceki yalnız sözlük düzeltmesi cihaz sorununu çözmedi; 159 test cihaz doğrulaması değildi.

Kodda service XML ve onAccessibilityEvent filtresi TYPE_WINDOW_CONTENT_CHANGED ile TYPE_VIEW_SELECTED olaylarını dinlemiyordu. Her yeni rootInActiveWindow çağrısının taze alt düğüm getireceği varsayılmıştı; Android cache invalidasyonu yapılmıyordu. Kesin cihaz cache içeriği elimizde yok; video/log uyuşmazlığına ve bu kod boşluğuna yönelik düzeltme yapıldı. UI erişilebilirliği hâlâ uygulamanın yayımladığı bilgiye bağlıdır.

- XML ve servis filtresine içerik/sekme seçimi olayları eklendi; mevcut erken tick ve tek worker düzeni korundu.
- Onaylı takip görevinin her okumadan önce Android 13/API33+ clearCache çağrılır, ardından yeni root alınır ve refresh doğrulanır. Eski root önce alınarak tekrar kullanılmaz. Android 8–12 yalnız root.refresh ve içerik olaylarından yararlanır; clearCache API bu sürümlerde yoktur. Bu X pull-to-refresh değildir, ekrana dokunmaz/ağ isteği yapmaz.
- FreshRootReader bu sırayı ortak uygular. Ayrılmış veya bulunamayan root işlem için kullanılmaz. UI_FRESH logu aşama, Android sürümü, cacheCleared, rootRefreshed ve pencere kimliğini kaydeder.
- VERIFIED_TAB teşhisi genel Takip et düğmeleriyle dolmaz; sekme başlıklarını, durumlarını ve sınırlarını kaydeder.
- Hesap importunun cache okuma yolu ve takipten çıkma akışı değiştirilmedi. Yalnız Takip et/geri takip et ayrımı, limit ilerlemesi, son onaylı listeden rastgele yeni kaynak ve üç geri dönüş kuralları korundu. Ekranda seçili onaylı sekme kanıtı olmadan takip başlatılmadı.
- Dört test cache temizlemenin root okumadan önce yapılması, refresh başarısızlığının reddi, eksik rootta önceki okumanın kullanılmaması ve değişen ilişki durumunun yeni okumadan alınmasını kapsar. Bunlar Android/X cache davranışının fiziksel testi değildir.
- versionCode61 / 26.13-fresh-accessibility-tree. CI bekleniyor; sonuç sonraki kayıtta. Yeni APK fiziksel telefonda test edilmedi. Kaynak 26.12 main üzerinden alındı; eski yerel 26.9 dosyaları kullanılmadı.
- Android resmi API33 clearCache kaynağı: https://developer.android.com/reference/android/accessibilityservice/AccessibilityService#clearCache() . Kalıcı imza ve Releases contents:write onay engeli sürüyor; yayın yetkisi değiştirilmedi.

## 26.12 — doğrulanmış APK ve teslim sonucu

- Kaynak commit b8c023c2f6fa818ac9074b7182b3e479cd8d706f (main). Bu sonuç kaydı yalnız belgedir; APK aynı kaynak derlemesinden teslim edilir.
- Başarılı CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34188597647 . APK/tam paket artifact 10041442033; test/lint raporları 10041442244. 159 test, 0 başarısız/hata/atlanan. Test, lint, assemble, apksigner ve manifest kontrolleri geçti.
- AtmacaNext-26.12.apk: code60 / 26.12-verified-tab-label, 20557532 bayt; SHA256 d62945b98d7ed758f5fa3f78bd8718f8541b0191c426f81e9f941424064d8bc5.
- Tam ZIP SHA256 ce7de6dd45e25552cf0d44573c45c0f2447dfca31f2ad0b10de290fd15638b75. ZIP CRC, paket içi/dışı APK eşitliği, manifest sürümü/INTERNET izni yokluğu ve test XML toplamları doğrulandı. Tam paket kaynak, APK, test raporları, manifest, hash ve CI sonuçlu NOT_DEFTERI içerir.
- APK sertifikası SHA256 257e3fe18f7f1d6984a49c7ee97a0ce8036f43319e60600595db61dd2f0f4672; 26.11 sertifikasından farklı. Üzerine kurulum reddedilebilir; eski uygulamayı kaldırmak kayıtlı hesap/görev/ayar/bildirim verilerini siler. Kalıcı imza hâlâ açık sorundur.
- Fiziksel X/telefon testi yapılmadı. Verilen 26.11 videosu Türkçe Onaylanmış takipçiler etiketinin eksikliğini ve liste başındaki yenilemeleri gösterdi; yeni davranış cihazda doğrulanmalıdır. Takılma sürerse yeni VERIFIED_TAB kaydı incelenmeli; seçili durum kanıtı olmadan takip başlatılmamalı.
- Kod/test/notlar main'de. APK ve tam ZIP Actions üzerinde ve sohbetten teslim edilir. Kalıcı GitHub Releases yayını önceki otomatik onay reddi nedeniyle tamamlanmadı; contents:write workflow etkinleştirilmedi. Actions artifact süreli saklamadır, kalıcı Releases teslimi değildir. Eski sürümler silinmedi.

## 26.12 — cihazdaki Onaylanmış takipçiler etiketi ve yenileme düzeltmesi

8 Eylül 2026, 07:39–07:40 cihaz logu ve 1000026806.mp4 incelendi. Kullanıcının 26.11 cihazında dört hesap taranmış ve Atmaca dönüşü doğrulanmış. Dinamik kaynak profili artık PROFILE olarak okunuyor. Video açık/seçili sekmenin tam Türkçe adının "Onaylanmış takipçiler" olduğunu gösteriyor; önceki sözlük yalnız "Onaylı" ve "Doğrulanmış" biçimlerini içerdiğinden ekran UNKNOWN kalıyor. Bu, ham ağacın seçili alanının paylaşıldığını tek başına kanıtlamaz; düzeltme sonrası cihaz doğrulaması gerekir.

- XUiVocabulary.fullVerifiedFollowersHeaders ortak tam başlık sözlüğü eklendi. XUiActions sekme tıklaması ve RelationshipTabInspector/ScreenDetector aynı yeni Türkçe varyantı tanır. Sadece görünür başlık yeterli değildir: gerçekten seçili sekme kanıtı korunur.
- Kendi Followers listesinin başında geri kaydırma reddedildiğinde ListGesture.backward ile pull-to-refresh üretilmez. Yerel dikey liste eylemi kullanılır; kullanıcı adı ve konumları sabitlenince yeni bir kaydırma göndermeden kaynak seçilir. Kapsayıcı okunamıyorsa tahmini hareket yerine duraklar.
- Verified liste kaydırmaları da kullanıcı satırının dikey kapsayıcısından yapılır; genel yatay pager seçimi engellenir.
- Onaylı sekme doğrulanamazsa kendi profile gidip gezinmeyi tekrar başlatmak yerine VERIFIED_TAB teşhisiyle duraklar. Ekran, seçili sekme ve görünür takip başlıkları loglanır.
- Limit eksikse yalnız en son onaylı listeden toplanan adaylar arasından rastgele, ziyaret edilmemiş kullanıcı seçme ve gerçek satırına dokunma korunur. Doğrulanmış ilerleme ve işlenmiş hedefler sıfırlanmaz. Son listede aday kalmazsa kendi Followers listesinden başka kaynak üretmez; eksik sayıyı açıkça göstererek duraklar.
- Yalnız Takip et; Geri takip et/Takip ediliyor atlama, üç farklı ardışık geri dönüş ve bildirim davranışları korunur. Hesap importu ve takipten çıkma değişmedi.
- Beş regresyon testi: gerçek Türkçe başlık/ortak sözlük, yüklenmekte olan seçili sekme, komşu sekme yanlış pozitif reddi, ilişki düğmesi ayrımı, son listeden rastgele kaynak/ziyaret edilmiş hesap reddi.
- versionCode 60 / 26.12-verified-tab-label. CI henüz çalıştırılmadı; sonuçlar aşağıdaki sonraki kayıtta belirtilecek. Yeni APK fiziksel telefonda test edilmedi. Main'e kod/test/notlar kaydedilecek; yerel eski 26.9 çalışma dosyaları kullanılmadı ve ezilmedi.
- Kalıcı debug imzası ve Releases contents:write onay engeli sürüyor; yayın yetkisi değiştirilmedi. Mevcut Actions APK/tam ZIP üretimi korunur.

# Atmaca Next — sohbetler arası devir notu

Son güncelleme: 7 Eylül 2026. Bu not ve kaynak kod GitHub'da tutulur; başka ChatGPT hesabından devam ederken önce bu dosyayı oku. Önceki sohbet dosyalarına erişebildiğini varsayma.

## 26.11 — doğrulanmış derleme sonucu

- Kaynak commit: 3ab25eab6570e268fd7a5e07802475f2ea45f154 (main). Bu sonuç kaydı belgedir; APK bu kaynak commit'ten üretildi.
- Başarılı CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34187259126 . APK/tam paket artifact 10040984103; raporlar 10040984479. 154 test geçti; 0 başarısız, hata, atlanan. Test/lint/assemble ve APK imza/manifest kontrolleri başarılı.
- AtmacaNext-26.11.apk, code59 / 26.11-public-profile-evidence, 20557532 bayt. SHA256 92f8ae4418f4c52b65f4b98768a9cfbc5e8bcb85565286c0a6b11ff6a8b9c7df.
- Tam ZIP SHA256 9067a2f8e959b9c4e680f4b4dcff2e2fdbddc777f07c856caff78382f14223ff. ZIP CRC, test XML toplamları, gerçek manifest ve paket içi APK eşitliği doğrulandı. Paket kaynak ZIP, test XML ZIP, APK, manifest, hash ve gerçek CI sonuçları ekli NOT_DEFTERI içerir.
- Sertifika SHA256 83e98b0b3cf9298107d1a449539e5702bc943e1b99fa73a8891554a7b100f474. Önceki 26.10 sertifikasından farklı. Üzerine kurulum uyumsuz olabilir; kaldırmak hesap/görev/bildirim verilerini siler. Kalıcı imza sorunu açık.
- Fiziksel telefonda/X üzerinde yeni sürüm test edilmedi. Kullanıcının 26.10 cihaz kanıtı kaynak profiline dokunmanın çalıştığı; profil UNKNOWN kaldığıdır. 26.11'in split-counter düzeltmesi sentetik ağaç testleriyle doğrulandı, cihazdaki kesin node ayrımı henüz paylaşılmadı. Başarısızlıkta PROFILE_EVIDENCE satırını ve erişilebilirlik teşhisini incele; süre artırarak veya rastgele kimlik kabul ederek geçme.
- Kod/test/notlar main'dedir, APK/ZIP ayrıca sohbet teslimidir. Actions artifact 7 Aralık 2026'da sona erer. Kalıcı Releases yayını önceki contents:write otomatik onay reddi nedeniyle tamamlanmadı; kullanıcı bu kapsamı onaylamadı. Yayın workflow yetkisi değiştirilmedi; eski APK'lar silinmedi.

## 26.11 — başka profil UNKNOWN / ortak profil kanıtı

8 Eylül 07:25 cihaz logu: 26.10 artık doğru dinamik kullanıcının profiline giriyor; sonra UNKNOWN olarak kalıyor ve 15 saniyede duraklıyor. Kullanıcı profilin açıldığını doğruladı. Ham erişilebilirlik ağacı paylaşılmadığı için alanların cihazdaki kesin ayrımı henüz bilinmiyor. Kod incelemesi: kendi profil Edit profile ile tanınırken başka profil için iki sayacın sayı+etiketinin aynı düğümde olması şarttı; split/stacked sayaçlar desteklenmiyordu. Önceki 147 test bu varyantı kapsamıyordu.

ProfileSurfaceEvidence, görünür başlık kullanıcı adı + aynı satırdaki iki gerçek sayacı okur. Sayı/etiket ayrı veya dikey bölünmüş olabilir; yakınlık ekranın gerçek metin boyutuna göredir. Biyografi bahsetmesi/tweet yazarı başlık kimliğini değiştirmez. Seçili ilişki sekmesi profil kanıtı değildir; uzak sayılar, gizli alanlar ve yalın Follow düğmesi sayaç değildir. ScreenDetector, XIdentityDetector ve XNavigator artık bu kanıtı ortak kullanır; sayaç tıklaması doğrulanan etiketin sınırına yapılır, geniş üst kapsayıcıya çıkılmaz. Eski tanıma yolları uyumluluk için korunur.

OPEN_SOURCE_PROFILE sayaç tıklaması reddedildiğinde yeniden tick planlamaması da düzeltildi; bu dal artık sessizce asılı kalmaz. Zaman aşımında PROFILE_EVIDENCE satırı ekran/okunan başlık/ikili sayaç/seçili sekme durumunu loglar; sonraki teşhis yalnız UNKNOWN'a dayanmaz.

7 regresyon: public split sayılar, Türkçe birleşik sayılar, dikey sayılar/farklı ölçekler, liste-profil ayrımı, gizli/uzak sayı reddi, yanlış biyografi kimliği, gerçek üretim okuyucularıyla Followers→dinamik profil→Verified→düz Follow→sonraki kaynak→3 geri dönüş sözleşmesi. Bunlar sentetik erişilebilirlik testleridir; Android/X fiziksel uçtan uca testi değildir. Fiziksel test yapılmadı. Yalnız Follow, ilerleme koruma, üç geri dönüş/bildirim kuralları korunur. Sürüm 26.11-public-profile-evidence / code59. CI bekleniyor; main/teslim sonuçları sonraki kayıtta. İmza ve kalıcı Releases yetki engeli sürer.

## 26.10 — başarılı APK / devir sonucu

- Kaynak commit: abf9a9df1816774f373063b458a73480cfb604e7 (main). Bu sonuç kaydı yalnız dokümandır; teslim APK bu kaynaktan derlendi.
- CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34186206047 . APK/tam ZIP artifact 10040636855; raporlar 10040637307. 147 test geçti, 0 başarısız/hata/atlanan. Test, lint, assemble, APK imza/manifest kontrolü başarılı.
- APK: AtmacaNext-26.10.apk; versionCode 58 / 26.10-source-row-navigation; 20557528 bayt; SHA256 2a3ef649832f03d6fcffc3d8a42e665b0f51d7bbc891719cbf5484c5c0cd4609.
- Tam ZIP SHA256: 65dde36a78f1acfc5757b979d5417a33a784ce822955b80aeec4ca271718359b. ZIP CRC, manifest sürümü, dış/iç APK eşitliği, test XML toplamları doğrulandı. Tam paket APK, hash, manifest, kaynak, test raporları ve CI sonuçları ekli not defteridir.
- Sertifika SHA256: b9a851ec7ed412309493b46667cf7140195fd75c334ec1ce8c11b4857e69856c. 26.9 teslim sertifikasından farklı; üzerine kurulum uyumsuz olabilir, kaldırma yerel hesap/görev/bildirim verilerini siler. Kalıcı imza sorunu açık.
- Fiziksel telefon/X testi yapılmadı. Kullanıcının videosundaki ilk kaynakta kalma hatasını doğrulamak için: gerçek Followers listesindeki değişken ilk kullanıcıya dokunma → aynı kimlikte PROFILE → kaynak takipçileri → Verified followers. Rastgele sonraki kaynakta aynı listedeki satır bulunmalı; düz Follow/geri dönüş/bildirim kuralları korunur.
- Kod/test/notlar main'de. APK/ZIP sohbetten teslim edilir. Actions dosyaları 7 Aralık 2026'ya kadar süreli; kalıcı Releases yayını önceki contents:write otomatik onay reddi nedeniyle hâlâ engelli. Kullanıcı bu kapsamı onaylamadı; workflow yetkisi değiştirilmedi. Eski derlemeler silinmedi.

## 26.10 — 26.9 cihaz hatası: kaynak profile gerçek satır dokunuşu

8 Eylül 2026. Kullanıcının 7 Eylül 23:04 logları ve 1000026774.mp4 videosu incelendi. Kendi hesap ve gerçek Followers sekmesi doğru; dinamik ilk takipçi doğru okunuyor. 23:04:54 profile/temmytiwa92 komutundan sonra ekran hiç PROFILE olmuyor, FOLLOWERS_LIST kalıyor. Aynı URL yöntemiyle kendi profile dönüş de sonuçsuz. Bu isim örnek olup kodda sabitlenmedi. Önceki birim testler sekme/kullanıcı seçimini doğruluyordu, gerçek Android URL yönlendirmesini değil.

- Onaylı takip akışında kaynak için launchXProfile kaldırıldı. SourceProfileTarget görünür, etkin, ayrı ve tam @kullanıcı alanını seçer; biyografi bahsetmesi, düğme açıklaması, gizli/sıfır boyutlu alan reddedilir. XUiActions yalnız bu alanın güncel ekran sınırına erişilebilirlik dokunuşu gönderir; bütün satır/üst kapsayıcı/takip düğmesine yükselmez. Sabit koordinat yok.
- OPEN_SOURCE_PROFILE gerçek PROFILE + tam kaynak kimliği bekler. Ekran listede kaldıysa 2 saniye sonra aynı kullanıcı alanına yalnız bir kez tekrar dokunur. 15 saniyede doğrulanmazsa kullanıcı atlayıp yanlış profilde ilerlemek yerine duraklar. Gönderilen dokunuş başarı kanıtı sayılmaz.
- Rastgele kaynak mevcut onaylı listeden görülmüş havuzdan seçilir; LOCATE_SOURCE_ROW o kullanıcı görünmüyorsa aynı listede geriye kaydırıp gerçek satırı bulur ve dokunur. Profil doğrulanınca ziyaret edilmiş sayılır; doğrulanmış takip sayısı korunur. 30 saniyede bulunmazsa sahte başarı/URL atlaması yok, duraklama var.
- Onaylı görevin başlangıcında zaten doğrulanmış kendi profil tekrar URL ile başlatılmaz. Kendi profile dönüş gerektiğinde X içinde Geri, Anasayfa hesap menüsü ve Profil satırı kullanılır, tam kimlik doğrulanır. 30 saniye/10 gezinme sınırı var.
- Düz Takip et kuralı, üç farklı ardışık geri dönüşte hesap atlama, bildirimler ve Anasayfa korunur. Hesap importu ve takipten çıkma kod yolu değiştirilmedi.
- Sürüm 26.10-source-row-navigation / versionCode 58. 5 hedef seçimi regresyon testi eklendi. CI sonucu bekleniyor; fiziksel X cihaz testi yapılmadı. Kalıcı imza ve Releases yetki engeli devam ediyor.

## 26.9 — doğrulanmış derleme ve teslim (7 Eylül 2026)

- Kaynak commit: 980614e2bc8296fdac40893eec3d856d85d23cf4, main. Bu sonuç kaydı yalnız belge güncellemesidir; teslim APK'sı bu kaynak commit'ten üretilmiştir.
- Başarılı CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34156844490 . APK/tam paket artifact: 10031315464; test/lint raporları: 10031315734.
- 142 test geçti: 0 başarısız, 0 hata, 0 atlanan. testDebugUnitTest, lintDebug, assembleDebug, APK imza ve manifest kontrolleri başarılı. ZIP CRC, APK SHA256, tam paket içindeki APK eşitliği ve test XML toplamları ayrıca doğrulandı.
- APK: AtmacaNext-26.9.apk, 20.557.528 bayt, versionCode 57 / 26.9-followers-tab-source, package com.atmacanext.v258. SHA256: 25b38540fffa988f180fe487cf20b52046e6e99bf91c3f092d691e3720579287.
- Sertifika SHA256: be83861dc35edd3a3b5d96a9f394095d5d994cd804a49028cbd4d742d115ed0e. Teslim 26.8 sertifikasından farklıdır; üzerine kurulum uyumsuz olabilir. Uygulamayı kaldırmak hesap/görev/bildirim verilerini siler. Kalıcı imza sorunu çözülmedi.
- Tam ZIP: AtmacaNext-26.9-TAM-PAKET.zip; SHA256 d25a3d28b89780f61946c88944aa246681476a43727cf2a57e10af0ce352fb55. APK, hash, manifest, gerçek CI sonuçları eklenmiş NOT_DEFTERI.txt, kaynak ZIP ve test XML ZIP içerir.
- Değişen kod: ScreenDetector, RecentFollowerSelector, AutomationRuntime, VerifiedFollowPolicy, XUiActions, AppServices, TaskOrchestrator, AtmacaNextApp, DashboardScreen; yeni NotificationStore. Regresyonlar: RecentFollowerRegressionTest, VerifiedFollowFlowTest, yeni NotificationFeedTest. Ayrıntılı davranış ve gerekçeler alttaki 26.9 bölümlerindedir.
- Fiziksel cihaz/X testi ve yeni Anasayfa görsel cihaz doğrulaması yapılmadı. Cihazda denenecekler: gerçek Followers ilk değişken kaynak → seçili Verified followers; yalnız düz Takip et; 10/30 ilerlemeyi koruyan rastgele kaynak geçişi; üç farklı ardışık geri dönüşte hesabı atlayıp sıradaki hesap, zil bildirimi ve yeniden açılışta kalıcılık.
- Kaynak/testler/notlar main'dedir. Actions artifact sürelidir (6 Aralık 2026). Kalıcı GitHub Releases teslimi henüz tamamlanmadı: AGENTS.md'deki önceki otomatik onay reddi nedeniyle contents:write yayın taslağı etkinleştirilmedi; bu somut kapsam için kullanıcı onayı gerekir. APK ve ZIP sohbetten ayrıca teslim edilir. Başarılı derlemeyi tekrar çalıştırıp aynı sürümü başka debug imzasıyla değiştirmeyin.

## 26.9 — kullanıcının son kuralları ve Anasayfa

Kullanıcı bu çalışmada açıkça şu kapsamı ekledi: yalnız Verified followers sekmesinde Takip et/Follow; hiçbir Geri takip et/Follow back/Sen de takip et düğmesine basma. Düğmenin kendi metniyle beraber tıklanacak üst öğenin açıklaması da denetlenir; çelişki varsa işlem yapılmaz.

Üç farklı hedefte ardışık Takip ediliyor→Takip et geri dönüşü hesabın onaylı takip işlemini durdurur. Başarı sayısı artmaz; sıradaki kuyruk hesabıyla devam edilir. Bu bir kullanıcı durdurma kuralıdır, X günlük limitinin teknik kanıtı değildir. Kuyrukta aynı hesabın kalan çalıştırılabilir işleri önceki akıştaki gibi atlanır. NotificationStore bu olay için kullanıcı adı, doğrulanan/hedef sayısı, tarih ve sıradaki hesabı kalıcı uygulama içi bildirim olarak kaydeder. Olay kimliği kuyruk+hesap bazındadır; tekrar eden runtime olayı bildirim çoğaltmaz. Son 200 bildirim ve okundu durumu SharedPreferences içinde saklanır; uygulama silinirse bunlar da silinir.

Yeni Anasayfa varsayılan sekmedir: sağ üst bildirim zili/okunmamış rozeti, durum özeti, aktif hesap, çalışan görev ve Görevler/Hesaplar kısayolları. Bildirimler zil ile açılır, açılınca mevcut bildirimler okundu işaretlenir. Android push/izin sistemi eklenmedi; istenen bildirim alanı uygulama içindedir.

Kaynakta uygun kişi biterse O KAYNAĞIN onaylı listesinde görülen kullanıcılar arasından rastgele, ziyaret edilmemiş ve kendi hesap olmayan bir kaynak seçilir. Sonraki kaynak açılırken aday havuzu temizlenir; eski kaynaklardan rastgele seçim yapılmaz. 100 kaynakta keyfi durdurma kaldırıldı. Doğrulanmış ilerleme ve işlenmiş hedefler korunur; 10/30 sonrasında kalan 20 için devam edilir. Erişilebilir aday hiç kalmaması, belirsiz işlem sonucu veya gerçek X uyarısı gibi durumlarda limit dolmuş sayılmaz. İlk kaynak yine gerçek Followers listesinin en üstündeki değişken kullanıcıdır; örnek kullanıcı adı kodda sabitlenmez.

4 bildirim regresyon testi eklendi, rastgele kaynak testi uygun aday kümesini/ziyaret edilmiş kaynak dışlamasını denetler. 26.9 tamamlanmış yeni kapsamın CI sonucu ve teslim bilgisi sonraki kayıtla güncellenecek. Yeni Anasayfa ve X akışının fiziksel cihazda çalıştırıldığı iddia edilmez.

## 26.9 tamamlama — gerçek seçili sekme / değişken kaynak

Kullanıcının 1000026767.mp4 videosu yeniden incelendi: Followers you know sekmesinde kalınıyor. İşaretli ekranlar gerçek Followers sekmesinin ilk satırındaki DEĞİŞKEN kullanıcıyı ve onun Verified followers sekmesini gösteriyor. Örnekteki kullanıcı adı sabitlenmedi.

Önceki 26.9 CI (34154887746) 133 testten 1'inde kaldı: switchingToActualFollowersAllowsSourceSelection. Ham seçili sekme ve snapshot yolları farklı davranıyordu; snapshot'ta tek kullanıcı/ilişki düğmesi olmayan liste UNKNOWN oluyordu. ScreenDetector artık her iki yolda da seçili sekmeyi satır yüklenmesinden bağımsız tanır. Followers you know OTHER olarak korunur; başlığın yalnız görünmesi yetmez.

AutomationRuntime kaynak listesi yükleme kontrolünde takip düğmesi aramıyor; görünür, ayrı kullanıcı adı alanını esas alıyor. RecentFollowerSelector liste başı denetiminde kullanıcı adlarıyla beraber dikey sınırları da izler; aynı isimler kayarken erken liste başı kararı verilmez. Her çalıştırmada ilk uygun kullanıcı güncel ekrandan yeniden seçilir. Kaynak profil kimliği doğrulanır, ardından Verified followers seçili olmadan takip işlemi başlamaz. Soldaki Verified followers görünmüyorsa sağa kaydırma ve görünür sekmeye tıklama 26.9 akışında korunur.

5 ek regresyon testi: tek satır/boş seçili sekme, ham-snapshot eşitliği, komşu Verified başlığı, kaymaya devam eden aynı kullanıcılar. Önceki başarısız test değiştirilmeden korunmuştur. CI sonucu bekleniyor; gerçek cihazda yeni 26.9 çalıştırılmadı. Sürüm adı 26.9-followers-tab-source / versionCode 57 korunur; önceki 26.9 yayımlanmış APK üretmemişti. İmza ve kalıcı Releases workflow onay sınırlamaları devam eder.

## 26.9 — gerçek Followers sekmesi ve değişken ilk kullanıcı

1000026767.mp4 (28,07 sn) incelendi. X, kendi profilinden takipçilere girince Followers you know sekmesinde kalıyor. 1000026769.jpg ve 1000026772.jpg işaretleri gerçek Followers listesinin en üstündeki kullanıcı profilini, ardından o profilin Verified followers listesini gösteriyor. Kullanıcı bu kişinin sürekli değişeceğini açıkça belirtti; örnek kullanıcı adı kodda sabitlenmedi.

- RelationshipTabInspector, Followers you know etiketini OTHER olarak ayırır. ScreenDetector bu seçili sekmeyi düz Followers gibi sınıflamaz; görünür komşu Followers başlığı yeterli değildir.
- OPEN_MY_FOLLOWERS gerçek Followers sekmesine tıklar; seçili olmasını bekler. Liste başına kaydırmada yatay pager yerine kullanıcı satırlarının dikey kapsayıcısı kullanılır.
- RecentFollowerSelector görünür, ayrı @kullanıcı_adı alanlarını üstten alta sıralar. Biyografideki bahsetmeler, gizli düğümler, kendi hesap ve ziyaret edilmiş kaynaklar dışarıda kalır. Takip ediliyor veya Geri takip et olması kaynak profil seçimini engellemez. En üst kullanıcı her çalıştırmada yeniden okunur; örnek resimdeki ad kaydedilmez.
- Kaynak profil, okunan kullanıcı adıyla X içinde açılır ve kimliği doğrulanır. Kaynağın takipçilerinde Followers you know açılırsa yine Verified followers seçimine devam edilir. Resimde Verified followers sol tarafta olduğundan görünmüyorsa sağa hareketle sol sekme gösterilir; öncelik görünür sekmeye doğrudan tıklamadır.
- Sadece Takip et düğmesini işleme, doğrulanmış işlem limiti, üç ardışık geri dönüşte hesap değiştirme, koyu görev arayüzü korunur.
- Sürüm 26.9-followers-tab-source, versionCode 57. Sekme ayrımı ve değişken kaynak için 8 yeni regresyon testi. CI bekleniyor; fiziksel cihazda 26.9 test edilmedi.
- Kod/notlar main, APK ve tam ZIP GitHub Actions çıktısında. Kalıcı imza ve Releases yetkisi konusundaki önceki sınırlamalar devam ediyor.

## 26.8 doğrulanmış APK ve ZIP teslimi

- Kaynak: 3e4e49b81b217e0588ae1ca3ed6b5f9d7b8debb7, main. Bu not commit'i aynı kodun devamıdır.
- Başarılı CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34153574384 . APK ve tam paket artifact: 10030254744; rapor artifact: 10030255188.
- APK: AtmacaNext-26.8.apk, versionCode 56 / 26.8-verified-follow, 20.524.760 bayt. SHA256: b6e1aba207615655c45abcb9f324c43048580ea2bc54f8ca86b9ce03a01cde7b.
- Sertifika SHA256: 023f4a43d95024eca7b98e68ce29f04123b3760172f9bcc31e5cce5d7c58a43f. 26.7 teslim sertifikasından farklı; kaldırıp kurma Atmaca verilerini siler. İmza sorunu hâlâ açık.
- 125 test: 0 başarısız, 0 hata, 0 atlanan. ZIP CRC, manifest, APK SHA256, paket içindeki APK eşitliği ve test XML toplamları kontrol edildi. APK INTERNET izni içermez. Gerçek X cihaz testi yapılmadı.
- Tam ZIP: APK, manifest, SHA256, NOT_DEFTERI.txt, kaynak ZIP ve test XML ZIP içerir. APK ve ZIP kullanıcıya sohbetten de teslim edilir. GitHub Actions arşivi sürelidir; kalıcı Releases yayın taslağı etkin değil.
- Son sertleştirme: takipçi listesi yüklenmeden kaynak seçilmez; standart kaydırma yoksa erişilebilirlik hareketiyle geriye kaydırılır, sabit liste başı görülünce ilk kaynak seçilir. Başarı sonucundaki düz Follow denetimi çelişkili Follow back açıklamasını da reddeder.
- Cihazda sıradaki kontrol: kendi profil → ilk takipçi → kaynak takipçileri → seçili Verified Followers; sadece Follow; kaynak değişimi; limitte bitiş; üç ardışık Following→Follow dönüşünde sıradaki hesaba geçiş. Bu geri dönüş kuralı kullanıcı isteğiyle uygulanan durdurma sezgisidir, X'in kesin günlük limit bilgisi değildir.

## 26.8 — onaylı kullanıcı takip akışı

Kullanıcı önceki şikayette yanlış APK yüklediğini doğruladı ve doğru 26.7 sürümünün güzel çalıştığını bildirdi. 26.7 limit/arayüz düzeltmeleri korunuyor. Yeni istek yalnız onaylı kullanıcı takibi.

- Kendi profil kimliği doğrulanır, takipçi sayacına girilir ve takipçiler listesinin başındaki ilk ziyaret edilmemiş kullanıcı kaynak seçilir. Bu sıralama X'in görünen liste sırasıdır; görünmeyen zaman bilgisi tahmin edilmez.
- Kaynak profilin takipçileri açılır. Onaylı/Doğrulanmış Takipçiler veya Verified Followers sekmesinin seçili olduğu doğrulanır. Etiket görünüyorsa tıklanır; görünmüyorsa ekran boyutuna göre sola kaydırıp tekrar aranır (en fazla 6 deneme). Görünen ama seçili olmayan başlık takip yetkisi değildir.
- Yalnız Takip et / Follow düğmeleri işlenir. Geri takip et, Sen de takip et, Follow back ve Takip ediliyor / Following atlanır. Çelişkili metin-açıklama varsa düğmeye basılmaz.
- Aynı kullanıcı satırında Takip ediliyor durumu en az 2 saniye sabit görülünce başarı sayılır. Satır yoksa veya durum kesinleşmezse 7 saniye sonunda duraklar; başarı veya X limiti uydurulmaz.
- Takip ediliyor görüldükten sonra aynı satır yeniden Takip et olursa geri dönüş sayılır. Üç ardışık farklı işlemde geri dönüş: mevcut hesap kuyruğundaki çalıştırılabilir işler atlanır ve sıradaki hesabın görevi başlatılır. Bu, kullanıcının istediği durdurma sezgisidir; X günlük limitinin kesin teknik kanıtı değildir. Başarılı takip geri dönüş serisini sıfırlar; sayılmamış geri dönüşler başarılı sayıya eklenmez. Açık X limit/izin/uyarı pencerelerinin genel duraklama davranışı korunur.
- Kaynakta uygun kişi kalmazsa açık onaylı listeden görülen başka kullanıcı kaynak seçilir; onun profili ve onaylı takipçileriyle devam edilir. Kendi hesap ve ziyaret edilmiş kaynaklar tekrar seçilmez. Açık listeden aday kalmazsa kendi takipçilerinden başka kaynak aranır. 100 kaynakta koruma duraklaması, kendi liste başını bulmada 30 saniye sınırı vardır.
- Değişen bölümler: AutomationRuntime, TaskOrchestrator, RelationshipTabInspector, ScreenDetector, XUiActions, ListGesture; yeni VerifiedFollowPolicy ve 11 regresyon testi. Önceki iki ekran testi artık seçili sekme kanıtı içerir.
- Sürüm 26.8-verified-follow, versionCode 56. 125 test geçti; 0 hata/başarısız/atlanan. Test, lint, APK ve imza/manifest kontrolleri başarılı. Fiziksel telefonda bu yeni akış test edilmedi.
- APK/TAM-PAKET.zip/kaynak/test ZIP/not defteri GitHub Actions çıktısında üretilir. Kalıcı Releases yayın yetkisi hâlâ etkin değil. Kalıcı imza çözülmedi; yeni debug imzası eski uygulama üstüne kurulumla uyuşmayabilir.

## 26.7 doğrulanmış teslim

- Kaynak commit: c9a1853f48c115f4d88476db1eebae55e99ec6f1 (main). Bu not güncellemesi aynı kodun devamıdır; başka sohbetten daha yeni kaynak olup olmadığını kontrol et.
- Başarılı CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34127246584 . APK/TAM-PAKET ZIP artifact: 10020680411, test/lint rapor artifact: 10020681215.
- AtmacaNext-26.7.apk: 20.524.764 bayt, SHA256 4c1e0c0a1650e2ed3787b65495993597049e898d3ab440ede2dabfd89d857ab5.
- Sertifika SHA256: c69d27cbfcaa3e5c38cb42e63559fba4983bc275498a9c9fe84695aeba57fb9d. Teslim 26.6 imzasından farklı; üzerine kurulum mümkün olmayabilir, kaldırma verileri siler. Kullanıcı bilgilendirildi.
- 114 test geçti. APK sürümü 55 / 26.7-unfollow-limit-ui; INTERNET ve InitializationProvider yok. ZIP CRC, APK hash, tam paketteki APK eşitliği ve test XML toplamları doğrulandı.
- Tam paket kaynak ZIP, test XML ZIP, APK, SHA256, manifest ve gerçek CI sonuçları eklenmiş NOT_DEFTERI.txt içerir. Kullanıcıya APK ve ZIP doğrudan verilir; GitHub Actions üzerinde aynı paket saklanır. Releases otomatik yayın taslağı önceki yetki engeli nedeniyle etkin değil. Actions artifact sürelidir; kalıcı Releases arşivi tamamlanmış sayılmamalı.
- Yeni görev sekmeleri arasında geçerken önceki sekmenin seçimi temizlenir; görünmeyen bir görev türü yanlışlıkla eklenmez. Düzenleme ilk açılışında mevcut görevin kategorisi seçilir.
- Açık cihaz kontrolü: iki hesapta 5+5 (Geri Takip Et sonuçları dahil), belirsiz sonuçta ek kişiye geçmeme, daha kısa aralıklar ve yeni arayüz. Birim test/derleme fiziksel X doğrulaması değildir.

## 26.7 — limit, hız ve görev ekranı (7 Eylül 2026)

Kullanıcı iki hesapta geçiş ve görevin Atmaca'ya dönüşünü başarılı bildirdi; ikinci hesap limit 5 olmasına rağmen fazladan takipten çıktı. 1000026740.mp4 (219,88 sn) incelendi: ikinci hesapta sonuç düğmeleri Geri Takip Et oluyor. Kod sadece takip et/follow kabul ettiği için bu işlemleri saymayıp yeni kişilere devam ediyordu.

- AutomationRuntime: sonuç kontrolü XUiVocabulary.followActions kümesinin tamamını (Geri Takip Et / Follow back dahil) kullanır. Başlatılan işlem sayısına ayrı hesap/döngü sınırı eklendi; yanlış veya eksik sonuç sayımı altıncı işleme izin vermez. Belirsiz sonuç artık başka kişiyle telafi edilmez, görev duraklar. Başarı sayısı yalnız ekranda doğrulanmış işlemdir. Kısmi görev yeniden başlatılırken döngü başlangıç sayacı düzeltilmiştir.
- Sonucun sabit görülme süresi 1500 ms yerine 650 ms; varsayılan işlemler arası bekleme 1800 yerine 800 ms. Önceden kullanıcı tarafından kaydedilmiş özel bekleme değeri korunur. Asıl 5–10 sn gecikme Geri Takip Et sonucunun okunmaması nedeniyle oluşuyordu.
- TasksScreen: diğer ekranların koyu kart/zemin renkleri, okunaklı açık yazı ve yeşil vurgu; beyaz zemin üstünde beyaz yazı hatası giderildi. Yeni görevlerde Takip ve Etkileşim sekmeleri. Tweet/görselli tweet/alıntı oluşturma seçenekleri ve kategori kaldırıldı; eski kayıtlar veritabanından silinmedi, görev ekranındaki çalıştırılabilir listeye dahil edilmez. Yeni görev varsayılanı Takipten çık.
- Altı yeni regresyon testi: TR/EN Follow back, yanlış etiketler, 5 deneme sınırı, iki hesap, döngü ve kısmi ilerleme.
- Sürüm 26.7-unfollow-limit-ui, versionCode 55. 114 birim testi geçti (0 hata, 0 başarısız, 0 atlanan); test/lint/APK ve imza/manifest kontrolü başarılı. Gerçek telefonda 26.7 test edilmedi.
- Her derleme GitHub Actions çıktısına APK yanında kaynak ZIP, NOT_DEFTERI.txt, SHA256 ve manifest içeren TAM-PAKET.zip ekler. Yayımlama yetkili Releases taslağı etkinleştirilmedi; önceki otomatik onay engeli sürüyor. Kaynak, test ve notlar main'e kaydedilir. Kalıcı imzalama çözülmedi; farklı debug derlemeleri üzerine kurulum uyuşmayabilir.

## Kalıcı APK / ZIP ve not defteri arşivi

Kullanıcının isteğiyle her başarılı main APK derlemesi için GitHub Releases arşivleme taslağı hazırlandı. OTOMATİK YAYIN HENÜZ ETKİN DEĞİL: otomatik onay incelemesi main'e contents:write yetkili kalıcı workflow eklenmesini, bu yetki kapsamı açıkça onaylanmadığı gerekçesiyle reddetti. Etkinleştirme denenmedi; taslak docs/archive-release.proposed.yml konumunda ve çalışmaz. Kullanıcıya neden ve somut kapsam sorulur. Kod/not kaydı ile mevcut Actions APK/ZIP dosyaları bu engelden etkilenmez. Aşağıdaki yayın davranışı tasarım açıklamasıdır. scripts/archive_release.py mevcut Actions çıktısını indirir, SHA256 ve test XML sonuçlarını doğrular, aynı APK'yı yeniden derlemeden yayımlar. APK yanında kaynak, raporlar, manifest ve ayrıntılı NOT_DEFTERI.txt içeren tam paket ZIP vardır. Her yayın kaynak sürüm ve build numarasıyla ayrıdır. Güncel teslim edilen 26.6 için başlangıç arşivi build 34111507110'dur. Başka build aynı sürüm numarasına sahip olsa bile farklı imzalı olabilir; teslim edilen APK kaynağı korunur. Bu değişiklik uygulama motorunu değiştirmez; arşivleme ve proje devamlılığı içindir.

## 26.6 teslim ve inceleme sonucu — 7 Eylül 2026

- 1000026724.mp4 incelendi (9,51 saniye): BildirimHaber1 menüsü ve hesap seçici art arda açılıp kapanıyor; aktif hesap değişmiyor. Bu kayıt takipten çıkma işlemini göstermiyor. Kullanıcının limit 5 iken 1 işlem sonrası durma bildirimi için cihaz sonucu hâlâ açık.
- Diğer sohbetin 1219b9d0f12c644e7e6287a310d05c0637f15b86 commit'indeki 26.6 düzeltmeleri incelendi; çalışan 26.5 hesap import akışı korundu. Bu incelemede yeni motor değişikliği yapılmadı.
- Test edilmiş 26.6 kaynak commit'i: 1219b9d0f12c644e7e6287a310d05c0637f15b86, dal: fix/task-switch-unfollow-26-6. Bu not commit'i aynı kaynağın devamıdır ve main'e ileri taşıma ile aktarılır. Main'in kodu 26.6 ile aynı; ek değişiklik devir notudur.
- Başarılı CI: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34111507110 . İndirilen XML raporlarında 108 test, 0 hata, 0 başarısız, 0 atlanan; lint, APK derleme ve imza/manifest doğrulama adımları başarılı.
- Teslim APK: AtmacaNext-26.6.apk, 20.524.752 bayt, versionCode 54; SHA256 d42ac79b403103f809ae31a128158ba26ab3cedd0555b8a79e7532aa1164314b. APK artifact 10014628414; test raporu artifact 10014629217. ZIP CRC ve APK SHA256 kontrol edildi. Manifest INTERNET ve InitializationProvider içermiyor.
- APK sertifika SHA256: 08548462e04814cb2425e2d56f414fcbf8e636709826b64a7f3f9dc09db69fd1. Teslim edilen 26.5 sertifikasından farklı; üzerine güncelleme kurulamaz. Kaldırma uygulama verilerini siler. Kullanıcıya bu somut risk belirtilir; kalıcı imzalama çözülmedi.
- Gerçek telefonda 26.6 görev hesabı geçişi ve 5 doğrulanmış takipten çıkma henüz test edilmedi. Kullanıcının mevcut kurulu sürümü videodan belirlenemiyor; videodaki hatanın 26.6'da tekrarlandığı varsayılmamalı. Sonraki çalışma önce 26.6 cihaz sonucu ve RUNTIME/NAV loglarını esas almalı.
- Aşağıdaki 26.5 test/APK bölümleri tarihsel kayıttır; güncel teslim bilgileri bu bölümdedir.

## 26.6 güncellemesi — görev hesabı seçimi / takipten çıkma

Kullanıcı 26.5 hesap eklemesini cihazında BAŞARILI doğruladı: 4 hesap, 0 okunamayan; Atmaca'ya dönüş de doğrulandı (7 Eylül 12:56:15–12:56:55). Hesap ekleme tamamlandı kabul ediliyor; bu akışı yeniden tasarlama.

Yeni sorun: aktif hesabın dışındaki iki hesap seçilerek başlatılan takipten çıkma görevinde hedefe geçilmiyor. Logda hedefin seçili olduğu söylenerek hesap seçici kapanıyor, yanlış aktif hesabın menüsünde seçici tekrar açılıyor. 4 kurtarma denemesi aynı döngüyü tekrarlıyor. Kullanıcı aktif hesapta 1 takipten çıkma sonrası durma da bildirdi; gönderilen log 12:57:46'da ilk denemenin ortasında kesiliyor, ikinci denemenin logu yok. 1000026723.mp4 47 saniye ve başarılı hesap ekleme akışını gösteriyor; görev hatasını gösteren video olarak değerlendirilmemeli.

Kodda bulunan nedenler ve 26.6 değişiklikleri:

- AccountSwitcherInspector.isHandleSelected hedef satırından ortak liste atasına çıkarak başka hesabın seçim işaretini hedefe ait sayabiliyordu. Seçim kanıtı yalnız tek kullanıcı adını içeren alt ağaçla sınırlandı; AccountRowSelectionEvidence eklendi.
- AutomationRuntime görev hesap seçicisini görünce artık seçili işaretine dayanarak satırı atlamıyor; hesap eklemede cihazda çalışan tam kullanıcı adı tıklamasını yapıyor. Sonrasında aktif menü kimliği ve kendi profilindeki hedef doğrulanıyor. Yanlış hesaptan işlem yapılmıyor.
- Menü/seçici/profil açılışına 1200 ms yerleşme beklemesi eklendi; olay akışının art arda tıklama üretmesi engelleniyor.
- Takibi bırak onayına basıldıktan sonra hâlâ görünür olan aynı pencere, genel popup kolunda görevi durdurabiliyordu. UnfollowConfirmationPolicy ile yalnız bir kez onay, kapanış için sınırlı bekleme ve gerçek zaman aşımında duraklatma eklendi.
- İlişki sonucu kontrolü hedef kullanıcı adı yaprağında durmak yerine o kullanıcıya ait düğmeyi içeren satırı arıyor. Geometrik geri dönüş yalnız dikey olarak örtüşen kullanıcı adı/düğmeyi bağlıyor; komşu satır veya üstteki Following sekmesi bağlanmıyor. RelationshipRowGeometry eklendi.
- Çelişkili Follow/Following kanıtı başarı sayılmıyor. Takip durumunun geri dönmesi tek başına günlük limit sayılıp görev tamamlanmıyor; doğrulanamayan durum duraklatılıyor. Gerçek X limit penceresinde duraklama korunuyor.
- Hesap ekleme kayıt/sayaç/harvest akışı değişmedi. İlk işlemden sonra durmanın kullanıcı cihazındaki kesin nedeni ikinci deneme logu olmadan kanıtlanmış değildir; yukarıdakiler kaynakta bulunan hatalardır.
- Sürüm: 26.6-task-account-switch, versionCode 54. 13 yeni regresyon testi eklendi; 108 testin tamamı geçti, güncel teslim ve test bilgileri en üstte.

## Kullanıcının çalışma tercihi

Kullanıcı sohbet dolduğunda başka ChatGPT hesabından devam ediyor. Yapılan bütün kod değişiklikleri, testler ve güncel durum bu depoda kalmalı. İşi yalnız sohbet mesajında veya geçici çalışma dizininde bırakma. Sonraki düzeltmelerde bu notu güncelle; hangi dalda/commit'te olduklarını ve ana dala aktarılıp aktarılmadıklarını açık yaz. Şifre, token ve özel imzalama anahtarı ekleme.

## Depo ve sürüm

- Depo: https://github.com/xbildirim1-debug/Atmaca-Next
- Ana dal: main.
- Güncel düzeltme: 26.6-task-account-switch, versionCode 54.
- Android paket adı: com.atmacanext.v258; namespace: com.atmacanext.app.
- Önceki sürüm: 26.4-reliable-navigation, versionCode 52.
- 26.5 kod commit'i: 782349ccd7f7a4c9b7808e144623d9fa5c62dbd4.
- Düzeltme dalı: fix/account-sync-home-26-5.
- İnceleme kaydı: https://github.com/xbildirim1-debug/Atmaca-Next/pull/1
- Bu devir notunu içeren commit, test edilmiş düzeltmenin devamıdır. main bu commit'e normal ileri taşıma ile güncellenir; kod yalnız düzeltme dalında bırakılmaz. PR durum etiketi yerine main geçmişini esas al.

## Son bildirilen hata ve kanıt

Kullanıcı 1000026716.mp4 videosunu ve 7 Eylül 2026 loglarını gönderdi. Video incelendi: X ana akışta kalıyor, hesap menüsü açılmıyor. Ham video bu depoya yüklenmedi.

Log özeti:

```text
12:33:12.343 screen=HOME popup=NONE
12:33:12.374 ACCOUNT_SYNC DRAWER | Hesap menüsü açılıyor
12:33:13.137 screen=FOLLOWING_LIST popup=NONE
12:33:13–28 stage=DRAWER screen=FOLLOWING_LIST saved=0 skipped=0
12:33:32.802 X ekranına ulaşılamadı
12:33:33.050 Atmaca Next'e dönüş doğrulandı
12:33:47.920 DRAWER | Hesap menüsü açılıyor
12:33:48.183 screen=FOLLOWING_LIST
12:34:07.964 Zaman aşımı stage=DRAWER target=null screen=FOLLOWING_LIST
```

Kök neden: ana akıştaki Following/Takip edilenler sekmesi ile gönderilerdeki kullanıcı adları, ilişki listesi kurallarını tetikleyebiliyor. HOME'dan DRAWER aşamasına geçtikten sonraki snapshot FOLLOWING_LIST olarak sınıflanınca yalnız HOME için çalışan menü tıklaması yürümüyor. Ham seçili sekme denetimi de aynı ana akış sekmesini gerçek takip listesi sanabiliyor. Bu bir hesap şifresi veya oturum açma hatası değil.

## 26.5'te değişen dosyalar

1. `app/src/main/java/com/atmacanext/app/automation/HomeTimelineEvidence.kt`: yeni. Görünür Sana özel/For you ile Following sekme çiftinden veya home_timeline kimliğinden ana akış kanıtı üretir; süslenmiş sekme etiketlerini destekler.
2. `ScreenDetector.kt` (aynı klasör): menü/seçici katmanları ve ana akış kanıtı, ham seçili ilişki sekmesi ve liste sezgilerinden önce değerlendirilir. Tek parametreli mevcut detect çağrısı korunur. Gerçek takip listesi ve profil ayrımları korunur.
3. `AccountSyncController.kt`: hesap menüsü ve seçici tıklamalarında 1200 ms animasyon beklemesi; tıklama sonucu logu; DRAWER/SWITCHER/VERIFY_DRAWER aşamalarında beklenmeyen ekran için sınırlı toparlanma. Var olan 3 denemelik bütçe ve hesap süre sınırları korunur.
4. `XNavigator.kt`: genel avatar/profile_image/user_image kimlikleri ve genel profil fotoğrafı etiketleri sınırsız menü seçiminden çıkarıldı. Özel menü etiketleri ve üst araç çubuğu sınırlarıyla avatar seçimi korundu; görünürlük kontrolü eklendi. Önceden var olan oran tabanlı son çare bu değişiklikte kaldırılmadı.
5. `app/src/test/java/com/atmacanext/app/automation/AccountSyncHomeRegressionTest.kt`: 9 yeni regresyon testi.
6. `app/build.gradle.kts`: versionCode 53, versionName 26.5-account-sync-home.
7. `.github/workflows/android-build.yml`: APK/artifact adları 26.5'e güncellendi.

## Test sonucu ve sınırı

Başarılı çalışma: https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34108017552

- Test edilmiş kaynak commit'i: 782349ccd7f7a4c9b7808e144623d9fa5c62dbd4.
- 95 birim testi: 0 başarısız, 0 hata, 0 atlanan.
- Bunların 9'u yeni hesap ekleme regresyon testidir.
- Türkçe/İngilizce ana akış, seçili Following akışı, gönderi yazarları yüklenirken ekran ayrımı, ham seçili sekme, süslenmiş sekmeler, akış üzerindeki menü/seçici, gerçek ilişki listesi, gizli ana akış ve profil örnekleri kontrol edildi.
- testDebugUnitTest, lintDebug, assembleDebug ve apksigner verify başarılı.
- İndirilen APK manifesti ve SHA256 dosyası doğrulandı.
- Gerçek Android cihazında X oturumlarıyla uçtan uca test YAPILMADI. Birim testi ve başarılı APK derlemesi, kullanıcının telefonundaki tüm akışların çalıştığını kanıtlamaz. Bu tarihten sonra kullanıcı 26.5 hesap eklemesini cihazında başarıyla doğruladı; yeni görev sorunu en üstte kayıtlı.
- Görevlerin tamamının düzeldiği iddia edilmemeli. Hesap ekleme için son kullanıcı doğrulaması en üstte.

## Kullanıcıya teslim edilen APK

- Dosya: AtmacaNext-26.5.apk; 20.524.760 bayt.
- SHA256: aa1b6763b711951315af526151231d7f367597bfcb6e6feeab01adaa4380400c
- İlgili GitHub Actions APK artifact ID: 10013278541, adı AtmacaNext-26.5-APK.
- Test raporu artifact ID: 10013279421, adı validation-reports.
- Yukarıdaki çalışma sayfasının Artifacts bölümünde bulunur. Artifact ZIP'inin içinde APK, SHA256 ve manifest.xml vardır.
- Kullanıcıya APK doğrudan sohbetten de teslim edildi. APK ikili dosyası git kaynak ağacına eklenmedi; GitHub Actions çıktısındadır.
- Bu artifact'in mevcut son kullanma tarihi 6 Aralık 2026. Süresi dolduğunda aynı kaynaktan yeniden derlenebilir, ancak aşağıdaki imza sorunu nedeniyle byte/imza eşitliği varsayılmamalı.

## İmzalama: somut açık sorun

Mevcut CI geçici Android debug anahtarı kullanıyor. 26.4 ile kullanıcıya teslim edilen 26.5'in sertifikaları karşılaştırıldı ve FARKLI oldukları doğrulandı:

- 26.4 sertifika SHA256: 06e9ab2a6841f9d37363c1afecebe4336e96f1f95e0acee76aa2a3eef1d6c17c
- Teslim edilen 26.5 sertifika SHA256: f3022244f909fd47d13313c078b590eaeb6c3caa59fafa6a5f2067ac46f341e5

Aynı paket adıyla 26.5, önceki 26.4'ün üzerine güncelleme olarak kurulamaz. Eski Atmaca'yı kaldırmak uygulama içi verileri siler; kullanıcı bu konuda bilgilendirildi. Önceki imzalama özel anahtarı bu oturumda bulunmadı. Eski APK'dan özel anahtar çıkarılamaz. Sonraki üretim güncellemelerinde güvenli, kalıcı imzalama kurulmalı; keystore veya parolalar herkese açık depoya yazılmamalı. main'e taşıma sonrası yeniden derlenen APK'nın da bu teslim edilen APK ile aynı sertifikada olduğu varsayılmamalı.

## Derleme ve çalışma mimarisi

- Java 17; Gradle 9.5.0; compileSdk 37.1; targetSdk 36; minSdk 26; build-tools 36.0.0.
- Workflow: `.github/workflows/android-build.yml`; main push, pull_request ve workflow_dispatch tetikler.
- Komut: `gradle --no-daemon testDebugUnitTest lintDebug :app:assembleDebug --stacktrace`.
- Gradle wrapper JAR mevcut değil; CI setup-gradle kullanır.
- Yerel X Android uygulaması ve AccessibilityService kullanılır. X API/Selenium ile değiştirme.
- APK INTERNET izni istemez; internet bağlantısını X kullanır.
- Hesap import/switch: AccountSyncController; ekranlar: ScreenDetector; menü gezinmesi: XNavigator; oturum kanıtı: AccountSwitcherInspector.
- Hesap tarama kimlik ve sayaç doğrulaması yapar; eksik bilgi başarılı kayıt sayılmaz. Mevcut en fazla 10 hesap sınırı korunur.
- Tablet ve farklı ekran boyutları gereksinimi devam eder; yeni sabit piksel koordinatları ekleme.
- README ve eski V19/V25/V26 notları tarihsel içerik taşır. Örneğin eski 100 kullanıcı derinliği talebi ile README'deki 26.3'ün görünür satırdan başlama davranışı farklıdır. Bu hesap ekleme düzeltmesi takipten çıkma davranışını değiştirmedi; eski gereksinimi kendiliğinden geri yükleme.

## Sonraki asistanın başlayacağı yer

1. Bu dosyayı, README'yi, güncel main commit'ini ve app/build.gradle.kts sürümünü oku. Başka bir sohbetin daha yeni commit eklemiş olabileceğini kontrol et.
2. Hesap ekleme 26.5 cihaz doğrulaması tamamlandı. Yeni görev düzeltmesinin cihaz sonucunu esas al; henüz yapılmayan testi yapılmış gibi yazma.
3. Beklenen import akışı: HOME → DRAWER → ACCOUNT_DRAWER → SWITCHER → ACCOUNT_SWITCHER → HARVEST → SELECT → VERIFY_DRAWER → SAVING; sonra sıradaki hesap ve sonunda Atmaca'ya dönüş.
4. Sorun sürerse ACCOUNT_SYNC ve NAV loglarını, ilgili ekranın erişilebilirlik kanıtını incele. Kullanıcı adını/takip sayaçlarını okumadan hesaba başarı yazma; açılmayan menüye başarılı deme.
5. Hesap ekleme doğrulandıktan sonra çoklu hesap görev sırası, görev sonu dönüş ve diğer bildirilen görev sorunlarını ayrı kanıtlarla değerlendir. Bu değişiklik bunların tamamını doğrulamaz.
6. Mevcut telefon uygulaması kararlı olmadan daha önce ertelenen çoklu emülatör mimarisine geçme.
7. Her yeni düzeltmeyi test et, GitHub'a kaydet, bu notu son testler, APK ve kalan sorunlarla güncelle. Kullanıcı aynı talimatları başka hesapta tekrar etmek zorunda kalmasın.
## 26.16 — doğrulanmış derleme sonucu

- Kaynak commit b82e89d7d3267bcd01e783015d3a9eabbd7a2440; başarılı CI https://github.com/xbildirim1-debug/Atmaca-Next/actions/runs/34219134897 . APK/tam paket artifact 10053247649, rapor artifact 10053248488.
- 178 test, sıfır hata/başarısız/atlanan. APK code64 / 26.16-native-profile-route, 20.573.912 bayt, SHA256 `afbfd5174610264f1cd825c3f0b72cc5c397c01b1cb70a6ebb391a21e28d8b0d`.
- Tam paket SHA256 `1fa266432501f141aa3fef83de35602f3640da577be6fb348f0d3b5a96b64179`; CRC, paket içi APK, manifest sürümü ve INTERNET izni yokluğu doğrulandı.
- 26.16 yerel kullanıcı rotası fiziksel telefonda henüz test edilmedi. Başarılı olursa NAV kaydı `discovery-profile/native-user/pusholder/1` sonrasında ekran `@pusholder` olmalı. Olmazsa yeni log hangi alternatif rotaların tüketildiğini açıkça gösterecek.

## 26.16 — hedef web bağlantısı X tarafından yutuluyor

26.15 cihaz logu: hedef listeden doğru `@pusholder` geliyor; `discovery-profile/pusholder/1..3` başlangıç çağrıları başarılı yazılıyor ama ekran `@bildirimhaber1` kendi profilinden ayrılmıyor. Üç çağrı da aynı x.com web URI'siydi. 26.16 ilk olarak X'in yerel `twitter://user?screen_name=` yolunu, ardından twitter.com ve x.com yollarını ayrı ayrı kullanır. CLEAR_TOP/SINGLE_TOP eklenmiştir; her rotaya 2500 ms verilir. Tam hedef handle doğrulanmadan tarama veya takip yoktur.

- code64 / 26.16-native-profile-route. Yeni rota testi eklendi; CI ve cihaz testi bekleniyor.
- 26.15 hızlı ayarları korunur. GitHub Releases yetkisi ve kalıcı imza durumu değiştirilmedi.
## 26.20 — tweet ayrıntısındaki satır içi yanıt alanı

- Kaynak main commit: 2606b92cefd2005a9c325537149b02f003481397; CI 34309944401 başarıyla tamamlandı. 211 test; 0 hata, başarısız, atlanan. Lint, assemble, imza, manifest ve paketleme geçti.
- APK: AtmacaNext-26.20.apk, code68 / 26.20-inline-reply-engagement. SHA256 a38bfb35388bb1ac99b386f7990ff0973007c52275f508d8af74fd648b573cd4. TAM-PAKET SHA256 8062dbae87207dc370570ac60e8e183ded902357fb97e811acffda6621209e4b. ZIP CRC ve sürüm manifesti doğrulandı.
- APK/tam paket artifact 10088057069; rapor artifact 10088057552. Fiziksel X cihazında 26.20 henüz denenmedi.
- 1000026996.mp4 ve 8 Eylül 23:53 cihaz logu incelendi. Hedef profil ve iki saatlik gönderi doğru açılıyor; gerçek tweet ayrıntısında Mavi Deniz ve altındaki yorumlar görünür durumda kalıyor. Log `screen=COMPOSER` bildirdiği için yorum işleme aşaması hiç başlamıyor.
- Kök neden: X, tweet ayrıntısının altındaki `Yanıtını gönder / Post your reply` alanını editable `tweet_box` olarak yayımlıyor. 26.19 bunu tam ekran oluşturucu sanıyordu. Geri düğmesi + gönderi başlığı/aksiyon araç çubuğu/Alıntıları görüntüle kanıtı bulunan satır içi alan artık TWEET_DETAIL sayılır; gerçek tam ekran yanıt oluşturucu COMPOSER kalır.
- Yorumcu adı sabit değildir. Ayrıntıdaki hedef gönderi yazarı ve görev hesabı dışlandıktan sonra ekranda yukarıdan aşağı ilk gerçek yorum yazarı seçilir, profili açılır; zaten Takip ediliyor/Beklemede ise yeni işlem yapılmadan geri dönülür. Yeni Beklemede sonucu bir işlem sayılır. Ardından aynı tweetin sıradaki yorumuna devam edilir.
- Retweetçi yolu değişmedi fakat bu ekran düzeltmesiyle artık tweet ayrıntısında çalışabilir: `Alıntıları görüntüle` açılır, sonra sayısı değişken `... tarafından yeniden gönderildi` sekmesi seçilip doğrulanır.
- İki ekran regresyon testi ve dinamik yorum sırası testi eklendi. versionCode68 / 26.20-inline-reply-engagement. Birim test/CI ve fiziksel cihaz testi henüz yapılmadı; sonuçlar tamamlanınca bu kayıt güncellenecek.
## 26.21 — yorumcu profil hedefi ve boş etkileşim döngüsü

- Nihai kaynak main commit: 939e4c65ea686f3c65679e828d5a7f213eb85dc5; CI 34313479402 başarılı. 212 test; 0 hata, başarısız, atlanan. Lint, assemble, imza, manifest ve paketleme geçti.
- APK: AtmacaNext-26.21.apk, code69 / 26.21-comment-profile-loop; SHA256 f065bf978261a1db1defff02d958a2f73923d65043b141d44abdf7ebabb02041. TAM-PAKET SHA256 2dd10bf5f8727c9ab7399c7a2330477cbbe03f1663bef8a70c19447eb17c22fe. Artifact 10089281698; rapor artifact 10089282179. Fiziksel X cihaz testi henüz yapılmadı.
- 1000027014.mp4, 1000027015.jpg ve 9 Eylül 07:29 cihaz logu incelendi. 26.20 tweet ayrıntısını ilk anda doğru tanıyor; Compose toolbar/back semantiği sonraki tazelemede kaybolunca alttaki editable `Yanıtını gönder` nedeniyle tekrar COMPOSER oluyor. Görünür gerçek tweet/yorum satırları artık kaydırılmış ayrıntı kanıtıdır.
- Yorum başlığının merkezine dokunmak yorumcunun profili yerine yorumun kendi tweet ayrıntısını açıyordu. Birleşik `Ad @kullanıcı · süre` başlığının profil olan sol ad/kullanıcı bölgesine dokunulur. İsim sabit değildir; hedef ve görev hesabı dışlandıktan sonra görünür yorumcular yukarıdan aşağı dinamik işlenir. Takip ediliyor/Beklemede ise işlem yapılmadan geri dönülür; yeni Beklemede limitten bir işlem sayılır.
- Yorum kalmazsa ayrıntı aşağı taranır; ekran sonu kararlıysa hedef profile dönülüp sıradaki en az iki saatlik gönderi açılır. Retweetçi görevinde `Alıntıları görüntüle` yoksa en fazla sekiz tarama veya iki kararlı ekran sonunda aynı geçiş yapılır. Limit dolana ya da uygun gönderi kalmayana kadar döngü korunur.
- versionCode69 / 26.21-comment-profile-loop. Yeni regresyon testi eklendi; CI ve fiziksel cihaz testi henüz yapılmadı.
- İlk CI 34312711274 ürün kodundan değil yeni test düzeneğinin tüm düğümleri aynı koordinatta oluşturmasından dolayı tek testte başarısız oldu; gerçek ekran bantlarını temsil eden ayrı koordinatlar verilerek test düzeltildi ve yeniden çalıştırılacak.
- İkinci CI 34313057927 aynı regresyonun satır gruplama kanıtını sınıflandırmada kullanamadığını gösterdi. Kaydırılmış ayrıntı için görünür, süre taşıyan en az iki farklı yazar başlığı doğrudan erken ekran kanıtına eklendi.
## 26.25 — yorumcu Takip et tıklaması ve sonraki retweet hedefi

- 1000027063.mp4 (61,16 sn) fiziksel 26.24 cihaz kaydı incelendi. Yorumcu Fth'nin ayrı Gönderi ekranı ve sağ üstteki Takip et düğmesi açılıyor fakat işlem yapılmadan bekleniyor. Cihazın düğme açıklamasına kişi adını ekleyebilen biçimi (`... takip et` / `Follow ...`) 26.24'ün dar düz etiket seçicisinde kabul edilmiyordu.
- Kişiye özel düz takip açıklamaları, Takip ediliyor/Beklemede ile çelişmediği sürece kabul edilir. Seçilen gerçek düğümde önce ACTION_CLICK denenir; yalnız bu düğüm başarısızsa aynı düğüm sınırına gesture gönderilir, yorum kartı atasına çıkılmaz.
- Retweetçi görevinde sonraki hedefin profil üst kullanıcı adı geçici olarak erişilemez olduğunda motor bekliyordu. Gönderiler yüzeyi ve hedefin kendi yazar satırı birlikte görünüyorsa hedef doğrulanır; hedef değişiminde yorum/etkileşim/gezinme sayaçları sıfırlanır. Yanlış hedefin tweeti doğrulama sayılmaz.
- İki cihaz regresyon testi eklendi. versionCode73 / 26.25-comment-follow-click-target-handoff. CI ve fiziksel 26.25 cihaz testi henüz yapılmadı.

