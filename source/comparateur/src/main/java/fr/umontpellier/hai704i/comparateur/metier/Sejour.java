package fr.umontpellier.hai704i.comparateur.metier;

import java.time.LocalDate;

public record Sejour(LocalDate arrivee, LocalDate depart, int personnes) {

    public Sejour {
        if (arrivee == null || depart == null || !arrivee.isBefore(depart)) {
            throw new IllegalArgumentException("Le départ doit suivre l'arrivée.");
        }
        if (personnes < 1) {
            throw new IllegalArgumentException("Il faut au moins une personne.");
        }
    }
}
