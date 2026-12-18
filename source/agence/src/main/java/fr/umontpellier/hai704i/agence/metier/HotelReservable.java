package fr.umontpellier.hai704i.agence.metier;

public interface HotelReservable extends HotelDistant {

    OffreHotel consulter(String offreId, Sejour sejour) throws EchecHotel;

    Photo photo(String offreId) throws EchecHotel;

    ConfirmationReservation reserver(DemandeReservation demande) throws EchecHotel;
}
