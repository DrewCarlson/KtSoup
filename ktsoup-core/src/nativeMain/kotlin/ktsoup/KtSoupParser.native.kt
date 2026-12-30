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
@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package ktsoup

import kotlinx.cinterop.*
import lexbor.*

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

    override fun parse(html: String): KtSoupDocument = memScoped {
        val input = html.cstr
        val documentPointer = checkNotNull(lxb_html_document_create())
        val status = lxb_html_document_parse(
            documentPointer,
            input.ptr.reinterpret(),
            input.cStringLength,
        )
        if (status != LXB_STATUS_OK) {
            lxb_html_document_destroy(documentPointer)
            error("Failed to parse HTML document.")
        }
        KtSoupDocument(documentPointer)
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
        val parser = checkNotNull(lxb_html_parser_create())
        try {
            check(lxb_html_parser_init(parser) == LXB_STATUS_OK) { "Failed to initialize HTML parser." }
            val document = checkNotNull(lxb_html_parse_chunk_begin(parser))
            try {
                while (true) {
                    val count = buffer.readChunk(getChunk)
                    if (count == -1) break
                    val status = buffer.usePinned {
                        lxb_html_parse_chunk_process(parser, it.addressOf(0).reinterpret(), count.convert())
                    }
                    check(status == LXB_STATUS_OK) { "Failed to process HTML chunk." }
                }
                check(lxb_html_parse_chunk_end(parser) == LXB_STATUS_OK) { "Failed to parse HTML document." }
                return KtSoupDocument(document)
            } catch (error: Throwable) {
                lxb_html_document_destroy(document)
                throw error
            }
        } finally {
            lxb_html_parser_destroy(parser)
        }
    }
}
