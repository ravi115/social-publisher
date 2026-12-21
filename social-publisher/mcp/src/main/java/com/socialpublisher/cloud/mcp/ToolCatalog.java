package com.socialpublisher.cloud.mcp;

import com.socialpublisher.cloud.api.AccountService;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.api.instagram.InstagramPostService;
import com.socialpublisher.cloud.api.linkedin.LinkedInPostService;
import com.socialpublisher.cloud.api.upload.UploadFilter;
import com.socialpublisher.cloud.api.upload.UploadService;
import com.socialpublisher.cloud.api.upload.UploadStatus;
import com.socialpublisher.cloud.api.youtube.YouTubePostService;
import com.socialpublisher.cloud.mcp.McpTool.Hint;
import com.socialpublisher.cloud.rest.Models;
import com.socialpublisher.cloud.rest.upload.UploadModels;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** The tools, one per REST call. The text a model reads is in mcp-tool-descriptions.json and in docs/mcp.md. */
@Component
class ToolCatalog {
    private static final String POST_ID = "The post's id from the list call";

    private final JsonMapper json;
    private final AccountService accounts;
    private final UploadService uploads;
    private final InstagramPostService instagram;
    private final YouTubePostService youtube;
    private final LinkedInPostService linkedin;
    private final Map<String, String> text;
    private final List<McpTool> tools = new ArrayList<>();

    ToolCatalog(JsonMapper json, AccountService accounts, UploadService uploads, InstagramPostService instagram,
                YouTubePostService youtube, LinkedInPostService linkedin) {
        this.json = json;
        this.accounts = accounts;
        this.uploads = uploads;
        this.instagram = instagram;
        this.youtube = youtube;
        this.linkedin = linkedin;
        this.text = descriptions();
        common();
        instagramTools();
        youTubeTools();
        linkedInTools();
        if (!text.keySet().equals(names())) {
            throw new IllegalStateException("mcp-tool-descriptions.json and the tools differ");
        }
    }

    List<McpTool> all() {
        return tools;
    }

    private java.util.Set<String> names() {
        return tools.stream().map(McpTool::name).collect(java.util.stream.Collectors.toSet());
    }

    // ---- accounts and uploads

    private void common() {
        add("list_accounts", null, Hint.READ_ONLY,
                Schema.fields().text("platform", false, "Only the accounts of this platform: YOUTUBE, LINKEDIN or INSTAGRAM"),
                a -> json.valueToTree(accounts.list(Args.choice(a, "platform", PlatformType.class)).stream()
                        .map(Models::account).toList()));
        add("get_upload", null, Hint.READ_ONLY,
                Schema.fields().account().text("upload_id", true, "The id the post tool answered with"),
                a -> json.valueToTree(UploadModels.response(uploads.get(Args.uuid(a, "account_id"), Args.uuid(a, "upload_id")))));
        add("list_uploads", null, Hint.READ_ONLY,
                Schema.fields().account()
                        .text("status", false, "ACCEPTED, PROCESSING, PUBLISHING, PUBLISHED or FAILED")
                        .text("platform", false, "YOUTUBE, LINKEDIN or INSTAGRAM")
                        .text("post_type", false, "For example REEL, IMAGE, VIDEO or TEXT")
                        .number("page", false, "Page number from 0; default 0")
                        .number("size", false, "Uploads per page, 1 to 200; default 50"),
                a -> {
                    UploadFilter filter = new UploadFilter(Args.choice(a, "status", UploadStatus.class),
                            Args.choice(a, "platform", PlatformType.class), Args.choice(a, "post_type", PostType.class));
                    return json.valueToTree(UploadModels.page(uploads.list(Args.uuid(a, "account_id"), filter,
                            Args.number(a, "page", 0, 0, Integer.MAX_VALUE), Args.number(a, "size", 50, 1, 200))));
                });
    }

    // ---- Instagram

