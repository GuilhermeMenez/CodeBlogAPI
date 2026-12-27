package blog.code.codeblog.repository;

import blog.code.codeblog.model.Comment;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

@Repository
public interface CommentRepository extends JpaRepository<Comment, UUID> {
    Page<Comment> findByPost_Id(UUID postId, Pageable pageable);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM Comment c WHERE c.user.id = :userId")
    int deleteAllByUserId(@Param("userId") UUID userId);

}
