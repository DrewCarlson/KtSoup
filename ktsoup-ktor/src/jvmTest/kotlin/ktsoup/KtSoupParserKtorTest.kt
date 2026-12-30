/**
 * KtSoup
 * Copyright (C) 2023 Drew Carlson
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ktsoup

import io.ktor.client.*
import io.ktor.client.engine.mock.*
import io.ktor.client.engine.okhttp.*
import io.ktor.client.plugins.*
import io.ktor.http.*
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import java.lang.IllegalStateException
import kotlin.test.*

class KtSoupParserKtorTest {

    private lateinit var parser: KtSoupParser

    @BeforeTest
    fun setup() {
        parser = KtSoupParser
    }

    @AfterTest
    fun cleanup() {
        parser.closeClient()
    }

    @Test
    fun testKtorParse_Html() = runTest {
        val headers = headersOf(HttpHeaders.ContentType, "Text/HTML; charset=utf-8")
        parser = KtSoupParser.withClient(HttpClient(MockEngine {
            respond("<title>Café 世界</title>", headers = headers)
        }))
        parser.parseRemote("https://example.com").use {
            assertEquals("Café 世界", it.title())
        }
    }

    @Test
    fun testKtorParse_DefaultClient() = runTest {
        val document = KtSoupParser.parseRemote("https://duckduckgo.com")
        assertTrue(document.title().startsWith("DuckDuckGo"))
    }

    @Test
    fun testKtorParse_CustomClient() = runTest {
        parser = KtSoupParser.withClient(HttpClient(OkHttp))
        val document = parser.parseRemote("https://duckduckgo.com")
        assertTrue(document.title().startsWith("DuckDuckGo"))
    }

    @Test
    fun testKtorParse_ConfiguredClient() = runTest {
        parser = KtSoupParser.withClientConfig {
            defaultRequest { url("https://duckduckgo.com") }
        }
        val document = parser.parseRemote("")
        assertTrue(document.title().startsWith("DuckDuckGo"))
    }

    @Test
    fun testKtorParse_InvalidContentType() = runTest {
        val headers = headersOf(HttpHeaders.ContentType, "application/rss+xml; charset=utf-8")
        parser = KtSoupParser.withClient(HttpClient(MockEngine { respond("<rss/>", headers = headers) }))
        val throwable = assertFailsWith<IllegalStateException> {
            parser.parseRemote("https://example.com/rss")
        }
        assertEquals(
            "Response indicated an unacceptable content type: application/rss+xml; charset=utf-8",
            throwable.message,
        )
    }

    @Test
    fun testKtorParse_FailedResponse() = runTest {
        val urlString = "https://example.com/does-not-exist"
        parser = KtSoupParser.withClient(HttpClient(MockEngine { respondError(HttpStatusCode.NotFound) }))
        val throwable = assertFailsWith<IOException> {
            parser.parseRemote(urlString)
        }
        assertEquals(
            "Failed to fetch content with status '404 Not Found' for '$urlString'",
            throwable.message,
        )
    }
}
