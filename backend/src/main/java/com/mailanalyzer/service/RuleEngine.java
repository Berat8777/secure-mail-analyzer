package com.mailanalyzer.service;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Yapay zeka olmadan çalışan kural motoru. Her bulgunun bir ağırlığı vardır; toplam 2 ise
 * orta, 3 ve üstü ise yüksek risktir. Hiçbir bulgu olmaması içeriğin güvenli olduğunu
 * göstermez, yalnızca bu kuralların bir şey yakalamadığını gösterir.
 */
public class RuleEngine {

    private static final Locale TURKISH = Locale.of("tr", "TR");

    /** Şema yazılmadan da verilebilen adresler: www.ornek.com/giris */
    private static final Pattern URL = Pattern.compile("(?:https?://|www\\.)[^\\s<>\"']+", Pattern.CASE_INSENSITIVE);
    private static final Pattern IPV4 = Pattern.compile("\\d{1,3}(?:\\.\\d{1,3}){3}");

    /** Sık taklit edilen markalar ve gerçek alan adları. */
    private static final Map<String, Set<String>> BRANDS = Map.ofEntries(
            Map.entry("paypal", Set.of("paypal.com", "paypal.me")),
            Map.entry("google", Set.of("google.com", "google.com.tr", "googleapis.com")),
            Map.entry("microsoft", Set.of("microsoft.com", "microsoftonline.com")),
            Map.entry("apple", Set.of("apple.com")),
            Map.entry("icloud", Set.of("icloud.com")),
            Map.entry("amazon", Set.of("amazon.com", "amazon.com.tr", "amazonaws.com")),
            Map.entry("netflix", Set.of("netflix.com")),
            Map.entry("facebook", Set.of("facebook.com")),
            Map.entry("instagram", Set.of("instagram.com")),
            Map.entry("whatsapp", Set.of("whatsapp.com")),
            Map.entry("garanti", Set.of("garantibbva.com.tr", "garanti.com.tr")),
            Map.entry("akbank", Set.of("akbank.com", "akbank.com.tr")),
            Map.entry("yapikredi", Set.of("yapikredi.com.tr")),
            Map.entry("isbank", Set.of("isbank.com.tr")),
            Map.entry("ziraat", Set.of("ziraatbank.com.tr", "ziraatkatilim.com.tr")),
            Map.entry("turkiye", Set.of("turkiye.gov.tr")),
            Map.entry("edevlet", Set.of("turkiye.gov.tr")),
            Map.entry("ptt", Set.of("ptt.gov.tr", "pttavm.com")),
            Map.entry("trendyol", Set.of("trendyol.com")),
            Map.entry("hepsiburada", Set.of("hepsiburada.com")));

    private static final Set<String> SHORTENERS = Set.of("bit.ly", "tinyurl.com", "t.co", "goo.gl", "is.gd", "cutt.ly", "ow.ly");
    private static final Set<String> RISKY_TLDS = Set.of("top", "xyz", "zip", "mov", "click", "icu", "tk", "ml", "ga", "cf", "gq", "buzz");
    private static final Set<String> BAIT_WORDS = Set.of("login", "signin", "verify", "secure", "account", "update", "support",
            "giris", "dogrula", "dogrulama", "guvenlik", "hesap", "sifre", "onay");

    private static final Pattern CREDENTIALS = words("şifre", "parola", "kart bilgi", "kredi kart", "cvv", "tc kimlik", "t.c. kimlik",
            "kimlik numara", "password", "credit card", "card number", "confirm your card", "social security", "one-time code");
    private static final Pattern ACCOUNT_THREAT = words("askıya al", "bloke", "hesabınız kapat", "hesabınız kalıcı", "kısıtlan",
            "suspended", "account will be closed", "locked", "deactivated", "restricted");
    private static final Pattern URGENCY = words("acil", "hemen", "son uyarı", "saat içinde", "derhal", "urgent", "immediately",
            "within 24 hours", "final notice", "act now");

