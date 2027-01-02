package com.izimboa.food;

import com.izimboa.delivery.DeliveryProblem;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** Photo d'un restaurant ou d'un plat : elle porte son identifiant. */
@Entity
@Table(name = "photo", schema = "food")
class FoodPhoto {

    private static final int MAX_BYTES = 3 * 1024 * 1024;

    @Id private UUID id;
    @Column(name = "content_type", nullable = false, length = 30) private String contentType;
    @Column(nullable = false) private byte[] data;

    protected FoodPhoto() {}

    FoodPhoto(UUID id, byte[] data) {
        if (data == null || data.length < 12) throw DeliveryProblem.invalid("Photo illisible : reprenez-la.");
        if (data.length > MAX_BYTES) throw DeliveryProblem.invalid("Photo trop lourde (3 Mo au plus).");
        this.id = id;
        this.contentType = type(data);
        this.data = data;
    }

    /** D'après le contenu, jamais d'après ce qu'annonce l'envoi : cette image est ensuite servie publiquement. */
    private static String type(byte[] b) {
        if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8) return "image/jpeg";
        if ((b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "image/png";
        if (b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return "image/webp";
        throw DeliveryProblem.invalid("Format de photo non pris en charge (JPEG, PNG ou WebP).");
    }

    String contentType() { return contentType; }
    byte[] data() { return data; }
}
