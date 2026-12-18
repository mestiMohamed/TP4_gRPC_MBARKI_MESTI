package fr.umontpellier.hai704i.comparateur.cli;

import fr.umontpellier.hai704i.comparateur.configuration.ReglagesComparateur;
import fr.umontpellier.hai704i.comparateur.metier.EchecComparateur;
import fr.umontpellier.hai704i.comparateur.metier.Incident;
import fr.umontpellier.hai704i.comparateur.metier.OffreComparee;
import fr.umontpellier.hai704i.comparateur.metier.Recherche;
import fr.umontpellier.hai704i.comparateur.metier.Sejour;
import fr.umontpellier.hai704i.comparateur.metier.ServiceComparaison;
import fr.umontpellier.hai704i.comparateur.metier.SuiviComparaison;
import fr.umontpellier.hai704i.comparateur.metier.Voyageur;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;
import org.springframework.stereotype.Component;

/**
 * L'interface en ligne de commande. Elle ne parle qu'au métier (ServiceComparaison) :
 * elle ne construit aucun message gRPC et ne connaît aucun statut.
 */
@Component
public class Cli {

    private final ServiceComparaison service;
    private final Path dossierPhotos;
    private final Scanner entree = new Scanner(System.in);
    private final PrintStream sortie = System.out;

    private Sejour dernierSejour;
    private List<OffreComparee> derniersResultats = List.of();

    public Cli(ServiceComparaison service, ReglagesComparateur reglages) {
        this.service = service;
        this.dossierPhotos = Path.of(reglages.dossierPhotos());
    }

    public void lancer() {
        sortie.println("=== Comparateur d'offres d'hôtels ===");
        sortie.println("Agences interrogées : " + String.join(", ", service.agences()));
        aide();
        while (true) {
            sortie.print("\n> ");
            if (!entree.hasNextLine()) {
                return;
            }
            var mots = entree.nextLine().trim().split("\\s+");
            try {
                switch (mots[0].toLowerCase(Locale.ROOT)) {
                    case "" -> { }
                    case "chercher", "c" -> chercher();
                    case "consulter" -> consulter(numero(mots));
                    case "photo" -> photo(numero(mots));
                    case "reserver", "réserver" -> reserver(numero(mots));
                    case "aide", "?" -> aide();
                    case "quitter", "q" -> {
                        sortie.println("Au revoir.");
                        return;
                    }
                    default -> sortie.println("Commande inconnue. Tapez « aide ».");
                }
            } catch (EchecComparateur echec) {
                sortie.println("Échec : " + echec.getMessage());
            } catch (IllegalArgumentException saisie) {
                sortie.println("Saisie invalide : " + saisie.getMessage());
            }
        }
    }

    private void aide() {
        sortie.println("Commandes : chercher | consulter N | photo N | reserver N | aide | quitter");
    }

    // ------------------------------------------------------------ chercher

    private void chercher() {
        var arrivee = date("Arrivée (AAAA-MM-JJ)", LocalDate.of(2027, 1, 10));
        var depart = date("Départ  (AAAA-MM-JJ)", arrivee.plusDays(2));
        int personnes = entier("Personnes", 2);
        var plafondEuros = texte("Prix maximal du séjour en euros (vide = sans limite)", "");
        Long plafond = plafondEuros.isBlank() ? null : Math.round(Double.parseDouble(plafondEuros.replace(',', '.')) * 100);
        dernierSejour = new Sejour(arrivee, depart, personnes);

        sortie.println("\nRéponses au fil de l'eau :");
        long debut = System.nanoTime();
        var resultat = service.comparer(new Recherche(dernierSejour, plafond), new SuiviComparaison() {
            @Override
            public void offre(OffreComparee o) {
                sortie.printf("  [+%5d ms] %-9s %-12s %s, %s, %d lit(s)  %s%n", ms(debut), o.agence(), o.hotel(),
                        o.nomHotel(), o.typeChambre(), o.lits(), euros(o.prixTotalCentimes()));
            }

            @Override
            public void incident(Incident i) {
                sortie.printf("  [+%5d ms] ÉCHEC %s : %s%n", ms(debut), i.source(), i.probleme().libelle());
            }
        });

        derniersResultats = resultat.offres();
        sortie.printf("%nClassement par prix (%d offre(s), %d ms) :%n", derniersResultats.size(), ms(debut));
        if (derniersResultats.isEmpty()) {
            sortie.println("  aucune offre");
        }
        for (int n = 0; n < derniersResultats.size(); n++) {
            var o = derniersResultats.get(n);
            sortie.printf("  %2d. %10s  %-9s %-12s %s (%d*, %s), %s, %d lit(s)%n", n + 1, euros(o.prixTotalCentimes()),
                    o.agence(), o.hotel(), o.nomHotel(), o.etoiles(), o.ville(), o.typeChambre(), o.lits());
        }
        if (!resultat.estComplet()) {
            sortie.println("Résultat partiel, n'ont pas répondu :");
            resultat.incidents().forEach(i -> sortie.printf("  - %s : %s%n", i.source(), i.probleme().libelle()));
        }
    }

