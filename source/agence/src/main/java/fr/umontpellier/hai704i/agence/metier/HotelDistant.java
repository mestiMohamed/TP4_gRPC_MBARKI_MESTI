package fr.umontpellier.hai704i.agence.metier;

import java.util.List;

public interface HotelDistant {

    String nom();

    List<OffreHotel> rechercher(DemandeRecherche demande) throws EchecHotel;
}
