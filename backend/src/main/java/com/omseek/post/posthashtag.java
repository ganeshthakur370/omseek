package com.omseek.post;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import jakarta.persistence.IdClass;
import java.util.UUID;

@Entity
@Table(name = "post_hashtags")
@IdClass(PostHashtagId.class)
public class posthashtag {

    @Id
    @Column(name = "post_id", nullable = false)
    private UUID postId;

    @Id
    @Column(name = "hashtag_id", nullable = false)
    private UUID hashtagId;

    public UUID getPostId() { return postId; }
    public void setPostId(UUID postId) { this.postId = postId; }

    public UUID getHashtagId() { return hashtagId; }
    public void setHashtagId(UUID hashtagId) { this.hashtagId = hashtagId; }
}

class PostHashtagId implements java.io.Serializable {
    private UUID postId;
    private UUID hashtagId;

    public PostHashtagId() {}
    public PostHashtagId(UUID postId, UUID hashtagId) {
        this.postId = postId;
        this.hashtagId = hashtagId;
    }

    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PostHashtagId that = (PostHashtagId) o;
        return java.util.Objects.equals(postId, that.postId) && java.util.Objects.equals(hashtagId, that.hashtagId);
    }

    public int hashCode() {
        return java.util.Objects.hash(postId, hashtagId);
    }
}