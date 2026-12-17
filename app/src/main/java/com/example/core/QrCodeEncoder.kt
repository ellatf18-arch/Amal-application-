package com.example.core

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder (Byte mode, Error Correction Level M, Versions 1..6).
 * Generates scannable QR matrices for public menu URLs such as https://amal.et/m/{slug}.
 */
object QrCodeEncoder {

    data class QrMatrix(val size: Int, val modules: Array<BooleanArray>) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is QrMatrix) return false
            return size == other.size && modules.contentDeepEquals(other.modules)
        }

        override fun hashCode(): Int {
            var result = size
            result = 31 * result + modules.contentDeepHashCode()
            return result
        }
    }

    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val totalDataCodewords: Int,
        val ecCodewordsPerBlock: Int,
        val numBlocks: Int,
        val alignmentCenters: IntArray,
    )

    // ISO 18004 Error Correction Level M specifications for Versions 1..6
    private val VERSION_SPECS = listOf(
        VersionSpec(1, 21, 16, 10, 1, intArrayOf()),
        VersionSpec(2, 25, 28, 16, 1, intArrayOf(6, 18)),
        VersionSpec(3, 29, 44, 26, 1, intArrayOf(6, 22)),
        VersionSpec(4, 33, 64, 18, 2, intArrayOf(6, 26)),
        VersionSpec(5, 37, 86, 24, 2, intArrayOf(6, 30)),
        VersionSpec(6, 41, 108, 16, 4, intArrayOf(6, 34)),
    )

    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) {
            GF_EXP[i] = GF_EXP[i - 255]
        }
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[GF_LOG[a] + GF_LOG[b]]
    }

    private fun rsGeneratorPoly(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val factor = GF_EXP[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], factor)
            }
            poly = next
        }
        return poly
    }

    private fun rsEncode(data: IntArray, ecLen: Int): IntArray {
        val gen = rsGeneratorPoly(ecLen)
        val res = IntArray(data.size + ecLen)
        System.arraycopy(data, 0, res, 0, data.size)
        for (i in data.indices) {
            val coef = res[i]
            if (coef != 0) {
                for (j in 1 until gen.size) {
                    res[i + j] = res[i + j] xor gfMul(gen[j], coef)
                }
            }
        }
        return res.copyOfRange(data.size, res.size)
    }

    fun encode(text: String): QrMatrix {
        val bytes = text.toByteArray(Charsets.UTF_8)
        // Each version 1..6 uses 8-bit character count indicator in Byte mode (4 + 8 = 12 header bits)
        val spec = VERSION_SPECS.firstOrNull { (it.totalDataCodewords * 8) >= (4 + 8 + bytes.size * 8) }
            ?: VERSION_SPECS.last()

        val maxBytes = spec.totalDataCodewords - 2
        val payload = if (bytes.size > maxBytes) bytes.copyOf(maxBytes) else bytes

        val bitBuffer = ArrayList<Int>(spec.totalDataCodewords * 8)
        fun pushBits(value: Int, count: Int) {
            for (b in count - 1 downTo 0) {
                bitBuffer.add((value ushr b) and 1)
            }
        }

        // Mode indicator: Byte (0100)
        pushBits(0b0100, 4)
        // Character count (8 bits for versions 1..9)
        pushBits(payload.size, 8)
        for (b in payload) {
            pushBits(b.toInt() and 0xFF, 8)
        }

        val totalDataBits = spec.totalDataCodewords * 8
        val terminatorLen = minOf(4, totalDataBits - bitBuffer.size)
        repeat(terminatorLen) { bitBuffer.add(0) }
        while (bitBuffer.size % 8 != 0) bitBuffer.add(0)

        val dataCodewords = IntArray(spec.totalDataCodewords)
        var cwIdx = 0
        var i = 0
        while (i < bitBuffer.size && cwIdx < dataCodewords.size) {
            var v = 0
            for (b in 0 until 8) {
                v = (v shl 1) or bitBuffer[i + b]
            }
            dataCodewords[cwIdx++] = v
            i += 8
        }
        var padToggle = true
        while (cwIdx < dataCodewords.size) {
            dataCodewords[cwIdx++] = if (padToggle) 0xEC else 0x11
            padToggle = !padToggle
        }

        // Split into equal blocks (all selected specs 1..6 Level M have equal block sizes)
        val blockSize = spec.totalDataCodewords / spec.numBlocks
        val dataBlocks = Array(spec.numBlocks) { b ->
            dataCodewords.copyOfRange(b * blockSize, (b + 1) * blockSize)
        }
        val ecBlocks = Array(spec.numBlocks) { b ->
            rsEncode(dataBlocks[b], spec.ecCodewordsPerBlock)
        }

        val finalBits = ArrayList<Int>()
        for (col in 0 until blockSize) {
            for (b in 0 until spec.numBlocks) {
                val cw = dataBlocks[b][col]
                for (bit in 7 downTo 0) finalBits.add((cw ushr bit) and 1)
            }
        }
        for (col in 0 until spec.ecCodewordsPerBlock) {
            for (b in 0 until spec.numBlocks) {
                val cw = ecBlocks[b][col]
                for (bit in 7 downTo 0) finalBits.add((cw ushr bit) and 1)
            }
        }
        // Remainder bits (Versions 2..6 have 7 remainder bits)
        val remainderBits = if (spec.version in 2..6) 7 else 0
        repeat(remainderBits) { finalBits.add(0) }

        val n = spec.size
        val isFunction = Array(n) { BooleanArray(n) }
        val baseModules = Array(n) { BooleanArray(n) }

        fun setFunction(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until n && c in 0 until n) {
                baseModules[r][c] = dark
                isFunction[r][c] = true
            }
        }

        fun drawFinder(top: Int, left: Int) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val r = top + dr
                    val c = left + dc
                    if (r !in 0 until n || c !in 0 until n) continue
                    val dark = dr in 0..6 && dc in 0..6 && (
                        dr == 0 || dr == 6 || dc == 0 || dc == 6 ||
                            (dr in 2..4 && dc in 2..4)
                        )
                    setFunction(r, c, dark)
                }
            }
        }

        drawFinder(0, 0)
        drawFinder(0, n - 7)
        drawFinder(n - 7, 0)

        // Timing patterns
        for (k in 8 until n - 8) {
            val dark = (k % 2 == 0)
            setFunction(6, k, dark)
            setFunction(k, 6, dark)
        }

        // Alignment patterns
        for (rCenter in spec.alignmentCenters) {
            for (cCenter in spec.alignmentCenters) {
                if ((rCenter == 6 && cCenter == 6) ||
                    (rCenter == 6 && cCenter == n - 7) ||
                    (rCenter == n - 7 && cCenter == 6)
                ) continue
                for (dr in -2..2) {
                    for (dc in -2..2) {
                        val dark = abs(dr) == 2 || abs(dc) == 2 || (dr == 0 && dc == 0)
                        setFunction(rCenter + dr, cCenter + dc, dark)
                    }
                }
            }
        }

        // Dark module
        setFunction(n - 8, 8, true)

        // Reserve format info modules
        for (k in 0..8) {
            if (k != 6) {
                isFunction[8][k] = true
                isFunction[k][8] = true
            }
        }
        for (k in 0 until 8) {
            isFunction[8][n - 1 - k] = true
        }
        for (k in 0 until 7) {
            isFunction[n - 1 - k][8] = true
        }

        // Place data bits (right-to-left 2-col zigzag)
        var bitIdx = 0
        var col = n - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col--
            for (rowOffset in 0 until n) {
                val r = if (upward) n - 1 - rowOffset else rowOffset
                for (dc in 0..1) {
                    val c = col - dc
                    if (!isFunction[r][c]) {
                        baseModules[r][c] = bitIdx < finalBits.size && finalBits[bitIdx] == 1
                        bitIdx++
                    }
                }
            }
            upward = !upward
            col -= 2
        }

        // Evaluate all 8 mask patterns and select lowest penalty
        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        var bestGrid = baseModules

        for (mask in 0 until 8) {
            val masked = Array(n) { r ->
                BooleanArray(n) { c ->
                    val raw = baseModules[r][c]
                    if (isFunction[r][c]) raw else if (maskBit(mask, r, c)) !raw else raw
                }
            }
            applyFormatInfo(masked, mask)
            val penalty = computePenalty(masked)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMask = mask
                bestGrid = masked
            }
        }
        // Best mask already has format info applied
        @Suppress("UNUSED_VARIABLE")
        val selected = bestMask
        return QrMatrix(n, bestGrid)
    }

    private fun maskBit(mask: Int, r: Int, c: Int): Boolean = when (mask) {
        0 -> (r + c) % 2 == 0
        1 -> r % 2 == 0
        2 -> c % 3 == 0
        3 -> (r + c) % 3 == 0
        4 -> (r / 2 + c / 3) % 2 == 0
        5 -> (r * c) % 2 + (r * c) % 3 == 0
        6 -> ((r * c) % 2 + (r * c) % 3) % 2 == 0
        else -> ((r + c) % 2 + (r * c) % 3) % 2 == 0
    }

    private fun applyFormatInfo(grid: Array<BooleanArray>, mask: Int) {
        val n = grid.size
        // Error correction level M = 00 (5-bit data: 00 + 3-bit mask)
        val data = (0b00 shl 3) or mask
        var rem = data shl 10
        val gen = 0b10100110111
        for (bit in 14 downTo 10) {
            if ((rem and (1 shl bit)) != 0) {
                rem = rem xor (gen shl (bit - 10))
            }
        }
        val formatBits = ((data shl 10) or rem) xor 0b101010000010010

        fun bit(idx: Int): Boolean = ((formatBits ushr idx) and 1) == 1

        // Around top-left finder
        for (i in 0..5) grid[8][i] = bit(14 - i)
        grid[8][7] = bit(8)
        grid[8][8] = bit(7)
        grid[7][8] = bit(6)
        for (i in 0..5) grid[5 - i][8] = bit(5 - i)

        // Around bottom-left and top-right finders
        for (i in 0..6) grid[n - 1 - i][8] = bit(14 - i)
        for (i in 0..7) grid[8][n - 8 + i] = bit(7 - i)
    }

    private fun computePenalty(grid: Array<BooleanArray>): Int {
        val n = grid.size
        var penalty = 0

        // Rule 1: 5+ consecutive same-color modules in row/col
        for (r in 0 until n) {
            var runLen = 1
            for (c in 1 until n) {
                if (grid[r][c] == grid[r][c - 1]) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }
        for (c in 0 until n) {
            var runLen = 1
            for (r in 1 until n) {
                if (grid[r][c] == grid[r - 1][c]) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }

        // Rule 2: 2x2 blocks
        for (r in 0 until n - 1) {
            for (c in 0 until n - 1) {
                val v = grid[r][c]
                if (grid[r][c + 1] == v && grid[r + 1][c] == v && grid[r + 1][c + 1] == v) {
                    penalty += 3
                }
            }
        }

        // Rule 4: dark ratio
        var darkCount = 0
        for (r in 0 until n) {
            for (c in 0 until n) {
                if (grid[r][c]) darkCount++
            }
        }
        val percent = (darkCount * 100) / (n * n)
        val dev = abs(percent - 50) / 5
        penalty += dev * 10
        return penalty
    }

    fun renderBitmap(
        url: String,
        pixelSize: Int = 720,
        darkColor: Int = Color.parseColor("#08261B"),
        lightColor: Int = Color.parseColor("#FAF9F5"),
    ): Bitmap {
        val matrix = encode(url)
        val quiet = 4
        val totalModules = matrix.size + quiet * 2
        val scale = maxOf(1, pixelSize / totalModules)
        val dim = totalModules * scale
        val bmp = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(dim * dim) { lightColor }
        for (r in 0 until matrix.size) {
            for (c in 0 until matrix.size) {
                if (matrix.modules[r][c]) {
                    val startY = (r + quiet) * scale
                    val startX = (c + quiet) * scale
                    for (dy in 0 until scale) {
                        val rowOffset = (startY + dy) * dim
                        for (dx in 0 until scale) {
                            pixels[rowOffset + startX + dx] = darkColor
                        }
                    }
                }
            }
        }
        bmp.setPixels(pixels, 0, dim, 0, 0, dim, dim)
        return bmp
    }
}
