package fr.umontpellier.hai704i.comparateur.metier;

public class EchecComparateur extends RuntimeException {

    private final Probleme probleme;

    public EchecComparateur(Probleme probleme, String detail) {
        super(probleme.libelle() + (detail == null || detail.isBlank() ? "" : " : " + detail));
        this.probleme = probleme;
    }

    public Probleme probleme() {
        return probleme;
    }
}
