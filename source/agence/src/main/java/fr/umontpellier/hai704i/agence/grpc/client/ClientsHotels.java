package fr.umontpellier.hai704i.agence.grpc.client;

import fr.umontpellier.hai704i.agence.configuration.ReglagesAgence;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class ClientsHotels implements AutoCloseable {

    private static final Logger JOURNAL = LoggerFactory.getLogger(ClientsHotels.class);

    private final List<ClientHotel> clients;

    public ClientsHotels(ReglagesAgence reglages) {
        this.clients = reglages.hotels().stream()
                .map(hotel -> new ClientHotel(hotel, reglages))
                .toList();
        JOURNAL.info("{} canaux créés (un par hôtel)", clients.size());
    }

    public List<ClientHotel> tous() {
        return clients;
    }

    @Override
    public void close() {
        clients.forEach(ClientHotel::close);
        JOURNAL.info("{} canaux fermés", clients.size());
    }
}
