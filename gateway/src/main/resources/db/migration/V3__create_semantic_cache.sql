
CREATE TABLE semantic_cache_entries (
    id BIGINT NOT NULL AUTO_INCREMENT,
    virtual_key_id BIGINT NOT NULL,

    prompt_text TEXT NOT NULL,
    prompt_hash CHAR(64) NOT NULL,
    embedding_json JSON,

    response_text LONGTEXT NOT NULL,
    model VARCHAR(100) NOT NULL,

    hit_count BIGINT NOT NULL DEFAULT 0,

    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_accessed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_semantic_cache_entries PRIMARY KEY (id),

    CONSTRAINT fk_semantic_cache_virtual_key
        FOREIGN KEY (virtual_key_id)
        REFERENCES virtual_keys(id)
        ON DELETE CASCADE
);

CREATE INDEX idx_semantic_cache_key_expiry
    ON semantic_cache_entries (virtual_key_id, expires_at);
