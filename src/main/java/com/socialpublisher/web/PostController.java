package com.socialpublisher.web;

import com.socialpublisher.post.Post;
import com.socialpublisher.post.PostRepository;
import com.socialpublisher.post.PublishService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/posts")
@Tag(name = "Posts")
public class PostController {
    private final PublishService publisher;
    private final PostRepository posts;

    public PostController(PublishService publisher, PostRepository posts) {
        this.publisher = publisher;
        this.posts = posts;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Publish a post. It runs in the background: poll GET /api/posts/{id}")
    public Post publish(@RequestParam UUID accountId,
                        @RequestParam(required = false) String title,
                        @RequestParam(required = false) String caption,
                        @RequestParam(required = false) String privacy,
                        @RequestParam(defaultValue = "false") boolean madeForKids,
                        @RequestParam(required = false) String mediaUrl,
                        @RequestParam(required = false) String mediaType,
                        @RequestPart(required = false) MultipartFile file,
                        @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey) {
        return publisher.submit(new PublishService.Request(accountId, title, caption, privacy, madeForKids,
                mediaUrl, mediaType), file, idempotencyKey);
    }

    @GetMapping
    public List<Post> recent() {
        return posts.recent();
    }

    @GetMapping("/{id}")
    public Post get(@PathVariable UUID id) {
        return posts.get(id);
    }
}
