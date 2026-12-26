# API Dokümantasyonu

Arayüz ve API aynı adresten sunulur: `/api` ile başlayan istekleri nginx backend'e yönlendirir.

Giriş ve kayıt dışındaki tüm uç noktalar oturum gerektirir. Oturum, girişte verilen `HttpOnly` ve `SameSite=Strict` çerezle taşınır.

| Durum | Anlamı |
| :--- | :--- |
| `400` | Eksik veya geçersiz bilgi |
| `401` | Oturum yok ya da giriş bilgileri hatalı |
| `403` | Yetki yetersiz |
| `429` | İstek sınırı aşıldı |

## Kimlik doğrulama

| Method | URL | Gövde | Açıklama |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/users/register` | `email`, `username`, `password` | Hesap oluşturur. Rol her zaman `USER` olur. Aynı adresten saatte 20 kayıt. |
| `POST` | `/api/auth/login` | `email`, `password` | Oturum açar, kullanıcı bilgisini döndürür. 10 dakikada hesap başına 10, adres başına 100 deneme. |
| `GET` | `/api/auth/me` | - | Oturumdaki kullanıcıyı döndürür. |
| `POST` | `/api/auth/logout` | - | Oturumu kapatır (`204`). |

Şifre en az 8, en fazla 72 karakter olmalıdır.

## Analiz yapma

`POST /api/analysis/save`

```json
{
  "content": "https://g00gle.com",
  "contentType": "URL"
}
```

* `contentType`: `EMAIL` veya `URL`. Yazılmazsa `EMAIL`.
* `content`: en fazla 20.000 karakter.
* Kullanıcı başına dakikada 10, günde 100 analiz.

```json
{
  "riskLevel": "HIGH",
  "riskReasons": ["'google' markasını taklit eden bir adres: g00gle.com"],
  "source": "RULES"
}
```

* `riskLevel`: `LOW`, `MEDIUM` veya `HIGH`.
* `source`: `AI` ise sonuç Gemini'den gelmiştir. `RULES` ise Gemini yanıt vermemiş, sonuç yalnızca kurallardan gelmiştir.

## Geçmiş

`GET /api/analysis/history`, oturumdaki kullanıcının analizlerini yeniden eskiye döndürür. Başka bir kullanıcının geçmişi istenemez.

```json
[
  {
    "id": 1,
    "contentType": "URL",
    "content": "https://g00gle.com",
    "riskLevel": "HIGH",
    "source": "RULES",
    "createdAt": "2026-08-03T14:20:00"
  }
]
```

Eski kayıtlarda `source` `null` olabilir.

## İstatistikler

`GET /api/analysis/stats`, yalnızca `ADMIN` rolü.

```json
{
  "totalAnalyses": 150,
  "highRisk": 45,
  "mediumRisk": 30,
  "lowRisk": 75,
  "commonThreats": [
    { "threat": "Marka taklidi", "count": 28 }
  ]
}
```
