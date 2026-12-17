-- Row ids are allocated by Hibernate in blocks of 50 so inserts can be JDBC-batched.
ALTER SEQUENCE auction_rows_id_seq INCREMENT BY 50;
ALTER SEQUENCE commodity_rows_id_seq INCREMENT BY 50;
