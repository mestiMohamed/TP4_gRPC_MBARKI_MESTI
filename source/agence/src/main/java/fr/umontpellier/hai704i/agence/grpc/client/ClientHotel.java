package fr.umontpellier.hai704i.agence.grpc.client;

import fr.umontpellier.hai704i.agence.configuration.ReglagesAgence;
import fr.umontpellier.hai704i.agence.configuration.ReglagesAgence.HotelConnu;
import fr.umontpellier.hai704i.agence.metier.DemandeRecherche;
import fr.umontpellier.hai704i.agence.metier.EchecHotel;
import fr.umontpellier.hai704i.agence.metier.EchecHotel.Cause;
import fr.umontpellier.hai704i.agence.metier.HotelDistant;
import fr.umontpellier.hai704i.agence.metier.OffreHotel;
import hai704i.hotel.contrat.v1.HotelServiceGrpc;
import hai704i.hotel.contrat.v1.Offre;
import hai704i.hotel.contrat.v1.RechercherOffresRequete;
import hai704i.hotel.contrat.v1.Sejour;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Metadata;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.MetadataUtils;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

public final class ClientHotel implements HotelDistant, AutoCloseable {

    private static final Metadata.Key<String> AGENCE_ID =
            Metadata.Key.of("x-agence-id", Metadata.ASCII_STRING_MARSHALLER);
    private static final Metadata.Key<String> AGENCE_SECRET =
            Metadata.Key.of("x-agence-secret", Metadata.ASCII_STRING_MARSHALLER);

    private final String nom;
    private final ManagedChannel canal;
    private final HotelServiceGrpc.HotelServiceBlockingStub stub;
    private final Duration deadlineRecherche;

    public ClientHotel(HotelConnu hotel, ReglagesAgence reglages) {
        this.nom = hotel.nom();
        this.deadlineRecherche = reglages.deadlineRecherche();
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
                .setSejour(Sejour.newBuilder()
                        .setArrivee(demande.arrivee().toString())
                        .setDepart(demande.depart().toString())
                        .setPersonnes(demande.personnes()));
        if (demande.prixMaximalCentimes() != null) {
            requete.setPrixMaximalCentimes(demande.prixMaximalCentimes());
        }
        try {
            var reponse = stub.withDeadlineAfter(deadlineRecherche.toMillis(), TimeUnit.MILLISECONDS)
                    .rechercherOffres(requete.build());
            return reponse.getOffresList().stream().map(this::versMetier).toList();
        } catch (StatusRuntimeException erreur) {
            throw traduire(erreur);
        }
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
