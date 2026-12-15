package com.iyte_yazilim.proje_pazari.domain.enums;

public enum ConsentType {
    PRIVACY_NOTICE("Privacy notice (aydinlatma metni) read and accepted"),
    TERMS_OF_USE("Terms of use accepted");

    private final String description;

    ConsentType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return this.description;
    }
}
