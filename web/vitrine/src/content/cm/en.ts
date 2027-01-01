import { COURSE_OPEN } from "@/config/site";
import type { Dict } from "../types";
import { COURSE } from "./course";
import { EAT } from "./eat";

/** Cameroon content — English. */
const en: Dict = {
  langName: "English",
  common: {
    skipToContent: "Skip to content",
    menu: "Menu",
    services: "Services",
    about: "About",
    contact: "Contact",
    otherLanguage: "Français",
    comingSoon: "Coming soon",
    discover: "Discover",
    home: "Home",
    photoBy: "Photo:",
    onUnsplash: "on Unsplash",
    otherServices: "More Izimboa services",
    countriesTitle: "Our countries",
    openLabel: "Open",
    soonLabel: "Soon",
    footerTagline: `Parcel delivery${COURSE_OPEN ? ", rides and car rental" : " in Douala and Yaoundé"}. Born in Cameroon, built for Central Africa.`,
    footerCompany: "Company",
    legal: "Legal notice",
    privacy: "Privacy policy",
    sellerSpace: "Seller space",
    phoneLabel: "Phone",
    rights: "All rights reserved.",
    developers: "Developers (API)",
  },
  home: {
    meta: {
      title: `Izimboa: parcel delivery${COURSE_OPEN ? ", rides and car rental" : ""} in Cameroon`,
      description:
        COURSE_OPEN
          ? "Parcel delivery tracked live and car rental with or without a driver in Douala and Yaoundé. Coming soon: motorbike and car rides."
          : "Parcel delivery in Douala and Yaoundé for sellers and businesses: price shown before you order, rider tracked live and cash on delivery.",
    },
    eyebrow: "Cameroon · Central Africa",
    h1: "Movement you can trust.",
    lead:
      `Your parcels and ${COURSE_OPEN ? "your rides" : "your customers' parcels"}: Izimboa takes care of the journey and keeps you informed at every step. Born in Cameroon, built for all of Central Africa.`,
    primary: "Explore our services",
    secondary: "Contact us",
    servicesTitle: COURSE_OPEN ? "Our services, one standard" : "What would you like to do with Izimboa?",
    servicesLead: COURSE_OPEN
      ? "Each Izimboa service meets a real need to move, whether people or goods."
      : "Send your parcels in Douala and Yaoundé, or earn a living delivering them.",
    pillarsTitle: "Why Izimboa",
    pillarsLead: "We don't just sell a journey: we sell peace of mind.",
    pillars: [
      {
        title: "Tracking at every step",
        text: "Live parcel tracking, clear steps, a notification each time things move forward: you always know where you stand.",
      },
      {
        title: "Simple, traceable payments",
        text: "Orange Money, MTN Mobile Money or cash on delivery. Every franc is recorded and you get a receipt.",
      },
      {
        title: "A team close to you",
        text: "Local customer support on WhatsApp, a team that knows your neighbourhood and speaks your language, in English and French.",
      },
    ],
    accountTitle: COURSE_OPEN ? "One account for every service" : "One account for all your deliveries",
    accountText:
      COURSE_OPEN
        ? "Create your Izimboa account once and use it everywhere: to send a parcel, rent a car, or order a ride once the service opens."
        : "Create your Izimboa account once: order your deliveries, track them live and find your full history.",
    accountPoints: [
      "Sign in with WhatsApp, SMS or Google",
      "All your payments and receipts in one place",
      "Your documents protected and encrypted",
    ],
    regionTitle: "Born in Cameroon, open to Central Africa",
    regionText:
      "We are starting in Cameroon, in Douala and Yaoundé, and will open the neighbouring CEMAC countries one by one, with services adapted to each.",
    ctaTitle: "Izimboa Delivery is open",
    ctaText: "Sellers and businesses in Douala and Yaoundé: create your account and get your parcels delivered today.",
    ctaButton: "Business offer",
    ctaApp: "Create my seller account",
  },
  products: {
    delivery: {
      name: "Izimboa Delivery",
      navLabel: "Parcel delivery",
      cardText: "Parcel delivery in Douala and Yaoundé with live tracking, and cash on delivery paid out to sellers the same day.",
      meta: {
        title: "Fast, tracked parcel delivery in Douala and Yaoundé | Izimboa Delivery",
        description:
          "Parcel delivery for sellers and businesses in Douala and Yaoundé: price shown before you order from 1,000 FCFA, rider tracked live, handover code and cash on delivery paid out the same day.",
      },
      h1: "Fast, tracked parcel delivery in Douala and Yaoundé",
      intro:
        "Create your seller account, set the pickup and drop-off, and see the price straight away. The nearest Izimboa rider collects the parcel, your customer tracks it live and we pay out the cash collected the same day.",
      status: "Open in Douala and Yaoundé",
      photo: "customer",
      stepsTitle: "How it works",
      steps: [
        { title: "Create your seller account", text: "Free, in two minutes, with a code sent to your WhatsApp or your e-mail. No subscription: you only pay for deliveries." },
        { title: "Order a delivery", text: "Drop the pickup and drop-off pins on the map and add a local landmark. The price shows before you confirm." },
        { title: "A rider comes", text: "The nearest available Izimboa rider accepts the job. You watch them arrive on the map." },
        { title: "Your customer tracks, you get paid", text: "Your customer gets a WhatsApp tracking link and a handover code. Cash collected is paid out to you the same day." },
      ],
      featuresTitle: "Built for sellers and businesses",
      features: [
        { title: "Clear prices within the city", text: "1,000 FCFA up to 3 km, 1,500 FCFA up to 7 km, 2,000 FCFA up to 12 km. Express: + 500 FCFA. Beyond that, on quote." },
        { title: "Cash on delivery paid out the same day", text: "Selling on WhatsApp, Facebook, Instagram or in a shop? The rider collects the cash and Izimboa pays you the same day." },
        { title: "Live tracking and proof of handover", text: "You and your customer see the bike on the map. Handover is confirmed with the customer's code, so you have proof of delivery." },
        { title: "Addresses that work", text: "Even without a street name, the map pin and a local landmark help the rider find the place without ten phone calls." },
      ],
      faqTitle: "Delivery FAQ",
      faq: [
        { q: "Which cities do you deliver in?", a: "Douala (including Bonabéri) and Yaoundé, within each city. Other Cameroonian cities, then neighbouring countries, will open step by step." },
        { q: "How much does a delivery cost?", a: "The price depends on the road distance: 1,000 FCFA up to 3 km, 1,500 FCFA up to 7 km, 2,000 FCFA up to 12 km, + 500 FCFA for express. It shows before you confirm." },
        { q: "How does cash on delivery work?", a: "The rider collects the item's price from your customer at handover. Izimboa pays that money out to you the same day." },
        { q: "Can I connect my online shop to Izimboa?", a: "Yes. With the Izimboa Delivery API, your website (WooCommerce, Shopify, custom site, app) gets the price, creates the delivery with the amount to collect and receives every step automatically. Create your API key from your seller space; the documentation is at delivery.izimboa.com/developpeurs (in French)." },
        { q: "I ship a lot of parcels: do you have a business offer?", a: "Yes. Fill in the Business form on this page and we will call you back within one business day with an offer that fits your volume." },
        { q: "My address has no street name, is that a problem?", a: "No. Drop a pin on the map and add a simple landmark. That is exactly what it is for." },
        { q: "What happens if there is a problem with a parcel?", a: "Every step is recorded, from pickup to handover, with the rider's route. Our support team reviews every claim using that history." },
      ],
      cta: {
        title: "Ready to deliver with Izimboa?",
        text: "Create your free seller account and order your first delivery today.",
        button: "Create my seller account",
        subject: "Izimboa Delivery - seller partner",
      },
      app: { button: "Create my seller account", team: "Business offer" },
      sibling: {
        product: "course",
        title: "Need to get around rather than send a parcel?",
        text: "Izimboa Delivery carries your parcels. To ride by motorbike or car, or to rent a car, use Izimboa Course.",
        button: "See Izimboa Course",
      },
      join: {
        title: "Join Izimboa Delivery",
        lead: "Two ways to work with us, and everyone signs up on their own in a few minutes.",
        heroCourier: "Become a rider",
        businessLink: "A business with lots of parcels? Ask for a tailored offer",
        cards: [
          {
            target: "app",
            title: "I have parcels to send",
            text: "Selling on WhatsApp, Facebook or Instagram, a shop, a restaurant, a company: create your account and order your first delivery today.",
            points: ["Free sign-up, no subscription", "Sign in with a code sent to your WhatsApp", "Price shown before you order"],
            button: "Create my seller account",
          },
          {
            target: "courier",
            title: "I want to become a rider",
            text: "Got a motorbike and an Android smartphone? Get delivery jobs near you, whenever you want, and keep 65% of every job.",
            points: ["Free sign-up in the app", "You choose your hours", "Your earnings show before you accept"],
            button: "Become a rider",
          },
        ],
      },
      api: {
        title: "Connect your website to Izimboa Delivery",
        lead: "Selling on your own website or app? Connect it straight to our delivery service: every order becomes a delivery, with nothing to type twice.",
        points: [
          "The delivery price calculated and shown to your customer before they pay",
          "The delivery created automatically, with the amount to collect",
          "Every step sent to your website: rider found, on the way, delivered",
          "An API key created in one minute from your seller space",
        ],
        button: "Read the API documentation",
        secondary: "Create my API key",
        sampleLabel: "Example: create a delivery from your website",
      },
      business: {
        title: "Businesses: let's talk about your deliveries",
        lead: "Online shop, restaurant, pharmacy, wholesaler… Leave your details and we will call you back within one business day with an offer that fits your volume.",
        points: [
          "A dedicated contact for your account",
          "Volume-based pricing",
          "Cash on delivery paid out the same day",
          "Douala and Yaoundé, live tracking for your customers",
        ],
        company: "Company name",
        contactName: "Your name",
        phone: "Phone",
        phoneHint: "Your WhatsApp number if possible.",
        email: "E-mail",
        emailHint: "To receive a confirmation of your request.",
        city: "City",
        cities: ["Douala", "Yaoundé", "Other city"],
        activity: "Business activity",
        activityPlaceholder: "E.g. selling clothes on Instagram",
        volume: "Parcels per month",
        volumes: [
          { value: "1-20", label: "Under 20" },
          { value: "20-100", label: "20 to 100" },
          { value: "100-500", label: "100 to 500" },
          { value: "500+", label: "Over 500" },
        ],
        message: "What you need",
        optional: "(optional)",
        submit: "Send my request",
        sending: "Sending…",
        success: "Thank you! We have received your request. Our team will call you back within one business day.",
        successAgain: "Send another request",
        error: "Your request could not be sent. Check your connection and try again, or write to us at {email}.",
        consent: "We only use this information to get back to you.",
        privacyLink: "Privacy policy",
      },
    },
    course: COURSE.en,
    eat: EAT.en,
    go: {
      name: "Izimboa Go",
      navLabel: "Immigration support",
      cardText: "Study, work or settle in Canada, Germany, France or Belgium: find the route that fits your profile, anywhere in Cameroon.",
      meta: {
        title: "Immigration from Cameroon: Canada, Germany, France, Belgium",
        description:
          "Study or work abroad from Cameroon: assess your profile for free and compare routes to Canada, Germany, France and Belgium, with fees in FCFA.",
      },
      h1: "Your study or work project abroad starts here",
      intro:
        "Living in Cameroon, in Douala, Yaoundé or another city? Assess your profile and discover the possible routes to your destination, the main requirements and the costs to plan for before you commit.",
      heroPoints: ["Canada, Germany, France, Belgium", "Study, work, vocational training, settling", "Information checked on official websites, fees in FCFA"],
      status: "Free profile assessment, anywhere in Cameroon",
      photo: "passport",
      stepsTitle: "How we support you",
      steps: [
        { title: "Assess your profile", text: "A few questions about your plan, qualifications, languages, budget and family: you get routes worth exploring and points to watch." },
        { title: "Talk to an adviser", text: "By phone or WhatsApp, with no commitment, to check your profile and choose which routes to explore." },
        { title: "Prepare your file step by step", text: "Documents, translations, calendar: every step is clear. Official fees are paid directly to the authorities or their providers; the price of any support is quoted before any commitment." },
        { title: "Prepare your appointments", text: "Visa centre or embassy appointment, biometrics, sometimes a language test: we help you plan these trips to limit return journeys." },
      ],
      featuresTitle: "Honest, transparent support",
      features: [
        { title: "Several countries, one question: which route for you?", text: "We compare programs across destinations to find those that fit your profile and budget." },
        { title: "Verified, dated information", text: "Every program is checked against official websites, with its sources and verification date. Rules change often: we keep them up to date." },
        { title: "Everywhere in Cameroon", text: "Bafoussam, Garoua, Bertoua, Kribi, Buea… Much of the preparation is done remotely." },
        { title: "Fees clearly separated", text: "Official fees, provider fees (visa centres) and funds to prove are shown separately, in FCFA. No hidden fees." },
      ],
      faqTitle: "Immigration support FAQ",
      faq: [
        { q: "Who decides on my visa?", a: "The destination country's authorities, and the institution for an admission. Our role: help you choose the right route and submit a complete, well-prepared file on time." },
        { q: "Which destinations?", a: "Canada, Germany, France and Belgium, for study, work, vocational training and settling long-term. More destinations will follow." },
        { q: "I live outside Douala and Yaoundé, is that possible?", a: "Yes. Much of the preparation is done remotely, by phone and WhatsApp. Some steps require travel (visa centre or embassy appointment, biometrics, sometimes a language test): we help you plan them." },
        { q: "How much does the support cost?", a: "The guides and the eligibility test are free. Official fees (visa, biometrics, etc.) are paid directly to the authorities or their providers. If you choose support, its price is quoted before any commitment." },
      ],
      cta: {
        title: "Planning a move?",
        text: "Assess your profile: in two minutes you will know which routes to explore and which points to check.",
        button: "Assess my profile for free",
        subject: "Izimboa Go - information request",
      },
      testAnchor: true,
      heroSecondary: { label: "Explore destinations", href: "#programmes" },
    },
    fly: {
      name: "Izimboa Fly",
      navLabel: "Flight tickets",
      cardText: "Book flights from Cameroon and pay with Mobile Money.",
      meta: {
        title: "Flight tickets from Douala and Yaoundé | Izimboa Fly",
        description:
          "Book flights from Cameroon and pay with Orange Money or MTN Mobile Money.",
      },
      h1: "Flights from Cameroon, payable with Mobile Money",
      intro:
        "Find a flight, compare, pay without an international bank card: Izimboa Fly makes booking flights from Douala and Yaoundé simple.",
      status: "Coming soon",
      photo: "wing",
      stepsTitle: "How it works",
      steps: [
        { title: "Enter your trip", text: "Departure city, destination, dates and number of passengers." },
        { title: "Compare options", text: "Times, stopovers and included baggage, clearly laid out." },
        { title: "Pay with Mobile Money", text: "Orange Money or MTN Mobile Money: no international bank card needed." },
        { title: "Get your ticket", text: "Your e-ticket by email and on WhatsApp." },
      ],
      featuresTitle: "Why book with Izimboa Fly",
      features: [
        { title: "The payment you already use", text: "Pay for your flight with the Mobile Money on your phone." },
        { title: "Real people to help", text: "A change, a baggage question? A team answers you." },
      ],
      faqTitle: "Flight tickets FAQ",
      faq: [
        { q: "When will the service be available?", a: "Izimboa Fly will open after our first services. Write to us to be notified." },
        { q: "Can I pay without a bank card?", a: "Yes, that is one of the goals of the service: pay with Orange Money or MTN Mobile Money." },
      ],
      cta: {
        title: "Travelling soon?",
        text: "Write to us to hear when Izimboa Fly opens.",
        button: "Get launch updates",
        subject: "Izimboa Fly - launch updates",
      },
    },
    buy: {
      name: "Izimboa Buy",
      navLabel: "International shopping",
      cardText: "Shop in France and abroad: Izimboa buys for you and delivers to your door in Cameroon.",
      meta: {
        title: "Shop in France and abroad, delivered to Cameroon | Izimboa Buy",
        description:
          "Found a product in France or elsewhere? Send the link, get an all-inclusive quote (price, shipping, customs), pay with Mobile Money: Izimboa buys it for you and delivers it in Cameroon.",
      },
      h1: "Shop in France and abroad, delivered to Cameroon",
      intro:
        "Books, clothes, spare parts, electronics… You find the product, Izimboa buys it for you, handles shipping and customs, and delivers it to your door.",
      status: "Coming soon",
      photo: "parcel",
      stepsTitle: "How it works",
      steps: [
        { title: "Send the product link", text: "Copy the link from the online shop where you found the item." },
        { title: "Get an all-inclusive quote", text: "Item price, shipping and customs fees: one amount, known in advance." },
        { title: "Pay with Mobile Money", text: "Orange Money or MTN Mobile Money, no international bank card needed." },
        { title: "Izimboa buys and delivers", text: "We place the order, track the shipment and deliver to your home." },
      ],
      featuresTitle: "Shopping abroad, without the hassle",
      features: [
        { title: "One final price, no surprises", text: "The quote covers the item, shipping and customs. What you pay is what you pay." },
        { title: "No international bank card", text: "You pay in CFA francs, from your phone." },
        { title: "Delivered to your door", text: "Final delivery is handled by Izimboa Delivery, with tracking and proof of handover." },
      ],
      faqTitle: "International shopping FAQ",
      faq: [
        { q: "Which websites can I order from?", a: "Most online shops, starting with France. We check every request before sending the quote." },
        { q: "Can I order medicines?", a: "Medicines and some other products are subject to strict import rules. We check every item and decline anything that is not allowed." },
        { q: "How long does delivery take?", a: "The estimated timeframe is shown in the quote, depending on the country of purchase and the shipping method." },
      ],
      cta: {
        title: "A product waiting for you abroad?",
        text: "Write to us to hear when Izimboa Buy opens.",
        button: "Get launch updates",
        subject: "Izimboa Buy - launch updates",
      },
    },
  },
  about: {
    meta: {
      title: "About Izimboa: our mission in Central Africa",
      description:
        "Izimboa was born in Cameroon to make moving parcels and people simple, tracked and reliable, starting in Douala and then across Central Africa.",
    },
    h1: "Making movement simple and reliable",
    lead:
      "Sending a parcel, getting around, delivering to a customer: in Cameroon, these often mean too many calls, too much waiting and too much uncertainty. Izimboa was born to change that.",
    sections: [
      {
        title: "Our mission",
        text: "To move parcels and support people with the same standard: a clear price, tracking at every step and a team that answers.",
      },
      {
        title: "Our vision",
        text: "To become the reference for movement in Central Africa. We are starting in Douala, then opening the CEMAC countries one by one, with services adapted to each.",
      },
      {
        title: "Our approach",
        text: "One platform for all our services: a single account, the payment methods you already use, and technology designed to work even on a weak connection.",
      },
    ],
    valuesTitle: "Our values",
    values: [
      { title: "Trust", text: "Every parcel, every order and every franc is tracked." },
      { title: "Transparency", text: "Prices and steps are known before you commit." },
      { title: "Proximity", text: "A local team you can reach, in English and French." },
    ],
  },
  contact: {
    meta: {
      title: "Contact Izimboa in Cameroon",
      description: "A question, a partnership, want to become a rider? Contact the Izimboa team in Cameroon by email.",
    },
    h1: "Let's talk about your project",
    lead: "Pick the topic that fits: your message will go straight to the right person.",
    channels: [
      { title: "Sellers and merchants", text: "Get your customers delivered in Douala and Yaoundé, with cash on delivery paid out the same day.", subject: "Partner seller", button: "Write to the sellers team" },
      { title: "Become a rider", text: "Do you have a motorbike and know Douala or Yaoundé? Join the Izimboa riders team.", subject: "Rider application", button: "Apply" },
      { title: "Flight tickets", text: "A question about Izimboa Fly? We will answer.", subject: "Flight tickets question", button: "Ask a question" },
      { title: "Partners and press", text: "Agencies, businesses, journalists: let's talk.", subject: "Partnership or press", button: "Write to us" },
    ],
    directTitle: "Reach us directly",
    emailLabel: "Email",
    phoneLabel: "Phone",
    whatsappLabel: "WhatsApp",
    responseNote: "We answer messages Monday to Saturday.",
  },
  legal: {
    meta: {
      title: "Legal notice | Izimboa",
      description: "Legal notice for izimboa.com.",
    },
    h1: "Legal notice",
    sections: [
      { title: "Publisher", text: "The izimboa.com website is published by Izimboa, a delivery, immigration, travel and shopping services platform based in Cameroon." },
      { title: "Contact", text: "contact@izimboa.com" },
      { title: "Hosting", text: "The website is hosted by Cloudflare, Inc., 101 Townsend Street, San Francisco, CA 94107, United States (cloudflare.com)." },
      { title: "Personal data", text: "Data sent through this site is used only to answer your requests. In accordance with Cameroonian personal data protection law, you may request access to, correction or deletion of your data by writing to contact@izimboa.com." },
      { title: "Photo credits", text: "Photographs from Unsplash, used under the Unsplash licence. Authors are credited under each image." },
    ],
  },
  privacy: {
    meta: {
      title: "Privacy policy | Izimboa",
      description: "How Izimboa collects, uses and protects your data: website, seller space, the Izimboa app (Android and iPhone) and the Izimboa Pro app.",
    },
    h1: "Privacy policy",
    sections: [
      { title: "Who we are", text: "Izimboa is a delivery, immigration, travel and shopping services platform based in Cameroon. This policy covers the izimboa.com website, the delivery.izimboa.com seller space, the \"Izimboa\" customer app (Android and iPhone) and the \"Izimboa Pro\" Android app for couriers. Contact: contact@izimboa.com." },
      { title: "Data we collect", text: "Account: name, e-mail address or phone number, and your account role (customer, seller, courier).\n\nDeliveries: pickup and drop-off addresses and points, recipient name and phone, status and history of the delivery.\n\nLocation in the Izimboa app (customers): only when you tap \"My location\" to place a pickup or drop-off point, once; never in the background.\n\nMeals: restaurant, dishes ordered, message to the restaurant, delivery address, name and phone, order history and ratings given. Restaurants: name, phone, address, menu and photos.\n\nRides and rentals: start and end points, dates and history of rides and rentals, name and licence number of the person driving a car rented without a driver. Drivers: photos of the driving licence, vehicle registration, insurance and vehicle. Owners offering a car for rent: photos of the car, its registration and their ID.\n\nLocation in the Izimboa Pro app (couriers): the phone's GPS location, only while the courier is \"online\" or on a delivery, including when the app is in the background. No location is collected while the courier is offline.\n\nDiagnostics: phone model and Android version, app version and, if the app crashes, the technical error report. These reports contain no location and no personal content." },
      { title: "Why we use it", text: "To offer a delivery to the nearest available courier, compute price and distance, let the sender and recipient track the parcel live, prove the handover (handover code and route travelled), handle complaints, prevent fraud and fix app errors. We do not sell your data and do not use it for advertising." },
      { title: "Sharing", text: "The courier's location and route since pickup are visible to the sender and recipient of the current delivery through the tracking link. During a ride, the passenger sees the driver's location, first name, phone number and vehicle, and the driver sees the passenger's name and phone number. For a meal order, the restaurant sees your name, phone number and order, and the courier sees your address and phone number. Documents (licence, registration, insurance, ID) are seen only by the Izimboa team. The courier sees the addresses and phone numbers needed for the delivery. Our technical providers (server hosting, authentication, OpenStreetMap map tiles) process data only to run the service. Data may be disclosed to authorities where required by law." },
      { title: "Security", text: "Traffic is encrypted (HTTPS). On the courier's phone, data waiting to be sent is kept in an encrypted database whose key is protected by the phone. Server-side access is limited to people who need it." },
      { title: "Retention", text: "Detailed courier locations: 90 days at most, unless a dispute is open. Delivery history: as long as accounting and legal obligations require. Diagnostic reports: 90 days. Account: while active, then deleted on request." },
      { id: "account-deletion", title: "Delete your account and data", text: "In the Izimboa app: open “Compte”, then “Supprimer mon compte”. In Izimboa Pro: go offline, open “Mon compte”, then “Supprimer mon compte”. Deletion is immediate and permanent.\n\nDeleted: your sign-in account (used for all Izimboa services), name, phone number, e-mail, addresses, documents, photos, locations, API keys and any cars you listed. Kept for our accounting obligations, without your name, number or addresses: the reference, dates, distance, approximate city and amounts of completed operations.\n\nIf a delivery, ride or rental is in progress, finish or cancel it first. No longer have the app? Write to contact@izimboa.com from the e-mail or phone linked to the account, with the subject “Account deletion”: we delete the account within 30 days.\n\nSigning out clears the session stored on the phone without deleting the account." },
      { title: "Website forms", text: "When you fill in a form (business offer, car rental request, Izimboa Go eligibility test), we store the information entered (name, phone, city, optional e-mail, answers) to get back to you. It is kept for at most 2 years if nothing follows, and is never sold." },
      { title: "Audience measurement and cookies", text: "We use Google Analytics only if you accept it in the banner shown on your first visit, to learn which pages are useful. No targeted advertising. Your choice is kept in your browser; to change it, clear the izimboa.com site data in your browser." },
      { title: "Your rights", text: "Under Cameroonian personal data protection law, you may request access to, correction or deletion of your data, or object to its processing, by writing to contact@izimboa.com. Couriers can stop location collection at any time by going offline." },
      { title: "Minors", text: "Izimboa services and the Izimboa and Izimboa Pro apps are not intended for people under 18." },
      { title: "Changes", text: "This policy may change. The current version is always published on this page. Last updated: 1 January 2027." },
    ],
  },
};

export default en;
