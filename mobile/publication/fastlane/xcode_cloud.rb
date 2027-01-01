# Compilation iPhone sur Xcode Cloud, pilotée par l'API App Store Connect. Identique pour toutes les applications.
# Le lien entre Xcode Cloud, l'application et le dépôt se fait une fois dans Xcode (Apple ne l'ouvre pas à l'API).
# Le reste est ici : le workflow « Publication » est créé tout seul, lancé, suivi jusqu'à TestFlight.
class XcodeCloud
  NOM = "Publication".freeze
  MAIN = "refs/heads/main".freeze
  AUTOMATIQUES = %w[branchStartCondition tagStartCondition pullRequestStartCondition scheduledStartCondition].freeze

  def initialize(app_id, scheme)
    @app_id = app_id
    @scheme = scheme
  end

  def produit
    @produit ||= liste("v1/ciProducts", filter: { app: @app_id }).first
  end

  # Lance la compilation de main et attend que la version soit prête dans TestFlight. Renvoie [version, id du build].
  # `commit` : celui dont les tests ont réussi ; rien d'autre ne doit partir.
  def compiler(commit)
    erreur!("Xcode Cloud n'est pas encore relié à cette application : mobile/publication/README.md, « Relier Xcode Cloud »") unless produit
    workflow = publication
    execution = lancer(workflow)
    numero = execution.dig("attributes", "number")
    info("Xcode Cloud : compilation #{numero} lancée")
    execution = attendre("la compilation #{numero}", 90) do
      etat = lire("v1/ciBuildRuns/#{execution['id']}")["data"]
      etat if etat.dig("attributes", "executionProgress") == "COMPLETE"
    end
    resultat = execution.dig("attributes", "completionStatus")
    erreur!("Compilation #{numero} : #{resultat}. #{problemes(execution['id'])}") unless resultat == "SUCCEEDED"
    compile = execution.dig("attributes", "sourceCommit", "commitSha")
    erreur!("Xcode Cloud a compilé #{compile} au lieu de #{commit} : main a changé entre-temps, relancez") if compile && compile != commit
    attendre("la version dans TestFlight", 45) { version_prete(numero) }
  end

  # Où en est le dernier envoi chez Apple, avec ses reproches : pour comprendre sans ouvrir App Store Connect.
  def dernier_envoi
    envoi = envois({ state: "PROCESSING,FAILED,COMPLETE" }).first
    return "Aucune version envoyée à Apple pour l'instant." unless envoi
    version, numero = envoi["attributes"].values_at("cfBundleShortVersionString", "cfBundleVersion")
    build = builds(numero)["data"].first
    "Dernier envoi : version #{version} (#{numero}), #{etat_envoi(envoi)}. " \
      "TestFlight : #{build ? build.dig('attributes', 'processingState') : 'version absente'}. #{reproches(envoi)}".strip
  end

  private

  def publication
    workflows = liste("v1/ciProducts/#{produit['id']}/workflows", include: "repository,xcodeVersion,macOsVersion")
    existant = workflows.find { |w| w.dig("attributes", "name") == NOM }
    if existant
      erreur!("Le workflow « #{NOM} » est désactivé dans Xcode Cloud : réactivez-le dans App Store Connect") unless existant.dig("attributes", "isEnabled")
      return existant
    end
    modele = workflows.first || erreur!("Aucun workflow dans Xcode Cloud : terminez « Get Started » dans Xcode")
    nouveau = api.post("v1/ciWorkflows", demande_workflow(modele), tries: 1).body["data"]
    info("Xcode Cloud : workflow « #{NOM} » créé")
    # Le workflow proposé par Xcode compile à chaque modification : il userait les heures gratuites pour rien.
    workflows.select { |w| w.dig("attributes", "isEnabled") && AUTOMATIQUES.any? { |c| w.dig("attributes", c) } }.each do |w|
      api.patch("v1/ciWorkflows/#{w['id']}", { data: { type: "ciWorkflows", id: w["id"], attributes: { isEnabled: false } } })
      info("Xcode Cloud : workflow automatique « #{w.dig('attributes', 'name')} » désactivé")
    end
    # La réponse à la création ne redonne pas toujours le dépôt.
    nouveau.merge("relationships" => modele["relationships"])
  end

  # Mêmes dépôt, projet et Xcode que le premier workflow. Départ seulement à la demande, après les tests.
  def demande_workflow(modele)
    {
      data: {
        type: "ciWorkflows",
        attributes: {
          name: NOM, description: "Version App Store, lancée par GitHub quand les tests ont réussi (mobile/publication).",
          manualBranchStartCondition: { source: { isAllMatch: false, patterns: [{ pattern: "main", isPrefix: false }] } },
          actions: [{ name: "Archive - iOS", actionType: "ARCHIVE", scheme: @scheme, platform: "IOS",
                      buildDistributionAudience: "APP_STORE_ELIGIBLE", isRequiredToPass: true }],
          isEnabled: true, isLockedForEditing: false, clean: true,
          containerFilePath: modele.dig("attributes", "containerFilePath")
        },
        relationships: {
          product: { data: { type: "ciProducts", id: produit["id"] } },
          repository: { data: lien(modele, "repository") },
          xcodeVersion: { data: lien(modele, "xcodeVersion") },
          macOsVersion: { data: lien(modele, "macOsVersion") }
        }
      }
    }
  end

  def lancer(workflow)
    depot = lien(workflow, "repository")["id"]
    main = liste("v1/scmRepositories/#{depot}/gitReferences").find { |r| r.dig("attributes", "canonicalName") == MAIN && !r.dig("attributes", "isDeleted") }
    erreur!("Xcode Cloud ne voit pas la branche main du dépôt") unless main
    # Un seul essai : une demande répétée lancerait deux compilations.
    api.post("v1/ciBuildRuns", {
      data: {
        type: "ciBuildRuns", attributes: {},
        relationships: {
          workflow: { data: { type: "ciWorkflows", id: workflow["id"] } },
          sourceBranchOrTag: { data: { type: "scmGitReferences", id: main["id"] } }
        }
      }
    }, tries: 1).body["data"]
  end

  # Xcode Cloud donne à la version le numéro de la compilation. On la cherche par ce numéro dans TestFlight : la liste des
  # versions rattachées à la compilation (ciBuildRuns/…/builds) n'a rien donné, et elle ne dit pas pourquoi Apple refuse un envoi.
  def version_prete(numero)
    envoi = envois({ cfBundleVersion: numero }).first
    erreur!("Apple a refusé la version #{numero}. #{reproches(envoi)}") if envoi && etat_envoi(envoi) == "FAILED"
    reponse = builds(numero)
    build = reponse["data"].first
    suivi = "version #{numero} : envoi #{envoi ? etat_envoi(envoi) : 'absent'}, TestFlight #{build ? build.dig('attributes', 'processingState') : 'absente'}"
    info(suivi) unless suivi == @suivi
    @suivi = suivi
    return unless build
    etat = build.dig("attributes", "processingState")
    erreur!("Apple a refusé la version (#{etat}) : le détail est dans l'e-mail envoyé par Apple") if %w[FAILED INVALID].include?(etat)
    version = (reponse["included"] || []).find { |i| i["type"] == "preReleaseVersions" }&.dig("attributes", "version")
    [version, build["id"]] if etat == "VALID" && version
  end

  def envois(filtre)
    lire("v1/apps/#{@app_id}/buildUploads", filter: filtre, sort: "-uploadedDate", limit: 1)["data"]
  end

  def builds(numero)
    lire("v1/builds", filter: { app: @app_id, version: numero }, include: "preReleaseVersion", sort: "-uploadedDate", limit: 1)
  end

  def etat_envoi(envoi)
    envoi.dig("attributes", "state", "state")
  end

  def reproches(envoi)
    %w[errors warnings].flat_map { |genre| envoi.dig("attributes", "state", genre) || [] }
                       .map { |r| r.values_at("code", "description").compact.join(" : ") }.uniq.first(20).join("\n")
  end

  # Ce que Xcode Cloud reproche au code, pour corriger sans ouvrir App Store Connect.
  def problemes(execution)
    textes = liste("v1/ciBuildRuns/#{execution}/actions").flat_map do |action|
      liste("v1/ciBuildActions/#{action['id']}/issues").select { |i| %w[ERROR TEST_FAILURE].include?(i.dig("attributes", "issueType")) }
    end.map { |i| [i.dig("attributes", "message"), i.dig("attributes", "fileSource", "path")].compact.join(" - ") }
    textes.empty? ? "Journal : App Store Connect, l'application, Xcode Cloud." : textes.uniq.first(20).join("\n")
  end

  # Une coupure passagère du côté d'Apple ne doit pas faire perdre une compilation en cours.
  def attendre(quoi, minutes)
    fin = Time.now + minutes * 60
    coupures = 0
    while Time.now < fin
      begin
        resultat = yield
        return resultat if resultat
        coupures = 0
      rescue Spaceship::InternalServerError, Faraday::Error => e
        raise if (coupures += 1) > 10
        info("Apple ne répond pas (#{e.class}), nouvel essai")
      end
      sleep(30)
    end
    erreur!("Trop long : #{quoi} n'est pas terminée après #{minutes} minutes. Vérifiez dans App Store Connect, puis relancez")
  end

  def lien(objet, nom)
    objet.dig("relationships", nom, "data") || erreur!("Xcode Cloud n'indique pas #{nom} pour le workflow « #{objet.dig('attributes', 'name')} »")
  end

  def api
    Spaceship::ConnectAPI.client.tunes_request_client
  end

  def lire(chemin, parametres = {})
    api.get(chemin, parametres).body
  end

  def liste(chemin, parametres = {})
    api.get(chemin, { limit: 200 }.merge(parametres)).all_pages.flat_map { |page| page.body["data"] }
  end

  def info(texte)
    FastlaneCore::UI.message(texte)
  end

  def erreur!(texte)
    FastlaneCore::UI.user_error!(texte)
  end
end
