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

import ktsoup.nodehtmlparser.HTMLParser

public actual interface KtSoupParser {

    public actual companion object : KtSoupParser by KtSoupParserImpl() {
        public actual fun create(): KtSoupParser = KtSoupParserImpl()
    }

    public actual fun parse(html: String): KtSoupDocument

    public actual fun parseChunked(
        bufferSize: Int,
        getChunk: (buffer: ByteArray) -> Int,
    ): KtSoupDocument

    public actual suspend fun parseChunkedAsync(
        bufferSize: Int,
        getChunk: suspend (buffer: ByteArray) -> Int,
    ): KtSoupDocument
}

private class KtSoupParserImpl : KtSoupParser {

    override fun parse(html: String): KtSoupDocument {
        val document = checkNotNull(HTMLParser.parse(html)) {
            "Failed to parse HTML document"
        }
        return KtSoupDocument(document)
    }

    override fun parseChunked(
        bufferSize: Int,
        getChunk: (buffer: ByteArray) -> Int,
    ): KtSoupDocument = parseChunks(bufferSize, getChunk)

    override suspend fun parseChunkedAsync(
        bufferSize: Int,
        getChunk: suspend (buffer: ByteArray) -> Int,
    ): KtSoupDocument = parseChunks(bufferSize) { getChunk(it) }

    private inline fun parseChunks(bufferSize: Int, getChunk: (ByteArray) -> Int): KtSoupDocument {
        val buffer = chunkBuffer(bufferSize)
        var bytes = ByteArray(bufferSize)
        var size = 0
        while (true) {
            val count = buffer.readChunk(getChunk)
            if (count == -1) break
            check(size <= Int.MAX_VALUE - count) { "HTML document is too large" }
            val end = size + count
            if (end > bytes.size) bytes = bytes.copyOf(maxOf(end, bytes.size * 2))
            buffer.copyInto(bytes, destinationOffset = size, endIndex = count)
            size = end
        }
        return parse(bytes.decodeToString(endIndex = size))
    }
}
