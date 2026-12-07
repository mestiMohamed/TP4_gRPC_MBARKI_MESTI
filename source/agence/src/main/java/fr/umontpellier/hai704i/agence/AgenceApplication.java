package fr.umontpellier.hai704i.agence;

import fr.umontpellier.hai704i.agence.configuration.ReglagesAgence;
import fr.umontpellier.hai704i.agence.metier.DemandeRecherche;
import fr.umontpellier.hai704i.agence.metier.Incident;
import fr.umontpellier.hai704i.agence.metier.OffreHotel;
import fr.umontpellier.hai704i.agence.metier.ServiceRecherche;
import fr.umontpellier.hai704i.agence.metier.SuiviRecherche;
import java.time.LocalDate;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(ReglagesAgence.class)
public class AgenceApplication {
    private static final Logger JOURNAL = LoggerFactory.getLogger(AgenceApplication.class);

    public static void main(String[] args) {
        try (var contexte = SpringApplication.run(AgenceApplication.class, args)) {
            var reglages = contexte.getBean(ReglagesAgence.class);
            JOURNAL.info("Agence {} prête, port {}", reglages.id(), reglages.port());

            // ESSAI PROVISOIRE (morceau 3) : remplacé par le serveur gRPC de l'agence à l'étape A5.
            var service = contexte.getBean(ServiceRecherche.class);
            var demande = new DemandeRecherche(LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 12), 2, null);

            final long debut = System.nanoTime();
            service.rechercher(demande, new SuiviRecherche() {
                @Override
                public void offresRecues(String hotel, List<OffreHotel> offres) {
                    JOURNAL.info("[+{} ms] {} : {} offre(s)", ecoule(debut), hotel, offres.size());
                }

                @Override
                public void incident(Incident incident) {
                    JOURNAL.warn("[+{} ms] {} : {}", ecoule(debut), incident.hotel(), incident.cause());
                }
            });
            JOURNAL.info("Recherche en direct terminée en {} ms", ecoule(debut));

            final long debut2 = System.nanoTime();
            var resultat = service.rechercher(demande);
            JOURNAL.info("Deuxième recherche en {} ms : {} offre(s), {} incident(s), complète : {}",
                    ecoule(debut2), resultat.offres().size(), resultat.incidents().size(), resultat.estComplet());
            resultat.offres().forEach(o -> JOURNAL.info("    offre   {}", o));
            resultat.incidents().forEach(i -> JOURNAL.info("    incident {}", i));
        }
    }

    private static long ecoule(long debut) {
        return (System.nanoTime() - debut) / 1_000_000;
    }
}
