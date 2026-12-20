ALTER TABLE virtual_keys
    ADD COLUMN allowed_models JSON NULL;

UPDATE virtual_keys
SET allowed_models = JSON_ARRAY('fast', 'smart', 'auto')
WHERE allowed_models IS NULL;

ALTER TABLE virtual_keys
    MODIFY COLUMN allowed_models JSON NOT NULL;