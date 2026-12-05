-- Angebote von Kaufland
CREATE TABLE kaufland (
    id                    BIGINT       PRIMARY KEY,
    von_date              DATE,
    bis_date              DATE,
    kategorie             VARCHAR(255),
    produkt_name          VARCHAR(255),
    produkt_maker         VARCHAR(255),
    produkt_description   VARCHAR(255),
    produkt_prise         VARCHAR(255),
    produkt_regular_prise VARCHAR(255),
    menge                 VARCHAR(255),
    grundpreis            VARCHAR(255),
    image_link            VARCHAR(255),
    url                   VARCHAR(255)
);
CREATE SEQUENCE kaufland_seq START WITH 1 INCREMENT BY 50;
CREATE INDEX idx_kaufland_bis_date ON kaufland (bis_date);
