package fr.umontpellier.hai704i.comparateur.metier;

/** Un échec pendant une recherche. hotel vaut null quand c'est toute l'agence qui a échoué. */
public record Incident(String agence, String hotel, Probleme probleme, String detail) {

    public String source() {
        return hotel == null ? agence : agence + " / " + hotel;
    }
}
