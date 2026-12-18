package fr.umontpellier.hai704i.agence.grpc.client;

import fr.umontpellier.hai704i.agence.configuration.ReglagesAgence;
import fr.umontpellier.hai704i.agence.configuration.ReglagesAgence.HotelConnu;
import fr.umontpellier.hai704i.agence.metier.ConfirmationReservation;
import fr.umontpellier.hai704i.agence.metier.DemandeRecherche;
import fr.umontpellier.hai704i.agence.metier.DemandeReservation;
import fr.umontpellier.hai704i.agence.metier.EchecHotel;
import fr.umontpellier.hai704i.agence.metier.EchecHotel.Cause;
import fr.umontpellier.hai704i.agence.metier.HotelReservable;
import fr.umontpellier.hai704i.agence.metier.OffreHotel;
import fr.umontpellier.hai704i.agence.metier.Photo;
import fr.umontpellier.hai704i.agence.metier.Sejour;
import hai704i.hotel.contrat.v1.ConsulterOffreRequete;
import hai704i.hotel.contrat.v1.HotelServiceGrpc;
import hai704i.hotel.contrat.v1.Offre;
import hai704i.hotel.contrat.v1.RecupererPhotoRequete;
import hai704i.hotel.contrat.v1.RechercherOffresRequete;
import hai704i.hotel.contrat.v1.ReserverRequete;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Metadata;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.MetadataUtils;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

public final class ClientHotel implements HotelReservable, AutoCloseable {

    private static final Metadata.Key<String> AGENCE_ID =
            Metadata.Key.of("x-agence-id", Metadata.ASCII_STRING_MARSHALLER);
    private static final Metadata.Key<String> AGENCE_SECRET =
            Metadata.Key.of("x-agence-secret", Metadata.ASCII_STRING_MARSHALLER);

    private final String nom;
    private final ManagedChannel canal;
    private final HotelServiceGrpc.HotelServiceBlockingStub stub;
    private final Duration deadlineRecherche;
    private final Duration deadlineReservation;

    public ClientHotel(HotelConnu hotel, ReglagesAgence reglages) {
        this.nom = hotel.nom();
        this.deadlineRecherche = reglages.deadlineRecherche();
        this.deadlineReservation = reglages.deadlineReservation();
        this.canal = ManagedChannelBuilder.forTarget(hotel.cible()).usePlaintext().build();

        Metadata identite = new Metadata();
        identite.put(AGENCE_ID, reglages.id());
        identite.put(AGENCE_SECRET, reglages.secret());
        this.stub = HotelServiceGrpc.newBlockingStub(canal)
                .withInterceptors(MetadataUtils.newAttachHeadersInterceptor(identite));
    }

    @Override
    public String nom() {
        return nom;
    }

    @Override
    public List<OffreHotel> rechercher(DemandeRecherche demande) {
        var requete = RechercherOffresRequete.newBuilder()
                .setSejour(versMessage(demande.arrivee(), demande.depart(), demande.personnes()));
        if (demande.prixMaximalCentimes() != null) {
            requete.setPrixMaximalCentimes(demande.prixMaximalCentimes());
        }
        return appeler(() -> stub.withDeadlineAfter(deadlineRecherche.toMillis(), TimeUnit.MILLISECONDS)
                .rechercherOffres(requete.build())
                .getOffresList().stream().map(this::versMetier).toList());
    }

    @Override
    public OffreHotel consulter(String offreId, Sejour sejour) {
        var requete = ConsulterOffreRequete.newBuilder()
                .setOffreId(offreId)
                .setSejour(versMessage(sejour.arrivee(), sejour.depart(), sejour.personnes()))
                .build();
        return appeler(() -> versMetier(stub.withDeadlineAfter(deadlineRecherche.toMillis(), TimeUnit.MILLISECONDS)
                .consulterOffre(requete).getOffre()));
    }

    @Override
    public Photo photo(String offreId) {
        var requete = RecupererPhotoRequete.newBuilder().setOffreId(offreId).build();
        return appeler(() -> {
            var reponse = stub.withDeadlineAfter(deadlineRecherche.toMillis(), TimeUnit.MILLISECONDS)
                    .recupererPhoto(requete);
            return new Photo(reponse.getContenu().toByteArray(), reponse.getTypeMedia());
        });
    }

    @Override
    public ConfirmationReservation reserver(DemandeReservation demande) {
        var sejour = demande.sejour();
        var requete = ReserverRequete.newBuilder()
                .setOffreId(demande.offreId())
                .setSejour(versMessage(sejour.arrivee(), sejour.depart(), sejour.personnes()))
                .setNom(demande.nom())
                .setPrenom(demande.prenom())
                .setCleRejeu(demande.cleRejeu())
                .build();
        return appeler(() -> {
            var reponse = stub.withDeadlineAfter(deadlineReservation.toMillis(), TimeUnit.MILLISECONDS)
                    .reserver(requete);
            return new ConfirmationReservation(reponse.getReference(), reponse.getRejeu());
        });
    }

    private <T> T appeler(Supplier<T> appel) {
        try {
            return appel.get();
        } catch (StatusRuntimeException erreur) {
            throw traduire(erreur);
        }
    }

    private static hai704i.hotel.contrat.v1.Sejour versMessage(LocalDate arrivee, LocalDate depart, int personnes) {
        return hai704i.hotel.contrat.v1.Sejour.newBuilder()
                .setArrivee(arrivee.toString())
                .setDepart(depart.toString())
                .setPersonnes(personnes)
                .build();
    }

    private OffreHotel versMetier(Offre offre) {
        var hotel = offre.getHotel();
        return new OffreHotel(nom, offre.getId(), hotel.getNom(), hotel.getAdresse().getVille(),
                hotel.getEtoiles(), offre.getTypeChambre(), offre.getNombreLits(), offre.getPrixTotalCentimes());
    }

    EchecHotel traduire(StatusRuntimeException erreur) {
        Cause cause = switch (erreur.getStatus().getCode()) {
            case UNAVAILABLE -> Cause.INJOIGNABLE;
            case DEADLINE_EXCEEDED -> Cause.TROP_LENT;
            case UNAUTHENTICATED, PERMISSION_DENIED -> Cause.ACCES_REFUSE;
            case INVALID_ARGUMENT -> Cause.DEMANDE_INVALIDE;
            case NOT_FOUND -> Cause.OFFRE_INCONNUE;
            case FAILED_PRECONDITION -> Cause.CHAMBRE_DEJA_PRISE;
            case ALREADY_EXISTS -> Cause.CLE_DEJA_UTILISEE;
            default -> Cause.ERREUR_HOTEL;
        };
        return new EchecHotel(nom, cause, erreur.getStatus().getDescription());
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
