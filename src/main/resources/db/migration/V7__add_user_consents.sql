CREATE TABLE user_consents (
    id VARCHAR(26) PRIMARY KEY,
    user_id VARCHAR(26) NOT NULL,
    consent_type VARCHAR(255) NOT NULL,
    document_version VARCHAR(255) NOT NULL,
    accepted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ip_address VARCHAR(255),
    CONSTRAINT fk_user_consents_user
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_user_consents_type
        CHECK (consent_type IN ('PRIVACY_NOTICE', 'TERMS_OF_USE'))
);

CREATE INDEX idx_user_consents_user_id ON user_consents (user_id);