    private void instagramTools() {
        Schema reel = Schema.fields().account()
                .text("video_url", true, "Public link to the video")
                .text("caption", false, "Text under the post; at most 2,200 characters, 30 hashtags, 20 mentions")
                .text("cover_url", false, "Cover picture (JPEG, 8 MB); wins over thumb_offset")
                .number("thumb_offset", false, "Take the cover from this millisecond of the video")
                .flag("share_to_feed", false, "true also shows the reel in the profile grid; false only in the Reels tab")
                .text("audio_name", false, "Renames the audio track; allowed once")
                .list("user_tags", false, "People to tag: [{username}]")
                .list("collaborators", false, "Up to 3 usernames invited as co-authors")
                .text("location_id", false, "The place's ID")
                .flag("is_ai_generated", false, "Labels the post as made with AI")
                .object("trial_params", false, "Makes it a trial reel, shown to non-followers first")
                .extra();
        post("instagram_post_reel", PlatformType.INSTAGRAM, PostType.REEL, reel);
        post("instagram_post_image", PlatformType.INSTAGRAM, PostType.IMAGE, Schema.fields().account()
                .text("image_url", true, "Public link to the JPEG picture")
                .text("caption", false, "Text under the post")
                .text("alt_text", false, "Screen-reader text, 1,000 characters")
                .list("user_tags", false, "People to tag: [{username, x, y}], x and y between 0 and 1")
                .list("collaborators", false, "Up to 3 usernames invited as co-authors")
                .text("location_id", false, "The place's ID")
                .flag("is_ai_generated", false, "Labels the post as made with AI")
                .extra());
        post("instagram_post_story", PlatformType.INSTAGRAM, PostType.STORY, Schema.fields().account()
                .text("image_url", false, "Public link to the picture; send this or video_url")
                .text("video_url", false, "Public link to the video (3 to 60 s, 100 MB); send this or image_url")
                .list("user_tags", false, "People to tag: [{username}]")
                .extra());
        post("instagram_post_carousel", PlatformType.INSTAGRAM, PostType.CAROUSEL, Schema.fields().account()
                .list("items", true, "2 to 20 items; each has exactly one of image_url or video_url, and optional alt_text and user_tags")
                .text("caption", false, "Text under the post")
                .list("collaborators", false, "Up to 3 usernames invited as co-authors")
                .text("location_id", false, "The place's ID")
                .flag("is_ai_generated", false, "Labels the post as made with AI")
                .extra());
        add("instagram_list_posts", PlatformType.INSTAGRAM, Hint.READ_ONLY,
                Schema.fields().account()
                        .number("limit", false, "Posts per page, 1 to 100; default 25")
                        .text("after", false, "The cursor from the last answer, for the next page"),
                a -> instagram.list(Args.uuid(a, "account_id"), Args.number(a, "limit", 25, 1, 100),
                        Args.optionalText(a, "after")));
        add("instagram_get_post", PlatformType.INSTAGRAM, Hint.READ_ONLY,
                Schema.fields().account().text("post_id", true, POST_ID),
                a -> instagram.get(Args.uuid(a, "account_id"), Args.text(a, "post_id")));
    }

    // ---- YouTube

    private void youTubeTools() {
        add("youtube_upload_video", PlatformType.YOUTUBE, Hint.WRITE,
                Schema.fields().account()
                        .text("video_url", true, "Public link to the video")
                        .text("thumbnail_url", false, "Cover picture; set after YouTube has processed the video")
                        .object("snippet", false, "title (up to 100 characters, no < or >), description, tags (up to 500 characters in all), categoryId (for example 22)")
                        .object("status", false, "privacyStatus (private, unlisted or public; left out means public), publishAt (ISO 8601, only with private), selfDeclaredMadeForKids (true if made for children)")
                        .flag("notifySubscribers", false, "false stops the new-video notification; default true")
                        .extra(),
                a -> {
                    ObjectNode body = Args.body(a, "account_id");
                    // As in the REST call: the query parameter travels with the request, default true.
                    body.put("notifySubscribers", !body.has("notifySubscribers") || body.get("notifySubscribers").asBoolean(true));
                    return accepted(uploads.accept(Args.uuid(a, "account_id"), PlatformType.YOUTUBE, PostType.VIDEO, body));
                });
        add("youtube_list_videos", PlatformType.YOUTUBE, Hint.READ_ONLY,
                Schema.fields().account()
                        .number("maxResults", false, "Videos per page, 1 to 50; default 25")
                        .text("pageToken", false, "The nextPageToken of the last answer, for the next page"),
                a -> youtube.list(Args.uuid(a, "account_id"), Args.number(a, "maxResults", 25, 1, 50),
                        Args.optionalText(a, "pageToken")));
        add("youtube_get_video", PlatformType.YOUTUBE, Hint.READ_ONLY,
                Schema.fields().account().text("video_id", true, "The videoId from youtube_list_videos"),
                a -> youtube.get(Args.uuid(a, "account_id"), Args.text(a, "video_id")));
        add("youtube_update_video", PlatformType.YOUTUBE, Hint.CHANGE,
                Schema.fields().account()
                        .text("video_id", true, "The videoId from youtube_list_videos")
                        .object("snippet", false, "The whole snippet, with title and categoryId")
                        .object("status", false, "The whole status")
                        .object("recordingDetails", false, "The whole recordingDetails")
                        .object("localizations", false, "The whole localizations")
                        .extra(),
                a -> youtube.change(Args.uuid(a, "account_id"), Args.text(a, "video_id"),
                        Args.body(a, "account_id", "video_id")));
        add("youtube_delete_video", PlatformType.YOUTUBE, Hint.DELETE,
                Schema.fields().account().text("video_id", true, "The videoId from youtube_list_videos"),
                a -> {
                    youtube.delete(Args.uuid(a, "account_id"), Args.text(a, "video_id"));
                    return done("deleted");
                });
    }

    // ---- LinkedIn

