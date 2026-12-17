CREATE TABLE a02_note (
    id          BIGINT PRIMARY KEY,
    title       VARCHAR(100) NOT NULL,
    create_by   VARCHAR(64) NOT NULL,
    create_time DATETIME(6) NOT NULL,
    update_by   VARCHAR(64) NOT NULL,
    update_time DATETIME(6) NOT NULL,
    is_deleted  INT NOT NULL DEFAULT 0,
    version     INT NOT NULL DEFAULT 0
);
