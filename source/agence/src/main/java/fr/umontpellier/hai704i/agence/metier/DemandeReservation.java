package fr.umontpellier.hai704i.agence.metier;

public record DemandeReservation(String hotel, String offreId, Sejour sejour,
                                 String nom, String prenom, String cleRejeu) {

    public DemandeReservation {
        hotel = obligatoire(hotel, "l'hôtel");
        offreId = obligatoire(offreId, "l'offre");
        nom = obligatoire(nom, "le nom");
        prenom = obligatoire(prenom, "le prénom");
        cleRejeu = obligatoire(cleRejeu, "la clé de rejeu (fabriquée par le comparateur)");
        if (sejour == null) {
            throw new IllegalArgumentException("Il manque le séjour.");
        }
    }

    private static String obligatoire(String valeur, String quoi) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException("Il manque " + quoi + ".");
        }
        return valeur;
    }
}
