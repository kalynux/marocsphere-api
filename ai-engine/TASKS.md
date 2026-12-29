# Tâches du moteur IA

L'ordre est celui du plan. Le skill `next-task` prend la première tâche faisable, une par appel.

## Étape 1 : socle

Critère : chaque barrière a un test qui échoue quand on la retire.

- [x] Service webhook, fausse API locale, mode hors ligne (2026-12-28). Preuve : `test/webhook.test.ts`
- [x] Retirer les lieux inconnus, les prix et les heures non prouvés (2026-12-28). Preuve : `test/barriers.test.ts`
- [x] Contrôler les noms de lieux et d'établissements cités dans le texte libre (2026-12-28). Preuve : `test/names.test.ts`, échoue sans la barrière.
  Constat : un nom sans mot de lieu (« La Mamounia »), ou en arabe, n'est retiré que si le modèle le déclare
- [x] Vérifier que chaque barrière a un test qui échoue sans elle, et compléter les manques (2026-12-28). Preuve : `npm run barriers`, 54 sur 54.
  Constat : corrigé en passant, le journal pouvait citer le texte du voyageur quand la réponse du modèle était illisible
- [x] Limiter les demandes simultanées, pour qu'un pic ne fasse pas exploser le coût (2026-12-28). Preuve : `test/webhook.test.ts`, `npm run barriers` 64 sur 64.
  Constat : 8 par défaut (`MAX_ACTIVE_ANSWERS`), à régler avec le vrai modèle. La limite est commune à tous : un seul compte peut encore prendre toutes les places
- [x] Mesurer les jetons et le coût de chaque réponse, sans enregistrer le texte du voyageur (2026-12-28). Preuve : `test/meter.test.ts`, une ligne du journal par réponse, échecs compris.
  Constat : un appel coupé par le délai n'a pas de compte ; les prix sont écrits dans `src/brain/meter.ts`, à revoir avec le modèle

- [x] Vérifier que la page du contrat de l'API montre bien ce que le moteur lit et répond (2026-12-28). Preuve : `test/contract.test.ts`
- [ ] Lire les créneaux réservables de l'API avant d'annoncer une disponibilité

## Étape 1 bis : mariage avec l'API

Critère : l'utilisateur a accepté chaque modification de l'API ; le contrat et sa page changent ensemble.

Accord de l'utilisateur le 2026-12-28, en local et sans rien envoyer sur GitHub.

- [x] Moteur : continuer le dernier voyage proposé (2026-12-28). Preuve : `test/revise.test.ts`.
  Constat : que le modèle garde bien les autres jours reste à mesurer dans le banc d'essai
- [x] API : envoyer le dernier voyage (`lastItinerary`, D-203) (2026-12-28). Preuve : tests de l'API sur GitHub
- [x] API : limiter l'assistant à 10 messages par minute et par compte (`RATE_LIMIT_ASSISTANT`, D-203) (2026-12-28). Preuve : tests de l'API sur GitHub
- [ ] API : ranger les traditions, relues par l'équipe (collection, lecture publique, écran de validation)

## Étape 2 : itinéraire avec le vrai modèle

Critère proposé : 0 lieu, prix ou horaire inventé ; 95 % des demandes respectent durée, villes et rythme ; 95 % des réponses en moins de 45 s.

- [x] Brancher un modèle open source local, `BRAIN=local` (2026-12-28). Preuve : `test/local.test.ts`, réponses simulées
- [x] Importer les traditions et les donner au modèle (2026-12-28). Preuve : `test/traditions.test.ts`, 117 fiches importées.
  Constat : les prix, licences, notes et statuts UNESCO de la base ne sont pas importés, rien ne les prouve
- [x] Brancher Qwen hébergé par Alibaba Cloud, `BRAIN=alibaba` (2026-12-28). Preuve : `test/alibaba.test.ts`, réponses simulées.
  Constat : ce modèle n'a pas de format imposé chez Alibaba ; compter dans le banc d'essai les réponses refusées pour leur format
- [x] Premier essai réel de Qwen4-Max chez Alibaba (2026-12-28) : 6 demandes inventées en français, anglais et darija, 6 à 22 s, 3 000 à 6 200 jetons.
  Constats : sans format imposé, le modèle ne suit pas le schéma (5 échecs sur 5) ; il promettait un guide absent du jour, le code le dit maintenant
- [x] Essayer `qwen4-35b-a3b` chez Alibaba (2026-12-28) : 10 demandes inventées, toutes au bon format, 5 à 18 s, moins de 0,001 $ chacune.
  Constats : bon en français et en anglais, faible en darija (mots inventés, mots français ou anglais mêlés). Le code rappelle maintenant lui-même les réservations
