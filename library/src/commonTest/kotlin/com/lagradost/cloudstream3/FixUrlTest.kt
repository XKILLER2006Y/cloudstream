package com.lagradost.cloudstream3

import kotlin.test.Test
import kotlin.test.assertEquals

class FixUrlTest {
    private val testApi = object : MainAPI() {
        override var mainUrl: String = "https://example.com/"
        override var name: String = "TestApi"
    }

    private val testApiNoSlash = object : MainAPI() {
        override var mainUrl: String = "https://example.com"
        override var name: String = "TestApiNoSlash"
    }

    @Test
    fun fixUrl_handles_trailing_slash_in_mainUrl() {
        assertEquals("https://example.com/test", testApi.fixUrl("/test"))
        assertEquals("https://example.com/test", testApi.fixUrl("test"))
    }

    @Test
    fun fixUrl_handles_no_trailing_slash_in_mainUrl() {
        assertEquals("https://example.com/test", testApiNoSlash.fixUrl("/test"))
        assertEquals("https://example.com/test", testApiNoSlash.fixUrl("test"))
    }

    @Test
    fun fixUrl_handles_protocol_relative_and_full_urls() {
        assertEquals("https://cdn.example.com/stream.m3u8", testApi.fixUrl("//cdn.example.com/stream.m3u8"))
        assertEquals("https://other.com/video.mp4", testApi.fixUrl("https://other.com/video.mp4"))
        assertEquals("{\"key\": \"val\"}", testApi.fixUrl("{\"key\": \"val\"}"))
    }
}
