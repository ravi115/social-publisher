package com.socialpublisher.cloud.api.linkedin;

/**
 * FILES: sending files. WAIT: waiting for LinkedIn to process the video. POST: ready to make the post.
 * POSTING: the post call has been started; it is never repeated.
 */
public enum LinkedInStep { FILES, WAIT, POST, POSTING }
