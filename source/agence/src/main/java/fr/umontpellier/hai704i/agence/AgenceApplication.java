package fr.umontpellier.hai704i.agence;

import fr.umontpellier.hai704i.agence.configuration.ReglagesAgence;
import fr.umontpellier.hai704i.agence.grpc.client.ClientsHotels;
import fr.umontpellier.hai704i.agence.metier.DemandeRecherche;
import fr.umontpellier.hai704i.agence.metier.EchecHotel;
import java.time.LocalDate;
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

            // ESSAI PROVISOIRE (morceau 2) : une recherche vers chaque hôtel, l'un après l'autre.
            var demande = new DemandeRecherche(LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 12), 2, null);
            for (var hotel : contexte.getBean(ClientsHotels.class).tous()) {
                try {
                    var offres = hotel.rechercher(demande);
                    JOURNAL.info("{} : {} offre(s)", hotel.nom(), offres.size());
                    offres.forEach(o -> JOURNAL.info("    {}", o));
                } catch (EchecHotel echec) {
                    JOURNAL.warn("ÉCHEC {} -> panne : {}", echec.getMessage(), echec.cause().estUnePanne());
                }
            }
        }
    }
}
