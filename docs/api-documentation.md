# API Dokümantasyonu (REST API)

Bu doküman, sistemin dış dünyaya açılan RESTful uç noktalarını (endpoints) listeler. CORS politikaları gereği tüm istekler `http://localhost:4200` adresine açıktır.

## Kimlik Doğrulama
Giriş ve kayıt dışındaki tüm uç noktalar oturum gerektirir. Oturum, girişte verilen `HttpOnly` çerezle taşınır; istekler `withCredentials` ile gönderilmelidir. Oturum yoksa `401`, yetki yetersizse `403` döner.

| Method | URL                   | Gövde                           | Açıklama                                    |
| :---   | :---                  | :---                            | :---                                        |
| `POST` | `/api/users/register` | `email`, `username`, `password` | Hesap oluşturur. Rol her zaman `USER` olur. |
| `POST` | `/api/auth/login`     | `email`, `password`             | Oturum açar, kullanıcı bilgisini döndürür.  |
| `GET`  | `/api/auth/me`        | -                               | Oturumdaki kullanıcıyı döndürür.            |
| `POST` | `/api/auth/logout`    | -                               | Oturumu kapatır (`204`).                    |

## 1. Yeni Analiz Oluşturma
Sisteme şüpheli bir e-posta veya link göndererek yapay zeka destekli analiz sonucunu döndürür.

* **URL:** `/api/analysis/save`
* **Method:** `POST`
* **Headers:** `Content-Type: application/json`

**İstek Gövdesi (Request Body):**
```json
{
  "content": "Lütfen hesabınızı doğrulamak için acilen buraya tıklayın!",
  "contentType": "EMAIL"
}
```

**Başarılı Yanıt (200 OK):**
```json
{
  "riskLevel": "HIGH",
  "explanation": "Bu mesaj aciliyet dili kullanmaktadır. 'Acilen buraya tıklayın' ifadesi oltalama (phishing) saldırılarında sıkça görülen bir sosyal mühendislik taktiğidir.",
  "timestamp": "2026-08-04T10:15:30Z"
}
```

## 2. Kullanıcı Geçmişini Getirme
Oturumdaki kullanıcının daha önce yaptığı analizleri getirir. Başka bir kullanıcının geçmişi istenemez.

* **URL:** `/api/analysis/history`
* **Method:** `GET`

**Başarılı Yanıt (200 OK):**
```json
[
  {
    "id": 1,
    "type": "LINK",
    "content": "[http://secure-login-update-account.com](http://secure-login-update-account.com)",
    "riskLevel": "HIGH",
    "created_at": "2026-08-03T14:20:00Z"
  }
]
```

## 3. Admin İstatistikleri
Admin dashboard üzerinde gösterilen toplam analiz sayısı ve risk dağılımlarını döndürür. Yalnızca `ADMIN` rolü erişebilir.

* **URL:** `/api/analysis/stats`
* **Method:** `GET`

**Başarılı Yanıt (200 OK):**
```json
{
  "totalAnalyses": 150,
  "highRiskCount": 45,
  "mediumRiskCount": 30,
  "lowRiskCount": 75,
  "mostCommonRiskType": "Phishing Link"
}
```