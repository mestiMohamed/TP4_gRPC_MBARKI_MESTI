package fr.umontpellier.hai704i.comparateur.metier;

public interface AgenceDistante {

    String nom();

    /** Prévient le suivi à chaque offre ou échec d'hôtel, puis rend la main. */
    void rechercher(Recherche recherche, SuiviComparaison suivi) throws EchecComparateur;

    OffreComparee consulter(OffreComparee offre, Sejour sejour) throws EchecComparateur;

    Photo photo(OffreComparee offre) throws EchecComparateur;

    Confirmation reserver(OffreComparee offre, Sejour sejour, Voyageur voyageur, String cleRejeu)
            throws EchecComparateur;
}
