-- Packungsgröße und Grundpreis (Preis je kg/l) für die Anzeige in den Angebotskarten
ALTER TABLE aldi  ADD COLUMN menge VARCHAR(255), ADD COLUMN grundpreis VARCHAR(255);
ALTER TABLE edeka ADD COLUMN menge VARCHAR(255), ADD COLUMN grundpreis VARCHAR(255);
ALTER TABLE netto ADD COLUMN menge VARCHAR(255), ADD COLUMN grundpreis VARCHAR(255);
ALTER TABLE penny ADD COLUMN menge VARCHAR(255), ADD COLUMN grundpreis VARCHAR(255);
ALTER TABLE offers ADD COLUMN menge VARCHAR(255), ADD COLUMN grundpreis VARCHAR(255);
