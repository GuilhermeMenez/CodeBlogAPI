package blog.code.codeblog.messaging.publisher;

import blog.code.codeblog.messaging.event.ImageDeletionEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class CloudinaryDeletePublisherTest {

    private static final String EXCHANGE = "user.events.exchange";
    private static final String ROUTING_KEY = "image.delete";

    private RabbitTemplate rabbitTemplate;
    private CloudinaryDeletePublisher publisher;

    @BeforeEach
    void setUp() {
        rabbitTemplate = mock(RabbitTemplate.class);
        publisher = new CloudinaryDeletePublisher(rabbitTemplate, EXCHANGE, ROUTING_KEY);
    }

    @Test
    @DisplayName("Should send image deletion event to configured exchange and routing key")
    void publishShouldSendToExchangeWithRoutingKey() {
        ImageDeletionEvent event = ImageDeletionEvent.of("post_pics/abc");

        publisher.publishImageDeletion(event);

        verify(rabbitTemplate).convertAndSend(EXCHANGE, ROUTING_KEY, event);
        verifyNoMoreInteractions(rabbitTemplate);
    }

    @Test
    @DisplayName("Should swallow broker failures so the already committed deletion is not affected")
    void publishShouldSwallowBrokerFailure() {
        doThrow(new AmqpException("Broker unavailable"))
                .when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class));

        assertDoesNotThrow(() -> publisher.publishImageDeletion(ImageDeletionEvent.of("post_pics/abc")));
    }
}
