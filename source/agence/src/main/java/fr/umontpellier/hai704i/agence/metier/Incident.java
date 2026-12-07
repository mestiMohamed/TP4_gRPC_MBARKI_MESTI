package fr.umontpellier.hai704i.agence.metier;

import fr.umontpellier.hai704i.agence.metier.EchecHotel.Cause;

public record Incident(String hotel, Cause cause, String detail) {

    public static Incident depuis(EchecHotel echec) {
        return new Incident(echec.hotel(), echec.cause(), echec.detail());
    }

    public boolean estUnePanne() {
        return cause.estUnePanne();
    }
}
