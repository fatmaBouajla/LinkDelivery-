# LinkDelivery

Application Android de suivi des livraisons, avec deux profils :

- **Contrôleur** : tableau de bord du jour, recherche de livraisons, détail des commandes, messagerie avec les livreurs, gestion des alertes.
- **Livreur** : tournée du jour triée par distance, mise à jour du statut des livraisons, alertes d'urgence, messagerie avec le contrôleur.

Les livraisons effectuées sont enregistrées sur le téléphone puis synchronisées automatiquement chaque soir à 23h59.

## Technologies

- **Android** : Java, Room, Retrofit, WorkManager
- **API** : Node.js, Express, JWT
- **Base de données** : Oracle

## Structure

```
LinkDelivery/
├── app/   Application Android
└── api/   API REST
```

## Installation

### API

```bash
cd api
npm install
cp .env.example .env
```

Renseigner les accès Oracle dans `.env`, exécuter `schema.sql` sur la base, puis :

```bash
node seed-users.js
npm start
```

L'API démarre sur `http://localhost:3000`.

### Android

1. Ouvrir le projet dans Android Studio.
2. Indiquer l'adresse de l'API dans `app/src/main/java/com/linkdelivery/app/api/ApiClient.java` (`BASE_URL`).
3. Lancer l'application sur un émulateur ou un téléphone.

## Comptes de démonstration

| Rôle | Identifiant | Mot de passe |
|---|---|---|
| Contrôleur | controleur1 | controleur123 |
| Livreur | livreur1 | livreur123 |
