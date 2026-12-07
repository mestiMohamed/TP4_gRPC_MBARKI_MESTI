package fr.umontpellier.hai704i.agence.metier;

public class EchecHotel extends RuntimeException {

    public enum Cause {
        INJOIGNABLE,
        TROP_LENT,
        ACCES_REFUSE,
        DEMANDE_INVALIDE,
        OFFRE_INCONNUE,
        CHAMBRE_DEJA_PRISE,
        CLE_DEJA_UTILISEE,
        ERREUR_HOTEL;

        public boolean estUnePanne() {
            return this == INJOIGNABLE || this == TROP_LENT || this == ERREUR_HOTEL;
        }
    }

    private final String hotel;
    private final Cause cause;
    private final String detail;

    public EchecHotel(String hotel, Cause cause, String detail) {
        super(hotel + " : " + cause + (detail == null || detail.isBlank() ? "" : " (" + detail + ")"));
        this.hotel = hotel;
        this.cause = cause;
        this.detail = detail == null ? "" : detail;
    }

    public String hotel() {
        return hotel;
    }

    public Cause cause() {
        return cause;
    }

    public String detail() {
        return detail;
    }
}
