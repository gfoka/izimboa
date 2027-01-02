# web/vitrine — site izimboa.com

Site vitrine statique (Next.js, export HTML), bilingue FR/EN, organisé par pays.

```bash
npm install
npm run dev      # http://localhost:3000/cm/fr/
npm run build    # génère le site dans out/
npm start        # sert out/ en local
```

## Adresses publiées

| Page | Français | Anglais |
|---|---|---|
| Choix du pays (x-default) | `/` | `/` |
| Accueil | `/cm/fr/` | `/cm/en/` |
| Delivery | `/cm/fr/livraison-colis/` | `/cm/en/parcel-delivery/` |
| Course | `/cm/fr/course-location-voiture/` | `/cm/en/rides-car-rental/` |
| Eat (masqué, `EAT_OPEN`) | `/cm/fr/livraison-repas-restaurants/` | `/cm/en/food-delivery-restaurants/` |
| Go | `/cm/fr/accompagnement-immigration/` | `/cm/en/immigration-support/` |
| Fly | `/cm/fr/billets-avion/` | `/cm/en/flight-tickets/` |
| Buy | `/cm/fr/achat-international/` | `/cm/en/international-shopping/` |
| À propos | `/cm/fr/a-propos/` | `/cm/en/about/` |
| Contact | `/cm/fr/contact/` | `/cm/en/contact/` |
| Mentions légales (noindex) | `/cm/fr/mentions-legales/` | `/cm/en/legal-notice/` |

## Où modifier quoi

- `src/config/site.ts` : services affichés, en pied de page ou masqués (`VISIBILITY`), ouverture de Course (`COURSE_OPEN`), pays (ouvrir un pays), e-mail, WhatsApp, couleurs, liens vers les applications produits.
- `src/config/routes.ts` : pages et adresses traduites. **Changer une adresse publiée impose une redirection 301.**
- `src/content/<pays>/<langue>.ts` : tous les textes. Chaque pays a ses propres textes.
- `src/config/photos.ts` : photos (Unsplash) et leurs crédits.
- `src/styles/globals.css` : design (couleurs, typographies Outfit et Inter).

## Catalogue des voitures à louer

La page Course lit `GET /v1/rentals/vehicles` de l'API dans le navigateur (`src/lib/rentals.ts`). Sans réponse ou sans voiture,
elle annonce que les voitures arrivent et garde le formulaire. Pour la relire avec des voitures d'exemple, sans rien envoyer :
`PREVIEW_COURSE=1 npm run build && npm start`.

## Restaurants (Izimboa Eat)

La page lit `GET /v1/food/restaurants` et la carte de chaque restaurant à la demande (`src/lib/restaurants.ts`). Elle n'est publiée
que si `EAT_OPEN` vaut true. Pour la relire avec des exemples : `PREVIEW_EAT=1 npm run build && npm start`.

## Référencement intégré

Pages en HTML complet, canonical, hreflang (fr-CM, en-CM, x-default), sitemap.xml avec alternates,
robots.txt, données structurées (Organization, WebSite, Service, BreadcrumbList), Open Graph,
404 unique en noindex. Règles détaillées : `docs/08-referencement.md`.

## Mise en ligne

Le dossier `out/` se dépose sur n'importe quel hébergement statique (Nginx sur le VPS, Cloudflare Pages…).
L'hébergement doit : servir `404.html` avec le statut 404, rediriger en 301 `http→https` et `www→sans www`,
rediriger en 301 les adresses sans barre finale vers la forme avec barre finale.
