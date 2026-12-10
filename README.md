# LinkDelivery

Application Android de suivi de livraisons (contrôleur / livreur) avec API Node.js et base Oracle.

## API

```bash
cd api
npm install
cp .env.example .env    # renseigner les accès Oracle
# exécuter schema.sql sur la base, puis :
node seed-users.js
npm start
```

## Android

Ouvrir le projet dans Android Studio, indiquer l'adresse de l'API dans `ApiClient.java` (`BASE_URL`), puis lancer l'application.
