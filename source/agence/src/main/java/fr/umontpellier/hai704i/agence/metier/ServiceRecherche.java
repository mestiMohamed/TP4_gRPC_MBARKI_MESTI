package fr.umontpellier.hai704i.agence.metier;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public class ServiceRecherche {

    private final List<HotelDistant> hotels;
    private final Executor executeur;

    public ServiceRecherche(List<HotelDistant> hotels, Executor executeur) {
        this.hotels = List.copyOf(hotels);
        this.executeur = executeur;
    }

    public void rechercher(DemandeRecherche demande, SuiviRecherche suivi) {
        var appels = hotels.stream()
                .map(hotel -> CompletableFuture.runAsync(() -> interroger(hotel, demande, suivi), executeur))
                .toArray(CompletableFuture[]::new);
        CompletableFuture.allOf(appels).join();
    }

    public ResultatRecherche rechercher(DemandeRecherche demande) {
        var offres = new ArrayList<OffreHotel>();
        var incidents = new ArrayList<Incident>();
        rechercher(demande, new SuiviRecherche() {
            @Override
            public synchronized void offresRecues(String hotel, List<OffreHotel> recues) {
                offres.addAll(recues);
            }

            @Override
            public synchronized void incident(Incident incident) {
                incidents.add(incident);
            }
        });
        return new ResultatRecherche(offres, incidents);
    }

    private static void interroger(HotelDistant hotel, DemandeRecherche demande, SuiviRecherche suivi) {
        List<OffreHotel> offres;
        try {
            offres = hotel.rechercher(demande);
        } catch (EchecHotel echec) {
            suivi.incident(Incident.depuis(echec));
            return;
        } catch (RuntimeException inattendue) {
            suivi.incident(new Incident(hotel.nom(), EchecHotel.Cause.ERREUR_HOTEL,
                    "erreur inattendue : " + inattendue));
            return;
        }
        suivi.offresRecues(hotel.nom(), offres);
    }
}
