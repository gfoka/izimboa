import type { Metadata } from "next";
import Link from "next/link";
import { AppShell } from "@/components/AppShell";

export const metadata: Metadata = {
  title: "API de livraison Izimboa : branchez votre site | Développeurs",
  description:
    "Branchez votre boutique en ligne sur Izimboa Delivery : calcul du prix, création des livraisons avec paiement à la livraison, suivi et notifications automatiques à Douala et Yaoundé.",
  alternates: { canonical: "https://delivery.izimboa.com/developpeurs/" },
};

const API = "https://api.izimboa.com";

function Code({ children, label }: { children: string; label?: string }) {
  return (
    <figure className="code-figure">
      {label && <figcaption className="code-label">{label}</figcaption>}
      <pre className="code-block" tabIndex={0}><code>{children.trim()}</code></pre>
    </figure>
  );
}

const STATUSES: [string, string, string][] = [
  ["CREATED", "delivery.created", "Livraison enregistrée, recherche d'un livreur."],
  ["ASSIGNED", "delivery.assigned", "Un livreur a accepté la course."],
  ["PICKED_UP", "delivery.picked_up", "Colis ramassé chez vous."],
  ["IN_TRANSIT", "delivery.in_transit", "Le livreur est en route vers votre client."],
  ["DELIVERED", "delivery.delivered", "Colis remis (avec le code du destinataire), argent encaissé s'il y en a."],
  ["FAILED", "delivery.failed", "Remise impossible (client absent…) : nouvelle tentative ou retour."],
  ["RETURNED", "delivery.returned", "Colis rapporté au point de ramassage."],
  ["CANCELLED", "delivery.cancelled", "Livraison annulée."],
];