- [x] Garder l'alphabet du voyageur en darija, et le rappel de réservation écrit par le code (2026-12-28). Preuve : `test/barriers.test.ts`, 2 essais réels
- [ ] Faire relire les réponses en darija par une personne qui la parle (utilisateur)
- [ ] Essayer Qwen4-35B-A3B (sorti le 2026-12-04, Apache 2.0, 21 à 25 Go en 4 bits) sur le serveur GPU de Contabo : qualité, darija, vitesse, délai de 60 s. Bloqué par : location du serveur (utilisateur)
- [ ] Protéger l'accès au serveur du modèle : clé ou réseau privé, jamais ouvert sur internet
- [x] Écrire les 100 demandes de l'examen, dont 20 pièges, en six écritures (2026-12-28). Preuve : `dev/exam-cases.ts`
- [x] Écrire l'examen, `npm run exam` : notes par règles, sans qu'un modèle en juge un autre (2026-12-28). Preuve : `test/exam.test.ts`.
  Note de départ de Qwen4-35B-A3B : 86 % sans faute et 1 réponse interdite ; après les corrections du moteur : 99 % et 0, 95 % des réponses en moins de 17 s
- [ ] Écrire 50 autres demandes, jamais lues pendant les corrections : les 100 premières ont servi à corriger le moteur, la note de 99 % est donc optimiste
- [ ] Noter la qualité de la darija par une personne : l'examen vérifie l'alphabet et les faits, pas la langue
- [x] Mesurer que « change le jour 2 » laisse les autres jours intacts (2026-12-28) : 7 sur 7 dans l'examen
- [ ] Compter dans le banc d'essai les noms cités mais non déclarés par le modèle, et renforcer la barrière s'il y en a
- [x] Premier essai réel (2026-12-28)
- [ ] Corriger jusqu'au critère. Bloqué par : premier essai réel

## Étape 2 bis : serveur Contabo et entraînement automatique

Critère : une nouvelle version n'est mise en service que si elle bat l'ancienne au banc d'essai, sans rien inventer.

- [ ] Écrire la configuration du serveur : modèle, moteur, réseau privé, sauvegarde, redémarrage. Bloqué par : choix du serveur (utilisateur)
- [x] Comparer deux versions et décider laquelle sert, `npm run exam -- compare a b` (2026-12-28). Preuve : `test/exam.test.ts`
- [ ] Écrire le simulateur : des demandes variées, un catalogue tiré au sort à chaque exemple (le modèle apprend à lire le catalogue, pas à retenir des prix), réponses gardées seulement si les contrôles n'y trouvent rien
- [ ] Faire corriger 200 à 300 réponses en darija par une personne qui la parle (utilisateur). C'est ce que le modèle ne peut pas apprendre de lui-même
- [ ] Premier entraînement sur une carte de 48 à 96 Go louée à l'heure : Alibaba n'entraîne pas ce modèle. Bloqué par : les exemples et l'accord pour payer (utilisateur)
- [ ] Entraînement chaque semaine, seulement avec assez de nouveaux exemples, et retour arrière en une commande. Bloqué par : les exemples

## Étape 2 ter : préversion hébergée avec des données simulées

Critère : le site s'ouvre sur internet, avec un catalogue simulé, et l'assistant répond.

- [x] Image Docker du moteur, et son service dans `deploy/docker-compose.prod.yml`, sans adresse publique (2026-12-28). Preuve : CI, « The image starts and answers »
- [x] Autoriser les données de test dans la préversion seulement, sans aucun compte d'équipe : `seed --preview` (D-201) (2026-12-28). Preuve : `SeedRunnerTests`
- [x] Site de test sur `preview.marocsphere.com`, à côté du site actuel (D-202) (2026-12-28). Preuve : workflow « Preview web apps »
- [x] Catalogue simulé de la préversion : 59 lieux, 18 guides, 33 expériences, 13 artisans, 22 produits (`PreviewCatalogueSeed`) (2026-12-28). Preuve : `SeedReadBackTests`
- [ ] Installer le serveur en suivant `deploy/SERVER.md`. Bloqué par : l'achat du serveur, l'accès au domaine et une version publiée par GitHub (utilisateur)

## Étape 3 : questions et blog

Critère : chaque affirmation renvoie à un article ou à une fiche ; sinon le moteur dit qu'il ne sait pas.

- [ ] Rechercher dans les articles et citer la source. Bloqué par : les 21 articles (utilisateur)

## Étape 4 : prévisions de prix

Critère : des données réelles existent ; sinon la fonction reste indisponible.

- [ ] Répondre au webhook des prix. Bloqué par : données de prix réelles (utilisateur)

## Étape 5 : fusion

Critère : tous les tests sont bons et l'utilisateur a donné son accord.

- [ ] Essai avec la vraie API
- [ ] Vérification automatique sur GitHub et mise en conteneur du moteur
- [ ] Demande de fusion. Bloqué par : accord de l'utilisateur

