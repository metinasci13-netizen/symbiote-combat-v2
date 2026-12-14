# Symbiote Combat • Forge 1.20.1

[1.3.0 JAR dosyasını indir](https://github.com/metinasci13-netizen/symbiote-combat-v2/releases/download/v1.3.0/symbiotemod-1.3.0.jar)

Java 17, Forge 47.2.20 ve GeckoLib Forge 4.4.9 ile derlenir. Mod JAR dosyasını ve GeckoLib'i Minecraft 1.20.1 profilinin `mods` klasörüne yerleştirin. Eski Symbiote JAR dosyasını aynı klasörde bırakmayın. Çok oyunculu kullanımda istemci ve sunucuda aynı sürüm gerekir.

| Tuş | Hareket |
|---|---|
| G | Simbiyotu aç veya kapat |
| Sol tık | Üçlü kombo |
| R | Dev yumruk |
| C | Delici saldırı |
| V | Nişan aldığın canlıyı tut, tekrar basarak bırak |
| B | Yere vur |
| Z | Görüş alanındaki en fazla sekiz hedefi yakala |
| X | Alan saldırısı |

## Serbest tutma

V ile bir canlıya nişan alıp yakalayın. Temastan sonra hedef, siz hareket ederken bakışınızı izler. Fare tekerleği mesafeyi değiştirir. V hedefi serbest bırakır. Sol tık ileri fırlatır, R daha güçlü fırlatır, B aşağı savurur. Hedef oyuncu eğilerek kurtulabilir. Sunucunun PvP ve takım korumaları geçerlidir.

## Test

Bu sürüm oyun içi doğrulama bekliyor. İlk denemeyi ayrı bir test dünyasında yapın. V ile hedefi 2–3 bloktan yakalamayı, araya blok koymayı ve menzil dışına çıkmayı deneyin. Z ile sekiz hedefin farklı zamanlarda kalktığını, R ve sol tık ile hasarın darbe sırasında geldiğini kontrol edin.

## Derleme

JDK 17 ve Gradle 8.5 ile proje dizininde `gradle build` çalıştırın. Forge tarafından yeniden eşlenen dosya `build/libs` altında oluşur. GitHub Actions başarılı bir main derlemesinden sonra yeni sürümü Releases sayfasına ekler.
