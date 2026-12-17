-- Blizzard does not return ETag headers; revalidation uses Last-Modified only.
ALTER TABLE discovered_houses DROP COLUMN etag, DROP COLUMN commodity_etag;