## Étape 6 : La Boussole

Critère : l'API transmet la position, avec le consentement du voyageur.

- [ ] Quête du jour
- [ ] Proverbes. Bloqué par : liste de proverbes validée (utilisateur)
- [ ] Concierge de terrain. Bloqué par : extension du contrat de l'API

## Étape 7 : social, voix, photo

Critère : les forums et les avis existent dans l'API.

- [ ] Modération (A7), résumés et prix justes (A8). Bloqué par : forums et avis dans l'API, `SPEC-TECHNIQUE-SOCIAL-IA.md`
- [ ] Voix en darija et amazigh, artisanat par photo. Bloqué par : extension du contrat de l'API

### Darija : ce que montre `npm run dialogues` (2026-12-28, qwen4-35b-a3b)

- [x] L'échec vu sur la préversion (« kif daira Marrakech f lberd » lu comme une distance, Fès au lieu de Marrakech, darija pour un message français) : le modèle redit d'abord le message en français (`restated`), reçoit un lexique et la langue du dernier message
- [ ] 10 phrases comprises sur 12 : « kat3ya » (se fatigue) lu « âgée », « ntsara » (me promener) lu « survivre »
- [ ] Faits ajoutés de mémoire dans les réponses (siècle de la Tour Hassan, saison des roses) : à refuser ou à vérifier
- [ ] Sa darija écrite reste maladroite, avec des mots qui n'existent pas : réponses corrigées par une personne, puis entraînement

### La carte (OpenStreetMap)

- [x] Marrakech et Fès : 5 249 lieux, donnés selon le besoin et la proximité, marqués « pas encore vérifiés » par le code (2026-12-28). Preuve : `test/map.test.ts`
- [ ] Essai avec le vrai modèle (`npm run dialogues`)
- [ ] Lieux vérifiés par le propriétaire : passer dans le catalogue de la plateforme
- [ ] Les autres villes du Maroc

### Ce qui est montré, et à qui le tour

- [x] Ni la carte ni les artisans et guides ne sont classés par renommée ou par note : chacun son tour, le plus proche ou celui demandé d'abord (2026-12-28). Preuve : `npm run exposure`, `test/rotate.test.ts`
- [ ] Essai avec le vrai modèle : aide d'abord pour le lieu demandé, puis une alternative
- [ ] Lieux de la carte peu documentés (17 % ont un site, des horaires ou un article, contre 62 % avant) : la liste vérifiée par le propriétaire doit compenser

### Mémoires

- [x] Consignes gardées prêtes chez Alibaba : 83 % des jetons lus viennent de cette mémoire dès la 2e question (essai de 5 questions, 2026-12-28)
- [x] Réponses générales redonnées sans modèle, jamais celles qui citent un lieu. Preuve : `test/memory.test.ts`
- [x] Carnet d'entraînement dans `dev/`, absent de l'image du service : demandes simulées et corrections du propriétaire seulement. Preuve : `test/notebook.test.ts`
- [x] Le code écrit lui-même la ligne de chaque lieu de la carte : le modèle inventait « DJ, musique live ». Preuve : `test/map.test.ts`
- [ ] Mémoire du voyageur (langue, budget, goûts) et son accord pour l'entraînement : côté API, à voir avec son responsable

### Erreurs vues sur la préversion (2026-12-28, 15:50)

- [x] « Cherche sur Google Maps » au lieu des bureaux de change et des restaurants de la carte : le code donne lui-même les lieux. Preuve : `test/needs.test.ts`
- [x] « 7da jemaa el fna » compris sous ses différentes écritures, le plus proche d'abord. Preuve : `test/needs.test.ts`
- [x] Un mot chinois au milieu d'une phrase. Preuve : `test/needs.test.ts`
- [ ] Darija maladroite (« barcha », « dy », apostrophes) : exemples validés ajoutés aux consignes, à juger avec la vraie IA
- [x] Proximité inventée entre deux lieux du catalogue (« Médersa Ben Youssef 7daha » pour la Koutoubia, à 1,2 km) : chaque « à côté » est vérifié par le calcul, 800 m au plus. Preuve : `test/nearness.test.ts`

### Langues des voyageurs (priorité du propriétaire, 2026-12-28)

- [x] Allemand, italien, portugais et néerlandais ajoutés au français, à l'anglais et à l'espagnol pour tout ce que le programme écrit et reconnaît. Preuve : `test/languages.test.ts`
- [x] Essai du propriétaire en cinq langues sur la v0.1.3 : anglais, espagnol, allemand et français compris ; l'italien a reçu du français
- [x] La langue du message l'emporte quand le modèle se trompe. Preuve : `test/languages.test.ts`
- [ ] À revoir sur la v0.1.4 : réponses plus courtes, sans parler de « catalogue » ni de « plateforme » (consignes seulement)
