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

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.*

class KtSoupDocumentTests {

    @Test
    fun testInvalidChunkSizes() = runTest {
        assertFailsWith<IllegalArgumentException> { KtSoupParser.parseChunked(0) { -1 } }
        assertFailsWith<IllegalArgumentException> { KtSoupParser.parseChunkedAsync(-1) { -1 } }
        assertFailsWith<IllegalArgumentException> { KtSoupParser.parseChunked(1) { 2 } }
        assertFailsWith<IllegalArgumentException> { KtSoupParser.parseChunkedAsync(1) { -2 } }
    }

    @Test
    fun testChunkReaderFailure() = runTest {
        val failure = IllegalStateException("Read failed")
        val thrown = assertFailsWith<IllegalStateException> {
            KtSoupParser.parseChunkedAsync { throw failure }
        }
        assertEquals(failure.message, thrown.message)
    }

    @Test
    fun testChunkedEmptyReadAndEof() {
        val bytes = "<p>ok</p>".encodeToByteArray()
        var reads = 0
        KtSoupParser.parseChunked { buffer ->
            when (++reads) {
                1 -> 0
                2 -> {
                    bytes.copyInto(buffer)
                    bytes.size
                }
                3 -> -1
                else -> error("Read after EOF")
            }
        }.use { assertEquals("ok", it.querySelector("p")?.textContent()) }
        assertEquals(3, reads)
    }

    @Test
    fun testChunkedUtf8() = runTest {
        val text = "Café 世界 🎬".repeat(100)
        val bytes = "<p>$text</p>".encodeToByteArray()
        var offset = 0
        fun read(buffer: ByteArray): Int {
            if (offset == bytes.size) return -1
            val count = minOf(buffer.size, bytes.size - offset)
            bytes.copyInto(buffer, endIndex = offset + count, startIndex = offset)
            offset += count
            return count
        }
        KtSoupParser.parseChunked(7, ::read).use {
            assertEquals(text, it.querySelector("p")?.textContent())
        }
        offset = 0
        KtSoupParser.parseChunkedAsync(7) { read(it) }.use {
            assertEquals(text, it.querySelector("p")?.textContent())
        }
    }

    @Test
    fun testDocument_ParseAndClose() {
        val document = KtSoupParser.parse(SIMPLE_DOCUMENT)
        document.close()
        assertFailsWith<IllegalStateException> {
            document.title()
        }
    }

    @Test
    fun testDocument_ParseEmptyInput() = withDocument("") { document ->
        assertEquals("", document.title())
        assertEquals("", document.body()?.textContent().orEmpty())
    }

    @Test
    fun testDocument_ParseMultibyteTextAtEnd() = withDocument("<p>Café 世界 🎬") { document ->
        assertEquals("Café 世界 🎬", document.querySelector("p")?.textContent())
    }

    @Test
    fun testDocument_ParseLinkAfterMultibyteText() {
        val prefix = "世界".repeat(6000)
        withDocument("<p>$prefix</p><a href='/last'>最後</a>") { document ->
            val link = assertNotNull(document.querySelector("a"))
            assertEquals("/last", link.attr("href"))
            assertEquals("最後", link.textContent())
        }
    }

    @Test
    fun testDocument_MultibyteLookups() {
        val html = "<x-café id='東京' class='été' data-名='value'>Hello</x-café>"
        withDocument(html) { document ->
            val element = assertNotNull(document.getElementById("東京"))
            assertEquals("value", element.attr("data-名"))
            assertEquals(element, document.getElementsByClass("été").single())
            assertEquals(element, document.getElementsByTagName("x-café").single())
            assertEquals(element, document.querySelector("#東京"))
        }
    }

    @Test
    fun testDocument_ParseChunked() {
        val chunks = SIMPLE_DOCUMENT.chunked(10)
        var currentChunk = 0
        val document = KtSoupParser.parseChunked { buffer ->
            if (currentChunk > chunks.lastIndex) {
                -1
            } else {
                chunks[currentChunk].encodeToByteArray().let { chunk ->
                    currentChunk++
                    chunk.copyInto(buffer)
                    chunk.size
                }
            }
        }
        assertEquals("Test Title", document.title())
        document.close()
    }

    @Test
    fun testDocument_ParseChunkedAsync() = runTest {
        val chunks = SIMPLE_DOCUMENT.chunked(10)
        var currentChunk = 0
        val document = KtSoupParser.parseChunkedAsync { buffer ->
            if (currentChunk > chunks.lastIndex) {
                -1
            } else {
                withContext(Dispatchers.Default) {
                    delay(1)
                    chunks[currentChunk].encodeToByteArray().let { chunk ->
                        currentChunk++
                        chunk.copyInto(buffer)
                        chunk.size
                    }
                }
            }
        }
        assertEquals("Test Title", document.title())
        document.close()
    }

    @Test
    fun testDocument_Head() = withDocument(SIMPLE_DOCUMENT) { document ->
        val head = assertNotNull(document.head())
        assertEquals("head", head.tagName())
    }

    @Test
    fun testDocument_Body() = withDocument(SIMPLE_DOCUMENT) { document ->
        val head = assertNotNull(document.body())
        assertEquals("body", head.tagName())
    }

    @Test
    fun testDocument_Title() = withDocument(SIMPLE_DOCUMENT) { document ->
        assertEquals("Test Title", document.title())
    }

    @Test
    fun testDocument_getElementById() = withDocument(SIMPLE_DOCUMENT) { document ->
        val div = document.getElementById("test-id")
        assertNotNull(div)
        assertIs<KtSoupElement>(div)
    }

    @Test
    fun testDocument_getElementsByClass() = withDocument(SIMPLE_DOCUMENT) { document ->
        val divs = document.getElementsByClass("test-class")
        assertEquals(1, divs.size)
        val div = divs.first()
        assertNotNull(div)
        assertIs<KtSoupElement>(div)
    }

    @Test
    fun testDocument_getElementsByTagName() = withDocument(SIMPLE_DOCUMENT) { document ->
        val divs = document.getElementsByTagName("div")
        assertEquals(1, divs.size)
        val div = divs.first()
        assertNotNull(div)
        assertIs<KtSoupElement>(div)
    }

    @Test
    fun testDocument_querySelector() = withDocument(SIMPLE_DOCUMENT) { document ->
        val div = document.querySelector("#test-id")
        assertNotNull(div)
        assertIs<KtSoupElement>(div)
    }

    @Test
    fun testDocument_querySelectorAll() = withDocument(MULTI_ELEMENT_DOCUMENT) { document ->
        val divs = document.querySelectorAll(".test-class")
        assertEquals(4, divs.size)
        val div1 = divs[0]
        val div2 = divs[1]
        val div3 = divs[2]
        val div4 = divs[3]
        assertEquals("div", div1.tagName())
        assertEquals("div", div2.tagName())
        assertEquals("div", div3.tagName())
        assertEquals("div", div4.tagName())
    }

    private fun withDocument(html: String, testBody: (document: KtSoupDocument) -> Unit) {
        KtSoupParser.parse(html).use(testBody)
    }
}
