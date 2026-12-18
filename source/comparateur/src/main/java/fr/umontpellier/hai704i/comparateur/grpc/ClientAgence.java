package fr.umontpellier.hai704i.comparateur.grpc;

import fr.umontpellier.hai704i.comparateur.configuration.ReglagesComparateur.AgenceConnue;
import fr.umontpellier.hai704i.comparateur.metier.AgenceDistante;
import fr.umontpellier.hai704i.comparateur.metier.Confirmation;
import fr.umontpellier.hai704i.comparateur.metier.EchecComparateur;
import fr.umontpellier.hai704i.comparateur.metier.Incident;
import fr.umontpellier.hai704i.comparateur.metier.OffreComparee;
import fr.umontpellier.hai704i.comparateur.metier.Photo;
import fr.umontpellier.hai704i.comparateur.metier.Probleme;
import fr.umontpellier.hai704i.comparateur.metier.Recherche;
import fr.umontpellier.hai704i.comparateur.metier.Sejour;
import fr.umontpellier.hai704i.comparateur.metier.SuiviComparaison;
import fr.umontpellier.hai704i.comparateur.metier.Voyageur;
import hai704i.agence.contrat.v1.AgenceServiceGrpc;
import hai704i.agence.contrat.v1.CauseEchec;
import hai704i.agence.contrat.v1.ConsulterOffreRequete;
import hai704i.agence.contrat.v1.EvenementRecherche;
import hai704i.agence.contrat.v1.Offre;
import hai704i.agence.contrat.v1.RechercherOffresRequete;
import hai704i.agence.contrat.v1.RecupererPhotoRequete;
import hai704i.agence.contrat.v1.ReferenceOffre;
import hai704i.agence.contrat.v1.ReserverRequete;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.StatusRuntimeException;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/** Seule classe (avec ClientsAgences) qui connaît le stub, les messages et les statuts gRPC de l'agence. */
public final class ClientAgence implements AgenceDistante, AutoCloseable {

    private final String nom;
    private final ManagedChannel canal;
    private final AgenceServiceGrpc.AgenceServiceBlockingStub stub;
    private final Duration deadlineRecherche;
    private final Duration deadlineReservation;

    public ClientAgence(AgenceConnue agence, Duration deadlineRecherche, Duration deadlineReservation) {
        this(agence.nom(), ManagedChannelBuilder.forTarget(agence.cible()).usePlaintext().build(),
                deadlineRecherche, deadlineReservation);
    }

    ClientAgence(String nom, ManagedChannel canal, Duration deadlineRecherche, Duration deadlineReservation) {
        this.nom = nom;
        this.canal = canal;
        this.stub = AgenceServiceGrpc.newBlockingStub(canal);
        this.deadlineRecherche = deadlineRecherche;
        this.deadlineReservation = deadlineReservation;
    }

    @Override
    public String nom() {
        return nom;
    }

    @Override
    public void rechercher(Recherche recherche, SuiviComparaison suivi) {
        var requete = RechercherOffresRequete.newBuilder().setSejour(versMessage(recherche.sejour()));
        if (recherche.prixMaximalCentimes() != null) {
            requete.setPrixMaximalCentimes(recherche.prixMaximalCentimes());
        }
        try {
            var flux = stub.withDeadlineAfter(deadlineRecherche.toMillis(), TimeUnit.MILLISECONDS)
                    .rechercherOffres(requete.build());
            while (flux.hasNext()) {
                EvenementRecherche evenement = flux.next();
                switch (evenement.getEvenementCase()) {
                    case OFFRE -> suivi.offre(versMetier(evenement.getOffre()));
                    case ECHEC -> suivi.incident(new Incident(nom, evenement.getEchec().getHotel(),
                            versMetier(evenement.getEchec().getCause()), evenement.getEchec().getDetail()));
                    case EVENEMENT_NOT_SET -> { /* événement d'une version plus récente du contrat : ignoré */ }
                }
            }
        } catch (StatusRuntimeException erreur) {
            throw traduire(erreur);
        }
    }

    @Override
    public OffreComparee consulter(OffreComparee offre, Sejour sejour) {
        var requete = ConsulterOffreRequete.newBuilder()
                .setReference(reference(offre)).setSejour(versMessage(sejour)).build();
        return appeler(() -> versMetier(stub.withDeadlineAfter(deadlineRecherche.toMillis(), TimeUnit.MILLISECONDS)
                .consulterOffre(requete).getOffre()));
    }