export default function DevelopersPage() {
  return (
    <AppShell>
      <div className="container page docs">
        <header className="docs-hero">
          <p className="eyebrow">Développeurs · API Izimboa Delivery</p>
          <h1>Branchez votre site sur Izimboa Delivery</h1>
          <p className="docs-lead">
            Votre boutique en ligne commande ses livraisons toute seule : quand un client achète, votre site demande le
            prix, crée la livraison avec le montant à encaisser, puis reçoit chaque étape jusqu&apos;à la remise. Une
            API REST simple (JSON sur HTTPS), utilisable depuis n&apos;importe quel langage ou plateforme.
          </p>
          <div className="actions-row">
            <Link href="/developpeurs/cles/" className="btn btn-sun">Créer ma clé d&apos;API</Link>
            <a href="#demarrer" className="btn btn-outline">Voir comment démarrer</a>
          </div>
        </header>

        <nav className="docs-toc card" aria-label="Sommaire">
          <p className="card-title">Sommaire</p>
          <ol>
            <li><a href="#demarrer">Démarrer en 4 étapes</a></li>
            <li><a href="#cle">Votre clé d&apos;API</a></li>
            <li><a href="#prix">Calculer le prix</a></li>
            <li><a href="#creer">Créer une livraison</a></li>
            <li><a href="#suivre">Suivre et annuler</a></li>
            <li><a href="#notifications">Notifications automatiques</a></li>
            <li><a href="#etapes">Étapes d&apos;une livraison</a></li>
            <li><a href="#erreurs">Erreurs et limites</a></li>
          </ol>
        </nav>

        <section id="demarrer" className="docs-section">
          <h2>Démarrer en 4 étapes</h2>
          <ol className="docs-steps">
            <li><strong>Créez votre compte vendeur</strong> sur <Link href="/">delivery.izimboa.com</Link> (code reçu sur WhatsApp ou par e-mail).</li>
            <li><strong>Créez une clé d&apos;API</strong> dans <Link href="/developpeurs/cles/">Développeurs → Mes clés</Link>, et gardez-la sur votre serveur.</li>
            <li><strong>Envoyez vos livraisons</strong> avec <code>POST /v1/delivery/deliveries</code> quand un client commande.</li>
            <li><strong>Recevez chaque étape</strong> sur l&apos;adresse de votre site (notifications automatiques), ou lisez-la avec <code>GET</code>.</li>
          </ol>
          <p className="muted">
            Adresse de l&apos;API : <code>{API}</code>. Montants en francs CFA (XAF), entiers. Dates au format ISO 8601 (UTC).
            Livraisons à l&apos;intérieur de Douala et de Yaoundé.
          </p>
        </section>

        <section id="cle" className="docs-section">
          <h2>Votre clé d&apos;API</h2>
          <p>
            Chaque appel porte votre clé dans l&apos;en-tête <code>Authorization</code>. La clé agit en votre nom : les
            livraisons créées apparaissent dans votre espace vendeur, comme celles que vous saisissez à la main.
          </p>
          <Code label="En-tête à envoyer">{`Authorization: Bearer izb_live_XXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX`}</Code>
          <div className="alert alert-warn">
            Gardez la clé secrète : utilisez-la seulement depuis votre serveur, jamais dans le code d&apos;une page web ou d&apos;une
            application mobile. Si elle a fuité, supprimez-la dans votre espace et créez-en une autre : l&apos;ancienne cesse
            de marcher immédiatement.
          </div>
          <p className="muted">
            Une clé ouvre seulement les livraisons : prix, création, lecture et annulation de vos propres livraisons,
            recherche de lieux. Elle ne donne accès ni à votre compte, ni à d&apos;autres clés.
          </p>
        </section>

        <section id="prix" className="docs-section">
          <h2>Calculer le prix</h2>
          <p>Montrez le prix de la livraison à votre client avant qu&apos;il paie. Le prix dépend de la distance par la route entre le ramassage et le client.</p>
          <Code label="Requête">{`
curl -X POST ${API}/v1/delivery/quotes \\
  -H "Authorization: Bearer $IZIMBOA_KEY" \\
  -H "Content-Type: application/json" \\
  -d '{
    "pickup":  { "lat": 4.0511, "lng": 9.7679 },
    "dropoff": { "lat": 4.0880, "lng": 9.7500 },
    "express": false,
    "codAmount": 15000
  }'`}</Code>
          <Code label="Réponse">{`
{
  "currency": "XAF",
  "distanceKm": 6.1,
  "onRequest": false,
  "basePrice": 1500,
  "expressSurcharge": 0,
  "codCommission": 225,
  "total": 1725
}`}</Code>
          <p className="muted">
            Grille actuelle : jusqu&apos;à 3 km 1 000 FCFA, jusqu&apos;à 7 km 1 500, jusqu&apos;à 12 km 2 000, express + 500.
            Commission de 1,5 % sur le montant encaissé chez votre client. <code>onRequest: true</code> : trajet trop long, prix sur devis.
          </p>
        </section>

        <section id="creer" className="docs-section">
          <h2>Créer une livraison</h2>
          <p>
            Envoyez le numéro de commande de votre site dans <code>Idempotency-Key</code> : si votre serveur renvoie la même
            demande (coupure réseau, nouvel essai), Izimboa ne crée pas de doublon et renvoie la livraison déjà créée.
          </p>
          <Code label="Requête">{`
curl -X POST ${API}/v1/delivery/deliveries \\
  -H "Authorization: Bearer $IZIMBOA_KEY" \\
  -H "Content-Type: application/json" \\
  -H "Idempotency-Key: commande-1042" \\
  -d '{
    "pickup": { "lat": 4.0511, "lng": 9.7679 },
    "pickupAddress": "Boutique Rue Joss, Akwa",
    "pickupPhone": "+237 6 99 00 00 01",
    "dropoff": { "lat": 4.0880, "lng": 9.7500 },
    "dropoffAddress": "Bonamoussadi, carrefour Kotto",
    "dropoffLandmark": "Derrière la boulangerie",
    "recipientName": "Awa Ngo",
    "recipientPhone": "+237 6 99 00 00 02",
    "packageDescription": "Chaussures (commande 1042)",
    "express": false,
    "codAmount": 15000
  }'`}</Code>
          <div className="table-wrap">
            <table className="docs-table">
              <thead><tr><th>Champ</th><th>Obligatoire</th><th>Description</th></tr></thead>
              <tbody>
                <tr><td><code>pickup</code></td><td>oui</td><td>Point de ramassage <code>{"{ lat, lng }"}</code>.</td></tr>
                <tr><td><code>pickupAddress</code></td><td>oui</td><td>Adresse lisible du ramassage (300 caractères au plus).</td></tr>
                <tr><td><code>pickupLandmark</code></td><td>non</td><td>Repère pour le livreur.</td></tr>
                <tr><td><code>pickupPhone</code></td><td>oui</td><td>Numéro que le livreur appelle au ramassage.</td></tr>
                <tr><td><code>dropoff</code></td><td>oui</td><td>Point de livraison <code>{"{ lat, lng }"}</code>.</td></tr>
                <tr><td><code>dropoffAddress</code></td><td>oui</td><td>Adresse lisible de livraison.</td></tr>
                <tr><td><code>dropoffLandmark</code></td><td>non</td><td>Repère (« face à la pharmacie »…).</td></tr>
                <tr><td><code>recipientName</code></td><td>oui</td><td>Nom de votre client.</td></tr>
                <tr><td><code>recipientPhone</code></td><td>oui</td><td>Numéro de votre client : il reçoit le lien de suivi sur WhatsApp.</td></tr>
                <tr><td><code>packageDescription</code></td><td>non</td><td>Contenu du colis (200 caractères au plus).</td></tr>
                <tr><td><code>express</code></td><td>non</td><td><code>true</code> pour une course express (+ 500 FCFA).</td></tr>
                <tr><td><code>codAmount</code></td><td>non</td><td>Montant à encaisser chez votre client, en FCFA (0 si déjà payé).</td></tr>
                <tr><td><code>dropoffByClient</code></td><td>non</td><td><code>true</code> si vous ne connaissez que le quartier : votre client indique le lieu exact depuis son lien de suivi.</td></tr>
              </tbody>
            </table>
          </div>
          <p>
            Réponse <code>201 Created</code> : la livraison avec son <code>id</code>, sa <code>reference</code> (ex. IZ-7K3P9Q),
            son <code>status</code>, le détail du prix (<code>pricing</code>, dont <code>sellerPayout</code> : ce qui vous revient),
            le <code>trackingUrl</code> à partager et le <code>handoverCode</code>. Votre client reçoit aussi le lien de suivi sur WhatsApp.
          </p>
          <p className="muted">
            Pas de coordonnées GPS ? Cherchez le lieu avec <code>GET /v1/delivery/places?q=Bonamoussadi</code> (quartiers, carrefours,
            commerces de Douala et Yaoundé), ou envoyez <code>dropoffByClient: true</code> avec le centre du quartier.
          </p>
        </section>

        <section id="suivre" className="docs-section">
          <h2>Suivre et annuler</h2>
          <Code>{`
# Une livraison
curl ${API}/v1/delivery/deliveries/{id} -H "Authorization: Bearer $IZIMBOA_KEY"

# Vos livraisons (filtre facultatif : ?status=IN_TRANSIT)
curl ${API}/v1/delivery/deliveries -H "Authorization: Bearer $IZIMBOA_KEY"

# Annuler (gratuit avant le ramassage)
curl -X POST ${API}/v1/delivery/deliveries/{id}/cancel \\
  -H "Authorization: Bearer $IZIMBOA_KEY" -H "Content-Type: application/json" \\
  -d '{ "reason": "Commande annulée par le client" }'`}</Code>
        </section>

        <section id="notifications" className="docs-section">
          <h2>Notifications automatiques</h2>
          <p>
            Indiquez dans <Link href="/developpeurs/cles/">votre espace</Link> l&apos;adresse HTTPS de votre site qui recevra les
            notifications. À chaque étape de chacune de vos livraisons, Izimboa y envoie un <code>POST</code> en JSON :
          </p>
          <Code label="Corps reçu par votre site">{`
{
  "id": "evt_4821",
  "type": "delivery.delivered",
  "createdAt": "2026-12-07T14:32:05Z",
  "data": {
    "deliveryId": "5b0d2c9e-…",
    "reference": "IZ-7K3P9Q",
    "status": "DELIVERED",
    "occurredAt": "2026-12-07T14:32:04Z",
    "note": null,
    "trackingUrl": "https://delivery.izimboa.com/suivi/…",
    "codAmount": 15000,
    "totalFee": 1725
  }
}`}</Code>
          <p>
            Répondez par un code <code>2xx</code> en moins de 10 secondes. Sinon, Izimboa réessaie jusqu&apos;à 8 fois
            (après 1 min, 5 min, 15 min, 1 h, 3 h, 6 h, 12 h). Une même notification peut arriver deux fois : utilisez
            <code> id</code> pour ignorer les doublons. Pour le détail complet, relisez la livraison avec <code>GET</code>.
          </p>
          <h3>Vérifier qu&apos;une notification vient bien d&apos;Izimboa</h3>
          <p>
            Chaque envoi porte l&apos;en-tête <code>Izimboa-Signature: t=1765118000,v1=…</code>. <code>v1</code> est le
            HMAC-SHA256, en hexadécimal, de <code>t + &quot;.&quot; + corps brut</code>, calculé avec votre secret
            (<code>whsec_…</code>, visible dans votre espace). Refusez une notification dont la signature ne correspond pas,
            ou dont <code>t</code> date de plus de 5 minutes.
          </p>
          <Code label="Node.js (Express)">{`
const crypto = require("crypto");

app.post("/izimboa", express.raw({ type: "application/json" }), (req, res) => {
  const header = req.get("Izimboa-Signature") || "";
  const t = (header.match(/t=(\\d+)/) || [])[1];
  const v1 = (header.match(/v1=([0-9a-f]+)/) || [])[1] || "";
  const expected = crypto.createHmac("sha256", process.env.IZIMBOA_WEBHOOK_SECRET)
    .update(t + "." + req.body).digest("hex");
  const fresh = Math.abs(Date.now() / 1000 - Number(t)) < 300;
  if (!fresh || v1.length !== expected.length ||
      !crypto.timingSafeEqual(Buffer.from(v1), Buffer.from(expected))) {
    return res.status(400).send("signature invalide");
  }
  const event = JSON.parse(req.body);
  // event.type, event.data.reference, event.data.status…
  res.sendStatus(200);
});`}</Code>
          <Code label="PHP">{`
$body = file_get_contents('php://input');
preg_match('/t=(\\d+),v1=([0-9a-f]+)/', $_SERVER['HTTP_IZIMBOA_SIGNATURE'] ?? '', $m);
$expected = hash_hmac('sha256', $m[1] . '.' . $body, getenv('IZIMBOA_WEBHOOK_SECRET'));
if (!$m || abs(time() - (int) $m[1]) > 300 || !hash_equals($expected, $m[2])) {
    http_response_code(400); exit('signature invalide');
}
$event = json_decode($body, true);
http_response_code(200);`}</Code>
          <p className="muted">Le bouton « Envoyer un test » de votre espace envoie une notification <code>ping</code> pour vérifier votre installation.</p>
        </section>

        <section id="etapes" className="docs-section">
          <h2>Étapes d&apos;une livraison</h2>
          <div className="table-wrap">
            <table className="docs-table">
              <thead><tr><th><code>status</code></th><th>Notification</th><th>Signification</th></tr></thead>
              <tbody>
                {STATUSES.map(([s, t, d]) => (
                  <tr key={s}><td><code>{s}</code></td><td><code>{t}</code></td><td>{d}</td></tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>

        <section id="erreurs" className="docs-section">
          <h2>Erreurs et limites</h2>
          <p>
            Les erreurs suivent le format standard « Problem Details » : un <code>code</code> stable à tester dans votre
            programme, et un message <code>detail</code> en français à afficher.
          </p>
          <Code>{`
{
  "type": "https://api.izimboa.com/problems/outside-service-area",
  "status": 422,
  "code": "outside-service-area",
  "detail": "Adresse hors de la zone desservie (Douala)."
}`}</Code>
          <div className="table-wrap">
            <table className="docs-table">
              <thead><tr><th>Code HTTP</th><th>Quand</th></tr></thead>
              <tbody>
                <tr><td>400 / 422</td><td>Champ manquant ou invalide, adresse hors zone.</td></tr>
                <tr><td>401</td><td>Clé absente, inconnue ou supprimée (<code>invalid-api-key</code>).</td></tr>
                <tr><td>403</td><td>Route non ouverte aux clés d&apos;API.</td></tr>
                <tr><td>404</td><td>Livraison introuvable (ou d&apos;un autre vendeur).</td></tr>
                <tr><td>409</td><td>Action impossible à cette étape (ex. annuler un colis déjà remis).</td></tr>
                <tr><td>429</td><td>Plus de 120 appels par minute avec la même clé : attendez <code>Retry-After</code> secondes.</td></tr>
              </tbody>
            </table>
          </div>
          <p className="muted">
            Description technique complète (OpenAPI) : <a href={`${API}/v3/api-docs`}>{API}/v3/api-docs</a>.
            Une question pour brancher votre site ? Écrivez à <a href="mailto:contact@izimboa.com">contact@izimboa.com</a> ou
            appelez ou écrivez sur WhatsApp au +237 6 72 76 99 08.
          </p>
        </section>

        <div className="docs-cta card">
          <h2>Prêt à brancher votre boutique ?</h2>
          <p className="muted">Créez votre clé en une minute depuis votre espace vendeur.</p>
          <Link href="/developpeurs/cles/" className="btn btn-sun">Créer ma clé d&apos;API</Link>
        </div>
      </div>
    </AppShell>
  );
}
