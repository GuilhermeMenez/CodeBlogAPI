package blog.code.codeblog.messaging.consumer;

import blog.code.codeblog.messaging.event.ImageDeletionEvent;
import blog.code.codeblog.service.CloudinaryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Map;

/**
 * Remove imagens do Cloudinary. Falhas são relançadas para que o listener tente
 * de novo (3 tentativas) e depois mande a mensagem para a DLQ. Apagar uma imagem
 * que já não existe não é erro: o Cloudinary responde "not found".
 */
@Slf4j
@Component
public class CloudinaryDeleteConsumer {

    @Autowired
    private CloudinaryService cloudinaryService;

    @RabbitListener(queues = "${app.rabbitmq.queue.image-delete}")
    public void consumeImageDeletionEvent(ImageDeletionEvent event) {
        log.info("[consumeImageDeletionEvent] Received. publicId: {}", event.getPublicId());
        try {
            Map<String, Object> result = cloudinaryService.deleteFile(event.getPublicId());
            log.info("[consumeImageDeletionEvent] Done. publicId: {}, result: {}",
                    event.getPublicId(), result != null ? result.get("result") : null);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to delete image: " + event.getPublicId(), e);
        }
    }
}
