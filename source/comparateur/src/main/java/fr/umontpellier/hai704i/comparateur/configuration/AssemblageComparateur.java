package fr.umontpellier.hai704i.comparateur.configuration;

import fr.umontpellier.hai704i.comparateur.grpc.ClientsAgences;
import fr.umontpellier.hai704i.comparateur.metier.ServiceComparaison;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AssemblageComparateur {

    @Bean(destroyMethod = "shutdownNow")
    ExecutorService executeurAgences() {
        return Executors.newCachedThreadPool();
    }

    @Bean
    ServiceComparaison serviceComparaison(ClientsAgences clients, ExecutorService executeurAgences) {
        return new ServiceComparaison(clients.toutes(), executeurAgences);
    }
}
