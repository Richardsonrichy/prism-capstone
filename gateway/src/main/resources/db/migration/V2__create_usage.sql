
CREATE TABLE usage_records (
    id BIGINT NOT NULL AUTO_INCREMENT,
    virtual_key_id BIGINT NOT NULL,
    request_id VARCHAR(100) NOT NULL,
    model VARCHAR(100),
    input_tokens BIGINT NOT NULL DEFAULT 0,
    output_tokens BIGINT NOT NULL DEFAULT 0,
    cost_usd DECIMAL(12, 6) NOT NULL DEFAULT 0.000000,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_usage_records PRIMARY KEY (id),
    CONSTRAINT fk_usage_records_virtual_key
        FOREIGN KEY (virtual_key_id)
        REFERENCES virtual_keys(id),

    CONSTRAINT uk_usage_records_request_id UNIQUE (request_id)
);

CREATE INDEX idx_usage_records_key_created
    ON usage_records (virtual_key_id, created_at);
