package fr.umontpellier.hai704i.comparateur.metier;

/** Une offre vue par le comparateur : identifiée par (agence, hôtel, offre). */
public record OffreComparee(String agence, String hotel, String offreId, String nomHotel, String ville,
                            int etoiles, String typeChambre, int lits, long prixTotalCentimes) {
}
