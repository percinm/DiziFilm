# DiziFilm

Dizi ve film takip uygulaması. Android, iOS, masaüstü ve web için tek koddan (Kotlin Multiplatform
ve Compose Multiplatform) derlenir.

## Özellikler

- Dizi ve filmleri arama, takip etme, favorilere ekleme
- Bölüm ve sezon bazında izleme takibi
- Yeni bölüm bildirimi; çıkacak filmler için bir gün önce 20.00'de hatırlatma
- Benzer dizi ve film önerileri
- JSON ile yedekleme ve geri yükleme

Masaüstü ve web sürümlerinde bildirimler yalnızca uygulama açıkken gelir.

## Kurulum

Uygulama ücretsiz bir TMDB erişim anahtarı ister. TMDB hesabınızda **Ayarlar > API** sayfasındaki
**Read Access Token** değerini uygulamanın ayarlarına girin. Anahtarı koda veya bir issue'ya yazmayın.

## Derleme

| Platform | Komut |
|---|---|
| Android | `./gradlew :androidApp:assembleDebug` |
| Masaüstü | `./gradlew :desktopApp:run` |
| Web | `./gradlew :webApp:wasmJsBrowserDevelopmentRun` |
| iOS | Mac'te `iosApp/iosApp.xcodeproj` dosyasını Xcode ile açın |
| Testler | `./gradlew :shared:jvmTest` |

## Gizlilik ve lisans

- Verileriniz cihazınızda kalır; ayrıntılar [PRIVACY.md](PRIVACY.md) dosyasında.
- Kod [MIT lisansı](LICENSE) ile yayınlanır. TMDB'den gelen veri ve görseller bu lisansa dahil değildir.

This product uses the TMDB API but is not endorsed or certified by TMDB.
