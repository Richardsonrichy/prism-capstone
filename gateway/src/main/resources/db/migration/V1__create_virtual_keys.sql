CREATE TABLE virtual_keys (
    id BIGINT NOT NULL AUTO_INCREMENT,
    key_hash VARCHAR(255) NOT NULL,
    name VARCHAR(100) NOT NULL,
    monthly_budget_usd DECIMAL(12,6) NOT NULL,
    rpm_limit INT NOT NULL,
    tpm_limit BIGINT NOT NULL,
    cache_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    cache_threshold DECIMAL(4,3),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_virtual_keys PRIMARY KEY (id),
    CONSTRAINT uk_virtual_keys_key_hash UNIQUE (key_hash)
);