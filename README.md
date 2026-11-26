# 💊 Pharma Agent — Assistant pharmacien IA avec Spring AI et MCP
 
Assistant conversationnel pour pharmacie, basé sur un **LLM local (Llama 3.2 via Ollama)** qui ne répond pas "de tête" : il **appelle des outils métier** exposés par un **serveur MCP** (Model Context Protocol) connecté à une base MySQL.
 
> Projet personnel pour démontrer une architecture d'agent IA : LLM + outils + règles métier + mémoire de conversation, entièrement en Java / Spring.
 
![Java](https://img.shields.io/badge/Java-17-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F)
![Spring AI](https://img.shields.io/badge/Spring%20AI-2.0.1-6DB33F)
![MCP](https://img.shields.io/badge/MCP-Streamable%20HTTP-blue)
![Ollama](https://img.shields.io/badge/LLM-Llama%203.2%20(Ollama)-black)
![MySQL](https://img.shields.io/badge/DB-MySQL-4479A1)
 
---
 
## Ce que fait l'agent
 
L'utilisateur pose des questions en langage naturel, l'agent choisit et enchaîne les outils nécessaires :
 
- *« Avez-vous du Doliprane 500 ? »* → recherche + vérification du stock
- *« Efferalgan 1000 est en rupture, une alternative ? »* → propose des médicaments en stock avec le **même principe actif (DCI)**
- *« Quelle dose de paracétamol pour un enfant de 5 ans, 18 kg ? »* → posologie calculée à partir d'un référentiel, jamais inventée
- *« Enregistre cette prescription pour leila.moussa@example.com »* → enregistrement après confirmation, avec contrôles de sécurité
## Architecture
 
```
┌────────────┐   HTTP /chat    ┌──────────────────┐   MCP (Streamable HTTP)   ┌────────────────────┐
│  Utilisateur│ ─────────────▶ │   agent-client   │ ────────────────────────▶ │  mcp-tools-server  │
└────────────┘                 │  Spring AI       │      /mcp  (port 9090)    │  Serveur MCP       │
                               │  ChatClient      │ ◀──────────────────────── │  4 outils métier   │
                               │  + ChatMemory    │                           │  Spring Data JPA   │
                               └────────┬─────────┘                           └─────────┬──────────┘
                                        │                                               │
                                        ▼                                               ▼
                               ┌──────────────────┐                           ┌────────────────────┐
                               │ Ollama           │                           │ MySQL "pharmacie"  │
                               │ Llama 3.2 (local)│                           │ + posologies.csv   │
                               └──────────────────┘                           └────────────────────┘
```
 
| Module | Rôle | Port |
|---|---|---|
| `agent-client` | Client IA : `ChatClient` Spring AI, mémoire de conversation (`MessageChatMemoryAdvisor`), endpoint REST `/chat` | 8080 |
| `mcp-tools-server` | Serveur MCP : expose les outils pharmacie, accès base de données, règles métier | 9090 |
 
## Outils MCP exposés
 
| Outil | Description | Garde-fous |
|---|---|---|
| `rechercherMedicament` | Recherche par nom commercial, DCI et/ou indication | Liste vide = le médicament n'existe pas |
| `verifierStock` | Stock d'un médicament ; si rupture, propose des **alternatives de même DCI** | Médicament inconnu → "information non disponible" |
| `calculerPosologie` | Dose, fréquence et dose max/jour selon **DCI, âge et poids** (référentiel CSV) | Aucune tranche trouvée → pas de dose inventée |
| `enregistrerPrescription` | Enregistre une prescription et décrémente le stock | Voir ci-dessous |
 
### Règles de sécurité de `enregistrerPrescription`
 
L'enregistrement est refusé si :
 
1. la durée est ≤ 0 ou la posologie est vide
2. le patient n'existe pas (identifié par e-mail)
3. le médicament n'existe pas
4. le patient est **allergique à la substance** (comparaison sur la DCI, pas sur la marque : un patient allergique à l'ibuprofène est bloqué pour Advil comme pour Nurofen)
5. le stock est épuisé
L'outil n'est appelé qu'**après confirmation explicite** de l'utilisateur (consigne portée par la description de l'outil).
 
## Choix techniques à retenir
 
- **Tool calling via MCP** : la logique métier vit dans un serveur séparé et réutilisable par n'importe quel client MCP, pas dans le prompt.
- **Réduction des hallucinations** : les descriptions d'outils imposent d'utiliser les données de la base ; une réponse vide est interprétée comme "information non disponible".
- **Sécurité par conception** : contrôle des allergies par principe actif, validation défensive des entrées, stock cohérent après prescription.
- **LLM 100 % local** (Ollama) : aucune donnée patient envoyée à un service cloud, aucune clé API requise.
- **Architecture en couches** : `entities` → `repository` → `service` (interfaces + implémentations) → `tools`.
- **Mémoire conversationnelle** : l'agent garde le contexte entre les messages (`ChatMemory`).
- **Jeu de données prêt à l'emploi** : `data.sql` (34 médicaments, 4 patients de test) et `posologies.csv` (13 DCI), chargés au démarrage.
## Stack
 
Java 17 · Spring Boot 4.1 · Spring AI 2.0.1 · Spring AI MCP Server (WebMVC) · Spring Data JPA / Hibernate · MySQL · Lombok · Ollama (Llama 3.2) · Maven
 
## Lancer le projet
 
### Prérequis
 
- JDK 17+
- MySQL en marche sur `localhost:3306`
- [Ollama](https://ollama.com) installé
### 1. Télécharger le modèle
 
```bash
ollama pull llama3.2
```
 
### 2. Démarrer le serveur MCP
 
La base `pharmacie` est créée automatiquement, et `data.sql` charge les données de test.
 
```bash
cd mcp-tools-server
./mvnw spring-boot:run        # Windows : mvnw.cmd spring-boot:run
```
 
> Identifiants MySQL à adapter dans `mcp-tools-server/src/main/resources/application.properties` (`root` sans mot de passe par défaut). Lancer la commande depuis le dossier `mcp-tools-server` est nécessaire pour que `posologies.csv` soit trouvé.
 
### 3. Démarrer l'agent
 
```bash
cd agent-client
./mvnw spring-boot:run
```
 
### 4. Discuter avec l'agent
 
```bash
curl "http://localhost:8080/chat?message=Avez-vous%20du%20Doliprane%20500%20%3F"
```
 
Exemples de scénarios à tester :
 
| Message | Comportement attendu |
|---|---|
| `Avez-vous de l'Efferalgan 1000 ?` | Stock à 0, propose des alternatives paracétamol |
| `Dose de paracétamol pour un enfant de 5 ans, 18 kg ?` | 250 mg toutes les 6 h, max 1000 mg/jour |
| `Prescris de l'Advil 200 à ahmed.gharbi@example.com` | Refus : patient allergique à l'ibuprofène |
 
## Structure
 
```
pharma-agent/
├── agent-client/                 # Client IA (Spring AI + Ollama)
│   └── src/main/java/.../controller/ChatController.java
└── mcp-tools-server/             # Serveur MCP + métier
    └── src/main
        ├── java/.../tools/PharmacieTools.java      # outils exposés au LLM
        ├── java/.../service/                       # règles métier
        ├── java/.../repository/                    # Spring Data JPA
        ├── java/.../entities/                      # Medicament, Patient, Prescription
        └── resources/
            ├── data.sql                            # jeu de données
            └── posologies.csv                      # référentiel de doses
```
 
## Pistes d'amélioration
 
- Interface web de chat (Angular) à la place de l'appel `curl`
- Un identifiant de conversation par utilisateur (actuellement une conversation `default`)
- Charger `posologies.csv` depuis le classpath ou une table SQL plutôt que depuis un chemin relatif
- Tests d'intégration des outils MCP et des règles de prescription
- Authentification et traçabilité des prescriptions
- Envoi d'un e-mail de confirmation (le champ `emailEnvoye` est déjà prévu)
## ⚠️ Avertissement
 
Projet pédagogique et de démonstration. Les données sont fictives et l'agent **ne remplace pas l'avis d'un médecin ou d'un pharmacien**.
 
## Auteur
 
**Eya Ben Radhouane** 
 
