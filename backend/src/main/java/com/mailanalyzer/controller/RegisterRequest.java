package com.mailanalyzer.controller;

// Kayıtta istemciden kabul edilen alanlar. id ve role bilerek yok: bunları sunucu belirler.
public record RegisterRequest(String email, String username, String password) {
}
