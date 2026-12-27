# Hire-Flow

Application de suivi du recrutement d'une PME, en microservices Spring Boot.
Un candidat dépose une candidature sur une offre, elle passe en entretien, puis elle est retenue ou refusée.
Une candidature retenue clôture l'offre, déclenche l'onboarding du candidat et lui envoie un email.

Les services communiquent en **synchrone** avec **OpenFeign** (+ Resilience4j) quand ils ont besoin d'une réponse immédiate, et en **asynchrone** avec **Kafka** pour prévenir les autres services qu'un événement a eu lieu (sans attendre de réponse).

L'organisation du dépôt reprend celle du projet de référence du cours, [tp-ms-ecom](https://github.com/salimk/tp-ms-ecom) (M. KHALIL Salim).

## Équipe

| Membre | Service métier | Infrastructure | Communication |
|---|---|---|---|
| Hamza | `service-offres` (offres, compétences, éligibilité, avancement) | Config Server | expose Feign ①, consomme `interview.completed` et `application.accepted` |
| Douae | `service-talents` (candidats, tests, onboarding) | Eureka | expose Feign ②, consomme les 3 événements |
| Yasmine | `service-candidatures` · Application (dépôt, décision, pipeline) + `service-notification` | Gateway | client Feign ① + fallback, publie `candidature.confirmee` et `application.accepted` |
| Abderahman | `service-candidatures` · Interview (entretiens, notation, temps réel SSE) | Docker (compose + Dockerfile) | client Feign ② + fallback, publie `interview.completed` |

## Exigences du module

| Version | Exigence | Où dans le projet |
|---|---|---|
| V0 | Conception (diagramme de classes) | `docs/` |
| V1 | Microservices + CRUD | `service-offres`, `service-talents`, `service-candidatures`, `service-notification` (H2 + JPA) |
| V2 | Eureka + Gateway | `service-registry` (8761), `gateway` (8080, routes `lb://`) |
| V3 | Config Server | `config-server` (8888) qui sert `config-repo/` |
| V4 | OpenFeign | `service-candidatures` → `service-offres` (éligibilité) et → `service-talents` (profil) |
| V5 | Service de notification découplé + Kafka | `service-notification` : écoute les 3 événements et envoie les emails via **Mailpit** |
| V6 | Résilience | Resilience4j sur les 2 clients Feign : retry, circuit breaker, fallback (`config-repo/service-candidatures.properties`) |
| V7 | Migration RabbitMQ vers Kafka | KRaft, Kafka UI, publication après commit et groupes de consommateurs |

## Stack

- Java 17, Maven (wrapper fourni : `./mvnw`)
- Spring Boot 3.5, Spring Cloud 2025.0 (Config Server, Eureka, Gateway, OpenFeign, Resilience4j)
- Spring Data JPA + **H2 sur disque** (une base par service, données de démo dans `data.sql`)
- **Kafka** (Spring Kafka) pour les événements
- **Spring Mail + Mailpit** pour les emails (SMTP de test, aucun email ne part vraiment sur Internet)
- Lombok, springdoc-openapi (Swagger)
- Docker Compose : l'infrastructure (Kafka, Mailpit) et, en option, les 7 applications

## Structure du dépôt

```
Hire-Flow/
├── pom.xml                  POM agrégateur (chaque module est un projet Spring Boot autonome)
├── config-repo/             Configuration de chaque service, servie par le Config Server
├── config-server/           Spring Cloud Config Server            port 8888
├── service-registry/        Annuaire Eureka                       port 8761
├── gateway/                 API Gateway                           port 8080
├── service-offres/          JobOffer, RequiredSkill               port 8081
├── service-candidatures/    Application, Interview (+ SSE)        port 8082
├── service-talents/         Candidate, ScreeningTest              port 8083
├── service-notification/    Notification (emails via Mailpit)     port 8084
├── postman/                 Collection Postman de toute l'équipe
├── Dockerfile               Une image pour toutes les applications (argument MODULE)
└── docker-compose.yml       Kafka + Mailpit (+ les 7 applications avec --profile apps)
```

Détail du service talents : [service-talents/README.md](service-talents/README.md).

