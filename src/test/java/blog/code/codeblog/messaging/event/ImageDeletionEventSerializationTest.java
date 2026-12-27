package blog.code.codeblog.messaging.event;

import blog.code.codeblog.config.RabbitMQConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.support.converter.MessageConverter;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class ImageDeletionEventSerializationTest {

    private final MessageConverter converter = new RabbitMQConfig().jsonMessageConverter();

    @Test
    @DisplayName("Should keep all fields after JSON round trip through the message converter")
    void imageDeletionEventShouldSurviveRoundTrip() {
        ImageDeletionEvent original = new ImageDeletionEvent("post_pics/abc123", LocalDateTime.of(2026, 12, 10, 14, 30, 15));

        Message message = converter.toMessage(original, new MessageProperties());
        Object converted = converter.fromMessage(message);

        ImageDeletionEvent result = assertInstanceOf(ImageDeletionEvent.class, converted);
        assertEquals(original.getPublicId(), result.getPublicId());
        assertEquals(original.getOccurredAt(), result.getOccurredAt());
    }
}
