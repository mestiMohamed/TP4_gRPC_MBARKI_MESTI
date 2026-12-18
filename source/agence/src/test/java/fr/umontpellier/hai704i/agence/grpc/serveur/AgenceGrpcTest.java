package fr.umontpellier.hai704i.agence.grpc.serveur;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.umontpellier.hai704i.agence.metier.ConfirmationReservation;
import fr.umontpellier.hai704i.agence.metier.DemandeRecherche;
import fr.umontpellier.hai704i.agence.metier.DemandeReservation;
import fr.umontpellier.hai704i.agence.metier.EchecHotel;
import fr.umontpellier.hai704i.agence.metier.EchecHotel.Cause;
import fr.umontpellier.hai704i.agence.metier.HotelReservable;
import fr.umontpellier.hai704i.agence.metier.OffreHotel;
import fr.umontpellier.hai704i.agence.metier.Photo;
import fr.umontpellier.hai704i.agence.metier.Sejour;
import fr.umontpellier.hai704i.agence.metier.ServiceOffres;
import fr.umontpellier.hai704i.agence.metier.ServiceRecherche;
import hai704i.agence.contrat.v1.AgenceServiceGrpc;
import hai704i.agence.contrat.v1.CauseEchec;
import hai704i.agence.contrat.v1.EvenementRecherche;
import hai704i.agence.contrat.v1.RechercherOffresRequete;
import hai704i.agence.contrat.v1.ReferenceOffre;
import hai704i.agence.contrat.v1.ReserverRequete;
import io.grpc.ManagedChannel;
import io.grpc.Server;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Le service gRPC de l'agence, appelé par un vrai stub sur un canal en mémoire (sans réseau). */
class AgenceGrpcTest {

    private static final hai704i.agence.contrat.v1.Sejour SEJOUR = hai704i.agence.contrat.v1.Sejour.newBuilder()
            .setArrivee("2027-01-10").setDepart("2027-01-12").setPersonnes(2).build();

    private final FauxHotel rapide = new FauxHotel("rapide", 0, null);
    private final FauxHotel lent = new FauxHotel("lent", 400, null);
    private final FauxHotel arrete = new FauxHotel("arrete", 0, Cause.INJOIGNABLE);

    private ExecutorService executeur;
    private Server serveur;
    private ManagedChannel canal;
    private AgenceServiceGrpc.AgenceServiceBlockingStub stub;

    @BeforeEach
    void demarrer() throws Exception {
        executeur = Executors.newCachedThreadPool();
        var hotels = List.of(lent, arrete, rapide);
        var service = new AgenceGrpc(new ServiceRecherche(List.copyOf(hotels), executeur), new ServiceOffres(hotels));
        String nom = InProcessServerBuilder.generateName();
        serveur = InProcessServerBuilder.forName(nom).directExecutor().addService(service).build().start();
        canal = InProcessChannelBuilder.forName(nom).directExecutor().build();
        stub = AgenceServiceGrpc.newBlockingStub(canal);
    }

    @AfterEach
    void arreter() throws Exception {
        canal.shutdownNow();
        serveur.shutdownNow().awaitTermination(2, TimeUnit.SECONDS);
        executeur.shutdownNow();
    }

    @Test
    void leFluxEnvoieLesOffresRapidesAvantCellesDuLentEtNommeLesEchecs() {
        var evenements = new ArrayList<EvenementRecherche>();
        stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .rechercherOffres(RechercherOffresRequete.newBuilder().setSejour(SEJOUR).build())
                .forEachRemaining(evenements::add);

        assertEquals(3, evenements.size());
        var hotelsDansLOrdre = evenements.stream()
                .map(e -> e.hasOffre() ? e.getOffre().getReference().getHotel() : e.getEchec().getHotel())
                .toList();
        assertEquals("lent", hotelsDansLOrdre.get(2), "l'hôtel lent arrive en dernier");
        var echec = evenements.stream().filter(EvenementRecherche::hasEchec).findFirst().orElseThrow().getEchec();
        assertEquals("arrete", echec.getHotel());
        assertEquals(CauseEchec.CAUSE_ECHEC_HOTEL_INJOIGNABLE, echec.getCause());
    }

    @Test
    void laCleDeRejeuArriveALHotelTelleQuelle() {
        var reponse = stub.reserver(reservation("rapide", "cle-du-comparateur-42"));

        assertEquals("cle-du-comparateur-42", rapide.derniereCle);
        assertEquals("REF-rapide-cle-du-comparateur-42", reponse.getReferenceReservation());
    }

    @Test
    void sansCleDeRejeuLAgenceRefuseSansEnInventerUne() {
        var erreur = assertThrows(StatusRuntimeException.class, () -> stub.reserver(reservation("rapide", "")));

        assertEquals(Status.Code.INVALID_ARGUMENT, erreur.getStatus().getCode());
        assertTrue(rapide.derniereCle == null, "l'hôtel n'a pas été appelé");
    }

    @Test
    void unHotelInconnuDeLAgenceDonneNotFound() {
        var erreur = assertThrows(StatusRuntimeException.class, () -> stub.reserver(reservation("fantome", "k")));

        assertEquals(Status.Code.NOT_FOUND, erreur.getStatus().getCode());
    }

    private static ReserverRequete reservation(String hotel, String cle) {
        return ReserverRequete.newBuilder()
                .setReference(ReferenceOffre.newBuilder().setHotel(hotel).setOffre("7"))
                .setSejour(SEJOUR).setNom("Dupont").setPrenom("Ana").setCleRejeu(cle)
                .build();
    }

    /** Un hôtel simulé : répond après une pause, ou échoue avec la cause donnée. */
    private static final class FauxHotel implements HotelReservable {
        private final String nom;
        private final long pauseMs;
        private final Cause panne;
        volatile String derniereCle;

        FauxHotel(String nom, long pauseMs, Cause panne) {
            this.nom = nom;
            this.pauseMs = pauseMs;
            this.panne = panne;
        }

        @Override
        public String nom() {
            return nom;
        }

        @Override
        public List<OffreHotel> rechercher(DemandeRecherche demande) {
            if (panne != null) {
                throw new EchecHotel(nom, panne, "simulé");
            }
            try {
                Thread.sleep(pauseMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return List.of(new OffreHotel(nom, "7", nom, "Montpellier", 3, "Double", 2, 21600));
        }

        @Override
        public OffreHotel consulter(String offreId, Sejour sejour) {
            return rechercher(null).get(0);
        }

        @Override
        public Photo photo(String offreId) {
            return new Photo(new byte[] {1, 2, 3}, "image/png");
        }

        @Override
        public ConfirmationReservation reserver(DemandeReservation demande) {
            derniereCle = demande.cleRejeu();
            return new ConfirmationReservation("REF-" + nom + "-" + demande.cleRejeu(), false);
        }
    }
}
