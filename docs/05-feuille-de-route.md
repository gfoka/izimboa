# Feuille de route (agile)

On livre et on déploie au fur et à mesure.

1. ✅ **Fondations** : structure du monorepo et documentation des décisions.
2. 🟡 **Identité visuelle** (direction retenue, à affiner par un graphiste) : logo, couleurs, typographie Izimboa.
3. ✅ **Vitrine izimboa.com** en ligne (Cloudflare Pages) : pages et textes, développement Next.js, mise en ligne. *Première livraison.*
4. ✅ **Infra de base** : environnement local Docker, VPS sécurisé + HTTPS, CI/CD, API et Keycloak en production (thème Izimboa). Reste à part : sauvegardes de la base, connexions Google / WhatsApp.
5. 🟡 **Izimboa Delivery** (MVP Douala) :
   - ✅ Lot 1 — cœur de l'API : grille de prix modifiable, simulation de prix, création de livraison, étapes, code de remise, suivi public, relevés pluie / trafic.
   - 🟡 Lot 2 — ✅ espace vendeur web (delivery.izimboa.com), ✅ attribution automatique au livreur le plus proche, ✅ position GPS en direct (API + cartes vendeur et destinataire) ; ⬜ envoi WhatsApp automatique après la configuration Meta.
   - 🟡 Lot 3 — ✅ application livreur Android (Kotlin natif) : connexion, en ligne, courses qui sonnent, étapes, code, hors connexion chiffré, GPS économe ; ✅ chemin parcouru sur le web ; ⬜ publication Google Play (test interne, après configuration) ; ⬜ écran opérateur ; ⬜ partenaires de flotte ; ⬜ application client (Expo).
   - ⬜ Lot 4 — argent : Mobile Money, reversements du soir, grand livre, primes pluie.
   - ⬜ Lot 5 — cartes OpenStreetMap hébergées (Valhalla, tuiles), PostGIS + TimescaleDB pour les tracés.
   - ⬜ Lot 6 — confiance : plafond de liquide par livreur, retenue sur gains, niveaux de confiance, stock confié au livreur.
   - ⬜ Lot 7 — API publique (clés, webhooks, bac à sable, developers.izimboa.com), modules WooCommerce, PrestaShop, Shopify.
6. 🟡 **Izimboa Course** (décision 83) — ✅ trajets, location, chauffeurs vérifiés, administration, applications ; ⬜ tarifs moto et voiture, part du chauffeur ; ⬜ premières voitures du partenaire.
7. 🟡 **Manger** (décision 89) : ✅ restaurants, carte, commandes en direct, livraison, administration ; ⬜ commission et premiers restaurants ; ⬜ options de plat, paiement mobile, alerte WhatsApp au restaurant.
8. ⬜ **Izimboa Go** : moteur de procédures paramétrables.
9. ⬜ **Izimboa Fly** : site de billetterie en partenariat IATA.
10. ⬜ **Izimboa Buy** : portail web d'achat à l'international.
11. ⬜ **SaaS de gestion commerciale** (nom à définir) : après Delivery, sur lequel il s'appuie.
12. ⬜ Migration progressive vers AWS.

Délai visé pour une première version visible : 2 à 3 mois.
