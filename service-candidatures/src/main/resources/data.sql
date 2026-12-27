CREATE TABLE IF NOT EXISTS demo_chargee (id INT PRIMARY KEY);
-- offer_id et candidat_email renvoient aux donnees de service-offres et service-talents.
INSERT INTO application (offer_id, candidat_email, cv_url, lettre_motivation, date, statut) SELECT * FROM (VALUES (1, 'amine@email.com', 'https://cv.example.com/amine.pdf', 'Motive par le poste Java.', '2026-10-20', 'EN_ENTRETIEN')) WHERE NOT EXISTS (SELECT 1 FROM demo_chargee);
INSERT INTO application (offer_id, candidat_email, cv_url, lettre_motivation, date, statut) SELECT * FROM (VALUES (2, 'sara@email.com', 'https://cv.example.com/sara.pdf', 'Experience Angular de 5 ans.', '2026-10-22', 'DEPOSEE')) WHERE NOT EXISTS (SELECT 1 FROM demo_chargee);
INSERT INTO application (offer_id, candidat_email, cv_url, lettre_motivation, date, statut) SELECT * FROM (VALUES (1, 'youssef@email.com', 'https://cv.example.com/youssef.pdf', 'Jeune diplome.', '2026-10-23', 'DEPOSEE')) WHERE NOT EXISTS (SELECT 1 FROM demo_chargee);

INSERT INTO interview (application_id, date, evaluateur, note, avis) SELECT * FROM (VALUES (1, '2026-10-28', 'RH - Mme Idrissi', NULL, NULL)) WHERE NOT EXISTS (SELECT 1 FROM demo_chargee);

MERGE INTO demo_chargee KEY(id) VALUES(1);
