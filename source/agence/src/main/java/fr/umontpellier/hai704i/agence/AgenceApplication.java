package fr.umontpellier.hai704i.agence;

import fr.umontpellier.hai704i.agence.configuration.ReglagesAgence;
import fr.umontpellier.hai704i.agence.grpc.serveur.ServeurAgence.ServeurActif;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(ReglagesAgence.class)
public class AgenceApplication {
    private static final Logger JOURNAL = LoggerFactory.getLogger(AgenceApplication.class);

    public static void main(String[] args) throws InterruptedException {
        try (var contexte = SpringApplication.run(AgenceApplication.class, args)) {
            var reglages = contexte.getBean(ReglagesAgence.class);
            JOURNAL.info("Agence {} à l'écoute sur le port {} ({} hôtel(s) partenaire(s))",
                    reglages.id(), reglages.port(), reglages.hotels().size());
            reglages.hotels().forEach(h -> JOURNAL.info("  hôtel {} -> {}", h.nom(), h.cible()));
            contexte.getBean(ServeurActif.class).serveur().awaitTermination();
        }
    }
}
