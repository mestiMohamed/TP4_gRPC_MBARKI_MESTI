package fr.umontpellier.hai704i.agence.metier;

import java.util.List;

public record ResultatRecherche(List<OffreHotel> offres, List<Incident> incidents) {

    public ResultatRecherche {
        offres = List.copyOf(offres);
        incidents = List.copyOf(incidents);
    }

    public boolean estComplet() {
        return incidents.isEmpty();
    }
}
