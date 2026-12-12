package blog.code.codeblog.service;

import blog.code.codeblog.command.user.*;
import blog.code.codeblog.dto.PageResponseDTO;
import blog.code.codeblog.dto.cloudinary.ImageUploadResponseDTO;
import blog.code.codeblog.dto.user.UpdateUserResponseDTO;
import blog.code.codeblog.dto.user.UserFollowDTO;
import blog.code.codeblog.dto.user.UserResponseDTO;
import blog.code.codeblog.enums.AuthFlow;
import blog.code.codeblog.enums.FlowImageFlag;
import blog.code.codeblog.enums.SearchEntityType;
import blog.code.codeblog.enums.SearchIndexAction;
import blog.code.codeblog.enums.UserRoles;
import blog.code.codeblog.mapper.PageMapper;
import blog.code.codeblog.mapper.UserMapper;
import blog.code.codeblog.messaging.event.ImageDeletionEvent;
import blog.code.codeblog.messaging.event.ImageUploadCompletedEvent;
import blog.code.codeblog.messaging.event.ImageUploadEvent;
import blog.code.codeblog.messaging.event.SearchIndexEvent;
import blog.code.codeblog.messaging.event.UserFollowedEvent;
import blog.code.codeblog.messaging.publisher.CloudinaryUploadPublisher;
import blog.code.codeblog.messaging.publisher.UserFollowPublisher;
import blog.code.codeblog.model.Post;
import blog.code.codeblog.model.User;
import blog.code.codeblog.model.UserFollow;
import blog.code.codeblog.repository.CommentRepository;
import blog.code.codeblog.repository.NotificationRepository;
import blog.code.codeblog.repository.PostRepository;
import blog.code.codeblog.repository.UserFollowRepository;
import blog.code.codeblog.repository.UserRepository;
import blog.code.codeblog.service.interfaces.UserServiceInterface;
import jakarta.persistence.EntityNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static blog.code.codeblog.config.RedisConfig.*;

@Slf4j
@Service
public class UserService implements UserServiceInterface {
    @Autowired
    UserRepository userRepository;

    @Autowired
    UserFollowRepository userFollowRepository;

    @Autowired
    PostRepository postRepository;

    @Autowired
    CommentRepository commentRepository;

    @Autowired
    NotificationRepository notificationRepository;

    @Autowired
    PasswordEncoder bCryptPasswordEncoder;

    @Autowired
    CloudinaryUploadPublisher cloudinaryUploadPublisher;



    @Autowired
    UserFollowPublisher userFollowPublisher;

    @Autowired
    ApplicationEventPublisher eventPublisher;

    @Override
    public Optional<User> findById(UUID id) {
        log.info("[findById] Finding user by id: {}", id);
        return userRepository.findById(id);
    }

