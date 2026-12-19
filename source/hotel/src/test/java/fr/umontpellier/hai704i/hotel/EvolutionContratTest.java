package fr.umontpellier.hai704i.hotel;

import com.google.protobuf.DescriptorProtos.FieldDescriptorProto;
import com.google.protobuf.Descriptors;
import com.google.protobuf.DynamicMessage;
import hai704i.hotel.contrat.v1.Offre;
import org.junit.jupiter.api.Test;

import static com.google.protobuf.DescriptorProtos.FieldDescriptorProto.Type.*;
import static org.junit.jupiter.api.Assertions.*;

class EvolutionContratTest {
    private static final long PRIX = 21600;

    @Test
    void ajoutConserveLePrixEtResteInconnuDuLecteurAncien() throws Exception {
        var offre = Offre.newBuilder().setId("7").setPrixTotalCentimes(PRIX)
                .setPetitDejeunerInclus(true).build();
        var ancien = variante(5, TYPE_INT64);
        var ancienne = DynamicMessage.parseFrom(ancien, offre.toByteArray());
        assertEquals("7", ancienne.getField(ancien.findFieldByName("id")));
        assertEquals(PRIX, ancienne.getField(ancien.findFieldByName("prix_total_centimes")));
        assertNull(ancienne.getDescriptorForType().findFieldByName("petit_dejeuner_inclus"));
        assertTrue(ancienne.getUnknownFields().hasField(6));
        assertTrue(Offre.parseFrom(ancienne.toByteArray()).getPetitDejeunerInclus());
    }

    @Test
    void renumerotationPeutFaireDisparaitreUnPrixSansErreur() throws Exception {
        var nouveau = variante(15, TYPE_INT64);
        var offre = DynamicMessage.newBuilder(nouveau)
                .setField(nouveau.findFieldByNumber(15), PRIX).build();
        var lue = Offre.parseFrom(offre.toByteArray());
        assertEquals(0, lue.getPrixTotalCentimes());
        assertTrue(lue.getUnknownFields().hasField(15));
    }

    @Test
    void changementDeTypePeutFaireDisparaitreUnPrixSansErreur() throws Exception {
        var nouveau = variante(5, TYPE_STRING);
        var offre = DynamicMessage.newBuilder(nouveau)
                .setField(nouveau.findFieldByNumber(5), "21600").build();
        var lue = Offre.parseFrom(offre.toByteArray());
        assertEquals(0, lue.getPrixTotalCentimes());
        assertTrue(lue.getUnknownFields().hasField(5));
    }

    private static Descriptors.Descriptor variante(int numeroPrix, FieldDescriptorProto.Type typePrix) throws Exception {
        var original = Offre.getDescriptor();
        var fichier = original.getFile().toProto().toBuilder();
        var offre = fichier.getMessageTypeBuilder(original.getIndex());
        var prix = original.findFieldByName("prix_total_centimes");
        offre.getFieldBuilder(prix.getIndex()).setNumber(numeroPrix).setType(typePrix);
        // Reproduire le schéma initial, puis tester séparément chaque rupture du champ prix.
        offre.removeField(original.findFieldByName("petit_dejeuner_inclus").getIndex());
        return Descriptors.FileDescriptor.buildFrom(fichier.build(), new Descriptors.FileDescriptor[0])
                .findMessageTypeByName("Offre");
    }
}
