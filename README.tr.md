<h1><img src="frontend/src/logo.svg" width="32" alt=""> Producting</h1>

**PDF'lerinle sohbet et, her cevabın nereden geldiğini gör.**

[**Canlı demo → producting.online**](https://producting.online) (hesap gerekmez) · [English README](README.md)

![Bir PDF'ten cevaplanan soru ve yanında açılan kaynak metin](docs/images/chat.png)

## Ne işe yarar?

Uzun bir raporda, sözleşmede veya makalede tek bir bilgiyi aramak zaman alır. Genel bir sohbet botu
ise cevabı uydurabilir. Producting **yalnızca yüklediğin belgelere dayanarak** cevap verir ve
bilgilerin yanına numaralı kaynak koyar. Tek tıkla asıl metni görür, PDF'i o sayfada açar ve bilgiyi
kendin kontrol edersin. Cevap belgelerde yoksa bunu açıkça söylemesi istenir.

Araştırma makaleleri, sözleşmeler, ders notları, kılavuzlar ve raporlar için uygundur.

## Özellikler

- **Sayfa numaralı cevaplar:** kaynak, PDF'i doğru sayfada açar
- **Taranmış PDF'ler** OCR ile okunur (Türkçe ve İngilizce)
- **Aynı anda birden çok belge:** soru, çalışma alanındaki bütün belgelerde aranır
- **Devam soruları:** "peki neden?" gibi sorular sohbetten anlaşılır
- **Canlı cevap:** metin yazılırken ekrana gelir, sorunun dilinde cevap verir
- **Çalışma alanları** konuları ayırır, kayıtlı sohbetlere sonra devam edilebilir
- **Kayıtsız demo:** her ziyaretçiye özel bir alan açılır ve 24 saat sonra silinir
- Telefonda ve koyu modda çalışır

| Belgeler | Taranmış Türkçe sözleşme, koyu mod | Telefon |
|---|---|---|
| ![Belge listesi](docs/images/documents.png) | ![Taranmış sözleşmeden cevap](docs/images/scan-dark.png) | ![Telefon görünümü](docs/images/mobile.png) |

*Ekran görüntülerindeki belgeler kurgusaldır.*

## Bu projede ne yaptım?

Veritabanından yayındaki siteye kadar eksiksiz bir ürün:

- **RAG sistemi** (belgeden bilgi bulup cevap üretme): metin çıkarma, OCR, parçalama, embedding,
  vektör araması, yapay zekâ talimatları ve kaynak gösterme
- **REST API** (Spring Boot): hesaplar, çalışma alanları, belgeler ve canlı sohbet
- **Web arayüzü** (React ve TypeScript)
- **Güvenlik ve maliyet kontrolü:** ayrılmış kullanıcı verileri, istek sınırları ve demo kotaları
- **Yayına alma:** Docker ile kurulum, Cloudflare Tunnel ile kendi alan adımda yayın

## Sistem mimarisi

```mermaid
flowchart LR
    U([Ziyaretçi]) -->|HTTPS| CF[Cloudflare Tunnel]
    CF --> W[Caddy<br/>React arayüzü ve /api yönlendirmesi]
    W --> A[Spring Boot API]
    A --> DB[(PostgreSQL<br/>ve pgvector)]
    A --> B2[(Backblaze B2<br/>PDF dosyaları)]
    A --> T[Tesseract<br/>OCR]
    A --> AI[OpenAI<br/>embedding ve sohbet]
```

### 1. PDF yüklenince

```mermaid
flowchart LR
    P[PDF] --> V[Tür, boyut ve<br/>sayfa kontrolü] --> S[B2'ye kaydet] --> X{Sayfada metin var mı?}
    X -->|evet| C[Yaklaşık 500 tokenlık<br/>parçalara böl]
    X -->|taranmış| O[OCR] --> C
    C --> E[Embedding oluştur] --> R[(pgvector)]
```

Dosya kaydedildikten sonra işlem arka planda sürer ve durumu ekranda görünür. Her parça tek bir
sayfanın içinde kalır; doğru sayfa numarası bu sayede verilir. Sunucu kapanıp açılırsa yarım kalan
işler devam eder.

### 2. Soru sorulunca

```mermaid
sequenceDiagram
    actor U as Kullanıcı
    participant A as API
    participant V as pgvector
    participant O as OpenAI
    U->>A: Soru
    A->>O: Devam sorusunu tam soruya çevir
    A->>V: Bu çalışma alanındaki en yakın 8 parçayı bul
    V-->>A: Belge ve sayfa bilgisiyle parçalar
    A->>O: Soru ve numaralı kaynaklar
    O-->>A: [1], [2] kaynaklı cevap
    A-->>U: Canlı metin ve tıklanabilir kaynaklar
```

### Tasarım kararları

| Karar | Neden |
|---|---|
| Vektörler PostgreSQL'de (pgvector) | Ayrı bir vektör veritabanı yerine tek veritabanı yönetilir ve yedeklenir |
| Arka planda işleme | Tarama uzun sürse bile yükleme hemen cevap verir |
| Server-Sent Events | Canlı cevap için WebSocket'ten daha basittir |
| OCR yalnızca metinsiz sayfalarda | Normal PDF'ler hızlı kalır, OCR sunucuda ek ücret olmadan çalışır |
| Dosyalar nesne depolamada | Veritabanı küçük kalır, indirmeler kısa süreli bağlantılarla yapılır |

### Güvenlik

- Parolalar hash olarak saklanır, oturumlar imzalı token (JWT) kullanır.
- Her istek yalnızca kullanıcının kendi alanlarına, belgelerine ve sohbetlerine erişir.
- Belgelerdeki metin alıntı sayılır; modele, içindeki talimatlara uymaması söylenir.
- Giriş, kayıt, sohbet ve demo kullanımında istek sınırı vardır.
- Belge silinince dosyası ve vektörleri de silinir.

Cevap üretmek için soru ve ilgili metin parçaları OpenAI'ye gönderilir.

## Kullanılan teknolojiler

| Bölüm | Teknoloji |
|---|---|
| Backend | Java 17, Spring Boot 4, Spring AI, Spring Security, JPA |
| Yapay zekâ | OpenAI `gpt-4o-mini` ve `text-embedding-3-small`, Tesseract OCR |
| Veri | PostgreSQL 16 ve pgvector (HNSW indeksi), Backblaze B2 |
| Arayüz | React, TypeScript, Vite |
| Yayın | Docker Compose, Caddy, Cloudflare Tunnel |

## Kurulum ve sınırlar

Bilgisayarda çalıştırma adımları ve güncel sınırlar [İngilizce README](README.md#run-it-locally)
içinde, yayına alma adımları [DEPLOY.md](DEPLOY.md) dosyasındadır.
