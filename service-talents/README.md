# service-talents

Membre 2 · également responsable d'Eureka (`service-registry`).

service-talents tient la base des candidats connus et de leurs tests de compétences. Dans le parcours de recrutement, il :

- **donne le profil** d'un candidat à service-candidatures avant un entretien (Feign ②) ;
- **réagit aux 3 événements Kafka** de service-candidatures : il crée le profil au dépôt et prévient le RH, enregistre l'évaluation de l'entretien, puis lance l'onboarding quand le candidat est retenu.

| | |
|---|---|
| Port | `8083` |
| Base | H2 persistante, initialisation unique |
| Configuration | `config-repo/service-talents.properties` (servie par le Config Server) |
| Entités | `Candidate`, `ScreeningTest` (un candidat passe 0..n tests) |

## Démarrer et vérifier

Prérequis : Kafka (`docker compose up -d`), puis `config-server` et `service-registry` démarrés.

```bash
./mvnw -pl service-talents spring-boot:run
```

| Quoi | URL |
|---|---|
| Swagger | http://localhost:8083/swagger-ui.html |
| Liste des candidats | http://localhost:8083/candidates (ou via la Gateway : http://localhost:8080/candidates) |
| Console H2 | http://localhost:8083/h2-console · JDBC `jdbc:h2:file:./data/tp80-talentsdb` · utilisateur `sa`, sans mot de passe |
| Kafka UI | http://localhost:8090 / Topics / `hireflow.events` |

**Données de démo** (mêmes emails que dans les autres services) :

| Candidat | Email | Expérience | Statut | Test |
|---|---|---|---|---|
| Amine Jamali | amine@email.com | 3 ans | EN_PROCESSUS | Java · 78 |
| Sara Bennani | sara@email.com | 5 ans | EN_PROCESSUS | Angular · 85 |
| Youssef Alaoui | youssef@email.com | 1 an | EN_PROCESSUS | Java · 55 |

## API REST

Toutes les routes commencent par `/candidates`. Les erreurs renvoient un `ApiError` : `timestamp`, `status`, `error`, `message`, `path`.

| Méthode | Route | Rôle | Codes |
|---|---|---|---|
| POST | `/candidates` | Créer un candidat (statut NOUVEAU) | 201 · 400 · 409 email déjà utilisé |
| GET | `/candidates?statut=` | Lister, filtre optionnel par statut | 200 |
| GET | `/candidates/{id}` | Fiche avec l'historique des tests | 200 · 404 |
| GET | `/candidates/by-email/{email}` | Fiche par email | 200 · 404 |
| GET | `/candidates/by-email/{email}/profile` | Profil résumé (Feign ②) | 200 · 404 |
| PUT | `/candidates/{id}` | Modifier nom, téléphone, expérience | 200 · 400 · 404 |
| DELETE | `/candidates/{id}` | Supprimer (ses tests avec lui) | 204 · 404 |
| POST | `/candidates/{id}/tests` | Ajouter un test, score 0 à 100 | 201 · 400 · 404 |
| GET | `/candidates/{id}/tests` | Tests du plus récent au plus ancien | 200 · 404 |

## Feign ② : le profil du candidat

Appelé par service-candidatures (`TalentClient`) avant de planifier un entretien. Contrat partagé : ne pas renommer les champs sans prévenir l'équipe.

```
GET /candidates/by-email/amine@email.com/profile
```
```json
{
  "candidateId": 1,
  "nom": "Amine Jamali",
  "email": "amine@email.com",
  "experienceAnnees": 3,
  "statut": "EN_PROCESSUS",
  "dernierTest": "Java",
  "dernierScore": 78,
  "nombreTests": 1
}
```

Candidat inconnu : 404. Côté candidatures, le fallback affiche alors un résumé vide et l'entretien est quand même planifié.

## Kafka : les 3 événements consommés

Le topic `hireflow.events` reçoit les trois types. Chaque service possède son propre groupe Kafka et lit les messages indépendamment.

| eventType | Groupe | Ce que fait talents | Statut du candidat |
|---|---|---|---|
| `candidature.confirmee` | `service-talents-group` | Crée le candidat s'il est inconnu (nom provisoire = partie avant le `@`), log `[RH] Nouvelle candidature` | → EN_PROCESSUS |
| `interview.completed` | `service-talents-group` | Ajoute un test « Entretien · candidature N », score = note × 5 (sur 100) | → EVALUE |
| `application.accepted` | `service-talents-group` | Log `[ONBOARDING] Email de bienvenue envoyé à …` (email simulé) | → EMBAUCHE |

**Le statut ne recule jamais** : NOUVEAU → EN_PROCESSUS → EVALUE → EMBAUCHE. Un candidat déjà EMBAUCHE qui postule ailleurs reste EMBAUCHE.

**Un message reçu deux fois ne change rien** (idempotence). Kafka peut livrer un message plus d'une fois : un entretien déjà enregistré pour cette candidature est ignoré, et l'email d'onboarding n'est envoyé qu'une fois.

**Saga** : candidature.creee produit candidature.candidat.valide ou candidature.candidat.refuse. Le profil bloque@hireflow.local est refuse. Apres trois essais, voir les logs ERROR. talents.dlq reste disponible pour les evenements historiques.

## Règles métier

| Règle | Description |
|---|---|
| RG1 | Nom et email obligatoires à la création |
| RG2 | Email unique, sans tenir compte des majuscules (sinon 409) |
| RG3 | Score d'un test entre 0 et 100 |
| RG4 | Date du test : celle du jour si absente, jamais dans le futur |
| RG5 | `candidature.confirmee` : candidat inconnu créé avec un nom provisoire, puis EN_PROCESSUS |
| RG6 | `interview.completed` : l'entretien devient un test, une seule fois par candidature, puis EVALUE |
| RG7 | `application.accepted` : EMBAUCHE et email de bienvenue, une seule fois |
| RG8 | Le statut ne fait qu'avancer |

## Tests

```bash
./mvnw -pl service-talents verify
```

Tests avec Kafka embarqué, sans broker externe ni Config Server (configuration de test dans `src/test/resources`).

| Classe | Type | Ce qu'elle vérifie |
|---|---|---|
| `CandidateServiceTest` | unitaire (Mockito) | RG2, RG5, RG8, emails invalides reçus par Kafka, profil (dernier test, sans test, inconnu) |
| `MessagingTraitementsTest` | unitaire (Mockito) | RG6, RG7 et l'idempotence des traitements |
| `CandidateControllerTest` | contrôleur (`@WebMvcTest`) | codes 201, 400, 404 et champs JSON du profil Feign ② |
| `ListenersIntegrationTest` | Kafka embarqué | dépôt, entretien, embauche, doublons et reprise apres un email invalide |

## Points ouverts

- **Note d'entretien** : enregistrée sur 100 (note × 5) pour respecter RG3. Le document des livrables indique score = note. À valider en équipe.
