package blog.code.codeblog.integration;

import blog.code.codeblog.enums.UserRoles;
import blog.code.codeblog.model.User;
import blog.code.codeblog.repository.UserRepository;
import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Garante que as rotas /admin/** são liberadas apenas para usuários com role ADMIN.
 * Não depende de Redis: nenhum dos cenários chega a remover um post (e portanto a
 * invalidar cache).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminPostDeletionIntegrationTest {

    private static final String TEST_SECRET = "MY-SECRET-KEY";
    private static final String PASSWORD_HASH = "$2a$10$7EqJtq98hPqEX7fNZaFWoO5cLsVxun7q2Pa/ZG3WAs8Nq0P5FNGga";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    private String tokenForNewUser(UserRoles role) {
        User user = userRepository.saveAndFlush(new User(
                "User " + role, role.name().toLowerCase() + "-" + UUID.randomUUID() + "@example.com", PASSWORD_HASH, role));
        return "Bearer " + JWT.create()
                .withIssuer("CodeBlog")
                .withSubject(user.getLogin())
                .withJWTId(UUID.randomUUID().toString())
                .withClaim("id", user.getId().toString())
                .withExpiresAt(new Date(System.currentTimeMillis() + 60 * 60 * 1000))
                .sign(Algorithm.HMAC256(TEST_SECRET));
    }

    @Test
    @DisplayName("Should return 401 when an unauthenticated client calls an admin route")
    void unauthenticatedIsRejected() throws Exception {
        mockMvc.perform(delete("/admin/posts/{id}", UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should return 403 when a regular user calls an admin route")
    void regularUserIsForbidden() throws Exception {
        mockMvc.perform(delete("/admin/posts/{id}", UUID.randomUUID())
                        .header("Authorization", tokenForNewUser(UserRoles.COSTUMER)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should let an admin through the security layer (404 for a missing post)")
    void adminPassesSecurity() throws Exception {
        mockMvc.perform(delete("/admin/posts/{id}", UUID.randomUUID())
                        .header("Authorization", tokenForNewUser(UserRoles.ADMIN)))
                .andExpect(status().isNotFound());
    }
}
