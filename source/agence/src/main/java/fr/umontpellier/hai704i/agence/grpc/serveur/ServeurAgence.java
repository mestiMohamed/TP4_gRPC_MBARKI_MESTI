package fr.umontpellier.hai704i.agence.grpc.serveur;

import fr.umontpellier.hai704i.agence.configuration.ReglagesAgence;
import io.grpc.Server;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import io.grpc.protobuf.services.ProtoReflectionServiceV1;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ServeurAgence {

    @Bean(destroyMethod = "fermer")
    ServeurActif demarrer(ReglagesAgence reglages, AgenceGrpc service) throws IOException {
        Server serveur = NettyServerBuilder.forPort(reglages.port())
                .addService(service)
                .addService(ProtoReflectionServiceV1.newInstance())
                .build().start();
        return new ServeurActif(serveur);
    }

    public record ServeurActif(Server serveur) {
        public void fermer() {
            serveur.shutdown();
            try {
                if (!serveur.awaitTermination(3, TimeUnit.SECONDS)) {
                    serveur.shutdownNow();
                }
            } catch (InterruptedException erreur) {
                serveur.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }
}
