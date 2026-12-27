package blog.code.codeblog.command.post;

import lombok.Builder;
import lombok.Getter;

import java.util.UUID;

/**
 * Remoção de post feita por um administrador (moderação): não exige que o
 * administrador seja o autor do post.
 */
@Builder
@Getter
public class AdminDeletePostCommand {
    private final UUID postId;
    private final UUID adminId;
}
