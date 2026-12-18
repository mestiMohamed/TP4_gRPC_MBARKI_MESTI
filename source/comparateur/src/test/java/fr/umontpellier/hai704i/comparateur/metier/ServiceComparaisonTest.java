package fr.umontpellier.hai704i.comparateur.metier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

/** Le métier du comparateur, sans réseau : des agences simulées. */
class ServiceComparaisonTest {

    private static final Sejour SEJOUR = new Sejour(LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 12), 2);
    private static final Recherche RECHERCHE = new Recherche(SEJOUR, null);
    private static final SuiviComparaison SILENCIEUX = new SuiviComparaison() {
        public void offre(OffreComparee offre) { }
        public void incident(Incident incident) { }
    };

    @Test
    void uneAgenceAbsenteNEmpechePasLesAutresEtLeClassementEstParPrix() {
        var service = new ServiceComparaison(List.of(
                new FausseAgence("agence-b", null, 25200, 29400),
                new FausseAgence("agence-c", Probleme.AGENCE_INJOIGNABLE),
                new FausseAgence("agence-a", null, 21600, 25200)), Executors.newCachedThreadPool());

        var resultat = service.comparer(RECHERCHE, SILENCIEUX);

        assertEquals(List.of(21600L, 25200L, 25200L, 29400L),
                resultat.offres().stream().map(OffreComparee::prixTotalCentimes).toList());
        assertEquals("agence-a", resultat.offres().get(1).agence(), "à prix égal, ordre des agences");
        assertFalse(resultat.estComplet());
        assertEquals(1, resultat.incidents().size());
        assertEquals("agence-c", resultat.incidents().get(0).source());
        assertEquals(Probleme.AGENCE_INJOIGNABLE, resultat.incidents().get(0).probleme());
    }

    @Test
    void uneReservationAuResultatIncertainEstRejoueeAvecLaMemeCle() {
        var agence = new FausseAgence("agence-a", null, 21600);
        agence.echecsAvantSucces = 2;
        var service = new ServiceComparaison(List.of(agence), Executors.newCachedThreadPool(), () -> "cle-unique");
        var offre = new OffreComparee("agence-a", "peyrou", "7", "Peyrou", "Montpellier", 4, "Double", 2, 21600);

        var resultat = service.reserver(offre, SEJOUR, new Voyageur("Dupont", "Ana"));

        assertEquals(3, resultat.tentatives());
        assertEquals(List.of("cle-unique", "cle-unique", "cle-unique"), agence.clesRecues);
    }

    @Test
    void unRefusMetierNEstPasRejoue() {
        var agence = new FausseAgence("agence-a", null, 21600);
        agence.refusReservation = Probleme.CHAMBRE_DEJA_PRISE;
        var service = new ServiceComparaison(List.of(agence), Executors.newCachedThreadPool());
        var offre = new OffreComparee("agence-a", "peyrou", "7", "Peyrou", "Montpellier", 4, "Double", 2, 21600);

        var echec = assertThrows(EchecComparateur.class, () -> service.reserver(offre, SEJOUR, new Voyageur("D", "A")));

        assertEquals(Probleme.CHAMBRE_DEJA_PRISE, echec.probleme());
        assertEquals(1, agence.clesRecues.size(), "une seule tentative");
    }

    /** Une agence simulée : renvoie des offres de peyrou et saint-roch aux prix donnés, ou échoue. */
    private static final class FausseAgence implements AgenceDistante {
        private final String nom;
        private final Probleme panne;
        private final long[] prix;
        final List<String> clesRecues = new ArrayList<>();
        int echecsAvantSucces;
        Probleme refusReservation;

        FausseAgence(String nom, Probleme panne, long... prix) {
            this.nom = nom;
            this.panne = panne;
            this.prix = prix;
        }

        public String nom() {
            return nom;
        }

        public void rechercher(Recherche recherche, SuiviComparaison suivi) {
            if (panne != null) {
                throw new EchecComparateur(panne, "simulé");
            }
            String[] hotels = {"peyrou", "saint-roch"};
            for (int i = 0; i < prix.length; i++) {
                suivi.offre(new OffreComparee(nom, hotels[i], "7", hotels[i], "Montpellier", 4, "Double", 2, prix[i]));
            }
        }

        public OffreComparee consulter(OffreComparee offre, Sejour sejour) {
            return offre;
        }

        public Photo photo(OffreComparee offre) {
            return new Photo(new byte[] {1}, "image/jpeg");
        }

        public synchronized Confirmation reserver(OffreComparee offre, Sejour sejour, Voyageur voyageur, String cle) {
            clesRecues.add(cle);
            if (refusReservation != null) {
                throw new EchecComparateur(refusReservation, "simulé");
            }
            if (echecsAvantSucces-- > 0) {
                throw new EchecComparateur(Probleme.DELAI_DEPASSE, "réponse perdue");
            }
            return new Confirmation("REF-" + cle, clesRecues.size() > 1);
        }
    }
}
