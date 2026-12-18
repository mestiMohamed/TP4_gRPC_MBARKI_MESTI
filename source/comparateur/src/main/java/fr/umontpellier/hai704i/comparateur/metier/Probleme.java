package fr.umontpellier.hai704i.comparateur.metier;

/** Ce qui peut mal tourner, dans le vocabulaire du comparateur (aucun statut gRPC ici). */
public enum Probleme {
    AGENCE_INJOIGNABLE("agence injoignable", true),
    DELAI_DEPASSE("délai dépassé, résultat inconnu", true),
    HOTEL_INJOIGNABLE("hôtel injoignable", false),
    HOTEL_TROP_LENT("hôtel trop lent", false),
    ACCES_REFUSE("accès refusé", false),
    DEMANDE_INVALIDE("demande invalide", false),
    OFFRE_INTROUVABLE("offre introuvable", false),
    CHAMBRE_DEJA_PRISE("chambre déjà prise", false),
    CLE_DEJA_UTILISEE("clé de réservation déjà utilisée pour une autre demande", false),
    ERREUR("erreur", false);

    private final String libelle;
    private final boolean resultatIncertain;

    Probleme(String libelle, boolean resultatIncertain) {
        this.libelle = libelle;
        this.resultatIncertain = resultatIncertain;
    }

    public String libelle() {
        return libelle;
    }

    /** Vrai si on ne sait pas si l'opération a eu lieu : on peut la rejouer avec la même clé. */
    public boolean resultatIncertain() {
        return resultatIncertain;
    }
}