    @Override
    public Photo photo(OffreComparee offre) {
        var requete = RecupererPhotoRequete.newBuilder().setReference(reference(offre)).build();
        return appeler(() -> {
            var reponse = stub.withDeadlineAfter(deadlineRecherche.toMillis(), TimeUnit.MILLISECONDS)
                    .recupererPhoto(requete);
            return new Photo(reponse.getContenu().toByteArray(), reponse.getTypeMedia());
        });
    }

    @Override
    public Confirmation reserver(OffreComparee offre, Sejour sejour, Voyageur voyageur, String cleRejeu) {
        var requete = ReserverRequete.newBuilder()
                .setReference(reference(offre))
                .setSejour(versMessage(sejour))
                .setNom(voyageur.nom())
                .setPrenom(voyageur.prenom())
                .setCleRejeu(cleRejeu)
                .build();
        return appeler(() -> {
            var reponse = stub.withDeadlineAfter(deadlineReservation.toMillis(), TimeUnit.MILLISECONDS)
                    .reserver(requete);
            return new Confirmation(reponse.getReferenceReservation(), reponse.getRejeu());
        });
    }

    // ------------------------------------------------------------ conversions

    private <T> T appeler(Supplier<T> appel) {
        try {
            return appel.get();
        } catch (StatusRuntimeException erreur) {
            throw traduire(erreur);
        }
    }

    private static ReferenceOffre reference(OffreComparee offre) {
        return ReferenceOffre.newBuilder().setHotel(offre.hotel()).setOffre(offre.offreId()).build();
    }

    private static hai704i.agence.contrat.v1.Sejour versMessage(Sejour sejour) {
        return hai704i.agence.contrat.v1.Sejour.newBuilder()
                .setArrivee(sejour.arrivee().toString())
                .setDepart(sejour.depart().toString())
                .setPersonnes(sejour.personnes())
                .build();
    }

    private OffreComparee versMetier(Offre offre) {
        return new OffreComparee(nom, offre.getReference().getHotel(), offre.getReference().getOffre(),
                offre.getNomHotel(), offre.getVille(), offre.getEtoiles(), offre.getTypeChambre(),
                offre.getNombreLits(), offre.getPrixTotalCentimes());
    }

    private static Probleme versMetier(CauseEchec cause) {
        return switch (cause) {
            case CAUSE_ECHEC_HOTEL_INJOIGNABLE -> Probleme.HOTEL_INJOIGNABLE;
            case CAUSE_ECHEC_HOTEL_TROP_LENT -> Probleme.HOTEL_TROP_LENT;
            case CAUSE_ECHEC_ACCES_REFUSE -> Probleme.ACCES_REFUSE;
            case CAUSE_ECHEC_DEMANDE_REFUSEE -> Probleme.DEMANDE_INVALIDE;
            case CAUSE_ECHEC_ERREUR_HOTEL, CAUSE_ECHEC_NON_PRECISEE, UNRECOGNIZED -> Probleme.ERREUR;
        };
    }

    EchecComparateur traduire(StatusRuntimeException erreur) {
        Probleme probleme = switch (erreur.getStatus().getCode()) {
            case UNAVAILABLE -> Probleme.AGENCE_INJOIGNABLE;
            case DEADLINE_EXCEEDED -> Probleme.DELAI_DEPASSE;
            case UNAUTHENTICATED, PERMISSION_DENIED -> Probleme.ACCES_REFUSE;
            case INVALID_ARGUMENT -> Probleme.DEMANDE_INVALIDE;
            case NOT_FOUND -> Probleme.OFFRE_INTROUVABLE;
            case FAILED_PRECONDITION -> Probleme.CHAMBRE_DEJA_PRISE;
            case ALREADY_EXISTS -> Probleme.CLE_DEJA_UTILISEE;
            default -> Probleme.ERREUR;
        };
        String detail = erreur.getStatus().getDescription();
        return new EchecComparateur(probleme, nom + (detail == null ? "" : " (" + detail + ")"));
    }

    @Override
    public void close() {
        canal.shutdown();
        try {
            if (!canal.awaitTermination(2, TimeUnit.SECONDS)) {
                canal.shutdownNow();
            }
        } catch (InterruptedException interruption) {
            canal.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
