package fr.umontpellier.hai704i.agence.metier;

import fr.umontpellier.hai704i.agence.metier.EchecHotel.Cause;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public class ServiceOffres {

    private final Map<String, HotelReservable> hotels;

    public ServiceOffres(List<? extends HotelReservable> hotels) {
        this.hotels = hotels.stream().collect(Collectors.toUnmodifiableMap(HotelReservable::nom, Function.identity()));
    }

    public OffreHotel consulter(String hotel, String offreId, Sejour sejour) {
        return hotel(hotel).consulter(offreId, sejour);
    }

    public Photo photo(String hotel, String offreId) {
        return hotel(hotel).photo(offreId);
    }

    public ConfirmationReservation reserver(DemandeReservation demande) {
        return hotel(demande.hotel()).reserver(demande);
    }

    private HotelReservable hotel(String nom) {
        var hotel = hotels.get(nom);
        if (hotel == null) {
            throw new EchecHotel(nom, Cause.OFFRE_INCONNUE, "hôtel inconnu de cette agence");
        }
        return hotel;
    }
}
