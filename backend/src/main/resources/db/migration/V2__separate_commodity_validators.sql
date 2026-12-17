ALTER TABLE discovered_houses
    ADD COLUMN commodity_etag VARCHAR(512),
    ADD COLUMN commodity_last_modified_header VARCHAR(255);
