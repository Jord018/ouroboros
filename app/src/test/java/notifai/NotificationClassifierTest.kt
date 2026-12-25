package notifai

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationClassifierTest {
    private val model = NotificationModel.load(File("src/main/assets/notif_model.bin").inputStream())
    private val ai = NotificationClassifier(model)

    private fun unescape(s: String) = Regex("""\\u\{([0-9a-f]+)\}""").replace(s) { String(Character.toChars(it.groupValues[1].toInt(16))) }

    /** ผล Kotlin ต้องเท่ากับ Python ทุกข้อความ รวมอีโมจิ เลขไทย อักขระซ่อน และข้อความยาว */
    @Test fun matchesPythonExactly() {
        val rows = javaClass.getResource("/parity_cases.tsv")!!.readText().trim('\n').split("\n")
        assertTrue(rows.size > 500)
        for (r in rows) {
            val (p, label, source, title, text) = r.split("\t")
            val got = ai.classify(unescape(title), unescape(text))
            assertEquals(r, p.toDouble(), got.workProbability, 1e-9)
            assertEquals(r, label, got.label.name)
            assertEquals(r, source, got.source.name)
        }
    }

    @Test fun modelBeatsUncertainFallback() {
        assertEquals(Label.WORK, ai.classify("กลุ่มโปรเจกต์", "พรุ่งนี้ประชุมกับลูกค้า 10 โมง").label)
        assertEquals(Label.FUN, ai.classify("Instagram", "bella.k liked your photo").label)
    }

    @Test fun customFallbackIsUsedOnlyWhenUnsure() {
        var calls = 0
        val c = NotificationClassifier(model) { _, _ -> calls++; Label.UNSURE }
        c.classify("", "อย่าลืมส่งรายงานภายในวันพุธนะครับ"); assertEquals(0, calls)
        assertEquals(Source.FALLBACK, c.classify("", "ok").source); assertEquals(1, calls)
    }

    @Test fun brokenModelIsRejected() {
        val bytes = File("src/main/assets/notif_model.bin").readBytes()
        assertTrue(runCatching { NotificationModel.load(bytes.copyOf(5000).inputStream()) }.isFailure)
        assertTrue(runCatching { NotificationModel.load("hello".byteInputStream()) }.isFailure)
    }
}
