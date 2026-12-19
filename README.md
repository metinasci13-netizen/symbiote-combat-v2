# Symbiote Combat • Forge 1.20.1

## 1.4.0

[V6 JAR dosyasını indir](https://github.com/metinasci13-netizen/symbiote-combat-v2/raw/main/downloads/symbiotemod-1.4.0.jar) · [Önceki sürüm 1.3.0](https://github.com/metinasci13-netizen/symbiote-combat-v2/releases/download/v1.3.0/symbiotemod-1.3.0.jar)

Java 17, Forge 47.2.20 ve GeckoLib Forge 4.4.9 ile derlenir. Mod JAR dosyasını ve GeckoLib'i Minecraft 1.20.1 profilinin `mods` klasörüne yerleştirin. Eski Symbiote JAR dosyasını aynı klasörde bırakmayın. Çok oyunculu kullanımda istemci ve sunucuda aynı sürüm gerekir.

| Tuş | Hareket |
|---|---|
| G | Simbiyotu aç veya kapat |
| Sol tık | Üçlü kombo veya tuttuğun hedefe vur |
| R | Bir saniyeye kadar güç biriktirip bırak. Tutuşta fırlatır |
| C | Delici saldırı veya çoklu tutuşta hedef değiştir |
| V | Nişan aldığın canlıyı tut, tekrar basarak bırak |
| B | Tuttuğun hedefleri yere vur. Eller boşsa sıçrayıp yere çarp |
| Z | Önündeki en yakın sekiz hedefe kadar yakala. Tekrar basınca yere vur |
| X | Alan saldırısı |

## Serbest tutma

V ile tek hedefi 4,5 bloktan, Z ile grubu 7 blok içinde 170 derecelik açıdan yakalamayı deneyin. Tekerlek tutuş mesafesini 0,95 ile 5,5 blok arasında ayarlar. Bakışınız yönü ve yüksekliği belirler. Sol tık rakibi bırakmadan 4, 5 ve 7 temel hasarlı bir seri başlatır. Her vuruş için bir kez tıklayın. Grup içinde C ile hedef değiştirebilirsiniz. V ile hasarsız bırakın. Hedef oyuncu eğilerek kurtulabilir.

R yumruğunu bırakıp darbe gelmeden V tuşuna basın. Uygun bir rakibi havaya kaldırıp yakalamayı denersiniz. C veya üçüncü kombo darbesi sırasında da V komutu verilebilir. Rakip ölürse, araya duvar girerse veya menzilden çıkarsa yakalama gerçekleşmez. Fırlatma sırasında duvar, zemin ve başka bir canlıyla çarpışma kontrol edilir.

V6 tutuş kombosunda serbest kol direkt, çapraz ve yükselen yumruk atar. Z ile sekiz ayrı dokunaç, havaya savrulan hedefe V ile geçiş ve manuel bitirişler desteklenir. Ağ protokolü 7. Sunucu ve istemcide aynı sürümü kullanın.

## Test

Forge sunucu testlerini çalıştırmak için `gradle runGameTestServer` kullanın. Testler ayrı bir dünyada çalışır ve dağıtım JAR dosyasına girmez. Gerçek oyuncularla ağ gecikmesi, görsel uyum ve FPS ayrıca denenmelidir.

## Derleme

JDK 17 ve Gradle 8.5 ile proje dizininde `gradle build` çalıştırın. Forge tarafından yeniden eşlenen dosya `build/libs` altında oluşur. GitHub Actions başarılı bir main derlemesinden sonra yeni sürümü Releases sayfasına ekler.
