# Android Product Roadmap

Bu belge `task.md` içindeki ClaimMoney web UI görevlerinin Ramazan Flow Android uygulamasına uygulanabilir bölümünü ayırır. React, Zustand, CSS, DOM, browser gesture ve Playwright maddeleri doğrudan taşınmaz; aynı ürün sorumlulukları Compose, StateFlow, DataStore ve Android lifecycle araçlarıyla karşılanır.

## Bu iterasyonda kodlananlar

- Beş hedefli kalıcı Material 3 bottom navigation: Terminal, Flow, Tape, Sources, More
- Flow içinde `MICRO 60` ve `SIZE TIERS` sekmeleri
- `DataFreshnessEvaluator`: live, delayed, stale, connecting ve offline durumları
- Erişilebilir reconnect/stale/offline banner ve kontrollü live-region politikası
- DataStore tabanlı UI tercihleri:
  - motion: system/full/reduced
  - density: comfortable/compact
  - haptic açık/kapalı
  - significant updates only
  - whale threshold
- Bozuk DataStore okumasında güvenli varsayılanlara dönüş
- Anlamlı büyük işlemlerde cooldown etkili, ilk render’da çalışmayan native haptic feedback
- Reduced-motion modunda frame-by-frame LERP yerine doğrudan Canvas güncellemesi
- Canvas için erişilebilir metin özeti
- More/Settings ekranı ve preference reset
- Freshness stratejisi için deterministik unit testler

## Web görevlerinden Android’e doğrudan çevrilen kararlar

| Web görevi | Android karşılığı |
|---|---|
| Persistent bottom navigation | Material 3 `NavigationBar` |
| CSS design tokens | Compose theme renkleri ve typography |
| `prefers-reduced-motion` | DataStore motion tercihi + animator policy |
| Browser haptic adapter | `LocalHapticFeedback` |
| localStorage preferences | Preferences DataStore |
| ARIA live region | Compose `liveRegion` semantics |
| RAF update scheduler | 10 Hz AnalyticsActor snapshot + Canvas draw loop |
| Responsive CSS | Window width tabanlı Compose layout |
| Offline/reconnecting banner | `DataFreshnessEvaluator` + semantic banner |
| Keyboard/focus rules | Compose semantics ve Material focus davranışı |

## Taşınmaması gereken maddeler

- Zustand selector ve React hook mimarisi
- CSS `backdrop-filter`, BEM ve custom-property yapısı
- Browser `navigator.vibrate` ve Web Audio API
- DOM focus-trap implementasyonları
- Playwright browser screenshot matrisi
- `lightweight-charts` lifecycle kodu

Bunlar için Android-native karşılıklar kullanılmalıdır: StateFlow, Compose semantics, native haptic, Media3/ToneGenerator, Macrobenchmark ve screenshot tests.

## Önerilen geliştirme fikirleri

### P0 — Veri güvenilirliği

1. **Order book snapshot/delta motoru**
   - Bybit ve OKX sequence ID doğrulaması
   - Snapshot sonrası delta replay
   - Gap tespitinde otomatik resync
   - En iyi bid/ask, spread ve depth imbalance

2. **Bağlantı kalite skoru**
   - Kaynak başına median/P95 latency
   - Raw drop ve parse error oranı
   - Son mesaj yaşı
   - Tek bir `DataQuality` görünümü

3. **Sembol seçici**
   - Önce BTC, ETH ve SOL
   - Görünür seçim kontrolü
   - Mevcut adapter generation guard üzerinden güvenli switch
   - Sembol bazlı Room partition

### P1 — Ürün ekranları

4. **Chart ekranı**
   - Room aggregate verisinden Compose Canvas candlestick
   - 1m/5m/15m/1h gerçek timeframe
   - Volume ve buy/sell delta alt paneli
   - Pan/zoom için görünür reset ve timeframe kontrolleri

5. **Signals merkezi**
   - Whale, burst, flow imbalance ve cross-venue spread
   - Aktif/geçmiş filtreleri
   - Sinyal karar gerekçesi
   - Sinyal başına tek feedback ve dedupe

6. **Microstructure ekranı**
   - 5/8/16 kademe order book kontrolü
   - Cross-exchange quotes
   - Best venue ve stale quote etiketi
   - Detector event timeline

7. **Price profile**
   - Rolling second aggregates üzerinden snapshot-time rebucket
   - En fazla 60 fiyat kovası
   - POC, timeframe VWAP ve current price

### P2 — Mobil deneyim

8. **Foreground monitoring**
   - Kullanıcının açıkça başlattığı foreground service
   - Kalıcı bildirim ve stop action
   - Battery saver modunda daha düşük snapshot frekansı

9. **Gateway + FCM**
   - Arka planda çoklu exchange socket yerine Ktor gateway
   - Whale ve kritik sinyaller için FCM
   - Telefon üzerinde daha düşük batarya ve veri kullanımı

10. **Adaptive navigation**
    - Telefonda bottom bar
    - Tablet landscape’de navigation rail
    - Büyük ekranda Sources + Flow iki kolon

11. **Feedback policy**
    - Haptic cooldown
    - Audio yalnız kullanıcı etkileşiminden sonra
    - Quiet hours
    - Sinyal önceliğine göre polite/assertive feedback

### P3 — Kalite ve dağıtım

12. **Compose UI testleri**
    - Bottom navigation
    - Flow tab seçimi
    - Settings persistence
    - Offline/reconnecting banner
    - Renk dışında metinsel durum doğrulaması

13. **Macrobenchmark + Baseline Profile**
    - Cold start
    - Terminal scroll
    - 60-bucket Canvas frame timing
    - Yoğun WebSocket fixture replay

14. **Signed release pipeline**
    - GitHub encrypted secrets
    - Signed AAB ve universal APK
    - Tag tabanlı GitHub Release
    - Play Console internal testing

15. **Gözlemlenebilirlik**
    - Crash reporting
    - ANR ve startup telemetry
    - PII/credential içermeyen connection diagnostics export

## Önerilen sıradaki sprint

1. Order book model + sequence-safe delta engine
2. Fixture testleri
3. Microstructure ekranı
4. Data quality skoru
5. Compose UI navigation/settings testleri
6. Macrobenchmark modülü

Bu sıra, paper trading veya araştırma ekranlarından önce temel piyasa verisinin doğruluğunu ve mobil performansı güvence altına alır.
