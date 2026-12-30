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

import java.io.InputStream

internal class ChunkedInputStream(
    bufferSize: Int,
    private val getChunk: (buffer: ByteArray) -> Int,
) : InputStream() {

    private val buffer = chunkBuffer(bufferSize)
    private var position = 0
    private var limit = 0

    private fun hasData(): Boolean {
        if (position == limit) {
            limit = buffer.readChunk(getChunk)
            position = 0
        }
        return limit != -1
    }

    override fun read(): Int = if (hasData()) buffer[position++].toInt() and 0xff else -1

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (off < 0 || len < 0 || off > b.size - len) throw IndexOutOfBoundsException()
        if (len == 0) return 0
        if (!hasData()) return -1
        val count = minOf(len, limit - position)
        buffer.copyInto(b, off, position, position + count)
        position += count
        return count
    }
}