    // ------------------------------------------------------------ consulter, photo, réserver

    private void consulter(OffreComparee offre) {
        var o = service.consulter(offre, dernierSejour);
        sortie.printf("%s (%d*, %s) via %s%n  chambre %s, %s, %d lit(s)%n  du %s au %s, %d personne(s) : %s%n",
                o.nomHotel(), o.etoiles(), o.ville(), o.agence(), o.offreId(), o.typeChambre(), o.lits(),
                dernierSejour.arrivee(), dernierSejour.depart(), dernierSejour.personnes(), euros(o.prixTotalCentimes()));
    }

    private void photo(OffreComparee offre) {
        var photo = service.photo(offre);
        var fichier = dossierPhotos.resolve(offre.agence() + "-" + offre.hotel() + "-" + offre.offreId() + "." + photo.extension());
        try {
            Files.createDirectories(dossierPhotos);
            Files.write(fichier, photo.contenu());
        } catch (IOException e) {
            throw new IllegalArgumentException("impossible d'écrire " + fichier + " : " + e.getMessage());
        }
        sortie.printf("Photo enregistrée : %s (%d octets, %s)%n", fichier.toAbsolutePath(), photo.contenu().length, photo.typeMedia());
    }

    private void reserver(OffreComparee offre) {
        sortie.printf("Réserver %s, %s, via %s, pour %s ?%n", offre.nomHotel(), offre.typeChambre(), offre.agence(),
                euros(offre.prixTotalCentimes()));
        var voyageur = new Voyageur(texte("Nom", ""), texte("Prénom", ""));
        var resultat = service.reserver(offre, dernierSejour, voyageur);
        sortie.printf("Réservation confirmée : référence %s%n", resultat.confirmation().reference());
        if (resultat.tentatives() > 1 || resultat.confirmation().rejeu()) {
            sortie.printf("  (%d tentative(s) avec la même clé, rejeu reconnu par l'hôtel : %s)%n",
                    resultat.tentatives(), resultat.confirmation().rejeu() ? "oui" : "non");
        }
    }

    // ------------------------------------------------------------ saisie

    private OffreComparee numero(String[] mots) {
        if (derniersResultats.isEmpty()) {
            throw new IllegalArgumentException("faites d'abord « chercher ».");
        }
        if (mots.length < 2) {
            throw new IllegalArgumentException("indiquez le numéro de l'offre, par exemple « " + mots[0] + " 1 ».");
        }
        int n;
        try {
            n = Integer.parseInt(mots[1]);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("« " + mots[1] + " » n'est pas un numéro.");
        }
        if (n < 1 || n > derniersResultats.size()) {
            throw new IllegalArgumentException("numéro entre 1 et " + derniersResultats.size() + ".");
        }
        return derniersResultats.get(n - 1);
    }

    private String texte(String question, String parDefaut) {
        sortie.print("  " + question + (parDefaut.isEmpty() ? "" : " [" + parDefaut + "]") + " : ");
        var ligne = entree.hasNextLine() ? entree.nextLine().trim() : "";
        return ligne.isEmpty() ? parDefaut : ligne;
    }

    private LocalDate date(String question, LocalDate parDefaut) {
        var saisie = texte(question, parDefaut.toString());
        try {
            return LocalDate.parse(saisie);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("date « " + saisie + " » : attendu AAAA-MM-JJ.");
        }
    }

    private int entier(String question, int parDefaut) {
        var saisie = texte(question, String.valueOf(parDefaut));
        try {
            return Integer.parseInt(saisie);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("« " + saisie + " » n'est pas un nombre.");
        }
    }

    private static String euros(long centimes) {
        return String.format(Locale.FRANCE, "%.2f €", centimes / 100.0);
    }

    private static long ms(long debut) {
        return (System.nanoTime() - debut) / 1_000_000;
    }
}
