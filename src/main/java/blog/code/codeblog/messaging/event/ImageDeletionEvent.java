package blog.code.codeblog.messaging.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Pede a remoção de uma imagem no Cloudinary. É publicado quando o post ou o
 * usuário dono da imagem é apagado, e só segue para o RabbitMQ depois do commit.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImageDeletionEvent implements Serializable {

    private String publicId;

    private LocalDateTime occurredAt;

    public static ImageDeletionEvent of(String publicId) {
        return new ImageDeletionEvent(publicId, LocalDateTime.now());
    }
}
