package com.socialpublisher.cloud.impl.post;

import com.socialpublisher.cloud.api.Post;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

@Repository
public class PostRepository {
    private final PostJpaRepository jpa;

    PostRepository(PostJpaRepository jpa) {
        this.jpa = jpa;
    }

    /** Returns false when the idempotency key was already used. */
    public boolean insert(UUID id, UUID accountId, String idempotencyKey, String title, String caption) {
        var entity = new PostEntity();
        entity.id = id;
        entity.accountId = accountId;
        entity.idempotencyKey = idempotencyKey;
        entity.status = Post.Status.PUBLISHING.name();
        entity.title = title;
        entity.caption = caption;
        entity.createdAt = entity.updatedAt = Instant.now();
        try {
            jpa.saveAndFlush(entity);
            return true;
        } catch (DataIntegrityViolationException e) {
            if (idempotencyKey != null && jpa.findByIdempotencyKey(idempotencyKey).isPresent()) return false;
            throw e;
        }
    }

    public void published(UUID id, String externalId) {
        jpa.finish(id, Post.Status.PUBLISHED.name(), externalId, null, Instant.now());
    }

    public void failed(UUID id, String error) {
        jpa.finish(id, Post.Status.FAILED.name(), null, error, Instant.now());
    }

    public int markInterrupted() {
        return jpa.markInterrupted(Instant.now());
    }

    public void deleteByAccount(UUID accountId) {
        jpa.deleteByAccount(accountId);
    }

    public Post get(UUID id) {
        return jpa.findById(id).map(PostRepository::map).orElseThrow(() -> new NoSuchElementException("No post " + id));
    }

    public Optional<Post> findByKey(String key) {
        return jpa.findByIdempotencyKey(key).map(PostRepository::map);
    }

    public List<Post> recent() {
        return jpa.findTop100ByOrderByCreatedAtDesc().stream().map(PostRepository::map).toList();
    }

    private static Post map(PostEntity e) {
        return new Post(e.id, e.accountId, Post.Status.valueOf(e.status), e.title, e.caption, e.externalId, e.error,
                e.createdAt);
    }
}
