package fr.umontpellier.hai704i.agence.grpc.serveur;

import fr.umontpellier.hai704i.agence.metier.DemandeRecherche;
import fr.umontpellier.hai704i.agence.metier.DemandeReservation;
import fr.umontpellier.hai704i.agence.metier.EchecHotel.Cause;
import fr.umontpellier.hai704i.agence.metier.Incident;
import fr.umontpellier.hai704i.agence.metier.OffreHotel;
import hai704i.agence.contrat.v1.CauseEchec;
import hai704i.agence.contrat.v1.EchecHotel;
import hai704i.agence.contrat.v1.EvenementRecherche;
import hai704i.agence.contrat.v1.Offre;
import hai704i.agence.contrat.v1.RechercherOffresRequete;
import hai704i.agence.contrat.v1.ReferenceOffre;
import hai704i.agence.contrat.v1.ReserverRequete;
import hai704i.agence.contrat.v1.Sejour;
import java.time.DateTimeException;
import java.time.LocalDate;

final class Conversions {

    private Conversions() {
    }

    static DemandeRecherche versDemande(RechercherOffresRequete requete) {
        var sejour = versMetier(requete.getSejour());
        Long plafond = requete.hasPrixMaximalCentimes() ? requete.getPrixMaximalCentimes() : null;
        return new DemandeRecherche(sejour.arrivee(), sejour.depart(), sejour.personnes(), plafond);
    }

    static DemandeReservation versDemande(ReserverRequete requete) {
        return new DemandeReservation(requete.getReference().getHotel(), requete.getReference().getOffre(),
                versMetier(requete.getSejour()), requete.getNom(), requete.getPrenom(), requete.getCleRejeu());
    }

    static fr.umontpellier.hai704i.agence.metier.Sejour versMetier(Sejour sejour) {
        return new fr.umontpellier.hai704i.agence.metier.Sejour(
                date(sejour.getArrivee(), "arrivée"), date(sejour.getDepart(), "départ"), sejour.getPersonnes());
    }

    private static LocalDate date(String texte, String quoi) {
        try {
            return LocalDate.parse(texte);
        } catch (DateTimeException erreur) {
            throw new IllegalArgumentException("Date d'" + quoi + " invalide (attendu AAAA-MM-JJ) : « " + texte + " »");
        }
    }

    static Offre versMessage(OffreHotel offre) {
        return Offre.newBuilder()
                .setReference(ReferenceOffre.newBuilder().setHotel(offre.hotel()).setOffre(offre.offreId()))
                .setNomHotel(offre.nomHotel())
                .setVille(offre.ville())
                .setEtoiles(offre.etoiles())
                .setTypeChambre(offre.typeChambre())
                .setNombreLits(offre.lits())
                .setPrixTotalCentimes(offre.prixTotalCentimes())
                .build();
    }

    static EvenementRecherche evenement(OffreHotel offre) {
        return EvenementRecherche.newBuilder().setOffre(versMessage(offre)).build();
    }

    static EvenementRecherche evenement(Incident incident) {
        return EvenementRecherche.newBuilder()
                .setEchec(EchecHotel.newBuilder()
                        .setHotel(incident.hotel())
                        .setCause(versMessage(incident.cause()))
                        .setDetail(incident.detail()))
                .build();
    }

    private static CauseEchec versMessage(Cause cause) {
        return switch (cause) {
            case INJOIGNABLE -> CauseEchec.CAUSE_ECHEC_HOTEL_INJOIGNABLE;
            case TROP_LENT -> CauseEchec.CAUSE_ECHEC_HOTEL_TROP_LENT;
            case ACCES_REFUSE -> CauseEchec.CAUSE_ECHEC_ACCES_REFUSE;
            case ERREUR_HOTEL -> CauseEchec.CAUSE_ECHEC_ERREUR_HOTEL;
            case DEMANDE_INVALIDE, OFFRE_INCONNUE, CHAMBRE_DEJA_PRISE, CLE_DEJA_UTILISEE ->
                    CauseEchec.CAUSE_ECHEC_DEMANDE_REFUSEE;
        };
    }
}
