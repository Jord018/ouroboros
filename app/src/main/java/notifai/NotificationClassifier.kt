package notifai

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sqrt

/** WORK = งาน เรียน นัด ธุระ (รวม OTP/ธนาคาร/พัสดุ), FUN = เล่น โซเชียล เกม โปรโมชัน, UNSURE = ให้ปล่อยผ่านเหมือนงาน */
enum class Label { WORK, FUN, UNSURE }

/** source: MODEL = AI มั่นใจ, FALLBACK = AI ไม่มั่นใจจึงใช้กฎคำสำคัญ, USER_RULE = อยู่ในรายชื่อที่ผู้ใช้ตั้ง */
enum class Source { MODEL, FALLBACK, USER_RULE }

data class Result(val label: Label, val workProbability: Double, val source: Source)

/**
 * ตัวแยกแจ้งเตือนที่รันในเครื่อง: hash ของ n-gram ตัวอักษร + logistic regression น้ำหนัก int8
 * ไม่มี dependency ไม่ใช้ native library ไม่ต่อเน็ต และไม่เก็บข้อความ
 */
class NotificationClassifier(
    private val model: NotificationModel,
    /** ใส่กฎเดิมของแอปแทนได้ ถูกเรียกเฉพาะตอน AI ไม่มั่นใจ */
    private val fallback: (title: String, text: String) -> Label = KeywordRules::classify,
) {
    fun classify(title: String, text: String): Result {
        val p = model.workProbability(title, text)
        return when {
            // สั้นเกินกว่าจะเดา เช่น "ok" "Photo"
            TextFeatures.textLength(text) < MIN_CHARS -> Result(fallback(title, text), p, Source.FALLBACK)
            p >= model.workThreshold -> Result(Label.WORK, p, Source.MODEL)
            p <= model.funThreshold -> Result(Label.FUN, p, Source.MODEL)
            else -> Result(fallback(title, text), p, Source.FALLBACK)
        }
    }

    private companion object { const val MIN_CHARS = 8 }
}

class NotificationModel private constructor(
    private val bits: Int, private val nMin: Int, private val nMax: Int, private val maxCp: Int,
    private val scale: Double, private val bias: Double,
    val funThreshold: Double, val workThreshold: Double,
    private val weights: ByteArray,
) {
    /** ความน่าจะเป็น 0..1 ที่ข้อความนี้เป็นงาน */
    fun workProbability(title: String, text: String): Double {
        val b = TextFeatures.buckets(TextFeatures.normalize(title, text, maxCp), bits, nMin, nMax)
        var sum = 0
        for (i in b) sum += weights[i]
        val z = if (b.isEmpty()) bias else bias + scale * sum / sqrt(b.size.toDouble())
        return 1.0 / (1.0 + exp(-z))
    }

    companion object {
        private const val HEADER = 40

        /** อ่านไฟล์ notif_model.bin (จะปิด stream ให้) */
        fun load(input: InputStream): NotificationModel {
            val bytes = input.use { it.readBytes() }
            require(bytes.size > HEADER && String(bytes, 0, 4, Charsets.US_ASCII) == "NTF1") { "not a notif model" }
            val h = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).apply { position(4) }
            require(h.getInt() == 1) { "unsupported model version" }
            val bits = h.getInt(); val nMin = h.getInt(); val nMax = h.getInt(); val maxCp = h.getInt()
            val scale = h.getFloat().toDouble(); val bias = h.getFloat().toDouble()
            val tFun = h.getFloat().toDouble(); val tWork = h.getFloat().toDouble()
            require(bits in 1..20 && bytes.size == HEADER + (1 shl bits)) { "model file is truncated" }
            return NotificationModel(bits, nMin, nMax, maxCp, scale, bias, tFun, tWork, bytes.copyOfRange(HEADER, bytes.size))
        }
    }
}

/** ต้องตรงกับ training/features.py ทุกบิต ถ้าแก้ฝั่งหนึ่งต้องแก้อีกฝั่ง ฝึกใหม่ และรันเทสต์ parity */
internal object TextFeatures {
    private const val SEP = 0x7C
    private const val LAUGH = 0xE000
    private const val ZERO = 0x30

