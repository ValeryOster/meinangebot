-- Zeitpunkt, zu dem ein Angebot gespeichert wurde (für "letzten Sammel-Lauf löschen").
-- Bereits vorhandene Zeilen bleiben NULL und werden von dieser Funktion nicht erfasst.
ALTER TABLE penny    ADD COLUMN created_at TIMESTAMP;
ALTER TABLE aldi     ADD COLUMN created_at TIMESTAMP;
ALTER TABLE netto    ADD COLUMN created_at TIMESTAMP;
ALTER TABLE edeka    ADD COLUMN created_at TIMESTAMP;
ALTER TABLE kaufland ADD COLUMN created_at TIMESTAMP;
ALTER TABLE offers   ADD COLUMN created_at TIMESTAMP;

CREATE INDEX idx_penny_created_at    ON penny (created_at);
CREATE INDEX idx_aldi_created_at     ON aldi (created_at);
CREATE INDEX idx_netto_created_at    ON netto (created_at);
CREATE INDEX idx_edeka_created_at    ON edeka (created_at);
CREATE INDEX idx_kaufland_created_at ON kaufland (created_at);
CREATE INDEX idx_offers_created_at   ON offers (created_at);

-- Ein Eintrag pro Discounter und Sammel-Lauf
CREATE TABLE gather_run (
    id          BIGINT       PRIMARY KEY,
    discounter  VARCHAR(50)  NOT NULL,
    started_at  TIMESTAMP    NOT NULL,
    finished_at TIMESTAMP    NOT NULL,
    saved       INTEGER      NOT NULL DEFAULT 0,
    result      VARCHAR(255),
    deleted_at  TIMESTAMP,
    deleted     INTEGER
);
CREATE INDEX idx_gather_run_discounter ON gather_run (discounter, started_at);
CREATE SEQUENCE gather_run_seq START WITH 1 INCREMENT BY 50;
