package fr.umontpellier.hai704i.comparateur.metier;

public record Photo(byte[] contenu, String typeMedia) {

    public String extension() {
        return switch (typeMedia) {
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            case "image/gif" -> "gif";
            default -> "bin";
        };
    }
}
