# Risale-i Nur Haftalık Ders Takibi — çalışma notları

Bu dosya, her oturumda kodu baştan okumadan işe başlamak için yazıldı. Kullanıcıyla **Türkçe** konuş; kısa, adım adım ve doğrudan bağlantılarla anlat.

## Ne bu uygulama
- Risale-i Nur ders halkası için haftalık ders dağıtımı (Android, WebView).
- Sıradaki kişilere haftalık parça verir, gelemeyenleri kaydırır, ders sonucunu kaydeder, WhatsApp'a metin ya da Rıka hattıyla resim paylaşır, haftalık hatırlatma bildirimi gönderir.
- Kişisel veriler **yalnızca telefonda** (ve kullanıcının kendi Google Drive yedeğinde) durur. Bu depo **herkese açık**: buraya isim ya da kişisel veri koyma.

## Dosyalar
| Yol | Ne |
|---|---|
| `web/index.html` | **Bütün uygulama** (HTML+CSS+JS, ~140 KB, tek dosya). Neredeyse her değişiklik burada. |
| `app/src/main/java/com/zakir/lemalar/MainActivity.java` | WebView + `window.Android` köprüsü (`checkUpdate`, `installUpdate`, `sectionStart`, `paragraphs`, `backup`/`restore`, `shareText`/`shareImage`, `copy`, `setReminder`…). |
| `Reminder.java`, `ReminderReceiver.java`, `BootReceiver.java` | Haftalık hatırlatma bildirimi. |
| `parcalar/<eser>.json`, `parcalar.json` | Hazır ders parçaları (Lem'alar ayrıntılı, diğerleri bölüm bölüm). Uygulama "Yeni parçaları getir" ile buradan çeker. |
| `eserler.json` | Eser listesi (id, ad, sayfa, parça sayısı). |
| `tools/build_assets.py` | `web/index.html`'i yazı tipleriyle birlikte `app/src/main/assets/index.html`'e kopyalar (CI'da çalışır). |
| `tools/build_works.py`, `tools/lemalar_detayli.json` | Parça listelerini üretme araçları. |
| `.github/workflows/build.yml` | `main`'e her push: APK derle, imzala, `v1.0.<run_number>` sürümü yayınla (`LemalarDersi.apk`). `parcalar.json` değişikliği derleme tetiklemez. |
| `app/release.p12` | Şifreli imza anahtarı; şifre `KS_PASS` gizli değişkeninde. **Dokunma, yeniden üretme** (uygulama içi güncelleme bozulur). |

## `web/index.html` içinde yol haritası
- Bütün betik **tek bir `{ ... }` bloğu içinde**: `let`/`const` (ör. `S`, `save`, `tab`) dışarıdan görünmez. Test ederken `window` üzerinden erişilemez; arayüz düğmelerine tıklayarak (`document.querySelector(...).click()`) test et.
- Durum: `S = {members, parts, next, absent, owed, lesson, history, work, removed, expanded, ...}`. `save()` kaydeder, `render()` yeniden çizer.
- Sekmeler: `tab` = `hafta` | `aylik` | `ayar`; düğmeler `[data-t]`. Görünümler `vHafta`, `vAylik`, `vAyar`.
- Tıklamaların hepsi tek bir `document.addEventListener("click", ...)` içinde, `b.dataset` (`d.xxx`) ile ayrılır (~satır 1040). Yeni düğme = yeni `data-` anahtarı + oraya bir satır.
- Ayarlar → Ders parçaları: `partsList()`, düzenleme formu `editForm(p)`, kutu `#ed-<id>`.
- Parça işlemleri: `mergeNext`/`unmerge` (birleştir/ayır), `partSplitForm`/`doSplit`/`undoSplit` (elle **➕ Böl**: bir parçayı 2–10 parçaya böler), `expandSection` (risale.online paragraflarından otomatik bölme), `splitParas`.
- Uzaktan gelen liste ile birleştirme: `mergeParts(remote)`. Kural: `S.removed` içindeki id'ler geri gelmez; `S.expanded[remoteId] = [yerel id'ler]` o parçanın yerine yereldekileri **aynı sırada** koyar. Bölünen/genişletilen parçalarda sıra bozulmasın diye bu eşlemeyi kullan.
- Haftanın tarihi: `nextMonday()`; `pendingLesson()` ders günü geçmiş ama sonucu (`history`) kaydedilmemiş dersi döndürür, kaydedilene kadar sonraki haftaya geçilmez ("Bu hafta ders yapılmadı" = `history`'ye `skipped:true` kaydı).
- Dağıtım: `planFrom(st, absent)` açık (done=false) parçaları sırayla kişilere verir; bölünmüş parçalar ayrı kişilere gider.
- Dil: arayüz Latin ya da **Osmanlıca**. `tr(t, ...v)` metni çevirir (`@` yer tutucu). Sözlük ~satır 650'de (`"Türkçe":"عثمانلیجه"`). Sözlükte olmayan metin harf harf çevrilir; önemli yeni metinleri sözlüğe eklemek iyi olur.
- **İsim çakışmasına dikkat**: `splitForm()` "Yeni bölüm ekle (metin yapıştır)" içindir. Yeni fonksiyon eklemeden önce `grep -n "function ADI"` ile aynı adın olmadığını kontrol et.

## Değişiklik akışı
1. `web/index.html`'i düzenle.
2. Sözdizimi: `python3 -c "import re;h=open('web/index.html').read();open('/tmp/a.js','w').write(re.findall(r'<script>(.*?)</script>',h,re.S)[-1])" && node --check /tmp/a.js`
3. Tarayıcı testi (Playwright, `/usr/bin/google-chrome`): sayfayı `http://app.test/` olarak `web/index.html`'den sun; `localStorage.lemalar`'a örnek durum yaz (üyeler + `parcalar/lemalar.json`'dan parçalar); `[data-t=ayar]`'a tıkla, `details`'leri aç. Örnek: `/home/claude/lt/t1.py` (oturumda varsa).
4. Commit + `git -c push.negotiate=true push` → CI APK'yı derleyip yayınlar; telefonlar "Güncelle" ile alır.
5. Push reddedilirse: Claude GitHub uygulamasının bu depoya erişimi yok. Kullanıcı https://github.com/apps/claude/installations/select_target adresinden bu depoyu eklemeli.

## Yapma
- Kişisel veri (isimler, telefonlar) depoya yazma.
- `app/release.p12`, `KS_PASS`, `applicationId`'yi değiştirme.
- Bütün `web/index.html`'i yeniden yazma; küçük, hedefli düzenlemeler yap (dosya büyük, token harcar).
