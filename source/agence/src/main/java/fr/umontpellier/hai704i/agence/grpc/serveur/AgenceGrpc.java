package fr.umontpellier.hai704i.agence.grpc.serveur;

import fr.umontpellier.hai704i.agence.metier.EchecHotel;
import fr.umontpellier.hai704i.agence.metier.Incident;
import fr.umontpellier.hai704i.agence.metier.OffreHotel;
import fr.umontpellier.hai704i.agence.metier.ServiceOffres;
import fr.umontpellier.hai704i.agence.metier.ServiceRecherche;
import fr.umontpellier.hai704i.agence.metier.SuiviRecherche;
import com.google.protobuf.ByteString;
import hai704i.agence.contrat.v1.AgenceServiceGrpc;
import hai704i.agence.contrat.v1.ConsulterOffreReponse;
import hai704i.agence.contrat.v1.ConsulterOffreRequete;
import hai704i.agence.contrat.v1.EvenementRecherche;
import hai704i.agence.contrat.v1.RechercherOffresRequete;
import hai704i.agence.contrat.v1.RecupererPhotoReponse;
import hai704i.agence.contrat.v1.RecupererPhotoRequete;
import hai704i.agence.contrat.v1.ReserverReponse;
import hai704i.agence.contrat.v1.ReserverRequete;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;
import java.util.List;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class AgenceGrpc extends AgenceServiceGrpc.AgenceServiceImplBase {

    private static final Logger JOURNAL = LoggerFactory.getLogger(AgenceGrpc.class);

    private final ServiceRecherche recherche;
    private final ServiceOffres offres;

    public AgenceGrpc(ServiceRecherche recherche, ServiceOffres offres) {
        this.recherche = recherche;
        this.offres = offres;
    }

    // ------------------------------------------------------------ flux serveur

    @Override
    public void rechercherOffres(RechercherOffresRequete requete, StreamObserver<EvenementRecherche> reponse) {
        var flux = (ServerCallStreamObserver<EvenementRecherche>) reponse;
        flux.setOnCancelHandler(() -> JOURNAL.info("Recherche : annulée par le comparateur"));

        var demande = calculer(flux, () -> Conversions.versDemande(requete));
        if (demande == null) {
            return;
        }
        var envoi = new EnvoiDuFlux(flux);
        recherche.rechercher(demande, envoi);

        if (flux.isCancelled()) {
            JOURNAL.info("Recherche : arrêtée, {} événement(s) envoyé(s), {} non envoyé(s)", envoi.envoyes, envoi.abandonnes);
            return;
        }
        flux.onCompleted();
        JOURNAL.info("Recherche : terminée, {} événement(s) envoyé(s)", envoi.envoyes);
    }

    /**
     * Reçoit les réponses des hôtels depuis plusieurs fils à la fois et les envoie
     * une par une : un StreamObserver n'accepte pas deux onNext simultanés.
     */
    private static final class EnvoiDuFlux implements SuiviRecherche {
        private final ServerCallStreamObserver<EvenementRecherche> flux;
        private int envoyes;
        private int abandonnes;

        EnvoiDuFlux(ServerCallStreamObserver<EvenementRecherche> flux) {
            this.flux = flux;
        }

        @Override
        public synchronized void offresRecues(String hotel, List<OffreHotel> recues) {
            for (var offre : recues) {
                envoyer(Conversions.evenement(offre), hotel + " offre " + offre.offreId());
            }
        }

        @Override
        public synchronized void incident(Incident incident) {
            envoyer(Conversions.evenement(incident), incident.hotel() + " " + incident.cause());
        }

        private void envoyer(EvenementRecherche evenement, String resume) {
            if (flux.isCancelled()) {
                abandonnes++;
                return;
            }
            flux.onNext(evenement);
            envoyes++;
            JOURNAL.info("Recherche : envoyé {}", resume);
        }
    }

    // ------------------------------------------------------------ appels unaires

    @Override
    public void consulterOffre(ConsulterOffreRequete requete, StreamObserver<ConsulterOffreReponse> reponse) {
        repondre(reponse, () -> {
            var offre = offres.consulter(requete.getReference().getHotel(), requete.getReference().getOffre(),
                    Conversions.versMetier(requete.getSejour()));
            return ConsulterOffreReponse.newBuilder().setOffre(Conversions.versMessage(offre)).build();
        });
    }

    @Override
    public void recupererPhoto(RecupererPhotoRequete requete, StreamObserver<RecupererPhotoReponse> reponse) {
        repondre(reponse, () -> {
            var photo = offres.photo(requete.getReference().getHotel(), requete.getReference().getOffre());
            return RecupererPhotoReponse.newBuilder()
                    .setContenu(ByteString.copyFrom(photo.contenu()))
                    .setTypeMedia(photo.typeMedia())
                    .build();
        });
    }

    @Override
    public void reserver(ReserverRequete requete, StreamObserver<ReserverReponse> reponse) {
        repondre(reponse, () -> {
            var demande = Conversions.versDemande(requete);
            var confirmation = offres.reserver(demande);
            JOURNAL.info("Réservation {} chez {} : référence {}{}", demande.offreId(), demande.hotel(),
                    confirmation.reference(), confirmation.rejeu() ? " (rejeu)" : "");
            return ReserverReponse.newBuilder()
                    .setReferenceReservation(confirmation.reference())
                    .setRejeu(confirmation.rejeu())
                    .build();
        });
    }

    // ------------------------------------------------------------ commun

    /** Calcule la réponse, PUIS l'envoie : onError et onCompleted ne se suivent jamais. */
    private static <T> void repondre(StreamObserver<T> reponse, Supplier<T> calcul) {
        T resultat = calculer(reponse, calcul);
        if (resultat == null) {
            return;
        }
        reponse.onNext(resultat);
        reponse.onCompleted();
    }

    /** Renvoie le résultat, ou null après avoir terminé l'appel par un statut d'erreur. */
    private static <T> T calculer(StreamObserver<?> reponse, Supplier<T> calcul) {
        try {
            return calcul.get();
        } catch (RuntimeException erreur) {
            reponse.onError(versStatut(erreur));
            return null;
        }
    }

    static StatusRuntimeException versStatut(RuntimeException erreur) {
        if (erreur instanceof EchecHotel echec) {
            Status status = switch (echec.cause()) {
                case INJOIGNABLE -> Status.UNAVAILABLE;
                case TROP_LENT -> Status.DEADLINE_EXCEEDED;
                case ACCES_REFUSE -> Status.PERMISSION_DENIED;
                case DEMANDE_INVALIDE -> Status.INVALID_ARGUMENT;
                case OFFRE_INCONNUE -> Status.NOT_FOUND;
                case CHAMBRE_DEJA_PRISE -> Status.FAILED_PRECONDITION;
                case CLE_DEJA_UTILISEE -> Status.ALREADY_EXISTS;
                case ERREUR_HOTEL -> Status.INTERNAL;
            };
            return status.withDescription(echec.getMessage()).asRuntimeException();
        }
        if (erreur instanceof IllegalArgumentException) {
            return Status.INVALID_ARGUMENT.withDescription(erreur.getMessage()).asRuntimeException();
        }
        JOURNAL.error("Erreur interne de l'agence", erreur);
        return Status.INTERNAL.withDescription("Erreur interne de l'agence.").asRuntimeException();
    }
}
