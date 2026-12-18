package fr.umontpellier.hai704i.comparateur.metier;

import java.util.Comparator;
import java.util.List;

public record ResultatComparaison(List<OffreComparee> offres, List<Incident> incidents) {

    public ResultatComparaison {
        offres = offres.stream()
                .sorted(Comparator.comparingLong(OffreComparee::prixTotalCentimes)
                        .thenComparing(OffreComparee::agence)
                        .thenComparing(OffreComparee::hotel))
                .toList();
        incidents = List.copyOf(incidents);
    }

    public boolean estComplet() {
        return incidents.isEmpty();
    }
}
