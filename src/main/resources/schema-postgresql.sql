-- Plain SQL string quoting keeps the procedural block intact in Spring's SQL script parser.
DO '
BEGIN
    LOCK TABLE items IN SHARE ROW EXCLUSIVE MODE;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conrelid = ''items''::regclass
          AND confrelid = ''requests''::regclass
          AND contype = ''f''
          AND confdeltype = ''n''
          AND convalidated
          AND conkey = ARRAY[(SELECT attnum FROM pg_attribute
                              WHERE attrelid = ''items''::regclass AND attname = ''request_id'')]
          AND confkey = ARRAY[(SELECT attnum FROM pg_attribute
                               WHERE attrelid = ''requests''::regclass AND attname = ''id'')]
    ) THEN
        ALTER TABLE items ADD CONSTRAINT fk_items_request
            FOREIGN KEY (request_id) REFERENCES requests(id) ON DELETE SET NULL;
    END IF;
END;
';
