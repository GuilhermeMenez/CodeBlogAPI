package blog.code.codeblog.integration;

import blog.code.codeblog.enums.UserRoles;
import blog.code.codeblog.integration.support.RedisContainerSupport;
import blog.code.codeblog.messaging.event.ImageDeletionEvent;
import blog.code.codeblog.model.Comment;
import blog.code.codeblog.model.Notification;
import blog.code.codeblog.model.Post;
import blog.code.codeblog.model.User;
import blog.code.codeblog.model.UserFollow;
import blog.code.codeblog.repository.CommentRepository;
import blog.code.codeblog.repository.NotificationRepository;
import blog.code.codeblog.repository.PostRepository;
import blog.code.codeblog.repository.UserFollowRepository;
import blog.code.codeblog.repository.UserRepository;
import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Remoção de usuários (pelo próprio usuário e por um administrador) com dados
 * reais no banco: posts, comentários, follows e notificações precisam sair junto
 * com o usuário, senão as FKs impedem o DELETE.
 *
 * Sem {@code @Transactional} de propósito: com rollback no fim do teste o flush
 * nunca aconteceria e uma violação de FK passaria despercebida.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserDeletionIntegrationTest extends RedisContainerSupport {

    private static final String TEST_SECRET = "MY-SECRET-KEY";
    private static final String PASSWORD_HASH = "$2a$10$7EqJtq98hPqEX7fNZaFWoO5cLsVxun7q2Pa/ZG3WAs8Nq0P5FNGga";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PostRepository postRepository;
    @Autowired private CommentRepository commentRepository;
    @Autowired private UserFollowRepository userFollowRepository;
    @Autowired private NotificationRepository notificationRepository;

    /** Captura o que seria enviado ao RabbitMQ (as filas não sobem no perfil de teste). */
    @MockitoBean private RabbitTemplate rabbitTemplate;

    private final List<UUID> users = new ArrayList<>();
    private final List<UUID> posts = new ArrayList<>();
    private final List<UUID> comments = new ArrayList<>();
    private final List<UUID[]> follows = new ArrayList<>();   // {followerId, followedId}
    private final List<UUID> notifications = new ArrayList<>();

    private User admin;
    private User target;
    private User bystander;
    private Post targetPost;
    private Post bystanderPost;
    private Comment bystanderCommentOnBystanderPost;

    @BeforeEach
    void setUp() {
        admin = user(UserRoles.ADMIN);
        target = user(UserRoles.COSTUMER);
        target.setProfilePicId("profile_pics/" + UUID.randomUUID());
        target = userRepository.saveAndFlush(target);
        bystander = user(UserRoles.COSTUMER);

        targetPost = post(target);
        bystanderPost = post(bystander);

        comment(target, bystanderPost);           // comentário do alvo no post de outra pessoa
        comment(bystander, targetPost);           // comentário de outra pessoa no post do alvo
        bystanderCommentOnBystanderPost = comment(bystander, bystanderPost);

        follow(target, bystander);
        follow(bystander, target);
        notification(target.getId(), bystander.getId());
        notification(bystander.getId(), target.getId());
    }

    @AfterEach
    void cleanUp() {
        commentRepository.deleteAllById(comments);
        postRepository.deleteAllById(posts);
        follows.forEach(f -> userFollowRepository.findByFollowerIdAndFollowedId(f[0], f[1])
                .ifPresent(userFollowRepository::delete));
        notificationRepository.deleteAllById(notifications);
        userRepository.deleteAllById(users);
    }

    @Test
    @DisplayName("Admin should delete another user together with all of their data")
    void adminDeletesUserWithAllData() throws Exception {
        mockMvc.perform(delete("/admin/users/{id}", target.getId()).header("Authorization", tokenFor(admin)))
                .andExpect(status().isNoContent());

        assertTargetPurged();
    }

    @Test
    @DisplayName("A user with posts, comments and follows should be able to delete their own account")
    void selfDeleteRemovesAllData() throws Exception {
        mockMvc.perform(delete("/user").header("Authorization", tokenFor(target)))
                .andExpect(status().isNoContent());

        assertTargetPurged();
    }

    @Test
    @DisplayName("Deleting a user should queue their profile picture and post images, and nobody else's, for Cloudinary removal")
    void userDeletionQueuesOnlyTheirImages() throws Exception {
        mockMvc.perform(delete("/admin/users/{id}", target.getId()).header("Authorization", tokenFor(admin)))
                .andExpect(status().isNoContent());

        Set<String> expected = new java.util.HashSet<>(targetPost.getImages().keySet());
        expected.add(target.getProfilePicId());
        assertEquals(expected, publishedImageDeletions());
    }

    @Test
    @DisplayName("Admin deleting a post should queue its images for Cloudinary removal")
    void adminPostDeletionQueuesImages() throws Exception {
        mockMvc.perform(delete("/admin/posts/{id}", targetPost.getId()).header("Authorization", tokenFor(admin)))
                .andExpect(status().isNoContent());

        assertFalse(postRepository.existsById(targetPost.getId()));
        assertEquals(targetPost.getImages().keySet(), publishedImageDeletions());
    }

    @Test
    @DisplayName("Nothing should be removed from Cloudinary when the deletion is refused")
    void refusedDeletionQueuesNothing() throws Exception {
        mockMvc.perform(delete("/admin/users/{id}", target.getId()).header("Authorization", tokenFor(bystander)))
                .andExpect(status().isForbidden());

        assertEquals(Set.of(), publishedImageDeletions());
    }

    private Set<String> publishedImageDeletions() {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate, atLeast(0)).convertAndSend(anyString(), eq("image.delete"), captor.capture());
        return captor.getAllValues().stream()
                .map(e -> ((ImageDeletionEvent) e).getPublicId())
                .collect(Collectors.toSet());
    }

    @Test
    @DisplayName("Admin should not be able to delete another admin")
    void adminCannotDeleteAdmin() throws Exception {
        User otherAdmin = user(UserRoles.ADMIN);

        mockMvc.perform(delete("/admin/users/{id}", otherAdmin.getId()).header("Authorization", tokenFor(admin)))
                .andExpect(status().isForbidden());

        assertTrue(userRepository.existsById(otherAdmin.getId()));
    }

    @Test
    @DisplayName("Admin should not be able to delete themselves through the admin route")
    void adminCannotDeleteThemselves() throws Exception {
        mockMvc.perform(delete("/admin/users/{id}", admin.getId()).header("Authorization", tokenFor(admin)))
                .andExpect(status().isForbidden());

        assertTrue(userRepository.existsById(admin.getId()));
    }

    @Test
    @DisplayName("Regular user should get 403 on the admin user deletion route")
    void regularUserIsForbidden() throws Exception {
        mockMvc.perform(delete("/admin/users/{id}", target.getId()).header("Authorization", tokenFor(bystander)))
                .andExpect(status().isForbidden());

        assertTrue(userRepository.existsById(target.getId()));
    }

    @Test
    @DisplayName("Admin should get 404 when the user does not exist")
    void adminGets404ForMissingUser() throws Exception {
        mockMvc.perform(delete("/admin/users/{id}", UUID.randomUUID()).header("Authorization", tokenFor(admin)))
                .andExpect(status().isNotFound());
    }

    private void assertTargetPurged() {
        assertFalse(userRepository.existsById(target.getId()), "user");
        assertFalse(postRepository.existsById(targetPost.getId()), "target's post");
        assertEquals(1, commentRepository.findAll().stream()
                .filter(c -> comments.contains(c.getId())).count(), "only the bystander's own comment should remain");
        assertTrue(commentRepository.existsById(bystanderCommentOnBystanderPost.getId()));
        assertTrue(follows.stream().noneMatch(f -> userFollowRepository.existsByFollower_IdAndFollowed_Id(f[0], f[1])), "follows");
        assertTrue(notifications.stream().noneMatch(notificationRepository::existsById), "notifications");

        assertTrue(userRepository.existsById(bystander.getId()), "bystander must survive");
        assertTrue(postRepository.existsById(bystanderPost.getId()), "bystander's post must survive");
    }

    private User user(UserRoles role) {
        User user = userRepository.saveAndFlush(new User(
                "User " + role, "del-" + UUID.randomUUID() + "@example.com", PASSWORD_HASH, role));
        users.add(user.getId());
        return user;
    }

    private Post post(User author) {
        Post post = postRepository.saveAndFlush(Post.builder()
                .title("Post de " + author.getName())
                .content("conteúdo")
                .authorName(author.getName())
                .date(LocalDate.now())
                .user(author)
                .images(new java.util.HashMap<>(Map.of("img-" + UUID.randomUUID(), "https://example.com/i.png")))
                .build());
        posts.add(post.getId());
        return post;
    }

    private Comment comment(User author, Post post) {
        Comment comment = commentRepository.saveAndFlush(new Comment("comentário", author, post, author.getName()));
        comments.add(comment.getId());
        return comment;
    }

    private void follow(User follower, User followed) {
        userFollowRepository.saveAndFlush(UserFollow.builder().follower(follower).followed(followed).build());
        follows.add(new UUID[]{follower.getId(), followed.getId()});
    }

    private void notification(UUID followedId, UUID followerId) {
        notifications.add(notificationRepository.saveAndFlush(Notification.builder()
                .followedId(followedId).followId(followerId).message("seguiu você").build()).getId());
    }

    private String tokenFor(User user) {
        return "Bearer " + JWT.create()
                .withIssuer("CodeBlog")
                .withSubject(user.getLogin())
                .withJWTId(UUID.randomUUID().toString())
                .withClaim("id", user.getId().toString())
                .withExpiresAt(new Date(System.currentTimeMillis() + 60 * 60 * 1000))
                .sign(Algorithm.HMAC256(TEST_SECRET));
    }
}
