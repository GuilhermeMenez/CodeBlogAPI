package blog.code.codeblog.messaging.consumer;

import blog.code.codeblog.messaging.event.ImageDeletionEvent;
import blog.code.codeblog.service.CloudinaryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CloudinaryDeleteConsumerTest {

    @Mock
    private CloudinaryService cloudinaryService;
    @InjectMocks
    private CloudinaryDeleteConsumer consumer;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    @DisplayName("Should delete the image in Cloudinary")
    void shouldDeleteImage() throws IOException {
        when(cloudinaryService.deleteFile("post_pics/abc")).thenReturn(Map.of("result", "ok"));

        assertDoesNotThrow(() -> consumer.consumeImageDeletionEvent(ImageDeletionEvent.of("post_pics/abc")));

        verify(cloudinaryService).deleteFile("post_pics/abc");
    }

    @Test
    @DisplayName("Should accept an image that no longer exists in Cloudinary")
    void shouldAcceptImageAlreadyGone() throws IOException {
        when(cloudinaryService.deleteFile("post_pics/gone")).thenReturn(Map.of("result", "not found"));

        assertDoesNotThrow(() -> consumer.consumeImageDeletionEvent(ImageDeletionEvent.of("post_pics/gone")));
    }

    @Test
    @DisplayName("Should rethrow Cloudinary failures so the listener retries and then dead-letters")
    void shouldRethrowFailures() throws IOException {
        IOException failure = new IOException("Cloudinary down");
        when(cloudinaryService.deleteFile("post_pics/abc")).thenThrow(failure);

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> consumer.consumeImageDeletionEvent(ImageDeletionEvent.of("post_pics/abc")));

        assertSame(failure, exception.getCause());
    }
}