    private static Schema linkedInPost() {
        return Schema.fields().account()
                .text("commentary", false, "The text. Put a backslash before each of \\ | { } @ [ ] ( ) < > # * _ ~; a hashtag is {hashtag|\\#|Name}")
                .text("visibility", false, "PUBLIC, CONNECTIONS or LOGGED_IN")
                .object("distribution", false, "feedDistribution: MAIN_FEED shows it in feeds; NONE does not")
                .flag("isReshareDisabledByAuthor", false, "true stops others from resharing")
                .text("contentCallToActionLabel", false, "Button: APPLY, DOWNLOAD, LEARN_MORE, SIGN_UP, SUBSCRIBE, REGISTER, JOIN, ATTEND, REQUEST_DEMO, SEE_MORE, BUY_NOW, SHOP_NOW or VIEW_QUOTE")
                .text("contentLandingPage", false, "Where the button goes");
    }

    private void linkedInTools() {
        post("linkedin_post_text", PlatformType.LINKEDIN, PostType.TEXT, linkedInPost().extra());
        post("linkedin_post_images", PlatformType.LINKEDIN, PostType.IMAGE, linkedInPost()
                .list("images", true, "1 to 20 pictures; each has image_url (public link) and optional altText").extra());
        post("linkedin_post_video", PlatformType.LINKEDIN, PostType.VIDEO, linkedInPost()
                .text("video_url", true, "Public link to the video")
                .text("title", false, "The video's title")
                .text("thumbnail_url", false, "Cover picture")
                .text("captions_url", false, "Public link to an SRT file, English")
                .extra());
        post("linkedin_post_document", PlatformType.LINKEDIN, PostType.DOCUMENT, linkedInPost()
                .text("document_url", true, "Public link to the document")
                .text("title", true, "The document's title")
                .extra());
        post("linkedin_post_article", PlatformType.LINKEDIN, PostType.ARTICLE, linkedInPost()
                .object("article", true, "source (the link, required), title, description and thumbnail_url; LinkedIn does not read the page")
                .extra());
        post("linkedin_post_poll", PlatformType.LINKEDIN, PostType.POLL, linkedInPost()
                .object("poll", true, "question (up to 140 characters), options (2 to 4, each {text} of up to 30 characters) and settings {duration}")
                .extra());
        post("linkedin_post_reshare", PlatformType.LINKEDIN, PostType.RESHARE, linkedInPost()
                .object("reshareContext", true, "parent: the URN of the post to share")
                .extra());
        add("linkedin_get_post", PlatformType.LINKEDIN, Hint.READ_ONLY,
                Schema.fields().account().text("post_id", true, "The post's URN, for example urn:li:share:123"),
                a -> linkedin.get(Args.uuid(a, "account_id"), Args.text(a, "post_id")));
        add("linkedin_update_post", PlatformType.LINKEDIN, Hint.CHANGE,
                Schema.fields().account()
                        .text("post_id", true, "The post's URN, for example urn:li:share:123")
                        .text("commentary", false, "The new text")
                        .text("contentCallToActionLabel", false, "The new button label")
                        .text("contentLandingPage", false, "The new button link")
                        .extra(),
                a -> {
                    linkedin.change(Args.uuid(a, "account_id"), Args.text(a, "post_id"), Args.body(a, "account_id", "post_id"));
                    return done("updated");
                });
        add("linkedin_delete_post", PlatformType.LINKEDIN, Hint.DELETE,
                Schema.fields().account().text("post_id", true, "The post's URN, for example urn:li:share:123"),
                a -> {
                    linkedin.delete(Args.uuid(a, "account_id"), Args.text(a, "post_id"));
                    return done("deleted");
                });
    }

    // ---- helpers

    private void post(String name, PlatformType platform, PostType type, Schema fields) {
        add(name, platform, Hint.WRITE, fields,
                a -> accepted(uploads.accept(Args.uuid(a, "account_id"), platform, type, Args.body(a, "account_id"))));
    }

    private void add(String name, PlatformType platform, Hint hint, Schema fields, McpTool.Handler handler) {
        String description = text.get(name);
        if (description == null) {
            throw new IllegalStateException("No description for tool " + name);
        }
        tools.add(new McpTool(name, platform, description, fields.build(), hint, handler));
    }

    private JsonNode accepted(com.socialpublisher.cloud.api.upload.Upload upload) {
        ObjectNode node = json.createObjectNode();
        node.put("upload_id", upload.id().toString());
        node.put("status", upload.status().name());
        return node;
    }

    private JsonNode done(String what) {
        ObjectNode node = json.createObjectNode();
        node.put(what, true);
        return node;
    }

    private Map<String, String> descriptions() {
        try (InputStream in = ToolCatalog.class.getResourceAsStream("/mcp-tool-descriptions.json")) {
            return json.readValue(in, new TypeReference<java.util.LinkedHashMap<String, String>>() { });
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read mcp-tool-descriptions.json", e);
        }
    }
}
