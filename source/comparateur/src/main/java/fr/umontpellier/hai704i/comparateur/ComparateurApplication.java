package fr.umontpellier.hai704i.comparateur;

import fr.umontpellier.hai704i.comparateur.cli.Cli;
import fr.umontpellier.hai704i.comparateur.configuration.ReglagesComparateur;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(ReglagesComparateur.class)
public class ComparateurApplication {

    public static void main(String[] args) {
        try (var contexte = SpringApplication.run(ComparateurApplication.class, args)) {
            contexte.getBean(Cli.class).lancer();
        }
    }
}
