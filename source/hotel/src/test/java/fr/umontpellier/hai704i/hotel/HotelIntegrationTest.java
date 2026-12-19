package fr.umontpellier.hai704i.hotel;

import fr.umontpellier.hai704i.hotel.grpc.ServeurHotel.ServeurActif;
import hai704i.hotel.contrat.v1.*;
import io.grpc.ManagedChannel;
import io.grpc.Metadata;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.netty.shaded.io.grpc.netty.NettyChannelBuilder;
import io.grpc.reflection.v1.ServerReflectionGrpc;
import io.grpc.reflection.v1.ServerReflectionRequest;
import io.grpc.reflection.v1.ServerReflectionResponse;
import io.grpc.stub.MetadataUtils;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class HotelIntegrationTest {
    @TempDir Path temporaire;
    private static final LocalDate ARRIVEE = LocalDate.now(ZoneId.of("Europe/Paris")).plusDays(30);
    private static final Sejour SEJOUR = Sejour.newBuilder().setArrivee(ARRIVEE.toString())
            .setDepart(ARRIVEE.plusDays(2).toString()).setPersonnes(2).build();
    private static final RechercherOffresRequete RECHERCHE =
            RechercherOffresRequete.newBuilder().setSejour(SEJOUR).build();

    @Test
    void deuxServeursReflexionRechercheOffreEtPhoto() throws Exception {
        try (var premier = hotel("peyrou", 0, 12000); var autre = hotel("roch", 500, 14000);
             var a = new Client(premier); var b = new Client(autre)) {
            assertNotEquals(a.port, b.port);
            verifierReflexion(a);
            verifierReflexion(b);
            var atlas = a.stub("agence-a", "demo-agence-a");
            var zenith = a.stub("agence-b", "demo-agence-b");
            var doublePeyrou = atlas.rechercherOffres(RECHERCHE).getOffres(0);
            assertEquals("Hôtel du Peyrou", doublePeyrou.getHotel().getNom());
            assertTrue(doublePeyrou.getPetitDejeunerInclus());
            assertEquals(21600, doublePeyrou.getPrixTotalCentimes());
            assertEquals(1, atlas.rechercherOffres(RECHERCHE.toBuilder()
                    .setPrixMaximalCentimes(21600).build()).getOffresCount());
            var simple = ConsulterOffreRequete.newBuilder().setOffreId("1")
                    .setSejour(SEJOUR.toBuilder().setPersonnes(1)).build();
            assertFalse(atlas.consulterOffre(simple).getOffre().getPetitDejeunerInclus());
            assertEquals(25200, zenith.rechercherOffres(RECHERCHE).getOffres(0).getPrixTotalCentimes());
            var offreRoch = b.stub("agence-a", "demo-agence-a").rechercherOffres(RECHERCHE).getOffres(0);
            assertEquals("roch", offreRoch.getHotel().getId());
            assertEquals(25200, offreRoch.getPrixTotalCentimes());
            assertEquals(0, atlas.rechercherOffres(RECHERCHE.toBuilder().setPrixMaximalCentimes(0).build())
                    .getOffresCount());
            statut(Status.Code.DEADLINE_EXCEEDED, () -> b.stub("agence-a", "demo-agence-a")
                    .withDeadlineAfter(25, TimeUnit.MILLISECONDS).rechercherOffres(RECHERCHE));
            var detail = ConsulterOffreRequete.newBuilder().setOffreId("7").setSejour(SEJOUR);
            assertEquals(doublePeyrou, atlas.consulterOffre(detail.build()).getOffre());
            statut(Status.Code.NOT_FOUND, () -> atlas.consulterOffre(detail.setOffreId("absente").build()));
            var photo = atlas.recupererPhoto(RecupererPhotoRequete.newBuilder().setOffreId("7").build());
            assertEquals("image/jpeg", photo.getTypeMedia());
            var fichierPhoto = Files.write(temporaire.resolve("chambre.jpg"), photo.getContenu().toByteArray());
            assertNotNull(ImageIO.read(fichierPhoto.toFile()));
        }
    }

    @Test
    void authentificationRefusRejeuEtPersistance() throws Exception {
        var demande = reservation("cle-durable");
        String reference;
        try (var hotel = hotel("durable", 0, 12000); var client = new Client(hotel)) {
            var a = client.stub("agence-a", "demo-agence-a");
            statut(Status.Code.UNAUTHENTICATED, () -> client.stub(null, null).reserver(demande));
            statut(Status.Code.UNAUTHENTICATED, () -> client.stub("agence-a", "incorrect").reserver(demande));
            statut(Status.Code.UNAUTHENTICATED, () -> client.stub("inconnue", "incorrect").reserver(demande));
            statut(Status.Code.PERMISSION_DENIED, () -> client.stub("agence-lecture", "demo-lecture").reserver(demande));
            statut(Status.Code.INVALID_ARGUMENT, () -> a.reserver(demande.toBuilder()
                    .setSejour(SEJOUR.toBuilder().setDepart(ARRIVEE.minusDays(1).toString())).build()));
            statut(Status.Code.INVALID_ARGUMENT, () -> a.reserver(demande.toBuilder()
                    .setSejour(SEJOUR.toBuilder().setPersonnes(3)).build()));
            statut(Status.Code.NOT_FOUND, () -> a.reserver(demande.toBuilder().setOffreId("absente").build()));
            assertEquals(0, lignes(hotel));
            var premiere = a.reserver(demande);
            reference = premiere.getReference();
            assertFalse(reference.isBlank());
            assertFalse(premiere.getRejeu());
            var rejeu = a.reserver(demande);
            assertEquals(reference, rejeu.getReference());
            assertTrue(rejeu.getRejeu());
            statut(Status.Code.ALREADY_EXISTS, () -> a.reserver(demande.toBuilder().setNom("Autre").build()));
            statut(Status.Code.FAILED_PRECONDITION, () -> a.reserver(reservation("autre-cle")));
            assertEquals(0, a.rechercherOffres(RECHERCHE).getOffresCount());
            assertEquals(1, lignes(hotel));
        }
        try (var hotel = hotel("durable", 0, 12000); var client = new Client(hotel)) {
            var a = client.stub("agence-a", "demo-agence-a");
            var apres = a.reserver(demande);
            assertEquals(reference, apres.getReference());
            assertTrue(apres.getRejeu());
            assertEquals(1, lignes(hotel));
            var adjacent = demande.toBuilder().setCleRejeu("sejour-adjacent").setSejour(
                    SEJOUR.toBuilder().setArrivee(SEJOUR.getDepart())
                            .setDepart(ARRIVEE.plusDays(3).toString())).build();
            assertFalse(a.reserver(adjacent).getRejeu());
            assertEquals(2, lignes(hotel));
        }
    }

    @Test
    void refuserLesDatesPasseesSansEcriture() throws Exception {
        try (var hotel = hotel("passe", 0, 12000); var client = new Client(hotel)) {
            var agence = client.stub("agence-a", "demo-agence-a");
            var passe = SEJOUR.toBuilder().setArrivee("2025-01-01").setDepart("2025-01-03").build();
            statut(Status.Code.INVALID_ARGUMENT, () -> agence.rechercherOffres(
                    RECHERCHE.toBuilder().setSejour(passe).build()));
            statut(Status.Code.INVALID_ARGUMENT, () -> agence.consulterOffre(
                    ConsulterOffreRequete.newBuilder().setOffreId("7").setSejour(passe).build()));
            statut(Status.Code.INVALID_ARGUMENT, () -> agence.reserver(
                    reservation("passe").toBuilder().setSejour(passe).build()));
            assertEquals(0, lignes(hotel));
        }
    }

    @Test
    void reservationsConcurrentesSurLaMemeChambre() throws Exception {
        try (var hotel = hotel("concurrence", 0, 12000); var client = new Client(hotel)) {
            var agence = client.stub("agence-a", "demo-agence-a");
            var depart = new java.util.concurrent.CountDownLatch(1);
            var groupe = java.util.concurrent.Executors.newFixedThreadPool(2);
            try {
                var appels = new java.util.ArrayList<java.util.concurrent.Future<Status.Code>>();
                for (String cle : java.util.List.of("premiere", "seconde")) {
                    appels.add(groupe.submit(() -> {
                        depart.await();
                        try {
                            agence.reserver(reservation(cle));
                            return Status.Code.OK;
                        } catch (StatusRuntimeException refus) {
                            return refus.getStatus().getCode();
                        }
                    }));
                }
                depart.countDown();
                var resultats = java.util.List.of(appels.get(0).get(25, TimeUnit.SECONDS),
                        appels.get(1).get(25, TimeUnit.SECONDS));
                assertTrue(resultats.contains(Status.Code.OK));
                assertTrue(resultats.contains(Status.Code.FAILED_PRECONDITION));
                assertEquals(1, lignes(hotel));
            } finally {
                groupe.shutdownNow();
            }
        }
    }

    private ConfigurableApplicationContext hotel(String id, long attente, long prixDouble) {
        String base = temporaire.resolve(id).toAbsolutePath().toString().replace('\\', '/');
        return new SpringApplicationBuilder(HotelApplication.class).registerShutdownHook(false).run(
                "--hotel.port=0", "--hotel.id=" + id,
                "--hotel.latence-ms=" + attente, "--hotel.prix-double-centimes=" + prixDouble,
                "--spring.datasource.url=jdbc:h2:file:" + base,
                "--spring.main.banner-mode=off", "--logging.level.root=warn");
    }

    private static int lignes(ConfigurableApplicationContext hotel) throws Exception {
        try (var connexion = hotel.getBean(javax.sql.DataSource.class).getConnection();
             var instruction = connexion.createStatement();
             var resultat = instruction.executeQuery("select count(*) from reservations")) {
            assertTrue(resultat.next());
            return resultat.getInt(1);
        }
    }

    private static ReserverRequete reservation(String cle) {
        return ReserverRequete.newBuilder().setOffreId("7").setSejour(SEJOUR)
                .setNom("Exemple").setPrenom("Camille").setCleRejeu(cle).build();
    }

    private static void statut(Status.Code code, org.junit.jupiter.api.function.Executable action) {
        assertEquals(code, assertThrows(StatusRuntimeException.class, action).getStatus().getCode());
    }

    private static void verifierReflexion(Client client) throws Exception {
        var retour = new CompletableFuture<ServerReflectionResponse>();
        var requetes = ServerReflectionGrpc.newStub(client.canal).withDeadlineAfter(20, TimeUnit.SECONDS)
                .serverReflectionInfo(new StreamObserver<>() {
                    public void onNext(ServerReflectionResponse valeur) { retour.complete(valeur); }
                    public void onError(Throwable erreur) { retour.completeExceptionally(erreur); }
                    public void onCompleted() {}
                });
        requetes.onNext(ServerReflectionRequest.newBuilder().setListServices("").build());
        requetes.onCompleted();
        assertTrue(retour.get(20, TimeUnit.SECONDS).getListServicesResponse().getServiceList().stream()
                .anyMatch(service -> service.getName().equals(HotelServiceGrpc.SERVICE_NAME)));
    }

    private static class Client implements AutoCloseable {
        private final int port;
        private final ManagedChannel canal;

        Client(ConfigurableApplicationContext hotel) {
            port = hotel.getBean(ServeurActif.class).serveur().getPort();
            canal = NettyChannelBuilder.forAddress("127.0.0.1", port).usePlaintext().build();
        }

        HotelServiceGrpc.HotelServiceBlockingStub stub(String id, String secret) {
            var entetes = new Metadata();
            if (id != null) {
                entetes.put(Metadata.Key.of("x-agence-id", Metadata.ASCII_STRING_MARSHALLER), id);
            }
            if (secret != null) {
                entetes.put(Metadata.Key.of("x-agence-secret", Metadata.ASCII_STRING_MARSHALLER), secret);
            }
            return HotelServiceGrpc.newBlockingStub(canal).withInterceptors(
                    MetadataUtils.newAttachHeadersInterceptor(entetes)).withDeadlineAfter(20, TimeUnit.SECONDS);
        }

        @Override public void close() throws InterruptedException {
            canal.shutdownNow().awaitTermination(3, TimeUnit.SECONDS);
        }
    }
}
