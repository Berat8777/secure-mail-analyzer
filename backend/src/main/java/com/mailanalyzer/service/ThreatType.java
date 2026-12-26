package com.mailanalyzer.service;

/** Tehditlerin sabit listesi. İstatistikler serbest metni değil bunları sayar. */
public enum ThreatType {
    BRAND_IMPERSONATION("Marka taklidi"),
    SUSPICIOUS_LINK("Şüpheli bağlantı"),
    INSECURE_LINK("Şifresiz (HTTP) bağlantı"),
    CREDENTIAL_REQUEST("Şifre, kimlik veya kart bilgisi isteme"),
    ACCOUNT_THREAT("Hesap kapatma tehdidi"),
    URGENCY("Aciliyet baskısı");

    private final String label;

    ThreatType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
