package fr.umontpellier.hai704i.agence.configuration;

import fr.umontpellier.hai704i.agence.grpc.client.ClientsHotels;
import fr.umontpellier.hai704i.agence.metier.HotelDistant;
import fr.umontpellier.hai704i.agence.metier.ServiceRecherche;
import java.util.List;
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
        List<HotelDistant> hotels = List.copyOf(clients.tous());
        return new ServiceRecherche(hotels, executeurAppels);
    }
}
