# 🛡️ Secure Mail & URL Analyzer

🇬🇧 [Read in English](README.md)

[![CI](https://github.com/Berat8777/secure-mail-analyzer/actions/workflows/ci.yml/badge.svg)](https://github.com/Berat8777/secure-mail-analyzer/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4-6DB33F?logo=springboot)
![Angular](https://img.shields.io/badge/Angular-22-DD0031?logo=angular)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-15-336791?logo=postgresql)

E-postaları ve bağlantıları oltalama (phishing) belirtilerine karşı inceleyen bir web uygulaması. Metin Google Gemini'ye gönderilir, aynı anda küçük bir kural motoru da metni inceler. Gemini'ye ulaşılamazsa sonuç yalnızca kurallardan gelir ve ekranda bu belirtilir.

Bu bir öğrenme projesidir. "LOW" sonucu içeriğin güvenli olduğunu değil, şüpheli bir şey bulunamadığını gösterir.

## Ekranlar

### Giriş
<img width="700" alt="Giriş ekranı" src="docs/images/login.png" />

Kullanıcılar e-posta adresi ve şifreyle giriş yapar veya aynı ekrandan hesap oluşturur. Herkes yalnızca kendi analizlerini görür.

### E-posta analizi
<img width="700" alt="E-posta analizi ekranı" src="docs/images/email-analysis.png" />

### URL analizi
<img width="700" alt="URL analizi ekranı" src="docs/images/url-analysis.png" />

### Geçmiş
<img width="700" alt="Geçmiş analizler ekranı" src="docs/images/history.png" />

### Yönetici paneli
<img width="700" alt="Yönetici paneli" src="docs/images/admin-dashboard.png" />

Toplam analiz sayısını, yüksek, orta ve düşük riskli analizlerin sayısını ve en sık görülen tehdit tiplerini gösterir.

## Bir analiz nasıl yapılır

```mermaid
flowchart LR
  B[Tarayıcı] --> N[nginx + Angular]
  N -->|"/api"| S[Spring Boot]
  S --> R[Kural motoru]
  S --> G[Google Gemini]
  S --> P[(PostgreSQL)]
```

1. **Kurallar** şunları arar:
   * markaya ait olmayan adreslerde geçen marka adları, `g00gle.com` gibi benzer yazımlar dahil
   * şifresiz HTTP bağlantıları, IP adresleri, kısaltılmış bağlantılar, gizlenmiş adresler (`user@host`) ve oltalamada sık kullanılan alan adı uzantıları
   * şifre, kimlik veya kart bilgisi istekleri, hesap kapatma tehditleri ve acele ettiren ifadeler (Türkçe ve İngilizce)
2. **Gemini** aynı metni okur; risk seviyesini, nedenleri ve tehdit tiplerini sabit bir JSON biçiminde döndürür. İncelenen metin, talimatlardan ayrı olarak veri diye gönderilir. Biçime uymayan yanıt kabul edilmez.
3. Kurallar HIGH, Gemini LOW derse sonuç MEDIUM olur. Böylece modeli "güvenli" demeye ikna eden bir mesaj yine de uyarı verir.
4. Gemini yanıt vermezse kuralların sonucu kullanılır ve bu belirtilir.

## Docker ile çalıştırma

```bash
git clone https://github.com/Berat8777/secure-mail-analyzer.git
cd secure-mail-analyzer
cp .env.example .env   # DB_PASSWORD değerini, varsa GEMINI_API_KEY değerini yazın
docker compose up --build -d
```

http://localhost:4200 adresini açıp hesap oluşturun. API http://localhost:8080 adresinde, veritabanı 5432 portundadır; ikisine de yalnızca kendi bilgisayarınızdan erişilir.

| Değişken | Ne işe yarar |
|---|---|
| `DB_PASSWORD` | Veritabanı şifresi, zorunlu |
| `GEMINI_API_KEY` | Gemini anahtarı. Yoksa yalnızca kurallar kullanılır |
| `GEMINI_MODEL` | Gemini modeli, isteğe bağlı |
| `DEMO_USERS_ENABLED`, `DEMO_USER_PASSWORD` | Seçtiğiniz şifreyle `test@analyzer.example` ve `admin@analyzer.example` hesaplarını oluşturur. Varsayılan olarak kapalıdır, yalnızca yerel deneme içindir |

Kendi hesabınızı yönetici yapmak için:

```bash
docker compose exec postgres psql -U postgres -d mail_analyzer \
  -c "UPDATE users SET role = 'ADMIN' WHERE email = 'siz@example.com';"
```

> **Eski bir kurulumu güncelliyorsanız:** önceki sürümler, biri yönetici olmak üzere, şifresi `123456` olan hesaplar oluşturuyordu. Siz silene veya şifrelerini değiştirene kadar veritabanınızda kalırlar. `SELECT id, email, role FROM users;` ile kontrol edin.

## Geliştirme

Java 21, Maven, Node.js 22 ve PostgreSQL gerekir (`docker compose up -d postgres`).

```bash
# API: http://localhost:8080
cd backend
SPRING_DATASOURCE_PASSWORD=... GEMINI_API_KEY=... mvn spring-boot:run

# Arayüz: http://localhost:4200, /api istekleri 8080 portuna yönlendirilir
cd frontend
npm ci
npm start
```

Testler: `backend` içinde `mvn verify` (PostgreSQL gerekir), `frontend` içinde `npx ng test --watch=false`. İkisi de her push'ta çalışır.

## Kubernetes

`k8s/` içindeki dosyalar Minikube veya Docker Desktop içindir ve bilgisayarınızda derlenen imajları kullanır:

```bash
# Yalnızca Minikube: imajları onun Docker'ında derleyin
eval $(minikube docker-env)

docker build -t secure-mail-analyzer-backend:latest backend
docker build -t secure-mail-analyzer-frontend:latest frontend

cp k8s/secret.yaml.example k8s/secret.yaml   # kendi değerlerinizi yazın, git bu dosyayı yok sayar
kubectl apply -f k8s/
```

Arayüz, düğümün 30080 portundadır.

## İnternete açmadan önce

* HTTPS üzerinden yayınlayın ve backend'de `SESSION_COOKIE_SECURE=true` yapın.
* nginx'in önünde başka bir proxy varsa giriş ve kayıt sınırlarında bütün ziyaretçiler o proxy'nin adresini paylaşır. Bunun için nginx'in `real_ip` ayarlarını yapın.
* İncelenen metin veritabanında olduğu gibi saklanır ve Google'a gönderilir. Kullanıcılarınıza bunu söyleyin.
* Oturumlar ve istek sınırları bellekte tutulur; yeniden başlatınca sıfırlanır ve yalnızca tek backend ile çalışır.

## Belgeler

* [API](docs/api-documentation.md)
* [Veritabanı şeması](docs/database-schema.md)

## Sonraki fikirler

* E-posta eklerinin incelenmesi
* VirusTotal, WHOIS ve DNS sorguları
* PDF raporu
* Başka dil modelleri için destek

---

**Ali Berat Algün**
