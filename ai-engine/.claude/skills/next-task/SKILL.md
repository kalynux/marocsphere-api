---
name: next-task
description: Avance le moteur IA La Boussole d'une tâche. Prend la prochaine tâche faisable de ai-engine/TASKS.md, la développe, la teste, la coche et annonce la suivante. À utiliser pour « next task », « tâche suivante », « continue le moteur » ou « où en est-on ? » (statut seul).
---

# Tâche suivante

`TASKS.md`, à la racine de `ai-engine/`, est la seule liste de tâches. Une tâche par appel.
Demande `statut` : résumer la liste (fait, prochaine, bloqué), sans rien modifier.

## 1. Choisir

- Prendre la première tâche `[ ]` dans l'ordre du fichier. Une tâche nommée par l'utilisateur passe devant.
- Une tâche `Bloqué par :` n'est faisable que si ce qu'elle attend est arrivé : le vérifier, ne pas le supposer. Sinon, la
  suivante **de la même étape**. On ne commence une étape que si le critère de la précédente est atteint.
- Rien de faisable : dire ce qui manque, en une seule question, et s'arrêter.
- Regarder `git status` et la branche d'abord. Le travail se fait sur `agent/ai-engine` ; ne pas écraser une modification inconnue.

## 2. Développer

- Lire le code et les tests concernés. Rester dans `ai-engine/` : le reste du dépôt appartient à l'API.
- Le modèle comprend et raconte, le code vérifie. Un lieu, un prix ou un horaire non prouvé n'atteint jamais le voyageur :
  une consigne au modèle ne suffit pas, il faut une barrière dans le code.
- Le format du webhook est celui de `../docs/n8n/N8N-CONTRACT.md`. Le changer touche l'API : demander avant.
- Avant de toucher aux appels au modèle, charger le skill `claude-api` s'il est disponible.

## 3. Prouver

- Écrire le test qui échoue sans la modification. Une nouvelle barrière a sa ligne dans `dev/barriers.ts`.
- `npm run check`, puis `npm run barriers`, doivent passer en entier. Ne jamais affaiblir ni sauter un test pour y arriver.
- Un échec qu'on ne sait pas corriger : la tâche reste `[ ]`, avec une ligne `Constat :`.

## 4. Noter

- Cocher la tâche avec la date et une ligne `Preuve :` (test ou mesure). Ajouter les tâches découvertes à leur étape.
- Mettre `README.md` à jour si le fonctionnement ou ses limites ont changé.

## 5. Rendre compte

En français, court : ce qui marche maintenant, la preuve, ce qui n'est pas couvert, la prochaine tâche.

## S'arrêter et demander

- Clé d'accès, dépense nouvelle, nouvelle base ou nouveau service externe, changement du contrat ou de l'ordre des étapes.
- `git commit`, `git push`, demande de fusion et mise en ligne : seulement si l'utilisateur l'a demandé.
- Jamais de clé ni de donnée personnelle dans un fichier du dépôt : il est public.
