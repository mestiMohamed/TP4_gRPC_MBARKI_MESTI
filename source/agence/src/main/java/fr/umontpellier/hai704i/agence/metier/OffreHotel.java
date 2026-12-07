package fr.umontpellier.hai704i.agence.metier;

public record OffreHotel(String hotel, String offreId, String nomHotel, String ville, int etoiles,
                         String typeChambre, int lits, long prixTotalCentimes) {
}
