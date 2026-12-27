package blog.code.codeblog.command.user;

import lombok.Builder;
import lombok.Getter;

import java.util.UUID;

/**
 * Remoção de conta feita por um administrador (moderação).
 */
@Builder
@Getter
public class AdminDeleteUserCommand {
    private final UUID userId;
    private final UUID adminId;
}