Chaque service n'a dans `src/main/resources/application.properties` que son nom et l'adresse du Config Server ; tout le reste (port, H2, Kafka, Eureka, Resilience4j, routes, SMTP) est dans `config-repo/`.

## Les endpoints (tous via la Gateway, http://localhost:8080)

| Service | Endpoints |
|---|---|
| offres | `GET/POST /offers`, `GET/PUT/DELETE /offers/{id}`, `POST /offers/{id}/skills`, `DELETE /offers/{id}/skills/{skillId}`, `POST /offers/{id}/eligibility`, `GET /offers/{id}/progress` |
| talents | `GET/POST /candidates`, `GET/PUT/DELETE /candidates/{id}`, `GET /candidates/by-email/{email}`, `GET /candidates/by-email/{email}/profile`, `GET/POST /candidates/{id}/tests` |
| candidatures · Application | `GET/POST /applications`, `GET /applications/{id}`, `PATCH /applications/{id}/status`, `GET /applications/pipeline?offerId=`, `GET /applications/stream` (SSE) |
| candidatures · Interview | `GET/POST /applications/{id}/interviews`, `GET/DELETE /interviews/{id}`, `PUT /interviews/{id}/evaluation` |
| notification | `GET /notifications?destinataire=`, `POST /notifications/email` |

Une candidature n'a ni `PUT` ni `DELETE` : c'est un choix métier. Une candidature déposée ne se modifie pas et ne s'efface pas, elle **change de statut** (EN_ATTENTE_CANDIDAT puis EN_ATTENTE_PLACE, ensuite ANNULEE ou DEPOSEE → EN_ENTRETIEN → RETENUE ou REFUSEE) et garde ainsi l'historique du recrutement.

Swagger de chaque service : `http://localhost:<port>/swagger-ui.html`.

## OpenFeign (synchrone) et Kafka (asynchrone)

- **OpenFeign** : consultation du profil avant entretien. Le depot utilise Kafka depuis le TP8.0.
- **Kafka est asynchrone** : `service-candidatures` publie un événement et continue sans attendre ; les services intéressés le traitent quand ils le reçoivent. L'événement n'est publié **qu'après le commit** de la transaction, pour ne jamais annoncer une candidature qui n'existe pas en base.

Les entretiens et les embauches utilisent hireflow.events. Les sept topics du depot sont decrits au TP8.0.

```
                                   ┌─> service-offres  (service-offres)
candidatures ──> hireflow.events ──┼─> service-talents (service-talents)
                                   └─> notification    (service-notification) ──SMTP──> Mailpit
```

## Contrats partagés (à ne pas changer sans prévenir l'équipe)

| Type | Nom | Émetteur → consommateur | Contenu |
|------|-----|-------------------------|---------|
| REST | `POST /offers/{id}/eligibility` | Offres | Verification manuelle des competences |
| Feign ② | `GET /candidates/by-email/{email}/profile` | candidatures → talents | experienceAnnees, statut, dernier score |
| Kafka | `candidature.confirmee` | candidatures → talents, notification | applicationId, offerId, candidatEmail, cvUrl, date |
| Kafka | `interview.completed` | candidatures → offres, talents, notification | applicationId, offerId, candidatEmail, note, avis |
| Kafka | `application.accepted` | candidatures → offres, talents, notification | applicationId, offerId, candidatEmail, date |

Emails envoyés par `service-notification` :

| Événement | Email |
|---|---|
| `candidature.confirmee` | accusé de réception au candidat + alerte aux RH (`rh@hireflow.local`) |
| `interview.completed` | note et avis de l'entretien aux RH |
| `application.accepted` | félicitations au candidat |

Si Mailpit est arrêté, le message est retenté 3 fois, puis abandonné sans bloquer les autres services.

## Démarrer en local (depuis l'IDE)

