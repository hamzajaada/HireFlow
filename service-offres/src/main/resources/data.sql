CREATE TABLE IF NOT EXISTS demo_chargee (id INT PRIMARY KEY);
INSERT INTO job_offer (intitule, departement, salaire_max, date_publication, statut, nombre_entretiens) SELECT * FROM (VALUES ('Developpeur Java Spring', 'IT', 18000, '2026-10-01', 'OUVERTE', 0)) WHERE NOT EXISTS (SELECT 1 FROM demo_chargee);
INSERT INTO job_offer (intitule, departement, salaire_max, date_publication, statut, nombre_entretiens) SELECT * FROM (VALUES ('Developpeur Angular', 'IT', 15000, '2026-10-05', 'OUVERTE', 0)) WHERE NOT EXISTS (SELECT 1 FROM demo_chargee);
INSERT INTO job_offer (intitule, departement, salaire_max, date_publication, statut, nombre_entretiens) SELECT * FROM (VALUES ('Comptable', 'Finance', 12000, '2026-09-15', 'POURVUE', 0)) WHERE NOT EXISTS (SELECT 1 FROM demo_chargee);
INSERT INTO required_skill (offer_id, nom, niveau_minimum) SELECT * FROM (VALUES (1, 'Java', 4)) WHERE NOT EXISTS (SELECT 1 FROM demo_chargee);
INSERT INTO required_skill (offer_id, nom, niveau_minimum) SELECT * FROM (VALUES (1, 'Spring Boot', 3)) WHERE NOT EXISTS (SELECT 1 FROM demo_chargee);
INSERT INTO required_skill (offer_id, nom, niveau_minimum) SELECT * FROM (VALUES (2, 'Angular', 3)) WHERE NOT EXISTS (SELECT 1 FROM demo_chargee);
INSERT INTO required_skill (offer_id, nom, niveau_minimum) SELECT * FROM (VALUES (2, 'TypeScript', 3)) WHERE NOT EXISTS (SELECT 1 FROM demo_chargee);
INSERT INTO required_skill (offer_id, nom, niveau_minimum) SELECT * FROM (VALUES (3, 'Comptabilite generale', 4)) WHERE NOT EXISTS (SELECT 1 FROM demo_chargee);
INSERT INTO job_offer (intitule,statut,places_disponibles) SELECT * FROM (VALUES ('Quota epuise','OUVERTE',0)) WHERE NOT EXISTS (SELECT 1 FROM demo_chargee);

MERGE INTO demo_chargee KEY(id) VALUES(1);
