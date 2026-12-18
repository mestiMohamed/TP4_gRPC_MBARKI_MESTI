package fr.umontpellier.hai704i.comparateur.grpc;

import fr.umontpellier.hai704i.comparateur.configuration.ReglagesComparateur;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ClientsAgences implements AutoCloseable {

    private final List<ClientAgence> clients;

    public ClientsAgences(ReglagesComparateur reglages) {
        this.clients = reglages.agences().stream()
                .map(agence -> new ClientAgence(agence, reglages.deadlineRecherche(), reglages.deadlineReservation()))
                .toList();
    }

    public List<ClientAgence> toutes() {
        return clients;
    }

    @Override
    public void close() {
        clients.forEach(ClientAgence::close);
    }
}
