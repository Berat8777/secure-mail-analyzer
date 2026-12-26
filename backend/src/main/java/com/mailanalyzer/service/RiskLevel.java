package com.mailanalyzer.service;

public enum RiskLevel {
    LOW, MEDIUM, HIGH;

    public static RiskLevel max(RiskLevel a, RiskLevel b) {
        return a.compareTo(b) >= 0 ? a : b;
    }
}
