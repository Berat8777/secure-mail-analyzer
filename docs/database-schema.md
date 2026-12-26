# Veritabanı Şeması

PostgreSQL. Tablolar, uygulama açılırken `backend/src/main/java/com/mailanalyzer/entity` altındaki sınıflardan oluşturulur (`ddl-auto=update`).

## `users`

| Sütun | Tip | Özellikler | Açıklama |
| :--- | :--- | :--- | :--- |
| `id` | INTEGER | Birincil anahtar, otomatik artar | |
| `email` | VARCHAR(100) | Benzersiz, boş olamaz | Girişte kullanılan adres |
| `username` | VARCHAR(50) | Boş olamaz | Görünen ad |
| `password` | VARCHAR(100) | Boş olamaz | BCrypt ile hashlenmiş şifre |
| `role` | VARCHAR(20) | | `USER` veya `ADMIN` |
| `created_at` | TIMESTAMP | | Kayıt zamanı |

## `analyses`

| Sütun | Tip | Özellikler | Açıklama |
| :--- | :--- | :--- | :--- |
| `id` | INTEGER | Birincil anahtar, otomatik artar | |
| `user_id` | INTEGER | `users.id`, boş olamaz | Analizi yapan kullanıcı |
| `content_type` | VARCHAR(20) | Boş olamaz | `EMAIL` veya `URL` |
| `content` | TEXT | Boş olamaz | İncelenen metin |
| `risk_level` | VARCHAR(20) | Boş olamaz | `LOW`, `MEDIUM` veya `HIGH` |
| `risk_reasons` | JSONB | | Kullanıcıya gösterilen nedenler (metin listesi) |
| `threat_types` | JSONB | | Bulunan tehdit tipleri (`ThreatType` adları). Eski kayıtlarda boştur |
| `source` | VARCHAR(10) | | `AI` veya `RULES`. Eski kayıtlarda boştur |
| `created_at` | TIMESTAMP | | Analiz zamanı |
