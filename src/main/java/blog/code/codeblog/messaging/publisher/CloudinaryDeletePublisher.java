package blog.code.codeblog.messaging.publisher;

import blog.code.codeblog.messaging.event.ImageDeletionEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Encaminha {@link ImageDeletionEvent}s para o RabbitMQ somente depois do commit:
 * se a remoção no banco for revertida, a imagem continua no Cloudinary.
 */
@Slf4j
@Component
public class CloudinaryDeletePublisher {

    private final RabbitTemplate rabbitTemplate;
    private final String exchange;
    private final String routingKey;

    public CloudinaryDeletePublisher(RabbitTemplate rabbitTemplate,
                                     @Value("${app.rabbitmq.exchange}") String exchange,
                                     @Value("${app.rabbitmq.routing-key.image-delete}") String routingKey) {
        this.rabbitTemplate = rabbitTemplate;
        this.exchange = exchange;
        this.routingKey = routingKey;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void publishImageDeletion(ImageDeletionEvent event) {
        log.info("[publishImageDeletion] Publishing image deletion. publicId: {}", event.getPublicId());
        try {
            rabbitTemplate.convertAndSend(exchange, routingKey, event);
        } catch (Exception e) {
            // A remoção do post/usuário já foi confirmada; uma falha aqui só deixa a imagem órfã no Cloudinary.
            log.error("[publishImageDeletion] Failed to publish image deletion. publicId: {}. Error: {}",
                    event.getPublicId(), e.getMessage(), e);
        }
    }
}
