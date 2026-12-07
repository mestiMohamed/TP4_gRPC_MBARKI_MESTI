package fr.umontpellier.hai704i.agence.metier;

import java.time.LocalDate;

public record DemandeRecherche(LocalDate arrivee, LocalDate depart, int personnes, Long prixMaximalCentimes) {

    public DemandeRecherche {
        if (arrivee == null || depart == null || !arrivee.isBefore(depart)) {
            throw new IllegalArgumentException("Le départ doit suivre l'arrivée.");
        }
        if (personnes < 1) {
            throw new IllegalArgumentException("Il faut au moins une personne.");
        }
        if (prixMaximalCentimes != null && prixMaximalCentimes < 0) {
            throw new IllegalArgumentException("Le prix maximal ne peut pas être négatif.");
        }
    }
}
