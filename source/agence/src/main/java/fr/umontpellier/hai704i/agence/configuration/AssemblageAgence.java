package fr.umontpellier.hai704i.agence.configuration;

import fr.umontpellier.hai704i.agence.grpc.client.ClientsHotels;
import fr.umontpellier.hai704i.agence.metier.HotelDistant;
import fr.umontpellier.hai704i.agence.metier.ServiceOffres;
import fr.umontpellier.hai704i.agence.metier.ServiceRecherche;
import io.grpc.Context;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AssemblageAgence {

    @Bean(destroyMethod = "shutdownNow")
    ExecutorService executeurAppels() {
        return Executors.newCachedThreadPool();
    }

    @Bean
    ServiceRecherche serviceRecherche(ClientsHotels clients, ExecutorService executeurAppels) {
        // Chaque tâche emporte le contexte gRPC de l'appel du comparateur : si le
        // comparateur annule ou dépasse sa deadline, les appels aux hôtels sont annulés aussi.
        Executor avecContexte = tache -> executeurAppels.execute(Context.current().wrap(tache));
        List<HotelDistant> hotels = List.copyOf(clients.tous());
        return new ServiceRecherche(hotels, avecContexte);
    }

    @Bean
    ServiceOffres serviceOffres(ClientsHotels clients) {
        return new ServiceOffres(clients.tous());
    }
}
