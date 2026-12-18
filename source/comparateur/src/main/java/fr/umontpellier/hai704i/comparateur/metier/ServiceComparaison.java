package fr.umontpellier.hai704i.comparateur.metier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

public class ServiceComparaison {

    static final int TENTATIVES_MAX = 3;

    private final Map<String, AgenceDistante> agences;
    private final Executor executeur;
    private final Supplier<String> fabriqueDeCles;

    public ServiceComparaison(List<? extends AgenceDistante> agences, Executor executeur) {
        this(agences, executeur, () -> UUID.randomUUID().toString());
    }

    ServiceComparaison(List<? extends AgenceDistante> agences, Executor executeur, Supplier<String> fabriqueDeCles) {
        var parNom = new LinkedHashMap<String, AgenceDistante>();
        agences.forEach(agence -> parNom.put(agence.nom(), agence));
        this.agences = Collections.unmodifiableMap(parNom);
        this.executeur = executeur;
        this.fabriqueDeCles = fabriqueDeCles;
    }

    public List<String> agences() {
        return List.copyOf(agences.keySet());
    }

    /** Interroge toutes les agences en même temps ; le suivi est prévenu au fil de l'eau. */
    public ResultatComparaison comparer(Recherche recherche, SuiviComparaison suivi) {
        var offres = new ArrayList<OffreComparee>();
        var incidents = new ArrayList<Incident>();
        SuiviComparaison collecte = new SuiviComparaison() {
            @Override
            public synchronized void offre(OffreComparee offre) {
                offres.add(offre);
                suivi.offre(offre);
            }

            @Override
            public synchronized void incident(Incident incident) {
                incidents.add(incident);
                suivi.incident(incident);
            }
        };
        var appels = agences.values().stream()
                .map(agence -> CompletableFuture.runAsync(() -> interroger(agence, recherche, collecte), executeur))
                .toArray(CompletableFuture[]::new);
        CompletableFuture.allOf(appels).join();
        synchronized (collecte) {
            return new ResultatComparaison(offres, incidents);
        }
    }

    private static void interroger(AgenceDistante agence, Recherche recherche, SuiviComparaison suivi) {
        try {
            agence.rechercher(recherche, suivi);
        } catch (EchecComparateur echec) {
            suivi.incident(new Incident(agence.nom(), null, echec.probleme(), echec.getMessage()));
        } catch (RuntimeException inattendue) {
            suivi.incident(new Incident(agence.nom(), null, Probleme.ERREUR, inattendue.toString()));
        }
    }

    public OffreComparee consulter(OffreComparee offre, Sejour sejour) {
        return agence(offre).consulter(offre, sejour);
    }

    public Photo photo(OffreComparee offre) {
        return agence(offre).photo(offre);
    }

    /**
     * Réserve une offre. La clé de rejeu est fabriquée ICI, une seule fois, puis réutilisée
     * à chaque nouvelle tentative : si une réponse se perd, l'hôtel reconnaît la même demande.
     */
    public ResultatReservation reserver(OffreComparee offre, Sejour sejour, Voyageur voyageur) {
        var agence = agence(offre);
        String cle = fabriqueDeCles.get();
        for (int tentative = 1; ; tentative++) {
            try {
                var confirmation = agence.reserver(offre, sejour, voyageur, cle);
                return new ResultatReservation(confirmation, cle, tentative);
            } catch (EchecComparateur echec) {
                if (!echec.probleme().resultatIncertain() || tentative == TENTATIVES_MAX) {
                    throw echec;
                }
                attendreAvantDeRejouer(tentative);
            }
        }
    }

    private static void attendreAvantDeRejouer(int tentative) {
        try {
            Thread.sleep(300L * tentative);
        } catch (InterruptedException interruption) {
            Thread.currentThread().interrupt();
            throw new EchecComparateur(Probleme.ERREUR, "réservation interrompue");
        }
    }

    private AgenceDistante agence(OffreComparee offre) {
        var agence = agences.get(offre.agence());
        if (agence == null) {
            throw new EchecComparateur(Probleme.OFFRE_INTROUVABLE, "agence inconnue : " + offre.agence());
        }
        return agence;
    }
}
