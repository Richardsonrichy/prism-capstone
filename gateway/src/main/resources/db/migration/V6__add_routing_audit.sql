ALTER TABLE usage_records
    ADD COLUMN requested_model VARCHAR(100) NULL,
    ADD COLUMN routing_tier VARCHAR(30) NULL,
    ADD COLUMN routing_reason VARCHAR(500) NULL;
