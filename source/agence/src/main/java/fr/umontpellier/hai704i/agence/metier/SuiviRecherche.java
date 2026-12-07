package fr.umontpellier.hai704i.agence.metier;

import java.util.List;

public interface SuiviRecherche {

    void offresRecues(String hotel, List<OffreHotel> offres);

    void incident(Incident incident);
}
