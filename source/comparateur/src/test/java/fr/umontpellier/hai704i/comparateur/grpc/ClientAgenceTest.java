package fr.umontpellier.hai704i.comparateur.grpc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import fr.umontpellier.hai704i.comparateur.metier.EchecComparateur;
import fr.umontpellier.hai704i.comparateur.metier.Incident;
import fr.umontpellier.hai704i.comparateur.metier.OffreComparee;
import fr.umontpellier.hai704i.comparateur.metier.Probleme;
import fr.umontpellier.hai704i.comparateur.metier.Recherche;
import fr.umontpellier.hai704i.comparateur.metier.Sejour;
import fr.umontpellier.hai704i.comparateur.metier.SuiviComparaison;
import fr.umontpellier.hai704i.comparateur.metier.Voyageur;
import hai704i.agence.contrat.v1.AgenceServiceGrpc;
import hai704i.agence.contrat.v1.CauseEchec;
import hai704i.agence.contrat.v1.EchecHotel;
import hai704i.agence.contrat.v1.EvenementRecherche;
import hai704i.agence.contrat.v1.Offre;
import hai704i.agence.contrat.v1.RechercherOffresRequete;
import hai704i.agence.contrat.v1.ReferenceOffre;
import hai704i.agence.contrat.v1.ReserverReponse;
import hai704i.agence.contrat.v1.ReserverRequete;
import io.grpc.ManagedChannel;
import io.grpc.Server;
import io.grpc.Status;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.StreamObserver;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** La couche client du comparateur face à une fausse agence gRPC, sur un canal en mémoire. */
class ClientAgenceTest {

    private static final Sejour SEJOUR = new Sejour(LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 12), 2);

    private Server serveur;
    private ManagedChannel canal;
    private ClientAgence client;
    private volatile String cleRecue;

    /** Une fausse agence : une offre, puis un échec d'hôtel, puis OK ; la réservation est refusée. */
    private final AgenceServiceGrpc.AgenceServiceImplBase fausseAgence = new AgenceServiceGrpc.AgenceServiceImplBase() {
        @Override
        public void rechercherOffres(RechercherOffresRequete requete, StreamObserver<EvenementRecherche> reponse) {
            reponse.onNext(EvenementRecherche.newBuilder().setOffre(Offre.newBuilder()
                    .setReference(ReferenceOffre.newBuilder().setHotel("peyrou").setOffre("7"))
                    .setNomHotel("Hôtel du Peyrou").setPrixTotalCentimes(21600)).build());
            reponse.onNext(EvenementRecherche.newBuilder().setEchec(EchecHotel.newBuilder()
                    .setHotel("hotel-lent").setCause(CauseEchec.CAUSE_ECHEC_HOTEL_TROP_LENT)).build());
            reponse.onCompleted();
        }

        @Override
        public void reserver(ReserverRequete requete, StreamObserver<ReserverReponse> reponse) {
            cleRecue = requete.getCleRejeu();
            reponse.onError(Status.FAILED_PRECONDITION.withDescription("chambre prise").asRuntimeException());
        }
    };

    @BeforeEach
    void demarrer() throws Exception {
        String nom = InProcessServerBuilder.generateName();
        serveur = InProcessServerBuilder.forName(nom).directExecutor().addService(fausseAgence).build().start();
        canal = InProcessChannelBuilder.forName(nom).directExecutor().build();
        client = new ClientAgence("agence-a", canal, Duration.ofSeconds(5), Duration.ofSeconds(5));
    }

    @AfterEach
    void arreter() {
        canal.shutdownNow();
        serveur.shutdownNow();
    }

    @Test
    void leFluxEstTraduitEnOffresEtIncidentsDuComparateur() {
        var offres = new ArrayList<OffreComparee>();
        var incidents = new ArrayList<Incident>();
        client.rechercher(new Recherche(SEJOUR, null), new SuiviComparaison() {
            public void offre(OffreComparee offre) { offres.add(offre); }
            public void incident(Incident incident) { incidents.add(incident); }
        });

        assertEquals(1, offres.size());
        assertEquals(List.of("agence-a", "peyrou", "7"),
                List.of(offres.get(0).agence(), offres.get(0).hotel(), offres.get(0).offreId()));
        assertEquals(21600, offres.get(0).prixTotalCentimes());
        assertEquals("agence-a / hotel-lent", incidents.get(0).source());
        assertEquals(Probleme.HOTEL_TROP_LENT, incidents.get(0).probleme());
    }

    @Test
    void unStatutGrpcDevientUnProblemeDuComparateurEtLaCleEstTransmise() {
        var offre = new OffreComparee("agence-a", "peyrou", "7", "Peyrou", "Montpellier", 4, "Double", 2, 21600);

        var echec = assertThrows(EchecComparateur.class,
                () -> client.reserver(offre, SEJOUR, new Voyageur("Dupont", "Ana"), "cle-42"));

        assertEquals(Probleme.CHAMBRE_DEJA_PRISE, echec.probleme());
        assertEquals("cle-42", cleRecue);
    }

    @Test
    void uneAgenceArreteeDonneAgenceInjoignable() {
        serveur.shutdownNow();

        var echec = assertThrows(EchecComparateur.class,
                () -> client.rechercher(new Recherche(SEJOUR, null), new SuiviComparaison() {
                    public void offre(OffreComparee offre) { }
                    public void incident(Incident incident) { }
                }));

        assertEquals(Probleme.AGENCE_INJOIGNABLE, echec.probleme());
    }
}
