CREATE TABLE IF NOT EXISTS demo_chargee (id INT PRIMARY KEY);
INSERT INTO candidate (nom, email, telephone, experience_annees, statut) SELECT * FROM (VALUES ('Amine Jamali', 'amine@email.com', '0600000001', 3, 'EN_PROCESSUS')) WHERE NOT EXISTS (SELECT 1 FROM demo_chargee);
INSERT INTO candidate (nom, email, telephone, experience_annees, statut) SELECT * FROM (VALUES ('Sara Bennani', 'sara@email.com', '0600000002', 5, 'EN_PROCESSUS')) WHERE NOT EXISTS (SELECT 1 FROM demo_chargee);
INSERT INTO candidate (nom, email, telephone, experience_annees, statut) SELECT * FROM (VALUES ('Youssef Alaoui', 'youssef@email.com', '0600000003', 1, 'EN_PROCESSUS')) WHERE NOT EXISTS (SELECT 1 FROM demo_chargee);

INSERT INTO screening_test (candidate_id, test, score, date) SELECT * FROM (VALUES (1, 'Java', 78, '2026-10-10')) WHERE NOT EXISTS (SELECT 1 FROM demo_chargee);
INSERT INTO screening_test (candidate_id, test, score, date) SELECT * FROM (VALUES (2, 'Angular', 85, '2026-10-12')) WHERE NOT EXISTS (SELECT 1 FROM demo_chargee);
INSERT INTO screening_test (candidate_id, test, score, date) SELECT * FROM (VALUES (3, 'Java', 55, '2026-10-14')) WHERE NOT EXISTS (SELECT 1 FROM demo_chargee);

INSERT INTO candidate (nom,email,statut) SELECT * FROM (VALUES ('Profil bloque','bloque@hireflow.local','BLOQUE')) WHERE NOT EXISTS (SELECT 1 FROM demo_chargee);

MERGE INTO demo_chargee KEY(id) VALUES(1);