1. Lancer l'infrastructure :
   ```bash
   docker compose up -d
   ```
   Kafka sur `localhost:9092` (Kafka UI http://localhost:8090) et Mailpit (boîte mail http://localhost:8025).
2. Compiler et tester tout le projet depuis la racine :
   ```bash
   ./mvnw clean install
   ```
3. Lancer les applications **dans cet ordre** : `config-server`, `service-registry`, `gateway`, puis `service-offres`, `service-talents`, `service-candidatures`, `service-notification`.
   Le Config Server lit le dossier `config-repo/` sur le disque (mode `native`) : après une modification, redémarrer le service concerné.
4. Vérifier dans Eureka (http://localhost:8761) que les 5 services sont enregistrés, puis passer par la Gateway : http://localhost:8080/offers.

Pour développer `service-candidatures` sans les autres services : profil `fake` (réponses Feign lues dans `src/main/resources/fake/`).

## Démarrer tout avec Docker (démo)

```bash
./mvnw clean package -DskipTests
docker compose --profile apps up -d --build
```

Les 7 applications, Kafka et Mailpit démarrent dans des conteneurs. Compter 2 à 3 minutes avant que tout soit enregistré dans Eureka. Pour tout arrêter :

```bash
docker compose --profile apps down
```

## Tests

- Tests unitaires et de contrôleur dans chaque service : `./mvnw clean install`.
- Tests de bout en bout : importer `postman/HireFlow.postman_collection.json` dans Postman et lancer **Run collection** (les dossiers s'exécutent dans l'ordre), ou en ligne de commande :
  ```bash
  npx newman run postman/HireFlow.postman_collection.json
  ```
  Le dossier 5 rejoue le scénario complet (offre → candidature → entretien → embauche) et le dossier 6 vérifie les notifications et les emails reçus par Mailpit.

## Workflow Git

La branche `main` contient toujours un projet qui compile et démarre. **Personne ne pousse directement sur `main`.**

1. `git switch jalon/tp7-to-end`.
2. Créer une branche par fonctionnalité : `git checkout -b feature/<périmètre>-<sujet>`.
3. Committer avec des messages clairs, puis `git push -u origin feature/...`.
4. Ouvrir une **pull request vers `jalon/tp7-to-end`**, remplir le modèle de PR, et demander la relecture d'**un autre membre**.
5. Avant la fusion : `./mvnw clean verify` passe et la branche est à jour avec `jalon/tp7-to-end`.
6. Conserver une branche par TP et repartir du jalon valide.

Yasmine et Abderahman travaillent dans le même module `service-candidatures` : chacun reste dans son package (`application` ou `interview`).

Pour ce jalon, creer chaque branche de TP depuis `jalon/tp7-to-end` et y fusionner les cinq commits valides.

## TP8.0 - Saga du dépôt de candidature

Depuis la racine, compiler avec `./mvnw clean package` puis lancer
`docker compose --profile apps up -d --build`. Attendre le démarrage des services dans
[Eureka](http://localhost:8761). Depuis l'IDE, lancer `docker compose up -d` et conserver
l'ordre de démarrage ci-dessus. Les données H2 persistent dans les volumes db-*.
Une table demo_chargee initialise chaque jeu de données une seule fois.

### Demonstration par la Gateway

Utiliser la collection Postman ou cet exemple Git Bash avec une offre neuve ou l'offre 1.

```bash
curl -i http://localhost:8080/applications -H 'Content-Type: application/json' -H 'idempotencyKey: tp8-depot-01' -d '{"offerId":1,"candidatEmail":"saga8@example.org","competences":[{"nom":"Java","niveau":5},{"nom":"Spring Boot","niveau":4}]}'
```

Le POST renvoie 202 et Location. Consulter `GET /applications/{id}` jusqu'a DEPOSEE ou
ANNULEE (champ motif). Deux dépôts identiques avec la même clé renvoient le même id.
Une autre demande avec cette clé ou un doublon offre/email renvoie 409.
Le pipeline affiche EN_ATTENTE_CANDIDAT puis EN_ATTENTE_PLACE. Seule une candidature
DEPOSEE peut commencer les entretiens. La decision RH REFUSEE est distincte de l'annulation.
Une offre accepte un quota entier positif ou nul au POST, par defaut 3.
Vérifier placesDisponibles via GET /offers/{id}.

### Suivre les messages

Dans [Kafka UI](http://localhost:8090), clé = applicationId. Le module contrat-event porte
eventId, eventVersion (1), occurredAt (UTC), correlationId (idempotencyKey),
causationId (eventId parent, null au depart) et payload. Chaque service ne modifie que sa base.

| Topic | Producteur | Effet |
|---|---|---|
| candidature.creee | Candidatures | Talents cherche ou cree le profil |
| candidature.candidat.valide | Talents | Candidatures attend la place, Offres controle les compétences et le quota |
| candidature.candidat.refuse | Talents | Candidatures annule |
| candidature.place.reservee | Offres | Candidatures confirme même si le resultat arrive avant la validation |
| candidature.place.refusee | Offres | Candidatures annule avec motif |
| candidature.confirmee | Candidatures | Talents avance et Notification envoie les deux mails de dépôt |
| candidature.annulee | Candidatures | Offres restitue une place acquise une seule fois, Candidatures ne republie rien |

Les entretiens et embauches restent sur hireflow.events. La clé preserve l'ordre dans
une partition d'un topic. Les groupes de consommateurs reprennent leurs offsets au redemarrage.
Apres trois essais espaces de 1 s, consulter les logs ERROR avec topic, partition, offset et eventId.

### Validation et compensation

- Nominal : vérifier DEPOSEE, une place de moins, deux messages dans [Mailpit](http://localhost:8025).
- Changer de clé et d'adresse à chaque essai. Offre 4 sans quota, offre 3 fermée ou offre 1 sans compétences donnent ANNULEE.
  Avec bloque@hireflow.local, vérifier PROFIL_BLOQUE et aucun evenement place pour cette candidature.
- T1 : redemarrer service-offres, recopier dans Kafka UI la clé et le JSON de candidature.candidat.valide
  sur le même topic. Le compteur et la réservation restent identiques.
- Test 4 : copier candidature.confirmee et publier sur candidature.annulee avec la même clé,
  un nouvel eventId UUID, causationId egal a l'ancien eventId, occurredAt UTC actualise,
  payload.statut ANNULEE et motif RETRAIT. Rejouer ce JSON : une seule restitution.
- Pour tester la concurrence, créer une offre avec quota 1 et déposer simultanement deux
  dossiers valides distincts. Une seule place est acquise.
- T3 : `docker compose --profile apps stop service-notification`, déposer, vérifier DEPOSEE,
  puis `docker compose --profile apps start service-notification`. Vérifier le rattrapage.
- T4 : `docker compose stop kafka`, déposer, vérifier 202, EN_ATTENTE_CANDIDAT et ERROR après expiration.
  Relancer avec `docker compose start kafka`. La publication après commit peut etre perdue.
  Depuis le TP8.1, le relais reprend les envois en attente.

Dans chaque console H2, utiliser l'URL spring.datasource.url de config-repo, utilisateur sa, mot de passe vide.

```sql
-- Candidatures
SELECT id, statut, motif, idempotency_key FROM application ORDER BY id DESC;
-- Offres
SELECT id, places_disponibles FROM job_offer;
SELECT application_id, offer_id, etat FROM reservation;
-- Notification
SELECT application_id, destinataire, type FROM notification;
```

Sur une pile TP7 existante, conserver les groupes de consommateurs de hireflow.events pour
reprendre leurs offsets et ne pas renvoyer les anciens courriels. Le service de candidatures
dispose de son propre groupe v80 pour les reponses de la Saga. Le demarrage a froid
peut prendre plusieurs minutes. Attendre les affectations de partitions dans les logs.

Les deux tests SagaTest couvrent les transitions conditionnelles, le rejeu, la concurrence,
les refus et la compensation. La commande de validation est `./mvnw clean verify`.

## TP8.1 — Outbox transactionnelle et journal des événements traités

Le module `journal-kafka` fournit les journaux JPA. Garder `contrat-event` et
`journal-kafka` dans la compilation Maven depuis la racine. Pour compiler un seul module
avec ses dépendances locales, utiliser par exemple `./mvnw -pl service-offres -am package`.

Les trois producteurs de la Saga
enregistrent le JSON dans leur base avec les modifications métier. Chaque envoi utilise
le topic et la clé de partition d'origine. Un acquittement déclenche une transaction
distincte qui marque la ligne envoyée. Les quatre consommateurs enregistrent l'identifiant
avant de traiter le message et annulent cette marque si la transaction échoue.

Les sept topics du TP8.0 et les API HTTP gardent leurs contrats. Les événements d'entretien
et d'embauche de `hireflow.events` restent sur le flux TP7. Le producteur de Candidatures
les sérialise en JSON avant envoi avec StringSerializer.

### Démarrage et observations

1. Depuis la racine, lancer `./mvnw clean verify` puis `docker compose --profile apps up -d --build`.
   Lors du passage depuis le TP8.0, reconstruire les quatre services ensemble. H2 met à jour
   les fichiers tp80 existants. Garder les volumes pour les tests de reprise. Un événement
   déjà perdu avant la migration nécessite une reprise métier distincte.
2. Dans Postman, ouvrir le dossier 7 et créer une offre de démonstration avec quatre places avant la panne.
   Chaque nouveau dépôt génère une nouvelle clé. Pour tester un doublon HTTP, réutiliser
   exactement le même corps et la même clé. Noter le Location du 202 et le correlationId.
3. Suivre cet identifiant dans [Kafka UI](http://localhost:8090), puis vérifier les deux
   messages de dépôt dans [Mailpit](http://localhost:8025). Le candidat et les RH reçoivent
   chacun un message. Le dépôt refusé ne déclenche aucun de ces deux messages.

### SQL de contrôle

Dans chaque console H2, reprendre l'URL spring.datasource.url du service dans config-repo,
utilisateur sa et mot de passe vide. Candidatures, Offres et Talents possèdent les deux
tables. Notification possède uniquement le journal de réception.

```sql
SELECT event_id, cle_partition, topic, statut, cree_le, envoye_le
FROM outbox_event ORDER BY cree_le DESC;
SELECT COUNT(*) FROM outbox_event WHERE statut = 0;
-- Remplacer cet UUID par le eventId reçu dans le service interrogé.
SELECT COUNT(*) FROM processed_event WHERE event_id = '00000000-0000-0000-0000-000000000000';
```

Pour lire la base Docker sans ouvrir la console à distance, arrêter uniquement le service
concerné et monter son volume dans un conteneur temporaire. Exemple en Bash pour Candidatures.

```bash
docker compose --profile apps stop service-candidatures
docker compose --profile apps run --rm --no-deps --entrypoint java service-candidatures -Dloader.main=org.h2.tools.Shell -cp app.jar org.springframework.boot.loader.launch.PropertiesLauncher -url 'jdbc:h2:file:./data/tp80-candidaturesdb;IFEXISTS=TRUE' -user sa -password '' -sql 'select event_id,topic,statut,cree_le,envoye_le from outbox_event order by cree_le desc'
docker compose --profile apps up -d --no-deps service-candidatures
```

En PowerShell, lorsque Candidatures est arrêté, cette variante conserve le mot de passe
vide. Adapter la valeur de `cle_partition` à la candidature de démonstration.

```powershell
docker --% compose --profile apps run --rm --no-deps --entrypoint java service-candidatures -Dloader.main=org.h2.tools.Shell -cp app.jar org.springframework.boot.loader.launch.PropertiesLauncher -url "jdbc:h2:file:./data/tp80-candidaturesdb;IFEXISTS=TRUE" -user sa -password "" -sql "select event_id,topic,statut,envoye_le from outbox_event where cle_partition='18'"
```

### Tests de validation

- **Nominal et refus.** Vérifier DEPOSEE, un seul débit et deux courriels. Répéter avec une
  offre fermée, des compétences insuffisantes et le profil bloqué. Vérifier ANNULEE,
  un quota intact et aucune ligne de statut 0 pour les parcours terminés.
- **T-reprise.** Exécuter `docker compose stop kafka`, déposer et vérifier le 202. Attendre le log
  ERROR du premier échec. La ligne candidature.creee reste à 0. Redémarrer Candidatures
  pendant la panne avec `docker compose --profile apps restart service-candidatures`, puis lancer `docker compose start kafka`. Attendre le log de reprise,
  le passage à 1 du même eventId et le statut DEPOSEE. Ne pas refaire le POST.
- **T-inbox.** Redémarrer Notification puis republier la clé et le JSON de candidature.confirmee
  dans Kafka UI. Vérifier le log « Deja traite », une seule marque pour cet UUID et deux
  e-mails au total. Avec un nouvel UUID, vérifier une seconde marque et un nombre de mails
  inchangé grâce à la vérification métier.
- **Rejeu complet.** Après T-reprise, rejouer candidature.candidat.valide puis
  candidature.confirmee. Vérifier le quota, la réservation unique et les notifications.
  Les tests OutboxTest et InboxTest couvrent aussi le rollback et les erreurs d'envoi.

### Tests automatisés

| Test | Vérification |
|---|---|
| Candidatures · OutboxTest | Un rollback annule le dépôt et la ligne. Le relais renvoie le JSON initial. Le statut reste à 0 avant acquittement et passe à 1 après. |
| Offres · SagaTest | Le même UUID est filtré. Un nouvel UUID pour la même candidature passe la garde et laisse le quota intact. |
| Notification · InboxTest | Un échec SMTP annule la marque. Les rejeux suivants conservent deux traces métier pour un dépôt. |
| Talents · ListenersIntegrationTest | Le vrai consommateur Kafka embarqué traite le message suivant après un événement invalide. |
| Candidatures · KafkaStartupTest | Seul le listener dont le démarrage a échoué effectue une nouvelle tentative. |

Pour isoler les trois tests du journal depuis la racine, lancer
`./mvnw -pl service-candidatures,service-notification -am test "-Dtest=OutboxTest,InboxTest,KafkaStartupTest" "-Dsurefire.failIfNoSpecifiedTests=false"`.
Sous Windows, remplacer `./mvnw` par `.\mvnw.cmd`.

### Redémarrage pendant la panne

Lorsqu'on coupe Kafka, Docker peut retirer le nom DNS `kafka`. Pour préserver le démarrage
des applications, Config Server désactive le démarrage automatique des listeners Spring.
`app.kafka.deferred-start=true` déclenche leur démarrage à ApplicationReadyEvent et retente
toutes les dix secondes les seuls consommateurs qui ont échoué. Un listener démarré
continue à gérer les déconnexions avec son client Kafka. Conserver les deux propriétés
ensemble. Les tests qui désactivent les listeners n'activent pas ce mécanisme.

### Exploitation et limites

Un délai entre le commit SQL et le premier acquittement est normal. Pour voir la reprise,
chercher `Reprise topic=`, puis `Acquitte topic=` avec le même identifiant dans les logs.
Sur un ancien environnement Compose, si le serveur de configuration ne possède pas encore
de contrôle de santé, lancer `docker compose --profile apps up -d --no-deps --wait config-server`
avant de démarrer les quatre applications.


Configurer `app.outbox.interval-ms` et `app.outbox.min-age-ms` dans Config Server, tous deux
à 30000 par défaut. Chaque instance reprend les 100 lignes les plus anciennes à chaque passage.
Le producteur attend au maximum 5 s les métadonnées, 10 s par requête et 20 s pour la livraison.
Un envoi interrompu après l'ack mais avant le marquage peut être rejoué. Avec `acks=1` sur
un broker unique, une perte du disque après acquittement reste possible.

L'Inbox protège les écritures locales. SMTP reste externe. Si un premier envoi réussit
avant l'échec du second ou du commit, un destinataire peut recevoir un doublon.
Conserver les journaux pendant le jalon. Après expiration de la fenêtre de rejeu, chaque
service peut purger manuellement ses lignes acquittées et les marques des messages qui
ne seront plus rejoués. Toujours conserver les lignes en attente.

## TP8.2 ? Fiche de suivi du d?p?t

Consulter `GET /applications/{id}/detail` via la Gateway. Le POST r?pond 202 et cr?e
la candidature, sa fiche et le message Outbox dans la m?me transaction. La fiche
appara?t imm?diatement avec les comp?tences d?clar?es. Apr?s publication, la
lecture peut ?tre en retard. Un identifiant absent de la vue donne 404.

Le crit?re retenu est la forme des donn?es. Un BFF assemblerait ? chaque appel
le profil Talents et l'offre. Ici Candidatures conserve les valeurs du d?p?t
dans candidature_vue et competence_candidature_vue, avec sa propre transaction
par fait. Le co?t est une copie ? maintenir dans la m?me base H2. Une forte
charge pourrait justifier un stockage s?par?. La liste, le pipeline et le GET
simple suivent aussi les entretiens et d?cisions RH apr?s le d?p?t. Pour ces
?crans utiliser statut, pour la fiche utiliser statutDepot. Feign reste utile
aux entretiens. Offres et Talents lisent leurs propres donn?es, Notification
consomme les faits et les services techniques ne composent aucune fiche m?tier.

| Fait | statutDepot | Donn?es ajout?es |
|---|---|---|
| candidature.candidat.valide | EN_ATTENTE_PLACE | Talents fournit candidatId, profil et candidatNom |
| candidature.candidat.refuse | ANNULEE | motif et identifiant |
| candidature.place.reservee | DEPOSEE | Offres fournit offreIntitule et reservationId |
| candidature.place.refusee | ANNULEE | motif et intitul? si connu |
| candidature.annulee | ANNULEE | motif de compensation |

Les champs ajout?s sont facultatifs pour les anciens messages. D?ployer les
lecteurs compatibles avant les producteurs. Le groupe hireflow-candidatures-projection-tp82
utilise la cible du topic. Une r?servation peut arriver avant la validation.
La version JPA d?tecte les ?critures concurrentes et le listener Kafka r?essaie.
La priorit? cro?t de EN_ATTENTE_CANDIDAT ? EN_ATTENTE_PLACE puis DEPOSEE puis
ANNULEE. Le rejeu remplace les comp?tences sans les multiplier. L'Inbox prot?ge
les effets m?tier m?me lors d'une reconstruction ind?pendante de la fiche.

### D?monstration via Postman

Lancer le dossier TP8.2 CQRS avec un d?lai de 1 s entre les requ?tes et une
offre 1 disponible. Le runner attend au plus 30 lectures. Conserver tp82Id.

1. V?rifier DEPOSEE, candidatNom, offreIntitule et une seule r?servation avec les requ?tes SQL du TP8.0.
2. Refaire le POST avec bloque@hireflow.local et une nouvelle cl?. Attendre ANNULEE, PROFIL_BLOQUE et v?rifier l'absence de r?servation et de fait de place.
3. Utiliser l'offre 4 sans quota avec une adresse neuve. V?rifier ANNULEE, le motif et le quota inchang?.
4. Ex?cuter `docker compose --profile apps stop service-talents service-offres`, relancer la lecture du premier d?p?t et v?rifier le m?me JSON en 200. Relancer les voisins avec start.
5. Dans Kafka UI recopier la validation du premier dossier sur le m?me topic et la m?me cl? avec un nouvel eventId. V?rifier DEPOSEE et le compteur. Rejouer ensuite les contr?les Inbox, compensation et panne Kafka du TP8.1.
6. Sur une pile jetable, sauvegarder les fiches, arr?ter service-candidatures puis ex?cuter les commandes PowerShell suivantes depuis la racine.

```powershell
docker --% compose --profile apps run --rm --no-deps --entrypoint java service-candidatures -Dloader.main=org.h2.tools.Shell -cp app.jar org.springframework.boot.loader.launch.PropertiesLauncher -url "jdbc:h2:file:./data/tp80-candidaturesdb;IFEXISTS=TRUE" -user sa -password "" -sql "DELETE FROM competence_candidature_vue; DELETE FROM candidature_vue"
docker compose exec kafka /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server kafka:29092 --group hireflow-candidatures-projection-tp82 --reset-offsets --to-earliest --all-topics --execute
docker compose --profile apps start service-candidatures
docker compose exec kafka /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server kafka:29092 --group hireflow-candidatures-projection-tp82 --describe
```

Attendre un retard nul. V?rifier les fiches, les comp?tences et les compteurs.
Seuls les faits encore conserv?s par Kafka permettent la reconstruction.
La cr?ation initiale provient du POST, donc un d?p?t sans fait ult?rieur manque
apr?s vidage. Conserver les offsets des groupes m?tier et leurs tables Inbox.