    public AnalysisResult analyze(String content, ContentType type) {
        Findings findings = new Findings();
        Matcher urls = URL.matcher(content);
        boolean hasLink = false;
        while (urls.find()) {
            hasLink = true;
            checkUrl(urls.group(), findings);
        }
        if (type == ContentType.URL) {
            if (!hasLink) {
                checkUrl(content.strip(), findings);
            }
        } else {
            checkText(content, hasLink, findings);
        }
        return findings.toResult();
    }

    private void checkText(String content, boolean hasLink, Findings findings) {
        // Türkçe yerel ayarı olmadan "ŞİFRE" küçültülünce "şifre" ile eşleşmez. İngilizce
        // "SUSPENDED" için de İngilizce kural gerekir (I harfi iki dilde farklı küçülür).
        String text = content.toLowerCase(TURKISH) + "\n" + content.toLowerCase(Locale.ROOT);
        boolean credentials = CREDENTIALS.matcher(text).find();
        boolean threat = ACCOUNT_THREAT.matcher(text).find();
        if (credentials) {
            findings.add(ThreatType.CREDENTIAL_REQUEST, 1, "Şifre, kimlik veya kart bilgisinden söz ediyor");
        }
        if (threat) {
            findings.add(ThreatType.ACCOUNT_THREAT, 1, "Hesabın kapatılacağı veya kısıtlanacağı söyleniyor");
        }
        if (URGENCY.matcher(text).find()) {
            findings.add(ThreatType.URGENCY, 1, "Acele ettirmeye çalışan bir dil kullanıyor");
        }
        if (hasLink && (credentials || threat)) {
            findings.add(ThreatType.SUSPICIOUS_LINK, 1, "Bu isteği bir bağlantıyla birlikte yapıyor");
        }
    }

    private void checkUrl(String raw, Findings findings) {
        String url = raw.replaceAll("[.,;:!?)\\]]+$", "");
        boolean http = url.regionMatches(true, 0, "http://", 0, 7);
        String withScheme = url.contains("://") ? url : "https://" + url;
        String host;
        boolean hidesHost;
        try {
            URI uri = new URI(withScheme.replace(" ", "%20"));
            host = uri.getHost();
            hidesHost = uri.getUserInfo() != null;
        } catch (URISyntaxException e) {
            host = null;
            hidesHost = false;
        }
        if (host == null) {
            findings.add(ThreatType.SUSPICIOUS_LINK, 2, "Bağlantının adresi okunamadı veya alışılmadık karakterler içeriyor");
            return;
        }
        host = host.toLowerCase(Locale.ROOT);

        if (hidesHost) {
            findings.add(ThreatType.SUSPICIOUS_LINK, 3, "Gerçek adresi '@' işaretiyle gizliyor: " + host);
        }
        if (IPV4.matcher(host).matches()) {
            findings.add(ThreatType.SUSPICIOUS_LINK, 2, "Alan adı yerine IP adresi kullanıyor: " + host);
            return;
        }
        if (http) {
            findings.add(ThreatType.INSECURE_LINK, 1, "Şifresiz HTTP bağlantısı kullanıyor");
        }
        if (host.contains("xn--")) {
            findings.add(ThreatType.BRAND_IMPERSONATION, 2, "Alan adında benzer görünen yabancı karakterler olabilir: " + host);
        }
        if (SHORTENERS.contains(host)) {
            findings.add(ThreatType.SUSPICIOUS_LINK, 2, "Kısaltılmış bağlantı, gerçek adres görünmüyor: " + host);
        }
        String tld = host.substring(host.lastIndexOf('.') + 1);
        if (RISKY_TLDS.contains(tld)) {
            findings.add(ThreatType.SUSPICIOUS_LINK, 1, "Oltalamada sık kullanılan bir alan adı uzantısı: ." + tld);
        }

        BrandMatch match = findBrand(host);
        boolean bait = List.of(host.split("[.-]")).stream().anyMatch(BAIT_WORDS::contains);
        if (match != null && (match.misspelled() || bait)) {
            findings.add(ThreatType.BRAND_IMPERSONATION, 3, "'" + match.brand() + "' markasını taklit eden bir adres: " + host);
        } else if (match != null) {
            findings.add(ThreatType.BRAND_IMPERSONATION, 2,
                    "'" + match.brand() + "' adı geçiyor ama markanın bilinen adreslerinden değil: " + host);
        } else if (bait && host.contains("-")) {
            findings.add(ThreatType.SUSPICIOUS_LINK, 2, "Alan adı giriş veya doğrulama sayfası izlenimi veriyor: " + host);
        }
    }