    private fun isDigit(c: Int) = c in 0x30..0x39 || c in 0x0E50..0x0E59
    private fun isSpace(c: Int) = c == 0x20 || c in 0x09..0x0D || c == 0xA0 || c == 0x3000
    private fun isDropped(c: Int) = c in 0x200B..0x200F || c == 0xFEFF || c == 0xFE0F || c == 0x2068 || c == 0x2069

    private class Ints(capacity: Int) {
        var a = IntArray(capacity); var n = 0
        fun add(v: Int) { if (n == a.size) a = a.copyOf(maxOf(16, n * 2)); a[n++] = v }
        fun last(back: Int = 1) = if (n >= back) a[n - back] else -1
    }

    private fun appendCodePoints(s: String, to: Ints) {
        var i = 0
        while (i < s.length) {
            val c = s.codePointAt(i)
            if (!isDropped(c)) to.add(c)
            i += Character.charCount(c)
        }
    }

    fun normalize(title: String, text: String, maxCp: Int): IntArray {
        val src = Ints(title.length + text.length + 1)
        appendCodePoints(title, src); src.add(SEP); appendCodePoints(text, src)
        val out = Ints(maxCp + 8); out.add(0x20)
        var i = 0
        while (i < src.n && out.n < maxCp) {
            val c = src.a[i]
            if (isDigit(c)) {
                var j = i; var fives = true
                while (j < src.n && isDigit(src.a[j])) {
                    if (src.a[j] != 0x35 && src.a[j] != 0x0E55) fives = false
                    j++
                }
                if (fives && j - i >= 3) out.add(LAUGH) else repeat(min(j - i, 6)) { out.add(ZERO) }
                i = j
                continue
            }
            when {
                isSpace(c) -> if (out.last() != 0x20) out.add(0x20)
                c in 0x41..0x5A -> out.add(c + 32)
                out.last() == c && out.last(2) == c -> Unit
                else -> out.add(c)
            }
            i++
        }
        out.n = min(out.n, maxCp)
        if (out.last() != 0x20) out.add(0x20)
        return out.a.copyOf(out.n)
    }

    /** จำนวนตัวอักษรหลัง normalize ไม่นับช่องว่าง */
    fun textLength(text: String) = normalize("", text, 300).count { it != 0x20 && it != SEP }

    fun buckets(cps: IntArray, bits: Int, nMin: Int, nMax: Int): IntArray {
        val mask = (1 shl bits) - 1
        val all = IntArray(cps.size * nMax); var n = 0
        for (i in cps.indices) {
            var h = 0x811C9DC5.toInt()
            for (k in 0 until nMax) {
                if (i + k >= cps.size) break
                h = (h xor cps[i + k]) * 0x01000193
                if (k + 1 >= nMin) {
                    var x = h xor (h ushr 15); x *= 0x85EBCA6B.toInt(); x = x xor (x ushr 13)
                    all[n++] = x and mask
                }
            }
        }
        all.sort(0, n)                       // ตัดช่องซ้ำ
        var u = 0
        for (i in 0 until n) if (i == 0 || all[i] != all[i - 1]) all[u++] = all[i]
        return all.copyOf(u)
    }
}

/** กฎสำรองเมื่อ AI ไม่มั่นใจ รายการเดียวกับ training/keyword_baseline.py */
object KeywordRules {
    private val work = ("งาน ประชุม เดดไลน์ อาจารย์ การบ้าน รายงาน โปรเจกต์ ลูกค้า หัวหน้า สอบ เรียน เอกสาร สไลด์ นัด ด่วน " +
        "สัมภาษณ์ ใบแจ้งหนี้ otp รหัส พัสดุ ชำระ โอนเงิน เข้าบัญชี meeting deadline report project review assignment homework exam " +
        "interview invoice client boss deploy bug urgent asap due schedule reminder task ticket").split(" ")
    private val funWords = ("555 หมูกระทะ เกม ลดราคา ส่วนลด คูปอง โค้ดลด ฟรี หนัง ซีรีส์ เพลง ปาร์ตี้ เที่ยว ถูกใจ ติดตามคุณ ไลฟ์ " +
        "liked following sale game party lol haha movie episode live video").split(" ")

    fun classify(title: String, text: String): Label {
        val t = "$title $text".lowercase()
        val w = work.count { it in t }; val f = funWords.count { it in t }
        return if (w > f) Label.WORK else if (f > w) Label.FUN else Label.UNSURE
    }
}
