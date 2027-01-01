# Contrôle des fiches Google Play et App Store, sans réseau ni clé : textes présents, longueurs, tailles des images.
#   ruby mobile/publication/fiches.rb            toutes les applications
#   ruby mobile/publication/fiches.rb izimboa-ios
# Lancé à chaque pull request, et avant chaque envoi.
module Fiches
  MOBILE = File.expand_path("..", __dir__)

  APPLICATIONS = {
    "izimboa-android" => { magasin: :google, dossier: "izimboa-android", identifiant: "com.izimboa.app" },
    "izimboa-pro-android" => { magasin: :google, dossier: "livreur-android", identifiant: "com.izimboa.livreur" },
    "izimboa-ios" => { magasin: :apple, dossier: "izimboa-ios", identifiant: "com.izimboa.app" },
    "izimboa-pro-ios" => { magasin: :apple, dossier: "izimboa-pro-ios", identifiant: "com.izimboa.pro",
                           demo: "APPSTORE_DEMO_PRO" } # un compte livreur ; sans « demo », APPSTORE_DEMO
  }.freeze

  TEXTES = {
    google: { "title" => 30, "short_description" => 80, "full_description" => 4000, "changelogs/default" => 500 },
    apple: { "name" => 30, "subtitle" => 30, "promotional_text" => 170, "keywords" => 100, "description" => 4000,
             "release_notes" => 4000, "support_url" => 255, "marketing_url" => 255, "privacy_url" => 255 }
  }.freeze

  module_function

  def application(nom)
    APPLICATIONS.fetch(nom) { raise ArgumentError, "Application inconnue : #{nom}. Choix : #{APPLICATIONS.keys.join(', ')}" }
  end

  def store(nom)
    File.join(MOBILE, application(nom)[:dossier], "store")
  end

  def fiche(nom)
    File.join(store(nom), "fiche")
  end

  # Captures choisies pour l'App Store, dans l'ordre.
  def captures(nom)
    File.readlines(File.join(store(nom), "captures.txt"), encoding: "UTF-8").map(&:strip).reject { |l| l.empty? || l.start_with?("#") }
  end

  def taille_png(chemin)
    octets = File.binread(chemin, 24)
    raise "#{chemin} n'est pas une image PNG" unless octets&.start_with?("\x89PNG".b)
    octets[16, 8].unpack("N2")
  end

  def erreurs(nom)
    magasin = application(nom)[:magasin]
    dossier = fiche(nom)
    liste = TEXTES[magasin].filter_map do |champ, limite|
      chemin = File.join(dossier, "fr-FR", "#{champ}.txt")
      next "#{champ} : fichier absent" unless File.file?(chemin)
      longueur = File.read(chemin, encoding: "UTF-8").strip.length
      next "#{champ} : vide" if longueur.zero?
      "#{champ} : #{longueur} caractères, #{limite} au plus" if longueur > limite
    end
    liste + (magasin == :google ? erreurs_images(dossier) : erreurs_apple(nom, dossier))
  end

  def erreurs_images(dossier)
    images = File.join(dossier, "fr-FR", "images")
    liste = { "icon.png" => [512, 512], "featureGraphic.png" => [1024, 500] }.filter_map do |nom, attendu|
      chemin = File.join(images, nom)
      next "#{nom} : image absente" unless File.file?(chemin)
      "#{nom} : #{taille_png(chemin).join('×')}, il faut #{attendu.join('×')}" unless taille_png(chemin) == attendu
    end
    captures = Dir[File.join(images, "phoneScreenshots", "*.png")]
    liste << "captures : #{captures.size}, il en faut de 2 à 8" unless captures.size.between?(2, 8)
    captures.each do |chemin|
      petit, grand = taille_png(chemin).minmax
      liste << "#{File.basename(chemin)} : taille refusée par Google" if petit < 320 || grand > 3840 || grand > 2 * petit
    end
    liste
  end

  def erreurs_apple(nom, dossier)
    liste = %w[copyright primary_category secondary_category].filter_map do |champ|
      "#{champ} : fichier absent" unless File.file?(File.join(dossier, "#{champ}.txt"))
    end
    liste << "notes-examen.txt : fichier absent" unless File.file?(File.join(store(nom), "notes-examen.txt"))
    liste << "captures.txt : de 1 à 10 captures" unless captures(nom).size.between?(1, 10)
    liste
  end
end

if $PROGRAM_NAME == __FILE__
  echec = false
  (ARGV.empty? ? Fiches::APPLICATIONS.keys : ARGV).each do |nom|
    erreurs = Fiches.erreurs(nom)
    echec ||= erreurs.any?
    puts "#{nom} : #{erreurs.empty? ? 'fiche complète' : 'à corriger'}"
    erreurs.each { |erreur| puts "  #{erreur}" }
  end
  exit(echec ? 1 : 0)
end