    private record BrandMatch(String brand, boolean misspelled) {
    }

    /** Adres bir markanın değilse, içinde geçen markayı ya da ona çok benzeyen bir yazımı bulur. */
    private static BrandMatch findBrand(String host) {
        for (Set<String> domains : BRANDS.values()) {
            if (domains.stream().anyMatch(domain -> host.equals(domain) || host.endsWith("." + domain))) {
                return null;
            }
        }
        String withoutTld = host.contains(".") ? host.substring(0, host.lastIndexOf('.')) : host;
        for (String word : withoutTld.split("[.-]")) {
            String normalized = undoLookalikes(word);
            for (String brand : BRANDS.keySet()) {
                // Kısa adlar ("ptt", "apple") başka kelimelerin içinde rastlantıyla geçebilir.
                boolean longEnough = brand.length() >= 6;
                if (normalized.equals(brand) || (longEnough && normalized.contains(brand))) {
                    return new BrandMatch(brand, !word.contains(brand));
                }
                if (longEnough && isOneTypoAway(normalized, brand)) {
                    return new BrandMatch(brand, true);
                }
            }
        }
        return null;
    }

    private static String undoLookalikes(String word) {
        return word.replace("rn", "m").replace("vv", "w")
                .replace('0', 'o').replace('1', 'l').replace('3', 'e').replace('4', 'a').replace('5', 's').replace('7', 't');
    }

    /** Bir harf değişmiş, eksilmiş, fazla ya da yanındakiyle yer değiştirmiş. */
    static boolean isOneTypoAway(String a, String b) {
        if (Math.abs(a.length() - b.length()) > 1 || a.equals(b)) {
            return false;
        }
        int i = 0;
        while (i < Math.min(a.length(), b.length()) && a.charAt(i) == b.charAt(i)) {
            i++;
        }
        if (a.length() == b.length()) {
            boolean swapped = i + 1 < a.length() && a.charAt(i) == b.charAt(i + 1) && a.charAt(i + 1) == b.charAt(i)
                    && a.substring(i + 2).equals(b.substring(i + 2));
            return swapped || a.substring(i + 1).equals(b.substring(i + 1));
        }
        return a.length() > b.length() ? a.substring(i + 1).equals(b.substring(i)) : a.substring(i).equals(b.substring(i + 1));
    }

    private static Pattern words(String... words) {
        List<String> quoted = new ArrayList<>();
        for (String word : words) {
            quoted.add(Pattern.quote(word));
        }
        // Yalnızca kelime başında eşleşir: "acil" kelimesi "acilen" içinde bulunur, "gacil" içinde bulunmaz.
        return Pattern.compile("(?<!\\p{L})(?:" + String.join("|", quoted) + ")", Pattern.UNICODE_CASE);
    }

    private static final class Findings {
        private final Map<ThreatType, Integer> weights = new EnumMap<>(ThreatType.class);
        private final List<String> reasons = new ArrayList<>();

        /** Aynı türden bulguların en ağırı sayılır; on tane HTTP bağlantısı on kat risk demek değildir. */
        void add(ThreatType type, int weight, String reason) {
            weights.merge(type, weight, Math::max);
            if (!reasons.contains(reason)) {
                reasons.add(reason);
            }
        }

        AnalysisResult toResult() {
            int score = weights.values().stream().mapToInt(Integer::intValue).sum();
            RiskLevel level = score >= 3 ? RiskLevel.HIGH : score == 2 ? RiskLevel.MEDIUM : RiskLevel.LOW;
            List<String> text = reasons.isEmpty()
                    ? List.of("Kurallar bir tehdit işareti bulamadı. Bu, içeriğin güvenli olduğu anlamına gelmez.")
                    : List.copyOf(reasons);
            return new AnalysisResult(level, text, List.copyOf(weights.keySet()), AnalysisResult.Source.RULES);
        }
    }
}
