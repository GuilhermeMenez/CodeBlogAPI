package blog.code.codeblog.controller;

import blog.code.codeblog.facade.PostFacade;
import blog.code.codeblog.facade.UserFacade;
import blog.code.codeblog.service.provider.UserProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Endpoints de moderação. Todas as rotas em {@code /admin/**} exigem
 * {@code ROLE_ADMIN} (ver {@code SecurityConfiguration}).
 */
@Slf4j
@RestController
@RequestMapping("/admin")
public class AdminController {

    @Autowired
    PostFacade postFacade;
    @Autowired
    UserFacade userFacade;
    @Autowired
    UserProvider userProvider;

    @DeleteMapping("/posts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePost(@PathVariable("id") UUID postId) {
        log.info("Admin delete post request received: {}", postId);
        postFacade.deletePostAsAdmin(postId, userProvider.getCurrentUser());
    }

    @DeleteMapping("/users/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUser(@PathVariable("id") UUID userId) {
        log.info("Admin delete user request received: {}", userId);
        userFacade.deleteUserAsAdmin(userId, userProvider.getCurrentUser());
    }
}
