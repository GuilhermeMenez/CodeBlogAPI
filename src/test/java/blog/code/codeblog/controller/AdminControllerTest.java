package blog.code.codeblog.controller;

import blog.code.codeblog.facade.PostFacade;
import blog.code.codeblog.facade.UserFacade;
import blog.code.codeblog.model.User;
import blog.code.codeblog.service.provider.UserProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminControllerTest {

    @Mock
    private PostFacade postFacade;

    @Mock
    private UserFacade userFacade;

    @Mock
    private UserProvider userProvider;

    @InjectMocks
    private AdminController adminController;

    private User admin;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        admin = new User();
        admin.setId(UUID.randomUUID());
    }

    @Test
    @DisplayName("Should delegate post deletion to the facade as admin")
    void deletePostDelegatesToFacade() {
        UUID postId = UUID.randomUUID();
        when(userProvider.getCurrentUser()).thenReturn(admin);

        assertDoesNotThrow(() -> adminController.deletePost(postId));

        verify(postFacade).deletePostAsAdmin(postId, admin);
    }

    @Test
    @DisplayName("Should delegate user deletion to the facade as admin")
    void deleteUserDelegatesToFacade() {
        UUID userId = UUID.randomUUID();
        when(userProvider.getCurrentUser()).thenReturn(admin);

        assertDoesNotThrow(() -> adminController.deleteUser(userId));

        verify(userFacade).deleteUserAsAdmin(userId, admin);
    }
}
