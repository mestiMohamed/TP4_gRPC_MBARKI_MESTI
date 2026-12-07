package fr.umontpellier.hai704i.agence.configuration;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("agence")
public record ReglagesAgence(String id, String secret, int port,
                             Duration deadlineRecherche, Duration deadlineReservation,
                             List<HotelConnu> hotels) {

    public ReglagesAgence {
        id = texte(id, "agence.id");
        secret = texte(secret, "agence.secret");
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("agence.port doit être entre 1 et 65535.");
        }
        deadlineRecherche = positive(deadlineRecherche, "agence.deadline-recherche");
        deadlineReservation = positive(deadlineReservation, "agence.deadline-reservation");
        hotels = hotels == null ? List.of() : List.copyOf(hotels);
        if (hotels.isEmpty()) {
            throw new IllegalArgumentException("Aucun hôtel configuré (agence.hotels).");
        }
        if (new HashSet<>(hotels.stream().map(HotelConnu::nom).toList()).size() != hotels.size()) {
            throw new IllegalArgumentException("Deux hôtels portent le même nom.");
        }
    }

    public record HotelConnu(String nom, String cible) {
        public HotelConnu {
            nom = texte(nom, "agence.hotels[].nom");
            cible = texte(cible, "agence.hotels[].cible");
            if (cible.contains("://")) {
                throw new IllegalArgumentException(
                        "Cible « " + cible + " » : écrire hôte:port, pas une URL.");
            }
        }
    }

    private static String texte(String valeur, String cle) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException("Configuration incomplète : " + cle);
        }
        return valeur.strip();
    }

    private static Duration positive(Duration duree, String cle) {
        if (duree == null || duree.isZero() || duree.isNegative()) {
            throw new IllegalArgumentException(cle + " doit être une durée positive.");
        }
        return duree;
    }

    @Override
    public String toString() {
        return "ReglagesAgence[id=" + id + ", secret=***, port=" + port
                + ", deadlineRecherche=" + deadlineRecherche
                + ", deadlineReservation=" + deadlineReservation + ", hotels=" + hotels + "]";
    }
}
