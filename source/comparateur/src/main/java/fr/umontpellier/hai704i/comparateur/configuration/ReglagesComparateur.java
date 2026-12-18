package fr.umontpellier.hai704i.comparateur.configuration;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("comparateur")
public record ReglagesComparateur(Duration deadlineRecherche, Duration deadlineReservation,
                                  String dossierPhotos, List<AgenceConnue> agences) {

    public ReglagesComparateur {
        deadlineRecherche = positive(deadlineRecherche, "comparateur.deadline-recherche");
        deadlineReservation = positive(deadlineReservation, "comparateur.deadline-reservation");
        dossierPhotos = texte(dossierPhotos, "comparateur.dossier-photos");
        agences = agences == null ? List.of() : List.copyOf(agences);
        if (agences.isEmpty()) {
            throw new IllegalArgumentException("Aucune agence configurée (comparateur.agences).");
        }
        if (new HashSet<>(agences.stream().map(AgenceConnue::nom).toList()).size() != agences.size()) {
            throw new IllegalArgumentException("Deux agences portent le même nom.");
        }
    }

    public record AgenceConnue(String nom, String cible) {
        public AgenceConnue {
            nom = texte(nom, "comparateur.agences[].nom");
            cible = texte(cible, "comparateur.agences[].cible");
            if (cible.contains("://")) {
                throw new IllegalArgumentException("Cible « " + cible + " » : écrire hôte:port, pas une URL.");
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
}
