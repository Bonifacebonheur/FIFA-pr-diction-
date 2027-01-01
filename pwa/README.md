# FIFA VIRTUAL PREDICTOR PRO — PWA Installable (iPhone & Android)

Ce dossier `pwa/` contient la version **Web App Progressive (PWA)** installable sans magasin d'applications, tout en laissant l'application Android native (`app/`) intégralement intacte.

## Hébergement gratuit (HTTPS automatique)

### Option 1 : Netlify (gratuit)
1. Importez le dépôt GitHub dans Netlify.
2. Définissez **Base directory** : `pwa` (Netlify lit automatiquement `netlify.toml`, `public/` et `netlify/functions/proxy.js`).
3. Dans **Site settings → Environment variables**, ajoutez `API_PROVIDER` et `API_KEY` (jamais dans le code public).
4. Déployez : HTTPS et HSTS sont actifs immédiatement.

### Option 2 : Vercel (gratuit)
1. Importez le dépôt GitHub dans Vercel.
2. Définissez **Root Directory** : `pwa` (Vercel lit automatiquement `vercel.json`, `public/` et `api/proxy.js`).
3. Dans **Settings → Environment Variables**, ajoutez `API_PROVIDER` et `API_KEY`.
4. Déployez : HTTPS et les en-têtes de sécurité sont actifs immédiatement.

## Installation sur téléphone (sans magasin)

### iPhone / iPad (Safari iOS)
1. Ouvrez l'URL HTTPS déployée dans **Safari**.
2. Touchez le bouton **Partager** (`□↑`) en bas de l'écran.
3. Sélectionnez **Sur l'écran d'accueil** → **Ajouter**.

### Android (Chrome / Edge / Samsung Internet)
1. Ouvrez l'URL HTTPS déployée.
2. Touchez **Installer** dans la bannière de l'application (ou menu `⋮` → **Installer l'application**).
