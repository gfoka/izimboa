import { PRODUCT_APPS, type Lang } from "@/config/site";
import type { ProductContent } from "../types";

/**
 * Izimboa Course : trajet tout de suite (moto, voiture) et location de voiture (heure, jour, mois).
 * N'annonce volontairement ni tarif, ni partenaire de flotte, ni licence : rien n'est fixé (décision 82).
 */
/** Les trajets se commandent dans l'application : « bientôt » tant qu'elle ne les propose pas au public. */
const RIDES_LIVE: boolean = PRODUCT_APPS.course.live;

export const COURSE: Record<Lang, ProductContent> = {
  fr: {
    name: "Izimboa Course",
    navLabel: "Course et location",
    cardText: RIDES_LIVE
      ? "Déplacez-vous en moto ou en voiture tout de suite, ou louez une voiture à l'heure, au jour ou au mois, avec ou sans chauffeur."
      : "Louez une voiture à l'heure, au jour ou au mois, avec ou sans chauffeur. Bientôt : trajets immédiats en moto ou en voiture.",
    meta: {
      title: "Course et location de voiture à Douala et Yaoundé | Izimboa Course",
      description:
        RIDES_LIVE
          ? "Commandez une moto ou une voiture avec un prix affiché d'avance, ou louez une voiture à Douala et Yaoundé à l'heure, au jour ou au mois, avec ou sans chauffeur."
          : "Louez une voiture à Douala et Yaoundé à l'heure, au jour ou au mois, avec ou sans chauffeur. Bientôt : courses immédiates en moto ou en voiture.",
    },
    h1: RIDES_LIVE ? "Une course tout de suite, ou une voiture pour plus longtemps" : "Louez une voiture à Douala et Yaoundé, avec ou sans chauffeur",
    intro:
      RIDES_LIVE
        ? "Un trajet en ville ? Commandez une moto ou une voiture et partez. Besoin d'une voiture plus longtemps ? Choisissez-la dans le catalogue et louez-la, avec ou sans chauffeur."
        : "Besoin d'une voiture pour quelques heures, quelques jours ou plusieurs mois ? Envoyez votre demande de location dès maintenant, avec ou sans chauffeur. Les trajets immédiats, en moto ou en voiture, arrivent bientôt dans l'application Izimboa.",
    status: RIDES_LIVE ? "Ouvert à Douala et Yaoundé" : "Demandes de location ouvertes, trajets immédiats bientôt",
    photo: "street",
    heroPoints: ["Chauffeurs et véhicules vérifiés", "Prix affiché avant de commander un trajet", "Location avec ou sans chauffeur"],
    heroPrimary: { label: "Demander une voiture", href: "#demande" },
    heroSecondary: { label: "Voir les voitures à louer", href: "#voitures" },
    offers: {
      title: "Deux façons de vous déplacer",
      lead: "Le trajet se commande et part tout de suite. La location se réserve pour une durée.",
      cards: [
        {
          title: RIDES_LIVE ? "Trajet tout de suite" : "Trajet tout de suite (bientôt)",
          text: "Pour aller d'un point à un autre en ville, en moto ou en voiture, avec un chauffeur.",
          points: ["Prix affiché avant de commander", "Chauffeur suivi en direct sur la carte", "Nom, véhicule et plaque connus d'avance"],
          button: "Comment ça marche",
          href: "#comment",
        },
        {
          title: "Location de voiture",
          text: "Pour garder une voiture quelques heures, plusieurs jours ou plusieurs mois.",
          points: ["Vous choisissez la voiture et les dates", "Avec ou sans chauffeur", "À l'heure, au jour ou au mois"],
          button: "Voir les voitures",
          href: "#voitures",
        },
      ],
    },
    rental: {
      title: "Les voitures à louer",
      lead: "Indiquez votre date et la durée, comparez les voitures et choisissez la vôtre. Chaque voiture est vérifiée par notre équipe avant d'apparaître ici.",
      filtersLabel: "Filtrer les voitures",
      driver: { label: "Chauffeur", any: "Avec ou sans chauffeur", with: "Avec chauffeur", without: "Sans chauffeur" },
      category: { label: "Type de voiture", any: "Tous les types", names: { citadine: "Citadine", berline: "Berline", suv: "SUV / 4x4", pickup: "Pick-up", van: "Minibus" } },
      seats: { label: "Places", any: "Peu importe", atLeast: "{n} places ou plus" },
      loading: "Chargement des voitures…",
      empty: "Aucune voiture ne correspond à votre recherche. Décrivez votre besoin ci-dessous : nous cherchons pour vous.",
      unavailable: "Les voitures seront bientôt affichées ici. En attendant, décrivez votre besoin ci-dessous : notre équipe vous rappelle.",
      sampleNotice: "Aperçu interne : ces voitures sont des exemples. Les vraies voitures, leurs photos et leurs prix viendront du catalogue Izimboa.",
      seatsUnit: "places",
      transmission: { manual: "Manuelle", automatic: "Automatique" },
      airConditioning: "Climatisée",
      units: { HOUR: "/ heure", DAY: "/ jour", MONTH: "/ mois" },
      priceOnRequest: "Prix sur demande",
      driverExtra: "chauffeur : + {price} FCFA",
      driverOnRequest: "chauffeur : prix sur demande",
      noLongerFree: "La voiture choisie n'est pas libre à ces dates. Choisissez-en une autre ou décrivez votre besoin.",
      choose: "Choisir cette voiture",
      chosen: "Voiture choisie",
      noPhoto: "Photo à venir",
      form: {
        title: "Votre demande de location",
        lead: "Choisissez une voiture du catalogue, ou décrivez simplement ce qu'il vous faut. Notre équipe vous rappelle pour confirmer la voiture, le prix et les conditions. Rien n'est réservé avant cet appel.",
        car: "Voiture",
        anyCar: "Je décris mon besoin",
        driver: "Chauffeur",
        withoutNote: "Sans chauffeur, le permis de la personne qui conduira sera demandé à la confirmation.",
        start: "Date de début",
        duration: "Durée",
        unit: "Unité",
        units: { HOUR: "heure(s)", DAY: "jour(s)", MONTH: "mois" },
        name: "Votre nom",
        phone: "Téléphone",
        email: "E-mail",
        city: "Ville",
        cities: ["Douala", "Yaoundé", "Autre ville"],
        message: "Votre besoin",
        messagePlaceholder: "Ex. une voiture de 7 places pour un mariage",
        optional: "(facultatif)",
        submit: "Envoyer ma demande",
        sending: "Envoi en cours…",
        success: "Merci ! Votre demande est bien reçue. Notre équipe vous rappelle pour confirmer.",
        error: "L'envoi n'a pas abouti. Vérifiez votre connexion et réessayez, ou écrivez-nous à {email}.",
        consent: "Nous utilisons ces informations uniquement pour traiter votre demande.",
        privacyLink: "Politique de confidentialité",
      },
    },
    stepsTitle: RIDES_LIVE ? "Commander un trajet" : "Bientôt : commander un trajet",
    steps: [
      { title: "Indiquez votre trajet", text: "Votre départ et votre destination, dans l'application Izimboa." },
      { title: "Choisissez moto ou voiture", text: "Le prix s'affiche avant de commander." },
      { title: "Suivez votre chauffeur", text: "Vous le voyez arriver sur la carte, avec son nom, son véhicule et sa plaque." },
      { title: "Donnez votre code et partez", text: "Le code confirme que vous montez avec le bon chauffeur." },
    ],
    partners: {
      title: "Gagnez avec Izimboa Course",
      lead: "Vous conduisez, ou votre voiture dort au garage ? Travaillons ensemble.",
      cards: [
        {
          title: "Mettre ma voiture en location",
          text: "Particulier ou professionnel, proposez votre voiture aux périodes où vous ne l'utilisez pas.",
          points: ["Vous fixez vos prix", "Vous choisissez les périodes", "Notre équipe vérifie la voiture et ses papiers"],
          button: "Proposer ma voiture",
          subject: "Izimboa Course - mettre ma voiture en location",
        },
        {
          title: "Devenir chauffeur",
          text: RIDES_LIVE
            ? "Recevez des trajets en moto ou en voiture dans l'application Izimboa Pro."
            : "Inscrivez-vous dès maintenant pour recevoir des trajets en moto ou en voiture à l'ouverture.",
          points: ["Permis, carte grise et assurance à jour", "Identité et véhicule vérifiés par notre équipe", "Votre gain s'affiche avant d'accepter"],
          button: "Devenir chauffeur",
          subject: "Izimboa Course - devenir chauffeur",
        },
      ],
    },
    sibling: {
      product: "delivery",
      title: "Vous envoyez un colis ?",
      text: "Izimboa Course transporte des personnes. Pour faire livrer un colis, c'est Izimboa Delivery.",
      button: "Voir Izimboa Delivery",
    },
    featuresTitle: "Vous savez avec qui vous roulez",
    features: [
      { title: "Des chauffeurs identifiés", text: "Pièce d'identité, permis, carte grise et assurance sont contrôlés avant la première course." },
      { title: "Des documents à jour", text: "Un chauffeur dont un document a expiré ne reçoit plus de course." },
      { title: "Un trajet suivi", text: "Le chauffeur est suivi sur la carte, de son arrivée jusqu'à votre destination." },
      { title: "Une location confirmée par une personne", text: "Notre équipe vous appelle avant chaque location pour confirmer la voiture, les dates et le prix." },
    ],
    faqTitle: "Questions fréquentes sur les courses et la location",
    faq: [
      { q: "Quelle est la différence entre une course et une location ?", a: "La course est un trajet immédiat, d'un point à un autre, avec un chauffeur. La location vous donne une voiture pour une durée : quelques heures, plusieurs jours ou plusieurs mois, avec ou sans chauffeur." },
      { q: "Quelle est la différence avec Izimboa Delivery ?", a: "Izimboa Course transporte des personnes et loue des voitures. Izimboa Delivery transporte des colis." },
      { q: "Puis-je louer une voiture sans chauffeur ?", a: "Oui, quand le propriétaire l'autorise. Vous indiquez qui conduira, et son permis est demandé avant la confirmation." },
      { q: "Combien coûte une location ?", a: "Chaque propriétaire fixe ses prix, à l'heure, au jour ou au mois. Notre équipe vous confirme le montant avant que vous vous engagiez." },
      { q: "Je ne trouve pas la voiture qu'il me faut, que faire ?", a: "Décrivez votre besoin et vos dates dans le formulaire de cette page : notre équipe cherche une voiture qui convient et vous rappelle." },
    ],
    cta: {
      title: "Une question sur Izimboa Course ?",
      text: "Trajet, location ou partenariat : notre équipe vous répond.",
      button: "Nous écrire",
      subject: "Izimboa Course - question",
    },
    app: { button: "Installer l'application", team: "Nous écrire" },
  },

  en: {
    name: "Izimboa Course",
    navLabel: "Rides and car rental",
    cardText: RIDES_LIVE
      ? "Get a motorbike or car ride right away, or rent a car by the hour, day or month, with or without a driver."
      : "Rent a car by the hour, day or month, with or without a driver. Coming soon: immediate motorbike and car rides.",
    meta: {
      title: "Rides and car rental in Douala and Yaoundé | Izimboa Course",
      description:
        RIDES_LIVE
          ? "Order a motorbike or car ride with the price shown upfront, or rent a car in Douala and Yaoundé by the hour, day or month, with or without a driver."
          : "Rent a car in Douala and Yaoundé by the hour, day or month, with or without a driver. Coming soon: immediate motorbike and car rides.",
    },
    h1: RIDES_LIVE ? "A ride right now, or a car for longer" : "Rent a car in Douala and Yaoundé, with or without a driver",
    intro:
      RIDES_LIVE
        ? "A trip across town? Order a motorbike or a car and go. Need a car for longer? Pick one from the catalogue and rent it, with or without a driver."
        : "Need a car for a few hours, a few days or several months? Send your rental request now, with or without a driver. Immediate motorbike and car rides are coming soon to the Izimboa app.",
    status: RIDES_LIVE ? "Open in Douala and Yaoundé" : "Rental requests open, immediate rides coming soon",
    photo: "street",
    heroPoints: ["Verified drivers and vehicles", "Ride price shown before you order", "Rental with or without a driver"],
    heroPrimary: { label: "Request a car", href: "#demande" },
    heroSecondary: { label: "See cars for rent", href: "#voitures" },
    offers: {
      title: "Two ways to get around",
      lead: "A ride is ordered and leaves right away. A rental is booked for a period.",
      cards: [
        {
          title: RIDES_LIVE ? "Ride now" : "Ride now (coming soon)",
          text: "To get from one place to another in the city, by motorbike or car, with a driver.",
          points: ["Price shown before you order", "Driver tracked live on the map", "Name, vehicle and plate known in advance"],
          button: "How it works",
          href: "#comment",
        },
        {
          title: "Car rental",
          text: "To keep a car for a few hours, several days or several months.",
          points: ["You choose the car and the dates", "With or without a driver", "By the hour, day or month"],
          button: "See the cars",
          href: "#voitures",
        },
      ],
    },
    rental: {
      title: "Cars for rent",
      lead: "Enter your start date and duration, compare the cars and choose yours. Our team checks every car before it appears here.",
      filtersLabel: "Filter cars",
      driver: { label: "Driver", any: "With or without driver", with: "With driver", without: "Without driver" },
      category: { label: "Car type", any: "All types", names: { citadine: "City car", berline: "Saloon", suv: "SUV / 4x4", pickup: "Pickup", van: "Minibus" } },
      seats: { label: "Seats", any: "Any", atLeast: "{n} seats or more" },
      loading: "Loading cars…",
      empty: "No car matches right now. Describe what you need below and we will look for you.",
      unavailable: "Cars will be listed here soon. In the meantime, describe what you need below and our team will call you back.",
      sampleNotice: "Internal preview: these cars are examples. Real cars, photos and prices will come from the Izimboa catalogue.",
      seatsUnit: "seats",
      transmission: { manual: "Manual", automatic: "Automatic" },
      airConditioning: "Air conditioning",
      units: { HOUR: "/ hour", DAY: "/ day", MONTH: "/ month" },
      priceOnRequest: "Price on request",
      driverExtra: "driver: + {price} FCFA",
      driverOnRequest: "driver: price on request",
      noLongerFree: "The car you chose is not free on these dates. Choose another one or describe what you need.",
      choose: "Choose this car",
      chosen: "Car chosen",
      noPhoto: "Photo coming soon",
      form: {
        title: "Your rental request",
        lead: "Choose a car from the catalogue, or simply describe what you need. Our team calls you back to confirm the car, the price and the terms. Nothing is booked before that call.",
        car: "Car",
        anyCar: "I will describe what I need",
        driver: "Driver",
        withoutNote: "Without a driver, we will ask for the driving licence of the person who will drive when we confirm.",
        start: "Start date",
        duration: "Duration",
        unit: "Unit",
        units: { HOUR: "hour(s)", DAY: "day(s)", MONTH: "month(s)" },
        name: "Your name",
        phone: "Phone",
        email: "Email",
        city: "City",
        cities: ["Douala", "Yaoundé", "Other city"],
        message: "What you need",
        messagePlaceholder: "E.g. a 7-seater for a wedding",
        optional: "(optional)",
        submit: "Send my request",
        sending: "Sending…",
        success: "Thank you! We have received your request. Our team will call you to confirm.",
        error: "Your request could not be sent. Check your connection and try again, or write to us at {email}.",
        consent: "We use this information only to handle your request.",
        privacyLink: "Privacy policy",
      },
    },
    stepsTitle: RIDES_LIVE ? "Order a ride" : "Coming soon: order a ride",
    steps: [
      { title: "Enter your trip", text: "Your pickup and destination, in the Izimboa app." },
      { title: "Choose motorbike or car", text: "The price is shown before you order." },
      { title: "Follow your driver", text: "See them arrive on the map, with their name, vehicle and plate." },
      { title: "Give your code and go", text: "The code confirms you are riding with the right driver." },
    ],
    partners: {
      title: "Earn with Izimboa Course",
      lead: "Do you drive, or have a car sitting idle? Let's work together.",
      cards: [
        {
          title: "Rent out my car",
          text: "Private owner or business, offer your car for the periods when you do not use it.",
          points: ["You set your prices", "You choose the periods", "Our team checks the car and its papers"],
          button: "Offer my car",
          subject: "Izimboa Course - rent out my car",
        },
        {
          title: "Become a driver",
          text: RIDES_LIVE ? "Receive motorbike or car rides in the Izimboa Pro app." : "Sign up now to receive motorbike or car rides when we open.",
          points: ["Valid licence, registration and insurance", "Identity and vehicle checked by our team", "Your earnings are shown before you accept"],
          button: "Become a driver",
          subject: "Izimboa Course - become a driver",
        },
      ],
    },
    sibling: {
      product: "delivery",
      title: "Sending a parcel?",
      text: "Izimboa Course carries people. To have a parcel delivered, use Izimboa Delivery.",
      button: "See Izimboa Delivery",
    },
    featuresTitle: "Know who you are riding with",
    features: [
      { title: "Identified drivers", text: "ID, driving licence, vehicle registration and insurance are checked before the first ride." },
      { title: "Up-to-date documents", text: "A driver with an expired document no longer receives rides." },
      { title: "A tracked trip", text: "The driver is tracked on the map, from arrival to your destination." },
      { title: "Rentals confirmed by a person", text: "Our team calls you before every rental to confirm the car, the dates and the price." },
    ],
    faqTitle: "Rides and rental FAQ",
    faq: [
      { q: "What is the difference between a ride and a rental?", a: "A ride is an immediate trip from one place to another with a driver. A rental gives you a car for a period: a few hours, several days or several months, with or without a driver." },
      { q: "How is this different from Izimboa Delivery?", a: "Izimboa Course carries people and rents out cars. Izimboa Delivery carries parcels." },
      { q: "Can I rent a car without a driver?", a: "Yes, when the owner allows it. You tell us who will drive, and we ask for their driving licence before confirming." },
      { q: "How much does a rental cost?", a: "Each owner sets their own prices, by the hour, day or month. Our team confirms the amount before you commit." },
      { q: "I can't find the car I need. What can I do?", a: "Describe what you need and your dates in the form on this page: our team looks for a suitable car and calls you back." },
    ],
    cta: {
      title: "A question about Izimboa Course?",
      text: "Ride, rental or partnership: our team will answer.",
      button: "Write to us",
      subject: "Izimboa Course - question",
    },
    app: { button: "Install the app", team: "Write to us" },
  },
};
