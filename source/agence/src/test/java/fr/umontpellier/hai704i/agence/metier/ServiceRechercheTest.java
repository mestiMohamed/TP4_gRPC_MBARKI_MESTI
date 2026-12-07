package fr.umontpellier.hai704i.agence.metier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.umontpellier.hai704i.agence.metier.EchecHotel.Cause;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class ServiceRechercheTest {

    private static final DemandeRecherche DEMANDE =
            new DemandeRecherche(LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 12), 2, null);

    private static HotelDistant hotelQuiRepond(String nom, long prix) {
        return new HotelDistant() {
            public String nom() { return nom; }
            public List<OffreHotel> rechercher(DemandeRecherche demande) {
                return List.of(new OffreHotel(nom, "7", nom, "Montpellier", 3, "Double", 2, prix));
            }
        };
    }

    private static HotelDistant hotelEnPanne(String nom, Cause cause) {
        return new HotelDistant() {
            public String nom() { return nom; }
            public List<OffreHotel> rechercher(DemandeRecherche demande) {
                throw new EchecHotel(nom, cause, "simulé");
            }
        };
    }

    @Test
    void unHotelEnPanneNEmpechePasLesAutresDeRepondre() {
        var service = new ServiceRecherche(List.of(
                hotelQuiRepond("a", 21600),
                hotelEnPanne("b", Cause.INJOIGNABLE),
                hotelEnPanne("c", Cause.TROP_LENT),
                hotelQuiRepond("d", 15000)), Executors.newCachedThreadPool());

        var resultat = service.rechercher(DEMANDE);

        assertEquals(2, resultat.offres().size());
        assertEquals(2, resultat.incidents().size());
        assertFalse(resultat.estComplet());
        assertTrue(resultat.incidents().stream().allMatch(Incident::estUnePanne));
        assertTrue(resultat.incidents().stream().anyMatch(i -> i.hotel().equals("b") && i.cause() == Cause.INJOIGNABLE));
        assertTrue(resultat.incidents().stream().anyMatch(i -> i.hotel().equals("c") && i.cause() == Cause.TROP_LENT));
    }

    @Test
    void unRefusNEstPasUnePanne() {
        var service = new ServiceRecherche(List.of(hotelEnPanne("a", Cause.ACCES_REFUSE)),
                Executors.newCachedThreadPool());

        var incident = service.rechercher(DEMANDE).incidents().get(0);

        assertEquals(Cause.ACCES_REFUSE, incident.cause());
        assertFalse(incident.estUnePanne());
    }

    @Test
    void aucunHotelEnPanneDonneUnResultatComplet() {
        var service = new ServiceRecherche(List.of(hotelQuiRepond("a", 1), hotelQuiRepond("b", 2)),
                Executors.newCachedThreadPool());

        var resultat = service.rechercher(DEMANDE);

        assertTrue(resultat.estComplet());
        assertEquals(2, resultat.offres().size());
    }
}