    @Override
    @Cacheable(value = USER_CACHE, key = "#id", unless = "#result == null")
    public UserResponseDTO findUserById(UUID id) {
        log.info("[findByIdAsDTO] Finding user by id: {}", id);
        User user = userRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("[findByIdAsDTO] User not found. id: {}", id);
                    return new EntityNotFoundException("User not found with id: " + id);
                });
        return UserMapper.toUserResponseDTO(
                user,
                userFollowRepository.countFollowersByUserId(user.getId()),
                userFollowRepository.countFollowingByUserId(user.getId())
        );
    }


    @Override
    public User findByLogin(String login) {
        log.info("[findByLogin] Attempting to find user by login: {}", login);
        return userRepository.findByLogin(login);
    }

    @Override
    public User saveUser(CreateUserCommand user) {
        log.info("[saveUser] Saving user with login: {}", user.getEmail());

        if (user.getFlow() == AuthFlow.OTP) {
            log.warn("[saveUser] Password is empty for user: {}. Generating a random password.", user.getEmail());
            var randomPassword = (UUID.randomUUID().toString());
            user.setCredential(randomPassword);
        }

        String encryptedPassword = bCryptPasswordEncoder.encode(user.getCredential());
        user.setCredential(encryptedPassword);

        User newUser = UserMapper.toUserEntity(user);
        userRepository.save(newUser);
        publishSearchIndex(SearchEntityType.USER, newUser.getId(), SearchIndexAction.UPSERT, false);

        log.info("[saveUser] User saved successfully. login: {}", user.getEmail());


        if (user.getProfileImage() != null && !user.getProfileImage().isEmpty()) {
            log.info("[register] Processing profile image for user: {}", newUser.getId());
            try {
                log.info("[saveUser] Publishing profile image upload for user: {}", newUser.getId());
                cloudinaryUploadPublisher.publishImageUpload(ImageUploadEvent.builder()
                        .flag(FlowImageFlag.PROFILE)
                        .userId(newUser.getId())
                        .content(user.getProfileImage().getBytes())
                        .originalFilename(user.getProfileImage().getOriginalFilename())
                        .occurredAt(LocalDateTime.now())
                        .build());
            } catch (IOException e) {
                log.error("[saveUser] Failed to read profile image for user: {}. Error: {}", newUser.getId(), e.getMessage());
            }
        }
        return newUser;
    }

    //todo alterar para permitir o upload de fotos
    @Override
    @Transactional
    @CacheEvict(value = USER_CACHE, key = "#command.userId")
    public UpdateUserResponseDTO updateUser(UpdateUserCommand command) {
        log.info("[updateUser] Attempting to update user with id: {}", command.getUserId());

        User existingUser = userRepository.findById(command.getUserId())
                .orElseThrow(() -> {
                    log.warn("[updateUser] User not found. id: {}", command.getUserId());
                    return new EntityNotFoundException("User not found");
                });

        boolean nameChanged = command.getName() != null && !command.getName().equals(existingUser.getName());

        if (command.getName() != null) existingUser.setName(command.getName());
        if (command.getEmail() != null) existingUser.setLogin(command.getEmail());
        if (command.getPassword() != null) existingUser.setPassword(bCryptPasswordEncoder.encode(command.getPassword()));

        // nameChanged: o authorName está copiado em cada PostDocument, então os posts do autor também são reindexados
        publishSearchIndex(SearchEntityType.USER, existingUser.getId(), SearchIndexAction.UPSERT, nameChanged);
        log.info("[updateUser] User updated successfully. id: {}", command.getUserId());
        return UserMapper.toUpdateUserResponseDTO(existingUser);
    }

    @Override
    @Transactional
    @Caching(evict = {
            @CacheEvict(value = USER_CACHE, key = "#command.userId"),
            @CacheEvict(value = FOLLOWERS_CACHE, allEntries = true),
            @CacheEvict(value = FOLLOWING_CACHE, allEntries = true),
            @CacheEvict(value = POST_CACHE, allEntries = true),
            @CacheEvict(value = USER_POSTS_CACHE, allEntries = true),
            @CacheEvict(value = POST_COMMENTS_CACHE, allEntries = true),
            @CacheEvict(value = FEED_CACHE, allEntries = true)
    })
    public void deleteUser(DeleteUserCommand command) {
        log.info("[deleteUser] Attempting to delete user with id: {}", command.getUserId());
        User user = userRepository.findById(command.getUserId()).orElseThrow(() -> {
            log.warn("[deleteUser] User not found for deletion. id: {}", command.getUserId());
            return new EntityNotFoundException("User not found with id: " + command.getUserId());
        });
        purgeUser(user);
        log.info("[deleteUser] User deleted successfully. id: {}", command.getUserId());
    }

    @Override
    @Transactional
    @Caching(evict = {
            @CacheEvict(value = USER_CACHE, key = "#command.userId"),
            @CacheEvict(value = FOLLOWERS_CACHE, allEntries = true),
            @CacheEvict(value = FOLLOWING_CACHE, allEntries = true),
            @CacheEvict(value = POST_CACHE, allEntries = true),
            @CacheEvict(value = USER_POSTS_CACHE, allEntries = true),
            @CacheEvict(value = POST_COMMENTS_CACHE, allEntries = true),
            @CacheEvict(value = FEED_CACHE, allEntries = true)
    })
    public void deleteUserAsAdmin(AdminDeleteUserCommand command) {
        log.info("[deleteUserAsAdmin] Admin attempting to delete user. userId: {}, adminId: {}", command.getUserId(), command.getAdminId());
        User user = userRepository.findById(command.getUserId()).orElseThrow(() -> {
            log.warn("[deleteUserAsAdmin] User not found. id: {}", command.getUserId());
            return new EntityNotFoundException("User not found with id: " + command.getUserId());
        });
        // Administradores só são criados/removidos direto no banco (inclusive o próprio admin).
        if (user.getRole() == UserRoles.ADMIN) {
            log.warn("[deleteUserAsAdmin] Refusing to delete an admin account. userId: {}, adminId: {}", command.getUserId(), command.getAdminId());
            throw new AccessDeniedException("Admin accounts cannot be deleted through the API");
        }
        purgeUser(user);
        log.warn("[deleteUserAsAdmin] User deleted by admin. userId: {}, adminId: {}", command.getUserId(), command.getAdminId());
    }

    /**
     * Remove o usuário e tudo que referencia ele. As FKs de tb_post, tb_comment e
     * tb_user_follow não têm cascade, então a ordem importa: posts (que levam junto
     * os comentários e imagens deles), comentários do usuário em posts de terceiros,
     * follows, notificações e, por fim, o usuário. Depois do commit, a foto de perfil
     * e as imagens dos posts são removidas do Cloudinary (de forma assíncrona).
     */
    private void purgeUser(User user) {
        UUID userId = user.getId();
        List<Post> posts = postRepository.findAllByUser_Id(userId);
        List<String> imageIds = collectImageIds(user, posts);
        postRepository.deleteAll(posts);
        int comments = commentRepository.deleteAllByUserId(userId);
        int follows = userFollowRepository.deleteAllInvolvingUser(userId);
        int notifications = notificationRepository.deleteAllInvolvingUser(userId);
        userRepository.delete(user);
        // O índice de busca remove também os posts do autor ao processar a exclusão do usuário.
        publishSearchIndex(SearchEntityType.USER, userId, SearchIndexAction.DELETE, false);
        imageIds.forEach(publicId -> eventPublisher.publishEvent(ImageDeletionEvent.of(publicId)));
        log.info("[purgeUser] Removed user {} with {} posts, {} comments elsewhere, {} follows, {} notifications, {} images queued for deletion",
                userId, posts.size(), comments, follows, notifications, imageIds.size());
    }

    private List<String> collectImageIds(User user, List<Post> posts) {
        List<String> imageIds = new ArrayList<>();
        if (user.getProfilePicId() != null && !user.getProfilePicId().isBlank()) {
            imageIds.add(user.getProfilePicId());
        }
        posts.stream()
                .filter(post -> post.getImages() != null)
                .forEach(post -> imageIds.addAll(post.getImages().keySet()));
        return imageIds;
    }

    private void publishSearchIndex(SearchEntityType type, UUID id, SearchIndexAction action, boolean reindexAuthorPosts) {
        eventPublisher.publishEvent(SearchIndexEvent.builder()
                .entityType(type).entityId(id).action(action)
                .reindexAuthorPosts(reindexAuthorPosts)
                .occurredAt(LocalDateTime.now()).build());
    }


    @CacheEvict(value = USER_CACHE, key = "#event.userId()")
    public void onProfileImageUploaded(ImageUploadCompletedEvent event) {
        saveUploadProfilePic(event.userId(), event.imageUrl(), event.publicId());
    }


    private ImageUploadResponseDTO saveUploadProfilePic(UUID userId, String profilePicUrl, String profilePicId) throws AccessDeniedException {
        log.info("[updateProfilePic] Attempting to update profile pic for user with id: {}", userId);

        User existingUser = findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found with id: " + userId));

        existingUser.setUrlProfilePic(profilePicUrl);
        existingUser.setProfilePicId(profilePicId);
        userRepository.save(existingUser);

        log.info("[updateProfilePic] Profile pic updated successfully. id for user: {}", existingUser.getLogin());

        return ImageUploadResponseDTO.builder()
                .message("Profile pic uploaded successfully")
                .imageUrl(profilePicUrl)
                .publicId(profilePicId)
                .build();
    }

    @Override
    @Transactional
    @Caching(evict = {
            @CacheEvict(value = FOLLOWERS_CACHE, allEntries = true),
            @CacheEvict(value = FOLLOWING_CACHE, allEntries = true)
    })
    public void follow(FollowCommand command) {
        validateNotSameUser(command.getFollowerId(), command.getFollowedId());
        User follower = findUserOrThrow(command.getFollowerId());
        User followed = findUserOrThrow(command.getFollowedId());

        try {
            userFollowRepository.save(UserFollow.builder()
                    .follower(follower)
                    .followed(followed)
                    .build());
        } catch (DataIntegrityViolationException e) {
            log.warn("[follow] User already follows this user. followerId: {}, followedId: {}", command.getFollowerId(), command.getFollowedId());
            throw new IllegalStateException("User already follows this user");
        }
        log.info("[follow] Follow operation successful. followerId: {}, followedId: {}", command.getFollowerId(), command.getFollowedId());

        userFollowPublisher.publishUserFollowed(UserFollowedEvent.builder()
                .followerId(follower.getId())
                .followerName(follower.getName())
                .followedId(followed.getId())
                .followedName(followed.getName())
                .occurredAt(java.time.LocalDateTime.now())
                .build());

    }

    @Override
    @Transactional
    @Caching(evict = {
            @CacheEvict(value = FOLLOWERS_CACHE, allEntries = true),
            @CacheEvict(value = FOLLOWING_CACHE, allEntries = true)
    })
    public void unfollow(UnfollowCommand command) {
        log.info("[unfollow] Attempting to unfollow user. followerId: {}, followedId: {}", command.getFollowerId(), command.getFollowedId());
        validateNotSameUser(command.getFollowerId(), command.getFollowedId());

        int deleted = userFollowRepository.deleteByFollower_IdAndFollowed_Id(command.getFollowerId(), command.getFollowedId());
        if (deleted == 0) {
            log.warn("[unfollow] User does not follow this user. followerId: {}, followedId: {}", command.getFollowerId(), command.getFollowedId());
            throw new IllegalStateException("User does not follow this user");
        }
        log.info("[unfollow] Unfollow operation successful. followerId: {}, followedId: {}", command.getFollowerId(), command.getFollowedId());

    }

    private void validateNotSameUser(UUID followerId, UUID followedId) {
        if (followedId.equals(followerId)) {
            log.warn("[validateNotSameUser] Follower and followed are the same user. id: {}", followerId);
            throw new IllegalArgumentException("Cannot follow yourself");
        }
    }

    private User findUserOrThrow(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> {
                    log.warn("[findUserOrThrow] user not found. id: {}", userId);
                    return new EntityNotFoundException(userId + " not found");
                });
    }

    @Override
    public User getReference(UUID id) {
        log.info("[getReference] Getting reference for user id: {}", id);
        return userRepository.getReferenceById(id);
    }


    //todo jogar isso na fila também
    @Override
    @CacheEvict(value = USER_CACHE, allEntries = true)
    public boolean deleteProfilePic(String publicId) {
        log.info("[deleteProfilePic] Attempting to delete profile pic with publicId: {}", publicId);
        Optional<User> userOpt = userRepository.findByProfilePicId(publicId);
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            user.setUrlProfilePic(null);
            user.setProfilePicId(null);
            userRepository.save(user);
            log.info("[deleteProfilePic] Profile pic removed from user: {}", user.getId());
            return true;
        }
        return false;
    }


    @Override
    @Cacheable(
            value = FOLLOWERS_CACHE,
            key = "#command.userId + '_' + #command.page + '_' + #command.size",
            unless = "#result.empty == true"
    )
    public PageResponseDTO<UserFollowDTO> getFollowers(GetFollowersCommand command) {
        log.info("[getFollowers] Getting followers for user id: {} (page: {}, size: {})", command.getUserId(), command.getPage(), command.getSize());

        if (!userRepository.existsById(command.getUserId())) {
            log.warn("[getFollowers] User not found. id: {}", command.getUserId());
            throw new EntityNotFoundException("User not found with id: " + command.getUserId());
        }

        Pageable pageable = PageRequest.of(command.getPage(), command.getSize());
        Page<User> followersPage = userFollowRepository.findFollowersByUserId(command.getUserId(), pageable);

        return PageMapper.toPageResponseDTO(followersPage, UserMapper::toUserFollowDTO);
    }

    @Override
    @Cacheable(
            value = FOLLOWING_CACHE,
            key = "#command.userId + '_' + #command.page + '_' + #command.size",
            unless = "#result.empty == true"
    )
    public PageResponseDTO<UserFollowDTO> getFollowing(GetFollowingCommand command) {
        log.info("[getFollowing] Getting following for user id: {} (page: {}, size: {})", command.getUserId(), command.getPage(), command.getSize());

        if (!userRepository.existsById(command.getUserId())) {
            log.warn("[getFollowing] User not found. id: {}", command.getUserId());
            throw new EntityNotFoundException("User not found with id: " + command.getUserId());
        }

        Pageable pageable = PageRequest.of(command.getPage(), command.getSize());
        Page<User> followingPage = userFollowRepository.findFollowingByUserId(command.getUserId(), pageable);

        return PageMapper.toPageResponseDTO(followingPage, UserMapper::toUserFollowDTO);
    }



}
