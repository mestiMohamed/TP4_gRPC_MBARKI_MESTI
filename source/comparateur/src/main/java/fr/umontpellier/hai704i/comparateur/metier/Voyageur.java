package fr.umontpellier.hai704i.comparateur.metier;

public record Voyageur(String nom, String prenom) {

    public Voyageur {
        if (nom == null || nom.isBlank() || prenom == null || prenom.isBlank()) {
            throw new IllegalArgumentException("Le nom et le prénom sont obligatoires.");
        }
        nom = nom.strip();
        prenom = prenom.strip();
    }
}
