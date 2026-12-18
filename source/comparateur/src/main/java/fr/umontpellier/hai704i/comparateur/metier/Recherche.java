package fr.umontpellier.hai704i.comparateur.metier;

public record Recherche(Sejour sejour, Long prixMaximalCentimes) {

    public Recherche {
        if (sejour == null) {
            throw new IllegalArgumentException("Il manque le séjour.");
        }
        if (prixMaximalCentimes != null && prixMaximalCentimes < 0) {
            throw new IllegalArgumentException("Le prix maximal ne peut pas être négatif.");
        }
    }
}
