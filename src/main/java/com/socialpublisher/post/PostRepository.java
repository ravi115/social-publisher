package com.socialpublisher.post;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PostRepository {
    private final JdbcClient jdbc;

    public PostRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Returns false when the idempotency key was already used. */
    public boolean insert(UUID id, UUID accountId, String idempotencyKey, String title, String caption) {
        return jdbc.sql("""
                        insert into post (id, account_id, idempotency_key, status, title, caption)
                        values (?, ?, ?, 'PUBLISHING', ?, ?) on conflict (idempotency_key) do nothing""")
                .params(id, accountId, idempotencyKey, title, caption).update() == 1;
    }

    public void published(UUID id, String externalId) {
        jdbc.sql("update post set status = 'PUBLISHED', external_id = ?, updated_at = now() where id = ?")
                .params(externalId, id).update();
    }

    public void failed(UUID id, String error) {
        jdbc.sql("update post set status = 'FAILED', error = ?, updated_at = now() where id = ?")
                .params(error, id).update();
    }

    public int markInterrupted() {
        return jdbc.sql("update post set status = 'UNKNOWN', updated_at = now() where status = 'PUBLISHING'").update();
    }

    public Post get(UUID id) {
        return jdbc.sql("select * from post where id = ?").param(id).query((rs, row) -> map(rs)).optional()
                .orElseThrow(() -> new NoSuchElementException("No post " + id));
    }

    public Optional<Post> findByKey(String key) {
        return jdbc.sql("select * from post where idempotency_key = ?").param(key).query((rs, row) -> map(rs)).optional();
    }

    public List<Post> recent() {
        return jdbc.sql("select * from post order by created_at desc limit 100").query((rs, row) -> map(rs)).list();
    }

    private static Post map(ResultSet rs) throws SQLException {
        return new Post(rs.getObject("id", UUID.class), rs.getObject("account_id", UUID.class),
                Post.Status.valueOf(rs.getString("status")), rs.getString("title"), rs.getString("caption"),
                rs.getString("external_id"), rs.getString("error"), rs.getTimestamp("created_at").toInstant());
    }
}
