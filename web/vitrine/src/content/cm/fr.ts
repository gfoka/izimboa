import { COURSE_OPEN } from "@/config/site";
import type { Dict } from "../types";
import { COURSE } from "./course";
import { EAT } from "./eat";

/** Contenus Cameroun — français. */
const fr: Dict = {
  langName: "Français",
  common: {
    skipToContent: "Aller au contenu",
    menu: "Menu",
    services: "Services",
    about: "À propos",
    contact: "Contact",
    otherLanguage: "English",
    comingSoon: "Bientôt disponible",
    discover: "Découvrir",
    home: "Accueil",
    photoBy: "Photo :",
    onUnsplash: "sur Unsplash",
    otherServices: "Les autres services Izimboa",
    countriesTitle: "Nos pays",
    openLabel: "Ouvert",
    soonLabel: "Bientôt",
    footerTagline: `Livraison de colis${COURSE_OPEN ? ", courses et location de voiture" : " à Douala et Yaoundé"}. Né au Cameroun, pensé pour l'Afrique centrale.`,
    footerCompany: "Entreprise",
    legal: "Mentions légales",
    privacy: "Confidentialité",
    sellerSpace: "Espace vendeur",
    rights: "Tous droits réservés.",
    phoneLabel: "Téléphone",
    developers: "Développeurs (API)",
  },
  home: {
    meta: {
      title: `Izimboa : livraison de colis${COURSE_OPEN ? ", courses et location de voiture" : ""} au Cameroun`,
      description:
        COURSE_OPEN
          ? "Livraison de colis suivie en direct et location de voiture avec ou sans chauffeur à Douala et Yaoundé. Bientôt : courses en moto ou en voiture."
          : "Livraison de colis à Douala et Yaoundé pour les vendeurs et les entreprises : prix affiché avant de commander, livreur suivi en direct et paiement à la livraison.",
    },
    eyebrow: "Cameroun · Afrique centrale",
    h1: "Le mouvement, en toute confiance.",
    lead:
      `Vos colis${COURSE_OPEN ? " et vos déplacements" : " et ceux de vos clients"} : Izimboa s'occupe du trajet et vous tient informé à chaque étape. Né au Cameroun, pensé pour toute l'Afrique centrale.`,
    primary: "Découvrir nos services",
    secondary: "Nous contacter",
    servicesTitle: COURSE_OPEN ? "Nos services, une même exigence" : "Que voulez-vous faire avec Izimboa ?",
    servicesLead: COURSE_OPEN
      ? "Chaque service Izimboa répond à un besoin concret de déplacement, de personnes comme de marchandises."
      : "Envoyez vos colis à Douala et Yaoundé, ou gagnez votre vie en les livrant.",
    pillarsTitle: "Pourquoi Izimboa",
    pillarsLead: "Nous ne vendons pas seulement un trajet : nous vendons la tranquillité d'esprit.",
    pillars: [
      {
        title: "Un suivi à chaque étape",
        text: "Colis suivi en direct, étapes claires, notifications à chaque avancée : vous savez toujours où vous en êtes.",
      },
      {
        title: "Des paiements simples et traçables",
        text: "Orange Money, MTN Mobile Money ou paiement à la livraison. Chaque franc est enregistré et vous recevez un reçu.",
      },
      {
        title: "Une équipe proche de vous",
        text: "Un service client local, joignable sur WhatsApp, qui connaît vos quartiers et parle votre langue, en français comme en anglais.",
      },
    ],
    accountTitle: COURSE_OPEN ? "Un seul compte pour tous les services" : "Un seul compte pour toutes vos livraisons",
    accountText:
      COURSE_OPEN
        ? "Créez votre compte Izimboa une fois et utilisez-le partout : pour envoyer un colis, louer une voiture ou commander un trajet dès l'ouverture du service."
        : "Créez votre compte Izimboa une fois : commandez vos livraisons, suivez-les en direct et retrouvez tout votre historique.",
    accountPoints: [
      "Connexion par WhatsApp, SMS ou Google",
      "Vos paiements et reçus au même endroit",
      "Vos documents protégés et chiffrés",
    ],
    regionTitle: "Né au Cameroun, ouvert sur l'Afrique centrale",
    regionText:
      "Nous démarrons au Cameroun, à Douala et Yaoundé, puis nous ouvrirons les pays voisins de la zone CEMAC un par un, avec des services adaptés à chacun.",
    ctaTitle: "Izimboa Delivery est ouvert",
    ctaText: "Vendeurs et entreprises de Douala et Yaoundé : créez votre compte et faites livrer vos colis dès aujourd'hui.",
    ctaButton: "Offre entreprise",
    ctaApp: "Créer mon compte vendeur",
  },
  products: {
    delivery: {
      name: "Izimboa Delivery",
      navLabel: "Livraison de colis",
      cardText: "Livraison de colis à Douala et Yaoundé, suivie en direct, avec paiement à la livraison reversé aux vendeurs le jour même.",
      meta: {
        title: "Livraison de colis à Douala et Yaoundé, rapide et suivie | Izimboa Delivery",
        description:
          "Livraison de colis pour les vendeurs et les entreprises à Douala et Yaoundé : prix affiché avant de commander dès 1 000 FCFA, livreur suivi en direct, code de remise et paiement à la livraison reversé le jour même.",
      },
      h1: "Livraison de colis à Douala et Yaoundé, rapide et suivie",
      intro:
        "Créez votre compte vendeur, indiquez le départ et l'arrivée, voyez le prix tout de suite. Le livreur Izimboa le plus proche vient chercher le colis, votre client le suit en direct et nous vous reversons l'argent encaissé le jour même.",
      status: "Ouvert à Douala et Yaoundé",
      photo: "customer",
      stepsTitle: "Comment ça marche",
      steps: [
        { title: "Créez votre compte vendeur", text: "Gratuit, en deux minutes, avec un code reçu sur WhatsApp ou votre e-mail. Aucun abonnement : vous payez seulement les livraisons." },
        { title: "Commandez une livraison", text: "Placez le départ et l'arrivée sur la carte, ajoutez un repère du quartier. Le prix s'affiche avant de valider." },
        { title: "Un livreur arrive", text: "Le livreur Izimboa disponible le plus proche accepte la livraison. Vous le voyez venir sur la carte." },
        { title: "Votre client suit, vous êtes payé", text: "Votre client reçoit un lien de suivi par WhatsApp et un code de remise. L'argent encaissé vous est reversé le jour même." },
      ],
      featuresTitle: "Pensé pour les vendeurs et les entreprises",
      features: [
        { title: "Des prix clairs, dans la ville", text: "1 000 FCFA jusqu'à 3 km, 1 500 FCFA jusqu'à 7 km, 2 000 FCFA jusqu'à 12 km. Livraison express : + 500 FCFA. Au-delà, sur devis." },
        { title: "Paiement à la livraison reversé le jour même", text: "Vous vendez sur WhatsApp, Facebook, Instagram ou en boutique ? Le livreur encaisse, Izimboa vous reverse votre argent le jour même." },
        { title: "Suivi en direct et preuve de remise", text: "Vous et votre client voyez la moto sur la carte. La remise est validée par le code du client : vous avez la preuve de livraison." },
        { title: "Des adresses qui fonctionnent", text: "Même sans nom de rue, l'épingle sur la carte et le repère du quartier permettent au livreur de trouver sans appeler dix fois." },
      ],
      faqTitle: "Questions fréquentes sur la livraison",
      faq: [
        { q: "Dans quelles villes livrez-vous ?", a: "À Douala (Bonabéri compris) et à Yaoundé, à l'intérieur de chaque ville. D'autres villes du Cameroun, puis les pays voisins, ouvriront progressivement." },
        { q: "Combien coûte une livraison ?", a: "Le prix dépend de la distance par la route : 1 000 FCFA jusqu'à 3 km, 1 500 FCFA jusqu'à 7 km, 2 000 FCFA jusqu'à 12 km, + 500 FCFA pour une livraison express. Il s'affiche avant que vous confirmiez." },
        { q: "Comment fonctionne le paiement à la livraison ?", a: "Le livreur encaisse le montant de l'article auprès de votre client au moment de la remise. Izimboa vous reverse cet argent le jour même." },
        { q: "Puis-je brancher ma boutique en ligne sur Izimboa ?", a: "Oui. Avec l'API Izimboa Delivery, votre site (WooCommerce, Shopify, site sur mesure, application) calcule le prix, crée la livraison avec le montant à encaisser et reçoit chaque étape automatiquement. Créez votre clé d'API depuis votre espace vendeur : la documentation est sur delivery.izimboa.com/developpeurs." },
        { q: "J'envoie beaucoup de colis : avez-vous une offre entreprise ?", a: "Oui. Remplissez le formulaire « Entreprises » de cette page : nous vous rappelons sous un jour ouvré avec une offre adaptée à votre volume." },
        { q: "Mon adresse n'a pas de nom de rue, est-ce un problème ?", a: "Non. Vous placez une épingle sur la carte et ajoutez un repère simple. C'est exactement pour cela que nous l'avons prévu." },
        { q: "Que se passe-t-il en cas de problème avec un colis ?", a: "Chaque étape est enregistrée, du ramassage à la remise, avec le trajet du livreur. Notre service client étudie chaque réclamation à partir de cet historique." },
      ],
      cta: {
        title: "Prêt à livrer avec Izimboa ?",
        text: "Créez votre compte vendeur gratuitement et commandez votre première livraison aujourd'hui.",
        button: "Créer mon compte vendeur",
        subject: "Izimboa Delivery - vendeur partenaire",
      },
      app: { button: "Créer mon compte vendeur", team: "Offre entreprise" },
      sibling: {
        product: "course",
        title: "Vous voulez vous déplacer, pas envoyer un colis ?",
        text: "Izimboa Delivery transporte vos colis. Pour vous déplacer en moto ou en voiture, ou louer une voiture, c'est Izimboa Course.",
        button: "Voir Izimboa Course",
      },
      join: {
        title: "Rejoignez Izimboa Delivery",
        lead: "Deux façons de travailler avec nous, et chacun crée son compte seul, en quelques minutes.",
        heroCourier: "Devenir livreur",
        businessLink: "Entreprise avec beaucoup de colis ? Demandez une offre sur mesure",
        cards: [
          {
            target: "app",
            title: "J'ai des colis à envoyer",
            text: "Vendeur sur WhatsApp, Facebook ou Instagram, boutique, restaurant, entreprise : créez votre compte et commandez votre première livraison aujourd'hui.",
            points: ["Inscription gratuite, sans abonnement", "Connexion par un code reçu sur WhatsApp", "Prix affiché avant de commander"],
            button: "Créer mon compte vendeur",
          },
          {
            target: "courier",
            title: "Je veux devenir livreur",
            text: "Vous avez une moto et un smartphone Android ? Recevez des livraisons près de vous, quand vous le voulez, et gardez 65 % de chaque livraison.",
            points: ["Inscription gratuite dans l'application", "Vous choisissez vos heures", "Votre gain s'affiche avant d'accepter"],
            button: "Devenir livreur",
          },
        ],
      },
      api: {
        title: "Branchez votre site sur Izimboa Delivery",
        lead: "Vous vendez sur votre propre site ou application ? Connectez-le directement à notre service de livraison : chaque commande devient une livraison, sans rien ressaisir.",
        points: [
          "Le prix de la livraison calculé et affiché à votre client avant qu'il paie",
          "La livraison créée automatiquement, avec le montant à encaisser",
          "Chaque étape envoyée à votre site : livreur trouvé, en route, livré",
          "Une clé d'API créée en une minute depuis votre espace vendeur",
        ],
        button: "Lire la documentation de l'API",
        secondary: "Créer ma clé d'API",
        sampleLabel: "Exemple : créer une livraison depuis votre site",
      },
      business: {
        title: "Entreprises : parlons de vos livraisons",
        lead: "Boutique en ligne, restaurant, pharmacie, grossiste… Laissez vos coordonnées : nous vous rappelons sous un jour ouvré avec une offre adaptée à votre volume.",
        points: [
          "Un interlocuteur dédié pour votre compte",
          "Tarifs dégressifs selon votre volume mensuel",
          "Paiement à la livraison reversé le jour même",
          "Douala et Yaoundé, suivi en direct pour vos clients",
        ],
        company: "Nom de l'entreprise",
        contactName: "Votre nom",
        phone: "Téléphone",
        phoneHint: "De préférence votre numéro WhatsApp.",
        email: "E-mail",
        emailHint: "Pour recevoir la confirmation de votre demande.",
        city: "Ville",
        cities: ["Douala", "Yaoundé", "Autre ville"],
        activity: "Activité",
        activityPlaceholder: "Ex. vente de vêtements sur Instagram",
        volume: "Colis par mois",
        volumes: [
          { value: "1-20", label: "Moins de 20" },
          { value: "20-100", label: "20 à 100" },
          { value: "100-500", label: "100 à 500" },
          { value: "500+", label: "Plus de 500" },
        ],
        message: "Votre besoin",
        optional: "(facultatif)",
        submit: "Envoyer ma demande",
        sending: "Envoi en cours…",
        success: "Merci ! Votre demande est bien reçue. Notre équipe vous rappelle sous un jour ouvré.",
        successAgain: "Envoyer une autre demande",
        error: "L'envoi n'a pas abouti. Vérifiez votre connexion et réessayez, ou écrivez-nous à {email}.",
        consent: "Nous utilisons ces informations uniquement pour vous recontacter.",
        privacyLink: "Politique de confidentialité",
      },
    },
    course: COURSE.fr,
    eat: EAT.fr,
    go: {
      name: "Izimboa Go",
      navLabel: "Accompagnement immigration",
      cardText: "Études, travail ou installation au Canada, en Allemagne, en France ou en Belgique : trouvez la voie adaptée à votre profil, partout au Cameroun.",
      meta: {
        title: "Immigration depuis le Cameroun : Canada, Allemagne, France",
        description:
          "Étudier ou travailler à l'étranger depuis le Cameroun : évaluez votre profil et comparez les voies vers le Canada, l'Allemagne, la France et la Belgique.",
      },
      h1: "Votre projet d'études ou de travail à l'étranger commence ici",
      intro:
        "Vous vivez au Cameroun, à Douala, Yaoundé ou dans une autre ville ? Évaluez votre profil et découvrez les voies possibles vers votre destination, les principales conditions à remplir et les coûts à anticiper avant de vous engager.",
      heroPoints: ["Canada, Allemagne, France, Belgique", "Études, travail, formation en alternance, installation", "Informations vérifiées sur les sites officiels, frais en FCFA"],
      status: "Évaluation gratuite de votre profil, partout au Cameroun",
      photo: "passport",
      stepsTitle: "Comment nous vous accompagnons",
      steps: [
        { title: "Évaluez votre profil", text: "Quelques questions sur votre projet, vos diplômes, vos langues, votre budget et votre famille : vous obtenez des pistes à étudier et les points d'attention." },
        { title: "Échangez avec un conseiller", text: "Par téléphone ou WhatsApp, sans engagement, pour vérifier votre profil et choisir les pistes à approfondir." },
        { title: "Préparez votre dossier étape par étape", text: "Liste des documents, traductions, calendrier : chaque étape est claire. Les frais officiels sont payés directement aux autorités ou à leurs prestataires ; le prix d'un éventuel accompagnement est annoncé avant tout engagement." },
        { title: "Préparez vos rendez-vous", text: "Rendez-vous au centre de visa ou à l'ambassade, biométrie, parfois examen de langue : nous vous aidons à planifier ces déplacements pour limiter les allers-retours." },
      ],
      featuresTitle: "Un accompagnement honnête et transparent",
      features: [
        { title: "Plusieurs pays, une seule question : quelle voie pour vous ?", text: "Nous comparons les programmes de plusieurs destinations pour trouver ceux qui correspondent à votre profil et à votre budget." },
        { title: "Des informations vérifiées et datées", text: "Chaque programme est vérifié sur les sites officiels, avec ses sources et sa date de vérification. Les règles changent souvent : nous les mettons à jour." },
        { title: "Partout au Cameroun", text: "Bafoussam, Garoua, Bertoua, Kribi, Buea… Une grande partie de la préparation se fait à distance." },
        { title: "Des frais distingués clairement", text: "Frais officiels, frais de prestataires (centres de visa) et ressources à justifier sont présentés séparément, en FCFA. Aucun frais caché." },
      ],
      faqTitle: "Questions fréquentes sur l'accompagnement",
      faq: [
        { q: "Qui décide de mon visa ?", a: "Les autorités du pays de destination, et l'établissement pour une admission. Notre rôle : vous aider à choisir la bonne voie et à présenter un dossier complet et soigné, dans les délais." },
        { q: "Pour quelles destinations ?", a: "Le Canada, l'Allemagne, la France et la Belgique, pour les études, le travail, la formation en alternance et l'installation durable. D'autres destinations suivront." },
        { q: "Je n'habite ni à Douala ni à Yaoundé, est-ce possible ?", a: "Oui. Une grande partie de la préparation se fait à distance, par téléphone et WhatsApp. Certaines étapes demandent un déplacement (rendez-vous au centre de visa ou à l'ambassade, biométrie, parfois un examen de langue) : nous vous aidons à les planifier." },
        { q: "Combien coûte l'accompagnement ?", a: "Les fiches et le test d'éligibilité sont gratuits. Les frais officiels (visa, biométrie, etc.) sont payés directement aux autorités ou à leurs prestataires. Si vous choisissez un accompagnement, son prix vous est annoncé avant tout engagement." },
      ],
      cta: {
        title: "Vous préparez un départ ?",
        text: "Évaluez votre profil : en deux minutes, vous saurez quelles pistes étudier et quels points vérifier.",
        button: "Évaluer gratuitement mon profil",
        subject: "Izimboa Go - demande d'information",
      },
      testAnchor: true,
      heroSecondary: { label: "Découvrir les destinations", href: "#programmes" },
    },
    fly: {
      name: "Izimboa Fly",
      navLabel: "Billets d'avion",
      cardText: "Réservez vos billets d'avion au départ du Cameroun et payez par Mobile Money.",
      meta: {
        title: "Billets d'avion au départ de Douala et Yaoundé | Izimboa Fly",
        description:
          "Réservez vos billets d'avion au départ du Cameroun et payez par Orange Money ou MTN Mobile Money.",
      },
      h1: "Billets d'avion au départ du Cameroun, payables par Mobile Money",
      intro:
        "Trouver un vol, comparer, payer sans carte bancaire internationale : Izimboa Fly simplifie la réservation de vos billets d'avion au départ de Douala et Yaoundé.",
      status: "Bientôt disponible",
      photo: "wing",
      stepsTitle: "Comment ça marche",
      steps: [
        { title: "Indiquez votre voyage", text: "Ville de départ, destination, dates et nombre de passagers." },
        { title: "Comparez les options", text: "Horaires, escales et bagages inclus, présentés clairement." },
        { title: "Payez par Mobile Money", text: "Orange Money ou MTN Mobile Money : pas besoin de carte bancaire internationale." },
        { title: "Recevez votre billet", text: "Votre billet électronique par e-mail et sur WhatsApp." },
      ],
      featuresTitle: "Pourquoi réserver avec Izimboa Fly",
      features: [
        { title: "Le paiement que vous utilisez déjà", text: "Payez votre vol avec le Mobile Money de votre téléphone." },
        { title: "Une aide humaine", text: "Un changement, une question sur les bagages ? Une équipe vous répond." },
      ],
      faqTitle: "Questions fréquentes sur les billets",
      faq: [
        { q: "Quand le service sera-t-il disponible ?", a: "Izimboa Fly ouvrira après nos premiers services. Écrivez-nous pour être prévenu." },
        { q: "Puis-je payer sans carte bancaire ?", a: "Oui, c'est l'un des objectifs du service : payer par Orange Money ou MTN Mobile Money." },
      ],
      cta: {
        title: "Vous voyagez bientôt ?",
        text: "Écrivez-nous pour être informé de l'ouverture d'Izimboa Fly.",
        button: "Être informé du lancement",
        subject: "Izimboa Fly - information lancement",
      },
    },
    buy: {
      name: "Izimboa Buy",
      navLabel: "Achat international",
      cardText: "Achetez en France et à l'étranger : Izimboa achète pour vous et livre jusqu'à votre porte au Cameroun.",
      meta: {
        title: "Acheter en France et à l'étranger, livré au Cameroun | Izimboa Buy",
        description:
          "Vous avez trouvé un produit en France ou ailleurs ? Envoyez le lien, recevez un devis tout compris (prix, transport, douane), payez par Mobile Money : Izimboa achète pour vous et livre au Cameroun.",
      },
      h1: "Achetez en France et à l'étranger, livré au Cameroun",
      intro:
        "Livres, vêtements, pièces, électronique… Vous trouvez le produit, Izimboa l'achète pour vous, s'occupe du transport et de la douane, et le livre jusqu'à votre porte.",
      status: "Bientôt disponible",
      photo: "parcel",
      stepsTitle: "Comment ça marche",
      steps: [
        { title: "Envoyez le lien du produit", text: "Copiez le lien de la boutique en ligne où vous avez trouvé l'article." },
        { title: "Recevez un devis tout compris", text: "Prix de l'article, transport et frais de douane : un seul montant, connu à l'avance." },
        { title: "Payez par Mobile Money", text: "Orange Money ou MTN Mobile Money, sans carte bancaire internationale." },
        { title: "Izimboa achète et livre", text: "Nous passons la commande, suivons l'acheminement et livrons chez vous." },
      ],
      featuresTitle: "Acheter à l'étranger, sans les complications",
      features: [
        { title: "Un prix final, pas de surprise", text: "Le devis comprend l'article, le transport et la douane. Ce que vous payez est ce que vous payez." },
        { title: "Pas de carte bancaire internationale", text: "Vous payez en francs CFA, avec votre téléphone." },
        { title: "Livraison jusqu'à votre porte", text: "La livraison finale est assurée par Izimboa Delivery, avec suivi et preuve de remise." },
      ],
      faqTitle: "Questions fréquentes sur l'achat à l'étranger",
      faq: [
        { q: "Sur quels sites puis-je commander ?", a: "Sur la plupart des boutiques en ligne, en France pour commencer. Nous vérifions chaque demande avant d'envoyer le devis." },
        { q: "Puis-je commander des médicaments ?", a: "Les médicaments et certains produits sont soumis à des règles d'importation strictes. Nous vérifions chaque article et refusons ce qui n'est pas autorisé." },
        { q: "Quel est le délai de livraison ?", a: "Le délai estimé est indiqué dans le devis, selon le pays d'achat et le mode de transport." },
      ],
      cta: {
        title: "Un produit vous attend à l'étranger ?",
        text: "Écrivez-nous pour être informé de l'ouverture d'Izimboa Buy.",
        button: "Être informé du lancement",
        subject: "Izimboa Buy - information lancement",
      },
    },
  },
  about: {
    meta: {
      title: "À propos d'Izimboa : notre mission en Afrique centrale",
      description:
        "Izimboa est né au Cameroun pour rendre le mouvement des colis et des personnes simple, suivi et fiable, d'abord à Douala puis dans toute l'Afrique centrale.",
    },
    h1: "Rendre le mouvement simple et fiable",
    lead:
      "Envoyer un colis, se déplacer, livrer un client : au Cameroun, ces démarches demandent souvent trop d'appels, d'attente et d'incertitude. Izimboa est né pour changer cela.",
    sections: [
      {
        title: "Notre mission",
        text: "Faire circuler les colis et accompagner les personnes avec la même exigence : un prix clair, un suivi à chaque étape et une équipe qui répond.",
      },
      {
        title: "Notre vision",
        text: "Devenir la référence du mouvement en Afrique centrale. Nous commençons à Douala, puis nous ouvrirons les pays de la zone CEMAC un à un, avec des services adaptés à chacun.",
      },
      {
        title: "Notre approche",
        text: "Une même plateforme pour tous nos services : un seul compte, les paiements que vous utilisez déjà, et une technologie conçue pour fonctionner même avec une connexion faible.",
      },
    ],
    valuesTitle: "Nos valeurs",
    values: [
      { title: "Confiance", text: "Chaque colis, chaque commande et chaque franc est tracé." },
      { title: "Transparence", text: "Les prix et les étapes sont connus avant que vous vous engagiez." },
      { title: "Proximité", text: "Une équipe locale, joignable, en français et en anglais." },
    ],
  },
  contact: {
    meta: {
      title: "Contacter Izimboa au Cameroun",
      description: "Une question, un partenariat, envie de devenir livreur ? Contactez l'équipe Izimboa au Cameroun par e-mail.",
    },
    h1: "Parlons de votre projet",
    lead: "Choisissez le sujet qui vous concerne : votre message arrivera directement à la bonne personne.",
    channels: [
      { title: "Vendeurs et commerçants", text: "Faites livrer vos clients à Douala et Yaoundé, avec paiement à la livraison reversé le jour même.", subject: "Vendeur partenaire", button: "Écrire à l'équipe vendeurs" },
      { title: "Devenir livreur", text: "Vous avez une moto et vous connaissez Douala ou Yaoundé ? Rejoignez l'équipe des livreurs Izimboa.", subject: "Candidature livreur", button: "Proposer ma candidature" },
      { title: "Billets d'avion", text: "Une question sur Izimboa Fly ? Nous vous répondons.", subject: "Question billets d'avion", button: "Poser ma question" },
      { title: "Partenaires et presse", text: "Agences, entreprises, journalistes : parlons-en.", subject: "Partenariat ou presse", button: "Nous écrire" },
    ],
    directTitle: "Nous joindre directement",
    emailLabel: "E-mail",
    phoneLabel: "Téléphone",
    whatsappLabel: "WhatsApp",
    responseNote: "Nous répondons aux messages du lundi au samedi.",
  },
  legal: {
    meta: {
      title: "Mentions légales | Izimboa",
      description: "Mentions légales du site izimboa.com.",
    },
    h1: "Mentions légales",
    sections: [
      { title: "Éditeur du site", text: "Le site izimboa.com est édité par Izimboa, plateforme de services de livraison, d'immigration, de voyage et d'achat basée au Cameroun." },
      { title: "Contact", text: "contact@izimboa.com" },
      { title: "Hébergement", text: "Le site est hébergé par Cloudflare, Inc., 101 Townsend Street, San Francisco, CA 94107, États-Unis (cloudflare.com)." },
      { title: "Données personnelles", text: "Les données transmises via ce site sont utilisées uniquement pour répondre à vos demandes. Conformément à la loi camerounaise sur la protection des données personnelles, vous pouvez demander l'accès, la rectification ou la suppression de vos données en écrivant à contact@izimboa.com." },
      { title: "Crédits photos", text: "Photographies issues d'Unsplash, utilisées selon la licence Unsplash. Les auteurs sont crédités sous chaque image." },
    ],
  },
  privacy: {
    meta: {
      title: "Politique de confidentialité | Izimboa",
      description: "Comment Izimboa collecte, utilise et protège vos données : site, espace vendeur, application Izimboa (Android et iPhone) et application Izimboa Pro.",
    },
    h1: "Politique de confidentialité",
    sections: [
      { title: "Qui sommes-nous", text: "Izimboa est une plateforme de services de livraison, d'immigration, de voyage et d'achat basée au Cameroun. Cette politique s'applique au site izimboa.com, à l'espace vendeur delivery.izimboa.com à l'application « Izimboa » pour les clients (Android et iPhone) et à l'application Android « Izimboa Pro » pour les livreurs. Contact : contact@izimboa.com." },
      { title: "Données que nous collectons", text: "Compte : nom, adresse e-mail ou numéro de téléphone, et le rôle de votre compte (client, vendeur, livreur).\n\nLivraisons : adresses et points de ramassage et de remise, nom et téléphone du destinataire, statut et historique de la course.\n\nPosition dans l'application Izimboa (clients) : seulement quand vous touchez « Ma position » pour placer un lieu de ramassage ou de livraison, une seule fois ; jamais en arrière-plan.\n\nRepas : restaurant, plats commandés, message au restaurant, adresse de livraison, nom et téléphone, historique des commandes et notes données. Restaurants : nom, téléphone, adresse, carte et photos.\n\nCourse et location : lieux de départ et d'arrivée, dates et historique des trajets et des locations, nom et numéro de permis de la personne qui conduit une voiture louée sans chauffeur. Chauffeurs : photos du permis, de la carte grise, de l'assurance et du véhicule. Propriétaires d'une voiture proposée à la location : photos de la voiture, de la carte grise et de leur pièce d'identité.\n\nPosition dans l'application Izimboa Pro (livreurs) : la position GPS du téléphone, seulement lorsque le livreur est « en ligne » ou en course, y compris quand l'application est en arrière-plan. Aucune position n'est collectée lorsque le livreur est hors ligne.\n\nDiagnostic : modèle et version du système du téléphone, version de l'application et, en cas de plantage, le rapport technique de l'erreur. Ces rapports ne contiennent ni position, ni contenu personnel." },
      { title: "Pourquoi nous les utilisons", text: "Proposer une course au livreur disponible le plus proche, calculer le prix et la distance, permettre à l'expéditeur et au destinataire de suivre le colis en direct, prouver la remise (code de remise et trajet effectué), traiter les réclamations, prévenir la fraude, et corriger les erreurs de l'application. Nous ne vendons pas vos données et ne les utilisons pas pour de la publicité." },
      { title: "Partage", text: "La position du livreur et le trajet depuis le ramassage sont visibles par l'expéditeur et le destinataire de la course en cours, via le lien de suivi. Pendant un trajet en Course, le passager voit la position, le prénom, le téléphone et le véhicule de son chauffeur, et le chauffeur voit le nom et le téléphone du passager. Pour une commande de repas, le restaurant voit votre nom, votre téléphone et votre commande, et le livreur voit votre adresse et votre téléphone. Les papiers (permis, carte grise, assurance, pièce d'identité) sont vus seulement par l'équipe Izimboa. Le livreur voit les adresses et le téléphone nécessaires à la course. Nos prestataires techniques (hébergement des serveurs, authentification, fonds de carte OpenStreetMap) traitent les données uniquement pour faire fonctionner le service. Les données peuvent être communiquées aux autorités si la loi l'exige." },
      { title: "Sécurité", text: "Les échanges sont chiffrés (HTTPS). Sur le téléphone du livreur, les données en attente d'envoi sont gardées dans une base chiffrée dont la clé est protégée par le téléphone. L'accès aux données côté serveur est limité aux personnes qui en ont besoin." },
      { title: "Durée de conservation", text: "Positions détaillées des livreurs : 90 jours au plus, sauf litige en cours. Historique des livraisons : la durée exigée par les obligations comptables et légales. Rapports de diagnostic : 90 jours. Compte : tant qu'il est actif, puis supprimé dès que vous le demandez dans l'application." },
      { id: "suppression-compte", title: "Supprimer votre compte et vos données", text: "Dans l'application Izimboa : ouvrez « Compte », puis « Supprimer mon compte ». Dans Izimboa Pro : passez hors ligne, ouvrez « Mon compte », puis « Supprimer mon compte ». La suppression est immédiate et définitive.\n\nSont effacés : votre compte de connexion (il sert à tous les services Izimboa), votre nom, votre numéro, votre e-mail, vos adresses, vos documents, vos photos, vos positions, vos clés d'API et les voitures que vous proposiez. Sont gardés, sans votre nom, votre numéro ni vos adresses, pour nos obligations comptables : la référence, les dates, la distance, la ville approximative et les montants des opérations terminées.\n\nSi un envoi, un trajet ou une location est en cours, terminez-le ou annulez-le d'abord. Vous n'avez plus l'application ? Écrivez à contact@izimboa.com depuis l'adresse ou le numéro lié au compte, avec l'objet « Suppression de compte » : nous supprimons le compte sous 30 jours.\n\n« Se déconnecter » efface la session gardée sur le téléphone, sans supprimer le compte." },
      { title: "Formulaires du site", text: "Quand vous remplissez un formulaire (offre entreprise, demande de location de voiture, test d'éligibilité d'Izimboa Go), nous enregistrons les informations saisies (nom, téléphone, ville, e-mail facultatif, réponses) pour vous recontacter. Elles sont conservées 2 ans au plus sans suite donnée, et ne sont jamais vendues." },
      { title: "Mesure d'audience et cookies", text: "Nous utilisons Google Analytics uniquement si vous l'acceptez dans le bandeau affiché à votre première visite, pour savoir quelles pages sont utiles. Aucune publicité ciblée. Votre choix est gardé dans votre navigateur ; pour le modifier, effacez les données du site izimboa.com dans votre navigateur." },
      { title: "Vos droits", text: "Conformément à la législation camerounaise sur la protection des données personnelles, vous pouvez demander l'accès, la rectification, la suppression de vos données ou vous opposer à leur traitement en écrivant à contact@izimboa.com. Le livreur peut à tout moment arrêter la collecte de sa position en passant hors ligne." },
      { title: "Mineurs", text: "Les services Izimboa et les applications Izimboa et Izimboa Pro ne sont pas destinés aux personnes de moins de 18 ans." },
      { title: "Modifications", text: "Cette politique peut évoluer. La version en vigueur est toujours publiée sur cette page. Dernière mise à jour : 1er janvier 2027." },
    ],
  },
};

export default fr;
